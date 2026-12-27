package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.riskXDataStore by preferencesDataStore(name = "riskx_prefs")

data class LocalOnboardingState(
    val onboardingCompleted: Boolean = false,
    val wantDemoDataOnFirstSignIn: Boolean = true,
)

class OnboardingPreferences(private val context: Context) {
    private val keyOnboardingDone = booleanPreferencesKey("onboarding_completed")
    private val keyDemoToggle = booleanPreferencesKey("want_demo_data")

    val state: Flow<LocalOnboardingState> = context.riskXDataStore.data.map { prefs ->
        LocalOnboardingState(
            onboardingCompleted = prefs[keyOnboardingDone] ?: false,
            wantDemoDataOnFirstSignIn = prefs[keyDemoToggle] ?: true,
        )
    }

    suspend fun completeOnboarding(includeDemoData: Boolean) {
        context.riskXDataStore.edit { prefs ->
            prefs[keyOnboardingDone] = true
            prefs[keyDemoToggle] = includeDemoData
        }
    }
}
