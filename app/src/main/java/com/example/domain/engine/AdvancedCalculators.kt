package com.example.domain.engine

import com.example.domain.model.DataProvenance
import com.example.domain.model.EngineResult
import com.example.domain.model.FormulaDetails
import com.example.domain.model.InstrumentSpec
import com.example.domain.model.SwapUnit
import com.example.domain.model.TradeDirection
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.pow

// G. Drawdown Output
data class DrawdownOutput(
    val dailyDrawdownAmount: Double,
    val dailyDrawdownPercent: Double,
    val balanceDrawdownAmount: Double,
    val balanceDrawdownPercent: Double,
    val equityDrawdownAmount: Double,
    val equityDrawdownPercent: Double,
    val maxDrawdownPercent: Double,
    val recoveryGainPercentRequired: Double,
    val dailyRemainingAllowance: Double,
    val overallRemainingAllowance: Double,
    val dailyLimitPercentagePointsRemaining: Double,
    val accountCurrency: String,
)

// H. Margin & Leverage Output
data class MarginOutput(
    val notionalExposure: Double,
    val requiredMargin: Double,
    val totalUsedMargin: Double,
    val freeMargin: Double,
    val marginLevelPercent: Double?,
    val effectiveLeverageUsed: Double,
    val accountCurrency: String,
)

// I. Spread & Commission Output
data class SpreadCommissionOutput(
    val spreadInPips: Double,
    val spreadInPoints: Double,
    val spreadMonetaryCost: Double,
    val commissionPerLotRoundTurn: Double,
    val totalCommission: Double,
    val totalTradingCost: Double,
    val breakEvenPips: Double,
    val accountCurrency: String,
)

// J. Swap Output
data class SwapOutput(
    val direction: TradeDirection,
    val overnightNights: Int,
    val tripleSwapEvents: Int,
    val effectiveSwapNights: Int,
    val swapPerNight: Double,
    val totalSwapAmount: Double,
    val isCredit: Boolean,
    val accountCurrency: String,
)

// K. Compounding Output
data class CompoundingPeriod(
    val periodNumber: Int,
    val startingBalance: Double,
    val growthAmount: Double,
    val contribution: Double,
    val endingBalance: Double,
)

data class CompoundingOutput(
    val initialBalance: Double,
    val compoundedBalance: Double,
    val totalContributions: Double,
    val totalGrowth: Double,
    val netGain: Double,
    val totalReturnPercent: Double,
    val schedule: List<CompoundingPeriod>,
    val accountCurrency: String,
)

// M. Advanced Position Output
data class EntryLeg(
    val price: Double,
    val lotSize: Double,
)

data class TakeProfitTarget(
    val price: Double,
    val closePercentOfPosition: Double,
)

data class TakeProfitBreakdown(
    val targetPrice: Double,
    val lotsClosed: Double,
    val projectedProfit: Double,
)

data class AdvancedPositionOutput(
    val totalLots: Double,
    val weightedAverageEntry: Double,
    val combinedRiskAmount: Double,
    val partialCloseLots: Double,
    val remainingOpenLots: Double,
    val breakEvenPrice: Double,
    val tpBreakdown: List<TakeProfitBreakdown>,
    val totalProjectedTpProfit: Double,
    val accountCurrency: String,
)

// N. Currency Conversion Output
data class CurrencyConversionOutput(
    val fromCurrency: String,
    val toCurrency: String,
    val amount: Double,
    val convertedAmount: Double,
    val exchangeRate: Double,
    val sourceLabel: String,
    val isLiveRate: Boolean,
    val updatedAtLabel: String,
)

// O. Trading Session Output
data class TradingSessionStatus(
    val sessionName: String,
    val marketZoneId: String,
    val openHourLocalMarket: Int,
    val closeHourLocalMarket: Int,
    val isDaylightSavingActive: Boolean,
    val isOpenNow: Boolean,
    val userOpenTimeFormatted: String,
    val userCloseTimeFormatted: String,
    val timeUntilNextTransition: String,
)

data class TradingSessionsSummary(
    val userTimezoneId: String,
    val userLocalTimeFormatted: String,
    val sessions: List<TradingSessionStatus>,
    val activeOverlaps: List<String>,
)

