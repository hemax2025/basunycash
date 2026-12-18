package com.example.domain.parser

import com.example.core.security.ArabicDigitsNormalizer
import com.example.domain.model.TransactionDirection

object FinancialNoiseFilter {

    private val otpAndAuthKeywords = listOf(
        "otp",
        "one time password",
        "one-time password",
        "verification code",
        "security code",
        "passcode",
        "activation code",
        "do not share",
        "كود التحقق",
        "رمز التحقق",
        "كود التاكيد",
        "كلمه المرور",
        "كلمه السر",
        "الرقم السري",
        "كود التفعيل",
        "رمز الامان",
        "رقم سري متغير",
        "لا تشارك الكود",
        "لا تشارك هذا الرمز",
    )

    private val promoKeywords = listOf(
        "special offer",
        "limited time",
        "cashback",
        "win ",
        "congratulations",
        "promo code",
        "discount up to",
        "subscribe now",
        "عرض خاص",
        "عروض",
        "كاش باك",
        "اشترك الان",
        "فرصه للفوز",
        "اربح",
        "مبروك كسبت",
        "تخفيضات",
        "خصم يصل",
        "احصل على خصم",
        "نقاط مكافات",
        "تحديث التطبيق",
    )

    private val promoPercentageRegex = Regex("""(?i)(خصم|discount|off)\s+\d{1,2}\s*%""")

    private val transactionSignalKeywords = listOf(
        "تم استلام",
        "استلمت",
        "استلام",
        "تم استقبال",
        "استقبلت",
        "وصلك",
        "وصلتك",
        "تم اضافه",
        "تم ايداع",
        "تم تحويل",
        "تم التحويل",
        "قمت بتحويل",
        "حولت",
        "تم ارسال",
        "ارسلت",
        "قمت بارسال",
        "حواله",
        "تم سحب",
        "سحبت",
        "تم خصم",
        "خصم مبلغ",
        "دفعت",
        "تم دفع",
        "تم سداد",
        "سددت",
        "بمبلغ",
        "مبلغ",
        "بقيمه",
        "received",
        "credited",
        "debited",
        "withdrawn",
        "transferred",
        "transfer",
        "sent",
        "paid",
        "payment",
        "deducted",
    )

    fun shouldIgnore(title: String, body: String): Boolean {
        val combined = ArabicDigitsNormalizer.normalizeArabicText("$title $body")
            .replace('\u0629', '\u0647')
            .lowercase()
        if (combined.isBlank()) return true

        // Always block OTP, PIN, verification codes, and password alerts
        if (otpAndAuthKeywords.any { combined.contains(it) }) {
            return true
        }

        // Reject percentage promo ads (e.g. "خصم 20%") unless clearly a financial transaction
        val hasStrongTxSignal = transactionSignalKeywords.any { combined.contains(it) }
        if (promoPercentageRegex.containsMatchIn(combined) && !hasStrongTxSignal) {
            return true
        }

        if (promoKeywords.any { combined.contains(it) } && !hasStrongTxSignal) {
            return true
        }

        return false
    }

    fun hasFinancialContext(normalizedLowerText: String): Boolean {
        val text = normalizedLowerText.replace('\u0629', '\u0647')
        if (transactionSignalKeywords.any { text.contains(it) }) return true
        val currencyHints = listOf(
            "egp", "l.e", "ج.م", "جنيه", "جم ", "رصيد", "balance", "محفظه", "حسابك"
        )
        return currencyHints.any { text.contains(it) }
    }

    /**
     * Used for SMS apps and dynamically detected banking/wallet notifications:
     * requires BOTH a financial transaction verb/signal AND a banking/wallet/currency indicator,
     * and must not be an OTP or promo.
     */
    fun isLikelyFinancialSmsOrBankNotification(title: String, body: String): Boolean {
        if (shouldIgnore(title, body)) return false
        val combined = ArabicDigitsNormalizer.normalizeArabicText("$title $body")
            .replace('\u0629', '\u0647')
            .lowercase()

        val hasTxSignal = transactionSignalKeywords.any { combined.contains(it) }
        if (!hasTxSignal) return false

        val hasBankOrCurrencyMarker = listOf(
            "egp", "l.e", "ج.م", "جنيه", "جم", "رصيد", "balance", "حساب", "محفظ",
            "instapay", "انستاباي", "vodafone", "فودافون", "phonecash", "فون كاش",
            "nbe", "الاهلي", "cib", "التجاري الدولي", "بنك مصر", "qnb", "اتصالات",
            "etisalat", "orange", "اورانج", "اورنج", "we pay", "وي باي", "فوري", "fawry",
            "alexbank", "الاسكندريه", "adib", "مصرف", "بنك", "bank", "wallet", "بطاق", "كارت", "card",
        ).any { combined.contains(it) }

        return hasBankOrCurrencyMarker
    }

