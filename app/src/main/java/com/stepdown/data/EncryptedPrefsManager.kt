package com.stepdown.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Manager for encrypted preferences using Jetpack Security.
 *
 * Stores security-sensitive data:
 * - Next scheduled alarm time
 * - Last trigger time
 * - Last backup timestamp
 *
 * Uses AES256-GCM encryption for values and AES256-SIV for keys.
 * Backed by Android Keystore (API 23+, we target API 26+).
 *
 * Why encrypted?
 * - Prevents tampering with alarm schedule
 * - Security best practice for persistent state
 * - See ADR-002 for detailed rationale
 *
 * See docs/ARCHITECTURE.md#3-data-layer for data separation strategy.
 * See docs/TROUBLESHOOTING.md#encryptedsharedpreferences-fails for error handling.
 */
class EncryptedPrefsManager(context: Context) {

    private val sharedPreferences: SharedPreferences

    init {
        sharedPreferences = try {
            createEncryptedPreferences(context)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create EncryptedSharedPreferences, attempting recovery", e)
            // Keystore corrupted - delete and recreate
            context.deleteSharedPreferences(PREFS_NAME)
            createEncryptedPreferences(context)
        }
    }

    /**
     * Create EncryptedSharedPreferences instance.
     * Uses MasterKey with AES256-GCM scheme.
     *
     * @param context Application context
     * @return EncryptedSharedPreferences instance
     * @throws Exception if keystore is unavailable or corrupted
     */
    private fun createEncryptedPreferences(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    // ============================================================
    // Alarm State
    // ============================================================

    /**
     * Save the next scheduled alarm time.
     *
     * @param timestamp Epoch milliseconds when next alarm should fire
     *
     * Usage:
     * ```
     * val nextAlarmTime = calculateNext5To6PM()
     * encryptedPrefsManager.saveNextAlarmTime(nextAlarmTime)
     * ```
     */
    fun saveNextAlarmTime(timestamp: Long) {
        sharedPreferences.edit()
            .putLong(KEY_NEXT_ALARM_TIME, timestamp)
            .apply()
        Log.d(TAG, "Saved next alarm time: $timestamp")
    }

    /**
     * Get the next scheduled alarm time.
     *
     * @return Epoch milliseconds, or 0 if not set
     *
     * Usage:
     * ```
     * val nextAlarm = encryptedPrefsManager.getNextAlarmTime()
     * if (nextAlarm > System.currentTimeMillis()) {
     *     Log.d(TAG, "Alarm scheduled for future")
     * }
     * ```
     */
    fun getNextAlarmTime(): Long {
        return sharedPreferences.getLong(KEY_NEXT_ALARM_TIME, 0L)
    }

    /**
     * Save the last alarm trigger time.
     *
     * @param timestamp Epoch milliseconds when alarm last fired
     */
    fun saveLastTriggerTime(timestamp: Long) {
        sharedPreferences.edit()
            .putLong(KEY_LAST_TRIGGER_TIME, timestamp)
            .apply()
        Log.d(TAG, "Saved last trigger time: $timestamp")
    }

    /**
     * Get the last alarm trigger time.
     *
     * @return Epoch milliseconds, or 0 if never triggered
     */
    fun getLastTriggerTime(): Long {
        return sharedPreferences.getLong(KEY_LAST_TRIGGER_TIME, 0L)
    }

    /**
     * Save the alarm request code.
     * Used to identify the PendingIntent for cancellation.
     *
     * @param requestCode The request code used in PendingIntent
     */
    fun saveAlarmRequestCode(requestCode: Int) {
        sharedPreferences.edit()
            .putInt(KEY_ALARM_REQUEST_CODE, requestCode)
            .apply()
    }

    /**
     * Get the alarm request code.
     *
     * @return Request code, or DEFAULT_REQUEST_CODE if not set
     */
    fun getAlarmRequestCode(): Int {
        return sharedPreferences.getInt(KEY_ALARM_REQUEST_CODE, DEFAULT_REQUEST_CODE)
    }

    // ============================================================
    // Backup State
    // ============================================================

    /**
     * Save the last backup timestamp.
     * Used for incremental backup (only sync events since this time).
     *
     * @param timestamp Epoch milliseconds of last successful backup
     *
     * Usage:
     * ```
     * // After successful Drive upload
     * encryptedPrefsManager.saveLastBackupTimestamp(System.currentTimeMillis())
     * ```
     */
    fun saveLastBackupTimestamp(timestamp: Long) {
        sharedPreferences.edit()
            .putLong(KEY_LAST_BACKUP_TIMESTAMP, timestamp)
            .apply()
        Log.d(TAG, "Saved last backup timestamp: $timestamp")
    }

    /**
     * Get the last backup timestamp.
     *
     * @return Epoch milliseconds, or 0 if never backed up
     *
     * Usage:
     * ```
     * val lastBackup = encryptedPrefsManager.getLastBackupTimestamp()
     * val newEvents = eventDao.getEventsSince(lastBackup)
     * ```
     */
    fun getLastBackupTimestamp(): Long {
        return sharedPreferences.getLong(KEY_LAST_BACKUP_TIMESTAMP, 0L)
    }

    /**
     * Save the last backup event count.
     * For debugging and UI display.
     *
     * @param count Number of events in last backup
     */
    fun saveLastBackupEventCount(count: Int) {
        sharedPreferences.edit()
            .putInt(KEY_LAST_BACKUP_EVENT_COUNT, count)
            .apply()
    }

    /**
     * Get the last backup event count.
     *
     * @return Event count, or 0 if never backed up
     */
    fun getLastBackupEventCount(): Int {
        return sharedPreferences.getInt(KEY_LAST_BACKUP_EVENT_COUNT, 0)
    }

    // ============================================================
    // Utility Methods
    // ============================================================

    /**
     * Clear all encrypted preferences.
     * Used for testing and user-requested data deletion.
     *
     * WARNING: This will reset alarm state and backup state.
     * Alarm will need to be rescheduled.
     *
     * Usage:
     * ```
     * // After user confirms "Delete all data"
     * encryptedPrefsManager.clearAll()
     * ```
     */
    fun clearAll() {
        sharedPreferences.edit().clear().apply()
        Log.w(TAG, "Cleared all encrypted preferences")
    }

    /**
     * Check if alarm is scheduled.
     *
     * @return true if next alarm time is set and in the future
     */
    fun isAlarmScheduled(): Boolean {
        val nextAlarm = getNextAlarmTime()
        return nextAlarm > System.currentTimeMillis()
    }

    /**
     * Get all preference keys for debugging.
     * Note: Keys are encrypted, so this returns encrypted key names.
     *
     * @return Set of all stored keys
     */
    fun getAllKeys(): Set<String> {
        return sharedPreferences.all.keys
    }

    companion object {
        private const val TAG = "EncryptedPrefsManager"
        private const val PREFS_NAME = "stepdown_secure_prefs"

        // Alarm state keys
        private const val KEY_NEXT_ALARM_TIME = "next_alarm_time"
        private const val KEY_LAST_TRIGGER_TIME = "last_trigger_time"
        private const val KEY_ALARM_REQUEST_CODE = "alarm_request_code"

        // Backup state keys
        private const val KEY_LAST_BACKUP_TIMESTAMP = "last_backup_timestamp"
        private const val KEY_LAST_BACKUP_EVENT_COUNT = "last_backup_event_count"

        // Default values
        private const val DEFAULT_REQUEST_CODE = 1001

        /**
         * Singleton instance.
         */
        @Volatile
        private var INSTANCE: EncryptedPrefsManager? = null

        /**
         * Get singleton instance.
         *
         * @param context Application context
         * @return Singleton instance
         */
        fun getInstance(context: Context): EncryptedPrefsManager {
            return INSTANCE ?: synchronized(this) {
                val instance = EncryptedPrefsManager(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }

        /**
         * Reset singleton instance.
         * Used for testing.
         *
         * @param context Application context
         */
        fun resetInstance(context: Context) {
            synchronized(this) {
                INSTANCE?.clearAll()
                context.deleteSharedPreferences(PREFS_NAME)
                INSTANCE = null
            }
        }
    }
}
