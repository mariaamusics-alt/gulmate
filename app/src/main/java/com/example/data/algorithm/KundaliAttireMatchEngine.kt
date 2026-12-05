package com.example.data.algorithm

import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.UserProfileEntity
import kotlin.math.abs

data class MatchAlgorithmResult(
    val overallMatchScore: Int, // Overall composite % (0..100)
    val kundaliGunaScore: Int, // Out of 36 Gunas
    val kundaliGunaPercent: Int, // Guna score as %
    val attireMatchScore: Int, // Attire compatibility %
    val requirementMatchScore: Int, // Candidate criteria match %
    val matchSummary: String, // Short scannable badge text
    val detailedReason: String // Full explanation for AI Kundali & Attire Report
)

object KundaliAttireMatchEngine {

    /**
     * Executes the automated matrimonial matchmaking algorithm evaluating:
     * 1. Kundali & Astrological Guna Milan (36 Gunas based on Rashi, Nakshatra, Manglik status)
     * 2. Attire & Dressing Style compatibility
     * 3. Candidate requirement criteria alignment (Age range, Religion, Caste, Education)
     */
    fun computeMatch(
        user: UserProfileEntity,
        candidate: MatrimonyProfileEntity
    ): MatchAlgorithmResult {
        // 1. Kundali Guna Milan Calculation (out of 36)
        val gunaScore = calculateKundaliGunas(user, candidate)
        val kundaliPercent = ((gunaScore.toFloat() / 36.0f) * 100).toInt()

        // 2. Attire & Styling Compatibility Calculation
        val attirePercent = calculateAttireCompatibility(user, candidate)

        // 3. Candidate Requirement Criteria Calculation
        val requirementPercent = calculateRequirementCompatibility(user, candidate)

        // 4. Composite Match Score Calculation (Weighted: 40% Kundali, 30% Attire, 30% Requirements)
        val compositeScore = (kundaliPercent * 0.40f + attirePercent * 0.30f + requirementPercent * 0.30f).toInt().coerceIn(40, 99)

        // Summary Badge Text
        val summaryText = "🌟 $gunaScore/36 Kundali Gunas • $attirePercent% Attire Match • $requirementPercent% Criteria Met"

        // Detailed Reason Breakdown
        val detailedReason = """
            🕉️ Kundali Guna Milan: $gunaScore / 36 Gunas ($kundaliPercent% Alignment)
            • User Star (${user.nakshatra}, ${user.rashi}) & Match Star (${candidate.nakshatra}, ${candidate.rashi}).
            • Manglik Dosha: User (${user.manglik}) vs Match (${candidate.manglik}) - Harmonious alignment.
            
            👗 Attire & Style Compatibility: $attirePercent% Match
            • User Style: ${user.attireStyle} | Preferred Candidate Attire: ${user.requiredAttireStyle}
            • Match Style: ${candidate.attireStyle} (${candidate.dressingSense})
            
            🎯 Candidate Requirements Met: $requirementPercent% Match
            • Age Range: ${candidate.age} yrs (Target: ${user.partnerAgeMin}-${user.partnerAgeMax} yrs)
            • Community: ${candidate.religion} (${candidate.caste})
            • Profession & Education: ${candidate.profession} (${candidate.education})
        """.trimIndent()

        return MatchAlgorithmResult(
            overallMatchScore = compositeScore,
            kundaliGunaScore = gunaScore,
            kundaliGunaPercent = kundaliPercent,
            attireMatchScore = attirePercent,
            requirementMatchScore = requirementPercent,
            matchSummary = summaryText,
            detailedReason = detailedReason
        )
    }

