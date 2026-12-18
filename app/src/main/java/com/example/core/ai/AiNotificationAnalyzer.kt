package com.example.core.ai

import android.util.Log
import com.example.core.security.ArabicDigitsNormalizer
import com.example.core.security.DataSanitizer
import com.example.domain.model.TransactionDirection
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiNotifAnalyzer"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiNotificationExtraction(
    val isFinancialTransaction: Boolean,
    val amount: Double,
    val direction: TransactionDirection?,
    val counterpartyName: String?,
    val counterpartyPhone: String?,
    val referenceNo: String?,
    val balanceAfter: Double?,
    val isHighConfidence: Boolean,
    val reasonAr: String,
)

sealed interface AiAnalysisResult {
    data class Success(val extraction: AiNotificationExtraction) : AiAnalysisResult
    data class Error(val messageAr: String, val isTimeout: Boolean = false) : AiAnalysisResult
}

class AiNotificationAnalyzer {

    private val notificationSchema = Schema.obj(
        properties = mapOf(
            "isFinancialTransaction" to Schema.boolean(
                description = "true ONLY if this notification represents a real completed financial transaction (deposit, credit, transfer, withdrawal, payment). false for OTPs, passwords, marketing promos, login alerts, or balance-only messages."
            ),
            "amount" to Schema.double(
                description = "The exact transaction amount deposited, received, transferred, withdrawn, or paid in EGP. NEVER put the account balance (الرصيد), phone number, card digits, year, or reference ID here. Use 0.0 if none or not financial."
            ),
            "direction" to Schema.enumeration(
                values = listOf("in", "out", "unknown"),
                description = "Use 'in' when money was deposited, credited, or received into the user's account/wallet; 'out' when money was sent, transferred out, withdrawn, debited, or paid."
            ),
            "counterpartyName" to Schema.string(
                description = "Full name of sender or recipient if mentioned (never generic words like بنجاح, حسابك, تحويل). Empty if absent.",
                nullable = true,
            ),
            "counterpartyPhone" to Schema.string(
                description = "Egyptian 11-digit phone number (01...) or masked card/account last 4 digits (****1234) if present. Empty if absent.",
                nullable = true,
            ),
            "referenceNo" to Schema.string(
                description = "Transaction reference number / RRN / رقم مرجعي if present. Empty if absent.",
                nullable = true,
            ),
            "balanceAfter" to Schema.double(
                description = "Updated account or wallet balance after the transaction (الرصيد الحالي/المتاح) if explicitly stated, otherwise null.",
                nullable = true,
            ),
            "confidence" to Schema.enumeration(
                values = listOf("high", "low"),
                description = "Use 'high' if transaction status, amount, and direction are completely clear; 'low' if uncertain."
            ),
            "reasonAr" to Schema.string(
                description = "Short 1-sentence Arabic explanation of why this amount and direction were chosen."
            ),
        ),
        optionalProperties = listOf("counterpartyName", "counterpartyPhone", "referenceNo", "balanceAfter"),
    )

