package com.upgrade;

import android.content.Context;
import android.os.Environment;

import java.io.File;

public class Constants {
	//LOG_TAG
	public static final String LOG_TAG = "UpgradeHelper";

	//FILE_DIR
	public static final String PATCH_DIR_NAME = "patch";
	public static final String APK_DIR_NAME = "apk";
	public static final String APK_SUFFIX_NAME = ".apk";
	public static final String PATCH_SUFFIX_NAME = ".patch";
	public static final String PATH = Environment.getExternalStorageDirectory() + File.separator;

	public static String getNewApkPath(String packageName, String latestVersionName) {
	   return PATH + packageName + File.separator + APK_DIR_NAME + File.separator + latestVersionName + APK_SUFFIX_NAME;
	}

	public static String getUpdatePatchPath(String packageName, String latestVersionName) {
		return PATH + packageName + File.separator + PATCH_DIR_NAME + File.separator + latestVersionName + PATCH_SUFFIX_NAME;
	}

	//SHARED_PREFERENCES
	public static final String PREFERENCE_UPGRADE_INFO = "cache_upgrade_info";
	public static final String UPGRADE_NEED_UPDATE = "upgrade_need_update";
	public static final String UPGRADE_NEW_VERSION_NAME = "upgrade_new_version_name";
	public static final String UPGRADE_FORCE_UPDATE = "upgrade_force_update";
	public static final String UPGRADE_DESCRIPTION = "upgrade_description";
	public static final String UPGRADE_NEW_VERSION_APK_URL = "upgrade_apk_url";
	public static final String UPGRADE_NEW_VERSION_PATCH_URL = "upgrade_patch_url";
	public static final String UPGRADE_EXTRA_DATA = "upgrade_extra_data";
	public static final String UPGRADE_EXTRA_IS_PATCH = "upgrade_is_patch";

	//STRING_RES
	public static int getResId(Context context, String name, String type) {
		return context.getResources().getIdentifier(name, type, context.getPackageName());
	}

	public static String getResString(Context context, String name) {
		return context.getResources().getString(getResId(context, name, "string"));
	}
}
