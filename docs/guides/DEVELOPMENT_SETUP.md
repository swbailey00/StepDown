# StepDown Development Setup Guide

This guide will help you set up your development environment for working on StepDown.

## Prerequisites

### Required Software

1. **Android Studio**
   - Version: Hedgehog (2023.1.1) or later
   - Download: https://developer.android.com/studio
   - Include Android SDK, SDK Platform, and Android Virtual Device

2. **Java Development Kit (JDK)**
   - Version: JDK 17 (required for Android Gradle Plugin 8.x)
   - Bundled with Android Studio or download from: https://adoptium.net/

3. **Git**
   - For version control
   - Download: https://git-scm.com/

4. **Google Play Services**
   - For Drive API integration
   - Installed via Android Studio SDK Manager

### Optional Tools

- **Android Debug Bridge (ADB)**: Included with Android Studio
- **SQLite Browser**: For inspecting Room database
- **Charles Proxy**: For debugging network requests (Drive API)

## Repository Setup

### 1. Clone Repository

```bash
git clone https://github.com/yourusername/stepdown.git
cd stepdown
```

### 2. Open in Android Studio

1. Launch Android Studio
2. Select "Open an Existing Project"
3. Navigate to `stepdown` directory
4. Click "OK"
5. Wait for Gradle sync to complete (~2-5 minutes first time)

### 3. Configure SDK

If Android Studio prompts:
1. Click "Install missing SDK packages"
2. Accept licenses
3. Wait for downloads to complete

Manual SDK setup:
1. Open: **Tools → SDK Manager**
2. Install:
   - Android SDK Platform 34 (or latest)
   - Android SDK Platform-Tools
   - Android SDK Build-Tools 34.0.0
   - Android API 26 (minimum supported)
   - Android API 35 (maximum supported for testing)

## Project Structure

```
stepdown/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/example/stepdown/
│   │   │   │   ├── data/          # Room entities, DAOs, database
│   │   │   │   ├── domain/        # Business logic, calculators
│   │   │   │   ├── system/        # Alarms, receivers, notifications
│   │   │   │   ├── ui/            # Activities, fragments, ViewModels
│   │   │   │   ├── export/        # CSV/JSON export
│   │   │   │   ├── backup/        # Drive backup
│   │   │   │   └── utils/         # Helpers, extensions
│   │   │   ├── res/               # Resources (layouts, strings, etc.)
│   │   │   └── AndroidManifest.xml
│   │   ├── test/                  # Unit tests (JVM)
│   │   └── androidTest/           # Instrumented tests (device/emulator)
│   ├── build.gradle.kts           # App module build config
│   └── proguard-rules.pro         # ProGuard/R8 rules
├── gradle/
│   └── libs.versions.toml         # Dependency version catalog
├── build.gradle.kts               # Project-level build config
├── settings.gradle.kts            # Project settings
├── docs/                          # Documentation
├── CLAUDE.md                      # Claude Code guidance
├── StepDownBuildPlan.md          # Product requirements
└── README.md
```

## Gradle Configuration

### Dependencies

All dependencies are managed in `gradle/libs.versions.toml`:

```toml
[versions]
kotlin = "1.9.20"
androidGradlePlugin = "8.1.4"
room = "2.6.0"
coroutines = "1.7.3"

[libraries]
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version = "1.12.0" }
androidx-appcompat = { group = "androidx.appcompat", name = "appcompat", version = "1.6.1" }
androidx-room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
androidx-room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
# ... more dependencies
```

### Build Variants

StepDown has two build variants:

**Debug:**
- Debuggable: Yes
- Logging: Enabled
- ProGuard: Disabled
- Signing: Debug keystore

**Release:**
- Debuggable: No
- Logging: Disabled
- ProGuard: Enabled
- Signing: Release keystore (configured separately)

Build specific variant:
```bash
./gradlew assembleDebug    # Build debug APK
./gradlew assembleRelease  # Build release APK
```

