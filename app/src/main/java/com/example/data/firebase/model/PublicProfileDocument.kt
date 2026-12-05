package com.example.data.firebase.model

import androidx.annotation.Keep
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

/**
 * Firestore model for `public_profiles/{uid}`.
 * Information strictly appropriate for authenticated candidate discovery and search filters.
 * Contains ZERO private contact details (no phone, no email, no address).
 */
@Keep
data class PublicProfileDocument(
    @get:PropertyName("uid")
    @set:PropertyName("uid")
    var uid: String = "",

    @get:PropertyName("name")
    @set:PropertyName("name")
    var name: String = "",

    @get:PropertyName("age")
    @set:PropertyName("age")
    var age: Int = 0,

    @get:PropertyName("gender")
    @set:PropertyName("gender")
    var gender: String = "", // "GROOM" or "BRIDE"

    @get:PropertyName("religion")
    @set:PropertyName("religion")
    var religion: String = "",

    @get:PropertyName("caste")
    @set:PropertyName("caste")
    var caste: String = "",

    @get:PropertyName("subCaste")
    @set:PropertyName("subCaste")
    var subCaste: String = "",

    @get:PropertyName("city")
    @set:PropertyName("city")
    var city: String = "",

    @get:PropertyName("state")
    @set:PropertyName("state")
    var state: String = "",

    @get:PropertyName("country")
    @set:PropertyName("country")
    var country: String = "India",

    @get:PropertyName("educationSummary")
    @set:PropertyName("educationSummary")
    var educationSummary: String = "",

    @get:PropertyName("professionSummary")
    @set:PropertyName("professionSummary")
    var professionSummary: String = "",

    @get:PropertyName("incomeRange")
    @set:PropertyName("incomeRange")
    var incomeRange: String = "",

    @get:PropertyName("heightCm")
    @set:PropertyName("heightCm")
    var heightCm: Int = 0,

    @get:PropertyName("maritalStatus")
    @set:PropertyName("maritalStatus")
    var maritalStatus: String = "",

    @get:PropertyName("motherTongue")
    @set:PropertyName("motherTongue")
    var motherTongue: String = "",

    @get:PropertyName("profilePhotoUrl")
    @set:PropertyName("profilePhotoUrl")
    var profilePhotoUrl: String = "",

    @get:PropertyName("photoCount")
    @set:PropertyName("photoCount")
    var photoCount: Int = 0,

    @get:PropertyName("isPhotoVerified")
    @set:PropertyName("isPhotoVerified")
    var isPhotoVerified: Boolean = false,

    @get:PropertyName("isProfileVerified")
    @set:PropertyName("isProfileVerified")
    var isProfileVerified: Boolean = false,

    @get:PropertyName("profileCompletionPercentage")
    @set:PropertyName("profileCompletionPercentage")
    var profileCompletionPercentage: Int = 0,

    @get:PropertyName("isActive")
    @set:PropertyName("isActive")
    var isActive: Boolean = true,

    @ServerTimestamp
    @get:PropertyName("createdAt")
    @set:PropertyName("createdAt")
    var createdAt: Date? = null,

    @ServerTimestamp
    @get:PropertyName("updatedAt")
    @set:PropertyName("updatedAt")
    var updatedAt: Date? = null,

    @get:PropertyName("isPhotoLocked")
    @set:PropertyName("isPhotoLocked")
    var isPhotoLocked: Boolean = false,

    @get:PropertyName("allowedViewerUids")
    @set:PropertyName("allowedViewerUids")
    var allowedViewerUids: List<String> = emptyList(),

    @get:PropertyName("photoUrls")
    @set:PropertyName("photoUrls")
    var photoUrls: List<String> = emptyList(),

    @get:PropertyName("shieldedPhotoUrls")
    @set:PropertyName("shieldedPhotoUrls")
    var shieldedPhotoUrls: List<String> = emptyList(),

    @get:PropertyName("photos")
    @set:PropertyName("photos")
    var photos: List<String> = emptyList()
) {
    @get:Exclude
    @set:Exclude
    var latitude: Double? = null

    @get:Exclude
    @set:Exclude
    var longitude: Double? = null

    val allPhotos: List<String>
        get() {
            val list = mutableListOf<String>()
            val primary = profilePhotoUrl.trim()
            if (primary.isNotBlank()) list.add(primary)
            photoUrls.forEach { p ->
                val trimmed = p.trim()
                if (trimmed.isNotBlank() && !list.contains(trimmed)) list.add(trimmed)
            }
            photos.forEach { p ->
                val trimmed = p.trim()
                if (trimmed.isNotBlank() && !list.contains(trimmed)) list.add(trimmed)
            }
            return list
        }

    companion object {
        fun fromDocumentSnapshot(doc: com.google.firebase.firestore.DocumentSnapshot): PublicProfileDocument? {
            if (!doc.exists()) return null
            return try {
                val obj = doc.toObject(PublicProfileDocument::class.java)
                if (obj != null) {
                    if (obj.uid.isBlank()) obj.uid = doc.id
                    obj.latitude = (doc.get("latitude") as? Number)?.toDouble()
                    obj.longitude = (doc.get("longitude") as? Number)?.toDouble()
                    enrichPhotosAndShields(obj, doc)
                    obj
                } else {
                    parseManually(doc)
                }
            } catch (_: Exception) {
                parseManually(doc)
            }
        }

        private fun enrichPhotosAndShields(obj: PublicProfileDocument, doc: com.google.firebase.firestore.DocumentSnapshot) {
            val extractedPhotos = extractAllPhotoUrlsFromDoc(doc)

            // Resolve authoritative primary photo, preferring remote HTTPS URLs
            val cleanedExistingPrimary = com.example.util.PhotoUrlNormalizer.cleanPhotoUrl(obj.profilePhotoUrl)
            val resolvedPrimaryCandidate = if (cleanedExistingPrimary.isNotBlank() &&
                !cleanedExistingPrimary.startsWith("content://", ignoreCase = true) &&
                !cleanedExistingPrimary.startsWith("file://", ignoreCase = true)
            ) {
                cleanedExistingPrimary
            } else {
                val candidatePrimary = listOfNotNull(
                    doc.getString("profilePhotoUrl"),
                    doc.getString("photoUrl"),
                    doc.getString("profileImageUrl"),
                    doc.getString("photo1"),
                    doc.getString("photo"),
                    doc.getString("avatarUrl")
                ).map { com.example.util.PhotoUrlNormalizer.cleanPhotoUrl(it) }
                    .firstOrNull {
                        it.isNotBlank() &&
                            !it.startsWith("content://", ignoreCase = true) &&
                            !it.startsWith("file://", ignoreCase = true)
                    }
                    ?: extractedPhotos.firstOrNull()
                    ?: ""
                candidatePrimary
            }

            // Combine and sanitize full gallery photos (filter out device-local content:///file:// URIs)
            val combinedList = listOf(resolvedPrimaryCandidate) + obj.photoUrls + obj.photos + extractedPhotos
            val sanitized = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(combinedList, isRemoteCandidate = true)
            obj.profilePhotoUrl = resolvedPrimaryCandidate.ifBlank { sanitized.firstOrNull().orEmpty() }
            obj.photoUrls = sanitized
            obj.photos = sanitized
            obj.photoCount = sanitized.size.coerceAtLeast(if (obj.profilePhotoUrl.isNotBlank()) 1 else 0)

            // Extract shieldedPhotoUrls if missing or stored as String
            if (obj.shieldedPhotoUrls.isEmpty()) {
                obj.shieldedPhotoUrls = extractStringList(doc, "shieldedPhotoUrls")
            }

            // Extract allowedViewerUids if missing or stored as String
            if (obj.allowedViewerUids.isEmpty()) {
                obj.allowedViewerUids = extractStringList(doc, "allowedViewerUids")
            }

            // Determine isPhotoLocked
            if (!obj.isPhotoLocked && (obj.shieldedPhotoUrls.isNotEmpty() || doc.getBoolean("isPhotoLocked") == true)) {
                obj.isPhotoLocked = true
            }
        }

        private fun extractAllPhotoUrlsFromDoc(doc: com.google.firebase.firestore.DocumentSnapshot): List<String> {
            val list = mutableListOf<String>()

            // 1. Check array/list fields
            val arrayFields = listOf("photoUrls", "photos", "photoList", "galleryPhotos")
            for (field in arrayFields) {
                val raw = doc.get(field)
                val parsed = com.example.util.PhotoUrlNormalizer.parsePhotoList(raw, isRemoteCandidate = true)
                for (p in parsed) {
                    if (p.isNotBlank() && !list.contains(p)) list.add(p)
                }
            }

            // 2. Check comma-separated string fields
            val stringCsvFields = listOf("additionalPhotoUrls", "photoUrlsString")
            for (field in stringCsvFields) {
                val str = doc.getString(field)
                if (!str.isNullOrBlank()) {
                    val parsed = com.example.util.PhotoUrlNormalizer.parsePhotoList(str, isRemoteCandidate = true)
                    for (p in parsed) {
                        if (p.isNotBlank() && !list.contains(p)) list.add(p)
                    }
                }
            }

            // 3. Check numbered photo slot fields (photo1, photo2, photo3, photo4)
            for (slot in 1..4) {
                val slotPhoto = doc.getString("photo$slot")
                if (!slotPhoto.isNullOrBlank()) {
                    val clean = com.example.util.PhotoUrlNormalizer.cleanPhotoUrl(slotPhoto)
                    if (clean.isNotBlank() && !list.contains(clean)) list.add(clean)
                }
            }

            // 4. Check primary photo single fields
            val singleFields = listOf("profilePhotoUrl", "photoUrl", "profileImageUrl", "avatarUrl", "photo")
            for (field in singleFields) {
                val single = doc.getString(field)
                if (!single.isNullOrBlank()) {
                    val clean = com.example.util.PhotoUrlNormalizer.cleanPhotoUrl(single)
                    if (clean.isNotBlank() && !list.contains(clean)) list.add(clean)
                }
            }

            return list
        }

        private fun extractStringList(doc: com.google.firebase.firestore.DocumentSnapshot, field: String): List<String> {
            val raw = doc.get(field) ?: return emptyList()
            return when (raw) {
                is List<*> -> raw.mapNotNull { it?.toString()?.trim() }.filter { it.isNotBlank() }
                is Array<*> -> raw.mapNotNull { it?.toString()?.trim() }.filter { it.isNotBlank() }
                is String -> raw.split(",").map { it.trim() }.filter { it.isNotBlank() }
                else -> emptyList()
            }
        }

        private fun parseManually(doc: com.google.firebase.firestore.DocumentSnapshot): PublicProfileDocument? {
            return try {
                val viewers = extractStringList(doc, "allowedViewerUids")
                val shielded = extractStringList(doc, "shieldedPhotoUrls")
                val extractedPhotos = extractAllPhotoUrlsFromDoc(doc)

                val primary = listOfNotNull(
                    doc.getString("profilePhotoUrl"),
                    doc.getString("photoUrl"),
                    doc.getString("profileImageUrl"),
                    doc.getString("photo1"),
                    doc.getString("photo"),
                    doc.getString("avatarUrl")
                ).map { com.example.util.PhotoUrlNormalizer.cleanPhotoUrl(it) }
                    .firstOrNull {
                        it.isNotBlank() &&
                            !it.startsWith("content://", ignoreCase = true) &&
                            !it.startsWith("file://", ignoreCase = true)
                    }
                    ?: extractedPhotos.firstOrNull()
                    ?: ""
                val cleanPrimary = com.example.util.PhotoUrlNormalizer.cleanPhotoUrl(primary)

                val allPhotosSanitized = com.example.util.PhotoUrlNormalizer.sanitizeCandidatePhotos(
                    listOf(cleanPrimary) + extractedPhotos,
                    isRemoteCandidate = true
                )

                PublicProfileDocument(
                    uid = doc.getString("uid") ?: doc.id,
                    name = doc.getString("name").orEmpty(),
                    age = (doc.get("age") as? Number)?.toInt() ?: 0,
                    gender = doc.getString("gender").orEmpty(),
                    religion = doc.getString("religion").orEmpty(),
                    caste = doc.getString("caste").orEmpty(),
                    subCaste = doc.getString("subCaste").orEmpty(),
                    city = doc.getString("city").orEmpty(),
                    state = doc.getString("state").orEmpty(),
                    country = doc.getString("country") ?: "India",
                    educationSummary = doc.getString("educationSummary").orEmpty(),
                    professionSummary = doc.getString("professionSummary").orEmpty(),
                    incomeRange = doc.getString("incomeRange").orEmpty(),
                    heightCm = (doc.get("heightCm") as? Number)?.toInt() ?: 0,
                    maritalStatus = doc.getString("maritalStatus").orEmpty(),
                    motherTongue = doc.getString("motherTongue").orEmpty(),
                    profilePhotoUrl = cleanPrimary,
                    photoCount = (doc.get("photoCount") as? Number)?.toInt() ?: allPhotosSanitized.size,
                    isPhotoVerified = doc.getBoolean("isPhotoVerified") ?: false,
                    isProfileVerified = doc.getBoolean("isProfileVerified") ?: false,
                    profileCompletionPercentage = (doc.get("profileCompletionPercentage") as? Number)?.toInt() ?: 0,
                    isActive = doc.getBoolean("isActive") ?: true,
                    createdAt = com.example.data.firebase.util.FirestoreTimestampParser.toDateOrNull(doc.get("createdAt")),
                    updatedAt = com.example.data.firebase.util.FirestoreTimestampParser.toDateOrNull(doc.get("updatedAt")),
                    isPhotoLocked = doc.getBoolean("isPhotoLocked") ?: shielded.isNotEmpty(),
                    allowedViewerUids = viewers,
                    photoUrls = allPhotosSanitized,
                    shieldedPhotoUrls = shielded,
                    photos = allPhotosSanitized
                ).apply {
                    latitude = (doc.get("latitude") as? Number)?.toDouble()
                    longitude = (doc.get("longitude") as? Number)?.toDouble()
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}
