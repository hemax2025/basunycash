package com.example.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.PaymentTrackerApp

class TransactionSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as PaymentTrackerApp).container
        return try {
            container.authRepository.refreshSessionIfNeeded()
            val synced = container.transactionRepository.syncPendingAndRefresh()
            if (synced || !container.authRepository.isSupabaseConfigured || !container.authRepository.isSignedIn()) {
                Result.success()
            } else {
                Result.retry()
            }
        } catch (_: Exception) {
            if (runAttemptCount < 6) Result.retry() else Result.failure()
        }
    }
}
