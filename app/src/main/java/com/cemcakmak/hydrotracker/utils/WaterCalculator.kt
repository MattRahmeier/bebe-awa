package com.cemcakmak.hydrotracker.utils

import android.content.Context
import android.util.Log
import com.cemcakmak.hydrotracker.data.models.ActivityLevel
import com.cemcakmak.hydrotracker.data.models.Gender
import com.cemcakmak.hydrotracker.data.models.HydrationStandard
import com.cemcakmak.hydrotracker.data.models.ReminderIntervalMode
import com.cemcakmak.hydrotracker.data.models.UserProfile
import com.cemcakmak.hydrotracker.data.models.VolumeUnit
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * Daily goal for what is *drunk* (water and other beverages), in ml. Sources and limits: assets/sources.md.
 */
object WaterCalculator {

    // Body weights the per-sex baselines refer to
    private const val FEMALE_REFERENCE_KG = 60.0
    private const val MALE_REFERENCE_KG = 70.0

    // EFSA/IOM values are total water; food supplies about 20% of it
    private const val DRINKS_SHARE = 0.8

    // Yamada 2022: ~14 ml of water turnover per kg; kept lower because turnover is not all drinking
    private const val ML_PER_KG = 10.0

    const val MIN_GOAL_ML = 1500.0
    const val MAX_GOAL_ML = 4000.0

    /** Weight above BMI 25 is mostly fat, which holds little water. The 40% is an estimate, not a published figure. */
    fun effectiveWeight(weightKg: Double, heightCm: Double?): Double {
        if (heightCm == null) return weightKg
        val bmi25 = 25.0 * (heightCm / 100) * (heightCm / 100)
        return if (weightKg > bmi25) bmi25 + 0.4 * (weightKg - bmi25) else weightKg
    }

    /**
     * Extra drinks for a hot day; humidity (%, 0 = unknown) only counts together with heat.
     * Deliberately about half of the Yamada 2022 effect, since air conditioning reduces exposure.
     * Cold days are not reduced: no guideline recommends drinking less.
     */
    fun weatherAdjustment(maxTempC: Double, humidity: Int = 0): Double {
        val degrees = (maxTempC - 24).coerceAtLeast(0.0)
        val perDegree = 40 + 0.5 * (humidity.coerceAtMost(100) - 50).coerceAtLeast(0)
        return roundTo50(degrees * perDegree).coerceAtMost(750.0)
    }

    private fun roundTo50(ml: Double): Double = (ml / 50).roundToInt() * 50.0

    fun calculateDailyWaterGoal(profile: UserProfile): Double = calculateDailyWaterGoal(
        gender = profile.gender,
        activityLevel = profile.activityLevel,
        weight = profile.weight,
        hydrationStandard = profile.hydrationStandard,
        height = profile.heightCm
    )

    /**
     * Calculates daily water intake goal based on user profile
     *
     * @param gender User's gender
     * @param activityLevel User's activity level
     * @param weight User's weight in kg (optional for more precise calculation)
     * @param hydrationStandard EFSA (default) or IOM standards
     * @return Daily water intake goal in milliliters
     */
    fun calculateDailyWaterGoal(
        gender: Gender,
        activityLevel: ActivityLevel,
        weight: Double? = null,
        hydrationStandard: HydrationStandard = HydrationStandard.EFSA,
        height: Double? = null
    ): Double {

        val male = hydrationStandard.getMaleIntake()
        val female = hydrationStandard.getFemaleIntake()
        val (totalWater, referenceKg) = when (gender) {
            Gender.MALE -> male to MALE_REFERENCE_KG
            Gender.FEMALE -> female to FEMALE_REFERENCE_KG
            Gender.OTHER -> (male + female) / 2 to (MALE_REFERENCE_KG + FEMALE_REFERENCE_KG) / 2
        }
        // No age adjustment: EFSA sets the same intake for older adults
        val weightAdjustment = weight?.let { ML_PER_KG * (effectiveWeight(it, height) - referenceKg) } ?: 0.0

        return roundTo50(totalWater * DRINKS_SHARE + weightAdjustment + getActivityAddition(activityLevel))
            .coerceIn(MIN_GOAL_ML, MAX_GOAL_ML)
    }

    // EFSA already assumes moderate activity (PAL 1.6), so these are small; sweat from long exercise is extra
    private fun getActivityAddition(activityLevel: ActivityLevel): Double {
        return when (activityLevel) {
            ActivityLevel.SEDENTARY -> 0.0
            ActivityLevel.LIGHT -> 100.0
            ActivityLevel.MODERATE -> 200.0
            ActivityLevel.ACTIVE -> 400.0
            ActivityLevel.VERY_ACTIVE -> 600.0
        }
    }

