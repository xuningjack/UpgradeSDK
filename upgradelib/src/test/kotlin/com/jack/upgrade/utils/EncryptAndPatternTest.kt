package com.jack.upgrade.utils

import com.jack.upgrade.utils.string.PatternUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EncryptAndPatternTest {

    @Test
    fun testMd5AndSha256() {
        assertEquals("900150983cd24fb0d6963f7d28e17f72", EncryptUtil.md5("abc"))
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            EncryptUtil.sha256("abc")
        )
    }

    @Test
    fun testAesGcmRoundTrip() {
        val plain = "JackUpgradeSDK-Android-16-16KB"
        val key = "super-secret-jack-key"
        val cipher1 = EncryptUtil.aesEncrypt(plain, key)
        val cipher2 = EncryptUtil.aesEncrypt(plain, key)
        assertNotEquals("Random IV should produce distinct ciphertexts", cipher1, cipher2)
        assertEquals(plain, EncryptUtil.aesDecrypt(cipher1, key))
        assertEquals(plain, EncryptUtil.aesDecrypt(cipher2, key))
    }

    @Test
    fun testPatternUtilsExtractAndReplace() {
        val input = "升级地址 https://api.jack.com/v1/apk 与 http://cdn.jack.com/patch.bin 完成"
        val urls = PatternUtils.extractUrls(input)
        assertEquals(2, urls.size)
        assertEquals("https://api.jack.com/v1/apk", urls[0])
        assertEquals("http://cdn.jack.com/patch.bin", urls[1])

        val (replaced, links) = PatternUtils.replaceUrls(input, "[LINK]")
        assertEquals(2, links.size)
        assertTrue(replaced.contains("[LINK]"))
    }

    @Test
    fun testFormatFileSize() {
        assertEquals("512 B", FileUtil.formatFileSize(512L))
        assertEquals("2.00 KB", FileUtil.formatFileSize(2048L))
        assertEquals("1.50 MB", FileUtil.formatFileSize(1572864L))
    }
}
