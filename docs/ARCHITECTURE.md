# StepDown Architecture

## Overview

StepDown is a privacy-focused Android application designed to help adults reduce cigarette consumption through a linear tapering system. The architecture emphasizes reliability, privacy, and simplicity.

## Core Architectural Principles

### 1. Privacy First
- **No PII collection**: No personal identifiable information stored anywhere
- **Local-first**: All data stored on device by default
- **Optional cloud backup**: Explicitly opt-in with clear permission requests
- **No analytics**: No third-party tracking or analytics SDKs

### 2. Reliability Through Simplicity
- **Single source of truth**: Room database for events, EncryptedSharedPreferences for alarm state
- **No background services**: Uses AlarmManager for scheduled tasks
- **System event handling**: Responds to boot, time changes, timezone changes
- **Graceful degradation**: Works even when battery saver is active

### 3. Immutable Linear Progression
- **Never reset**: Daily allowance follows `max(0, startAllowance - daysSinceStart)`
- **Skip doesn't reset**: Skipping a day pauses but doesn't reset the countdown
- **Once zero, always zero**: Terminal state is permanent

## System Architecture

### High-Level Component Diagram

```
┌─────────────────────────────────────────────────────────────┐
│                        UI Layer                              │
│  ┌─────────────┐  ┌──────────────┐  ┌──────────────┐       │
│  │ MainActivity │  │SettingsScreen│  │ExportScreen  │       │
│  └──────┬──────┘  └──────┬───────┘  └──────┬───────┘       │
│         │                 │                  │               │
│         └─────────┬───────┴──────────────────┘               │
│                   │                                          │
│         ┌─────────▼─────────┐                               │
│         │  MainViewModel     │                               │
│         └─────────┬─────────┘                               │
└───────────────────┼──────────────────────────────────────────┘
                    │
┌───────────────────▼──────────────────────────────────────────┐
│                   Domain Layer                                │
│  ┌────────────┐  ┌─────────────┐  ┌──────────────┐         │
│  │TaperCalc   │  │EventRepo    │  │AlarmScheduler│         │
│  └────────────┘  └──────┬──────┘  └──────┬───────┘         │
└─────────────────────────┼─────────────────┼──────────────────┘
                          │                 │
┌─────────────────────────▼─────────────────▼──────────────────┐
│                    Data Layer                                 │
│  ┌──────────────┐  ┌─────────────────────────────┐          │
│  │ Room DB      │  │ EncryptedSharedPreferences  │          │
│  │ (Events)     │  │ (Alarm State)               │          │
│  └──────────────┘  └─────────────────────────────┘          │
└───────────────────────────────────────────────────────────────┘

┌───────────────────────────────────────────────────────────────┐
│                   System Integration                          │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐       │
│  │AlarmReceiver │  │NotificationMgr│  │DriveBackup   │       │
│  │(Broadcasts)  │  │               │  │(Optional)    │       │
│  └──────────────┘  └──────────────┘  └──────────────┘       │
└───────────────────────────────────────────────────────────────┘
```

## Layer Breakdown

### 1. UI Layer

**Responsibilities:**
- Display current allowance and streak
- Handle user interactions
- Show notifications
- Render settings and export screens

**Key Components:**
- `MainActivity`: Primary screen showing current state
- `SettingsFragment`: User preferences (theme, tones, backup toggle, startAllowance)
- `MainViewModel`: Manages UI state using Flow for reactive updates

**Threading:**
- All UI updates on `Dispatchers.Main`
- Observes Flow from repository for data changes

**Files:**
```
app/src/main/java/[package]/ui/
├── MainActivity.kt
├── SettingsFragment.kt
├── ExportActivity.kt
└── MainViewModel.kt
```

### 2. Domain Layer

**Responsibilities:**
- Business logic implementation
- Taper calculation
- Event logging coordination
- Alarm scheduling logic

**Key Components:**

#### TaperCalculator
```kotlin
object TaperCalculator {
    /**
     * Calculates current allowance based on linear taper
     * Formula: max(0, startAllowance - daysSinceStart)
     * Once 0, stays 0 forever
     */
    fun calculateAllowance(startAllowance: Int, daysSinceStart: Int): Int

    /**
     * Calculates days remaining until zero
     * Returns 0 if already at zero
     */
    fun daysUntilZero(startAllowance: Int, daysSinceStart: Int): Int
}
```

#### EventRepository
```kotlin
class EventRepository(
    private val eventDao: EventDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    /**
     * Logs an event (TRIGGER, SKIP, SNOOZE, LOG)
     * Always runs on IO dispatcher
     */
    suspend fun logEvent(
        eventType: EventType,
        remaining: Int,
        streak: Int,
        dayCount: Int
    )

    /**
     * Gets all events for export
     */
    fun getAllEvents(): Flow<List<Event>>

    /**
     * Gets events since last backup
     */
    suspend fun getEventsSinceTimestamp(timestamp: Long): List<Event>
}
```

