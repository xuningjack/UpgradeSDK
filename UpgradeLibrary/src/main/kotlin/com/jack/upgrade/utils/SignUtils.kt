package com.jack.upgrade.utils

import android.content.Context
import com.jack.utils.SignatureUtils

object SignUtils {
    @JvmStatic
    fun isApkSignatureMatch(
        context: Context,
        apkFilePath: String,
        packageName: String = context.packageName
    ): Boolean {
        return SignatureUtils.isSameSignature(context, apkFilePath, packageName)
    }

    @JvmStatic
    fun getInstalledApkSignatureSha256(
        context: Context,
        packageName: String = context.packageName
    ): String {
        return SignatureUtils.getPrimarySignatureSha256(context, packageName)
    }

    @JvmStatic
    fun getArchiveApkSignatureSha256(context: Context, apkFilePath: String): String {
        return SignatureUtils.getArchiveApkSha256Signatures(context, apkFilePath).firstOrNull().orEmpty()
    }
}
