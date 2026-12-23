package com.jack.upgrade.utils

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.annotation.StringRes

/**
 * 线程安全的 Toast 工具类：
 * 修复 Android 11+ 单例 Toast 复用 setText 不显示问题，并保证始终在主线程弹出。
 */
class ToastUtils private constructor(context: Context) {

    private val appContext: Context = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var currentToast: Toast? = null

    fun showToast(@StringRes textId: Int, duration: Int = Toast.LENGTH_SHORT) {
        showToast(appContext.getString(textId), duration)
    }

    fun showToast(text: CharSequence, duration: Int = Toast.LENGTH_SHORT) {
        val action = Runnable {
            currentToast?.cancel()
            currentToast = Toast.makeText(appContext, text, duration).also { it.show() }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run()
        } else {
            mainHandler.post(action)
        }
    }

    fun cancelToast() {
        mainHandler.post {
            currentToast?.cancel()
            currentToast = null
        }
    }

    companion object {
        @Volatile
        private var instance: ToastUtils? = null

        @JvmStatic
        fun getInstance(context: Context): ToastUtils {
            return instance ?: synchronized(this) {
                instance ?: ToastUtils(context).also { instance = it }
            }
        }
    }
}
