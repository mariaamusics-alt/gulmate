package com.example.util

/**
 * Utility for validating and normalizing matrimonial profile photo URLs.
 * Ensures consistent handling of Firebase Cloud Storage URLs, tokenized HTTPS links,
 * and remote candidate photo sanitization.
 */
object PhotoUrlNormalizer {

    /**
     * Checks if a URL string is a valid remote network photo URL that can be loaded by Coil.
     */
    fun isNetworkPhotoUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim()
        return trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
    }

    /**
     * Cleans up raw photo URL strings: trims whitespace, removes surrounding quotes or stray commas.
     */
    fun cleanPhotoUrl(url: String?): String {
        if (url.isNullOrBlank()) return ""
        return url.trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
            .trimEnd(',')
            .trim()
    }

    /**
     * Sanitizes a list of candidate photos:
     * - Cleans whitespace and stray characters.
     * - Filters out blank entries.
     * - If [isRemoteCandidate] is true, filters out local device schemes (`file://`, `content://`)
     *   which are inaccessible across different devices.
     * - Deduplicates while preserving original gallery order.
     */
    fun sanitizeCandidatePhotos(photos: List<String>?, isRemoteCandidate: Boolean = true): List<String> {
        if (photos.isNullOrEmpty()) return emptyList()
        val result = mutableListOf<String>()
        for (raw in photos) {
            val cleaned = cleanPhotoUrl(raw)
            if (cleaned.isBlank()) continue
            if (isRemoteCandidate && (!isNetworkPhotoUrl(cleaned) || cleaned.any { it.isWhitespace() })) {
                // Remote profiles must only expose valid HTTP/HTTPS URLs without whitespace
                // (rejects file://, content://, /data/... paths, and local preset names)
                continue
            }
            if (!result.contains(cleaned)) {
                result.add(cleaned)
            }
        }
        return result
    }

    /**
     * Parses a flexible photo representation (List, String, or comma-separated) into a clean list of URLs.
     */
    fun parsePhotoList(raw: Any?, isRemoteCandidate: Boolean = true): List<String> {
        if (raw == null) return emptyList()
        val extracted = when (raw) {
            is List<*> -> raw.mapNotNull { it?.toString() }
            is Array<*> -> raw.mapNotNull { it?.toString() }
            is String -> raw.split(",").map { it.trim() }
            else -> listOf(raw.toString())
        }
        return sanitizeCandidatePhotos(extracted, isRemoteCandidate = isRemoteCandidate)
    }
}
