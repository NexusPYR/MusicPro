package com.nexuspyr.musicpro.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

class NeteaseCryptoTest {

    @Test
    fun `encryptWeapi produces deterministic base64 params and 256-hex RSA encSecKey`() {
        val result1 = NeteaseCrypto.encryptWeapi("""{"uid":"12345"}""", secretKey = "1234567890abcdef")
        val result2 = NeteaseCrypto.encryptWeapi("""{"uid":"12345"}""", secretKey = "1234567890abcdef")

        assertEquals(result1["params"], result2["params"])
        assertEquals(result1["encSecKey"], result2["encSecKey"])
        assertTrue(result1["params"]!!.isNotBlank())
        // 1024-bit RSA output = 128 bytes = 256 hex chars
        assertEquals(256, result1["encSecKey"]!!.length)
        assertTrue(result1["encSecKey"]!!.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun `encryptEapi produces uppercase hex AES-ECB payload matching path and md5 digest`() {
        val path = "/api/w/nuser/account/get"
        val json = """{"csrf_token":""}"""
        val out = NeteaseCrypto.encryptEapi(path, json)
        val hex = out["params"]!!

        assertTrue(hex.isNotEmpty() && hex.length % 2 == 0)
        assertTrue(hex.all { it in '0'..'9' || it in 'A'..'F' })

        // Verify decryption round-trip structure
        val rawBytes = ByteArray(hex.length / 2) { i ->
            hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding").apply {
            init(Cipher.DECRYPT_MODE, SecretKeySpec("e82ckenh8dichen8".toByteArray(Charsets.UTF_8), "AES"))
        }
        val plain = String(cipher.doFinal(rawBytes), Charsets.UTF_8)
        val parts = plain.split("-36cd479b6b5-")
        assertEquals(3, parts.size)
        assertEquals(path, parts[0])
        assertEquals(json, parts[1])
        assertEquals(32, parts[2].length)
    }

    @Test
    fun `netease audio quality resolves all 8 official tiers and formats stream badges`() {
        assertEquals(8, NeteaseAudioQuality.entries.size)
        assertEquals(NeteaseAudioQuality.JYMASTER, NeteaseAudioQuality.fromLevel("jymaster"))
        assertEquals(NeteaseAudioQuality.SKY, NeteaseAudioQuality.fromLevel("SKY"))
        assertEquals(NeteaseAudioQuality.EXHIGH, NeteaseAudioQuality.fromLevel("unknown"))

        val lossless = NeteaseStreamInfo(
            url = "https://example.com/a.flac",
            actualLevel = "lossless",
            bitrate = 960000,
            type = "flac",
            sizeBytes = 32_000_000L,
            isTrial = false,
        )
        assertEquals("SQ · FLAC · 960kbps", lossless.displayBadge)
    }
}
