package com.upgrade.utils;

import android.content.Context;
import android.database.Cursor;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.PowerManager;
import android.widget.Toast;
import com.tools.utils.LogUtils;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Enumeration;

public final class NetworkUtil {
	private static NetworkUtil INSTANCE;
	private static final String WIFILOCK_NAME = "WIFILOCK";
	private static final String WAKELOCK_NAME = "WAKELOCK";

	private static Context CONTEXT;
	private ConnectivityManager mConnectivityManager;

	private volatile WifiManager.WifiLock mWifiLock;
	private volatile PowerManager.WakeLock mWakeLock;
	private volatile boolean mIsOpen;

	private NetworkUtil() {
	}

	public synchronized static NetworkUtil getInstance(Context context) {
		if (context == null) {
			throw new NullPointerException();
		}
		CONTEXT = context.getApplicationContext();
		if (INSTANCE == null) {
			INSTANCE = new NetworkUtil();
		}
		return INSTANCE;
	}

	private void init() {
		if (mConnectivityManager == null) {
			mConnectivityManager = (ConnectivityManager) CONTEXT.getSystemService(Context.CONNECTIVITY_SERVICE);
		}
	}

	/**
	 * Return -1 when there is no network available
	 *
	 * @return ConnectivityManager.TYPE_* or -1
	 */
	public int getNetworkType() {
		init();
		NetworkInfo networkInfo = mConnectivityManager.getActiveNetworkInfo();
		return (networkInfo == null || !networkInfo.isConnected()) ? -1 : networkInfo.getType();
	}

	/**
	 * Return WifiIp or no Wifi.
	 *
	 * @param context
	 * @return
	 */
	public static String getWifiIp(Context context) {
		WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
		if (wifiManager == null || wifiManager.getConnectionInfo() == null) {
			return "no wifi";
		}
		return intToIp(wifiManager.getConnectionInfo().getIpAddress());
	}

	private static String intToIp(int i) {
		return (i & 0xFF) + "." + ((i >> 8) & 0xFF) + "." + ((i >> 16) & 0xFF) + "." + (i >> 24 & 0xFF);
	}

	/**
	 * Return LocalIpAddress or null.
	 *
	 * @return
	 */
	public static String getLocalIpAddress() {
		try {
			for (Enumeration<NetworkInterface> enumeration = NetworkInterface.getNetworkInterfaces(); enumeration
			  .hasMoreElements(); ) {
				NetworkInterface networkInterface = enumeration.nextElement();
				for (Enumeration<InetAddress> enumIpAddr = networkInterface.getInetAddresses(); enumIpAddr
				  .hasMoreElements(); ) {
					InetAddress inetAddress = enumIpAddr.nextElement();
					if (!inetAddress.isLoopbackAddress()) {
						return inetAddress.getHostAddress().toString();
					}
				}
			}
		} catch (SocketException socketException) {
			LogUtils.e("WifiPreference IpAddress", socketException.toString());
		}
		return null;
	}

/*	*//**
	 * @return true:3g
	 * false:2g
	 *//*
	public boolean is3G() {
		init();
		NetworkInfo networkInfo = mConnectivityManager.getActiveNetworkInfo();
		int subType = networkInfo.getSubtype();
		switch (subType) {
		case TelephonyManager.NETWORK_TYPE_1xRTT:
			return false; // ~ 50-100 kbps
		case TelephonyManager.NETWORK_TYPE_CDMA:// 电信2G
			return false; // ~ 14-64 kbps
		case TelephonyManager.NETWORK_TYPE_EDGE:// 移动2G
			return false; // ~ 50-100 kbps
		case TelephonyManager.NETWORK_TYPE_EVDO_0:// 电信3G
			return true; // ~ 400-1000 kbps
		case TelephonyManager.NETWORK_TYPE_EVDO_A:// 电信3G
			return true; // ~ 600-1400 kbps
		case TelephonyManager.NETWORK_TYPE_GPRS:// 联通2G
			return false; // ~ 100 kbps
		case TelephonyManager.NETWORK_TYPE_HSDPA:// 联通3G
			return true; // ~ 2-14 Mbps
		case TelephonyManager.NETWORK_TYPE_HSPA:
			return true; // ~ 700-1700 kbps
		case TelephonyManager.NETWORK_TYPE_HSUPA:
			return true; // ~ 1-23 Mbps
		case TelephonyManager.NETWORK_TYPE_UMTS:// 联通3G
			return true; // ~ 400-7000 kbps
		case TelephonyManager.NETWORK_TYPE_EHRPD:
			return true; // ~ 1-2 Mbps
		case TelephonyManager.NETWORK_TYPE_EVDO_B:
			return true; // ~ 5 Mbps
		case TelephonyManager.NETWORK_TYPE_HSPAP:
			return true; // ~ 10-20 Mbps
		case TelephonyManager.NETWORK_TYPE_IDEN:
			return false; // ~25 kbps
		case TelephonyManager.NETWORK_TYPE_LTE:
			return true; // ~ 10+ Mbps
		case TelephonyManager.NETWORK_TYPE_UNKNOWN:
			return false;
		default:
			return false;
		}
	}
*/
	public boolean checkNetworkState() {
		return checkNetworkState(true);
	}

