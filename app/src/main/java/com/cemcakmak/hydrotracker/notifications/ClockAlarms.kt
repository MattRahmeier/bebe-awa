package com.cemcakmak.hydrotracker.notifications

import android.content.Intent
import android.provider.AlarmClock
import java.time.Duration
import java.time.LocalTime
import java.util.Calendar

/** Alarms created in the phone's own Clock app. */
object ClockAlarms {

    /**
     * [count] times spread evenly between waking up and going to sleep, both ends excluded.
     * A [sleep] time at or before [wake] means after midnight.
     */
    fun spread(wake: LocalTime, sleep: LocalTime, count: Int): List<LocalTime> {
        var awakeMinutes = Duration.between(wake, sleep).toMinutes()
        if (awakeMinutes <= 0) awakeMinutes += 24 * 60
        return (1..count).map { wake.plusMinutes(awakeMinutes * it / (count + 1)) }
    }

    /** An every-day alarm, created without opening the Clock app's editor. */
    fun setAlarmIntent(time: LocalTime, label: String): Intent = Intent(AlarmClock.ACTION_SET_ALARM)
        .putExtra(AlarmClock.EXTRA_HOUR, time.hour)
        .putExtra(AlarmClock.EXTRA_MINUTES, time.minute)
        .putExtra(AlarmClock.EXTRA_MESSAGE, label)
        .putExtra(AlarmClock.EXTRA_DAYS, ArrayList((Calendar.SUNDAY..Calendar.SATURDAY).toList()))
        .putExtra(AlarmClock.EXTRA_VIBRATE, true)
        .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
}
