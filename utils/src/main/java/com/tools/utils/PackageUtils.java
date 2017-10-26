package com.tools.utils;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.text.TextUtils;

import java.util.List;

public class PackageUtils {
    private static boolean DEBUG = false;

    private static final String TAG = "PackageUtils";
    /**
     * 签名包的md5值
     */
    public static String sSignMd5Release = "2cb79255dd7ee2f1e591fcc53097ee4f";

    /**
     * 判断是否重新打包
     *
     * @return true 重新打包过 ； false 没有
     */
    public static boolean isRePackage(Context context) {
        boolean result = false;
        String packageName = "com.wanmei.app.picisx";
        String signature = SignatureUtils.getSign(context, packageName); // 获得签名信息
        String md5Signature = EncryptUtil.md5(signature);
        LogUtils.d(TAG, "signature---->" + signature);
        LogUtils.d(TAG, "md5Signature---->" + md5Signature);
        if (!DEBUG && !TextUtils.equals(md5Signature, sSignMd5Release)) { // 判断是否是debug或release版的签名
            result = true;
        }

        return result;
    }

    public static void setDebug(boolean debug) {
        DEBUG = debug;
    }

    public static boolean isIntentAvailable(Context context, String action) {
        final PackageManager packageManager = context.getPackageManager();
        final Intent intent = new Intent(action);
        List<ResolveInfo> list = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY);
        return list.size() > 0;
    }

    public static String getAppVersionName(Context context) {
        PackageInfo pkg;
        try {
            pkg = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            String versionName = pkg.versionName;
            return versionName;
        } catch (PackageManager.NameNotFoundException e) {
            LogUtils.e("getVersion", e);
            return null;
        }
    }

    /**
     * 获取友盟渠道名
     *
     * @param ctx
     * @return 如果没有获取成功，那么返回值为空
     */
    public static String getChannelName(Context ctx) {
        return getAppMetaData(ctx, "UMENG_CHANNEL");
    }


    /**
     * 获取application中指定的meta-data
     *
     * @return 如果没有获取成功(没有对应值，或者异常)，则返回值为空
     */
    public static String getAppMetaData(Context ctx, String key) {
        if (ctx == null || TextUtils.isEmpty(key)) {
            return null;
        }
        String resultData = null;
        try {
            PackageManager packageManager = ctx.getPackageManager();
            if (packageManager != null) {
                ApplicationInfo applicationInfo = packageManager.getApplicationInfo(ctx.getPackageName(), PackageManager.GET_META_DATA);
                if (applicationInfo != null) {
                    if (applicationInfo.metaData != null) {
                        resultData = applicationInfo.metaData.get(key) + "";
                    }
                }

            }
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
        }

        return resultData;
    }
}