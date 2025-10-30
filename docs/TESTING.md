# StepDown Testing Strategy

## Overview

This document outlines the comprehensive testing strategy for StepDown, covering unit tests, integration tests, UI tests, and manual testing procedures.

## Testing Philosophy

1. **Critical paths must have automated tests**: Alarm scheduling, taper calculation, skip/snooze logic
2. **UI tests for user-facing features**: Settings, export, backup toggle
3. **Manual tests for system integration**: Reboot, time changes, battery saver
4. **Fast feedback loop**: Unit tests run in <5s, integration tests in <30s

## Test Pyramid

```
           △
          ╱ ╲
         ╱ M ╲         Manual Tests (5%)
        ╱─────╲        - Reboot, time changes
       ╱       ╲       - Real device alarm accuracy
      ╱   UI    ╲      UI/Espresso Tests (15%)
     ╱───────────╲     - Settings interactions
    ╱             ╲    - Skip/snooze buttons
   ╱  Integration  ╲   Integration Tests (30%)
  ╱─────────────────╲  - Room database
 ╱                   ╲ - AlarmManager integration
╱    Unit Tests       ╲ Unit Tests (50%)
───────────────────────  - TaperCalculator
                        - Data formatting
                        - Repository logic
```

## Test Categories

### 1. Unit Tests (JVM - Fast)

**Target:** Pure logic, no Android dependencies

**Location:** `app/src/test/java/`

**Run command:**
```bash
./gradlew test
./gradlew testDebugUnitTest  # Debug variant only
```

#### TaperCalculator Tests
```kotlin
class TaperCalculatorTest {
    @Test
    fun `calculateAllowance returns correct value for day 0`() {
        val result = TaperCalculator.calculateAllowance(70, 0)
        assertEquals(70, result)
    }

    @Test
    fun `calculateAllowance returns correct value for day 30`() {
        val result = TaperCalculator.calculateAllowance(70, 30)
        assertEquals(40, result)
    }

    @Test
    fun `calculateAllowance returns 0 for terminal state`() {
        val result = TaperCalculator.calculateAllowance(70, 70)
        assertEquals(0, result)
    }

    @Test
    fun `calculateAllowance returns 0 for beyond terminal`() {
        val result = TaperCalculator.calculateAllowance(70, 100)
        assertEquals(0, result)
    }

    @Test
    fun `daysUntilZero returns correct count`() {
        val result = TaperCalculator.daysUntilZero(70, 20)
        assertEquals(50, result)
    }

    @Test
    fun `isTerminal returns true when at zero`() {
        assertTrue(TaperCalculator.isTerminal(70, 70))
    }

    @Test
    fun `isTerminal returns false when not at zero`() {
        assertFalse(TaperCalculator.isTerminal(70, 69))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `calculateAllowance throws for negative startAllowance`() {
        TaperCalculator.calculateAllowance(-5, 0)
    }
}
```

#### EventRepository Tests (with Fakes)
```kotlin
class EventRepositoryTest {
    private lateinit var repository: EventRepository
    private lateinit var fakeDao: FakeEventDao
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        fakeDao = FakeEventDao()
        repository = EventRepository(fakeDao, testDispatcher)
    }

    @Test
    fun `logEvent inserts event into database`() = runTest {
        repository.logEvent(
            eventType = EventType.TRIGGER,
            remaining = 70,
            streak = 1,
            dayCount = 0
        )

        val events = fakeDao.getAllEventsSync()
        assertEquals(1, events.size)
        assertEquals("TRIGGER", events[0].eventType)
    }

    @Test
    fun `getAllEvents returns flow of events`() = runTest {
        fakeDao.insert(Event(0, System.currentTimeMillis(), "TRIGGER", 70, 1, 0))

        repository.getAllEvents().test {
            val events = awaitItem()
            assertEquals(1, events.size)
            awaitComplete()
        }
    }
}
```

