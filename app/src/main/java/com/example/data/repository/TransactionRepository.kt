package com.example.data.repository

import android.content.Context
import com.example.core.ai.AiNotificationExtraction
import com.example.core.security.DataSanitizer
import com.example.core.security.IsoDateUtils
import com.example.core.security.TokenStorage
import com.example.data.local.TransactionDao
import com.example.data.local.TransactionEntity
import com.example.data.remote.SupabaseClientProvider
import com.example.data.remote.TransactionDto
import com.example.data.remote.TransactionEnrichPatchDto
import com.example.data.remote.TransactionUpdateDto
import com.example.data.remote.TransactionUpsertDto
import com.example.domain.model.DailySummary
import com.example.domain.model.SourceBreakdown
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionDirection
import com.example.domain.model.TransactionStatus
import com.example.domain.parser.CrossSourceDeduplicator
import com.example.sync.SyncScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

class TransactionRepository(
    private val context: Context,
    private val transactionDao: TransactionDao,
    private val sourceAppRepository: SourceAppRepository,
    private val deviceRepository: DeviceRepository,
    private val authRepository: AuthRepository,
    private val clientProvider: SupabaseClientProvider,
    private val tokenStorage: TokenStorage,
) {
    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncErrorFlow: StateFlow<String?> = _lastSyncError.asStateFlow()

    private val _lastAiError = MutableStateFlow<String?>(null)
    val lastAiErrorFlow: StateFlow<String?> = _lastAiError.asStateFlow()

    fun reportAiError(message: String?) {
        _lastAiError.value = message
    }

    val recentTransactionsFlow: Flow<List<Transaction>> =
        transactionDao.observeRecent(limit = 4).map { list -> list.map { it.toDomain() } }

    val reviewQueueFlow: Flow<List<Transaction>> =
        transactionDao.observeReviewQueue().map { list -> list.map { it.toDomain() } }

    val reviewCountFlow: Flow<Int> = transactionDao.observeReviewCount()

    val distinctSourcesFlow: Flow<List<String>> = transactionDao.observeDistinctSources()

    fun observeTodaySummary(): Flow<DailySummary> {
        val startOfDay = IsoDateUtils.startOfTodayCairoMillis()
        return transactionDao.observeSince(startOfDay).map { entities ->
            val txs = entities.map { it.toDomain() }
            val active = txs.filter { it.status != TransactionStatus.IGNORED }
            val totalIn = active.filter { it.direction == TransactionDirection.IN }.sumOf { it.amount }
            val totalOut = active.filter { it.direction == TransactionDirection.OUT }.sumOf { it.amount }
            val reviewCount = txs.count { it.status == TransactionStatus.REVIEW }

            val grouped = active.groupBy { it.sourceName }.map { (source, items) ->
                val sIn = items.filter { it.direction == TransactionDirection.IN }.sumOf { it.amount }
                val sOut = items.filter { it.direction == TransactionDirection.OUT }.sumOf { it.amount }
                SourceBreakdown(
                    sourceName = source,
                    totalIn = sIn,
                    totalOut = sOut,
                    netAmount = sIn - sOut,
                    txCount = items.size,
                )
            }.sortedByDescending { it.totalIn + it.totalOut }

            DailySummary(
                totalIn = totalIn,
                totalOut = totalOut,
                netAmount = totalIn - totalOut,
                totalCount = active.size,
                reviewCount = reviewCount,
                bySource = grouped,
            )
        }
    }

    fun observePagedTransactions(
        statusFilter: TransactionStatus?,
        sourceFilter: String?,
        searchQuery: String,
        pageSize: Int = 50,
        pageIndex: Int = 0,
    ): Flow<List<Transaction>> {
        return transactionDao.observePaged(
            statusFilter = statusFilter?.dbValue,
            sourceFilter = sourceFilter,
            searchQuery = searchQuery.trim(),
            limit = pageSize,
            offset = pageIndex * pageSize,
        ).map { list -> list.map { it.toDomain() } }
    }

    /**
     * Persists a parsed notification to Room first, handling system notification updates
     * (via notificationKey), exact SHA-256 deduplication (dedupHash), and cross-source
     * InstaPay + Bank / App + SMS duplicate merging, then pushes immediately to Supabase.
     */
    suspend fun saveIncomingNotificationTransaction(
        tx: Transaction,
        notificationKey: String?,
    ): Boolean {
        val existingByHash = transactionDao.findByDedupHash(tx.dedupHash)
        if (existingByHash != null) {
            return false // exact duplicate already captured
        }

        var persisted = false
        if (!notificationKey.isNullOrBlank()) {
            val existingByKey = transactionDao.findByNotificationKey(notificationKey)
            if (existingByKey != null &&
                existingByKey.rawText == tx.rawText
            ) {
                return false
            }
            if (existingByKey != null &&
                (existingByKey.status == TransactionStatus.REVIEW.dbValue ||
                    (existingByKey.amount <= 0.0 && tx.amount > 0.0))
            ) {
                // Notification was updated by OS with richer text; replace the placeholder
                val updated = TransactionEntity.fromDomain(
                    tx.copy(id = existingByKey.id),
                    notificationKey = notificationKey,
                )
                transactionDao.upsertReplace(updated)
                persisted = true
            }
        }

        // Cross-source deduplication (e.g. InstaPay + Bank deposit alert for the same transfer)
        if (!persisted && tx.amount > 0.0) {
            val windowStart = tx.occurredAtMillis - CrossSourceDeduplicator.CROSS_SOURCE_WINDOW_MS
            val windowEnd = tx.occurredAtMillis + CrossSourceDeduplicator.CROSS_SOURCE_WINDOW_MS
            val recentCandidates = transactionDao.findRecentByDirectionWindow(
                direction = tx.direction.dbValue,
                minTime = windowStart,
                maxTime = windowEnd,
            )
            val crossMatch = CrossSourceDeduplicator.findCrossSourceMatch(tx, recentCandidates)
            if (crossMatch != null) {
                val merged = CrossSourceDeduplicator.merge(crossMatch, tx)
                transactionDao.upsertReplace(merged)
                if (crossMatch.isSynced) {
                    patchRemoteTransaction(merged)
                } else {
                    val syncedNow = syncPendingAndRefresh()
                    if (!syncedNow) {
                        SyncScheduler.enqueueImmediateSync(context)
                    }
                }
                return false // Merged into existing transaction instead of creating a duplicate
            }
        }

        if (!persisted) {
            val insertedRowId = transactionDao.insertIgnoreDuplicate(
                TransactionEntity.fromDomain(tx, notificationKey = notificationKey)
            )
            if (insertedRowId == -1L) {
                return false
            }
        }

        // Push straight to Supabase right away; fall back to WorkManager retry if offline/failed
        val syncedNow = syncPendingAndRefresh()
        if (!syncedNow) {
            SyncScheduler.enqueueImmediateSync(context)
        }
        return true
    }

    suspend fun applyAiInspectionToTransaction(
        id: String,
        extraction: AiNotificationExtraction,
    ): Transaction? {
        val existing = transactionDao.findById(id) ?: return null
        val newAmount = if (extraction.amount > 0.0) extraction.amount else existing.amount
        val newDirection = extraction.direction?.dbValue ?: existing.direction
        val newCounterparty = extraction.counterpartyName?.takeIf { it.isNotBlank() } ?: existing.counterpartyName
        val newPhone = extraction.counterpartyPhone?.takeIf { it.isNotBlank() } ?: existing.counterpartyPhone
        val newRef = extraction.referenceNo?.takeIf { it.isNotBlank() } ?: existing.referenceNo
        val newBalance = extraction.balanceAfter ?: existing.balanceAfter
        val newStatus = when {
            !extraction.isFinancialTransaction -> TransactionStatus.IGNORED.dbValue
            extraction.isHighConfidence && newAmount > 0.0 -> TransactionStatus.CONFIRMED.dbValue
            else -> TransactionStatus.REVIEW.dbValue
        }

        val updated = existing.copy(
            amount = newAmount,
            direction = newDirection,
            counterpartyName = newCounterparty,
            counterpartyPhone = newPhone,
            referenceNo = newRef,
            balanceAfter = newBalance,
            status = newStatus,
            isSynced = false,
        )
        transactionDao.upsertReplace(updated)
        if (existing.isSynced) {
            patchRemoteTransaction(updated)
        } else {
            SyncScheduler.enqueueImmediateSync(context)
        }
        return updated.toDomain()
    }

    private suspend fun patchRemoteTransaction(entity: TransactionEntity) {
        if (!clientProvider.isConfigured || !tokenStorage.isSignedIn()) return
        try {
            val payload = TransactionEnrichPatchDto(
                sourceName = entity.sourceName,
                amount = entity.amount,
                direction = entity.direction,
                counterpartyName = entity.counterpartyName,
                counterpartyPhone = DataSanitizer.maskAccountOrPhone(entity.counterpartyPhone),
                referenceNo = entity.referenceNo,
                balanceAfter = entity.balanceAfter,
                status = entity.status,
                rawText = DataSanitizer.sanitizeRawText(entity.rawText),
            )
            var res = clientProvider.api.patchTransaction(idFilter = "eq.${entity.id}", payload = payload)
            if (res.code() == 401 && authRepository.refreshSessionIfNeeded()) {
                res = clientProvider.api.patchTransaction(idFilter = "eq.${entity.id}", payload = payload)
            }
            if (res.isSuccessful) {
                transactionDao.markSynced(listOf(entity.id))
                _lastSyncError.value = null
            }
        } catch (_: Exception) {
        }
    }

    suspend fun updateReviewedTransaction(
        id: String,
        amount: Double,
        direction: TransactionDirection,
        counterpartyName: String?,
        newStatus: TransactionStatus,
    ) {
        transactionDao.updateReviewedTransaction(
            id = id,
            amount = amount,
            direction = direction.dbValue,
            counterpartyName = counterpartyName?.trim()?.takeIf { it.isNotEmpty() },
            status = newStatus.dbValue,
        )
        if (clientProvider.isConfigured && tokenStorage.isSignedIn()) {
            try {
                val payload = TransactionUpdateDto(
                    amount = amount,
                    direction = direction.dbValue,
                    counterpartyName = counterpartyName?.trim()?.takeIf { it.isNotEmpty() },
                    status = newStatus.dbValue,
                )
                var res = clientProvider.api.updateTransaction(idFilter = "eq.$id", payload = payload)
                if (res.code() == 401 && authRepository.refreshSessionIfNeeded()) {
                    res = clientProvider.api.updateTransaction(idFilter = "eq.$id", payload = payload)
                }
                if (res.isSuccessful) {
                    transactionDao.markSynced(listOf(id))
                    _lastSyncError.value = null
                    return
                }
            } catch (_: Exception) {
            }
        }
        SyncScheduler.enqueueImmediateSync(context)
    }

    suspend fun ignoreTransaction(id: String) {
        transactionDao.updateStatus(id, TransactionStatus.IGNORED.dbValue)
        SyncScheduler.enqueueImmediateSync(context)
    }

    suspend fun syncPendingAndRefresh(): Boolean {
        if (!clientProvider.isConfigured || !tokenStorage.isSignedIn()) {
            return false
        }

        // Refresh remote source_apps first so we resolve genuine Supabase source_app_id UUIDs
        sourceAppRepository.refreshFromSupabase()

        val userId = tokenStorage.getUserId() ?: return false
        if (tokenStorage.getRemoteDeviceId().isNullOrBlank()) {
            val registered = deviceRepository.registerOrHeartbeat(isOnline = true)
            if (!registered && authRepository.refreshSessionIfNeeded()) {
                deviceRepository.registerOrHeartbeat(isOnline = true)
            }
        }
        val remoteDeviceId = tokenStorage.getRemoteDeviceId()?.takeIf { it.isNotBlank() }

        // 1. Push unsynced local transactions via upsert (on_conflict=dedup_hash, ignore-duplicates)
        val unsynced = transactionDao.getUnsynced()
        if (unsynced.isNotEmpty()) {
            val payload = unsynced.map { entity ->
                val validSourceAppId = sourceAppRepository.resolveRemoteSourceAppId(
                    sourceAppId = entity.sourceAppId,
                    sourceName = entity.sourceName,
                )
                TransactionUpsertDto(
                    id = entity.id,
                    userId = userId,
                    deviceId = remoteDeviceId,
                    sourceAppId = validSourceAppId,
                    sourceName = entity.sourceName,
                    amount = entity.amount,
                    direction = entity.direction,
                    currency = entity.currency,
                    counterpartyName = entity.counterpartyName,
                    counterpartyPhone = DataSanitizer.maskAccountOrPhone(entity.counterpartyPhone),
                    referenceNo = entity.referenceNo,
                    balanceAfter = entity.balanceAfter,
                    status = entity.status,
                    occurredAt = IsoDateUtils.toIsoUtc(entity.occurredAtMillis),
                    rawText = DataSanitizer.sanitizeRawText(entity.rawText),
                    dedupHash = entity.dedupHash,
                )
            }

            var pushResponse = try {
                clientProvider.api.upsertTransactionsIgnoreDuplicates(payload)
            } catch (e: Exception) {
                _lastSyncError.value = "تعذر الاتصال بـ Supabase: في انتظار عودة الإنترنت"
                return false
            }

            if (pushResponse.code() == 401 && authRepository.refreshSessionIfNeeded()) {
                pushResponse = try {
                    clientProvider.api.upsertTransactionsIgnoreDuplicates(payload)
                } catch (_: Exception) {
                    _lastSyncError.value = "تعذر الاتصال بـ Supabase بعد تحديث الجلسة"
                    return false
                }
            }

            if (!pushResponse.isSuccessful) {
                _lastSyncError.value = "خطأ في المزامنة مع Supabase (${pushResponse.code()})"
                return false
            }
            transactionDao.markSynced(unsynced.map { it.id })
        }

        // 2. Pull recent remote transactions (e.g. from other cashier devices)
        try {
            var pullResponse = clientProvider.api.getTransactions(limit = 100, offset = 0)
            if (pullResponse.code() == 401 && authRepository.refreshSessionIfNeeded()) {
                pullResponse = clientProvider.api.getTransactions(limit = 100, offset = 0)
            }
            if (pullResponse.isSuccessful) {
                val remoteEntities = pullResponse.body().orEmpty().map { it.toEntity() }
                transactionDao.insertAllIgnoreDuplicates(remoteEntities)
            }
        } catch (_: Exception) {
        }

        // 3. Refresh linked devices
        deviceRepository.refreshDevicesFromRemote()
        _lastSyncError.value = null
        return true
    }

    private fun TransactionDto.toEntity(): TransactionEntity {
        return TransactionEntity(
            id = id,
            userId = userId,
            deviceId = deviceId,
            sourceAppId = sourceAppId,
            sourceName = sourceName,
            amount = amount,
            direction = direction,
            currency = currency,
            counterpartyName = counterpartyName,
            counterpartyPhone = counterpartyPhone,
            referenceNo = referenceNo,
            balanceAfter = balanceAfter,
            status = status,
            occurredAtMillis = IsoDateUtils.parseIsoToMillis(occurredAt),
            createdAtMillis = IsoDateUtils.parseIsoToMillis(createdAt),
            rawText = rawText,
            dedupHash = dedupHash,
            isSynced = true,
        )
    }
}
