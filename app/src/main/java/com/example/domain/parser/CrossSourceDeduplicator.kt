package com.example.domain.parser

import com.example.core.security.ArabicDigitsNormalizer
import com.example.data.local.TransactionEntity
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionStatus
import kotlin.math.abs

object CrossSourceDeduplicator {

    const val CROSS_SOURCE_WINDOW_MS: Long = 180_000L // 3 minutes

    private val genericCounterparties = setOf(
        "انستاباي", "إنستاباي", "instapay", "تحويل لحظي", "تحويل", "حواله", "حوالة",
        "حسابك", "محفظتك", "طرف غير محدد", "البنك", "بنك", "فوري", "fawry",
        "رسائل sms للبنوك", "البنك الاهلي المصري", "الأهلي موبايل", "بنك مصر",
        "فودافون كاش", "فون كاش الاهلي", "اتصالات كاش", "اورانج كاش", "وي باي",
    )

    private val egyptianMobileRegex = Regex("""^(?:\+?2)?(01[0125]\d{8})$""")

    fun findCrossSourceMatch(
        incoming: Transaction,
        candidates: List<TransactionEntity>,
    ): TransactionEntity? {
        if (incoming.amount <= 0.0) return null

        return candidates
            .asSequence()
            .filter { existing -> isMatch(existing, incoming) }
            .minByOrNull { existing -> abs(existing.occurredAtMillis - incoming.occurredAtMillis) }
    }

    fun isMatch(existing: TransactionEntity, incoming: Transaction): Boolean {
        if (existing.status == TransactionStatus.IGNORED.dbValue) return false
        if (incoming.amount <= 0.0 || existing.amount <= 0.0) return false
        if (abs(existing.amount - incoming.amount) > 0.01) return false
        if (existing.direction != incoming.direction.dbValue) return false
        if (abs(existing.occurredAtMillis - incoming.occurredAtMillis) > CROSS_SOURCE_WINDOW_MS) return false

        if (existing.sourceName.equals(incoming.sourceName, ignoreCase = true)) {
            return false
        }

        if (!arePairedChannels(existing, incoming)) {
            return false
        }

        if (hasConflictingCounterparty(existing, incoming)) {
            return false
        }

        return true
    }

    fun merge(existing: TransactionEntity, incoming: Transaction): TransactionEntity {
        val mergedCounterpartyName = pickRicherCounterpartyName(
            first = existing.counterpartyName,
            second = incoming.counterpartyName,
        )
        val mergedPhone = existing.counterpartyPhone?.takeIf { it.isNotBlank() }
            ?: incoming.counterpartyPhone?.takeIf { it.isNotBlank() }
        val mergedRef = existing.referenceNo?.takeIf { it.isNotBlank() }
            ?: incoming.referenceNo?.takeIf { it.isNotBlank() }
        val mergedBalance = existing.balanceAfter ?: incoming.balanceAfter

        val mergedStatus = if (
            existing.status == TransactionStatus.REVIEW.dbValue &&
            incoming.status != TransactionStatus.REVIEW &&
            incoming.amount > 0.0
        ) {
            incoming.status.dbValue
        } else {
            existing.status
        }

        val cleanIncomingRaw = incoming.rawText.trim()
        val mergedRaw = if (cleanIncomingRaw.isBlank() || existing.rawText.contains(cleanIncomingRaw)) {
            existing.rawText
        } else {
            "${existing.rawText}\n---\n[تأكيد إضافي من ${incoming.sourceName}]: $cleanIncomingRaw"
        }

        val mergedSourceName = if (existing.sourceName == "رسائل SMS للبنوك" &&
            incoming.sourceName != "رسائل SMS للبنوك"
        ) {
            incoming.sourceName
        } else {
            existing.sourceName
        }

        return existing.copy(
            sourceName = mergedSourceName,
            counterpartyName = mergedCounterpartyName,
            counterpartyPhone = mergedPhone,
            referenceNo = mergedRef,
            balanceAfter = mergedBalance,
            status = mergedStatus,
            rawText = mergedRaw,
            isSynced = false,
        )
    }

