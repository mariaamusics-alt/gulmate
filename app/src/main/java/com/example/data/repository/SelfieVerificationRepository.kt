package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.data.algorithm.AiPhotoVerificationEngine
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class BiometricVerificationResult(
    val isVerified: Boolean,
    val confidence: Int,
    val verificationStatus: String, // "VERIFIED" or "FAILED"
    val reason: String,
    val selfieStorageUrl: String = "",
    val repairedPrimaryPhotoUrl: String = "",
    val resolvedPhotoUrls: List<String> = emptyList(),
    val isServiceUnavailable: Boolean = false
)

interface SelfieVerificationRepository {
    suspend fun uploadVerificationSelfie(userId: String, selfieBytes: ByteArray): Result<String>
    suspend fun verifySelfieWithGemini(
        selfieBytes: ByteArray,
        profileImageUrl: String,
        primaryPhotoBytesOverride: ByteArray? = null,
        referencePhotoUrls: List<String> = emptyList(),
        userId: String = ""
    ): BiometricVerificationResult
    suspend fun updateFirestoreVerificationStatus(
        userId: String,
        isVerified: Boolean,
        status: String
    ): Result<Unit>
}

class DefaultSelfieVerificationRepository @JvmOverloads constructor(
    private val context: Context? = null,
    private val firestore: FirebaseFirestore? = runCatching { FirebaseFirestore.getInstance() }.getOrNull(),
    private val storage: FirebaseStorage? = runCatching { FirebaseStorage.getInstance() }.getOrNull(),
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
) : SelfieVerificationRepository {

    companion object {
        const val STRICT_IDENTITY_CONFIDENCE_THRESHOLD = 85
        const val GEMINI_VISION_MODEL = "gemini-3.8-flash"
        const val SERVICE_UNAVAILABLE_MESSAGE =
            "Verification service unavailable — please check your connection and try again."
    }

    private val db: FirebaseFirestore
        get() = firestore ?: FirebaseFirestore.getInstance()

    private val storageClient: FirebaseStorage
        get() = storage ?: FirebaseStorage.getInstance()

    private val verificationSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "isMatch" to Schema.boolean(
                    description = "True ONLY if Image 1 and Image 2 depict the exact same human individual."
                ),
                "confidence" to Schema.integer(
                    description = "Integer 0-100 confidence that both faces belong to the exact same person."
                ),
                "reason" to Schema.string(
                    description = "Concise biometric comparison mentioning bone structure, eye shape/spacing, nose bridge, jawline, and ears."
                )
            )
        )
    }

    private val generativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = GEMINI_VISION_MODEL,
            generationConfig = generationConfig {
                temperature = 0.0f
                responseMimeType = "application/json"
                responseSchema = verificationSchema
            }
        )
    }

    @Volatile
    internal var visionComparatorOverride: (suspend (Bitmap, Bitmap) -> BiometricVerificationResult?)? = null

    @Volatile private var lastMatchScore: Int = 0
    @Volatile private var lastVerificationReason: String = ""
    @Volatile private var lastSelfieStorageUrl: String = ""

    /**
     * Uploads the captured live selfie frame as compressed JPEG to Firebase Storage
     * path: users/{userId}/verification/selfie_verification.jpg
     *
     * Uses a 25-second timeout and returns Result.failure if the cloud upload fails.
     */
    override suspend fun uploadVerificationSelfie(
        userId: String,
        selfieBytes: ByteArray
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            require(userId.isNotBlank()) { "User ID cannot be blank" }
            require(selfieBytes.isNotEmpty()) { "Selfie byte buffer cannot be empty" }

            val authUser = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
            val authUid = authUser?.uid?.trim().orEmpty()
            if (authUid.isBlank()) {
                val msg = "Please sign in with your verified phone number before uploading your verification selfie."
                Log.w("SelfieVerification", "Aborted selfie upload: no active Firebase Auth session (requested userId=$userId)")
                lastSelfieStorageUrl = ""
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val trimmedUserId = userId.trim()
            val isSyntheticId = com.example.data.firebase.storage.FirebaseStoragePhotoUploader.isPlaceholderOrSyntheticUid(trimmedUserId)
            if (!isSyntheticId && trimmedUserId != authUid) {
                val msg = "Authorization error: active session UID does not match profile owner UID."
                Log.e("SelfieVerification", "$msg authUid=$authUid userId=$trimmedUserId")
                lastSelfieStorageUrl = ""
                return@withContext Result.failure(SecurityException(msg))
            }

            // Ensure fresh ID token before upload
            runCatching { authUser?.getIdToken(false)?.awaitResult() }

            val ts = System.currentTimeMillis()
            val candidatePaths = listOf(
                "users/$authUid/verification/selfie_verification.jpg",
                "users/$authUid/verification/selfie_$ts.jpg"
            )
            Log.d("SelfieVerification", "Uploading verification selfie for uid=$authUid (${selfieBytes.size} bytes)")

            var uploadException: Throwable? = null
            val uploadResult = kotlinx.coroutines.withTimeoutOrNull(25_000L) {
                val metadata = StorageMetadata.Builder()
                    .setContentType("image/jpeg")
                    .setCustomMetadata("uploadedBy", authUid)
                    .setCustomMetadata("type", "VERIFICATION_SELFIE")
                    .setCustomMetadata("timestamp", ts.toString())
                    .build()

                var resolvedUrl: String? = null
                var tokenRefreshed = false
                for (storagePath in candidatePaths) {
                    try {
                        val storageRef = storageClient.reference.child(storagePath)
                        storageRef.putBytes(selfieBytes, metadata).awaitResult()
                        val downloadUrl = storageRef.downloadUrl.awaitResult().toString().trim()
                        if (downloadUrl.isNotBlank()) {
                            Log.i("SelfieVerification", "Selfie uploaded successfully to $storagePath: $downloadUrl")
                            resolvedUrl = downloadUrl
                            break
                        } else {
                            uploadException = IllegalStateException("Firebase Storage returned an empty selfie download URL.")
                        }
                    } catch (e: Exception) {
                        uploadException = e
                        Log.e("SelfieVerification", "Firebase Storage putBytes error at $storagePath: ${e.message}", e)
                        if (com.example.data.firebase.storage.FirebaseStoragePhotoUploader.isPermissionDeniedError(e)) {
                            if (!tokenRefreshed) {
                                tokenRefreshed = true
                                runCatching { authUser?.getIdToken(true)?.awaitResult() }
                            }
                            continue
                        } else {
                            break
                        }
                    }
                }
                resolvedUrl
            }

            if (uploadResult.isNullOrBlank()) {
                val rawErr = uploadException
                    ?: java.util.concurrent.TimeoutException("Timed out after 25s uploading verification selfie to Firebase Storage.")
                val finalErr = if (com.example.data.firebase.storage.FirebaseStoragePhotoUploader.isPermissionDeniedError(rawErr)) {
                    SecurityException(
                        "Cloud Storage permission denied (HTTP 403) uploading verification selfie. Ensure storage.rules are published in Firebase Console and you are signed in.",
                        rawErr
                    )
                } else {
                    rawErr
                }
                lastSelfieStorageUrl = ""
                return@withContext Result.failure(finalErr)
            }

            lastSelfieStorageUrl = uploadResult
            Result.success(uploadResult)
        } catch (e: Exception) {
            Log.e("SelfieVerification", "Failed to upload selfie to cloud storage: ${e.message}", e)
            lastSelfieStorageUrl = ""
            Result.failure(e)
        }
    }

    /**
     * Executes genuine biometric face verification between the captured live selfie (`selfieBytes`)
     * and the user's uploaded reference profile photos retrieved from UI state, authoritative
     * Firestore (`public_profiles/{uid}` and `detailed_profiles/{uid}`), and Firebase Storage
     * (`users/{uid}/photos/public/` and `profile_pictures/{uid}/`).
     *
     * Also repairs inconsistent `profilePhotoUrl` mappings in Firestore if `photoUrls` or Storage
     * contains valid photos while `profilePhotoUrl` was blank.
     */
    override suspend fun verifySelfieWithGemini(
        selfieBytes: ByteArray,
        profileImageUrl: String,
        primaryPhotoBytesOverride: ByteArray?,
        referencePhotoUrls: List<String>,
        userId: String
    ): BiometricVerificationResult = withContext(Dispatchers.IO) {
        if (selfieBytes.isEmpty()) {
            Log.w("SelfieVerification", "Selfie bytes missing or empty. Cannot perform biometric verification.")
            return@withContext BiometricVerificationResult(
                isVerified = false,
                confidence = 0,
                verificationStatus = "FAILED",
                reason = "Live selfie photo missing. Please take a clear live selfie."
            )
        }

        val effectiveUid = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: userId.trim().takeIf { it.isNotBlank() && !it.startsWith("USER_MY_PROFILE") && !it.startsWith("onboarding_") }
            .orEmpty()

        // 1. Collect all candidate reference photo URLs from caller + authoritative Firestore + Storage
        val candidateUrls = mutableListOf<String>()
        if (profileImageUrl.isNotBlank()) candidateUrls.add(profileImageUrl.trim())
        referencePhotoUrls.forEach { url ->
            val trimmed = url.trim()
            if (trimmed.isNotBlank() && !candidateUrls.contains(trimmed)) {
                candidateUrls.add(trimmed)
            }
        }

        var firestorePrimaryUrl = ""
        val firestoreGalleryUrls = mutableListOf<String>()

        if (effectiveUid.isNotBlank()) {
            try {
                kotlinx.coroutines.withTimeoutOrNull(6000L) {
                    fun collectDocPhotos(doc: com.google.firebase.firestore.DocumentSnapshot) {
                        if (!doc.exists()) return
                        val docPrimary = (doc.getString("profilePhotoUrl") ?: doc.getString("photo1")).orEmpty().trim()
                        if (docPrimary.isNotBlank()) {
                            if (firestorePrimaryUrl.isBlank()) firestorePrimaryUrl = docPrimary
                            if (!candidateUrls.contains(docPrimary)) candidateUrls.add(0, docPrimary)
                            if (!firestoreGalleryUrls.contains(docPrimary)) firestoreGalleryUrls.add(docPrimary)
                        }
                        val slotPhotos = listOfNotNull(
                            doc.getString("photo1")?.trim(),
                            doc.getString("photo2")?.trim(),
                            doc.getString("photo3")?.trim(),
                            doc.getString("photo4")?.trim()
                        ).filter { it.isNotBlank() }
                        val listPhotos = (doc.get("photoUrls") as? List<*>)
                            ?.mapNotNull { it?.toString()?.trim() }
                            ?.filter { it.isNotBlank() }
                            .orEmpty()
                        val photosField = (doc.get("photos") as? List<*>)
                            ?.mapNotNull { it?.toString()?.trim() }
                            ?.filter { it.isNotBlank() }
                            .orEmpty()
                        val additionalRaw = doc.get("additionalPhotoUrls")
                        val additionalPhotos = when (additionalRaw) {
                            is List<*> -> additionalRaw.mapNotNull { it?.toString()?.trim() }.filter { it.isNotBlank() }
                            is String -> additionalRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }
                            else -> emptyList()
                        }
                        (slotPhotos + listPhotos + photosField + additionalPhotos).forEach { url ->
                            if (!candidateUrls.contains(url)) candidateUrls.add(url)
                            if (!firestoreGalleryUrls.contains(url)) firestoreGalleryUrls.add(url)
                        }
                    }

                    val publicDoc = db.collection("public_profiles").document(effectiveUid).get().awaitResult()
                    collectDocPhotos(publicDoc)

                    val detailedDoc = db.collection("detailed_profiles").document(effectiveUid).get().awaitResult()
                    collectDocPhotos(detailedDoc)

                    val userDoc = db.collection("users").document(effectiveUid).get().awaitResult()
                    collectDocPhotos(userDoc)
                }
            } catch (e: Exception) {
                Log.w("SelfieVerification", "Authoritative Firestore photo lookup warning: ${e.message}")
            }

            // If no remote URLs found in Firestore, inspect Firebase Storage under canonical and legacy photo paths
            val hasRemoteUrl = candidateUrls.any { it.startsWith("http://") || it.startsWith("https://") || it.startsWith("gs://") }
            if (!hasRemoteUrl && primaryPhotoBytesOverride == null) {
                val storagePaths = listOf(
                    "users/$effectiveUid/photos/public",
                    "users/$effectiveUid/photos",
                    "profile_pictures/$effectiveUid"
                )
                for (path in storagePaths) {
                    try {
                        kotlinx.coroutines.withTimeoutOrNull(4000L) {
                            val ref = storageClient.reference.child(path)
                            val listResult = ref.listAll().awaitResult()
                            for (item in listResult.items) {
                                if (!item.name.contains("selfie", ignoreCase = true) &&
                                    !item.name.contains("verification", ignoreCase = true)
                                ) {
                                    val dlUrl = item.downloadUrl.awaitResult().toString()
                                    if (dlUrl.isNotBlank() && !candidateUrls.contains(dlUrl)) {
                                        candidateUrls.add(dlUrl)
                                        if (!firestoreGalleryUrls.contains(dlUrl)) firestoreGalleryUrls.add(dlUrl)
                                    }
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.w("SelfieVerification", "Storage listAll lookup warning ($path): ${e.message}")
                    }
                }
            }

            // Repair inconsistent Firestore mapping if profilePhotoUrl was blank while valid reference photos exist
            val resolvedPrimary = firestorePrimaryUrl.ifBlank { firestoreGalleryUrls.firstOrNull().orEmpty() }
                .ifBlank { candidateUrls.firstOrNull { it.startsWith("http://") || it.startsWith("https://") }.orEmpty() }
            if (firestorePrimaryUrl.isBlank() && resolvedPrimary.isNotBlank()) {
                val mergedGallery = (listOf(resolvedPrimary) + firestoreGalleryUrls + candidateUrls.filter {
                    it.startsWith("http://") || it.startsWith("https://")
                }).distinct()
                repairFirestorePhotoMapping(effectiveUid, resolvedPrimary, mergedGallery)
            }
        }

        // 2. Download/resolve reference photo byte arrays across all candidate URLs
        val resolvedReferenceBytes = mutableListOf<ByteArray>()
        if (primaryPhotoBytesOverride != null && primaryPhotoBytesOverride.isNotEmpty()) {
            resolvedReferenceBytes.add(primaryPhotoBytesOverride)
        }

        for (url in candidateUrls) {
            if (resolvedReferenceBytes.size >= 5) break // Cap at 5 reference photos for fast verification
            val bytes = fetchImageBytes(url)
            if (bytes != null && bytes.isNotEmpty()) {
                // Avoid duplicate byte buffers
                if (resolvedReferenceBytes.none { it.size == bytes.size && it.take(32) == bytes.take(32) }) {
                    resolvedReferenceBytes.add(bytes)
                }
            }
        }

        // Fallback: if candidate URLs were stale local paths that failed to load, query Firebase Storage directly
        if (resolvedReferenceBytes.isEmpty() && effectiveUid.isNotBlank()) {
            val storagePaths = listOf(
                "users/$effectiveUid/photos/public",
                "users/$effectiveUid/photos",
                "profile_pictures/$effectiveUid"
            )
            for (path in storagePaths) {
                try {
                    kotlinx.coroutines.withTimeoutOrNull(4000L) {
                        val ref = storageClient.reference.child(path)
                        val listResult = ref.listAll().awaitResult()
                        for (item in listResult.items) {
                            if (!item.name.contains("selfie", ignoreCase = true) &&
                                !item.name.contains("verification", ignoreCase = true)
                            ) {
                                val bytes = item.getBytes(10L * 1024 * 1024).awaitResult()
                                if (bytes.isNotEmpty()) {
                                    resolvedReferenceBytes.add(bytes)
                                    val dlUrl = runCatching { item.downloadUrl.awaitResult().toString() }.getOrDefault("")
                                    if (dlUrl.isNotBlank() && !candidateUrls.contains(dlUrl)) {
                                        candidateUrls.add(dlUrl)
                                    }
                                }
                            }
                        }
                    }
                } catch (_: Exception) {}
                if (resolvedReferenceBytes.isNotEmpty()) break
            }
        }

        // Strict Requirement: Both live selfie and at least one reference profile photo MUST be present
        if (resolvedReferenceBytes.isEmpty()) {
            Log.w("SelfieVerification", "Profile photo missing or empty across local, Firestore, and Storage. Cannot verify.")
            return@withContext BiometricVerificationResult(
                isVerified = false,
                confidence = 0,
                verificationStatus = "FAILED",
                reason = "Profile photo missing. Both live selfie and primary profile photo are required to verify identity."
            )
        }

        val repairedPrimary = candidateUrls.firstOrNull().orEmpty()

        // 3. Run ML Kit face detection & tight cropping + local biometric cosine similarity scoring
        val prepared = AiPhotoVerificationEngine.prepareFaceCropsAndVerifyLocal(
            context = context,
            selfieBytes = selfieBytes,
            referencePhotoBytesList = resolvedReferenceBytes,
            referencePhotoUrls = candidateUrls
        )
        val localEngineResult = prepared.localResult

        // Strict ML Kit face check: if ML Kit found NO valid front-facing human face in selfie or reference photos, fail immediately
        if (prepared.selfieRejectedByMlKit || prepared.allRefsRejectedByMlKit) {
            lastMatchScore = 0
            lastVerificationReason = localEngineResult.detailedReport
            return@withContext BiometricVerificationResult(
                isVerified = false,
                confidence = 0,
                verificationStatus = "FAILED",
                reason = localEngineResult.detailedReport,
                repairedPrimaryPhotoUrl = repairedPrimary,
                resolvedPhotoUrls = candidateUrls.toList()
            )
        }

        // Strict ML Kit geometric landmark ratio check: reject obviously different facial proportions immediately
        if (prepared.geometricMismatch) {
            val geoScore = (prepared.geometricMatchScore ?: localEngineResult.matchScore).coerceIn(0, 84)
            lastMatchScore = geoScore
            lastVerificationReason = localEngineResult.detailedReport
            return@withContext BiometricVerificationResult(
                isVerified = false,
                confidence = geoScore,
                verificationStatus = "FAILED",
                reason = localEngineResult.detailedReport,
                repairedPrimaryPhotoUrl = repairedPrimary,
                resolvedPhotoUrls = candidateUrls.toList()
            )
        }

        // Decode face-cropped portrait bitmaps for Firebase AI Logic Gemini Vision comparison
        val effectiveSelfieBytes = prepared.croppedSelfieBytes?.takeIf { it.isNotEmpty() } ?: selfieBytes
        val selfieFaceBitmap = AiPhotoVerificationEngine.decodePortraitBitmapFromBytes(effectiveSelfieBytes)
        val effectiveRefBitmaps = prepared.croppedReferenceBytesList
            .filter { it.isNotEmpty() }
            .ifEmpty { resolvedReferenceBytes }
            .take(3)
            .mapNotNull { AiPhotoVerificationEngine.decodePortraitBitmapFromBytes(it) }

        if (selfieFaceBitmap == null || effectiveRefBitmaps.isEmpty()) {
            lastMatchScore = 0
            val decodeErr = "Could not decode facial structure from the provided image bytes."
            lastVerificationReason = decodeErr
            return@withContext BiometricVerificationResult(
                isVerified = false,
                confidence = 0,
                verificationStatus = "FAILED",
                reason = decodeErr,
                repairedPrimaryPhotoUrl = repairedPrimary,
                resolvedPhotoUrls = candidateUrls.toList()
            )
        }

        // 4. Primary identity comparison via Firebase AI Logic (Gemini Vision) — FAIL CLOSED if unavailable or mismatch
        var bestGeminiResult: BiometricVerificationResult? = null
        var lastServiceErrorReason: String? = null
        var hadServiceError = false
        for (refBitmap in effectiveRefBitmaps) {
            when (
                val outcome = callGeminiDualFaceComparison(
                    selfieBitmap = selfieFaceBitmap,
                    profileBitmap = refBitmap
                )
            ) {
                is GeminiComparisonOutcome.Verdict -> {
                    val parsed = outcome.result
                    if (bestGeminiResult == null || parsed.confidence > bestGeminiResult.confidence) {
                        bestGeminiResult = parsed
                    }
                    if (parsed.isVerified) break
                }
                is GeminiComparisonOutcome.ServiceError -> {
                    hadServiceError = true
                    lastServiceErrorReason = outcome.userMessage
                    if (outcome.isFatal) break
                }
            }
        }

        if (bestGeminiResult != null) {
            lastMatchScore = bestGeminiResult.confidence
            lastVerificationReason = bestGeminiResult.reason
            return@withContext bestGeminiResult.copy(
                repairedPrimaryPhotoUrl = repairedPrimary,
                resolvedPhotoUrls = candidateUrls.toList(),
                isServiceUnavailable = false
            )
        }

        // Fail closed: never auto-approve using local pixel/color histograms when Gemini Vision fails or is unavailable
        val unavailableReason = lastServiceErrorReason?.takeIf { it.isNotBlank() } ?: SERVICE_UNAVAILABLE_MESSAGE
        lastMatchScore = 0
        lastVerificationReason = unavailableReason
        BiometricVerificationResult(
            isVerified = false,
            confidence = 0,
            verificationStatus = "FAILED",
            reason = unavailableReason,
            repairedPrimaryPhotoUrl = repairedPrimary,
            resolvedPhotoUrls = candidateUrls.toList(),
            isServiceUnavailable = hadServiceError || lastServiceErrorReason == null
        )
    }

    private sealed interface GeminiComparisonOutcome {
        data class Verdict(val result: BiometricVerificationResult) : GeminiComparisonOutcome
        data class ServiceError(val userMessage: String, val isFatal: Boolean = true) : GeminiComparisonOutcome
    }

    private suspend fun callGeminiDualFaceComparison(
        selfieBitmap: Bitmap,
        profileBitmap: Bitmap
    ): GeminiComparisonOutcome {
        visionComparatorOverride?.let { override ->
            return try {
                val res = override(selfieBitmap, profileBitmap)
                if (res != null) {
                    GeminiComparisonOutcome.Verdict(res)
                } else {
                    GeminiComparisonOutcome.ServiceError(SERVICE_UNAVAILABLE_MESSAGE, isFatal = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("SelfieVerification", "Vision comparator override error: ${e.message}", e)
                GeminiComparisonOutcome.ServiceError(classifyServiceException(e), isFatal = true)
            }
        }

        val prompt = """
            You are a strict forensic biometric identity verifier.
            Compare Image 1 (Live selfie face crop) and Image 2 (Stored account profile face crop).
            Determine whether BOTH images clearly depict the EXACT SAME human individual.
            Carefully examine:
            1. Facial bone structure (cheekbones, brow ridge, forehead proportions, face shape)
            2. Eye shape, inter-ocular spacing, eyelid crease, and eyebrow arch
            3. Nose bridge width, tip shape, and nostril proportions
            4. Jawline contour, chin shape, and mouth/lip proportions
            5. Ear shape and placement if visible
            STRICT RULES:
            - Explicitly REJECT different individuals (set isMatch = false, confidence <= 45) even if they share similar skin tone, age, gender, ethnicity, hairstyle, glasses, or lighting.
            - If either image is blurry, heavily occluded, or not a clear front-facing human face, set isMatch = false.
            - Set isMatch = true and confidence >= 85 ONLY when you are highly certain both faces belong to the exact same person.
            Return ONLY JSON matching the schema:
            {"isMatch": boolean, "confidence": integer (0-100), "reason": string}
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) {
                generativeModel.generateContent(
                    content {
                        text(prompt)
                        image(selfieBitmap)
                        image(profileBitmap)
                    }
                )
            }
            val rawText = response.text?.trim().orEmpty()
            if (rawText.isBlank()) {
                val finishReason = response.candidates.firstOrNull()?.finishReason?.toString().orEmpty()
                Log.e("SelfieVerification", "Firebase AI Logic returned empty response text (finishReason=$finishReason).")
                val detail = if (finishReason.isNotBlank()) "empty AI response ($finishReason)" else "empty AI response"
                GeminiComparisonOutcome.ServiceError(
                    "Verification service unavailable — $detail. Please try again.",
                    isFatal = false
                )
            } else {
                val parsed = parseStructuredMatchJson(rawText)
                if (parsed != null) {
                    GeminiComparisonOutcome.Verdict(parsed)
                } else {
                    GeminiComparisonOutcome.ServiceError(
                        "Verification service unavailable — unreadable AI verification response. Please try again.",
                        isFatal = false
                    )
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e("SelfieVerification", "Firebase AI Logic face comparison timed out", e)
            GeminiComparisonOutcome.ServiceError(
                "Verification service unavailable — AI request timed out after 60 seconds. Please check your connection and try again.",
                isFatal = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("SelfieVerification", "Firebase AI Logic face comparison failed: ${e::class.java.simpleName}: ${e.message}", e)
            GeminiComparisonOutcome.ServiceError(classifyServiceException(e), isFatal = true)
        }
    }

    private fun classifyServiceException(e: Exception): String {
        val rawMsg = buildString {
            e.message?.let { append(it) }
            e.cause?.message?.let {
                if (isNotEmpty()) append(" ")
                append(it)
            }
        }.trim()
        val lower = rawMsg.lowercase()
        val simpleName = e::class.java.simpleName

        return when {
            e is com.google.firebase.ai.type.RequestTimeoutException ||
                e is java.net.SocketTimeoutException ->
                "Verification service unavailable — connection timed out. Please check your internet connection and try again."
            e is com.google.firebase.ai.type.ServiceDisabledException ||
                e is com.google.firebase.ai.type.APINotConfiguredException ->
                "Verification service unavailable — Firebase AI service is not enabled or configured yet. Please try again shortly."
            e is com.google.firebase.ai.type.PermissionMissingException ||
                e is com.google.firebase.ai.type.InvalidAPIKeyException ||
                lower.contains("app check") ||
                lower.contains("appcheck") ||
                lower.contains("attestation") ||
                lower.contains("403") ->
                "Verification service unavailable — App Check attestation failed (HTTP 403). Please ensure this app build is authorized and try again."
            e is com.google.firebase.ai.type.QuotaExceededException ||
                lower.contains("quota") ||
                lower.contains("429") ->
                "Verification service unavailable — service rate limit reached. Please wait a moment and try again."
            e is com.google.firebase.ai.type.PromptBlockedException ||
                e is com.google.firebase.ai.type.ContentBlockedException ->
                "Verification service unavailable — photo could not be processed. Please capture a clearer portrait selfie."
            e is java.net.UnknownHostException ||
                e is java.net.ConnectException ||
                e is java.io.IOException ->
                "Verification service unavailable — unable to reach verification servers. Please check your internet connection and try again."
            rawMsg.isNotBlank() ->
                "Verification service unavailable — ${rawMsg.take(120)}. Please check your connection and try again."
            else ->
                "Verification service unavailable ($simpleName) — please check your connection and try again."
        }
    }

    private suspend fun repairFirestorePhotoMapping(
        uid: String,
        primaryPhotoUrl: String,
        allPhotoUrls: List<String>
    ) {
        if (uid.isBlank() || primaryPhotoUrl.isBlank()) return
        try {
            kotlinx.coroutines.withTimeoutOrNull(4000L) {
                val publicRef = db.collection("public_profiles").document(uid)
                val detailedRef = db.collection("detailed_profiles").document(uid)
                val batch = db.batch()
                batch.set(
                    publicRef,
                    mapOf(
                        "uid" to uid,
                        "profilePhotoUrl" to primaryPhotoUrl,
                        "photoUrls" to allPhotoUrls,
                        "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                batch.set(
                    detailedRef,
                    mapOf(
                        "uid" to uid,
                        "photoUrls" to allPhotoUrls,
                        "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                batch.commit().awaitResult()
                Log.i("SelfieVerification", "Repaired inconsistent Firestore primary photo mapping for UID=$uid")
            }
        } catch (e: Exception) {
            Log.w("SelfieVerification", "Non-fatal warning repairing Firestore photo mapping: ${e.message}")
        }
    }

    /**
     * Updates Firestore user document:
     * - isVerified = true, verificationStatus = "VERIFIED" if verified
     * - isVerified = false, verificationStatus = "FAILED" if mismatch/fake
     *
     * Protected by strict timeout (4 seconds) so slow writes or permission restrictions never freeze UI.
     */
    override suspend fun updateFirestoreVerificationStatus(
        userId: String,
        isVerified: Boolean,
        status: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            require(userId.isNotBlank()) { "User ID cannot be blank" }

            val effectiveUid = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
                ?: userId.trim()

            // Skip remote Firestore write if user is not authenticated yet (onboarding phase)
            if (effectiveUid.isBlank() || effectiveUid.startsWith("onboarding_") || effectiveUid.startsWith("USER_MY_PROFILE")) {
                Log.d("SelfieVerification", "Skipping Firestore write for unauthenticated onboarding token: $effectiveUid")
                return@withContext Result.success(Unit)
            }

            val canonicalStatus = when {
                isVerified -> "VERIFIED"
                status == "NOT_VERIFIED" -> "NOT_VERIFIED"
                else -> "FAILED"
            }
            val effectiveScore = if (isVerified) {
                lastMatchScore.coerceAtLeast(STRICT_IDENTITY_CONFIDENCE_THRESHOLD)
            } else {
                lastMatchScore.coerceIn(0, STRICT_IDENTITY_CONFIDENCE_THRESHOLD - 1)
            }
            val effectiveReason = lastVerificationReason.ifBlank {
                if (isVerified) "Biometric selfie verification passed." else "Biometric selfie verification did not meet threshold."
            }

            val verificationAuditPayload = mapOf(
                "uid" to effectiveUid,
                "isVerified" to isVerified,
                "status" to canonicalStatus,
                "matchScore" to effectiveScore,
                "reason" to effectiveReason,
                "selfieUrl" to lastSelfieStorageUrl,
                "verifiedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )

            val updatePayload = mapOf(
                "uid" to effectiveUid,
                "isVerified" to isVerified,
                "verificationStatus" to canonicalStatus,
                "verificationMatchScore" to effectiveScore,
                "verificationReason" to effectiveReason,
                "verifiedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )

            val publicPayload = mapOf(
                "uid" to effectiveUid,
                "isVerified" to isVerified,
                "isPhotoVerified" to isVerified,
                "isProfileVerified" to isVerified,
                "verificationStatus" to canonicalStatus,
                "verificationMatchScore" to effectiveScore,
                "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )

            val detailedPayload = mapOf(
                "uid" to effectiveUid,
                "isVerified" to isVerified,
                "verificationStatus" to canonicalStatus,
                "verificationMatchScore" to effectiveScore,
                "verificationReason" to effectiveReason,
                "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )

            kotlinx.coroutines.withTimeoutOrNull(4000L) {
                try {
                    val verificationRef = db.collection("verifications").document(effectiveUid)
                    val userRef = db.collection("users").document(effectiveUid)
                    val publicProfileRef = db.collection("public_profiles").document(effectiveUid)
                    val detailedProfileRef = db.collection("detailed_profiles").document(effectiveUid)

                    val batch = db.batch()
                    batch.set(verificationRef, verificationAuditPayload, SetOptions.merge())
                    batch.set(userRef, updatePayload, SetOptions.merge())
                    batch.set(publicProfileRef, publicPayload, SetOptions.merge())
                    batch.set(detailedProfileRef, detailedPayload, SetOptions.merge())
                    batch.commit().awaitResult()
                    Log.i("SelfieVerification", "Firestore documents atomically updated: isVerified=$isVerified, status=$canonicalStatus, score=$effectiveScore")
                } catch (e: Exception) {
                    Log.w("SelfieVerification", "Firestore batch commit warning (non-fatal): ${e.message}")
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.w("SelfieVerification", "Failed to update Firestore verification status: ${e.message}")
            Result.success(Unit) // Non-fatal
        }
    }

    internal fun parseStructuredMatchJson(rawJson: String): BiometricVerificationResult? {
        return try {
            val cleanJson = rawJson.trim().let { text ->
                if (text.contains("{") && text.contains("}")) {
                    text.substring(text.indexOf('{'), text.lastIndexOf('}') + 1)
                } else {
                    text
                }
            }
            val parsedJson = JSONObject(cleanJson)
            val isMatch = parsedJson.optBoolean("isMatch", false) || parsedJson.optBoolean("isVerified", false)
            val confidence = parsedJson.optInt("confidence", 0).coerceIn(0, 100)
            val verified = isMatch && confidence >= STRICT_IDENTITY_CONFIDENCE_THRESHOLD
            val reason = parsedJson.optString("reason", "").trim().ifBlank {
                if (verified) {
                    "Facial bone structure, eye spacing, nose bridge, and jawline match between live selfie and profile photo."
                } else {
                    "Facial identity mismatch: live selfie does not match the person in the stored profile photo."
                }
            }

            BiometricVerificationResult(
                isVerified = verified,
                confidence = confidence,
                verificationStatus = if (verified) "VERIFIED" else "FAILED",
                reason = reason
            )
        } catch (e: Exception) {
            Log.e("SelfieVerification", "Error parsing Firebase AI verification JSON: ${e.message}")
            null
        }
    }

    private suspend fun fetchImageBytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        return@withContext try {
            when {
                url.startsWith("http://") || url.startsWith("https://") -> {
                    val request = Request.Builder().url(url).build()
                    httpClient.newCall(request).execute().use { response ->
                        if (response.isSuccessful) response.body?.bytes() else null
                    }
                }
                url.startsWith("content://") -> {
                    context?.contentResolver?.openInputStream(Uri.parse(url))?.use { it.readBytes() }
                }
                url.startsWith("file://") -> {
                    val path = Uri.parse(url).path ?: java.net.URI(url).path
                    val file = if (path != null) java.io.File(path) else null
                    if (file != null && file.exists()) file.readBytes() else null
                }
                url.startsWith("/") && java.io.File(url).exists() -> {
                    java.io.File(url).readBytes()
                }
                url.startsWith("data:image") && url.contains(";base64,") -> {
                    val base64Data = url.substringAfter(";base64,")
                    Base64.decode(base64Data, Base64.DEFAULT)
                }
                url.startsWith("gs://") -> {
                    try {
                        val ref = storageClient.getReferenceFromUrl(url)
                        ref.getBytes(10L * 1024 * 1024).awaitResult()
                    } catch (e: Exception) {
                        Log.w("SelfieVerification", "Storage gs:// getBytes error: ${e.message}")
                        null
                    }
                }
                url.startsWith("users/") || url.startsWith("profile_pictures/") || url.startsWith("profile_photos/") -> {
                    try {
                        val ref = storageClient.reference.child(url)
                        ref.getBytes(10L * 1024 * 1024).awaitResult()
                    } catch (e: Exception) {
                        Log.w("SelfieVerification", "Storage child error: ${e.message}")
                        null
                    }
                }
                url.length > 200 && !url.contains(" ") -> {
                    try {
                        Base64.decode(url, Base64.DEFAULT)
                    } catch (e: Exception) {
                        null
                    }
                }
                else -> null
            }
        } catch (e: Exception) {
            Log.w("SelfieVerification", "Unable to download profile image for comparison: ${e.message}")
            null
        }
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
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
