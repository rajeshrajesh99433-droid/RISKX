package com.example.domain.engine

import com.example.domain.model.AccountSummaryDomain
import com.example.domain.model.DrawdownBasis
import com.example.domain.model.DrawdownMode
import com.example.domain.model.PropChallengeDomain
import com.example.domain.model.TradeRecordDomain
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// L. Trading Performance & Dashboard Analytics
data class EquityPoint(
    val index: Int,
    val label: String,
    val equity: Double,
    val timestampMillis: Long,
)

data class BreakdownMetric(
    val key: String,
    val tradeCount: Int,
    val winRatePercent: Double,
    val netPl: Double,
)

data class TradingPerformanceMetrics(
    val totalTrades: Int,
    val winningTrades: Int,
    val losingTrades: Int,
    val breakEvenTrades: Int,
    val winRatePercent: Double,
    val lossRatePercent: Double,
    val averageWin: Double,
    val averageLoss: Double,
    val averageRR: Double,
    val profitFactor: Double,
    val expectancy: Double,
    val maxDrawdownAmount: Double,
    val maxDrawdownPercent: Double,
    val recoveryFactor: Double,
    val totalNetPl: Double,
    val dailyNetPl: Double,
    val weeklyNetPl: Double,
    val monthlyNetPl: Double,
    val consecutiveWins: Int,
    val consecutiveLosses: Int,
    val averageHoldingMinutes: Double,
    val equityCurve: List<EquityPoint>,
    val monthlyBuckets: List<BreakdownMetric>,
    val sessionBreakdown: List<BreakdownMetric>,
    val instrumentBreakdown: List<BreakdownMetric>,
    val strategyBreakdown: List<BreakdownMetric>,
)

enum class PropChallengeAlertLevel {
    HEALTHY,
    WARNING,
    BREACHED,
    PASSED,
}

data class PropChallengeEvaluation(
    val challengeId: String,
    val firmName: String,
    val profitTargetAmount: Double,
    val currentProfitAmount: Double,
    val remainingTargetAmount: Double,
    val progressPercent: Double,
    val dailyLossLimitAmount: Double,
    val dailyLossUsedAmount: Double,
    val dailyLossAllowanceRemaining: Double,
    val dailyLossUsedPercent: Double,
    val overallLossLimitAmount: Double,
    val currentDrawdownAmount: Double,
    val overallLossAllowanceRemaining: Double,
    val overallLossUsedPercent: Double,
    val remainingTradingDays: Int,
    val alertLevel: PropChallengeAlertLevel,
    val statusMessage: String,
)

object PropFirmAndAnalyticsEngine {

