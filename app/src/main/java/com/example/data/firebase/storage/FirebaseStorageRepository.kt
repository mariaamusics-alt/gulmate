package com.example.data.firebase.storage

import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Interface defining Firebase Cloud Storage operations for Bandhan Matrimony profile photos.
 * Strictly enforces owner-only uploads/deletions and canonical UID path architecture.
 */
interface FirebaseStorageRepository {
    suspend fun uploadPublicPhoto(
        uid: String,
        imageBytes: ByteArray,
        mimeType: String = "image/jpeg"
    ): FirebaseStorageResult<PhotoUploadResult>

    suspend fun uploadPrivatePhoto(
        uid: String,
        imageBytes: ByteArray,
        mimeType: String = "image/jpeg"
    ): FirebaseStorageResult<PhotoUploadResult>

    suspend fun uploadVerificationPhoto(
        uid: String,
        imageBytes: ByteArray,
        mimeType: String = "image/jpeg"
    ): FirebaseStorageResult<PhotoUploadResult>

    suspend fun deletePhoto(
        uid: String,
        storagePathOrUrl: String
    ): FirebaseStorageResult<Unit>
}

/**
 * Production implementation of [FirebaseStorageRepository].
 */
class DefaultFirebaseStorageRepository(
    private val storage: FirebaseStorage = FirebaseStorage.getInstance(),
    private val authUidProvider: () -> String? = { FirebaseAuth.getInstance().currentUser?.uid }
) : FirebaseStorageRepository {

    override suspend fun uploadPublicPhoto(
        uid: String,
        imageBytes: ByteArray,
        mimeType: String
    ): FirebaseStorageResult<PhotoUploadResult> = withContext(Dispatchers.IO) {
        val authCheck = checkAuthorization(uid)
        if (authCheck != null) return@withContext authCheck

        try {
            val fileId = FirebaseStoragePathManager.generateUniqueFileId()
            val extension = if (mimeType.contains("png")) "png" else if (mimeType.contains("webp")) "webp" else "jpg"
            val candidatePaths = listOf(
                FirebaseStoragePathManager.getPublicPhotoPath(uid, fileId, extension),
                "users/${FirebaseStoragePathManager.sanitizeSegment(uid)}/photos/$fileId.$extension",
                "profile_pictures/${FirebaseStoragePathManager.sanitizeSegment(uid)}/$fileId.$extension"
            )
            val metadata = FirebaseStoragePathManager.createSafeMetadata(mimeType)

            val uploadResult = kotlinx.coroutines.withTimeoutOrNull(25000L) {
                uploadWith403Fallback(candidatePaths, imageBytes, metadata, isPublic = true, fileId = fileId)
            }

            if (uploadResult != null) {
                FirebaseStorageResult.Success(uploadResult)
            } else {
                FirebaseStorageResult.Error(
                    exception = java.util.concurrent.TimeoutException("Public photo upload timed out after 25s"),
                    userFriendlyMessage = "Photo upload timed out. Please try again."
                )
            }
        } catch (e: Exception) {
            val friendly = if (FirebaseStoragePhotoUploader.isPermissionDeniedError(e)) {
                "Cloud Storage permission denied (HTTP 403). Please ensure storage.rules are published in Firebase Console."
            } else {
                "Photo upload failed. Please try again."
            }
            FirebaseStorageResult.Error(
                exception = e,
                userFriendlyMessage = friendly
            )
        }
    }

    override suspend fun uploadPrivatePhoto(
        uid: String,
        imageBytes: ByteArray,
        mimeType: String
    ): FirebaseStorageResult<PhotoUploadResult> = withContext(Dispatchers.IO) {
        val authCheck = checkAuthorization(uid)
        if (authCheck != null) return@withContext authCheck

        try {
            val fileId = FirebaseStoragePathManager.generateUniqueFileId()
            val extension = if (mimeType.contains("png")) "png" else if (mimeType.contains("webp")) "webp" else "jpg"
            val path = FirebaseStoragePathManager.getPrivatePhotoPath(uid, fileId, extension)
            val retryPath = FirebaseStoragePathManager.getPrivatePhotoPath(uid, "${fileId}_r", extension)
            val metadata = FirebaseStoragePathManager.createSafeMetadata(mimeType)

            val uploadResult = kotlinx.coroutines.withTimeoutOrNull(25000L) {
                uploadWith403Fallback(listOf(path, retryPath), imageBytes, metadata, isPublic = false, fileId = fileId)
            }

            if (uploadResult != null) {
                FirebaseStorageResult.Success(uploadResult)
            } else {
                FirebaseStorageResult.Error(
                    exception = java.util.concurrent.TimeoutException("Private photo upload timed out after 25s"),
                    userFriendlyMessage = "Private photo upload timed out. Please try again."
                )
            }
        } catch (e: Exception) {
            val friendly = if (FirebaseStoragePhotoUploader.isPermissionDeniedError(e)) {
                "Cloud Storage permission denied (HTTP 403). Please ensure storage.rules are published in Firebase Console."
            } else {
                "Private photo upload failed. Please try again."
            }
            FirebaseStorageResult.Error(
                exception = e,
                userFriendlyMessage = friendly
            )
        }
    }

    override suspend fun uploadVerificationPhoto(
        uid: String,
        imageBytes: ByteArray,
        mimeType: String
    ): FirebaseStorageResult<PhotoUploadResult> = withContext(Dispatchers.IO) {
        val authCheck = checkAuthorization(uid)
        if (authCheck != null) return@withContext authCheck

        try {
            val fileId = FirebaseStoragePathManager.generateUniqueFileId()
            val extension = if (mimeType.contains("png")) "png" else if (mimeType.contains("webp")) "webp" else "jpg"
            val path = FirebaseStoragePathManager.getVerificationPhotoPath(uid, fileId, extension)
            val retryPath = FirebaseStoragePathManager.getVerificationPhotoPath(uid, "${fileId}_r", extension)
            val metadata = FirebaseStoragePathManager.createSafeMetadata(mimeType)

            val uploadResult = kotlinx.coroutines.withTimeoutOrNull(25000L) {
                uploadWith403Fallback(listOf(path, retryPath), imageBytes, metadata, isPublic = false, fileId = fileId)
            }

            if (uploadResult != null) {
                FirebaseStorageResult.Success(uploadResult)
            } else {
                FirebaseStorageResult.Error(
                    exception = java.util.concurrent.TimeoutException("Verification selfie upload timed out after 25s"),
                    userFriendlyMessage = "Verification selfie upload timed out. Please try again."
                )
            }
        } catch (e: Exception) {
            val friendly = if (FirebaseStoragePhotoUploader.isPermissionDeniedError(e)) {
                "Cloud Storage permission denied (HTTP 403). Please ensure storage.rules are published in Firebase Console."
            } else {
                "Verification selfie upload failed. Please try again."
            }
            FirebaseStorageResult.Error(
                exception = e,
                userFriendlyMessage = friendly
            )
        }
    }

    private suspend fun uploadWith403Fallback(
        candidatePaths: List<String>,
        imageBytes: ByteArray,
        metadata: com.google.firebase.storage.StorageMetadata,
        isPublic: Boolean,
        fileId: String
    ): PhotoUploadResult {
        var lastException: Exception? = null
        var refreshedToken = false
        for (path in candidatePaths) {
            try {
                val ref: StorageReference = storage.reference.child(path)
                ref.putBytes(imageBytes, metadata).awaitResult()
                val downloadUrl = ref.downloadUrl.awaitResult().toString()
                return PhotoUploadResult(
                    storagePath = path,
                    downloadUrl = downloadUrl,
                    fileId = fileId,
                    sizeBytes = imageBytes.size.toLong(),
                    isPublic = isPublic
                )
            } catch (e: Exception) {
                lastException = e
                if (FirebaseStoragePhotoUploader.isPermissionDeniedError(e)) {
                    if (!refreshedToken) {
                        refreshedToken = true
                        runCatching {
                            FirebaseAuth.getInstance().currentUser?.getIdToken(true)?.awaitResult()
                        }
                    }
                    continue
                }
                throw e
            }
        }
        throw (lastException ?: IllegalStateException("Photo upload failed across all candidate storage paths."))
    }

    override suspend fun deletePhoto(
        uid: String,
        storagePathOrUrl: String
    ): FirebaseStorageResult<Unit> = withContext(Dispatchers.IO) {
        val authCheck = checkAuthorization(uid)
        if (authCheck != null) return@withContext authCheck

        try {
            val normalizedPath = FirebaseStoragePathManager.normalizeStoragePath(storagePathOrUrl)
            if (normalizedPath == null || !FirebaseStoragePathManager.isPathOwnedByUser(normalizedPath, uid)) {
                return@withContext FirebaseStorageResult.Error(
                    exception = SecurityException("Cannot delete media: Path is not owned by user ($uid)"),
                    userFriendlyMessage = "Unable to delete photo. Permission denied."
                )
            }

            val ref = storage.reference.child(normalizedPath)
            try {
                ref.delete().awaitResult()
                FirebaseStorageResult.Success(Unit)
            } catch (e: Exception) {
                if (isObjectNotFoundError(e)) {
                    // Object does not exist in storage anymore; desired state reached
                    FirebaseStorageResult.Success(Unit)
                } else {
                    FirebaseStorageResult.Error(
                        exception = e,
                        userFriendlyMessage = "Photo deletion failed. Please try again."
                    )
                }
            }
        } catch (e: Exception) {
            FirebaseStorageResult.Error(
                exception = e,
                userFriendlyMessage = "Photo deletion failed. Please try again."
            )
        }
    }

    private fun isObjectNotFoundError(e: Exception): Boolean {
        if (e is com.google.firebase.storage.StorageException) {
            if (e.errorCode == com.google.firebase.storage.StorageException.ERROR_OBJECT_NOT_FOUND) {
                return true
            }
        }
        val msg = (e.message ?: "").lowercase()
        return msg.contains("object does not exist") || msg.contains("404") || msg.contains("not found")
    }

    private fun checkAuthorization(targetUid: String): FirebaseStorageResult.Error? {
        val currentAuthUid = authUidProvider()
        if (currentAuthUid.isNullOrBlank()) {
            return FirebaseStorageResult.Error(
                exception = IllegalStateException("Authentication required: No active Firebase Auth session"),
                userFriendlyMessage = "Please sign in to manage profile photos."
            )
        }
        if (targetUid.isBlank()) {
            return FirebaseStorageResult.Error(
                exception = IllegalArgumentException("Target UID cannot be blank"),
                userFriendlyMessage = "Invalid profile operation."
            )
        }
        if (currentAuthUid != targetUid) {
            return FirebaseStorageResult.Error(
                exception = SecurityException("UID mismatch: Authenticated UID ($currentAuthUid) does not match target ($targetUid)"),
                userFriendlyMessage = "Unauthorized photo action."
            )
        }
        return null
    }

    private fun normalizeStoragePath(storagePathOrUrl: String): String? {
        return FirebaseStoragePathManager.normalizeStoragePath(storagePathOrUrl)
    }
}

/**
 * Play services Task await helper for coroutines with 25-second safety timeout.
 */
private suspend fun <T> Task<T>.awaitResult(): T = kotlinx.coroutines.withTimeout(25000L) {
    suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { result ->
            if (continuation.isActive) continuation.resume(result)
        }
        addOnFailureListener { exception ->
            if (continuation.isActive) continuation.resumeWithException(exception)
        }
        addOnCanceledListener {
            if (continuation.isActive) continuation.cancel()
        }
    }
}
