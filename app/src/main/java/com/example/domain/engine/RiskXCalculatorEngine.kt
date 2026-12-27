package com.example.domain.engine

import com.example.domain.model.DataProvenance
import com.example.domain.model.EngineResult
import com.example.domain.model.FormulaDetails
import com.example.domain.model.InstrumentSpec
import com.example.domain.model.MarginCalculationMethod
import com.example.domain.model.TradeDirection
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.floor

internal fun roundVal(value: Double, decimals: Int = 4): Double {
    if (value.isNaN() || value.isInfinite()) return 0.0
    return BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP).toDouble()
}

internal fun floorToStep(value: Double, step: Double): Double {
    if (step <= 0.0 || value <= 0.0) return 0.0
    val ratio = floor((value + 1e-12) / step)
    return roundVal(ratio * step, 4)
}

internal fun validateDirectionPrices(
    entry: Double,
    stopLoss: Double,
    takeProfit: Double? = null,
    direction: TradeDirection,
): String? {
    if (entry <= 0.0) return "Entry price must be greater than zero."
    if (stopLoss <= 0.0) return "Stop-loss price must be greater than zero."
    if (abs(entry - stopLoss) < 1e-9) return "Stop-loss cannot equal entry price (zero risk distance)."
    when (direction) {
        TradeDirection.BUY -> {
            if (stopLoss >= entry) return "For a BUY position, stop-loss must be below entry price."
            if (takeProfit != null && takeProfit > 0.0 && takeProfit <= entry) {
                return "For a BUY position, take-profit must be above entry price."
            }
        }
        TradeDirection.SELL -> {
            if (stopLoss <= entry) return "For a SELL position, stop-loss must be above entry price."
            if (takeProfit != null && takeProfit > 0.0 && takeProfit >= entry) {
                return "For a SELL position, take-profit must be below entry price."
            }
        }
    }
    return null
}

// A. Risk Percentage Output
data class RiskPercentageOutput(
    val accountBalance: Double,
    val riskPercent: Double,
    val riskAmount: Double,
    val currency: String,
    val remainingBalanceIfStopped: Double,
)

// B. Lot Size Output
data class LotSizeOutput(
    val recommendedLotSize: Double,
    val rawLotSize: Double,
    val riskAmount: Double,
    val stopLossPips: Double,
    val stopLossTicks: Double,
    val priceDistance: Double,
    val units: Double,
    val estimatedLoss: Double,
    val requiredMarginEstimate: Double,
    val belowMinLotWarning: Boolean,
    val accountCurrency: String,
)

// C. XAUUSD Gold Output
data class XauUsdOutput(
    val lotSize: Double,
    val rawLotSize: Double,
    val pipDistance: Double,
    val pointDistance: Double,
    val dollarMove: Double,
    val potentialLoss: Double,
    val potentialProfit: Double?,
    val riskPercentActual: Double,
    val riskRewardRatio: Double?,
    val breakEvenPrice: Double,
    val partialCloseLots: Double,
    val partialRealizedProfit: Double?,
    val remainingLots: Double,
    val accountCurrency: String,
)

// D. Pip Calculator Output
data class PipOutput(
    val symbol: String,
    val pipSize: Double,
    val pipetteSize: Double,
    val pipValuePerStandardLot: Double,
    val pipValueForPosition: Double,
    val pipDistance: Double,
    val pipProfit: Double,
    val pipLoss: Double,
    val accountCurrency: String,
)

// E. Profit & Loss Output
data class ProfitLossOutput(
    val grossProfitLoss: Double,
    val grossProfit: Double,
    val grossLoss: Double,
    val commissionCost: Double,
    val spreadCost: Double,
    val swapCost: Double,
    val netProfitLoss: Double,
    val returnPercent: Double,
    val pipsCaptured: Double,
    val accountCurrency: String,
)

// F. Risk-to-Reward Output
data class RiskRewardOutput(
    val entryPrice: Double,
    val stopLossPrice: Double,
    val takeProfitPrice: Double,
    val riskDistance: Double,
    val rewardDistance: Double,
    val riskAmount: Double,
    val potentialReward: Double,
    val rrRatio: Double,
    val breakEvenWinRatePercent: Double,
    val accountCurrency: String,
)