#### ExportManager Tests
```kotlin
class ExportManagerTest {
    @Test
    fun `formatAsCsv produces correct CSV format`() {
        val events = listOf(
            Event(1, 1698765432000, "TRIGGER", 70, 1, 0),
            Event(2, 1698851832000, "SKIP", 70, 0, 0)
        )

        val csv = ExportManager.formatAsCsv(events)

        val lines = csv.split("\n")
        assertEquals("id,timestamp,eventType,remaining,streak,dayCount", lines[0])
        assertTrue(lines[1].contains("TRIGGER,70,1,0"))
        assertTrue(lines[2].contains("SKIP,70,0,0"))
    }

    @Test
    fun `formatAsJson produces valid JSON`() {
        val events = listOf(
            Event(1, 1698765432000, "TRIGGER", 70, 1, 0)
        )

        val json = ExportManager.formatAsJson(events)

        val parsed = JSONObject(json)
        assertTrue(parsed.has("exportDate"))
        assertTrue(parsed.has("events"))
        assertEquals(1, parsed.getJSONArray("events").length())
    }
}
```

**Unit Test Checklist:**
- [ ] TaperCalculator: All calculation paths
- [ ] TaperCalculator: Edge cases (0, negative, terminal)
- [ ] EventRepository: Insert, query, delete
- [ ] ExportManager: CSV formatting
- [ ] ExportManager: JSON formatting
- [ ] DateTimeUtils: Time calculations
- [ ] TonePackManager: Tone selection logic

---

### 2. Integration Tests (Android - Instrumented)

**Target:** Android framework integration

**Location:** `app/src/androidTest/java/`

**Run command:**
```bash
./gradlew connectedAndroidTest  # Requires device/emulator
./gradlew connectedDebugAndroidTest  # Debug variant only
```

#### Room Database Tests
```kotlin
@RunWith(AndroidJUnit4::class)
class EventDaoTest {
    private lateinit var database: AppDatabase
    private lateinit var eventDao: EventDao

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        eventDao = database.eventDao()
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun insertAndRetrieveEvent() = runBlocking {
        val event = Event(0, System.currentTimeMillis(), "TRIGGER", 70, 1, 0)
        val id = eventDao.insert(event)

        val events = eventDao.getAllEvents().first()
        assertEquals(1, events.size)
        assertEquals("TRIGGER", events[0].eventType)
    }

    @Test
    fun getEventsSinceTimestamp() = runBlocking {
        val baseTime = System.currentTimeMillis()
        eventDao.insert(Event(0, baseTime - 10000, "TRIGGER", 70, 1, 0))
        eventDao.insert(Event(0, baseTime, "SKIP", 70, 0, 0))

        val events = eventDao.getEventsSince(baseTime - 5000)
        assertEquals(1, events.size)
        assertEquals("SKIP", events[0].eventType)
    }

    @Test
    fun indexesAreUsed() = runBlocking {
        // Insert 1000 events
        repeat(1000) { i ->
            eventDao.insert(Event(0, System.currentTimeMillis() + i, "TRIGGER", 70, 1, i))
        }

        // Query should be fast with index
        val startTime = System.currentTimeMillis()
        val events = eventDao.getEventsSince(startTime)
        val duration = System.currentTimeMillis() - startTime

        assertTrue("Query took ${duration}ms", duration < 100) // Should be <100ms
    }
}
```

#### EncryptedSharedPreferences Tests
```kotlin
@RunWith(AndroidJUnit4::class)
class EncryptedPrefsManagerTest {
    private lateinit var prefsManager: EncryptedPrefsManager
    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        prefsManager = EncryptedPrefsManager(context)
    }

    @Test
    fun saveAndRetrieveAlarmTime() {
        val testTime = 1698765432000L
        prefsManager.saveNextAlarmTime(testTime)

        val retrieved = prefsManager.getNextAlarmTime()
        assertEquals(testTime, retrieved)
    }

    @Test
    fun encryptionWorks() {
        // Save value
        prefsManager.saveNextAlarmTime(123456789L)

        // Read raw SharedPreferences file (should be encrypted)
        val rawPrefs = context.getSharedPreferences("stepdown_secure_prefs", Context.MODE_PRIVATE)
        val rawValue = rawPrefs.getString("next_alarm_time", null)

        // Raw value should NOT be the plaintext number
        assertNotEquals("123456789", rawValue)
    }
}
```

**Integration Test Checklist:**
- [ ] Room: Insert, query, flow updates
- [ ] Room: Index performance (>1000 rows)
- [ ] EncryptedSharedPreferences: Save/retrieve
- [ ] EncryptedSharedPreferences: Encryption verification
- [ ] AlarmScheduler: Schedule and cancel alarms
- [ ] NotificationManager: Show notification with actions
- [ ] WorkManager: Schedule maintenance task

