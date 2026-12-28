// HydroNotificationService.kt
// Location: app/src/main/java/com/cemcakmak/hydrotracker/notifications/HydroNotificationService.kt

package com.cemcakmak.hydrotracker.notifications

import androidx.core.net.toUri
import android.media.AudioAttributes
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.graphics.drawable.IconCompat
import com.cemcakmak.hydrotracker.MainActivity
import com.cemcakmak.hydrotracker.R
import com.cemcakmak.hydrotracker.data.models.ContainerPreset
import com.cemcakmak.hydrotracker.data.models.UserProfile
import com.cemcakmak.hydrotracker.data.database.repository.WaterProgress
import com.cemcakmak.hydrotracker.memes.Memes
import com.cemcakmak.hydrotracker.utils.AppLocale
import com.cemcakmak.hydrotracker.utils.VolumeUnitConverter

/**
 * Service for creating and managing hydration reminder notifications
 * Integrates with HydroTracker's Material 3 Expressive design system
 */
class HydroNotificationService(context: Context) {

    private val context = AppLocale.wrap(context)

    private val notificationManager = NotificationManagerCompat.from(context)

    companion object {
        // A channel's importance cannot be raised after creation, hence the new id.
        const val REMINDER_CHANNEL_ID = "hydro_reminders_v2"
        private const val OLD_REMINDER_CHANNEL_ID = "hydro_reminders"
        private const val ALERT_CHANNEL_PREFIX = "hydro_alert_"
        const val FUN_FACTS_CHANNEL_ID = "hydro_fun_facts"
        const val NOTIFICATION_ID = 1001
        const val FUN_FACT_NOTIFICATION_ID = 1002
    }

    init {
        createNotificationChannels()
    }

    /**
     * Create notification channels for hydration reminders and daily fun facts.
     * Required for Android 8.0+ (API 26+).
     */
    private fun createNotificationChannels() {
        val reminderChannel = NotificationChannel(
            REMINDER_CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_description)
            enableVibration(true)
            setShowBadge(true)
        }

