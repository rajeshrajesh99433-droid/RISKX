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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.remote.UserProfileDoc
import com.example.domain.engine.InstrumentCatalog
import com.example.domain.model.AccountSummaryDomain
import com.example.domain.model.AccountType
import com.example.domain.model.AssetClass
import com.example.domain.model.InstrumentSpec
import com.example.domain.model.MarginCalculationMethod
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOutUser
import com.example.ui.components.GlassCard
import com.example.ui.components.RiskXNumberField
import com.example.ui.components.formatMoney
import com.example.ui.components.formatNum
import com.example.ui.theme.RiskXMonoMedium
import com.example.ui.theme.RiskXMonoSmall
import com.example.ui.theme.RiskXTheme

@Composable
fun AccountsAndSettingsScreen(
    isGuestMode: Boolean,
    profile: UserProfileDoc,
    accounts: List<AccountSummaryDomain>,
    instruments: List<InstrumentSpec>,
    onSaveAccount: (AccountSummaryDomain) -> Unit,
    onDeleteAccount: (String) -> Unit,
    onSaveInstrumentSpec: (String, InstrumentSpec) -> Unit,
    onUpdatePreferences: (
        darkTheme: Boolean,
        defaultCurrency: String,
        timezoneId: String,
        dailyWarningPercent: Double,
        overallWarningPercent: Double,
        journalReminderEnabled: Boolean,
    ) -> Unit,
    onSeedDemo: () -> Unit,
    onClearDemo: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val colors = RiskXTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isSigningIn by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<AccountSummaryDomain?>(null) }
    var editingSpec by remember { mutableStateOf<InstrumentSpec?>(null) }
    var activeSection by remember { mutableStateOf(0) } // 0 = Accounts, 1 = Broker Specs, 2 = Preferences

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("Accounts", "Broker Specs", "Preferences").forEachIndexed { idx, title ->
                    FilterChip(
                        selected = activeSection == idx,
                        onClick = { activeSection = idx },
                        label = { Text(title) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (activeSection == 0) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("TRADING ACCOUNTS", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                    Button(
                        onClick = { editingAccount = AccountSummaryDomain() },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primaryBlue),
                        modifier = Modifier.testTag("add_account_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New")
                    }
                }
            }

            if (accounts.isEmpty()) {
                item {
                    GlassCard {
                        Text("No trading accounts saved.", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text("Add Personal, Demo, Funded, or Prop Challenge accounts to separate analytics and risk rules.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    }
                }
            }

            items(accounts, key = { it.id.ifBlank { it.name } }) { account ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(account.name, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                                if (account.demoData) {
                                    Spacer(Modifier.width(8.dp))
                                    Surface(color = colors.warning.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                                        Text("DEMO", style = MaterialTheme.typography.labelSmall, color = colors.warning, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                            }
                            Text(
                                "${account.type.label} • ${account.brokerName} • 1:${account.leverage} • ${account.currency}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                        Row {
                            IconButton(onClick = { editingAccount = account }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit Account", tint = colors.electricBlue)
                            }
                            IconButton(onClick = { onDeleteAccount(account.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete Account", tint = colors.danger)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Balance", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                            Text(formatMoney(account.currentBalance, account.currency), style = RiskXMonoMedium, color = colors.textPrimary)
                        }
                        Column {
                            Text("Equity", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                            Text(formatMoney(account.currentEquity, account.currency), style = RiskXMonoMedium, color = colors.success)
                        }
                        Column {
                            Text("Risk %", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                            Text("${formatNum(account.defaultRiskPercent, 2)}%", style = RiskXMonoMedium, color = colors.electricBlue)
                        }
                    }
                }
            }
        } else if (activeSection == 1) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("BROKER SPECIFICATION ENGINE", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                        Text("Contract size, tick value & lot steps per symbol.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    }
                    Button(
                        onClick = { editingSpec = InstrumentSpec() },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primaryBlue),
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Custom")
                    }
                }
            }

            items(instruments, key = { "${it.symbol}_${it.id}" }) { spec ->
                GlassCard(onClick = { editingSpec = spec }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("${spec.symbol}  •  ${spec.assetClass.name.replace("_", " ")}", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text(spec.displayName, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        }
                        Icon(Icons.Filled.Edit, contentDescription = "Configure ${spec.symbol}", tint = colors.electricBlue, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Contract: ${formatNum(spec.contractSize, 0)}  |  Tick: ${spec.tickSize} = ${spec.tickValue} ${spec.quoteCurrency}  |  Pip: ${spec.pipSize}  |  Step: ${spec.lotStep}",
                        style = RiskXMonoSmall,
                        color = colors.textSecondary,
                    )
                }
            }
        } else {
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Settings, contentDescription = null, tint = colors.electricBlue, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("PROFILE & PREFERENCES", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(profile.displayName, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    profile.email?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary) }
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = colors.borderSubtle)
                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Dark Institutional Theme", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text("Switch between Obsidian Dark and Clean Light mode", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        }
                        Switch(
                            checked = profile.darkTheme,
                            onCheckedChange = { newDark ->
                                onUpdatePreferences(
                                    newDark,
                                    profile.defaultCurrency,
                                    profile.timezoneId,
                                    profile.dailyWarningPercent,
                                    profile.overallWarningPercent,
                                    profile.journalReminderEnabled,
                                )
                            },
                            modifier = Modifier.testTag("theme_toggle_switch"),
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Journal Review Reminders", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text("Enable daily end-of-session trade logging preference", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        }
                        Switch(
                            checked = profile.journalReminderEnabled,
                            onCheckedChange = { enabled ->
                                onUpdatePreferences(
                                    profile.darkTheme,
                                    profile.defaultCurrency,
                                    profile.timezoneId,
                                    profile.dailyWarningPercent,
                                    profile.overallWarningPercent,
                                    enabled,
                                )
                            },
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Default Account Currency", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InstrumentCatalog.supportedCurrencies.forEach { curr ->
                            FilterChip(
                                selected = profile.defaultCurrency == curr,
                                onClick = {
                                    onUpdatePreferences(
                                        profile.darkTheme,
                                        curr,
                                        profile.timezoneId,
                                        profile.dailyWarningPercent,
                                        profile.overallWarningPercent,
                                        profile.journalReminderEnabled,
                                    )
                                },
                                label = { Text(curr) },
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onSeedDemo, modifier = Modifier.weight(1f)) {
                            Text("Load Demo Data", color = colors.electricBlue)
                        }
                        OutlinedButton(onClick = onClearDemo, modifier = Modifier.weight(1f)) {
                            Text("Clear Demo Data", color = colors.warning)
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    if (isGuestMode) {
                        Button(
                            onClick = {
                                isSigningIn = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isSigningIn = false
                                        onShowMessage("Signed in with Google. Cloud sync active.")
                                    },
                                    onAuthError = { msg ->
                                        isSigningIn = false
                                        onShowMessage(msg)
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        isSigningIn = false
                                    },
                                )
                            },
                            enabled = !isSigningIn,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primaryBlue),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_google_sign_in_button"),
                        ) {
                            Text(if (isSigningIn) "Connecting Google..." else "Sign in with Google for Cloud Sync")
                        }
                    } else {
                        Button(
                            onClick = { signOutUser(credentialManager, scope) },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.danger),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign Out")
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        stringResource(R.string.disclaimer_notice),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }

    editingAccount?.let { initial ->
        AccountEditorDialog(
            initial = initial,
            onDismiss = { editingAccount = null },
            onSave = {
                onSaveAccount(it)
                editingAccount = null
            },
        )
    }

    editingSpec?.let { initial ->
        InstrumentSpecEditorDialog(
            initial = initial,
            onDismiss = { editingSpec = null },
            onSave = { broker, spec ->
                onSaveInstrumentSpec(broker, spec)
                editingSpec = null
            },
        )
    }
}

@Composable
private fun AccountEditorDialog(
    initial: AccountSummaryDomain,
    onDismiss: () -> Unit,
    onSave: (AccountSummaryDomain) -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var broker by remember { mutableStateOf(initial.brokerName) }
    var type by remember { mutableStateOf(initial.type) }
    var currency by remember { mutableStateOf(initial.currency) }
    var startBal by remember { mutableStateOf(initial.startingBalance.toString()) }
    var curBal by remember { mutableStateOf(initial.currentBalance.toString()) }
    var curEq by remember { mutableStateOf(initial.currentEquity.toString()) }
    var usedMargin by remember { mutableStateOf(initial.usedMargin.toString()) }
    var openRisk by remember { mutableStateOf(initial.openRiskAmount.toString()) }
    var leverage by remember { mutableStateOf(initial.leverage.toString()) }
    var riskPct by remember { mutableStateOf(initial.defaultRiskPercent.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "New Trading Account" else "Edit Account") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Account Name") }, singleLine = true)
                OutlinedTextField(value = broker, onValueChange = { broker = it }, label = { Text("Broker Name") }, singleLine = true)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccountType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InstrumentCatalog.supportedCurrencies.take(6).forEach { c ->
                        FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c) })
                    }
                }
                RiskXNumberField("Starting Balance", startBal, { startBal = it }, suffix = currency)
                RiskXNumberField("Current Balance", curBal, { curBal = it }, suffix = currency)
                RiskXNumberField("Current Equity", curEq, { curEq = it }, suffix = currency)
                RiskXNumberField("Used Margin", usedMargin, { usedMargin = it }, suffix = currency)
                RiskXNumberField("Open Risk", openRisk, { openRisk = it }, suffix = currency)
                RiskXNumberField("Leverage (1:X)", leverage, { leverage = it }, isDecimal = false)
                RiskXNumberField("Default Risk %", riskPct, { riskPct = it }, suffix = "%")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.ifBlank { "Trading Account" },
                            brokerName = broker.ifBlank { "Broker" },
                            type = type,
                            currency = currency,
                            startingBalance = (startBal.toDoubleOrNull() ?: 10_000.0).coerceAtLeast(1.0),
                            currentBalance = (curBal.toDoubleOrNull() ?: 10_000.0).coerceAtLeast(0.0),
                            currentEquity = (curEq.toDoubleOrNull() ?: curBal.toDoubleOrNull() ?: 10_000.0).coerceAtLeast(0.0),
                            usedMargin = (usedMargin.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                            openRiskAmount = (openRisk.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                            leverage = (leverage.toIntOrNull() ?: 100).coerceIn(1, 2000),
                            defaultRiskPercent = (riskPct.toDoubleOrNull() ?: 1.0).coerceIn(0.01, 100.0),
                            demoData = false,
                        )
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun InstrumentSpecEditorDialog(
    initial: InstrumentSpec,
    onDismiss: () -> Unit,
    onSave: (String, InstrumentSpec) -> Unit,
) {
    var brokerName by remember { mutableStateOf("Custom Broker") }
    var symbol by remember { mutableStateOf(initial.symbol) }
    var displayName by remember { mutableStateOf(initial.displayName) }
    var assetClass by remember { mutableStateOf(initial.assetClass) }
    var baseCcy by remember { mutableStateOf(initial.baseCurrency) }
    var quoteCcy by remember { mutableStateOf(initial.quoteCurrency) }
    var contractSize by remember { mutableStateOf(initial.contractSize.toString()) }
    var tickSize by remember { mutableStateOf(initial.tickSize.toString()) }
    var tickValue by remember { mutableStateOf(initial.tickValue.toString()) }
    var pipSize by remember { mutableStateOf(initial.pipSize.toString()) }
    var lotStep by remember { mutableStateOf(initial.lotStep.toString()) }
    var commission by remember { mutableStateOf(initial.commissionPerLotRoundTurn.toString()) }
    var marginMethod by remember { mutableStateOf(initial.marginMethod) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Broker Spec: ${initial.symbol}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(value = brokerName, onValueChange = { brokerName = it }, label = { Text("Broker Profile Name") }, singleLine = true)
                OutlinedTextField(value = symbol, onValueChange = { symbol = it.uppercase() }, label = { Text("Symbol (e.g. XAUUSD)") }, singleLine = true)
                OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Description") }, singleLine = true)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssetClass.entries.forEach { ac ->
                        FilterChip(selected = assetClass == ac, onClick = { assetClass = ac }, label = { Text(ac.name) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = baseCcy, onValueChange = { baseCcy = it.uppercase() }, label = { Text("Base") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = quoteCcy, onValueChange = { quoteCcy = it.uppercase() }, label = { Text("Quote") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                RiskXNumberField("Contract Size (Units/Lot)", contractSize, { contractSize = it })
                RiskXNumberField("Tick Size", tickSize, { tickSize = it })
                RiskXNumberField("Tick Value (Quote CCY)", tickValue, { tickValue = it })
                RiskXNumberField("Pip Size", pipSize, { pipSize = it })
                RiskXNumberField("Lot Step", lotStep, { lotStep = it })
                RiskXNumberField("Commission / Lot (Round-Turn)", commission, { commission = it })
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MarginCalculationMethod.entries.forEach { mm ->
                        FilterChip(selected = marginMethod == mm, onClick = { marginMethod = mm }, label = { Text(mm.name) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        brokerName.ifBlank { "Custom Broker" },
                        initial.copy(
                            symbol = symbol.ifBlank { "CUSTOM" },
                            displayName = displayName.ifBlank { symbol },
                            assetClass = assetClass,
                            baseCurrency = baseCcy.ifBlank { "USD" },
                            quoteCurrency = quoteCcy.ifBlank { "USD" },
                            contractSize = (contractSize.toDoubleOrNull() ?: 100_000.0).coerceAtLeast(0.0001),
                            tickSize = (tickSize.toDoubleOrNull() ?: 0.00001).coerceAtLeast(0.000001),
                            tickValue = (tickValue.toDoubleOrNull() ?: 1.0).coerceAtLeast(0.000001),
                            pipSize = (pipSize.toDoubleOrNull() ?: 0.0001).coerceAtLeast(0.000001),
                            lotStep = (lotStep.toDoubleOrNull() ?: 0.01).coerceAtLeast(0.001),
                            commissionPerLotRoundTurn = (commission.toDoubleOrNull() ?: 7.0).coerceAtLeast(0.0),
                            marginMethod = marginMethod,
                        )
                    )
                },
            ) { Text("Save Spec") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