    private fun arePairedChannels(existing: TransactionEntity, incoming: Transaction): Boolean {
        val srcA = normalizeText(existing.sourceName)
        val srcB = normalizeText(incoming.sourceName)
        val rawA = normalizeText(existing.rawText)
        val rawB = normalizeText(incoming.rawText)

        val aIsInstaPay = isInstaPaySource(srcA)
        val bIsInstaPay = isInstaPaySource(srcB)
        val aIsSms = srcA.contains("sms")
        val bIsSms = srcB.contains("sms")

        // InstaPay <-> Any Bank / Wallet / SMS
        if (aIsInstaPay != bIsInstaPay) {
            return true
        }
        // Bank/Wallet SMS <-> App Push
        if (aIsSms != bIsSms) {
            return true
        }
        // Both texts explicitly mention InstaPay / IPN / instant transfer
        val aMentionsIpn = rawA.contains("انستاباي") || rawA.contains("instapay") || rawA.contains("تحويل لحظي")
        val bMentionsIpn = rawB.contains("انستاباي") || rawB.contains("instapay") || rawB.contains("تحويل لحظي")
        if (aMentionsIpn && bMentionsIpn) {
            return true
        }
        // Same institution across two app packages (e.g. Ana Vodafone + Vodafone Cash, NBE Mobile + PhoneCash)
        val brandFamilies = listOf(
            listOf("فودافون", "vodafone"),
            listOf("الاهلي", "فون كاش", "nbe", "phonecash", "alahly"),
            listOf("بنك مصر", "bm online", "banquemisr"),
            listOf("cib", "التجاري الدولي"),
            listOf("اتصالات", "etisalat", "e&"),
            listOf("اورانج", "اورنج", "orange"),
            listOf("وي باي", "we pay"),
        )
        return brandFamilies.any { tokens ->
            tokens.any { srcA.contains(it) } && tokens.any { srcB.contains(it) }
        }
    }

    private fun isInstaPaySource(normalizedSource: String): Boolean {
        return normalizedSource.contains("انستاباي") || normalizedSource.contains("instapay")
    }

    private fun hasConflictingCounterparty(existing: TransactionEntity, incoming: Transaction): Boolean {
        val phoneA = extractMobile(existing.counterpartyPhone)
        val phoneB = extractMobile(incoming.counterpartyPhone)
        if (phoneA != null && phoneB != null && phoneA != phoneB) {
            return true
        }

        val nameA = normalizeMeaningfulName(existing.counterpartyName)
        val nameB = normalizeMeaningfulName(incoming.counterpartyName)
        if (nameA != null && nameB != null) {
            if (nameA.contains(nameB) || nameB.contains(nameA)) {
                return false
            }
            val tokensA = nameA.split(" ").filter { it.length >= 3 }.toSet()
            val tokensB = nameB.split(" ").filter { it.length >= 3 }.toSet()
            if (tokensA.isNotEmpty() && tokensB.isNotEmpty() && tokensA.intersect(tokensB).isEmpty()) {
                return true
            }
        }
        return false
    }

    private fun pickRicherCounterpartyName(first: String?, second: String?): String? {
        val normFirst = normalizeMeaningfulName(first)
        val normSecond = normalizeMeaningfulName(second)
        return when {
            normFirst != null -> first?.trim()
            normSecond != null -> second?.trim()
            !first.isNullOrBlank() -> first.trim()
            !second.isNullOrBlank() -> second.trim()
            else -> null
        }
    }

    private fun normalizeMeaningfulName(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val norm = normalizeText(raw)
        if (norm.length < 3 || genericCounterparties.contains(norm)) return null
        return norm
    }

    private fun extractMobile(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val digits = ArabicDigitsNormalizer.normalizeDigits(raw).replace(Regex("[\\s-]"), "")
        return egyptianMobileRegex.matchEntire(digits)?.groupValues?.get(1)
    }

    private fun normalizeText(text: String): String {
        return ArabicDigitsNormalizer.normalizeArabicText(text)
            .replace('إ', 'ا')
            .replace('أ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .lowercase()
            .trim()
    }
}
