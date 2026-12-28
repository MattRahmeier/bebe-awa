package com.cemcakmak.hydrotracker

import com.cemcakmak.hydrotracker.data.models.ActivityLevel
import com.cemcakmak.hydrotracker.data.models.ActivityLevel.SEDENTARY
import com.cemcakmak.hydrotracker.data.models.ActivityLevel.VERY_ACTIVE
import com.cemcakmak.hydrotracker.data.models.AgeGroup
import com.cemcakmak.hydrotracker.data.models.Gender.FEMALE
import com.cemcakmak.hydrotracker.data.models.Gender.MALE
import com.cemcakmak.hydrotracker.data.models.HydrationStandard
import com.cemcakmak.hydrotracker.data.models.UserProfile
import com.cemcakmak.hydrotracker.utils.WaterCalculator
import com.cemcakmak.hydrotracker.utils.parseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GotinhaGoalTest {
    private fun goal(
        kg: Double?,
        cm: Double? = null,
        male: Boolean = false,
        activity: ActivityLevel = SEDENTARY,
        standard: HydrationStandard = HydrationStandard.EFSA
    ) = WaterCalculator.calculateDailyWaterGoal(if (male) MALE else FEMALE, activity, kg, standard, cm)

    @Test fun weightSexAndHeightChangeTheGoal() {
        assertEquals(1600.0, goal(null), 0.0)
        assertEquals(2000.0, goal(null, male = true), 0.0)
        assertEquals(1600.0, goal(60.0, 160.0), 0.0)
        assertEquals(1650.0, goal(70.0, 160.0), 0.0)
        assertEquals(1750.0, goal(90.0, 160.0), 0.0)
        assertEquals(2150.0, goal(null, standard = HydrationStandard.IOM), 0.0)
        assertEquals(2200.0, goal(null, activity = VERY_ACTIVE), 0.0)
    }

    @Test fun goalStaysWithinBounds() {
        assertEquals(1500.0, goal(35.0), 0.0)
        assertEquals(4000.0, goal(250.0, male = true, activity = VERY_ACTIVE), 0.0)
    }

    @Test fun heatAndHumidityOnlyRaiseTheGoal() {
        assertEquals(0.0, WaterCalculator.weatherAdjustment(10.0, 90), 0.0)
        assertEquals(0.0, WaterCalculator.weatherAdjustment(24.0, 90), 0.0)
        assertEquals(250.0, WaterCalculator.weatherAdjustment(30.0, 30), 0.0)
        assertEquals(250.0, WaterCalculator.weatherAdjustment(30.0), 0.0)
        assertEquals(400.0, WaterCalculator.weatherAdjustment(32.0, 75), 0.0)
        assertEquals(750.0, WaterCalculator.weatherAdjustment(45.0, 100), 0.0)
    }

    @Test fun weatherCountsOnlyForItsDayAndIsCapped() {
        val profile = UserProfile(
            name = "Test", gender = FEMALE, ageGroup = AgeGroup.ADULT_31_50, activityLevel = SEDENTARY,
            wakeUpTime = "07:00", sleepTime = "23:00", dailyWaterGoal = 3800.0, reminderInterval = 60,
            weatherDate = "2026-01-01", weatherAdjustmentMl = 500.0
        )
        assertEquals(4000.0, profile.goalFor("2026-01-01"), 0.0)
        assertEquals(3800.0, profile.goalFor("2026-01-02"), 0.0)
        assertEquals(4500.0, profile.copy(dailyWaterGoal = 4500.0).goalFor("2026-01-01"), 0.0)
    }

    @Test fun bodyInput() {
        assertEquals(62.5, parseBody("62,5", 30.0, 250.0)!!, 0.0)
        assertNull(parseBody("6", 30.0, 250.0))
        assertNull(parseBody("NaN", 30.0, 250.0))
    }
}
