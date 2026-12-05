package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    val appTagline = context.getString(R.string.app_tagline)
    assertEquals("Gulmate", appName)
    assertEquals("Find Your Soulmate", appTagline)
  }

  @Test
  fun `verify Gulmate branding in privacy policy`() {
    val dialogPolicy = com.example.ui.components.PRIVACY_POLICY_FULL_TEXT
    val screenPolicy = com.example.ui.screens.PRIVACY_POLICY_FULL_TEXT_CONTENT
    listOf(dialogPolicy, screenPolicy).forEach { policy ->
      org.junit.Assert.assertTrue(policy.contains("Gulmate"))
      org.junit.Assert.assertFalse(policy.contains("Bandhan", ignoreCase = true))
      org.junit.Assert.assertFalse(policy.contains("Restacks", ignoreCase = true))
    }
  }

  @Test
  fun `verify application package name`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("com.Rishtex.app", context.packageName)
  }
}