## Running the App

### On Emulator

1. Create an AVD (Android Virtual Device):
   - **Tools → Device Manager**
   - Click "Create Device"
   - Select: Pixel 5
   - System Image: API 29 (Android 10)
   - Click "Finish"

2. Start emulator:
   - Click "Launch" in Device Manager
   - Or: `emulator -avd Pixel_5_API_29`

3. Run app:
   - Click green "Run" button in Android Studio
   - Or: `./gradlew installDebug`

### On Physical Device

1. Enable Developer Options:
   - Go to Settings → About Phone
   - Tap "Build Number" 7 times
   - Developer Options now visible

2. Enable USB Debugging:
   - Settings → Developer Options
   - Enable "USB Debugging"

3. Connect device via USB

4. Verify connection:
   ```bash
   adb devices
   # Should list your device
   ```

5. Run app:
   - Click "Run" in Android Studio
   - Select your device from list

## Development Workflow

### 1. Create Feature Branch

```bash
git checkout -b feature/your-feature-name
```

### 2. Make Changes

Follow the code style guide (see `docs/guides/CODE_STYLE.md`)

### 3. Run Tests

```bash
# Unit tests
./gradlew test

# Instrumented tests (requires device)
./gradlew connectedAndroidTest

# Lint
./gradlew lint
```

### 4. Commit Changes

```bash
git add .
git commit -m "feat: Add feature description"
```

Commit message format:
- `feat:` New feature
- `fix:` Bug fix
- `docs:` Documentation changes
- `test:` Test additions/changes
- `refactor:` Code refactoring

### 5. Push and Create PR

```bash
git push origin feature/your-feature-name
```

Then create Pull Request on GitHub.

## Database Inspection

### Using Android Studio

1. Run app in debug mode
2. **View → Tool Windows → App Inspection**
3. Select "Database Inspector"
4. View tables, run queries

### Using ADB

```bash
# Export database from device
adb exec-out run-as com.example.stepdown cat databases/stepdown.db > stepdown.db

# Open with SQLite
sqlite3 stepdown.db
.tables
.schema events
SELECT * FROM events LIMIT 10;
```

## Debugging

### Logcat

View logs in Android Studio:
1. **View → Tool Windows → Logcat**
2. Filter by package: `com.example.stepdown`
3. Filter by tag: `StepDown`

Via command line:
```bash
adb logcat | grep StepDown
```

### Breakpoints

1. Click left margin in code editor to add breakpoint
2. Run app in debug mode (green bug icon)
3. App pauses at breakpoint
4. Inspect variables, step through code

### Alarm Debugging

Check scheduled alarms:
```bash
adb shell dumpsys alarm | grep stepdown
```

Manually trigger alarm:
```bash
adb shell am broadcast -a com.example.stepdown.ALARM_TRIGGER
```

### Database Debugging

Query database directly:
```bash
adb shell "run-as com.example.stepdown sqlite3 /data/data/com.example.stepdown/databases/stepdown.db 'SELECT * FROM events ORDER BY timestamp DESC LIMIT 5;'"
```

## Common Build Issues

### Issue: Gradle Sync Failed

**Solution 1: Clear Gradle Cache**
```bash
./gradlew clean
./gradlew --stop
rm -rf .gradle/
```

**Solution 2: Invalidate Caches**
- **File → Invalidate Caches → Invalidate and Restart**

### Issue: SDK Not Found

**Solution:**
- Set `ANDROID_HOME` environment variable:
  ```bash
  export ANDROID_HOME=$HOME/Android/Sdk
  ```
- Or configure in `local.properties`:
  ```properties
  sdk.dir=/path/to/Android/Sdk
  ```

### Issue: Dependency Resolution Failed

**Solution:**
- Check internet connection
- Check proxy settings in `gradle.properties`
- Try using VPN if corporate network blocks Maven repositories

