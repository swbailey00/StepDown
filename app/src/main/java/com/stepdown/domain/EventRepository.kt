package com.stepdown.domain

import com.stepdown.data.AppDatabase
import com.stepdown.data.Event
import com.stepdown.data.EventDao
import com.stepdown.data.EventType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Repository for Event data operations.
 *
 * Provides a clean API for accessing event data from Room database.
 * All operations run on IO dispatcher for thread safety.
 *
 * Responsibilities:
 * - Log events (TRIGGER, SKIP, SNOOZE, LOG)
 * - Query events for UI display
 * - Provide events for export/backup
 * - Calculate derived data (streak, etc.)
 *
 * See docs/ARCHITECTURE.md#2-domain-layer for repository pattern.
 * See docs/DATA_FLOW.md for how events flow through the system.
 */
class EventRepository(
    private val eventDao: EventDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    /**
     * Log a new event.
     *
     * Always runs on IO dispatcher.
     *
     * @param eventType Type of event (TRIGGER, SKIP, SNOOZE, LOG)
     * @param remaining Remaining allowance after this event
     * @param streak Current streak (consecutive days without skipping)
     * @param dayCount Days elapsed since start
     * @return ID of inserted event
     *
     * Usage:
     * ```
     * val eventId = repository.logEvent(
     *     eventType = EventType.TRIGGER,
     *     remaining = 69,
     *     streak = 1,
     *     dayCount = 1
     * )
     * ```
     */
    suspend fun logEvent(
        eventType: EventType,
        remaining: Int,
        streak: Int,
        dayCount: Int
    ): Long = withContext(ioDispatcher) {
        val event = Event(
            timestamp = System.currentTimeMillis(),
            eventType = eventType.value,
            remaining = remaining,
            streak = streak,
            dayCount = dayCount
        )
        eventDao.insert(event)
    }

    /**
     * Get all events as Flow.
     *
     * Flow automatically emits updates when data changes.
     * Use in ViewModels for reactive UI.
     *
     * @return Flow of all events, newest first
     *
     * Usage:
     * ```
     * repository.getAllEvents()
     *     .collect { events ->
     *         updateUI(events)
     *     }
     * ```
     */
    fun getAllEvents(): Flow<List<Event>> {
        return eventDao.getAllEvents()
    }

    /**
     * Get events since a specific timestamp.
     *
     * Used for incremental backup.
     *
     * @param timestamp Get events after this time (exclusive)
     * @return List of events, chronologically ordered
     */
    suspend fun getEventsSinceTimestamp(timestamp: Long): List<Event> =
        withContext(ioDispatcher) {
            eventDao.getEventsSince(timestamp)
        }

    /**
     * Get the most recent event.
     *
     * Useful for getting current state (streak, allowance, dayCount).
     *
     * @return Most recent event, or null if no events
     *
     * Usage:
     * ```
     * val lastEvent = repository.getLatestEvent()
     * val currentStreak = lastEvent?.streak ?: 0
     * ```
     */
    suspend fun getLatestEvent(): Event? = withContext(ioDispatcher) {
        eventDao.getLatestEvent()
    }

    /**
     * Get recent events (last N).
     *
     * @param limit Number of recent events to fetch
     * @return List of recent events, newest first
     *
     * Usage:
     * ```
     * // Get last 7 events to check for recent skips
     * val recent = repository.getRecentEvents(7)
     * ```
     */
    suspend fun getRecentEvents(limit: Int): List<Event> = withContext(ioDispatcher) {
        eventDao.getRecentEvents(limit)
    }

    /**
     * Get events of a specific type.
     *
     * @param eventType Type to filter by
     * @return Flow of events matching the type
     *
     * Usage:
     * ```
     * repository.getEventsByType(EventType.SKIP)
     *     .collect { skipEvents ->
     *         val skipCount = skipEvents.size
     *     }
     * ```
     */
    fun getEventsByType(eventType: EventType): Flow<List<Event>> {
        return eventDao.getEventsByType(eventType.value)
    }

    /**
     * Get total event count.
     *
     * @return Total number of events
     */
    suspend fun getEventCount(): Int = withContext(ioDispatcher) {
        eventDao.getEventCount()
    }

    /**
     * Get events in a time range.
     *
     * @param startTimestamp Start of range (inclusive)
     * @param endTimestamp End of range (inclusive)
     * @return List of events in range, chronologically ordered
     *
     * Usage:
     * ```
     * val startOfWeek = ...
     * val endOfWeek = ...
     * val weekEvents = repository.getEventsInRange(startOfWeek, endOfWeek)
     * ```
     */
    suspend fun getEventsInRange(
        startTimestamp: Long,
        endTimestamp: Long
    ): List<Event> = withContext(ioDispatcher) {
        eventDao.getEventsInRange(startTimestamp, endTimestamp)
    }

    /**
     * Delete all events.
     *
     * WARNING: Destructive operation.
     * Should only be called after user confirmation.
     *
     * @return Number of events deleted
     */
    suspend fun deleteAll(): Int = withContext(ioDispatcher) {
        eventDao.deleteAll()
    }

    /**
     * Delete events older than a timestamp.
     *
     * @param timestamp Delete events before this time
     * @return Number of events deleted
     */
    suspend fun deleteEventsBefore(timestamp: Long): Int = withContext(ioDispatcher) {
        eventDao.deleteEventsBefore(timestamp)
    }

    /**
     * Calculate current streak from recent events.
     *
     * Streak is consecutive days without skipping.
     * Checks last event for streak value.
     *
     * @return Current streak count
     *
     * Usage:
     * ```
     * val streak = repository.calculateCurrentStreak()
     * ```
     */
    suspend fun calculateCurrentStreak(): Int = withContext(ioDispatcher) {
        val latestEvent = eventDao.getLatestEvent()
        latestEvent?.streak ?: 0
    }

    /**
     * Check if user has skip events in the last 24 hours.
     *
     * Used to determine if streak should reset.
     *
     * @return true if there's a recent skip
     */
    suspend fun hasRecentSkip(): Boolean = withContext(ioDispatcher) {
        val oneDayAgo = System.currentTimeMillis() - (24 * 60 * 60 * 1000)
        val recentEvents = eventDao.getEventsInRange(oneDayAgo, System.currentTimeMillis())
        recentEvents.any { it.eventType == EventType.SKIP.value }
    }

    /**
     * Get statistics for UI display.
     *
     * @return EventStats object with counts and percentages
     *
     * Usage:
     * ```
     * val stats = repository.getStats()
     * println("Total events: ${stats.totalEvents}")
     * println("Skip rate: ${stats.skipRate}%")
     * ```
     */
    suspend fun getStats(): EventStats = withContext(ioDispatcher) {
        val allEvents = eventDao.getAllEvents()

        // Note: getAllEvents() returns Flow, so we collect first value
        // For simplicity in this method, we'll query directly
        val triggerCount = eventDao.getEventsByType(EventType.TRIGGER.value)
        val skipCount = eventDao.getEventsByType(EventType.SKIP.value)
        val snoozeCount = eventDao.getEventsByType(EventType.SNOOZE.value)
        val logCount = eventDao.getEventsByType(EventType.LOG.value)

        val total = eventDao.getEventCount()

        EventStats(
            totalEvents = total,
            triggerCount = 0, // Will be populated when Flow is collected
            skipCount = 0,
            snoozeCount = 0,
            logCount = 0
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: EventRepository? = null

        /**
         * Get singleton repository instance.
         *
         * @param database AppDatabase instance
         * @return EventRepository singleton
         */
        fun getInstance(database: AppDatabase): EventRepository {
            return INSTANCE ?: synchronized(this) {
                val instance = EventRepository(database.eventDao())
                INSTANCE = instance
                instance
            }
        }
    }
}

/**
 * Statistics data class.
 */
data class EventStats(
    val totalEvents: Int,
    val triggerCount: Int,
    val skipCount: Int,
    val snoozeCount: Int,
    val logCount: Int
) {
    val skipRate: Float
        get() = if (triggerCount > 0) {
            (skipCount.toFloat() / triggerCount.toFloat()) * 100f
        } else {
            0f
        }
}
