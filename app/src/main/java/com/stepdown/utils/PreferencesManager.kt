package com.stepdown.utils

import android.content.Context
import android.content.SharedPreferences
import com.stepdown.system.TonePack

/**
 * Manager for non-sensitive user preferences.
 *
 * Stores:
 * - Start allowance (cigarettes at day 0)
 * - Start date (timestamp)
 * - Days elapsed (counter, not calendar days)
 * - Theme preference (dark/light)
 * - Tone pack selection
 * - Backup enabled flag
 *
 * Uses plain SharedPreferences (not encrypted) because:
 * - No PII stored
 * - User can safely modify these values
 * - See ADR-002 for data separation strategy
 *
 * See docs/ARCHITECTURE.md#3-data-layer for storage strategy.
 */
class PreferencesManager(context: Context) {

    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // ============================================================
    // Taper Configuration
    // ============================================================

    /**
     * Get start allowance (total cigarettes at day 0).
     * Default: 70 (14 days * 5 cigarettes/day)
     */
    fun getStartAllowance(): Int {
        return sharedPreferences.getInt(KEY_START_ALLOWANCE, DEFAULT_START_ALLOWANCE)
    }

    /**
     * Set start allowance.
     *
     * @param allowance Total cigarettes to start with
     */
    fun setStartAllowance(allowance: Int) {
        sharedPreferences.edit()
            .putInt(KEY_START_ALLOWANCE, allowance)
            .apply()
    }

    /**
     * Get start date (when taper began).
     * Returns timestamp in milliseconds.
     */
    fun getStartDate(): Long {
        return sharedPreferences.getLong(KEY_START_DATE, 0L)
    }

    /**
     * Set start date.
     *
     * @param timestamp Start date in epoch milliseconds
     */
    fun setStartDate(timestamp: Long) {
        sharedPreferences.edit()
            .putLong(KEY_START_DATE, timestamp)
            .apply()
    }

    /**
     * Get days elapsed.
     *
     * This is the taper progression counter, NOT calendar days.
     * Increments on TRIGGER, unchanged on SKIP.
     *
     * See ADR-004 for why this never decreases.
     */
    fun getDaysElapsed(): Int {
        return sharedPreferences.getInt(KEY_DAYS_ELAPSED, 0)
    }

    /**
     * Set days elapsed.
     *
     * @param days Days elapsed since start
     */
    fun setDaysElapsed(days: Int) {
        sharedPreferences.edit()
            .putInt(KEY_DAYS_ELAPSED, days)
            .apply()
    }

    /**
     * Increment days elapsed by 1.
     * Called on TRIGGER events only.
     *
     * @return New days elapsed value
     */
    fun incrementDaysElapsed(): Int {
        val newDays = getDaysElapsed() + 1
        setDaysElapsed(newDays)
        return newDays
    }

    // ============================================================
    // UI Preferences
    // ============================================================

    /**
     * Check if dark mode is enabled.
     */
    fun isDarkModeEnabled(): Boolean {
        return sharedPreferences.getBoolean(KEY_DARK_MODE, false)
    }

    /**
     * Set dark mode preference.
     *
     * @param enabled true for dark mode, false for light mode
     */
    fun setDarkMode(enabled: Boolean) {
        sharedPreferences.edit()
            .putBoolean(KEY_DARK_MODE, enabled)
            .apply()
    }

    /**
     * Get selected tone pack.
     */
    fun getTonePack(): TonePack {
        val tonePackName = sharedPreferences.getString(KEY_TONE_PACK, TonePack.FRIENDLY.name)
        return TonePack.fromString(tonePackName ?: TonePack.FRIENDLY.name)
    }

    /**
     * Set tone pack.
     *
     * @param tonePack Selected tone pack
     */
    fun setTonePack(tonePack: TonePack) {
        sharedPreferences.edit()
            .putString(KEY_TONE_PACK, tonePack.name)
            .apply()
    }

    // ============================================================
    // Backup Preferences
    // ============================================================

    /**
     * Check if backup is enabled.
     */
    fun isBackupEnabled(): Boolean {
        return sharedPreferences.getBoolean(KEY_BACKUP_ENABLED, false)
    }

    /**
     * Set backup enabled flag.
     *
     * @param enabled true to enable backup
     */
    fun setBackupEnabled(enabled: Boolean) {
        sharedPreferences.edit()
            .putBoolean(KEY_BACKUP_ENABLED, enabled)
            .apply()
    }

    // ============================================================
    // First Run
    // ============================================================

    /**
     * Check if this is the first app run.
     */
    fun isFirstRun(): Boolean {
        return sharedPreferences.getBoolean(KEY_FIRST_RUN, true)
    }

    /**
     * Mark first run as complete.
     */
    fun setFirstRunComplete() {
        sharedPreferences.edit()
            .putBoolean(KEY_FIRST_RUN, false)
            .apply()
    }

    /**
     * Check if onboarding is complete.
     */
    fun isOnboardingComplete(): Boolean {
        return sharedPreferences.getBoolean(KEY_ONBOARDING_COMPLETE, false)
    }

    /**
     * Mark onboarding as complete.
     */
    fun setOnboardingComplete() {
        sharedPreferences.edit()
            .putBoolean(KEY_ONBOARDING_COMPLETE, true)
            .apply()
    }

    // ============================================================
    // Utility Methods
    // ============================================================

    /**
     * Clear all preferences.
     *
     * WARNING: This will reset all user settings.
     * Used for testing and "Reset App" functionality.
     */
    fun clearAll() {
        sharedPreferences.edit().clear().apply()
    }

    /**
     * Reset taper state (but keep UI preferences).
     *
     * Used when user wants to start a new taper.
     */
    fun resetTaperState() {
        sharedPreferences.edit()
            .remove(KEY_START_DATE)
            .remove(KEY_DAYS_ELAPSED)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "stepdown_prefs"

        // Taper configuration keys
        private const val KEY_START_ALLOWANCE = "start_allowance"
        private const val KEY_START_DATE = "start_date"
        private const val KEY_DAYS_ELAPSED = "days_elapsed"

        // UI preference keys
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_TONE_PACK = "tone_pack"

        // Backup preference keys
        private const val KEY_BACKUP_ENABLED = "backup_enabled"

        // First run keys
        private const val KEY_FIRST_RUN = "first_run"
        private const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"

        // Default values
        private const val DEFAULT_START_ALLOWANCE = 70 // 14 days * 5 cigarettes/day

        /**
         * Singleton instance.
         */
        @Volatile
        private var INSTANCE: PreferencesManager? = null

        /**
         * Get singleton instance.
         *
         * @param context Application context
         * @return Singleton instance
         */
        fun getInstance(context: Context): PreferencesManager {
            return INSTANCE ?: synchronized(this) {
                val instance = PreferencesManager(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
