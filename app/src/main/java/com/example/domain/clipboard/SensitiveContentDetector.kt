package com.example.domain.clipboard

data class SensitiveAssessment(
    val isSensitive: Boolean,
    val reason: String? = null,
)

/**
 * Local-only heuristic detector for potentially sensitive clipboard content:
 * - Android 13+ system EXTRA_IS_SENSITIVE flag
 * - PEM / OpenSSH / PGP private keys
 * - Luhn-validated payment card numbers
 * - Known API keys, cloud credentials, and JWT bearer tokens
 * - Verification / OTP codes with clear authentication context
 * - Explicit password/secret assignments or high-entropy standalone secrets
 */
class SensitiveContentDetector {

    private val privateKeyRegex = Regex(
        pattern = "-----BEGIN (?:RSA |EC |DSA |OPENSSH |ENCRYPTED |PGP )?PRIVATE KEY(?: BLOCK)?-----",
    )

    private val knownTokenRegex = Regex(
        pattern = "(?:\\b(?:sk_live|sk_test|rk_live|pk_live)_[A-Za-z0-9]{16,}\\b|\\b(?:ghp|gho|ghu|ghs|ghr)_[A-Za-z0-9]{20,}\\b|\\bgithub_pat_[A-Za-z0-9_]{22,}\\b|\\bAIza[0-9A-Za-z_-]{30,}\\b|\\bAKIA[0-9A-Z]{16}\\b|\\bxox[baprs]-[0-9A-Za-z-]{10,}\\b)",
    )

    private val jwtRegex = Regex(
        pattern = "^(?:Bearer\\s+)?eyJ[A-Za-z0-9_-]{8,}\\.eyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}$",
    )

    private val otpContextRegex = Regex(
        pattern = "(?i)\\b(?:otp|one[- ]time|verification code|security code|auth(?:entication)? code|2fa|passcode|login code)\\b[^\\d]{0,24}(\\d{4,8})\\b",
    )

    private val formattedSixDigitOtpRegex = Regex("^\\d{3}[\\s-]\\d{3}$")

    private val passwordAssignmentRegex = Regex(
        pattern = "(?i)\\b(?:password|passwd|passphrase|secret_key|api_secret|client_secret|private_token)\\s*[:=]\\s*\\S{4,}",
    )

    private val cardCandidateRegex = Regex("(?:\\d[\\s-]?){13,19}")

    fun assess(
        content: String,
        isSystemMarkedSensitive: Boolean = false,
    ): SensitiveAssessment {
        if (isSystemMarkedSensitive) {
            return SensitiveAssessment(
                isSensitive = true,
                reason = "Marked sensitive by Android",
            )
        }

        val trimmed = content.trim()
        if (trimmed.isEmpty()) return SensitiveAssessment(isSensitive = false)

        if (privateKeyRegex.containsMatchIn(trimmed)) {
            return SensitiveAssessment(isSensitive = true, reason = "Private cryptographic key")
        }

        if (knownTokenRegex.containsMatchIn(trimmed) || jwtRegex.matches(trimmed)) {
            return SensitiveAssessment(isSensitive = true, reason = "API key or auth token")
        }

        if (containsValidPaymentCard(trimmed)) {
            return SensitiveAssessment(isSensitive = true, reason = "Payment card number")
        }

        if (otpContextRegex.containsMatchIn(trimmed) || formattedSixDigitOtpRegex.matches(trimmed)) {
            return SensitiveAssessment(isSensitive = true, reason = "Verification or OTP code")
        }

        if (passwordAssignmentRegex.containsMatchIn(trimmed)) {
            return SensitiveAssessment(isSensitive = true, reason = "Password or credential")
        }

        if (looksLikeStandalonePassword(trimmed)) {
            return SensitiveAssessment(isSensitive = true, reason = "High-entropy password")
        }

        return SensitiveAssessment(isSensitive = false)
    }

    /**
     * Produces a safe redacted preview string without exposing sensitive payloads in lists.
     */
    fun maskPreview(content: String, reason: String? = null): String {
        val trimmed = content.trim()
        if (reason == "Payment card number") {
            val digits = trimmed.filter { it.isDigit() }
            if (digits.length >= 4) {
                return "•••• •••• •••• ${digits.takeLast(4)}"
            }
        }
        val bulletCount = trimmed.length.coerceIn(8, 18)
        return "•".repeat(bulletCount)
    }

    private fun containsValidPaymentCard(text: String): Boolean {
        val matches = cardCandidateRegex.findAll(text)
        for (match in matches) {
            val digits = match.value.filter { it.isDigit() }
            if (digits.length !in 13..19) continue
            if (!matchesKnownCardPrefix(digits)) continue
            if (passesLuhnCheck(digits)) return true
        }
        return false
    }

    private fun matchesKnownCardPrefix(digits: String): Boolean {
        val prefix2 = digits.take(2).toIntOrNull() ?: return false
        val prefix4 = digits.take(4).toIntOrNull() ?: return false
        return digits.startsWith("4") || // Visa
            prefix2 in 51..55 || // Mastercard
            prefix4 in 2221..2720 || // Mastercard 2-series
            prefix2 == 34 || prefix2 == 37 || // Amex
            prefix4 == 6011 || prefix2 == 65 // Discover
    }

    internal fun passesLuhnCheck(digits: String): Boolean {
        if (digits.isEmpty() || digits.any { !it.isDigit() }) return false
        var sum = 0
        var doubleNext = false
        for (i in digits.length - 1 downTo 0) {
            var n = digits[i] - '0'
            if (doubleNext) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            doubleNext = !doubleNext
        }
        return sum % 10 == 0
    }

    private fun looksLikeStandalonePassword(trimmed: String): Boolean {
        if (trimmed.length !in 10..64) return false
        if (trimmed.any { it.isWhitespace() }) return false
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("www.", ignoreCase = true) ||
            trimmed.startsWith("/") ||
            trimmed.contains("://")
        ) {
            return false
        }
        val hasUpper = trimmed.any { it.isUpperCase() }
        val hasLower = trimmed.any { it.isLowerCase() }
        val hasDigit = trimmed.any { it.isDigit() }
        val hasSymbol = trimmed.any { !it.isLetterOrDigit() && it != '.' && it != '_' && it != '-' }
        return hasUpper && hasLower && hasDigit && hasSymbol
    }
}
