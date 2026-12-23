package com.jack.upgrade.demo

import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.jack.upgrade.ResultCode
import com.jack.upgrade.UpgradeConfig
import com.jack.upgrade.UpgradeManager
import com.jack.upgrade.bean.StandardBaseResult
import com.jack.upgrade.bean.UpgradeInfo
import com.jack.upgrade.net.UpgradeTransport
import com.jack.upgrade.utils.ApkUtils
import com.jack.upgrade.utils.PatchUtils
import com.jack.upgrade.utils.SignUtils
import com.jack.upgrade.utils.DeviceUtil
import com.jack.upgrade.utils.FileUtil
import com.jack.upgrade.utils.PackageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class TestActivity : AppCompatActivity() {

    private lateinit var envInfoTv: TextView
    private lateinit var stateLogTv: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_test)

        val root = findViewById<android.view.View>(R.id.rootContainer)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        envInfoTv = findViewById(R.id.envInfoTv)
        stateLogTv = findViewById(R.id.stateLogTv)

        val upgradeManager = UpgradeManager.initialize(
            context = this,
            config = UpgradeConfig(
                appId = 1000,
                appKey = "jack_demo_app_key",
                apiDomain = "https://api.jack.com",
                usePackageInstallerSession = true,
                enableCrashHandler = false
            )
        )

        renderEnvironmentInfo()

        lifecycleScope.launch {
            upgradeManager.upgradeState.collect { state ->
                appendLog("State -> $state")
            }
        }

        findViewById<Button>(R.id.testBtn).setOnClickListener {
            upgradeManager.resetDefaultTransport()
            appendLog("触发线上版本检测...")
            upgradeManager.check()
        }

        findViewById<Button>(R.id.sandboxBtn).setOnClickListener {
            appendLog("启动本地沙箱全链路演练...")
            upgradeManager.setCustomTransport(LocalSandboxTransport())
            upgradeManager.check()
        }
    }

    private fun renderEnvironmentInfo() {
        val sigSha256 = SignUtils.getInstalledApkSignatureSha256(this).take(16)
        val info = buildString {
            appendLine("Package: ${packageName}")
            appendLine("Version: ${PackageUtils.getAppVersionName(this@TestActivity)} (${PackageUtils.getAppVersionCode(this@TestActivity)})")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("Native Patcher (16KB): ${if (PatchUtils.isNativeLoaded) "LOADED" else "UNAVAILABLE"}")
            appendLine("Anonymous ID: ${DeviceUtil.getUniqueId(this@TestActivity).take(16)}...")
            appendLine("APK Sign SHA-256: $sigSha256...")
            appendLine("Free App Storage: ${FileUtil.formatFileSize(DeviceUtil.getFreeExternalAppStorage(this@TestActivity))}")
        }
        envInfoTv.text = info
    }

    private fun appendLog(line: String) {
        val current = stateLogTv.text?.toString().orEmpty()
        stateLogTv.text = if (current.isEmpty()) line else "$current\n$line"
    }

    /**
     * 本地沙箱传输器：复制当前已安装的合法签名 APK 模拟下载流，完整验证弹窗、进度条、v2/v3 签名校验与系统安装器拉起。
     */
    private inner class LocalSandboxTransport : UpgradeTransport {
        @Volatile
        private var cancelled = false

        override suspend fun checkUpgrade(
            userId: String,
            versionCode: Long,
            isPatchUpdate: String,
            validTime: Long
        ): StandardBaseResult<UpgradeInfo> {
            delay(250L)
            return StandardBaseResult(
                code = ResultCode.UPGRADE_API_SUCCESS,
                message = "sandbox ok",
                result = UpgradeInfo(
                    isNeedUpdate = ResultCode.UPGRADE_NEED_UPDATE.toString(),
                    newVersionName = "2.1.0-sandbox",
                    isForceUpdate = ResultCode.UPGRADE_NO_FORCE_UPDATE,
                    description = "1. 全面迁移 Kotlin 协程架构<br/>2. 适配 Android 16/17 与 16KB 页对齐<br/>3. 双模 PackageInstaller 安装引擎",
                    newVersionApkUrl = "https://api.jack.com/sandbox/app-2.1.0.apk",
                    newVersionPatchUrl = ""
                )
            )
        }

        override suspend fun downloadFile(
            fileUrl: String,
            targetFile: File,
            expectedSha256: String?,
            onProgress: (readBytes: Long, totalBytes: Long) -> Unit
        ): Boolean = withContext(Dispatchers.IO) {
            cancelled = false
            val sourcePath = ApkUtils.getSourceApkPath(this@TestActivity, packageName)
            val sourceFile = File(sourcePath)
            if (!sourceFile.exists()) return@withContext false

            val total = sourceFile.length()
            targetFile.parentFile?.mkdirs()
            var copied = 0L
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (!cancelled) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        copied += read
                        onProgress(copied, total)
                        delay(8L)
                    }
                    output.flush()
                }
            }
            !cancelled && targetFile.exists()
        }

        override fun cancelActiveDownload() {
            cancelled = true
        }
    }
}