    // L. Trading Performance Calculator (from recorded journal trades)
    fun evaluatePerformance(
        trades: List<TradeRecordDomain>,
        startingBalance: Double,
        nowMillis: Long = System.currentTimeMillis(),
    ): TradingPerformanceMetrics {
        if (trades.isEmpty()) {
            return TradingPerformanceMetrics(
                totalTrades = 0,
                winningTrades = 0,
                losingTrades = 0,
                breakEvenTrades = 0,
                winRatePercent = 0.0,
                lossRatePercent = 0.0,
                averageWin = 0.0,
                averageLoss = 0.0,
                averageRR = 0.0,
                profitFactor = 0.0,
                expectancy = 0.0,
                maxDrawdownAmount = 0.0,
                maxDrawdownPercent = 0.0,
                recoveryFactor = 0.0,
                totalNetPl = 0.0,
                dailyNetPl = 0.0,
                weeklyNetPl = 0.0,
                monthlyNetPl = 0.0,
                consecutiveWins = 0,
                consecutiveLosses = 0,
                averageHoldingMinutes = 0.0,
                equityCurve = listOf(EquityPoint(0, "Start", roundVal(startingBalance, 2), nowMillis)),
                monthlyBuckets = emptyList(),
                sessionBreakdown = emptyList(),
                instrumentBreakdown = emptyList(),
                strategyBreakdown = emptyList(),
            )
        }

        val ordered = trades.sortedBy { if (it.closedAtMillis > 0L) it.closedAtMillis else it.openedAtMillis }
        val wins = ordered.filter { it.profitLoss > 0.0 }
        val losses = ordered.filter { it.profitLoss < 0.0 }
        val breakEvens = ordered.filter { it.profitLoss == 0.0 }

        val totalCount = ordered.size
        val winRate = (wins.size.toDouble() / totalCount) * 100.0
        val lossRate = (losses.size.toDouble() / totalCount) * 100.0
        val avgWin = if (wins.isNotEmpty()) wins.sumOf { it.profitLoss } / wins.size else 0.0
        val avgLoss = if (losses.isNotEmpty()) losses.sumOf { kotlin.math.abs(it.profitLoss) } / losses.size else 0.0

        val grossProfit = wins.sumOf { it.profitLoss }
        val grossLoss = losses.sumOf { kotlin.math.abs(it.profitLoss) }
        val profitFactor = when {
            grossLoss > 0.0 -> grossProfit / grossLoss
            grossProfit > 0.0 -> 99.99
            else -> 0.0
        }

        val totalNetPl = ordered.sumOf { it.profitLoss }
        val avgRR = ordered.map { it.rrRatio }.average().let { if (it.isNaN()) 0.0 else it }
        val expectancy = (winRate / 100.0) * avgWin - (lossRate / 100.0) * avgLoss

        // Equity curve & max drawdown
        var runningEquity = startingBalance.coerceAtLeast(0.0)
        var peakEquity = runningEquity
        var maxDdAmount = 0.0
        var maxDdPct = 0.0
        val curve = mutableListOf(EquityPoint(0, "Start", roundVal(runningEquity, 2), ordered.first().openedAtMillis))

        var curWinStreak = 0
        var maxWinStreak = 0
        var curLossStreak = 0
        var maxLossStreak = 0

        ordered.forEachIndexed { idx, t ->
            runningEquity += t.profitLoss
            if (runningEquity > peakEquity) peakEquity = runningEquity
            val dd = (peakEquity - runningEquity).coerceAtLeast(0.0)
            if (dd > maxDdAmount) maxDdAmount = dd
            val ddPct = if (peakEquity > 0.0) (dd / peakEquity) * 100.0 else 0.0
            if (ddPct > maxDdPct) maxDdPct = ddPct

            curve += EquityPoint(
                index = idx + 1,
                label = t.symbol,
                equity = roundVal(runningEquity, 2),
                timestampMillis = if (t.closedAtMillis > 0L) t.closedAtMillis else t.openedAtMillis,
            )

            when {
                t.profitLoss > 0.0 -> {
                    curWinStreak++
                    curLossStreak = 0
                    if (curWinStreak > maxWinStreak) maxWinStreak = curWinStreak
                }
                t.profitLoss < 0.0 -> {
                    curLossStreak++
                    curWinStreak = 0
                    if (curLossStreak > maxLossStreak) maxLossStreak = curLossStreak
                }
                else -> {
                    curWinStreak = 0
                    curLossStreak = 0
                }
            }
        }

        val recoveryFactor = if (maxDdAmount > 0.0) totalNetPl / maxDdAmount else 0.0

        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val weekStart = today.minusDays(6)
        val monthStart = today.withDayOfMonth(1)

        fun tradeDate(t: TradeRecordDomain): LocalDate {
            val ms = if (t.closedAtMillis > 0L) t.closedAtMillis else t.openedAtMillis
            return Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        }

        val dailyPl = ordered.filter { tradeDate(it) == today }.sumOf { it.profitLoss }
        val weeklyPl = ordered.filter { !tradeDate(it).isBefore(weekStart) }.sumOf { it.profitLoss }
        val monthlyPl = ordered.filter { !tradeDate(it).isBefore(monthStart) }.sumOf { it.profitLoss }

        val holdingMinutesList = ordered.mapNotNull { t ->
            if (t.closedAtMillis > t.openedAtMillis && t.openedAtMillis > 0L) {
                (t.closedAtMillis - t.openedAtMillis) / 60_000.0
            } else null
        }
        val avgHold = if (holdingMinutesList.isNotEmpty()) holdingMinutesList.average() else 0.0

        fun groupBreakdown(selector: (TradeRecordDomain) -> String): List<BreakdownMetric> =
            ordered.groupBy(selector).map { (k, group) ->
                val gWins = group.count { it.profitLoss > 0.0 }
                BreakdownMetric(
                    key = k.ifBlank { "Unspecified" },
                    tradeCount = group.size,
                    winRatePercent = roundVal((gWins.toDouble() / group.size) * 100.0, 1),
                    netPl = roundVal(group.sumOf { it.profitLoss }, 2),
                )
            }.sortedByDescending { it.netPl }

        val monthlyBuckets = ordered.groupBy { t ->
            val d = tradeDate(t)
            "${d.year}-${"%02d".format(d.monthValue)}"
        }.toSortedMap().map { (ym, group) ->
            val gWins = group.count { it.profitLoss > 0.0 }
            BreakdownMetric(
                key = ym,
                tradeCount = group.size,
                winRatePercent = roundVal((gWins.toDouble() / group.size) * 100.0, 1),
                netPl = roundVal(group.sumOf { it.profitLoss }, 2),
            )
        }

        return TradingPerformanceMetrics(
            totalTrades = totalCount,
            winningTrades = wins.size,
            losingTrades = losses.size,
            breakEvenTrades = breakEvens.size,
            winRatePercent = roundVal(winRate, 1),
            lossRatePercent = roundVal(lossRate, 1),
            averageWin = roundVal(avgWin, 2),
            averageLoss = roundVal(avgLoss, 2),
            averageRR = roundVal(avgRR, 2),
            profitFactor = roundVal(profitFactor, 2),
            expectancy = roundVal(expectancy, 2),
            maxDrawdownAmount = roundVal(maxDdAmount, 2),
            maxDrawdownPercent = roundVal(maxDdPct, 2),
            recoveryFactor = roundVal(recoveryFactor, 2),
            totalNetPl = roundVal(totalNetPl, 2),
            dailyNetPl = roundVal(dailyPl, 2),
            weeklyNetPl = roundVal(weeklyPl, 2),
            monthlyNetPl = roundVal(monthlyPl, 2),
            consecutiveWins = maxWinStreak,
            consecutiveLosses = maxLossStreak,
            averageHoldingMinutes = roundVal(avgHold, 1),
            equityCurve = curve,
            monthlyBuckets = monthlyBuckets,
            sessionBreakdown = groupBreakdown { it.sessionName },
            instrumentBreakdown = groupBreakdown { it.symbol },
            strategyBreakdown = groupBreakdown { it.strategy },
        )
    }

