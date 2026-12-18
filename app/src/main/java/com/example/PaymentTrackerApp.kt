package com.example

import android.app.Application
import android.content.Context
import com.example.core.ai.AiNotificationAnalyzer
import com.example.core.security.TokenStorage
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.SupabaseClientProvider
import com.example.data.remote.SupabaseRealtimeClient
import com.example.data.repository.AuthRepository
import com.example.data.repository.DeviceRepository
import com.example.data.repository.SourceAppRepository
import com.example.data.repository.TransactionRepository
import com.example.domain.parser.ParserRegistry
import com.example.service.KeepAliveForegroundService
import com.example.sync.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val tokenStorage = TokenStorage(appContext)
    val preferencesRepository = UserPreferencesRepository(appContext)
    val database = AppDatabase.getInstance(appContext)
    val supabaseClientProvider = SupabaseClientProvider(tokenStorage)
    val realtimeClient = SupabaseRealtimeClient(supabaseClientProvider, tokenStorage)
    val parserRegistry = ParserRegistry()
    val aiNotificationAnalyzer = AiNotificationAnalyzer()

    val authRepository = AuthRepository(supabaseClientProvider, tokenStorage)
    val sourceAppRepository = SourceAppRepository(database.sourceAppDao(), supabaseClientProvider)
    val deviceRepository = DeviceRepository(database.deviceDao(), supabaseClientProvider, tokenStorage)
    val transactionRepository = TransactionRepository(
        context = appContext,
        transactionDao = database.transactionDao(),
        sourceAppRepository = sourceAppRepository,
        deviceRepository = deviceRepository,
        authRepository = authRepository,
        clientProvider = supabaseClientProvider,
        tokenStorage = tokenStorage,
    )
}

class PaymentTrackerApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        KeepAliveForegroundService.ensureNotificationChannel(this)
        runCatching { SyncScheduler.schedulePeriodicJobs(this) }

        appScope.launch {
            container.sourceAppRepository.ensureSeeded()
            val prefs = container.preferencesRepository.preferencesFlow.first()
            if (prefs.privacyConsentAccepted && prefs.keepAliveServiceEnabled) {
                KeepAliveForegroundService.start(this@PaymentTrackerApp)
            }
            if (container.authRepository.isSignedIn()) {
                container.transactionRepository.syncPendingAndRefresh()
            }
            container.realtimeClient.events.collect {
                container.transactionRepository.syncPendingAndRefresh()
            }
        }
    }
}
