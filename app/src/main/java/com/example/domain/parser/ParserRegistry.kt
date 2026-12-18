package com.example.domain.parser

import com.example.core.ai.AiNotificationExtraction
import com.example.core.security.ArabicDigitsNormalizer
import com.example.core.security.DataSanitizer
import com.example.domain.model.SourceApp
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionDirection
import com.example.domain.model.TransactionStatus
import java.util.UUID

class ParserRegistry(
    private val parsers: Map<String, NotificationParser> = mapOf(
        "vodafone_cash" to VodafoneCashParser(),
        "nbe_phonecash" to NbePhoneCashParser(),
        "instapay" to InstaPayParser(),
        "generic" to GenericEgyptianBankParser(),
    ),
) {
    private val fallbackParser = GenericEgyptianBankParser()

    fun resolveParser(strategyId: String): NotificationParser {
        return parsers[strategyId] ?: fallbackParser
    }

    fun buildTransactionFromAiExtraction(
        sourceApp: SourceApp,
        title: String,
        body: String,
        occurredAtMillis: Long,
        userId: String,
        deviceId: String?,
        extraction: AiNotificationExtraction,
    ): Transaction? {
        if (!extraction.isFinancialTransaction) {
            return null
        }

        val sourceLabel = sourceApp.displayNameAr.ifBlank { sourceApp.displayName }
        val parser = resolveParser(sourceApp.parserStrategy)
        val regexFallback = (parser.parse(
            packageName = sourceApp.packageName,
            sourceName = sourceLabel,
            title = title,
            body = body,
            occurredAtMillis = occurredAtMillis,
        ) as? ParseResult.Success)?.transaction

        val finalAmount = if (extraction.amount > 0.0) {
            extraction.amount
        } else {
            regexFallback?.amount ?: 0.0
        }
        val finalDirection = extraction.direction
            ?: regexFallback?.direction
            ?: TransactionDirection.OUT

        val normalizedFullText = ArabicDigitsNormalizer.normalizeArabicText("$title $body")
        val finalPhone = extraction.counterpartyPhone
            ?: regexFallback?.counterpartyPhone
            ?: ParserCommonExtractor.extractCounterpartyPhoneOrAccount(normalizedFullText)
        val finalRef = extraction.referenceNo
            ?: regexFallback?.referenceNo
            ?: ParserCommonExtractor.extractReference(normalizedFullText)
        val finalCounterparty = extraction.counterpartyName
            ?: regexFallback?.counterpartyName
        val finalBalance = extraction.balanceAfter ?: regexFallback?.balanceAfter

        val rawText = DataSanitizer.sanitizeRawText("$title\n$body".trim())
        val isConfident = extraction.isHighConfidence && finalAmount > 0.0 && extraction.direction != null
        val finalStatus = if (isConfident) TransactionStatus.RECEIVED else TransactionStatus.REVIEW

        val counterpartyForHash = finalPhone ?: finalCounterparty
        val dedupHash = DataSanitizer.computeDedupHash(
            sourceName = sourceLabel,
            amount = finalAmount,
            direction = finalDirection.dbValue,
            counterparty = counterpartyForHash,
            occurredAtMillis = occurredAtMillis,
        )

        return Transaction(
            id = UUID.randomUUID().toString(),
            userId = userId,
            deviceId = deviceId,
            sourceAppId = sourceApp.id.takeIf { it.isNotBlank() },
            sourceName = sourceLabel,
            amount = finalAmount,
            direction = finalDirection,
            currency = "EGP",
            counterpartyName = finalCounterparty,
            counterpartyPhone = finalPhone,
            referenceNo = finalRef,
            balanceAfter = finalBalance,
            status = finalStatus,
            occurredAtMillis = occurredAtMillis,
            createdAtMillis = System.currentTimeMillis(),
            rawText = rawText,
            dedupHash = dedupHash,
            isSynced = false,
        )
    }

    fun parseToTransaction(
        sourceApp: SourceApp,
        title: String,
        body: String,
        occurredAtMillis: Long,
        userId: String,
        deviceId: String?,
    ): Transaction? {
        val parser = resolveParser(sourceApp.parserStrategy)
        val sourceLabel = sourceApp.displayNameAr.ifBlank { sourceApp.displayName }

        return when (
            val result = parser.parse(
                packageName = sourceApp.packageName,
                sourceName = sourceLabel,
                title = title,
                body = body,
                occurredAtMillis = occurredAtMillis,
            )
        ) {
            is ParseResult.Ignored -> null
            is ParseResult.Success -> {
                val parsed = result.transaction
                val counterpartyForHash = parsed.counterpartyPhone ?: parsed.counterpartyName
                val dedupHash = DataSanitizer.computeDedupHash(
                    sourceName = parsed.sourceName,
                    amount = parsed.amount,
                    direction = parsed.direction.dbValue,
                    counterparty = counterpartyForHash,
                    occurredAtMillis = parsed.occurredAtMillis,
                )
                Transaction(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    deviceId = deviceId,
                    sourceAppId = sourceApp.id.takeIf { it.isNotBlank() },
                    sourceName = parsed.sourceName,
                    amount = parsed.amount,
                    direction = parsed.direction,
                    currency = "EGP",
                    counterpartyName = parsed.counterpartyName,
                    counterpartyPhone = parsed.counterpartyPhone,
                    referenceNo = parsed.referenceNo,
                    balanceAfter = parsed.balanceAfter,
                    status = parsed.status,
                    occurredAtMillis = parsed.occurredAtMillis,
                    createdAtMillis = System.currentTimeMillis(),
                    rawText = parsed.rawText,
                    dedupHash = dedupHash,
                    isSynced = false,
                )
            }
        }
    }
}
