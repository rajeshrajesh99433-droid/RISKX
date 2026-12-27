package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.engine.PropChallengeAlertLevel
import com.example.domain.model.DataProvenance
import com.example.ui.components.DemoDataBanner
import com.example.ui.components.EquityCurveChart
import com.example.ui.components.GlassCard
import com.example.ui.components.PerformanceBarChart
import com.example.ui.components.ProvenanceBadgeRow
import com.example.ui.components.WinLossDonutChart
import com.example.ui.components.formatMoney
import com.example.ui.components.formatNum
import com.example.ui.theme.RiskXMonoLarge
import com.example.ui.theme.RiskXMonoMedium
import com.example.ui.theme.RiskXMonoSmall
import com.example.ui.theme.RiskXTheme
import com.example.ui.viewmodel.DashboardAggregate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    aggregate: DashboardAggregate,
    onSelectAccount: (String?) -> Unit,
    onOpenCalculator: (String) -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenPropFirm: () -> Unit,
    onSeedDemo: () -> Unit,
    onClearDemo: () -> Unit,
) {
    val colors = RiskXTheme.colors
    val perf = aggregate.performance
    val currency = aggregate.primaryCurrency
    var analyticsTab by remember { mutableStateOf(0) } // 0=Monthly, 1=Sessions, 2=Pairs, 3=Strategies

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (aggregate.hasDemoData) {
            item {
                DemoDataBanner(onClearDemo = onClearDemo)
            }
        }

        // Alert banners for approaching/breached prop limits
        val alertEvals = aggregate.propEvaluations.filter {
            it.alertLevel == PropChallengeAlertLevel.WARNING || it.alertLevel == PropChallengeAlertLevel.BREACHED
        }
        if (alertEvals.isNotEmpty()) {
            item {
                alertEvals.forEach { eval ->
                    val alertColor = if (eval.alertLevel == PropChallengeAlertLevel.BREACHED) colors.danger else colors.warning
                    Surface(
                        color = alertColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, alertColor.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(14.dp),
                        onClick = onOpenPropFirm,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = alertColor, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(eval.firmName, style = MaterialTheme.typography.titleMedium, color = alertColor)
                                Text(eval.statusMessage, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            }
                        }
                    }
                }
            }
        }

        // Account Filter Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = aggregate.selectedAccountId == null,
                    onClick = { onSelectAccount(null) },
                    label = { Text("All Accounts (${aggregate.accounts.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.primaryBlue.copy(alpha = 0.25f),
                        selectedLabelColor = colors.electricBlue,
                    ),
                )
                aggregate.accounts.forEach { acc ->
                    FilterChip(
                        selected = aggregate.selectedAccountId == acc.id,
                        onClick = { onSelectAccount(acc.id) },
                        label = {
                            Text(if (acc.demoData) "${acc.name} [Demo]" else acc.name)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.primaryBlue.copy(alpha = 0.25f),
                            selectedLabelColor = colors.electricBlue,
                        ),
                    )
                }
            }
        }

        // Empty workspace state
        if (aggregate.accounts.isEmpty()) {
            item {
                GlassCard(borderColor = colors.primaryBlue.copy(alpha = 0.5f)) {
                    Icon(
                        Icons.Filled.AccountBalanceWallet,
                        contentDescription = null,
                        tint = colors.electricBlue,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("No Trading Accounts Yet", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Create your Personal, Demo, Funded, or Prop Challenge account to track live equity, risk exposure, and journal analytics—or load sample demo data to explore.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onOpenAccounts,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primaryBlue),
                            modifier = Modifier.testTag("empty_add_account_button"),
                        ) {
                            Text("Add Account")
                        }
                        OutlinedButton(
                            onClick = onSeedDemo,
                            modifier = Modifier.testTag("empty_load_demo_button"),
                        ) {
                            Text("Load Demo Data", color = colors.electricBlue)
                        }
                    }
                }
            }
        }

        // Hero Account Overview Card
        item {
            GlassCard(borderColor = colors.primaryBlue.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("PORTFOLIO EQUITY", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
                    ProvenanceBadgeRow(
                        listOf(
                            if (aggregate.hasDemoData) DataProvenance.ESTIMATED else DataProvenance.MANUAL_INPUT,
                            DataProvenance.HISTORICAL_JOURNAL,
                        )
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = formatMoney(aggregate.totalEquity, currency),
                    style = RiskXMonoLarge,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(4.dp))
                val netColor = if (perf.totalNetPl >= 0) colors.success else colors.danger
                Text(
                    text = "Closed P/L: ${if (perf.totalNetPl >= 0) "+" else ""}${formatMoney(perf.totalNetPl, currency)}  •  Balance: ${formatMoney(aggregate.totalBalance, currency)}",
                    style = RiskXMonoSmall,
                    color = netColor,
                )
                Spacer(Modifier.height(14.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    maxItemsInEachRow = 3,
                ) {
                    KpiChip("Avail. Margin", formatMoney(aggregate.availableMargin, currency), colors.textPrimary, Modifier.weight(1f))
                    KpiChip("Used Margin", formatMoney(aggregate.usedMargin, currency), colors.textSecondary, Modifier.weight(1f))
                    KpiChip("Open Risk", formatMoney(aggregate.totalOpenRisk, currency), colors.warning, Modifier.weight(1f))
                    KpiChip(
                        "Daily P/L",
                        formatMoney(perf.dailyNetPl, currency),
                        if (perf.dailyNetPl >= 0) colors.success else colors.danger,
                        Modifier.weight(1f),
                    )
                    KpiChip(
                        "Weekly P/L",
                        formatMoney(perf.weeklyNetPl, currency),
                        if (perf.weeklyNetPl >= 0) colors.success else colors.danger,
                        Modifier.weight(1f),
                    )
                    KpiChip(
                        "Monthly P/L",
                        formatMoney(perf.monthlyNetPl, currency),
                        if (perf.monthlyNetPl >= 0) colors.success else colors.danger,
                        Modifier.weight(1f),
                    )
                }
            }
        }

        // Quick Launch Calculators Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickActionPill("Lot Size", Icons.Filled.Calculate, colors.electricBlue) { onOpenCalculator("lot_size") }
                QuickActionPill("XAUUSD Gold", Icons.AutoMirrored.Filled.TrendingUp, colors.warning) { onOpenCalculator("xauusd") }
                QuickActionPill("Risk %", Icons.Filled.Shield, colors.success) { onOpenCalculator("risk_percent") }
                QuickActionPill("Sessions", Icons.Filled.Schedule, colors.primaryBlue) { onOpenCalculator("sessions") }
            }
        }

        // Risk Overview Card
        item {
            val activeAccount = aggregate.accounts.firstOrNull {
                aggregate.selectedAccountId == null || it.id == aggregate.selectedAccountId
            }
            val riskPct = activeAccount?.defaultRiskPercent ?: 1.0
            val riskAmt = aggregate.totalBalance * (riskPct / 100.0)
            val exposurePct = if (aggregate.totalEquity > 0) (aggregate.totalOpenRisk / aggregate.totalEquity) * 100.0 else 0.0
            val primaryEval = aggregate.propEvaluations.firstOrNull()

            GlassCard {
                Text("RISK OVERVIEW", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    maxItemsInEachRow = 2,
                ) {
                    KpiChip("Default Risk %", "${formatNum(riskPct, 2)}%", colors.electricBlue, Modifier.weight(1f))
                    KpiChip("Risk Per Trade", formatMoney(riskAmt, currency), colors.textPrimary, Modifier.weight(1f))
                    KpiChip(
                        "Daily Loss Left",
                        primaryEval?.let { formatMoney(it.dailyLossAllowanceRemaining, currency) } ?: "N/A (No Prop Rule)",
                        colors.success,
                        Modifier.weight(1f),
                    )
                    KpiChip(
                        "Max DD Remaining",
                        primaryEval?.let { formatMoney(it.overallLossAllowanceRemaining, currency) }
                            ?: "Hist. Max DD: ${formatNum(perf.maxDrawdownPercent, 1)}%",
                        colors.warning,
                        Modifier.weight(1f),
                    )
                    KpiChip("Open Risk Exposure", "${formatNum(exposurePct, 2)}%", colors.textPrimary, Modifier.weight(1f))
                    KpiChip("Profit Factor", formatNum(perf.profitFactor, 2), colors.success, Modifier.weight(1f))
                }
            }
        }

        // Equity Curve Chart
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("EQUITY CURVE", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
                    Text("${perf.totalTrades} Trades", style = RiskXMonoSmall, color = colors.textSecondary)
                }
                Spacer(Modifier.height(12.dp))
                EquityCurveChart(points = perf.equityCurve, currency = currency)
            }
        }

        // Win / Loss Ratio Donut + Core Stats
        item {
            GlassCard {
                Text("WIN / LOSS & EXPECTANCY", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
                Spacer(Modifier.height(12.dp))
                WinLossDonutChart(
                    wins = perf.winningTrades,
                    losses = perf.losingTrades,
                    breakEven = perf.breakEvenTrades,
                    winRatePercent = perf.winRatePercent,
                )
                Spacer(Modifier.height(14.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    maxItemsInEachRow = 3,
                ) {
                    KpiChip("Avg R:R", "1 : ${formatNum(perf.averageRR, 2)}", colors.electricBlue, Modifier.weight(1f))
                    KpiChip("Expectancy", formatMoney(perf.expectancy, currency), colors.textPrimary, Modifier.weight(1f))
                    KpiChip("Recovery Factor", formatNum(perf.recoveryFactor, 2), colors.success, Modifier.weight(1f))
                    KpiChip("Avg Win", formatMoney(perf.averageWin, currency), colors.success, Modifier.weight(1f))
                    KpiChip("Avg Loss", formatMoney(perf.averageLoss, currency), colors.danger, Modifier.weight(1f))
                    KpiChip("Streaks (W/L)", "${perf.consecutiveWins}W / ${perf.consecutiveLosses}L", colors.textSecondary, Modifier.weight(1f))
                }
            }
        }

        // Performance Breakdown Charts (Monthly / Session / Pair / Strategy)
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Analytics, contentDescription = null, tint = colors.electricBlue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("PERFORMANCE BREAKDOWN", style = MaterialTheme.typography.labelMedium, color = colors.electricBlue)
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("Monthly", "Sessions", "Instruments", "Strategies").forEachIndexed { idx, title ->
                        FilterChip(
                            selected = analyticsTab == idx,
                            onClick = { analyticsTab = idx },
                            label = { Text(title) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                val items = when (analyticsTab) {
                    0 -> perf.monthlyBuckets
                    1 -> perf.sessionBreakdown
                    2 -> perf.instrumentBreakdown
                    else -> perf.strategyBreakdown
                }
                PerformanceBarChart(items = items, currency = currency)
            }
        }
    }
}

@Composable
private fun KpiChip(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val colors = RiskXTheme.colors
    Surface(
        color = colors.secondaryBackground,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.borderSubtle.copy(alpha = 0.7f)),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary, maxLines = 1)
            Spacer(Modifier.height(3.dp))
            Text(value, style = RiskXMonoMedium.copy(fontWeight = FontWeight.Bold), color = valueColor, maxLines = 1)
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    val colors = RiskXTheme.colors
    Surface(
        onClick = onClick,
        color = colors.cardBackground,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.height(48.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
        }
    }
}