object AdvancedRiskXCalculators {

    // G. Drawdown Calculator
    fun calculateDrawdown(
        startingBalance: Double,
        peakBalance: Double,
        currentBalance: Double,
        currentEquity: Double,
        dayStartBalance: Double,
        dailyLimitPercent: Double = 5.0,
        maxOverallLimitPercent: Double = 10.0,
        accountCurrency: String = "USD",
    ): EngineResult<DrawdownOutput> {
        if (startingBalance <= 0.0 || peakBalance <= 0.0 || dayStartBalance <= 0.0) {
            return EngineResult.Error("Starting, peak, and day-start balances must be positive.")
        }
        if (currentBalance < 0.0 || currentEquity < 0.0) {
            return EngineResult.Error("Current balance and equity cannot be negative.")
        }

        val dailyDdAmount = (dayStartBalance - currentEquity).coerceAtLeast(0.0)
        val dailyDdPercent = (dailyDdAmount / dayStartBalance) * 100.0

        val balanceDdAmount = (peakBalance - currentBalance).coerceAtLeast(0.0)
        val balanceDdPercent = (balanceDdAmount / peakBalance) * 100.0

        val equityDdAmount = (peakBalance - currentEquity).coerceAtLeast(0.0)
        val equityDdPercent = (equityDdAmount / peakBalance) * 100.0

        val maxDdPct = maxOf(balanceDdPercent, equityDdPercent)
        val ddFraction = (maxDdPct / 100.0).coerceAtMost(0.9999)
        val recoveryPct = if (ddFraction > 0.0) (ddFraction / (1.0 - ddFraction)) * 100.0 else 0.0

        val dailyMaxAllowance = dayStartBalance * (dailyLimitPercent / 100.0)
        val overallMaxAllowance = startingBalance * (maxOverallLimitPercent / 100.0)
        val overallUsed = (startingBalance - currentEquity).coerceAtLeast(0.0)

        val dailyRemaining = (dailyMaxAllowance - dailyDdAmount).coerceAtLeast(0.0)
        val overallRemaining = (overallMaxAllowance - overallUsed).coerceAtLeast(0.0)
        val dailyPointsRemaining = (dailyLimitPercent - dailyDdPercent).coerceAtLeast(0.0)

        return EngineResult.Success(
            data = DrawdownOutput(
                dailyDrawdownAmount = roundVal(dailyDdAmount, 2),
                dailyDrawdownPercent = roundVal(dailyDdPercent, 2),
                balanceDrawdownAmount = roundVal(balanceDdAmount, 2),
                balanceDrawdownPercent = roundVal(balanceDdPercent, 2),
                equityDrawdownAmount = roundVal(equityDdAmount, 2),
                equityDrawdownPercent = roundVal(equityDdPercent, 2),
                maxDrawdownPercent = roundVal(maxDdPct, 2),
                recoveryGainPercentRequired = roundVal(recoveryPct, 2),
                dailyRemainingAllowance = roundVal(dailyRemaining, 2),
                overallRemainingAllowance = roundVal(overallRemaining, 2),
                dailyLimitPercentagePointsRemaining = roundVal(dailyPointsRemaining, 2),
                accountCurrency = accountCurrency,
            ),
            formula = FormulaDetails(
                title = "Drawdown & Asymmetric Recovery Math",
                formula = "DD% = (Peak − Equity) ÷ Peak × 100  |  Recovery% = DD ÷ (1 − DD)",
                substitution = "Max DD ${roundVal(maxDdPct, 2)}% requires a +${roundVal(recoveryPct, 2)}% gain to recover. Daily limit has ${roundVal(dailyPointsRemaining, 2)} percentage points left (not ${roundVal(dailyPointsRemaining, 2)}% relative).",
                notes = "Distinguishes percentage-point allowance from relative percentage change: a 10% loss requires +11.11% gain, while a 50% loss requires +100% gain.",
            ),
            provenance = listOf(DataProvenance.MANUAL_INPUT, DataProvenance.ESTIMATED),
        )
    }

