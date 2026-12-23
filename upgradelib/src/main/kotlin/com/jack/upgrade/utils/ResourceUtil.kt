package com.jack.upgrade.utils

import android.content.Context
import android.graphics.drawable.Drawable
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.core.content.ContextCompat

object ResourceUtil {
    private const val TAG = "ResourceUtil"

    @JvmStatic
    fun getFromRaw(context: Context, @RawRes rawId: Int): String {
        return runCatching {
            context.resources.openRawResource(rawId).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.onFailure {
            LogUtils.e(TAG, "getFromRaw failed for id=$rawId", it)
        }.getOrDefault("")
    }

    @JvmStatic
    fun getFromAssets(context: Context, fileName: String): String {
        return runCatching {
            context.assets.open(fileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.onFailure {
            LogUtils.e(TAG, "getFromAssets failed for $fileName", it)
        }.getOrDefault("")
    }

    @JvmStatic
    fun getDrawable(context: Context, @DrawableRes resId: Int): Drawable? {
        return ContextCompat.getDrawable(context, resId)
    }
}