---

### 3. UI Tests (Espresso)

**Target:** User interactions and UI flows

**Location:** `app/src/androidTest/java/`

**Run command:**
```bash
./gradlew connectedAndroidTest --tests "*.ui.*"
```

#### Skip Button Test
```kotlin
@RunWith(AndroidJUnit4::class)
@LargeTest
class SkipFlowTest {
    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    @Test
    fun skipButtonPausesProgressionForOneDay() {
        // Initial state: day 5, allowance 65
        setupInitialState(daysElapsed = 5, startAllowance = 70)

        // Show notification
        triggerAlarm()

        // Tap SKIP button on notification
        onView(withText("SKIP")).perform(click())

        // Verify next day has same allowance
        advanceTimeBy(24.hours)
        triggerAlarm()

        onView(withId(R.id.allowanceText))
            .check(matches(withText("65"))) // Still 65!

        // Verify day after that decrements
        advanceTimeBy(24.hours)
        triggerAlarm()

        onView(withId(R.id.allowanceText))
            .check(matches(withText("64"))) // Now 64
    }

    @Test
    fun doubleSkipKeepsAllowanceUnchanged() {
        setupInitialState(daysElapsed = 5, startAllowance = 70)

        // Skip day 1
        triggerAlarm()
        onView(withText("SKIP")).perform(click())

        // Skip day 2
        advanceTimeBy(24.hours)
        triggerAlarm()
        onView(withText("SKIP")).perform(click())

        // Allowance should still be 65
        onView(withId(R.id.allowanceText))
            .check(matches(withText("65")))
    }

    @Test
    fun skipResetsStreak() {
        setupInitialState(daysElapsed = 5, startAllowance = 70, streak = 5)

        onView(withId(R.id.streakText))
            .check(matches(withText("5 day streak")))

        triggerAlarm()
        onView(withText("SKIP")).perform(click())

        onView(withId(R.id.streakText))
            .check(matches(withText("0 day streak")))
    }
}
```

#### Snooze Button Test
```kotlin
@RunWith(AndroidJUnit4::class)
@LargeTest
class SnoozeFlowTest {
    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    @Test
    fun snoozeDelaysNotificationBy30Minutes() {
        setupInitialState(daysElapsed = 5, startAllowance = 70)

        triggerAlarm()
        onView(withText("SNOOZE")).perform(click())

        // Select 30 min
        onView(withText("30 minutes")).perform(click())

        // Verify notification is snoozed
        onView(withText("Snoozed for 30 minutes"))
            .check(matches(isDisplayed()))

        // Advance 30 minutes
        advanceTimeBy(30.minutes)

        // Notification should reappear
        onView(withText("Time for your cigarette"))
            .check(matches(isDisplayed()))
    }

    @Test
    fun snoozeDoesNotAffectNextDayAllowance() {
        setupInitialState(daysElapsed = 5, startAllowance = 70)

        triggerAlarm()
        onView(withText("SNOOZE")).perform(click())
        onView(withText("30 minutes")).perform(click())

        // Next day should decrement normally
        advanceTimeBy(24.hours)
        triggerAlarm()

        onView(withId(R.id.allowanceText))
            .check(matches(withText("64"))) // 65 -> 64
    }
}
```

#### Settings Tests
```kotlin
@RunWith(AndroidJUnit4::class)
class SettingsTest {
    @get:Rule
    val activityRule = ActivityScenarioRule(SettingsActivity::class.java)

    @Test
    fun darkModeToggleChangesTheme() {
        // Start in light mode
        onView(withText("Dark Mode")).perform(click())

        // Verify theme changed
        val nightMode = AppCompatDelegate.getDefaultNightMode()
        assertEquals(AppCompatDelegate.MODE_NIGHT_YES, nightMode)

        // Toggle back
        onView(withText("Dark Mode")).perform(click())

        val nightMode2 = AppCompatDelegate.getDefaultNightMode()
        assertEquals(AppCompatDelegate.MODE_NIGHT_NO, nightMode2)
    }

    @Test
    fun backupToggleRequestsPermission() {
        // Mock permission state as denied
        grantPermission(android.Manifest.permission.INTERNET, false)

        onView(withText("Enable Backup")).perform(click())

        // Verify permission dialog appears
        onView(withText("Allow StepDown to access the internet?"))
            .check(matches(isDisplayed()))
    }

    @Test
    fun exportShowsWarningDialog() {
        onView(withText("Export Data")).perform(click())

        onView(withText("CSV")).perform(click())

        // Verify warning dialog
        onView(withText(containsString("unencrypted file")))
            .check(matches(isDisplayed()))
    }
}
```

