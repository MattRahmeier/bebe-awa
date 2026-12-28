package com.cemcakmak.hydrotracker.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.cemcakmak.hydrotracker.R
import com.cemcakmak.hydrotracker.data.models.UserProfile
import com.cemcakmak.hydrotracker.presentation.common.timeBasedGreeting
import com.cemcakmak.hydrotracker.utils.VolumeUnitConverter
import java.time.LocalDate
import kotlin.math.roundToInt

/** Greeting, plus today's weather and what it did to the goal when a city is set. */
@Composable
internal fun HomeHeader(userProfile: UserProfile, modifier: Modifier = Modifier) {
    val today = LocalDate.now().toString()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "${timeBasedGreeting()} ${userProfile.name}.",
            style = MaterialTheme.typography.headlineSmall
        )
        if (userProfile.city.isNotBlank() && userProfile.weatherDate == today) {
            val place = userProfile.weatherPlace.substringBefore(',').ifBlank { userProfile.city.trim() }
            // The goal is clamped, so report what actually changed rather than the raw adjustment.
            val change = userProfile.goalFor(today) - userProfile.dailyWaterGoal
            val effect = if (change > 0) {
                val amount = VolumeUnitConverter.format(LocalContext.current, change, userProfile.volumeUnit)
                stringResource(R.string.home_weather_changed, "+${amount.replace(' ', '\u00A0')}")
            } else {
                stringResource(R.string.home_weather_unchanged)
            }
            Text(
                text = stringResource(R.string.home_weather, userProfile.weatherMaxC.roundToInt(), place) + "\n" + effect,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Always-visible note: the goal is an estimate. */
@Composable
internal fun HomeDisclaimer(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Text(
            text = stringResource(R.string.home_disclaimer),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        )
    }
}
