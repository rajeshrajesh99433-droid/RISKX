package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.LocalGuestRepository
import com.example.data.local.OnboardingPreferences
import com.example.data.remote.LiveFxService
import com.example.data.remote.RiskXRepository
import com.example.data.remote.UserProfileDoc
import com.example.domain.engine.InstrumentCatalog
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.OnboardingScreen
import com.example.ui.auth.RiskXEmblem
import com.example.ui.auth.RiskXSplashScreen
import com.example.ui.components.ErrorBanner
import com.example.ui.screens.AccountsAndSettingsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.PropFirmScreen
import com.example.ui.screens.TradingJournalScreen
import com.example.ui.screens.calculators.AdvancedPositionCalculatorScreen
import com.example.ui.screens.calculators.CalculatorHubScreen
import com.example.ui.screens.calculators.CalculatorRoutes
import com.example.ui.screens.calculators.CompoundingCalculatorScreen
import com.example.ui.screens.calculators.CurrencyConverterScreen
import com.example.ui.screens.calculators.DrawdownCalculatorScreen
import com.example.ui.screens.calculators.LotSizeCalculatorScreen
import com.example.ui.screens.calculators.MarginLeverageCalculatorScreen
import com.example.ui.screens.calculators.PipCalculatorScreen
import com.example.ui.screens.calculators.ProfitLossCalculatorScreen
import com.example.ui.screens.calculators.RiskPercentageCalculatorScreen
import com.example.ui.screens.calculators.RiskRewardCalculatorScreen
import com.example.ui.screens.calculators.SpreadCommissionCalculatorScreen
import com.example.ui.screens.calculators.SwapCalculatorScreen
import com.example.ui.screens.calculators.TradingPerformanceCalculatorScreen
import com.example.ui.screens.calculators.TradingSessionCalculatorScreen
import com.example.ui.screens.calculators.XauUsdGoldCalculatorScreen
import com.example.ui.theme.RiskXTheme
import com.example.ui.viewmodel.RiskXViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import java.time.ZoneId

enum class RiskXTab(
    val labelRes: Int,
    val icon: ImageVector,
) {
    DASHBOARD(R.string.nav_dashboard, Icons.Filled.Dashboard),
    CALCULATORS(R.string.nav_calculators, Icons.Filled.Calculate),
    JOURNAL(R.string.nav_journal, Icons.Filled.Book),
    PROP_FIRM(R.string.nav_prop, Icons.Filled.Shield),
    ACCOUNTS(R.string.nav_settings, Icons.Filled.AccountBalanceWallet),
}

