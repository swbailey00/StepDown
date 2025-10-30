# StepDown

A privacy-focused Android app that helps adults reduce cigarette consumption through a linear tapering system.

## Overview

StepDown is a lightweight Android application (API 26-35) designed to help adults who smoke daily to gradually reduce their cigarette consumption. The app emphasizes privacy, reliability, and simplicity.

### Key Features

- **Linear Taper**: Daily allowance decreases by 1 each day until reaching zero
- **Exact Alarm Scheduling**: Reliable daily notifications at 5-6 PM
- **Skip/Snooze**: Flexible daily reminders without resetting progress
- **Event Logging**: Track all triggers, skips, and manual logs
- **CSV/JSON Export**: Export your data for analysis
- **Optional Cloud Backup**: Incremental Google Drive backup (opt-in)
- **Privacy First**: No PII collection, no analytics, minimal permissions

## Project Status

🚧 **MVP Development In Progress** 🚧

Current Phase: **Phase 1 - Project Foundation**

See [docs/README.md](docs/README.md) for complete documentation.

## Quick Start

### Prerequisites

- Android Studio Hedgehog (2023.1.1) or later
- JDK 17
- Android SDK with API 26-34

### Build

```bash
# Clone repository
git clone https://github.com/yourusername/stepdown.git
cd stepdown

# Build debug APK
./gradlew assembleDebug

# Run tests
./gradlew test
./gradlew connectedAndroidTest
```

### Documentation

- **[Development Setup](docs/guides/DEVELOPMENT_SETUP.md)** - Get started with development
- **[Architecture](docs/ARCHITECTURE.md)** - System design and architecture
- **[Data Flow](docs/DATA_FLOW.md)** - How data moves through the app
- **[Testing](docs/TESTING.md)** - Testing strategy and procedures
- **[Build Plan](StepDownBuildPlan.md)** - Product requirements and specifications

### Architecture Overview

```
┌─────────────────────────────────────────────────────────────┐
│                        UI Layer                              │
│        MainActivity → ViewModel → Flow Updates               │
└─────────────────────┬───────────────────────────────────────┘
                      │
┌─────────────────────▼───────────────────────────────────────┐
│                   Domain Layer                                │
│   TaperCalculator, EventRepository, AlarmScheduler           │
└─────────────────────┬───────────────────────────────────────┘
                      │
┌─────────────────────▼───────────────────────────────────────┐
│                    Data Layer                                 │
│     Room Database + EncryptedSharedPreferences               │
└───────────────────────────────────────────────────────────────┘
```

## Key Design Principles

1. **Privacy First**: No PII, no analytics, minimal permissions
2. **Linear Taper Never Resets**: `allowance = max(0, startAllowance - daysElapsed)`
3. **Exact Alarms**: `setExactAndAllowWhileIdle()` for reliable 5-6 PM notifications
4. **No Foreground Services**: Uses AlarmManager exclusively
5. **Dynamic Permissions**: Request permissions contextually when needed

## Technology Stack

- **Language**: Kotlin
- **Min SDK**: 26 (Android 8.0)
- **Target SDK**: 34
- **Architecture**: MVVM with Repository pattern
- **Database**: Room (SQLite)
- **Concurrency**: Kotlin Coroutines + Flow
- **Background Work**: WorkManager + AlarmManager
- **Security**: Jetpack Security (EncryptedSharedPreferences)
- **Testing**: JUnit, Espresso, Truth, MockK

## Development

### Project Structure

```
app/
├── src/main/java/com/stepdown/
│   ├── data/          # Room entities, DAOs, database
│   ├── domain/        # Business logic, calculators
│   ├── system/        # Alarms, receivers, notifications
│   ├── ui/            # Activities, fragments, ViewModels
│   ├── export/        # CSV/JSON export
│   ├── backup/        # Drive backup
│   └── utils/         # Helpers, extensions
├── src/test/          # Unit tests
└── src/androidTest/   # Instrumented tests
```

### Running Tests

```bash
# Unit tests (fast)
./gradlew test

# Instrumented tests (requires device/emulator)
./gradlew connectedAndroidTest

# Lint
./gradlew lint

# Coverage report
./gradlew testDebugUnitTestCoverage
```

## Architecture Decisions

See [docs/adr/](docs/adr/) for Architecture Decision Records:

- **[ADR-001](docs/adr/001-exact-alarm-manager.md)**: Why we use `setExactAndAllowWhileIdle()`
- **[ADR-002](docs/adr/002-encrypted-shared-preferences.md)**: Why we encrypt alarm state
- **[ADR-004](docs/adr/004-linear-taper-never-resets.md)**: Why taper never resets
- **[ADR-006](docs/adr/006-dynamic-permissions.md)**: Why we request permissions dynamically

## Contributing

See [docs/README.md](docs/README.md) for documentation standards and contribution guidelines.

## Privacy

- **No PII**: No personally identifiable information is collected or stored
- **No Analytics**: No third-party analytics or tracking SDKs
- **Local First**: All data stored locally by default
- **Optional Backup**: Google Drive backup is explicitly opt-in
- **Plaintext Export**: User warned before exporting unencrypted data

## License

[To be determined]

## Support

- **Documentation**: See [docs/](docs/) directory
- **Issues**: [GitHub Issues](https://github.com/yourusername/stepdown/issues)
- **Troubleshooting**: [docs/TROUBLESHOOTING.md](docs/TROUBLESHOOTING.md)

---

**Version**: 1.0.0 (MVP)
**Last Updated**: 2025-10-30
