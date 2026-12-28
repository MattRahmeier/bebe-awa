package com.cemcakmak.hydrotracker.data

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cemcakmak.hydrotracker.data.weather.forecastFor
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class)
class WeatherForecastTest {
    @Test
    fun storedForecastAnswersForItsDaysOnly() {
        val daily = JSONObject(
            """{"time":["2026-01-01","2026-01-02","2026-01-03"],"temperature_2m_max":[30.5,31.0,null],"relative_humidity_2m_mean":[70,null,60]}"""
        )
        assertEquals(30.5 to 70, forecastFor(daily, "2026-01-01"))
        assertEquals(31.0 to 0, forecastFor(daily, "2026-01-02"))
        assertNull(forecastFor(daily, "2026-01-03"))
        assertNull(forecastFor(daily, "2026-02-01"))
    }
}
