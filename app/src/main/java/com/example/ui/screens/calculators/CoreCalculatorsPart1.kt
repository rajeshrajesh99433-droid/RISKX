package com.example.ui.screens.calculators

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.remote.FxSnapshotState
import com.example.domain.engine.CoreRiskXCalculators
import com.example.domain.engine.InstrumentCatalog
import com.example.domain.model.EngineResult
import com.example.domain.model.InstrumentSpec
import com.example.domain.model.TradeDirection
import com.example.ui.components.DirectionToggle
import com.example.ui.components.ErrorBanner
import com.example.ui.components.ExpandableFormulaCard
import com.example.ui.components.GlassCard
import com.example.ui.components.ProvenanceBadgeRow
import com.example.ui.components.RiskPresetChips
import com.example.ui.components.RiskXNumberField
import com.example.ui.components.formatMoney
import com.example.ui.components.formatNum
import com.example.ui.theme.RiskXMonoLarge
import com.example.ui.theme.RiskXMonoMedium
import com.example.ui.theme.RiskXMonoSmall
import com.example.ui.theme.RiskXTheme

@Composable
fun CalculatorScaffold(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = RiskXTheme.colors
    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = colors.secondaryBackground, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("calc_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

@Composable
fun InstrumentSelectorChips(
    instruments: List<InstrumentSpec>,
    selected: InstrumentSpec,
    onSelect: (InstrumentSpec) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        instruments.forEach { spec ->
            FilterChip(
                selected = spec.symbol == selected.symbol,
                onClick = { onSelect(spec) },
                label = { Text(spec.symbol) },
            )
        }
    }
}

@Composable
fun MetricPairRow(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String,
    leftColor: Color = RiskXTheme.colors.textPrimary,
    rightColor: Color = RiskXTheme.colors.textPrimary,
) {
    val colors = RiskXTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text(leftLabel, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Text(leftValue, style = RiskXMonoMedium, color = leftColor)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(rightLabel, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Text(rightValue, style = RiskXMonoMedium, color = rightColor)
        }
    }
}

fun resolveConversionRate(
    fromCurrency: String,
    toCurrency: String,
    fxState: FxSnapshotState,
): Double? {
    if (fromCurrency.equals(toCurrency, ignoreCase = true)) return 1.0
    if (fxState !is FxSnapshotState.Live) return null
    val base = fxState.baseCurrency
    val fromInBase = if (fromCurrency.equals(base, ignoreCase = true)) 1.0 else fxState.rates[fromCurrency.uppercase()]
    val toInBase = if (toCurrency.equals(base, ignoreCase = true)) 1.0 else fxState.rates[toCurrency.uppercase()]
    if (fromInBase == null || toInBase == null || fromInBase <= 0.0) return null
    return toInBase / fromInBase
}

// A. Risk Percentage Calculator
@Composable
fun RiskPercentageCalculatorScreen(
    defaultBalance: Double,
    defaultCurrency: String,
    onBack: () -> Unit,
) {
    val colors = RiskXTheme.colors
    var balanceText by remember { mutableStateOf(defaultBalance.toString()) }
    var riskText by remember { mutableStateOf("1.0") }
    var currency by remember { mutableStateOf(defaultCurrency) }

    val result = CoreRiskXCalculators.calculateRiskPercentage(
        accountBalance = balanceText.toDoubleOrNull() ?: 0.0,
        riskPercent = riskText.toDoubleOrNull() ?: 0.0,
        currency = currency,
    )

    CalculatorScaffold("Risk % Calculator", "Determine exact capital risked per setup", onBack) {
        GlassCard {
            RiskXNumberField("Account Balance", balanceText, { balanceText = it }, suffix = currency, testTag = "risk_balance_input")
            Spacer(Modifier.height(10.dp))
            RiskPresetChips(selectedRiskText = riskText, onSelectRisk = { riskText = it })
            Spacer(Modifier.height(10.dp))
            RiskXNumberField("Custom Risk %", riskText, { riskText = it }, suffix = "%", testTag = "risk_percent_input")
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InstrumentCatalog.supportedCurrencies.forEach { ccy ->
                    FilterChip(selected = currency == ccy, onClick = { currency = ccy }, label = { Text(ccy) })
                }
            }
        }

        when (result) {
            is EngineResult.Error -> ErrorBanner(result.message)
            is EngineResult.Success -> {
                GlassCard(borderColor = colors.electricBlue.copy(alpha = 0.5f)) {
                    ProvenanceBadgeRow(result.provenance)
                    Spacer(Modifier.height(8.dp))
                    Text("RISK AMOUNT", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
                    Text(formatMoney(result.data.riskAmount, currency), style = RiskXMonoLarge, color = colors.danger)
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow(
                        "Risk Percentage",
                        "${formatNum(result.data.riskPercent, 2)}%",
                        "Balance If Stopped",
                        formatMoney(result.data.remainingBalanceIfStopped, currency),
                    )
                }
                ExpandableFormulaCard(result.formula)
            }
        }
    }
}

// B. Lot Size Calculator
@Composable
fun LotSizeCalculatorScreen(
    instruments: List<InstrumentSpec>,
    defaultBalance: Double,
    defaultCurrency: String,
    defaultLeverage: Int,
    fxState: FxSnapshotState,
    onBack: () -> Unit,
) {
    val colors = RiskXTheme.colors
    var selectedSpec by remember { mutableStateOf(instruments.first()) }
    var direction by remember { mutableStateOf(TradeDirection.BUY) }
    var balanceText by remember { mutableStateOf(defaultBalance.toString()) }
    var riskText by remember { mutableStateOf("1.0") }
    var entryText by remember { mutableStateOf("1.08500") }
    var slText by remember { mutableStateOf("1.08250") }
    var leverageText by remember { mutableStateOf(defaultLeverage.toString()) }
    var currency by remember { mutableStateOf(defaultCurrency) }
    var manualQuoteRate by remember { mutableStateOf("1.0") }

    val liveQuoteRate = resolveConversionRate(selectedSpec.quoteCurrency, currency, fxState)
    val effectiveQuoteRate = liveQuoteRate ?: (manualQuoteRate.toDoubleOrNull() ?: 1.0)
    val baseRate = resolveConversionRate(selectedSpec.baseCurrency, currency, fxState) ?: 1.0

    val result = CoreRiskXCalculators.calculateLotSize(
        accountBalance = balanceText.toDoubleOrNull() ?: 0.0,
        riskPercent = riskText.toDoubleOrNull() ?: 0.0,
        entryPrice = entryText.toDoubleOrNull() ?: 0.0,
        stopLossPrice = slText.toDoubleOrNull() ?: 0.0,
        direction = direction,
        instrument = selectedSpec,
        accountCurrency = currency,
        quoteToAccountRate = effectiveQuoteRate,
        baseToAccountRate = baseRate,
        leverage = leverageText.toIntOrNull() ?: 100,
    )

    CalculatorScaffold("Lot Size Calculator", "Broker contract & tick-value position sizing", onBack) {
        GlassCard {
            Text("Instrument (${selectedSpec.displayName})", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Spacer(Modifier.height(6.dp))
            InstrumentSelectorChips(instruments, selectedSpec) { spec ->
                selectedSpec = spec
                when (spec.symbol) {
                    "XAUUSD" -> { entryText = "2650.00"; slText = "2640.00" }
                    "USDJPY", "EURJPY", "GBPJPY" -> { entryText = "152.500"; slText = "152.000" }
                    else -> { entryText = "1.08500"; slText = "1.08250" }
                }
            }
            Spacer(Modifier.height(10.dp))
            DirectionToggle(direction, { direction = it })
            Spacer(Modifier.height(12.dp))
            RiskXNumberField("Account Balance", balanceText, { balanceText = it }, suffix = currency, testTag = "lot_balance_input")
            Spacer(Modifier.height(10.dp))
            RiskPresetChips(riskText, { riskText = it })
            Spacer(Modifier.height(10.dp))
            RiskXNumberField("Risk %", riskText, { riskText = it }, suffix = "%")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Entry Price", entryText, { entryText = it }, modifier = Modifier.weight(1f), testTag = "lot_entry_input")
                RiskXNumberField("Stop Loss", slText, { slText = it }, modifier = Modifier.weight(1f), testTag = "lot_sl_input")
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Leverage (1:X)", leverageText, { leverageText = it }, isDecimal = false, modifier = Modifier.weight(1f))
                if (selectedSpec.quoteCurrency != currency && liveQuoteRate == null) {
                    RiskXNumberField("${selectedSpec.quoteCurrency}→$currency Rate", manualQuoteRate, { manualQuoteRate = it }, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Broker Spec: Contract ${formatNum(selectedSpec.contractSize, 0)} | Tick ${selectedSpec.tickSize} = ${selectedSpec.tickValue} ${selectedSpec.quoteCurrency} | Step ${selectedSpec.lotStep}",
                style = RiskXMonoSmall,
                color = colors.electricBlue,
            )
        }

        when (result) {
            is EngineResult.Error -> ErrorBanner(result.message)
            is EngineResult.Success -> {
                val d = result.data
                GlassCard(borderColor = colors.electricBlue.copy(alpha = 0.5f)) {
                    ProvenanceBadgeRow(result.provenance)
                    Spacer(Modifier.height(8.dp))
                    Text("RECOMMENDED LOT SIZE", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
                    Text("${formatNum(d.recommendedLotSize, 2)} Lots", style = RiskXMonoLarge, color = colors.success, modifier = Modifier.testTag("lot_result_text"))
                    if (d.belowMinLotWarning) {
                        Text("Calculated size (${d.rawLotSize}) is below broker minimum (${selectedSpec.minLot} lots).", style = MaterialTheme.typography.bodyMedium, color = colors.warning)
                    }
                    Spacer(Modifier.height(12.dp))
                    MetricPairRow("Risk Budget", formatMoney(d.riskAmount, currency), "Est. Monetary Loss", formatMoney(d.estimatedLoss, currency), rightColor = colors.danger)
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Stop-Loss Distance", "${formatNum(d.stopLossPips, 1)} pips (${formatNum(d.stopLossTicks, 0)} ticks)", "Contract Units", formatNum(d.units, 0))
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Est. Required Margin", formatMoney(d.requiredMarginEstimate, currency), "Unrounded Exact", "${formatNum(d.rawLotSize, 4)} lots")
                }
                ExpandableFormulaCard(result.formula)
            }
        }
    }
}

// C. Dedicated XAUUSD Gold Calculator
@Composable
fun XauUsdGoldCalculatorScreen(
    goldSpec: InstrumentSpec,
    defaultBalance: Double,
    defaultCurrency: String,
    fxState: FxSnapshotState,
    onBack: () -> Unit,
) {
    val colors = RiskXTheme.colors
    var direction by remember { mutableStateOf(TradeDirection.BUY) }
    var entryText by remember { mutableStateOf("2650.00") }
    var slText by remember { mutableStateOf("2640.00") }
    var tpText by remember { mutableStateOf("2675.00") }
    var balanceText by remember { mutableStateOf(defaultBalance.toString()) }
    var riskText by remember { mutableStateOf("1.0") }
    var contractText by remember { mutableStateOf(goldSpec.contractSize.toString()) }
    var tickSizeText by remember { mutableStateOf(goldSpec.tickSize.toString()) }
    var tickValueText by remember { mutableStateOf(goldSpec.tickValue.toString()) }
    var partialPctText by remember { mutableStateOf("50") }
    var commText by remember { mutableStateOf(goldSpec.commissionPerLotRoundTurn.toString()) }

    val quoteRate = resolveConversionRate("USD", defaultCurrency, fxState) ?: 1.0
    val result = CoreRiskXCalculators.calculateXauUsd(
        entryPrice = entryText.toDoubleOrNull() ?: 0.0,
        stopLossPrice = slText.toDoubleOrNull() ?: 0.0,
        takeProfitPrice = tpText.toDoubleOrNull(),
        direction = direction,
        accountBalance = balanceText.toDoubleOrNull() ?: 0.0,
        riskPercent = riskText.toDoubleOrNull() ?: 0.0,
        contractSize = contractText.toDoubleOrNull() ?: 100.0,
        tickSize = tickSizeText.toDoubleOrNull() ?: 0.01,
        tickValue = tickValueText.toDoubleOrNull() ?: 1.0,
        pipSize = goldSpec.pipSize,
        lotStep = goldSpec.lotStep,
        quoteToAccountRate = quoteRate,
        partialClosePercent = partialPctText.toDoubleOrNull() ?: 50.0,
        commissionPerLotRoundTurn = commText.toDoubleOrNull() ?: 7.0,
        accountCurrency = defaultCurrency,
    )

    CalculatorScaffold("XAUUSD Gold Calculator", "Configurable broker Gold specs, break-even & partials", onBack) {
        GlassCard {
            DirectionToggle(direction, { direction = it })
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Gold Entry", entryText, { entryText = it }, modifier = Modifier.weight(1f), testTag = "xau_entry_input")
                RiskXNumberField("Stop Loss", slText, { slText = it }, modifier = Modifier.weight(1f), testTag = "xau_sl_input")
            }
            Spacer(Modifier.height(10.dp))
            RiskXNumberField("Take Profit (Optional)", tpText, { tpText = it }, testTag = "xau_tp_input")
            Spacer(Modifier.height(10.dp))
            RiskXNumberField("Account Balance", balanceText, { balanceText = it }, suffix = defaultCurrency)
            Spacer(Modifier.height(10.dp))
            RiskPresetChips(riskText, { riskText = it })
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Risk %", riskText, { riskText = it }, suffix = "%", modifier = Modifier.weight(1f))
                RiskXNumberField("Partial Close %", partialPctText, { partialPctText = it }, suffix = "%", modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Text("Broker Contract Overrides", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RiskXNumberField("Contract oz", contractText, { contractText = it }, modifier = Modifier.weight(1f))
                RiskXNumberField("Tick Size", tickSizeText, { tickSizeText = it }, modifier = Modifier.weight(1f))
                RiskXNumberField("Tick Val $", tickValueText, { tickValueText = it }, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            RiskXNumberField("Round-Turn Commission / Lot", commText, { commText = it }, suffix = defaultCurrency)
        }

        when (result) {
            is EngineResult.Error -> ErrorBanner(result.message)
            is EngineResult.Success -> {
                val d = result.data
                GlassCard(borderColor = colors.warning.copy(alpha = 0.6f)) {
                    ProvenanceBadgeRow(result.provenance)
                    Spacer(Modifier.height(8.dp))
                    Text("XAUUSD POSITION SIZE", style = MaterialTheme.typography.labelMedium, color = colors.warning)
                    Text("${formatNum(d.lotSize, 2)} Lots", style = RiskXMonoLarge, color = colors.textPrimary, modifier = Modifier.testTag("xau_result_lots"))
                    Spacer(Modifier.height(12.dp))
                    MetricPairRow("Pip / Point Distance", "${formatNum(d.pipDistance, 1)} pips / ${formatNum(d.pointDistance, 0)} pts", "R:R Ratio", d.riskRewardRatio?.let { "1 : ${formatNum(it, 2)}" } ?: "N/A", rightColor = colors.electricBlue)
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Potential Loss", formatMoney(d.potentialLoss, defaultCurrency), "Potential Profit", d.potentialProfit?.let { formatMoney(it, defaultCurrency) } ?: "Set TP", leftColor = colors.danger, rightColor = colors.success)
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Break-Even Price", formatNum(d.breakEvenPrice, 2), "Actual Risk %", "${formatNum(d.riskPercentActual, 2)}%")
                    Spacer(Modifier.height(10.dp))
                    Surface(color = colors.secondaryBackground, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, colors.borderSubtle), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("PARTIAL POSITION BREAKDOWN", style = MaterialTheme.typography.labelSmall, color = colors.electricBlue)
                            Spacer(Modifier.height(6.dp))
                            MetricPairRow("Partial Close Lots", "${formatNum(d.partialCloseLots, 2)} lots", "Remaining Lots", "${formatNum(d.remainingLots, 2)} lots")
                            d.partialRealizedProfit?.let {
                                Spacer(Modifier.height(4.dp))
                                Text("Projected Partial Profit at TP: ${formatMoney(it, defaultCurrency)}", style = RiskXMonoSmall, color = colors.success)
                            }
                        }
                    }
                }
                ExpandableFormulaCard(result.formula)
            }
        }
    }
}

// D. Pip Calculator
@Composable
fun PipCalculatorScreen(
    instruments: List<InstrumentSpec>,
    defaultCurrency: String,
    fxState: FxSnapshotState,
    onBack: () -> Unit,
) {
    val colors = RiskXTheme.colors
    var selectedSpec by remember { mutableStateOf(instruments.first()) }
    var lotText by remember { mutableStateOf("1.00") }
    var pipsText by remember { mutableStateOf("25") }
    var manualRate by remember { mutableStateOf("1.0") }

    val liveRate = resolveConversionRate(selectedSpec.quoteCurrency, defaultCurrency, fxState)
    val effectiveRate = liveRate ?: (manualRate.toDoubleOrNull() ?: 1.0)
    val result = CoreRiskXCalculators.calculatePip(
        instrument = selectedSpec,
        lotSize = lotText.toDoubleOrNull() ?: 0.0,
        pipCount = pipsText.toDoubleOrNull() ?: 0.0,
        accountCurrency = defaultCurrency,
        quoteToAccountRate = effectiveRate,
    )

    CalculatorScaffold("Pip Calculator", "Majors, Minors, Exotics & JPY fractional pip value", onBack) {
        GlassCard {
            InstrumentSelectorChips(instruments, selectedSpec) { selectedSpec = it }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Lot Size", lotText, { lotText = it }, modifier = Modifier.weight(1f))
                RiskXNumberField("Pip Distance", pipsText, { pipsText = it }, modifier = Modifier.weight(1f))
            }
            if (selectedSpec.quoteCurrency != defaultCurrency && liveRate == null) {
                Spacer(Modifier.height(10.dp))
                RiskXNumberField("${selectedSpec.quoteCurrency}→$defaultCurrency Rate", manualRate, { manualRate = it })
            }
        }

        when (result) {
            is EngineResult.Error -> ErrorBanner(result.message)
            is EngineResult.Success -> {
                val d = result.data
                GlassCard(borderColor = colors.electricBlue.copy(alpha = 0.5f)) {
                    ProvenanceBadgeRow(result.provenance)
                    Spacer(Modifier.height(8.dp))
                    Text("PIP VALUE (${d.symbol})", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
                    Text("${formatMoney(d.pipValueForPosition, defaultCurrency)} / pip", style = RiskXMonoLarge, color = colors.textPrimary)
                    Spacer(Modifier.height(12.dp))
                    MetricPairRow("Value / 1.00 Lot", formatMoney(d.pipValuePerStandardLot, defaultCurrency), "Pip / Pipette", "${d.pipSize} / ${d.pipetteSize}")
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Pip Profit (+${d.pipDistance})", formatMoney(d.pipProfit, defaultCurrency), "Pip Loss (-${d.pipDistance})", "-${formatMoney(d.pipLoss, defaultCurrency)}", leftColor = colors.success, rightColor = colors.danger)
                }
                ExpandableFormulaCard(result.formula)
            }
        }
    }
}

// E. Profit and Loss Calculator
@Composable
fun ProfitLossCalculatorScreen(
    instruments: List<InstrumentSpec>,
    defaultBalance: Double,
    defaultCurrency: String,
    fxState: FxSnapshotState,
    onBack: () -> Unit,
) {
    val colors = RiskXTheme.colors
    var selectedSpec by remember { mutableStateOf(instruments.first()) }
    var direction by remember { mutableStateOf(TradeDirection.BUY) }
    var entryText by remember { mutableStateOf("1.08000") }
    var exitText by remember { mutableStateOf("1.08500") }
    var lotText by remember { mutableStateOf("1.00") }
    var balanceText by remember { mutableStateOf(defaultBalance.toString()) }
    var commText by remember { mutableStateOf(selectedSpec.commissionPerLotRoundTurn.toString()) }
    var spreadText by remember { mutableStateOf(selectedSpec.defaultSpreadPips.toString()) }
    var swapText by remember { mutableStateOf("0.0") }

    val quoteRate = resolveConversionRate(selectedSpec.quoteCurrency, defaultCurrency, fxState) ?: 1.0
    val result = CoreRiskXCalculators.calculateProfitLoss(
        entryPrice = entryText.toDoubleOrNull() ?: 0.0,
        exitPrice = exitText.toDoubleOrNull() ?: 0.0,
        lotSize = lotText.toDoubleOrNull() ?: 0.0,
        direction = direction,
        instrument = selectedSpec,
        accountBalance = balanceText.toDoubleOrNull() ?: 0.0,
        commissionPerLotRoundTurn = commText.toDoubleOrNull() ?: 0.0,
        spreadPips = spreadText.toDoubleOrNull() ?: 0.0,
        swapAmount = swapText.toDoubleOrNull() ?: 0.0,
        quoteToAccountRate = quoteRate,
        accountCurrency = defaultCurrency,
    )

    CalculatorScaffold("Profit & Loss Calculator", "Gross P/L minus commission, spread & swap", onBack) {
        GlassCard {
            InstrumentSelectorChips(instruments, selectedSpec) {
                selectedSpec = it
                commText = it.commissionPerLotRoundTurn.toString()
                spreadText = it.defaultSpreadPips.toString()
            }
            Spacer(Modifier.height(10.dp))
            DirectionToggle(direction, { direction = it })
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Entry Price", entryText, { entryText = it }, modifier = Modifier.weight(1f))
                RiskXNumberField("Exit Price", exitText, { exitText = it }, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Lot Size", lotText, { lotText = it }, modifier = Modifier.weight(1f))
                RiskXNumberField("Balance", balanceText, { balanceText = it }, suffix = defaultCurrency, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RiskXNumberField("Comm/Lot", commText, { commText = it }, modifier = Modifier.weight(1f))
                RiskXNumberField("Spread Pips", spreadText, { spreadText = it }, modifier = Modifier.weight(1f))
                RiskXNumberField("Swap (+/-)", swapText, { swapText = it }, modifier = Modifier.weight(1f))
            }
        }

        when (result) {
            is EngineResult.Error -> ErrorBanner(result.message)
            is EngineResult.Success -> {
                val d = result.data
                val netColor = if (d.netProfitLoss >= 0) colors.success else colors.danger
                GlassCard(borderColor = netColor.copy(alpha = 0.55f)) {
                    ProvenanceBadgeRow(result.provenance)
                    Spacer(Modifier.height(8.dp))
                    Text("ESTIMATED NET P/L", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    Text(formatMoney(d.netProfitLoss, defaultCurrency), style = RiskXMonoLarge, color = netColor)
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Return %", "${formatNum(d.returnPercent, 2)}%", "Pips Captured", "${formatNum(d.pipsCaptured, 1)} pips")
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Gross Profit / Loss", formatMoney(d.grossProfitLoss, defaultCurrency), "Comm + Spread", "-${formatMoney(d.commissionCost + d.spreadCost, defaultCurrency)}")
                }
                ExpandableFormulaCard(result.formula)
            }
        }
    }
}
