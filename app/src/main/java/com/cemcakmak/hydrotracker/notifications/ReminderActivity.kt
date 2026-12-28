package com.cemcakmak.hydrotracker.notifications

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.lifecycleScope
import com.cemcakmak.hydrotracker.R
import com.cemcakmak.hydrotracker.data.database.DatabaseInitializer
import com.cemcakmak.hydrotracker.data.database.repository.WaterProgress
import com.cemcakmak.hydrotracker.data.models.ContainerPreset
import com.cemcakmak.hydrotracker.data.models.ThemePreferences
import com.cemcakmak.hydrotracker.data.models.VolumeUnit
import com.cemcakmak.hydrotracker.data.repository.UserRepository
import com.cemcakmak.hydrotracker.memes.Memes
import com.cemcakmak.hydrotracker.presentation.drink.DrinkScene
import com.cemcakmak.hydrotracker.ui.theme.HydroTrackerTheme
import com.cemcakmak.hydrotracker.utils.AppLocale
import com.cemcakmak.hydrotracker.utils.VolumeUnitConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SNOOZE_MINUTES = 10

/** The full-screen reminder, also over the lock screen. The notification that opens it makes the sound. */
class ReminderActivity : ComponentActivity() {

    companion object {
        fun pendingIntent(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            1,
            Intent(context, ReminderActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private class Today(val progress: WaterProgress, val unit: VolumeUnit, val presets: List<ContainerPreset>)

    private var saving = false
    private var round by mutableIntStateOf(0)
    private var drunk by mutableStateOf<Pair<Double, QuickAddWaterReceiver.Logged>?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        enableEdgeToEdge()

        val userRepository = UserRepository(applicationContext)
        setContent {
            val theme by userRepository.themePreferences.collectAsState(initial = ThemePreferences())
            HydroTrackerTheme(themePreferences = theme) {
                val logged = drunk
                if (logged != null) {
                    DrinkScene(
                        amountMl = logged.first,
                        progressBefore = logged.second.progressBefore,
                        progressAfter = logged.second.progressAfter,
                        onDismiss = { finish() }
                    )
                } else {
                    Reminder(userRepository)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        drunk = null
        saving = false
        round++
    }

    @Composable
    private fun Reminder(userRepository: UserRepository) {
        val meme by produceState<Bitmap?>(null, round) {
            value = withContext(Dispatchers.IO) { Memes.currentBitmap(this@ReminderActivity) }
        }
        val today by produceState<Today?>(null, round) {
            val water = DatabaseInitializer.getWaterIntakeRepository(applicationContext, userRepository)
            value = Today(
                water.getTodayProgress().first(),
                userRepository.userProfile.first()?.volumeUnit ?: VolumeUnit.MILLILITRES,
                QuickAddWaterReceiver.reminderPresets(this@ReminderActivity, water)
            )
        }

        Surface(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                meme?.let { bitmap ->
                    Image(
                        bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                        contentDescription = stringResource(R.string.alarm_meme_description),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)
                    )
                }
                today?.let { state ->
                    fun volume(ml: Double) = VolumeUnitConverter.format(this@ReminderActivity, ml, state.unit)

                    Text(
                        text = stringResource(
                            R.string.alarm_drunk_of_goal,
                            volume(state.progress.currentIntake),
                            volume(state.progress.dailyGoal)
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (state.progress.isGoalAchieved) {
                            stringResource(R.string.alarm_goal_reached)
                        } else {
                            stringResource(R.string.alarm_remaining, volume(state.progress.remainingAmount))
                        },
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                    state.presets.forEach { preset ->
                        Button(
                            onClick = { drink(preset) },
                            modifier = Modifier.fillMaxWidth().height(64.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.alarm_drank, volume(preset.volume)),
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    }
                }
                OutlinedButton(onClick = ::snooze, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Text(stringResource(R.string.alarm_snooze, SNOOZE_MINUTES))
                }
                TextButton(onClick = ::close) {
                    Text(stringResource(R.string.alarm_dismiss))
                }
            }
        }
    }

    private fun drink(preset: ContainerPreset) {
        if (saving) return
        saving = true
        lifecycleScope.launch {
            val logged = runCatching {
                QuickAddWaterReceiver.logWater(applicationContext, preset.volume, preset.name)
            }.getOrNull()
            if (logged == null) {
                saving = false
                Toast.makeText(this@ReminderActivity, R.string.alarm_log_failed, Toast.LENGTH_LONG).show()
            } else {
                cancelNotification()
                drunk = preset.volume to logged
            }
        }
    }

    private fun snooze() {
        HydroNotificationScheduler.snooze(applicationContext, SNOOZE_MINUTES)
        close()
    }

    private fun close() {
        cancelNotification()
        finish()
    }

    private fun cancelNotification() {
        NotificationManagerCompat.from(this).cancel(HydroNotificationService.NOTIFICATION_ID)
    }

}
