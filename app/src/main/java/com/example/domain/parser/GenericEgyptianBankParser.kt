package com.example.domain.parser

import com.example.core.security.ArabicDigitsNormalizer
import com.example.core.security.DataSanitizer
import com.example.domain.model.TransactionDirection
import com.example.domain.model.TransactionStatus

class GenericEgyptianBankParser : NotificationParser {
    override val strategyId: String = "generic"

    override fun parse(
        packageName: String,
        sourceName: String,
        title: String,
        body: String,
        occurredAtMillis: Long,
    ): ParseResult {
        val rawCombined = listOf(title.trim(), body.trim()).filter { it.isNotEmpty() }.joinToString(" - ")
        if (FinancialNoiseFilter.shouldIgnore(title, body)) {
            return ParseResult.Ignored("OTP or promotional notification")
        }

        val sanitizedRaw = DataSanitizer.sanitizeRawText(rawCombined)
        val normalizedDigits = ArabicDigitsNormalizer.normalizeDigits(sanitizedRaw)
        val normalizedArabic = ArabicDigitsNormalizer.normalizeArabicText(sanitizedRaw)
        val normalizedLower = normalizedArabic.lowercase()

        val (balanceAfter, withoutBalance) = ParserCommonExtractor.extractBalanceAfter(normalizedArabic)
        val dirMatch = FinancialNoiseFilter.detectDirection(normalizedLower)
        val hasContext = dirMatch.direction != null || FinancialNoiseFilter.hasFinancialContext(normalizedLower)
        val amountResult = ParserCommonExtractor.extractAmountSmart(
            textWithoutBalance = withoutBalance,
            allowHeuristicFallback = hasContext,
        )
        val amount = amountResult.amount
        val phoneOrAcc = ParserCommonExtractor.extractCounterpartyPhoneOrAccount(normalizedDigits)
        val counterpartyName = ParserCommonExtractor.extractCounterpartyName(normalizedArabic, dirMatch.direction)
        val refNo = ParserCommonExtractor.extractReference(normalizedDigits)

        if (amount == null || amount <= 0.0) {
            return if (dirMatch.direction != null) {
                ParseResult.Success(
                    ParsedTransaction(
                        sourceName = sourceName,
                        amount = 0.0,
                        direction = dirMatch.direction,
                        counterpartyName = counterpartyName,
                        counterpartyPhone = phoneOrAcc,
                        referenceNo = refNo,
                        balanceAfter = balanceAfter,
                        occurredAtMillis = occurredAtMillis,
                        rawText = sanitizedRaw,
                        status = TransactionStatus.REVIEW,
                        confidence = ParseConfidence.LOW,
                    )
                )
            } else {
                ParseResult.Ignored("Not a recognizable financial notification")
            }
        }

        val resolvedDirection = dirMatch.direction ?: TransactionDirection.IN
        val highConfidence = !dirMatch.isAmbiguous && dirMatch.direction != null && !amountResult.isAmbiguous

        return ParseResult.Success(
            ParsedTransaction(
                sourceName = sourceName,
                amount = amount,
                direction = resolvedDirection,
                counterpartyName = counterpartyName,
                counterpartyPhone = phoneOrAcc,
                referenceNo = refNo,
                balanceAfter = balanceAfter,
                occurredAtMillis = occurredAtMillis,
                rawText = sanitizedRaw,
                status = if (highConfidence) TransactionStatus.RECEIVED else TransactionStatus.REVIEW,
                confidence = if (highConfidence) ParseConfidence.HIGH else ParseConfidence.LOW,
            )
        )
    }
}
