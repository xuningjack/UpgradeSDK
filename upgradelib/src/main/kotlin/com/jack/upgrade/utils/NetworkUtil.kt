package com.jack.upgrade.utils

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.widget.Toast

/**
 * 现代网络连接状态与电源/Wi-Fi 锁管理工具类：
 * 基于 NetworkCapabilities，彻底移除已废弃的 NetworkInfo 与违规的 APN 数据库查询。
 */
class NetworkUtil private constructor(context: Context) {

    private val appContext: Context = context.applicationContext
    private val connectivityManager: ConnectivityManager? =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    @Volatile
    private var wifiLock: WifiManager.WifiLock? = null

    @Volatile
    private var wakeLock: PowerManager.WakeLock? = null

    @Volatile
    private var wifiPowerLockEnabled: Boolean = false

    fun isNetworkAvailable(): Boolean {
        val cm = connectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun isNetworkConnected(): Boolean {
        val cm = connectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun isWifiConnected(): Boolean {
        val cm = connectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    fun isCellularConnected(): Boolean {
        val cm = connectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
    }

    /**
     * 返回当前网络类型常量：TYPE_WIFI / TYPE_CELLULAR / TYPE_ETHERNET / TYPE_OTHER / TYPE_NONE(-1)
     */
    fun getNetworkType(): Int {
        val cm = connectivityManager ?: return TYPE_NONE
        val network = cm.activeNetwork ?: return TYPE_NONE
        val capabilities = cm.getNetworkCapabilities(network) ?: return TYPE_NONE
        if (!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            return TYPE_NONE
        }
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> TYPE_WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> TYPE_CELLULAR
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> TYPE_ETHERNET
            else -> TYPE_OTHER
        }
    }

    fun checkNetworkState(showAlert: Boolean = false): Boolean {
        if (isNetworkConnected()) {
            return true
        }
        if (showAlert) {
            ToastUtils.getInstance(appContext).showToast("请检查网络连接！", Toast.LENGTH_LONG)
        }
        return false
    }

    @Synchronized
    fun setWifiPowerLock(enabled: Boolean) {
        wifiPowerLockEnabled = enabled
    }

    @Synchronized
    fun acquireWifiPowerLock() {
        if (!wifiPowerLockEnabled) return
        acquireWifiLock()
        acquireWakeLock()
    }

    @Synchronized
    fun releaseWifiPowerLock() {
        releaseWifiLock()
        releaseWakeLock()
    }

    @SuppressLint("WifiManagerPotentialLeak")
    private fun acquireWifiLock() {
        val wm = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
        if (wifiLock == null) {
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm.createWifiLock(mode, WIFILOCK_TAG).apply {
                setReferenceCounted(false)
            }
        }
        if (wifiLock?.isHeld == false) {
            wifiLock?.acquire()
        }
    }

    private fun releaseWifiLock() {
        if (wifiLock?.isHeld == true) {
            wifiLock?.release()
        }
    }

    private fun acquireWakeLock() {
        val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        if (wakeLock == null) {
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKELOCK_TAG).apply {
                setReferenceCounted(false)
            }
        }
        if (wakeLock?.isHeld == false) {
            wakeLock?.acquire(MAX_WAKELOCK_TIMEOUT_MS)
        }
    }

    private fun releaseWakeLock() {
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
    }

    companion object {
        const val TYPE_NONE = -1
        const val TYPE_CELLULAR = 0
        const val TYPE_WIFI = 1
        const val TYPE_ETHERNET = 2
        const val TYPE_OTHER = 3

        private const val WIFILOCK_TAG = "com.jack.upgrade:WifiLock"
        private const val WAKELOCK_TAG = "com.jack.upgrade:WakeLock"
        private const val MAX_WAKELOCK_TIMEOUT_MS = 10 * 60 * 1000L

        @Volatile
        private var instance: NetworkUtil? = null

        @JvmStatic
        fun getInstance(context: Context): NetworkUtil {
            return instance ?: synchronized(this) {
                instance ?: NetworkUtil(context).also { instance = it }
            }
        }
    }
}
