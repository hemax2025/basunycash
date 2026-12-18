package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PaymentTrackerApp
import com.example.core.ai.AiAnalysisResult
import com.example.core.ai.AiNotificationExtraction
import com.example.data.preferences.AppPreferences
import com.example.data.repository.AuthResult
import com.example.domain.model.DailySummary
import com.example.domain.model.DeviceInfo
import com.example.domain.model.SourceApp
import com.example.domain.model.TeamMember
import com.example.domain.model.TeamRole
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionDirection
import com.example.domain.model.TransactionStatus
import com.example.service.KeepAliveForegroundService
import com.example.service.PaymentNotificationListenerService
import com.example.service.ServicePermissionHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MoneyFilterTab(val label: String) {
    ALL("الكل"),
    REVIEW("مراجعة"),
}

data class MoneyFilterState(
    val tab: MoneyFilterTab = MoneyFilterTab.ALL,
    val selectedSource: String? = null,
    val searchQuery: String = "",
    val pageIndex: Int = 0,
)

data class AuthUiState(
    val isLoading: Boolean = false,
    val otpSentPhone: String? = null,
    val message: String? = null,
    val isError: Boolean = false,
    val canResendConfirmation: Boolean = false,
)

data class PermissionStatusState(
    val notificationListenerGranted: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val listenerConnected: Boolean = false,
)

sealed interface AiInspectUiState {
    data object Idle : AiInspectUiState
    data object Loading : AiInspectUiState
    data class Success(val extraction: AiNotificationExtraction) : AiInspectUiState
    data class Error(val message: String) : AiInspectUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class PaymentTrackerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as PaymentTrackerApp
    private val container = app.container

