package com.tfdev.easyfamilykata.storage

import android.os.Build
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal object AccountSecurity {
    private val random = SecureRandom()
    private const val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val MODERN = "PBKDF2WithHmacSHA256"
    private const val LEGACY = "PBKDF2WithHmacSHA1"

    fun code(length: Int): String = buildString {
        repeat(length) { append(alphabet[random.nextInt(alphabet.length)]) }
    }

    fun salt() = ByteArray(16).also(random::nextBytes)
    fun digest(value: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))

    // Android 7.x lacks the SHA-256 PBKDF2 provider. Store the method with each hash
    // so the same password still works after a system upgrade.
    fun method() = if (Build.VERSION.SDK_INT >= 26) MODERN else LEGACY

    fun derive(password: String, salt: ByteArray, method: String): ByteArray {
        val iterations = when (method) {
            MODERN -> 600_000
            LEGACY -> 1_400_000
            else -> error("Unsupported password format")
        }
        val chars = password.toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance(method).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }
}