    // Prop Firm Rule Evaluator
    fun evaluatePropChallenge(
        challenge: PropChallengeDomain,
        linkedAccount: AccountSummaryDomain? = null,
    ): PropChallengeEvaluation {
        val activeBalance = linkedAccount?.currentBalance ?: challenge.currentBalance
        val activeEquity = linkedAccount?.currentEquity ?: challenge.currentEquity
        val measuredValue = when (challenge.drawdownBasis) {
            DrawdownBasis.BALANCE -> activeBalance
            DrawdownBasis.EQUITY -> activeEquity
        }

        val profitTargetAmount = challenge.startingBalance * (challenge.profitTargetPercent / 100.0)
        val currentProfit = measuredValue - challenge.startingBalance
        val remainingTarget = (profitTargetAmount - currentProfit).coerceAtLeast(0.0)
        val progressPct = if (profitTargetAmount > 0.0) {
            ((currentProfit / profitTargetAmount) * 100.0).coerceIn(0.0, 100.0)
        } else 0.0

        val dailyLimitAmount = challenge.dayStartBalance * (challenge.dailyLossLimitPercent / 100.0)
        val dailyLossUsed = (challenge.dayStartBalance - measuredValue).coerceAtLeast(0.0)
        val dailyRemaining = (dailyLimitAmount - dailyLossUsed).coerceAtLeast(0.0)
        val dailyUsedPct = if (dailyLimitAmount > 0.0) (dailyLossUsed / dailyLimitAmount) * 100.0 else 0.0

        val overallReferencePeak = when (challenge.drawdownMode) {
            DrawdownMode.STATIC -> challenge.startingBalance
            DrawdownMode.TRAILING -> maxOf(challenge.startingBalance, challenge.highWaterMark, measuredValue)
        }
        val overallLimitAmount = challenge.startingBalance * (challenge.maxOverallLossPercent / 100.0)
        val overallDrawdownUsed = (overallReferencePeak - measuredValue).coerceAtLeast(0.0)
        val overallRemaining = (overallLimitAmount - overallDrawdownUsed).coerceAtLeast(0.0)
        val overallUsedPct = if (overallLimitAmount > 0.0) (overallDrawdownUsed / overallLimitAmount) * 100.0 else 0.0

        val remainingDays = (challenge.minimumTradingDays - challenge.tradingDaysCompleted).coerceAtLeast(0)

        val alertLevel = when {
            dailyLossUsed >= dailyLimitAmount || overallDrawdownUsed >= overallLimitAmount -> PropChallengeAlertLevel.BREACHED
            currentProfit >= profitTargetAmount && remainingDays == 0 -> PropChallengeAlertLevel.PASSED
            dailyUsedPct >= 75.0 || overallUsedPct >= 75.0 -> PropChallengeAlertLevel.WARNING
            else -> PropChallengeAlertLevel.HEALTHY
        }

        val statusMessage = when (alertLevel) {
            PropChallengeAlertLevel.BREACHED -> "Rule Limit Breached: Review daily or overall drawdown violation."
            PropChallengeAlertLevel.PASSED -> "Challenge Target Achieved & Minimum Trading Days Satisfied."
            PropChallengeAlertLevel.WARNING -> "Approaching Loss Limit (${roundVal(maxOf(dailyUsedPct, overallUsedPct), 1)}% of limit used)."
            PropChallengeAlertLevel.HEALTHY -> "Within Safe Risk Parameters."
        }

        return PropChallengeEvaluation(
            challengeId = challenge.id,
            firmName = challenge.firmName,
            profitTargetAmount = roundVal(profitTargetAmount, 2),
            currentProfitAmount = roundVal(currentProfit, 2),
            remainingTargetAmount = roundVal(remainingTarget, 2),
            progressPercent = roundVal(progressPct, 1),
            dailyLossLimitAmount = roundVal(dailyLimitAmount, 2),
            dailyLossUsedAmount = roundVal(dailyLossUsed, 2),
            dailyLossAllowanceRemaining = roundVal(dailyRemaining, 2),
            dailyLossUsedPercent = roundVal(dailyUsedPct, 1),
            overallLossLimitAmount = roundVal(overallLimitAmount, 2),
            currentDrawdownAmount = roundVal(overallDrawdownUsed, 2),
            overallLossAllowanceRemaining = roundVal(overallRemaining, 2),
            overallLossUsedPercent = roundVal(overallUsedPct, 1),
            remainingTradingDays = remainingDays,
            alertLevel = alertLevel,
            statusMessage = statusMessage,
        )
    }
}
