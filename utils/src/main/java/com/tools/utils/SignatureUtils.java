package com.tools.utils;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.text.TextUtils;

import java.util.Iterator;
import java.util.List;

public class SignatureUtils {

	/**
	 * 获得签名信息
	 * 
	 * @param context
	 * @param pName
	 * @return
	 */
	public static String getSign(Context context, String pName) {
		PackageManager pm = context.getPackageManager();
		List<PackageInfo> apps = pm.getInstalledPackages(PackageManager.GET_SIGNATURES);
		Iterator<PackageInfo> iterator = apps.iterator();
		while (iterator.hasNext()) {
			PackageInfo packageinfo = iterator.next();
			String packageName = packageinfo.packageName;
			if (TextUtils.equals(packageName, pName)) {
				return packageinfo.signatures[0].toCharsString();
			}
		}
		return null;
	}
}