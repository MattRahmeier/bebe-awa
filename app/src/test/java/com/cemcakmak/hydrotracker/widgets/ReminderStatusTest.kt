package com.cemcakmak.hydrotracker.widgets

import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderStatusTest {
    private fun status(
        enabled: Boolean = true,
        goal: Boolean = false,
        unanswered: Boolean = false,
        suspended: Boolean = false,
        next: Long = 2_000L,
    ) = reminderStatus(enabled, goal, unanswered, suspended, next, now = 1_000L)

    @Test
    fun picksTheRightState() {
        assertEquals(ReminderStatus.SCHEDULED, status())
        assertEquals(ReminderStatus.DUE, status(next = 500L))
        assertEquals(ReminderStatus.DUE, status(unanswered = true))
        assertEquals(ReminderStatus.PAUSED, status(suspended = true, next = 0L))
        assertEquals(ReminderStatus.NONE, status(next = 0L))
        assertEquals(ReminderStatus.NONE, status(goal = true, unanswered = true))
        assertEquals(ReminderStatus.NONE, status(enabled = false))
    }

    @Test
    fun `countdown rounds up to the next minute`() {
        assertEquals(1, minutesUntil(next = 1_000, now = 0))
        assertEquals(1, minutesUntil(next = 60_000, now = 0))
        assertEquals(65, minutesUntil(next = 65 * 60_000L, now = 0))
    }
}