object CoreRiskXCalculators {

    // A. Risk Percentage Calculator
    fun calculateRiskPercentage(
        accountBalance: Double,
        riskPercent: Double,
        currency: String = "USD",
    ): EngineResult<RiskPercentageOutput> {
        if (accountBalance <= 0.0) return EngineResult.Error("Account balance must be greater than zero.")
        if (riskPercent <= 0.0 || riskPercent > 100.0) {
            return EngineResult.Error("Risk percentage must be between 0.01% and 100%.")
        }
        val riskAmount = roundVal(accountBalance * riskPercent / 100.0, 2)
        val remaining = roundVal((accountBalance - riskAmount).coerceAtLeast(0.0), 2)
        return EngineResult.Success(
            data = RiskPercentageOutput(
                accountBalance = roundVal(accountBalance, 2),
                riskPercent = roundVal(riskPercent, 2),
                riskAmount = riskAmount,
                currency = currency,
                remainingBalanceIfStopped = remaining,
            ),
            formula = FormulaDetails(
                title = "Monetary Risk Per Trade",
                formula = "Risk Amount = Account Balance × (Risk % ÷ 100)",
                substitution = "${roundVal(accountBalance, 2)} × (${roundVal(riskPercent, 2)} ÷ 100) = $riskAmount $currency",
                notes = "Institutional traders typically cap single-trade risk between 0.25% and 2.0% to preserve capital during drawdowns.",
            ),
            provenance = listOf(DataProvenance.MANUAL_INPUT, DataProvenance.ESTIMATED),
        )
    }

    // B. Lot Size Calculator (Contract-Size & Tick-Value Accurate)
    fun calculateLotSize(
        accountBalance: Double,
        riskPercent: Double,
        entryPrice: Double,
        stopLossPrice: Double,
        direction: TradeDirection,
        instrument: InstrumentSpec,
        accountCurrency: String = "USD",
        quoteToAccountRate: Double = 1.0,
        baseToAccountRate: Double = 1.0,
        leverage: Int = 100,
    ): EngineResult<LotSizeOutput> {
        if (accountBalance <= 0.0) return EngineResult.Error("Account balance must be greater than zero.")
        if (riskPercent <= 0.0 || riskPercent > 100.0) return EngineResult.Error("Risk percentage must be between 0.01% and 100%.")
        validateDirectionPrices(entryPrice, stopLossPrice, null, direction)?.let { return EngineResult.Error(it) }
        if (instrument.tickSize <= 0.0 || instrument.tickValue <= 0.0 || instrument.contractSize <= 0.0) {
            return EngineResult.Error("Instrument contract and tick specifications must be positive.")
        }
        if (quoteToAccountRate <= 0.0 || baseToAccountRate <= 0.0) {
            return EngineResult.Error("Currency conversion rates must be greater than zero.")
        }
        if (leverage <= 0) return EngineResult.Error("Leverage must be greater than zero.")

        val riskAmount = accountBalance * riskPercent / 100.0
        val priceDistance = abs(entryPrice - stopLossPrice)
        val ticksDistance = priceDistance / instrument.tickSize
        val pipsDistance = priceDistance / instrument.pipSize
        val tickValueInAccount = instrument.tickValue * quoteToAccountRate
        val lossPerLotInAccount = ticksDistance * tickValueInAccount

        if (lossPerLotInAccount <= 0.0) return EngineResult.Error("Calculated loss per lot cannot be zero.")

        val rawLots = riskAmount / lossPerLotInAccount
        val steppedLots = floorToStep(rawLots, instrument.lotStep).coerceAtMost(instrument.maxLot)
        val belowMin = steppedLots < instrument.minLot
        val effectiveLots = if (belowMin) 0.0 else steppedLots
        val units = effectiveLots * instrument.contractSize
        val estimatedLoss = effectiveLots * lossPerLotInAccount
        val requiredMargin = computeRequiredMargin(
            instrument = instrument,
            lotSize = effectiveLots,
            entryPrice = entryPrice,
            baseToAccountRate = baseToAccountRate,
            leverage = leverage,
        )

        return EngineResult.Success(
            data = LotSizeOutput(
                recommendedLotSize = roundVal(effectiveLots, 2),
                rawLotSize = roundVal(rawLots, 4),
                riskAmount = roundVal(riskAmount, 2),
                stopLossPips = roundVal(pipsDistance, 1),
                stopLossTicks = roundVal(ticksDistance, 1),
                priceDistance = roundVal(priceDistance, 5),
                units = roundVal(units, 2),
                estimatedLoss = roundVal(estimatedLoss, 2),
                requiredMarginEstimate = roundVal(requiredMargin, 2),
                belowMinLotWarning = belowMin,
                accountCurrency = accountCurrency,
            ),
            formula = FormulaDetails(
                title = "Contract-Aware Position Sizing",
                formula = "Lot Size = Risk Amount ÷ (Ticks Distance × Tick Value × Quote→Account FX Rate)",
                substitution = "${roundVal(riskAmount, 2)} ÷ (${roundVal(ticksDistance, 1)} × ${roundVal(instrument.tickValue, 4)} × ${roundVal(quoteToAccountRate, 4)}) = ${roundVal(rawLots, 4)} lots (stepped: ${roundVal(effectiveLots, 2)})",
                notes = "Uses ${instrument.symbol} broker specification: contract size ${instrument.contractSize}, tick size ${instrument.tickSize}, lot step ${instrument.lotStep}. Never uses a generic \$10/pip shortcut.",
            ),
            provenance = buildList {
                add(DataProvenance.MANUAL_INPUT)
                add(DataProvenance.BROKER_SPEC)
                add(DataProvenance.ESTIMATED)
                if (instrument.quoteCurrency != accountCurrency) add(DataProvenance.LIVE_FX)
            },
        )
    }

