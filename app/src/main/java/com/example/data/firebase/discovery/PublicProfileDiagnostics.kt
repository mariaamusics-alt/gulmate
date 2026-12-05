package com.example.data.firebase.discovery

import android.util.Log
import com.example.data.firebase.firestore.FirestoreCollections
import com.example.data.firebase.model.PublicProfileDocument
import com.example.data.local.entity.MatrimonyProfileEntity
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Structured diagnostic report comparing the raw Firestore `public_profiles/{uid}` document
 * schema against what [PublicProfileDocument] and [DiscoveryCandidateMapper] retrieve for the app.
 */
data class PublicProfileDiagnosticReport(
    val uid: String,
    val documentExists: Boolean,
    val rawFieldNames: List<String>,
    val rawFieldTypes: Map<String, String>,
    val photosFieldPresent: Boolean,
    val photoUrlsFieldPresent: Boolean,
    val profilePhotoUrlFieldPresent: Boolean,
    val rawPhotosFieldValues: List<String>,
    val rawPhotoUrlsFieldValues: List<String>,
    val rawProfilePhotoUrl: String,
    val validHttpsUrlsInPhotosField: List<String>,
    val invalidEntriesInPhotosField: List<String>,
    val validHttpsUrlsAcrossDoc: List<String>,
    val invalidPhotoEntriesAcrossDoc: List<String>,
    val appRetrievedAllPhotos: List<String>,
    val appRetrievedProfilePhotoUrl: String,
    val mappedEntityEffectivePhotos: List<String>,
    val isActive: Boolean?,
    val isPhotoLocked: Boolean?,
    val shieldedPhotoUrls: List<String>,
    val allowedViewerUids: List<String>,
    val schemaWarnings: List<String>,
    val matchesExpectedSchema: Boolean,
    val matchesAppRetrieval: Boolean,
    val formattedReport: String
)

/**
 * Diagnostic helper to inspect Firestore `PublicProfile` (`public_profiles/{uid}`) structure,
 * validate `'photos'` / `'photoUrls'` / `'profilePhotoUrl'` as well-formed `https://` URLs,
 * and compare raw Firestore data against what the app's model and mapper actually extract.
 */
object PublicProfileDiagnostics {

    const val TAG = "PUBLIC_PROFILE_DIAG"

    private fun safeLog(isWarning: Boolean, message: String) {
        try {
            if (isWarning) {
                Log.w(TAG, message)
            } else {
                Log.d(TAG, message)
            }
        } catch (_: Throwable) {
            // Safe no-op in plain JVM unit test environments without Android Log stub
        }
    }

