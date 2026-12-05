package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.data.firebase.storage.ProfilePhotoCompressor
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Repository responsible for uploading profile photos to Firebase Cloud Storage
 * and returning permanent, public HTTPS download URLs.
 */
interface ImageUploadRepository {
    /**
     * Uploads a list of local photo URIs to Firebase Storage and returns
     * permanent HTTPS download URLs.
     *
     * @param userId The UID of the profile owner.
     * @param localUris List of Android Uri references (content://, file://, or already remote https://).
     * @param context Android context used for content resolver stream access.
     * @return Result containing the list of permanent HTTPS download URLs.
     */
    suspend fun uploadProfilePhotos(
        userId: String,
        localUris: List<Uri>,
        context: Context
    ): Result<List<String>>
}

class DefaultImageUploadRepository(
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) : ImageUploadRepository {

    companion object {
        private const val TAG = "ImageUploadRepository"
        const val CONTENT_TYPE_JPEG = "image/jpeg"
    }

    /**
     * Iterates through local URIs, compresses them, uploads each to Firebase Cloud Storage,
     * awaits downloadUrl, and returns permanent HTTPS URLs (List<String>).
     */
    override suspend fun uploadProfilePhotos(
        userId: String,
        localUris: List<Uri>,
        context: Context
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        val sanitizedUserId = userId.trim()
        val authUser = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
        val authUid = authUser?.uid?.trim().orEmpty()
        if (authUid.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Please sign in with your verified phone number before uploading photos.")
            )
        }
        val effectiveUid = if (sanitizedUserId.isBlank() ||
            com.example.data.firebase.storage.FirebaseStoragePhotoUploader.isPlaceholderOrSyntheticUid(sanitizedUserId)
        ) {
            authUid
        } else if (sanitizedUserId != authUid) {
            return@withContext Result.failure(
                SecurityException("Authorization error: active session UID does not match profile owner UID.")
            )
        } else {
            sanitizedUserId
        }

        val downloadUrls = mutableListOf<String>()

        try {
            runCatching { authUser?.getIdToken(false)?.await() }
            val timestamp = System.currentTimeMillis()
            var tokenRefreshed = false

            for ((index, uri) in localUris.withIndex()) {
                val uriString = uri.toString().trim()
                if (uriString.isBlank()) continue

                // If URI is already an online permanent HTTPS URL, keep it directly without re-uploading
                if (uriString.startsWith("https://", ignoreCase = true) || uriString.startsWith("http://", ignoreCase = true)) {
                    downloadUrls.add(uriString)
                    continue
                }

                // Read and compress raw bytes from ContentResolver
                val rawBytes = try {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes()
                    } ?: throw IllegalStateException("Could not open input stream for URI: $uriString")
                } catch (e: Exception) {
                    Log.w(TAG, "Failed reading bytes from $uriString: ${e.message}")
                    null
                }

                if (rawBytes == null || rawBytes.isEmpty()) {
                    Log.w(TAG, "Skipping empty or unreadable photo at slot $index")
                    continue
                }

                // Client-side image compression and EXIF orientation correction
                val compressedBytes = ProfilePhotoCompressor.compressImage(rawBytes)

                val metadata = StorageMetadata.Builder()
                    .setContentType(CONTENT_TYPE_JPEG)
                    .setCustomMetadata("ownerUid", effectiveUid)
                    .setCustomMetadata("photoIndex", index.toString())
                    .build()

                // Candidate paths matching storage.rules
                val candidatePaths = listOf(
                    "users/$effectiveUid/photos/public/photo_${timestamp}_$index.jpg",
                    "users/$effectiveUid/photos/photo_${timestamp}_$index.jpg",
                    "profile_pictures/$effectiveUid/photo_${timestamp}_$index.jpg"
                )

                var uploadedUrl = ""
                for (storagePath in candidatePaths) {
                    try {
                        Log.d(TAG, "Uploading photo $index to $storagePath (${compressedBytes.size} bytes)")
                        val storageRef = storage.reference.child(storagePath)

                        storageRef.putBytes(compressedBytes, metadata).await()
                        val permanentUrl = storageRef.downloadUrl.await().toString()

                        if (permanentUrl.isNotBlank()) {
                            uploadedUrl = permanentUrl
                            Log.d(TAG, "Successfully uploaded photo $index to $storagePath, downloadUrl: $uploadedUrl")
                            break
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Upload attempt failed on path $storagePath: ${e.message}")
                        if (com.example.data.firebase.storage.FirebaseStoragePhotoUploader.isPermissionDeniedError(e) && !tokenRefreshed) {
                            tokenRefreshed = true
                            runCatching { authUser?.getIdToken(true)?.await() }
                        }
                    }
                }

                if (uploadedUrl.isNotBlank()) {
                    downloadUrls.add(uploadedUrl)
                } else {
                    Log.e(TAG, "All storage paths failed for photo $index from $uriString")
                }
            }

            if (downloadUrls.isEmpty() && localUris.any { it.toString().isNotBlank() }) {
                Result.failure(IllegalStateException("No photos could be uploaded to Firebase Storage."))
            } else {
                Result.success(downloadUrls)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to upload profile photos: ${e.message}", e)
            Result.failure(e)
        }
    }
}