#### AlarmScheduler
```kotlin
class AlarmScheduler(private val context: Context) {
    /**
     * Schedules exact alarm for 5-6 PM daily
     * Uses setExactAndAllowWhileIdle() for reliability
     * Stores next trigger time in EncryptedSharedPreferences
     */
    fun scheduleNextAlarm()

    /**
     * Cancels current alarm (used when snoozing)
     */
    fun cancelAlarm()

    /**
     * Reschedules alarm (called on boot, time change)
     */
    fun rescheduleAlarm()
}
```

**Files:**
```
app/src/main/java/[package]/domain/
├── TaperCalculator.kt
├── EventRepository.kt
└── AlarmScheduler.kt
```

### 3. Data Layer

**Responsibilities:**
- Persistent storage
- Data access objects
- Type converters

**Storage Strategy:**

| Data Type | Storage Mechanism | Encrypted | Rationale |
|-----------|------------------|-----------|-----------|
| Event log | Room Database | No | No PII, needs query performance |
| Alarm state | EncryptedSharedPreferences | Yes | Security best practice |
| User settings | SharedPreferences | No | Non-sensitive configuration |

**Room Schema:**

```kotlin
@Entity(
    tableName = "events",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["eventType"])
    ]
)
data class Event(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long,          // Epoch milliseconds

    @ColumnInfo(name = "eventType")
    val eventType: String,        // TRIGGER, SKIP, SNOOZE, LOG

    @ColumnInfo(name = "remaining")
    val remaining: Int,           // Allowance after this event

    @ColumnInfo(name = "streak")
    val streak: Int,              // Consecutive days not skipping

    @ColumnInfo(name = "dayCount")
    val dayCount: Int             // Days since start
)

@Dao
interface EventDao {
    @Insert
    suspend fun insert(event: Event): Long

    @Query("SELECT * FROM events ORDER BY timestamp DESC")
    fun getAllEvents(): Flow<List<Event>>

    @Query("SELECT * FROM events WHERE timestamp > :timestamp ORDER BY timestamp ASC")
    suspend fun getEventsSince(timestamp: Long): List<Event>

    @Query("SELECT COUNT(*) FROM events")
    suspend fun getEventCount(): Int
}

@Database(
    entities = [Event::class],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun eventDao(): EventDao
}
```

**Files:**
```
app/src/main/java/[package]/data/
├── Event.kt
├── EventDao.kt
├── AppDatabase.kt
└── EncryptedPrefsManager.kt
```

### 4. System Integration Layer

**Responsibilities:**
- Handle Android system broadcasts
- Manage notifications
- Coordinate with AlarmManager
- Optional Drive backup

**Key Components:**

#### AlarmReceiver
```kotlin
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_ALARM_TRIGGER -> handleAlarmTrigger()
            ACTION_SKIP -> handleSkip()
            ACTION_SNOOZE -> handleSnooze()
            ACTION_LOG -> handleManualLog()
            Intent.ACTION_BOOT_COMPLETED -> rescheduleAlarm()
            Intent.ACTION_TIME_CHANGED -> rescheduleAlarm()
            Intent.ACTION_TIMEZONE_CHANGED -> rescheduleAlarm()
        }
    }
}
```

#### NotificationManager
```kotlin
class NotificationManager(private val context: Context) {
    /**
     * Shows notification with SKIP, SNOOZE, LOG buttons
     * Uses selected tone pack for message
     */
    fun showDailyNotification(allowance: Int, streak: Int)

    /**
     * Creates notification channel (API 26+)
     */
    fun createNotificationChannel()
}
```

#### DriveBackupManager
```kotlin
class DriveBackupManager(
    private val context: Context,
    private val repository: EventRepository
) {
    /**
     * Performs incremental backup
     * Only uploads events since last backup timestamp
     * Requires INTERNET permission (requested dynamically)
     */
    suspend fun performIncrementalBackup(): BackupResult

    /**
     * Requests necessary permissions and Drive scopes
     */
    fun requestBackupPermissions(activity: Activity)
}
```

**Files:**
```
app/src/main/java/[package]/system/
├── AlarmReceiver.kt
├── BootReceiver.kt
├── NotificationManager.kt
├── DriveBackupManager.kt
└── MaintenanceWorker.kt
```

## Data Flow Patterns

### 1. Alarm Trigger Flow
```
AlarmManager fires (5-6 PM)
    ↓
AlarmReceiver.onReceive()
    ↓
Calculate current allowance (TaperCalculator)
    ↓
Log TRIGGER event (EventRepository → Room)
    ↓
Show notification (NotificationManager)
    ↓
Schedule next day's alarm (AlarmScheduler)
```

