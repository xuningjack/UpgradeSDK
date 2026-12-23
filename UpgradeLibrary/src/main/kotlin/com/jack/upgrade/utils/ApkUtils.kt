package com.jack.upgrade.utils

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.jack.upgrade.Constants
import com.jack.utils.LogUtils
import java.io.File

object ApkUtils {
    @JvmStatic
    fun isInstalled(context: Context, packageName: String): Boolean {
        if (packageName.isBlank()) return false
        return runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    @JvmStatic
    fun getSourceApkPath(context: Context, packageName: String): String {
        if (packageName.isBlank()) return ""
        return runCatching {
            val pm = context.packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            appInfo.sourceDir.orEmpty()
        }.onFailure {
            LogUtils.e(Constants.LOG_TAG, "getSourceApkPath failed for $packageName", it)
        }.getOrDefault("")
    }

    @JvmStatic
    fun installApk(context: Context, apkPath: String, useSession: Boolean = true): ApkInstaller.InstallResult {
        if (apkPath.isBlank()) {
            return ApkInstaller.InstallResult.Error("APK path is empty")
        }
        return ApkInstaller.installApk(context, File(apkPath), useSession)
    }
}
