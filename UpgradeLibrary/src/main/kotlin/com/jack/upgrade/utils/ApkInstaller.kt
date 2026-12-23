package com.jack.upgrade.utils

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.jack.upgrade.Constants
import com.jack.utils.LogUtils
import java.io.File
import java.io.FileInputStream

/**
 * 现代 Android 双模 APK 安装器：
 * 1. Android 8.0+ (API 26+) 自动校验 REQUEST_INSTALL_PACKAGES 权限。
 * 2. 优先使用 Google 推荐的 PackageInstaller Session 流式安装 API，失败自动降级 FileProvider ACTION_VIEW。
 */
object ApkInstaller {
    private const val ACTION_INSTALL_COMMIT = "com.jack.upgrade.action.INSTALL_COMMIT"
    private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

    sealed interface InstallResult {
        data object Started : InstallResult
        data object PermissionRequired : InstallResult
        data class Error(val reason: String) : InstallResult
    }

    @JvmStatic
    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    @JvmStatic
    fun buildUnknownAppSourcesIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    @JvmStatic
    fun installApk(context: Context, apkFile: File, preferSession: Boolean = true): InstallResult {
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 0L) {
            return InstallResult.Error("APK file does not exist or is empty: ${apkFile.path}")
        }
        if (!canRequestPackageInstalls(context)) {
            return InstallResult.PermissionRequired
        }

        if (preferSession) {
            val sessionSuccess = runCatching { installViaPackageInstallerSession(context, apkFile) }
                .onFailure { LogUtils.w(Constants.LOG_TAG, it) }
                .getOrDefault(false)
            if (sessionSuccess) {
                return InstallResult.Started
            }
        }

        return runCatching {
            installViaFileProvider(context, apkFile)
            InstallResult.Started
        }.getOrElse { ex ->
            LogUtils.e(Constants.LOG_TAG, "FileProvider install failed", ex)
            InstallResult.Error(ex.message ?: "Install failed")
        }
    }

    private fun installViaPackageInstallerSession(context: Context, apkFile: File): Boolean {
        val appContext = context.applicationContext
        val installer = appContext.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setSize(apkFile.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }

        val sessionId = installer.createSession(params)
        var session: PackageInstaller.Session? = null
        try {
            session = installer.openSession(sessionId)
            FileInputStream(apkFile).use { input ->
                session.openWrite("jack_upgrade_base.apk", 0, apkFile.length()).use { output ->
                    input.copyTo(output, 32 * 1024)
                    session.fsync(output)
                }
            }

            val callbackIntent = Intent(appContext, UpgradeInstallReceiver::class.java).apply {
                action = ACTION_INSTALL_COMMIT
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(appContext, sessionId, callbackIntent, flags)
            session.commit(pendingIntent.intentSender)
            return true
        } catch (ex: Exception) {
            session?.abandon()
            throw ex
        } finally {
            session?.close()
        }
    }

    private fun installViaFileProvider(context: Context, apkFile: File) {
        val authority = "${context.packageName}.jack.upgrade.fileprovider"
        val apkUri = FileProvider.getUriForFile(context, authority, apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }
}
