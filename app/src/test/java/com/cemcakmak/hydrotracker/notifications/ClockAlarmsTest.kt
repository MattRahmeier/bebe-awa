package com.cemcakmak.hydrotracker.notifications

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class ClockAlarmsTest {

    @Test
    fun `alarms are spread evenly between wake up and sleep`() {
        assertEquals(
            listOf("10:00", "13:00", "16:00", "19:00").map(LocalTime::parse),
            ClockAlarms.spread(LocalTime.of(7, 0), LocalTime.of(22, 0), 4)
        )
    }

    @Test
    fun `sleeping after midnight wraps around`() {
        assertEquals(
            listOf("14:00", "18:00", "22:00", "02:00").map(LocalTime::parse),
            ClockAlarms.spread(LocalTime.of(10, 0), LocalTime.of(6, 0), 4)
        )
    }
}
