package com.example.domain.parser

import com.example.core.security.ArabicDigitsNormalizer
import com.example.core.security.DataSanitizer
import com.example.domain.model.TransactionDirection
import com.example.domain.model.TransactionStatus

enum class ParseConfidence {
    HIGH,
    LOW,
}

data class ParsedTransaction(
    val sourceName: String,
    val amount: Double,
    val direction: TransactionDirection,
    val counterpartyName: String?,
    val counterpartyPhone: String?,
    val referenceNo: String?,
    val balanceAfter: Double?,
    val occurredAtMillis: Long,
    val rawText: String,
    val status: TransactionStatus,
    val confidence: ParseConfidence,
)

sealed class ParseResult {
    data class Success(val transaction: ParsedTransaction) : ParseResult()
    data class Ignored(val reason: String) : ParseResult()
}

interface NotificationParser {
    val strategyId: String

    fun parse(
        packageName: String,
        sourceName: String,
        title: String,
        body: String,
        occurredAtMillis: Long,
    ): ParseResult
}

data class AmountExtraction(
    val amount: Double?,
    val isHeuristic: Boolean = false,
    val isAmbiguous: Boolean = false,
)

internal object ParserCommonExtractor {

    private const val CURRENCY_PATTERN =
        """(?:EGP|L\.?E\.?|ج\.?\s*م\.?|جم|جنيه(?:ات|ا|اً)?(?:\s*مصري)?|(?<![\p{L}])ج(?![\p{L}]))"""

    private val balanceRegex = Regex(
        """(?i)(?:الرصيد\s*(?:الحالي|المتاح|المتبقي|الجديد|بعد\s*العملي[ةه])?|رصيدك\s*(?:الحالي|الان|المتاح|الجديد)?|رصيد\s*(?:المحفظ[ةه]|الحساب)|(?:current|available|new|updated)?\s*balance)\s*[:=\-]?\s*(?:$CURRENCY_PATTERN\s*)?([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:$CURRENCY_PATTERN)?"""
    )

    private val currencyAmountRegex = Regex(
        """(?i)(?:$CURRENCY_PATTERN\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)|([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*$CURRENCY_PATTERN)"""
    )

    private val amountWithVerbRegex = Regex(
        """(?i)(?:^|[\s:\-,،(])(?:مبلغ|بمبلغ|قيم[ةه]|بقيم[ةه]|بـ|تحويل|بتحويل|استلام|استلمت|استقبال|استقبلت|وصلك|وصلتك|ارسال|ارسلت|سحب|سحبت|خصم|دفع|دفعت|سداد|سددت|ايداع|اضاف[ةه]|حوال[ةه]|amount|value|sum|transferred|transfer(?:\s+of)?|received|sent|debited|credited|paid|payment(?:\s+of)?|withdrawn|transaction(?:\s+of)?)\s*[:=\-]?\s*(?:$CURRENCY_PATTERN\s*)?([0-9][0-9,]*(?:\.[0-9]{1,2})?)(?![\d/:\-])"""
    )

    private val numberFollowedByVerbRegex = Regex(
        """(?i)(?<![\p{L}\d.])([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s+(?:تم\s+(?:تحويلها|استلامها|خصمها|سحبها|ايداعها|ارسالها)|transferred|received|debited|credited|paid|withdrawn)"""
    )

    private val referenceRegex = Regex(
        """(?i)(?:رقم\s*(?:العملي[ةه]|المرجع|المرجعي|الايصال|التحويل)|الرقم\s*المرجعي|مرجع|ref(?:erence)?(?:\s*no\.?|\s*#)?|rrn|txn\s*id|trx\s*id)\s*[:=\-#]?\s*([A-Z0-9\-]{4,24})"""
    )

    private val phoneRegex = Regex("""(?<!\d)(?:\+?2)?(01[0125]\d{8})(?!\d)""")
    private val maskedAccountRegex = Regex(
        """(?i)(?:حساب(?:ك|ي)?|بطاق[ةه]|كارت|card|acc(?:ount)?)\s*(?:رقم|no\.?|ending(?:\s*(?:in|with))?)?\s*[:=\-#]?\s*(?:[xX*]{2,8}|[0-9]{4,12})?(\d{4})\b"""
    )

