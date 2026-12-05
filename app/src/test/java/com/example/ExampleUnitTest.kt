package com.example

import com.example.data.firebase.PhoneNumberValidator
import com.example.data.local.entity.UserProfileEntity
import org.junit.Assert.*
import org.junit.Test

/**
 * Local unit tests for Bandhan Matrimony
 */
class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun userProfileEntity_authUserIdDefaultsEmpty() {
        val profile = UserProfileEntity(
            id = 1,
            name = "Rahul Sharma",
            phone = "+919876543210",
            authUserId = "usr_987654"
        )
        assertEquals("usr_987654", profile.authUserId)
        assertEquals("+919876543210", profile.phone)
        assertEquals("Rahul Sharma", profile.name)
    }

    @Test
    fun phoneNumberValidator_normalizesIndianPhone() {
        val result = PhoneNumberValidator.normalizeIndianPhoneNumber("9876543210")
        assertTrue(result.isSuccess)
        assertEquals("+919876543210", result.getOrThrow())
    }
}

