package com.cemcakmak.hydrotracker.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.cemcakmak.hydrotracker.data.models.ColorSource
import com.cemcakmak.hydrotracker.data.models.ThemePreferences
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AeroThemeTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test
    fun textStaysReadableOnTheSky() {
        listOf(AeroLightColorScheme to AeroLightSky, AeroDarkColorScheme to AeroDarkSky)
            .forEach { (scheme, sky) ->
                val texts = listOf(scheme.onSurface, scheme.onSurfaceVariant, scheme.primary, scheme.secondary)
                val backgrounds = sky + scheme.surfaceContainer + scheme.surfaceContainerLow
                texts.forEach { text ->
                    backgrounds.forEach { assertTrue("$text on $it", contrast(text, it) >= 4.5f) }
                }
                assertTrue(contrast(scheme.onPrimaryContainer, scheme.primaryContainer) >= 4.5f)
                assertTrue(contrast(scheme.onSurface, scheme.primaryContainer) >= 4.5f)
            }
    }

    @Test
    fun savedPreferencesStillDecode() {
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
        val old = json.decodeFromString<ThemePreferences>("""{"colorSource":"DYNAMIC_COLOR"}""")
        assertEquals(ColorSource.DYNAMIC_COLOR, old.colorSource)
        assertEquals(ColorSource.HYDRO_THEME, ThemePreferences().colorSource)
    }
}