    private val dateRegex = Regex("""\b\d{1,4}\s*[/\-]\s*\d{1,2}\s*[/\-]\s*\d{1,4}\b""")
    private val timeRegex = Regex("""(?i)\b\d{1,2}:\d{2}(?::\d{2})?\s*(?:am|pm|ص|م)?\b""")
    private val labeledNonMoneyNumberRegex = Regex(
        """(?i)(?:^|[\s،.,(])(?:رقم|برقم|كود|حساب|بطاق[ةه]|كارت|تاريخ|بتاريخ|سنه|سنة|عام|ref|no\.?|id|#|date|ending(?:\s*(?:in|with))?|last\s*4|اخر\s*4)\s*[:=\-#]?\s*[A-Z0-9\-*]+"""
    )
    private val maskedDigitsRegex = Regex("""[*xX]{2,}\d{2,6}""")
    private val standaloneNumberRegex = Regex("""(?<![\p{L}\d.])([0-9][0-9,]*(?:\.[0-9]{1,2})?)(?![\p{L}\d.])""")
    private val egyptianPhoneCheckRegex = Regex("""^(?:\+?2)?01[0125]\d{8}$""")

    private val arabicCounterpartyFromRegex = Regex(
        """(?i)(?:^|(?<=[\s:\-،.,(]))(?:من|from)\s+([^\d\n.,،:؛]+?)(?=\s+(?:\d|رقم|برقم|مبلغ|بمبلغ|بقيم[ةه]|بتاريخ|الرصيد|رصيد|مرجع|(?:على|علي)\s+(?:حساب|محفظ[ةه]|رقم|كارت|بطاق[ةه]|انستاباي|فودافون)|في\s+(?:حساب|محفظ[ةه])|عبر|بنجاح|نجاح|through|via|ref|balance|on|at|success|successfully|$)|[.,،\n]|$)"""
    )
    private val arabicCounterpartyToRegex = Regex(
        """(?i)(?:^|(?<=[\s:\-،.,(]))(?:الى|الي|لـ\s*|ل\s+|لدى|لدي|at|to)\s*([^\d\n.,،:؛]+?)(?=\s+(?:\d|رقم|برقم|مبلغ|بمبلغ|بقيم[ةه]|بتاريخ|الرصيد|رصيد|مرجع|(?:على|علي)\s+(?:حساب|محفظ[ةه]|رقم|كارت|بطاق[ةه]|انستاباي|فودافون)|في\s+(?:حساب|محفظ[ةه])|عبر|بنجاح|نجاح|through|via|ref|balance|on|at|success|successfully|$)|[.,،\n]|$)"""
    )

    fun extractBalanceAfter(normalizedArabicText: String): Pair<Double?, String> {
        val match = balanceRegex.find(normalizedArabicText) ?: return null to normalizedArabicText
        val balance = ArabicDigitsNormalizer.parseAmount(match.groupValues[1])
        val textWithoutBalance = normalizedArabicText.removeRange(match.range)
        return balance to textWithoutBalance
    }

    fun extractAmount(textWithoutBalance: String): Double? {
        return extractAmountSmart(textWithoutBalance, allowHeuristicFallback = true).amount
    }

    fun extractAmountSmart(
        textWithoutBalance: String,
        allowHeuristicFallback: Boolean = true,
    ): AmountExtraction {
        // Tier 1: Explicit currency notation (EGP, L.E., ج.م., جنيه, جم, ج)
        for (match in currencyAmountRegex.findAll(textWithoutBalance)) {
            val raw = match.groupValues[1].ifBlank { match.groupValues[2] }
            val parsed = parseValidMonetaryValue(raw)
            if (parsed != null) {
                return AmountExtraction(amount = parsed, isHeuristic = false, isAmbiguous = false)
            }
        }

        // Tier 2: Transaction verb / amount label + number (or number + verb)
        for (match in amountWithVerbRegex.findAll(textWithoutBalance)) {
            val raw = match.groupValues[1]
            val parsed = parseValidMonetaryValue(raw)
            if (parsed != null) {
                return AmountExtraction(amount = parsed, isHeuristic = false, isAmbiguous = false)
            }
        }

        for (match in numberFollowedByVerbRegex.findAll(textWithoutBalance)) {
            val parsed = parseValidMonetaryValue(match.groupValues[1])
            if (parsed != null) {
                return AmountExtraction(amount = parsed, isHeuristic = false, isAmbiguous = false)
            }
        }

        if (!allowHeuristicFallback) {
            return AmountExtraction(amount = null)
        }

        // Tier 3: Smart contextual numeric fallback (strips dates, times, phones, cards, refs, IDs)
        var cleaned = textWithoutBalance
        cleaned = referenceRegex.replace(cleaned, " ")
        cleaned = phoneRegex.replace(cleaned, " ")
        cleaned = maskedAccountRegex.replace(cleaned, " ")
        cleaned = maskedDigitsRegex.replace(cleaned, " ")
        cleaned = dateRegex.replace(cleaned, " ")
        cleaned = timeRegex.replace(cleaned, " ")
        cleaned = labeledNonMoneyNumberRegex.replace(cleaned, " ")

        data class Candidate(val raw: String, val value: Double, val isFormatted: Boolean)

        val candidates = standaloneNumberRegex.findAll(cleaned)
            .mapNotNull { match ->
                val raw = match.groupValues[1]
                val value = parseValidMonetaryValue(raw) ?: return@mapNotNull null
                val hasFormatting = raw.contains(',') || raw.contains('.')
                // Skip bare 4-digit years like 2025/2026 unless formatted with comma/decimal
                val isBareYear = !hasFormatting && raw.length == 4 && value in 2020.0..2035.0
                if (isBareYear) return@mapNotNull null
                Candidate(raw = raw, value = value, isFormatted = hasFormatting)
            }
            .toList()

        if (candidates.isEmpty()) {
            return AmountExtraction(amount = null)
        }

        val best = candidates.firstOrNull { it.isFormatted } ?: candidates.first()
        return AmountExtraction(
            amount = best.value,
            isHeuristic = true,
            isAmbiguous = candidates.size > 1,
        )
    }

