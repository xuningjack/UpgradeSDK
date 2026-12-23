package com.jack.upgrade.utils

import android.content.Context
import com.google.gson.reflect.TypeToken
import com.jack.upgrade.Constants
import com.jack.upgrade.ResultCode
import com.jack.upgrade.Upgrade
import com.jack.upgrade.bean.UpgradeInfo
import com.jack.upgrade.net.JsonHelper
import com.jack.utils.PackageUtils

object UpgradeSharedPreferencesUtils {
    @JvmStatic
    fun setUpgradeInfo(context: Context, upgradeInfo: UpgradeInfo): UpgradeInfo {
        val isForce = resolveForceUpdate(
            currentVersionCode = PackageUtils.getAppVersionCode(context),
            serverForceFlag = upgradeInfo.checkIsForceUpdate(),
            extraData = upgradeInfo.extraData
        )
        val normalized = upgradeInfo.copy(
            isForceUpdate = if (isForce) ResultCode.UPGRADE_FORCE_UPDATE else ResultCode.UPGRADE_NO_FORCE_UPDATE
        )
        val prefs = context.applicationContext
            .getSharedPreferences(Constants.PREFERENCE_UPGRADE_INFO, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(Constants.UPGRADE_NEED_UPDATE, normalized.isNeedUpdate)
            .putString(Constants.UPGRADE_NEW_VERSION_NAME, normalized.newVersionName)
            .putBoolean(Constants.UPGRADE_FORCE_UPDATE, isForce)
            .putString(Constants.UPGRADE_DESCRIPTION, normalized.description)
            .putString(Constants.UPGRADE_NEW_VERSION_APK_URL, normalized.newVersionApkUrl)
            .putString(Constants.UPGRADE_NEW_VERSION_PATCH_URL, normalized.newVersionPatchUrl)
            .putString(Constants.UPGRADE_NEW_VERSION_APK_SHA256, normalized.apkSha256)
            .putString(Constants.UPGRADE_NEW_VERSION_PATCH_SHA256, normalized.patchSha256)
            .putString(Constants.UPGRADE_EXTRA_DATA, normalized.extraData)
            .apply()
        return normalized
    }

    @JvmStatic
    fun resolveForceUpdate(
        currentVersionCode: Long,
        serverForceFlag: Boolean,
        extraData: String?
    ): Boolean {
        if (serverForceFlag) return true
        if (extraData.isNullOrBlank()) return false
        val upgrade = runCatching {
            JsonHelper.fromJson(extraData, object : TypeToken<Upgrade>() {})
        }.getOrNull() ?: return false
        return upgrade.shouldForceUpdate(currentVersionCode)
    }

    @JvmStatic
    fun getUpgradeInfo(context: Context): UpgradeInfo? {
        val prefs = context.applicationContext
            .getSharedPreferences(Constants.PREFERENCE_UPGRADE_INFO, Context.MODE_PRIVATE)
        if (!prefs.contains(Constants.UPGRADE_NEW_VERSION_NAME)) return null
        return UpgradeInfo(
            isNeedUpdate = prefs.getString(
                Constants.UPGRADE_NEED_UPDATE,
                ResultCode.UPGRADE_NO_NEED_UPDATE.toString()
            ).orEmpty(),
            newVersionName = prefs.getString(Constants.UPGRADE_NEW_VERSION_NAME, "").orEmpty(),
            isForceUpdate = if (prefs.getBoolean(Constants.UPGRADE_FORCE_UPDATE, false)) {
                ResultCode.UPGRADE_FORCE_UPDATE
            } else {
                ResultCode.UPGRADE_NO_FORCE_UPDATE
            },
            description = prefs.getString(Constants.UPGRADE_DESCRIPTION, "").orEmpty(),
            newVersionApkUrl = prefs.getString(Constants.UPGRADE_NEW_VERSION_APK_URL, "").orEmpty(),
            newVersionPatchUrl = prefs.getString(Constants.UPGRADE_NEW_VERSION_PATCH_URL, "").orEmpty(),
            apkSha256 = prefs.getString(Constants.UPGRADE_NEW_VERSION_APK_SHA256, "").orEmpty(),
            patchSha256 = prefs.getString(Constants.UPGRADE_NEW_VERSION_PATCH_SHA256, "").orEmpty(),
            extraData = prefs.getString(Constants.UPGRADE_EXTRA_DATA, "").orEmpty()
        )
    }

    @JvmStatic
    fun getIsPatchUpdate(context: Context): Boolean {
        val prefs = context.applicationContext
            .getSharedPreferences(Constants.PREFERENCE_UPGRADE_INFO, Context.MODE_PRIVATE)
        return prefs.getBoolean(Constants.UPGRADE_EXTRA_IS_PATCH, true)
    }

    @JvmStatic
    fun setIsPatchUpdate(context: Context, isPatch: Boolean) {
        val prefs = context.applicationContext
            .getSharedPreferences(Constants.PREFERENCE_UPGRADE_INFO, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(Constants.UPGRADE_EXTRA_IS_PATCH, isPatch).apply()
    }
}
