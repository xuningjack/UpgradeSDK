package com.tools.utils;

import android.annotation.TargetApi;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.support.annotation.DrawableRes;
import android.support.annotation.RawRes;

import java.io.InputStream;

public class ResourceUtil {
	public static final String UTF_8 = "UTF-8";

	public static String getFromRaw(Context context, @RawRes int rawId) {
		String result = "";
		InputStream in = null;
		try {
			in = context.getResources().openRawResource(rawId);
			result = IOUtils.toString(in, UTF_8);
		} catch (Exception e) {
			LogUtils.e("getFromRaw", e);
		} finally {
			IOUtils.closeQuietly(in);
		}
		return result;
	}

	public static String getFromAssets(Context context, String fileName) {
		String result = "";
		InputStream in = null;
		try {
			in = context.getResources().getAssets().open(fileName);
			result = IOUtils.toString(in, UTF_8);
		} catch (Exception e) {
			LogUtils.e("getFromAssets", e);
		} finally {
			IOUtils.closeQuietly(in);
		}
		return result;
	}

	@TargetApi(21)
	public static Drawable getDrawable(Context context, @DrawableRes int resId) {
		if (OsVersionUtils.hasLollipop()) {
			return context.getDrawable(resId);
		} else {
			return context.getResources().getDrawable(resId);
		}
	}
}
