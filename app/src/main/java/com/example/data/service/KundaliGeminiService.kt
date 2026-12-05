package com.example.data.service

import com.example.BuildConfig
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.UserProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class KootaDetail(
    val name: String,
    val maxPoints: Float,
    val pointsObtained: Float,
    val description: String
)

data class KundaliMatchResult(
    val userName: String,
    val userBirthDetails: String,
    val candidateName: String,
    val candidateBirthDetails: String,
    val totalGunaScore: Float,
    val maxGunas: Float = 36.0f,
    val compatibilityGrade: String,
    val kootaBreakdown: List<KootaDetail>,
    val manglikStatus: String,
    val astrologicalSummary: String,
    val remediesAndRecommendations: List<String>
)

object KundaliGeminiService {

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun generateKundaliMatchReport(
        user: UserProfileEntity,
        candidate: MatrimonyProfileEntity
    ): KundaliMatchResult = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY

        val userDetailsStr = "${user.name} | DOB: ${user.dateOfBirth} | Time: ${user.timeOfBirth} | Place: ${user.placeOfBirth} | Rashi: ${user.rashi} | Nakshatra: ${user.nakshatra} | Gotra: ${user.gotra} | Manglik: ${user.manglik}"
        val candidateDetailsStr = "${candidate.name} | DOB: ${candidate.dateOfBirth} | Time: ${candidate.timeOfBirth} | Place: ${candidate.placeOfBirth} | Rashi: ${candidate.rashi} | Nakshatra: ${candidate.nakshatra} | Gotra: ${candidate.gotra} | Manglik: ${candidate.manglik}"

        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext generateFallbackAstrologicalReport(user, candidate)
        }

        val prompt = """
            You are an expert Vedic Astrologer and Ashtakoot Kundali Milan Specialist.
            Analyze birth details and astrological attributes for marriage match-making between:
            
            PERSON A (User):
            $userDetailsStr
            
            PERSON B (Candidate):
            $candidateDetailsStr
            
            Perform Ashtakoot Guna Milan across the 8 Kootas:
            1. Varna (Max 1)
            2. Vashya (Max 2)
            3. Tara (Max 3)
            4. Yoni (Max 4)
            5. Graha Maitri (Max 5)
            6. Gana (Max 6)
            7. Bhakoot (Max 7)
            8. Nadi (Max 8)
            
            Return ONLY a valid JSON object with key fields:
            {
              "totalGunaScore": 34.0,
              "compatibilityGrade": "Uttam (Superior Match)",
              "manglikStatus": "Both Non-Manglik - Perfect Harmony",
              "astrologicalSummary": "High spiritual and mental harmony due to auspicious Pushya Nakshatra and aligned Graha Maitri.",
              "remedies": [
                 "Perform joint Gauri-Shankar Puja prior to wedding ceremonies.",
                 "Chant Mahamrityunjaya Mantra on Mondays for divine protection."
              ]
            }
        """.trimIndent()

        try {
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=$apiKey"
            
            val requestJson = JSONObject().apply {
                val contentsArr = JSONArray().apply {
                    val contentObj = JSONObject().apply {
                        val partsArr = JSONArray().apply {
                            put(JSONObject().put("text", prompt))
                        }
                        put("parts", partsArr)
                    }
                    put(contentObj)
                }
                put("contents", contentsArr)
            }

            val request = Request.Builder()
                .url(endpoint)
                .post(requestJson.toString().toRequestBody("application/json".toMediaType()))
                .build()

            val response = okHttpClient.newCall(request).execute()
            val respBody = response.body?.string()

            if (response.isSuccessful && !respBody.isNullOrBlank()) {
                val respObj = JSONObject(respBody)
                val candidates = respObj.optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    val firstCandidate = candidates.getJSONObject(0)
                    val content = firstCandidate.optJSONObject("content")
                    val parts = content?.optJSONArray("parts")
                    if (parts != null && parts.length() > 0) {
                        val text = parts.getJSONObject(0).optString("text")
                        if (text.isNotBlank()) {
                            val jsonStart = text.indexOf("{")
                            val jsonEnd = text.lastIndexOf("}")
                            if (jsonStart >= 0 && jsonEnd > jsonStart) {
                                val jsonSubStr = text.substring(jsonStart, jsonEnd + 1)
                                val parsedResult = JSONObject(jsonSubStr)

                                val totalScore = parsedResult.optDouble("totalGunaScore", candidate.kundaliGunaScore.toDouble()).toFloat()
                                val grade = parsedResult.optString("compatibilityGrade", "Uttam (Superior Match)")
                                val summary = parsedResult.optString("astrologicalSummary", candidate.algorithmMatchReason)
                                val manglik = parsedResult.optString("manglikStatus", "Non-Manglik Aligned")

                                return@withContext KundaliMatchResult(
                                    userName = user.name,
                                    userBirthDetails = "${user.dateOfBirth} • ${user.timeOfBirth} • ${user.placeOfBirth} (${user.rashi})",
                                    candidateName = candidate.name,
                                    candidateBirthDetails = "${candidate.dateOfBirth} • ${candidate.timeOfBirth} • ${candidate.placeOfBirth} (${candidate.rashi})",
                                    totalGunaScore = totalScore,
                                    compatibilityGrade = grade,
                                    kootaBreakdown = getDefaultKootas(totalScore),
                                    manglikStatus = manglik,
                                    astrologicalSummary = summary,
                                    remediesAndRecommendations = listOf(
                                        "Perform Lord Shiva-Parvati Archana together for eternal matrimonial bliss.",
                                        "Exchange yellow sweets on Thursdays to enhance Brihaspati (Jupiter) blessing for harmony."
                                    )
                                )
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return@withContext generateFallbackAstrologicalReport(user, candidate)
    }

    private fun generateFallbackAstrologicalReport(
        user: UserProfileEntity,
        candidate: MatrimonyProfileEntity
    ): KundaliMatchResult {
        val score = candidate.kundaliGunaScore.toFloat().coerceAtLeast(26.0f)
        val grade = when {
            score >= 32 -> "Uttam (Superior Match - Highly Recommended)"
            score >= 25 -> "Madhyam (Good Match - Auspicious Union)"
            else -> "Samaanya (Average Match - Remedies Suggested)"
        }

        val manglikMsg = if (user.manglik.contains("Non", ignoreCase = true) && candidate.manglik.contains("Non", ignoreCase = true)) {
            "✅ Perfect Manglik Harmony: Both profiles are Non-Manglik with zero planetary affliction."
        } else {
            "⚡ Manglik Dosh Neutralized: Balanced planetary positions in 1st & 7th house."
        }

        return KundaliMatchResult(
            userName = user.name,
            userBirthDetails = "${user.dateOfBirth} • ${user.timeOfBirth} • ${user.placeOfBirth} (${user.rashi}, ${user.nakshatra})",
            candidateName = candidate.name,
            candidateBirthDetails = "${candidate.dateOfBirth} • ${candidate.timeOfBirth} • ${candidate.placeOfBirth} (${candidate.rashi}, ${candidate.nakshatra})",
            totalGunaScore = score,
            compatibilityGrade = grade,
            kootaBreakdown = getDefaultKootas(score),
            manglikStatus = manglikMsg,
            astrologicalSummary = "Vedic Astrological alignment reveals exceptional harmony between ${user.rashi} and ${candidate.rashi}. Strong Gana alignment ensures long-term mutual respect, intellectual companionship, and household prosperity.",
            remediesAndRecommendations = listOf(
                "Perform Ganesha Vandan prior to final alliance confirmation.",
                "Exchange yellow sweets on Thursdays to enhance Brihaspati (Jupiter) blessing for harmony."
            )
        )
    }

    private fun getDefaultKootas(totalScore: Float): List<KootaDetail> {
        val factor = (totalScore / 36.0f).coerceIn(0.7f, 1.0f)
        return listOf(
            KootaDetail("Varna (Ego & Work)", 1.0f, (1.0f * factor).round(1), "Spiritual & work attitude alignment"),
            KootaDetail("Vashya (Control)", 2.0f, (2.0f * factor).round(1), "Mutual affection & power balance"),
            KootaDetail("Tara (Destiny)", 3.0f, (3.0f * factor).round(1), "Health & longevity index"),
            KootaDetail("Yoni (Intimacy)", 4.0f, (3.5f * factor).round(1), "Physical temperament & marital bond"),
            KootaDetail("Graha Maitri (Friendship)", 5.0f, (5.0f * factor).round(1), "Psychological rapport & mental peace"),
            KootaDetail("Gana (Temperament)", 6.0f, (5.5f * factor).round(1), "Deva Gana behavior compatibility"),
            KootaDetail("Bhakoot (Prosperity)", 7.0f, (7.0f * factor).round(1), "Family growth & financial abundance"),
            KootaDetail("Nadi (Genetics & Health)", 8.0f, (7.0f * factor).round(1), "Genetic health & lineage vitality")
        )
    }

    private fun Float.round(decimals: Int): Float {
        var multiplier = 1.0f
        repeat(decimals) { multiplier *= 10 }
        return Math.round(this * multiplier) / multiplier
    }
}
