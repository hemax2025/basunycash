package com.example.domain.parser

import com.example.domain.model.TransactionDirection
import com.example.domain.model.TransactionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VodafoneCashParserTest {

    private val parser = VodafoneCashParser()
    private val pkg = "com.vodafone.vodafonecash"
    private val source = "فودافون كاش"
    private val now = 1_765_000_000_000L

    @Test
    fun `01 receive arabic standard notification with phone and balance`() {
        val result = parser.parse(
            pkg, source,
            "فودافون كاش",
            "تم استلام مبلغ 500.00 جنيه من 01012345678. رصيدك الحالي 2,450.50 جنيه. رقم العملية 8841209",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(500.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx.direction)
        assertEquals("01012345678", tx.counterpartyPhone)
        assertEquals(2450.50, tx.balanceAfter!!, 0.01)
        assertEquals("8841209", tx.referenceNo)
        assertEquals(TransactionStatus.RECEIVED, tx.status)
    }

    @Test
    fun `02 receive arabic numerals and decimal separator`() {
        val result = parser.parse(
            pkg, source,
            "فودافون كاش",
            "وصلك ١٬٢٥٠٫٧٥ جنيه من محمد أحمد رقم ٠١٠٠٩٨٧٦٥٤٣. رصيد المحفظة ٣٠٠٠ جنيه",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(1250.75, tx.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx.direction)
        assertEquals("01009876543", tx.counterpartyPhone)
        assertEquals(3000.0, tx.balanceAfter!!, 0.01)
        assertTrue(tx.counterpartyName?.contains("محمد") == true)
    }

    @Test
    fun `03 send money out arabic`() {
        val result = parser.parse(
            pkg, source,
            "Vodafone Cash",
            "تم تحويل مبلغ 350 جنيه إلى 01055544332 رقم المرجع VF99310. رصيدك الحالي 1,100.00 ج.م",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(350.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.OUT, tx.direction)
        assertEquals("01055544332", tx.counterpartyPhone)
        assertEquals("VF99310", tx.referenceNo)
        assertEquals(1100.0, tx.balanceAfter!!, 0.01)
    }

    @Test
    fun `04 receive english notification`() {
        val result = parser.parse(
            pkg, source,
            "Vodafone Cash",
            "You received 1,500.00 EGP from 01022334455. Current Balance: 4,200.00 EGP. Ref: 771234",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(1500.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx.direction)
        assertEquals("01022334455", tx.counterpartyPhone)
        assertEquals(4200.0, tx.balanceAfter!!, 0.01)
        assertEquals("771234", tx.referenceNo)
    }

    @Test
    fun `05 atm cash withdrawal out`() {
        val result = parser.parse(
            pkg, source,
            "فودافون كاش",
            "تم سحب 800 ج.م من ماكينة ATM بنجاح. الرصيد المتاح 620.25 ج.م. رقم العملية 450192",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(800.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.OUT, tx.direction)
        assertEquals(620.25, tx.balanceAfter!!, 0.01)
        assertEquals("450192", tx.referenceNo)
    }

    @Test
    fun `06 merchant payment out english`() {
        val result = parser.parse(
            pkg, source,
            "Ana Vodafone",
            "Paid 245.50 EGP to Amazon Egypt. Available Balance: 900.00 EGP. TXN ID: AMZ981",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(245.50, tx.amount, 0.01)
        assertEquals(TransactionDirection.OUT, tx.direction)
        assertEquals("Amazon Egypt", tx.counterpartyName)
        assertEquals("AMZ981", tx.referenceNo)
    }

    @Test
    fun `07 receive with istalamt colloquial arabic`() {
        val result = parser.parse(
            pkg, source,
            "فودافون كاش",
            "استلمت 750 جنيه من كريم محمود 01099887766. رصيدك الآن 1750 جنيه",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(750.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.IN, tx.direction)
        assertEquals("01099887766", tx.counterpartyPhone)
        assertEquals(1750.0, tx.balanceAfter!!, 0.01)
        assertNotNull(tx.counterpartyName)
    }

    @Test
    fun `08 bill payment deducted out`() {
        val result = parser.parse(
            pkg, source,
            "فودافون كاش",
            "تم خصم 185.00 جم قيمة فاتورة الكهرباء. رقم المرجع 665120. الرصيد الحالي 515.00 جم",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(185.0, tx.amount, 0.01)
        assertEquals(TransactionDirection.OUT, tx.direction)
        assertEquals(515.0, tx.balanceAfter!!, 0.01)
    }

    @Test
    fun `09 ignore otp verification code`() {
        val result = parser.parse(
            pkg, source,
            "فودافون كاش",
            "كود التحقق الخاص بك هو 482910 لتأكيد معاملة بمبلغ 500 جنيه. لا تشارك الكود مع أحد",
            now,
        )
        assertTrue(result is ParseResult.Ignored)
    }

    @Test
    fun `10 ignore cashback promotional message`() {
        val result = parser.parse(
            pkg, source,
            "Ana Vodafone",
            "عرض خاص! احصل على كاش باك 20% عند الشراء بمحفظة فودافون كاش لفترة محدودة",
            now,
        )
        assertTrue(result is ParseResult.Ignored)
    }

    @Test
    fun `11 low confidence ambiguous text goes to review`() {
        val result = parser.parse(
            pkg, source,
            "فودافون كاش",
            "تم تنفيذ عملية بمبلغ 300 جنيه على حسابك",
            now,
        )
        assertTrue(result is ParseResult.Success)
        val tx = (result as ParseResult.Success).transaction
        assertEquals(TransactionStatus.REVIEW, tx.status)
        assertEquals(300.0, tx.amount, 0.01)
    }
}
