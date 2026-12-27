package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.engine.PropChallengeAlertLevel
import com.example.domain.engine.PropFirmAndAnalyticsEngine
import com.example.domain.model.AccountSummaryDomain
import com.example.domain.model.DrawdownBasis
import com.example.domain.model.DrawdownMode
import com.example.domain.model.PropChallengeDomain
import com.example.ui.components.GlassCard
import com.example.ui.components.RiskXNumberField
import com.example.ui.components.formatMoney
import com.example.ui.components.formatNum
import com.example.ui.theme.RiskXMonoSmall
import com.example.ui.theme.RiskXTheme

@Composable
fun PropFirmScreen(
    challenges: List<PropChallengeDomain>,
    accounts: List<AccountSummaryDomain>,
    currency: String,
    onSaveChallenge: (PropChallengeDomain) -> Unit,
    onDeleteChallenge: (String) -> Unit,
) {
    val colors = RiskXTheme.colors
    var editingChallenge by remember { mutableStateOf<PropChallengeDomain?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("PROP FIRM GUARD", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                    Text("Custom static/trailing & balance/equity rules", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                }
                Button(
                    onClick = {
                        editingChallenge = PropChallengeDomain(
                            accountId = accounts.firstOrNull()?.id ?: "",
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primaryBlue),
                    modifier = Modifier.testTag("add_prop_challenge_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Challenge")
                }
            }
        }

        if (challenges.isEmpty()) {
            item {
                GlassCard {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = colors.electricBlue, modifier = Modifier.size(34.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("No Prop Challenges Configured", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text("Create a challenge with your firm's exact daily loss limit, overall drawdown type (Static or Trailing), reset timezone, and profit target.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                }
            }
        }

        items(challenges, key = { it.id.ifBlank { it.firmName } }) { ch ->
            val linked = accounts.firstOrNull { it.id == ch.accountId }
            val eval = PropFirmAndAnalyticsEngine.evaluatePropChallenge(ch, linked)
            val statusColor = when (eval.alertLevel) {
                PropChallengeAlertLevel.PASSED -> colors.success
                PropChallengeAlertLevel.HEALTHY -> colors.electricBlue
                PropChallengeAlertLevel.WARNING -> colors.warning
                PropChallengeAlertLevel.BREACHED -> colors.danger
            }

            GlassCard(borderColor = statusColor.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(ch.firmName, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                            if (ch.demoData) {
                                Spacer(Modifier.width(6.dp))
                                Text("[DEMO]", style = MaterialTheme.typography.labelSmall, color = colors.warning)
                            }
                        }
                        Text(
                            "${ch.challengeType} • ${ch.drawdownMode.label} • ${ch.drawdownBasis.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                    Row {
                        IconButton(onClick = { editingChallenge = ch }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit Challenge", tint = colors.electricBlue)
                        }
                        IconButton(onClick = { onDeleteChallenge(ch.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete Challenge", tint = colors.danger)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Surface(
                    color = statusColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (eval.alertLevel == PropChallengeAlertLevel.PASSED) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(eval.statusMessage, style = MaterialTheme.typography.bodyMedium, color = statusColor)
                    }
                }

                Spacer(Modifier.height(12.dp))
                ProgressMetricBar(
                    label = "Profit Target (${formatMoney(eval.currentProfitAmount, currency)} / ${formatMoney(eval.profitTargetAmount, currency)})",
                    trailing = "${formatNum(eval.progressPercent, 1)}% • Left: ${formatMoney(eval.remainingTargetAmount, currency)}",
                    fraction = (eval.progressPercent / 100.0).toFloat(),
                    barColor = colors.success,
                )

                Spacer(Modifier.height(12.dp))
                ProgressMetricBar(
                    label = "Daily Loss Used (${formatMoney(eval.dailyLossUsedAmount, currency)} / ${formatMoney(eval.dailyLossLimitAmount, currency)})",
                    trailing = "Remaining: ${formatMoney(eval.dailyLossAllowanceRemaining, currency)}",
                    fraction = (eval.dailyLossUsedPercent / 100.0).toFloat(),
                    barColor = if (eval.dailyLossUsedPercent >= 75.0) colors.danger else colors.warning,
                )

                Spacer(Modifier.height(12.dp))
                ProgressMetricBar(
                    label = "Overall Drawdown (${formatMoney(eval.currentDrawdownAmount, currency)} / ${formatMoney(eval.overallLossLimitAmount, currency)})",
                    trailing = "Remaining: ${formatMoney(eval.overallLossAllowanceRemaining, currency)}",
                    fraction = (eval.overallLossUsedPercent / 100.0).toFloat(),
                    barColor = if (eval.overallLossUsedPercent >= 75.0) colors.danger else colors.electricBlue,
                )

                Spacer(Modifier.height(10.dp))
                Text(
                    "Trading Days: ${ch.tradingDaysCompleted} / ${ch.minimumTradingDays} (${eval.remainingTradingDays} remaining)  •  Reset: ${"%02d".format(ch.resetTimeHourUtc)}:00 UTC (${ch.timezoneId})",
                    style = RiskXMonoSmall,
                    color = colors.textSecondary,
                )
            }
        }
    }

    editingChallenge?.let { initial ->
        PropChallengeEditorDialog(
            initial = initial,
            accounts = accounts,
            onDismiss = { editingChallenge = null },
            onSave = {
                onSaveChallenge(it)
                editingChallenge = null
            },
        )
    }
}

@Composable
private fun ProgressMetricBar(
    label: String,
    trailing: String,
    fraction: Float,
    barColor: androidx.compose.ui.graphics.Color,
) {
    val colors = RiskXTheme.colors
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            color = barColor,
            trackColor = colors.secondaryBackground,
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
        )
        Spacer(Modifier.height(3.dp))
        Text(trailing, style = RiskXMonoSmall, color = colors.textSecondary)
    }
}

@Composable
private fun PropChallengeEditorDialog(
    initial: PropChallengeDomain,
    accounts: List<AccountSummaryDomain>,
    onDismiss: () -> Unit,
    onSave: (PropChallengeDomain) -> Unit,
) {
    var accountId by remember { mutableStateOf(initial.accountId) }
    var firmName by remember { mutableStateOf(initial.firmName) }
    var challengeType by remember { mutableStateOf(initial.challengeType) }
    var startBal by remember { mutableStateOf(initial.startingBalance.toString()) }
    var targetPct by remember { mutableStateOf(initial.profitTargetPercent.toString()) }
    var dailyPct by remember { mutableStateOf(initial.dailyLossLimitPercent.toString()) }
    var maxPct by remember { mutableStateOf(initial.maxOverallLossPercent.toString()) }
    var minDays by remember { mutableStateOf(initial.minimumTradingDays.toString()) }
    var daysDone by remember { mutableStateOf(initial.tradingDaysCompleted.toString()) }
    var curEq by remember { mutableStateOf(initial.currentEquity.toString()) }
    var dayStart by remember { mutableStateOf(initial.dayStartBalance.toString()) }
    var hwm by remember { mutableStateOf(initial.highWaterMark.toString()) }
    var resetHour by remember { mutableStateOf(initial.resetTimeHourUtc.toString()) }
    var timezoneId by remember { mutableStateOf(initial.timezoneId) }
    var mode by remember { mutableStateOf(initial.drawdownMode) }
    var basis by remember { mutableStateOf(initial.drawdownBasis) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Create Prop Challenge" else "Edit Prop Challenge") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (accounts.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = accountId.isBlank(), onClick = { accountId = "" }, label = { Text("Standalone") })
                        accounts.forEach { acc ->
                            FilterChip(selected = accountId == acc.id, onClick = { accountId = acc.id }, label = { Text(acc.name) })
                        }
                    }
                }
                OutlinedTextField(value = firmName, onValueChange = { firmName = it }, label = { Text("Prop Firm Name") }, singleLine = true)
                OutlinedTextField(value = challengeType, onValueChange = { challengeType = it }, label = { Text("Challenge Phase / Type") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DrawdownMode.entries.forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DrawdownBasis.entries.forEach { b ->
                        FilterChip(selected = basis == b, onClick = { basis = b }, label = { Text(b.label) })
                    }
                }
                RiskXNumberField("Starting Balance", startBal, { startBal = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RiskXNumberField("Target %", targetPct, { targetPct = it }, modifier = Modifier.weight(1f))
                    RiskXNumberField("Daily Limit %", dailyPct, { dailyPct = it }, modifier = Modifier.weight(1f))
                    RiskXNumberField("Max Loss %", maxPct, { maxPct = it }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RiskXNumberField("Min Days", minDays, { minDays = it }, isDecimal = false, modifier = Modifier.weight(1f))
                    RiskXNumberField("Days Done", daysDone, { daysDone = it }, isDecimal = false, modifier = Modifier.weight(1f))
                    RiskXNumberField("Reset UTC Hr", resetHour, { resetHour = it }, isDecimal = false, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = timezoneId, onValueChange = { timezoneId = it }, label = { Text("Firm Timezone (e.g. UTC, Europe/Prague)") }, singleLine = true)
                RiskXNumberField("Current Equity / Balance", curEq, { curEq = it })
                RiskXNumberField("Day Start Balance", dayStart, { dayStart = it })
                RiskXNumberField("High-Water Mark (Trailing)", hwm, { hwm = it })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val startVal = (startBal.toDoubleOrNull() ?: 100_000.0).coerceAtLeast(1.0)
                    val eqVal = (curEq.toDoubleOrNull() ?: startVal).coerceAtLeast(0.0)
                    onSave(
                        initial.copy(
                            accountId = accountId,
                            firmName = firmName.ifBlank { "Prop Firm" },
                            challengeType = challengeType.ifBlank { "Phase 1" },
                            startingBalance = startVal,
                            profitTargetPercent = (targetPct.toDoubleOrNull() ?: 8.0).coerceIn(0.1, 100.0),
                            dailyLossLimitPercent = (dailyPct.toDoubleOrNull() ?: 5.0).coerceIn(0.1, 100.0),
                            maxOverallLossPercent = (maxPct.toDoubleOrNull() ?: 10.0).coerceIn(0.1, 100.0),
                            minimumTradingDays = (minDays.toIntOrNull() ?: 5).coerceIn(0, 365),
                            tradingDaysCompleted = (daysDone.toIntOrNull() ?: 0).coerceAtLeast(0),
                            resetTimeHourUtc = (resetHour.toIntOrNull() ?: 0).coerceIn(0, 23),
                            timezoneId = timezoneId.ifBlank { "UTC" },
                            drawdownMode = mode,
                            drawdownBasis = basis,
                            currentBalance = eqVal,
                            currentEquity = eqVal,
                            dayStartBalance = (dayStart.toDoubleOrNull() ?: startVal).coerceAtLeast(1.0),
                            highWaterMark = (hwm.toDoubleOrNull() ?: startVal).coerceAtLeast(1.0),
                            demoData = false,
                        )
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
