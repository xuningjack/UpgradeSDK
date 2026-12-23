package com.jack.upgrade.utils

import android.util.Log
import java.util.Locale

object LogUtils {
    @Volatile
    var isVerboseEnabled: Boolean = true

    @Volatile
    var isDebugEnabled: Boolean = true

    @Volatile
    var isInfoEnabled: Boolean = true

    @Volatile
    var isWarnEnabled: Boolean = true

    @Volatile
    var isErrorEnabled: Boolean = true

    @JvmStatic
    fun setAllEnabled(enabled: Boolean) {
        isVerboseEnabled = enabled
        isDebugEnabled = enabled
        isInfoEnabled = enabled
        isWarnEnabled = enabled
        isErrorEnabled = enabled
    }

    @JvmStatic
    fun v(tag: String, message: String) {
        if (isVerboseEnabled) Log.v(tag, message)
    }

    @JvmStatic
    fun d(tag: String, message: String) {
        if (isDebugEnabled) Log.d(tag, message)
    }

    @JvmStatic
    fun d(tag: String, msg: String, vararg args: Any?) {
        if (isDebugEnabled) Log.d(tag, formatString(msg, *args))
    }

    @JvmStatic
    fun i(tag: String, message: String) {
        if (isInfoEnabled) Log.i(tag, message)
    }

    @JvmStatic
    fun i(tag: String, msg: String, vararg args: Any?) {
        if (isInfoEnabled) Log.i(tag, formatString(msg, *args))
    }

    @JvmStatic
    fun w(tag: String, message: String) {
        if (isWarnEnabled) Log.w(tag, message)
    }

    @JvmStatic
    fun w(tag: String, ex: Throwable?) {
        if (isWarnEnabled) Log.w(tag, basicExceptionMsg(ex), ex)
    }

    @JvmStatic
    fun e(tag: String, message: String) {
        if (isErrorEnabled) Log.e(tag, message)
    }

    @JvmStatic
    fun e(tag: String, ex: Throwable?) {
        if (isErrorEnabled) Log.e(tag, basicExceptionMsg(ex), ex)
    }

    @JvmStatic
    fun e(tag: String, message: String, ex: Throwable?) {
        if (isErrorEnabled) Log.e(tag, message, ex)
    }

    @JvmStatic
    fun e(cls: Class<*>, tr: Throwable?, msg: String, vararg args: Any?) {
        if (isErrorEnabled) Log.e(cls.simpleName, formatString(msg, *args), tr)
    }

    @JvmStatic
    fun basicExceptionMsg(e: Throwable?): String {
        if (e == null) return "null exception"
        return e.localizedMessage?.takeIf { it.isNotEmpty() } ?: e.toString()
    }

    private fun formatString(format: String, vararg args: Any?): String {
        return if (args.isEmpty()) format else String.format(Locale.US, format, *args)
    }
}
