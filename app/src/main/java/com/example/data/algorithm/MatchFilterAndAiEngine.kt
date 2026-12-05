package com.example.data.algorithm

import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.util.LocationDistanceHelper
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ReligionFilterMode {
    MY_RELIGION,
    ALL_RELIGIONS,
    SPECIFIC
}

data class MatchFilterCriteria(
    val religionMode: ReligionFilterMode = ReligionFilterMode.MY_RELIGION,
    val specificReligion: String = "",
    val distanceKm: Int? = null,
    val maritalStatuses: Set<String> = emptySet(),
    val minAge: Int = DEFAULT_MIN_AGE,
    val maxAge: Int = DEFAULT_MAX_AGE,
    val profession: String = "ALL",
    val city: String = "ALL",
    val caste: String = "ALL",
    val education: String = "ALL",
    val isVerifiedOnly: Boolean = false
) {
    fun activeFilterCount(): Int {
        var count = 0
        if (distanceKm != null) count++
        if (religionMode != ReligionFilterMode.MY_RELIGION) count++
        if (maritalStatuses.isNotEmpty()) count++
        if (minAge != DEFAULT_MIN_AGE || maxAge != DEFAULT_MAX_AGE) count++
        if (profession.isNotBlank() && !profession.equals("ALL", ignoreCase = true)) count++
        if (city.isNotBlank() && !city.equals("ALL", ignoreCase = true)) count++
        if (caste.isNotBlank() && !caste.equals("ALL", ignoreCase = true)) count++
        if (education.isNotBlank() && !education.equals("ALL", ignoreCase = true)) count++
        if (isVerifiedOnly) count++
        return count
    }

    companion object {
        const val DEFAULT_MIN_AGE = 18
        const val DEFAULT_MAX_AGE = 60
        const val MIN_DISTANCE_KM = 5
        const val MAX_DISTANCE_KM = 500
    }
}

data class AiMatchSummary(
    val matchPercentage: Int,
    val matchReasons: List<String>,
    val summaryLine: String
)

data class FilterMatchesResult(
    val filteredProfiles: List<MatrimonyProfileEntity>,
    val distancesByProfileId: Map<String, Double>
)

/**
 * Pure filtering and AI compatibility scoring engine for the Matches feed.
 * Guarantees strict same-religion and unmarried defaults unless user explicitly enables filters.
 */
object MatchFilterAndAiEngine {

    val SPECIFIC_RELIGIONS = listOf("Muslim", "Hindu", "Christian", "Sikh", "Jain", "Buddhist", "Other")
    val MARITAL_STATUS_CHIPS = listOf(
        "Unmarried / Never Married",
        "Divorced",
        "Widowed",
        "Awaiting Divorce / Separated"
    )

    fun normalizeReligion(raw: String): String {
        val cleaned = raw.trim().lowercase()
        return when {
            cleaned.isBlank() -> ""
            cleaned.contains("hindu") || cleaned.contains("sanatan") -> "hindu"
            cleaned.contains("muslim") || cleaned.contains("islam") -> "muslim"
            cleaned.contains("sikh") -> "sikh"
            cleaned.contains("jain") -> "jain"
            cleaned.contains("christian") || cleaned.contains("catholic") || cleaned.contains("protestant") -> "christian"
            cleaned.contains("buddhist") || cleaned.contains("buddhism") -> "buddhist"
            cleaned.contains("parsi") || cleaned.contains("zoroastrian") -> "parsi"
            else -> cleaned
        }
    }

    fun normalizeGenderCategory(rawGender: String): String {
        if (rawGender.isBlank()) return "GROOM"
        val clean = rawGender.trim().uppercase()
        return when {
            clean in listOf("GROOM", "MALE", "MAN", "M", "BOY") -> "GROOM"
            clean in listOf("BRIDE", "FEMALE", "WOMAN", "F", "GIRL") -> "BRIDE"
            else -> clean
        }
    }

    fun isDefaultUnmarriedStatus(rawStatus: String): Boolean {
        val clean = rawStatus.trim().lowercase()
        if (clean.isBlank()) return true
        val nonDefaultMarkers = listOf("divorc", "widow", "separat", "awaiting")
        return nonDefaultMarkers.none { clean.contains(it) }
    }

    fun matchesMaritalFilter(candidateStatus: String, selectedStatuses: Set<String>): Boolean {
        if (selectedStatuses.isEmpty()) {
            return isDefaultUnmarriedStatus(candidateStatus)
        }
        val cand = candidateStatus.trim().lowercase()
        return selectedStatuses.any { option ->
            when (option.trim().lowercase()) {
                "unmarried / never married", "unmarried", "never married" ->
                    cand.isBlank() || cand.contains("never") || cand.contains("unmarried") || cand == "single"
                "divorced" -> cand.contains("divorc") && !cand.contains("awaiting")
                "widowed" -> cand.contains("widow")
                "awaiting divorce / separated", "awaiting divorce", "separated" ->
                    cand.contains("awaiting") || cand.contains("separat")
                else -> cand.contains(option.trim().lowercase())
            }
        }
    }

