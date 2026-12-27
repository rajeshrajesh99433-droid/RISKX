package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.RiskXWorkspaceStore
import com.example.data.remote.UserProfileDoc
import com.example.domain.model.AccountSummaryDomain
import com.example.domain.model.AccountType
import com.example.domain.model.AssetClass
import com.example.domain.model.DrawdownBasis
import com.example.domain.model.DrawdownMode
import com.example.domain.model.InstrumentSpec
import com.example.domain.model.MarginCalculationMethod
import com.example.domain.model.PropChallengeDomain
import com.example.domain.model.TradeDirection
import com.example.domain.model.TradeRecordDomain
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.ZoneId
import java.util.UUID

private val Context.guestWorkspaceDataStore by preferencesDataStore(name = "riskx_guest_workspace")

@JsonClass(generateAdapter = true)
data class GuestProfileDto(
    val displayName: String = "Local Trader",
    val darkTheme: Boolean = true,
    val defaultCurrency: String = "USD",
    val timezoneId: String = "UTC",
    val dailyWarningPercent: Double = 75.0,
    val overallWarningPercent: Double = 75.0,
    val journalReminderEnabled: Boolean = false,
    val onboardingCompleted: Boolean = true,
    val demoSeeded: Boolean = false,
) {
    fun toUserProfileDoc(): UserProfileDoc = UserProfileDoc(
        id = "guest",
        userId = "guest",
        displayName = displayName,
        email = "Local Device Mode (Not Signed In)",
        darkTheme = darkTheme,
        defaultCurrency = defaultCurrency,
        timezoneId = timezoneId,
        dailyWarningPercent = dailyWarningPercent,
        overallWarningPercent = overallWarningPercent,
        journalReminderEnabled = journalReminderEnabled,
        onboardingCompleted = onboardingCompleted,
        demoSeeded = demoSeeded,
    )
}

@JsonClass(generateAdapter = true)
data class GuestAccountDto(
    val id: String,
    val name: String,
    val brokerName: String,
    val type: String,
    val currency: String,
    val startingBalance: Double,
    val currentBalance: Double,
    val currentEquity: Double,
    val usedMargin: Double,
    val openRiskAmount: Double,
    val leverage: Int,
    val defaultRiskPercent: Double,
    val demoData: Boolean,
) {
    fun toDomain() = AccountSummaryDomain(
        id = id,
        name = name,
        brokerName = brokerName,
        type = AccountType.safeFrom(type),
        currency = currency,
        startingBalance = startingBalance,
        currentBalance = currentBalance,
        currentEquity = currentEquity,
        usedMargin = usedMargin,
        openRiskAmount = openRiskAmount,
        leverage = leverage,
        defaultRiskPercent = defaultRiskPercent,
        demoData = demoData,
    )

    companion object {
        fun fromDomain(id: String, d: AccountSummaryDomain) = GuestAccountDto(
            id = id,
            name = d.name,
            brokerName = d.brokerName,
            type = d.type.name,
            currency = d.currency,
            startingBalance = d.startingBalance,
            currentBalance = d.currentBalance,
            currentEquity = d.currentEquity,
            usedMargin = d.usedMargin,
            openRiskAmount = d.openRiskAmount,
            leverage = d.leverage,
            defaultRiskPercent = d.defaultRiskPercent,
            demoData = d.demoData,
        )
    }
}

