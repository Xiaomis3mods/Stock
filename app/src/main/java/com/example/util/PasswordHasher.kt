package com.example.util

import java.security.MessageDigest
import java.security.SecureRandom

object PasswordHasher {
    private const val SALT_BYTES = 16
    private const val ITERATIONS = 10_000
    private val random = SecureRandom()

    fun hashPassword(password: String): String {
        val salt = ByteArray(SALT_BYTES)
        random.nextBytes(salt)
        val saltHex = bytesToHex(salt)
        val derived = derive(password, salt)
        return "$saltHex:${bytesToHex(derived)}"
    }

    fun verifyPassword(candidate: String, stored: String): Boolean {
        val parts = stored.split(":")
        if (parts.size != 2) return false
        return runCatching {
            val salt = hexToBytes(parts[0])
            val expected = hexToBytes(parts[1])
            val actual = derive(candidate, salt)
            MessageDigest.isEqual(actual, expected)
        }.getOrDefault(false)
    }

    private fun derive(password: String, salt: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        val pwdBytes = password.toByteArray(Charsets.UTF_8)
        digest.update(salt)
        var current = digest.digest(pwdBytes)
        repeat(ITERATIONS - 1) {
            digest.reset()
            digest.update(salt)
            current = digest.digest(current)
        }
        return current
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append(HEX_CHARS[v ushr 4])
            sb.append(HEX_CHARS[v and 0x0F])
        }
        return sb.toString()
    }

    private fun hexToBytes(hex: String): ByteArray {
        require(hex.length % 2 == 0)
        val out = ByteArray(hex.length / 2)
        var i = 0
        while (i < hex.length) {
            val hi = Character.digit(hex[i], 16)
            val lo = Character.digit(hex[i + 1], 16)
            require(hi >= 0 && lo >= 0)
            out[i / 2] = ((hi shl 4) + lo).toByte()
            i += 2
        }
        return out
    }

    private const val HEX_CHARS = "0123456789abcdef"
}
