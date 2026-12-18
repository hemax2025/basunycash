package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.DeviceInfo
import com.example.domain.model.SourceApp
import com.example.domain.model.SourceType
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionDirection
import com.example.domain.model.TransactionStatus

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["dedupHash"], unique = true),
        Index(value = ["occurredAtMillis"]),
        Index(value = ["sourceName"]),
        Index(value = ["isSynced"]),
        Index(value = ["notificationKey"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val deviceId: String?,
    val sourceAppId: String?,
    val sourceName: String,
    val amount: Double,
    val direction: String,
    val currency: String,
    val counterpartyName: String?,
    val counterpartyPhone: String?,
    val referenceNo: String?,
    val balanceAfter: Double?,
    val status: String,
    val occurredAtMillis: Long,
    val createdAtMillis: Long,
    val rawText: String,
    val dedupHash: String,
    val notificationKey: String? = null,
    val isSynced: Boolean = false,
) {
    fun toDomain(): Transaction = Transaction(
        id = id,
        userId = userId,
        deviceId = deviceId,
        sourceAppId = sourceAppId,
        sourceName = sourceName,
        amount = amount,
        direction = TransactionDirection.fromDb(direction),
        currency = currency,
        counterpartyName = counterpartyName,
        counterpartyPhone = counterpartyPhone,
        referenceNo = referenceNo,
        balanceAfter = balanceAfter,
        status = TransactionStatus.fromDb(status),
        occurredAtMillis = occurredAtMillis,
        createdAtMillis = createdAtMillis,
        rawText = rawText,
        dedupHash = dedupHash,
        isSynced = isSynced,
    )

    companion object {
        fun fromDomain(tx: Transaction, notificationKey: String? = null): TransactionEntity =
            TransactionEntity(
                id = tx.id,
                userId = tx.userId,
                deviceId = tx.deviceId,
                sourceAppId = tx.sourceAppId,
                sourceName = tx.sourceName,
                amount = tx.amount,
                direction = tx.direction.dbValue,
                currency = tx.currency,
                counterpartyName = tx.counterpartyName,
                counterpartyPhone = tx.counterpartyPhone,
                referenceNo = tx.referenceNo,
                balanceAfter = tx.balanceAfter,
                status = tx.status.dbValue,
                occurredAtMillis = tx.occurredAtMillis,
                createdAtMillis = tx.createdAtMillis,
                rawText = tx.rawText,
                dedupHash = tx.dedupHash,
                notificationKey = notificationKey,
                isSynced = tx.isSynced,
            )
    }
}

@Entity(
    tableName = "source_apps",
    indices = [Index(value = ["packageName"], unique = true)],
)
data class SourceAppEntity(
    @PrimaryKey val id: String,
    val packageName: String,
    val displayName: String,
    val displayNameAr: String,
    val type: String,
    val parserStrategy: String,
    val isActive: Boolean,
) {
    fun toDomain(): SourceApp = SourceApp(
        id = id,
        packageName = packageName,
        displayName = displayName,
        displayNameAr = displayNameAr,
        type = SourceType.fromDb(type),
        parserStrategy = parserStrategy,
        isActive = isActive,
    )

    companion object {
        fun fromDomain(app: SourceApp): SourceAppEntity = SourceAppEntity(
            id = app.id,
            packageName = app.packageName,
            displayName = app.displayName,
            displayNameAr = app.displayNameAr,
            type = app.type.dbValue,
            parserStrategy = app.parserStrategy,
            isActive = app.isActive,
        )
    }
}

@Entity(tableName = "devices")
data class DeviceEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val deviceName: String,
    val deviceIdentifier: String,
    val lastSeenAtMillis: Long,
    val isOnline: Boolean,
) {
    fun toDomain(): DeviceInfo = DeviceInfo(
        id = id,
        userId = userId,
        deviceName = deviceName,
        deviceIdentifier = deviceIdentifier,
        lastSeenAtMillis = lastSeenAtMillis,
        isOnline = isOnline,
    )

    companion object {
        fun fromDomain(device: DeviceInfo): DeviceEntity = DeviceEntity(
            id = device.id,
            userId = device.userId,
            deviceName = device.deviceName,
            deviceIdentifier = device.deviceIdentifier,
            lastSeenAtMillis = device.lastSeenAtMillis,
            isOnline = device.isOnline,
        )
    }
}
