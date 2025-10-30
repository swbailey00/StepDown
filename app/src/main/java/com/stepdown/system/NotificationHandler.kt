package com.stepdown.system

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.stepdown.R

/**
 * NotificationHandler manages daily reminder notifications.
 *
 * Creates notifications with three action buttons:
 * - SKIP: Pause progression for one day
 * - SNOOZE: Delay notification (15/30/60 min)
 * - LOG: Manually log a cigarette
 *
 * Notification channel:
 * - ID: "daily_reminders"
 * - Importance: HIGH (shows as heads-up notification)
 * - Sound and vibration enabled
 *
 * Tone packs:
 * - Friendly: Encouraging, supportive messages
 * - Motivational: Achievement-focused messages
 * - Direct: Simple, matter-of-fact messages
 *
 * See docs/ARCHITECTURE.md#4-system-integration-layer for notification design.
 * See docs/TROUBLESHOOTING.md#notifications-not-showing for debugging.
 */
class NotificationHandler(private val context: Context) {

    private val notificationManager = NotificationManagerCompat.from(context)

    init {
        createNotificationChannel()
    }

    /**
     * Create notification channel (required for API 26+).
     *
     * Channel properties:
     * - ID: CHANNEL_ID
     * - Name: "Daily Reminders"
     * - Importance: HIGH (heads-up notification)
     * - Vibration: Enabled
     * - Sound: Default
     */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_description)
                enableVibration(true)
                setShowBadge(true)
            }

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * Show daily notification.
     *
     * @param allowance Current cigarette allowance
     * @param streak Current streak (consecutive days without skipping)
     * @param tonePack Tone pack to use for message (FRIENDLY, MOTIVATIONAL, DIRECT)
     *
     * Usage:
     * ```
     * val handler = NotificationHandler(context)
     * handler.showDailyNotification(
     *     allowance = 65,
     *     streak = 5,
     *     tonePack = TonePack.FRIENDLY
     * )
     * ```
     */
    fun showDailyNotification(
        allowance: Int,
        streak: Int,
        tonePack: TonePack = TonePack.FRIENDLY
    ) {
        val message = generateMessage(allowance, streak, tonePack)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification) // TODO: Create icon
            .setContentTitle(context.getString(R.string.notification_title))
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false) // Alert every time
            .addAction(createSkipAction())
            .addAction(createSnoozeAction())
            .addAction(createLogAction())
            .setContentIntent(createContentIntent())
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    /**
     * Generate notification message based on tone pack.
     *
     * @param allowance Current allowance
     * @param streak Current streak
     * @param tonePack Tone pack to use
     * @return Notification message
     */
    private fun generateMessage(allowance: Int, streak: Int, tonePack: TonePack): String {
        return when (tonePack) {
            TonePack.FRIENDLY -> generateFriendlyMessage(allowance, streak)
            TonePack.MOTIVATIONAL -> generateMotivationalMessage(allowance, streak)
            TonePack.DIRECT -> generateDirectMessage(allowance, streak)
        }
    }

    /**
     * Generate friendly tone message.
     */
    private fun generateFriendlyMessage(allowance: Int, streak: Int): String {
        val messages = listOf(
            "You have $allowance left today. You're doing great!",
            "Time for your cigarette. $allowance remaining. Keep it up!",
            "You've got $allowance today. Proud of your progress!",
            "Hey! You have $allowance available. You're on track!",
            "$allowance cigarettes left today. You're making progress!"
        )

        val streakSuffix = if (streak > 0) {
            " 🔥 $streak day streak!"
        } else {
            ""
        }

        return messages.random() + streakSuffix
    }

    /**
     * Generate motivational tone message.
     */
    private fun generateMotivationalMessage(allowance: Int, streak: Int): String {
        val messages = listOf(
            "You're crushing it! $allowance left today.",
            "Keep pushing forward! $allowance remaining.",
            "Every day counts! $allowance left for today.",
            "You're stronger than you think! $allowance today.",
            "Progress, not perfection! $allowance remaining."
        )

        val streakSuffix = if (streak > 0) {
            " You're on a $streak day streak!"
        } else {
            ""
        }

        return messages.random() + streakSuffix
    }

    /**
     * Generate direct tone message.
     */
    private fun generateDirectMessage(allowance: Int, streak: Int): String {
        return if (streak > 0) {
            "$allowance remaining. Streak: $streak days."
        } else {
            "$allowance cigarettes remaining today."
        }
    }

    /**
     * Create SKIP action button.
     *
     * When tapped:
     * - AlarmReceiver handles ACTION_SKIP
     * - dayCount unchanged
     * - Allowance unchanged
     * - Streak resets to 0
     */
    private fun createSkipAction(): NotificationCompat.Action {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_SKIP
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_SKIP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Action.Builder(
            0, // No icon for action
            context.getString(R.string.notification_action_skip),
            pendingIntent
        ).build()
    }

    /**
     * Create SNOOZE action button.
     *
     * When tapped:
     * - Shows snooze duration picker (15/30/60 min)
     * - AlarmReceiver handles ACTION_SNOOZE
     * - Notification reappears after snooze duration
     */
    private fun createSnoozeAction(): NotificationCompat.Action {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_SNOOZE
            putExtra(AlarmReceiver.EXTRA_SNOOZE_DURATION, 30) // Default 30 min
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_SNOOZE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Action.Builder(
            0,
            context.getString(R.string.notification_action_snooze),
            pendingIntent
        ).build()
    }

    /**
     * Create LOG action button.
     *
     * When tapped:
     * - AlarmReceiver handles ACTION_LOG
     * - Logs cigarette event
     * - Updates UI if app is open
     */
    private fun createLogAction(): NotificationCompat.Action {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_LOG
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_LOG,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Action.Builder(
            0,
            context.getString(R.string.notification_action_log),
            pendingIntent
        ).build()
    }

    /**
     * Create content intent (tapped on notification body).
     *
     * Opens MainActivity.
     */
    private fun createContentIntent(): PendingIntent {
        // TODO: Replace with actual MainActivity once created
        val intent = Intent(context, Class.forName("com.stepdown.ui.MainActivity")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        return PendingIntent.getActivity(
            context,
            REQUEST_CODE_CONTENT,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Cancel notification.
     *
     * Usage:
     * ```
     * handler.cancelNotification()
     * ```
     */
    fun cancelNotification() {
        notificationManager.cancel(NOTIFICATION_ID)
    }

    /**
     * Check if notifications are enabled.
     *
     * @return true if notifications are enabled
     */
    fun areNotificationsEnabled(): Boolean {
        return notificationManager.areNotificationsEnabled()
    }

    companion object {
        private const val CHANNEL_ID = "daily_reminders"
        private const val NOTIFICATION_ID = 1

        // PendingIntent request codes
        private const val REQUEST_CODE_SKIP = 2001
        private const val REQUEST_CODE_SNOOZE = 2002
        private const val REQUEST_CODE_LOG = 2003
        private const val REQUEST_CODE_CONTENT = 2004
    }
}

/**
 * Tone packs for notification messages.
 */
enum class TonePack {
    FRIENDLY,      // Encouraging, supportive
    MOTIVATIONAL,  // Achievement-focused
    DIRECT;        // Simple, matter-of-fact

    companion object {
        fun fromString(value: String): TonePack {
            return values().find { it.name == value.uppercase() } ?: FRIENDLY
        }
    }
}
