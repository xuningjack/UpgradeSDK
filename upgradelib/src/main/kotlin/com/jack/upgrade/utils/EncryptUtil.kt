package com.jack.upgrade.utils

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object EncryptUtil {
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_LENGTH_BYTES = 12
    private const val GCM_TAG_LENGTH_BITS = 128

    @JvmStatic
    fun md5(input: String): String = digestHex("MD5", input.toByteArray(Charsets.UTF_8))

    @JvmStatic
    fun sha256(input: String): String = digestHex("SHA-256", input.toByteArray(Charsets.UTF_8))

    @JvmStatic
    fun sha256Bytes(bytes: ByteArray): String = digestHex("SHA-256", bytes)

    private fun digestHex(algorithm: String, data: ByteArray): String {
        val hash = MessageDigest.getInstance(algorithm).digest(data)
        return buildString(hash.size * 2) {
            for (b in hash) {
                val v = b.toInt() and 0xFF
                if (v < 0x10) append('0')
                append(v.toString(16))
            }
        }
    }

    @JvmStatic
    fun encodeBase64(str: String): String = encodeBase64(str.toByteArray(Charsets.UTF_8))

    @JvmStatic
    fun encodeBase64(bytes: ByteArray): String {
        return Base64.getEncoder().encodeToString(bytes)
    }

    @JvmStatic
    fun decodeBase64(str: String): String {
        return String(Base64.getDecoder().decode(str), Charsets.UTF_8)
    }

    @JvmStatic
    fun decodeBase64ToBytes(str: String): ByteArray {
        return Base64.getDecoder().decode(str)
    }

    /**
     * 使用标准 AES-256-GCM 加密，随机 12 字节 IV 前置于密文返回。
     */
    @JvmStatic
    fun aesEncryptToBytes(content: String, encryptKey: String): ByteArray {
        val keyBytes = MessageDigest.getInstance("SHA-256")
            .digest(encryptKey.toByteArray(Charsets.UTF_8))
        val secretKey = SecretKeySpec(keyBytes, "AES")
        val iv = ByteArray(GCM_IV_LENGTH_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        val cipherBytes = cipher.doFinal(content.toByteArray(Charsets.UTF_8))
        return iv + cipherBytes
    }

    @JvmStatic
    fun aesEncrypt(content: String, encryptKey: String): String {
        return encodeBase64(aesEncryptToBytes(content, encryptKey))
    }

    @JvmStatic
    fun aesDecryptFromBytes(encryptedWithIv: ByteArray, encryptKey: String): String {
        require(encryptedWithIv.size > GCM_IV_LENGTH_BYTES) { "Invalid encrypted payload length" }
        val iv = encryptedWithIv.copyOfRange(0, GCM_IV_LENGTH_BYTES)
        val cipherBytes = encryptedWithIv.copyOfRange(GCM_IV_LENGTH_BYTES, encryptedWithIv.size)
        val keyBytes = MessageDigest.getInstance("SHA-256")
            .digest(encryptKey.toByteArray(Charsets.UTF_8))
        val secretKey = SecretKeySpec(keyBytes, "AES")
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        return String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }

    @JvmStatic
    fun aesDecrypt(base64Content: String, encryptKey: String): String {
        return aesDecryptFromBytes(decodeBase64ToBytes(base64Content), encryptKey)
    }
}