    // C. XAUUSD Gold Calculator
    fun calculateXauUsd(
        entryPrice: Double,
        stopLossPrice: Double,
        takeProfitPrice: Double?,
        direction: TradeDirection,
        accountBalance: Double,
        riskPercent: Double,
        contractSize: Double = 100.0,
        tickSize: Double = 0.01,
        tickValue: Double = 1.0,
        pipSize: Double = 0.10,
        lotStep: Double = 0.01,
        minLot: Double = 0.01,
        maxLot: Double = 100.0,
        quoteToAccountRate: Double = 1.0,
        partialClosePercent: Double = 50.0,
        commissionPerLotRoundTurn: Double = 7.0,
        accountCurrency: String = "USD",
    ): EngineResult<XauUsdOutput> {
        if (accountBalance <= 0.0) return EngineResult.Error("Account balance must be positive.")
        if (riskPercent <= 0.0 || riskPercent > 100.0) return EngineResult.Error("Risk % must be between 0.01 and 100.")
        validateDirectionPrices(entryPrice, stopLossPrice, takeProfitPrice, direction)?.let {
            return EngineResult.Error(it)
        }
        if (contractSize <= 0.0 || tickSize <= 0.0 || tickValue <= 0.0 || pipSize <= 0.0) {
            return EngineResult.Error("Gold contract size, tick size, tick value, and pip size must be positive.")
        }
        if (quoteToAccountRate <= 0.0) return EngineResult.Error("Currency conversion rate must be positive.")

        val riskBudget = accountBalance * riskPercent / 100.0
        val slMove = abs(entryPrice - stopLossPrice)
        val slTicks = slMove / tickSize
        val slPips = slMove / pipSize
        val lossPerLot = slTicks * tickValue * quoteToAccountRate
        if (lossPerLot <= 0.0) return EngineResult.Error("Invalid stop-loss tick value.")

        val rawLots = riskBudget / lossPerLot
        val lots = floorToStep(rawLots, lotStep).coerceAtMost(maxLot).let { if (it < minLot) 0.0 else it }
        val potentialLoss = lots * lossPerLot
        val actualRiskPercent = if (accountBalance > 0.0) (potentialLoss / accountBalance) * 100.0 else 0.0

        val tpDistance = takeProfitPrice?.takeIf { it > 0.0 }?.let { abs(it - entryPrice) }
        val potentialProfit = tpDistance?.let { (it / tickSize) * tickValue * quoteToAccountRate * lots }
        val rrRatio = tpDistance?.let { it / slMove }

        // Break-even price adjusts entry by commission equivalent per lot
        val valuePerDollarMove = (1.0 / tickSize) * tickValue * quoteToAccountRate
        val commOffset = if (valuePerDollarMove > 0.0) commissionPerLotRoundTurn / valuePerDollarMove else 0.0
        val breakEvenPrice = when (direction) {
            TradeDirection.BUY -> entryPrice + commOffset
            TradeDirection.SELL -> (entryPrice - commOffset).coerceAtLeast(0.0)
        }

        val clampedPartial = partialClosePercent.coerceIn(0.0, 100.0)
        val partialLots = floorToStep(lots * (clampedPartial / 100.0), lotStep)
        val remainingLots = roundVal((lots - partialLots).coerceAtLeast(0.0), 2)
        val partialProfit = potentialProfit?.let { it * (clampedPartial / 100.0) }

        return EngineResult.Success(
            data = XauUsdOutput(
                lotSize = roundVal(lots, 2),
                rawLotSize = roundVal(rawLots, 4),
                pipDistance = roundVal(slPips, 1),
                pointDistance = roundVal(slTicks, 0),
                dollarMove = roundVal(slMove, 2),
                potentialLoss = roundVal(potentialLoss, 2),
                potentialProfit = potentialProfit?.let { roundVal(it, 2) },
                riskPercentActual = roundVal(actualRiskPercent, 2),
                riskRewardRatio = rrRatio?.let { roundVal(it, 2) },
                breakEvenPrice = roundVal(breakEvenPrice, 2),
                partialCloseLots = roundVal(partialLots, 2),
                partialRealizedProfit = partialProfit?.let { roundVal(it, 2) },
                remainingLots = remainingLots,
                accountCurrency = accountCurrency,
            ),
            formula = FormulaDetails(
                title = "XAUUSD Gold Position & Break-Even Formula",
                formula = "Lots = Risk Budget ÷ ((|Entry − SL| ÷ Tick Size) × Tick Value × FX Rate)",
                substitution = "${roundVal(riskBudget, 2)} ÷ (${roundVal(slTicks, 0)} ticks × ${roundVal(tickValue, 2)} × ${roundVal(quoteToAccountRate, 4)}) = ${roundVal(lots, 2)} lots",
                notes = "Contract size: $contractSize oz/lot | Tick: $tickSize = \$$tickValue | Commission break-even offset: ${roundVal(commOffset, 3)}.",
            ),
            provenance = listOf(DataProvenance.MANUAL_INPUT, DataProvenance.BROKER_SPEC, DataProvenance.ESTIMATED),
        )
    }

