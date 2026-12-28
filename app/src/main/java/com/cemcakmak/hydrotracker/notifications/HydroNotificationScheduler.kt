package com.cemcakmak.hydrotracker.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.core.content.edit
import com.cemcakmak.hydrotracker.data.models.DateFormatPattern
import com.cemcakmak.hydrotracker.data.models.ReminderIntervalMode
import com.cemcakmak.hydrotracker.data.models.TimeFormat
import com.cemcakmak.hydrotracker.data.models.UserProfile
import com.cemcakmak.hydrotracker.data.repository.UserRepository
import com.cemcakmak.hydrotracker.utils.DateTimeFormatters
import com.cemcakmak.hydrotracker.utils.WaterCalculator
import com.cemcakmak.hydrotracker.widgets.HydroWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.*

/**
 * Manages scheduling of hydration reminder notifications using AlarmManager
 * Handles precise timing, sleep hours, and rescheduling based on user activity
 */
object HydroNotificationScheduler {

    private const val NOTIFICATION_REQUEST_CODE = 2001
    private const val FUN_FACT_REQUEST_CODE = 2002
    private const val TAG = "HydroNotificationScheduler"
    private const val PREFS_NAME = "hydro_notification_prefs"
    // Home and the widgets read this key straight from the prefs (widgets/ReminderStatus.kt).
    private const val KEY_NEXT_REMINDER_TIME = "next_reminder_time"
    private const val KEY_LAST_SCHEDULED_TIME = "last_scheduled_time"
    private const val KEY_NEXT_FUN_FACT_TIME = "next_fun_fact_time"
    private const val KEY_SUSPEND_UNTIL_MILLIS = "suspend_until_millis"

    private const val RESUME_NOTIFICATIONS_REQUEST_CODE = 2003
    private const val SNOOZE_REQUEST_CODE = 2004
    private const val RETRY_DELAY_MINUTES = 30

    private val suspensionState = MutableStateFlow(false)

