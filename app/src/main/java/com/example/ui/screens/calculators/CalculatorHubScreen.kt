package com.example.ui.screens.calculators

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassCard
import com.example.ui.theme.RiskXTheme

data class CalculatorCatalogItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val icon: ImageVector,
    val badge: String,
)

object CalculatorRoutes {
    const val RISK_PERCENT = "risk_percent"
    const val LOT_SIZE = "lot_size"
    const val XAUUSD = "xauusd"
    const val PIP = "pip"
    const val PROFIT_LOSS = "profit_loss"
    const val RISK_REWARD = "risk_reward"
    const val DRAWDOWN = "drawdown"
    const val MARGIN = "margin"
    const val SPREAD_COMMISSION = "spread_commission"
    const val SWAP = "swap"
    const val COMPOUNDING = "compounding"
    const val PERFORMANCE = "performance"
    const val ADVANCED_POSITION = "advanced_position"
    const val CURRENCY_CONVERTER = "currency_converter"
    const val SESSIONS = "sessions"
}

@Composable
fun CalculatorHubScreen(
    onOpenCalculator: (String) -> Unit,
) {
    val colors = RiskXTheme.colors
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    val allItems = remember {
        listOf(
            CalculatorCatalogItem(CalculatorRoutes.RISK_PERCENT, "Risk %", "Monetary capital at risk per trade", "Sizing & Gold", Icons.Filled.Percent, "A"),
            CalculatorCatalogItem(CalculatorRoutes.LOT_SIZE, "Lot Size", "Contract & tick-accurate sizing", "Sizing & Gold", Icons.Filled.Calculate, "B"),
            CalculatorCatalogItem(CalculatorRoutes.XAUUSD, "XAUUSD Gold", "Dedicated Gold sizing, BE & partials", "Sizing & Gold", Icons.AutoMirrored.Filled.TrendingUp, "C"),
            CalculatorCatalogItem(CalculatorRoutes.RISK_REWARD, "Risk-to-Reward", "1:1 to 1:4+ & break-even win%", "Sizing & Gold", Icons.Filled.Balance, "F"),
            CalculatorCatalogItem(CalculatorRoutes.ADVANCED_POSITION, "Multi-Entry", "Weighted average, partial close & TPs", "Sizing & Gold", Icons.Filled.Layers, "M"),
            CalculatorCatalogItem(CalculatorRoutes.PIP, "Pip Value", "Majors, Minors, Exotics & JPY pips", "Pips & Costs", Icons.Filled.Timeline, "D"),
            CalculatorCatalogItem(CalculatorRoutes.PROFIT_LOSS, "Profit & Loss", "Net P/L after spread, comm & swap", "Pips & Costs", Icons.AutoMirrored.Filled.ShowChart, "E"),
            CalculatorCatalogItem(CalculatorRoutes.MARGIN, "Margin & Leverage", "Required margin & margin level %", "Pips & Costs", Icons.Filled.AccountBalance, "H"),
            CalculatorCatalogItem(CalculatorRoutes.SPREAD_COMMISSION, "Spread & Comm", "Total execution friction & BE pips", "Pips & Costs", Icons.AutoMirrored.Filled.ReceiptLong, "I"),
            CalculatorCatalogItem(CalculatorRoutes.SWAP, "Overnight Swap", "Broker swap rates & 3x Wednesday", "Pips & Costs", Icons.Filled.NightlightRound, "J"),
            CalculatorCatalogItem(CalculatorRoutes.DRAWDOWN, "Drawdown Guard", "Daily/max DD & recovery % math", "Risk & Growth", Icons.Filled.Shield, "G"),
            CalculatorCatalogItem(CalculatorRoutes.COMPOUNDING, "Compounding", "Period projection & contributions", "Risk & Growth", Icons.Filled.Speed, "K"),
            CalculatorCatalogItem(CalculatorRoutes.PERFORMANCE, "Performance", "Live stats from your Trade Journal", "Risk & Growth", Icons.Filled.Analytics, "L"),
            CalculatorCatalogItem(CalculatorRoutes.CURRENCY_CONVERTER, "FX Converter", "Live rates with offline indicator", "Markets", Icons.Filled.CurrencyExchange, "N"),
            CalculatorCatalogItem(CalculatorRoutes.SESSIONS, "Trading Sessions", "Sydney, Tokyo, London, NY + DST", "Markets", Icons.Filled.Schedule, "O"),
        )
    }

    val categories = listOf("All", "Sizing & Gold", "Pips & Costs", "Risk & Growth", "Markets")
    val filtered = remember(search, selectedCategory, allItems) {
        allItems.filter { item ->
            val catOk = selectedCategory == "All" || item.category == selectedCategory
            val qOk = search.isBlank() ||
                item.title.contains(search, ignoreCase = true) ||
                item.subtitle.contains(search, ignoreCase = true)
            catOk && qOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text("CALCULATOR CENTER", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
        Text("15 contract-aware institutional tools with live formula explanations", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search calculators (e.g. XAUUSD, Margin, Swap)...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = colors.electricBlue) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.electricBlue,
                unfocusedBorderColor = colors.borderSubtle,
                focusedContainerColor = colors.secondaryBackground,
                unfocusedContainerColor = colors.secondaryBackground,
            ),
            modifier = Modifier.fillMaxWidth().testTag("calculator_search_input"),
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) },
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 165.dp),
            contentPadding = PaddingValues(bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(filtered, key = { it.id }) { item ->
                val accent: Color = when (item.category) {
                    "Sizing & Gold" -> colors.electricBlue
                    "Pips & Costs" -> colors.primaryBlue
                    "Risk & Growth" -> colors.success
                    else -> colors.warning
                }
                GlassCard(
                    onClick = { onOpenCalculator(item.id) },
                    modifier = Modifier.testTag("calc_card_${item.id}"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = accent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.title,
                                tint = accent,
                                modifier = Modifier.padding(8.dp),
                            )
                        }
                        Surface(
                            color = colors.secondaryBackground,
                            border = BorderStroke(1.dp, colors.borderSubtle),
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                text = item.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
