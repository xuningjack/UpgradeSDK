package com.tools.utils;

import android.content.Context;
import android.database.Cursor;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.PowerManager;
import android.text.TextUtils;

import java.io.UnsupportedEncodingException;
import java.net.InetSocketAddress;
import java.net.URLEncoder;
import java.util.Iterator;
import java.util.Map;

public class NetworkUtil {
    private final Context mContext;
    private static volatile NetworkUtil INSTANCE;
    private volatile WifiManager.WifiLock mWifiLock;
    private volatile PowerManager.WakeLock mWakeLock;

    private NetworkUtil(Context context) {
        this.mContext = context.getApplicationContext();
    }

    public static NetworkUtil getInstance(Context context) {
        if (context == null) {
            throw new NullPointerException();
        } else {
            if (INSTANCE == null) {
                synchronized (NetworkUtil.class) {
                    if (INSTANCE == null) {
                        INSTANCE = new NetworkUtil(context);
                    }
                }
            }

            return INSTANCE;
        }
    }

    public boolean checkNetworkState() {
        final ConnectivityManager manager = (ConnectivityManager) mContext
                .getSystemService(Context.CONNECTIVITY_SERVICE);

        if (manager != null && manager.getActiveNetworkInfo() != null
                && manager.getActiveNetworkInfo().isAvailable()) {
            return true;
        }

        return false;
    }

    public int getNetworkType() {
        final ConnectivityManager manager = (ConnectivityManager) mContext
                .getSystemService(Context.CONNECTIVITY_SERVICE);

        int result = -1;
        final NetworkInfo wifi = manager.getNetworkInfo(ConnectivityManager.TYPE_WIFI);
        final NetworkInfo mobile = manager.getNetworkInfo(ConnectivityManager.TYPE_MOBILE);
        final NetworkInfo ethernet = manager.getNetworkInfo(ConnectivityManager.TYPE_ETHERNET);

        if (wifi != null && wifi.isConnected()) {
            result = ConnectivityManager.TYPE_WIFI;
        } else if (mobile != null && mobile.isConnected()) {
            result = ConnectivityManager.TYPE_MOBILE;
        } else if (ethernet != null && ethernet.isConnected()) {
            result = ConnectivityManager.TYPE_ETHERNET;
        }

        return result;
    }

    public boolean isWifi() {
        return getNetworkType() == ConnectivityManager.TYPE_WIFI;
    }

    public boolean isMobile() {
        return getNetworkType() == ConnectivityManager.TYPE_MOBILE;
    }

    public boolean isNetworkOK() {
        return this.getNetworkType() != -1;
    }

    public InetSocketAddress getAPNProxy() {
        if (this.getNetworkType() == 0) {
            Uri uri = Uri.parse("content://telephony/carriers/preferapn");
            Cursor cursor = this.mContext.getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                String address = cursor.getString(cursor.getColumnIndex("proxy"));
                String port = cursor.getString(cursor.getColumnIndex("port"));
                if (address != null && address.trim().length() > 0) {
                    return new InetSocketAddress(address, Integer.getInteger(port, 80).intValue());
                }
            }

            if (cursor != null) {
                cursor.close();
            }
        }

        return null;
    }

    public void acquireWakeLock() {
        this.acquireWakeLock(true);
    }

    public void acquireWakeLock(boolean isReferenceCounted) {
        synchronized (this) {
            if (this.mWakeLock == null) {
                WifiManager wifiManager = (WifiManager) this.mContext.getSystemService(Context.WIFI_SERVICE);
                this.mWifiLock = wifiManager.createWifiLock("wifiLock");
                PowerManager powerManager = (PowerManager) this.mContext.getSystemService(Context.POWER_SERVICE);
                this.mWakeLock = powerManager.newWakeLock(1, "wakelock");
            }
        }

        this.mWifiLock.setReferenceCounted(isReferenceCounted);
        this.mWakeLock.setReferenceCounted(isReferenceCounted);
        this.mWifiLock.acquire();
        this.mWakeLock.acquire();
    }

    public void releaseWakeLock() {
        if (this.mWifiLock != null) {
            this.mWifiLock.release();
        }

        if (this.mWakeLock != null) {
            this.mWakeLock.release();
        }
    }

    public static String getRFC1738String(String urlStr) {
        try {
            urlStr = URLEncoder.encode(urlStr, "utf-8");
        } catch (UnsupportedEncodingException e) {
            LogUtils.e("getEncodeString", e);
        }
        return urlStr;
    }

    public static String getRFC1738Params(Map<String, String> params, String paramsEncoding) {
        return getEncodedParameters(params, paramsEncoding);
    }

    public static String getEncodedParameters(Map<String, String> params, String paramsEncoding) {
        if (params != null && !params.isEmpty()) {
            StringBuilder encodedParams = new StringBuilder();

            try {
                Iterator ite = params.entrySet().iterator();

                if (ite.hasNext()) {
                    Map.Entry uee = (Map.Entry) ite.next();
                    if (checkNotEmpty(uee)) {
                        appendKeyValue(paramsEncoding, encodedParams, uee);
                    }
                }

                while (ite.hasNext()) {
                    Map.Entry uee = (Map.Entry) ite.next();
                    if (checkNotEmpty(uee)) {
                        encodedParams.append('&');
                        appendKeyValue(paramsEncoding, encodedParams, uee);
                    }
                }

                return encodedParams.toString();
            } catch (UnsupportedEncodingException ue) {
                throw new RuntimeException("Encoding not supported: " + paramsEncoding, ue);
            }
        } else {
            return "";
        }
    }

    private static boolean checkNotEmpty(Map.Entry uee) {
        return !TextUtils.isEmpty((CharSequence) uee.getKey());
    }

    private static void appendKeyValue(String paramsEncoding, StringBuilder encodedParams, Map.Entry uee)
            throws UnsupportedEncodingException {
        encodedParams.append(URLEncoder.encode((String) uee.getKey(), paramsEncoding).replaceAll("\\*", "%2A"));
        encodedParams.append('=');
        encodedParams.append(URLEncoder.encode((String) uee.getValue(), paramsEncoding).replaceAll("\\*", "%2A"));
    }
}
