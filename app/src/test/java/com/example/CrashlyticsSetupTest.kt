package com.example

import com.example.data.firebase.CrashlyticsManager
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CrashlyticsSetupTest {

    @Test
    fun testCrashlyticsManagerMethodsDoNotCrashWithoutFirebaseContext() {
        // In local JVM unit tests without full Google Play Services,
        // CrashlyticsManager should safely catch and handle errors without crashing the app.
        try {
            CrashlyticsManager.log("Test unit test log")
            CrashlyticsManager.recordException(IllegalStateException("Simulated non-fatal exception"), "Unit test execution")
            CrashlyticsManager.setUserId("test_uid_12345")
            CrashlyticsManager.setCustomKey("user_role", "BRIDE")
            CrashlyticsManager.setCustomKey("is_premium", true)
            CrashlyticsManager.clearUserId()
            assertTrue(true)
        } catch (e: Exception) {
            fail("CrashlyticsManager methods must handle uninitialized environments gracefully: ${e.message}")
        }
    }

    @Test
    fun testSimulateTestCrashThrowsExpectedException() {
        try {
            CrashlyticsManager.simulateTestCrash()
            fail("Expected RuntimeException to be thrown by simulateTestCrash")
        } catch (e: RuntimeException) {
            assertNotNull(e.message)
            assertTrue(e.message!!.contains("Firebase Crashlytics verification"))
        }
    }
}
