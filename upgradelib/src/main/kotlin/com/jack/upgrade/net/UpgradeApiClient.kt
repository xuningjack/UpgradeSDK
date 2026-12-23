package com.jack.upgrade.net

import android.content.Context
import com.google.gson.reflect.TypeToken
import com.jack.upgrade.Constants
import com.jack.upgrade.UpgradeConfig
import com.jack.upgrade.bean.StandardBaseResult
import com.jack.upgrade.bean.UpgradeInfo
import com.jack.upgrade.utils.DeviceUtil
import com.jack.upgrade.utils.EncryptUtil
import com.jack.upgrade.utils.FileUtil
import com.jack.upgrade.utils.LogUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * 基于 OkHttp 4 的现代网络与断点续传下载引擎：
 * - 采用系统默认 TLS 根证书校验，彻底移除不安全 TrustManager / HostnameVerifier。
 * - 支持 HTTP Range 断点续传、.part 临时文件原子落盘、SHA-256 完整性校验与协程取消。
 */
class UpgradeApiClient(
    context: Context,
    private var config: UpgradeConfig = UpgradeConfig(),
    private val okHttpClient: OkHttpClient = defaultOkHttpClient(config)
) : UpgradeTransport {

    private val appContext: Context = context.applicationContext

    @Volatile
    private var userToken: String = "defaultToken"

    private val activeDownloadCall = AtomicReference<Call?>(null)

    fun updateConfig(newConfig: UpgradeConfig) {
        this.config = newConfig
    }

    fun setUserToken(token: String) {
        this.userToken = token
    }

    override suspend fun checkUpgrade(
        userId: String,
        versionCode: Long,
        isPatchUpdate: String,
        validTime: Long
    ): StandardBaseResult<UpgradeInfo> = withContext(Dispatchers.IO) {
        val params = linkedMapOf(
            "user_id" to userId,
            "version_code" to versionCode.toString(),
            "is_patch_update" to isPatchUpdate
        )
        val expires = computeExpires(config.expiresIntervalMs, validTime)
        val sign = computeParamSign(params, userToken, config.appKey, expires)
        val deviceId = DeviceUtil.getUniqueId(appContext)
        val headers = buildHeaderParams(
            appId = config.appId,
            versionCode = versionCode.toString(),
            ruleVersion = config.protocolRuleVersion,
            userToken = userToken,
            sign = sign,
            deviceId = deviceId,
            expires = expires
        )

        val formBuilder = FormBody.Builder()
        params.forEach { (k, v) -> formBuilder.add(k, v) }

        val url = config.resolveCheckUpgradeUrl()
        val requestBuilder = Request.Builder()
            .url(url)
            .post(formBuilder.build())
        headers.forEach { (k, v) -> requestBuilder.header(k, v) }

        runCatching {
            okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                LogUtils.i(Constants.LOG_TAG, "checkUpgrade url=$url code=${response.code}")
                if (!response.isSuccessful || bodyStr.isBlank()) {
                    return@withContext StandardBaseResult(
                        code = StandardBaseResult.DEFAULT_CODE,
                        message = "HTTP ${response.code}"
                    )
                }
                val typeToken = object : TypeToken<StandardBaseResult<UpgradeInfo>>() {}
                JsonHelper.fromJson(bodyStr, typeToken)
                    ?: StandardBaseResult(
                        code = StandardBaseResult.DEFAULT_CODE,
                        message = "Empty JSON response"
                    )
            }
        }.getOrElse { ex ->
            LogUtils.e(Constants.LOG_TAG, "checkUpgrade error: ${ex.message}", ex)
            StandardBaseResult(
                code = StandardBaseResult.DEFAULT_CODE,
                message = ex.message ?: "Network error"
            )
        }
    }

    override suspend fun downloadFile(
        fileUrl: String,
        targetFile: File,
        expectedSha256: String?,
        onProgress: (readBytes: Long, totalBytes: Long) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        if (fileUrl.isBlank()) return@withContext false
        targetFile.parentFile?.mkdirs()

        val partFile = File(targetFile.parentFile, "${targetFile.name}.part")
        val existingBytes = if (partFile.exists()) partFile.length() else 0L

        val requestBuilder = Request.Builder().url(fileUrl)
        if (existingBytes > 0L) {
            requestBuilder.header("Range", "bytes=$existingBytes-")
        }

        val call = okHttpClient.newCall(requestBuilder.build())
        activeDownloadCall.set(call)

        try {
            call.execute().use { response ->
                if (response.code == 416 && existingBytes > 0L) {
                    // Range 无效，清空重试
                    partFile.delete()
                    return@withContext downloadFile(fileUrl, targetFile, expectedSha256, onProgress)
                }
                if (!response.isSuccessful) {
                    LogUtils.e(Constants.LOG_TAG, "downloadFile failed HTTP ${response.code} for $fileUrl")
                    return@withContext false
                }

                val isResumed = response.code == 206 && existingBytes > 0L
                val body = response.body ?: return@withContext false
                val contentLength = body.contentLength()
                val totalBytes = if (contentLength > 0L) {
                    if (isResumed) existingBytes + contentLength else contentLength
                } else {
                    -1L
                }

                var downloaded = if (isResumed) existingBytes else 0L
                var lastNotifyTime = 0L

                body.byteStream().use { input ->
                    FileOutputStream(partFile, isResumed).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastNotifyTime >= PROGRESS_THROTTLE_MS || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastNotifyTime = now
                                onProgress(downloaded, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }

                if (totalBytes > 0L && downloaded != totalBytes) {
                    LogUtils.e(Constants.LOG_TAG, "Incomplete download: $downloaded / $totalBytes")
                    return@withContext false
                }

                if (!expectedSha256.isNullOrBlank()) {
                    val actualSha256 = FileUtil.sha256File(partFile)
                    if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                        LogUtils.e(Constants.LOG_TAG, "SHA-256 mismatch: expected=$expectedSha256 actual=$actualSha256")
                        partFile.delete()
                        return@withContext false
                    }
                }

                if (targetFile.exists()) targetFile.delete()
                val renamed = partFile.renameTo(targetFile)
                if (!renamed) {
                    FileUtil.copyFile(partFile.absolutePath, targetFile.absolutePath)
                    partFile.delete()
                }
                onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded)
                targetFile.exists()
            }
        } catch (ex: IOException) {
            LogUtils.e(Constants.LOG_TAG, "downloadFile IO error: ${ex.message}")
            false
        } finally {
            activeDownloadCall.compareAndSet(call, null)
        }
    }

    override fun cancelActiveDownload() {
        activeDownloadCall.getAndSet(null)?.cancel()
    }

    companion object {
        private const val PROGRESS_THROTTLE_MS = 120L

        fun defaultOkHttpClient(config: UpgradeConfig): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(config.connectTimeoutMs, TimeUnit.MILLISECONDS)
                .readTimeout(config.readTimeoutMs, TimeUnit.MILLISECONDS)
                .writeTimeout(config.readTimeoutMs, TimeUnit.MILLISECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .retryOnConnectionFailure(true)
                .build()
        }

        fun computeExpires(expiresIntervalMs: Int, validTime: Long, nowMs: Long = System.currentTimeMillis()): String {
            return if (validTime != 0L) {
                (validTime + expiresIntervalMs / 1000L).toString()
            } else {
                ((nowMs + expiresIntervalMs) / 1000L).toString()
            }
        }

        fun computeParamSign(
            params: Map<String, String>,
            userToken: String,
            appKey: String,
            expires: String
        ): String {
            val sortedBody = params.keys.sorted().joinToString("&") { key ->
                "$key=${params[key].orEmpty()}"
            }
            return EncryptUtil.md5("$sortedBody$userToken$appKey$expires")
        }

        fun buildHeaderParams(
            appId: Int,
            versionCode: String,
            ruleVersion: String,
            userToken: String,
            sign: String,
            deviceId: String,
            expires: String
        ): Map<String, String> {
            return linkedMapOf(
                "User-Agent" to "JackUpgradeSDK_$appId/$versionCode",
                "Authorization" to "$ruleVersion app_id=$appId&app_token=$userToken&app_sign=$sign&app_device=$deviceId&app_expires=$expires"
            )
        }
    }
}