@JsonClass(generateAdapter = true)
data class GuestInstrumentDto(
    val id: String,
    val symbol: String,
    val displayName: String,
    val assetClass: String,
    val baseCurrency: String,
    val quoteCurrency: String,
    val contractSize: Double,
    val tickSize: Double,
    val tickValue: Double,
    val pipSize: Double,
    val minLot: Double,
    val maxLot: Double,
    val lotStep: Double,
    val marginMethod: String,
    val fixedMarginPerLot: Double,
    val marginPercent: Double,
    val commissionPerLotRoundTurn: Double,
    val defaultSpreadPips: Double,
) {
    fun toDomain() = InstrumentSpec(
        id = id,
        symbol = symbol,
        displayName = displayName,
        assetClass = AssetClass.safeFrom(assetClass),
        baseCurrency = baseCurrency,
        quoteCurrency = quoteCurrency,
        contractSize = contractSize,
        tickSize = tickSize,
        tickValue = tickValue,
        pipSize = pipSize,
        minLot = minLot,
        maxLot = maxLot,
        lotStep = lotStep,
        marginMethod = MarginCalculationMethod.safeFrom(marginMethod),
        fixedMarginPerLot = fixedMarginPerLot,
        marginPercent = marginPercent,
        commissionPerLotRoundTurn = commissionPerLotRoundTurn,
        defaultSpreadPips = defaultSpreadPips,
    )

    companion object {
        fun fromDomain(id: String, d: InstrumentSpec) = GuestInstrumentDto(
            id = id,
            symbol = d.symbol,
            displayName = d.displayName,
            assetClass = d.assetClass.name,
            baseCurrency = d.baseCurrency,
            quoteCurrency = d.quoteCurrency,
            contractSize = d.contractSize,
            tickSize = d.tickSize,
            tickValue = d.tickValue,
            pipSize = d.pipSize,
            minLot = d.minLot,
            maxLot = d.maxLot,
            lotStep = d.lotStep,
            marginMethod = d.marginMethod.name,
            fixedMarginPerLot = d.fixedMarginPerLot,
            marginPercent = d.marginPercent,
            commissionPerLotRoundTurn = d.commissionPerLotRoundTurn,
            defaultSpreadPips = d.defaultSpreadPips,
        )
    }
}

@JsonClass(generateAdapter = true)
data class GuestTradeDto(
    val id: String,
    val accountId: String,
    val symbol: String,
    val direction: String,
    val entryPrice: Double,
    val stopLoss: Double,
    val takeProfit: Double,
    val exitPrice: Double,
    val lotSize: Double,
    val riskPercent: Double,
    val riskAmount: Double,
    val profitLoss: Double,
    val rrRatio: Double,
    val openedAtMillis: Long,
    val closedAtMillis: Long,
    val sessionName: String,
    val strategy: String,
    val notes: String,
    val screenshotUri: String? = null,
    val demoData: Boolean = false,
) {
    fun toDomain() = TradeRecordDomain(
        id = id,
        accountId = accountId,
        symbol = symbol,
        direction = TradeDirection.safeFrom(direction),
        entryPrice = entryPrice,
        stopLoss = stopLoss,
        takeProfit = takeProfit,
        exitPrice = exitPrice,
        lotSize = lotSize,
        riskPercent = riskPercent,
        riskAmount = riskAmount,
        profitLoss = profitLoss,
        rrRatio = rrRatio,
        openedAtMillis = openedAtMillis,
        closedAtMillis = closedAtMillis,
        sessionName = sessionName,
        strategy = strategy,
        notes = notes,
        screenshotUri = screenshotUri,
        demoData = demoData,
    )

    companion object {
        fun fromDomain(id: String, d: TradeRecordDomain) = GuestTradeDto(
            id = id,
            accountId = d.accountId,
            symbol = d.symbol,
            direction = d.direction.name,
            entryPrice = d.entryPrice,
            stopLoss = d.stopLoss,
            takeProfit = d.takeProfit,
            exitPrice = d.exitPrice,
            lotSize = d.lotSize,
            riskPercent = d.riskPercent,
            riskAmount = d.riskAmount,
            profitLoss = d.profitLoss,
            rrRatio = d.rrRatio,
            openedAtMillis = d.openedAtMillis,
            closedAtMillis = d.closedAtMillis,
            sessionName = d.sessionName,
            strategy = d.strategy,
            notes = d.notes,
            screenshotUri = d.screenshotUri,
            demoData = d.demoData,
        )
    }
}

