package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.core.ai.configureAppCheck
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.model.Transaction
import com.example.ui.components.TransactionDetailDialog
import com.example.ui.navigation.Routes
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DevicesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MoneyScreen
import com.example.ui.screens.PermissionGuideScreen
import com.example.ui.screens.PrivacyConsentScreen
import com.example.ui.screens.ReviewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldMutedContainer
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PaymentTrackerTheme
import com.example.ui.theme.TextMuted
import com.example.ui.viewmodel.PaymentTrackerViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            PaymentTrackerTheme {
                PaymentTrackerRoot()
            }
        }
    }
}

private data class BottomNavItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

@Composable
fun PaymentTrackerRoot(
    viewModel: PaymentTrackerViewModel = viewModel(),
) {
    val navController = rememberNavController()
    val lifecycleOwner = LocalLifecycleOwner.current

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val summary by viewModel.todaySummary.collectAsStateWithLifecycle()
    val recentTransactions by viewModel.recentTransactions.collectAsStateWithLifecycle()
    val pagedTransactions by viewModel.pagedTransactions.collectAsStateWithLifecycle()
    val reviewQueue by viewModel.reviewQueue.collectAsStateWithLifecycle()
    val filterState by viewModel.moneyFilter.collectAsStateWithLifecycle()
    val distinctSources by viewModel.distinctSources.collectAsStateWithLifecycle()
    val activeSourceApps by viewModel.activeSourceApps.collectAsStateWithLifecycle()
    val devices by viewModel.devices.collectAsStateWithLifecycle()
    val onlineDevicesCount by viewModel.onlineDevicesCount.collectAsStateWithLifecycle()
    val permissionStatus by viewModel.permissionStatus.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val lastSyncError by viewModel.lastSyncError.collectAsStateWithLifecycle()
    val lastAiError by viewModel.lastAiError.collectAsStateWithLifecycle()
    val aiInspectState by viewModel.aiInspectState.collectAsStateWithLifecycle()
    val authState by viewModel.authUiState.collectAsStateWithLifecycle()
    val isSignedIn by viewModel.isSignedIn.collectAsStateWithLifecycle()
    val teamMembers by viewModel.teamMembers.collectAsStateWithLifecycle()
    var selectedTransaction by remember { mutableStateOf<Transaction?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val loadedPrefs = preferences
    if (loadedPrefs == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = EmeraldBright)
        }
        return
    }

    val startDestination = when {
        !loadedPrefs.privacyConsentAccepted -> Routes.PRIVACY_CONSENT
        !isSignedIn -> Routes.AUTH
        else -> Routes.HOME
    }

    val navItems = listOf(
        BottomNavItem(Routes.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
        BottomNavItem(Routes.MONEY, R.string.nav_money, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_money"),
        BottomNavItem(Routes.DEVICES, R.string.nav_devices, Icons.Rounded.Devices, Icons.Outlined.Devices, "nav_devices"),
        BottomNavItem(Routes.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings"),
    )

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showMainNav = currentRoute in navItems.map { it.route }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showMainNav && !useRail) {
                    NavigationBar(containerColor = ForestSurface) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(Routes.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes),
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag(item.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EmeraldBright,
                                    selectedTextColor = EmeraldBright,
                                    indicatorColor = EmeraldMutedContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted,
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showMainNav && useRail) {
                    NavigationRail(containerColor = ForestSurface) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(Routes.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes),
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag(item.testTag),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(Routes.PRIVACY_CONSENT) {
                        PrivacyConsentScreen(
                            onAccept = {
                                viewModel.acceptPrivacyConsent()
                                val next = if (isSignedIn) Routes.HOME else Routes.AUTH
                                navController.navigate(next) {
                                    popUpTo(Routes.PRIVACY_CONSENT) { inclusive = true }
                                }
                            },
                        )
                    }

                    composable(Routes.AUTH) {
                        LaunchedEffect(isSignedIn) {
                            if (isSignedIn) {
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.AUTH) { inclusive = true }
                                }
                            }
                        }
                        AuthScreen(
                            authState = authState,
                            isSupabaseConfigured = viewModel.isSupabaseConfigured,
                            onSignInEmail = viewModel::signInWithEmail,
                            onSignUpEmail = viewModel::signUpWithEmail,
                            onResendConfirmation = viewModel::resendConfirmationEmail,
                            onSendPhoneOtp = viewModel::sendPhoneOtp,
                            onVerifyPhoneOtp = viewModel::verifyPhoneOtp,
                        )
                    }

                    composable(Routes.HOME) {
                        HomeScreen(
                            summary = summary,
                            recentTransactions = recentTransactions,
                            onlineDevicesCount = onlineDevicesCount,
                            permissionStatus = permissionStatus,
                            lastSyncError = lastSyncError,
                            lastAiError = lastAiError,
                            onDismissAiError = viewModel::clearAiError,
                            onRetrySync = viewModel::refreshTransactions,
                            onSeeAllTransactions = { navController.navigate(Routes.MONEY) },
                            onOpenReview = { navController.navigate(Routes.REVIEW) },
                            onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) },
                            onOpenDevices = { navController.navigate(Routes.DEVICES) },
                            onSelectTransaction = {
                                viewModel.resetAiInspectState()
                                selectedTransaction = it
                            },
                        )
                    }

                    composable(Routes.MONEY) {
                        MoneyScreen(
                            summary = summary,
                            transactions = pagedTransactions,
                            filterState = filterState,
                            distinctSources = distinctSources,
                            isRefreshing = isRefreshing,
                            onRefresh = viewModel::refreshTransactions,
                            onFilterTabChange = viewModel::setMoneyFilterTab,
                            onSourceFilterChange = viewModel::setSelectedSource,
                            onSearchQueryChange = viewModel::setSearchQuery,
                            onPrevPage = viewModel::prevPage,
                            onNextPage = viewModel::nextPage,
                            onOpenReview = { navController.navigate(Routes.REVIEW) },
                            onSelectTransaction = {
                                viewModel.resetAiInspectState()
                                selectedTransaction = it
                            },
                        )
                    }

                    composable(Routes.DEVICES) {
                        DevicesScreen(
                            devices = devices,
                            onSendHeartbeat = viewModel::sendDeviceHeartbeat,
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            userContact = viewModel.currentUserContact,
                            isSignedIn = isSignedIn,
                            isSupabaseConfigured = viewModel.isSupabaseConfigured,
                            preferences = loadedPrefs,
                            permissionStatus = permissionStatus,
                            activeSourceApps = activeSourceApps,
                            teamMembers = teamMembers,
                            onToggleKeepAlive = viewModel::toggleKeepAliveService,
                            onToggleHeartbeat = viewModel::toggleHeartbeat,
                            onToggleMonitorIncomingOnly = viewModel::toggleMonitorIncomingOnly,
                            onToggleAiParser = viewModel::toggleAiParser,
                            onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) },
                            onOpenAuth = { navController.navigate(Routes.AUTH) },
                            onInviteTeamMember = viewModel::inviteTeamMember,
                            onSignOut = {
                                viewModel.signOut()
                                navController.navigate(Routes.AUTH) {
                                    popUpTo(Routes.HOME) { inclusive = true }
                                }
                            },
                        )
                    }

                    composable(Routes.REVIEW) {
                        BackHandler { navController.popBackStack() }
                        ReviewScreen(
                            reviewQueue = reviewQueue,
                            onConfirm = viewModel::confirmReviewedTransaction,
                            onIgnore = viewModel::ignoreTransaction,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(Routes.PERMISSIONS) {
                        BackHandler { navController.popBackStack() }
                        PermissionGuideScreen(
                            permissionStatus = permissionStatus,
                            onRefreshStatus = viewModel::refreshPermissionStatus,
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }

    selectedTransaction?.let { tx ->
        TransactionDetailDialog(
            transaction = tx,
            aiInspectState = aiInspectState,
            onInspectWithAi = viewModel::inspectTransactionWithAi,
            onDismiss = {
                viewModel.resetAiInspectState()
                selectedTransaction = null
            },
            onSave = viewModel::confirmReviewedTransaction,
            onIgnore = viewModel::ignoreTransaction,
        )
    }
}
