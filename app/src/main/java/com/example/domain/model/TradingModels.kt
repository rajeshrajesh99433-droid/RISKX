package com.example.domain.model

enum class TradeDirection {
    BUY,
    SELL;

    companion object {
        fun safeFrom(raw: String?): TradeDirection =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BUY
    }
}

enum class AssetClass {
    FOREX_MAJOR,
    FOREX_MINOR,
    FOREX_EXOTIC,
    GOLD,
    SILVER,
    INDEX,
    OIL,
    CRYPTO_CFD;

    companion object {
        fun safeFrom(raw: String?): AssetClass =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FOREX_MAJOR
    }
}

enum class MarginCalculationMethod {
    NOTIONAL_DIV_LEVERAGE,
    FIXED_MARGIN_PER_LOT,
    PERCENTAGE_OF_NOTIONAL;

    companion object {
        fun safeFrom(raw: String?): MarginCalculationMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NOTIONAL_DIV_LEVERAGE
    }
}

enum class DataProvenance(val label: String) {
    MANUAL_INPUT("Manual Input"),
    BROKER_SPEC("Broker Spec"),
    ESTIMATED("Estimated"),
    LIVE_FX("Live FX"),
    HISTORICAL_JOURNAL("Journal History"),
    MATHEMATICAL_PROJECTION("Mathematical Projection"),
}

enum class AccountType(val label: String) {
    PERSONAL("Personal"),
    DEMO("Demo"),
    FUNDED("Funded"),
    CHALLENGE("Challenge");

    companion object {
        fun safeFrom(raw: String?): AccountType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PERSONAL
    }
}

enum class DrawdownMode(val label: String) {
    STATIC("Static Drawdown"),
    TRAILING("Trailing Drawdown");

    companion object {
        fun safeFrom(raw: String?): DrawdownMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: STATIC
    }
}

enum class DrawdownBasis(val label: String) {
    BALANCE("Balance-Based"),
    EQUITY("Equity-Based");

    companion object {
        fun safeFrom(raw: String?): DrawdownBasis =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EQUITY
    }
}

enum class SwapUnit(val label: String) {
    ACCOUNT_CURRENCY("Account Currency / Lot"),
    POINTS("Points / Night");
}

data class FormulaDetails(
    val title: String,
    val formula: String,
    val substitution: String,
    val notes: String,
)

sealed interface EngineResult<out T> {
    data class Success<T>(
        val data: T,
        val formula: FormulaDetails,
        val provenance: List<DataProvenance> = listOf(DataProvenance.ESTIMATED),
    ) : EngineResult<T>

    data class Error(val message: String) : EngineResult<Nothing>
}

data class InstrumentSpec(
    val id: String = "",
    val symbol: String = "EURUSD",
    val displayName: String = "Euro / US Dollar",
    val assetClass: AssetClass = AssetClass.FOREX_MAJOR,
    val baseCurrency: String = "EUR",
    val quoteCurrency: String = "USD",
    val contractSize: Double = 100_000.0,
    val tickSize: Double = 0.00001,
    val tickValue: Double = 1.0, // Value of 1 tick for 1.0 standard lot in quoteCurrency
    val pipSize: Double = 0.0001,
    val minLot: Double = 0.01,
    val maxLot: Double = 100.0,
    val lotStep: Double = 0.01,
    val marginMethod: MarginCalculationMethod = MarginCalculationMethod.NOTIONAL_DIV_LEVERAGE,
    val fixedMarginPerLot: Double = 0.0,
    val marginPercent: Double = 1.0,
    val commissionPerLotRoundTurn: Double = 7.0,
    val defaultSpreadPips: Double = 1.0,
)

data class TradeRecordDomain(
    val id: String = "",
    val accountId: String = "",
    val symbol: String = "EURUSD",
    val direction: TradeDirection = TradeDirection.BUY,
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
)

data class AccountSummaryDomain(
    val id: String = "",
    val name: String = "Primary Account",
    val brokerName: String = "Institutional FX",
    val type: AccountType = AccountType.PERSONAL,
    val currency: String = "USD",
    val startingBalance: Double = 10_000.0,
    val currentBalance: Double = 10_000.0,
    val currentEquity: Double = 10_000.0,
    val usedMargin: Double = 0.0,
    val openRiskAmount: Double = 0.0,
    val leverage: Int = 100,
    val defaultRiskPercent: Double = 1.0,
    val demoData: Boolean = false,
)

data class PropChallengeDomain(
    val id: String = "",
    val accountId: String = "",
    val firmName: String = "Apex Prop",
    val challengeType: String = "Phase 1 Evaluation",
    val startingBalance: Double = 100_000.0,
    val profitTargetPercent: Double = 8.0,
    val dailyLossLimitPercent: Double = 5.0,
    val maxOverallLossPercent: Double = 10.0,
    val minimumTradingDays: Int = 5,
    val resetTimeHourUtc: Int = 0,
    val timezoneId: String = "UTC",
    val drawdownMode: DrawdownMode = DrawdownMode.STATIC,
    val drawdownBasis: DrawdownBasis = DrawdownBasis.EQUITY,
    val currentBalance: Double = 100_000.0,
    val currentEquity: Double = 100_000.0,
    val dayStartBalance: Double = 100_000.0,
    val highWaterMark: Double = 100_000.0,
    val tradingDaysCompleted: Int = 0,
    val demoData: Boolean = false,
)
