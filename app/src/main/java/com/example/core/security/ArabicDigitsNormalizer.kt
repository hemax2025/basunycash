package com.example.core.security

import java.util.Locale

object ArabicDigitsNormalizer {

    fun normalizeDigits(input: String): String {
        if (input.isEmpty()) return input
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - '\u0660'.code)).toChar())
                in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
                '\u066B' -> sb.append('.') // Arabic decimal separator ٫
                '\u066C' -> sb.append(',') // Arabic thousands separator ٬
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun normalizeArabicText(input: String): String {
        val digitsNormalized = normalizeDigits(input)
        return digitsNormalized
            .replace('\u0623', '\u0627') // أ -> ا
            .replace('\u0625', '\u0627') // إ -> ا
            .replace('\u0622', '\u0627') // آ -> ا
            .replace('\u0649', '\u064A') // ى -> ي
            .replace(Regex("[\u064B-\u065F\u0670]"), "") // strip tashkeel
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun parseAmount(rawNumber: String): Double? {
        val normalized = normalizeDigits(rawNumber)
            .replace(",", "")
            .replace(" ", "")
            .trim()
        val value = normalized.toDoubleOrNull() ?: return null
        return if (value >= 0.0 && value.isFinite()) value else null
    }

    fun formatEgp(amount: Double): String {
        return String.format(Locale.US, "%,.2f", amount)
    }
}
