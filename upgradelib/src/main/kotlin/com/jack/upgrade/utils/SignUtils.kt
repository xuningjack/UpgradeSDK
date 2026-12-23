package com.jack.upgrade.utils

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build

/**
 * 现代 APK 签名校验工具类：
 * 完整支持 APK Signature Scheme v1 / v2 / v3 / v4，基于 X.509 证书 SHA-256 指纹集合比对。
 */
object SignUtils {
    private const val TAG = "SignUtils"

    @JvmStatic
    fun getInstalledApkSha256Signatures(
        context: Context,
        packageName: String = context.packageName
    ): Set<String> {
        return runCatching {
            val pm = context.packageManager
            val packageInfo = getInstalledPackageInfoWithSign(pm, packageName) ?: return emptySet()
            extractSha256Signatures(packageInfo)
        }.onFailure {
            LogUtils.e(TAG, "Failed to read installed APK signatures for $packageName", it)
        }.getOrDefault(emptySet())
    }

    @JvmStatic
    fun getArchiveApkSha256Signatures(context: Context, apkFilePath: String): Set<String> {
        if (apkFilePath.isBlank()) return emptySet()
        return runCatching {
            val pm = context.packageManager
            val packageInfo = getArchivePackageInfoWithSign(pm, apkFilePath) ?: return emptySet()
            extractSha256Signatures(packageInfo)
        }.onFailure {
            LogUtils.e(TAG, "Failed to read archive APK signatures for $apkFilePath", it)
        }.getOrDefault(emptySet())
    }

    @JvmStatic
    fun isApkSignatureMatch(
        context: Context,
        apkFilePath: String,
        packageName: String = context.packageName
    ): Boolean {
        val installed = getInstalledApkSha256Signatures(context, packageName)
        val archive = getArchiveApkSha256Signatures(context, apkFilePath)
        return installed.isNotEmpty() && archive.isNotEmpty() && installed == archive
    }

    @JvmStatic
    fun getInstalledApkSignatureSha256(
        context: Context,
        packageName: String = context.packageName
    ): String {
        return getInstalledApkSha256Signatures(context, packageName).firstOrNull().orEmpty()
    }

    @JvmStatic
    fun getArchiveApkSignatureSha256(context: Context, apkFilePath: String): String {
        return getArchiveApkSha256Signatures(context, apkFilePath).firstOrNull().orEmpty()
    }

    private fun getInstalledPackageInfoWithSign(
        pm: PackageManager,
        packageName: String
    ): PackageInfo? {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            }
            else -> {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            }
        }
    }

    private fun getArchivePackageInfoWithSign(
        pm: PackageManager,
        apkFilePath: String
    ): PackageInfo? {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                pm.getPackageArchiveInfo(
                    apkFilePath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFilePath, PackageManager.GET_SIGNING_CERTIFICATES)
            }
            else -> {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFilePath, PackageManager.GET_SIGNATURES)
            }
        }
    }

    private fun extractSha256Signatures(packageInfo: PackageInfo): Set<String> {
        val signatures: Array<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                val history = signingInfo.signingCertificateHistory
                if (history.isNotEmpty()) arrayOf(history.last()) else emptyArray()
            }
        } else {
            @Suppress("DEPRECATION")
            packageInfo.signatures ?: emptyArray()
        }
        return signatures.map { EncryptUtil.sha256Bytes(it.toByteArray()) }.toSet()
    }
}