    private fun parseValidMonetaryValue(raw: String): Double? {
        val compact = raw.replace(",", "").replace(" ", "").trim()
        if (compact.isEmpty()) return null
        // Reject integer strings with leading zeros (e.g. "010..." phone fragments or "05" codes)
        if (!compact.contains('.') && compact.length > 1 && compact.startsWith('0')) return null
        if (egyptianPhoneCheckRegex.matches(compact)) return null
        val value = ArabicDigitsNormalizer.parseAmount(compact) ?: return null
        if (value <= 0.0 || value > 10_000_000.0) return null
        return value
    }

    fun extractReference(normalizedText: String): String? {
        val match = referenceRegex.find(normalizedText) ?: return null
        return match.groupValues[1].trim().takeIf { it.isNotBlank() }
    }

    fun extractCounterpartyPhoneOrAccount(normalizedText: String): String? {
        val phoneMatch = phoneRegex.find(normalizedText)
        if (phoneMatch != null) {
            return DataSanitizer.maskAccountOrPhone(phoneMatch.groupValues[1])
        }
        val accMatch = maskedAccountRegex.find(normalizedText)
        if (accMatch != null) {
            return "****${accMatch.groupValues[1]}"
        }
        return null
    }

    fun extractCounterpartyName(
        normalizedArabicText: String,
        direction: TransactionDirection?,
    ): String? {
        val primaryRegex = if (direction == TransactionDirection.OUT) {
            arabicCounterpartyToRegex
        } else {
            arabicCounterpartyFromRegex
        }
        val secondaryRegex = if (direction == TransactionDirection.OUT) {
            arabicCounterpartyFromRegex
        } else {
            arabicCounterpartyToRegex
        }

        val stopWords = setOf(
            "حسابك", "حسابي", "محفظتك", "محفظه", "محفظة", "الحساب", "المحفظه", "المحفظة",
            "البطاقة", "البطاقه", "انستاباي", "فودافون كاش", "فون كاش",
            "البنك", "الماكينة", "الماكينه", "atm", "your account", "wallet", "instapay",
            "account", "phonecash",
            "بنجاح", "نجاح", "تم", "العمليه", "العملية", "عمليه", "عملية",
            "التحويل", "تحويل", "الحواله", "الحوالة", "حواله", "حوالة",
            "مبلغ", "بمبلغ", "قيمه", "قيمة", "success", "successfully", "completed",
            "done", "transaction", "transfer",
        )

        val candidates = sequence {
            yieldAll(primaryRegex.findAll(normalizedArabicText).map { it.groupValues[1] })
            yieldAll(secondaryRegex.findAll(normalizedArabicText).map { it.groupValues[1] })
        }

        for (rawCandidate in candidates) {
            val cleaned = rawCandidate
                .replace(Regex("^(حساب|محفظ[ةه]|السيد|الاستاذ|شرك[ةه]|متجر|client|merchant)\\s+", RegexOption.IGNORE_CASE), "")
                .replace(Regex("(?:\\s+(?:بنجاح|نجاح|تم|عبر\\s+انستاباي|عبر\\s+فودافون(?:\\s+كاش)?|via\\s+instapay|successfully|success|completed))+$", RegexOption.IGNORE_CASE), "")
                .trim()

            val normalizedCheck = cleaned.replace('\u0629', '\u0647').lowercase()
            if (cleaned.length >= 2 && !stopWords.contains(normalizedCheck) && !stopWords.contains(cleaned.lowercase())) {
                return cleaned.take(60)
            }
        }
        return null
    }
}
