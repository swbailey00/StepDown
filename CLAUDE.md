# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

StepDown is an Android app (API 26-35) that helps adults reduce cigarette consumption through a linear tapering system. The app emphasizes privacy (no PII collection), uses exact alarm scheduling for daily reminders (5-6 PM), and supports optional Google Drive backup.

## Key Architecture Principles

### Data Flow
- **Linear Taper Logic**: Daily allowance = max(0, startAllowance - daysSinceStart). Once 0, stays 0 forever.
- **No Reset on Skip/Snooze**: Skip/snooze only affects the current day's alarm; the linear progression continues unchanged.
- **Privacy First**: No PII in database or logs. No analytics. Network access only for optional Drive backup.

### Core Components

**Alarm Scheduling**
- Uses `AlarmManager.setExactAndAllowWhileIdle()` for reliable 5-6 PM daily triggers
- Must handle `BOOT_COMPLETED`, `TIME_CHANGED`, and `TIMEZONE_CHANGED` broadcasts
- Next alarm trigger persisted in `EncryptedSharedPreferences` (Jetpack Security)
- Use `PendingIntent.FLAG_UPDATE_CURRENT` to avoid duplicate intents
- No foreground services allowed

**Data Persistence**
- Room database for Event log (unencrypted, no PII)
- EncryptedSharedPreferences for alarm state only
- Plain SharedPreferences for user settings (startAllowance, theme, etc.)

**Event Logging**
- Every alarm trigger, skip, snooze, and manual log creates an Event row
- Schema: `id, timestamp, eventType, remaining, streak, dayCount`
- Indexed on `timestamp` and `eventType` for export performance

### Data Model

```kotlin
@Entity(
    tableName = "Event",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["eventType"])
    ]
)
data class Event(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,           // epoch ms
    val eventType: String,         // TRIGGER, SKIP, SNOOZE, LOG
    val remaining: Int,            // remaining allowance after event
    val streak: Int,               // consecutive days not skipping
    val dayCount: Int              // days since start
)
```

## Development Commands

### Building
```bash
./gradlew assembleDebug          # Build debug APK
./gradlew assembleRelease        # Build release APK
./gradlew build                  # Full build with tests
```

### Testing
```bash
./gradlew test                   # Run unit tests
./gradlew connectedAndroidTest   # Run instrumented tests (requires device/emulator)
./gradlew testDebugUnitTest --tests "com.example.ClassName.testMethodName"  # Run single test
```

### Linting
```bash
./gradlew lint                   # Run Android lint
./gradlew lintDebug              # Lint debug variant only
```

### Installation
```bash
./gradlew installDebug           # Install debug APK on connected device
adb install -r app/build/outputs/apk/debug/app-debug.apk  # Manual install
```

## Key Dependencies

- AndroidX AppCompat 1.7+
- AndroidX Room 2.5+ (event logging)
- AndroidX DataStore 1.0+ (settings)
- Jetpack Security 1.1+ (EncryptedSharedPreferences)
- Jetpack WorkManager 2.7+ (nightly maintenance ~5s)
- Google Drive SDK v3 (incremental backup, app-folder scope)
- Kotlin Coroutines 1.6+ & Flow

## Critical Implementation Requirements

### Coroutines & Threading
- All Room operations must use `Dispatchers.IO`
- UI state updates via Flow on `Dispatchers.Main`
- No blocking DB calls on main thread

### Permissions Strategy
- **No permissions at install time**
- `INTERNET` and Drive scopes requested dynamically only when user enables backup toggle
- Handle permission lifecycle cleanly (denied/revoked states)

### Notification Actions
- Notifications must have actionable intents: SKIP, SNOOZE, LOG
- Map to broadcast intents handled in `AlarmReceiver`
- Keep receiver logic lightweight; defer heavy work to WorkManager if needed

### Theme Implementation
- Use `AppCompatDelegate.setDefaultNightMode(MODE_NIGHT_YES/NO)`
- Static dark/light only (no Material You dynamic theming)
- Settings via `PreferenceFragmentCompat`

### Encouragement Tones
- 3 pre-defined English tone packs (each 3-5 phrases)
- Baked into app resources (no custom import in MVP)
- Selected via Settings dropdown (default: "Friendly")

## Testing Strategy

### Manual Tests Required
- Alarm fires between 5-6 PM on real device
- Reboot resilience (alarm reschedules correctly)
- System time change / timezone change handling
- Battery saver mode behavior (alarm pauses until charge/boot)

### Espresso Integration Tests
- Skip/snooze logic (double skip, snooze+skip combos)
- Day count does not reset after skip
- Fast-forward 24h simulation for alarm accuracy

### Export Verification
- CSV/JSON format correctness
- File appears in `Downloads/StepDown/`
- Plaintext warning displayed to user

## Non-Requirements (Do NOT Implement)

- Long-running background services or foreground services
- Custom tone import functionality
- Multi-locale/RTL support (English only)
- Quick Settings tile or home screen widgets (post-MVP)
- Confetti animations or sarcasm effects (post-MVP)
- Material You dynamic theming
- Automatic alarm resume during extreme battery saver

## File Organization Expectations

```
app/
├── src/main/
│   ├── java/com/[package]/
│   │   ├── data/
│   │   │   ├── Event.kt           # Room entity
│   │   │   ├── EventDao.kt        # Room DAO with indexes
│   │   │   └── AppDatabase.kt     # Room database
│   │   ├── alarm/
│   │   │   ├── AlarmReceiver.kt   # Handles BOOT, TIME_CHANGED, alarm triggers
│   │   │   └── AlarmScheduler.kt  # setExactAndAllowWhileIdle logic
│   │   ├── ui/
│   │   │   ├── MainActivity.kt
│   │   │   └── SettingsFragment.kt
│   │   ├── export/
│   │   │   └── ExportManager.kt   # CSV/JSON generation
│   │   ├── backup/
│   │   │   └── DriveBackupManager.kt  # Incremental Drive sync
│   │   └── utils/
│   │       └── TaperCalculator.kt  # Linear taper logic
│   ├── res/
│   │   ├── values/strings.xml      # Tone pack phrases
│   │   └── xml/preferences.xml     # Settings screen
│   └── AndroidManifest.xml         # Receivers, permissions
```

## Privacy & Compliance Notes

- No analytics SDKs (Google Analytics, Firebase, etc.)
- No user data collection beyond local Event log
- Play Store listing must include privacy statement
- Export files are plaintext; warn user before export
- Drive backup is explicitly opt-in with clear permission request

## Common Pitfalls to Avoid

- Do NOT use `setRepeating()` or inexact alarms; must use `setExactAndAllowWhileIdle()`
- Do NOT reset `daysSinceStart` or allowance on skip/snooze
- Do NOT encrypt export files (user wants plaintext for spreadsheet import)
- Do NOT declare `INTERNET` permission in manifest; request at runtime when backup enabled
- Do NOT use `DataStore` for alarm state (too slow for boot receiver); use `EncryptedSharedPreferences`
- Do NOT block main thread with Room queries; always use coroutines with `Dispatchers.IO`
