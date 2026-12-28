package com.cemcakmak.hydrotracker.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.cemcakmak.hydrotracker.data.repository.UserRepository
import kotlinx.coroutines.flow.first

/**
 * BroadcastReceiver that handles device boot completion and app updates
 * Reschedules notifications after system restart
 */
class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                Log.d(TAG, "Received ${intent.action}, rescheduling notifications")
                // A changed clock makes the stored time meaningless.
                val keepTime = intent.action == Intent.ACTION_BOOT_COMPLETED ||
                    intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
                rescheduleNotifications(context, keepTime)
            }
        }
    }

    private fun rescheduleNotifications(context: Context, keepTime: Boolean) {
        runAsync {
            try {
                val userRepository = UserRepository(context)
                val userProfile = userRepository.userProfile.first()

                if (userProfile != null && userProfile.isOnboardingCompleted) {
                    if (NotificationPermissionManager.hasNotificationPermission(context)) {
                        Log.d(TAG, "Rescheduling notifications for user")
                        if (!keepTime || !HydroNotificationScheduler.restoreStoredReminder(context, userProfile)) {
                            HydroNotificationScheduler.startNotifications(context, userProfile)?.join()
                        }
                        if (userProfile.funFactsEnabled) {
                            HydroNotificationScheduler.scheduleFunFact(context, userProfile)
                        }
                    } else {
                        Log.d(TAG, "Notification permission not granted, skipping reschedule")
                    }
                } else {
                    Log.d(TAG, "User profile not found or onboarding not completed")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error rescheduling notifications after boot", e)
                HydroNotificationScheduler.scheduleRetry(context)
            }
        }
    }
}