### Issue: Emulator Won't Start

**Solution 1: Enable Virtualization**
- Windows: Enable Hyper-V or HAXM
- Mac: No configuration needed (native support)
- Linux: Enable KVM

**Solution 2: Increase RAM**
- Edit AVD settings
- Set RAM to 2048 MB minimum

## Testing Setup

### Unit Tests

Run in Android Studio:
1. Right-click on `test` directory
2. Select "Run 'Tests in 'stepdown.test''"

Via command line:
```bash
./gradlew test
./gradlew testDebugUnitTest --tests "TaperCalculatorTest"
```

View reports:
```bash
open app/build/reports/tests/testDebugUnitTest/index.html
```

### Instrumented Tests

Requires emulator or device running.

Run in Android Studio:
1. Right-click on `androidTest` directory
2. Select "Run 'Tests in 'stepdown.androidTest''"

Via command line:
```bash
./gradlew connectedAndroidTest
```

View reports:
```bash
open app/build/reports/androidTests/connected/index.html
```

### Test Coverage

Generate coverage report:
```bash
./gradlew testDebugUnitTestCoverage
open app/build/reports/coverage/test/debug/index.html
```

## Drive API Setup (for Backup Feature)

### 1. Create Google Cloud Project

1. Go to: https://console.cloud.google.com/
2. Create new project: "StepDown"
3. Enable "Google Drive API"

### 2. Create OAuth Client ID

1. Navigate to: **APIs & Services → Credentials**
2. Click "Create Credentials → OAuth client ID"
3. Application type: "Android"
4. Package name: `com.example.stepdown`
5. SHA-1: Get from:
   ```bash
   keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
   ```
6. Copy SHA-1 fingerprint
7. Create client ID

### 3. Add OAuth Config to App

```kotlin
// DriveBackupManager.kt
private val clientId = "YOUR_CLIENT_ID.apps.googleusercontent.com"
```

**Note:** For production, use Google Sign-In library and proper OAuth flow.

## Code Style

### Kotlin Style Guide

Follow official Kotlin conventions:
- https://kotlinlang.org/docs/coding-conventions.html

Key points:
- 4 spaces indentation
- Max line length: 120 characters
- Use descriptive names
- Document public APIs

### Android Studio Formatting

Apply formatting:
- **Code → Reformat Code** (Ctrl+Alt+L / Cmd+Opt+L)

Configure:
- **Settings → Editor → Code Style → Kotlin**
- Import: `docs/guides/kotlin-code-style.xml` (if provided)

## Performance Profiling

### CPU Profiler

1. Run app in debug mode
2. **View → Tool Windows → Profiler**
3. Click "+" to start session
4. Record CPU activity
5. Identify bottlenecks

### Memory Profiler

1. Open Profiler
2. Select "Memory"
3. Record allocations
4. Look for memory leaks

### Database Performance

Use Database Inspector to:
- View query execution time
- Identify missing indexes
- Optimize slow queries

## Troubleshooting

See `docs/TROUBLESHOOTING.md` for detailed solutions to common issues.

Quick fixes:

**Gradle sync issues:**
```bash
./gradlew clean
./gradlew --stop
```

**Emulator issues:**
```bash
adb kill-server
adb start-server
```

**App won't install:**
```bash
adb uninstall com.example.stepdown
./gradlew installDebug
```

## Additional Resources

- **Architecture:** `docs/ARCHITECTURE.md`
- **Data Flow:** `docs/DATA_FLOW.md`
- **Testing:** `docs/TESTING.md`
- **ADRs:** `docs/adr/`

## Getting Help

- **Documentation:** Check `docs/` directory
- **Issues:** GitHub issue tracker
- **Android Docs:** https://developer.android.com/
- **Kotlin Docs:** https://kotlinlang.org/docs/

---

**Last Updated:** 2025-10-30
**Version:** 1.0 (MVP)