@JsonClass(generateAdapter = true)
data class GuestChallengeDto(
    val id: String,
    val accountId: String,
    val firmName: String,
    val challengeType: String,
    val startingBalance: Double,
    val profitTargetPercent: Double,
    val dailyLossLimitPercent: Double,
    val maxOverallLossPercent: Double,
    val minimumTradingDays: Int,
    val resetTimeHourUtc: Int,
    val timezoneId: String,
    val drawdownMode: String,
    val drawdownBasis: String,
    val currentBalance: Double,
    val currentEquity: Double,
    val dayStartBalance: Double,
    val highWaterMark: Double,
    val tradingDaysCompleted: Int,
    val demoData: Boolean,
) {
    fun toDomain() = PropChallengeDomain(
        id = id,
        accountId = accountId,
        firmName = firmName,
        challengeType = challengeType,
        startingBalance = startingBalance,
        profitTargetPercent = profitTargetPercent,
        dailyLossLimitPercent = dailyLossLimitPercent,
        maxOverallLossPercent = maxOverallLossPercent,
        minimumTradingDays = minimumTradingDays,
        resetTimeHourUtc = resetTimeHourUtc,
        timezoneId = timezoneId,
        drawdownMode = DrawdownMode.safeFrom(drawdownMode),
        drawdownBasis = DrawdownBasis.safeFrom(drawdownBasis),
        currentBalance = currentBalance,
        currentEquity = currentEquity,
        dayStartBalance = dayStartBalance,
        highWaterMark = highWaterMark,
        tradingDaysCompleted = tradingDaysCompleted,
        demoData = demoData,
    )

    companion object {
        fun fromDomain(id: String, d: PropChallengeDomain) = GuestChallengeDto(
            id = id,
            accountId = d.accountId,
            firmName = d.firmName,
            challengeType = d.challengeType,
            startingBalance = d.startingBalance,
            profitTargetPercent = d.profitTargetPercent,
            dailyLossLimitPercent = d.dailyLossLimitPercent,
            maxOverallLossPercent = d.maxOverallLossPercent,
            minimumTradingDays = d.minimumTradingDays,
            resetTimeHourUtc = d.resetTimeHourUtc,
            timezoneId = d.timezoneId,
            drawdownMode = d.drawdownMode.name,
            drawdownBasis = d.drawdownBasis.name,
            currentBalance = d.currentBalance,
            currentEquity = d.currentEquity,
            dayStartBalance = d.dayStartBalance,
            highWaterMark = d.highWaterMark,
            tradingDaysCompleted = d.tradingDaysCompleted,
            demoData = d.demoData,
        )
    }
}

@JsonClass(generateAdapter = true)
data class GuestWorkspaceSnapshot(
    val initialized: Boolean = false,
    val profile: GuestProfileDto = GuestProfileDto(timezoneId = ZoneId.systemDefault().id),
    val accounts: List<GuestAccountDto> = emptyList(),
    val customSpecs: List<GuestInstrumentDto> = emptyList(),
    val trades: List<GuestTradeDto> = emptyList(),
    val challenges: List<GuestChallengeDto> = emptyList(),
)

/**
 * Local-only DataStore workspace used when the user skips Google Sign-In.
 * Never touches FirebaseFirestore or network auth endpoints.
 */
class LocalGuestRepository(private val context: Context) : RiskXWorkspaceStore {

    private val snapshotKey = stringPreferencesKey("guest_workspace_json")
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val adapter = moshi.adapter(GuestWorkspaceSnapshot::class.java)

    private val snapshotFlow: Flow<GuestWorkspaceSnapshot> = context.guestWorkspaceDataStore.data.map { prefs ->
        val raw = prefs[snapshotKey]
        if (raw.isNullOrBlank()) {
            GuestWorkspaceSnapshot()
        } else {
            runCatching { adapter.fromJson(raw) }.getOrNull() ?: GuestWorkspaceSnapshot()
        }
    }

    private suspend fun updateSnapshot(transform: (GuestWorkspaceSnapshot) -> GuestWorkspaceSnapshot): Result<Unit> =
        runCatching {
            context.guestWorkspaceDataStore.edit { prefs ->
                val current = prefs[snapshotKey]
                    ?.takeIf { it.isNotBlank() }
                    ?.let { runCatching { adapter.fromJson(it) }.getOrNull() }
                    ?: GuestWorkspaceSnapshot()
                prefs[snapshotKey] = adapter.toJson(transform(current))
            }
            Unit
        }

    override fun observeProfile(userId: String): Flow<UserProfileDoc?> =
        snapshotFlow.map { it.profile.toUserProfileDoc() }

