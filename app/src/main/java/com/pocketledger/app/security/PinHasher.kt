package com.pocketledger.app.security

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Salted PBKDF2-HMAC-SHA256 PIN hashing (constant-time verify). */
object PinHasher {
    private const val ITERATIONS = 100_000
    private const val KEY_LENGTH = 256

    fun hashPin(pin: String): Pair<String, String> {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val hash = derive(pin, salt)
        val enc = Base64.getEncoder()
        return enc.encodeToString(hash) to enc.encodeToString(salt)
    }

    fun verify(pin: String, storedHash: String, storedSalt: String): Boolean {
        if (storedHash.isBlank() || storedSalt.isBlank()) return false
        return try {
            val dec = Base64.getDecoder()
            val salt = dec.decode(storedSalt)
            val expected = dec.decode(storedHash)
            val actual = derive(pin, salt)
            constantTimeEquals(expected, actual)
        } catch (_: Exception) {
            false
        }
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }
}
