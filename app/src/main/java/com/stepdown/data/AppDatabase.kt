package com.stepdown.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Room database for StepDown.
 *
 * Contains a single table: events
 * Version 1 (initial release)
 *
 * Database is NOT encrypted (no PII stored - see ADR-005 for rationale).
 * Alarm state is stored in EncryptedSharedPreferences (see ADR-002).
 *
 * Schema is exported to app/schemas/ for version control.
 * Set in build.gradle.kts: kapt { arguments { arg("room.schemaLocation", "$projectDir/schemas") } }
 *
 * See docs/ARCHITECTURE.md#3-data-layer for complete data layer design.
 * See docs/TROUBLESHOOTING.md#database-issues for common database problems.
 */
@Database(
    entities = [Event::class],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    /**
     * Provides access to Event table operations.
     */
    abstract fun eventDao(): EventDao

    companion object {
        private const val DATABASE_NAME = "stepdown.db"

        /**
         * Singleton instance of the database.
         * Volatile ensures visibility across threads.
         */
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Get the singleton database instance.
         * Thread-safe using double-check locking pattern.
         *
         * @param context Application context (not Activity context to prevent leaks)
         * @return The database instance
         *
         * Usage:
         * ```
         * val db = AppDatabase.getInstance(applicationContext)
         * val events = db.eventDao().getAllEvents()
         * ```
         */
        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    // Migration strategy for future versions
                    // .addMigrations(MIGRATION_1_2, MIGRATION_2_3)

                    // Fallback strategy (dev only - comment out for production)
                    // .fallbackToDestructiveMigration()

                    .build()

                INSTANCE = instance
                instance
            }
        }

        /**
         * Reset the database instance.
         * Used for testing to ensure clean state.
         *
         * @param context Application context
         *
         * Usage in tests:
         * ```
         * @After
         * fun tearDown() {
         *     AppDatabase.resetInstance(context)
         * }
         * ```
         */
        fun resetInstance(context: Context) {
            synchronized(this) {
                INSTANCE?.close()
                context.applicationContext.deleteDatabase(DATABASE_NAME)
                INSTANCE = null
            }
        }

        /**
         * Example migration from version 1 to 2.
         * Uncomment and modify when you need to add/modify schema.
         *
         * Migration guide:
         * 1. Increment version number in @Database annotation
         * 2. Create Migration object
         * 3. Add migration to .addMigrations()
         * 4. Test migration with instrumented tests
         *
         * Example:
         * ```
         * val MIGRATION_1_2 = object : Migration(1, 2) {
         *     override fun migrate(database: SupportSQLiteDatabase) {
         *         // Add new column
         *         database.execSQL(
         *             "ALTER TABLE events ADD COLUMN notes TEXT"
         *         )
         *     }
         * }
         * ```
         */

        // Future migrations will be defined here
        // Example:
        // private val MIGRATION_2_3 = object : Migration(2, 3) {
        //     override fun migrate(database: SupportSQLiteDatabase) {
        //         database.execSQL("CREATE INDEX idx_dayCount ON events(dayCount)")
        //     }
        // }
    }
}
