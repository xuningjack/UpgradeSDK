package com.jack.upgrade

import android.content.Context
import com.jack.upgrade.net.UpgradeTransport
import com.jack.upgrade.utils.ApkInstaller
import com.jack.upgrade.utils.UpgradeSharedPreferencesUtils
import com.jack.upgrade.utils.LogUtils
import com.jack.upgrade.utils.NetworkUtil
import com.jack.upgrade.utils.PackageUtils
import com.jack.upgrade.utils.ToastUtils
import kotlinx.coroutines.flow.StateFlow
import java.lang.ref.WeakReference

/**
 * Jack UpgradeSDK 对外统一门面入口。
 */
class UpgradeManager private constructor(context: Context) {

    private val appContext: Context = context.applicationContext
    private val upgradeHelper: UpgradeHelper = UpgradeHelper.getInstance(appContext)

    private var onForceExitListener: OnForceExitListener? = null
    private var checkUpgradeListenerRef: WeakReference<OnCheckUpgradeListener>? = null
    private var fileDownloadListenerRef: WeakReference<OnUpgradeFileDownloadListener>? = null

    val upgradeState: StateFlow<UpgradeState>
        get() = upgradeHelper.state

    init {
        configure(UpgradeConfig())
        upgradeHelper.setCheckNewVersionUpdateListener(InternalCheckListener())
        upgradeHelper.setFileDownloadListener(InternalDownloadListener())
    }

    fun configure(config: UpgradeConfig) {
        upgradeHelper.init(
            packageName = appContext.packageName,
            currentVersion = PackageUtils.getAppVersionCode(appContext),
            upgradeConfig = config
        )
    }

    fun setUserInfo(userId: String, userToken: String) {
        upgradeHelper.setUserInfo(userId, userToken)
    }

    fun setCustomTransport(transport: UpgradeTransport) {
        upgradeHelper.setTransport(transport)
    }

    fun resetDefaultTransport() {
        upgradeHelper.resetDefaultTransport()
    }

    fun check() {
        upgradeHelper.checkIfNewVersionUpdate()
        LogUtils.d(TAG, "checkIfNewVersionUpdate triggered")
    }

    fun download() {
        upgradeHelper.tryUpdateApk(UpgradeParam.UPGRADE_PATCH, forceDownNewFile = false)
        LogUtils.d(TAG, "tryUpdateApk triggered")
    }

    fun cancelDownload() {
        upgradeHelper.cancelDownload()
        LogUtils.d(TAG, "cancelDownload triggered")
    }

    fun retryPendingInstall(): ApkInstaller.InstallResult? {
        return upgradeHelper.retryPendingInstall()
    }

    fun setCheckUpgradeListener(listener: OnCheckUpgradeListener?) {
        checkUpgradeListenerRef = listener?.let { WeakReference(it) }
    }

    fun setFileDownloadListener(listener: OnUpgradeFileDownloadListener?) {
        fileDownloadListenerRef = listener?.let { WeakReference(it) }
    }

    fun setOnForceExitListener(listener: OnForceExitListener?) {
        onForceExitListener = listener
    }

    fun forceExitApplication() {
        onForceExitListener?.onForceExit()
    }

    private inner class InternalCheckListener : UpgradeHelper.OnCheckNewVersionUpdateListener {
        override fun findNewVersionUpdate(
            latestVersionName: String,
            newVersionDescription: String,
            isForceUpdate: Boolean,
            extraData: String
        ) {
            checkUpgradeListenerRef?.get()?.findNewVersionUpdate(latestVersionName, isForceUpdate)
            appContext.startActivity(
                UpgradeDialogActivity.getIntent(
                    context = appContext,
                    latestVersionName = latestVersionName,
                    newVersionDescription = newVersionDescription,
                    isForceUpdate = isForceUpdate
                )
            )
            LogUtils.d(TAG, "findNewVersionUpdate: $latestVersionName force=$isForceUpdate")
        }

        override fun notFindNewVersionUpdate(extraData: String) {
            checkUpgradeListenerRef?.get()?.notFindNewVersionUpdate()
            LogUtils.d(TAG, "notFindNewVersionUpdate: $extraData")
        }

        override fun checkNewVersionError(errorCode: Int, errorMsg: String) {
            val mapped = when (errorCode) {
                ErrorCode.CHECK_UPGRADE_FAILED_NETWORK_ERROR -> CheckErrorCode.NETWORK_ERROR
                ErrorCode.CHECK_UPGRADE_FAILED_NETWORK_UNAVAILABLE -> CheckErrorCode.NETWORK_UNAVAILABLE
                else -> CheckErrorCode.OTHER_ERROR
            }
            checkUpgradeListenerRef?.get()?.checkNewVersionError(mapped)
            LogUtils.e(TAG, "checkNewVersionError: $errorCode - $errorMsg")
        }
    }

    private inner class InternalDownloadListener : UpgradeHelper.OnFileDownloadListener {
        override fun onFileDownloaded(filePath: String, isForceUpdate: Boolean) {
            LogUtils.d(TAG, "onFileDownloaded: force=$isForceUpdate path=$filePath")
            fileDownloadListenerRef?.get()?.onFileDownloaded()
        }

        override fun onDownloadProgress(total: Long, read: Long) {
            fileDownloadListenerRef?.get()?.onDownloadProgress(total, read)
        }

        override fun downloadError(isForceUpdate: Boolean, isPatchUpdate: Boolean) {
            LogUtils.e(TAG, "downloadError: force=$isForceUpdate patch=$isPatchUpdate")
            if (isPatchUpdate && NetworkUtil.getInstance(appContext).checkNetworkState(false)) {
                UpgradeSharedPreferencesUtils.setIsPatchUpdate(appContext, false)
                ToastUtils.getInstance(appContext).showToast(R.string.app_upgrade_patch_failed)
                upgradeHelper.tryUpdateApk(UpgradeParam.UPGRADE_NORMAL, forceDownNewFile = true)
            } else {
                fileDownloadListenerRef?.get()?.onDownloadError()
            }
        }

        override fun downloadCancel(isForceUpdate: Boolean, isPatchUpdate: Boolean) {
            LogUtils.d(TAG, "downloadCancel: force=$isForceUpdate patch=$isPatchUpdate")
        }
    }

    enum class CheckErrorCode {
        NETWORK_ERROR,
        NETWORK_UNAVAILABLE,
        OTHER_ERROR
    }

    interface OnCheckUpgradeListener {
        fun findNewVersionUpdate(latestVersionName: String, isForce: Boolean)
        fun notFindNewVersionUpdate()
        fun checkNewVersionError(errorCode: CheckErrorCode)
    }

    interface OnUpgradeFileDownloadListener {
        fun onFileDownloaded()
        fun onDownloadProgress(total: Long, read: Long)
        fun onDownloadError()
    }

    interface OnForceExitListener {
        fun onForceExit()
    }

    companion object {
        private const val TAG = "UpgradeManager"

        @Volatile
        private var instance: UpgradeManager? = null

        @JvmStatic
        fun getInstance(context: Context): UpgradeManager {
            return instance ?: synchronized(this) {
                instance ?: UpgradeManager(context).also { instance = it }
            }
        }

        @JvmStatic
        fun initialize(context: Context, config: UpgradeConfig): UpgradeManager {
            return getInstance(context).apply { configure(config) }
        }
    }
}