    // D. Pip Calculator
    fun calculatePip(
        instrument: InstrumentSpec,
        lotSize: Double,
        pipCount: Double,
        accountCurrency: String = "USD",
        quoteToAccountRate: Double = 1.0,
    ): EngineResult<PipOutput> {
        if (lotSize <= 0.0) return EngineResult.Error("Lot size must be greater than zero.")
        if (pipCount < 0.0) return EngineResult.Error("Pip distance cannot be negative.")
        if (instrument.pipSize <= 0.0 || instrument.tickSize <= 0.0 || instrument.tickValue <= 0.0) {
            return EngineResult.Error("Instrument pip and tick specifications must be positive.")
        }
        if (quoteToAccountRate <= 0.0) return EngineResult.Error("Conversion rate must be positive.")

        val ticksPerPip = instrument.pipSize / instrument.tickSize
        val pipValuePerStandardLot = ticksPerPip * instrument.tickValue * quoteToAccountRate
        val pipValueForPosition = pipValuePerStandardLot * lotSize
        val monetaryDelta = pipValueForPosition * pipCount

        return EngineResult.Success(
            data = PipOutput(
                symbol = instrument.symbol,
                pipSize = instrument.pipSize,
                pipetteSize = roundVal(instrument.pipSize / 10.0, 6),
                pipValuePerStandardLot = roundVal(pipValuePerStandardLot, 4),
                pipValueForPosition = roundVal(pipValueForPosition, 4),
                pipDistance = roundVal(pipCount, 2),
                pipProfit = roundVal(monetaryDelta, 2),
                pipLoss = roundVal(monetaryDelta, 2),
                accountCurrency = accountCurrency,
            ),
            formula = FormulaDetails(
                title = "Pip Value Formula (${instrument.symbol})",
                formula = "Pip Value = (Pip Size ÷ Tick Size) × Tick Value × Lot Size × Quote→Account FX",
                substitution = "(${instrument.pipSize} ÷ ${instrument.tickSize}) × ${instrument.tickValue} × $lotSize × ${roundVal(quoteToAccountRate, 4)} = ${roundVal(pipValueForPosition, 4)} $accountCurrency/pip",
                notes = "Supports standard 5-decimal pairs (0.0001 pip), JPY 3-decimal pairs (0.01 pip), metals, and indices with fractional pipette tracking.",
            ),
            provenance = listOf(DataProvenance.BROKER_SPEC, DataProvenance.ESTIMATED),
        )
    }

