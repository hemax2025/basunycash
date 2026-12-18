package com.example.core.security

import java.security.MessageDigest
import java.util.Locale

object DataSanitizer {

    private val cardSequenceRegex = Regex("""(?<!\d)(?:\d[ -]?){12,19}(?!\d)""")
    private val egyptianMobileRegex = Regex("""^(?:\+?2)?(01[0125]\d{8})$""")
    private val otpTokenRegex = Regex("""(?i)\b(otp|pin|cvv|passcode)\s*[:=\-]?\s*\d{3,8}\b""")

    /**
     * Masks 12-19 digit card/account numbers keeping only the last 4 digits (e.g. ****1234),
     * and strips any accidental OTP/PIN tokens before persisting raw_text.
     */
    fun sanitizeRawText(raw: String): String {
        val normalized = ArabicDigitsNormalizer.normalizeDigits(raw)
        val maskedCards = cardSequenceRegex.replace(normalized) { match ->
            val digitsOnly = match.value.filter { it.isDigit() }
            if (digitsOnly.length in 12..19) {
                "****${digitsOnly.takeLast(4)}"
            } else {
                match.value
            }
        }
        return otpTokenRegex.replace(maskedCards) { match ->
            val label = match.groupValues[1]
            "$label: ****"
        }.trim()
    }

    /**
     * Keeps valid 11-digit Egyptian phone numbers (010/011/012/015),
     * masks long bank accounts / card numbers to ****XXXX.
     */
    fun maskAccountOrPhone(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = ArabicDigitsNormalizer.normalizeDigits(raw)
            .replace(Regex("[\\s-]"), "")
            .trim()
        val mobileMatch = egyptianMobileRegex.matchEntire(cleaned)
        if (mobileMatch != null) {
            return mobileMatch.groupValues[1]
        }
        val digitsOnly = cleaned.filter { it.isDigit() }
        if (digitsOnly.length >= 8) {
            return "****${digitsOnly.takeLast(4)}"
        }
        return cleaned.take(32)
    }

    /**
     * Computes deterministic SHA-256 deduplication hash:
     * SHA256(source + amount + direction + counterparty + epoch_minute)
     */
    fun computeDedupHash(
        sourceName: String,
        amount: Double,
        direction: String,
        counterparty: String?,
        occurredAtMillis: Long,
    ): String {
        val minuteBucket = occurredAtMillis / 60_000L
        val normalizedSource = sourceName.trim().lowercase(Locale.US)
        val formattedAmount = String.format(Locale.US, "%.2f", amount)
        val normalizedDirection = direction.trim().lowercase(Locale.US)
        val normalizedCounterparty = (counterparty ?: "").trim().lowercase(Locale.US)
        val payload = "$normalizedSource|$formattedAmount|$normalizedDirection|$normalizedCounterparty|$minuteBucket"

        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