    override fun observeAccounts(userId: String): Flow<List<AccountSummaryDomain>> =
        snapshotFlow.map { snap -> snap.accounts.map { it.toDomain() } }

    override fun observeInstrumentSpecs(userId: String): Flow<List<InstrumentSpec>> =
        snapshotFlow.map { snap -> snap.customSpecs.map { it.toDomain() } }

    override fun observeTrades(userId: String): Flow<List<TradeRecordDomain>> =
        snapshotFlow.map { snap -> snap.trades.map { it.toDomain() }.sortedByDescending { it.openedAtMillis } }

    override fun observePropChallenges(userId: String): Flow<List<PropChallengeDomain>> =
        snapshotFlow.map { snap -> snap.challenges.map { it.toDomain() } }

    override suspend fun ensureUserProfile(
        displayName: String,
        email: String?,
        onboardingCompleted: Boolean,
        seedDemo: Boolean,
    ): Result<Unit> = updateSnapshot { snap ->
        if (snap.initialized) {
            snap
        } else {
            val base = snap.copy(
                initialized = true,
                profile = snap.profile.copy(
                    displayName = displayName.ifBlank { "Local Trader" },
                    timezoneId = ZoneId.systemDefault().id,
                    onboardingCompleted = onboardingCompleted,
                ),
            )
            if (seedDemo) withDemoSeed(base) else base
        }
    }

    override suspend fun updateUserPreferences(
        darkTheme: Boolean,
        defaultCurrency: String,
        timezoneId: String,
        dailyWarningPercent: Double,
        overallWarningPercent: Double,
        journalReminderEnabled: Boolean,
        onboardingCompleted: Boolean?,
    ): Result<Unit> = updateSnapshot { snap ->
        snap.copy(
            profile = snap.profile.copy(
                darkTheme = darkTheme,
                defaultCurrency = defaultCurrency.take(6),
                timezoneId = timezoneId.take(80),
                dailyWarningPercent = dailyWarningPercent.coerceIn(10.0, 100.0),
                overallWarningPercent = overallWarningPercent.coerceIn(10.0, 100.0),
                journalReminderEnabled = journalReminderEnabled,
                onboardingCompleted = onboardingCompleted ?: snap.profile.onboardingCompleted,
            )
        )
    }