### 2. Skip Flow
```
User taps SKIP on notification
    ↓
AlarmReceiver receives SKIP action
    ↓
Calculate current allowance (unchanged from yesterday)
    ↓
Log SKIP event (EventRepository → Room)
    ↓
Reset streak to 0
    ↓
Schedule next alarm with same allowance
    ↓
Dismiss notification
```

### 3. Export Flow
```
User taps Export button
    ↓
Show format selection (CSV/JSON)
    ↓
Show plaintext warning dialog
    ↓
User confirms
    ↓
EventRepository.getAllEvents()
    ↓
Format data (ExportManager)
    ↓
Write to Downloads/StepDown/
    ↓
Show success message with file path
```

### 4. Backup Flow
```
User enables backup toggle in Settings
    ↓
Request INTERNET permission dynamically
    ↓
Request Drive API scopes
    ↓
User authorizes
    ↓
Get last backup timestamp from EncryptedSharedPreferences
    ↓
Query events since last backup
    ↓
Upload to Drive appfolder
    ↓
Update last backup timestamp
```

## Threading Model

### Main Thread (Dispatchers.Main)
- All UI updates
- ViewModel Flow collection
- User interaction handling

### IO Thread (Dispatchers.IO)
- All Room database operations
- File I/O (export, backup)
- Network calls (Drive API)

### Default Thread (Dispatchers.Default)
- TaperCalculator computations (though simple enough for Main)
- Data formatting for export

### Broadcast Receiver Thread
- AlarmReceiver runs on background thread
- Must complete within 10 seconds
- Delegates heavy work to WorkManager if needed

## Dependency Injection

**Strategy:** Manual dependency injection (no Hilt/Dagger for MVP)

```kotlin
object DependencyContainer {
    lateinit var database: AppDatabase
    lateinit var eventRepository: EventRepository
    lateinit var alarmScheduler: AlarmScheduler

    fun init(context: Context) {
        database = Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "stepdown.db"
        ).build()

        eventRepository = EventRepository(database.eventDao())
        alarmScheduler = AlarmScheduler(context)
    }
}
```

## Testing Architecture

### Unit Tests
- TaperCalculator logic
- EventRepository (with fake DAO)
- Data formatting in ExportManager

### Integration Tests (Instrumented)
- Room database operations
- AlarmScheduler with AlarmManager
- EncryptedSharedPreferences read/write

### UI Tests (Espresso)
- Skip button interaction
- Snooze button interaction
- Settings toggle interactions
- Export flow

### Manual Tests
- Alarm accuracy (5-6 PM window)
- Reboot resilience
- Time change handling
- Battery saver behavior

## Security Considerations

1. **EncryptedSharedPreferences** for alarm state prevents tampering
2. **No network permissions** declared in manifest (requested at runtime)
3. **Export files are plaintext** with explicit user warning
4. **Drive backup uses appfolder** scope (not full Drive access)
5. **No authentication tokens** stored in SharedPreferences

## Performance Considerations

1. **Room indexes** on timestamp and eventType for fast export queries
2. **Flow for reactive updates** prevents polling
3. **Coroutines for async operations** keep UI responsive
4. **Minimal notification** updates (only daily)
5. **WorkManager for maintenance** runs at most once per day (~5s)

## Scalability Considerations

**Current limitations (acceptable for MVP):**
- Event table grows unbounded (mitigated by: one entry per day typical usage)
- No pagination in export (acceptable: even 5 years = ~1825 rows)
- Single database instance (acceptable: no multi-process access needed)

**Future optimizations (if needed):**
- Archive events older than 1 year
- Implement pagination for export of large datasets
- Add database version migration strategy

## Configuration Management

### Build Variants
- `debug`: Logging enabled, debuggable
- `release`: ProGuard enabled, no logging, signed

### Environment Variables (none needed for MVP)
- No API keys (Drive uses OAuth)
- No remote endpoints
- No feature flags

## Monitoring and Observability

**MVP approach (minimal):**
- Log critical events to Logcat in debug builds
- No crash reporting SDK (future: consider Firebase Crashlytics)
- No analytics (privacy requirement)

**Manual monitoring:**
- Check AlarmManager scheduled alarms via `adb shell dumpsys alarm`
- Verify WorkManager tasks via `adb shell dumpsys jobscheduler`
- Inspect Room database via Android Studio Database Inspector

## Future Architecture Considerations

**Post-MVP potential additions:**
- Jetpack Compose for UI (currently View-based)
- Dependency injection framework (Hilt)
- Multi-module architecture (separate features)
- Offline-first sync with conflict resolution
- Widget support (Quick Settings tile)
- Wear OS companion app

---

**Last Updated:** 2025-10-30
**Architecture Version:** 1.0 (MVP)
**Target API:** 26-35 (Android 8.0 - 12.0)
