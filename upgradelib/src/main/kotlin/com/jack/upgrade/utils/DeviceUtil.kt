package com.jack.upgrade.utils

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import java.io.File
import java.util.UUID

/**
 * 隐私合规设备信息工具类：
 * 彻底移除 IMEI/IMSI/MAC/手机号/硬件序列号/蓝牙名采集，仅使用应用级匿名持久化标识。
 */
object DeviceUtil {
    private const val PREFS_NAME = "jack_device_id_prefs"
    private const val KEY_ANONYMOUS_ID = "anonymous_install_id"
    private const val KNOWN_BAD_ANDROID_ID = "9774d56d682e549c"

    @JvmStatic
    fun getAnonymousId(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cached = prefs.getString(KEY_ANONYMOUS_ID, null)
        if (!cached.isNullOrBlank()) {
            return cached
        }
        val generated = UUID.randomUUID().toString().replace("-", "")
        prefs.edit().putString(KEY_ANONYMOUS_ID, generated).apply()
        return generated
    }

    @SuppressLint("HardwareIds")
    @JvmStatic
    fun getAndroidId(context: Context): String {
        val raw = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()
        return if (raw.isNullOrBlank() || raw == KNOWN_BAD_ANDROID_ID || raw.length < 15) {
            getAnonymousId(context)
        } else {
            raw
        }
    }

    /**
     * 生成合规的应用级匿名唯一标识（SHA-256 脱敏摘要）。
     */
    @JvmStatic
    fun getUniqueId(context: Context): String {
        val seed = "${context.packageName}:${getAnonymousId(context)}:${getAndroidId(context)}"
        return EncryptUtil.sha256(seed)
    }

    @JvmStatic
    fun getSystemTotalMemory(context: Context): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0L
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return info.totalMem
    }

    @JvmStatic
    fun getSystemAvailableMemory(context: Context): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0L
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return info.availMem
    }

    @JvmStatic
    fun getFreeSystemStorage(): Long = availableBytes(Environment.getRootDirectory())

    @JvmStatic
    fun getTotalSystemStorage(): Long = totalBytes(Environment.getRootDirectory())

    @JvmStatic
    fun getFreeAppDataStorage(): Long = availableBytes(Environment.getDataDirectory())

    @JvmStatic
    fun getTotalAppDataStorage(): Long = totalBytes(Environment.getDataDirectory())

    /**
     * 获取应用专属外部存储可用空间（适配 Android 10+ 分区存储）。
     */
    @JvmStatic
    fun getFreeExternalAppStorage(context: Context): Long {
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        return availableBytes(dir)
    }

    @JvmStatic
    fun getTotalExternalAppStorage(context: Context): Long {
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        return totalBytes(dir)
    }

    private fun availableBytes(path: File): Long = runCatching {
        StatFs(path.path).availableBytes
    }.getOrDefault(0L)

    private fun totalBytes(path: File): Long = runCatching {
        StatFs(path.path).totalBytes
    }.getOrDefault(0L)
}
