package com.stepdown

import android.content.Context
import com.stepdown.data.AppDatabase
import com.stepdown.data.EncryptedPrefsManager
import com.stepdown.domain.EventRepository
import com.stepdown.system.AlarmScheduler
import com.stepdown.system.NotificationHandler
import com.stepdown.utils.PreferencesManager

/**
 * Dependency injection container for StepDown.
 *
 * Provides singleton instances of:
 * - Database (Room)
 * - Repositories
 * - Managers (Prefs, EncryptedPrefs, Alarm, Notification)
 *
 * Initialized in StepDownApplication.onCreate().
 *
 * Alternative: Could use Hilt/Dagger, but manual DI is simpler for MVP.
 *
 * Usage:
 * ```
 * // In Application.onCreate()
 * DependencyContainer.init(this)
 *
 * // In Activity/Fragment
 * val repository = DependencyContainer.eventRepository
 * ```
 *
 * See docs/ARCHITECTURE.md#dependency-injection for DI strategy.
 */
object DependencyContainer {

    // Database
    lateinit var database: AppDatabase
        private set

    // Repositories
    lateinit var eventRepository: EventRepository
        private set

    // Managers
    lateinit var preferencesManager: PreferencesManager
        private set

    lateinit var encryptedPrefsManager: EncryptedPrefsManager
        private set

    lateinit var alarmScheduler: AlarmScheduler
        private set

    lateinit var notificationHandler: NotificationHandler
        private set

    /**
     * Initialize all dependencies.
     *
     * Must be called in Application.onCreate() before any components access dependencies.
     *
     * @param context Application context
     */
    fun init(context: Context) {
        val appContext = context.applicationContext

        // Initialize database
        database = AppDatabase.getInstance(appContext)

        // Initialize repositories
        eventRepository = EventRepository.getInstance(database)

        // Initialize managers
        preferencesManager = PreferencesManager.getInstance(appContext)
        encryptedPrefsManager = EncryptedPrefsManager.getInstance(appContext)
        alarmScheduler = AlarmScheduler(appContext)
        notificationHandler = NotificationHandler(appContext)
    }

    /**
     * Reset all dependencies.
     * Used for testing to ensure clean state.
     *
     * @param context Application context
     */
    fun reset(context: Context) {
        val appContext = context.applicationContext

        // Close database
        if (::database.isInitialized) {
            database.close()
        }

        // Reset singletons
        AppDatabase.resetInstance(appContext)
        EncryptedPrefsManager.resetInstance(appContext)

        // Re-initialize
        init(appContext)
    }

    /**
     * Check if container is initialized.
     *
     * @return true if init() has been called
     */
    fun isInitialized(): Boolean {
        return ::database.isInitialized &&
                ::eventRepository.isInitialized &&
                ::preferencesManager.isInitialized &&
                ::encryptedPrefsManager.isInitialized &&
                ::alarmScheduler.isInitialized &&
                ::notificationHandler.isInitialized
    }
}
