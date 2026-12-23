package com.jack.upgrade

import com.jack.upgrade.net.DownloadParams

data class UpgradeConfig(
    val appId: Int = DEFAULT_APP_ID,
    val appKey: String = DEFAULT_APP_KEY,
    val apiDomain: String = DownloadParams.DEFAULT_API_DOMAIN,
    val apiPath: String = DownloadParams.DEFAULT_API_PATH,
    val apiVersion: String = DownloadParams.DEFAULT_API_VERSION,
    val apiBusinessName: String = DownloadParams.DEFAULT_API_BUSINESS_NAME,
    val customApiUrl: String? = null,
    val protocolRuleVersion: String = DownloadParams.DEFAULT_RULE_VERSION,
    val expiresIntervalMs: Int = DownloadParams.DEFAULT_EXPIRES_TIME_INTERVAL_MS,
    /**
     * 允许启用增量更新的渠道集合；为空表示全渠道默认允许增量更新。
     */
    val permittedPatchChannels: Set<String> = emptySet(),
    val usePackageInstallerSession: Boolean = true,
    val enableCrashHandler: Boolean = false,
    val connectTimeoutMs: Long = 20_000L,
    val readTimeoutMs: Long = 30_000L
) {
    fun resolveCheckUpgradeUrl(): String {
        return customApiUrl?.takeIf { it.isNotBlank() }
            ?: "$apiDomain$apiPath$apiVersion$apiBusinessName"
    }

    companion object {
        const val DEFAULT_APP_ID = 1000
        const val DEFAULT_APP_KEY = "491074d1bdcd06f6259bf81fbc282d8d"
    }
}
