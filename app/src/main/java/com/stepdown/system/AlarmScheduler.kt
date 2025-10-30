package com.stepdown.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.stepdown.data.EncryptedPrefsManager
import java.util.Calendar
import kotlin.random.Random

/**
 * AlarmScheduler manages daily alarm scheduling using AlarmManager.
 *
 * Uses setExactAndAllowWhileIdle() for reliable firing even in Doze mode.
 * Alarms fire daily between 5-6 PM at a random time within the window.
 *
 * Key features:
 * - Exact alarms (not inexact/batched)
 * - Fires in Doze mode
 * - Random time in 5-6 PM window (prevents gaming)
 * - Persists next trigger time in EncryptedSharedPreferences
 * - Handles API 31+ SCHEDULE_EXACT_ALARM permission
 *
 * See ADR-001 for why we use setExactAndAllowWhileIdle().
 * See docs/ARCHITECTURE.md#4-system-integration-layer for alarm system design.
 * See docs/TROUBLESHOOTING.md#alarm-issues for debugging alarms.
 */
class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val encryptedPrefs = EncryptedPrefsManager.getInstance(context)

    /**
     * Schedule next daily alarm.
     *
     * Calculates random time between 5-6 PM today or tomorrow (if past 6 PM).
     * Uses setExactAndAllowWhileIdle() for reliable firing.
     * Saves trigger time to EncryptedSharedPreferences.
     *
     * @return true if alarm scheduled successfully, false if permission denied (API 31+)
     *
     * Usage:
     * ```
     * val scheduler = AlarmScheduler(context)
     * if (scheduler.scheduleNextAlarm()) {
     *     Log.d(TAG, "Alarm scheduled")
     * } else {
     *     // Request SCHEDULE_EXACT_ALARM permission
     * }
     * ```
     */
    fun scheduleNextAlarm(): Boolean {
        // Check permission on API 31+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (!canScheduleExactAlarms()) {
                Log.w(TAG, "Cannot schedule exact alarms - permission not granted")
                return false
            }
        }

        val triggerTime = calculateNextTriggerTime()
        return scheduleAlarm(triggerTime)
    }

    /**
     * Schedule alarm at specific time.
     *
     * @param triggerAtMillis Epoch milliseconds when alarm should fire
     * @return true if scheduled successfully
     */
    private fun scheduleAlarm(triggerAtMillis: Long): Boolean {
        try {
            val pendingIntent = createAlarmPendingIntent()

            // Cancel any existing alarm first
            alarmManager.cancel(pendingIntent)

            // Schedule new alarm
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )

            // Save to encrypted preferences
            encryptedPrefs.saveNextAlarmTime(triggerAtMillis)

            Log.d(TAG, "Alarm scheduled for: ${formatTime(triggerAtMillis)}")
            return true

        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule alarm", e)
            return false
        }
    }

    /**
     * Cancel currently scheduled alarm.
     *
     * Usage:
     * ```
     * scheduler.cancelAlarm()
     * ```
     */
    fun cancelAlarm() {
        try {
            val pendingIntent = createAlarmPendingIntent()
            alarmManager.cancel(pendingIntent)
            encryptedPrefs.saveNextAlarmTime(0)
            Log.d(TAG, "Alarm cancelled")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to cancel alarm", e)
        }
    }

    /**
     * Reschedule alarm.
     *
     * Called after:
     * - BOOT_COMPLETED
     * - TIME_SET (system time changed)
     * - TIMEZONE_CHANGED
     *
     * Checks if saved alarm time is in the past and reschedules if needed.
     *
     * Usage:
     * ```
     * // In AlarmReceiver.onReceive() for BOOT_COMPLETED
     * scheduler.rescheduleAlarm()
     * ```
     */
    fun rescheduleAlarm() {
        val savedAlarmTime = encryptedPrefs.getNextAlarmTime()
        val now = System.currentTimeMillis()

        if (savedAlarmTime == 0L) {
            // No alarm was scheduled
            Log.d(TAG, "No previous alarm to reschedule")
            scheduleNextAlarm()
            return
        }

        if (savedAlarmTime < now) {
            // Alarm time is in the past, schedule next one
            Log.d(TAG, "Saved alarm is in past, scheduling next")
            scheduleNextAlarm()
        } else {
            // Alarm time is in future, re-schedule it
            Log.d(TAG, "Re-scheduling existing alarm")
            scheduleAlarm(savedAlarmTime)
        }
    }

    /**
     * Calculate next trigger time (random time between 5-6 PM).
     *
     * Logic:
     * - If current time < 6 PM today: schedule for today 5-6 PM
     * - If current time >= 6 PM today: schedule for tomorrow 5-6 PM
     *
     * Random time prevents user from gaming the system by checking
     * at a predictable time.
     *
     * @return Epoch milliseconds for next alarm
     */
    private fun calculateNextTriggerTime(): Long {
        val calendar = Calendar.getInstance()
        val currentHour = calendar.get(Calendar.HOUR_OF_DAY)

        // If past 6 PM, schedule for tomorrow
        if (currentHour >= 18) {
            calendar.add(Calendar.DAY_OF_MONTH, 1)
        }

        // Set to 5 PM (17:00)
        calendar.set(Calendar.HOUR_OF_DAY, 17)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)

        val startTime = calendar.timeInMillis

        // Add random offset (0-60 minutes)
        val randomMinutes = Random.nextInt(0, 61)
        val triggerTime = startTime + (randomMinutes * 60 * 1000)

        return triggerTime
    }

    /**
     * Create PendingIntent for alarm.
     *
     * Uses FLAG_UPDATE_CURRENT to ensure only one alarm exists.
     * Request code is consistent to enable cancellation.
     *
     * @return PendingIntent for AlarmReceiver
     */
    private fun createAlarmPendingIntent(): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM_TRIGGER
        }

        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            flags
        )
    }

    /**
     * Check if app can schedule exact alarms (API 31+).
     *
     * On API 31+, SCHEDULE_EXACT_ALARM requires user permission.
     *
     * @return true if can schedule exact alarms
     */
    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true // Permission not required on older APIs
        }
    }

    /**
     * Get next scheduled alarm time.
     *
     * @return Epoch milliseconds, or 0 if no alarm scheduled
     */
    fun getNextAlarmTime(): Long {
        return encryptedPrefs.getNextAlarmTime()
    }

    /**
     * Check if alarm is scheduled.
     *
     * @return true if alarm is scheduled and in the future
     */
    fun isAlarmScheduled(): Boolean {
        val nextAlarm = getNextAlarmTime()
        return nextAlarm > System.currentTimeMillis()
    }

    /**
     * Format timestamp for logging.
     *
     * @param timeMillis Epoch milliseconds
     * @return Formatted time string
     */
    private fun formatTime(timeMillis: Long): String {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = timeMillis
        return String.format(
            "%04d-%02d-%02d %02d:%02d:%02d",
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH),
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
            calendar.get(Calendar.SECOND)
        )
    }

    companion object {
        private const val TAG = "AlarmScheduler"
        const val ACTION_ALARM_TRIGGER = "com.stepdown.ACTION_ALARM_TRIGGER"
        private const val ALARM_REQUEST_CODE = 1001

        /**
         * Debugging: Get alarm info via adb.
         * Command: adb shell dumpsys alarm | grep stepdown
         */
    }
}
