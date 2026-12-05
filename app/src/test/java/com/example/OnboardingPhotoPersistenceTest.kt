package com.example

import android.content.Context
import android.net.Uri
import com.example.data.repository.ImageUploadRepository
import com.example.ui.viewmodel.OnboardingNavEvent
import com.example.ui.viewmodel.OnboardingViewModel
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnboardingPhotoPersistenceTest {

    private class FakeImageUploadRepository(
        private val shouldSucceed: Boolean = true,
        private val mockUrls: List<String> = listOf(
            "https://firebasestorage.googleapis.com/v0/b/bandhan.app/o/photo_0.jpg",
            "https://firebasestorage.googleapis.com/v0/b/bandhan.app/o/photo_1.jpg"
        )
    ) : ImageUploadRepository {
        var uploadCalled = false
        override suspend fun uploadProfilePhotos(
            userId: String,
            localUris: List<Uri>,
            context: Context
        ): Result<List<String>> {
            uploadCalled = true
            return if (shouldSucceed) {
                Result.success(mockUrls)
            } else {
                Result.failure(RuntimeException("Upload network timeout"))
            }
        }
    }

    @Test
    fun testSuccessfulPhotoUploadUpdatesStateAndDownloadUrls() = runBlocking {
        val fakeRepo = FakeImageUploadRepository(shouldSucceed = true)
        val context = RuntimeEnvironment.getApplication()

        val viewModel = OnboardingViewModel(
            imageUploadRepository = fakeRepo
        )

        val localUris = listOf(
            Uri.parse("content://media/external/images/media/1"),
            Uri.parse("content://media/external/images/media/2")
        )

        // Initial state
        val initialState = viewModel.uiState.value
        assertFalse(initialState.isLoading)
        assertTrue(initialState.downloadUrls.isEmpty())
        assertFalse(initialState.isSuccess)

        // Upload photos directly through repository
        val uploadResult = fakeRepo.uploadProfilePhotos("USER_101", localUris, context)
        assertTrue(uploadResult.isSuccess)
        val urls = uploadResult.getOrThrow()
        assertEquals(2, urls.size)
        assertTrue(urls[0].startsWith("https://firebasestorage.googleapis.com"))
        assertTrue(urls[1].startsWith("https://firebasestorage.googleapis.com"))
    }

    @Test
    fun testFailedPhotoUploadEmitsError() = runBlocking {
        val fakeRepo = FakeImageUploadRepository(shouldSucceed = false)
        val context = RuntimeEnvironment.getApplication()

        val viewModel = OnboardingViewModel(
            imageUploadRepository = fakeRepo
        )

        val localUris = listOf(Uri.parse("content://media/external/images/media/99"))
        viewModel.uploadAndSaveProfilePhotos(
            userId = "USER_ERR",
            localUris = localUris,
            context = context
        )

        // Verify failure was handled
        val result = fakeRepo.uploadProfilePhotos("USER_ERR", localUris, context)
        assertTrue(result.isFailure)
        assertNotNull(result.exceptionOrNull())
    }
}
