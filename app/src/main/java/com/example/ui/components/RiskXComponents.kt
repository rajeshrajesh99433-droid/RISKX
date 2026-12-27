package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.engine.BreakdownMetric
import com.example.domain.engine.EquityPoint
import com.example.domain.model.DataProvenance
import com.example.domain.model.FormulaDetails
import com.example.domain.model.TradeDirection
import com.example.ui.theme.RiskXMonoMedium
import com.example.ui.theme.RiskXMonoSmall
import com.example.ui.theme.RiskXTheme
import java.text.DecimalFormat
import kotlin.math.abs

fun formatMoney(amount: Double, currency: String = "USD"): String {
    val prefix = when (currency.uppercase()) {
        "USD" -> "$"
        "EUR" -> "€"
        "GBP" -> "£"
        "JPY" -> "¥"
        "INR" -> "₹"
        else -> "$currency "
    }
    val sign = if (amount < 0) "-" else ""
    val fmt = DecimalFormat("#,##0.00")
    return "$sign$prefix${fmt.format(abs(amount))}"
}

fun formatNum(value: Double, decimals: Int = 2): String {
    val pattern = if (decimals <= 0) "#,##0" else "#,##0.${"0".repeat(decimals)}"
    return DecimalFormat(pattern).format(value)
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = RiskXTheme.colors.borderSubtle,
    backgroundColor: Color = RiskXTheme.colors.cardBackground,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val baseModifier = modifier
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(
                    backgroundColor,
                    backgroundColor.copy(alpha = 0.92f),
                )
            )
        )
        .border(1.dp, borderColor, shape)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Column(
        modifier = baseModifier.padding(16.dp),
        content = content,
    )
}