    private fun getPreferences(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * Start notification scheduling for a user
     * Called when onboarding is completed and permissions are granted
     */
    fun startNotifications(context: Context, userProfile: UserProfile): Job? {
        Log.d(TAG, "Starting notifications for user")
        
        if (!NotificationPermissionManager.hasNotificationPermission(context)) {
            Log.w(TAG, "Cannot start notifications: permission not granted")
            return null
        }

        if (!userProfile.isOnboardingCompleted) {
            Log.w(TAG, "Cannot start notifications: onboarding not completed")
            return null
        }

        if (!userProfile.notificationsEnabled) {
            Log.d(TAG, "Notifications disabled by user, not starting")
            return null
        }

        // If reminders are currently suspended, only schedule the resume alarm.
        if (isCurrentlySuspended(context)) {
            Log.d(TAG, "Reminders are suspended until ${Date(getSuspendUntilMillis(context) ?: 0L)}")
            scheduleResumeAlarm(context)
            return null
        }

        // The alarm replaces any pending one; a reminder already on screen stays there.
        return scheduleNextReminder(context, userProfile)
    }

    /**
     * Schedule the next reminder based on user profile and current progress.
     * In automatic mode the interval is recalculated from the remaining goal and awake time.
     * The chain is kept alive even after the goal is reached (the receiver just stays quiet), so
     * reminders are back the next morning without depending on any other trigger.
     */
    fun scheduleNextReminder(
        context: Context,
        userProfile: UserProfile,
        userRepository: UserRepository? = null,
        waterIntakeRepository: com.cemcakmak.hydrotracker.data.database.repository.WaterIntakeRepository? = null
    ): Job = CoroutineScope(Dispatchers.IO).launch {
        scheduleNext(context, userProfile, userRepository, waterIntakeRepository)
    }

    /** [scheduleNextReminder] for callers that must have the alarm set before they return. */
    suspend fun scheduleNext(
        context: Context,
        userProfile: UserProfile,
        userRepository: UserRepository? = null,
        waterIntakeRepository: com.cemcakmak.hydrotracker.data.database.repository.WaterIntakeRepository? = null
    ) {
        val intervalMinutes = try {
            val waterIntakeRepo = waterIntakeRepository ?: com.cemcakmak.hydrotracker.data.database.DatabaseInitializer
                .getWaterIntakeRepository(context, userRepository ?: UserRepository(context))
            resolveReminderInterval(userProfile, waterIntakeRepo)
        } catch (e: Exception) {
            Log.e(TAG, "Could not resolve the interval, using the saved one", e)
            userProfile.reminderInterval.coerceAtLeast(1)
        }

        val nextReminderTime = calculateNextReminderTime(userProfile, intervalMinutes)
            ?: Calendar.getInstance().apply { add(Calendar.MINUTE, intervalMinutes) }
        scheduleNotification(context, nextReminderTime)
    }

    /** After a reboot or an update alarms are gone but the stored time is still right. False if there is none ahead. */
    fun restoreStoredReminder(context: Context, userProfile: UserProfile): Boolean {
        val stored = getPreferences(context).getLong(KEY_NEXT_REMINDER_TIME, 0L)
        if (!userProfile.notificationsEnabled || isCurrentlySuspended(context) || stored <= System.currentTimeMillis()) return false
        scheduleNotification(context, Calendar.getInstance().apply { timeInMillis = stored })
        return true
    }

    /** Records that a reminder is on screen, for Home and the widgets. */
    fun markReminderShown(context: Context) {
        // Home and the widgets read this key straight from the prefs (widgets/ReminderStatus.kt).
        getPreferences(context).edit { putLong("last_reminder_shown_time", System.currentTimeMillis()) }
        HydroWidgetUpdater.refreshInBackground(context)
    }

    /** Last resort when not even the profile can be read: try again shortly. */
    fun scheduleRetry(context: Context) {
        scheduleNotification(
            context,
            Calendar.getInstance().apply { add(Calendar.MINUTE, RETRY_DELAY_MINUTES) }
        )
    }

    /** "Snooze": its own alarm, so rescheduling the regular reminders does not replace it. */
    fun snooze(context: Context, minutes: Int) {
        setAlarm(context, System.currentTimeMillis() + minutes * 60_000L, snoozePendingIntent(context))
    }

    private fun snoozePendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        SNOOZE_REQUEST_CODE,
        Intent(context, HydroNotificationReceiver::class.java)
            .setAction(HydroNotificationReceiver.ACTION_SNOOZED),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun cancelSnooze(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(snoozePendingIntent(context))
    }

    /** Exact alarm; falls back to an inexact one rather than not reminding at all. */
    private fun setAlarm(context: Context, triggerAtMillis: Long, pendingIntent: PendingIntent): Boolean {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        return try {
            if (NotificationPermissionManager.hasExactAlarmPermission(context)) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set alarm", e)
            false
        }
    }

    /**
     * Calculate the next reminder time based on the user's schedule and the supplied interval.
     * Dynamic intervals only apply within the current waking period. When the next reminder moves
     * to the next wake-up, use the saved full-day interval so overnight progress cannot delay the
     * first reminder of the new day.
     */
    @VisibleForTesting
    internal fun calculateNextReminderTime(
        userProfile: UserProfile,
        intervalMinutes: Int,
        fromTime: Calendar? = null
    ): Calendar? {
        val baseTime = fromTime ?: Calendar.getInstance()
        val baseLocalTime = LocalTime.of(baseTime.get(Calendar.HOUR_OF_DAY), baseTime.get(Calendar.MINUTE))

        val wakeUpTime = parseTime(userProfile.wakeUpTime)
        val sleepTime = parseTime(userProfile.sleepTime)

        if (wakeUpTime == null || sleepTime == null) {
            Log.e(TAG, "Failed to parse wake up time (${userProfile.wakeUpTime}) or sleep time (${userProfile.sleepTime})")
            return null
        }

        Log.d(TAG, "Base time: $baseLocalTime, wake up: $wakeUpTime, sleep: $sleepTime, interval: ${intervalMinutes}min")

        // If we're currently in sleep hours, schedule for next wake-up + full-day interval.
        if (isInSleepHours(baseLocalTime, wakeUpTime, sleepTime)) {
            Log.d(TAG, "Base time is in sleep hours, scheduling for next wake up")
            val nextWakeUp = getNextWakeUpTime(baseTime, wakeUpTime)
            nextWakeUp.add(Calendar.MINUTE, userProfile.reminderInterval.coerceAtLeast(1))
            return nextWakeUp
        }

        val nextReminder = baseTime.clone() as Calendar
        nextReminder.add(Calendar.MINUTE, intervalMinutes)

        val nextReminderTime = LocalTime.of(
            nextReminder.get(Calendar.HOUR_OF_DAY),
            nextReminder.get(Calendar.MINUTE)
        )

        Log.d(TAG, "Next reminder would be at: $nextReminderTime")

        if (isInSleepHours(nextReminderTime, wakeUpTime, sleepTime)) {
            Log.d(TAG, "Next reminder would be in sleep hours, scheduling for next wake up")
            val nextWakeUp = getNextWakeUpTime(nextReminder, wakeUpTime)
            nextWakeUp.add(Calendar.MINUTE, userProfile.reminderInterval.coerceAtLeast(1))
            return nextWakeUp
        }

        Log.d(TAG, "Scheduling next reminder for: ${nextReminder.time}")
        return nextReminder
    }

    /**
     * Get the next wake-up time (today or tomorrow)
     */
    private fun getNextWakeUpTime(fromTime: Calendar, wakeUpTime: LocalTime): Calendar {
        val wakeUp = fromTime.clone() as Calendar
        wakeUp.set(Calendar.HOUR_OF_DAY, wakeUpTime.hour)
        wakeUp.set(Calendar.MINUTE, wakeUpTime.minute)
        wakeUp.set(Calendar.SECOND, 0)
        wakeUp.set(Calendar.MILLISECOND, 0)

        // If wake-up time has already passed today, move to tomorrow
        if (wakeUp.timeInMillis <= fromTime.timeInMillis) {
            wakeUp.add(Calendar.DAY_OF_YEAR, 1)
        }

        return wakeUp
    }

    /**
     * Check if [currentTime] is within the sleep window defined by [wakeUpTime] and [sleepTime].
     *
     * - Same-day sleep (sleep after wake, e.g. wake 07:00, sleep 23:00): sleep is before wake or
     *   after sleep.
     * - Next-day sleep (sleep before wake, e.g. wake 07:00, sleep 01:00): sleep is from sleep time
     *   up to wake time on the same calendar day.
     */
    private fun isInSleepHours(currentTime: LocalTime, wakeUpTime: LocalTime, sleepTime: LocalTime): Boolean {
        return if (sleepTime.isAfter(wakeUpTime)) {
            currentTime.isBefore(wakeUpTime) || currentTime.isAfter(sleepTime)
        } else {
            !currentTime.isBefore(sleepTime) && currentTime.isBefore(wakeUpTime)
        }
    }

    /** True when [calendar] (default now) falls between wake-up and sleep. */
    fun isWithinWakingHours(userProfile: UserProfile, calendar: Calendar = Calendar.getInstance()): Boolean {
        val time = LocalTime.of(
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE)
        )

        val wakeUpTime = parseTime(userProfile.wakeUpTime)
        val sleepTime = parseTime(userProfile.sleepTime)

        if (wakeUpTime == null || sleepTime == null) {
            return true // Default to allowing if parsing fails
        }

        return !isInSleepHours(time, wakeUpTime, sleepTime)
    }

