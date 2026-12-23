package com.jack.upgrade.log

import android.content.Context
import android.os.Build
import com.jack.upgrade.Constants
import com.jack.upgrade.utils.LogUtils
import com.jack.upgrade.utils.PackageUtils
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 可选 SDK 崩溃日志记录器：
 * 默认关闭不劫持宿主；开启时仅将日志写入应用专属外部/内部目录，并链式回传原 defaultHandler。
 */
object CrashHandler : Thread.UncaughtExceptionHandler {
    private const val TAG = "JackCrashHandler"

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var defaultHandler: Thread.UncaughtExceptionHandler? = null

    @Volatile
    private var installed = false

    @Synchronized
    fun init(context: Context) {
        if (installed) return
        appContext = context.applicationContext
        defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler(this)
        installed = true
    }

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        runCatching {
            appContext?.let { saveCrashInfoToAppDir(it, throwable) }
        }.onFailure {
            LogUtils.e(TAG, "Failed to persist crash log", it)
        }
        defaultHandler?.uncaughtException(thread, throwable)
    }

    private fun saveCrashInfoToAppDir(context: Context, throwable: Throwable): File? {
        val crashDir = context.getExternalFilesDir("crash") ?: File(context.filesDir, "crash")
        if (!crashDir.exists()) crashDir.mkdirs()

        val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
        val file = File(crashDir, "crash_$timestamp.txt")

        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))

        val report = buildString {
            appendLine("time=$timestamp")
            appendLine("package=${context.packageName}")
            appendLine("versionName=${PackageUtils.getAppVersionName(context)}")
            appendLine("versionCode=${PackageUtils.getAppVersionCode(context)}")
            appendLine("sdkInt=${Build.VERSION.SDK_INT}")
            appendLine("release=${Build.VERSION.RELEASE}")
            appendLine("brand=${Build.BRAND}")
            appendLine("model=${Build.MODEL}")
            appendLine("stackTrace:")
            appendLine(sw.toString())
        }
        file.writeText(report, Charsets.UTF_8)
        LogUtils.d(Constants.LOG_TAG, "Crash log saved to ${file.absolutePath}")
        return file
    }
}