        val funFactsChannel = NotificationChannel(
            FUN_FACTS_CHANNEL_ID,
            context.getString(R.string.notification_channel_fun_facts_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_fun_facts_description)
            enableVibration(true)
            setShowBadge(true)
        }

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.deleteNotificationChannel(OLD_REMINDER_CHANNEL_ID)
        notificationManager.createNotificationChannels(listOf(reminderChannel, funFactsChannel))
    }

    /** Android freezes a channel's sound and vibration, so each combination has its own channel; only one is kept. */
    private fun alertChannel(profile: UserProfile): String {
        val manager = context.getSystemService(NotificationManager::class.java)
        val id = "$ALERT_CHANNEL_PREFIX${profile.alertWithSound}_${profile.alertVibrate}"
        manager.notificationChannels
            .filter { it.id.startsWith(ALERT_CHANNEL_PREFIX) && it.id != id }
            .forEach { manager.deleteNotificationChannel(it.id) }
        manager.createNotificationChannel(
            NotificationChannel(id, context.getString(R.string.alert_channel_name), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.notification_channel_description)
                setSound(
                    // By name: the channel outlives app updates, which renumber resources.
                    if (profile.alertWithSound) {
                        "android.resource://${context.packageName}/raw/${context.resources.getResourceEntryName(R.raw.alert_bell)}".toUri()
                    } else null,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                enableVibration(profile.alertVibrate)
                setShowBadge(true)
            }
        )
        return id
    }

    /**
     * Show a hydration reminder with a meme, quick-add actions and "pause for today".
     * Loads a bitmap, so call it off the main thread.
     */
    fun showHydrationReminder(
        userProfile: UserProfile,
        waterProgress: WaterProgress,
        quickAddPresets: List<ContainerPreset> = emptyList()
    ) {
        if (!NotificationPermissionManager.hasNotificationPermission(context)) {
            return
        }

        val content = NotificationContentProvider.getNotificationContent(
            context = context,
            reminderStyle = userProfile.reminderStyle,
            currentProgress = waterProgress.progress,
            dailyGoal = userProfile.goalToday,
            volumeUnit = userProfile.volumeUnit
        )

        val notification = buildNotification(content, waterProgress, userProfile, quickAddPresets)

        try {
            // Every reminder has to ring and pop up again, even if the last one was not dismissed.
            notificationManager.cancel(NOTIFICATION_ID)
            notificationManager.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            println("Notification permission denied: ${e.message}")
        }
    }

    /**
     * Show a brief post-quick-add feedback notification.
     *
     * The quick-add buttons are removed, the title shows the amount that was added,
     * and the message shows the updated intake versus the daily goal. The notification
     * auto-dismisses after [timeoutAfterMs].
     */
    fun showQuickAddFeedbackNotification(
        userProfile: UserProfile,
        waterProgress: WaterProgress,
        addedAmount: Double,
        timeoutAfterMs: Long = 3000L
    ) {
        if (!NotificationPermissionManager.hasNotificationPermission(context)) {
            return
        }

        val notification = buildQuickAddFeedbackNotification(
            userProfile,
            waterProgress,
            addedAmount,
            timeoutAfterMs
        )

        try {
            notificationManager.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            println("Quick-add feedback notification permission denied: ${e.message}")
        }
    }

    /**
     * Show a daily fun-fact notification.
     */
    fun showFunFact() {
        if (!NotificationPermissionManager.hasNotificationPermission(context)) {
            return
        }

        val content = NotificationContentProvider.getFunFactContent(context)
        val notification = buildFunFactNotification(content)

        try {
            notificationManager.notify(FUN_FACT_NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            println("Fun fact notification permission denied: ${e.message}")
        }
    }

    private fun buildNotification(
        content: NotificationContent,
        waterProgress: WaterProgress,
        userProfile: UserProfile,
        quickAddPresets: List<ContainerPreset>
    ): android.app.Notification {
        val drunk = "${VolumeUnitConverter.format(context, waterProgress.currentIntake, userProfile.volumeUnit)} / " +
            VolumeUnitConverter.format(context, waterProgress.dailyGoal, userProfile.volumeUnit)
        val meme = Memes.nextBitmap(context)

        val contentIntent = if (userProfile.fullScreenAlarm) {
            ReminderActivity.pendingIntent(context)
        } else {
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val builder = NotificationCompat.Builder(context, alertChannel(userProfile))
            .setSmallIcon(R.drawable.ic_stat_name)
            .setContentTitle(content.title)
            // a progress bar or sub text would hide the message or cut the title when collapsed
            .setContentText("$drunk · ${content.message}")
            .setLargeIcon(meme.fitInto(192, 192))
            .setStyle(
                NotificationCompat.BigPictureStyle()
                    // 2:1 is what the shade shows; letterboxing keeps the meme's caption uncropped.
                    .bigPicture(meme.fitInto(800, 400))
                    .bigLargeIcon(null as Bitmap?)
            )
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (userProfile.fullScreenAlarm) {
            builder.setFullScreenIntent(ReminderActivity.pendingIntent(context), true)
        }

        // Android shows at most three actions: two quick adds and the manual pause.
        quickAddPresets.take(2).forEachIndexed { index, preset ->
            addQuickAddAction(builder, userProfile, preset, index)
        }
        addPauseAction(builder)

        return builder.build()
    }

    /** Scales down to fit inside a [width] x [height] canvas, centred, keeping the aspect ratio. */
    private fun Bitmap.fitInto(width: Int, height: Int): Bitmap {
        val ratio = minOf(width.toFloat() / this.width, height.toFloat() / this.height)
        val scaled = scale(
            (this.width * ratio).toInt().coerceAtLeast(1),
            (this.height * ratio).toInt().coerceAtLeast(1)
        )
        return createBitmap(width, height).also {
            Canvas(it).drawBitmap(scaled, (width - scaled.width) / 2f, (height - scaled.height) / 2f, null)
        }
    }

    /**
     * Build a post-quick-add feedback notification.
     *
     * The title shows the amount that was added, the message shows the updated
     * intake versus the daily goal, and the progress bar reflects the new progress.
     * No quick-add actions are included, and the subtext is omitted.
     */
    private fun buildQuickAddFeedbackNotification(
        userProfile: UserProfile,
        waterProgress: WaterProgress,
        addedAmount: Double,
        timeoutAfterMs: Long
    ): android.app.Notification {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val progress = (waterProgress.progress * 100).toInt().coerceIn(0, 100)
        val progressColor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.getColor(context, android.R.color.system_accent1_500)
        } else {
            0xFF00B4D8.toInt()
        }
        val progressStyle = NotificationCompat.ProgressStyle()
            .setStyledByProgress(true)
            .setProgress(progress)
            .setProgressEndIcon(
                IconCompat.createWithResource(context, R.drawable.award_star).setTint(progressColor)
            )
            .setProgressSegments(
                listOf(
                    NotificationCompat.ProgressStyle.Segment(25),
                    NotificationCompat.ProgressStyle.Segment(25),
                    NotificationCompat.ProgressStyle.Segment(25),
                    NotificationCompat.ProgressStyle.Segment(25)
                )
            )

        val amountText = VolumeUnitConverter.format(context, addedAmount, userProfile.volumeUnit)
        val title = context.getString(R.string.notification_quick_add_feedback_title, amountText)
        val currentText = VolumeUnitConverter.format(
            context,
            waterProgress.currentIntake,
            userProfile.volumeUnit
        )
        val goalText = VolumeUnitConverter.format(context, waterProgress.dailyGoal, userProfile.volumeUnit)
        val message = context.getString(
            R.string.notification_quick_add_feedback_message,
            currentText,
            goalText
        )

        return NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_name)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(progressStyle)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColorized(true)
            .setColor(progressColor)
            .setTimeoutAfter(timeoutAfterMs)
            .build()
    }

    /**
     * Build the daily fun-fact notification.
     */
    private fun buildFunFactNotification(content: NotificationContent): android.app.Notification {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, FUN_FACTS_CHANNEL_ID)
            .setSmallIcon(R.drawable.water)
            .setContentTitle(content.title)
            .setContentText(content.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content.message))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColorized(true)
            .setColor(0xFF0077BE.toInt())
            .build()
    }

    /**
     * Cancel the hydration reminder notification.
     */
    fun cancelReminderNotification() {
        notificationManager.cancel(NOTIFICATION_ID)
    }

    /**
     * Cancel the daily fun-fact notification.
     */
    fun cancelFunFactNotification() {
        notificationManager.cancel(FUN_FACT_NOTIFICATION_ID)
    }

    /**
     * Add a quick-add action to the notification builder.
     */
    private fun addQuickAddAction(
        builder: NotificationCompat.Builder,
        userProfile: UserProfile,
        preset: ContainerPreset,
        requestCode: Int
    ) {
        val actionLabel = context.getString(
            R.string.notification_action_add,
            VolumeUnitConverter.format(context, preset.volume, userProfile.volumeUnit)
        )
        val actionIntent = Intent(context, QuickAddWaterReceiver::class.java).apply {
            action = QuickAddWaterReceiver.ACTION_QUICK_ADD_WATER
            putExtra(QuickAddWaterReceiver.EXTRA_CONTAINER_VOLUME, preset.volume)
            putExtra(QuickAddWaterReceiver.EXTRA_CONTAINER_NAME, preset.name)
        }
        val actionPendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            actionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, actionLabel, actionPendingIntent)
    }

    /**
     * Add the manual "Pause for today" action to the notification builder.
     */
    private fun addPauseAction(builder: NotificationCompat.Builder) {
        val actionIntent = Intent(context, PauseNotificationsReceiver::class.java).apply {
            action = PauseNotificationsReceiver.ACTION_PAUSE_NOTIFICATIONS
        }
        val actionPendingIntent = PendingIntent.getBroadcast(
            context,
            2,
            actionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, context.getString(R.string.notification_action_pause_today), actionPendingIntent)
    }
}