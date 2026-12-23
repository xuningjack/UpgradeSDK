package com.jack.upgrade

import android.content.Context
import com.jack.upgrade.bean.StandardBaseResult
import com.jack.upgrade.bean.UpgradeInfo
import com.jack.upgrade.log.CrashHandler
import com.jack.upgrade.net.DownloadParams
import com.jack.upgrade.net.UpgradeApiClient
import com.jack.upgrade.net.UpgradeTransport
import com.jack.upgrade.utils.ApkInstaller
import com.jack.upgrade.utils.ApkUtils
import com.jack.upgrade.utils.PatchUtils
import com.jack.upgrade.utils.SignUtils
import com.jack.upgrade.utils.UpgradeSharedPreferencesUtils
import com.jack.upgrade.utils.LogUtils
import com.jack.upgrade.utils.NetworkUtil
import com.jack.upgrade.utils.PackageUtils
import com.jack.upgrade.utils.ToastUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 升级流程核心协程编排引擎：
 * - 取代旧版四层嵌套 AsyncTask，采用结构化并发与响应式 StateFlow。
 * - 支持服务端时间二次校准、本地已签名 APK 缓存秒级直装、Native 增量合成及失败自动降级全量包。
 */
class UpgradeHelper private constructor(context: Context) {

    private val appContext: Context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var config: UpgradeConfig = UpgradeConfig()
    private var apiClient: UpgradeApiClient = UpgradeApiClient(appContext, config)
    private var transport: UpgradeTransport = apiClient

    private var packageName: String = appContext.packageName
    private var currentVersionCode: Long = PackageUtils.getAppVersionCode(appContext)
    private var userId: String = "defaultUser"

    @Volatile
    private var upgradeInfo: UpgradeInfo? = null

    @Volatile
    private var pendingInstallApk: File? = null

    @Volatile
    private var isOpenPatchUpdate: Boolean = false

    @Volatile
    private var isCancelDownloadAndInstall: Boolean = false

    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    private var checkVersionListener: OnCheckNewVersionUpdateListener? = null
    private var fileDownloadListener: OnFileDownloadListener? = null
    private var patchApkListener: OnPatchApkListener? = null

    private val _state = MutableStateFlow<UpgradeState>(UpgradeState.Idle)
    val state: StateFlow<UpgradeState> = _state.asStateFlow()

    fun init(
        packageName: String,
        currentVersion: Long,
        upgradeConfig: UpgradeConfig
    ) {
        this.packageName = packageName
        this.currentVersionCode = currentVersion
        this.config = upgradeConfig
        this.apiClient.updateConfig(upgradeConfig)
        DownloadParams.apiDomain = upgradeConfig.apiDomain
        DownloadParams.apiPath = upgradeConfig.apiPath
        DownloadParams.apiVersion = upgradeConfig.apiVersion
        DownloadParams.apiBusinessName = upgradeConfig.apiBusinessName
        DownloadParams.apiParamRuleVersion = upgradeConfig.protocolRuleVersion
        DownloadParams.apiParamExpiresTimeInterval = upgradeConfig.expiresIntervalMs
        DownloadParams.setAppCheckUpgradeApi(upgradeConfig.customApiUrl)

        if (upgradeConfig.enableCrashHandler) {
            CrashHandler.init(appContext)
        }
    }

    fun setTransport(customTransport: UpgradeTransport) {
        this.transport = customTransport
    }

    fun resetDefaultTransport() {
        this.transport = apiClient
    }

    fun setUserInfo(userId: String, userToken: String) {
        this.userId = userId
        apiClient.setUserToken(userToken)
    }

    fun setCheckNewVersionUpdateListener(listener: OnCheckNewVersionUpdateListener?) {
        this.checkVersionListener = listener
    }

    fun setFileDownloadListener(listener: OnFileDownloadListener?) {
        this.fileDownloadListener = listener
    }

    fun setPatchApkListener(listener: OnPatchApkListener?) {
        this.patchApkListener = listener
    }

    fun checkIfNewVersionUpdate(upgradeParam: String = UpgradeParam.UPGRADE_PATCH) {
        if (!ApkUtils.isInstalled(appContext, packageName)) {
            LogUtils.e(Constants.LOG_TAG, appContext.getString(R.string.check_fail_not_installed))
            return
        }
        if (checkJob?.isActive == true) return

        checkJob = scope.launch {
            _state.value = UpgradeState.Checking
            performCheckUpgrade(upgradeParam, validTime = 0L, retryAttempted = false)
        }
    }

