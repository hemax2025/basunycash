package com.example.core.security

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object IsoDateUtils {

    private val utcFormatters = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
    )

    fun toIsoUtc(epochMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(epochMillis))
    }

    fun parseIsoToMillis(isoString: String?): Long {
        if (isoString.isNullOrBlank()) return System.currentTimeMillis()
        for (pattern in utcFormatters) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                val parsed = sdf.parse(isoString)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return System.currentTimeMillis()
    }

    fun startOfTodayCairoMillis(): Long {
        val cairoTz = TimeZone.getTimeZone("Africa/Cairo")
        val cal = Calendar.getInstance(cairoTz)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun formatArabicTime(epochMillis: Long): String {
        val sdf = SimpleDateFormat("hh:mm a", Locale("ar", "EG"))
        sdf.timeZone = TimeZone.getTimeZone("Africa/Cairo")
        return sdf.format(Date(epochMillis))
    }

    fun formatArabicDateTime(epochMillis: Long): String {
        val sdf = SimpleDateFormat("dd MMM • hh:mm a", Locale("ar", "EG"))
        sdf.timeZone = TimeZone.getTimeZone("Africa/Cairo")
        return sdf.format(Date(epochMillis))
    }
}