    // E. Profit and Loss Calculator
    fun calculateProfitLoss(
        entryPrice: Double,
        exitPrice: Double,
        lotSize: Double,
        direction: TradeDirection,
        instrument: InstrumentSpec,
        accountBalance: Double,
        commissionPerLotRoundTurn: Double,
        spreadPips: Double,
        swapAmount: Double,
        quoteToAccountRate: Double = 1.0,
        accountCurrency: String = "USD",
    ): EngineResult<ProfitLossOutput> {
        if (entryPrice <= 0.0 || exitPrice <= 0.0) return EngineResult.Error("Entry and exit prices must be positive.")
        if (lotSize <= 0.0) return EngineResult.Error("Lot size must be positive.")
        if (accountBalance <= 0.0) return EngineResult.Error("Account balance must be positive.")
        if (quoteToAccountRate <= 0.0) return EngineResult.Error("FX rate must be positive.")

        val signedMove = when (direction) {
            TradeDirection.BUY -> exitPrice - entryPrice
            TradeDirection.SELL -> entryPrice - exitPrice
        }
        val ticksMoved = signedMove / instrument.tickSize
        val pipsMoved = signedMove / instrument.pipSize
        val grossPnl = ticksMoved * instrument.tickValue * lotSize * quoteToAccountRate

        val commissionCost = commissionPerLotRoundTurn * lotSize
        val ticksPerPip = instrument.pipSize / instrument.tickSize
        val spreadCost = spreadPips * ticksPerPip * instrument.tickValue * lotSize * quoteToAccountRate
        val netPnl = grossPnl - commissionCost - spreadCost + swapAmount
        val returnPct = (netPnl / accountBalance) * 100.0

        return EngineResult.Success(
            data = ProfitLossOutput(
                grossProfitLoss = roundVal(grossPnl, 2),
                grossProfit = roundVal(grossPnl.coerceAtLeast(0.0), 2),
                grossLoss = roundVal((-grossPnl).coerceAtLeast(0.0), 2),
                commissionCost = roundVal(commissionCost, 2),
                spreadCost = roundVal(spreadCost, 2),
                swapCost = roundVal(swapAmount, 2),
                netProfitLoss = roundVal(netPnl, 2),
                returnPercent = roundVal(returnPct, 2),
                pipsCaptured = roundVal(pipsMoved, 1),
                accountCurrency = accountCurrency,
            ),
            formula = FormulaDetails(
                title = "Net Profit / Loss Breakdown",
                formula = "Net P/L = (Signed Ticks × Tick Value × Lots × FX) − Commission − Spread Cost + Swap",
                substitution = "${roundVal(grossPnl, 2)} − ${roundVal(commissionCost, 2)} − ${roundVal(spreadCost, 2)} + (${roundVal(swapAmount, 2)}) = ${roundVal(netPnl, 2)} $accountCurrency",
                notes = "Positive swap represents a credit; negative swap represents an overnight financing debit.",
            ),
            provenance = listOf(DataProvenance.MANUAL_INPUT, DataProvenance.BROKER_SPEC, DataProvenance.ESTIMATED),
        )
    }

