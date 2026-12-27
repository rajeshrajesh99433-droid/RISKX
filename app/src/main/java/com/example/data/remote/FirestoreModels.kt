package com.example.data.remote

import androidx.annotation.Keep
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
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Trader",
    val email: String? = null,
    val darkTheme: Boolean = true,
    val defaultCurrency: String = "USD",
    val timezoneId: String = "UTC",
    val dailyWarningPercent: Double = 75.0,
    val overallWarningPercent: Double = 75.0,
    val journalReminderEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val demoSeeded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("displayName", displayName.ifBlank { "Trader" }.take(80))
        email?.takeIf { it.isNotBlank() }?.let { put("email", it.take(160)) }
        put("darkTheme", darkTheme)
        put("defaultCurrency", defaultCurrency.take(6))
        put("timezoneId", timezoneId.take(80))
        put("dailyWarningPercent", dailyWarningPercent.coerceIn(10.0, 100.0))
        put("overallWarningPercent", overallWarningPercent.coerceIn(10.0, 100.0))
        put("journalReminderEnabled", journalReminderEnabled)
        put("onboardingCompleted", onboardingCompleted)
        put("demoSeeded", demoSeeded)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class TradingAccountDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "Primary Account",
    val brokerName: String = "Institutional FX",
    val accountType: String = AccountType.PERSONAL.name,
    val currency: String = "USD",
    val startingBalance: Double = 10_000.0,
    val currentBalance: Double = 10_000.0,
    val currentEquity: Double = 10_000.0,
    val usedMargin: Double = 0.0,
    val openRiskAmount: Double = 0.0,
    val leverage: Int = 100,
    val defaultRiskPercent: Double = 1.0,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): AccountSummaryDomain = AccountSummaryDomain(
        id = id,
        name = name,
        brokerName = brokerName,
        type = AccountType.safeFrom(accountType),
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
        fun fromDomainCreateMap(userId: String, account: AccountSummaryDomain): Map<String, Any> = mapOf(
            "userId" to userId,
            "name" to account.name.trim().ifBlank { "Trading Account" }.take(80),
            "brokerName" to account.brokerName.trim().ifBlank { "Broker" }.take(80),
            "accountType" to account.type.name,
            "currency" to account.currency.take(6),
            "startingBalance" to account.startingBalance.coerceAtLeast(1.0),
            "currentBalance" to account.currentBalance.coerceAtLeast(0.0),
            "currentEquity" to account.currentEquity.coerceAtLeast(0.0),
            "usedMargin" to account.usedMargin.coerceAtLeast(0.0),
            "openRiskAmount" to account.openRiskAmount.coerceAtLeast(0.0),
            "leverage" to account.leverage.coerceIn(1, 2000),
            "defaultRiskPercent" to account.defaultRiskPercent.coerceIn(0.01, 100.0),
            "demoData" to account.demoData,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }
}

@Keep
@IgnoreExtraProperties
data class InstrumentSpecDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val brokerName: String = "Custom Broker",
    val symbol: String = "XAUUSD",
    val displayName: String = "Gold Spot / USD",
    val assetClass: String = AssetClass.GOLD.name,
    val baseCurrency: String = "XAU",
    val quoteCurrency: String = "USD",
    val contractSize: Double = 100.0,
    val tickSize: Double = 0.01,
    val tickValue: Double = 1.0,
    val pipSize: Double = 0.10,
    val minLot: Double = 0.01,
    val maxLot: Double = 100.0,
    val lotStep: Double = 0.01,
    val marginMethod: String = MarginCalculationMethod.NOTIONAL_DIV_LEVERAGE.name,
    val fixedMarginPerLot: Double = 0.0,
    val marginPercent: Double = 1.0,
    val commissionPerLotRoundTurn: Double = 7.0,
    val defaultSpreadPips: Double = 2.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): InstrumentSpec = InstrumentSpec(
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
        fun fromDomainCreateMap(userId: String, brokerName: String, spec: InstrumentSpec): Map<String, Any> = mapOf(
            "userId" to userId,
            "brokerName" to brokerName.trim().ifBlank { "Custom Broker" }.take(80),
            "symbol" to spec.symbol.trim().uppercase().take(20),
            "displayName" to spec.displayName.trim().ifBlank { spec.symbol }.take(100),
            "assetClass" to spec.assetClass.name,
            "baseCurrency" to spec.baseCurrency.trim().uppercase().take(12),
            "quoteCurrency" to spec.quoteCurrency.trim().uppercase().take(12),
            "contractSize" to spec.contractSize.coerceAtLeast(0.0001),
            "tickSize" to spec.tickSize.coerceAtLeast(0.000001),
            "tickValue" to spec.tickValue.coerceAtLeast(0.000001),
            "pipSize" to spec.pipSize.coerceAtLeast(0.000001),
            "minLot" to spec.minLot.coerceAtLeast(0.001),
            "maxLot" to spec.maxLot.coerceAtLeast(spec.minLot),
            "lotStep" to spec.lotStep.coerceAtLeast(0.001),
            "marginMethod" to spec.marginMethod.name,
            "fixedMarginPerLot" to spec.fixedMarginPerLot.coerceAtLeast(0.0),
            "marginPercent" to spec.marginPercent.coerceAtLeast(0.0),
            "commissionPerLotRoundTurn" to spec.commissionPerLotRoundTurn.coerceAtLeast(0.0),
            "defaultSpreadPips" to spec.defaultSpreadPips.coerceAtLeast(0.0),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }
}

