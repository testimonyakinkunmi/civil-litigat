package com.example.data

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PasswordHasher {
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    fun generateSaltBase64(): String {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        return bytesToHex(salt)
    }

    fun hashPassword(password: String, saltEncoded: String): String {
        val salt = hexToBytes(saltEncoded)
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val hash = skf.generateSecret(spec).encoded
            bytesToHex(hash)
        } finally {
            spec.clearPassword()
        }
    }

    fun verifyPassword(password: String, saltEncoded: String, expectedHashEncoded: String): Boolean {
        if (password.isEmpty() || saltEncoded.isBlank() || expectedHashEncoded.isBlank()) return false
        return try {
            val computed = hexToBytes(hashPassword(password, saltEncoded))
            val expected = hexToBytes(expectedHashEncoded)
            MessageDigest.isEqual(computed, expected)
        } catch (_: Exception) {
            false
        }
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val hexChars = "0123456789abcdef"
        val result = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val i = b.toInt() and 0xFF
            result.append(hexChars[i ushr 4])
            result.append(hexChars[i and 0x0F])
        }
        return result.toString()
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim()
        require(clean.length % 2 == 0 && clean.isNotEmpty()) { "Invalid hex encoding" }
        return ByteArray(clean.length / 2) { idx ->
            clean.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
    }
}
