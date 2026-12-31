package com.nexuspyr.musicpro.cloud

import java.security.KeyFactory
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure JVM transport payload encoder for NetEase Cloud Music web/client endpoints.
 * Supports deterministic key injection for JUnit testing.
 */
object NeteaseCrypto {

    private const val WEAPI_PRESET_KEY = "0CoJUm6Qyw8W8jud"
    private const val WEAPI_IV = "0102030405060708"
    private const val EAPI_KEY = "e82ckenh8dichen8"
    private const val RSA_PUBLIC_KEY_B64 =
        "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQDgtQn2JZ34ZC28NWYpAUd98iZ37BUrX/aKzmFbt7clFSs6sXqHauqKWqdtLkF2KexO40H1YTX8z2lSgBBOAxLsvaklV8k4cBFK9snQXE9/DDaFt6Rr7iVZMldczhC0JNgTz+SHXT6CBHuX3e9SdB1Ua44oncaTWz7OBGLbCiK45wIDAQAB"
    private const val ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    private val secureRandom = SecureRandom()

    fun generateSessionKey(): String = buildString(16) {
        repeat(16) { append(ALPHABET[secureRandom.nextInt(ALPHABET.length)]) }
    }

    fun encryptWeapi(jsonPayload: String, secretKey: String = generateSessionKey()): Map<String, String> {
        require(secretKey.length == 16) { "WEAPI secretKey must be 16 chars" }
        val firstPass = Base64.getEncoder().encodeToString(
            aesEncrypt(jsonPayload.toByteArray(Charsets.UTF_8), WEAPI_PRESET_KEY, cbc = true),
        )
        val params = Base64.getEncoder().encodeToString(
            aesEncrypt(firstPass.toByteArray(Charsets.UTF_8), secretKey, cbc = true),
        )
        val keySpec = X509EncodedKeySpec(Base64.getDecoder().decode(RSA_PUBLIC_KEY_B64))
        val pubKey = KeyFactory.getInstance("RSA").generatePublic(keySpec)
        val encKeyBytes = Cipher.getInstance("RSA/ECB/NoPadding").run {
            init(Cipher.ENCRYPT_MODE, pubKey)
            doFinal(secretKey.reversed().toByteArray(Charsets.UTF_8))
        }
        return mapOf(
            "params" to params,
            "encSecKey" to encKeyBytes.toHexString(uppercase = false),
        )
    }

    fun encryptEapi(apiPath: String, jsonPayload: String): Map<String, String> {
        val digestInput = "nobody${apiPath}use${jsonPayload}md5forencrypt"
        val md5Hex = MessageDigest.getInstance("MD5")
            .digest(digestInput.toByteArray(Charsets.UTF_8))
            .toHexString(uppercase = false)
        val message = "$apiPath-36cd479b6b5-$jsonPayload-36cd479b6b5-$md5Hex"
        val encrypted = aesEncrypt(message.toByteArray(Charsets.UTF_8), EAPI_KEY, cbc = false)
        return mapOf("params" to encrypted.toHexString(uppercase = true))
    }

    private fun aesEncrypt(data: ByteArray, key: String, cbc: Boolean): ByteArray {
        val mode = if (cbc) "AES/CBC/PKCS5Padding" else "AES/ECB/PKCS5Padding"
        val cipher = Cipher.getInstance(mode)
        val keySpec = SecretKeySpec(key.toByteArray(Charsets.UTF_8), "AES")
        if (cbc) {
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, IvParameterSpec(WEAPI_IV.toByteArray(Charsets.UTF_8)))
        } else {
            cipher.init(Cipher.ENCRYPT_MODE, keySpec)
        }
        return cipher.doFinal(data)
    }

    private fun ByteArray.toHexString(uppercase: Boolean): String {
        val fmt = if (uppercase) "%02X" else "%02x"
        val sb = StringBuilder(size * 2)
        for (b in this) {
            sb.append(String.format(fmt, b))
        }
        return sb.toString()
    }
}