@Keep
@IgnoreExtraProperties
data class TradeDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val accountId: String = "",
    val symbol: String = "EURUSD",
    val direction: String = TradeDirection.BUY.name,
    val entryPrice: Double = 0.0,
    val stopLoss: Double = 0.0,
    val takeProfit: Double = 0.0,
    val exitPrice: Double = 0.0,
    val lotSize: Double = 0.01,
    val riskPercent: Double = 1.0,
    val riskAmount: Double = 0.0,
    val profitLoss: Double = 0.0,
    val rrRatio: Double = 0.0,
    val openedAtMillis: Long = 0L,
    val closedAtMillis: Long = 0L,
    val sessionName: String = "London",
    val strategy: String = "Breakout",
    val notes: String = "",
    val screenshotUri: String? = null,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): TradeRecordDomain = TradeRecordDomain(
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
        fun fromDomainCreateMap(userId: String, trade: TradeRecordDomain): Map<String, Any> = buildMap {
            put("userId", userId)
            put("accountId", trade.accountId.ifBlank { "default_account" }.take(128))
            put("symbol", trade.symbol.trim().uppercase().take(20))
            put("direction", trade.direction.name)
            put("entryPrice", trade.entryPrice.coerceAtLeast(0.00001))
            put("stopLoss", trade.stopLoss.coerceAtLeast(0.0))
            put("takeProfit", trade.takeProfit.coerceAtLeast(0.0))
            put("exitPrice", trade.exitPrice.coerceAtLeast(0.0))
            put("lotSize", trade.lotSize.coerceAtLeast(0.001))
            put("riskPercent", trade.riskPercent.coerceIn(0.0, 100.0))
            put("riskAmount", trade.riskAmount.coerceAtLeast(0.0))
            put("profitLoss", trade.profitLoss)
            put("rrRatio", trade.rrRatio)
            put("openedAtMillis", trade.openedAtMillis.coerceAtLeast(0L))
            put("closedAtMillis", trade.closedAtMillis.coerceAtLeast(0L))
            put("sessionName", trade.sessionName.take(40))
            put("strategy", trade.strategy.take(80))
            put("notes", trade.notes.take(2000))
            trade.screenshotUri?.takeIf { it.isNotBlank() }?.let { put("screenshotUri", it.take(500)) }
            put("demoData", trade.demoData)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PropChallengeDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val accountId: String = "",
    val firmName: String = "Apex Prop",
    val challengeType: String = "Phase 1",
    val startingBalance: Double = 100_000.0,
    val profitTargetPercent: Double = 8.0,
    val dailyLossLimitPercent: Double = 5.0,
    val maxOverallLossPercent: Double = 10.0,
    val minimumTradingDays: Int = 5,
    val resetTimeHourUtc: Int = 0,
    val timezoneId: String = "UTC",
    val drawdownMode: String = DrawdownMode.STATIC.name,
    val drawdownBasis: String = DrawdownBasis.EQUITY.name,
    val currentBalance: Double = 100_000.0,
    val currentEquity: Double = 100_000.0,
    val dayStartBalance: Double = 100_000.0,
    val highWaterMark: Double = 100_000.0,
    val tradingDaysCompleted: Int = 0,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): PropChallengeDomain = PropChallengeDomain(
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
        fun fromDomainCreateMap(userId: String, challenge: PropChallengeDomain): Map<String, Any> = mapOf(
            "userId" to userId,
            "accountId" to challenge.accountId.take(128),
            "firmName" to challenge.firmName.trim().ifBlank { "Prop Firm" }.take(80),
            "challengeType" to challenge.challengeType.trim().ifBlank { "Evaluation" }.take(80),
            "startingBalance" to challenge.startingBalance.coerceAtLeast(1.0),
            "profitTargetPercent" to challenge.profitTargetPercent.coerceIn(0.1, 100.0),
            "dailyLossLimitPercent" to challenge.dailyLossLimitPercent.coerceIn(0.1, 100.0),
            "maxOverallLossPercent" to challenge.maxOverallLossPercent.coerceIn(0.1, 100.0),
            "minimumTradingDays" to challenge.minimumTradingDays.coerceIn(0, 365),
            "resetTimeHourUtc" to challenge.resetTimeHourUtc.coerceIn(0, 23),
            "timezoneId" to challenge.timezoneId.take(80),
            "drawdownMode" to challenge.drawdownMode.name,
            "drawdownBasis" to challenge.drawdownBasis.name,
            "currentBalance" to challenge.currentBalance.coerceAtLeast(0.0),
            "currentEquity" to challenge.currentEquity.coerceAtLeast(0.0),
            "dayStartBalance" to challenge.dayStartBalance.coerceAtLeast(1.0),
            "highWaterMark" to challenge.highWaterMark.coerceAtLeast(1.0),
            "tradingDaysCompleted" to challenge.tradingDaysCompleted.coerceAtLeast(0),
            "demoData" to challenge.demoData,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }
}
