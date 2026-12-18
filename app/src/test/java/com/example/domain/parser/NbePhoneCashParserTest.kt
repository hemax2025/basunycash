package com.example.domain.parser

import com.example.domain.model.TransactionDirection
import com.example.domain.model.TransactionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NbePhoneCashParserTest {

    private val parser = NbePhoneCashParser()
    private val pkg = "com.nbe.phonecash"
    private val source = "الأهلي / فون كاش"
    private val now = 1_765_000_000_000L

    @Test
    fun `01 nbe debit card purchase arabic with masked card`() {
        val result = parser.parse(
            pkg, source,
            "البنك الأهلي المصري",
            "تم خصم مبلغ 1,450.00 جنيه من بطاقة رقم 5264123456789012 لدى كارفور سيتي سنتر. الرصيد المتاح 18,550.00 جنيه",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(1450.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.OUT, tx.direction)
        assertEquals("****9012", tx.counterpartyPhone)
        assertEquals(18550.0, tx.balanceAfter!!, 0.01)
        assertTrue(tx.rawText.contains("****9012"))
        assertTrue(!tx.rawText.contains("526412345678"))
    }

    @Test
    fun `02 nbe salary credit arabic`() {
        val result = parser.parse(
            pkg, source,
            "NBE Mobile",
            "تم إضافة مبلغ 12,500.00 جنيه إلى حسابك. الرصيد الحالي 24,100.00 جنيه. مرجع NBE77412",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(12500.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx.direction)
        assertEquals(24100.0, tx.balanceAfter!!, 0.01)
        assertEquals("NBE77412", tx.referenceNo)
        assertEquals(TransactionStatus.RECEIVED, tx.status)
    }

    @Test
    fun `03 phonecash wallet receive from phone`() {
        val result = parser.parse(
            pkg, source,
            "PhoneCash",
            "تم استلام 600 ج.م من 01122334455 عبر فون كاش. رصيدك الحالي 2,100 ج.م",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(600.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx.direction)
        assertEquals("01122334455", tx.counterpartyPhone)
        assertEquals(2100.0, tx.balanceAfter!!, 0.01)
    }

    @Test
    fun `04 nbe english debit transaction`() {
        val result = parser.parse(
            pkg, source,
            "NBE Alert",
            "Your card ending in 4419 was debited 890.25 EGP at Talabat Egypt. Available balance: 5,109.75 EGP. Ref: 991204",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(890.25, tx.amount, 0.01)
        assertEquals(TransactionDirection.OUT, tx.direction)
        assertEquals("****4419", tx.counterpartyPhone)
        assertEquals("Talabat Egypt", tx.counterpartyName)
        assertEquals(5109.75, tx.balanceAfter!!, 0.01)
        assertEquals("991204", tx.referenceNo)
    }

    @Test
    fun `05 nbe english account credited`() {
        val result = parser.parse(
            pkg, source,
            "NBE AlAhly",
            "Account XXXX8821 credited with EGP 3,200.00 from Ahmed Hassan. New Balance: EGP 15,200.00",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(3200.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx.direction)
        assertEquals("****8821", tx.counterpartyPhone)
        assertEquals("Ahmed Hassan", tx.counterpartyName)
        assertEquals(15200.0, tx.balanceAfter!!, 0.01)
    }

    @Test
    fun `06 nbe atm withdrawal arabic numerals`() {
        val result = parser.parse(
            pkg, source,
            "الأهلي موبايل",
            "تم سحب مبلغ ٢٬٠٠٠ جنيه من ماكينة صراف آلي. الرصيد المتاح ٨٬٥٠٠ جنيه",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(2000.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.OUT, tx.direction)
        assertEquals(8500.0, tx.balanceAfter!!, 0.01)
    }

    @Test
    fun `07 phonecash outbound transfer`() {
        val result = parser.parse(
            pkg, source,
            "فون كاش",
            "تم تحويل 420.50 جنيه إلى حسام الدين 01234567890. رقم العملية PC44012",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(420.50, tx.amount, 0.01)
        assertEquals(TransactionDirection.OUT, tx.direction)
        assertEquals("01234567890", tx.counterpartyPhone)
        assertEquals("PC44012", tx.referenceNo)
    }

    @Test
    fun `08 nbe cash deposit in branch`() {
        val result = parser.parse(
            pkg, source,
            "البنك الأهلي",
            "تم إيداع 5,000.00 EGP في حسابك رقم 1234567890123456. الرصيد الحالي 9,400.00 EGP",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(5000.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx.direction)
        assertEquals("****3456", tx.counterpartyPhone)
        assertEquals(9400.0, tx.balanceAfter!!, 0.01)
    }

    @Test
    fun `09 ignore nbe otp sms alert`() {
        val result = parser.parse(
            pkg, source,
            "NBE Security",
            "Your One Time Password (OTP) is 749201 for online purchase of 1200 EGP. Do not share with anyone.",
            now,
        )
        assertTrue(result is ParseResult.Ignored)
    }

    @Test
    fun `10 ignore nbe promo offer`() {
        val result = parser.parse(
            pkg, source,
            "الأهلي نقاط",
            "استمتع بخصم 15% وتقسيط بدون فوائد مع بطاقات البنك الأهلي عرض خاص لفترة محدودة",
            now,
        )
        assertTrue(result is ParseResult.Ignored)
    }
}
