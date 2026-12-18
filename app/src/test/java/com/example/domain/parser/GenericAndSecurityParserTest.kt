package com.example.domain.parser

import com.example.core.security.DataSanitizer
import com.example.domain.model.SourceApp
import com.example.domain.model.SourceType
import com.example.domain.model.TransactionDirection
import com.example.domain.model.TransactionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GenericAndSecurityParserTest {

    private val registry = ParserRegistry()
    private val now = 1_765_000_020_000L

    @Test
    fun `cib credit notification via dynamic generic source app`() {
        val cib = SourceApp(
            id = "cib-id",
            packageName = "com.cibeg.cibmobile",
            displayName = "CIB Mobile",
            displayNameAr = "البنك التجاري الدولي CIB",
            type = SourceType.BANK,
            parserStrategy = "generic",
        )
        val tx = registry.parseToTransaction(
            sourceApp = cib,
            title = "CIB Egypt",
            body = "Your account ending 7741 has been credited with 8,500.00 EGP from Mega Co. Available Balance: 42,000.00 EGP",
            occurredAtMillis = now,
            userId = "user-1",
            deviceId = "dev-1",
        )
        assertNotNull(tx)
        assertEquals(8500.0, tx!!.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx.direction)
        assertEquals("****7741", tx.counterpartyPhone)
        assertEquals(42000.0, tx.balanceAfter!!, 0.01)
        assertEquals(TransactionStatus.RECEIVED, tx.status)
    }

    @Test
    fun `etisalat cash receive notification`() {
        val etisalat = SourceApp(
            id = "etisalat-id",
            packageName = "com.etisalat.etisalatcash",
            displayName = "Etisalat Cash",
            displayNameAr = "اتصالات كاش",
            type = SourceType.WALLET,
            parserStrategy = "generic",
        )
        val tx = registry.parseToTransaction(
            sourceApp = etisalat,
            title = "اتصالات كاش",
            body = "تم استلام 450 جنيه من 01144556677. رصيدك الحالي 1200 جنيه",
            occurredAtMillis = now,
            userId = "user-1",
            deviceId = "dev-1",
        )
        assertNotNull(tx)
        assertEquals(450.0, tx!!.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx.direction)
        assertEquals("01144556677", tx.counterpartyPhone)
    }

    @Test
    fun `dedup hash is identical within same minute and different across minutes`() {
        val minuteBase = 1_765_000_020_000L // divisible by 60_000? Let's compute exact:
        val bucketStart = (minuteBase / 60_000L) * 60_000L
        val hash1 = DataSanitizer.computeDedupHash("فودافون كاش", 500.0, "in", "01012345678", bucketStart + 5_000L)
        val hash2 = DataSanitizer.computeDedupHash("فودافون كاش", 500.0, "in", "01012345678", bucketStart + 45_000L)
        val hashNextMin = DataSanitizer.computeDedupHash("فودافون كاش", 500.0, "in", "01012345678", bucketStart + 65_000L)

        assertEquals(hash1, hash2)
        assertNotEquals(hash1, hashNextMin)
    }

    @Test
    fun `card numbers are masked while 11 digit egyptian phone numbers remain`() {
        val maskedRaw = DataSanitizer.sanitizeRawText("خصم 300 جنيه من كارت 4532-1199-8877-6655 رقم 01012345678")
        assertTrue(maskedRaw.contains("****6655"))
        assertTrue(!maskedRaw.contains("4532"))
        assertTrue(maskedRaw.contains("01012345678"))
    }

    @Test
    fun `otp notification returns null transaction from registry`() {
        val vf = SourceApp(
            id = "vf-id",
            packageName = "com.vodafone.vodafonecash",
            displayName = "Vodafone Cash",
            displayNameAr = "فودافون كاش",
            type = SourceType.WALLET,
            parserStrategy = "vodafone_cash",
        )
        val tx = registry.parseToTransaction(
            sourceApp = vf,
            title = "Vodafone Cash",
            body = "Your verification code is 991234. Never share this OTP.",
            occurredAtMillis = now,
            userId = "user-1",
            deviceId = "dev-1",
        )
        assertNull(tx)
    }

    @Test
    fun `arabic bank deposit and credit-to-account notifications resolve as IN`() {
        val nbe = SourceApp(
            id = "nbe-id",
            packageName = "com.nbe.alahlionline",
            displayName = "NBE AlAhly",
            displayNameAr = "البنك الأهلي المصري",
            type = SourceType.BANK,
            parserStrategy = "nbe_phonecash",
        )
        val tx1 = registry.parseToTransaction(
            sourceApp = nbe,
            title = "البنك الأهلي المصري",
            body = "إشعار إيداع: تم إيداع 3,000 جنيه في حسابك رقم ****1234",
            occurredAtMillis = now,
            userId = "user-1",
            deviceId = "dev-1",
        )
        val tx2 = registry.parseToTransaction(
            sourceApp = nbe,
            title = "InstaPay",
            body = "تحويل بنجاح 1,200 ج.م لحسابك من سلمى محمد",
            occurredAtMillis = now,
            userId = "user-1",
            deviceId = "dev-1",
        )
        assertNotNull(tx1)
        assertEquals(3000.0, tx1!!.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx1.direction)

        assertNotNull(tx2)
        assertEquals(1200.0, tx2!!.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx2.direction)
    }

    @Test
    fun `sms financial filter accepts bank SMS and rejects casual chat messages`() {
        assertTrue(
            FinancialNoiseFilter.isLikelyFinancialSmsOrBankNotification(
                title = "VodafoneCash",
                body = "تم استلام مبلغ 750 جنيه من 01012345678 رصيدك الحالي 1500 جنيه",
            )
        )
        assertTrue(
            !FinancialNoiseFilter.isLikelyFinancialSmsOrBankNotification(
                title = "محمد",
                body = "ازيك يا صاحبي هنتقابل الساعة 5",
            )
        )
    }
}
