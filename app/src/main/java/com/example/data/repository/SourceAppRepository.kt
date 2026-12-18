package com.example.data.repository

import com.example.core.security.ArabicDigitsNormalizer
import com.example.data.local.AppDatabase
import com.example.data.local.SourceAppDao
import com.example.data.local.SourceAppEntity
import com.example.data.remote.SupabaseClientProvider
import com.example.domain.model.SourceApp
import com.example.domain.model.SourceType
import com.example.domain.parser.FinancialNoiseFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SourceAppRepository(
    private val sourceAppDao: SourceAppDao,
    private val clientProvider: SupabaseClientProvider,
) {
    val activeSourceAppsFlow: Flow<List<SourceApp>> = sourceAppDao.observeActiveSources()
        .map { list -> list.map { it.toDomain() } }

    suspend fun ensureSeeded() {
        val existingLower = sourceAppDao.getAllPackageNamesLower().toSet()
        val missing = AppDatabase.defaultSourceApps().filter {
            it.packageName.lowercase() !in existingLower
        }
        if (missing.isNotEmpty()) {
            sourceAppDao.upsertAll(missing)
        }
    }

    suspend fun findActiveByPackage(packageName: String): SourceApp? {
        ensureSeeded()
        return sourceAppDao.findActiveByPackage(packageName)?.toDomain()
    }

    /**
     * Resolves a notification to a SourceApp:
     * 1) Active configured app in Room/Supabase (case-insensitive package match).
     * 2) Official Android/Samsung SMS apps when the message is clearly an Egyptian bank/wallet alert.
     * 3) Dynamic banking/wallet app fallback if the package name or message clearly indicates an Egyptian bank/wallet.
     */
    suspend fun resolveSourceForNotification(
        packageName: String,
        title: String,
        body: String,
    ): SourceApp? {
        ensureSeeded()
        val directMatch = sourceAppDao.findActiveByPackage(packageName)?.toDomain()
        if (directMatch != null) {
            return directMatch
        }

        val pkgLower = packageName.lowercase()
        if (IGNORED_SOCIAL_AND_SYSTEM_PACKAGES.any { pkgLower == it || pkgLower.startsWith("$it.") }) {
            return null
        }

        val isSmsApp = SMS_PACKAGES.contains(pkgLower)
        val hasFinancialSmsContent = FinancialNoiseFilter.isLikelyFinancialSmsOrBankNotification(title, body)
        val hasFinancePackageHint = FINANCE_PACKAGE_HINTS.any { pkgLower.contains(it) }

        if (isSmsApp && !hasFinancialSmsContent) {
            return null
        }
        if (!isSmsApp && !hasFinancePackageHint && !hasFinancialSmsContent) {
            return null
        }

        return inferSourceFromTextOrPackage(packageName = packageName, title = title, body = body)
    }

    /**
     * Returns a valid Supabase UUID for source_app_id only if it was synced from Supabase
     * (never returns local placeholder IDs starting with 11111111- or empty strings).
     */
    suspend fun resolveRemoteSourceAppId(
        sourceAppId: String?,
        sourceName: String,
    ): String? {
        if (!sourceAppId.isNullOrBlank() && !sourceAppId.startsWith(LOCAL_SEED_UUID_PREFIX)) {
            return sourceAppId
        }
        val active = sourceAppDao.getAllActive()
        val matchingRemote = active.firstOrNull { entity ->
            !entity.id.startsWith(LOCAL_SEED_UUID_PREFIX) &&
                (entity.displayNameAr.equals(sourceName, ignoreCase = true) ||
                    entity.displayName.equals(sourceName, ignoreCase = true))
        }
        return matchingRemote?.id
    }

    suspend fun refreshFromSupabase(): Boolean {
        if (!clientProvider.isConfigured) return false
        return try {
            val response = clientProvider.api.getActiveSourceApps()
            val remote = response.body()
            if (response.isSuccessful && !remote.isNullOrEmpty()) {
                val entities = remote.map { dto ->
                    SourceAppEntity(
                        id = dto.id,
                        packageName = dto.packageName,
                        displayName = dto.displayName,
                        displayNameAr = dto.displayNameAr,
                        type = dto.type,
                        parserStrategy = dto.parserStrategy,
                        isActive = dto.isActive,
                    )
                }
                sourceAppDao.upsertAll(entities)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun inferSourceFromTextOrPackage(
        packageName: String,
        title: String,
        body: String,
    ): SourceApp {
        val text = ArabicDigitsNormalizer.normalizeArabicText("$packageName $title $body")
            .replace('\u0629', '\u0647')
            .lowercase()

        return when {
            text.contains("instapay") || text.contains("انستاباي") -> SourceApp(
                id = "",
                packageName = packageName,
                displayName = "InstaPay",
                displayNameAr = "إنستاباي",
                type = SourceType.INSTAPAY,
                parserStrategy = "instapay",
            )
            text.contains("vodafone") || text.contains("فودافون") || text.contains("vf-cash") || text.contains("vfcash") -> SourceApp(
                id = "",
                packageName = packageName,
                displayName = "Vodafone Cash",
                displayNameAr = "فودافون كاش",
                type = SourceType.WALLET,
                parserStrategy = "vodafone_cash",
            )
            text.contains("phonecash") || text.contains("فون كاش") -> SourceApp(
                id = "",
                packageName = packageName,
                displayName = "NBE PhoneCash",
                displayNameAr = "فون كاش الأهلي",
                type = SourceType.WALLET,
                parserStrategy = "nbe_phonecash",
            )
            text.contains("nbe") || text.contains("alahly") || text.contains("الاهلي") -> SourceApp(
                id = "",
                packageName = packageName,
                displayName = "NBE AlAhly",
                displayNameAr = "البنك الأهلي المصري",
                type = SourceType.BANK,
                parserStrategy = "nbe_phonecash",
            )
            text.contains("cib") || text.contains("التجاري الدولي") -> SourceApp(
                id = "",
                packageName = packageName,
                displayName = "CIB Egypt",
                displayNameAr = "البنك التجاري الدولي CIB",
                type = SourceType.BANK,
                parserStrategy = "generic",
            )
            text.contains("banquemisr") || text.contains("bmonline") || text.contains("بنك مصر") -> SourceApp(
                id = "",
                packageName = packageName,
                displayName = "Banque Misr",
                displayNameAr = "بنك مصر",
                type = SourceType.BANK,
                parserStrategy = "generic",
            )
            text.contains("etisalat") || text.contains("اتصالات") || text.contains("e& money") -> SourceApp(
                id = "",
                packageName = packageName,
                displayName = "Etisalat Cash",
                displayNameAr = "اتصالات كاش",
                type = SourceType.WALLET,
                parserStrategy = "generic",
            )
            text.contains("orange") || text.contains("اورانج") || text.contains("اورنج") -> SourceApp(
                id = "",
                packageName = packageName,
                displayName = "Orange Cash",
                displayNameAr = "أورانج كاش",
                type = SourceType.WALLET,
                parserStrategy = "generic",
            )
            text.contains("wepay") || text.contains("we pay") || text.contains("وي باي") -> SourceApp(
                id = "",
                packageName = packageName,
                displayName = "WE Pay",
                displayNameAr = "وي باي",
                type = SourceType.WALLET,
                parserStrategy = "generic",
            )
            text.contains("qnb") -> SourceApp(
                id = "",
                packageName = packageName,
                displayName = "QNB Egypt",
                displayNameAr = "بنك QNB",
                type = SourceType.BANK,
                parserStrategy = "generic",
            )
            text.contains("fawry") || text.contains("فوري") -> SourceApp(
                id = "",
                packageName = packageName,
                displayName = "Fawry",
                displayNameAr = "فوري",
                type = SourceType.WALLET,
                parserStrategy = "generic",
            )
            else -> {
                val cleanTitle = title.trim().take(36).ifBlank { "بنك / محفظة" }
                SourceApp(
                    id = "",
                    packageName = packageName,
                    displayName = cleanTitle,
                    displayNameAr = cleanTitle,
                    type = SourceType.BANK,
                    parserStrategy = "generic",
                )
            }
        }
    }

    companion object {
        private const val LOCAL_SEED_UUID_PREFIX = "11111111-1111-1111-1111-"

        private val SMS_PACKAGES = setOf(
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
            "com.android.mms",
            "com.coloros.mms",
            "com.oplus.mms",
            "com.miui.mms",
            "com.huawei.message",
            "com.sonyericsson.conversations",
            "com.truecaller",
        )

        private val FINANCE_PACKAGE_HINTS = listOf(
            "bank", "cash", "wallet", "pay", "insta", "nbe", "cib", "misr", "ahly",
            "qnb", "fawry", "telda", "klivvr", "nexta", "vodafone", "etisalat", "orange",
            "adib", "alex", "hsbc", "mashreq", "faisal", "scb", "egbank", "saib",
        )

        private val IGNORED_SOCIAL_AND_SYSTEM_PACKAGES = setOf(
            "com.whatsapp",
            "com.whatsapp.w4b",
            "org.telegram.messenger",
            "com.facebook.orca",
            "com.facebook.katana",
            "com.instagram.android",
            "com.zhiliaoapp.musically",
            "com.snapchat.android",
            "com.twitter.android",
            "com.android.systemui",
            "com.android.settings",
            "com.android.vending",
            "com.google.android.youtube",
            "com.android.chrome",
            "com.sec.android.app.launcher",
        )
    }
}