    // H. Margin & Leverage Calculator
    fun calculateMargin(
        instrument: InstrumentSpec,
        lotSize: Double,
        entryPrice: Double,
        accountBalance: Double,
        accountEquity: Double,
        existingUsedMargin: Double,
        leverage: Int,
        baseToAccountRate: Double = 1.0,
        accountCurrency: String = "USD",
    ): EngineResult<MarginOutput> {
        if (lotSize <= 0.0) return EngineResult.Error("Lot size must be positive.")
        if (entryPrice <= 0.0) return EngineResult.Error("Entry price must be positive.")
        if (leverage <= 0) return EngineResult.Error("Leverage must be greater than zero.")
        if (baseToAccountRate <= 0.0) return EngineResult.Error("FX conversion rate must be positive.")
        if (accountBalance < 0.0 || accountEquity < 0.0 || existingUsedMargin < 0.0) {
            return EngineResult.Error("Balance, equity, and existing margin cannot be negative.")
        }

        val notional = lotSize * instrument.contractSize * entryPrice * baseToAccountRate
        val requiredMargin = CoreRiskXCalculators.computeRequiredMargin(
            instrument = instrument,
            lotSize = lotSize,
            entryPrice = entryPrice,
            baseToAccountRate = baseToAccountRate,
            leverage = leverage,
        )
        val totalUsed = existingUsedMargin + requiredMargin
        val freeMargin = accountEquity - totalUsed
        val marginLevel = if (totalUsed > 0.0) (accountEquity / totalUsed) * 100.0 else null
        val effectiveLeverage = if (accountEquity > 0.0) notional / accountEquity else 0.0

        return EngineResult.Success(
            data = MarginOutput(
                notionalExposure = roundVal(notional, 2),
                requiredMargin = roundVal(requiredMargin, 2),
                totalUsedMargin = roundVal(totalUsed, 2),
                freeMargin = roundVal(freeMargin, 2),
                marginLevelPercent = marginLevel?.let { roundVal(it, 2) },
                effectiveLeverageUsed = roundVal(effectiveLeverage, 2),
                accountCurrency = accountCurrency,
            ),
            formula = FormulaDetails(
                title = "Margin & Effective Exposure (${instrument.marginMethod.name})",
                formula = "Notional = Lots × Contract × Price × FX  |  Margin = Notional ÷ Leverage",
                substitution = "Notional ${roundVal(notional, 2)} ÷ 1:$leverage = ${roundVal(requiredMargin, 2)} $accountCurrency",
                notes = "Margin Level = (Equity ÷ Total Used Margin) × 100%. Maintain healthy margin levels above broker stop-out thresholds.",
            ),
            provenance = listOf(DataProvenance.BROKER_SPEC, DataProvenance.ESTIMATED),
        )
    }

    // I. Spread & Commission Calculator
    fun calculateSpreadAndCommission(
        instrument: InstrumentSpec,
        lotSize: Double,
        spreadPips: Double,
        commissionPerLotOneSide: Double,
        isRoundTurnCommission: Boolean,
        quoteToAccountRate: Double = 1.0,
        accountCurrency: String = "USD",
    ): EngineResult<SpreadCommissionOutput> {
        if (lotSize <= 0.0) return EngineResult.Error("Lot size must be positive.")
        if (spreadPips < 0.0 || commissionPerLotOneSide < 0.0) {
            return EngineResult.Error("Spread and commission cannot be negative.")
        }
        if (quoteToAccountRate <= 0.0) return EngineResult.Error("Conversion rate must be positive.")

        val ticksPerPip = instrument.pipSize / instrument.tickSize
        val spreadPoints = spreadPips * ticksPerPip
        val pipValueForLot = ticksPerPip * instrument.tickValue * lotSize * quoteToAccountRate
        val spreadCost = spreadPips * pipValueForLot

        val roundTurnCommPerLot = if (isRoundTurnCommission) commissionPerLotOneSide else commissionPerLotOneSide * 2.0
        val totalComm = roundTurnCommPerLot * lotSize
        val totalCost = spreadCost + totalComm
        val breakEvenPips = if (pipValueForLot > 0.0) totalCost / pipValueForLot else 0.0

        return EngineResult.Success(
            data = SpreadCommissionOutput(
                spreadInPips = roundVal(spreadPips, 2),
                spreadInPoints = roundVal(spreadPoints, 1),
                spreadMonetaryCost = roundVal(spreadCost, 2),
                commissionPerLotRoundTurn = roundVal(roundTurnCommPerLot, 2),
                totalCommission = roundVal(totalComm, 2),
                totalTradingCost = roundVal(totalCost, 2),
                breakEvenPips = roundVal(breakEvenPips, 2),
                accountCurrency = accountCurrency,
            ),
            formula = FormulaDetails(
                title = "All-In Execution Friction",
                formula = "Total Cost = (Spread Pips × Pip Value) + (Round-Turn Commission × Lots)",
                substitution = "${roundVal(spreadCost, 2)} + ${roundVal(totalComm, 2)} = ${roundVal(totalCost, 2)} $accountCurrency (${roundVal(breakEvenPips, 2)} pips to break even)",
                notes = "Round-turn commission covers both entry and exit legs.",
            ),
            provenance = listOf(DataProvenance.MANUAL_INPUT, DataProvenance.BROKER_SPEC),
        )
    }