    // F. Risk-to-Reward Calculator (Supports explicit TP or Target RR ratio)
    fun calculateRiskReward(
        entryPrice: Double,
        stopLossPrice: Double,
        takeProfitPrice: Double?,
        targetRrRatio: Double?,
        direction: TradeDirection,
        accountBalance: Double,
        riskPercent: Double,
        accountCurrency: String = "USD",
    ): EngineResult<RiskRewardOutput> {
        validateDirectionPrices(entryPrice, stopLossPrice, takeProfitPrice, direction)?.let {
            return EngineResult.Error(it)
        }
        if (accountBalance <= 0.0 || riskPercent <= 0.0) {
            return EngineResult.Error("Account balance and risk % must be positive.")
        }

        val riskDistance = abs(entryPrice - stopLossPrice)
        val resolvedTp: Double
        val resolvedRr: Double

        if (takeProfitPrice != null && takeProfitPrice > 0.0) {
            resolvedTp = takeProfitPrice
            val rewardDistance = abs(takeProfitPrice - entryPrice)
            resolvedRr = rewardDistance / riskDistance
        } else {
            val ratio = targetRrRatio?.takeIf { it > 0.0 }
                ?: return EngineResult.Error("Provide either a Take-Profit price or a positive Target R:R ratio.")
            resolvedRr = ratio
            resolvedTp = when (direction) {
                TradeDirection.BUY -> entryPrice + riskDistance * ratio
                TradeDirection.SELL -> (entryPrice - riskDistance * ratio).coerceAtLeast(0.00001)
            }
        }

        val rewardDistance = abs(resolvedTp - entryPrice)
        val riskAmount = accountBalance * riskPercent / 100.0
        val potentialReward = riskAmount * resolvedRr
        val breakEvenWinRate = (1.0 / (1.0 + resolvedRr)) * 100.0

        return EngineResult.Success(
            data = RiskRewardOutput(
                entryPrice = roundVal(entryPrice, 5),
                stopLossPrice = roundVal(stopLossPrice, 5),
                takeProfitPrice = roundVal(resolvedTp, 5),
                riskDistance = roundVal(riskDistance, 5),
                rewardDistance = roundVal(rewardDistance, 5),
                riskAmount = roundVal(riskAmount, 2),
                potentialReward = roundVal(potentialReward, 2),
                rrRatio = roundVal(resolvedRr, 2),
                breakEvenWinRatePercent = roundVal(breakEvenWinRate, 1),
                accountCurrency = accountCurrency,
            ),
            formula = FormulaDetails(
                title = "Risk-to-Reward & Expectancy Threshold",
                formula = "R:R = |Take Profit − Entry| ÷ |Entry − Stop Loss|  |  Break-Even Win% = 1 ÷ (1 + R:R)",
                substitution = "1 : ${roundVal(resolvedRr, 2)} → Risk ${roundVal(riskAmount, 2)} vs Reward ${roundVal(potentialReward, 2)} $accountCurrency (Break-even ≥ ${roundVal(breakEvenWinRate, 1)}%)",
                notes = "At 1:2 R:R, a strategy only needs to win 33.4% of trades to break even before commissions.",
            ),
            provenance = listOf(DataProvenance.MANUAL_INPUT, DataProvenance.ESTIMATED),
        )
    }

    internal fun computeRequiredMargin(
        instrument: InstrumentSpec,
        lotSize: Double,
        entryPrice: Double,
        baseToAccountRate: Double,
        leverage: Int,
    ): Double {
        if (lotSize <= 0.0 || leverage <= 0) return 0.0
        val notional = lotSize * instrument.contractSize * entryPrice * baseToAccountRate
        return when (instrument.marginMethod) {
            MarginCalculationMethod.NOTIONAL_DIV_LEVERAGE -> notional / leverage.toDouble()
            MarginCalculationMethod.FIXED_MARGIN_PER_LOT -> lotSize * instrument.fixedMarginPerLot
            MarginCalculationMethod.PERCENTAGE_OF_NOTIONAL -> notional * (instrument.marginPercent / 100.0)
        }
    }
}