    val preferences: StateFlow<AppPreferences?> = container.preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val todaySummary: StateFlow<DailySummary> = container.transactionRepository.observeTodaySummary()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            DailySummary(0.0, 0.0, 0.0, 0, 0, emptyList()),
        )

    val recentTransactions: StateFlow<List<Transaction>> = container.transactionRepository.recentTransactionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reviewQueue: StateFlow<List<Transaction>> = container.transactionRepository.reviewQueueFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reviewCount: StateFlow<Int> = container.transactionRepository.reviewCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val distinctSources: StateFlow<List<String>> = container.transactionRepository.distinctSourcesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeSourceApps: StateFlow<List<SourceApp>> = container.sourceAppRepository.activeSourceAppsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val devices: StateFlow<List<DeviceInfo>> = container.deviceRepository.devicesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val onlineDevicesCount: StateFlow<Int> = container.deviceRepository.onlineDevicesCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _moneyFilter = MutableStateFlow(MoneyFilterState())
    val moneyFilter: StateFlow<MoneyFilterState> = _moneyFilter.asStateFlow()

    val pagedTransactions: StateFlow<List<Transaction>> = _moneyFilter
        .flatMapLatest { filter ->
            val statusFilter = if (filter.tab == MoneyFilterTab.REVIEW) TransactionStatus.REVIEW else null
            container.transactionRepository.observePagedTransactions(
                statusFilter = statusFilter,
                sourceFilter = filter.selectedSource,
                searchQuery = filter.searchQuery,
                pageSize = PAGE_SIZE,
                pageIndex = filter.pageIndex,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    val lastSyncError: StateFlow<String?> = container.transactionRepository.lastSyncErrorFlow

    val lastAiError: StateFlow<String?> = container.transactionRepository.lastAiErrorFlow

    private val _aiInspectState = MutableStateFlow<AiInspectUiState>(AiInspectUiState.Idle)
    val aiInspectState: StateFlow<AiInspectUiState> = _aiInspectState.asStateFlow()

    private val _authUiState = MutableStateFlow(AuthUiState())
    val authUiState: StateFlow<AuthUiState> = _authUiState.asStateFlow()

    private val _permissionStatus = MutableStateFlow(PermissionStatusState())
    val permissionStatus: StateFlow<PermissionStatusState> = combine(
        _permissionStatus,
        PaymentNotificationListenerService.isListenerConnected,
    ) { status, connected ->
        status.copy(listenerConnected = connected)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PermissionStatusState())

    private val _teamMembers = MutableStateFlow<List<TeamMember>>(emptyList())
    val teamMembers: StateFlow<List<TeamMember>> = _teamMembers.asStateFlow()

    private val _isSignedIn = MutableStateFlow(container.authRepository.isSignedIn())
    val isSignedIn: StateFlow<Boolean> = _isSignedIn.asStateFlow()

    val isSupabaseConfigured: Boolean
        get() = container.authRepository.isSupabaseConfigured

    val currentUserContact: String
        get() = container.authRepository.currentUserContact()

    init {
        refreshPermissionStatus()
        viewModelScope.launch {
            container.sourceAppRepository.ensureSeeded()
            if (container.authRepository.isSignedIn()) {
                container.realtimeClient.connect()
                container.deviceRepository.registerOrHeartbeat(isOnline = true)
                _teamMembers.value = container.authRepository.fetchTeamMembers()
            }
        }
    }

    fun refreshPermissionStatus() {
        val notifGranted = ServicePermissionHelper.isNotificationListenerEnabled(app)
        val batteryIgnored = ServicePermissionHelper.isBatteryOptimizationIgnored(app)
        _permissionStatus.value = PermissionStatusState(
            notificationListenerGranted = notifGranted,
            batteryOptimizationIgnored = batteryIgnored,
            listenerConnected = PaymentNotificationListenerService.isListenerConnected.value,
        )
    }

    fun acceptPrivacyConsent() {
        viewModelScope.launch {
            container.preferencesRepository.setPrivacyConsentAccepted(true)
            KeepAliveForegroundService.start(app)
            container.deviceRepository.registerOrHeartbeat(isOnline = true)
        }
    }

    fun toggleKeepAliveService(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setKeepAliveEnabled(enabled)
            if (enabled) {
                KeepAliveForegroundService.start(app)
            } else {
                KeepAliveForegroundService.stop(app)
            }
        }
    }

    fun toggleHeartbeat(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setHeartbeatEnabled(enabled)
        }
    }

    fun toggleMonitorIncomingOnly(incomingOnly: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setMonitorIncomingOnly(incomingOnly)
        }
    }

    fun toggleAiParser(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setAiParserEnabled(enabled)
        }
    }

    fun clearAiError() {
        container.transactionRepository.reportAiError(null)
    }

    fun resetAiInspectState() {
        _aiInspectState.value = AiInspectUiState.Idle
    }

    fun inspectTransactionWithAi(tx: Transaction) {
        viewModelScope.launch {
            _aiInspectState.value = AiInspectUiState.Loading
            when (
                val result = container.aiNotificationAnalyzer.analyzeNotification(
                    sourceName = tx.sourceName,
                    title = tx.sourceName,
                    body = tx.rawText,
                )
            ) {
                is AiAnalysisResult.Success -> {
                    container.transactionRepository.reportAiError(null)
                    container.transactionRepository.applyAiInspectionToTransaction(
                        id = tx.id,
                        extraction = result.extraction,
                    )
                    _aiInspectState.value = AiInspectUiState.Success(result.extraction)
                }
                is AiAnalysisResult.Error -> {
                    container.transactionRepository.reportAiError(result.messageAr)
                    _aiInspectState.value = AiInspectUiState.Error(result.messageAr)
                }
            }
        }
    }

    fun setMoneyFilterTab(tab: MoneyFilterTab) {
        _moneyFilter.value = _moneyFilter.value.copy(tab = tab, pageIndex = 0)
    }

    fun setSelectedSource(source: String?) {
        _moneyFilter.value = _moneyFilter.value.copy(selectedSource = source, pageIndex = 0)
    }

    fun setSearchQuery(query: String) {
        _moneyFilter.value = _moneyFilter.value.copy(searchQuery = query, pageIndex = 0)
    }

    fun nextPage() {
        if (pagedTransactions.value.size >= PAGE_SIZE) {
            _moneyFilter.value = _moneyFilter.value.copy(pageIndex = _moneyFilter.value.pageIndex + 1)
        }
    }

    fun prevPage() {
        val current = _moneyFilter.value.pageIndex
        if (current > 0) {
            _moneyFilter.value = _moneyFilter.value.copy(pageIndex = current - 1)
        }
    }

    fun refreshTransactions() {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                container.transactionRepository.syncPendingAndRefresh()
                container.deviceRepository.registerOrHeartbeat(isOnline = true)
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun sendDeviceHeartbeat() {
        viewModelScope.launch {
            container.deviceRepository.registerOrHeartbeat(isOnline = true)
        }
    }

    fun confirmReviewedTransaction(
        id: String,
        amount: Double,
        direction: TransactionDirection,
        counterpartyName: String?,
    ) {
        viewModelScope.launch {
            container.transactionRepository.updateReviewedTransaction(
                id = id,
                amount = amount,
                direction = direction,
                counterpartyName = counterpartyName,
                newStatus = TransactionStatus.CONFIRMED,
            )
        }
    }

    fun ignoreTransaction(id: String) {
        viewModelScope.launch {
            container.transactionRepository.ignoreTransaction(id)
        }
    }

    fun signInWithEmail(email: String, password: String) {
        viewModelScope.launch {
            _authUiState.value = AuthUiState(isLoading = true)
            when (val res = container.authRepository.signInWithEmail(email, password)) {
                is AuthResult.Success -> {
                    _isSignedIn.value = true
                    _authUiState.value = AuthUiState(isLoading = false)
                    container.realtimeClient.connect()
                    container.deviceRepository.registerOrHeartbeat(isOnline = true)
                    container.transactionRepository.syncPendingAndRefresh()
                    _teamMembers.value = container.authRepository.fetchTeamMembers()
                }
                is AuthResult.Info -> {
                    _authUiState.value = AuthUiState(
                        isLoading = false,
                        message = res.messageAr,
                        isError = false,
                        canResendConfirmation = res.canResendConfirmation,
                    )
                }
                is AuthResult.Error -> {
                    _authUiState.value = AuthUiState(
                        isLoading = false,
                        message = res.messageAr,
                        isError = true,
                        canResendConfirmation = res.canResendConfirmation,
                    )
                }
                is AuthResult.OtpSent -> Unit
            }
        }
    }

    fun signUpWithEmail(email: String, password: String) {
        viewModelScope.launch {
            _authUiState.value = AuthUiState(isLoading = true)
            when (val res = container.authRepository.signUpWithEmail(email, password)) {
                is AuthResult.Success -> {
                    _isSignedIn.value = true
                    _authUiState.value = AuthUiState(isLoading = false)
                    container.realtimeClient.connect()
                    container.deviceRepository.registerOrHeartbeat(isOnline = true)
                    container.transactionRepository.syncPendingAndRefresh()
                }
                is AuthResult.Info -> {
                    _authUiState.value = AuthUiState(
                        isLoading = false,
                        message = res.messageAr,
                        isError = false,
                        canResendConfirmation = res.canResendConfirmation,
                    )
                }
                is AuthResult.Error -> {
                    _authUiState.value = AuthUiState(
                        isLoading = false,
                        message = res.messageAr,
                        isError = true,
                        canResendConfirmation = res.canResendConfirmation,
                    )
                }
                is AuthResult.OtpSent -> Unit
            }
        }
    }

    fun resendConfirmationEmail(email: String) {
        viewModelScope.launch {
            _authUiState.value = _authUiState.value.copy(isLoading = true)
            when (val res = container.authRepository.resendConfirmationEmail(email)) {
                is AuthResult.Info -> {
                    _authUiState.value = AuthUiState(
                        isLoading = false,
                        message = res.messageAr,
                        isError = false,
                        canResendConfirmation = res.canResendConfirmation,
                    )
                }
                is AuthResult.Error -> {
                    _authUiState.value = AuthUiState(
                        isLoading = false,
                        message = res.messageAr,
                        isError = true,
                        canResendConfirmation = true,
                    )
                }
                else -> {
                    _authUiState.value = _authUiState.value.copy(isLoading = false)
                }
            }
        }
    }

    fun sendPhoneOtp(phone: String) {
        viewModelScope.launch {
            _authUiState.value = AuthUiState(isLoading = true)
            when (val res = container.authRepository.sendPhoneOtp(phone)) {
                is AuthResult.OtpSent -> {
                    _authUiState.value = AuthUiState(
                        isLoading = false,
                        otpSentPhone = res.phone,
                        message = "تم إرسال رمز التحقق إلى ${res.phone}",
                    )
                }
                is AuthResult.Info -> {
                    _authUiState.value = AuthUiState(
                        isLoading = false,
                        message = res.messageAr,
                        isError = false,
                    )
                }
                is AuthResult.Error -> {
                    _authUiState.value = AuthUiState(isLoading = false, message = res.messageAr, isError = true)
                }
                AuthResult.Success -> Unit
            }
        }
    }

    fun verifyPhoneOtp(phone: String, code: String) {
        viewModelScope.launch {
            _authUiState.value = AuthUiState(isLoading = true, otpSentPhone = phone)
            when (val res = container.authRepository.verifyPhoneOtp(phone, code)) {
                is AuthResult.Success -> {
                    _isSignedIn.value = true
                    _authUiState.value = AuthUiState(isLoading = false)
                    container.realtimeClient.connect()
                    container.deviceRepository.registerOrHeartbeat(isOnline = true)
                    container.transactionRepository.syncPendingAndRefresh()
                }
                is AuthResult.Info -> {
                    _authUiState.value = AuthUiState(
                        isLoading = false,
                        otpSentPhone = phone,
                        message = res.messageAr,
                        isError = false,
                    )
                }
                is AuthResult.Error -> {
                    _authUiState.value = AuthUiState(
                        isLoading = false,
                        otpSentPhone = phone,
                        message = res.messageAr,
                        isError = true,
                    )
                }
                is AuthResult.OtpSent -> Unit
            }
        }
    }

    fun inviteTeamMember(name: String, email: String, role: TeamRole) {
        viewModelScope.launch {
            if (container.authRepository.inviteTeamMember(name, email, role)) {
                _teamMembers.value = container.authRepository.fetchTeamMembers()
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            container.realtimeClient.disconnect()
            container.authRepository.signOut()
            _isSignedIn.value = false
        }
    }

    companion object {
        const val PAGE_SIZE = 50
    }
}