    // J. Swap Calculator (Strictly uses user/broker swap rates; never invents rates)
    fun calculateSwap(
        instrument: InstrumentSpec,
        direction: TradeDirection,
        lotSize: Double,
        nights: Int,
        tripleSwapEvents: Int,
        brokerSwapLong: Double,
        brokerSwapShort: Double,
        swapUnit: SwapUnit,
        quoteToAccountRate: Double = 1.0,
        accountCurrency: String = "USD",
    ): EngineResult<SwapOutput> {
        if (lotSize <= 0.0) return EngineResult.Error("Lot size must be positive.")
        if (nights < 0 || tripleSwapEvents < 0) return EngineResult.Error("Overnight periods cannot be negative.")
        if (tripleSwapEvents > nights) return EngineResult.Error("Triple-swap events cannot exceed total overnight periods.")

        val rawRate = if (direction == TradeDirection.BUY) brokerSwapLong else brokerSwapShort
        val effectiveNights = nights + (tripleSwapEvents * 2) // Each triple-swap replaces 1 night with 3 (+2 extra)
        val swapPerNight = when (swapUnit) {
            SwapUnit.ACCOUNT_CURRENCY -> rawRate * lotSize
            SwapUnit.POINTS -> rawRate * instrument.tickValue * lotSize * quoteToAccountRate
        }
        val totalSwap = swapPerNight * effectiveNights

        return EngineResult.Success(
            data = SwapOutput(
                direction = direction,
                overnightNights = nights,
                tripleSwapEvents = tripleSwapEvents,
                effectiveSwapNights = effectiveNights,
                swapPerNight = roundVal(swapPerNight, 2),
                totalSwapAmount = roundVal(totalSwap, 2),
                isCredit = totalSwap >= 0.0,
                accountCurrency = accountCurrency,
            ),
            formula = FormulaDetails(
                title = "Overnight Financing / Swap Estimate",
                formula = "Total Swap = Swap Rate × Lots × (Nights + 2 × Triple-Swap Wednesdays)",
                substitution = "${roundVal(swapPerNight, 2)}/night × $effectiveNights effective nights = ${roundVal(totalSwap, 2)} $accountCurrency",
                notes = "Swap rates are manually entered from your broker's symbol specification sheet and are never invented.",
            ),
            provenance = listOf(DataProvenance.MANUAL_INPUT, DataProvenance.BROKER_SPEC),
        )
    }

