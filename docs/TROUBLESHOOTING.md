# StepDown Troubleshooting Guide

This guide covers common issues encountered during development and deployment of StepDown, along with their solutions.

## Table of Contents
1. [Alarm Issues](#alarm-issues)
2. [Database Issues](#database-issues)
3. [Build Issues](#build-issues)
4. [Testing Issues](#testing-issues)
5. [Runtime Issues](#runtime-issues)
6. [Permission Issues](#permission-issues)
7. [Debugging Tools](#debugging-tools)

---

## Alarm Issues

### Alarm Not Firing at Expected Time

**Symptoms:**
- Notification doesn't appear between 5-6 PM
- Alarm seems to be scheduled but never fires
- Inconsistent alarm timing

**Possible Causes & Solutions:**

**1. Doze Mode Suppressing Alarms**
```bash
# Check if device is in Doze mode
adb shell dumpsys battery

# Force device into Doze mode for testing
adb shell dumpsys deviceidle force-idle

# Exit Doze mode
adb shell dumpsys deviceidle unforce
```

*Solution:* Ensure using `setExactAndAllowWhileIdle()`, not `setExact()`

**2. Battery Saver Mode Active**
```bash
# Check battery saver status
adb shell settings get global low_power

# Disable battery saver
adb shell settings put global low_power 0
```

*Solution:* Document to user that extreme battery saver may delay alarms

**3. Alarm Permission Not Granted (API 31+)**
```kotlin
// Check permission
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    val alarmManager = getSystemService(AlarmManager::class.java)
    if (!alarmManager.canScheduleExactAlarms()) {
        // Request permission
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).also { intent ->
            startActivity(intent)
        }
    }
}
```

*Solution:* Request `SCHEDULE_EXACT_ALARM` permission on API 31+

**4. PendingIntent Overwritten**
```kotlin
// Wrong: Can create duplicate intents
PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)

// Correct: Update existing intent
PendingIntent.getBroadcast(context, ALARM_REQUEST_CODE, intent,
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
```

*Solution:* Always use `FLAG_UPDATE_CURRENT` with consistent request code

**5. Check Currently Scheduled Alarms**
```bash
# List all scheduled alarms for StepDown
adb shell dumpsys alarm | grep -A 20 stepdown

# Look for:
# - RTC_WAKEUP alarm
# - Correct trigger time
# - PendingIntent details
```

---

### Alarm Not Rescheduling After Boot

**Symptoms:**
- Alarm works fine but doesn't reschedule after device reboot
- No notification after reboot

**Diagnosis:**
```bash
# Check if BOOT_COMPLETED receiver is registered
adb shell dumpsys package com.example.stepdown | grep -A 5 "Receiver"

# Should show:
# com.example.stepdown.AlarmReceiver filter:
#   Action: "android.intent.action.BOOT_COMPLETED"
```

**Solutions:**

**1. Missing Permission**
```xml
<!-- AndroidManifest.xml -->
<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
```

**2. Receiver Not Registered**
```xml
<receiver
    android:name=".system.AlarmReceiver"
    android:enabled="true"
    android:exported="false">
    <intent-filter>
        <action android:name="android.intent.action.BOOT_COMPLETED" />
    </intent-filter>
</receiver>
```

**3. App Disabled or Force Stopped**
- User force-stopped app from Settings
- App won't receive broadcasts until user launches again

*Solution:* No programmatic fix; document to user that force-stop disables alarms

**4. Test Boot Receiver**
```bash
# Manually trigger BOOT_COMPLETED
adb shell am broadcast -a android.intent.action.BOOT_COMPLETED -p com.example.stepdown

# Check logs
adb logcat | grep StepDown
```

---

### Multiple Alarms Firing

**Symptoms:**
- Notification appears multiple times
- Multiple alarms scheduled in dumpsys

**Cause:** Creating new PendingIntent instead of updating existing one

**Solution:**
```kotlin
// Always cancel existing alarm first
fun scheduleAlarm(triggerTime: Long) {
    val pendingIntent = createPendingIntent()

    // Cancel any existing alarm
    alarmManager.cancel(pendingIntent)

    // Schedule new alarm
    alarmManager.setExactAndAllowWhileIdle(
        AlarmManager.RTC_WAKEUP,
        triggerTime,
        pendingIntent
    )
}

private fun createPendingIntent(): PendingIntent {
    val intent = Intent(context, AlarmReceiver::class.java).apply {
        action = ACTION_ALARM_TRIGGER
    }

    return PendingIntent.getBroadcast(
        context,
        ALARM_REQUEST_CODE,  // Always same request code!
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}
```

---

## Database Issues

### Database Migration Fails

**Symptoms:**
- App crashes on launch after update
- Error: "Room cannot verify the data integrity"

**Solution 1: Destructive Migration (Development Only)**
```kotlin
Room.databaseBuilder(context, AppDatabase::class.java, "stepdown.db")
    .fallbackToDestructiveMigration()  // Deletes and recreates DB
    .build()
```

**Solution 2: Proper Migration (Production)**
```kotlin
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE events ADD COLUMN notes TEXT")
    }
}

Room.databaseBuilder(context, AppDatabase::class.java, "stepdown.db")
    .addMigrations(MIGRATION_1_2)
    .build()
```

**Debugging:**
```bash
# Export database from device
adb exec-out run-as com.example.stepdown cat databases/stepdown.db > stepdown.db

# Open with SQLite browser
sqlite3 stepdown.db
.schema events
```

---

### "Cannot Access Database on Main Thread" Error

**Symptoms:**
```
java.lang.IllegalStateException: Cannot access database on the main thread
```

**Cause:** Trying to query Room on UI thread

**Solution:**
```kotlin
// Wrong: Blocks UI thread
val events = eventDao.getAllEventsSync()

// Correct: Use coroutines
lifecycleScope.launch {
    val events = eventDao.getAllEvents().first()
    // Update UI
}

// Or use Flow (best for reactive UI)
eventDao.getAllEvents()
    .flowOn(Dispatchers.IO)
    .collect { events ->
        // Update UI automatically
    }
```

---

### Database Indexes Not Being Used

**Symptoms:**
- Slow queries even with indexes
- Query takes >1 second for 1000 rows

**Diagnosis:**
```sql
-- In sqlite3 shell
EXPLAIN QUERY PLAN SELECT * FROM events WHERE timestamp > 1698765432000;

-- Should show: "SEARCH events USING INDEX idx_timestamp"
-- If shows "SCAN TABLE events": index not being used
```

**Solution:**
```kotlin
@Entity(
    tableName = "events",
    indices = [
        Index(value = ["timestamp"], name = "idx_timestamp"),
        Index(value = ["eventType"], name = "idx_eventType")
    ]
)
data class Event(...)
```

Verify indexes exist:
```bash
adb exec-out run-as com.example.stepdown cat databases/stepdown.db > stepdown.db
sqlite3 stepdown.db
.indices events
```

---

## Build Issues

### Dependency Version Conflicts

**Symptoms:**
```
Duplicate class androidx.lifecycle.ViewModelLazy found in modules
```

**Solution:**
```gradle
// build.gradle (app)
dependencies {
    // Force specific version
    implementation(platform("androidx.compose:compose-bom:2023.10.01"))

    // Or exclude conflicting transitive dependency
    implementation("com.google.android.gms:play-services-drive:17.0.0") {
        exclude group: "androidx.lifecycle", module: "lifecycle-viewmodel"
    }
}
```

---

### R8/ProGuard Removes Required Code

**Symptoms:**
- App works in debug but crashes in release
- ClassNotFoundException or NoSuchMethodException in release

**Solution:**
```proguard
# proguard-rules.pro

# Keep Room entities
-keep class com.example.stepdown.data.** { *; }

# Keep Retrofit/Gson models
-keep class com.example.stepdown.backup.** { *; }

# Keep coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}

# Keep Google Drive API
-keep class com.google.api.** { *; }
-dontwarn com.google.api.**
```

Test release build:
```bash
./gradlew assembleRelease
adb install app/build/outputs/apk/release/app-release.apk
```

---

### Gradle Sync Fails

**Symptoms:**
- "Could not resolve all dependencies"
- "Failed to resolve: androidx.core:core-ktx:1.x.x"

**Solutions:**

**1. Clear Gradle Cache**
```bash
./gradlew clean
./gradlew --stop

# Delete cache directories
rm -rf ~/.gradle/caches/
rm -rf .gradle/

# Re-sync
./gradlew build
```

**2. Check Repository URLs**
```gradle
// settings.gradle
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
```

**3. Check Network/Proxy Issues**
```bash
# Test Maven Central connectivity
curl -I https://repo1.maven.org/maven2/

# Test Google Maven connectivity
curl -I https://dl.google.com/dl/android/maven2/
```

---

## Testing Issues

### Espresso Tests Timeout

**Symptoms:**
- Test hangs indefinitely
- IdlingResourceTimeoutException

**Solution:**
```kotlin
// Increase timeout
@Test(timeout = 10000)  // 10 seconds
fun myTest() { ... }

// Or use IdlingRegistry
val countingIdlingResource = CountingIdlingResource("Database")
IdlingRegistry.getInstance().register(countingIdlingResource)

// In repository
countingIdlingResource.increment()
try {
    database.eventDao().insert(event)
} finally {
    countingIdlingResource.decrement()
}
```

---

### Tests Pass Locally, Fail on CI

**Symptoms:**
- All tests green on developer machine
- Random failures on CI (GitHub Actions, Jenkins)

**Common Causes:**

**1. Timing Issues**
```kotlin
// Bad: Hardcoded sleep
Thread.sleep(1000)

// Good: Use IdlingResource or runTest with delay
runTest {
    delay(1000)
    // Test continues after delay
}
```

**2. Different API Levels**
```yaml
# .github/workflows/test.yml
- name: Run tests
  uses: reactivecircus/android-emulator-runner@v2
  with:
    api-level: 29  # Match development API level
    target: google_apis
```

**3. Resource Cleanup**
```kotlin
@After
fun teardown() {
    database.close()
    IdlingRegistry.getInstance().unregister(idlingResource)
}
```

---

## Runtime Issues

### App Crashes on Launch

**Symptoms:**
- App immediately crashes after launch
- No logs in Logcat

**Debugging:**
```bash
# Get crash stack trace
adb logcat | grep "AndroidRuntime"

# Get all StepDown logs
adb logcat -s StepDown:V

# Clear logcat and reproduce
adb logcat -c
adb shell am start -n com.example.stepdown/.MainActivity
adb logcat
```

**Common Causes:**

**1. Missing Dependency Initialization**
```kotlin
class StepDownApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Initialize dependencies BEFORE any activity launches
        DependencyContainer.init(this)
    }
}
```

**2. Database Schema Mismatch**
- Version bumped but no migration provided
- Solution: Add migration or use `fallbackToDestructiveMigration()`

**3. Missing Manifest Entry**
```xml
<!-- Make sure Application class is declared -->
<application
    android:name=".StepDownApplication"
    ...>
</application>
```

---

### EncryptedSharedPreferences Fails

**Symptoms:**
```
java.security.KeyStoreException: Failed to generate key
```

**Cause:** Android Keystore not available or corrupted

**Solution:**
```kotlin
fun createEncryptedPrefs(context: Context): SharedPreferences {
    return try {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        EncryptedSharedPreferences.create(
            context,
            "stepdown_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (e: Exception) {
        // Keystore corrupted, delete and recreate
        Log.e("StepDown", "EncryptedPrefs failed, falling back", e)
        context.deleteSharedPreferences("stepdown_secure_prefs")

        // Retry
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        EncryptedSharedPreferences.create(...)
    }
}
```

---

### Notifications Not Showing

**Symptoms:**
- Alarm fires (logs confirm) but no notification
- Notification appears on some devices, not others

**Solutions:**

**1. Notification Channel Not Created (API 26+)**
```kotlin
fun createNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Daily Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Daily smoking schedule reminders"
            enableVibration(true)
            enableLights(true)
        }

        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(channel)
    }
}
```

**2. Notification Permission (API 33+)**
```kotlin
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
        != PackageManager.PERMISSION_GRANTED) {
        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.POST_NOTIFICATIONS),
            REQUEST_CODE
        )
    }
}
```

**3. Check Notification Settings**
```bash
# Check if notifications are enabled for app
adb shell dumpsys notification | grep "com.example.stepdown" -A 20

# Open notification settings for app
adb shell am start -a android.settings.APP_NOTIFICATION_SETTINGS \
  --es android.provider.extra.APP_PACKAGE com.example.stepdown
```

---

## Permission Issues

### INTERNET Permission Not Granted

**Symptoms:**
- Drive backup fails with SecurityException
- Network request blocked

**Solution:**
```xml
<!-- AndroidManifest.xml -->
<!-- Don't declare INTERNET by default (privacy requirement) -->

<!-- Only request when user enables backup -->
```

```kotlin
// Runtime permission request (API 23+)
if (ContextCompat.checkSelfPermission(this, Manifest.permission.INTERNET)
    != PackageManager.PERMISSION_GRANTED) {

    ActivityCompat.requestPermissions(
        this,
        arrayOf(Manifest.permission.INTERNET),
        REQUEST_INTERNET_PERMISSION
    )
}
```

**Note:** INTERNET is a normal permission (not dangerous), so it doesn't require runtime request on most APIs. But for transparency, we request it dynamically when user enables backup.

---

## Debugging Tools

### View Scheduled Alarms
```bash
adb shell dumpsys alarm | grep stepdown
```

### View Database Contents
```bash
# Export database
adb exec-out run-as com.example.stepdown cat databases/stepdown.db > stepdown.db

# Open in SQLite
sqlite3 stepdown.db
.tables
SELECT * FROM events LIMIT 10;
```

### View SharedPreferences
```bash
adb exec-out run-as com.example.stepdown cat shared_prefs/stepdown_prefs.xml
```

### View Logcat for StepDown
```bash
# Filter by package
adb logcat | grep "stepdown"

# Filter by tag
adb logcat -s StepDown:V

# Save to file
adb logcat -d > logcat.txt
```

### Simulate System Events
```bash
# Trigger boot completed
adb shell am broadcast -a android.intent.action.BOOT_COMPLETED -p com.example.stepdown

# Trigger time changed
adb shell am broadcast -a android.intent.action.TIME_SET

# Change timezone
adb shell setprop persist.sys.timezone "America/Los_Angeles"
adb shell am broadcast -a android.intent.action.TIMEZONE_CHANGED
```

### Check App Permissions
```bash
adb shell dumpsys package com.example.stepdown | grep permission
```

### Force Doze Mode
```bash
# Enable Doze
adb shell dumpsys battery unplug
adb shell dumpsys deviceidle force-idle

# Exit Doze
adb shell dumpsys deviceidle unforce
adb shell dumpsys battery reset
```

### Monitor Network Requests (Drive Backup)
```bash
# View network activity
adb shell dumpsys connectivity | grep "Mobile"

# Use Charles Proxy or Wireshark for detailed inspection
```

---

## Getting Help

If you encounter an issue not covered here:

1. **Check logs**: `adb logcat | grep StepDown`
2. **Search existing issues**: GitHub issues for StepDown
3. **Create minimal reproduction**: Simplify to smallest failing case
4. **Include details**:
   - Device model and Android API level
   - Build variant (debug/release)
   - Steps to reproduce
   - Expected vs actual behavior
   - Relevant logs

---

**Last Updated:** 2025-10-30
**Version:** 1.0 (MVP)
