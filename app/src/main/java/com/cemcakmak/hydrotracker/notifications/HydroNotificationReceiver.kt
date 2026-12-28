package com.cemcakmak.hydrotracker.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.cemcakmak.hydrotracker.widgets.HydroWidgetUpdater
import com.cemcakmak.hydrotracker.data.database.DatabaseInitializer
import com.cemcakmak.hydrotracker.data.database.repository.WaterProgress
import com.cemcakmak.hydrotracker.data.repository.UserRepository
import com.cemcakmak.hydrotracker.data.weather.Weather
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Keeps the process alive until [block] is done; it must stay within the broadcast time limit (~10 s). */
internal fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending: BroadcastReceiver.PendingResult? = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            block()
        } catch (e: Exception) {
            Log.e("HydroReceiver", "Receiver work failed", e)
        } finally {
            pending?.finish()
        }
    }
}

/**
 * BroadcastReceiver that handles scheduled notification alarms
 * Triggered by AlarmManager to show hydration reminders
 */
class HydroNotificationReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "HydroNotificationReceiver"

        /** The alarm set by "snooze": rings even just outside the waking hours. */
        const val ACTION_SNOOZED = "com.cemcakmak.hydrotracker.SNOOZED_REMINDER"

        /** "Test now": always shows and leaves the schedule untouched. */
        const val ACTION_TEST = "com.cemcakmak.hydrotracker.TEST_REMINDER"
    }

    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "Notification alarm received")
        runAsync { handleNotificationTrigger(context, intent.action) }
    }

    internal suspend fun handleNotificationTrigger(context: Context, action: String?) {
        val isTest = action == ACTION_TEST
        val userRepository = UserRepository(context)
        val userProfile = try {
            userRepository.userProfile.first()
        } catch (e: Exception) {
            Log.e(TAG, "Could not read the profile", e)
            HydroNotificationScheduler.scheduleRetry(context)
            return
        }

        if (userProfile == null || !userProfile.isOnboardingCompleted) return

        if (!isTest) {
            // While paused, the resume alarm is what restarts the reminders.
            if (!userProfile.notificationsEnabled ||
                HydroNotificationScheduler.isCurrentlySuspended(context)
            ) return
            // Set the next alarm first, so that nothing below can break the chain.
            HydroNotificationScheduler.scheduleNext(context, userProfile, userRepository)
        }

        if (!NotificationPermissionManager.hasNotificationPermission(context)) {
            Log.w(TAG, "Notification permission not granted")
            return
        }

        val waterIntakeRepository = DatabaseInitializer.getWaterIntakeRepository(context, userRepository)
        val progress = try {
            waterIntakeRepository.getTodayProgress().first()
        } catch (e: Exception) {
            Log.e(TAG, "Could not read today's progress", e)
            val goal = userProfile.goalToday
            WaterProgress(0.0, goal, 0f, false, goal)
        }

        if (!isTest) {
            if (progress.isGoalAchieved) return
            if (action != ACTION_SNOOZED && !HydroNotificationScheduler.isWithinWakingHours(userProfile)) return
        }

        HydroNotificationService(context).showHydrationReminder(
            userProfile,
            progress,
            QuickAddWaterReceiver.reminderPresets(context, waterIntakeRepository)
        )

        // Both refresh the widget, which shows the same meme.
        if (isTest) HydroWidgetUpdater.refreshInBackground(context) else HydroNotificationScheduler.markReminderShown(context)

        // Network only after the reminder is on screen, and without waiting for it.
        Weather.refreshInBackground(context)
    }
}
