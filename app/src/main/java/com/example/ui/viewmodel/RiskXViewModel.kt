package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.RiskXWorkspaceStore
import com.example.data.remote.FxSnapshotState
import com.example.data.remote.LiveFxService
import com.example.data.remote.UserProfileDoc
import com.example.domain.engine.InstrumentCatalog
import com.example.domain.engine.PropChallengeEvaluation
import com.example.domain.engine.PropFirmAndAnalyticsEngine
import com.example.domain.engine.TradingPerformanceMetrics
import com.example.domain.model.AccountSummaryDomain
import com.example.domain.model.InstrumentSpec
import com.example.domain.model.PropChallengeDomain
import com.example.domain.model.TradeRecordDomain
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DashboardAggregate(
    val selectedAccountId: String?,
    val accounts: List<AccountSummaryDomain>,
    val filteredTrades: List<TradeRecordDomain>,
    val totalBalance: Double,
    val totalEquity: Double,
    val usedMargin: Double,
    val availableMargin: Double,
    val totalOpenRisk: Double,
    val performance: TradingPerformanceMetrics,
    val propEvaluations: List<PropChallengeEvaluation>,
    val hasDemoData: Boolean,
    val primaryCurrency: String,
)

class RiskXViewModel(
    private val repository: RiskXWorkspaceStore,
    private val fxService: LiveFxService,
    private val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String?,
    private val seedDemoOnInit: Boolean,
) : ViewModel() {

    private val _selectedAccountId = MutableStateFlow<String?>(null)
    val selectedAccountId: StateFlow<String?> = _selectedAccountId.asStateFlow()

    private val _fxState = MutableStateFlow<FxSnapshotState>(FxSnapshotState.Idle)
    val fxState: StateFlow<FxSnapshotState> = _fxState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val profileState: StateFlow<UiState<UserProfileDoc>> = repository.observeProfile(currentUserId)
        .map<UserProfileDoc?, UiState<UserProfileDoc>> { doc ->
            UiState.Success(
                doc ?: UserProfileDoc(
                    userId = currentUserId,
                    displayName = userDisplayName,
                    email = userEmail,
                    timezoneId = ZoneId.systemDefault().id,
                )
            )
        }
        .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load profile"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val accountsState: StateFlow<UiState<List<AccountSummaryDomain>>> = repository.observeAccounts(currentUserId)
        .map<List<AccountSummaryDomain>, UiState<List<AccountSummaryDomain>>> { UiState.Success(it) }
        .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load accounts"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val tradesState: StateFlow<UiState<List<TradeRecordDomain>>> = repository.observeTrades(currentUserId)
        .map<List<TradeRecordDomain>, UiState<List<TradeRecordDomain>>> { UiState.Success(it) }
        .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load trades"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val customSpecsState: StateFlow<UiState<List<InstrumentSpec>>> = repository.observeInstrumentSpecs(currentUserId)
        .map<List<InstrumentSpec>, UiState<List<InstrumentSpec>>> { UiState.Success(it) }
        .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load broker specs"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val challengesState: StateFlow<UiState<List<PropChallengeDomain>>> = repository.observePropChallenges(currentUserId)
        .map<List<PropChallengeDomain>, UiState<List<PropChallengeDomain>>> { UiState.Success(it) }
        .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load prop challenges"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allInstruments: StateFlow<List<InstrumentSpec>> = customSpecsState
        .map { state ->
            val custom = (state as? UiState.Success)?.data ?: emptyList()
            val merged = InstrumentCatalog.defaultInstruments.toMutableList()
            custom.forEach { c ->
                val idx = merged.indexOfFirst { it.symbol.equals(c.symbol, ignoreCase = true) }
                if (idx >= 0) merged[idx] = c else merged.add(c)
            }
            merged
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), InstrumentCatalog.defaultInstruments)

    val dashboardAggregate: StateFlow<DashboardAggregate> = combine(
        _selectedAccountId,
        accountsState,
        tradesState,
        challengesState,
        profileState,
    ) { selId, accUi, trdUi, chgUi, profUi ->
        val accounts = (accUi as? UiState.Success)?.data ?: emptyList()
        val trades = (trdUi as? UiState.Success)?.data ?: emptyList()
        val challenges = (chgUi as? UiState.Success)?.data ?: emptyList()
        val profile = (profUi as? UiState.Success)?.data

        val activeAccounts = if (selId == null) accounts else accounts.filter { it.id == selId }
        val filteredTrades = if (selId == null) trades else trades.filter { it.accountId == selId }
        val startingBal = activeAccounts.sumOf { it.startingBalance }.takeIf { it > 0.0 } ?: 10_000.0
        val totalBal = activeAccounts.sumOf { it.currentBalance }
        val totalEq = activeAccounts.sumOf { it.currentEquity }
        val usedMargin = activeAccounts.sumOf { it.usedMargin }
        val availMargin = (totalEq - usedMargin).coerceAtLeast(0.0)
        val openRisk = activeAccounts.sumOf { it.openRiskAmount }

        val perf = PropFirmAndAnalyticsEngine.evaluatePerformance(
            trades = filteredTrades,
            startingBalance = startingBal,
        )
        val evals = challenges.map { ch ->
            val linked = accounts.firstOrNull { it.id == ch.accountId }
            PropFirmAndAnalyticsEngine.evaluatePropChallenge(ch, linked)
        }
        val hasDemo = accounts.any { it.demoData } || trades.any { it.demoData } || challenges.any { it.demoData }
        val currency = activeAccounts.firstOrNull()?.currency ?: profile?.defaultCurrency ?: "USD"

        DashboardAggregate(
            selectedAccountId = selId,
            accounts = accounts,
            filteredTrades = filteredTrades,
            totalBalance = totalBal,
            totalEquity = totalEq,
            usedMargin = usedMargin,
            availableMargin = availMargin,
            totalOpenRisk = openRisk,
            performance = perf,
            propEvaluations = evals,
            hasDemoData = hasDemo,
            primaryCurrency = currency,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = DashboardAggregate(
            selectedAccountId = null,
            accounts = emptyList(),
            filteredTrades = emptyList(),
            totalBalance = 0.0,
            totalEquity = 0.0,
            usedMargin = 0.0,
            availableMargin = 0.0,
            totalOpenRisk = 0.0,
            performance = PropFirmAndAnalyticsEngine.evaluatePerformance(emptyList(), 10_000.0),
            propEvaluations = emptyList(),
            hasDemoData = false,
            primaryCurrency = "USD",
        ),
    )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                displayName = userDisplayName,
                email = userEmail,
                onboardingCompleted = true,
                seedDemo = seedDemoOnInit,
            )
        }
        refreshLiveFxRates("USD")
    }

    fun selectAccount(accountId: String?) {
        _selectedAccountId.value = accountId
    }

    fun refreshLiveFxRates(baseCurrency: String) {
        viewModelScope.launch {
            _fxState.value = FxSnapshotState.Loading
            _fxState.value = fxService.fetchRates(baseCurrency)
        }
    }

    fun saveAccount(account: AccountSummaryDomain) {
        viewModelScope.launch {
            repository.saveAccount(account)
                .onSuccess { _events.tryEmit("Account saved.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save account.") }
        }
    }

    fun deleteAccount(accountId: String) {
        viewModelScope.launch {
            if (_selectedAccountId.value == accountId) _selectedAccountId.value = null
            repository.deleteAccount(accountId)
                .onSuccess { _events.tryEmit("Account deleted.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to delete account.") }
        }
    }

    fun saveTrade(trade: TradeRecordDomain) {
        viewModelScope.launch {
            repository.saveTrade(trade)
                .onSuccess { _events.tryEmit("Trade recorded in journal.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save trade.") }
        }
    }

    fun deleteTrade(tradeId: String) {
        viewModelScope.launch {
            repository.deleteTrade(tradeId)
                .onSuccess { _events.tryEmit("Trade removed.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to delete trade.") }
        }
    }

    fun savePropChallenge(challenge: PropChallengeDomain) {
        viewModelScope.launch {
            repository.savePropChallenge(challenge)
                .onSuccess { _events.tryEmit("Prop firm challenge saved.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save challenge.") }
        }
    }

    fun deletePropChallenge(challengeId: String) {
        viewModelScope.launch {
            repository.deletePropChallenge(challengeId)
                .onSuccess { _events.tryEmit("Prop challenge removed.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to delete challenge.") }
        }
    }

    fun saveCustomInstrumentSpec(brokerName: String, spec: InstrumentSpec) {
        viewModelScope.launch {
            repository.saveInstrumentSpec(brokerName, spec)
                .onSuccess { _events.tryEmit("Broker spec for ${spec.symbol} saved.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save specification.") }
        }
    }

    fun updatePreferences(
        darkTheme: Boolean,
        defaultCurrency: String,
        timezoneId: String,
        dailyWarningPercent: Double,
        overallWarningPercent: Double,
        journalReminderEnabled: Boolean,
    ) {
        viewModelScope.launch {
            repository.updateUserPreferences(
                darkTheme = darkTheme,
                defaultCurrency = defaultCurrency,
                timezoneId = timezoneId,
                dailyWarningPercent = dailyWarningPercent,
                overallWarningPercent = overallWarningPercent,
                journalReminderEnabled = journalReminderEnabled,
            ).onSuccess {
                _events.tryEmit("Preferences updated.")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Failed to save preferences.")
            }
        }
    }

    fun seedDemoData() {
        viewModelScope.launch {
            repository.seedDemoWorkspace()
                .onSuccess { _events.tryEmit("Sample demo portfolio loaded.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to load demo data.") }
        }
    }

    fun clearDemoData() {
        viewModelScope.launch {
            repository.clearDemoWorkspace()
                .onSuccess { _events.tryEmit("Demo data cleared.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to clear demo data.") }
        }
    }

    private fun unwrapFirestoreMessage(error: Throwable, fallback: String): String {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w("RiskXVM", fallback, root)
        return root.message ?: fallback
    }
}
