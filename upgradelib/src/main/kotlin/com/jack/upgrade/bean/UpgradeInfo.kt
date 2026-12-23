package com.jack.upgrade.bean

import com.google.gson.annotations.Expose
import com.google.gson.annotations.SerializedName
import com.jack.upgrade.ResultCode

data class UpgradeInfo(
    @Expose
    @SerializedName("is_need_update")
    val isNeedUpdate: String = ResultCode.UPGRADE_NO_NEED_UPDATE.toString(),
    @Expose
    @SerializedName("version_name")
    val newVersionName: String = "",
    @Expose
    @SerializedName("is_force_update")
    val isForceUpdate: String = ResultCode.UPGRADE_NO_FORCE_UPDATE,
    @Expose
    @SerializedName("description")
    val description: String = "",
    @Expose
    @SerializedName("apk_url")
    val newVersionApkUrl: String = "",
    @Expose
    @SerializedName("patch_url")
    val newVersionPatchUrl: String = "",
    @Expose
    @SerializedName("apk_sha256")
    val apkSha256: String = "",
    @Expose
    @SerializedName("patch_sha256")
    val patchSha256: String = "",
    @Expose
    @SerializedName("extra")
    val extraData: String = "",
    @Expose
    @SerializedName("valid_time")
    val validTime: Long = 0L
) {
    fun needsUpdate(): Boolean = isNeedUpdate.toIntOrNull() == ResultCode.UPGRADE_NEED_UPDATE

    fun checkIsForceUpdate(): Boolean = ResultCode.UPGRADE_FORCE_UPDATE == isForceUpdate
}
