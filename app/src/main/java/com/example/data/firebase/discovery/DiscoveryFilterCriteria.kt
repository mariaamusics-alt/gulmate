package com.example.data.firebase.discovery

/**
 * Strongly typed discovery filter criteria for Cloud Firestore candidate queries.
 * Strictly limited to public matrimonial discovery fields.
 * ZERO private contact or identity fields.
 */
data class DiscoveryFilterCriteria(
    val gender: String = "ALL", // "BRIDE", "GROOM", or "ALL"
    val religion: String = "ALL",
    val caste: String = "ALL",
    val city: String = "ALL",
    val state: String = "ALL",
    val minAge: Int = 18,
    val maxAge: Int = 60,
    val isVerifiedOnly: Boolean = false,
    val maritalStatus: String = "ALL",
    val activeOnly: Boolean = true
) {
    companion object {
        const val MINIMUM_LEGAL_AGE = 18
        const val MAXIMUM_ALLOWED_AGE = 80
        val DEFAULT_CRITERIA = DiscoveryFilterCriteria(gender = "ALL")
    }

    /**
     * Validates matrimonial age boundaries and target gender requirement.
     */
    fun validate(): Result<Unit> {
        val cleanGen = cleanGender()
        if (cleanGen != "BRIDE" && cleanGen != "GROOM" && cleanGen != "ALL" && cleanGen.isNotBlank()) {
            return Result.failure(
                IllegalArgumentException("Invalid target discovery gender: must be strictly BRIDE, GROOM, or ALL")
            )
        }
        if (minAge < MINIMUM_LEGAL_AGE) {
            return Result.failure(
                IllegalArgumentException("Minimum age cannot be less than legal matrimonial age ($MINIMUM_LEGAL_AGE)")
            )
        }
        if (maxAge > MAXIMUM_ALLOWED_AGE) {
            return Result.failure(
                IllegalArgumentException("Maximum age cannot exceed $MAXIMUM_ALLOWED_AGE")
            )
        }
        if (minAge > maxAge) {
            return Result.failure(
                IllegalArgumentException("Minimum age ($minAge) cannot be greater than maximum age ($maxAge)")
            )
        }
        return Result.success(Unit)
    }

    fun cleanGender(): String {
        val trimmed = gender.trim().uppercase()
        return when (trimmed) {
            "GROOM", "MALE", "MAN" -> "GROOM"
            "BRIDE", "FEMALE", "WOMAN" -> "BRIDE"
            "ALL" -> "ALL"
            else -> ""
        }
    }

    fun cleanReligion(): String = if (religion.equals("ALL", ignoreCase = true)) "" else religion.trim()
    fun cleanCity(): String = if (city.equals("ALL", ignoreCase = true)) "" else city.trim()
    fun cleanCaste(): String = if (caste.equals("ALL", ignoreCase = true)) "" else caste.trim()
    fun cleanMaritalStatus(): String = if (maritalStatus.equals("ALL", ignoreCase = true)) "" else maritalStatus.trim()
}
