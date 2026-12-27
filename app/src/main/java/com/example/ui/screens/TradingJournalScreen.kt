package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.engine.PropFirmAndAnalyticsEngine
import com.example.domain.model.AccountSummaryDomain
import com.example.domain.model.TradeDirection
import com.example.domain.model.TradeRecordDomain
import com.example.ui.components.DirectionToggle
import com.example.ui.components.GlassCard
import com.example.ui.components.RiskXNumberField
import com.example.ui.components.formatMoney
import com.example.ui.components.formatNum
import com.example.ui.theme.RiskXMonoMedium
import com.example.ui.theme.RiskXMonoSmall
import com.example.ui.theme.RiskXTheme
import com.example.util.ReportExporter
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TradingJournalScreen(
    trades: List<TradeRecordDomain>,
    accounts: List<AccountSummaryDomain>,
    currency: String,
    onSaveTrade: (TradeRecordDomain) -> Unit,
    onDeleteTrade: (String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val colors = RiskXTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var outcomeFilter by remember { mutableStateOf("All") } // All, Wins, Losses
    var pairFilter by remember { mutableStateOf("All") }
    var dateFilter by remember { mutableStateOf("All Time") } // All Time, 7D, 30D
    var editingTrade by remember { mutableStateOf<TradeRecordDomain?>(null) }

    val availablePairs = remember(trades) {
        listOf("All") + trades.map { it.symbol }.distinct().sorted()
    }

    val now = System.currentTimeMillis()
    val filteredTrades = remember(trades, searchQuery, outcomeFilter, pairFilter, dateFilter) {
        trades.filter { t ->
            val qOk = searchQuery.isBlank() ||
                t.symbol.contains(searchQuery, ignoreCase = true) ||
                t.strategy.contains(searchQuery, ignoreCase = true) ||
                t.notes.contains(searchQuery, ignoreCase = true)
            val outcomeOk = when (outcomeFilter) {
                "Wins" -> t.profitLoss > 0.0
                "Losses" -> t.profitLoss < 0.0
                else -> true
            }
            val pairOk = pairFilter == "All" || t.symbol.equals(pairFilter, ignoreCase = true)
            val ts = if (t.closedAtMillis > 0L) t.closedAtMillis else t.openedAtMillis
            val dateOk = when (dateFilter) {
                "7D" -> ts >= now - 7L * 86_400_000L
                "30D" -> ts >= now - 30L * 86_400_000L
                else -> true
            }
            qOk && outcomeOk && pairOk && dateOk
        }
    }

    val startingBal = accounts.sumOf { it.startingBalance }.takeIf { it > 0 } ?: 10_000.0
    val filteredMetrics = remember(filteredTrades, startingBal) {
        PropFirmAndAnalyticsEngine.evaluatePerformance(filteredTrades, startingBal)
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ReportExporter.exportTradesCsv(context, uri, filteredTrades, filteredMetrics, currency)
                    .onSuccess { onShowMessage("CSV report exported.") }
                    .onFailure { onShowMessage(it.localizedMessage ?: "CSV export failed.") }
            }
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ReportExporter.exportTradesPdf(context, uri, filteredTrades, filteredMetrics, currency)
                    .onSuccess { onShowMessage("PDF report exported.") }
                    .onFailure { onShowMessage(it.localizedMessage ?: "PDF export failed.") }
            }
        }
    }

    val dateFmt = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("TRADING JOURNAL", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                    Text("${filteredTrades.size} matching trades", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                }
                Button(
                    onClick = {
                        editingTrade = TradeRecordDomain(
                            accountId = accounts.firstOrNull()?.id ?: "default_account",
                            openedAtMillis = System.currentTimeMillis(),
                            closedAtMillis = System.currentTimeMillis(),
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primaryBlue),
                    modifier = Modifier.testTag("add_trade_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Log Trade")
                }
            }
        }

        // Report Summary & Export Card
        item {
            GlassCard(borderColor = colors.primaryBlue.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Filtered Net P/L", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                        Text(
                            formatMoney(filteredMetrics.totalNetPl, currency),
                            style = RiskXMonoMedium,
                            color = if (filteredMetrics.totalNetPl >= 0) colors.success else colors.danger,
                        )
                    }
                    Column {
                        Text("Win Rate", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                        Text("${formatNum(filteredMetrics.winRatePercent, 1)}%", style = RiskXMonoMedium, color = colors.electricBlue)
                    }
                    Column {
                        Text("Weekly / Monthly", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                        Text(
                            "${formatMoney(filteredMetrics.weeklyNetPl, currency)} / ${formatMoney(filteredMetrics.monthlyNetPl, currency)}",
                            style = RiskXMonoSmall,
                            color = colors.textPrimary,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { csvLauncher.launch("riskx_journal_${System.currentTimeMillis()}.csv") },
                        modifier = Modifier.weight(1f).testTag("export_csv_button"),
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export CSV")
                    }
                    OutlinedButton(
                        onClick = { pdfLauncher.launch("riskx_report_${System.currentTimeMillis()}.pdf") },
                        modifier = Modifier.weight(1f).testTag("export_pdf_button"),
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export PDF")
                    }
                }
            }
        }

        // Search & Filters
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search pair, strategy, or notes...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = colors.electricBlue) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.electricBlue,
                    unfocusedBorderColor = colors.borderSubtle,
                    focusedContainerColor = colors.secondaryBackground,
                    unfocusedContainerColor = colors.secondaryBackground,
                ),
                modifier = Modifier.fillMaxWidth().testTag("journal_search_input"),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("All", "Wins", "Losses").forEach { f ->
                    FilterChip(selected = outcomeFilter == f, onClick = { outcomeFilter = f }, label = { Text(f) })
                }
                listOf("All Time", "7D", "30D").forEach { d ->
                    FilterChip(selected = dateFilter == d, onClick = { dateFilter = d }, label = { Text(d) })
                }
                availablePairs.forEach { p ->
                    if (p != "All") {
                        FilterChip(
                            selected = pairFilter == p,
                            onClick = { pairFilter = if (pairFilter == p) "All" else p },
                            label = { Text(p) },
                        )
                    }
                }
            }
        }

        if (filteredTrades.isEmpty()) {
            item {
                GlassCard {
                    Text("No Trades Recorded", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text("Tap \"Log Trade\" to record your setups, risk %, R:R, strategy notes, and chart screenshots.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                }
            }
        }

        items(filteredTrades, key = { it.id.ifBlank { "${it.symbol}_${it.openedAtMillis}" } }) { trade ->
            val pnlColor = if (trade.profitLoss >= 0) colors.success else colors.danger
            val dirColor = if (trade.direction == TradeDirection.BUY) colors.success else colors.danger
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = dirColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = trade.direction.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = dirColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(trade.symbol, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                                if (trade.demoData) {
                                    Spacer(Modifier.width(6.dp))
                                    Text("[DEMO]", style = MaterialTheme.typography.labelSmall, color = colors.warning)
                                }
                            }
                            Text(
                                "${trade.strategy} • ${trade.sessionName} • ${if (trade.openedAtMillis > 0) dateFmt.format(Date(trade.openedAtMillis)) else ""}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }
                    Text(
                        text = "${if (trade.profitLoss >= 0) "+" else ""}${formatMoney(trade.profitLoss, currency)}",
                        style = RiskXMonoMedium,
                        color = pnlColor,
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    "Lots: ${formatNum(trade.lotSize, 2)}  |  Entry: ${trade.entryPrice} → Exit: ${trade.exitPrice}  |  R:R: ${formatNum(trade.rrRatio, 2)}  |  Risk: ${formatNum(trade.riskPercent, 2)}%",
                    style = RiskXMonoSmall,
                    color = colors.textSecondary,
                )

                if (trade.notes.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(trade.notes, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                }

                trade.screenshotUri?.let { uriStr ->
                    Spacer(Modifier.height(8.dp))
                    AsyncImage(
                        model = uriStr,
                        contentDescription = "Trade screenshot",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    IconButton(onClick = { editingTrade = trade }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit Trade", tint = colors.electricBlue)
                    }
                    IconButton(onClick = { onDeleteTrade(trade.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete Trade", tint = colors.danger)
                    }
                }
            }
        }
    }

    editingTrade?.let { initial ->
        TradeEditorDialog(
            initial = initial,
            accounts = accounts,
            onDismiss = { editingTrade = null },
            onSave = {
                onSaveTrade(it)
                editingTrade = null
            },
        )
    }
}

@Composable
private fun TradeEditorDialog(
    initial: TradeRecordDomain,
    accounts: List<AccountSummaryDomain>,
    onDismiss: () -> Unit,
    onSave: (TradeRecordDomain) -> Unit,
) {
    var accountId by remember { mutableStateOf(initial.accountId) }
    var symbol by remember { mutableStateOf(initial.symbol) }
    var direction by remember { mutableStateOf(initial.direction) }
    var entryText by remember { mutableStateOf(if (initial.entryPrice > 0) initial.entryPrice.toString() else "1.08500") }
    var slText by remember { mutableStateOf(if (initial.stopLoss > 0) initial.stopLoss.toString() else "1.08250") }
    var tpText by remember { mutableStateOf(if (initial.takeProfit > 0) initial.takeProfit.toString() else "1.09000") }
    var exitText by remember { mutableStateOf(if (initial.exitPrice > 0) initial.exitPrice.toString() else "1.09000") }
    var lotText by remember { mutableStateOf(initial.lotSize.toString()) }
    var riskPctText by remember { mutableStateOf(initial.riskPercent.toString()) }
    var riskAmtText by remember { mutableStateOf(if (initial.riskAmount > 0) initial.riskAmount.toString() else "100.0") }
    var pnlText by remember { mutableStateOf(initial.profitLoss.toString()) }
    var rrText by remember { mutableStateOf(initial.rrRatio.toString()) }
    var session by remember { mutableStateOf(initial.sessionName) }
    var strategy by remember { mutableStateOf(initial.strategy) }
    var notes by remember { mutableStateOf(initial.notes) }
    var screenshotUri by remember { mutableStateOf(initial.screenshotUri) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) screenshotUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Log Trade" else "Edit Trade") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (accounts.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        accounts.forEach { acc ->
                            FilterChip(selected = accountId == acc.id, onClick = { accountId = acc.id }, label = { Text(acc.name) })
                        }
                    }
                }
                OutlinedTextField(value = symbol, onValueChange = { symbol = it.uppercase() }, label = { Text("Symbol") }, singleLine = true)
                DirectionToggle(direction, { direction = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RiskXNumberField("Entry", entryText, { entryText = it }, modifier = Modifier.weight(1f))
                    RiskXNumberField("Exit", exitText, { exitText = it }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RiskXNumberField("Stop Loss", slText, { slText = it }, modifier = Modifier.weight(1f))
                    RiskXNumberField("Take Profit", tpText, { tpText = it }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RiskXNumberField("Lots", lotText, { lotText = it }, modifier = Modifier.weight(1f))
                    RiskXNumberField("Risk %", riskPctText, { riskPctText = it }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RiskXNumberField("Net P/L", pnlText, { pnlText = it }, modifier = Modifier.weight(1f))
                    RiskXNumberField("R:R", rrText, { rrText = it }, modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Sydney", "Tokyo", "London", "New York").forEach { s ->
                        FilterChip(selected = session == s, onClick = { session = s }, label = { Text(s) })
                    }
                }
                OutlinedTextField(value = strategy, onValueChange = { strategy = it }, label = { Text("Strategy") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Trade Notes") }, maxLines = 3)
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (screenshotUri == null) "Attach Chart Screenshot" else "Screenshot Attached ✓")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(
                        initial.copy(
                            accountId = accountId.ifBlank { "default_account" },
                            symbol = symbol.ifBlank { "EURUSD" },
                            direction = direction,
                            entryPrice = (entryText.toDoubleOrNull() ?: 1.0).coerceAtLeast(0.00001),
                            stopLoss = (slText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                            takeProfit = (tpText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                            exitPrice = (exitText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                            lotSize = (lotText.toDoubleOrNull() ?: 0.01).coerceAtLeast(0.001),
                            riskPercent = (riskPctText.toDoubleOrNull() ?: 1.0).coerceIn(0.0, 100.0),
                            riskAmount = (riskAmtText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                            profitLoss = pnlText.toDoubleOrNull() ?: 0.0,
                            rrRatio = rrText.toDoubleOrNull() ?: 0.0,
                            openedAtMillis = if (initial.openedAtMillis > 0L) initial.openedAtMillis else now,
                            closedAtMillis = if (initial.closedAtMillis > 0L) initial.closedAtMillis else now,
                            sessionName = session,
                            strategy = strategy.ifBlank { "Discretionary" },
                            notes = notes,
                            screenshotUri = screenshotUri,
                            demoData = false,
                        )
                    )
                },
            ) { Text("Save Trade") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