    fun filterMatches(
        all: List<MatrimonyProfileEntity>,
        currentUser: UserProfileEntity?,
        genderFilter: String,
        query: String,
        criteria: MatchFilterCriteria,
        blockedIds: Set<String> = emptySet()
    ): FilterMatchesResult {
        val myUserSub = currentUser?.authUserId?.trim().orEmpty()
        val myDbId = currentUser?.id?.toString().orEmpty()
        val myEmail = currentUser?.email?.trim().orEmpty()
        val userReligionNorm = normalizeReligion(currentUser?.religion.orEmpty())

        val nonSelfActive = all
            .filter { it.isProfileCompleted }
            .filterNot { p ->
                if (blockedIds.contains(p.id)) return@filterNot true
                val matchSub = myUserSub.isNotBlank() &&
                    (p.id.equals(myUserSub, ignoreCase = true) || p.id.contains(myUserSub, ignoreCase = true))
                val matchDb = myDbId.isNotBlank() && p.id == "USER_MY_PROFILE_$myDbId"
                val matchEmail = myEmail.isNotBlank() && p.id.equals(myEmail, ignoreCase = true)
                matchSub || matchDb || matchEmail
            }

        // Strict opposite-gender filter
        val genderFiltered = nonSelfActive.filter { p ->
            if (genderFilter.equals("ALL", ignoreCase = true) || genderFilter.isBlank()) true
            else {
                val targetNorm = normalizeGenderCategory(genderFilter)
                val profileNorm = normalizeGenderCategory(p.gender)
                targetNorm == profileNorm || p.gender.equals(genderFilter, ignoreCase = true)
            }
        }

        // Strict Same-Religion default unless user explicitly selects Open to All or Specific religion
        val religionFiltered = genderFiltered.filter { p ->
            when (criteria.religionMode) {
                ReligionFilterMode.ALL_RELIGIONS -> true
                ReligionFilterMode.SPECIFIC -> {
                    val target = normalizeReligion(criteria.specificReligion)
                    if (target.isBlank() || target == "all") {
                        true
                    } else if (target == "other") {
                        val candNorm = normalizeReligion(p.religion)
                        candNorm !in setOf("muslim", "hindu", "christian", "sikh", "jain", "buddhist")
                    } else {
                        normalizeReligion(p.religion) == target
                    }
                }
                ReligionFilterMode.MY_RELIGION -> {
                    if (userReligionNorm.isBlank()) true
                    else normalizeReligion(p.religion) == userReligionNorm
                }
            }
        }

        val distances = mutableMapOf<String, Double>()
        val trimmedQuery = query.trim()
        val trimmedCity = criteria.city.trim()
        val trimmedProfession = criteria.profession.trim()
        val trimmedCaste = criteria.caste.trim()
        val trimmedEducation = criteria.education.trim()

        val result = religionFiltered.filter { p ->
            // 1. Free-text Search Input
            val matchQuery = trimmedQuery.isBlank() ||
                p.name.contains(trimmedQuery, ignoreCase = true) ||
                p.profession.contains(trimmedQuery, ignoreCase = true) ||
                p.education.contains(trimmedQuery, ignoreCase = true) ||
                p.city.contains(trimmedQuery, ignoreCase = true) ||
                p.state.contains(trimmedQuery, ignoreCase = true) ||
                p.caste.contains(trimmedQuery, ignoreCase = true) ||
                p.religion.contains(trimmedQuery, ignoreCase = true) ||
                p.id.contains(trimmedQuery, ignoreCase = true)

            // 2. Marital Status (Divorced/Widowed/Separated hidden in default state unless explicitly selected)
            val matchMarital = matchesMaritalFilter(p.maritalStatus, criteria.maritalStatuses)

            // 3. Age Range
            val matchAge = p.age in criteria.minAge..criteria.maxAge

            // 4. Caste, City, Education, Profession, Verified
            val matchCaste = trimmedCaste.isBlank() || trimmedCaste.equals("ALL", ignoreCase = true) ||
                p.caste.contains(trimmedCaste, ignoreCase = true)
            val matchCity = trimmedCity.isBlank() || trimmedCity.equals("ALL", ignoreCase = true) ||
                p.city.contains(trimmedCity, ignoreCase = true) ||
                p.state.contains(trimmedCity, ignoreCase = true)
            val matchEducation = trimmedEducation.isBlank() || trimmedEducation.equals("ALL", ignoreCase = true) ||
                p.education.contains(trimmedEducation, ignoreCase = true)
            val matchProfession = trimmedProfession.isBlank() || trimmedProfession.equals("ALL", ignoreCase = true) ||
                matchesProfessionTerm(p.profession, trimmedProfession)
            val matchVerified = !criteria.isVerifiedOnly || p.isVerified

            // 5. Distance Slider (only enforced when distanceKm != null)
            val distKm = LocationDistanceHelper.distanceKm(currentUser, p)
            if (distKm != null) {
                distances[p.id] = distKm
            }
            val matchDistance = criteria.distanceKm == null || (distKm != null && distKm <= criteria.distanceKm)

            matchQuery && matchMarital && matchAge && matchCaste && matchCity && matchEducation && matchProfession && matchVerified && matchDistance
        }

        return FilterMatchesResult(
            filteredProfiles = result,
            distancesByProfileId = distances
        )
    }