    private suspend fun performCheckUpgrade(
        upgradeParam: String,
        validTime: Long,
        retryAttempted: Boolean
    ) {
        val isCustomTransport = transport !== apiClient
        val networkResult = if (!isCustomTransport && !NetworkUtil.getInstance(appContext).checkNetworkState(false)) {
            StandardBaseResult<UpgradeInfo>(
                code = StandardBaseResult.NETWORK_UNAVAILABLE_CODE,
                message = appContext.getString(R.string.no_available_net)
            )
        } else {
            transport.checkUpgrade(userId, currentVersionCode, upgradeParam, validTime)
        }

        if (networkResult.code == ResultCode.UPGRADE_API_NEED_VALID_TIME && !retryAttempted) {
            val serverValidTime = networkResult.result?.validTime ?: 0L
            if (serverValidTime > 0L) {
                performCheckUpgrade(upgradeParam, serverValidTime, retryAttempted = true)
                return
            }
        }

        if (networkResult.code == ResultCode.UPGRADE_API_SUCCESS && networkResult.result != null) {
            val normalized = UpgradeSharedPreferencesUtils.setUpgradeInfo(appContext, networkResult.result)
            upgradeInfo = normalized
            dispatchCheckResult(normalized, networkResult)
            return
        }

        val cached = UpgradeSharedPreferencesUtils.getUpgradeInfo(appContext)
        if (cached != null && cached.needsUpdate()) {
            upgradeInfo = cached
            dispatchCheckResult(cached, networkResult)
        } else {
            val errorCode = when (networkResult.code) {
                StandardBaseResult.NETWORK_UNAVAILABLE_CODE -> ErrorCode.CHECK_UPGRADE_FAILED_NETWORK_UNAVAILABLE
                StandardBaseResult.DEFAULT_CODE -> ErrorCode.CHECK_UPGRADE_FAILED_NETWORK_ERROR
                else -> ErrorCode.CHECK_UPGRADE_FAILED_SERVER_ERROR
            }
            val msg = networkResult.message.orEmpty()
            _state.value = UpgradeState.Failed(errorCode, msg, isForce = false)
            checkVersionListener?.checkNewVersionError(errorCode, msg)
        }
    }

    private fun dispatchCheckResult(info: UpgradeInfo, netResult: StandardBaseResult<UpgradeInfo>) {
        if (info.needsUpdate()) {
            val force = info.checkIsForceUpdate()
            _state.value = UpgradeState.UpdateAvailable(info, force)
            checkVersionListener?.findNewVersionUpdate(
                info.newVersionName,
                info.description,
                force,
                info.extraData
            )
        } else if (netResult.code == ResultCode.UPGRADE_API_SUCCESS) {
            _state.value = UpgradeState.UpToDate(info.extraData)
            checkVersionListener?.notFindNewVersionUpdate(info.extraData)
        } else {
            val errorCode = when (netResult.code) {
                StandardBaseResult.NETWORK_UNAVAILABLE_CODE -> ErrorCode.CHECK_UPGRADE_FAILED_NETWORK_UNAVAILABLE
                StandardBaseResult.DEFAULT_CODE -> ErrorCode.CHECK_UPGRADE_FAILED_NETWORK_ERROR
                else -> ErrorCode.CHECK_UPGRADE_FAILED_SERVER_ERROR
            }
            val msg = netResult.message.orEmpty()
            _state.value = UpgradeState.Failed(errorCode, msg, isForce = false)
            checkVersionListener?.checkNewVersionError(errorCode, msg)
        }
    }

    fun tryUpdateApk(
        upgradeParam: String = UpgradeParam.UPGRADE_NORMAL,
        forceDownNewFile: Boolean = false
    ) {
        if (!ApkUtils.isInstalled(appContext, packageName)) {
            LogUtils.e(Constants.LOG_TAG, appContext.getString(R.string.check_fail_not_installed))
            return
        }
        val info = upgradeInfo ?: return
        if (!info.needsUpdate()) return
        if (!forceDownNewFile && downloadJob?.isActive == true) return

        downloadJob?.cancel()
        isCancelDownloadAndInstall = false

        downloadJob = scope.launch {
            try {
                executeDownloadAndInstallFlow(info, upgradeParam)
            } catch (_: CancellationException) {
                isCancelDownloadAndInstall = true
                fileDownloadListener?.downloadCancel(info.checkIsForceUpdate(), isOpenPatchUpdate)
            }
        }
    }

