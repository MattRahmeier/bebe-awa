package com.cemcakmak.hydrotracker.widgets

import android.content.Context
import com.cemcakmak.hydrotracker.R
import com.cemcakmak.hydrotracker.data.models.TimeFormat
import com.cemcakmak.hydrotracker.data.models.UserProfile
import com.cemcakmak.hydrotracker.notifications.HydroNotificationScheduler
import com.cemcakmak.hydrotracker.utils.DateTimeFormatters
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal enum class ReminderStatus { NONE, DUE, PAUSED, SCHEDULED }

internal fun reminderStatus(
    enabled: Boolean,
    goalAchieved: Boolean,
    unanswered: Boolean,
    suspended: Boolean,
    nextMillis: Long,
    now: Long,
): ReminderStatus = when {
    !enabled || goalAchieved -> ReminderStatus.NONE
    // A reminder fired and nothing was logged since.
    unanswered -> ReminderStatus.DUE
    suspended -> ReminderStatus.PAUSED
    nextMillis <= 0L -> ReminderStatus.NONE
    nextMillis <= now -> ReminderStatus.DUE
    else -> ReminderStatus.SCHEDULED
}

/** Rounded up, so it says 1 min until the reminder really rings. */
internal fun minutesUntil(next: Long, now: Long): Int = ((next - now + 59_999) / 60_000).toInt()

/**
 * One line for the widgets about the next water break; empty when there is none.
 * With [countdown] a scheduled break takes two lines: what it is, then when and how long until then.
 */
internal fun nextReminderLine(
    context: Context,
    profile: UserProfile?,
    goalAchieved: Boolean,
    timeFormat: TimeFormat,
    lastDrinkMillis: Long?,
    countdown: Boolean = false,
): String {
    if (profile == null) return ""
    // Read the raw alarm time: getNextScheduledTime() formats a date, and replaces a passed
    // time with a fresh guess (clearing the stored one), which would hide an overdue reminder.
    val prefs = context.getSharedPreferences("hydro_notification_prefs", Context.MODE_PRIVATE)
    val next = prefs.getLong("next_reminder_time", 0L)
    val shown = prefs.getLong("last_reminder_shown_time", 0L)
    val shownToday = shown > 0L &&
        Instant.ofEpochMilli(shown).atZone(ZoneId.systemDefault()).toLocalDate() == LocalDate.now()
    val status = reminderStatus(
        enabled = profile.notificationsEnabled,
        goalAchieved = goalAchieved,
        unanswered = shownToday && shown > (lastDrinkMillis ?: 0L),
        suspended = HydroNotificationScheduler.isCurrentlySuspended(context),
        nextMillis = next,
        now = System.currentTimeMillis(),
    )
    return when (status) {
        ReminderStatus.NONE -> ""
        ReminderStatus.DUE -> context.getString(R.string.home_reminder_due)
        ReminderStatus.PAUSED -> context.getString(R.string.home_reminders_paused_hint)
        ReminderStatus.SCHEDULED -> {
            val at = Instant.ofEpochMilli(next).atZone(ZoneId.systemDefault())
            val time = DateTimeFormatters.formatTime(context, at.toLocalTime(), timeFormat)
            if (countdown) {
                val minutes = minutesUntil(next, System.currentTimeMillis())
                val left = when {
                    at.toLocalDate() != LocalDate.now() -> null
                    minutes < 60 -> context.getString(R.string.home_break_in_minutes, minutes)
                    else -> context.getString(R.string.home_break_in_hours, minutes / 60, minutes % 60)
                }
                val moment = if (left == null) context.getString(R.string.home_break_tomorrow, time) else "$time · $left"
                return context.getString(R.string.home_break_title) + "\n" + moment
            }
            val text = if (at.toLocalDate() == LocalDate.now()) {
                R.string.home_reminder_at
            } else {
                R.string.home_reminder_tomorrow
            }
            context.getString(text, time)
        }
    }
}