private fun FirebaseAuth.authUserFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val onboardingPrefs = remember(context) { OnboardingPreferences(context.applicationContext) }
            val onboardingState by onboardingPrefs.state.collectAsStateWithLifecycle(initialValue = null)
            val currentUser by remember { Firebase.auth.authUserFlow() }.collectAsStateWithLifecycle(
                initialValue = Firebase.auth.currentUser
            )

            var showSplash by rememberSaveable { mutableStateOf(true) }
            var replayOnboarding by rememberSaveable { mutableStateOf(false) }
            var showSignInOverlay by rememberSaveable { mutableStateOf(false) }

            when {
                showSplash -> {
                    RiskXTheme(darkTheme = true) {
                        RiskXSplashScreen(onFinished = { showSplash = false })
                    }
                }
                onboardingState == null -> {
                    RiskXTheme(darkTheme = true) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(RiskXTheme.colors.background),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = RiskXTheme.colors.electricBlue)
                        }
                    }
                }
                !onboardingState!!.onboardingCompleted || replayOnboarding -> {
                    RiskXTheme(darkTheme = true) {
                        OnboardingScreen(
                            initialDemoEnabled = onboardingState!!.wantDemoDataOnFirstSignIn,
                            onFinish = { includeDemo ->
                                scope.launch {
                                    onboardingPrefs.completeOnboarding(includeDemo)
                                    replayOnboarding = false
                                }
                            },
                        )
                    }
                }
                showSignInOverlay && currentUser == null -> {
                    RiskXTheme(darkTheme = true) {
                        BackHandler { showSignInOverlay = false }
                        AuthScreen(
                            onAuthSuccess = { showSignInOverlay = false },
                            onReplayOnboarding = {
                                showSignInOverlay = false
                                replayOnboarding = true
                            },
                            onSkipLogin = { showSignInOverlay = false },
                        )
                    }
                }
                else -> {
                    val activeUser = currentUser
                    val workspaceKey = activeUser?.uid ?: "guest_local"
                    key(workspaceKey) {
                        RiskXWorkspaceShell(
                            user = activeUser,
                            seedDemoOnInit = onboardingState!!.wantDemoDataOnFirstSignIn,
                            onRequestSignIn = { showSignInOverlay = true },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RiskXWorkspaceShell(
    user: FirebaseUser?,
    seedDemoOnInit: Boolean,
    onRequestSignIn: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val isGuestMode = user == null
    val workspaceKey = user?.uid ?: "guest_local"

    val viewModel: RiskXViewModel = viewModel(
        key = "riskx_$workspaceKey",
        factory = remember(workspaceKey, seedDemoOnInit) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val store = if (user != null) {
                        val databaseId = context.getString(R.string.firestore_database_id)
                        val firestore = FirebaseFirestore.getInstance(databaseId)
                        RiskXRepository(db = firestore, auth = Firebase.auth)
                    } else {
                        LocalGuestRepository(context.applicationContext)
                    }
                    val fxService = LiveFxService()
                    return RiskXViewModel(
                        repository = store,
                        fxService = fxService,
                        currentUserId = workspaceKey,
                        userDisplayName = user?.displayName ?: "Local Trader",
                        userEmail = user?.email,
                        seedDemoOnInit = seedDemoOnInit,
                    ) as T
                }
            }
        },
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val accountsState by viewModel.accountsState.collectAsStateWithLifecycle()
    val tradesState by viewModel.tradesState.collectAsStateWithLifecycle()
    val challengesState by viewModel.challengesState.collectAsStateWithLifecycle()
    val allInstruments by viewModel.allInstruments.collectAsStateWithLifecycle()
    val aggregate by viewModel.dashboardAggregate.collectAsStateWithLifecycle()
    val fxState by viewModel.fxState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val resolvedProfile = (profileState as? UiState.Success)?.data ?: UserProfileDoc(
        userId = workspaceKey,
        displayName = user?.displayName ?: "Local Trader",
        email = user?.email,
        timezoneId = ZoneId.systemDefault().id,
    )

    RiskXTheme(darkTheme = resolvedProfile.darkTheme) {
        val colors = RiskXTheme.colors
        var selectedTab by rememberSaveable { mutableStateOf(RiskXTab.DASHBOARD) }
        var activeCalculatorRoute by rememberSaveable { mutableStateOf<String?>(null) }

        if (selectedTab == RiskXTab.CALCULATORS && activeCalculatorRoute != null) {
            BackHandler { activeCalculatorRoute = null }
        } else if (selectedTab != RiskXTab.DASHBOARD) {
            BackHandler { selectedTab = RiskXTab.DASHBOARD }
        }

        val activeAccount = remember(aggregate) {
            aggregate.accounts.firstOrNull { it.id == aggregate.selectedAccountId }
                ?: aggregate.accounts.firstOrNull()
        }
        val activeBalance = (activeAccount?.currentBalance ?: aggregate.totalBalance)
            .takeIf { it > 0.0 } ?: 10_000.0
        val activeCurrency = activeAccount?.currency ?: aggregate.primaryCurrency
        val activeLeverage = activeAccount?.leverage ?: 100
        val totalStartingBalance = aggregate.accounts.sumOf { it.startingBalance }
            .takeIf { it > 0.0 } ?: 10_000.0
        val allTrades = (tradesState as? UiState.Success)?.data ?: emptyList()
        val allChallenges = (challengesState as? UiState.Success)?.data ?: emptyList()

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
        ) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = colors.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = colors.secondaryBackground,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            RiskXTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab != RiskXTab.CALCULATORS) {
                                            activeCalculatorRoute = null
                                        }
                                        selectedTab = tab
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = colors.electricBlue,
                                        selectedTextColor = colors.electricBlue,
                                        indicatorColor = colors.primaryBlue.copy(alpha = 0.16f),
                                        unselectedIconColor = colors.textSecondary,
                                        unselectedTextColor = colors.textSecondary,
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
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
                    if (useRail) {
                        NavigationRail(
                            containerColor = colors.secondaryBackground,
                            modifier = Modifier.fillMaxHeight(),
                            header = {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 12.dp),
                                ) {
                                    RiskXEmblem(modifier = Modifier.size(32.dp))
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "RISKX",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.electricBlue,
                                    )
                                }
                            },
                        ) {
                            RiskXTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab != RiskXTab.CALCULATORS) {
                                            activeCalculatorRoute = null
                                        }
                                        selectedTab = tab
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            maxLines = 1,
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = colors.electricBlue,
                                        selectedTextColor = colors.electricBlue,
                                        indicatorColor = colors.primaryBlue.copy(alpha = 0.16f),
                                        unselectedIconColor = colors.textSecondary,
                                        unselectedTextColor = colors.textSecondary,
                                    ),
                                    modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 1080.dp),
                        ) {
                            if (!useRail && activeCalculatorRoute == null) {
                                Surface(
                                    color = colors.secondaryBackground,
                                    border = BorderStroke(1.dp, colors.borderSubtle),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            RiskXEmblem(modifier = Modifier.size(26.dp))
                                            Spacer(Modifier.size(8.dp))
                                            Text(
                                                text = "RISKX",
                                                style = MaterialTheme.typography.titleLarge,
                                                color = colors.textPrimary,
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (isGuestMode) {
                                                Surface(
                                                    onClick = onRequestSignIn,
                                                    color = colors.cardBackground,
                                                    border = BorderStroke(1.dp, colors.borderSubtle),
                                                    shape = RoundedCornerShape(50),
                                                    modifier = Modifier.testTag("header_sign_in_chip"),
                                                ) {
                                                    Text(
                                                        text = "Local • Sign In",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.textSecondary,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    )
                                                }
                                            }
                                            Surface(
                                                color = colors.primaryBlue.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(50),
                                            ) {
                                                Text(
                                                    text = activeAccount?.name ?: "All Accounts",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.electricBlue,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            val syncError = (accountsState as? UiState.Error)?.message
                                ?: (tradesState as? UiState.Error)?.message
                                ?: (challengesState as? UiState.Error)?.message
                            if (syncError != null) {
                                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                    ErrorBanner(syncError)
                                }
                            }

                            when (selectedTab) {
                                RiskXTab.DASHBOARD -> {
                                    val isInitialLoading = accountsState is UiState.Loading &&
                                        tradesState is UiState.Loading &&
                                        aggregate.accounts.isEmpty()
                                    if (isInitialLoading) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(color = colors.electricBlue)
                                        }
                                    } else {
                                        DashboardScreen(
                                            aggregate = aggregate,
                                            onSelectAccount = viewModel::selectAccount,
                                            onOpenCalculator = { route ->
                                                selectedTab = RiskXTab.CALCULATORS
                                                activeCalculatorRoute = route
                                            },
                                            onOpenAccounts = { selectedTab = RiskXTab.ACCOUNTS },
                                            onOpenPropFirm = { selectedTab = RiskXTab.PROP_FIRM },
                                            onSeedDemo = viewModel::seedDemoData,
                                            onClearDemo = viewModel::clearDemoData,
                                        )
                                    }
                                }

                                RiskXTab.CALCULATORS -> {
                                    when (activeCalculatorRoute) {
                                        null -> CalculatorHubScreen(
                                            onOpenCalculator = { activeCalculatorRoute = it },
                                        )
                                        CalculatorRoutes.RISK_PERCENT -> RiskPercentageCalculatorScreen(
                                            defaultBalance = activeBalance,
                                            defaultCurrency = activeCurrency,
                                            onBack = { activeCalculatorRoute = null },
                                        )
                                        CalculatorRoutes.LOT_SIZE -> LotSizeCalculatorScreen(
                                            instruments = allInstruments,
                                            defaultBalance = activeBalance,
                                            defaultCurrency = activeCurrency,
                                            defaultLeverage = activeLeverage,
                                            fxState = fxState,
                                            onBack = { activeCalculatorRoute = null },
                                        )
                                        CalculatorRoutes.XAUUSD -> {
                                            val goldSpec = allInstruments.firstOrNull {
                                                it.symbol.equals("XAUUSD", ignoreCase = true)
                                            } ?: InstrumentCatalog.defaultInstruments.first { it.symbol == "XAUUSD" }
                                            XauUsdGoldCalculatorScreen(
                                                goldSpec = goldSpec,
                                                defaultBalance = activeBalance,
                                                defaultCurrency = activeCurrency,
                                                fxState = fxState,
                                                onBack = { activeCalculatorRoute = null },
                                            )
                                        }
                                        CalculatorRoutes.PIP -> PipCalculatorScreen(
                                            instruments = allInstruments,
                                            defaultCurrency = activeCurrency,
                                            fxState = fxState,
                                            onBack = { activeCalculatorRoute = null },
                                        )
                                        CalculatorRoutes.PROFIT_LOSS -> ProfitLossCalculatorScreen(
                                            instruments = allInstruments,
                                            defaultBalance = activeBalance,
                                            defaultCurrency = activeCurrency,
                                            fxState = fxState,
                                            onBack = { activeCalculatorRoute = null },
                                        )
                                        CalculatorRoutes.RISK_REWARD -> RiskRewardCalculatorScreen(
                                            defaultBalance = activeBalance,
                                            defaultCurrency = activeCurrency,
                                            onBack = { activeCalculatorRoute = null },
                                        )
                                        CalculatorRoutes.DRAWDOWN -> DrawdownCalculatorScreen(
                                            defaultBalance = activeBalance,
                                            defaultCurrency = activeCurrency,
                                            onBack = { activeCalculatorRoute = null },
                                        )
                                        CalculatorRoutes.MARGIN -> MarginLeverageCalculatorScreen(
                                            instruments = allInstruments,
                                            defaultBalance = activeBalance,
                                            defaultCurrency = activeCurrency,
                                            defaultLeverage = activeLeverage,
                                            fxState = fxState,
                                            onBack = { activeCalculatorRoute = null },
                                        )
                                        CalculatorRoutes.SPREAD_COMMISSION -> SpreadCommissionCalculatorScreen(
                                            instruments = allInstruments,
                                            defaultCurrency = activeCurrency,
                                            fxState = fxState,
                                            onBack = { activeCalculatorRoute = null },
                                        )
                                        CalculatorRoutes.SWAP -> SwapCalculatorScreen(
                                            instruments = allInstruments,
                                            defaultCurrency = activeCurrency,
                                            fxState = fxState,
                                            onBack = { activeCalculatorRoute = null },
                                        )
                                        CalculatorRoutes.COMPOUNDING -> CompoundingCalculatorScreen(
                                            defaultBalance = activeBalance,
                                            defaultCurrency = activeCurrency,
                                            onBack = { activeCalculatorRoute = null },
                                        )
                                        CalculatorRoutes.PERFORMANCE -> TradingPerformanceCalculatorScreen(
                                            trades = allTrades,
                                            startingBalance = totalStartingBalance,
                                            defaultCurrency = activeCurrency,
                                            onBack = { activeCalculatorRoute = null },
                                        )
                                        CalculatorRoutes.ADVANCED_POSITION -> AdvancedPositionCalculatorScreen(
                                            instruments = allInstruments,
                                            defaultCurrency = activeCurrency,
                                            fxState = fxState,
                                            onBack = { activeCalculatorRoute = null },
                                        )
                                        CalculatorRoutes.CURRENCY_CONVERTER -> CurrencyConverterScreen(
                                            fxState = fxState,
                                            onRefreshFx = viewModel::refreshLiveFxRates,
                                            onBack = { activeCalculatorRoute = null },
                                        )
                                        CalculatorRoutes.SESSIONS -> TradingSessionCalculatorScreen(
                                            defaultTimezoneId = resolvedProfile.timezoneId,
                                            onBack = { activeCalculatorRoute = null },
                                        )
                                        else -> {
                                            activeCalculatorRoute = null
                                        }
                                    }
                                }

                                RiskXTab.JOURNAL -> TradingJournalScreen(
                                    trades = allTrades,
                                    accounts = aggregate.accounts,
                                    currency = activeCurrency,
                                    onSaveTrade = viewModel::saveTrade,
                                    onDeleteTrade = viewModel::deleteTrade,
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                )

                                RiskXTab.PROP_FIRM -> PropFirmScreen(
                                    challenges = allChallenges,
                                    accounts = aggregate.accounts,
                                    currency = activeCurrency,
                                    onSaveChallenge = viewModel::savePropChallenge,
                                    onDeleteChallenge = viewModel::deletePropChallenge,
                                )

                                RiskXTab.ACCOUNTS -> AccountsAndSettingsScreen(
                                    isGuestMode = isGuestMode,
                                    profile = resolvedProfile,
                                    accounts = aggregate.accounts,
                                    instruments = allInstruments,
                                    onSaveAccount = viewModel::saveAccount,
                                    onDeleteAccount = viewModel::deleteAccount,
                                    onSaveInstrumentSpec = viewModel::saveCustomInstrumentSpec,
                                    onUpdatePreferences = viewModel::updatePreferences,
                                    onSeedDemo = viewModel::seedDemoData,
                                    onClearDemo = viewModel::clearDemoData,
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