    /**
     * Schedule notification using AlarmManager and persist the schedule time.
     * Guards against scheduling alarms in the past, which would fire immediately.
     */
    private fun scheduleNotification(context: Context, triggerTime: Calendar) {
        if (isCurrentlySuspended(context)) {
            Log.d(TAG, "Reminders are suspended, not scheduling another hydration alarm")
            return
        }

        val now = System.currentTimeMillis()

        if (triggerTime.timeInMillis <= now) {
            Log.w(TAG, "Refusing to schedule alarm in the past. Trigger: ${triggerTime.time}, now: ${Date(now)}")
            return
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            NOTIFICATION_REQUEST_CODE,
            Intent(context, HydroNotificationReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (setAlarm(context, triggerTime.timeInMillis, pendingIntent)) {
            storeScheduledTime(context, triggerTime.timeInMillis)
            Log.d(TAG, "Scheduled reminder for: ${triggerTime.time}")
        }
    }

    /**
     * Store the scheduled notification time for UI display
     */
    private fun storeScheduledTime(context: Context, timeMillis: Long) {
        getPreferences(context).edit {
            putLong(KEY_NEXT_REMINDER_TIME, timeMillis)
            putLong(KEY_LAST_SCHEDULED_TIME, System.currentTimeMillis())
        }
        Log.d(TAG, "Stored scheduled time: ${Date(timeMillis)}")
        HydroWidgetUpdater.refreshInBackground(context)
    }

    /**
     * Clear stored notification time
     */
    private fun clearScheduledTime(context: Context) {
        getPreferences(context).edit {
            remove(KEY_NEXT_REMINDER_TIME)
            remove(KEY_LAST_SCHEDULED_TIME)
        }
        Log.d(TAG, "Cleared stored scheduled time")
        HydroWidgetUpdater.refreshInBackground(context)
    }

    /**
     * Return true if hydration reminders are currently suspended until the next user day.
     */
    fun isCurrentlySuspended(context: Context): Boolean {
        val suspendUntil = getSuspendUntilMillis(context)
        val isSuspended = suspendUntil != null && System.currentTimeMillis() < suspendUntil
        suspensionState.value = isSuspended
        return isSuspended
    }

    /**
     * Observe the current suspension state. The stored preference is read when the flow is requested,
     * and subsequent receiver or settings changes update the same in-process state flow.
     */
    fun getSuspensionState(context: Context): StateFlow<Boolean> {
        isCurrentlySuspended(context)
        return suspensionState
    }

    /**
     * Return the stored suspend-until timestamp, or null if not set.
     */
    fun getSuspendUntilMillis(context: Context): Long? {
        val value = getPreferences(context).getLong(KEY_SUSPEND_UNTIL_MILLIS, 0L)
        return if (value > 0L) value else null
    }

    /**
     * Clear any active suspend state. Called on a new user day or when the user logs water or
     * manually resumes reminders.
     */
    fun resetNotificationEngagementState(context: Context) {
        getPreferences(context).edit {
            remove(KEY_SUSPEND_UNTIL_MILLIS)
        }
        suspensionState.value = false
        cancelResumeAlarm(context)
        Log.d(TAG, "Reset notification engagement state")
    }

    /**
     * Manual "pause for today": suspend hydration reminders until the start of the next user day.
     */
    fun suspendRemindersUntilNextDay(context: Context, userProfile: UserProfile) {
        val dayEndTime = userProfile.sleepTime
        val dayEndMode = userProfile.dayEndMode
        val resumeTime = com.cemcakmak.hydrotracker.utils.UserDayCalculator
            .getNextUserDayStartMillis(dayEndTime, dayEndMode)

        getPreferences(context).edit {
            putLong(KEY_SUSPEND_UNTIL_MILLIS, resumeTime)
        }
        suspensionState.value = true

        stopNotifications(context)
        cancelSnooze(context)

        // Schedule a one-shot alarm to resume reminders at the next user-day boundary.
        scheduleResumeAlarmAt(context, resumeTime)

        Log.d(TAG, "Reminders suspended until ${Date(resumeTime)}")
    }

    /**
     * Manually resume reminders before the suspend period ends.
     */
    fun resumeReminders(context: Context, userProfile: UserProfile) {
        resetNotificationEngagementState(context)
        startNotifications(context, userProfile)
        Log.d(TAG, "Reminders manually resumed")
    }

    /**
     * Schedule the resume alarm using the stored suspend-until timestamp.
     */
    private fun scheduleResumeAlarm(context: Context) {
        val resumeTime = getSuspendUntilMillis(context) ?: return
        scheduleResumeAlarmAt(context, resumeTime)
    }

    /**
     * Schedule a one-shot alarm to resume reminders at [resumeTimeMillis].
     */
    private fun scheduleResumeAlarmAt(context: Context, resumeTimeMillis: Long) {
        if (resumeTimeMillis <= System.currentTimeMillis()) {
            Log.w(TAG, "Resume time is in the past, not scheduling resume alarm")
            return
        }

        val intent = Intent(context, ResumeNotificationsReceiver::class.java).apply {
            action = ResumeNotificationsReceiver.ACTION_RESUME_NOTIFICATIONS
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            RESUME_NOTIFICATIONS_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        setAlarm(context, resumeTimeMillis, pendingIntent)
    }

    /**
     * Cancel the scheduled resume alarm.
     */
    private fun cancelResumeAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ResumeNotificationsReceiver::class.java).apply {
            action = ResumeNotificationsReceiver.ACTION_RESUME_NOTIFICATIONS
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            RESUME_NOTIFICATIONS_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        Log.d(TAG, "Cancelled resume alarm")
    }

    /**
     * Stop all scheduled hydration reminders and dismiss the visible one.
     */
    fun stopNotifications(context: Context) {
        Log.d(TAG, "Stopping all notifications")

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val intent = Intent(context, HydroNotificationReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            NOTIFICATION_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.cancel(pendingIntent)
        Log.d(TAG, "Cancelled scheduled alarms")

        // Clear stored schedule time
        clearScheduledTime(context)

        HydroNotificationService(context).cancelReminderNotification()

        Log.d(TAG, "All notifications stopped")
    }

    /**
     * Reschedule notifications when user profile changes
     */
    fun rescheduleNotifications(context: Context, userProfile: UserProfile) {
        stopNotifications(context)
        startNotifications(context, userProfile)
    }

    /**
     * Parse time string (HH:mm) to LocalTime
     */
    private fun parseTime(timeString: String): LocalTime? {
        return try {
            LocalTime.parse(timeString, DateTimeFormatter.ofPattern("HH:mm"))
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Check if notifications should be enabled for this user
     */
    fun shouldEnableNotifications(context: Context, userProfile: UserProfile): Boolean {
        return userProfile.notificationsEnabled &&
                NotificationPermissionManager.hasNotificationPermission(context) &&
                userProfile.isOnboardingCompleted
    }

    /**
     * Get next scheduled notification time for UI display
     * Returns actual scheduled time from AlarmManager if available, formatted using the user's
     * [timeFormat] and [dateFormat] preferences.
     */
    fun getNextScheduledTime(
        context: Context,
        userProfile: UserProfile,
        timeFormat: TimeFormat = TimeFormat.SYSTEM,
        dateFormat: DateFormatPattern = DateFormatPattern.SYSTEM
    ): String? {
        val epochToFormatted: (Long) -> String = { epochMillis ->
            val localDateTime = java.time.Instant.ofEpochMilli(epochMillis)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalDateTime()
            DateTimeFormatters.formatDateTime(context, localDateTime, timeFormat, dateFormat)
        }

        // If reminders are suspended, predict the first reminder after the resume boundary.
        if (isCurrentlySuspended(context)) {
            val resumeTime = getSuspendUntilMillis(context) ?: return null
            val resumeCalendar = Calendar.getInstance().apply { timeInMillis = resumeTime }
            Log.d(TAG, "Calculating next reminder after suspension resumes at ${Date(resumeTime)}")
            val nextTime = calculateNextReminderTime(userProfile, userProfile.reminderInterval, resumeCalendar)
            return nextTime?.let { epochToFormatted(it.timeInMillis) }
        }

        // First try to get the actual scheduled time with validation
        val prefs = getPreferences(context)
        val scheduledTime = prefs.getLong(KEY_NEXT_REMINDER_TIME, 0L)
        val lastScheduled = prefs.getLong(KEY_LAST_SCHEDULED_TIME, 0L)

        // Validate scheduled time
        val now = System.currentTimeMillis()
        val validationResult = validateScheduledTime(scheduledTime, lastScheduled, now)

        if (validationResult.isValid) {
            Log.d(TAG, "Using valid scheduled time: ${Date(scheduledTime)}")
            return epochToFormatted(scheduledTime)
        } else {
            // Clear invalid cached data
            Log.w(TAG, "Invalid scheduled time detected: ${validationResult.reason}. Clearing cache.")
            clearScheduledTime(context)

            // Fallback to calculated time
            Log.d(TAG, "Calculating fresh next reminder time")
            val nextTime = calculateNextReminderTime(userProfile, userProfile.reminderInterval)
            return nextTime?.let { epochToFormatted(it.timeInMillis) }
        }
    }

    /**
     * Validate scheduled time data for consistency and sanity
     */
    private fun validateScheduledTime(scheduledTime: Long, lastScheduled: Long, currentTime: Long): ValidationResult {
        // Check if we have any scheduled time at all
        if (scheduledTime <= 0) {
            return ValidationResult(false, "No scheduled time stored")
        }

        // Check if scheduled time is in the past
        if (scheduledTime <= currentTime) {
            return ValidationResult(false, "Scheduled time is in the past")
        }

        // Check if scheduled time is too far in the future (more than 48 hours)
        val maxFutureTime = 48 * 60 * 60 * 1000L // 48 hours
        if (scheduledTime > (currentTime + maxFutureTime)) {
            return ValidationResult(false, "Scheduled time is too far in the future")
        }

        // Check if last scheduled timestamp makes sense
        if (lastScheduled <= 0) {
            return ValidationResult(false, "No last scheduled timestamp")
        }

        // Check if last scheduled is not too old (max 24 hours old)
        val maxAge = 24 * 60 * 60 * 1000L // 24 hours
        if ((currentTime - lastScheduled) > maxAge) {
            return ValidationResult(false, "Last scheduled timestamp is too old")
        }

        // Check if last scheduled is not in the future (sanity check)
        if (lastScheduled > currentTime) {
            return ValidationResult(false, "Last scheduled timestamp is in the future")
        }

        return ValidationResult(true, "Valid")
    }

    data class ValidationResult(
        val isValid: Boolean,
        val reason: String
    )

    /**
     * Clear notification cache when database schema changes are detected
     * Should be called after database migrations or schema updates
     */
    fun clearCacheOnSchemaChange(context: Context) {
        Log.i(TAG, "Clearing notification cache due to database schema change")
        clearScheduledTime(context)

        // Also cancel any pending alarms since they might be using old data
        stopNotifications(context)

        Log.i(TAG, "Notification cache cleared successfully")
    }

    /**
     * Validate and repair notification system state
     * Call this when app starts or after database issues
     */
    fun validateAndRepairNotificationState(context: Context, userProfile: UserProfile): Boolean {
        return try {
            Log.d(TAG, "Validating notification system state")

            // Check if notification permissions are still valid
            val hasPermission = NotificationPermissionManager.hasNotificationPermission(context)
            val hasExactAlarm = NotificationPermissionManager.hasExactAlarmPermission(context)

            if (!hasPermission || !hasExactAlarm) {
                Log.w(TAG, "Notification permissions missing, clearing cache")
                clearScheduledTime(context)
                false
            } else {
                // Validate cached scheduled time
                val prefs = getPreferences(context)
                val scheduledTime = prefs.getLong(KEY_NEXT_REMINDER_TIME, 0L)
                val lastScheduled = prefs.getLong(KEY_LAST_SCHEDULED_TIME, 0L)
                val now = System.currentTimeMillis()

                val validationResult = validateScheduledTime(scheduledTime, lastScheduled, now)

                if (!validationResult.isValid) {
                    Log.w(TAG, "Invalid notification state detected: ${validationResult.reason}")
                    clearScheduledTime(context)

                    // Reschedule if user has completed onboarding
                    if (userProfile.isOnboardingCompleted) {
                        Log.i(TAG, "Rescheduling notifications with fresh data")
                        startNotifications(context, userProfile)
                    }

                    true // Successfully repaired
                } else {
                    // A force stop drops alarms but keeps the stored time, so arm it again.
                    if (userProfile.notificationsEnabled) {
                        scheduleNotification(context, Calendar.getInstance().apply { timeInMillis = scheduledTime })
                    }
                    true
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error validating notification state", e)
            // Clear everything on error to prevent further issues
            clearScheduledTime(context)
            false
        }
    }

    /** Schedule the next reminder after one fired or water was logged, if reminders are on. */
    fun scheduleNextFromTriggered(
        context: Context,
        userProfile: UserProfile,
        userRepository: UserRepository? = null,
        waterIntakeRepository: com.cemcakmak.hydrotracker.data.database.repository.WaterIntakeRepository? = null
    ): Job? {
        if (!userProfile.notificationsEnabled || isCurrentlySuspended(context)) return null
        return scheduleNextReminder(context, userProfile, userRepository, waterIntakeRepository)
    }

    /**
     * Call this whenever the user adds water. The next reminder is rescheduled from now using a
     * dynamically calculated interval so small, frequent entries still leave room for the remaining
     * reminders before sleep.
     */
    fun onWaterEntryAdded(
        context: Context,
        userProfile: UserProfile,
        userRepository: UserRepository? = null,
        waterIntakeRepository: com.cemcakmak.hydrotracker.data.database.repository.WaterIntakeRepository? = null
    ): Job? {
        Log.d(TAG, "Water entry added, bumping next reminder")
        if (!userProfile.notificationsEnabled) {
            Log.d(TAG, "Notifications disabled by user, not rescheduling")
            return null
        }
        resetNotificationEngagementState(context)
        cancelSnooze(context)
        return scheduleNextFromTriggered(context, userProfile, userRepository, waterIntakeRepository)
    }

    /**
     * Resolve the reminder interval. In custom mode the user's interval is honoured.
     * In automatic mode the interval is computed from the remaining goal and remaining awake time.
     * During sleep, use the saved full-day interval for the next morning's first reminder.
     */
    private suspend fun resolveReminderInterval(
        userProfile: UserProfile,
        waterIntakeRepository: com.cemcakmak.hydrotracker.data.database.repository.WaterIntakeRepository
    ): Int {
        if (userProfile.reminderIntervalMode == ReminderIntervalMode.CUSTOM) {
            return userProfile.customReminderInterval.coerceAtLeast(1)
        }

        val now = Calendar.getInstance()
        val wakeUpTime = parseTime(userProfile.wakeUpTime)
        val sleepTime = parseTime(userProfile.sleepTime)
        val currentTime = LocalTime.of(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
        if (wakeUpTime != null && sleepTime != null &&
            isInSleepHours(currentTime, wakeUpTime, sleepTime)
        ) {
            return userProfile.reminderInterval.coerceAtLeast(1)
        }

        val progress = waterIntakeRepository.getTodayProgress().first()
        val remainingAmount = (progress.dailyGoal - progress.currentIntake).coerceAtLeast(0.0)
        val remainingAwakeMinutes = if (sleepTime != null) {
            calculateRemainingAwakeMinutes(now, sleepTime).toDouble()
        } else {
            480.0 // 8 hours fallback
        }

        return WaterCalculator.calculateDynamicReminderInterval(
            remainingAmountMl = remainingAmount,
            remainingAwakeMinutes = remainingAwakeMinutes,
            reminderIntervalMode = ReminderIntervalMode.AUTOMATIC
        )
    }

    /**
     * Calculate the minutes remaining until the given sleep time today (or tomorrow if it has
     * already passed).
     */
    private fun calculateRemainingAwakeMinutes(now: Calendar, sleepTime: LocalTime): Int {
        val sleepToday = now.clone() as Calendar
        sleepToday.set(Calendar.HOUR_OF_DAY, sleepTime.hour)
        sleepToday.set(Calendar.MINUTE, sleepTime.minute)
        sleepToday.set(Calendar.SECOND, 0)
        sleepToday.set(Calendar.MILLISECOND, 0)

        if (sleepToday.timeInMillis <= now.timeInMillis) {
            sleepToday.add(Calendar.DAY_OF_YEAR, 1)
        }

        return ((sleepToday.timeInMillis - now.timeInMillis) / 60_000).toInt().coerceAtLeast(0)
    }

    /**
     * Schedule the daily fun-fact notification at a random time within the user's waking hours.
     * If the chosen time has already passed today, it is scheduled for tomorrow.
     * When [forNextDay] is true the random time is picked within tomorrow's waking hours, so a
     * fun fact that has already fired today cannot re-fire a second time the same day.
     */
    fun scheduleFunFact(context: Context, userProfile: UserProfile, forNextDay: Boolean = false) {
        if (!userProfile.funFactsEnabled) {
            Log.d(TAG, "Fun facts disabled, not scheduling")
            return
        }

        if (!NotificationPermissionManager.hasNotificationPermission(context)) {
            Log.w(TAG, "Cannot schedule fun fact: notification permission not granted")
            return
        }

        val wakeUpTime = parseTime(userProfile.wakeUpTime)
        val sleepTime = parseTime(userProfile.sleepTime)

        if (wakeUpTime == null || sleepTime == null) {
            Log.e(TAG, "Failed to parse wake/sleep time for fun-fact scheduling")
            return
        }

        val baseDay = Calendar.getInstance()
        if (forNextDay) {
            baseDay.add(Calendar.DAY_OF_YEAR, 1)
        }
        val triggerTime = calculateRandomFunFactTime(baseDay, wakeUpTime, sleepTime)
        if (triggerTime == null) {
            Log.w(TAG, "Could not calculate fun-fact time")
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, FunFactReceiver::class.java).apply {
            action = FunFactReceiver.ACTION_SHOW_FUN_FACT
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            FUN_FACT_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                Log.e(TAG, "Cannot schedule exact alarms - permission not granted")
                return
            }

            if (triggerTime.timeInMillis <= System.currentTimeMillis()) {
                Log.w(TAG, "Calculated fun-fact time is in the past, skipping schedule")
                return
            }

            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerTime.timeInMillis,
                pendingIntent
            )

            getPreferences(context).edit {
                putLong(KEY_NEXT_FUN_FACT_TIME, triggerTime.timeInMillis)
            }

            Log.d(TAG, "Scheduled fun fact for: ${triggerTime.time}")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule fun fact", e)
        }
    }

    /**
     * Cancel the scheduled fun-fact alarm and any visible fun-fact notification.
     */
    fun cancelFunFacts(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, FunFactReceiver::class.java).apply {
            action = FunFactReceiver.ACTION_SHOW_FUN_FACT
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            FUN_FACT_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        HydroNotificationService(context).cancelFunFactNotification()
        getPreferences(context).edit { remove(KEY_NEXT_FUN_FACT_TIME) }
        Log.d(TAG, "Cancelled fun-fact alarm and notification")
    }

    /**
     * Pick a random time between wake-up and sleep and return it as a [Calendar].
     * Returns null if the awake window cannot be determined.
     */
    private fun calculateRandomFunFactTime(
        now: Calendar,
        wakeUpTime: LocalTime,
        sleepTime: LocalTime
    ): Calendar? {
        val wakeUp = now.clone() as Calendar
        wakeUp.set(Calendar.HOUR_OF_DAY, wakeUpTime.hour)
        wakeUp.set(Calendar.MINUTE, wakeUpTime.minute)
        wakeUp.set(Calendar.SECOND, 0)
        wakeUp.set(Calendar.MILLISECOND, 0)

        val sleep = now.clone() as Calendar
        sleep.set(Calendar.HOUR_OF_DAY, sleepTime.hour)
        sleep.set(Calendar.MINUTE, sleepTime.minute)
        sleep.set(Calendar.SECOND, 0)
        sleep.set(Calendar.MILLISECOND, 0)

        if (sleep.timeInMillis <= wakeUp.timeInMillis) {
            sleep.add(Calendar.DAY_OF_YEAR, 1)
        }

        val awakeMinutes = ((sleep.timeInMillis - wakeUp.timeInMillis) / 60_000).toInt()
        if (awakeMinutes <= 0) return null

        val randomOffsetMinutes = Random().nextInt(awakeMinutes)
        val triggerTime = wakeUp.clone() as Calendar
        triggerTime.add(Calendar.MINUTE, randomOffsetMinutes)

        if (triggerTime.timeInMillis <= now.timeInMillis) {
            triggerTime.add(Calendar.DAY_OF_YEAR, 1)
        }

        return triggerTime
    }
}