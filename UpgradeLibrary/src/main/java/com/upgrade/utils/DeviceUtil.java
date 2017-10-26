package com.upgrade.utils;

import android.app.ActivityManager;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.text.TextUtils;

import java.io.*;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.security.SecureRandom;

public final class DeviceUtil {
	/**
	 * 获取IMEI．
	 *
	 * @param context
	 * @return
	 */
	public static String getDeviceId(Context context) {
		TelephonyManager telephonyManager = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
		String deviceId = telephonyManager.getDeviceId();
		return TextUtils.isEmpty(deviceId) || deviceId.equals("000000000000000") || deviceId.equals("0") ? ""
		  : deviceId.toLowerCase();
	}

	/**
	 * 获取IMSI．
	 *
	 * @param context
	 * @return
	 */
	public static String getSubscriberId(Context context) {
		TelephonyManager telephonyManager = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
		String subscriberId = telephonyManager.getSubscriberId();
		return TextUtils.isEmpty(subscriberId) || subscriberId.equals("000000000000000") || subscriberId.equals("0") ? ""
		  : subscriberId.toLowerCase();
	}

	/**
	 * 获取设备序列号.
	 *
	 * @return
	 */
	public static String getSerialNo() {
		if (Build.VERSION.SDK_INT < 9)
			return "";
		try {
			Class<?> clazz = Class.forName("android.os.SystemProperties");
			Method get = clazz.getMethod("get", String.class, String.class);
			String serialNo = (String) (get.invoke(clazz, "ro.serialno", ""));
			return TextUtils.isEmpty(serialNo) ? "" : serialNo.toLowerCase();
		} catch (Exception ignored) {
			return "";
		}
	}

	/**
	 * 获取Mac.
	 *
	 * @param context
	 * @return
	 */
	public static String getMac(Context context) {
		WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
		if (wifiManager == null) {
			return "";
		} else {
			WifiInfo wifiInfo = wifiManager.getConnectionInfo();
			String mac = wifiInfo.getMacAddress();
			if (TextUtils.isEmpty(mac)) {
				return "";
			} else {
				mac = mac.replace(":", "");
			}
			return TextUtils.isEmpty(mac) ? "" : mac.toUpperCase();
		}
	}

	public static class WiFiProperty {
		public String ssid = "";
		public String bssid = "";
	}

	public static WiFiProperty getWiFiProperty(Context context) {
		WifiManager wifiManager = (WifiManager) context.getSystemService(context.WIFI_SERVICE);
		WiFiProperty wifiProperty = new WiFiProperty();
		if (wifiManager != null) {
			WifiInfo wifiInfo = wifiManager.getConnectionInfo();
			if (wifiInfo != null) {
				wifiProperty.ssid = wifiInfo.getSSID();
				String bssid = wifiInfo.getBSSID();
				if (!TextUtils.isEmpty(bssid)) {
					bssid = bssid.replace(":", "");
				}
				wifiProperty.bssid = TextUtils.isEmpty(bssid) ? "" : bssid.toUpperCase();
			}
		}
		return wifiProperty;
	}

	/**
	 * 获取AndroidID.
	 *
	 * @param context
	 * @return
	 */
	public static String getAndroidId(Context context) {
		String androidId = Settings.Secure.getString(context.getContentResolver(), Settings.Secure.ANDROID_ID);
		if (androidId == null || androidId.equals("9774d56d682e549c") || androidId.length() < 15) {
			// if ANDROID_ID is null, or it's equals to the GalaxyTab generic
			// ANDROID_ID or bad, generates a new one
			final SecureRandom random = new SecureRandom();
			androidId = new BigInteger(64, random).toString(16);
		}
		return androidId;
	}

	/**
	 * return DeviceCarrier.
	 *
	 * @param context
	 * @return
	 */
	public static String getDeviceCarrier(Context context) {
		TelephonyManager telephonyManager = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
		if (telephonyManager.getSimOperator().equals("46000") || telephonyManager.getSimOperator().equals("46002")
		  || telephonyManager.getSimOperator().equals("46007")) {
			// return "中国移动";
			return "cm";
		} else if (telephonyManager.getSimOperator().equals("46001")) {
			// return "中国联通";
			return "cu";
		} else if (telephonyManager.getSimOperator().equals("46003")) {
			// return "中国电信";
			return "ct";
		} else {
			return "other";
		}
	}

	/**
	 * return phone number.
	 *
	 * @param context
	 * @return
	 */
	public static String getPhoneNum(Context context) {
		TelephonyManager telephonyManager = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
		String phoneNum = telephonyManager.getLine1Number();
		if (!TextUtils.isEmpty(phoneNum) && phoneNum.length() >= 11) {
			return phoneNum.substring(phoneNum.length() - 11);
		}
		return null;
	}

