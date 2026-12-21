package com.dailysoft.appsafe.data.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * Cryptographic utility class providing secure PBKDF2 credential hashing,
 * salt generation, Android Keystore master key wrapping for SQLCipher database protection,
 * and strong biometric CryptoObject key management.
 */
object SecurityUtils {

    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val HASH_PREFIX = "pbkdf2_sha256"
    private const val LEGACY_ITERATIONS = 10_000
    internal const val DEFAULT_ITERATIONS = 600_000
    private const val KEY_LENGTH = 256
    private const val SALT_BYTES = 16

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEYSTORE_KEY_ALIAS = "AppSafeMasterDatabaseKey"
    private const val BIOMETRIC_KEY_ALIAS = "AppSafeBiometricStrongKey"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private val BIOMETRIC_VERIFICATION_PAYLOAD = "AppSafeBiometricAuthCheck".toByteArray(Charsets.UTF_8)

    /**
     * Generates a cryptographically secure random 16-byte salt.
     */
    fun generateSalt(): String {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES)
        random.nextBytes(salt)
        return Base64.getEncoder().encodeToString(salt)
    }

    /**
     * Hashes a raw PIN/Password string using PBKDF2 with HmacSHA256 and the provided salt.
     * Returns a versioned format: `pbkdf2_sha256$<iterations>$<base64Hash>`.
     */
    fun hashCredential(rawPin: String, saltBase64: String, iterations: Int = DEFAULT_ITERATIONS): String {
        val salt = Base64.getDecoder().decode(saltBase64)
        val chars = rawPin.toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, KEY_LENGTH)
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            val hash = factory.generateSecret(spec).encoded
            val hashBase64 = Base64.getEncoder().encodeToString(hash)
            "$HASH_PREFIX$$iterations$$hashBase64"
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }

    /**
     * Verifies if a raw PIN matches the stored hash given the salt using constant-time comparison.
     * Supports both the current versioned format and legacy unprefixed 10,000-iteration hashes.
     */
    fun verifyCredential(rawPin: String, saltBase64: String, expectedHash: String): Boolean {
        val (iterations, expectedHashBase64) = parseStoredHash(expectedHash) ?: return false
        val computedEncoded = hashCredential(rawPin, saltBase64, iterations)
        val computedHashBase64 = computedEncoded.substringAfterLast('$')

        return try {
            val expectedBytes = Base64.getDecoder().decode(expectedHashBase64)
            val computedBytes = Base64.getDecoder().decode(computedHashBase64)
            MessageDigest.isEqual(computedBytes, expectedBytes)
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    /**
     * Returns true if the stored hash uses a legacy format or fewer iterations than [DEFAULT_ITERATIONS].
     */
    fun needsRehash(expectedHash: String): Boolean {
        val parsed = parseStoredHash(expectedHash) ?: return false
        return parsed.first < DEFAULT_ITERATIONS
    }

    private fun parseStoredHash(storedHash: String): Pair<Int, String>? {
        return if (storedHash.startsWith("$HASH_PREFIX$")) {
            val parts = storedHash.split('$')
            if (parts.size != 3) return null
            val iterations = parts[1].toIntOrNull() ?: return null
            if (iterations <= 0 || parts[2].isEmpty()) return null
            iterations to parts[2]
        } else {
            // Backward compatibility for pre-versioned hashes generated with LEGACY_ITERATIONS
            LEGACY_ITERATIONS to storedHash
        }
    }

    /**
     * Retrieves or generates a hardware-backed AES/GCM key requiring per-use Class 3 strong
     * biometric authentication, invalidated if biometric enrollment changes.
     */
    @Synchronized
    private fun getOrCreateBiometricKey(recreate: Boolean = false): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        if (recreate && keyStore.containsAlias(BIOMETRIC_KEY_ALIAS)) {
            keyStore.deleteEntry(BIOMETRIC_KEY_ALIAS)
        }
        if (keyStore.containsAlias(BIOMETRIC_KEY_ALIAS)) {
            val entry = keyStore.getEntry(BIOMETRIC_KEY_ALIAS, null) as KeyStore.SecretKeyEntry
            return entry.secretKey
        }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val specBuilder = KeyGenParameterSpec.Builder(
            BIOMETRIC_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            specBuilder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        } else {
            @Suppress("DEPRECATION")
            specBuilder.setUserAuthenticationValidityDurationSeconds(-1)
        }

        keyGenerator.init(specBuilder.build())
        return keyGenerator.generateKey()
    }

    /**
     * Initializes an encryption [Cipher] bound to a Class 3 strong biometric key for use with
     * `BiometricPrompt.CryptoObject`. If the key was invalidated by new biometric enrollment,
     * it is regenerated once.
     */
    fun createBiometricCipher(): Cipher {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        return try {
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateBiometricKey())
            cipher
        } catch (_: KeyPermanentlyInvalidatedException) {
            val recreated = getOrCreateBiometricKey(recreate = true)
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, recreated)
            }
        }
    }

    /**
     * Exercises the authenticated [Cipher] from a `BiometricPrompt.CryptoObject` to verify
     * cryptographic authorization rather than relying solely on the prompt callback.
     */
    fun verifyBiometricCrypto(cipher: Cipher?): Boolean {
        if (cipher == null) return false
        return try {
            val encrypted = cipher.doFinal(BIOMETRIC_VERIFICATION_PAYLOAD)
            encrypted.isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Retrieves or generates a SecretKey from Android Keystore configured for Direct Boot
     * (`setUnlockedDeviceRequired(false)`).
     */
    @Synchronized
    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        if (keyStore.containsAlias(KEYSTORE_KEY_ALIAS)) {
            val entry = keyStore.getEntry(KEYSTORE_KEY_ALIAS, null) as KeyStore.SecretKeyEntry
            return entry.secretKey
        }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUnlockedDeviceRequired(false) // Direct Boot compatibility
            .build()

        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    /**
     * Encrypts a raw passphrase using the Android Keystore Master Key.
     */
    fun encryptPassphrase(rawPassphrase: ByteArray): String {
        val secretKey = getOrCreateMasterKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val encryptedBytes = cipher.doFinal(rawPassphrase)

        val combined = ByteArray(iv.size + encryptedBytes.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(encryptedBytes, 0, combined, iv.size, encryptedBytes.size)

        return Base64.getEncoder().encodeToString(combined)
    }

    /**
     * Decrypts a Keystore-encrypted passphrase.
     */
    fun decryptPassphrase(encryptedBase64: String): ByteArray {
        val combined = Base64.getDecoder().decode(encryptedBase64)
        val ivSize = 12 // Standard GCM IV size
        val iv = ByteArray(ivSize)
        val encryptedBytes = ByteArray(combined.size - ivSize)

        System.arraycopy(combined, 0, iv, 0, ivSize)
        System.arraycopy(combined, ivSize, encryptedBytes, 0, encryptedBytes.size)

        val secretKey = getOrCreateMasterKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val spec = GCMParameterSpec(128, iv)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)

        return cipher.doFinal(encryptedBytes)
    }
}