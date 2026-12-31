package com.nexuspyr.musicpro.util

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlin.experimental.xor

/**
 * Pure JVM NCM format validator and stream decryptor (AES-128-ECB + modified RC4 S-box).
 * Decoupled from Android framework APIs for deterministic JUnit verification.
 */
object NcmUtils {

    private val MAGIC_HEADER = byteArrayOf(
        0x43, 0x54, 0x45, 0x4E, 0x46, 0x44, 0x41, 0x4D, // "CTENFDAM"
    )

    private val CORE_KEY = byteArrayOf(
        0x68, 0x7A, 0x48, 0x52, 0x41, 0x6D, 0x73, 0x6F,
        0x35, 0x6B, 0x30, 0x75, 0x55, 0x59, 0x65, 0x2D,
    )

    private const val KEY_PREFIX_LEN = 17 // "neteasecloudmusic"
    private const val STREAM_BUFFER_SIZE = 32 * 1024

    fun isValidNcmHeader(bytes: ByteArray): Boolean {
        if (bytes.size < MAGIC_HEADER.size) return false
        for (i in MAGIC_HEADER.indices) {
            if (bytes[i] != MAGIC_HEADER[i]) return false
        }
        return true
    }

    fun convertNcm(input: InputStream, output: OutputStream): Boolean {
        val bis = BufferedInputStream(input)
        val bos = BufferedOutputStream(output)
        return try {
            val header = readFully(bis, MAGIC_HEADER.size)
            if (!isValidNcmHeader(header)) return false

            // 2-byte format gap
            skipExact(bis, 2L)

            // 1. Key block (RC4 seed encrypted with AES-128-ECB and XOR 0x64)
            val keyDataLen = readLittleEndianInt(bis)
            if (keyDataLen <= 0 || keyDataLen > 4096) return false
            val keyData = readFully(bis, keyDataLen)
            for (i in keyData.indices) {
                keyData[i] = keyData[i] xor 0x64
            }
            val decryptedKey = decryptAesEcb(keyData, CORE_KEY)
            if (decryptedKey.size <= KEY_PREFIX_LEN) return false
            val rc4Key = decryptedKey.copyOfRange(KEY_PREFIX_LEN, decryptedKey.size)
            val keyBox = buildKeyBox(rc4Key)

            // 2. Metadata block (optional)
            val metaDataLen = readLittleEndianInt(bis)
            if (metaDataLen < 0) return false
            if (metaDataLen > 0) skipExact(bis, metaDataLen.toLong())

            // 3. CRC32 (4 bytes) + gap (5 bytes)
            skipExact(bis, 9L)

            // 4. Embedded cover art block
            val imageLen = readLittleEndianInt(bis)
            if (imageLen < 0) return false
            if (imageLen > 0) skipExact(bis, imageLen.toLong())

            // 5. Decrypt audio payload using precomputed 256-byte RC4 key box
            val buffer = ByteArray(STREAM_BUFFER_SIZE)
            var streamOffset = 0
            while (true) {
                val bytesRead = bis.read(buffer)
                if (bytesRead == -1) break
                for (i in 0 until bytesRead) {
                    val keyIndex = (streamOffset + i) and 0xFF
                    buffer[i] = buffer[i] xor keyBox[keyIndex]
                }
                bos.write(buffer, 0, bytesRead)
                streamOffset = (streamOffset + bytesRead) and 0xFF
            }
            bos.flush()
            true
        } catch (_: Exception) {
            false
        }
    }

    internal fun buildKeyBox(key: ByteArray): ByteArray {
        val box = ByteArray(256) { it.toByte() }
        var j = 0
        for (i in 0..255) {
            val boxI = box[i].toInt() and 0xFF
            val keyI = key[i % key.size].toInt() and 0xFF
            j = (j + boxI + keyI) and 0xFF
            val tmp = box[i]
            box[i] = box[j]
            box[j] = tmp
        }
        return ByteArray(256) { i ->
            val idx = (i + 1) and 0xFF
            val a = box[idx].toInt() and 0xFF
            val b = box[(idx + a) and 0xFF].toInt() and 0xFF
            box[(a + b) and 0xFF]
        }
    }

    private fun decryptAesEcb(data: ByteArray, key: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"))
        return cipher.doFinal(data)
    }

    private fun readLittleEndianInt(input: InputStream): Int {
        val bytes = readFully(input, 4)
        return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).int
    }

    private fun readFully(input: InputStream, count: Int): ByteArray {
        val buffer = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(buffer, offset, count - offset)
            if (read == -1) throw EOFException("Unexpected EOF after $offset/$count bytes")
            offset += read
        }
        return buffer
    }

    private fun skipExact(input: InputStream, count: Long) {
        var remaining = count
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                if (input.read() == -1) throw EOFException("Unexpected EOF while skipping $count bytes")
                remaining--
            }
        }
    }
}
