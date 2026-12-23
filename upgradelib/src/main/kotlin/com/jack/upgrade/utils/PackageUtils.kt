package com.jack.upgrade.utils

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat

object PackageUtils {
    private const val TAG = "PackageUtils"
    const val DEFAULT_CHANNEL_META_KEY = "JACK_CHANNEL"

    /**
     * 校验当前应用是否被重新打包（对比期望的发布签名 SHA-256 指纹）。
     */
    @JvmStatic
    fun isRepackaged(context: Context, expectedSha256: String, debugBypass: Boolean = false): Boolean {
        if (debugBypass || expectedSha256.isBlank()) return false
        val currentSignatures = SignUtils.getInstalledApkSha256Signatures(context, context.packageName)
        return currentSignatures.none { it.equals(expectedSha256, ignoreCase = true) }
    }

    @JvmStatic
    fun isIntentAvailable(context: Context, action: String): Boolean {
        val pm = context.packageManager
        val intent = Intent(action)
        val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return list.isNotEmpty()
    }

    @JvmStatic
    fun getAppVersionName(context: Context): String {
        return getPackageInfo(context, context.packageName)?.versionName.orEmpty()
    }

    @JvmStatic
    fun getAppVersionCode(context: Context): Long {
        val info = getPackageInfo(context, context.packageName) ?: return 0L
        return PackageInfoCompat.getLongVersionCode(info)
    }

    @JvmStatic
    fun getChannelName(context: Context, metaKey: String = DEFAULT_CHANNEL_META_KEY): String {
        return getAppMetaData(context, metaKey)
            ?: getAppMetaData(context, "APP_CHANNEL")
            ?: ""
    }

    @JvmStatic
    fun getAppMetaData(context: Context, key: String): String? {
        if (key.isBlank()) return null
        return runCatching {
            val pm = context.packageManager
            val appInfo: ApplicationInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(
                    context.packageName,
                    PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
            }
            appInfo.metaData?.get(key)?.toString()
        }.onFailure {
            LogUtils.e(TAG, "Failed to read meta-data key=$key", it)
        }.getOrNull()
    }

    private fun getPackageInfo(context: Context, packageName: String): PackageInfo? {
        return runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
        }.onFailure {
            LogUtils.e(TAG, "Failed to read PackageInfo for $packageName", it)
        }.getOrNull()
    }
}
