package com.example.data.ai

import android.util.Log
import com.example.BuildConfig
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.UserProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class GeminiAiService {
    private val apiKey: String = BuildConfig.GEMINI_API_KEY
    private val modelName = "gemini-2.5-flash"

    suspend fun generateMatchInsights(
        userProfile: UserProfileEntity,
        matchedProfile: MatrimonyProfileEntity
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "MOCK_KEY" || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "Gemini API key is not configured. Please add GEMINI_API_KEY in the AI Studio Secrets panel to generate real-time AI match insights."
        }

        val prompt = """
            You are Gulmate's AI Kundli & Relationship Advisor.
            Analyze compatibility between:
            User: ${userProfile.name}, ${userProfile.age} yrs, ${userProfile.religion} (${userProfile.caste}), ${userProfile.profession}, ${userProfile.city}, ${userProfile.familyValues} values.
            Match: ${matchedProfile.name}, ${matchedProfile.age} yrs, ${matchedProfile.religion} (${matchedProfile.caste}), ${matchedProfile.profession}, ${matchedProfile.city}, ${matchedProfile.familyValues} values.
            
            Provide a concise, encouraging 3-bullet point compatibility report:
            1. Kundli & Value Harmony (estimate Guna score out of 36)
            2. Lifestyle & Career Synergy
            3. Recommended Conversation Starter
        """.trimIndent()

        try {
            val responseText = callGeminiApi(prompt)
            if (responseText.isNotBlank()) responseText else "Unable to generate AI insights at this time. Please try again."
        } catch (e: Exception) {
            Log.e("GeminiAiService", "Error calling Gemini API: ${e.message}", e)
            "AI Insights service is currently unavailable (${e.localizedMessage ?: "Network error"})."
        }
    }

    suspend fun generateMatrimonyBio(
        name: String,
        profession: String,
        familyValues: String,
        hobbies: String
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "MOCK_KEY" || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "Warm, family-oriented $profession based in India. Raised with $familyValues values, I appreciate simple joys like $hobbies. Looking for an understanding partner who values mutual respect, warm conversations, and family togetherness."
        }

        val prompt = "Write an appealing, respectful, and charming 3-sentence Indian Matrimony bio for $name. Profession: $profession. Values: $familyValues. Hobbies: $hobbies. Keep tone warm, modern, and traditional."

        try {
            val responseText = callGeminiApi(prompt)
            if (responseText.isNotBlank()) responseText else "Warm, family-oriented $profession based in India. Raised with $familyValues values, I appreciate simple joys like $hobbies."
        } catch (e: Exception) {
            Log.e("GeminiAiService", "Error generating bio: ${e.message}", e)
            "Warm, family-oriented $profession based in India. Raised with $familyValues values, I appreciate simple joys like $hobbies."
        }
    }

    suspend fun generateIcebreakers(matchedProfile: MatrimonyProfileEntity): List<String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "MOCK_KEY" || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext listOf(
                "Namaste ${matchedProfile.name}! I noticed your interest in ${matchedProfile.hobbies.split(",").firstOrNull() ?: "travel"}. How did you get started?",
                "Hi ${matchedProfile.name}, really liked your background in ${matchedProfile.profession}. How is work at ${matchedProfile.company}?",
                "Namaste! Hope you're having a wonderful week in ${matchedProfile.city}."
            )
        }

        val prompt = "Generate 3 polite, charming Indian matrimony conversation starter questions for ${matchedProfile.name}, a ${matchedProfile.profession} from ${matchedProfile.city} interested in ${matchedProfile.hobbies}. Format as 3 separate bullet lines."

        try {
            val responseText = callGeminiApi(prompt)
            val lines = responseText.lines().map { it.replace(Regex("^[•\\-*\\d.]+\\s*"), "").trim() }.filter { it.isNotBlank() }
            if (lines.isNotEmpty()) lines.take(3) else listOf(
                "Namaste ${matchedProfile.name}! Really admired your profile.",
                "Hi ${matchedProfile.name}, how is your week going in ${matchedProfile.city}?",
                "Namaste! Hope you had a great weekend."
            )
        } catch (e: Exception) {
            Log.e("GeminiAiService", "Error generating icebreakers: ${e.message}", e)
            listOf(
                "Namaste ${matchedProfile.name}! Really admired your profile.",
                "Hi ${matchedProfile.name}, how is your week going in ${matchedProfile.city}?",
                "Namaste! Hope you had a great weekend."
            )
        }
    }

    /**
     * Optional multimodal image quality and suitability check using Gemini (`gemini-2.5-flash`).
     *
     * IMPORTANT SECURITY & BIOMETRIC POLICY:
     * Gemini is used strictly for general image-understanding and quality hints (e.g., lighting,
     * framing, or visibility feedback) when an API key is configured.
     * Actual identity matching MUST use the deterministic biometric face-verification engine
     * (`AiPhotoVerificationEngine`) with documented mathematical outputs (Skin-Chroma, LBP,
     * Luminance Grid, and Edge Gradient embeddings). A Gemini text response is NEVER treated
     * as proof that two images belong to the same person.
     */
    suspend fun assessImageQualityForVerification(imageBase64: String, mimeType: String = "image/jpeg"): String? = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "MOCK_KEY" || apiKey == "MY_GEMINI_API_KEY" || imageBase64.isBlank()) {
            return@withContext null
        }

        val prompt = "Inspect this portrait photo for image quality only (lighting, sharpness, face framing). Reply in 1 concise sentence. Do not perform identity verification."
        try {
            val urlString = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=$apiKey"
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                connectTimeout = 8_000
                readTimeout = 8_000
                doOutput = true
            }

            val requestBody = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", prompt) })
                            put(JSONObject().apply {
                                put("inline_data", JSONObject().apply {
                                    put("mime_type", mimeType)
                                    put("data", imageBase64)
                                })
                            })
                        })
                    })
                })
            }

            OutputStreamWriter(conn.outputStream).use { writer ->
                writer.write(requestBody.toString())
                writer.flush()
            }

            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                val responseString = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                val candidates = JSONObject(responseString).optJSONArray("candidates")
                val parts = candidates?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                parts?.optJSONObject(0)?.optString("text", "")?.trim()?.takeIf { it.isNotBlank() }
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w("GeminiAiService", "Optional quality check skipped: ${e.message}")
            null
        }
    }

    private fun callGeminiApi(prompt: String): String {
        val urlString = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=$apiKey"
        val url = URL(urlString)
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.doOutput = true

        val requestBody = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", prompt)
                        })
                    })
                })
            })
        }

        OutputStreamWriter(conn.outputStream).use { writer ->
            writer.write(requestBody.toString())
            writer.flush()
        }

        val responseCode = conn.responseCode
        if (responseCode == HttpURLConnection.HTTP_OK) {
            val responseString = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            val jsonResponse = JSONObject(responseString)
            val candidates = jsonResponse.optJSONArray("candidates")
            if (candidates != null && candidates.length() > 0) {
                val candidate = candidates.getJSONObject(0)
                val content = candidate.optJSONObject("content")
                val parts = content?.optJSONArray("parts")
                if (parts != null && parts.length() > 0) {
                    return parts.getJSONObject(0).optString("text", "").trim()
                }
            }
        }
        return ""
    }
}
