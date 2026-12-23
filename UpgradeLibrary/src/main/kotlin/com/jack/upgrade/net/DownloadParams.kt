package com.jack.upgrade.net

object DownloadParams {
    const val DEFAULT_API_DOMAIN = "https://api.jack.com"
    const val DEFAULT_API_PATH = "/api/invoke/"
    const val DEFAULT_API_VERSION = "v1"
    const val DEFAULT_API_BUSINESS_NAME = "/check_upgrade"
    const val DEFAULT_RULE_VERSION = "JACKAA0.1"
    const val DEFAULT_EXPIRES_TIME_INTERVAL_MS = 10_000

    @Volatile
    var apiDomain: String = DEFAULT_API_DOMAIN

    @Volatile
    var apiPath: String = DEFAULT_API_PATH

    @Volatile
    var apiVersion: String = DEFAULT_API_VERSION

    @Volatile
    var apiBusinessName: String = DEFAULT_API_BUSINESS_NAME

    @Volatile
    var apiParamRuleVersion: String = DEFAULT_RULE_VERSION

    @Volatile
    var apiParamExpiresTimeInterval: Int = DEFAULT_EXPIRES_TIME_INTERVAL_MS

    @Volatile
    private var customApiUrl: String? = null

    @JvmStatic
    fun getAppCheckUpgradeApi(): String {
        return customApiUrl?.takeIf { it.isNotBlank() }
            ?: "$apiDomain$apiPath$apiVersion$apiBusinessName"
    }

    @JvmStatic
    fun setAppCheckUpgradeApi(apiUrl: String?) {
        customApiUrl = apiUrl
    }
}
