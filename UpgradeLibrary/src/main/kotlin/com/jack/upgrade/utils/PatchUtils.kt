package com.jack.upgrade.utils

import com.jack.upgrade.Constants
import com.jack.utils.LogUtils

/**
 * Native bspatch JNI 桥接工具类（16KB Page Size 对齐）。
 */
object PatchUtils {
    @Volatile
    var isNativeLoaded: Boolean = false
        private set

    init {
        isNativeLoaded = runCatching {
            System.loadLibrary("patcher")
            true
        }.onFailure {
            LogUtils.e(Constants.LOG_TAG, "Failed to load native library 'patcher'", it)
        }.getOrDefault(false)
    }

    /**
     * 使用 oldApkPath 与 patchPath 合成新 APK 输出至 newApkPath。
     * @return 0 表示合成成功，非 0 表示错误码。
     */
    @JvmStatic
    external fun patch(oldApkPath: String, newApkPath: String, patchPath: String): Int
}