**UI Test Checklist:**
- [ ] Skip button: Single skip, double skip, streak reset
- [ ] Snooze button: 15 min, 30 min, 1 hour
- [ ] Settings: Dark mode toggle
- [ ] Settings: Tone pack selection
- [ ] Settings: Start allowance input
- [ ] Settings: Backup toggle (permission flow)
- [ ] Export: CSV format selection, warning dialog
- [ ] Export: JSON format selection
- [ ] Main screen: Allowance display updates
- [ ] Main screen: Streak counter updates

---

### 4. Manual Tests

**Target:** System integration that's hard to automate

**Documentation:** Create a checklist for manual testing

#### Alarm Accuracy Test

**Procedure:**
1. Install app on real device (not emulator)
2. Set start allowance to 70
3. Complete onboarding
4. Note current time
5. Wait until 5:00-6:00 PM window
6. Verify notification appears
7. Note exact time of notification
8. Repeat for 3 consecutive days
9. Verify random time within 5-6 PM window each day

**Expected result:**
- Notification appears within 5:00-6:00 PM every day
- Time varies each day (not always same minute)

**Pass criteria:** 3/3 days notification appears in window

---

#### Reboot Resilience Test

**Procedure:**
1. Install app, complete setup
2. Schedule alarm for next day
3. Read alarm time from Settings
4. Reboot device
5. Wait until scheduled time
6. Verify notification appears

**Expected result:**
- Alarm survives reboot
- Fires at scheduled time

**Pass criteria:** Notification appears after reboot

**Debugging:**
```bash
# Check if alarm is scheduled after boot
adb shell dumpsys alarm | grep stepdown
```

---

#### Time Change Test

**Procedure:**
1. Install app, complete setup
2. Note next alarm time
3. Change system time forward by 2 hours
4. Check alarm time (should adjust)
5. Change system time back to correct time
6. Verify alarm still scheduled correctly

**Expected result:**
- App detects TIME_CHANGED broadcast
- Reschedules alarm appropriately
- No duplicate alarms

**Debugging:**
```bash
# Change time via ADB
adb shell su 0 date MMDDHHMMYYYY.SS
```

---

#### Timezone Change Test

**Procedure:**
1. Install app, complete setup in EST
2. Note alarm time (e.g., 5:30 PM EST)
3. Change timezone to PST
4. Verify alarm time adjusted (should still be 5:30 PM PST)

**Expected result:**
- Alarm time stays "5:30 PM" in local time
- Not "8:30 PM" (the EST time converted to PST)

**Pass criteria:** Alarm fires at 5:30 PM local time

---

#### Battery Saver Test

**Procedure:**
1. Install app, complete setup
2. Enable battery saver mode:
   ```bash
   adb shell dumpsys battery set level 5
   adb shell settings put global low_power 1
   ```
3. Wait until alarm time
4. Verify behavior

**Expected result:**
- Alarm may be delayed or suppressed
- Fires when device wakes up or charges
- No crash or error

**Pass criteria:** App handles gracefully, no ANR

---

#### Export File Verification

**Procedure:**
1. Create 10 events (mix of TRIGGER, SKIP, LOG)
2. Export as CSV
3. Verify file at `Downloads/StepDown/stepdown_export_*.csv`
4. Open in spreadsheet app
5. Verify all 10 events present
6. Verify columns: id, timestamp, eventType, remaining, streak, dayCount
7. Export as JSON
8. Verify JSON structure valid
9. Parse with JSON validator

**Expected result:**
- Files created in correct location
- CSV opens in Excel/Sheets
- JSON is valid and parseable
- All events present with correct data

**Pass criteria:** Both formats export correctly

---

#### Drive Backup Verification

**Procedure:**
1. Enable backup in Settings
2. Grant INTERNET permission
3. Authorize Google account
4. Create 5 events
5. Trigger manual backup
6. Check Drive API:
   ```bash
   # Use Drive API REST explorer
   # Check appDataFolder for files
   ```
