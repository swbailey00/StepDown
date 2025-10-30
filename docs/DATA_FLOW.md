# StepDown Data Flow Documentation

This document details how data flows through the StepDown application for all major use cases.

## Table of Contents
1. [App Launch Flow](#1-app-launch-flow)
2. [Daily Alarm Trigger Flow](#2-daily-alarm-trigger-flow)
3. [Skip Action Flow](#3-skip-action-flow)
4. [Snooze Action Flow](#4-snooze-action-flow)
5. [Manual Log Flow](#5-manual-log-flow)
6. [Settings Change Flow](#6-settings-change-flow)
7. [Export Flow](#7-export-flow)
8. [Backup Flow](#8-backup-flow)
9. [System Event Handling](#9-system-event-handling)
10. [Data State Transitions](#10-data-state-transitions)

---

## 1. App Launch Flow

### First Launch (No Previous Data)

```
MainActivity.onCreate()
    ↓
DependencyContainer.init()
    ├─→ Initialize Room Database
    ├─→ Initialize EventRepository
    └─→ Initialize AlarmScheduler
    ↓
MainViewModel.init()
    ↓
Check EncryptedSharedPreferences for existing alarm state
    ↓
[No alarm state found]
    ↓
Show onboarding/setup screen
    ↓
User sets startAllowance (e.g., 70 cigarettes = 14 days * 5/day)
    ↓
Save to SharedPreferences:
    - startAllowance: 70
    - startDate: <current timestamp>
    - daysElapsed: 0
    ↓
Calculate first allowance: max(0, 70 - 0) = 70
    ↓
AlarmScheduler.scheduleNextAlarm()
    ├─→ Calculate next 5-6 PM time
    ├─→ Call AlarmManager.setExactAndAllowWhileIdle()
    └─→ Save next trigger time to EncryptedSharedPreferences
    ↓
Display current state:
    - Allowance: 70
    - Streak: 0
    - Next alarm: "Today at 5:47 PM"
```

### Subsequent Launch (Existing Data)

```
MainActivity.onCreate()
    ↓
DependencyContainer.init()
    ↓
MainViewModel.init()
    ↓
Read from SharedPreferences:
    - startAllowance: 70
    - startDate: <timestamp>
    - daysElapsed: calculated from startDate
    ↓
TaperCalculator.calculateAllowance(70, daysElapsed)
    ↓
EventRepository.getAllEvents().collect()
    ↓
Calculate current streak from recent events
    ↓
Update UI via Flow:
    - Allowance: <calculated>
    - Streak: <calculated>
    - Next alarm: <from EncryptedSharedPreferences>
```

---

## 2. Daily Alarm Trigger Flow

### Normal Alarm Trigger (5-6 PM)

```
AlarmManager fires PendingIntent (random time 5:00-6:00 PM)
    ↓
AlarmReceiver.onReceive(ACTION_ALARM_TRIGGER)
    ↓
[Receiver runs on background thread, max 10s]
    ↓
Read from SharedPreferences:
    - startAllowance: 70
    - startDate: <original timestamp>
    - daysElapsed: X
    ↓
Increment daysElapsed: X → X+1
    ↓
TaperCalculator.calculateAllowance(70, X+1)
    Result: max(0, 70 - (X+1))
    ↓
Read current streak from last 7 events
    ↓
Check if any SKIP in last 24 hours:
    - If no: increment streak
    - If yes: streak = 0
    ↓
Create Event:
    - timestamp: System.currentTimeMillis()
    - eventType: "TRIGGER"
    - remaining: <calculated allowance>
    - streak: <updated streak>
    - dayCount: X+1
    ↓
Launch coroutine (Dispatchers.IO):
    EventRepository.logEvent(event)
        ↓
    EventDao.insert(event)
        ↓
    Room writes to SQLite
    ↓
Update SharedPreferences:
    - daysElapsed: X+1
    - lastTriggerTime: <current timestamp>
    ↓
NotificationManager.showDailyNotification(
    allowance: <calculated>,
    streak: <updated>,
    tone: <from settings>
)
    ↓
Create notification with 3 actions:
    - SKIP button → PendingIntent(ACTION_SKIP)
    - SNOOZE button → PendingIntent(ACTION_SNOOZE)
    - LOG button → PendingIntent(ACTION_LOG)
    ↓
AlarmScheduler.scheduleNextAlarm()
    ├─→ Calculate tomorrow's 5-6 PM time
    ├─→ setExactAndAllowWhileIdle()
    └─→ Save to EncryptedSharedPreferences
    ↓
[Receiver completes within 10s]
```

### Edge Case: Alarm Fires When App is Open

```
AlarmReceiver fires
    ↓
[Same as above flow]
    ↓
Room database updates
    ↓
EventRepository Flow emits new event
    ↓
MainViewModel collects Flow
    ↓
UI updates automatically (reactive)
```

---

## 3. Skip Action Flow

### User Taps SKIP Button on Notification

```
User taps SKIP on notification
    ↓
AlarmReceiver.onReceive(ACTION_SKIP)
    ↓
Read current state from SharedPreferences:
    - startAllowance: 70
    - daysElapsed: X (unchanged!)
    ↓
TaperCalculator.calculateAllowance(70, X)
    Result: Same as yesterday's allowance
    ↓
Create Event:
    - timestamp: System.currentTimeMillis()
    - eventType: "SKIP"
    - remaining: <unchanged allowance>
    - streak: 0 (reset)
    - dayCount: X (unchanged!)
    ↓
Launch coroutine (Dispatchers.IO):
    EventRepository.logEvent(event)
    ↓
Update SharedPreferences:
    - lastSkipTime: <current timestamp>
    - streak: 0
    ↓
AlarmScheduler.scheduleNextAlarm()
    ├─→ Calculate tomorrow's 5-6 PM time
    ├─→ Use SAME allowance (X not incremented)
    └─→ Save to EncryptedSharedPreferences
    ↓
Dismiss notification
    ↓
[CRITICAL: daysElapsed NOT incremented]
```

### Key Invariant: Skip Pauses Progression

```
Before Skip:
    - daysElapsed: 5
    - allowance: max(0, 70-5) = 65

After Skip:
    - daysElapsed: 5 (UNCHANGED)
    - allowance: max(0, 70-5) = 65 (UNCHANGED)

Next Day Trigger:
    - daysElapsed: 6 (incremented from 5)
    - allowance: max(0, 70-6) = 64 (continues progression)
```

---

## 4. Snooze Action Flow

### User Taps SNOOZE Button

```
User taps SNOOZE on notification
    ↓
AlarmReceiver.onReceive(ACTION_SNOOZE)
    ↓
Show snooze time picker:
    - 15 min
    - 30 min
    - 1 hour
    ↓
User selects snooze duration (e.g., 30 min)
    ↓
Read current state from SharedPreferences:
    - startAllowance: 70
    - daysElapsed: X
    ↓
TaperCalculator.calculateAllowance(70, X)
    Result: Current allowance
    ↓
Create Event:
    - timestamp: System.currentTimeMillis()
    - eventType: "SNOOZE"
    - remaining: <current allowance>
    - streak: <unchanged>
    - dayCount: X
    ↓
Launch coroutine (Dispatchers.IO):
    EventRepository.logEvent(event)
    ↓
AlarmScheduler.cancelAlarm()
    ↓
AlarmScheduler.scheduleSnoozeAlarm(30 minutes)
    ├─→ Calculate time: now + 30 minutes
    ├─→ setExactAndAllowWhileIdle()
    └─→ Save to EncryptedSharedPreferences
    ↓
Update notification text:
    "Snoozed for 30 minutes"
    ↓
[After 30 minutes, snooze alarm fires]
    ↓
AlarmReceiver.onReceive(ACTION_SNOOZE_COMPLETE)
    ↓
Same as TRIGGER flow but:
    - Does NOT increment daysElapsed
    - Continues with tomorrow's normal schedule
```

### Key Invariant: Snooze Doesn't Affect Progression

```
5:30 PM: Alarm fires (daysElapsed: 5, allowance: 65)
5:31 PM: User snoozes for 30 min
6:01 PM: Snooze alarm fires (daysElapsed: 5, allowance: 65)

Tomorrow 5:30 PM: Normal alarm (daysElapsed: 6, allowance: 64)
```

---

## 5. Manual Log Flow

### User Taps LOG Button or Opens App

```
User taps LOG button on notification
  OR opens app and taps "Log Cigarette" button
    ↓
AlarmReceiver.onReceive(ACTION_LOG)
  OR MainActivity handles click
    ↓
Read current state from SharedPreferences:
    - startAllowance: 70
    - daysElapsed: X
    ↓
TaperCalculator.calculateAllowance(70, X)
    Result: Current allowance
    ↓
Decrement allowance in UI only (not persisted)
    Display: "65 → 64"
    ↓
Create Event:
    - timestamp: System.currentTimeMillis()
    - eventType: "LOG"
    - remaining: <current allowance - 1>
    - streak: <current>
    - dayCount: X
    ↓
Launch coroutine (Dispatchers.IO):
    EventRepository.logEvent(event)
    ↓
Update UI with animation:
    "Logged! 64 remaining today"
    ↓
[Note: Does NOT affect alarm schedule]
[Note: Does NOT increment daysElapsed]
```

---

## 6. Settings Change Flow

### User Changes Start Allowance

```
User opens Settings
    ↓
Taps "Start Allowance"
    ↓
Enters new value: 100 cigarettes
    ↓
SettingsFragment validates input:
    - Min: 1
    - Max: 365 (arbitrary reasonable limit)
    ↓
Save to SharedPreferences:
    - startAllowance: 100
    ↓
Prompt user: "Recalculate from start date?"
    ├─→ Yes: Reset daysElapsed to 0, set new startDate
    └─→ No: Keep existing daysElapsed
    ↓
MainViewModel.refreshState()
    ↓
TaperCalculator.calculateAllowance(100, daysElapsed)
    ↓
Update UI via Flow
    ↓
[Alarm schedule unchanged]
```

### User Toggles Dark Mode

```
User toggles dark mode in Settings
    ↓
Save to SharedPreferences:
    - darkMode: true/false
    ↓
AppCompatDelegate.setDefaultNightMode(
    if (darkMode) MODE_NIGHT_YES else MODE_NIGHT_NO
)
    ↓
Activity recreates
    ↓
Theme applied
```

### User Enables Backup

```
User toggles "Enable Backup" in Settings
    ↓
Check if INTERNET permission granted:
    ├─→ Not granted:
    │   ├─→ Show permission rationale dialog
    │   ├─→ Request INTERNET permission
    │   └─→ Wait for result
    └─→ Already granted: proceed
    ↓
Request Google Drive scopes:
    - DriveScopes.DRIVE_APPFOLDER
    ↓
User authorizes in Google OAuth screen
    ↓
Save to SharedPreferences:
    - backupEnabled: true
    - lastBackupTimestamp: 0
    ↓
DriveBackupManager.performIncrementalBackup()
    (see Backup Flow)
```

---

## 7. Export Flow

### User Exports Data to CSV

```
User taps "Export" in Settings
    ↓
Show export options dialog:
    - CSV format
    - JSON format
    ↓
User selects CSV
    ↓
Show plaintext warning dialog:
    "Export will create an unencrypted file in Downloads.
     Anyone with access to your device can read it.
     Continue?"
    ↓
User confirms
    ↓
EventRepository.getAllEvents()
    ↓
Collect Flow (on IO dispatcher)
    ↓
ExportManager.formatAsCsv(events)
    ↓
Generate CSV content:
    ```
    id,timestamp,eventType,remaining,streak,dayCount
    1,1698765432000,TRIGGER,70,1,0
    2,1698851832000,TRIGGER,69,2,1
    3,1698938232000,SKIP,69,0,1
    ...
    ```
    ↓
Create directory: Downloads/StepDown/
    ↓
Generate filename: stepdown_export_20251030_143022.csv
    ↓
Write file (on IO dispatcher)
    ↓
Show success dialog:
    "Exported to: /storage/emulated/0/Download/StepDown/stepdown_export_20251030_143022.csv"
    ↓
[Optional: Share intent to send file]
```

### JSON Export (Similar Flow)

```
ExportManager.formatAsJson(events)
    ↓
Generate JSON:
    ```json
    {
      "exportDate": "2025-10-30T14:30:22Z",
      "version": "1.0",
      "events": [
        {
          "id": 1,
          "timestamp": 1698765432000,
          "eventType": "TRIGGER",
          "remaining": 70,
          "streak": 1,
          "dayCount": 0
        },
        ...
      ]
    }
    ```
    ↓
Write to Downloads/StepDown/stepdown_export_20251030_143022.json
```

---

## 8. Backup Flow

### Initial Backup (First Time)

```
User enables backup (see Settings Change Flow)
    ↓
DriveBackupManager.performIncrementalBackup()
    ↓
Check INTERNET permission
    ↓
Check Google account authorization
    ↓
Read lastBackupTimestamp from SharedPreferences: 0
    ↓
EventRepository.getEventsSinceTimestamp(0)
    ↓
Get ALL events from Room
    ↓
[On IO dispatcher]
    ↓
Format events as JSON
    ↓
Drive API call:
    Files.create()
        .setParents(["appDataFolder"])
        .setFields("id")
        .execute()
    ↓
Upload JSON content to Drive appfolder
    ↓
Save to SharedPreferences:
    - lastBackupTimestamp: <current time>
    - lastBackupEventCount: <total events>
    ↓
Show success notification:
    "Backed up X events to Google Drive"
```

### Incremental Backup (Subsequent Runs)

```
WorkManager runs MaintenanceWorker (nightly)
    ↓
Check if backupEnabled in SharedPreferences
    ├─→ False: skip backup, return success
    └─→ True: proceed
    ↓
Read lastBackupTimestamp: 1698765432000
    ↓
EventRepository.getEventsSinceTimestamp(1698765432000)
    ↓
Get only NEW events
    ↓
[On IO dispatcher]
    ↓
If new events exist:
    ├─→ Format as JSON
    ├─→ Append to existing Drive file (or create new)
    ├─→ Update lastBackupTimestamp
    └─→ Log success
    ↓
If no new events:
    └─→ Log "No new events to backup", return success
    ↓
WorkManager completes (~5s typical duration)
```

---

## 9. System Event Handling

### Boot Completed

```
Device boots up
    ↓
Android broadcasts BOOT_COMPLETED
    ↓
AlarmReceiver.onReceive(BOOT_COMPLETED)
    ↓
Read from EncryptedSharedPreferences:
    - nextAlarmTime: <timestamp>
    ↓
AlarmScheduler.rescheduleAlarm()
    ↓
Calculate if nextAlarmTime is in past:
    ├─→ Past: Calculate next future 5-6 PM slot
    └─→ Future: Use saved nextAlarmTime
    ↓
setExactAndAllowWhileIdle()
    ↓
Update EncryptedSharedPreferences
    ↓
Log: "Alarm rescheduled after boot"
```

### Time Changed

```
User changes system time
    ↓
Android broadcasts TIME_CHANGED
    ↓
AlarmReceiver.onReceive(TIME_CHANGED)
    ↓
Read current alarm state
    ↓
AlarmScheduler.rescheduleAlarm()
    ↓
Recalculate next 5-6 PM based on NEW system time
    ↓
setExactAndAllowWhileIdle()
    ↓
Update EncryptedSharedPreferences
    ↓
Log: "Alarm rescheduled after time change"
```

### Timezone Changed

```
User changes timezone
    ↓
Android broadcasts TIMEZONE_CHANGED
    ↓
AlarmReceiver.onReceive(TIMEZONE_CHANGED)
    ↓
Read current alarm state
    ↓
AlarmScheduler.rescheduleAlarm()
    ↓
Recalculate next 5-6 PM in NEW timezone
    ↓
setExactAndAllowWhileIdle()
    ↓
Update EncryptedSharedPreferences
    ↓
Log: "Alarm rescheduled after timezone change"
```

---

## 10. Data State Transitions

### Allowance State Machine

```
State: ACTIVE (allowance > 0)
    ↓
Daily TRIGGER → allowance decrements
    ↓
SKIP → allowance unchanged (stays in ACTIVE)
    ↓
SNOOZE → allowance unchanged (stays in ACTIVE)
    ↓
Continues until allowance = 0
    ↓
State: TERMINAL (allowance = 0)
    ↓
Daily TRIGGER → allowance stays 0
    ↓
SKIP → allowance stays 0
    ↓
SNOOZE → allowance stays 0
    ↓
[TERMINAL state is permanent, no exit]
```

### Streak State Transitions

```
streak = 0 (initial)
    ↓
TRIGGER (no SKIP in last 24h) → streak++
    ↓
TRIGGER (no SKIP) → streak++
    ↓
TRIGGER (no SKIP) → streak++
    ↓
SKIP → streak = 0 (reset)
    ↓
TRIGGER → streak = 1 (restart)
```

### Key Invariants

**Invariant 1: Monotonic Day Count**
```
∀ events e₁, e₂ where e₂.timestamp > e₁.timestamp:
    e₂.dayCount ≥ e₁.dayCount
```

**Invariant 2: Linear Taper**
```
∀ day d:
    allowance(d) = max(0, startAllowance - d)
```

**Invariant 3: Skip Preservation**
```
If eventType = SKIP at day d:
    allowance(d) = allowance(d-1)
    dayCount(d) = dayCount(d-1)
```

**Invariant 4: Terminal State**
```
If allowance(d) = 0:
    ∀ d' > d: allowance(d') = 0
```

---

**Last Updated:** 2025-10-30
**Version:** 1.0 (MVP)