    override suspend fun saveAccount(account: AccountSummaryDomain): Result<Unit> = updateSnapshot { snap ->
        val docId = account.id.ifBlank { "acc_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
        val dto = GuestAccountDto.fromDomain(docId, account)
        val updated = snap.accounts.filterNot { it.id == docId } + dto
        snap.copy(accounts = updated)
    }

    override suspend fun deleteAccount(accountId: String): Result<Unit> = updateSnapshot { snap ->
        snap.copy(accounts = snap.accounts.filterNot { it.id == accountId })
    }

    override suspend fun saveInstrumentSpec(brokerName: String, spec: InstrumentSpec): Result<Unit> =
        updateSnapshot { snap ->
            val docId = spec.id.takeIf { it.isNotBlank() && it.startsWith("custom_") }
                ?: "custom_${spec.symbol.lowercase()}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
            val dto = GuestInstrumentDto.fromDomain(docId, spec)
            val updated = snap.customSpecs.filterNot { it.id == docId } + dto
            snap.copy(customSpecs = updated)
        }

    override suspend fun saveTrade(trade: TradeRecordDomain): Result<Unit> = updateSnapshot { snap ->
        val docId = trade.id.ifBlank { "trd_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
        val dto = GuestTradeDto.fromDomain(docId, trade)
        val updated = snap.trades.filterNot { it.id == docId } + dto
        snap.copy(trades = updated)
    }

    override suspend fun deleteTrade(tradeId: String): Result<Unit> = updateSnapshot { snap ->
        snap.copy(trades = snap.trades.filterNot { it.id == tradeId })
    }

    override suspend fun savePropChallenge(challenge: PropChallengeDomain): Result<Unit> =
        updateSnapshot { snap ->
            val docId = challenge.id.ifBlank { "prop_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
            val dto = GuestChallengeDto.fromDomain(docId, challenge)
            val updated = snap.challenges.filterNot { it.id == docId } + dto
            snap.copy(challenges = updated)
        }

    override suspend fun deletePropChallenge(challengeId: String): Result<Unit> = updateSnapshot { snap ->
        snap.copy(challenges = snap.challenges.filterNot { it.id == challengeId })
    }

    override suspend fun seedDemoWorkspace(explicitUid: String?): Result<Unit> =
        updateSnapshot { snap -> withDemoSeed(snap) }

    override suspend fun clearDemoWorkspace(): Result<Unit> = updateSnapshot { snap ->
        snap.copy(
            profile = snap.profile.copy(demoSeeded = false),
            accounts = snap.accounts.filterNot { it.demoData },
            trades = snap.trades.filterNot { it.demoData },
            challenges = snap.challenges.filterNot { it.demoData },
        )
    }

    private fun withDemoSeed(snap: GuestWorkspaceSnapshot): GuestWorkspaceSnapshot {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val personalId = "demo_acc_personal"
        val challengeId = "demo_acc_challenge"

        val demoAccounts = listOf(
            GuestAccountDto.fromDomain(
                personalId,
                AccountSummaryDomain(
                    id = personalId,
                    name = "Main ECN Portfolio",
                    brokerName = "IC Markets Raw",
                    type = AccountType.PERSONAL,
                    currency = "USD",
                    startingBalance = 25_000.0,
                    currentBalance = 27_420.0,
                    currentEquity = 27_585.0,
                    usedMargin = 1_180.0,
                    openRiskAmount = 275.0,
                    leverage = 100,
                    defaultRiskPercent = 1.0,
                    demoData = true,
                ),
            ),
            GuestAccountDto.fromDomain(
                challengeId,
                AccountSummaryDomain(
                    id = challengeId,
                    name = "Apex 100K Phase 1",
                    brokerName = "FTMO / Eightcap",
                    type = AccountType.CHALLENGE,
                    currency = "USD",
                    startingBalance = 100_000.0,
                    currentBalance = 104_350.0,
                    currentEquity = 104_350.0,
                    usedMargin = 0.0,
                    openRiskAmount = 0.0,
                    leverage = 100,
                    defaultRiskPercent = 0.5,
                    demoData = true,
                ),
            ),
        )

        val demoTrades = listOf(
            TradeRecordDomain(
                accountId = personalId, symbol = "XAUUSD", direction = TradeDirection.BUY,
                entryPrice = 2642.50, stopLoss = 2634.50, takeProfit = 2662.50, exitPrice = 2660.10,
                lotSize = 0.50, riskPercent = 1.0, riskAmount = 250.0, profitLoss = 880.0, rrRatio = 2.2,
                openedAtMillis = now - 12 * dayMs, closedAtMillis = now - 12 * dayMs + 7_200_000L,
                sessionName = "New York", strategy = "Liquidity Sweep",
                notes = "Clean NY open sweep below Asian low with M15 displacement.", demoData = true,
            ),
            TradeRecordDomain(
                accountId = personalId, symbol = "EURUSD", direction = TradeDirection.SELL,
                entryPrice = 1.08420, stopLoss = 1.08620, takeProfit = 1.07920, exitPrice = 1.08620,
                lotSize = 1.25, riskPercent = 1.0, riskAmount = 250.0, profitLoss = -250.0, rrRatio = -1.0,
                openedAtMillis = now - 10 * dayMs, closedAtMillis = now - 10 * dayMs + 3_600_000L,
                sessionName = "London", strategy = "Order Block",
                notes = "Stopped out ahead of ECB press conference.", demoData = true,
            ),
            TradeRecordDomain(
                accountId = personalId, symbol = "GBPJPY", direction = TradeDirection.BUY,
                entryPrice = 192.400, stopLoss = 192.000, takeProfit = 193.400, exitPrice = 193.280,
                lotSize = 0.90, riskPercent = 1.0, riskAmount = 255.0, profitLoss = 530.0, rrRatio = 2.08,
                openedAtMillis = now - 8 * dayMs, closedAtMillis = now - 8 * dayMs + 10_800_000L,
                sessionName = "London", strategy = "Breakout",
                notes = "London open range breakout.", demoData = true,
            ),
            TradeRecordDomain(
                accountId = personalId, symbol = "XAUUSD", direction = TradeDirection.SELL,
                entryPrice = 2668.00, stopLoss = 2675.00, takeProfit = 2648.00, exitPrice = 2650.00,
                lotSize = 0.40, riskPercent = 1.0, riskAmount = 280.0, profitLoss = 720.0, rrRatio = 2.57,
                openedAtMillis = now - 5 * dayMs, closedAtMillis = now - 5 * dayMs + 5_400_000L,
                sessionName = "New York", strategy = "Liquidity Sweep",
                notes = "Failed breakout above daily high.", demoData = true,
            ),
            TradeRecordDomain(
                accountId = personalId, symbol = "USDJPY", direction = TradeDirection.BUY,
                entryPrice = 152.100, stopLoss = 151.750, takeProfit = 152.900, exitPrice = 152.850,
                lotSize = 1.00, riskPercent = 0.9, riskAmount = 230.0, profitLoss = 490.0, rrRatio = 2.13,
                openedAtMillis = now - 3 * dayMs, closedAtMillis = now - 3 * dayMs + 9_000_000L,
                sessionName = "Tokyo", strategy = "Trend Continuation",
                notes = "BOJ hold catalyst.", demoData = true,
            ),
            TradeRecordDomain(
                accountId = challengeId, symbol = "EURUSD", direction = TradeDirection.BUY,
                entryPrice = 1.07850, stopLoss = 1.07650, takeProfit = 1.08450, exitPrice = 1.08420,
                lotSize = 2.50, riskPercent = 0.5, riskAmount = 500.0, profitLoss = 1425.0, rrRatio = 2.85,
                openedAtMillis = now - 6 * dayMs, closedAtMillis = now - 6 * dayMs + 14_400_000L,
                sessionName = "London", strategy = "Breakout",
                notes = "Prop account A+ setup.", demoData = true,
            ),
            TradeRecordDomain(
                accountId = challengeId, symbol = "XAUUSD", direction = TradeDirection.BUY,
                entryPrice = 2630.00, stopLoss = 2620.00, takeProfit = 2660.00, exitPrice = 2659.25,
                lotSize = 1.00, riskPercent = 1.0, riskAmount = 1000.0, profitLoss = 2925.0, rrRatio = 2.93,
                openedAtMillis = now - 1 * dayMs, closedAtMillis = now - 1 * dayMs + 7_200_000L,
                sessionName = "New York", strategy = "Liquidity Sweep",
                notes = "Strong impulse off H1 demand zone.", demoData = true,
            ),
        ).mapIndexed { idx, tr ->
            val id = "demo_trade_${idx + 1}"
            GuestTradeDto.fromDomain(id, tr.copy(id = id))
        }

        val demoChallenge = GuestChallengeDto.fromDomain(
            "demo_challenge_1",
            PropChallengeDomain(
                id = "demo_challenge_1",
                accountId = challengeId,
                firmName = "FTMO 100K Standard",
                challengeType = "Phase 1 Evaluation",
                startingBalance = 100_000.0,
                profitTargetPercent = 10.0,
                dailyLossLimitPercent = 5.0,
                maxOverallLossPercent = 10.0,
                minimumTradingDays = 4,
                resetTimeHourUtc = 0,
                timezoneId = "Europe/Prague",
                drawdownMode = DrawdownMode.STATIC,
                drawdownBasis = DrawdownBasis.EQUITY,
                currentBalance = 104_350.0,
                currentEquity = 104_350.0,
                dayStartBalance = 104_350.0,
                highWaterMark = 104_350.0,
                tradingDaysCompleted = 3,
                demoData = true,
            ),
        )

        val nonDemoAccounts = snap.accounts.filterNot { it.demoData }
        val nonDemoTrades = snap.trades.filterNot { it.demoData }
        val nonDemoChallenges = snap.challenges.filterNot { it.demoData }

        return snap.copy(
            profile = snap.profile.copy(demoSeeded = true),
            accounts = nonDemoAccounts + demoAccounts,
            trades = nonDemoTrades + demoTrades,
            challenges = nonDemoChallenges + demoChallenge,
        )
    }
}
