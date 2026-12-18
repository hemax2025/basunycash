package com.example.domain.parser

import com.example.domain.model.TransactionDirection
import com.example.domain.model.TransactionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InstaPayParserTest {

    private val parser = InstaPayParser()
    private val pkg = "com.egyptianbanks.instapay"
    private val source = "إنستاباي"
    private val now = 1_765_000_000_000L

    @Test
    fun `01 instapay receive arabic with sender name and ref`() {
        val result = parser.parse(
            pkg, source,
            "InstaPay",
            "تم استلام تحويل بمبلغ 2,750.00 جنيه من سارة محمد عبر إنستاباي. الرقم المرجعي IPN882190",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(2750.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx.direction)
        assertEquals("سارة محمد", tx.counterpartyName)
        assertEquals("IPN882190", tx.referenceNo)
        assertEquals(TransactionStatus.RECEIVED, tx.status)
    }

    @Test
    fun `02 instapay receive english with IPA address`() {
        val result = parser.parse(
            pkg, source,
            "InstaPay Egypt",
            "You received 950.00 EGP from omar.ali@instapay. Reference No: IPN441209",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(950.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx.direction)
        assertEquals("omar.ali@instapay", tx.counterpartyPhone)
        assertEquals("IPN441209", tx.referenceNo)
    }

    @Test
    fun `03 instapay send arabic to phone number`() {
        val result = parser.parse(
            pkg, source,
            "إنستاباي",
            "تم تحويل مبلغ 1,100.00 ج.م إلى طارق حسن 01555667788 بنجاح. رقم العملية 551092",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(1100.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.OUT, tx.direction)
        assertEquals("01555667788", tx.counterpartyPhone)
        assertEquals("551092", tx.referenceNo)
    }

    @Test
    fun `04 instapay send english to IPA`() {
        val result = parser.parse(
            pkg, source,
            "InstaPay",
            "Transferred 4,300.50 EGP to store.cairo@instapay. TXN ID: IPN77012",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(4300.50, tx.amount, 0.01)
        assertEquals(TransactionDirection.OUT, tx.direction)
        assertEquals("store.cairo@instapay", tx.counterpartyPhone)
        assertEquals("IPN77012", tx.referenceNo)
    }

    @Test
    fun `05 instapay receive arabic numerals`() {
        val result = parser.parse(
            pkg, source,
            "إنستاباي",
            "وصلك مبلغ ٣٬٥٠٠٫٢٥ جنيه من محمود سامي على حسابك. مرجع IPN1092",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(3500.25, tx.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx.direction)
        assertEquals("محمود سامي", tx.counterpartyName)
        assertEquals("IPN1092", tx.referenceNo)
    }

    @Test
    fun `06 instapay incoming credited to account`() {
        val result = parser.parse(
            pkg, source,
            "InstaPay",
            "Incoming transfer of EGP 6,000.00 credited to your account from Nadia Adel. Ref: IPN33901",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(6000.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx.direction)
        assertEquals("Nadia Adel", tx.counterpartyName)
        assertEquals("IPN33901", tx.referenceNo)
    }

    @Test
    fun `07 instapay bill payment out`() {
        val result = parser.parse(
            pkg, source,
            "إنستاباي",
            "تم دفع فاتورة بمبلغ 430.00 جنيه إلى شركة المياه. رقم المرجع BILL8821",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(430.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.OUT, tx.direction)
        assertEquals("BILL8821", tx.referenceNo)
    }

    @Test
    fun `08 instapay transfer to wallet`() {
        val result = parser.parse(
            pkg, source,
            "InstaPay",
            "Sent 700.00 EGP to 01066778899. Current Balance: 11,300.00 EGP",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(700.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.OUT, tx.direction)
        assertEquals("01066778899", tx.counterpartyPhone)
        assertEquals(11300.0, tx.balanceAfter!!, 0.01)
    }

    @Test
    fun `09 ignore instapay otp`() {
        val result = parser.parse(
            pkg, source,
            "InstaPay",
            "رمز التحقق الخاص بك لتسجيل الدخول إلى إنستاباي هو 839201. لا تشارك هذا الرمز",
            now,
        )
        assertTrue(result is ParseResult.Ignored)
    }

    @Test
    fun `10 ignore instapay app update notice`() {
        val result = parser.parse(
            pkg, source,
            "InstaPay",
            "تحديث التطبيق متاح الآن بمزايا جديدة وسرعة أكبر",
            now,
        )
        assertTrue(result is ParseResult.Ignored)
    }

    @Test
    fun `11 instapay transfer without currency word and trailing success word`() {
        val result = parser.parse(
            pkg, source,
            "إنستاباي",
            "قمت بتحويل 500 إلى أحمد علي بنجاح",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(500.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.OUT, tx.direction)
        assertEquals("احمد علي", tx.counterpartyName)
        assertEquals(TransactionStatus.RECEIVED, tx.status)
    }

    @Test
    fun `12 instapay never extracts binajah as counterparty name`() {
        val result = parser.parse(
            pkg, source,
            "إنستاباي",
            "تم التحويل بنجاح بمبلغ 750 ج.م. رقم المرجع 991822",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(750.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.OUT, tx.direction)
        assertTrue(tx.counterpartyName != "بنجاح")
        assertEquals(null, tx.counterpartyName)
    }

    @Test
    fun `13 instapay receive without currency and verb phrasing`() {
        val result = parser.parse(
            pkg, source,
            "InstaPay",
            "تم استقبال 2,000 من محمد سعيد عبر إنستاباي بنجاح",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(2000.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx.direction)
        assertEquals("محمد سعيد", tx.counterpartyName)
    }

    @Test
    fun `14 instapay send to phone without explicit currency ignores phone digits`() {
        val result = parser.parse(
            pkg, source,
            "إنستاباي",
            "تم إرسال 1,250.50 لـ 01012345678 بنجاح بتاريخ 10/12/2026 الساعة 10:07 ص",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(1250.50, tx.amount, 0.01)
        assertEquals(TransactionDirection.OUT, tx.direction)
        assertEquals("01012345678", tx.counterpartyPhone)
    }

    @Test
    fun `15 instapay contextual numeric fallback separated from verb`() {
        val result = parser.parse(
            pkg, source,
            "إنستاباي",
            "تم التحويل بنجاح • حساب ****4419 • 3,400.00 • بتاريخ 10/12/2026 10:07 ص • رقم 881920",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(3400.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.OUT, tx.direction)
        assertEquals("****4419", tx.counterpartyPhone)
    }

    @Test
    fun `16 instapay standalone jeem and LE currency variants`() {
        val r1 = parser.parse(pkg, source, "إنستاباي", "تم استلام 650 ج من كريم", now)
        val r2 = parser.parse(pkg, source, "InstaPay", "Transfer of 820.75 L.E. to Mona", now)
        assertEquals(650.0, (r1 as ParseResult.Success).transaction.amount, 0.01)
        assertEquals(820.75, (r2 as ParseResult.Success).transaction.amount, 0.01)
    }
}
