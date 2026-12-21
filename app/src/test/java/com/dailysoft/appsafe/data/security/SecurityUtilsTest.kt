package com.dailysoft.appsafe.data.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityUtilsTest {

    @Test
    fun generateSalt_returnsNonEmptyString() {
        val salt = SecurityUtils.generateSalt()
        assertNotNull(salt)
        assertTrue(salt.isNotEmpty())
    }

    @Test
    fun verifyCredential_correctPin_returnsTrue() {
        val rawPin = "1234"
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashCredential(rawPin, salt)

        val isValid = SecurityUtils.verifyCredential("1234", salt, hash)
        assertTrue(isValid)
    }

    @Test
    fun verifyCredential_incorrectPin_returnsFalse() {
        val rawPin = "1234"
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashCredential(rawPin, salt)

        val isValid = SecurityUtils.verifyCredential("9999", salt, hash)
        assertFalse(isValid)
    }

    @Test
    fun hashCredential_usesVersionedHighIterationFormat() {
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashCredential("4321", salt)

        assertTrue(hash.startsWith("pbkdf2_sha256\$${SecurityUtils.DEFAULT_ITERATIONS}\$"))
        assertFalse(SecurityUtils.needsRehash(hash))
    }

    @Test
    fun verifyCredential_legacyUnprefixedHash_verifiesAndRequestsRehash() {
        val rawPin = "5678"
        val salt = SecurityUtils.generateSalt()
        val legacyHash = SecurityUtils.hashCredential(rawPin, salt, iterations = 10_000)
            .substringAfterLast('$')

        assertTrue(SecurityUtils.verifyCredential(rawPin, salt, legacyHash))
        assertFalse(SecurityUtils.verifyCredential("0000", salt, legacyHash))
        assertTrue(SecurityUtils.needsRehash(legacyHash))
    }
}