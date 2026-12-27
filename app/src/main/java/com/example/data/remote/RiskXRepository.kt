package com.example.data.remote

import com.example.data.RiskXWorkspaceStore
import com.example.domain.model.AccountSummaryDomain
import com.example.domain.model.AccountType
import com.example.domain.model.DrawdownBasis
import com.example.domain.model.DrawdownMode
import com.example.domain.model.InstrumentSpec
import com.example.domain.model.PropChallengeDomain
import com.example.domain.model.TradeDirection
import com.example.domain.model.TradeRecordDomain
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.time.ZoneId
import java.util.UUID

class RiskXRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) : RiskXWorkspaceStore {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing RISKX data.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    override fun observeProfile(userId: String): Flow<UserProfileDoc?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    override fun observeAccounts(userId: String): Flow<List<AccountSummaryDomain>> = flow {
        val path = "users/$userId/trading_accounts"
        emitAll(
            userDoc(userId).collection("trading_accounts").snapshots()
                .map { snap ->
                    snap.toObjects(TradingAccountDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toDomain() }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override fun observeInstrumentSpecs(userId: String): Flow<List<InstrumentSpec>> = flow {
        val path = "users/$userId/instrument_specifications"
        emitAll(
            userDoc(userId).collection("instrument_specifications").snapshots()
                .map { snap ->
                    snap.toObjects(InstrumentSpecDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toDomain() }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override fun observeTrades(userId: String): Flow<List<TradeRecordDomain>> = flow {
        val path = "users/$userId/trades"
        emitAll(
            userDoc(userId).collection("trades").snapshots()
                .map { snap ->
                    snap.toObjects(TradeDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toDomain() }
                        .sortedByDescending { it.openedAtMillis }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override fun observePropChallenges(userId: String): Flow<List<PropChallengeDomain>> = flow {
        val path = "users/$userId/prop_firm_challenges"
        emitAll(
            userDoc(userId).collection("prop_firm_challenges").snapshots()
                .map { snap ->
                    snap.toObjects(PropChallengeDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toDomain() }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override suspend fun ensureUserProfile(
        displayName: String,
        email: String?,
        onboardingCompleted: Boolean,
        seedDemo: Boolean,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            val ref = userDoc(activeUid)
            val existing = ref.get().await()
            if (!existing.exists()) {
                val profile = UserProfileDoc(
                    userId = activeUid,
                    displayName = displayName.ifBlank { "Trader" },
                    email = email,
                    darkTheme = true,
                    defaultCurrency = "USD",
                    timezoneId = ZoneId.systemDefault().id,
                    dailyWarningPercent = 75.0,
                    overallWarningPercent = 75.0,
                    journalReminderEnabled = false,
                    onboardingCompleted = onboardingCompleted,
                    demoSeeded = seedDemo,
                )
                ref.set(profile.toCreateMap()).await()
                if (seedDemo) {
                    seedDemoWorkspace(activeUid)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateUserPreferences(
        darkTheme: Boolean,
        defaultCurrency: String,
        timezoneId: String,
        dailyWarningPercent: Double,
        overallWarningPercent: Double,
        journalReminderEnabled: Boolean,
        onboardingCompleted: Boolean?,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            val updates = buildMap<String, Any> {
                put("darkTheme", darkTheme)
                put("defaultCurrency", defaultCurrency.take(6))
                put("timezoneId", timezoneId.take(80))
                put("dailyWarningPercent", dailyWarningPercent.coerceIn(10.0, 100.0))
                put("overallWarningPercent", overallWarningPercent.coerceIn(10.0, 100.0))
                put("journalReminderEnabled", journalReminderEnabled)
                onboardingCompleted?.let { put("onboardingCompleted", it) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDoc(activeUid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveAccount(account: AccountSummaryDomain): Result<Unit> {
        val uid = auth.currentUser?.uid
        val docId = account.id.ifBlank { "acc_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        val path = "users/${uid ?: "unauthenticated"}/trading_accounts/$docId"
        return try {
            val activeUid = requireUserId()
            val docRef = userDoc(activeUid).collection("trading_accounts").document(docId)
            if (account.id.isBlank()) {
                docRef.set(TradingAccountDoc.fromDomainCreateMap(activeUid, account)).await()
            } else {
                docRef.update(
                    mapOf(
                        "name" to account.name.trim().ifBlank { "Trading Account" }.take(80),
                        "brokerName" to account.brokerName.trim().ifBlank { "Broker" }.take(80),
                        "accountType" to account.type.name,
                        "currency" to account.currency.take(6),
                        "startingBalance" to account.startingBalance.coerceAtLeast(1.0),
                        "currentBalance" to account.currentBalance.coerceAtLeast(0.0),
                        "currentEquity" to account.currentEquity.coerceAtLeast(0.0),
                        "usedMargin" to account.usedMargin.coerceAtLeast(0.0),
                        "openRiskAmount" to account.openRiskAmount.coerceAtLeast(0.0),
                        "leverage" to account.leverage.coerceIn(1, 2000),
                        "defaultRiskPercent" to account.defaultRiskPercent.coerceIn(0.01, 100.0),
                        "demoData" to account.demoData,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteAccount(accountId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/trading_accounts/$accountId"
        return try {
            val activeUid = requireUserId()
            require(accountId.isNotBlank()) { "Account ID cannot be blank." }
            userDoc(activeUid).collection("trading_accounts").document(accountId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveInstrumentSpec(brokerName: String, spec: InstrumentSpec): Result<Unit> {
        val uid = auth.currentUser?.uid
        val docId = spec.id.takeIf { it.isNotBlank() && it.startsWith("custom_") }
            ?: "custom_${spec.symbol.lowercase()}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
        val path = "users/${uid ?: "unauthenticated"}/instrument_specifications/$docId"
        return try {
            val activeUid = requireUserId()
            val docRef = userDoc(activeUid).collection("instrument_specifications").document(docId)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(InstrumentSpecDoc.fromDomainCreateMap(activeUid, brokerName, spec)).await()
            } else {
                docRef.update(
                    mapOf(
                        "brokerName" to brokerName.trim().ifBlank { "Custom Broker" }.take(80),
                        "symbol" to spec.symbol.trim().uppercase().take(20),
                        "displayName" to spec.displayName.trim().ifBlank { spec.symbol }.take(100),
                        "assetClass" to spec.assetClass.name,
                        "baseCurrency" to spec.baseCurrency.trim().uppercase().take(12),
                        "quoteCurrency" to spec.quoteCurrency.trim().uppercase().take(12),
                        "contractSize" to spec.contractSize.coerceAtLeast(0.0001),
                        "tickSize" to spec.tickSize.coerceAtLeast(0.000001),
                        "tickValue" to spec.tickValue.coerceAtLeast(0.000001),
                        "pipSize" to spec.pipSize.coerceAtLeast(0.000001),
                        "minLot" to spec.minLot.coerceAtLeast(0.001),
                        "maxLot" to spec.maxLot.coerceAtLeast(spec.minLot),
                        "lotStep" to spec.lotStep.coerceAtLeast(0.001),
                        "marginMethod" to spec.marginMethod.name,
                        "fixedMarginPerLot" to spec.fixedMarginPerLot.coerceAtLeast(0.0),
                        "marginPercent" to spec.marginPercent.coerceAtLeast(0.0),
                        "commissionPerLotRoundTurn" to spec.commissionPerLotRoundTurn.coerceAtLeast(0.0),
                        "defaultSpreadPips" to spec.defaultSpreadPips.coerceAtLeast(0.0),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveTrade(trade: TradeRecordDomain): Result<Unit> {
        val uid = auth.currentUser?.uid
        val docId = trade.id.ifBlank { "trd_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        val path = "users/${uid ?: "unauthenticated"}/trades/$docId"
        return try {
            val activeUid = requireUserId()
            val docRef = userDoc(activeUid).collection("trades").document(docId)
            if (trade.id.isBlank()) {
                docRef.set(TradeDoc.fromDomainCreateMap(activeUid, trade)).await()
            } else {
                val updates = buildMap<String, Any> {
                    put("accountId", trade.accountId.ifBlank { "default_account" }.take(128))
                    put("symbol", trade.symbol.trim().uppercase().take(20))
                    put("direction", trade.direction.name)
                    put("entryPrice", trade.entryPrice.coerceAtLeast(0.00001))
                    put("stopLoss", trade.stopLoss.coerceAtLeast(0.0))
                    put("takeProfit", trade.takeProfit.coerceAtLeast(0.0))
                    put("exitPrice", trade.exitPrice.coerceAtLeast(0.0))
                    put("lotSize", trade.lotSize.coerceAtLeast(0.001))
                    put("riskPercent", trade.riskPercent.coerceIn(0.0, 100.0))
                    put("riskAmount", trade.riskAmount.coerceAtLeast(0.0))
                    put("profitLoss", trade.profitLoss)
                    put("rrRatio", trade.rrRatio)
                    put("openedAtMillis", trade.openedAtMillis.coerceAtLeast(0L))
                    put("closedAtMillis", trade.closedAtMillis.coerceAtLeast(0L))
                    put("sessionName", trade.sessionName.take(40))
                    put("strategy", trade.strategy.take(80))
                    put("notes", trade.notes.take(2000))
                    trade.screenshotUri?.takeIf { it.isNotBlank() }?.let { put("screenshotUri", it.take(500)) }
                    put("demoData", trade.demoData)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteTrade(tradeId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/trades/$tradeId"
        return try {
            val activeUid = requireUserId()
            require(tradeId.isNotBlank()) { "Trade ID cannot be blank." }
            userDoc(activeUid).collection("trades").document(tradeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun savePropChallenge(challenge: PropChallengeDomain): Result<Unit> {
        val uid = auth.currentUser?.uid
        val docId = challenge.id.ifBlank { "prop_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        val path = "users/${uid ?: "unauthenticated"}/prop_firm_challenges/$docId"
        return try {
            val activeUid = requireUserId()
            val docRef = userDoc(activeUid).collection("prop_firm_challenges").document(docId)
            if (challenge.id.isBlank()) {
                docRef.set(PropChallengeDoc.fromDomainCreateMap(activeUid, challenge)).await()
            } else {
                docRef.update(
                    mapOf(
                        "accountId" to challenge.accountId.take(128),
                        "firmName" to challenge.firmName.trim().ifBlank { "Prop Firm" }.take(80),
                        "challengeType" to challenge.challengeType.trim().ifBlank { "Evaluation" }.take(80),
                        "startingBalance" to challenge.startingBalance.coerceAtLeast(1.0),
                        "profitTargetPercent" to challenge.profitTargetPercent.coerceIn(0.1, 100.0),
                        "dailyLossLimitPercent" to challenge.dailyLossLimitPercent.coerceIn(0.1, 100.0),
                        "maxOverallLossPercent" to challenge.maxOverallLossPercent.coerceIn(0.1, 100.0),
                        "minimumTradingDays" to challenge.minimumTradingDays.coerceIn(0, 365),
                        "resetTimeHourUtc" to challenge.resetTimeHourUtc.coerceIn(0, 23),
                        "timezoneId" to challenge.timezoneId.take(80),
                        "drawdownMode" to challenge.drawdownMode.name,
                        "drawdownBasis" to challenge.drawdownBasis.name,
                        "currentBalance" to challenge.currentBalance.coerceAtLeast(0.0),
                        "currentEquity" to challenge.currentEquity.coerceAtLeast(0.0),
                        "dayStartBalance" to challenge.dayStartBalance.coerceAtLeast(1.0),
                        "highWaterMark" to challenge.highWaterMark.coerceAtLeast(1.0),
                        "tradingDaysCompleted" to challenge.tradingDaysCompleted.coerceAtLeast(0),
                        "demoData" to challenge.demoData,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deletePropChallenge(challengeId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/prop_firm_challenges/$challengeId"
        return try {
            val activeUid = requireUserId()
            require(challengeId.isNotBlank()) { "Challenge ID cannot be blank." }
            userDoc(activeUid).collection("prop_firm_challenges").document(challengeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun seedDemoWorkspace(explicitUid: String?): Result<Unit> {
        val path = "users/${explicitUid ?: auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = explicitUid ?: requireUserId()
            val batch = db.batch()
            val now = System.currentTimeMillis()
            val dayMs = 86_400_000L

            val personalId = "demo_acc_personal"
            val challengeId = "demo_acc_challenge"

            val personalAcc = AccountSummaryDomain(
                id = "",
                name = "Main ECN Portfolio",
                brokerName = "IC Markets Raw",
                type = AccountType.PERSONAL,
                currency = "USD",
                startingBalance = 25_000.0,
                currentBalance = 27_420.0,
                currentEquity = 27_585.0,
                usedMargin = 1_180.0,
                openRiskAmount = 275.0,
                leverage = 100,
                defaultRiskPercent = 1.0,
                demoData = true,
            )
            val propAcc = AccountSummaryDomain(
                id = "",
                name = "Apex 100K Phase 1",
                brokerName = "FTMO / Eightcap",
                type = AccountType.CHALLENGE,
                currency = "USD",
                startingBalance = 100_000.0,
                currentBalance = 104_350.0,
                currentEquity = 104_350.0,
                usedMargin = 0.0,
                openRiskAmount = 0.0,
                leverage = 100,
                defaultRiskPercent = 0.5,
                demoData = true,
            )

            batch.set(
                userDoc(uid).collection("trading_accounts").document(personalId),
                TradingAccountDoc.fromDomainCreateMap(uid, personalAcc),
            )
            batch.set(
                userDoc(uid).collection("trading_accounts").document(challengeId),
                TradingAccountDoc.fromDomainCreateMap(uid, propAcc),
            )

            val demoTrades = listOf(
                TradeRecordDomain(
                    accountId = personalId, symbol = "XAUUSD", direction = TradeDirection.BUY,
                    entryPrice = 2642.50, stopLoss = 2634.50, takeProfit = 2662.50, exitPrice = 2660.10,
                    lotSize = 0.50, riskPercent = 1.0, riskAmount = 250.0, profitLoss = 880.0, rrRatio = 2.2,
                    openedAtMillis = now - 12 * dayMs, closedAtMillis = now - 12 * dayMs + 7_200_000L,
                    sessionName = "New York", strategy = "Liquidity Sweep",
                    notes = "Clean NY open sweep below Asian low with M15 displacement.", demoData = true,
                ),
                TradeRecordDomain(
                    accountId = personalId, symbol = "EURUSD", direction = TradeDirection.SELL,
                    entryPrice = 1.08420, stopLoss = 1.08620, takeProfit = 1.07920, exitPrice = 1.08620,
                    lotSize = 1.25, riskPercent = 1.0, riskAmount = 250.0, profitLoss = -250.0, rrRatio = -1.0,
                    openedAtMillis = now - 10 * dayMs, closedAtMillis = now - 10 * dayMs + 3_600_000L,
                    sessionName = "London", strategy = "Order Block",
                    notes = "Stopped out ahead of ECB press conference.", demoData = true,
                ),
                TradeRecordDomain(
                    accountId = personalId, symbol = "GBPJPY", direction = TradeDirection.BUY,
                    entryPrice = 192.400, stopLoss = 192.000, takeProfit = 193.400, exitPrice = 193.280,
                    lotSize = 0.90, riskPercent = 1.0, riskAmount = 255.0, profitLoss = 530.0, rrRatio = 2.08,
                    openedAtMillis = now - 8 * dayMs, closedAtMillis = now - 8 * dayMs + 10_800_000L,
                    sessionName = "London", strategy = "Breakout",
                    notes = "London open range breakout.", demoData = true,
                ),
                TradeRecordDomain(
                    accountId = personalId, symbol = "XAUUSD", direction = TradeDirection.SELL,
                    entryPrice = 2668.00, stopLoss = 2675.00, takeProfit = 2648.00, exitPrice = 2650.00,
                    lotSize = 0.40, riskPercent = 1.0, riskAmount = 280.0, profitLoss = 720.0, rrRatio = 2.57,
                    openedAtMillis = now - 5 * dayMs, closedAtMillis = now - 5 * dayMs + 5_400_000L,
                    sessionName = "New York", strategy = "Liquidity Sweep",
                    notes = "Failed breakout above daily high.", demoData = true,
                ),
                TradeRecordDomain(
                    accountId = personalId, symbol = "USDJPY", direction = TradeDirection.BUY,
                    entryPrice = 152.100, stopLoss = 151.750, takeProfit = 152.900, exitPrice = 152.850,
                    lotSize = 1.00, riskPercent = 0.9, riskAmount = 230.0, profitLoss = 490.0, rrRatio = 2.13,
                    openedAtMillis = now - 3 * dayMs, closedAtMillis = now - 3 * dayMs + 9_000_000L,
                    sessionName = "Tokyo", strategy = "Trend Continuation",
                    notes = "BOJ hold catalyst.", demoData = true,
                ),
                TradeRecordDomain(
                    accountId = challengeId, symbol = "EURUSD", direction = TradeDirection.BUY,
                    entryPrice = 1.07850, stopLoss = 1.07650, takeProfit = 1.08450, exitPrice = 1.08420,
                    lotSize = 2.50, riskPercent = 0.5, riskAmount = 500.0, profitLoss = 1425.0, rrRatio = 2.85,
                    openedAtMillis = now - 6 * dayMs, closedAtMillis = now - 6 * dayMs + 14_400_000L,
                    sessionName = "London", strategy = "Breakout",
                    notes = "Prop account A+ setup.", demoData = true,
                ),
                TradeRecordDomain(
                    accountId = challengeId, symbol = "XAUUSD", direction = TradeDirection.BUY,
                    entryPrice = 2630.00, stopLoss = 2620.00, takeProfit = 2660.00, exitPrice = 2659.25,
                    lotSize = 1.00, riskPercent = 1.0, riskAmount = 1000.0, profitLoss = 2925.0, rrRatio = 2.93,
                    openedAtMillis = now - 1 * dayMs, closedAtMillis = now - 1 * dayMs + 7_200_000L,
                    sessionName = "New York", strategy = "Liquidity Sweep",
                    notes = "Strong impulse off H1 demand zone.", demoData = true,
                ),
            )

            demoTrades.forEachIndexed { idx, trade ->
                batch.set(
                    userDoc(uid).collection("trades").document("demo_trade_${idx + 1}"),
                    TradeDoc.fromDomainCreateMap(uid, trade),
                )
            }

            val demoChallenge = PropChallengeDomain(
                accountId = challengeId,
                firmName = "FTMO 100K Standard",
                challengeType = "Phase 1 Evaluation",
                startingBalance = 100_000.0,
                profitTargetPercent = 10.0,
                dailyLossLimitPercent = 5.0,
                maxOverallLossPercent = 10.0,
                minimumTradingDays = 4,
                resetTimeHourUtc = 0,
                timezoneId = "Europe/Prague",
                drawdownMode = DrawdownMode.STATIC,
                drawdownBasis = DrawdownBasis.EQUITY,
                currentBalance = 104_350.0,
                currentEquity = 104_350.0,
                dayStartBalance = 104_350.0,
                highWaterMark = 104_350.0,
                tradingDaysCompleted = 3,
                demoData = true,
            )
            batch.set(
                userDoc(uid).collection("prop_firm_challenges").document("demo_challenge_1"),
                PropChallengeDoc.fromDomainCreateMap(uid, demoChallenge),
            )

            batch.update(userDoc(uid), mapOf("demoSeeded" to true, "updatedAt" to FieldValue.serverTimestamp()))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun clearDemoWorkspace(): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            val batch = db.batch()
            val accSnaps = userDoc(activeUid).collection("trading_accounts").whereEqualTo("demoData", true).get().await()
            accSnaps.documents.forEach { batch.delete(it.reference) }
            val tradeSnaps = userDoc(activeUid).collection("trades").whereEqualTo("demoData", true).get().await()
            tradeSnaps.documents.forEach { batch.delete(it.reference) }
            val propSnaps = userDoc(activeUid).collection("prop_firm_challenges").whereEqualTo("demoData", true).get().await()
            propSnaps.documents.forEach { batch.delete(it.reference) }
            batch.update(userDoc(activeUid), mapOf("demoSeeded" to false, "updatedAt" to FieldValue.serverTimestamp()))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