	public boolean checkNetworkState(boolean isShowAlert) {
		init();
		if (mConnectivityManager != null && mConnectivityManager.getActiveNetworkInfo() != null
		  && mConnectivityManager.getActiveNetworkInfo().isAvailable()) {
			return true;
		}
		if (isShowAlert) {
			Toast.makeText(CONTEXT, "请检查网络连接！", Toast.LENGTH_LONG).show();
		}
		return false;
	}

	/**
	 * Return null if there is no proxy specified in apn settings or current connection is not mobile connection.
	 *
	 * @return InetSocketAddress or null
	 */
	public InetSocketAddress getAPNProxy() {
		if (getNetworkType() == ConnectivityManager.TYPE_MOBILE) {
			final Uri uri = Uri.parse("content://telephony/carriers/preferapn");
			final Cursor cursor = CONTEXT.getContentResolver().query(uri, null, null, null, null);
			if (cursor != null && cursor.moveToFirst()) {
				final String address = cursor.getString(cursor.getColumnIndex("proxy"));
				final String port = cursor.getString(cursor.getColumnIndex("port"));
				if (address != null && address.trim().length() > 0)
					return new InetSocketAddress(address, Integer.getInteger(port, 80));
			}
			if (cursor != null) {
				cursor.close();
			}
		}
		return null;
	}

	/**
	 * 外部方法,处理WIFI情况下,锁屏问题.
	 */
	public synchronized void setWifiPowerLock(boolean isOpen) {
		mIsOpen = isOpen;
	}

	public synchronized void acquireWifiPowerLock() {
		if (mIsOpen) {
			acquireWifiLock(false);
			acquireWakeLock(false);
		}
	}

	public synchronized void releaseWifiPowerLock() {
		if (mIsOpen) {
			releaseWifiLock();
			releaseWakeLock();
		}
	}

	/**
	 * 内部方法,处理WIFI情况下,锁屏问题.
	 *
	 * @param refCount
	 */
	private void acquireWifiLock(boolean refCount) {
		if (mWifiLock == null) {
			final WifiManager wifiManager = (WifiManager) CONTEXT.getSystemService(Context.WIFI_SERVICE);
			mWifiLock = wifiManager.createWifiLock(WIFILOCK_NAME);
			mWifiLock.setReferenceCounted(refCount);
		}
		mWifiLock.acquire();
	}

	private void releaseWifiLock() {
		if (mWifiLock != null && mWifiLock.isHeld()) {
			mWifiLock.release();
			mWifiLock = null;
		}
	}

	private void acquireWakeLock(boolean refCount) {
		if (mWakeLock == null) {
			final PowerManager powerManager = (PowerManager) CONTEXT.getSystemService(Context.POWER_SERVICE);
			mWakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKELOCK_NAME);
			mWakeLock.setReferenceCounted(refCount);
		}
		mWakeLock.acquire();
	}

	private void releaseWakeLock() {
		if (mWakeLock != null && mWakeLock.isHeld()) {
			mWakeLock.release();
			mWakeLock = null;
		}
	}
}