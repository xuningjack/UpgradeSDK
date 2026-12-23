package com.jack.upgrade

import com.google.gson.reflect.TypeToken
import com.jack.upgrade.bean.StandardBaseResult
import com.jack.upgrade.bean.UpgradeInfo
import com.jack.upgrade.net.DownloadParams
import com.jack.upgrade.net.JsonHelper
import com.jack.upgrade.net.UpgradeApiClient
import com.jack.upgrade.utils.UpgradeSharedPreferencesUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpgradeCoreTest {

    @Test
    fun testProtocolSignAndHeaderUseJackNamespace() {
        val params = linkedMapOf(
            "version_code" to "200",
            "user_id" to "u1001",
            "is_patch_update" to "1"
        )
        val expires = UpgradeApiClient.computeExpires(10_000, validTime = 1_700_000_000L)
        assertEquals("1700000010", expires)

        val sign = UpgradeApiClient.computeParamSign(params, "tok", "key", expires)
        assertEquals(32, sign.length)

        val headers = UpgradeApiClient.buildHeaderParams(
            appId = 1000,
            versionCode = "200",
            ruleVersion = DownloadParams.DEFAULT_RULE_VERSION,
            userToken = "tok",
            sign = sign,
            deviceId = "dev123",
            expires = expires
        )
        assertTrue(headers["Authorization"]!!.startsWith("JACKAA0.1 "))
        assertTrue(headers["User-Agent"]!!.startsWith("JackUpgradeSDK_1000"))
    }

    @Test
    fun testForceUpdatePolicyByMinCodeAndBadCode() {
        val extra = """{"minCode": 150, "badCode": "180,195"}"""
        assertTrue(UpgradeSharedPreferencesUtils.resolveForceUpdate(140L, false, extra))
        assertTrue(UpgradeSharedPreferencesUtils.resolveForceUpdate(180L, false, extra))
        assertTrue(UpgradeSharedPreferencesUtils.resolveForceUpdate(195L, false, extra))
        assertFalse(UpgradeSharedPreferencesUtils.resolveForceUpdate(200L, false, extra))
        assertTrue(UpgradeSharedPreferencesUtils.resolveForceUpdate(200L, true, extra))
    }

    @Test
    fun testStandardBaseResultJsonParsing() {
        val json = """
            {
              "code": 0,
              "msg": "ok",
              "result": {
                "is_need_update": "1",
                "version_name": "2.1.0",
                "is_force_update": "0",
                "description": "new release",
                "apk_url": "https://api.jack.com/app.apk",
                "patch_url": "https://api.jack.com/app.patch",
                "apk_sha256": "abc123",
                "valid_time": 1700000000
              }
            }
        """.trimIndent()

        val parsed = JsonHelper.fromJson(json, object : TypeToken<StandardBaseResult<UpgradeInfo>>() {})
        assertNotNull(parsed)
        assertEquals(ResultCode.UPGRADE_API_SUCCESS, parsed!!.code)
        assertTrue(parsed.result!!.needsUpdate())
        assertEquals("2.1.0", parsed.result!!.newVersionName)
        assertEquals("abc123", parsed.result!!.apkSha256)
    }

    @Test
    fun testDownloadingStateProgressComputation() {
        val state = UpgradeState.Downloading(readBytes = 5_000_000_000L, totalBytes = 10_000_000_000L, isPatch = false)
        assertEquals(50, state.progressPercent)
    }
}
