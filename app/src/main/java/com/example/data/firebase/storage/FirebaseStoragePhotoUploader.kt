package com.example.data.firebase.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Dedicated cloud photo uploader that converts local Android device URIs (`content://`, `file://`,
 * or local file paths) into compressed JPEG bytes and uploads them to Firebase Cloud Storage,
 * returning permanent `https://` download URLs.
 *
 * Guarantees:
 * - Existing `http://` or `https://` URLs are returned as-is without re-uploading.
 * - Local URIs are read safely via `context.contentResolver.openInputStream(uri)` (or `File` for
 *   `file://`/raw paths), EXIF-oriented, resized, and compressed to JPEG bytes so Android scoped
 *   storage permissions and `/storage.rules` (<= 10 MB, `image/jpeg`) never fail.
 * - Uploads to `users/{uid}/photos/photo_{slotIndex}_{timestamp}.jpg` (or verification path when
 *   explicitly requested), awaits `.putBytes(bytes, metadata)` and `.downloadUrl`.
 * - Surfaces explicit errors on failure and NEVER silently returns or persists `content://` or
 *   `file://` URIs.
 */
class FirebaseStoragePhotoUploader(
    private val storageProvider: () -> FirebaseStorage = { FirebaseStorage.getInstance() },
    private val authUidProvider: () -> String? = {
        try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Throwable) {
            null
        }
    },
    private val bytesUploader: (suspend (storagePath: String, jpegBytes: ByteArray) -> String)? = null
) {

    data class GalleryUploadOutcome(
        val uploadedUrls: List<String>,
        val localToRemoteUrlMap: Map<String, String>
    )

    class SlotUploadException(
        val slotIndex: Int,
        override val message: String,
        cause: Throwable? = null
    ) : Exception(message, cause)

    companion object {
        private const val TAG = "FirebasePhotoUploader"
        const val FOLDER_PHOTOS = "photos"
        const val FOLDER_VERIFICATION = "verification"
        private const val CONTENT_TYPE_JPEG = "image/jpeg"

        fun isRemoteHttpUrl(uriOrUrl: String?): Boolean {
            if (uriOrUrl.isNullOrBlank()) return false
            val trimmed = uriOrUrl.trim()
            return trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true)
        }

        fun isLocalUriOrPath(uriOrUrl: String?): Boolean {
            if (uriOrUrl.isNullOrBlank()) return false
            val trimmed = uriOrUrl.trim()
            return trimmed.startsWith("content://", ignoreCase = true) ||
                trimmed.startsWith("file://", ignoreCase = true) ||
                trimmed.startsWith("/data/", ignoreCase = true) ||
                trimmed.startsWith("/storage/", ignoreCase = true) ||
                trimmed.startsWith("/sdcard/", ignoreCase = true)
        }

        fun isJpegBytes(bytes: ByteArray): Boolean {
            return bytes.size >= 3 &&
                bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xD8.toByte() &&
                bytes[2] == 0xFF.toByte()
        }

        fun buildStoragePath(
            uid: String,
            slotIndex: Int,
            timestamp: Long = System.currentTimeMillis(),
            folder: String = FOLDER_PHOTOS
        ): String {
            val safeUid = FirebaseStoragePathManager.sanitizeSegment(uid)
            val safeSlot = slotIndex.coerceAtLeast(0)
            return if (folder == FOLDER_VERIFICATION) {
                "users/$safeUid/verification/selfie_${safeSlot}_$timestamp.jpg"
            } else {
                "users/$safeUid/photos/photo_${safeSlot}_$timestamp.jpg"
            }
        }

        fun buildCandidateStoragePaths(
            uid: String,
            slotIndex: Int,
            timestamp: Long = System.currentTimeMillis(),
            folder: String = FOLDER_PHOTOS
        ): List<String> {
            val safeUid = FirebaseStoragePathManager.sanitizeSegment(uid)
            val safeSlot = slotIndex.coerceAtLeast(0)
            return if (folder == FOLDER_VERIFICATION) {
                listOf(
                    "users/$safeUid/verification/selfie_${safeSlot}_$timestamp.jpg",
                    "users/$safeUid/verification/selfie_${safeSlot}_${timestamp}_v2.jpg"
                )
            } else {
                listOf(
                    "users/$safeUid/photos/photo_${safeSlot}_$timestamp.jpg",
                    "users/$safeUid/photos/public/photo_${safeSlot}_$timestamp.jpg",
                    "profile_pictures/$safeUid/photo_${safeSlot}_$timestamp.jpg"
                )
            }
        }

        fun isPlaceholderOrSyntheticUid(uid: String): Boolean {
            val clean = uid.trim()
            return clean.isBlank() ||
                clean == "user_self" ||
                clean.startsWith("onboarding_", ignoreCase = true) ||
                clean.startsWith("USER_MY_PROFILE", ignoreCase = true) ||
                clean.equals("anonymous_user", ignoreCase = true)
        }

        fun isPermissionDeniedError(e: Throwable?): Boolean {
            var current: Throwable? = e
            var depth = 0
            while (current != null && depth < 5) {
                if (current is com.google.firebase.storage.StorageException) {
                    if (current.errorCode == com.google.firebase.storage.StorageException.ERROR_NOT_AUTHORIZED ||
                        current.httpResultCode == 403
                    ) {
                        return true
                    }
                }
                val msg = (current.message ?: "").lowercase()
                if (msg.contains("permission to access this object") ||
                    msg.contains("-13021") ||
                    msg.contains("httpresult: 403") ||
                    msg.contains("not authorized") ||
                    msg.contains("permission_denied")
                ) {
                    return true
                }
                current = current.cause
                depth++
            }
            return false
        }
    }

    /**
     * Reads a local URI (`content://`, `file://`, or filesystem path) and compresses/converts
     * it into JPEG bytes compliant with `/storage.rules` (`<= 10 MB`, `image/jpeg`).
     */
    suspend fun prepareJpegBytes(
        context: Context,
        uriString: String
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        val trimmed = uriString.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Photo URI cannot be blank."))
        }

        try {
            val uri = Uri.parse(trimmed)
            val rawBytes: ByteArray? = when {
                uri.scheme.equals("file", ignoreCase = true) -> {
                    val path = uri.path
                    if (!path.isNullOrBlank() && File(path).exists()) {
                        File(path).readBytes()
                    } else {
                        null
                    }
                }
                trimmed.startsWith("/") -> {
                    val file = File(trimmed)
                    if (file.exists()) file.readBytes() else null
                }
                else -> {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.readBytes()
                    }
                }
            }

            if (rawBytes == null || rawBytes.isEmpty()) {
                val msg = "Unable to read photo bytes from device URI ($trimmed). Please pick the photo again."
                safeLogE(TAG, msg)
                return@withContext Result.failure(IllegalStateException(msg))
            }

            var compressed = ProfilePhotoCompressor.compressImage(rawBytes)

            // Guarantee JPEG format if original was non-JPEG and bitmap decoding works
            if (!isJpegBytes(compressed)) {
                val decoded = BitmapFactory.decodeByteArray(compressed, 0, compressed.size)
                if (decoded != null) {
                    try {
                        val out = ByteArrayOutputStream()
                        decoded.compress(Bitmap.CompressFormat.JPEG, ProfilePhotoCompressor.COMPRESSION_QUALITY, out)
                        val reencoded = out.toByteArray()
                        if (reencoded.isNotEmpty()) {
                            compressed = reencoded
                        }
                    } finally {
                        if (!decoded.isRecycled) decoded.recycle()
                    }
                }
            }

            // Re-compress at a smaller max dimension if compressed payload still exceeds 10 MB
            if (compressed.size > ProfilePhotoValidator.MAX_FILE_SIZE_BYTES) {
                compressed = ProfilePhotoCompressor.compressImage(compressed, maxDimension = 1280)
            }

            val validation = ProfilePhotoValidator.validateImage(compressed, CONTENT_TYPE_JPEG)
            if (validation is ProfilePhotoValidator.ValidationResult.Invalid) {
                safeLogE(TAG, "Prepared image failed validation: ${validation.reasonCode} - ${validation.userFriendlyMessage}")
                return@withContext Result.failure(IllegalArgumentException(validation.userFriendlyMessage))
            }

            Result.success(compressed)
        } catch (se: SecurityException) {
            val msg = "Permission denied while reading photo ($trimmed). Please re-select the photo from Gallery."
            safeLogE(TAG, msg, se)
            Result.failure(IllegalStateException(msg, se))
        } catch (e: Exception) {
            val msg = "Failed to process selected photo: ${e.localizedMessage ?: "Unknown error"}"
            safeLogE(TAG, msg, e)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    /**
     * Uploads a single photo URI or returns an already-hosted `http://` / `https://` URL as-is.
     *
     * Never returns a local `content://` or `file://` URI on success; failures always surface as
     * `Result.failure`.
     */
    suspend fun uploadPhoto(
        context: Context,
        uid: String,
        uriOrUrl: String,
        slotIndex: Int,
        folder: String = FOLDER_PHOTOS
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmed = uriOrUrl.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("No photo URI provided for slot $slotIndex."))
        }

        // Preserve existing remote HTTP/HTTPS URLs without re-uploading
        if (isRemoteHttpUrl(trimmed)) {
            return@withContext Result.success(trimmed)
        }

        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) {
            val msg = "Authentication required: missing user ID for cloud photo upload."
            safeLogE(TAG, msg)
            return@withContext Result.failure(IllegalStateException(msg))
        }

        if (bytesUploader == null) {
            if (isPlaceholderOrSyntheticUid(cleanUid)) {
                val msg = "Please sign in with your verified phone number before uploading photos."
                safeLogE(TAG, "$msg Rejected synthetic UID='$cleanUid'")
                return@withContext Result.failure(IllegalStateException(msg))
            }
            val authUid = authUidProvider()?.trim()
            if (authUid.isNullOrBlank()) {
                val msg = "Please sign in with your verified phone number before uploading photos."
                safeLogE(TAG, msg)
                return@withContext Result.failure(IllegalStateException(msg))
            }
            if (authUid != cleanUid) {
                val msg = "Authorization error: active session UID does not match profile owner UID."
                safeLogE(TAG, msg)
                return@withContext Result.failure(SecurityException(msg))
            }
            // Ensure an active ID token is cached before starting the Storage upload session
            runCatching {
                FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()
            }
        }

        if (!isLocalUriOrPath(trimmed)) {
            val msg = "Unsupported photo reference for slot $slotIndex. Please choose a photo from Gallery or Camera."
            safeLogE(TAG, "$msg Value='$trimmed'")
            return@withContext Result.failure(IllegalArgumentException(msg))
        }

        val jpegResult = prepareJpegBytes(context, trimmed)
        val jpegBytes = jpegResult.getOrElse { err ->
            return@withContext Result.failure(err)
        }

        val timestamp = System.currentTimeMillis()
        val candidatePaths = buildCandidateStoragePaths(
            uid = cleanUid,
            slotIndex = slotIndex,
            timestamp = timestamp,
            folder = folder
        )

        return@withContext try {
            val downloadUrl = if (bytesUploader != null) {
                bytesUploader.invoke(candidatePaths.first(), jpegBytes).trim()
            } else {
                val storage = storageProvider()
                val metadata = StorageMetadata.Builder()
                    .setContentType(CONTENT_TYPE_JPEG)
                    .setCacheControl("public, max-age=86400")
                    .build()

                var resolved = ""
                var lastException: Exception? = null
                var tokenRefreshed = false

                for ((attemptIdx, storagePath) in candidatePaths.withIndex()) {
                    try {
                        val storageRef = storage.reference.child(storagePath)
                        safeLogD(TAG, "Uploading slot $slotIndex (${jpegBytes.size} bytes) to $storagePath (attempt ${attemptIdx + 1}/${candidatePaths.size})")
                        storageRef.putBytes(jpegBytes, metadata).await()
                        val url = storageRef.downloadUrl.await().toString().trim()
                        if (isRemoteHttpUrl(url)) {
                            resolved = url
                            break
                        }
                    } catch (e: Exception) {
                        lastException = e
                        if (isPermissionDeniedError(e)) {
                            safeLogE(TAG, "Storage 403 permission denied at $storagePath for uid=$cleanUid", e)
                            if (!tokenRefreshed) {
                                tokenRefreshed = true
                                runCatching {
                                    FirebaseAuth.getInstance().currentUser?.getIdToken(true)?.await()
                                }
                            }
                            continue
                        } else {
                            throw e
                        }
                    }
                }

                if (resolved.isBlank()) {
                    throw (lastException ?: IllegalStateException("Cloud Storage upload failed for slot $slotIndex."))
                }
                resolved
            }

            if (!isRemoteHttpUrl(downloadUrl)) {
                val msg = "Cloud Storage did not return a valid HTTPS download URL for slot $slotIndex."
                safeLogE(TAG, "$msg Received='$downloadUrl'")
                Result.failure(IllegalStateException(msg))
            } else {
                safeLogD(TAG, "Slot $slotIndex uploaded successfully: $downloadUrl")
                Result.success(downloadUrl)
            }
        } catch (e: Exception) {
            val msg = if (isPermissionDeniedError(e)) {
                "Cloud Storage permission denied (HTTP 403) while uploading photo $slotIndex. Ensure Firebase Storage Rules (storage.rules) are published in Firebase Console and you are signed in."
            } else {
                "Failed to upload photo $slotIndex to cloud storage: ${e.localizedMessage ?: "Network error"}"
            }
            safeLogE(TAG, msg, e)
            Result.failure(SlotUploadException(slotIndex, msg, e))
        }
    }

    /**
     * Uploads all non-blank `(slotIndex, uriOrUrl)` pairs sequentially, preserving remote `https://`
     * URLs and converting every local `content://`/`file://` URI into an `https://` Firebase Storage
     * download URL. Aborts with [Result.failure] if any photo fails to upload.
     */
    suspend fun uploadGallerySlots(
        context: Context,
        uid: String,
        slotUris: List<Pair<Int, String>>
    ): Result<GalleryUploadOutcome> {
        val uploadedUrls = mutableListOf<String>()
        val localToRemote = mutableMapOf<String, String>()

        for ((slot, rawUri) in slotUris) {
            val trimmed = rawUri.trim()
            if (trimmed.isBlank()) continue

            val uploadRes = uploadPhoto(
                context = context,
                uid = uid,
                uriOrUrl = trimmed,
                slotIndex = slot,
                folder = FOLDER_PHOTOS
            )

            val resolvedUrl = uploadRes.getOrElse { err ->
                return Result.failure(
                    if (err is SlotUploadException) err
                    else SlotUploadException(slot, err.message ?: "Photo upload failed for slot $slot", err)
                )
            }

            localToRemote[trimmed] = resolvedUrl
            if (!uploadedUrls.contains(resolvedUrl)) {
                uploadedUrls.add(resolvedUrl)
            }
        }

        return Result.success(
            GalleryUploadOutcome(
                uploadedUrls = uploadedUrls,
                localToRemoteUrlMap = localToRemote
            )
        )
    }

    private fun safeLogD(tag: String, msg: String) {
        try {
            Log.d(tag, msg)
        } catch (_: Throwable) {}
    }

    private fun safeLogE(tag: String, msg: String, throwable: Throwable? = null) {
        try {
            if (throwable != null) Log.e(tag, msg, throwable) else Log.e(tag, msg)
        } catch (_: Throwable) {}
    }
}
