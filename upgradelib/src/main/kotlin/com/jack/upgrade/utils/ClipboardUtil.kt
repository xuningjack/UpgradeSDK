package com.jack.upgrade.utils

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

object ClipboardUtil {
    @JvmStatic
    fun copyTextToClipboard(context: Context, text: String, label: String = "text") {
        val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboardManager.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}