    // K. Compounding Calculator (Clearly marked mathematical projection)
    fun calculateCompounding(
        initialBalance: Double,
        growthPercentPerPeriod: Double,
        periods: Int,
        periodicContribution: Double = 0.0,
        accountCurrency: String = "USD",
    ): EngineResult<CompoundingOutput> {
        if (initialBalance <= 0.0) return EngineResult.Error("Initial balance must be positive.")
        if (periods !in 1..120) return EngineResult.Error("Number of periods must be between 1 and 120.")
        if (growthPercentPerPeriod < -99.0 || growthPercentPerPeriod > 500.0) {
            return EngineResult.Error("Growth percentage must be between -99% and 500%.")
        }

        val schedule = mutableListOf<CompoundingPeriod>()
        var current = initialBalance
        var totalContributions = 0.0
        var totalGrowth = 0.0

        for (p in 1..periods) {
            val start = current
            val growth = start * (growthPercentPerPeriod / 100.0)
            val end = (start + growth + periodicContribution).coerceAtLeast(0.0)
            totalGrowth += growth
            totalContributions += periodicContribution
            schedule += CompoundingPeriod(
                periodNumber = p,
                startingBalance = roundVal(start, 2),
                growthAmount = roundVal(growth, 2),
                contribution = roundVal(periodicContribution, 2),
                endingBalance = roundVal(end, 2),
            )
            current = end
        }

        val netGain = current - initialBalance - totalContributions
        val totalReturnPct = ((current - initialBalance) / initialBalance) * 100.0

        return EngineResult.Success(
            data = CompoundingOutput(
                initialBalance = roundVal(initialBalance, 2),
                compoundedBalance = roundVal(current, 2),
                totalContributions = roundVal(totalContributions, 2),
                totalGrowth = roundVal(totalGrowth, 2),
                netGain = roundVal(netGain, 2),
                totalReturnPercent = roundVal(totalReturnPct, 2),
                schedule = schedule,
                accountCurrency = accountCurrency,
            ),
            formula = FormulaDetails(
                title = "Mathematical Compounding Projection",
                formula = "B(n) = B(n−1) × (1 + r) + Contribution",
                substitution = "${roundVal(initialBalance, 2)} compounded at ${roundVal(growthPercentPerPeriod, 2)}% for $periods periods = ${roundVal(current, 2)} $accountCurrency",
                notes = "IMPORTANT: This is a deterministic mathematical projection, NOT a guaranteed or expected trading return.",
            ),
            provenance = listOf(DataProvenance.MATHEMATICAL_PROJECTION),
        )
    }

