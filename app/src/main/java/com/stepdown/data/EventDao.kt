package com.stepdown.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for Event entity.
 *
 * All operations are executed on the IO dispatcher (caller's responsibility).
 * Flow-based queries automatically emit updates when data changes.
 *
 * Indexes on `timestamp` and `eventType` ensure fast query performance.
 * See Event.kt for index definitions.
 *
 * See docs/ARCHITECTURE.md#3-data-layer for complete data layer architecture.
 * See docs/TESTING.md for integration testing strategy.
 */
@Dao
interface EventDao {

    /**
     * Insert a new event.
     *
     * @param event The event to insert
     * @return The row ID of the newly inserted event
     *
     * Usage:
     * ```
     * val id = eventDao.insert(Event(
     *     timestamp = System.currentTimeMillis(),
     *     eventType = EventType.TRIGGER.value,
     *     remaining = 70,
     *     streak = 1,
     *     dayCount = 0
     * ))
     * ```
     */
    @Insert
    suspend fun insert(event: Event): Long

    /**
     * Get all events, ordered by timestamp descending (newest first).
     *
     * Returns a Flow that emits the latest list whenever the data changes.
     * Use with Flow collectors in ViewModels for reactive UI updates.
     *
     * Query uses idx_timestamp index for fast sorting.
     *
     * @return Flow emitting list of all events
     *
     * Usage:
     * ```
     * eventDao.getAllEvents()
     *     .collect { events ->
     *         // Update UI with events
     *     }
     * ```
     */
    @Query("SELECT * FROM events ORDER BY timestamp DESC")
    fun getAllEvents(): Flow<List<Event>>

    /**
     * Get events since a specific timestamp.
     * Used for incremental backup - only sync events since last backup.
     *
     * Query uses idx_timestamp index for fast range query.
     * Results ordered ascending (oldest first) for chronological sync.
     *
     * @param timestamp The timestamp to query from (exclusive)
     * @return List of events after the given timestamp
     *
     * Usage:
     * ```
     * val lastBackup = 1698765432000L
     * val newEvents = eventDao.getEventsSince(lastBackup)
     * // Upload newEvents to Drive
     * ```
     */
    @Query("SELECT * FROM events WHERE timestamp > :timestamp ORDER BY timestamp ASC")
    suspend fun getEventsSince(timestamp: Long): List<Event>

    /**
     * Get events of a specific type.
     * Useful for analytics and debugging.
     *
     * Query uses idx_eventType index for fast filtering.
     *
     * @param eventType The event type to filter by (TRIGGER, SKIP, SNOOZE, LOG)
     * @return Flow emitting list of events matching the type
     *
     * Usage:
     * ```
     * eventDao.getEventsByType(EventType.SKIP.value)
     *     .collect { skipEvents ->
     *         val skipCount = skipEvents.size
     *     }
     * ```
     */
    @Query("SELECT * FROM events WHERE eventType = :eventType ORDER BY timestamp DESC")
    fun getEventsByType(eventType: String): Flow<List<Event>>

    /**
     * Get total event count.
     * Fast count using Room's COUNT optimization.
     *
     * @return Total number of events in database
     *
     * Usage:
     * ```
     * val totalEvents = eventDao.getEventCount()
     * ```
     */
    @Query("SELECT COUNT(*) FROM events")
    suspend fun getEventCount(): Int

    /**
     * Get the most recent event.
     * Useful for calculating current streak and allowance.
     *
     * Query uses idx_timestamp index for fast sorting.
     *
     * @return The most recent event, or null if no events exist
     *
     * Usage:
     * ```
     * val lastEvent = eventDao.getLatestEvent()
     * val currentStreak = lastEvent?.streak ?: 0
     * ```
     */
    @Query("SELECT * FROM events ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestEvent(): Event?

    /**
     * Get recent events (last N events).
     * Used for streak calculation and recent activity display.
     *
     * Query uses idx_timestamp index for fast sorting.
     *
     * @param limit Number of recent events to fetch
     * @return List of recent events, newest first
     *
     * Usage:
     * ```
     * // Get last 7 events to calculate streak
     * val recentEvents = eventDao.getRecentEvents(7)
     * val hasSkipInLast7Days = recentEvents.any { it.eventType == EventType.SKIP.value }
     * ```
     */
    @Query("SELECT * FROM events ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentEvents(limit: Int): List<Event>

    /**
     * Get events within a time range.
     * Useful for analytics and reporting.
     *
     * Query uses idx_timestamp index for fast range query.
     *
     * @param startTimestamp Start of range (inclusive)
     * @param endTimestamp End of range (inclusive)
     * @return List of events within the range, ordered chronologically
     *
     * Usage:
     * ```
     * val startOfWeek = ...
     * val endOfWeek = ...
     * val weekEvents = eventDao.getEventsInRange(startOfWeek, endOfWeek)
     * ```
     */
    @Query("SELECT * FROM events WHERE timestamp >= :startTimestamp AND timestamp <= :endTimestamp ORDER BY timestamp ASC")
    suspend fun getEventsInRange(startTimestamp: Long, endTimestamp: Long): List<Event>

    /**
     * Delete all events.
     * Used for testing and user-requested data deletion.
     *
     * WARNING: This is a destructive operation.
     * Should only be called after user confirmation.
     *
     * @return Number of rows deleted
     *
     * Usage:
     * ```
     * // After user confirms "Delete all data"
     * val deleted = eventDao.deleteAll()
     * Log.d(TAG, "Deleted $deleted events")
     * ```
     */
    @Query("DELETE FROM events")
    suspend fun deleteAll(): Int

    /**
     * Delete events older than a specific timestamp.
     * Used for data retention policies (e.g., delete data older than 1 year).
     *
     * @param timestamp Events before this timestamp will be deleted
     * @return Number of rows deleted
     *
     * Usage:
     * ```
     * val oneYearAgo = System.currentTimeMillis() - (365L * 24 * 60 * 60 * 1000)
     * val deleted = eventDao.deleteEventsBefore(oneYearAgo)
     * ```
     */
    @Query("DELETE FROM events WHERE timestamp < :timestamp")
    suspend fun deleteEventsBefore(timestamp: Long): Int
}