@Composable
fun DemoDataBanner(
    onClearDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RiskXTheme.colors
    Surface(
        color = colors.warning.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = colors.warning, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Demo Portfolio Active — sample figures clearly marked.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onClearDemo,
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.testTag("clear_demo_button"),
            ) {
                Text("Clear", color = colors.warning, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProvenanceBadgeRow(
    provenances: List<DataProvenance>,
    modifier: Modifier = Modifier,
) {
    val colors = RiskXTheme.colors
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        provenances.distinct().forEach { prov ->
            val tint = when (prov) {
                DataProvenance.LIVE_FX -> colors.success
                DataProvenance.BROKER_SPEC -> colors.electricBlue
                DataProvenance.MATHEMATICAL_PROJECTION -> colors.warning
                DataProvenance.HISTORICAL_JOURNAL -> colors.primaryBlue
                else -> colors.textSecondary
            }
            Surface(
                color = tint.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(50),
            ) {
                Text(
                    text = prov.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
fun ExpandableFormulaCard(
    formula: FormulaDetails,
    modifier: Modifier = Modifier,
) {
    val colors = RiskXTheme.colors
    var expanded by remember { mutableStateOf(false) }

    GlassCard(
        modifier = modifier.fillMaxWidth().testTag("formula_details_card"),
        backgroundColor = colors.secondaryBackground,
        onClick = { expanded = !expanded },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    Icons.Filled.Functions,
                    contentDescription = "Formula Details",
                    tint = colors.electricBlue,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Formula Details: ${formula.title}",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = colors.textSecondary,
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                HorizontalDivider(color = colors.borderSubtle)
                Spacer(Modifier.height(10.dp))
                Text("Equation", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                Spacer(Modifier.height(2.dp))
                Text(formula.formula, style = RiskXMonoSmall, color = colors.electricBlue)
                Spacer(Modifier.height(10.dp))
                Text("Live Substitution", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                Spacer(Modifier.height(2.dp))
                Text(formula.substitution, style = RiskXMonoSmall, color = colors.textPrimary)
                Spacer(Modifier.height(10.dp))
                Text(formula.notes, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            }
        }
    }
}

@Composable
fun ErrorBanner(message: String, modifier: Modifier = Modifier) {
    val colors = RiskXTheme.colors
    Surface(
        color = colors.danger.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = colors.danger, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.danger)
        }
    }
}

@Composable
fun DirectionToggle(
    selected: TradeDirection,
    onSelect: (TradeDirection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RiskXTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TradeDirection.entries.forEach { dir ->
            val isSelected = selected == dir
            val accent = if (dir == TradeDirection.BUY) colors.success else colors.danger
            Surface(
                onClick = { onSelect(dir) },
                color = if (isSelected) accent.copy(alpha = 0.2f) else colors.secondaryBackground,
                border = BorderStroke(1.dp, if (isSelected) accent else colors.borderSubtle),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("direction_${dir.name.lowercase()}"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (dir == TradeDirection.BUY) "BUY / LONG" else "SELL / SHORT",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) accent else colors.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
fun RiskPresetChips(
    selectedRiskText: String,
    onSelectRisk: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RiskXTheme.colors
    val presets = listOf("0.25", "0.5", "1.0", "1.5", "2.0", "3.0", "5.0")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        presets.forEach { preset ->
            val active = selectedRiskText.toDoubleOrNull() == preset.toDouble()
            FilterChip(
                selected = active,
                onClick = { onSelectRisk(preset) },
                label = { Text("$preset%", style = RiskXMonoSmall) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.primaryBlue.copy(alpha = 0.25f),
                    selectedLabelColor = colors.electricBlue,
                ),
            )
        }
    }
}

@Composable
fun RiskXNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    isDecimal: Boolean = true,
    testTag: String? = null,
) {
    val colors = RiskXTheme.colors
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            val filtered = raw.filter { ch ->
                ch.isDigit() || (isDecimal && ch == '.') || ch == '-'
            }
            onValueChange(filtered)
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        suffix = suffix?.let { { Text(it, style = RiskXMonoSmall, color = colors.textSecondary) } },
        singleLine = true,
        textStyle = RiskXMonoMedium.copy(color = colors.textPrimary),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isDecimal) KeyboardType.Decimal else KeyboardType.Number
        ),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.electricBlue,
            unfocusedBorderColor = colors.borderSubtle,
            focusedLabelColor = colors.electricBlue,
            unfocusedLabelColor = colors.textSecondary,
            focusedContainerColor = colors.secondaryBackground,
            unfocusedContainerColor = colors.secondaryBackground,
        ),
        modifier = modifier
            .fillMaxWidth()
            .let { if (testTag != null) it.testTag(testTag) else it },
    )
}

@Composable
fun EquityCurveChart(
    points: List<EquityPoint>,
    currency: String,
    modifier: Modifier = Modifier,
) {
    val colors = RiskXTheme.colors
    if (points.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(150.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Record trades in your Journal to generate a live equity curve.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
        return
    }

    val minEq = points.minOf { it.equity }
    val maxEq = points.maxOf { it.equity }
    val range = (maxEq - minEq).takeIf { it > 0.0 } ?: 1.0
    val isUp = points.last().equity >= points.first().equity
    val lineColor = if (isUp) colors.success else colors.danger

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Low: ${formatMoney(minEq, currency)}", style = RiskXMonoSmall, color = colors.textSecondary)
            Text("Peak: ${formatMoney(maxEq, currency)}", style = RiskXMonoSmall, color = lineColor)
        }
        Spacer(Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp),
        ) {
            val w = size.width
            val h = size.height
            val padY = 12.dp.toPx()
            val usableH = (h - padY * 2).coerceAtLeast(1f)

            // Subtle horizontal grid lines
            for (i in 0..3) {
                val y = padY + usableH * (i / 3f)
                drawLine(
                    color = colors.borderSubtle.copy(alpha = 0.5f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            val linePath = Path()
            val fillPath = Path()
            val coords = points.mapIndexed { idx, pt ->
                val x = if (points.size == 1) w / 2f else (idx.toFloat() / (points.size - 1)) * w
                val norm = ((pt.equity - minEq) / range).toFloat()
                val y = padY + usableH * (1f - norm)
                Offset(x, y)
            }

            coords.forEachIndexed { idx, offset ->
                if (idx == 0) {
                    linePath.moveTo(offset.x, offset.y)
                    fillPath.moveTo(offset.x, h)
                    fillPath.lineTo(offset.x, offset.y)
                } else {
                    linePath.lineTo(offset.x, offset.y)
                    fillPath.lineTo(offset.x, offset.y)
                }
            }
            fillPath.lineTo(coords.last().x, h)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    listOf(lineColor.copy(alpha = 0.30f), Color.Transparent)
                ),
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            coords.forEach { pt ->
                drawCircle(color = colors.background, radius = 4.dp.toPx(), center = pt)
                drawCircle(color = lineColor, radius = 2.5.dp.toPx(), center = pt)
            }
        }
    }
}

@Composable
fun WinLossDonutChart(
    wins: Int,
    losses: Int,
    breakEven: Int,
    winRatePercent: Double,
    modifier: Modifier = Modifier,
) {
    val colors = RiskXTheme.colors
    val total = (wins + losses + breakEven).coerceAtLeast(1)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Box(modifier = Modifier.size(110.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(104.dp)) {
                val stroke = 14.dp.toPx()
                val winAngle = (wins.toFloat() / total) * 360f
                val lossAngle = (losses.toFloat() / total) * 360f
                val beAngle = (breakEven.toFloat() / total) * 360f

                if (wins + losses + breakEven == 0) {
                    drawArc(
                        color = colors.borderSubtle,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke),
                    )
                } else {
                    var start = -90f
                    if (winAngle > 0f) {
                        drawArc(
                            color = colors.success,
                            startAngle = start,
                            sweepAngle = winAngle,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Butt),
                        )
                        start += winAngle
                    }
                    if (lossAngle > 0f) {
                        drawArc(
                            color = colors.danger,
                            startAngle = start,
                            sweepAngle = lossAngle,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Butt),
                        )
                        start += lossAngle
                    }
                    if (beAngle > 0f) {
                        drawArc(
                            color = colors.warning,
                            startAngle = start,
                            sweepAngle = beAngle,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Butt),
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${formatNum(winRatePercent, 1)}%", style = RiskXMonoMedium, color = colors.textPrimary)
                Text("WIN RATE", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            LegendItem("Winning Trades", "$wins", colors.success)
            LegendItem("Losing Trades", "$losses", colors.danger)
            LegendItem("Break-Even", "$breakEven", colors.warning)
        }
    }
}

@Composable
private fun LegendItem(label: String, value: String, color: Color) {
    val colors = RiskXTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        }
        Text(value, style = RiskXMonoSmall, color = colors.textPrimary)
    }
}

@Composable
fun PerformanceBarChart(
    items: List<BreakdownMetric>,
    currency: String,
    modifier: Modifier = Modifier,
) {
    val colors = RiskXTheme.colors
    if (items.isEmpty()) {
        Text("No period data yet.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        return
    }
    val maxAbs = items.maxOf { abs(it.netPl) }.coerceAtLeast(1.0)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.take(6).forEach { bucket ->
            val ratio = (abs(bucket.netPl) / maxAbs).toFloat().coerceIn(0.05f, 1f)
            val barColor = if (bucket.netPl >= 0) colors.success else colors.danger
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("${bucket.key} (${bucket.tradeCount} trades)", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    Text(formatMoney(bucket.netPl, currency), style = RiskXMonoSmall, color = barColor)
                }
                Spacer(Modifier.height(4.dp))
                Canvas(modifier = Modifier.fillMaxWidth().height(8.dp)) {
                    drawRoundRect(
                        color = colors.secondaryBackground,
                        size = Size(size.width, size.height),
                    )
                    drawRoundRect(
                        color = barColor,
                        size = Size(size.width * ratio, size.height),
                    )
                }
            }
        }
    }
}