    // M. Advanced Multi-Entry / Partial-Close Position Calculator
    fun calculateAdvancedPosition(
        direction: TradeDirection,
        instrument: InstrumentSpec,
        legs: List<EntryLeg>,
        stopLossPrice: Double,
        partialClosePercent: Double,
        takeProfitTargets: List<TakeProfitTarget>,
        quoteToAccountRate: Double = 1.0,
        accountCurrency: String = "USD",
    ): EngineResult<AdvancedPositionOutput> {
        val validLegs = legs.filter { it.price > 0.0 && it.lotSize > 0.0 }
        if (validLegs.isEmpty()) return EngineResult.Error("Add at least one valid entry leg with positive price and lot size.")
        if (stopLossPrice <= 0.0) return EngineResult.Error("Stop-loss price must be positive.")
        if (quoteToAccountRate <= 0.0) return EngineResult.Error("FX conversion rate must be positive.")

        val totalLots = validLegs.sumOf { it.lotSize }
        val weightedAvgEntry = validLegs.sumOf { it.price * it.lotSize } / totalLots

        validateDirectionPrices(weightedAvgEntry, stopLossPrice, null, direction)?.let {
            return EngineResult.Error(it)
        }

        val slDistance = abs(weightedAvgEntry - stopLossPrice)
        val combinedRisk = (slDistance / instrument.tickSize) * instrument.tickValue * totalLots * quoteToAccountRate

        val clampedPartial = partialClosePercent.coerceIn(0.0, 100.0)
        val partialLots = floorToStep(totalLots * (clampedPartial / 100.0), instrument.lotStep)
        val remainingLots = (totalLots - partialLots).coerceAtLeast(0.0)

        var unallocatedLots = totalLots
        val tpBreakdown = mutableListOf<TakeProfitBreakdown>()
        for (tp in takeProfitTargets.filter { it.price > 0.0 && it.closePercentOfPosition > 0.0 }) {
            val isValidTp = when (direction) {
                TradeDirection.BUY -> tp.price > weightedAvgEntry
                TradeDirection.SELL -> tp.price < weightedAvgEntry
            }
            if (!isValidTp) return EngineResult.Error("All Take-Profit levels must be in the profitable direction relative to weighted entry (${roundVal(weightedAvgEntry, 5)}).")

            val closeLots = (totalLots * (tp.closePercentOfPosition.coerceIn(0.0, 100.0) / 100.0)).coerceAtMost(unallocatedLots)
            unallocatedLots = (unallocatedLots - closeLots).coerceAtLeast(0.0)
            val profit = (abs(tp.price - weightedAvgEntry) / instrument.tickSize) * instrument.tickValue * closeLots * quoteToAccountRate
            tpBreakdown += TakeProfitBreakdown(
                targetPrice = roundVal(tp.price, 5),
                lotsClosed = roundVal(closeLots, 2),
                projectedProfit = roundVal(profit, 2),
            )
        }

        val totalProjectedTp = tpBreakdown.sumOf { it.projectedProfit }
        val commPerTickUnit = if (instrument.tickValue > 0.0) {
            (instrument.commissionPerLotRoundTurn / (instrument.tickValue * quoteToAccountRate)) * instrument.tickSize
        } else 0.0
        val breakEven = when (direction) {
            TradeDirection.BUY -> weightedAvgEntry + commPerTickUnit
            TradeDirection.SELL -> (weightedAvgEntry - commPerTickUnit).coerceAtLeast(0.0)
        }

        return EngineResult.Success(
            data = AdvancedPositionOutput(
                totalLots = roundVal(totalLots, 2),
                weightedAverageEntry = roundVal(weightedAvgEntry, 5),
                combinedRiskAmount = roundVal(combinedRisk, 2),
                partialCloseLots = roundVal(partialLots, 2),
                remainingOpenLots = roundVal(remainingLots, 2),
                breakEvenPrice = roundVal(breakEven, 5),
                tpBreakdown = tpBreakdown,
                totalProjectedTpProfit = roundVal(totalProjectedTp, 2),
                accountCurrency = accountCurrency,
            ),
            formula = FormulaDetails(
                title = "Weighted Average Entry & Scaled Exits",
                formula = "Avg Entry = Σ(Priceᵢ × Lotᵢ) ÷ Σ(Lotᵢ)",
                substitution = "${validLegs.size} legs totaling ${roundVal(totalLots, 2)} lots → Avg Entry ${roundVal(weightedAvgEntry, 5)}, Combined Risk ${roundVal(combinedRisk, 2)} $accountCurrency",
                notes = "Break-even adjusts weighted average entry for round-turn commission drag.",
            ),
            provenance = listOf(DataProvenance.MANUAL_INPUT, DataProvenance.BROKER_SPEC, DataProvenance.ESTIMATED),
        )
    }

    // N. Currency Converter
    fun convertCurrency(
        amount: Double,
        fromCurrency: String,
        toCurrency: String,
        exchangeRate: Double?,
        sourceLabel: String,
        isLiveRate: Boolean,
        updatedAtLabel: String,
    ): EngineResult<CurrencyConversionOutput> {
        if (amount < 0.0) return EngineResult.Error("Amount cannot be negative.")
        if (exchangeRate == null || exchangeRate <= 0.0) {
            return EngineResult.Error("Exchange rate is unavailable for $fromCurrency → $toCurrency. Connect to internet or enter a manual rate.")
        }
        val converted = amount * exchangeRate
        return EngineResult.Success(
            data = CurrencyConversionOutput(
                fromCurrency = fromCurrency,
                toCurrency = toCurrency,
                amount = roundVal(amount, 2),
                convertedAmount = roundVal(converted, 4),
                exchangeRate = roundVal(exchangeRate, 6),
                sourceLabel = sourceLabel,
                isLiveRate = isLiveRate,
                updatedAtLabel = updatedAtLabel,
            ),
            formula = FormulaDetails(
                title = "Spot Currency Conversion",
                formula = "Converted = Amount × Exchange Rate ($fromCurrency/$toCurrency)",
                substitution = "${roundVal(amount, 2)} $fromCurrency × ${roundVal(exchangeRate, 6)} = ${roundVal(converted, 4)} $toCurrency",
                notes = if (isLiveRate) "Live quote from $sourceLabel ($updatedAtLabel)." else "Manual / offline rate mode. Never treats stale cached values as live.",
            ),
            provenance = listOf(if (isLiveRate) DataProvenance.LIVE_FX else DataProvenance.MANUAL_INPUT),
        )
    }

