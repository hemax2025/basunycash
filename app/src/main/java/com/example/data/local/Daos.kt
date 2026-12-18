package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Query("SELECT * FROM transactions ORDER BY occurredAtMillis DESC LIMIT :limit")
    fun observeRecent(limit: Int = 4): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE occurredAtMillis >= :startOfDayMillis ORDER BY occurredAtMillis DESC")
    fun observeSince(startOfDayMillis: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE status = 'review' ORDER BY occurredAtMillis DESC")
    fun observeReviewQueue(): Flow<List<TransactionEntity>>

    @Query("SELECT COUNT(*) FROM transactions WHERE status = 'review'")
    fun observeReviewCount(): Flow<Int>

    @Query(
        """
        SELECT * FROM transactions
        WHERE (:statusFilter IS NULL OR status = :statusFilter)
          AND (:sourceFilter IS NULL OR sourceName = :sourceFilter)
          AND (:searchQuery = '' OR counterpartyName LIKE '%' || :searchQuery || '%'
               OR counterpartyPhone LIKE '%' || :searchQuery || '%'
               OR rawText LIKE '%' || :searchQuery || '%'
               OR referenceNo LIKE '%' || :searchQuery || '%'
               OR sourceName LIKE '%' || :searchQuery || '%')
        ORDER BY occurredAtMillis DESC
        LIMIT :limit OFFSET :offset
        """
    )
    fun observePaged(
        statusFilter: String?,
        sourceFilter: String?,
        searchQuery: String,
        limit: Int,
        offset: Int,
    ): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE notificationKey = :key LIMIT 1")
    suspend fun findByNotificationKey(key: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE dedupHash = :hash LIMIT 1")
    suspend fun findByDedupHash(hash: String): TransactionEntity?

    @Query(
        """
        SELECT * FROM transactions
        WHERE direction = :direction
          AND status != 'ignored'
          AND occurredAtMillis BETWEEN :minTime AND :maxTime
        ORDER BY occurredAtMillis DESC
        """
    )
    suspend fun findRecentByDirectionWindow(
        direction: String,
        minTime: Long,
        maxTime: Long,
    ): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreDuplicate(entity: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReplace(entity: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnoreDuplicates(entities: List<TransactionEntity>)

    @Query("SELECT * FROM transactions WHERE isSynced = 0 ORDER BY occurredAtMillis ASC")
    suspend fun getUnsynced(): List<TransactionEntity>

    @Query("UPDATE transactions SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query(
        """
        UPDATE transactions
        SET amount = :amount,
            direction = :direction,
            counterpartyName = :counterpartyName,
            status = :status,
            isSynced = 0
        WHERE id = :id
        """
    )
    suspend fun updateReviewedTransaction(
        id: String,
        amount: Double,
        direction: String,
        counterpartyName: String?,
        status: String,
    )

    @Query("UPDATE transactions SET status = :status, isSynced = 0 WHERE id = :id")
    suspend fun updateStatus(id: String, status: String)

    @Query("SELECT DISTINCT sourceName FROM transactions ORDER BY sourceName ASC")
    fun observeDistinctSources(): Flow<List<String>>
}

@Dao
interface SourceAppDao {
    @Query("SELECT * FROM source_apps WHERE isActive = 1 ORDER BY displayName ASC")
    fun observeActiveSources(): Flow<List<SourceAppEntity>>

    @Query("SELECT * FROM source_apps WHERE LOWER(packageName) = LOWER(:packageName) AND isActive = 1 LIMIT 1")
    suspend fun findActiveByPackage(packageName: String): SourceAppEntity?

    @Query("SELECT * FROM source_apps WHERE isActive = 1")
    suspend fun getAllActive(): List<SourceAppEntity>

    @Query("SELECT LOWER(packageName) FROM source_apps")
    suspend fun getAllPackageNamesLower(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(apps: List<SourceAppEntity>)
}

@Dao
interface DeviceDao {
    @Query("SELECT * FROM devices ORDER BY isOnline DESC, lastSeenAtMillis DESC")
    fun observeDevices(): Flow<List<DeviceEntity>>

    @Query("SELECT COUNT(*) FROM devices WHERE isOnline = 1")
    fun observeOnlineCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(device: DeviceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(devices: List<DeviceEntity>)
}
