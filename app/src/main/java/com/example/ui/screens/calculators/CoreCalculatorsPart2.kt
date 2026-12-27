package com.example.ui.screens.calculators

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.remote.FxSnapshotState
import com.example.domain.engine.AdvancedRiskXCalculators
import com.example.domain.engine.CoreRiskXCalculators
import com.example.domain.model.EngineResult
import com.example.domain.model.InstrumentSpec
import com.example.domain.model.SwapUnit
import com.example.domain.model.TradeDirection
import com.example.ui.components.DirectionToggle
import com.example.ui.components.ErrorBanner
import com.example.ui.components.ExpandableFormulaCard
import com.example.ui.components.GlassCard
import com.example.ui.components.ProvenanceBadgeRow
import com.example.ui.components.RiskXNumberField
import com.example.ui.components.formatMoney
import com.example.ui.components.formatNum
import com.example.ui.theme.RiskXMonoLarge
import com.example.ui.theme.RiskXTheme

// F. Risk-to-Reward Calculator
@Composable
fun RiskRewardCalculatorScreen(
    defaultBalance: Double,
    defaultCurrency: String,
    onBack: () -> Unit,
) {
    val colors = RiskXTheme.colors
    var direction by remember { mutableStateOf(TradeDirection.BUY) }
    var useTargetRrMode by remember { mutableStateOf(true) }
    var entryText by remember { mutableStateOf("1.08500") }
    var slText by remember { mutableStateOf("1.08250") }
    var tpText by remember { mutableStateOf("1.09250") }
    var targetRrText by remember { mutableStateOf("2.0") }
    var balanceText by remember { mutableStateOf(defaultBalance.toString()) }
    var riskText by remember { mutableStateOf("1.0") }

    val presets = listOf("1.0", "1.5", "2.0", "2.5", "3.0", "4.0")

    val result = CoreRiskXCalculators.calculateRiskReward(
        entryPrice = entryText.toDoubleOrNull() ?: 0.0,
        stopLossPrice = slText.toDoubleOrNull() ?: 0.0,
        takeProfitPrice = if (useTargetRrMode) null else tpText.toDoubleOrNull(),
        targetRrRatio = if (useTargetRrMode) targetRrText.toDoubleOrNull() else null,
        direction = direction,
        accountBalance = balanceText.toDoubleOrNull() ?: 0.0,
        riskPercent = riskText.toDoubleOrNull() ?: 0.0,
        accountCurrency = defaultCurrency,
    )

    CalculatorScaffold("Risk-to-Reward Calculator", "1:1 to 1:4+ presets & break-even win rate", onBack) {
        GlassCard {
            DirectionToggle(direction, { direction = it })
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Derive Take-Profit from Target R:R", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Switch(checked = useTargetRrMode, onCheckedChange = { useTargetRrMode = it })
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Entry Price", entryText, { entryText = it }, modifier = Modifier.weight(1f))
                RiskXNumberField("Stop Loss", slText, { slText = it }, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            if (useTargetRrMode) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.forEach { p ->
                        FilterChip(
                            selected = targetRrText.toDoubleOrNull() == p.toDouble(),
                            onClick = { targetRrText = p },
                            label = { Text("1:$p") },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                RiskXNumberField("Custom Target R:R (1:X)", targetRrText, { targetRrText = it })
            } else {
                RiskXNumberField("Take Profit Price", tpText, { tpText = it })
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Balance", balanceText, { balanceText = it }, suffix = defaultCurrency, modifier = Modifier.weight(1f))
                RiskXNumberField("Risk %", riskText, { riskText = it }, suffix = "%", modifier = Modifier.weight(1f))
            }
        }

        when (result) {
            is EngineResult.Error -> ErrorBanner(result.message)
            is EngineResult.Success -> {
                val d = result.data
                GlassCard(borderColor = colors.electricBlue.copy(alpha = 0.5f)) {
                    ProvenanceBadgeRow(result.provenance)
                    Spacer(Modifier.height(8.dp))
                    Text("RISK : REWARD RATIO", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
                    Text("1 : ${formatNum(d.rrRatio, 2)}", style = RiskXMonoLarge, color = colors.success)
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Calculated Take Profit", formatNum(d.takeProfitPrice, 5), "Break-Even Win Rate", "${formatNum(d.breakEvenWinRatePercent, 1)}%")
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Capital at Risk", formatMoney(d.riskAmount, defaultCurrency), "Potential Reward", formatMoney(d.potentialReward, defaultCurrency), leftColor = colors.danger, rightColor = colors.success)
                }
                ExpandableFormulaCard(result.formula)
            }
        }
    }
}

// G. Drawdown Calculator
@Composable
fun DrawdownCalculatorScreen(
    defaultBalance: Double,
    defaultCurrency: String,
    onBack: () -> Unit,
) {
    val colors = RiskXTheme.colors
    var startText by remember { mutableStateOf(defaultBalance.toString()) }
    var peakText by remember { mutableStateOf((defaultBalance * 1.05).toString()) }
    var curBalText by remember { mutableStateOf((defaultBalance * 0.98).toString()) }
    var curEqText by remember { mutableStateOf((defaultBalance * 0.96).toString()) }
    var dayStartText by remember { mutableStateOf(defaultBalance.toString()) }
    var dailyLimitText by remember { mutableStateOf("5.0") }
    var maxLimitText by remember { mutableStateOf("10.0") }

    val result = AdvancedRiskXCalculators.calculateDrawdown(
        startingBalance = startText.toDoubleOrNull() ?: 0.0,
        peakBalance = peakText.toDoubleOrNull() ?: 0.0,
        currentBalance = curBalText.toDoubleOrNull() ?: 0.0,
        currentEquity = curEqText.toDoubleOrNull() ?: 0.0,
        dayStartBalance = dayStartText.toDoubleOrNull() ?: 0.0,
        dailyLimitPercent = dailyLimitText.toDoubleOrNull() ?: 5.0,
        maxOverallLimitPercent = maxLimitText.toDoubleOrNull() ?: 10.0,
        accountCurrency = defaultCurrency,
    )

    CalculatorScaffold("Drawdown & Recovery Calculator", "Daily, balance vs equity drawdown & recovery %", onBack) {
        GlassCard {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Starting Balance", startText, { startText = it }, suffix = defaultCurrency, modifier = Modifier.weight(1f))
                RiskXNumberField("Peak / HWM", peakText, { peakText = it }, suffix = defaultCurrency, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Current Balance", curBalText, { curBalText = it }, suffix = defaultCurrency, modifier = Modifier.weight(1f))
                RiskXNumberField("Current Equity", curEqText, { curEqText = it }, suffix = defaultCurrency, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            RiskXNumberField("Day Start Balance", dayStartText, { dayStartText = it }, suffix = defaultCurrency)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Daily Limit %", dailyLimitText, { dailyLimitText = it }, suffix = "%", modifier = Modifier.weight(1f))
                RiskXNumberField("Max Overall %", maxLimitText, { maxLimitText = it }, suffix = "%", modifier = Modifier.weight(1f))
            }
        }

        when (result) {
            is EngineResult.Error -> ErrorBanner(result.message)
            is EngineResult.Success -> {
                val d = result.data
                GlassCard(borderColor = colors.warning.copy(alpha = 0.55f)) {
                    ProvenanceBadgeRow(result.provenance)
                    Spacer(Modifier.height(8.dp))
                    Text("RECOVERY GAIN NEEDED", style = MaterialTheme.typography.labelMedium, color = colors.warning)
                    Text("+${formatNum(d.recoveryGainPercentRequired, 2)}%", style = RiskXMonoLarge, color = colors.warning)
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Daily Drawdown", "${formatNum(d.dailyDrawdownPercent, 2)}% (${formatMoney(d.dailyDrawdownAmount, defaultCurrency)})", "Daily Allowance Left", formatMoney(d.dailyRemainingAllowance, defaultCurrency), leftColor = colors.danger, rightColor = colors.success)
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Balance Drawdown", "${formatNum(d.balanceDrawdownPercent, 2)}%", "Equity Drawdown", "${formatNum(d.equityDrawdownPercent, 2)}%")
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Overall Left", formatMoney(d.overallRemainingAllowance, defaultCurrency), "Daily Pts Remaining", "${formatNum(d.dailyLimitPercentagePointsRemaining, 2)} pp")
                }
                ExpandableFormulaCard(result.formula)
            }
        }
    }
}

// H. Margin & Leverage Calculator
@Composable
fun MarginLeverageCalculatorScreen(
    instruments: List<InstrumentSpec>,
    defaultBalance: Double,
    defaultCurrency: String,
    defaultLeverage: Int,
    fxState: FxSnapshotState,
    onBack: () -> Unit,
) {
    val colors = RiskXTheme.colors
    var selectedSpec by remember { mutableStateOf(instruments.first()) }
    var lotText by remember { mutableStateOf("1.00") }
    var priceText by remember { mutableStateOf("1.08500") }
    var balanceText by remember { mutableStateOf(defaultBalance.toString()) }
    var equityText by remember { mutableStateOf(defaultBalance.toString()) }
    var existingMarginText by remember { mutableStateOf("0.0") }
    var leverageText by remember { mutableStateOf(defaultLeverage.toString()) }

    val baseRate = resolveConversionRate(selectedSpec.baseCurrency, defaultCurrency, fxState) ?: 1.0
    val result = AdvancedRiskXCalculators.calculateMargin(
        instrument = selectedSpec,
        lotSize = lotText.toDoubleOrNull() ?: 0.0,
        entryPrice = priceText.toDoubleOrNull() ?: 0.0,
        accountBalance = balanceText.toDoubleOrNull() ?: 0.0,
        accountEquity = equityText.toDoubleOrNull() ?: 0.0,
        existingUsedMargin = existingMarginText.toDoubleOrNull() ?: 0.0,
        leverage = leverageText.toIntOrNull() ?: 100,
        baseToAccountRate = baseRate,
        accountCurrency = defaultCurrency,
    )

    CalculatorScaffold("Margin & Leverage Calculator", "Required margin, notional exposure & margin level", onBack) {
        GlassCard {
            InstrumentSelectorChips(instruments, selectedSpec) { selectedSpec = it }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Lot Size", lotText, { lotText = it }, modifier = Modifier.weight(1f))
                RiskXNumberField("Entry Price", priceText, { priceText = it }, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Account Equity", equityText, { equityText = it }, suffix = defaultCurrency, modifier = Modifier.weight(1f))
                RiskXNumberField("Leverage (1:X)", leverageText, { leverageText = it }, isDecimal = false, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            RiskXNumberField("Existing Used Margin", existingMarginText, { existingMarginText = it }, suffix = defaultCurrency)
        }

        when (result) {
            is EngineResult.Error -> ErrorBanner(result.message)
            is EngineResult.Success -> {
                val d = result.data
                GlassCard(borderColor = colors.electricBlue.copy(alpha = 0.5f)) {
                    ProvenanceBadgeRow(result.provenance)
                    Spacer(Modifier.height(8.dp))
                    Text("REQUIRED MARGIN", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
                    Text(formatMoney(d.requiredMargin, defaultCurrency), style = RiskXMonoLarge, color = colors.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Notional Exposure", formatMoney(d.notionalExposure, defaultCurrency), "Free Margin", formatMoney(d.freeMargin, defaultCurrency), rightColor = if (d.freeMargin >= 0) colors.success else colors.danger)
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Margin Level", d.marginLevelPercent?.let { "${formatNum(it, 1)}%" } ?: "∞", "Effective Leverage", "${formatNum(d.effectiveLeverageUsed, 2)}x")
                }
                ExpandableFormulaCard(result.formula)
            }
        }
    }
}

// I. Spread & Commission Calculator
@Composable
fun SpreadCommissionCalculatorScreen(
    instruments: List<InstrumentSpec>,
    defaultCurrency: String,
    fxState: FxSnapshotState,
    onBack: () -> Unit,
) {
    val colors = RiskXTheme.colors
    var selectedSpec by remember { mutableStateOf(instruments.first()) }
    var lotText by remember { mutableStateOf("1.00") }
    var spreadText by remember { mutableStateOf(selectedSpec.defaultSpreadPips.toString()) }
    var commText by remember { mutableStateOf(selectedSpec.commissionPerLotRoundTurn.toString()) }
    var isRoundTurn by remember { mutableStateOf(true) }

    val quoteRate = resolveConversionRate(selectedSpec.quoteCurrency, defaultCurrency, fxState) ?: 1.0
    val result = AdvancedRiskXCalculators.calculateSpreadAndCommission(
        instrument = selectedSpec,
        lotSize = lotText.toDoubleOrNull() ?: 0.0,
        spreadPips = spreadText.toDoubleOrNull() ?: 0.0,
        commissionPerLotOneSide = commText.toDoubleOrNull() ?: 0.0,
        isRoundTurnCommission = isRoundTurn,
        quoteToAccountRate = quoteRate,
        accountCurrency = defaultCurrency,
    )

    CalculatorScaffold("Spread & Commission", "Execution friction & break-even pip hurdle", onBack) {
        GlassCard {
            InstrumentSelectorChips(instruments, selectedSpec) {
                selectedSpec = it
                spreadText = it.defaultSpreadPips.toString()
                commText = it.commissionPerLotRoundTurn.toString()
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Lot Size", lotText, { lotText = it }, modifier = Modifier.weight(1f))
                RiskXNumberField("Spread (Pips)", spreadText, { spreadText = it }, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            RiskXNumberField("Commission / Lot", commText, { commText = it }, suffix = defaultCurrency)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Commission entered is Round-Turn", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                Switch(checked = isRoundTurn, onCheckedChange = { isRoundTurn = it })
            }
        }

        when (result) {
            is EngineResult.Error -> ErrorBanner(result.message)
            is EngineResult.Success -> {
                val d = result.data
                GlassCard(borderColor = colors.primaryBlue.copy(alpha = 0.5f)) {
                    ProvenanceBadgeRow(result.provenance)
                    Spacer(Modifier.height(8.dp))
                    Text("TOTAL EXECUTION COST", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
                    Text(formatMoney(d.totalTradingCost, defaultCurrency), style = RiskXMonoLarge, color = colors.danger)
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Spread Cost (${d.spreadInPoints} pts)", formatMoney(d.spreadMonetaryCost, defaultCurrency), "Round-Turn Comm.", formatMoney(d.totalCommission, defaultCurrency))
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Comm / Standard Lot", formatMoney(d.commissionPerLotRoundTurn, defaultCurrency), "Break-Even Hurdle", "${formatNum(d.breakEvenPips, 2)} pips")
                }
                ExpandableFormulaCard(result.formula)
            }
        }
    }
}

// J. Swap Calculator
@Composable
fun SwapCalculatorScreen(
    instruments: List<InstrumentSpec>,
    defaultCurrency: String,
    fxState: FxSnapshotState,
    onBack: () -> Unit,
) {
    val colors = RiskXTheme.colors
    var selectedSpec by remember { mutableStateOf(instruments.first()) }
    var direction by remember { mutableStateOf(TradeDirection.BUY) }
    var lotText by remember { mutableStateOf("1.00") }
    var nightsText by remember { mutableStateOf("5") }
    var tripleWedText by remember { mutableStateOf("1") }
    var swapLongText by remember { mutableStateOf("-6.50") }
    var swapShortText by remember { mutableStateOf("1.80") }
    var swapUnit by remember { mutableStateOf(SwapUnit.ACCOUNT_CURRENCY) }

    val quoteRate = resolveConversionRate(selectedSpec.quoteCurrency, defaultCurrency, fxState) ?: 1.0
    val result = AdvancedRiskXCalculators.calculateSwap(
        instrument = selectedSpec,
        direction = direction,
        lotSize = lotText.toDoubleOrNull() ?: 0.0,
        nights = nightsText.toIntOrNull() ?: 0,
        tripleSwapEvents = tripleWedText.toIntOrNull() ?: 0,
        brokerSwapLong = swapLongText.toDoubleOrNull() ?: 0.0,
        brokerSwapShort = swapShortText.toDoubleOrNull() ?: 0.0,
        swapUnit = swapUnit,
        quoteToAccountRate = quoteRate,
        accountCurrency = defaultCurrency,
    )

    CalculatorScaffold("Overnight Swap Calculator", "Uses broker-entered swap rates & 3x rollover nights", onBack) {
        GlassCard {
            InstrumentSelectorChips(instruments, selectedSpec) { selectedSpec = it }
            Spacer(Modifier.height(10.dp))
            DirectionToggle(direction, { direction = it })
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RiskXNumberField("Lot Size", lotText, { lotText = it }, modifier = Modifier.weight(1f))
                RiskXNumberField("Nights", nightsText, { nightsText = it }, isDecimal = false, modifier = Modifier.weight(1f))
                RiskXNumberField("3x Wed", tripleWedText, { tripleWedText = it }, isDecimal = false, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Broker Swap Long", swapLongText, { swapLongText = it }, modifier = Modifier.weight(1f))
                RiskXNumberField("Broker Swap Short", swapShortText, { swapShortText = it }, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SwapUnit.entries.forEach { u ->
                    FilterChip(selected = swapUnit == u, onClick = { swapUnit = u }, label = { Text(u.label) })
                }
            }
        }

        when (result) {
            is EngineResult.Error -> ErrorBanner(result.message)
            is EngineResult.Success -> {
                val d = result.data
                val swapColor = if (d.isCredit) colors.success else colors.danger
                GlassCard(borderColor = swapColor.copy(alpha = 0.5f)) {
                    ProvenanceBadgeRow(result.provenance)
                    Spacer(Modifier.height(8.dp))
                    Text(if (d.isCredit) "ESTIMATED SWAP CREDIT" else "ESTIMATED SWAP COST", style = MaterialTheme.typography.labelMedium, color = swapColor)
                    Text(formatMoney(d.totalSwapAmount, defaultCurrency), style = RiskXMonoLarge, color = swapColor)
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Effective Swap Nights", "${d.effectiveSwapNights} nights", "Per-Night Impact", formatMoney(d.swapPerNight, defaultCurrency))
                }
                ExpandableFormulaCard(result.formula)
            }
        }
    }
}
