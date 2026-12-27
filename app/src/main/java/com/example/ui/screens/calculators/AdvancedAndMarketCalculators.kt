package com.example.ui.screens.calculators

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.remote.FxSnapshotState
import com.example.domain.engine.AdvancedRiskXCalculators
import com.example.domain.engine.EntryLeg
import com.example.domain.engine.InstrumentCatalog
import com.example.domain.engine.PropFirmAndAnalyticsEngine
import com.example.domain.engine.TakeProfitTarget
import com.example.domain.model.EngineResult
import com.example.domain.model.InstrumentSpec
import com.example.domain.model.TradeDirection
import com.example.domain.model.TradeRecordDomain
import com.example.ui.components.DirectionToggle
import com.example.ui.components.ErrorBanner
import com.example.ui.components.ExpandableFormulaCard
import com.example.ui.components.GlassCard
import com.example.ui.components.ProvenanceBadgeRow
import com.example.ui.components.RiskXNumberField
import com.example.ui.components.formatMoney
import com.example.ui.components.formatNum
import com.example.ui.theme.RiskXMonoLarge
import com.example.ui.theme.RiskXMonoMedium
import com.example.ui.theme.RiskXMonoSmall
import com.example.ui.theme.RiskXTheme
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId

// K. Compounding Calculator
@Composable
fun CompoundingCalculatorScreen(
    defaultBalance: Double,
    defaultCurrency: String,
    onBack: () -> Unit,
) {
    val colors = RiskXTheme.colors
    var initialText by remember { mutableStateOf(defaultBalance.toString()) }
    var growthText by remember { mutableStateOf("5.0") }
    var periodsText by remember { mutableStateOf("12") }
    var contribText by remember { mutableStateOf("0.0") }

    val result = AdvancedRiskXCalculators.calculateCompounding(
        initialBalance = initialText.toDoubleOrNull() ?: 0.0,
        growthPercentPerPeriod = growthText.toDoubleOrNull() ?: 0.0,
        periods = periodsText.toIntOrNull() ?: 0,
        periodicContribution = contribText.toDoubleOrNull() ?: 0.0,
        accountCurrency = defaultCurrency,
    )

    CalculatorScaffold("Compounding Projection", "Mathematical growth schedule (not guaranteed returns)", onBack) {
        GlassCard {
            RiskXNumberField("Initial Balance", initialText, { initialText = it }, suffix = defaultCurrency)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Growth % / Period", growthText, { growthText = it }, suffix = "%", modifier = Modifier.weight(1f))
                RiskXNumberField("Periods (1–120)", periodsText, { periodsText = it }, isDecimal = false, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            RiskXNumberField("Contribution / Withdrawal per Period", contribText, { contribText = it }, suffix = defaultCurrency)
        }

        when (result) {
            is EngineResult.Error -> ErrorBanner(result.message)
            is EngineResult.Success -> {
                val d = result.data
                GlassCard(borderColor = colors.warning.copy(alpha = 0.55f)) {
                    ProvenanceBadgeRow(result.provenance)
                    Spacer(Modifier.height(8.dp))
                    Text("PROJECTED COMPOUNDED BALANCE", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
                    Text(formatMoney(d.compoundedBalance, defaultCurrency), style = RiskXMonoLarge, color = colors.success)
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Total Growth", formatMoney(d.totalGrowth, defaultCurrency), "Net Gain", formatMoney(d.netGain, defaultCurrency))
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Total Return", "${formatNum(d.totalReturnPercent, 1)}%", "Contributions", formatMoney(d.totalContributions, defaultCurrency))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Mathematical projection only — actual trading performance varies with market conditions and drawdown.",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.warning,
                    )
                }
                ExpandableFormulaCard(result.formula)

                GlassCard {
                    Text("PERIOD-BY-PERIOD SCHEDULE", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
                    Spacer(Modifier.height(8.dp))
                    d.schedule.take(24).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("P${row.periodNumber}", style = RiskXMonoSmall, color = colors.textSecondary)
                            Text("+${formatMoney(row.growthAmount, defaultCurrency)}", style = RiskXMonoSmall, color = colors.success)
                            Text(formatMoney(row.endingBalance, defaultCurrency), style = RiskXMonoSmall, color = colors.textPrimary)
                        }
                        HorizontalDivider(color = colors.borderSubtle.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}

// L. Trading Performance Calculator (Backed by live recorded journal trades)
@Composable
fun TradingPerformanceCalculatorScreen(
    trades: List<TradeRecordDomain>,
    startingBalance: Double,
    defaultCurrency: String,
    onBack: () -> Unit,
) {
    val colors = RiskXTheme.colors
    val metrics = remember(trades, startingBalance) {
        PropFirmAndAnalyticsEngine.evaluatePerformance(trades, startingBalance)
    }

    CalculatorScaffold("Trading Performance", "Calculated live from your recorded Journal history", onBack) {
        GlassCard(borderColor = colors.primaryBlue.copy(alpha = 0.5f)) {
            Text("EXPECTANCY PER TRADE", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
            Text(
                formatMoney(metrics.expectancy, defaultCurrency),
                style = RiskXMonoLarge,
                color = if (metrics.expectancy >= 0) colors.success else colors.danger,
            )
            Spacer(Modifier.height(12.dp))
            MetricPairRow("Win Rate", "${formatNum(metrics.winRatePercent, 1)}%", "Loss Rate", "${formatNum(metrics.lossRatePercent, 1)}%", leftColor = colors.success, rightColor = colors.danger)
            Spacer(Modifier.height(10.dp))
            MetricPairRow("Average Win", formatMoney(metrics.averageWin, defaultCurrency), "Average Loss", formatMoney(metrics.averageLoss, defaultCurrency), leftColor = colors.success, rightColor = colors.danger)
            Spacer(Modifier.height(10.dp))
            MetricPairRow("Average R:R", "1 : ${formatNum(metrics.averageRR, 2)}", "Profit Factor", formatNum(metrics.profitFactor, 2))
            Spacer(Modifier.height(10.dp))
            MetricPairRow("Max Drawdown", "${formatMoney(metrics.maxDrawdownAmount, defaultCurrency)} (${formatNum(metrics.maxDrawdownPercent, 1)}%)", "Total Net P/L", formatMoney(metrics.totalNetPl, defaultCurrency))
        }
    }
}

// M. Advanced Multi-Entry & Partial Close Position Calculator
@Composable
fun AdvancedPositionCalculatorScreen(
    instruments: List<InstrumentSpec>,
    defaultCurrency: String,
    fxState: FxSnapshotState,
    onBack: () -> Unit,
) {
    val colors = RiskXTheme.colors
    var selectedSpec by remember { mutableStateOf(instruments.first()) }
    var direction by remember { mutableStateOf(TradeDirection.BUY) }
    var slText by remember { mutableStateOf("1.08000") }
    var partialPctText by remember { mutableStateOf("50") }

    val entryLegs = remember {
        mutableStateListOf(
            "1.08500" to "0.50",
            "1.08300" to "0.50",
        )
    }
    val tpTargets = remember {
        mutableStateListOf(
            "1.09000" to "50",
            "1.09500" to "50",
        )
    }

    val quoteRate = resolveConversionRate(selectedSpec.quoteCurrency, defaultCurrency, fxState) ?: 1.0
    val result = AdvancedRiskXCalculators.calculateAdvancedPosition(
        direction = direction,
        instrument = selectedSpec,
        legs = entryLegs.map { (p, l) -> EntryLeg(p.toDoubleOrNull() ?: 0.0, l.toDoubleOrNull() ?: 0.0) },
        stopLossPrice = slText.toDoubleOrNull() ?: 0.0,
        partialClosePercent = partialPctText.toDoubleOrNull() ?: 0.0,
        takeProfitTargets = tpTargets.map { (p, pct) -> TakeProfitTarget(p.toDoubleOrNull() ?: 0.0, pct.toDoubleOrNull() ?: 0.0) },
        quoteToAccountRate = quoteRate,
        accountCurrency = defaultCurrency,
    )

    CalculatorScaffold("Advanced Multi-Entry", "Weighted average entry, partial closes & multi-TP scaling", onBack) {
        GlassCard {
            InstrumentSelectorChips(instruments, selectedSpec) { selectedSpec = it }
            Spacer(Modifier.height(10.dp))
            DirectionToggle(direction, { direction = it })
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RiskXNumberField("Combined SL", slText, { slText = it }, modifier = Modifier.weight(1f))
                RiskXNumberField("Partial Close %", partialPctText, { partialPctText = it }, suffix = "%", modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Entry Legs", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                OutlinedButton(onClick = { entryLegs.add("1.08200" to "0.25") }) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Leg")
                }
            }
            entryLegs.forEachIndexed { idx, (price, lot) ->
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    RiskXNumberField("Entry ${idx + 1}", price, { entryLegs[idx] = it to lot }, modifier = Modifier.weight(1f))
                    RiskXNumberField("Lots", lot, { entryLegs[idx] = price to it }, modifier = Modifier.weight(0.8f))
                    if (entryLegs.size > 1) {
                        IconButton(onClick = { entryLegs.removeAt(idx) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove Leg", tint = colors.danger)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Take-Profit Targets", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                OutlinedButton(onClick = { tpTargets.add("1.09800" to "25") }) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("TP")
                }
            }
            tpTargets.forEachIndexed { idx, (price, pct) ->
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    RiskXNumberField("TP ${idx + 1} Price", price, { tpTargets[idx] = it to pct }, modifier = Modifier.weight(1f))
                    RiskXNumberField("Close %", pct, { tpTargets[idx] = price to it }, modifier = Modifier.weight(0.8f))
                    if (tpTargets.size > 1) {
                        IconButton(onClick = { tpTargets.removeAt(idx) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove TP", tint = colors.danger)
                        }
                    }
                }
            }
        }

        when (result) {
            is EngineResult.Error -> ErrorBanner(result.message)
            is EngineResult.Success -> {
                val d = result.data
                GlassCard(borderColor = colors.electricBlue.copy(alpha = 0.5f)) {
                    ProvenanceBadgeRow(result.provenance)
                    Spacer(Modifier.height(8.dp))
                    Text("WEIGHTED AVERAGE ENTRY", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
                    Text(formatNum(d.weightedAverageEntry, 5), style = RiskXMonoLarge, color = colors.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Combined Volume", "${formatNum(d.totalLots, 2)} lots", "Combined Risk", formatMoney(d.combinedRiskAmount, defaultCurrency), rightColor = colors.danger)
                    Spacer(Modifier.height(10.dp))
                    MetricPairRow("Partial / Remaining", "${formatNum(d.partialCloseLots, 2)} / ${formatNum(d.remainingOpenLots, 2)} lots", "Est. Break-Even", formatNum(d.breakEvenPrice, 5))
                    Spacer(Modifier.height(10.dp))
                    Text("Total Projected TP Profit: ${formatMoney(d.totalProjectedTpProfit, defaultCurrency)}", style = RiskXMonoMedium, color = colors.success)
                    d.tpBreakdown.forEachIndexed { idx, tp ->
                        Text("TP${idx + 1} @ ${tp.targetPrice}: close ${tp.lotsClosed} lots → +${formatMoney(tp.projectedProfit, defaultCurrency)}", style = RiskXMonoSmall, color = colors.textSecondary)
                    }
                }
                ExpandableFormulaCard(result.formula)
            }
        }
    }
}

// N. Currency Converter (Live FX API + Explicit Offline Status)
@Composable
fun CurrencyConverterScreen(
    fxState: FxSnapshotState,
    onRefreshFx: (String) -> Unit,
    onBack: () -> Unit,
) {
    val colors = RiskXTheme.colors
    var fromCcy by remember { mutableStateOf("USD") }
    var toCcy by remember { mutableStateOf("EUR") }
    var amountText by remember { mutableStateOf("1000") }
    var manualRateText by remember { mutableStateOf("") }

    val liveRate = resolveConversionRate(fromCcy, toCcy, fxState)
    val isLive = liveRate != null && fxState is FxSnapshotState.Live
    val effectiveRate = if (isLive) liveRate else manualRateText.toDoubleOrNull()
    val sourceLabel = when (fxState) {
        is FxSnapshotState.Live -> fxState.source
        else -> "Manual Entry (Live FX Offline/Unavailable)"
    }
    val updatedLabel = when (fxState) {
        is FxSnapshotState.Live -> fxState.fetchedAtFormatted
        is FxSnapshotState.Loading -> "Fetching..."
        is FxSnapshotState.Offline -> "Offline"
        FxSnapshotState.Idle -> "Not Fetched"
    }

    val result = AdvancedRiskXCalculators.convertCurrency(
        amount = amountText.toDoubleOrNull() ?: 0.0,
        fromCurrency = fromCcy,
        toCurrency = toCcy,
        exchangeRate = effectiveRate,
        sourceLabel = sourceLabel,
        isLiveRate = isLive,
        updatedAtLabel = updatedLabel,
    )

    CalculatorScaffold("Currency Converter", "Live exchange rates with honest offline status", onBack) {
        // Explicit Live / Offline Status Banner
        Surface(
            color = if (isLive) colors.success.copy(alpha = 0.14f) else colors.warning.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, if (isLive) colors.success.copy(alpha = 0.5f) else colors.warning.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (isLive) Icons.Filled.Wifi else Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = if (isLive) colors.success else colors.warning,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = when (fxState) {
                                is FxSnapshotState.Live -> "LIVE FX CONNECTED"
                                is FxSnapshotState.Loading -> "FETCHING LIVE RATES..."
                                is FxSnapshotState.Offline -> "OFFLINE / UNAVAILABLE"
                                FxSnapshotState.Idle -> "IDLE"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLive) colors.success else colors.warning,
                        )
                        Text(
                            text = when (fxState) {
                                is FxSnapshotState.Live -> "${fxState.source} • ${fxState.fetchedAtFormatted}"
                                is FxSnapshotState.Offline -> fxState.reason
                                else -> "Tap refresh to fetch live spot rates."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                        )
                    }
                }
                IconButton(onClick = { onRefreshFx(fromCcy) }) {
                    if (fxState is FxSnapshotState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh FX Rates", tint = colors.electricBlue)
                    }
                }
            }
        }

        GlassCard {
            RiskXNumberField("Amount", amountText, { amountText = it }, suffix = fromCcy)
            Spacer(Modifier.height(10.dp))
            Text("From", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InstrumentCatalog.supportedCurrencies.forEach { c ->
                    FilterChip(selected = fromCcy == c, onClick = { fromCcy = c }, label = { Text(c) })
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    val tmp = fromCcy
                    fromCcy = toCcy
                    toCcy = tmp
                },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = "Swap Currencies")
                Spacer(Modifier.width(6.dp))
                Text("Swap")
            }
            Spacer(Modifier.height(6.dp))
            Text("To", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InstrumentCatalog.supportedCurrencies.forEach { c ->
                    FilterChip(selected = toCcy == c, onClick = { toCcy = c }, label = { Text(c) })
                }
            }
            if (!isLive) {
                Spacer(Modifier.height(10.dp))
                RiskXNumberField("Manual $fromCcy→$toCcy Rate", manualRateText, { manualRateText = it })
            }
        }

        when (result) {
            is EngineResult.Error -> ErrorBanner(result.message)
            is EngineResult.Success -> {
                val d = result.data
                GlassCard(borderColor = colors.electricBlue.copy(alpha = 0.5f)) {
                    ProvenanceBadgeRow(result.provenance)
                    Spacer(Modifier.height(8.dp))
                    Text("${formatNum(d.amount, 2)} ${d.fromCurrency} =", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
                    Text("${formatNum(d.convertedAmount, 4)} ${d.toCurrency}", style = RiskXMonoLarge, color = colors.success)
                    Spacer(Modifier.height(8.dp))
                    Text("Rate: 1 ${d.fromCurrency} = ${formatNum(d.exchangeRate, 6)} ${d.toCurrency}", style = RiskXMonoSmall, color = colors.textSecondary)
                }
                ExpandableFormulaCard(result.formula)
            }
        }
    }
}

// O. Trading Session Calculator (DST-aware)
@Composable
fun TradingSessionCalculatorScreen(
    defaultTimezoneId: String,
    onBack: () -> Unit,
) {
    val colors = RiskXTheme.colors
    var selectedZone by remember { mutableStateOf(defaultTimezoneId.ifBlank { ZoneId.systemDefault().id }) }
    var nowInstant by remember { mutableStateOf(Instant.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowInstant = Instant.now()
            delay(1000L)
        }
    }

    val commonZones = remember {
        listOf(
            ZoneId.systemDefault().id,
            "UTC",
            "America/New_York",
            "Europe/London",
            "Asia/Tokyo",
            "Asia/Kolkata",
            "Australia/Sydney",
        ).distinct()
    }

    val summary = remember(selectedZone, nowInstant) {
        AdvancedRiskXCalculators.calculateTradingSessions(selectedZone, nowInstant)
    }

    CalculatorScaffold("Trading Sessions", "Sydney, Tokyo, London & New York with DST adjustments", onBack) {
        GlassCard(borderColor = colors.electricBlue.copy(alpha = 0.5f)) {
            Text("YOUR LOCAL CLOCK (${summary.userTimezoneId})", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
            Text(summary.userLocalTimeFormatted, style = RiskXMonoLarge, color = colors.textPrimary)
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                commonZones.forEach { z ->
                    FilterChip(selected = selectedZone == z, onClick = { selectedZone = z }, label = { Text(z) })
                }
            }
            if (summary.activeOverlaps.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                summary.activeOverlaps.forEach { overlap ->
                    Surface(
                        color = colors.success.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Text(
                            text = "ACTIVE OVERLAP: $overlap",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.success,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        summary.sessions.forEach { session ->
            val statusColor = if (session.isOpenNow) colors.success else colors.textSecondary
            GlassCard(
                borderColor = if (session.isOpenNow) colors.success.copy(alpha = 0.5f) else colors.borderSubtle,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(session.sessionName, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                        Text(
                            "${session.marketZoneId} • ${if (session.isDaylightSavingActive) "DST Active" else "Standard Time"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                    Surface(
                        color = statusColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = if (session.isOpenNow) "OPEN" else "CLOSED",
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                MetricPairRow(
                    "Your Local Window",
                    "${session.userOpenTimeFormatted} – ${session.userCloseTimeFormatted}",
                    "Next Transition",
                    session.timeUntilNextTransition,
                    rightColor = colors.electricBlue,
                )
            }
        }
    }
}