    fun detectDirection(normalizedLowerText: String): DirectionMatch {
        val text = normalizedLowerText.replace('\u0629', '\u0647')
        val inKeywords = listOf(
            "تم استلام",
            "استلمت",
            "استلام",
            "تم استقبال",
            "استقبلت",
            "استقبال",
            "وصلك",
            "وصلتك",
            "تم اضافه",
            "تمت اضافه",
            "اضافه مبلغ",
            "تم ايداع",
            "ايداع نقدي",
            "اشعار ايداع",
            "ايداع",
            "اضيف الي",
            "اضيف لحسابك",
            "مضاف",
            "تحويل وارد",
            "حواله وارده",
            "وارد",
            "لحسابك",
            "بحسابك",
            "لمحفظتك",
            "بمحفظتك",
            "received",
            "credited",
            "credit",
            "you received",
            "incoming",
            "deposit",
            "deposited",
            "added to your",
            "added to account",
        )
        val outKeywords = listOf(
            "تم تحويل",
            "تم التحويل",
            "قمت بتحويل",
            "حولت",
            "تحويل صادر",
            "حواله صادره",
            "تحويل الي",
            "تم ارسال",
            "ارسلت",
            "قمت بارسال",
            "ارسال",
            "تم سحب",
            "سحبت",
            "مسحوب",
            "تم خصم",
            "خصم مبلغ",
            "مخصوم",
            "تم دفع",
            "دفعت",
            "تم سداد",
            "سددت",
            "مشتريات",
            "شراء",
            "صادر",
            "sent",
            "debited",
            "debit",
            "withdrawn",
            "withdraw",
            "transferred",
            "transfer to",
            "paid",
            "purchase",
            "deducted",
            "outgoing",
        )

        val matchedIn = inKeywords.any { text.contains(it) }
        val matchedOut = outKeywords.any { text.contains(it) }

        return when {
            matchedIn && !matchedOut -> DirectionMatch(TransactionDirection.IN, isAmbiguous = false)
            matchedOut && !matchedIn -> DirectionMatch(TransactionDirection.OUT, isAmbiguous = false)
            matchedIn && matchedOut -> {
                // Disambiguate phrases like "تم تحويل مبلغ ... إلى حسابك / تم استلام تحويل"
                val hasReceiveIntoAccount = text.contains("تم استلام") ||
                    text.contains("استلمت") ||
                    text.contains("تم استقبال") ||
                    text.contains("استقبلت") ||
                    text.contains("وصلك") ||
                    text.contains("وصلتك") ||
                    text.contains("تحويل وارد") ||
                    text.contains("حواله وارده") ||
                    text.contains("تم اضافه") ||
                    text.contains("تمت اضافه") ||
                    text.contains("تم ايداع") ||
                    text.contains("الي حسابك") ||
                    text.contains("لحسابك") ||
                    text.contains("بحسابك") ||
                    text.contains("الي محفظتك") ||
                    text.contains("لمحفظتك") ||
                    text.contains("بمحفظتك") ||
                    text.contains("في حسابك") ||
                    text.contains("في محفظتك") ||
                    text.contains("credited to") ||
                    text.contains("received from") ||
                    text.contains("deposited to")
                val hasSendOut = text.contains("قمت بتحويل") ||
                    text.contains("تم ارسال") ||
                    text.contains("تحويل صادر") ||
                    text.contains("transferred to") ||
                    text.contains("sent to")
                if (hasReceiveIntoAccount && !hasSendOut) {
                    DirectionMatch(TransactionDirection.IN, isAmbiguous = false)
                } else if (hasSendOut && !hasReceiveIntoAccount) {
                    DirectionMatch(TransactionDirection.OUT, isAmbiguous = false)
                } else {
                    DirectionMatch(TransactionDirection.OUT, isAmbiguous = true)
                }
            }
            else -> DirectionMatch(null, isAmbiguous = true)
        }
    }
}

data class DirectionMatch(
    val direction: TransactionDirection?,
    val isAmbiguous: Boolean,
)