    /**
     * Calculates optimal reminder interval based on awake hours and daily goal
     *
     * @param wakeUpTime Wake-up time in HH:mm format
     * @param sleepTime Sleep time in HH:mm format
     * @param dailyGoal Daily water goal in milliliters
     * @param reminderIntervalMode Auto or Custom mode
     * @param customReminderInterval User-defined interval in minutes (used only in Custom mode)
     * @return Optimal reminder interval in minutes
     */
    fun calculateReminderInterval(
        wakeUpTime: String,
        sleepTime: String,
        dailyGoal: Double,
        reminderIntervalMode: ReminderIntervalMode = ReminderIntervalMode.AUTOMATIC,
        customReminderInterval: Int = 60
    ): Int {
        if (reminderIntervalMode == ReminderIntervalMode.CUSTOM) {
            return customReminderInterval.coerceAtLeast(1)
        }

        val awakeHours = calculateAwakeHours(wakeUpTime, sleepTime)

        Log.d("Awake Hours", "Awake hours: $awakeHours")

        // Glass-based reminder count: one reminder per 200 ml glass
        val targetReminders = (dailyGoal / 200.0).roundToInt().coerceAtLeast(1)

        val intervalMinutes = ((awakeHours * 60) / targetReminders).toInt()

        return intervalMinutes.coerceAtLeast(1)
    }

    /**
     * Calculates a dynamic reminder interval based on how much water is still needed and how
     * much awake time remains. This ensures users receive enough reminders to reach their goal
     * even if they log only small amounts.
     *
     * @param remainingAmountMl Millilitres still needed to reach the daily goal.
     * @param remainingAwakeMinutes Minutes left until sleep time.
     * @param reminderIntervalMode Auto or Custom mode.
     * @param customReminderInterval User-defined interval in minutes (used only in Custom mode).
     * @param averageDrinkSizeMl Estimated drink size for interval calculation (default 200 ml).
     * @return Interval in minutes.
     */
    fun calculateDynamicReminderInterval(
        remainingAmountMl: Double,
        remainingAwakeMinutes: Double,
        reminderIntervalMode: ReminderIntervalMode = ReminderIntervalMode.AUTOMATIC,
        customReminderInterval: Int = 60,
        averageDrinkSizeMl: Double = 200.0
    ): Int {
        if (reminderIntervalMode == ReminderIntervalMode.CUSTOM) {
            return customReminderInterval.coerceAtLeast(1)
        }

        if (remainingAmountMl <= 0 || remainingAwakeMinutes <= 0) {
            return calculateReminderInterval(
                wakeUpTime = "07:00",
                sleepTime = "23:00",
                dailyGoal = 2000.0,
                reminderIntervalMode = ReminderIntervalMode.AUTOMATIC
            )
        }

        val remindersNeeded = (remainingAmountMl / averageDrinkSizeMl).coerceAtLeast(1.0)
        val intervalMinutes = (remainingAwakeMinutes / remindersNeeded).toInt()

        val minInterval = 15
        val maxInterval = 120
        return intervalMinutes.coerceIn(minInterval, maxInterval)
    }

    /**
     * Calculates awake hours from wake up and sleep times
     */
    fun calculateAwakeHours(wakeUpTime: String, sleepTime: String): Double {
        return try {
            val formatter = DateTimeFormatter.ofPattern("HH:mm")
            val wakeUp = LocalTime.parse(wakeUpTime, formatter)
            val sleep = LocalTime.parse(sleepTime, formatter)

            val awakeMinutes = if (sleep.isAfter(wakeUp)) {
                // Same day (e.g., wake at 07:00, sleep at 23:00)
                sleep.toSecondOfDay() - wakeUp.toSecondOfDay()
            } else {
                // Next day (e.g., wake at 07:00, sleep at 01:00 next day)
                (24 * 3600) - wakeUp.toSecondOfDay() + sleep.toSecondOfDay()
            } / 60

            awakeMinutes / 60.0

        } catch (_: Exception) {
            // Fallback to 16 hours if time parsing fails
            16.0
        }
    }

    /**
     * Formats water amount for display in the user's preferred [volumeUnit].
     *
     * @param context Context for resolving unit labels.
     * @param amountMl Amount in milliliters.
     * @param volumeUnit The user's preferred display unit.
     * @return Formatted string (e.g., "750 ml" or "25.4 fl oz").
     */
    fun formatWaterAmount(context: Context, amountMl: Double, volumeUnit: VolumeUnit): String {
        return VolumeUnitConverter.format(context, amountMl, volumeUnit)
    }
}