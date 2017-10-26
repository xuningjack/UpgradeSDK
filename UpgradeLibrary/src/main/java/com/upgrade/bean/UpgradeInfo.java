package com.upgrade.bean;

import com.google.gson.annotations.Expose;
import com.google.gson.annotations.SerializedName;
import com.upgrade.ResultCode;

public class UpgradeInfo {
    @Expose
    @SerializedName("is_need_update")
    private String isNeedUpdate;
    @Expose
    @SerializedName("version_name")
    private String newVersionName;
    @Expose
    @SerializedName("is_force_update")
    private String isForceUpdate;
    @Expose
    @SerializedName("description")
    private String description;
    @Expose
    @SerializedName("apk_url")
    private String newVersionApkUrl;
    @Expose
    @SerializedName("patch_url")
    private String newVersionPatchUrl;
    @Expose
    @SerializedName("extra")
    private String extraData;
    @Expose
    @SerializedName("valid_time")
    private long validTime;

    public String getNeedUpdate() {
        return isNeedUpdate;
    }

    public void setNeedUpdate(String needUpdate) {
        isNeedUpdate = needUpdate;
    }

    public String getNewVersionName() {
        return newVersionName;
    }

    public void setNewVersionName(String newVersionName) {
        this.newVersionName = newVersionName;
    }

    public String getForceUpdate() {
        return isForceUpdate;
    }

    public void setForceUpdate(String forceUpdate) {
        isForceUpdate = forceUpdate;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getNewVersionApkUrl() {
        return newVersionApkUrl;
    }

    public void setNewVersionApkUrl(String newVersionApkUrl) {
        this.newVersionApkUrl = newVersionApkUrl;
    }

    public String getExtraData() {
        return extraData;
    }

    public void setExtraData(String extraData) {
        this.extraData = extraData;
    }

    public String getNewVersionPatchUrl() {
        return newVersionPatchUrl;
    }

    public void setNewVersionPatchUrl(String newVersionPatchUrl) {
        this.newVersionPatchUrl = newVersionPatchUrl;
    }

    public long getValidTime() {
        return validTime;
    }

    public void setValidTime(long validTime) {
        this.validTime = validTime;
    }

    public boolean checkIsForceUpdate() {
        return ResultCode.UPGRADE_FORCE_UPDATE.equals(isForceUpdate);
    }
}
