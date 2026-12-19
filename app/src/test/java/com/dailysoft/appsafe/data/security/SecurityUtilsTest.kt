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
}