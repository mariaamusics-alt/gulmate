package com.example.data.firebase.storage

import com.google.firebase.storage.StorageMetadata
import java.util.UUID

/**
 * Manages Firebase Storage path architecture and metadata according to least-privilege principles.
 * Canonical structure:
 * - Public: users/{uid}/photos/public/{fileId}.jpg
 * - Private: users/{uid}/photos/private/{fileId}.jpg
 * - Verification: users/{uid}/verification/{fileId}.jpg
 */
object FirebaseStoragePathManager {

    private const val BASE_USERS = "users"
    private const val DIR_PHOTOS = "photos"
    private const val DIR_PUBLIC = "public"
    private const val DIR_PRIVATE = "private"
    private const val DIR_VERIFICATION = "verification"

    private val ALLOWED_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")

    /**
     * Sanitizes a path segment (UID or file ID) to prevent directory traversal attacks.
     */
    fun sanitizeSegment(segment: String): String {
        require(segment.isNotBlank()) { "Identifier segment cannot be blank" }
        require(!segment.contains("..") && !segment.contains("/") && !segment.contains("\\")) {
            "Invalid characters in path identifier segment: $segment"
        }
        return segment.trim()
    }

    /**
     * Sanitizes and whitelists file extensions.
     */
    fun sanitizeExtension(extension: String): String {
        val ext = extension.trim().trimStart('.').lowercase()
        return if (ALLOWED_EXTENSIONS.contains(ext)) ext else "jpg"
    }

    /**
     * Constructs canonical public photo storage path.
     */
    fun getPublicPhotoPath(uid: String, fileId: String, extension: String = "jpg"): String {
        val safeUid = sanitizeSegment(uid)
        val safeFileId = sanitizeSegment(fileId)
        val safeExt = sanitizeExtension(extension)
        return "$BASE_USERS/$safeUid/$DIR_PHOTOS/$DIR_PUBLIC/$safeFileId.$safeExt"
    }

    /**
     * Constructs canonical private photo storage path.
     */
    fun getPrivatePhotoPath(uid: String, fileId: String, extension: String = "jpg"): String {
        val safeUid = sanitizeSegment(uid)
        val safeFileId = sanitizeSegment(fileId)
        val safeExt = sanitizeExtension(extension)
        return "$BASE_USERS/$safeUid/$DIR_PHOTOS/$DIR_PRIVATE/$safeFileId.$safeExt"
    }

    /**
     * Constructs canonical restricted verification photo storage path.
     */
    fun getVerificationPhotoPath(uid: String, fileId: String, extension: String = "jpg"): String {
        val safeUid = sanitizeSegment(uid)
        val safeFileId = sanitizeSegment(fileId)
        val safeExt = sanitizeExtension(extension)
        return "$BASE_USERS/$safeUid/$DIR_VERIFICATION/$safeFileId.$safeExt"
    }

    /**
     * Generates a collision-resistant unique file identifier.
     */
    fun generateUniqueFileId(): String {
        return UUID.randomUUID().toString()
    }

    /**
     * Validates that the authenticated Firebase UID matches the target path UID.
     * Rejects attempts where client attempts to use another user's UID.
     */
    fun validateStorageUid(authenticatedUid: String?, targetUid: String) {
        if (authenticatedUid.isNullOrBlank()) {
            throw SecurityException("Authentication required: No active Firebase Auth session")
        }
        if (targetUid.isBlank()) {
            throw SecurityException("Authorization error: Target UID cannot be blank")
        }
        if (authenticatedUid != targetUid) {
            throw SecurityException("Authorization error: Authenticated UID does not match target storage path UID")
        }
    }

    /**
     * Validates whether a storage path strictly belongs to the given user and adheres to canonical directories.
     */
    fun isPathOwnedByUser(storagePath: String, uid: String): Boolean {
        if (uid.isBlank() || storagePath.isBlank()) return false
        if (storagePath.contains("..") || storagePath.contains("//") || storagePath.contains("\\")) return false

        val normalized = storagePath.trim().removePrefix("/")
        val legacyPrefix = "profile_pictures/$uid/"
        if (normalized.startsWith(legacyPrefix)) {
            val filePart = normalized.removePrefix(legacyPrefix)
            return filePart.isNotBlank() && !filePart.contains("/")
        }

        val expectedPrefix = "$BASE_USERS/$uid/"
        if (!normalized.startsWith(expectedPrefix)) return false

        val subPath = normalized.removePrefix(expectedPrefix)
        // Allowed subpaths: photos/public/{fileName}, photos/private/{fileName}, verification/{fileName}, or photos/{fileName}
        val isPublicPhoto = subPath.startsWith("$DIR_PHOTOS/$DIR_PUBLIC/") && !subPath.removePrefix("$DIR_PHOTOS/$DIR_PUBLIC/").contains("/")
        val isPrivatePhoto = subPath.startsWith("$DIR_PHOTOS/$DIR_PRIVATE/") && !subPath.removePrefix("$DIR_PHOTOS/$DIR_PRIVATE/").contains("/")
        val isVerificationPhoto = subPath.startsWith("$DIR_VERIFICATION/") && !subPath.removePrefix("$DIR_VERIFICATION/").contains("/")
        val isDirectPhoto = subPath.startsWith("$DIR_PHOTOS/") && !subPath.removePrefix("$DIR_PHOTOS/").contains("/")

        return isPublicPhoto || isPrivatePhoto || isVerificationPhoto || isDirectPhoto
    }

    /**
     * Normalizes a storage path or Firebase download URL into a clean canonical path.
     */
    fun normalizeStoragePath(storagePathOrUrl: String): String? {
        if (storagePathOrUrl.isBlank()) return null
        val cleanInput = storagePathOrUrl.trim()

        val rawPath = if (cleanInput.contains("/o/")) {
            val marker = "/o/"
            val index = cleanInput.indexOf(marker)
            val encodedPathAndParams = cleanInput.substring(index + marker.length)
            val encodedPath = encodedPathAndParams.substringBefore("?")
            try {
                java.net.URLDecoder.decode(encodedPath, "UTF-8")
            } catch (_: Throwable) {
                return null
            }
        } else {
            cleanInput.substringBefore("?")
        }

        val normalized = rawPath.removePrefix("/")
        return if (normalized.startsWith("$BASE_USERS/") || normalized.startsWith("profile_pictures/")) normalized else null
    }

    /**
     * Creates safe StorageMetadata.
     * STRICT GUARANTEE: Never includes OTP, auth tokens, passwords, address, or PII.
     */
    fun createSafeMetadata(contentType: String): StorageMetadata {
        return StorageMetadata.Builder()
            .setContentType(contentType)
            .setCacheControl("public, max-age=86400")
            .build()
    }
}