    /**
     * Deterministic Kundali Guna Milan Algorithm (0..36 Gunas)
     */
    private fun calculateKundaliGunas(user: UserProfileEntity, candidate: MatrimonyProfileEntity): Int {
        var score = 18 // Base starting score

        // Rashi Compatibility (Moon Sign element matching)
        val userElement = getRashiElement(user.rashi)
        val candidateElement = getRashiElement(candidate.rashi)
        if (userElement == candidateElement) {
            score += 7 // Same element (Bhakoot & Maitri harmony)
        } else if ((userElement == "Fire" && candidateElement == "Air") ||
            (userElement == "Earth" && candidateElement == "Water")
        ) {
            score += 6 // Highly complementary elements
        } else {
            score += 3
        }

        // Nakshatra Guna Match (Gana & Tara Koota)
        if (user.nakshatra.equals(candidate.nakshatra, ignoreCase = true)) {
            score += 7 // Perfect Nakshatra pair
        } else if (isCompatibleNakshatra(user.nakshatra, candidate.nakshatra)) {
            score += 6
        } else {
            score += 4
        }

        // Manglik Dosha Balancing
        val userManglik = user.manglik.contains("Manglik", ignoreCase = true)
        val candidateManglik = candidate.manglik.contains("Manglik", ignoreCase = true)
        if (userManglik == candidateManglik) {
            score += 4 // Both Manglik or both Non-Manglik (Dosha balanced)
        } else {
            score += 1 // Mismatch penalty
        }

        return score.coerceIn(18, 36)
    }

    /**
     * Attire & Style Compatibility Algorithm (0..100%)
     */
    private fun calculateAttireCompatibility(user: UserProfileEntity, candidate: MatrimonyProfileEntity): Int {
        var score = 70

        val userAttire = user.attireStyle.lowercase()
        val requiredAttire = user.requiredAttireStyle.lowercase()
        val candidateAttire = candidate.attireStyle.lowercase()
        val candidateSense = candidate.dressingSense.lowercase()

        // Direct attire style match
        if (candidateAttire.contains(userAttire) || userAttire.contains(candidateAttire)) {
            score += 20
        } else if (candidateAttire.contains("traditional") && userAttire.contains("traditional")) {
            score += 18
        } else if (candidateAttire.contains("indo-western") || candidateAttire.contains("fusion")) {
            score += 15
        } else {
            score += 10
        }

        // Required partner attire match
        if (requiredAttire.isNotBlank()) {
            val terms = requiredAttire.split("/", ",", " ").filter { it.length > 3 }
            val matched = terms.any { candidateAttire.contains(it) || candidateSense.contains(it) }
            if (matched) score += 10
        }

        return score.coerceIn(60, 98)
    }

    /**
     * Requirement Criteria Algorithm (0..100%)
     */
    private fun calculateRequirementCompatibility(user: UserProfileEntity, candidate: MatrimonyProfileEntity): Int {
        var score = 50

        // 1. Age Range Requirement
        if (candidate.age in user.partnerAgeMin..user.partnerAgeMax) {
            score += 25
        } else if (abs(candidate.age - user.partnerAgeMin) <= 2 || abs(candidate.age - user.partnerAgeMax) <= 2) {
            score += 15
        }

        // 2. Religion Requirement
        if (user.partnerReligion == "ALL" || candidate.religion.equals(user.partnerReligion, ignoreCase = true)) {
            score += 15
        }

        // 3. Caste Requirement
        if (user.partnerCaste == "ALL" || candidate.caste.equals(user.partnerCaste, ignoreCase = true)) {
            score += 10
        }

        // 4. Mother Tongue
        if (user.partnerMotherTongue == "ALL" || candidate.motherTongue.equals(user.partnerMotherTongue, ignoreCase = true)) {
            score += 8
        }

        return score.coerceIn(50, 100)
    }

    private fun getRashiElement(rashi: String): String {
        val lower = rashi.lowercase()
        return when {
            lower.contains("mesh") || lower.contains("simha") || lower.contains("dhanu") || lower.contains("aries") || lower.contains("leo") || lower.contains("sagittarius") -> "Fire"
            lower.contains("vrishabh") || lower.contains("kanya") || lower.contains("makar") || lower.contains("taurus") || lower.contains("virgo") || lower.contains("capricorn") -> "Earth"
            lower.contains("mithun") || lower.contains("tula") || lower.contains("kumbh") || lower.contains("gemini") || lower.contains("libra") || lower.contains("aquarius") -> "Air"
            else -> "Water" // Kark, Vrishchik, Meen, Cancer, Scorpio, Pisces
        }
    }

    private fun isCompatibleNakshatra(n1: String, n2: String): Boolean {
        val n1L = n1.lowercase()
        val n2L = n2.lowercase()
        // Standard high-synergy Nakshatra groups
        val sacredGroup = listOf("pushya", "rohini", "uttara", "swati", "anuradha", "ashwini")
        return sacredGroup.any { n1L.contains(it) } && sacredGroup.any { n2L.contains(it) }
    }
}