	/**
	 * 获取系统内存大小.
	 * <p/>
	 * MemTotal:        1878788 kB
	 * MemFree:           65668 kB
	 * Buffers:          236020 kB
	 * Cached:           720956 kB
	 * SwapCached:            0 kB
	 * Active:          1067408 kB
	 * Inactive:         447928 kB
	 * Active(anon):     559472 kB
	 * Inactive(anon):     1280 kB
	 * Active(file):     507936 kB
	 * Inactive(file):   446648 kB
	 * Unevictable:         960 kB
	 * Mlocked:               0 kB
	 * HighTotal:       1286140 kB
	 * HighFree:          19240 kB
	 * LowTotal:         592648 kB
	 * LowFree:           46428 kB
	 * SwapTotal:             0 kB
	 * SwapFree:              0 kB
	 * Dirty:                32 kB
	 * Writeback:             0 kB
	 * AnonPages:        559360 kB
	 * Mapped:           174272 kB
	 *
	 * @param context
	 * @return
	 */
	public static long getSystemTotalMemory(Context context) {
		long result = 0;

		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN) {
			ActivityManager activityManager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
			ActivityManager.MemoryInfo memoryInfo = new ActivityManager.MemoryInfo();
			activityManager.getMemoryInfo(memoryInfo);
			result = memoryInfo.totalMem;
		} else {
			try {
				BufferedReader bufferedReader = new BufferedReader(new FileReader("/proc/meminfo"));
				String[] params = bufferedReader.readLine().split("\\s+");
				result = Integer.valueOf(params[1]).intValue() * 1024;
				bufferedReader.close();
			} catch (FileNotFoundException e) {
				e.printStackTrace();
			} catch (IOException e) {
				e.printStackTrace();
			}
		}
		return result;
	}

	/**
	 * 获取系统可用内存大小.
	 *
	 * @param context
	 * @return
	 */
	public static long getSystemAvailableMemory(Context context) {
		ActivityManager activityManager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
		ActivityManager.MemoryInfo memoryInfo = new ActivityManager.MemoryInfo();
		activityManager.getMemoryInfo(memoryInfo);
		return memoryInfo.availMem;
	}

	/**
	 * 生成设备唯一标识
	 *
	 * @param context
	 * @return
	 */
	public static String getUniqueId(Context context) {
		return Md5Util.md5(getAndroidId(context) + getDeviceId(context) + getMac(context));
	}

	public static long getFreeSystemStorage() {
		File path = Environment.getRootDirectory();
		StatFs stat = new StatFs(path.getPath());
		long free_memory; // return value is in bytes
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
			free_memory = stat.getAvailableBytes();// =
			// stat.getAvailableBlocksLong()
			// *
			// stat.getBlockSizeLong();
		} else {
			free_memory = stat.getAvailableBlocks() * (long) stat.getBlockSize();
		}
		return free_memory;
	}

	public static long getTotalSystemStorage() {
		File path = Environment.getRootDirectory();
		StatFs stat = new StatFs(path.getPath());
		long free_memory; // return value is in bytes
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
			free_memory = stat.getTotalBytes();// = stat.getBlockCountLong() *
			// stat.getBlockSizeLong();
		} else {
			free_memory = stat.getBlockCount() * (long) stat.getBlockSize();
		}
		return free_memory;
	}

	public static long getFreeAppDataStorage() {
		File path = Environment.getDataDirectory();
		StatFs stat = new StatFs(path.getPath());
		long free_memory; // return value is in bytes
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
			free_memory = stat.getAvailableBytes();// =
			// stat.getAvailableBlocksLong()
			// *
			// stat.getBlockSizeLong();
		} else {
			free_memory = stat.getAvailableBlocks() * (long) stat.getBlockSize();
		}
		return free_memory;
	}

	public static long getTotalAppDataStorage() {
		File path = Environment.getDataDirectory();
		StatFs stat = new StatFs(path.getPath());
		long free_memory; // return value is in bytes
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
			free_memory = stat.getTotalBytes();// = stat.getBlockCountLong() *
			// stat.getBlockSizeLong();
		} else {
			free_memory = stat.getBlockCount() * (long) stat.getBlockSize();
		}
		return free_memory;
	}

	// SD CARD
	public static long getFreeSdCardStorage() {
		if (Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())) {
			File path = Environment.getExternalStorageDirectory();
			StatFs stat = new StatFs(path.getPath());
			long free_memory; // return value is in bytes
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
				free_memory = stat.getAvailableBytes();// =
				// stat.getAvailableBlocksLong()
				// *
				// stat.getBlockSizeLong();
			} else {
				free_memory = stat.getAvailableBlocks() * (long) stat.getBlockSize();
			}
			return free_memory;
		} else {
			return 0;
		}
	}

	public static long getTotalSdCardStorage() {
		if (Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())) {
			File path = Environment.getExternalStorageDirectory();
			StatFs stat = new StatFs(path.getPath());
			long free_memory; // return value is in bytes
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
				free_memory = stat.getTotalBytes();// = stat.getBlockCountLong()
				// *
				// stat.getBlockSizeLong();
			} else {
				free_memory = stat.getBlockCount() * (long) stat.getBlockSize();
			}
			return free_memory;
		} else {
			return 0;
		}
	}

	public static String getDeviceName() {
		try {
			BluetoothAdapter myDevice = BluetoothAdapter.getDefaultAdapter();
			String deviceName = myDevice.getName();
			return deviceName == null ? "" : deviceName;
		} catch (Exception e) {
			return "";
		}
	}
}