7. Create 5 more events
8. Trigger incremental backup
9. Verify only 5 new events uploaded

**Expected result:**
- Initial backup: 5 events uploaded
- Incremental backup: only 5 new events
- Total in Drive: 10 events

**Pass criteria:** Incremental backup works correctly

---

### 5. Performance Tests

#### Database Query Performance

**Test:** Query 10,000 events filtered by timestamp

**Command:**
```bash
./gradlew connectedAndroidTest --tests "*PerformanceTest*"
```

**Expected:** Query completes in <100ms (thanks to indexes)

#### App Launch Time

**Test:** Measure time from launch to UI ready

**Tool:** Android Studio Profiler

**Expected:** <2 seconds on mid-range device (API 29)

#### Notification Latency

**Test:** Time from alarm trigger to notification shown

**Expected:** <500ms

---

## Test Coverage Goals

| Component | Target Coverage |
|-----------|-----------------|
| TaperCalculator | 100% |
| EventRepository | 90% |
| AlarmScheduler | 80% |
| ExportManager | 90% |
| UI (ViewModels) | 80% |
| Overall | 75% |

**Check coverage:**
```bash
./gradlew testDebugUnitTestCoverage
# Report: app/build/reports/coverage/test/debug/index.html
```

---

## Continuous Integration

### CI Pipeline (GitHub Actions / Jenkins)

```yaml
# .github/workflows/test.yml
name: Test

on: [push, pull_request]

jobs:
  unit-tests:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v3
      - name: Run unit tests
        run: ./gradlew test

  integration-tests:
    runs-on: macos-latest  # Needed for emulator
    steps:
      - uses: actions/checkout@v3
      - name: Run instrumented tests
        uses: reactivecircus/android-emulator-runner@v2
        with:
          api-level: 29
          script: ./gradlew connectedAndroidTest
```

---

## Test Data Management

### Test Fixtures

```kotlin
object TestFixtures {
    fun createEvent(
        id: Long = 0,
        timestamp: Long = System.currentTimeMillis(),
        eventType: String = "TRIGGER",
        remaining: Int = 70,
        streak: Int = 1,
        dayCount: Int = 0
    ) = Event(id, timestamp, eventType, remaining, streak, dayCount)

    fun create10Events() = List(10) { i ->
        createEvent(
            id = i.toLong(),
            dayCount = i,
            remaining = 70 - i
        )
    }
}
```

### Test Database

```kotlin
@Before
fun setupTestDatabase() {
    database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .allowMainThreadQueries()  // OK for tests
        .build()
}
```

---

## Debugging Failed Tests

### Common Issues

**1. Flaky alarm tests**
- *Symptom*: AlarmManager tests pass/fail randomly
- *Cause*: Timing issues, system load
- *Fix*: Use IdlingResource, increase timeouts

**2. Database tests fail on CI**
- *Symptom*: Tests pass locally, fail on CI
- *Cause*: Different SQLite versions
- *Fix*: Use consistent API level emulator

**3. Encrypted prefs tests fail**
- *Symptom*: Keystore errors in tests
- *Cause*: Emulator keystore not initialized
- *Fix*: Add `@Before` to clear keystore

### Test Debugging Commands

```bash
# Run single test
./gradlew test --tests "TaperCalculatorTest.calculateAllowance*"

# Run with stack traces
./gradlew test --stacktrace

# Run with debug logging
./gradlew test --debug

# Run instrumented tests on specific device
./gradlew connectedAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.MyTest

# Clear app data before test
adb shell pm clear com.example.stepdown
```

---

## Test Maintenance

### When to Update Tests

1. **Before implementing feature**: Write failing tests first (TDD)
2. **After fixing bug**: Add regression test
3. **After refactoring**: Ensure tests still pass, update if API changed
4. **Monthly**: Review and remove obsolete tests

### Test Review Checklist

- [ ] All tests have clear names (describe what they test)
- [ ] Tests are independent (no shared state)
- [ ] Tests clean up after themselves
- [ ] No sleeps or arbitrary waits (use IdlingResource)
- [ ] Assertions are specific (not just "assertTrue")
- [ ] Edge cases are covered
- [ ] Test data is realistic

---

**Last Updated:** 2025-10-30
**Test Strategy Version:** 1.0 (MVP)
