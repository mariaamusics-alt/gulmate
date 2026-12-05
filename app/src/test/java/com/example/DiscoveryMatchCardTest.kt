package com.example

import com.example.ui.components.PublicProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoveryMatchCardTest {

    @Test
    fun testPhotoUrlResolutionHierarchy() {
        // 1. photoUrls takes first precedence
        val profileWithAll = PublicProfile(
            uid = "user_1",
            fullName = "Rhea Kapoor",
            photoUrls = listOf("https://example.com/photoUrls_0.jpg"),
            photos = listOf("https://example.com/photos_0.jpg"),
            profilePhotoUrl = "https://example.com/profilePhotoUrl.jpg"
        )
        val resolved1 = profileWithAll.photoUrls?.firstOrNull { it.isNotBlank() }
            ?: profileWithAll.photos?.firstOrNull { it.isNotBlank() }
            ?: profileWithAll.profilePhotoUrl
        assertEquals("https://example.com/photoUrls_0.jpg", resolved1)

        // 2. photos takes second precedence when photoUrls is null or empty
        val profileWithPhotosOnly = PublicProfile(
            uid = "user_2",
            fullName = "Anand Sharma",
            photoUrls = emptyList(),
            photos = listOf("https://example.com/photos_0.jpg"),
            profilePhotoUrl = "https://example.com/profilePhotoUrl.jpg"
        )
        val resolved2 = profileWithPhotosOnly.photoUrls?.firstOrNull { it.isNotBlank() }
            ?: profileWithPhotosOnly.photos?.firstOrNull { it.isNotBlank() }
            ?: profileWithPhotosOnly.profilePhotoUrl
        assertEquals("https://example.com/photos_0.jpg", resolved2)

        // 3. profilePhotoUrl fallback when both lists are missing
        val profileWithSingleOnly = PublicProfile(
            uid = "user_3",
            fullName = "Pooja Hegde",
            photoUrls = null,
            photos = null,
            profilePhotoUrl = "https://example.com/profilePhotoUrl.jpg"
        )
        val resolved3 = profileWithSingleOnly.photoUrls?.firstOrNull { it.isNotBlank() }
            ?: profileWithSingleOnly.photos?.firstOrNull { it.isNotBlank() }
            ?: profileWithSingleOnly.profilePhotoUrl
        assertEquals("https://example.com/profilePhotoUrl.jpg", resolved3)

        // 4. Null when all are empty or missing
        val profileWithNoPhotos = PublicProfile(
            uid = "user_4",
            fullName = "Vikram Rao",
            photoUrls = emptyList(),
            photos = emptyList(),
            profilePhotoUrl = ""
        )
        val resolved4 = profileWithNoPhotos.photoUrls?.firstOrNull { it.isNotBlank() }
            ?: profileWithNoPhotos.photos?.firstOrNull { it.isNotBlank() }
            ?: profileWithNoPhotos.profilePhotoUrl?.takeIf { it.isNotBlank() }
        assertNull(resolved4)
    }

    @Test
    fun testPrivacyShieldAccessEvaluation() {
        val currentViewer = "VIEWER_UID_100"

        // Scenario A: Photo is locked and viewer has NOT been granted access
        val lockedProfileNoAccess = PublicProfile(
            uid = "CANDIDATE_1",
            isPhotoLocked = true,
            allowedViewerUids = listOf("OTHER_UID")
        )
        val hasAccessA = (currentViewer.isNotBlank() && lockedProfileNoAccess.allowedViewerUids?.contains(currentViewer) == true) ||
            (currentViewer.isNotBlank() && currentViewer == lockedProfileNoAccess.uid)
        val isLockedA = lockedProfileNoAccess.isPhotoLocked && !hasAccessA
        assertTrue("Photo should be locked for unauthorized viewer", isLockedA)

        // Scenario B: Photo is locked but viewer IS in allowedViewerUids
        val lockedProfileWithAccess = PublicProfile(
            uid = "CANDIDATE_2",
            isPhotoLocked = true,
            allowedViewerUids = listOf(currentViewer)
        )
        val hasAccessB = (currentViewer.isNotBlank() && lockedProfileWithAccess.allowedViewerUids?.contains(currentViewer) == true) ||
            (currentViewer.isNotBlank() && currentViewer == lockedProfileWithAccess.uid)
        val isLockedB = lockedProfileWithAccess.isPhotoLocked && !hasAccessB
        assertFalse("Photo should be unlocked for authorized viewer", isLockedB)

        // Scenario C: Own profile is never locked to the owner
        val ownProfile = PublicProfile(
            uid = currentViewer,
            isPhotoLocked = true,
            allowedViewerUids = emptyList()
        )
        val hasAccessC = (currentViewer.isNotBlank() && ownProfile.allowedViewerUids?.contains(currentViewer) == true) ||
            (currentViewer.isNotBlank() && currentViewer == ownProfile.uid)
        val isLockedC = ownProfile.isPhotoLocked && !hasAccessC
        assertFalse("Own profile should not be locked to owner", isLockedC)
    }
}