    /**
     * Validates that [url] is a non-blank, valid remote HTTPS URL string suitable for Coil/Glide loading.
     */
    fun isValidHttpsUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false
        val afterScheme = trimmed.substringAfter("://")
        return afterScheme.isNotBlank() &&
            afterScheme.contains('.') &&
            !trimmed.any { it.isWhitespace() }
    }

    /**
     * Fetches `public_profiles/{uid}` directly from Firestore and runs schema + retrieval verification,
     * emitting a detailed diagnostic log report under tag [TAG].
     */
    suspend fun inspectPublicProfile(
        uid: String,
        firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
    ): PublicProfileDiagnosticReport = withContext(Dispatchers.IO) {
        val trimmedUid = uid.trim()
        if (trimmedUid.isBlank()) {
            return@withContext inspectRawDocumentData(
                uid = uid,
                exists = false,
                rawData = null,
                parsedDoc = null,
                mappedEntity = null
            )
        }

        try {
            val snapshot = firestore.collection(FirestoreCollections.PUBLIC_PROFILES)
                .document(trimmedUid)
                .get()
                .awaitDiagnosticTask()
            inspectDocumentSnapshot(snapshot)
        } catch (e: Exception) {
            val msg = "[PUBLIC_PROFILE_DIAG] Error fetching public_profiles/$trimmedUid: ${e.javaClass.simpleName}: ${e.message}"
            safeLog(isWarning = true, msg)
            PublicProfileDiagnosticReport(
                uid = trimmedUid,
                documentExists = false,
                rawFieldNames = emptyList(),
                rawFieldTypes = emptyMap(),
                photosFieldPresent = false,
                photoUrlsFieldPresent = false,
                profilePhotoUrlFieldPresent = false,
                rawPhotosFieldValues = emptyList(),
                rawPhotoUrlsFieldValues = emptyList(),
                rawProfilePhotoUrl = "",
                validHttpsUrlsInPhotosField = emptyList(),
                invalidEntriesInPhotosField = emptyList(),
                validHttpsUrlsAcrossDoc = emptyList(),
                invalidPhotoEntriesAcrossDoc = emptyList(),
                appRetrievedAllPhotos = emptyList(),
                appRetrievedProfilePhotoUrl = "",
                mappedEntityEffectivePhotos = emptyList(),
                isActive = null,
                isPhotoLocked = null,
                shieldedPhotoUrls = emptyList(),
                allowedViewerUids = emptyList(),
                schemaWarnings = listOf("FIRESTORE_FETCH_ERROR:${e.javaClass.simpleName}:${e.message.orEmpty()}"),
                matchesExpectedSchema = false,
                matchesAppRetrieval = false,
                formattedReport = msg
            )
        }
    }

    /**
     * Inspects an already-fetched Firestore [DocumentSnapshot] from `public_profiles/{uid}`.
     */
    fun inspectDocumentSnapshot(
        snapshot: DocumentSnapshot,
        logger: (isWarning: Boolean, message: String) -> Unit = { isWarn, msg -> safeLog(isWarn, msg) }
    ): PublicProfileDiagnosticReport {
        val parsedDoc = if (snapshot.exists()) PublicProfileDocument.fromDocumentSnapshot(snapshot) else null
        val mappedEntity = parsedDoc?.let { DiscoveryCandidateMapper.toEntity(it) }
        return inspectRawDocumentData(
            uid = snapshot.id,
            exists = snapshot.exists(),
            rawData = snapshot.data,
            parsedDoc = parsedDoc,
            mappedEntity = mappedEntity,
            logger = logger
        )
    }

    /**
     * Pure inspection routine comparing raw Firestore map fields vs [PublicProfileDocument]
     * and [MatrimonyProfileEntity] retrieved by the app. Directly unit-testable on the JVM.
     */
    fun inspectRawDocumentData(
        uid: String,
        exists: Boolean,
        rawData: Map<String, Any?>?,
        parsedDoc: PublicProfileDocument?,
        mappedEntity: MatrimonyProfileEntity?,
        logger: (isWarning: Boolean, message: String) -> Unit = { isWarn, msg -> safeLog(isWarn, msg) }
    ): PublicProfileDiagnosticReport {
        if (!exists || rawData == null) {
            val reportText = "[PUBLIC_PROFILE_DIAG] uid=$uid | exists=$exists | Document does not exist in public_profiles."
            logger(true, reportText)
            return PublicProfileDiagnosticReport(
                uid = uid,
                documentExists = false,
                rawFieldNames = emptyList(),
                rawFieldTypes = emptyMap(),
                photosFieldPresent = false,
                photoUrlsFieldPresent = false,
                profilePhotoUrlFieldPresent = false,
                rawPhotosFieldValues = emptyList(),
                rawPhotoUrlsFieldValues = emptyList(),
                rawProfilePhotoUrl = "",
                validHttpsUrlsInPhotosField = emptyList(),
                invalidEntriesInPhotosField = emptyList(),
                validHttpsUrlsAcrossDoc = emptyList(),
                invalidPhotoEntriesAcrossDoc = emptyList(),
                appRetrievedAllPhotos = emptyList(),
                appRetrievedProfilePhotoUrl = "",
                mappedEntityEffectivePhotos = emptyList(),
                isActive = null,
                isPhotoLocked = null,
                shieldedPhotoUrls = emptyList(),
                allowedViewerUids = emptyList(),
                schemaWarnings = listOf("DOCUMENT_NOT_FOUND"),
                matchesExpectedSchema = false,
                matchesAppRetrieval = false,
                formattedReport = reportText
            )
        }

        val fieldNames = rawData.keys.sorted()
        val fieldTypes = fieldNames.associateWith { key ->
            val v = rawData[key]
            v?.javaClass?.simpleName ?: "null"
        }

        val photosFieldPresent = rawData.containsKey("photos")
        val photoUrlsFieldPresent = rawData.containsKey("photoUrls")
        val profilePhotoUrlFieldPresent = rawData.containsKey("profilePhotoUrl")

        val rawPhotosAny = rawData["photos"]
        val rawPhotoUrlsAny = rawData["photoUrls"]
        val rawProfilePhotoUrl = rawData["profilePhotoUrl"]?.toString()?.trim().orEmpty()

        val rawPhotosValues = extractRawStringEntries(rawPhotosAny)
        val rawPhotoUrlsValues = extractRawStringEntries(rawPhotoUrlsAny)

        val validHttpsInPhotos = rawPhotosValues.filter { isValidHttpsUrl(it) }
        val invalidInPhotos = rawPhotosValues.filter { !isValidHttpsUrl(it) }

        // Gather all candidate entries across all supported photo fields in the raw document
        val rawCombinedCandidates = buildList {
            if (rawProfilePhotoUrl.isNotBlank()) add(rawProfilePhotoUrl)
            addAll(rawPhotosValues)
            addAll(rawPhotoUrlsValues)
            for (altField in listOf("photoUrl", "profileImageUrl", "avatarUrl", "photo", "photo1", "photo2", "photo3", "photo4")) {
                val alt = rawData[altField]?.toString()?.trim().orEmpty()
                if (alt.isNotBlank()) add(alt)
            }
            for (extraListField in listOf("photoList", "galleryPhotos", "additionalPhotoUrls", "photoUrlsString")) {
                addAll(extractRawStringEntries(rawData[extraListField]))
            }
        }.distinct()

        val validHttpsAcrossDoc = rawCombinedCandidates.filter { isValidHttpsUrl(it) }
        val invalidAcrossDoc = rawCombinedCandidates.filter { !isValidHttpsUrl(it) }

        val warnings = mutableListOf<String>()

        if (!photosFieldPresent) {
            warnings.add("MISSING_'photos'_FIELD (expected array of HTTPS URLs; found photoUrlsPresent=$photoUrlsFieldPresent)")
        } else if (rawPhotosAny != null && rawPhotosAny !is List<*> && rawPhotosAny !is Array<*>) {
            warnings.add("TYPE_MISMATCH_'photos'_EXPECTED_LIST_FOUND_${rawPhotosAny.javaClass.simpleName}")
        }

        if (photoUrlsFieldPresent && rawPhotoUrlsAny != null && rawPhotoUrlsAny !is List<*> && rawPhotoUrlsAny !is Array<*>) {
            warnings.add("TYPE_MISMATCH_'photoUrls'_EXPECTED_LIST_FOUND_${rawPhotoUrlsAny.javaClass.simpleName}")
        }

        if (photosFieldPresent && rawPhotosValues.isEmpty()) {
            warnings.add("EMPTY_'photos'_FIELD")
        }
        if (invalidInPhotos.isNotEmpty()) {
            warnings.add("INVALID_NON_HTTPS_URLS_IN_'photos':$invalidInPhotos")
        }
        if (invalidAcrossDoc.isNotEmpty()) {
            val hasLocalUri = invalidAcrossDoc.any {
                it.startsWith("content://", ignoreCase = true) || it.startsWith("file://", ignoreCase = true)
            }
            if (hasLocalUri) {
                warnings.add("LOCAL_DEVICE_URI_LEAKED_TO_FIRESTORE:$invalidAcrossDoc")
            } else {
                warnings.add("NON_HTTPS_PHOTO_ENTRIES:$invalidAcrossDoc")
            }
        }
        if (validHttpsAcrossDoc.isEmpty()) {
            warnings.add("NO_VALID_HTTPS_PHOTOS_IN_DOCUMENT")
        }

        val isActiveVal = rawData["isActive"] as? Boolean
        if (isActiveVal != true) {
            warnings.add("PROFILE_NOT_ACTIVE_IN_DISCOVERY (isActive=$isActiveVal)")
        }

        val isPhotoLockedVal = rawData["isPhotoLocked"] as? Boolean
        val rawShielded = extractRawStringEntries(rawData["shieldedPhotoUrls"])
        val rawAllowedViewers = extractRawStringEntries(rawData["allowedViewerUids"])

        val appRetrievedAll = parsedDoc?.allPhotos ?: emptyList()
        val appPrimary = parsedDoc?.profilePhotoUrl.orEmpty()
        val entityPhotos = mappedEntity?.effectivePhotos ?: emptyList()

        // Verify parity between valid raw HTTPS photos vs what app retrieves
        val missingFromAppDoc = validHttpsAcrossDoc.filter { it !in appRetrievedAll }
        val missingFromEntity = validHttpsAcrossDoc.filter { it !in entityPhotos }
        if (missingFromAppDoc.isNotEmpty()) {
            warnings.add("APP_MODEL_MISSED_VALID_PHOTOS:$missingFromAppDoc")
        }
        if (missingFromEntity.isNotEmpty()) {
            warnings.add("ENTITY_MAPPER_MISSED_VALID_PHOTOS:$missingFromEntity")
        }

        val matchesSchema = photosFieldPresent &&
            rawPhotosAny is List<*> &&
            validHttpsInPhotos.isNotEmpty() &&
            invalidInPhotos.isEmpty() &&
            isActiveVal == true

        val matchesRetrieval = validHttpsAcrossDoc.isNotEmpty() &&
            missingFromAppDoc.isEmpty() &&
            missingFromEntity.isEmpty()

        val reportText = buildString {
            appendLine("=== PublicProfile Schema Diagnostic [uid=$uid] ===")
            appendLine("exists=$exists | isActive=$isActiveVal | isPhotoLocked=$isPhotoLockedVal")
            appendLine("rawFields=${fieldNames.joinToString(", ") { "$it:${fieldTypes[it]}" }}")
            appendLine("raw['photos'] (present=$photosFieldPresent, type=${fieldTypes["photos"] ?: "absent"}): $rawPhotosValues")
            appendLine("raw['photoUrls'] (present=$photoUrlsFieldPresent, type=${fieldTypes["photoUrls"] ?: "absent"}): $rawPhotoUrlsValues")
            appendLine("raw['profilePhotoUrl'] (present=$profilePhotoUrlFieldPresent): '$rawProfilePhotoUrl'")
            appendLine("validHttpsIn_'photos' (${validHttpsInPhotos.size}): $validHttpsInPhotos | invalidIn_'photos': $invalidInPhotos")
            appendLine("validHttpsAcrossDoc (${validHttpsAcrossDoc.size}): $validHttpsAcrossDoc | invalidAcrossDoc: $invalidAcrossDoc")
            appendLine("shieldedPhotoUrls=$rawShielded | allowedViewerUids=$rawAllowedViewers")
            appendLine("appRetrieved.profilePhotoUrl='$appPrimary' | appRetrieved.allPhotos (${appRetrievedAll.size}): $appRetrievedAll")
            appendLine("mappedEntity.effectivePhotos (${entityPhotos.size}): $entityPhotos | mappedEntity.isPhotoLocked=${mappedEntity?.isPhotoLocked}")
            appendLine("matchesExpectedSchema=$matchesSchema | matchesAppRetrieval=$matchesRetrieval")
            append("warnings=${if (warnings.isEmpty()) "NONE" else warnings.joinToString("; ")}")
        }

        logger(warnings.isNotEmpty(), reportText)

        return PublicProfileDiagnosticReport(
            uid = uid,
            documentExists = true,
            rawFieldNames = fieldNames,
            rawFieldTypes = fieldTypes,
            photosFieldPresent = photosFieldPresent,
            photoUrlsFieldPresent = photoUrlsFieldPresent,
            profilePhotoUrlFieldPresent = profilePhotoUrlFieldPresent,
            rawPhotosFieldValues = rawPhotosValues,
            rawPhotoUrlsFieldValues = rawPhotoUrlsValues,
            rawProfilePhotoUrl = rawProfilePhotoUrl,
            validHttpsUrlsInPhotosField = validHttpsInPhotos,
            invalidEntriesInPhotosField = invalidInPhotos,
            validHttpsUrlsAcrossDoc = validHttpsAcrossDoc,
            invalidPhotoEntriesAcrossDoc = invalidAcrossDoc,
            appRetrievedAllPhotos = appRetrievedAll,
            appRetrievedProfilePhotoUrl = appPrimary,
            mappedEntityEffectivePhotos = entityPhotos,
            isActive = isActiveVal,
            isPhotoLocked = isPhotoLockedVal,
            shieldedPhotoUrls = rawShielded,
            allowedViewerUids = rawAllowedViewers,
            schemaWarnings = warnings,
            matchesExpectedSchema = matchesSchema,
            matchesAppRetrieval = matchesRetrieval,
            formattedReport = reportText
        )
    }

    private fun extractRawStringEntries(raw: Any?): List<String> {
        if (raw == null) return emptyList()
        return when (raw) {
            is List<*> -> raw.map { it?.toString()?.trim().orEmpty() }
            is Array<*> -> raw.map { it?.toString()?.trim().orEmpty() }
            is String -> raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            else -> listOf(raw.toString().trim())
        }
    }
}

private suspend fun <T> Task<T>.awaitDiagnosticTask(): T = suspendCancellableCoroutine { continuation ->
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
