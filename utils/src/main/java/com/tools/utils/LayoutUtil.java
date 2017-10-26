package com.tools.utils;

import android.app.Activity;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.graphics.BitmapFactory;
import android.graphics.Point;
import android.view.Display;
import android.view.View;
import android.view.ViewGroup;

import java.lang.reflect.Field;

public final class LayoutUtil {
	public LayoutUtil() {
	}

	public static int GetPixelByDIP(Context context, float dp) {
		return (int) (context.getResources().getDisplayMetrics().density * dp + 0.5F);
	}

	public static int GetPixelBySP(Context context, int sp) {
		return (int) (context.getResources().getDisplayMetrics().scaledDensity * (float) sp);
	}

	public static void unLockScreenRotation(Activity activity) {
		activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR);
	}

	public static void setScreenRotation(Activity activity, boolean isLand) {
		if (isLand) {
			activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
		} else {
			activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
		}

	}

	@SuppressWarnings("deprecation")
	public static void lockScreenRotaion(Activity activity) {
		Display display = activity.getWindowManager().getDefaultDisplay();
		activity.setRequestedOrientation(display.getWidth() > display.getHeight() ? ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
				: ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
	}

	public static int getStatusBarHeight(Context context) {
		try {
			Class c = Class.forName("com.android.internal.R$dimen");
			Object obj = c.newInstance();
			Field field = c.getField("status_bar_height");
			int x = Integer.parseInt(field.get(obj).toString());
			return context.getResources().getDimensionPixelSize(x);
		} catch (Exception e) {
			LogUtils.e("get status bar height fail", e);
			return -1;
		}
	}

	public static void setViewHeight(View view, int height) {
		ViewGroup.LayoutParams params = view.getLayoutParams();
		if (params == null) {
			params = new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height);
		} else {
			params.height = height;
		}
		view.setLayoutParams(params);
	}

	public static int getScreenHeight(Context context) {
		return context == null ? 1024 : context.getResources().getDisplayMetrics().heightPixels;
	}

	public static int getScreenWidth(Context context) {
		return context == null ? 720 : context.getResources().getDisplayMetrics().widthPixels;
	}

	public static int adjustHeight(String path, int width, int height, int toWidth) {
		int index = path.indexOf("file://");
		if ((width == 0 || height == 0) && index >= 0) {
			Point point = getPhotoWidthAndHeight(path.substring(index + 7));
			width = point.x;
			height = point.y;
		}

		if (width == 0) {
			return 0;
		}
		return (int) ((float) toWidth / width * height);
	}

	public static Point getPhotoWidthAndHeight(String path) {
		BitmapFactory.Options options = new BitmapFactory.Options();
		options.inJustDecodeBounds = true;
		BitmapFactory.decodeFile(path, options);

		return new Point(options.outWidth, options.outHeight);
	}

}
