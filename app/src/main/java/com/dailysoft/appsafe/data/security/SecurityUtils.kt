package com.dailysoft.appsafe.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.SecretKeyFactory

/**
 * Cryptographic utility class providing secure PBKDF2 credential hashing,
 * salt generation, and Android Keystore master key wrapping for SQLCipher database protection.
 */
object SecurityUtils {

    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH = 256
    private const val SALT_BYTES = 16

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEYSTORE_KEY_ALIAS = "AppSafeMasterDatabaseKey"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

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
     */
    fun hashCredential(rawPin: String, saltBase64: String): String {
        val salt = Base64.getDecoder().decode(saltBase64)
        val spec = PBEKeySpec(rawPin.toCharArray(), salt, ITERATIONS, KEY_LENGTH)
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
        val hash = factory.generateSecret(spec).encoded
        return Base64.getEncoder().encodeToString(hash)
    }

    /**
     * Verifies if a raw PIN matches the stored hash given the salt.
     */
    fun verifyCredential(rawPin: String, saltBase64: String, expectedHashBase64: String): Boolean {
        val computedHash = hashCredential(rawPin, saltBase64)
        return computedHash == expectedHashBase64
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