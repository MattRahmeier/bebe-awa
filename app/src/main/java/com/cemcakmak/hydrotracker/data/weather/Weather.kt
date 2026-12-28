package com.cemcakmak.hydrotracker.data.weather

import android.content.Context
import android.util.Log
import com.cemcakmak.hydrotracker.data.models.UserProfile
import com.cemcakmak.hydrotracker.data.repository.UserRepository
import com.cemcakmak.hydrotracker.utils.WaterCalculator
import com.cemcakmak.hydrotracker.widgets.HydroWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate

/** The day's highest temperature and mean humidity (0 = unknown) in an Open-Meteo "daily" object. */
internal fun forecastFor(daily: JSONObject, date: String): Pair<Double, Int>? {
    val days = daily.optJSONArray("time") ?: return null
    val index = (0 until days.length()).firstOrNull { days.optString(it) == date } ?: return null
    val max = daily.optJSONArray("temperature_2m_max")?.optDouble(index) ?: return null
    if (max.isNaN()) return null
    return max to (daily.optJSONArray("relative_humidity_2m_mean")?.optInt(index) ?: 0)
}

/** Today's forecast maximum and mean humidity from Open-Meteo (free, no key). Only the city name leaves the phone. */
object Weather {
    private const val TAG = "Weather"
    private const val MAX_AGE_MS = 3 * 60 * 60 * 1000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** For callers that cannot suspend (widget receivers). */
    fun refreshInBackground(context: Context) {
        val app = context.applicationContext
        scope.launch { refresh(app) }
    }

    suspend fun refresh(context: Context) = withContext(Dispatchers.IO) {
        try {
            val repository = UserRepository(context)
            val profile = repository.userProfile.first() ?: return@withContext
            val city = profile.city.trim()
            if (city.isEmpty()) return@withContext
            val today = LocalDate.now().toString()
            val age = System.currentTimeMillis() - profile.weatherFetchedAt
            if (profile.weatherDate == today && age in 0 until MAX_AGE_MS && profile.weatherForecast.isNotEmpty()) return@withContext

            // Without internet the last forecast still knows today, for up to 16 days.
            if (profile.weatherDate != today && profile.weatherForecast.isNotEmpty()) {
                forecastFor(JSONObject(profile.weatherForecast), today)?.let { (max, humidity) ->
                    repository.updateProfile { if (it.city.trim() != city) it else it.withWeather(today, max, humidity) }
                    HydroWidgetUpdater.updateAll(context)
                }
            }

            val place = get(
                "https://geocoding-api.open-meteo.com/v1/search?count=1&language=pt&name=" +
                    URLEncoder.encode(city, "UTF-8")
            ).optJSONArray("results")?.optJSONObject(0) ?: return@withContext
            val daily = get(
                "https://api.open-meteo.com/v1/forecast?daily=temperature_2m_max,relative_humidity_2m_mean" +
                    "&timezone=auto&forecast_days=16&latitude=${place.getDouble("latitude")}" +
                    "&longitude=${place.getDouble("longitude")}"
            ).getJSONObject("daily")
            // The phone may be in another time zone than the city: then take the city's today.
            val (max, humidity) = forecastFor(daily, today)
                ?: forecastFor(daily, daily.getJSONArray("time").getString(0)) ?: return@withContext
            val label = listOf(place.getString("name"), place.optString("admin1"))
                .filter { it.isNotBlank() }.distinct().joinToString(", ")

            repository.updateProfile {
                if (it.city.trim() != city) it else it.withWeather(today, max, humidity).copy(
                    weatherPlace = label,
                    weatherForecast = daily.toString(),
                    weatherFetchedAt = System.currentTimeMillis()
                )
            }
            HydroWidgetUpdater.updateAll(context)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // Offline or bad response: keep the last values, retry on the next trigger.
            Log.w(TAG, "Weather refresh failed", e)
        }
    }

    private fun UserProfile.withWeather(date: String, max: Double, humidity: Int) = copy(
        weatherDate = date,
        weatherMaxC = max,
        weatherHumidity = humidity,
        weatherAdjustmentMl = WaterCalculator.weatherAdjustment(max, humidity)
    )

    private fun get(url: String): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 5000
        connection.readTimeout = 5000
        return try {
            JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }
}
