package com.example.data

import com.example.data.remote.UserProfileDoc
import com.example.domain.model.AccountSummaryDomain
import com.example.domain.model.InstrumentSpec
import com.example.domain.model.PropChallengeDomain
import com.example.domain.model.TradeRecordDomain
import kotlinx.coroutines.flow.Flow

interface RiskXWorkspaceStore {
    fun observeProfile(userId: String): Flow<UserProfileDoc?>
    fun observeAccounts(userId: String): Flow<List<AccountSummaryDomain>>
    fun observeInstrumentSpecs(userId: String): Flow<List<InstrumentSpec>>
    fun observeTrades(userId: String): Flow<List<TradeRecordDomain>>
    fun observePropChallenges(userId: String): Flow<List<PropChallengeDomain>>

    suspend fun ensureUserProfile(
        displayName: String,
        email: String?,
        onboardingCompleted: Boolean,
        seedDemo: Boolean,
    ): Result<Unit>

    suspend fun updateUserPreferences(
        darkTheme: Boolean,
        defaultCurrency: String,
        timezoneId: String,
        dailyWarningPercent: Double,
        overallWarningPercent: Double,
        journalReminderEnabled: Boolean,
        onboardingCompleted: Boolean? = null,
    ): Result<Unit>

    suspend fun saveAccount(account: AccountSummaryDomain): Result<Unit>
    suspend fun deleteAccount(accountId: String): Result<Unit>
    suspend fun saveInstrumentSpec(brokerName: String, spec: InstrumentSpec): Result<Unit>
    suspend fun saveTrade(trade: TradeRecordDomain): Result<Unit>
    suspend fun deleteTrade(tradeId: String): Result<Unit>
    suspend fun savePropChallenge(challenge: PropChallengeDomain): Result<Unit>
    suspend fun deletePropChallenge(challengeId: String): Result<Unit>
    suspend fun seedDemoWorkspace(explicitUid: String? = null): Result<Unit>
    suspend fun clearDemoWorkspace(): Result<Unit>
}
