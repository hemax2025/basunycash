package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.ai.AiNotificationAnalyzer
import com.example.core.security.DataSanitizer
import com.example.data.repository.AuthRepository
import com.example.domain.model.SourceApp
import com.example.domain.model.SourceType
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionDirection
import com.example.domain.model.TransactionStatus
import com.example.domain.parser.CrossSourceDeduplicator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Payment Tracker", appName)
    }

    @Test
    fun `source app repository resolves sms bank alerts and ignores whatsapp`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<PaymentTrackerApp>()
        val repo = app.container.sourceAppRepository

        val smsResolved = repo.resolveSourceForNotification(
            packageName = "com.samsung.android.messaging",
            title = "VF-Cash",
            body = "تم استلام 500 جنيه من 01012345678. رصيدك الحالي 1500 جنيه",
        )
        assertNotNull(smsResolved)
        assertEquals("فودافون كاش", smsResolved!!.displayNameAr)
        assertEquals("vodafone_cash", smsResolved.parserStrategy)

        val bmCaseInsensitive = repo.resolveSourceForNotification(
            packageName = "com.banquemisr.bmonline",
            title = "BM Online",
            body = "تم إضافة 2000 جنيه إلى حسابك",
        )
        assertNotNull(bmCaseInsensitive)
        assertEquals("بنك مصر", bmCaseInsensitive!!.displayNameAr)

        val whatsappIgnored = repo.resolveSourceForNotification(
            packageName = "com.whatsapp",
            title = "Ahmed",
            body = "تم تحويل 500 جنيه من البنك الأهلي",
        )
        assertNull(whatsappIgnored)

        // Ensure local placeholder seed UUID is never sent as a foreign key to Supabase
        assertNull(repo.resolveRemoteSourceAppId("11111111-1111-1111-1111-111111111103", "إنستاباي"))
    }

    @Test
    fun `auth repository parses supabase errors accurately`() {
        val unconfirmed = AuthRepository.parseSupabaseAuthError(
            statusCode = 400,
            rawBody = """{"code":400,"error_code":"email_not_confirmed","msg":"Email not confirmed"}""",
            fallbackAr = "تعذر تسجيل الدخول",
        )
        assertTrue(unconfirmed.canResendConfirmation)
        assertTrue(unconfirmed.messageAr.contains("غير مُفعّل"))

        val badCreds = AuthRepository.parseSupabaseAuthError(
            statusCode = 400,
            rawBody = """{"error":"invalid_grant","error_description":"Invalid login credentials"}""",
            fallbackAr = "تعذر تسجيل الدخول",
        )
        assertEquals(false, badCreds.canResendConfirmation)
        assertTrue(badCreds.messageAr.contains("غير صحيحة"))

        val badKey = AuthRepository.parseSupabaseAuthError(
            statusCode = 401,
            rawBody = """{"message":"Invalid API key"}""",
            fallbackAr = "تعذر تسجيل الدخول",
        )
        assertTrue(badKey.messageAr.contains("SUPABASE_ANON_KEY"))

        val offline = AuthRepository.mapNetworkException(UnknownHostException("no dns"))
        assertTrue(offline.messageAr.contains("SUPABASE_URL"))
    }

    @Test
    fun `ai notification json parsing extracts transaction amount separately from balance and rejects otp`() {
        val depositJson = """
            {
              "isFinancialTransaction": true,
              "amount": 1500.5,
              "direction": "in",
              "counterpartyName": "أحمد علي",
              "counterpartyPhone": "01012345678",
              "referenceNo": "IPN998877",
              "balanceAfter": 18500.5,
              "confidence": "high",
              "reasonAr": "تم استلام مبلغ 1500.50 ج.م من أحمد علي"
            }
        """.trimIndent()
        val deposit = AiNotificationAnalyzer.parseAiResponseJson(depositJson)
        assertTrue(deposit.isFinancialTransaction)
        assertEquals(1500.5, deposit.amount, 0.001)
        assertEquals(TransactionDirection.IN, deposit.direction)
        assertEquals("أحمد علي", deposit.counterpartyName)
        assertEquals("01012345678", deposit.counterpartyPhone)
        assertEquals("IPN998877", deposit.referenceNo)
        assertEquals(18500.5, deposit.balanceAfter!!, 0.001)
        assertTrue(deposit.isHighConfidence)

        val otpJson = """
            {
              "isFinancialTransaction": false,
              "amount": 0.0,
              "direction": "unknown",
              "confidence": "high",
              "reasonAr": "رسالة رمز تحقق OTP وليست عملية مالية"
            }
        """.trimIndent()
        val otp = AiNotificationAnalyzer.parseAiResponseJson(otpJson)
        assertFalse(otp.isFinancialTransaction)
        assertEquals(0.0, otp.amount, 0.001)
    }

    @Test
    fun `cross source deduplicator merges instapay and bank notifications into a single transaction`() = runBlocking(Dispatchers.IO) {
        val app = ApplicationProvider.getApplicationContext<PaymentTrackerApp>()
        val repo = app.container.transactionRepository
        val dao = app.container.database.transactionDao()
        app.container.database.clearAllTables()

        val now = System.currentTimeMillis()
        val instaTx = Transaction(
            id = "tx-instapay-1",
            userId = "user-1",
            deviceId = null,
            sourceAppId = null,
            sourceName = "إنستاباي",
            amount = 2500.0,
            direction = TransactionDirection.IN,
            currency = "EGP",
            counterpartyName = "محمد حسن",
            counterpartyPhone = "01011223344",
            referenceNo = "IPN445566",
            balanceAfter = null,
            status = TransactionStatus.RECEIVED,
            occurredAtMillis = now,
            createdAtMillis = now,
            rawText = "تم استلام مبلغ 2500 جنيه من محمد حسن عبر إنستاباي",
            dedupHash = DataSanitizer.computeDedupHash("إنستاباي", 2500.0, "in", "01011223344", now),
            isSynced = false,
        )

        // Second notification from Bank 25 seconds later (crosses minute or different sourceName)
        val bankTx = Transaction(
            id = "tx-nbe-1",
            userId = "user-1",
            deviceId = null,
            sourceAppId = null,
            sourceName = "الأهلي موبايل",
            amount = 2500.0,
            direction = TransactionDirection.IN,
            currency = "EGP",
            counterpartyName = "تحويل لحظي",
            counterpartyPhone = null,
            referenceNo = null,
            balanceAfter = 12500.0,
            status = TransactionStatus.RECEIVED,
            occurredAtMillis = now + 25_000L,
            createdAtMillis = now + 25_000L,
            rawText = "تم إضافة 2500.00 ج.م إلى حسابك ****1234 تحويل لحظي. رصيدك الحالي 12500.00 ج.م",
            dedupHash = DataSanitizer.computeDedupHash("الأهلي موبايل", 2500.0, "in", "تحويل لحظي", now + 25_000L),
            isSynced = false,
        )

        val savedFirst = repo.saveIncomingNotificationTransaction(instaTx, "key-instapay-1")
        val savedSecond = repo.saveIncomingNotificationTransaction(bankTx, "key-nbe-1")

        assertTrue(savedFirst)
        assertFalse(savedSecond)

        val summary = repo.observeTodaySummary().first()
        assertEquals(1, summary.totalCount)
        assertEquals(2500.0, summary.totalIn, 0.001)

        val stored = dao.findById("tx-instapay-1")
        assertNotNull(stored)
        assertEquals("محمد حسن", stored!!.counterpartyName)
        assertEquals(12500.0, stored.balanceAfter!!, 0.001)
        assertTrue(stored.rawText.contains("تأكيد إضافي من الأهلي موبايل"))

        // A genuinely distinct InstaPay transfer from a different person 30s later is NOT merged
        val secondCustomerTx = instaTx.copy(
            id = "tx-instapay-2",
            counterpartyName = "سارة إبراهيم",
            counterpartyPhone = "01099887766",
            referenceNo = "IPN778899",
            occurredAtMillis = now + 30_000L,
            dedupHash = DataSanitizer.computeDedupHash("إنستاباي", 2500.0, "in", "01099887766", now + 30_000L),
        )
        val savedThird = repo.saveIncomingNotificationTransaction(secondCustomerTx, "key-instapay-2")
        assertTrue(savedThird)

        val summaryAfterSecond = repo.observeTodaySummary().first()
        assertEquals(2, summaryAfterSecond.totalCount)
        assertEquals(5000.0, summaryAfterSecond.totalIn, 0.001)
    }

    @Test
    fun `parser registry builds transaction from ai extraction accurately`() {
        val registry = com.example.domain.parser.ParserRegistry()
        val sourceApp = SourceApp(
            id = "",
            packageName = "com.nbe.alahlionline",
            displayName = "NBE AlAhly Mobile",
            displayNameAr = "الأهلي موبايل",
            type = SourceType.BANK,
            parserStrategy = "nbe_phonecash",
            isActive = true,
        )
        val extraction = AiNotificationAnalyzer.parseAiResponseJson(
            """
            {
              "isFinancialTransaction": true,
              "amount": 3200.0,
              "direction": "in",
              "counterpartyName": "كريم طارق",
              "balanceAfter": 19200.0,
              "confidence": "high",
              "reasonAr": "إيداع 3200 جنيه"
            }
            """.trimIndent()
        )
        val tx = registry.buildTransactionFromAiExtraction(
            sourceApp = sourceApp,
            title = "الأهلي موبايل",
            body = "تم إضافة 3200 جنيه إلى حسابك رصيدك الحالي 19200 جنيه",
            occurredAtMillis = 1_734_500_000_000L,
            userId = "u1",
            deviceId = null,
            extraction = extraction,
        )
        assertNotNull(tx)
        assertEquals(3200.0, tx!!.amount, 0.001)
        assertEquals(TransactionDirection.IN, tx.direction)
        assertEquals(19200.0, tx.balanceAfter!!, 0.001)
        assertEquals(TransactionStatus.RECEIVED, tx.status)
        assertFalse(CrossSourceDeduplicator.CROSS_SOURCE_WINDOW_MS <= 0L)
    }
}