    private suspend fun executeDownloadAndInstallFlow(info: UpgradeInfo, upgradeParam: String) {
        val targetApkFile = Constants.getNewApkFile(appContext, packageName, info.newVersionName)
        val isForce = info.checkIsForceUpdate()

        // 1. 若本地已存在且与当前应用签名一致的新 APK，直接进入安装流程
        val cachedApkValid = withContext(Dispatchers.IO) {
            targetApkFile.exists() && SignUtils.isApkSignatureMatch(appContext, targetApkFile.absolutePath, packageName)
        }
        if (cachedApkValid && !isCancelDownloadAndInstall) {
            fileDownloadListener?.onFileDownloaded(targetApkFile.absolutePath, isForce)
            triggerInstall(targetApkFile, isForce)
            return
        }

        // 2. 决策增量补丁 vs 全量 APK
        isOpenPatchUpdate = upgradeParam == UpgradeParam.UPGRADE_PATCH && shouldOpenPatchUpdate(info)
        if (isOpenPatchUpdate) {
            ToastUtils.getInstance(appContext).showToast(R.string.app_upgrading_patch)
        }

        val isCustomTransport = transport !== apiClient
        if (!isCustomTransport && !NetworkUtil.getInstance(appContext).checkNetworkState(false)) {
            handleDownloadFailure(info)
            return
        }

        val downloadTarget = if (isOpenPatchUpdate) {
            Constants.getUpdatePatchFile(appContext, packageName, info.newVersionName)
        } else {
            targetApkFile
        }
        val downloadUrl = if (isOpenPatchUpdate) info.newVersionPatchUrl else info.newVersionApkUrl
        val expectedSha256 = if (isOpenPatchUpdate) info.patchSha256 else info.apkSha256

        _state.value = UpgradeState.Downloading(0L, -1L, isOpenPatchUpdate)
        val downloaded = transport.downloadFile(
            fileUrl = downloadUrl,
            targetFile = downloadTarget,
            expectedSha256 = expectedSha256.takeIf { it.isNotBlank() }
        ) { read, total ->
            scope.launch {
                _state.value = UpgradeState.Downloading(read, total, isOpenPatchUpdate)
                fileDownloadListener?.onDownloadProgress(total, read)
            }
        }

        if (!downloaded || isCancelDownloadAndInstall) {
            if (isCancelDownloadAndInstall) {
                fileDownloadListener?.downloadCancel(isForce, isOpenPatchUpdate)
            } else {
                handleDownloadFailure(info)
            }
            return
        }

        if (isOpenPatchUpdate) {
            mergePatchAndInstall(info, downloadTarget, targetApkFile)
        } else {
            UpgradeSharedPreferencesUtils.setIsPatchUpdate(appContext, true)
            fileDownloadListener?.onFileDownloaded(targetApkFile.absolutePath, isForce)
            triggerInstall(targetApkFile, isForce)
        }
    }

    private suspend fun mergePatchAndInstall(info: UpgradeInfo, patchFile: File, targetApkFile: File) {
        val isForce = info.checkIsForceUpdate()
        _state.value = UpgradeState.MergingPatch
        patchApkListener?.onPrePatchApk()

        val resultCode = withContext(Dispatchers.IO) {
            val oldApkSource = ApkUtils.getSourceApkPath(appContext, packageName)
            when {
                oldApkSource.isBlank() -> ResultCode.UPDATE_FAIL_GET_SOURCE
                !patchFile.exists() -> ResultCode.UPDATE_FAIL_PATCH_PATH_NOT_EXISTS
                !PatchUtils.isNativeLoaded -> ResultCode.UPDATE_FAIL_PATCH_ERROR
                else -> {
                    targetApkFile.parentFile?.mkdirs()
                    val patchRet = PatchUtils.patch(oldApkSource, targetApkFile.absolutePath, patchFile.absolutePath)
                    if (patchRet == 0) {
                        if (SignUtils.isApkSignatureMatch(appContext, targetApkFile.absolutePath, packageName)) {
                            ResultCode.UPDATE_SUCCESS
                        } else {
                            targetApkFile.delete()
                            ResultCode.UPDATE_FAIL_SIGN
                        }
                    } else {
                        targetApkFile.delete()
                        ResultCode.UPDATE_FAIL_PATCH_ERROR
                    }
                }
            }
        }

        patchApkListener?.onPostPatchApk()

        if (resultCode == ResultCode.UPDATE_SUCCESS) {
            LogUtils.i(Constants.LOG_TAG, appContext.getString(R.string.update_success))
            fileDownloadListener?.onFileDownloaded(targetApkFile.absolutePath, isForce)
            triggerInstall(targetApkFile, isForce)
        } else {
            LogUtils.e(Constants.LOG_TAG, "Patch merge failed with code=$resultCode, fallback to full APK")
            UpgradeSharedPreferencesUtils.setIsPatchUpdate(appContext, false)
            handleDownloadFailure(info)
        }
    }

