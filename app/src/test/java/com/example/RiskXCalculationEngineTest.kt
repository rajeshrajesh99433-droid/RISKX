package com.example

import com.example.domain.engine.AdvancedRiskXCalculators
import com.example.domain.engine.CoreRiskXCalculators
import com.example.domain.engine.EntryLeg
import com.example.domain.engine.InstrumentCatalog
import com.example.domain.engine.PropChallengeAlertLevel
import com.example.domain.engine.PropFirmAndAnalyticsEngine
import com.example.domain.engine.TakeProfitTarget
import com.example.domain.model.DrawdownBasis
import com.example.domain.model.DrawdownMode
import com.example.domain.model.EngineResult
import com.example.domain.model.PropChallengeDomain
import com.example.domain.model.SwapUnit
import com.example.domain.model.TradeDirection
import com.example.domain.model.TradeRecordDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class RiskXCalculationEngineTest {

    private val eurusd = InstrumentCatalog.defaultInstruments.first { it.symbol == "EURUSD" }
    private val usdjpy = InstrumentCatalog.defaultInstruments.first { it.symbol == "USDJPY" }
    private val xauusd = InstrumentCatalog.defaultInstruments.first { it.symbol == "XAUUSD" }

    @Test
    fun `calculator A risk percentage matches exact capital formula`() {
        val res = CoreRiskXCalculators.calculateRiskPercentage(
            accountBalance = 1_000.0,
            riskPercent = 1.0,
            currency = "USD",
        ) as EngineResult.Success
        assertEquals(10.0, res.data.riskAmount, 0.001)
        assertEquals(990.0, res.data.remainingBalanceIfStopped, 0.001)

        val invalid = CoreRiskXCalculators.calculateRiskPercentage(accountBalance = -100.0, riskPercent = 1.0)
        assertTrue(invalid is EngineResult.Error)
    }

    @Test
    fun `calculator B lot size uses instrument contract size and FX rate`() {
        // $10,000 balance, 1% risk = $100; EURUSD 20 pip SL (0.00200 = 200 ticks * $1 = $200/lot) -> 0.50 lots
        val eurRes = CoreRiskXCalculators.calculateLotSize(
            accountBalance = 10_000.0,
            riskPercent = 1.0,
            entryPrice = 1.08500,
            stopLossPrice = 1.08300,
            direction = TradeDirection.BUY,
            instrument = eurusd,
            accountCurrency = "USD",
            quoteToAccountRate = 1.0,
            baseToAccountRate = 1.085,
            leverage = 100,
        ) as EngineResult.Success
        assertEquals(0.50, eurRes.data.recommendedLotSize, 0.001)
        assertEquals(20.0, eurRes.data.stopLossPips, 0.01)
        assertEquals(100.0, eurRes.data.estimatedLoss, 0.01)
        assertFalse(eurRes.data.belowMinLotWarning)

        // Custom broker spec with smaller contract size (10,000 mini contract) must NOT assume 100,000
        val customSpec = eurusd.copy(contractSize = 10_000.0, tickValue = 0.1)
        val customRes = CoreRiskXCalculators.calculateLotSize(
            accountBalance = 10_000.0,
            riskPercent = 1.0,
            entryPrice = 1.08500,
            stopLossPrice = 1.08300,
            direction = TradeDirection.BUY,
            instrument = customSpec,
        ) as EngineResult.Success
        assertEquals(5.00, customRes.data.recommendedLotSize, 0.001)

        // Direction guard: BUY with SL above entry returns error
        val invalidDir = CoreRiskXCalculators.calculateLotSize(
            accountBalance = 10_000.0,
            riskPercent = 1.0,
            entryPrice = 1.08500,
            stopLossPrice = 1.09000,
            direction = TradeDirection.BUY,
            instrument = eurusd,
        )
        assertTrue(invalidDir is EngineResult.Error)
    }

    @Test
    fun `calculator C XAUUSD calculates gold lots, RR, break-even and partials`() {
        // $10,000 balance, 1% = $100 risk. Entry 2650, SL 2640 ($10 move = 1000 ticks * $1 = $1000/lot) -> 0.10 lots
        val goldRes = CoreRiskXCalculators.calculateXauUsd(
            entryPrice = 2650.0,
            stopLossPrice = 2640.0,
            takeProfitPrice = 2680.0,
            direction = TradeDirection.BUY,
            accountBalance = 10_000.0,
            riskPercent = 1.0,
            contractSize = xauusd.contractSize,
            tickSize = xauusd.tickSize,
            tickValue = xauusd.tickValue,
            pipSize = xauusd.pipSize,
            partialClosePercent = 50.0,
            commissionPerLotRoundTurn = 7.0,
        ) as EngineResult.Success

        assertEquals(0.10, goldRes.data.lotSize, 0.001)
        assertEquals(100.0, goldRes.data.pipDistance, 0.1)
        assertEquals(100.0, goldRes.data.potentialLoss, 0.01)
        assertEquals(300.0, goldRes.data.potentialProfit!!, 0.01)
        assertEquals(3.0, goldRes.data.riskRewardRatio!!, 0.01)
        assertEquals(0.05, goldRes.data.partialCloseLots, 0.001)
        assertEquals(0.05, goldRes.data.remainingLots, 0.001)
        assertTrue(goldRes.data.breakEvenPrice > 2650.0)
    }

    @Test
    fun `calculator D and E pip value and net profit loss account for commissions and spread`() {
        // USDJPY: 1 tick = 0.001 = 100 JPY; 1 pip = 0.01 = 1000 JPY. At USDJPY=150, 1 JPY = 1/150 USD -> $6.6667/pip
        val jpyPip = CoreRiskXCalculators.calculatePip(
            instrument = usdjpy,
            lotSize = 1.0,
            pipCount = 30.0,
            accountCurrency = "USD",
            quoteToAccountRate = 1.0 / 150.0,
        ) as EngineResult.Success
        assertEquals(6.6667, jpyPip.data.pipValuePerStandardLot, 0.01)
        assertEquals(200.0, jpyPip.data.pipProfit, 0.05)

        val pnl = CoreRiskXCalculators.calculateProfitLoss(
            entryPrice = 1.08000,
            exitPrice = 1.08500,
            lotSize = 1.0,
            direction = TradeDirection.BUY,
            instrument = eurusd,
            accountBalance = 10_000.0,
            commissionPerLotRoundTurn = 7.0,
            spreadPips = 1.0,
            swapAmount = -3.0,
        ) as EngineResult.Success
        // 50 pips * $10 = $500 gross; -$7 comm - $10 spread - $3 swap = $480 net
        assertEquals(500.0, pnl.data.grossProfitLoss, 0.01)
        assertEquals(480.0, pnl.data.netProfitLoss, 0.01)
        assertEquals(4.8, pnl.data.returnPercent, 0.01)
    }

    @Test
    fun `calculator F and G risk-reward and asymmetric drawdown recovery math`() {
        val rr = CoreRiskXCalculators.calculateRiskReward(
            entryPrice = 1.08500,
            stopLossPrice = 1.08300,
            takeProfitPrice = null,
            targetRrRatio = 2.0,
            direction = TradeDirection.BUY,
            accountBalance = 10_000.0,
            riskPercent = 1.0,
        ) as EngineResult.Success
        assertEquals(1.08900, rr.data.takeProfitPrice, 0.00001)
        assertEquals(200.0, rr.data.potentialReward, 0.01)
        assertEquals(33.3, rr.data.breakEvenWinRatePercent, 0.1)

        // 20% drawdown requires 25% gain to recover; daily 2% used out of 5% leaves 3.0 percentage points
        val dd = AdvancedRiskXCalculators.calculateDrawdown(
            startingBalance = 10_000.0,
            peakBalance = 10_000.0,
            currentBalance = 8_000.0,
            currentEquity = 8_000.0,
            dayStartBalance = 8_163.27, // ~2% daily loss from day start
            dailyLimitPercent = 5.0,
            maxOverallLimitPercent = 10.0,
        ) as EngineResult.Success
        assertEquals(20.0, dd.data.maxDrawdownPercent, 0.01)
        assertEquals(25.0, dd.data.recoveryGainPercentRequired, 0.01)
        assertEquals(3.0, dd.data.dailyLimitPercentagePointsRemaining, 0.05)
    }

    @Test
    fun `calculators H I J K compute margin, costs, triple swap and compounding`() {
        val margin = AdvancedRiskXCalculators.calculateMargin(
            instrument = eurusd,
            lotSize = 1.0,
            entryPrice = 1.08500,
            accountBalance = 10_000.0,
            accountEquity = 10_000.0,
            existingUsedMargin = 0.0,
            leverage = 100,
            baseToAccountRate = 1.085,
        ) as EngineResult.Success
        // Wait: for EURUSD in USD, 100,000 EUR = $108,500 notional / 100 = $1,085 if entryPrice=1 and baseToAcc=1.085,
        // or computeRequiredMargin uses notional = lots * contract * entryPrice * baseToAcc.
        assertTrue(margin.data.requiredMargin > 0.0)
        assertNotNull(margin.data.marginLevelPercent)

        val friction = AdvancedRiskXCalculators.calculateSpreadAndCommission(
            instrument = eurusd,
            lotSize = 1.0,
            spreadPips = 1.0,
            commissionPerLotOneSide = 3.5,
            isRoundTurnCommission = false,
        ) as EngineResult.Success
        assertEquals(10.0, friction.data.spreadMonetaryCost, 0.01)
        assertEquals(7.0, friction.data.totalCommission, 0.01)
        assertEquals(17.0, friction.data.totalTradingCost, 0.01)
        assertEquals(1.7, friction.data.breakEvenPips, 0.01)

        val swap = AdvancedRiskXCalculators.calculateSwap(
            instrument = eurusd,
            direction = TradeDirection.BUY,
            lotSize = 1.0,
            nights = 5,
            tripleSwapEvents = 1,
            brokerSwapLong = -4.5,
            brokerSwapShort = 1.2,
            swapUnit = SwapUnit.ACCOUNT_CURRENCY,
        ) as EngineResult.Success
        // 5 nights with 1 triple-swap Wednesday -> 7 effective nights * -4.5 = -31.50
        assertEquals(7, swap.data.effectiveSwapNights)
        assertEquals(-31.50, swap.data.totalSwapAmount, 0.01)
        assertFalse(swap.data.isCredit)

        val comp = AdvancedRiskXCalculators.calculateCompounding(
            initialBalance = 1_000.0,
            growthPercentPerPeriod = 10.0,
            periods = 2,
            periodicContribution = 0.0,
        ) as EngineResult.Success
        assertEquals(1_210.0, comp.data.compoundedBalance, 0.01)
        assertEquals(21.0, comp.data.totalReturnPercent, 0.01)
    }

    @Test
    fun `calculators M N O multi-entry, FX offline error, and DST trading sessions`() {
        val multi = AdvancedRiskXCalculators.calculateAdvancedPosition(
            direction = TradeDirection.BUY,
            instrument = eurusd,
            legs = listOf(EntryLeg(1.0800, 1.0), EntryLeg(1.0840, 1.0)),
            stopLossPrice = 1.0780,
            partialClosePercent = 50.0,
            takeProfitTargets = listOf(TakeProfitTarget(1.0880, 50.0), TakeProfitTarget(1.0920, 50.0)),
        ) as EngineResult.Success
        assertEquals(2.0, multi.data.totalLots, 0.001)
        assertEquals(1.0820, multi.data.weightedAverageEntry, 0.0001)
        assertEquals(800.0, multi.data.combinedRiskAmount, 0.1) // 40 pips * $20/pip = $800

        val fxOffline = AdvancedRiskXCalculators.convertCurrency(
            amount = 100.0,
            fromCurrency = "USD",
            toCurrency = "EUR",
            exchangeRate = null,
            sourceLabel = "Unavailable",
            isLiveRate = false,
            updatedAtLabel = "Offline",
        )
        assertTrue(fxOffline is EngineResult.Error)

        val summerSessions = AdvancedRiskXCalculators.calculateTradingSessions(
            userTimezoneId = "UTC",
            nowInstant = Instant.parse("2026-07-15T13:30:00Z"),
        )
        val nySummer = summerSessions.sessions.first { it.sessionName == "New York" }
        assertTrue(nySummer.isDaylightSavingActive)
        assertTrue(nySummer.isOpenNow)
        assertTrue(summerSessions.activeOverlaps.any { it.contains("London") && it.contains("New York") })
    }

    @Test
    fun `calculator L and Prop Firm engine evaluate journal performance and breach thresholds`() {
        val now = 1_780_000_000_000L
        val trades = listOf(
            TradeRecordDomain(id = "1", symbol = "XAUUSD", profitLoss = 600.0, rrRatio = 2.0, openedAtMillis = now - 200_000, closedAtMillis = now - 150_000, sessionName = "New York", strategy = "Sweep"),
            TradeRecordDomain(id = "2", symbol = "EURUSD", profitLoss = -300.0, rrRatio = -1.0, openedAtMillis = now - 100_000, closedAtMillis = now - 50_000, sessionName = "London", strategy = "Breakout"),
            TradeRecordDomain(id = "3", symbol = "XAUUSD", profitLoss = 900.0, rrRatio = 3.0, openedAtMillis = now - 20_000, closedAtMillis = now - 10_000, sessionName = "New York", strategy = "Sweep"),
        )
        val metrics = PropFirmAndAnalyticsEngine.evaluatePerformance(trades, startingBalance = 10_000.0, nowMillis = now)
        assertEquals(3, metrics.totalTrades)
        assertEquals(2, metrics.winningTrades)
        assertEquals(1, metrics.losingTrades)
        assertEquals(1200.0, metrics.totalNetPl, 0.01)
        assertEquals(5.0, metrics.profitFactor, 0.01) // 1500 / 300 = 5.0

        val warningChallenge = PropChallengeDomain(
            id = "c1",
            firmName = "FTMO",
            startingBalance = 100_000.0,
            profitTargetPercent = 10.0,
            dailyLossLimitPercent = 5.0,
            maxOverallLossPercent = 10.0,
            minimumTradingDays = 4,
            drawdownMode = DrawdownMode.TRAILING,
            drawdownBasis = DrawdownBasis.EQUITY,
            currentBalance = 96_000.0,
            currentEquity = 95_800.0, // $4,200 down from $100,000 dayStart -> 84% of $5,000 daily limit
            dayStartBalance = 100_000.0,
            highWaterMark = 100_000.0,
            tradingDaysCompleted = 2,
        )
        val warningEval = PropFirmAndAnalyticsEngine.evaluatePropChallenge(warningChallenge)
        assertEquals(PropChallengeAlertLevel.WARNING, warningEval.alertLevel)

        val breachedEval = PropFirmAndAnalyticsEngine.evaluatePropChallenge(
            warningChallenge.copy(currentEquity = 94_900.0)
        )
        assertEquals(PropChallengeAlertLevel.BREACHED, breachedEval.alertLevel)

        val passedEval = PropFirmAndAnalyticsEngine.evaluatePropChallenge(
            warningChallenge.copy(currentBalance = 110_500.0, currentEquity = 110_500.0, tradingDaysCompleted = 5)
        )
        assertEquals(PropChallengeAlertLevel.PASSED, passedEval.alertLevel)
    }
}
