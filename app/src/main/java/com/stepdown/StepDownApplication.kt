package com.stepdown

import android.app.Application
import android.util.Log

/**
 * Application class for StepDown.
 *
 * Responsibilities:
 * - Initialize dependency container
 * - Set up notification channels
 * - Apply user theme preference
 *
 * See docs/ARCHITECTURE.md for architecture overview.
 */
class StepDownApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "StepDown application starting")

        // Initialize dependencies
        DependencyContainer.init(this)
        Log.d(TAG, "Dependencies initialized")

        // Notification channel is created by NotificationHandler in DependencyContainer

        // Apply saved theme preference
        applyTheme()

        Log.d(TAG, "StepDown application initialized")
    }

    /**
     * Apply saved theme preference.
     */
    private fun applyTheme() {
        val isDarkMode = DependencyContainer.preferencesManager.isDarkModeEnabled()
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
            if (isDarkMode) {
                androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
            } else {
                androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
            }
        )
    }

    companion object {
        private const val TAG = "StepDownApp"
    }
}
