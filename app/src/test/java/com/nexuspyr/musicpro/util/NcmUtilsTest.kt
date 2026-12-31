package com.nexuspyr.musicpro.util

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlin.experimental.xor

class NcmUtilsTest {

    @Test
    fun `rejects non-NCM streams cleanly`() {
        val bogus = ByteArrayInputStream("NOT_AN_NCM_FILE".toByteArray())
        val out = ByteArrayOutputStream()
        assertFalse(NcmUtils.convertNcm(bogus, out))
        assertEqualsSize(0, out.size())
    }

    @Test
    fun `decrypts synthetic valid NCM stream end-to-end`() {
        val rc4Seed = "test-rc4-seed-key-123456".toByteArray(Charsets.UTF_8)
        val plainAudio = "ID3\u0003\u0000SYNTHETIC_MP3_AUDIO_PAYLOAD_FOR_TESTING_1234567890".toByteArray()

        // Build synthetic NCM binary matching the exact specification
        val coreKey = byteArrayOf(
            0x68, 0x7A, 0x48, 0x52, 0x41, 0x6D, 0x73, 0x6F,
            0x35, 0x6B, 0x30, 0x75, 0x55, 0x59, 0x65, 0x2D,
        )
        val rawKeyPayload = "neteasecloudmusic".toByteArray(Charsets.UTF_8) + rc4Seed
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(coreKey, "AES"))
        }
        val encryptedKey = cipher.doFinal(rawKeyPayload).map { it xor 0x64 }.toByteArray()

        val keyBox = NcmUtils.buildKeyBox(rc4Seed)
        val encryptedAudio = ByteArray(plainAudio.size) { i ->
            plainAudio[i] xor keyBox[i and 0xFF]
        }

        val ncmStream = ByteArrayOutputStream().apply {
            write("CTENFDAM".toByteArray(Charsets.US_ASCII))
            write(byteArrayOf(0x00, 0x00)) // 2-byte gap
            write(leInt(encryptedKey.size))
            write(encryptedKey)
            write(leInt(0)) // metadata len = 0
            write(ByteArray(9)) // CRC32 (4) + gap (5)
            write(leInt(0)) // image len = 0
            write(encryptedAudio)
        }.toByteArray()

        val output = ByteArrayOutputStream()
        assertTrue(NcmUtils.convertNcm(ByteArrayInputStream(ncmStream), output))
        assertArrayEquals(plainAudio, output.toByteArray())
    }

    private fun leInt(value: Int): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array()

    private fun assertEqualsSize(expected: Int, actual: Int) {
        org.junit.Assert.assertEquals(expected, actual)
    }
}
