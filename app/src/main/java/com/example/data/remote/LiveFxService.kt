package com.example.data.remote

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@JsonClass(generateAdapter = true)
data class FrankfurterResponse(
    val amount: Double = 1.0,
    val base: String = "USD",
    val date: String = "",
    val rates: Map<String, Double> = emptyMap(),
)

interface FrankfurterApi {
    @GET("latest")
    suspend fun getLatestRates(
        @Query("from") baseCurrency: String,
        @Query("to") targets: String = "USD,EUR,GBP,JPY,INR,AUD,CAD,CHF,NZD",
    ): FrankfurterResponse
}

sealed interface FxSnapshotState {
    data object Idle : FxSnapshotState
    data object Loading : FxSnapshotState
    data class Live(
        val baseCurrency: String,
        val rates: Map<String, Double>,
        val apiDate: String,
        val fetchedAtFormatted: String,
        val source: String = "European Central Bank (Frankfurter API)",
    ) : FxSnapshotState

    data class Offline(
        val reason: String,
    ) : FxSnapshotState
}

class LiveFxService {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val api: FrankfurterApi = Retrofit.Builder()
        .baseUrl("https://api.frankfurter.app/")
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(FrankfurterApi::class.java)

    suspend fun fetchRates(baseCurrency: String): FxSnapshotState = withContext(Dispatchers.IO) {
        try {
            val targets = listOf("USD", "EUR", "GBP", "JPY", "INR", "AUD", "CAD", "CHF", "NZD")
                .filter { !it.equals(baseCurrency, ignoreCase = true) }
                .joinToString(",")
            val response = api.getLatestRates(baseCurrency = baseCurrency.uppercase(), targets = targets)
            val fullMap = response.rates.toMutableMap().apply {
                put(baseCurrency.uppercase(), 1.0)
            }
            val nowText = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
            FxSnapshotState.Live(
                baseCurrency = baseCurrency.uppercase(),
                rates = fullMap,
                apiDate = response.date,
                fetchedAtFormatted = "$nowText (${response.date})",
            )
        } catch (e: Exception) {
            FxSnapshotState.Offline(
                reason = e.localizedMessage ?: "Network unavailable — enter manual conversion rate.",
            )
        }
    }
}
