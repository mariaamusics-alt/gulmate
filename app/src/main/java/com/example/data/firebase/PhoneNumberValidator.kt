package com.example.data.firebase

/**
 * Validates and normalizes Indian mobile phone numbers to E.164 standard (+91XXXXXXXXXX).
 * Complies strictly with Indian National Numbering Plan:
 * - 10 digits in length (excluding country code)
 * - Must begin with 6, 7, 8, or 9
 */
object PhoneNumberValidator {

    fun normalizeIndianPhoneNumber(input: String): Result<String> {
        val trimmed = input.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Mobile number cannot be empty"))
        }

        val digits = trimmed.filter { it.isDigit() }
        val tenDigit = when {
            digits.length == 14 && digits.startsWith("0091") -> digits.substring(4)
            digits.length == 13 && digits.startsWith("910") -> digits.substring(3)
            trimmed.startsWith("+91") && digits.length == 12 && digits.startsWith("91") -> digits.substring(2)
            trimmed.startsWith("0") && digits.length == 11 -> digits.substring(1)
            digits.length == 12 && digits.startsWith("91") -> digits.substring(2)
            digits.length == 11 && digits.startsWith("0") -> digits.substring(1)
            digits.length == 10 -> digits
            else -> return Result.failure(
                IllegalArgumentException("Please enter a valid 10-digit mobile number")
            )
        }

        if (tenDigit.length != 10) {
            return Result.failure(
                IllegalArgumentException("Mobile number must be exactly 10 digits")
            )
        }

        val firstChar = tenDigit.first()
        if (firstChar !in listOf('6', '7', '8', '9')) {
            return Result.failure(
                IllegalArgumentException("Indian mobile numbers must start with 6, 7, 8, or 9")
            )
        }

        return Result.success("+91$tenDigit")
    }

    fun extractClean10Digits(input: String): String {
        val trimmed = input.trim()
        val digits = trimmed.filter { it.isDigit() }
        return when {
            digits.length == 12 && digits.startsWith("91") -> digits.substring(2)
            digits.length == 11 && digits.startsWith("0") -> digits.substring(1)
            digits.length > 10 -> digits.takeLast(10)
            else -> digits
        }
    }

    fun isValidIndianPhoneNumber(input: String): Boolean {
        return normalizeIndianPhoneNumber(input).isSuccess
    }
}
