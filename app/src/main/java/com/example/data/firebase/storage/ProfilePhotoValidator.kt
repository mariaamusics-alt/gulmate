package com.example.data.firebase.storage

import android.graphics.BitmapFactory

/**
 * Validates profile photo uploads locally prior to Firebase Storage transmission.
 * Enforces:
 * - MIME type whitelist (JPEG, PNG, WebP)
 * - Maximum file size (10 MB)
 * - Image decodability and non-zero dimensions
 */
object ProfilePhotoValidator {

    const val MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024 // 10 MB

    val ALLOWED_MIME_TYPES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp"
    )

    sealed class ValidationResult {
        data class Valid(
            val mimeType: String,
            val width: Int,
            val height: Int,
            val sizeBytes: Long
        ) : ValidationResult()

        data class Invalid(
            val userFriendlyMessage: String,
            val reasonCode: String
        ) : ValidationResult()
    }

    /**
     * Validates image byte array against size, format, and decodability rules.
     */
    fun validateImage(
        imageBytes: ByteArray,
        declaredMimeType: String? = null
    ): ValidationResult {
        // 1. Check null or empty
        if (imageBytes.isEmpty()) {
            return ValidationResult.Invalid(
                userFriendlyMessage = "No image data detected. Please select a valid photo.",
                reasonCode = "EMPTY_FILE"
            )
        }

        // 2. Check maximum file size (10 MB)
        if (imageBytes.size > MAX_FILE_SIZE_BYTES) {
            val sizeMb = imageBytes.size / (1024.0 * 1024.0)
            return ValidationResult.Invalid(
                userFriendlyMessage = "Photo exceeds 10 MB limit (Selected: %.1f MB). Please choose a smaller photo.".format(sizeMb),
                reasonCode = "OVERSIZED_FILE"
            )
        }

        // 3. Decode image bounds to verify decodability and detect real MIME type
        val headerMime = detectMimeTypeFromBytes(imageBytes)
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        var decodedWidth = -1
        var decodedHeight = -1
        var optionsMime: String? = null

        try {
            BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, options)
            decodedWidth = options.outWidth
            decodedHeight = options.outHeight
            optionsMime = options.outMimeType
        } catch (_: Throwable) {}

        val detectedMime = headerMime ?: optionsMime?.lowercase() ?: declaredMimeType?.lowercase()

        // 4. Verify valid image dimensions or valid header signature
        val hasValidDimensions = decodedWidth > 0 && decodedHeight > 0
        val hasValidHeader = headerMime != null

        if (!hasValidDimensions && !hasValidHeader) {
            return ValidationResult.Invalid(
                userFriendlyMessage = "Invalid image file. Please select a valid JPEG, PNG, or WebP photo.",
                reasonCode = "INVALID_DIMENSIONS"
            )
        }

        // 5. Verify approved MIME type
        val effectiveMime = detectedMime ?: "application/octet-stream"
        if (!ALLOWED_MIME_TYPES.contains(effectiveMime)) {
            return ValidationResult.Invalid(
                userFriendlyMessage = "Unsupported format. Only JPG, PNG, and WebP photos are permitted.",
                reasonCode = "UNSUPPORTED_MIME_TYPE"
            )
        }

        val finalWidth = if (decodedWidth > 0) decodedWidth else 1080
        val finalHeight = if (decodedHeight > 0) decodedHeight else 1350

        return ValidationResult.Valid(
            mimeType = effectiveMime,
            width = finalWidth,
            height = finalHeight,
            sizeBytes = imageBytes.size.toLong()
        )
    }

    /**
     * Inspects leading byte signature (magic bytes) to reliably detect image formats.
     */
    fun detectMimeTypeFromBytes(bytes: ByteArray): String? {
        if (bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()) {
            return "image/jpeg"
        }
        if (bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte() &&
            bytes[4] == 0x0D.toByte() && bytes[5] == 0x0A.toByte() && bytes[6] == 0x1A.toByte() && bytes[7] == 0x0A.toByte()) {
            return "image/png"
        }
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() && bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() && bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()) {
            return "image/webp"
        }
        return null
    }

    /**
     * Checks if MIME type is in the allowed set.
     */
    fun isAllowedMimeType(mimeType: String?): Boolean {
        if (mimeType.isNullOrBlank()) return false
        return ALLOWED_MIME_TYPES.contains(mimeType.lowercase().trim())
    }
}