    // O. Trading Session Calculator (DST-aware)
    fun calculateTradingSessions(
        userTimezoneId: String,
        nowInstant: Instant = Instant.now(),
    ): TradingSessionsSummary {
        val userZone = runCatching { ZoneId.of(userTimezoneId) }.getDefault(ZoneId.systemDefault())
        val userNow = ZonedDateTime.ofInstant(nowInstant, userZone)

        data class SessionSpec(val name: String, val zoneId: String, val openHour: Int, val closeHour: Int)
        val specs = listOf(
            SessionSpec("Sydney", "Australia/Sydney", 8, 17),
            SessionSpec("Tokyo", "Asia/Tokyo", 9, 18),
            SessionSpec("London", "Europe/London", 8, 17),
            SessionSpec("New York", "America/New_York", 8, 17),
        )

        val statuses = specs.map { spec ->
            val marketZone = ZoneId.of(spec.zoneId)
            val marketNow = ZonedDateTime.ofInstant(nowInstant, marketZone)
            val isDst = marketZone.rules.isDaylightSavings(nowInstant)

            val todayOpen = marketNow.toLocalDate().atTime(LocalTime.of(spec.openHour, 0)).atZone(marketZone)
            val todayClose = marketNow.toLocalDate().atTime(LocalTime.of(spec.closeHour, 0)).atZone(marketZone)
            val isWeekday = marketNow.dayOfWeek.value in 1..5
            val isOpen = isWeekday && !marketNow.isBefore(todayOpen) && marketNow.isBefore(todayClose)

            val nextTransition = when {
                isOpen -> Duration.between(marketNow, todayClose)
                marketNow.isBefore(todayOpen) && isWeekday -> Duration.between(marketNow, todayOpen)
                else -> {
                    var nextDay = marketNow.toLocalDate().plusDays(1)
                    while (nextDay.dayOfWeek.value !in 1..5) {
                        nextDay = nextDay.plusDays(1)
                    }
                    Duration.between(marketNow, nextDay.atTime(LocalTime.of(spec.openHour, 0)).atZone(marketZone))
                }
            }
            val hrs = nextTransition.toHours()
            val mins = nextTransition.toMinutes() % 60
            val transitionText = if (isOpen) "Closes in ${hrs}h ${mins}m" else "Opens in ${hrs}h ${mins}m"

            val userOpen = todayOpen.withZoneSameInstant(userZone)
            val userClose = todayClose.withZoneSameInstant(userZone)

            TradingSessionStatus(
                sessionName = spec.name,
                marketZoneId = spec.zoneId,
                openHourLocalMarket = spec.openHour,
                closeHourLocalMarket = spec.closeHour,
                isDaylightSavingActive = isDst,
                isOpenNow = isOpen,
                userOpenTimeFormatted = "%02d:%02d".format(userOpen.hour, userOpen.minute),
                userCloseTimeFormatted = "%02d:%02d".format(userClose.hour, userClose.minute),
                timeUntilNextTransition = transitionText,
            )
        }

        val openNames = statuses.filter { it.isOpenNow }.map { it.sessionName }.toSet()
        val overlaps = buildList {
            if ("Sydney" in openNames && "Tokyo" in openNames) add("Sydney ↔ Tokyo Overlap")
            if ("Tokyo" in openNames && "London" in openNames) add("Tokyo ↔ London Overlap")
            if ("London" in openNames && "New York" in openNames) add("London ↔ New York Peak Overlap")
        }

        return TradingSessionsSummary(
            userTimezoneId = userZone.id,
            userLocalTimeFormatted = "%02d:%02d:%02d".format(userNow.hour, userNow.minute, userNow.second),
            sessions = statuses,
            activeOverlaps = overlaps,
        )
    }

    private fun <T> Result<T>.getDefault(fallback: T): T = getOrElse { fallback }
}