    private fun matchesProfessionTerm(candidateProfession: String, filterTerm: String): Boolean {
        val cand = candidateProfession.trim().lowercase()
        val term = filterTerm.trim().lowercase()
        if (cand.contains(term)) return true
        val keywords = term.split("/", ",", " ").map { it.trim() }.filter { it.length >= 2 }
        return keywords.any { cand.contains(it) }
    }

    fun computeAiMatchSummary(
        user: UserProfileEntity?,
        candidate: MatrimonyProfileEntity,
        distanceKm: Double? = null
    ): AiMatchSummary {
        val safeUser = user ?: UserProfileEntity()
        val engine = KundaliAttireMatchEngine.computeMatch(safeUser, candidate)

        var alignmentPoints = 0
        val reasons = mutableListOf<String>()

        // 1. Religion check
        val userRel = normalizeReligion(safeUser.religion)
        val candRel = normalizeReligion(candidate.religion)
        if (userRel.isNotBlank() && userRel == candRel) {
            alignmentPoints += 12
            reasons.add("Same Religion")
        }

        // 2. Profession alignment
        if (safeUser.profession.isNotBlank() && candidate.profession.isNotBlank()) {
            val userProfWords = safeUser.profession.lowercase().split(" ", "/", ",").filter { it.length > 2 }.toSet()
            val candProfLower = candidate.profession.lowercase()
            if (userProfWords.any { candProfLower.contains(it) } ||
                shareCareerCluster(safeUser.profession, candidate.profession)
            ) {
                alignmentPoints += 8
                reasons.add("Matching Profession")
            }
        }

        // 3. Location / Distance proximity
        val resolvedDist = distanceKm ?: LocationDistanceHelper.distanceKm(safeUser, candidate)
        if (safeUser.city.isNotBlank() && safeUser.city.equals(candidate.city, ignoreCase = true)) {
            alignmentPoints += 8
            reasons.add("Same City")
        } else if (resolvedDist != null && resolvedDist <= 75.0) {
            alignmentPoints += 7
            reasons.add("Nearby City (${resolvedDist.roundToInt()} km)")
        } else if (safeUser.state.isNotBlank() && safeUser.state.equals(candidate.state, ignoreCase = true)) {
            alignmentPoints += 4
            reasons.add("Same State")
        }

        // 4. Education alignment
        if (safeUser.education.isNotBlank() && candidate.education.isNotBlank()) {
            val userEduWords = safeUser.education.lowercase().split(" ", "/", ".").filter { it.length >= 2 }.toSet()
            val candEduLower = candidate.education.lowercase()
            if (userEduWords.any { candEduLower.contains(it) }) {
                alignmentPoints += 6
                reasons.add("Aligned Education")
            }
        }

        // 5. Age compatibility
        if (candidate.age in safeUser.partnerAgeMin..safeUser.partnerAgeMax ||
            (safeUser.age > 0 && abs(safeUser.age - candidate.age) <= 5)
        ) {
            alignmentPoints += 5
            if (reasons.size < 3) reasons.add("Age Aligned")
        }

        // 6. Verified badge boost
        if (candidate.isVerified) {
            alignmentPoints += 3
        }

        if (reasons.isEmpty()) {
            reasons.add("${engine.kundaliGunaScore}/36 Kundali Gunas")
        }

        val blendedScore = ((engine.overallMatchScore * 0.65f) + (55 + alignmentPoints).coerceAtMost(99) * 0.35f)
            .roundToInt()
            .coerceIn(55, 99)

        val topReasons = reasons.distinct().take(3)
        return AiMatchSummary(
            matchPercentage = blendedScore,
            matchReasons = topReasons,
            summaryLine = topReasons.joinToString(" • ")
        )
    }

    private fun shareCareerCluster(p1: String, p2: String): Boolean {
        val clusters = listOf(
            listOf("software", "engineer", "developer", "it", "tech", "data", "product", "architect"),
            listOf("doctor", "surgeon", "medical", "physician", "dentist", "health", "nurse"),
            listOf("finance", "bank", "ca", "chartered", "account", "analyst", "consult"),
            listOf("business", "founder", "entrepreneur", "ceo", "director", "manager"),
            listOf("teacher", "professor", "educator", "lecturer", "academic"),
            listOf("ias", "ips", "govt", "government", "civil", "officer")
        )
        val l1 = p1.lowercase()
        val l2 = p2.lowercase()
        return clusters.any { words -> words.any { l1.contains(it) } && words.any { l2.contains(it) } }
    }
}
