package com.example.data.validation

import java.util.regex.Pattern

/**
 * Validates, normalizes, and masks email addresses for Bandhan Matrimony authentication.
 */
object EmailValidator {

    private val EMAIL_REGEX = Pattern.compile(
        "^[a-zA-Z0-9_+&*-]+(?:\\.[a-zA-Z0-9_+&*-]+)*@(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,15}$"
    )

    /**
     * Trims, lowercases, and validates an email address.
     * Rejects empty, whitespace, missing @ or domain, and invalid formats.
     */
    fun normalizeEmail(input: String?): Result<String> {
        val trimmed = input?.trim().orEmpty()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Email address cannot be empty"))
        }

        val normalized = trimmed.lowercase()

        if (!EMAIL_REGEX.matcher(normalized).matches()) {
            return Result.failure(IllegalArgumentException("Please enter a valid email address (e.g., name@example.com)"))
        }

        // Domain sanity checks
        val parts = normalized.split("@")
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank() || !parts[1].contains(".")) {
            return Result.failure(IllegalArgumentException("Please enter a valid email address with a domain"))
        }

        return Result.success(normalized)
    }

    /**
     * Checks whether an email address format is valid.
     */
    fun isValidEmail(input: String?): Boolean {
        return normalizeEmail(input).isSuccess
    }

    /**
     * Masks an email address for privacy display:
     * e.g., "rahul.sharma@example.com" -> "ra***@example.com"
     * e.g., "pooja@gmail.com" -> "po***@gmail.com"
     */
    fun maskEmail(email: String): String {
        val normalized = email.trim().lowercase()
        val atIndex = normalized.indexOf('@')
        if (atIndex <= 1) return normalized

        val username = normalized.substring(0, atIndex)
        val domain = normalized.substring(atIndex)

        val visibleChars = if (username.length <= 2) 1 else 2
        val prefix = username.take(visibleChars)
        return "$prefix***$domain"
    }
}
