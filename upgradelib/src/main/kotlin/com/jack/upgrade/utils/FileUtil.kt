package com.jack.upgrade.utils

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.text.DecimalFormat
import java.util.Locale

object FileUtil {
    private const val TAG = "FileUtil"
    const val FILE_TYPE_UNKNOWN = "unknown"
    private const val DEFAULT_BUFFER_SIZE_BYTES = 16 * 1024

    @JvmStatic
    fun deleteFile(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val file = File(path)
        return file.exists() && file.delete()
    }

    @JvmStatic
    fun deleteAllFiles(file: File?): Int {
        if (file == null || !file.exists()) return 0
        var count = 0
        file.walkBottomUp().forEach { entry ->
            if (entry.delete()) {
                count++
            }
        }
        return count
    }

    @JvmStatic
    fun copyFile(srcPath: String, targetPath: String): Boolean {
        val src = File(srcPath)
        val target = File(targetPath)
        if (!src.exists()) return false
        target.parentFile?.mkdirs()
        if (target.exists()) target.delete()
        return runCatching {
            FileInputStream(src).use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output, DEFAULT_BUFFER_SIZE_BYTES)
                }
            }
            true
        }.onFailure {
            LogUtils.e(TAG, "copyFile failed: $srcPath -> $targetPath", it)
        }.getOrDefault(false)
    }

    @JvmStatic
    fun copyFile(src: InputStream, target: File): Boolean {
        target.parentFile?.mkdirs()
        if (target.exists()) target.delete()
        return runCatching {
            src.use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output, DEFAULT_BUFFER_SIZE_BYTES)
                }
            }
            true
        }.onFailure {
            LogUtils.e(TAG, "copyFile stream failed: ${target.path}", it)
        }.getOrDefault(false)
    }

    @JvmStatic
    fun copyStream(src: InputStream, target: OutputStream): Long {
        return src.copyTo(target, DEFAULT_BUFFER_SIZE_BYTES)
    }

    @JvmStatic
    fun sha256File(file: File): String = digestFile(file, "SHA-256")

    @JvmStatic
    fun md5File(file: File): String = digestFile(file, "MD5")

    private fun digestFile(file: File, algorithm: String): String {
        if (!file.exists() || !file.isFile) return ""
        return runCatching {
            val digest = MessageDigest.getInstance(algorithm)
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE_BYTES)
            FileInputStream(file).use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { b ->
                String.format(Locale.US, "%02x", b.toInt() and 0xFF)
            }
        }.onFailure {
            LogUtils.e(TAG, "digestFile($algorithm) failed for ${file.path}", it)
        }.getOrDefault("")
    }

    @JvmStatic
    fun formatFileSize(fileSize: Long): String {
        if (fileSize < 0L) return "0 B"
        val decimalFormat = DecimalFormat("0.00")
        return when {
            fileSize < 1024L -> "$fileSize B"
            fileSize < 1024L * 1024L -> "${decimalFormat.format(fileSize / 1024.0)} KB"
            fileSize < 1024L * 1024L * 1024L -> "${decimalFormat.format(fileSize / (1024.0 * 1024.0))} MB"
            else -> "${decimalFormat.format(fileSize / (1024.0 * 1024.0 * 1024.0))} GB"
        }
    }

    @JvmStatic
    fun getExtensionName(filename: String?): String {
        if (filename.isNullOrBlank()) return FILE_TYPE_UNKNOWN
        val dot = filename.lastIndexOf('.')
        return if (dot > -1 && dot < filename.length - 1) {
            filename.substring(dot + 1)
        } else {
            FILE_TYPE_UNKNOWN
        }
    }

    @JvmStatic
    @Throws(IOException::class)
    fun isSymlinkOrNull(file: File?): Boolean {
        if (file == null) return true
        return file.canonicalFile != file.absoluteFile
    }
}
