package com.jack.upgrade.utils

import android.app.Activity
import android.content.Context
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

object SoftInputUtil {
    @JvmStatic
    fun showSoftInput(context: Context, anchorView: View) {
        if (context is Activity) {
            WindowCompat.getInsetsController(context.window, anchorView).show(WindowInsetsCompat.Type.ime())
            return
        }
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(anchorView, InputMethodManager.SHOW_IMPLICIT)
    }

    @JvmStatic
    fun hideSoftInput(context: Context, anchorView: View) {
        if (context is Activity) {
            WindowCompat.getInsetsController(context.window, anchorView).hide(WindowInsetsCompat.Type.ime())
            return
        }
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(anchorView.windowToken, 0)
    }
}
