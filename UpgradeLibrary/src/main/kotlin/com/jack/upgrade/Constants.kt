package com.jack.upgrade

import android.content.Context
import java.io.File

object Constants {
    const val LOG_TAG = "JackUpgradeSDK"

    const val UPGRADE_ROOT_DIR = "upgrade"
    const val PATCH_DIR_NAME = "patch"
    const val APK_DIR_NAME = "apk"
    const val APK_SUFFIX_NAME = ".apk"
    const val PATCH_SUFFIX_NAME = ".patch"

    const val PREFERENCE_UPGRADE_INFO = "cache_upgrade_info"
    const val UPGRADE_NEED_UPDATE = "upgrade_need_update"
    const val UPGRADE_NEW_VERSION_NAME = "upgrade_new_version_name"
    const val UPGRADE_FORCE_UPDATE = "upgrade_force_update"
    const val UPGRADE_DESCRIPTION = "upgrade_description"
    const val UPGRADE_NEW_VERSION_APK_URL = "upgrade_apk_url"
    const val UPGRADE_NEW_VERSION_PATCH_URL = "upgrade_patch_url"
    const val UPGRADE_NEW_VERSION_APK_SHA256 = "upgrade_apk_sha256"
    const val UPGRADE_NEW_VERSION_PATCH_SHA256 = "upgrade_patch_sha256"
    const val UPGRADE_EXTRA_DATA = "upgrade_extra_data"
    const val UPGRADE_EXTRA_IS_PATCH = "upgrade_is_patch"

    /**
     * 优先使用应用专属外部存储目录，不可用时回退内部存储，零存储权限兼容 Android 7 ~ 17。
     */
    @JvmStatic
    fun getUpgradeBaseDir(context: Context): File {
        val base = context.applicationContext.getExternalFilesDir(UPGRADE_ROOT_DIR)
            ?: File(context.applicationContext.filesDir, UPGRADE_ROOT_DIR)
        if (!base.exists()) {
            base.mkdirs()
        }
        return base
    }

    @JvmStatic
    fun getNewApkFile(context: Context, packageName: String, latestVersionName: String): File {
        val safeVersion = sanitizeFileSegment(latestVersionName)
        val dir = File(getUpgradeBaseDir(context), "$packageName/$APK_DIR_NAME")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "$safeVersion$APK_SUFFIX_NAME")
    }

    @JvmStatic
    fun getUpdatePatchFile(context: Context, packageName: String, latestVersionName: String): File {
        val safeVersion = sanitizeFileSegment(latestVersionName)
        val dir = File(getUpgradeBaseDir(context), "$packageName/$PATCH_DIR_NAME")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "$safeVersion$PATCH_SUFFIX_NAME")
    }

    private fun sanitizeFileSegment(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return cleaned.ifBlank { "latest" }
    }
}
