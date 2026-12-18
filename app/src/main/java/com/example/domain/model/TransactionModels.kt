package com.example.domain.model

enum class TransactionDirection(val dbValue: String, val arabicLabel: String) {
    IN("in", "استلام"),
    OUT("out", "صادر");

    companion object {
        fun fromDb(value: String): TransactionDirection {
            return if (value.equals("out", ignoreCase = true)) OUT else IN
        }
    }
}

enum class TransactionStatus(val dbValue: String, val arabicLabel: String) {
    RECEIVED("received", "مستلم"),
    REVIEW("review", "مراجعة"),
    CONFIRMED("confirmed", "مؤكد"),
    IGNORED("ignored", "متجاهل");

    companion object {
        fun fromDb(value: String): TransactionStatus {
            return entries.firstOrNull { it.dbValue.equals(value, ignoreCase = true) } ?: REVIEW
        }
    }
}

enum class SourceType(val dbValue: String, val arabicLabel: String) {
    WALLET("wallet", "محفظة"),
    BANK("bank", "بنك"),
    INSTAPAY("instapay", "إنستاباي");

    companion object {
        fun fromDb(value: String): SourceType {
            return entries.firstOrNull { it.dbValue.equals(value, ignoreCase = true) } ?: BANK
        }
    }
}

data class SourceApp(
    val id: String,
    val packageName: String,
    val displayName: String,
    val displayNameAr: String,
    val type: SourceType,
    val parserStrategy: String,
    val isActive: Boolean = true,
)

data class Transaction(
    val id: String,
    val userId: String,
    val deviceId: String?,
    val sourceAppId: String?,
    val sourceName: String,
    val amount: Double,
    val direction: TransactionDirection,
    val currency: String = "EGP",
    val counterpartyName: String?,
    val counterpartyPhone: String?,
    val referenceNo: String?,
    val balanceAfter: Double?,
    val status: TransactionStatus,
    val occurredAtMillis: Long,
    val createdAtMillis: Long,
    val rawText: String,
    val dedupHash: String,
    val isSynced: Boolean = false,
)

data class DeviceInfo(
    val id: String,
    val userId: String,
    val deviceName: String,
    val deviceIdentifier: String,
    val lastSeenAtMillis: Long,
    val isOnline: Boolean,
)

data class SourceBreakdown(
    val sourceName: String,
    val totalIn: Double,
    val totalOut: Double,
    val netAmount: Double,
    val txCount: Int,
)

data class DailySummary(
    val totalIn: Double,
    val totalOut: Double,
    val netAmount: Double,
    val totalCount: Int,
    val reviewCount: Int,
    val bySource: List<SourceBreakdown>,
)

enum class TeamRole(val dbValue: String, val arabicLabel: String) {
    MANAGER("manager", "مدير"),
    CASHIER("cashier", "كاشير");
}

data class TeamMember(
    val id: String,
    val name: String,
    val email: String,
    val role: TeamRole,
    val isActive: Boolean,
)
