package com.stepdown.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * AlarmReceiver handles all alarm-related broadcasts.
 *
 * Handles:
 * - Alarm triggers (ACTION_ALARM_TRIGGER)
 * - System events (BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED)
 * - Notification actions (ACTION_SKIP, ACTION_SNOOZE, ACTION_LOG)
 *
 * BroadcastReceiver lifecycle:
 * - onReceive() runs on main thread by default
 * - Must complete within 10 seconds
 * - Cannot use async operations directly
 * - Use goAsync() for longer operations or delegate to WorkManager
 *
 * See ADR-001 for alarm scheduling strategy.
 * See docs/DATA_FLOW.md#2-daily-alarm-trigger-flow for trigger flow.
 * See docs/TROUBLESHOOTING.md#alarm-not-rescheduling-after-boot for debugging.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "Received broadcast: ${intent.action}")

        when (intent.action) {
            // Alarm trigger - daily notification
            AlarmScheduler.ACTION_ALARM_TRIGGER -> {
                handleAlarmTrigger(context)
            }

            // System events - reschedule alarm
            Intent.ACTION_BOOT_COMPLETED -> {
                handleBootCompleted(context)
            }

            Intent.ACTION_TIME_SET -> {
                handleTimeChanged(context)
            }

            Intent.ACTION_TIMEZONE_CHANGED -> {
                handleTimezoneChanged(context)
            }

            // Notification actions
            ACTION_SKIP -> {
                handleSkip(context)
            }

            ACTION_SNOOZE -> {
                handleSnooze(context, intent)
            }

            ACTION_LOG -> {
                handleLog(context)
            }

            else -> {
                Log.w(TAG, "Unknown action: ${intent.action}")
            }
        }
    }

    /**
     * Handle alarm trigger (daily notification at 5-6 PM).
     *
     * Flow:
     * 1. Get current taper state
     * 2. Calculate new allowance (dayCount++)
     * 3. Log TRIGGER event
     * 4. Show notification
     * 5. Schedule next alarm
     *
     * See docs/DATA_FLOW.md#2-daily-alarm-trigger-flow
     */
    private fun handleAlarmTrigger(context: Context) {
        Log.d(TAG, "Handling alarm trigger")

        try {
            // TODO: Implement in tasks 12-15
            // 1. Get current state from SharedPreferences
            // 2. Calculate new allowance using TaperCalculator
            // 3. Log TRIGGER event via EventRepository
            // 4. Show notification via NotificationManager
            // 5. Schedule next alarm

            // For now, just reschedule
            val scheduler = AlarmScheduler(context)
            scheduler.scheduleNextAlarm()

            Log.d(TAG, "Alarm trigger handled successfully")

        } catch (e: Exception) {
            Log.e(TAG, "Error handling alarm trigger", e)
        }
    }

    /**
     * Handle boot completed.
     *
     * Reschedules alarm since AlarmManager alarms don't survive reboots.
     *
     * See docs/TROUBLESHOOTING.md#alarm-not-rescheduling-after-boot
     */
    private fun handleBootCompleted(context: Context) {
        Log.d(TAG, "Device booted - rescheduling alarm")

        try {
            val scheduler = AlarmScheduler(context)
            scheduler.rescheduleAlarm()
            Log.d(TAG, "Alarm rescheduled after boot")

        } catch (e: Exception) {
            Log.e(TAG, "Error rescheduling alarm after boot", e)
        }
    }

    /**
     * Handle time changed (user manually changed system time).
     *
     * Reschedules alarm to account for new time.
     */
    private fun handleTimeChanged(context: Context) {
        Log.d(TAG, "System time changed - rescheduling alarm")

        try {
            val scheduler = AlarmScheduler(context)
            scheduler.rescheduleAlarm()
            Log.d(TAG, "Alarm rescheduled after time change")

        } catch (e: Exception) {
            Log.e(TAG, "Error rescheduling alarm after time change", e)
        }
    }

    /**
     * Handle timezone changed.
     *
     * Reschedules alarm to maintain 5-6 PM in new timezone.
     */
    private fun handleTimezoneChanged(context: Context) {
        Log.d(TAG, "Timezone changed - rescheduling alarm")

        try {
            val scheduler = AlarmScheduler(context)
            scheduler.rescheduleAlarm()
            Log.d(TAG, "Alarm rescheduled after timezone change")

        } catch (e: Exception) {
            Log.e(TAG, "Error rescheduling alarm after timezone change", e)
        }
    }

    /**
     * Handle skip action (user tapped SKIP on notification).
     *
     * Flow:
     * 1. dayCount UNCHANGED (this is the key!)
     * 2. Allowance stays same
     * 3. Streak resets to 0
     * 4. Log SKIP event
     * 5. Schedule next alarm with same allowance
     *
     * See ADR-004 for why skip doesn't reset progression.
     * See docs/DATA_FLOW.md#3-skip-action-flow
     */
    private fun handleSkip(context: Context) {
        Log.d(TAG, "Handling skip action")

        try {
            // TODO: Implement in task 13
            // 1. Get current state (dayCount UNCHANGED)
            // 2. Calculate same allowance
            // 3. Reset streak to 0
            // 4. Log SKIP event
            // 5. Schedule next alarm

            Log.d(TAG, "Skip action handled successfully")

        } catch (e: Exception) {
            Log.e(TAG, "Error handling skip action", e)
        }
    }

    /**
     * Handle snooze action (user tapped SNOOZE on notification).
     *
     * Flow:
     * 1. Get snooze duration from intent (15/30/60 min)
     * 2. Schedule snooze alarm
     * 3. Log SNOOZE event
     * 4. Update notification text
     *
     * Snooze does NOT affect next day's schedule.
     *
     * See docs/DATA_FLOW.md#4-snooze-action-flow
     */
    private fun handleSnooze(context: Context, intent: Intent) {
        Log.d(TAG, "Handling snooze action")

        try {
            val snoozeDurationMinutes = intent.getIntExtra(EXTRA_SNOOZE_DURATION, 30)

            // TODO: Implement in task 14
            // 1. Calculate snooze time (now + duration)
            // 2. Schedule snooze alarm
            // 3. Log SNOOZE event
            // 4. Update notification

            Log.d(TAG, "Snooze action handled successfully (${snoozeDurationMinutes} min)")

        } catch (e: Exception) {
            Log.e(TAG, "Error handling snooze action", e)
        }
    }

    /**
     * Handle log action (user tapped LOG on notification or in app).
     *
     * Flow:
     * 1. Get current allowance
     * 2. Log LOG event (remaining - 1)
     * 3. Update UI if app is open
     *
     * Manual log does NOT affect dayCount or alarm schedule.
     *
     * See docs/DATA_FLOW.md#5-manual-log-flow
     */
    private fun handleLog(context: Context) {
        Log.d(TAG, "Handling manual log action")

        try {
            // TODO: Implement in task 31
            // 1. Get current allowance
            // 2. Log LOG event
            // 3. Show feedback to user

            Log.d(TAG, "Manual log handled successfully")

        } catch (e: Exception) {
            Log.e(TAG, "Error handling manual log", e)
        }
    }

    companion object {
        private const val TAG = "AlarmReceiver"

        // Action constants
        const val ACTION_SKIP = "com.stepdown.ACTION_SKIP"
        const val ACTION_SNOOZE = "com.stepdown.ACTION_SNOOZE"
        const val ACTION_LOG = "com.stepdown.ACTION_LOG"

        // Extra keys
        const val EXTRA_SNOOZE_DURATION = "snooze_duration_minutes"

        /**
         * Test alarm trigger via adb:
         * adb shell am broadcast -a com.stepdown.ACTION_ALARM_TRIGGER -p com.stepdown
         */
    }
}
