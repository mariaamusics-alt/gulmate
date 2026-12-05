package com.example.data.firebase.storage

import android.util.Log
import com.example.data.firebase.firestore.FirestoreProfileSyncManager
import com.example.data.firebase.firestore.FirestoreRepository
import com.example.data.firebase.firestore.FirestoreResult
import com.example.data.firebase.firestore.ProfilePartitionMapper
import com.example.data.local.entity.UserProfileEntity
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Orchestrates secure profile photo upload, replacement, deletion, and synchronization across:
 * - Firebase Cloud Storage (actual media binary)
 * - Cloud Firestore (partitioned photo references strictly excluding private contact fields)
 * - Room Database (local offline profile cache)
 */
class ProfilePhotoSyncManager(
    private val storageRepository: FirebaseStorageRepository = DefaultFirebaseStorageRepository(),
    private val firestoreRepository: FirestoreRepository = com.example.data.firebase.firestore.DefaultFirestoreRepository(),
    private val authUidProvider: () -> String? = { FirebaseAuth.getInstance().currentUser?.uid },
    private val profileSyncManager: FirestoreProfileSyncManager = FirestoreProfileSyncManager(
        firestoreRepository = firestoreRepository,
        authUidProvider = authUidProvider
    ),
    private val userProfileDao: com.example.data.local.dao.UserProfileDao? = null,
    private val roomUpdateProfile: suspend (UserProfileEntity) -> Unit = {}
) {
    companion object {
        private const val TAG = "ProfilePhotoSyncMgr"

        private val slotLocks = ConcurrentHashMap<String, Mutex>()

        private fun getSlotLock(uid: String, slot: Int): Mutex {
            val key = "$uid:$slot"
            return slotLocks.computeIfAbsent(key) { Mutex() }
        }

        private fun safeLogW(tag: String, msg: String) {
            try {
                Log.w(tag, msg)
            } catch (_: Throwable) {}
        }

        private fun safeLogD(tag: String, msg: String) {
            try {
                Log.d(tag, msg)
            } catch (_: Throwable) {}
        }

        private fun safeLogE(tag: String, msg: String) {
            try {
                Log.e(tag, msg)
            } catch (_: Throwable) {}
        }
    }

    /**
     * Uploads and synchronizes a profile photo for a designated slot (1..4 for public gallery, or slot 4 for verification selfie).
     * Strictly enforces validation, compression, UID authorization, Firestore reference sync, and Room cache update.
     */
    suspend fun uploadAndSyncPhoto(
        slot: Int,
        imageBytes: ByteArray,
        declaredMimeType: String? = "image/jpeg",
        currentProfile: UserProfileEntity,
        isVerificationSelfie: Boolean = (slot == 4)
    ): FirebaseStorageResult<UserProfileEntity> = withContext(Dispatchers.IO) {
        // 1. Authorization Verification
        val currentAuthUid = authUidProvider()
        if (currentAuthUid.isNullOrBlank()) {
            return@withContext FirebaseStorageResult.Error(
                exception = IllegalStateException("Authentication required: No active Firebase Auth session"),
                userFriendlyMessage = "Please sign in to upload photos."
            )
        }
        val targetUid = currentProfile.authUserId.ifBlank { currentAuthUid }
        if (currentAuthUid != targetUid) {
            return@withContext FirebaseStorageResult.Error(
                exception = SecurityException("UID mismatch: Authenticated UID ($currentAuthUid) does not match profile UID ($targetUid)"),
                userFriendlyMessage = "Unauthorized photo upload attempt."
            )
        }

        // Concurrency protection: serialize operations on the same slot
        val lock = getSlotLock(currentAuthUid, slot)
        lock.withLock {
            // 2. Local Validation (Size <= 10MB, MIME Whitelist, Image Decodability)
            val validationResult = ProfilePhotoValidator.validateImage(imageBytes, declaredMimeType)
            if (validationResult is ProfilePhotoValidator.ValidationResult.Invalid) {
                return@withContext FirebaseStorageResult.Error(
                    exception = IllegalArgumentException(validationResult.userFriendlyMessage),
                    userFriendlyMessage = validationResult.userFriendlyMessage
                )
            }
            val valid = validationResult as ProfilePhotoValidator.ValidationResult.Valid

            // 3. Client-Side Image Compression & Resizing with EXIF orientation correction
            val compressedBytes = ProfilePhotoCompressor.compressImage(imageBytes)

            // 4. Track Old Photo URL for Safe Replacement
            val oldPhotoUrl = when (slot) {
                1 -> currentProfile.photo1
                2 -> currentProfile.photo2
                3 -> currentProfile.photo3
                4 -> if (isVerificationSelfie) currentProfile.selfiePhoto else currentProfile.allGalleryPhotos.getOrNull(3).orEmpty()
                else -> ""
            }

            // 5. Upload to Firebase Storage in Canonical Path
            val uploadResult = if (slot == 4 && isVerificationSelfie) {
                storageRepository.uploadVerificationPhoto(currentAuthUid, compressedBytes, valid.mimeType)
            } else {
                storageRepository.uploadPublicPhoto(currentAuthUid, compressedBytes, valid.mimeType)
            }

            if (uploadResult is FirebaseStorageResult.Error) {
                safeLogW(TAG, "Storage upload failed: ${uploadResult.userFriendlyMessage}")
                // Return failure WITHOUT modifying local Room cache
                return@withContext uploadResult
            }

            val uploadedData = (uploadResult as FirebaseStorageResult.Success).data
            val newPhotoRef = uploadedData.downloadUrl

            // 6. Construct Updated Room Entity and map shieldedPhotoUrls if a shielded slot was replaced
            val updatedShielded = if (!isVerificationSelfie && oldPhotoUrl.isNotBlank()) {
                currentProfile.shieldedPhotoUrlsList.map { url ->
                    if (url.trim() == oldPhotoUrl.trim()) newPhotoRef else url
                }.distinct().joinToString(",")
            } else {
                currentProfile.shieldedPhotoUrls
            }

            val rawUpdated = when (slot) {
                1 -> currentProfile.copy(photo1 = newPhotoRef, shieldedPhotoUrls = updatedShielded)
                2 -> currentProfile.copy(photo2 = newPhotoRef, shieldedPhotoUrls = updatedShielded)
                3 -> currentProfile.copy(photo3 = newPhotoRef, shieldedPhotoUrls = updatedShielded)
                4 -> if (isVerificationSelfie) {
                    currentProfile.copy(selfiePhoto = newPhotoRef)
                } else {
                    val existingExtra = currentProfile.additionalPhotoUrls
                        .split(",")
                        .map { it.trim() }
                        .filter { it.isNotBlank() && it != oldPhotoUrl.trim() }
                    val newExtra = listOf(newPhotoRef) + existingExtra.drop(1)
                    currentProfile.copy(
                        additionalPhotoUrls = newExtra.distinct().joinToString(","),
                        shieldedPhotoUrls = updatedShielded
                    )
                }
                else -> currentProfile
            }
            val updatedProfile = if (!isVerificationSelfie && rawUpdated.photo1.isBlank()) {
                val gallery = rawUpdated.allGalleryPhotos
                rawUpdated.copy(
                    photo1 = gallery.getOrNull(0).orEmpty(),
                    photo2 = gallery.getOrNull(1).orEmpty(),
                    photo3 = gallery.getOrNull(2).orEmpty(),
                    additionalPhotoUrls = if (gallery.size > 3) gallery.drop(3).joinToString(",") else ""
                )
            } else {
                rawUpdated
            }

            // 7. Synchronize Photo Reference into Firestore Partitions
            val firestoreSyncResult = if (slot == 4 && isVerificationSelfie) {
                // Verification media is not part of public discovery photos
                // Update account metadata verification state if applicable
                profileSyncManager.syncAccountMetadata(currentAuthUid, updatedProfile)
            } else {
                // Public discovery photos: Update public_profiles/{uid}, detailed_profiles/{uid}, and users/{uid}
                val pubResult = profileSyncManager.syncPublicProfileEdit(currentAuthUid, updatedProfile, replacePhotos = true)
                if (pubResult is FirestoreResult.Error) {
                    pubResult
                } else {
                    val detResult = profileSyncManager.syncDetailedProfileEdit(currentAuthUid, updatedProfile, replacePhotos = true)
                    if (detResult is FirestoreResult.Error) {
                        detResult
                    } else {
                        profileSyncManager.syncAccountMetadata(currentAuthUid, updatedProfile)
                    }
                }
            }

            if (firestoreSyncResult is FirestoreResult.Error) {
                safeLogW(TAG, "Firestore photo reference sync failed: ${firestoreSyncResult.exception.message}")
                // Cloud reference update failed; clean up newly uploaded storage object to prevent orphan leak
                try {
                    storageRepository.deletePhoto(currentAuthUid, uploadedData.storagePath)
                    safeLogD(TAG, "Orphaned storage photo cleaned up following Firestore sync failure")
                } catch (_: Throwable) {}

                // Return error without modifying Room
                return@withContext FirebaseStorageResult.Error(
                    exception = firestoreSyncResult.exception,
                    userFriendlyMessage = "Photo upload failed. Please try again."
                )
            }

            // 8. Update Local Room Cache
            try {
                userProfileDao?.insertOrUpdateProfile(updatedProfile)
                roomUpdateProfile(updatedProfile)
            } catch (e: Exception) {
                safeLogW(TAG, "Room cache update warning: ${e.message}")
            }

            // 9. Safe Replacement Cleanup: Remove Old Cloud Storage Object ONLY AFTER Success
            if (oldPhotoUrl.isNotBlank() && oldPhotoUrl != newPhotoRef && isCloudStorageUrl(oldPhotoUrl, currentAuthUid)) {
                try {
                    storageRepository.deletePhoto(currentAuthUid, oldPhotoUrl)
                    safeLogD(TAG, "Replaced old photo cleaned up: $oldPhotoUrl")
                } catch (e: Exception) {
                    safeLogW(TAG, "Non-fatal: failed to clean up old storage photo: ${e.message}")
                }
            }

            safeLogD(TAG, "Photo slot $slot synchronized successfully for UID $currentAuthUid")
            FirebaseStorageResult.Success(updatedProfile)
        }
    }

    /**
     * Deletes a profile photo from storage, Firestore partitions, and Room cache.
     * Supports deleting by slot (1..4) or by explicit photo URL (`targetPhotoUrl`),
     * and safely promotes the next remaining gallery photo to primary (`photo1`) if
     * the primary photo was deleted.
     */
    suspend fun deleteAndSyncPhoto(
        slot: Int,
        currentProfile: UserProfileEntity,
        targetPhotoUrl: String = ""
    ): FirebaseStorageResult<UserProfileEntity> = withContext(Dispatchers.IO) {
        val currentAuthUid = authUidProvider()
        if (currentAuthUid.isNullOrBlank()) {
            return@withContext FirebaseStorageResult.Error(
                exception = IllegalStateException("Authentication required"),
                userFriendlyMessage = "Please sign in to delete photos."
            )
        }
        val targetUid = currentProfile.authUserId.ifBlank { currentAuthUid }
        if (currentAuthUid != targetUid) {
            return@withContext FirebaseStorageResult.Error(
                exception = SecurityException("UID mismatch"),
                userFriendlyMessage = "Unauthorized photo deletion."
            )
        }

        val lock = getSlotLock(currentAuthUid, slot.coerceIn(1, 4))
        lock.withLock {
            val isDeletingVerificationSelfie = slot == 4 && targetPhotoUrl.isBlank() &&
                currentProfile.selfiePhoto.isNotBlank() &&
                currentProfile.additionalPhotoUrls.isBlank()

            val photoToDelete = when {
                targetPhotoUrl.isNotBlank() -> targetPhotoUrl.trim()
                slot == 1 -> currentProfile.photo1
                slot == 2 -> currentProfile.photo2
                slot == 3 -> currentProfile.photo3
                slot == 4 -> if (isDeletingVerificationSelfie) currentProfile.selfiePhoto else currentProfile.allGalleryPhotos.getOrNull(3).orEmpty().ifBlank { currentProfile.selfiePhoto }
                else -> currentProfile.allGalleryPhotos.getOrNull(slot - 1).orEmpty()
            }

            if (photoToDelete.isBlank()) {
                return@withContext FirebaseStorageResult.Success(currentProfile)
            }

            // 1. If cloud storage object, delete from Firebase Cloud Storage
            if (isCloudStorageUrl(photoToDelete, currentAuthUid)) {
                val deleteResult = storageRepository.deletePhoto(currentAuthUid, photoToDelete)
                if (deleteResult is FirebaseStorageResult.Error) {
                    safeLogE(TAG, "Cloud storage delete failed: ${deleteResult.userFriendlyMessage}")
                    return@withContext deleteResult
                }
            }

            // 2. Update Profile Entity
            val updatedShieldedList = currentProfile.shieldedPhotoUrlsList
                .filterNot { it.trim() == photoToDelete.trim() }
            val updatedShielded = updatedShieldedList.joinToString(",")

            val updatedProfile = if (targetPhotoUrl.isNotBlank()) {
                val trimmedTarget = targetPhotoUrl.trim()
                val remainingGallery = currentProfile.allGalleryPhotos.filterNot { it.trim() == trimmedTarget }
                currentProfile.copy(
                    photo1 = remainingGallery.getOrNull(0).orEmpty(),
                    photo2 = remainingGallery.getOrNull(1).orEmpty(),
                    photo3 = remainingGallery.getOrNull(2).orEmpty(),
                    selfiePhoto = if (currentProfile.selfiePhoto.trim() == trimmedTarget) "" else currentProfile.selfiePhoto,
                    additionalPhotoUrls = if (remainingGallery.size > 3) remainingGallery.drop(3).joinToString(",") else "",
                    shieldedPhotoUrls = updatedShielded,
                    isPhotoLocked = if (updatedShieldedList.isEmpty() && currentProfile.shieldedPhotoUrlsList.isNotEmpty()) false else currentProfile.isPhotoLocked
                )
            } else {
                when (slot) {
                    1 -> currentProfile.copy(photo1 = "", shieldedPhotoUrls = updatedShielded)
                    2 -> currentProfile.copy(photo2 = "", shieldedPhotoUrls = updatedShielded)
                    3 -> currentProfile.copy(photo3 = "", shieldedPhotoUrls = updatedShielded)
                    4 -> if (isDeletingVerificationSelfie) {
                        currentProfile.copy(selfiePhoto = "")
                    } else {
                        val remainingExtra = currentProfile.additionalPhotoUrls
                            .split(",")
                            .map { it.trim() }
                            .filter { it.isNotBlank() && it != photoToDelete.trim() }
                            .joinToString(",")
                        currentProfile.copy(
                            additionalPhotoUrls = remainingExtra,
                            shieldedPhotoUrls = updatedShielded
                        )
                    }
                    else -> currentProfile
                }
            }

            // 3. Synchronize Removal to Firestore Partitions (with replacePhotos = true so empty list overwrites stale list)
            val syncResult = if (isDeletingVerificationSelfie) {
                profileSyncManager.syncAccountMetadata(currentAuthUid, updatedProfile)
            } else {
                val pubResult = profileSyncManager.syncPublicProfileEdit(currentAuthUid, updatedProfile, replacePhotos = true)
                if (pubResult is FirestoreResult.Error) {
                    pubResult
                } else {
                    val detResult = profileSyncManager.syncDetailedProfileEdit(currentAuthUid, updatedProfile, replacePhotos = true)
                    if (detResult is FirestoreResult.Error) {
                        detResult
                    } else {
                        profileSyncManager.syncAccountMetadata(currentAuthUid, updatedProfile)
                    }
                }
            }

            if (syncResult is FirestoreResult.Error) {
                safeLogW(TAG, "Firestore sync after photo deletion failed: ${syncResult.exception.message}")
                return@withContext FirebaseStorageResult.Error(
                    exception = syncResult.exception,
                    userFriendlyMessage = "Failed to update profile after photo deletion."
                )
            }

            // 4. Update Local Room Cache
            try {
                userProfileDao?.insertOrUpdateProfile(updatedProfile)
                roomUpdateProfile(updatedProfile)
            } catch (e: Exception) {
                safeLogW(TAG, "Room cache update after delete: ${e.message}")
            }

            FirebaseStorageResult.Success(updatedProfile)
        }
    }

    private fun isCloudStorageUrl(urlOrPath: String, uid: String): Boolean {
        if (urlOrPath.isBlank() || uid.isBlank()) return false
        val normalized = FirebaseStoragePathManager.normalizeStoragePath(urlOrPath)
        return if (normalized != null) {
            FirebaseStoragePathManager.isPathOwnedByUser(normalized, uid)
        } else {
            urlOrPath.startsWith("users/$uid/")
        }
    }
}
