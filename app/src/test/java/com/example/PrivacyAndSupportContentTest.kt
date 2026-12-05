package com.example

import com.example.ui.screens.GULMATE_CONTACT_EMAIL
import com.example.ui.screens.GULMATE_SUPPORT_FAQS
import com.example.ui.screens.GULMATE_WEBSITE_URL
import com.example.ui.screens.HELP_SUPPORT_EMAIL_URI
import com.example.ui.screens.PRIVACY_POLICY_FULL_TEXT_CONTENT
import com.example.ui.screens.PRIVACY_POLICY_LAST_UPDATED
import com.example.ui.screens.SAFETY_REPORT_EMAIL_URI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyAndSupportContentTest {

    @Test
    fun privacyPolicy_containsRequiredIndianLawAndGooglePlaySections() {
        val text = PRIVACY_POLICY_FULL_TEXT_CONTENT
        assertEquals("Last Updated: December 2026", PRIVACY_POLICY_LAST_UPDATED)
        assertEquals("https://gulmate.com", GULMATE_WEBSITE_URL)
        assertEquals("gulmatecom@gmail.com", GULMATE_CONTACT_EMAIL)

        assertTrue(text.contains("Privacy Policy – Gulmate"))
        assertTrue(text.contains("Last Updated: December 2026"))
        assertTrue(text.contains("18+ Only"))
        assertTrue(text.contains("DPDP Act, 2023"))
        assertTrue(text.contains("Information Technology Act, 2000"))
        assertTrue(text.contains("Child Sexual Abuse and Exploitation (CSAE)"))
        assertTrue(text.contains("Grievance Officer, Gulmate"))
        assertTrue(text.contains("7–15 business days"))
        assertTrue(text.contains("24–48 hours"))
        assertTrue(text.contains("never sell"))
        assertFalse(text.contains("Bandhan", ignoreCase = true))
        assertFalse(text.contains("Restacks", ignoreCase = true))
    }

    @Test
    fun helpSupport_containsRequiredContactUrisAndFaqs() {
        assertEquals(
            "mailto:gulmatecom@gmail.com?subject=Gulmate%20Support%20Request",
            HELP_SUPPORT_EMAIL_URI
        )
        assertEquals(
            "mailto:gulmatecom@gmail.com?subject=Urgent%3A%20Safety%20%2F%20Abuse%20Report%20-%20Gulmate",
            SAFETY_REPORT_EMAIL_URI
        )

        assertEquals(4, GULMATE_SUPPORT_FAQS.size)
        val questions = GULMATE_SUPPORT_FAQS.map { it.question }
        assertTrue(questions.contains("How do I verify my profile?"))
        assertTrue(questions.contains("How do I report a fake or suspicious profile?"))
        assertTrue(questions.contains("Is my phone number and personal data safe?"))
        assertTrue(questions.contains("How do I permanently delete my Gulmate account?"))
        assertTrue(GULMATE_SUPPORT_FAQS.all { it.answer.isNotBlank() })
    }
}