    private val systemPrompt = content {
        text(
            """
            You are an expert Egyptian banking, mobile wallet, and InstaPay notification parser.
            Analyze Arabic and English push notifications and SMS alerts from Egyptian payment channels
            (InstaPay, Vodafone Cash, NBE / AlAhly Mobile / PhoneCash, CIB, Banque Misr, Etisalat Cash, Orange Cash, WE Pay, QNB, AlexBank, etc.).

            Rules:
            1. Extract ONLY the actual transaction amount (المبلغ المودع أو المستلم أو المحول أو المسحوب).
            2. NEVER confuse the remaining/available account balance (الرصيد الحالي / الرصيد المتاح / Available Balance) with the transaction amount. Put the balance in balanceAfter.
            3. NEVER pick phone numbers (010/011/012/015...), masked card suffixes (****1234), dates, times, or reference numbers as the amount.
            4. Convert Arabic-Indic numerals (٠١٢٣٤٥٦٧٨٩) properly into numeric values.
            5. Direction rules:
               - 'in': تم استلام, استلمت, تم استقبال, تم إضافة, تم إيداع, إيداع, أضيف لحسابك, تحويل وارد لحسابك, وصلك, received, credited, deposited.
               - 'out': قمت بتحويل, تم إرسال, تم سحب, تم خصم, دفعت, تم سداد, شراء, debited, withdrawn, sent, paid.
               - Pay close attention to wording like "تم تحويل مبلغ 500 ج.م إلى حسابك" -> that is 'in' because it entered the user's account!
            6. Mark isFinancialTransaction = false for OTP/verification codes (كود التحقق, رمز الأمان, لا تشارك), promos/cashback ads, app updates, or failed/declined messages without a completed transfer.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = notificationSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt,
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt,
        )
    }

    suspend fun analyzeNotification(
        sourceName: String,
        title: String,
        body: String,
    ): AiAnalysisResult {
        val sanitizedTitle = DataSanitizer.sanitizeRawText(title)
        val sanitizedBody = DataSanitizer.sanitizeRawText(body)
        val prompt = """
            المصدر: $sourceName
            العنوان: $sanitizedTitle
            النص: $sanitizedBody
        """.trimIndent()

        return try {
            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                AiAnalysisResult.Error("لم يُرجع نموذج الذكاء الاصطناعي بيانات صالحة.")
            } else {
                AiAnalysisResult.Success(parseAiResponseJson(jsonString))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini notification analysis timed out after fallback", e)
            AiAnalysisResult.Error("انتهت مهلة تحليل الإشعار بالذكاء الاصطناعي.", isTimeout = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini notification analysis failed", e)
            AiAnalysisResult.Error(mapAiErrorMessage(e))
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary AI model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun mapAiErrorMessage(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        val lower = raw.lowercase()
        return when {
            "app check" in lower || "403" in lower ->
                "تعذر التحقق من أمان التطبيق (App Check 403). تأكد من فتح التطبيق بشكل طبيعي أو تحديث النسخة."
            e is QuotaExceededException || "429" in lower ->
                "تم تجاوز حد طلبات الذكاء الاصطناعي مؤقتاً. حاول بعد قليل."
            raw.isNotBlank() ->
                "تعذر فحص الإشعار بالذكاء الاصطناعي: $raw"
            else ->
                "تعذر فحص الإشعار بالذكاء الاصطناعي."
        }
    }

    companion object {
        fun parseAiResponseJson(jsonString: String): AiNotificationExtraction {
            val json = JSONObject(jsonString)
            val isFinancial = json.optBoolean("isFinancialTransaction", false)
            val rawAmount = json.optDouble("amount", 0.0)
            val amount = if (rawAmount.isNaN() || rawAmount < 0.0 || rawAmount > 10_000_000.0) 0.0 else rawAmount

            val direction = when (json.optString("direction").trim().lowercase()) {
                "in" -> TransactionDirection.IN
                "out" -> TransactionDirection.OUT
                else -> null
            }

            val rawCounterpartyName = json.optString("counterpartyName")
                .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                ?.trim()
                ?.take(60)

            val rawPhone = json.optString("counterpartyPhone")
                .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                ?.let { DataSanitizer.maskAccountOrPhone(it) }

            val rawRef = json.optString("referenceNo")
                .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                ?.let { ArabicDigitsNormalizer.normalizeDigits(it).trim().take(32) }

            val balanceAfter = if (json.has("balanceAfter") && !json.isNull("balanceAfter")) {
                val b = json.optDouble("balanceAfter", Double.NaN)
                if (!b.isNaN() && b >= 0.0 && b <= 100_000_000.0) b else null
            } else {
                null
            }

            val confidence = json.optString("confidence").trim().lowercase() == "high"
            val reasonAr = json.optString("reasonAr").trim()

            return AiNotificationExtraction(
                isFinancialTransaction = isFinancial,
                amount = amount,
                direction = direction,
                counterpartyName = rawCounterpartyName,
                counterpartyPhone = rawPhone,
                referenceNo = rawRef,
                balanceAfter = balanceAfter,
                isHighConfidence = confidence && amount > 0.0 && direction != null,
                reasonAr = reasonAr,
            )
        }
    }
}
