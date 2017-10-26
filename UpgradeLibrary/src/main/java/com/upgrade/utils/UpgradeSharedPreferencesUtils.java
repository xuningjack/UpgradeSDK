package com.upgrade.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.text.TextUtils;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.pwrd.upgrade.Upgrade;
import com.upgrade.Constants;
import com.upgrade.ResultCode;
import com.upgrade.bean.UpgradeInfo;

import java.lang.reflect.Type;

public class UpgradeSharedPreferencesUtils {

    public static void setUpgradeInfo(Context context, UpgradeInfo upgradeInfo) {
        SharedPreferences sharedPreferences = context.getApplicationContext().getSharedPreferences(Constants.PREFERENCE_UPGRADE_INFO, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(Constants.UPGRADE_NEED_UPDATE, upgradeInfo.getNeedUpdate());
        editor.putString(Constants.UPGRADE_NEW_VERSION_NAME, upgradeInfo.getNewVersionName());
        editor.putString(Constants.UPGRADE_DESCRIPTION, upgradeInfo.getDescription());
        editor.putString(Constants.UPGRADE_NEW_VERSION_APK_URL, upgradeInfo.getNewVersionApkUrl());
        editor.putString(Constants.UPGRADE_NEW_VERSION_PATCH_URL, upgradeInfo.getNewVersionPatchUrl());
        editor.putString(Constants.UPGRADE_EXTRA_DATA, upgradeInfo.getExtraData());

        boolean isForceUpdate = isForceUpdate(context, ResultCode.UPGRADE_FORCE_UPDATE.equals(upgradeInfo.getForceUpdate()), upgradeInfo.getExtraData());
        upgradeInfo.setForceUpdate(isForceUpdate ? ResultCode.UPGRADE_FORCE_UPDATE : ResultCode.UPGRADE_NO_FORCE_UPDATE);
        editor.putBoolean(Constants.UPGRADE_FORCE_UPDATE, isForceUpdate);
        editor.apply();
    }

    private static boolean isForceUpdate(Context context, boolean isForceUpdate, String extraData) {
        if (!isForceUpdate && !TextUtils.isEmpty(extraData)) {
            Upgrade upgrade = fromJsonSimple(extraData, new TypeToken<Upgrade>() {
            }.getType());
            if (upgrade != null) {
                int minCode = upgrade.getMinCode();
                String badCode = upgrade.getBadCode();
                int versionCode = getVersionCode(context);
                if (versionCode < minCode) {
                    isForceUpdate = true;
                } else if (!TextUtils.isEmpty(badCode)) {
                    String[] codes = badCode.split(",");
                    for (String code : codes) {
                        if (String.valueOf(versionCode).equals(code)) {
                            isForceUpdate = true;
                            break;
                        }
                    }
                }
            }
        }
        return isForceUpdate;
    }

    private static <T> T fromJsonSimple(String content, Type type) {
        T result = null;
        if (!TextUtils.isEmpty(content)) {
            try {
                Gson gson = new GsonBuilder().excludeFieldsWithoutExposeAnnotation().create();
                result = gson.fromJson(content, type);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        return result;
    }

    private static int getVersionCode(Context context) {
        try {
            PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return pi.versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            return 0;
        }
    }

    public static UpgradeInfo getUpgradeInfo(Context context) {
        SharedPreferences sharedPreferences = context.getApplicationContext().getSharedPreferences(Constants.PREFERENCE_UPGRADE_INFO, Context.MODE_PRIVATE);
        if (sharedPreferences.contains(Constants.UPGRADE_NEW_VERSION_NAME)) {
            UpgradeInfo upgradeInfo = new UpgradeInfo();
            upgradeInfo.setNeedUpdate(sharedPreferences.getString(Constants.UPGRADE_NEED_UPDATE, String.valueOf(ResultCode.UPGRADE_NO_NEED_UPDATE)));
            upgradeInfo.setNewVersionName(sharedPreferences.getString(Constants.UPGRADE_NEW_VERSION_NAME, ""));
            upgradeInfo.setForceUpdate(sharedPreferences.getBoolean(Constants.UPGRADE_FORCE_UPDATE, false) ? ResultCode.UPGRADE_FORCE_UPDATE : ResultCode.UPGRADE_NO_FORCE_UPDATE);
            upgradeInfo.setDescription(sharedPreferences.getString(Constants.UPGRADE_DESCRIPTION, ""));
            upgradeInfo.setNewVersionApkUrl(sharedPreferences.getString(Constants.UPGRADE_NEW_VERSION_APK_URL, ""));
            upgradeInfo.setNewVersionPatchUrl(sharedPreferences.getString(Constants.UPGRADE_NEW_VERSION_PATCH_URL, ""));
            upgradeInfo.setExtraData(sharedPreferences.getString(Constants.UPGRADE_EXTRA_DATA, ""));
            return upgradeInfo;
        }
        return null;
    }

    public static boolean getIsPatchUpdate(Context context) {
        SharedPreferences sharedPreferences = context.getApplicationContext().getSharedPreferences(Constants.PREFERENCE_UPGRADE_INFO, Context.MODE_PRIVATE);
        return sharedPreferences.getBoolean(Constants.UPGRADE_EXTRA_IS_PATCH, true);
    }

    public static void setIsPatchUpdate(Context context, boolean isPatch) {
        SharedPreferences sharedPreferences = context.getApplicationContext().getSharedPreferences(Constants.PREFERENCE_UPGRADE_INFO, Context.MODE_PRIVATE);
        sharedPreferences.edit().putBoolean(Constants.UPGRADE_EXTRA_IS_PATCH, isPatch).apply();
    }
}
