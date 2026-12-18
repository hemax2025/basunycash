package com.example.service

import android.app.Notification
import android.content.ComponentName
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.PaymentTrackerApp
import com.example.core.ai.AiAnalysisResult
import com.example.domain.model.TransactionDirection
import com.example.domain.parser.FinancialNoiseFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PaymentNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isListenerConnected.value = true
        val app = applicationContext as? PaymentTrackerApp ?: return
        serviceScope.launch {
            app.container.sourceAppRepository.ensureSeeded()
            app.container.deviceRepository.registerOrHeartbeat(isOnline = true)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isListenerConnected.value = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            requestRebind(ComponentName(this, PaymentNotificationListenerService::class.java))
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBarNotification = sbn ?: return
        val pkg = statusBarNotification.packageName ?: return
        if (pkg == applicationContext.packageName) return

        val notification = statusBarNotification.notification ?: return
        // Ignore Android grouped summary duplicates; process individual transaction notifications
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val title = listOfNotNull(
            extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString(),
            extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
        )
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(" - ")

        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        val rawBodySegments = buildList {
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.let { add(it) }
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.let { add(it) }
            addAll(textLines)
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.let { add(it) }
            extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()?.let { add(it) }
            extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()?.let { add(it) }
            notification.tickerText?.toString()?.let { add(it) }
        }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        // Keep segments that aren't already fully contained in a longer segment or in title
        val dedupedSegments = mutableListOf<String>()
        for (segment in rawBodySegments) {
            val coveredByTitle = title.isNotEmpty() && title.contains(segment, ignoreCase = true)
            val coveredByExisting = dedupedSegments.any { it.contains(segment, ignoreCase = true) }
            if (!coveredByTitle && !coveredByExisting) {
                dedupedSegments.removeAll { segment.contains(it, ignoreCase = true) }
                dedupedSegments.add(segment)
            }
        }

        val body = dedupedSegments.joinToString(" ")

        if (title.isBlank() && body.isBlank()) return

        val app = applicationContext as? PaymentTrackerApp ?: return
        val container = app.container
        val occurredAt = statusBarNotification.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        val notificationKey = statusBarNotification.key

        serviceScope.launch {
            val prefs = container.preferencesRepository.preferencesFlow.first()
            if (!prefs.privacyConsentAccepted) return@launch

            val userId = container.tokenStorage.getUserId() ?: return@launch
            if (FinancialNoiseFilter.shouldIgnore(title, body)) return@launch

            val sourceApp = container.sourceAppRepository.resolveSourceForNotification(
                packageName = pkg,
                title = title,
                body = body,
            ) ?: return@launch

            val deviceId = container.tokenStorage.getRemoteDeviceId()
            val sourceLabel = sourceApp.displayNameAr.ifBlank { sourceApp.displayName }

            val parsedTx = if (prefs.aiParserEnabled) {
                when (val aiResult = container.aiNotificationAnalyzer.analyzeNotification(sourceLabel, title, body)) {
                    is AiAnalysisResult.Success -> {
                        container.transactionRepository.reportAiError(null)
                        container.parserRegistry.buildTransactionFromAiExtraction(
                            sourceApp = sourceApp,
                            title = title,
                            body = body,
                            occurredAtMillis = occurredAt,
                            userId = userId,
                            deviceId = deviceId,
                            extraction = aiResult.extraction,
                        )
                    }
                    is AiAnalysisResult.Error -> {
                        container.transactionRepository.reportAiError(aiResult.messageAr)
                        container.parserRegistry.parseToTransaction(
                            sourceApp = sourceApp,
                            title = title,
                            body = body,
                            occurredAtMillis = occurredAt,
                            userId = userId,
                            deviceId = deviceId,
                        )
                    }
                }
            } else {
                container.parserRegistry.parseToTransaction(
                    sourceApp = sourceApp,
                    title = title,
                    body = body,
                    occurredAtMillis = occurredAt,
                    userId = userId,
                    deviceId = deviceId,
                )
            } ?: return@launch

            if (prefs.monitorIncomingOnly && parsedTx.direction != TransactionDirection.IN) {
                return@launch
            }

            container.transactionRepository.saveIncomingNotificationTransaction(
                tx = parsedTx,
                notificationKey = notificationKey,
            )
        }
    }

    override fun onDestroy() {
        _isListenerConnected.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private val _isListenerConnected = MutableStateFlow(false)
        val isListenerConnected: StateFlow<Boolean> = _isListenerConnected.asStateFlow()
    }
}
