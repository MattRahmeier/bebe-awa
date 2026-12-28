// QuickAddWaterReceiver.kt
// Location: app/src/main/java/com/cemcakmak/hydrotracker/notifications/QuickAddWaterReceiver.kt

package com.cemcakmak.hydrotracker.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.cemcakmak.hydrotracker.R
import com.cemcakmak.hydrotracker.data.database.DatabaseInitializer
import com.cemcakmak.hydrotracker.data.database.repository.WaterIntakeRepository
import com.cemcakmak.hydrotracker.data.database.repository.WaterProgress
import com.cemcakmak.hydrotracker.data.models.ContainerPreset
import com.cemcakmak.hydrotracker.data.models.UserProfile
import com.cemcakmak.hydrotracker.data.repository.UserRepository
import kotlinx.coroutines.flow.first

/**
 * BroadcastReceiver to handle quick water addition from notifications
 * Allows users to log water without opening the app
 */
class QuickAddWaterReceiver : BroadcastReceiver() {

    /** Result of [logWater]: progress fractions around the new entry. */
    data class Logged(
        val progressBefore: Float,
        val progressAfter: Float,
        val userProfile: UserProfile?,
        val progress: WaterProgress
    )

    companion object {
        const val ACTION_QUICK_ADD_WATER = "com.cemcakmak.hydrotracker.QUICK_ADD_WATER"
        const val EXTRA_CONTAINER_VOLUME = "extra_container_volume"
        const val EXTRA_CONTAINER_NAME = "extra_container_name"
        private const val DEFAULT_QUICK_ADD_AMOUNT = 250.0

        /** Her usual drinks first, then the configured containers; never empty. */
        suspend fun reminderPresets(
            context: Context,
            waterIntakeRepository: WaterIntakeRepository
        ): List<ContainerPreset> {
            val presets = try {
                val usual = waterIntakeRepository.getQuickAddPresets()
                val configured = DatabaseInitializer.getContainerPresetRepository(context).getAllPresets().first()
                (listOfNotNull(usual.primary, usual.secondary) + configured).distinctBy { it.volume }.take(3)
            } catch (e: Exception) {
                Log.e("QuickAddWater", "Could not read the presets", e)
                emptyList()
            }
            return presets.ifEmpty {
                listOf(
                    ContainerPreset(
                        name = context.getString(R.string.notification_quick_add_preset_name),
                        volume = DEFAULT_QUICK_ADD_AMOUNT,
                        isDefault = false
                    )
                )
            }
        }

        /** The one way a reminder logs water: saves it and moves the next reminder. Null if saving failed. */
        suspend fun logWater(context: Context, amount: Double, containerName: String): Logged? {
            val userRepository = UserRepository(context)
            val waterIntakeRepository = DatabaseInitializer.getWaterIntakeRepository(context, userRepository)
            val before = waterIntakeRepository.getTodayProgress().first().progress

            waterIntakeRepository.addWaterIntake(
                amount = amount,
                containerPreset = ContainerPreset(name = containerName, volume = amount, isDefault = false),
                note = context.getString(R.string.notification_quick_add_note)
            ).onFailure {
                Log.e("QuickAddWater", "Failed to add quick water", it)
                return null
            }

            val userProfile = userRepository.userProfile.first()
            val progress = waterIntakeRepository.getTodayProgress().first()
            if (userProfile != null) {
                HydroNotificationScheduler.onWaterEntryAdded(
                    context,
                    userProfile,
                    userRepository = userRepository,
                    waterIntakeRepository = waterIntakeRepository
                )?.join()
            }
            return Logged(before, progress.progress, userProfile, progress)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_QUICK_ADD_WATER) return
        val amount = intent.getDoubleExtra(EXTRA_CONTAINER_VOLUME, DEFAULT_QUICK_ADD_AMOUNT)
        val name = intent.getStringExtra(EXTRA_CONTAINER_NAME)
            ?: context.getString(R.string.notification_quick_add_preset_name)

        runAsync {
            val logged = logWater(context, amount, name) ?: return@runAsync
            val userProfile = logged.userProfile ?: return@runAsync
            // Brief feedback with the updated progress
            HydroNotificationService(context).showQuickAddFeedbackNotification(userProfile, logged.progress, amount)
        }
    }
}
