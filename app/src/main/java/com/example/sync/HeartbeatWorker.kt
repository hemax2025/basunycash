package com.example.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.PaymentTrackerApp

class HeartbeatWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as PaymentTrackerApp).container
        return try {
            container.deviceRepository.registerOrHeartbeat(isOnline = true)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