    private fun handleDownloadFailure(info: UpgradeInfo) {
        val isForce = info.checkIsForceUpdate()
        _state.value = UpgradeState.Failed(
            errorCode = if (isOpenPatchUpdate) ErrorCode.PATCH_MERGE_FAILED else ErrorCode.DOWNLOAD_FAILED,
            message = appContext.getString(R.string.upgrade_fail),
            isForce = isForce
        )
        fileDownloadListener?.downloadError(isForce, isOpenPatchUpdate)
    }

    fun triggerInstall(apkFile: File, isForce: Boolean = upgradeInfo?.checkIsForceUpdate() == true): ApkInstaller.InstallResult {
        pendingInstallApk = apkFile
        val result = ApkInstaller.installApk(appContext, apkFile, config.usePackageInstallerSession)
        when (result) {
            ApkInstaller.InstallResult.Started -> {
                _state.value = UpgradeState.Installing(apkFile, isForce)
            }
            ApkInstaller.InstallResult.PermissionRequired -> {
                _state.value = UpgradeState.InstallPermissionRequired(apkFile, isForce)
            }
            is ApkInstaller.InstallResult.Error -> {
                _state.value = UpgradeState.Failed(ErrorCode.INSTALL_FAILED, result.reason, isForce)
            }
        }
        return result
    }

    fun retryPendingInstall(): ApkInstaller.InstallResult? {
        val apk = pendingInstallApk ?: return null
        return triggerInstall(apk, upgradeInfo?.checkIsForceUpdate() == true)
    }

    fun cancelDownload() {
        isCancelDownloadAndInstall = true
        transport.cancelActiveDownload()
        downloadJob?.cancel()
    }

    private fun shouldOpenPatchUpdate(info: UpgradeInfo): Boolean {
        if (info.newVersionPatchUrl.isBlank()) return false
        if (!PatchUtils.isNativeLoaded) return false
        if (!UpgradeSharedPreferencesUtils.getIsPatchUpdate(appContext)) return false
        if (ApkUtils.getSourceApkPath(appContext, packageName).isBlank()) return false

        val allowedChannels = config.permittedPatchChannels
        if (allowedChannels.isEmpty()) return true
        val currentChannel = PackageUtils.getChannelName(appContext)
        return allowedChannels.contains(currentChannel)
    }

    interface OnCheckNewVersionUpdateListener {
        fun findNewVersionUpdate(
            latestVersionName: String,
            newVersionDescription: String,
            isForceUpdate: Boolean,
            extraData: String
        )

        fun notFindNewVersionUpdate(extraData: String)

        fun checkNewVersionError(errorCode: Int, errorMsg: String)
    }

    interface OnFileDownloadListener {
        fun onFileDownloaded(filePath: String, isForceUpdate: Boolean)

        fun onDownloadProgress(total: Long, read: Long)

        fun downloadError(isForceUpdate: Boolean, isPatchUpdate: Boolean)

        fun downloadCancel(isForceUpdate: Boolean, isPatchUpdate: Boolean)
    }

    interface OnPatchApkListener {
        fun onPrePatchApk()

        fun onPostPatchApk()
    }

    companion object {
        @Volatile
        private var instance: UpgradeHelper? = null

        @JvmStatic
        fun getInstance(context: Context): UpgradeHelper {
            return instance ?: synchronized(this) {
                instance ?: UpgradeHelper(context).also { instance = it }
            }
        }
    }
}
