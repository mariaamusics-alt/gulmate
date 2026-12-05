package com.example.data.validation

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import java.util.Calendar

data class DobValidationResult(
    val isValid: Boolean,
    val age: Int = 0,
    val formattedIsoDate: String = "", // YYYY-MM-DD
    val errorMessage: String? = null
)

object DateOfBirthHelper {

    /**
     * Visual transformation that displays up to 8 raw digits (DDMMYYYY) as DD/MM/YYYY.
     * Guaranteed zero cursor jumping and natural backspace / paste.
     */
    val visualTransformation = VisualTransformation { text ->
        val trimmed = if (text.text.length > 8) text.text.substring(0, 8) else text.text
        var out = ""
        for (i in trimmed.indices) {
            out += trimmed[i]
            if (i == 1 && trimmed.length > 2) {
                out += "/"
            } else if (i == 3 && trimmed.length > 4) {
                out += "/"
            }
        }

        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                return when {
                    offset <= 2 -> offset
                    offset <= 4 -> offset + 1
                    else -> (offset + 2).coerceAtMost(out.length)
                }
            }

            override fun transformedToOriginal(offset: Int): Int {
                return when {
                    offset <= 2 -> offset
                    offset <= 5 -> (offset - 1).coerceAtLeast(0).coerceAtMost(trimmed.length)
                    else -> (offset - 2).coerceAtLeast(0).coerceAtMost(trimmed.length)
                }
            }
        }

        TransformedText(AnnotatedString(out), offsetMapping)
    }

    /**
     * Normalizes pasted or typed input into raw digits (max 8 digits).
     */
    fun filterRawDigits(input: String): String {
        return input.filter { it.isDigit() }.take(8)
    }

    /**
     * Validates DDMMYYYY raw digits, checks calendar validity, future dates,
     * minimum legal age (18+), and computes the exact age automatically.
     */
    fun validateAndCalculateAge(rawDigits: String): DobValidationResult {
        val digits = filterRawDigits(rawDigits)
        if (digits.length < 8) {
            return DobValidationResult(
                isValid = false,
                errorMessage = "Please enter complete date of birth (DD/MM/YYYY)"
            )
        }

        val day = digits.substring(0, 2).toIntOrNull() ?: 0
        val month = digits.substring(2, 4).toIntOrNull() ?: 0
        val year = digits.substring(4, 8).toIntOrNull() ?: 0

        if (month !in 1..12) {
            return DobValidationResult(isValid = false, errorMessage = "Invalid month (must be 01 to 12)")
        }

        val maxDays = when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapYear(year)) 29 else 28
            else -> 31
        }

        if (day !in 1..maxDays) {
            return DobValidationResult(isValid = false, errorMessage = "Invalid day for this month (01 to $maxDays)")
        }

        val today = Calendar.getInstance()
        val currentYear = today.get(Calendar.YEAR)
        val currentMonth = today.get(Calendar.MONTH) + 1
        val currentDay = today.get(Calendar.DAY_OF_MONTH)

        if (year < 1940) {
            return DobValidationResult(isValid = false, errorMessage = "Year cannot be earlier than 1940")
        }

        if (year > currentYear || (year == currentYear && month > currentMonth) || (year == currentYear && month == currentMonth && day > currentDay)) {
            return DobValidationResult(isValid = false, errorMessage = "Date of birth cannot be in the future")
        }

        // Calculate age
        var age = currentYear - year
        if (currentMonth < month || (currentMonth == month && currentDay < day)) {
            age--
        }

        if (age < 18) {
            return DobValidationResult(
                isValid = false,
                age = age,
                errorMessage = "Minimum age must be at least 18 years to register (Current: $age)"
            )
        }

        if (age > 80) {
            return DobValidationResult(
                isValid = false,
                age = age,
                errorMessage = "Age cannot exceed 80 years"
            )
        }

        val isoDate = String.format("%04d-%02d-%02d", year, month, day)
        return DobValidationResult(
            isValid = true,
            age = age,
            formattedIsoDate = isoDate
        )
    }

    private fun isLeapYear(year: Int): Boolean {
        return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
    }

    /**
     * Converts YYYY-MM-DD to raw digits DDMMYYYY
     */
    fun isoToRawDigits(isoDate: String): String {
        val parts = isoDate.split("-")
        if (parts.size == 3) {
            val y = parts[0]
            val m = parts[1]
            val d = parts[2]
            return d + m + y
        }
        return ""
    }
}
