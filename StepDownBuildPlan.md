📦 StepDown – MVP Technical Requirements
Version 1.0 – Final Scope (after clarification)

1️⃣ High‑Level Summary
StepDown is a lightweight Android app that helps adults (18+) who smoke daily to taper their cigarette consumption.
The app does not provide medical advice, track nicotine replacement, or collect PII.
Key mechanics: a linear daily allowance that never goes below 0, a scheduler that fires 5–6 pm alerts, a “skip/snooze” that only affects that day, and a simple CSV/JSON export for the user.

The MVP is aimed at a single‑developer, three‑week turnaround, targeting API 26–35.

2️⃣ Feature & Use‑Case List
#
Feature
Core Acceptance Criteria
Notes
1
Linear Taper
• Daily allowance = max(0, startAllowance – daysSinceStart).
• 0 stays 0 forever.
Start allowance defaults to startDayCount * dailyLimit (configurable via UI).
2
Daily Scheduler
• Alarm fires between 5 pm & 6 pm UTC‑local (exact).
• Uses AlarmManager.setExactAndAllowWhileIdle()
• No foreground service.
24‑h window covers wake‑sleep edges.
3
Skip / Snooze
• Skipping a day: allowance stays the same for the next day.
• Snoozing: user chooses to delay the alarm; schedule continues on the next normal cycle.
No reset of linear progression.
4
Reboot & Time Change Resilience
• Receivers for BOOT_COMPLETED, TIME_CHANGED, TIMEZONE_CHANGED.
• Re‑schedule alarm on each event.
Persists next trigger in EncryptedSharedPreferences.
5
Event Logging
• Event table (id PK, timestamp, eventType, remainingAllowance, streak, dayCount).
• Indexed on timestamp & eventType.
• Log entry for each alarm trigger, skip, snooze, and manual “log cigarette” action.
No PII.
6
Export
• User‑initiated export button → CSV + optional JSON.
• File saved to Downloads/StepDown/.
• Plain‑text, user sees warning on export screen.
No encryption on export.
7
Backup (Incremental)
• Toggle in Settings → enables Drive “appfolder” scope.
• Only pushes new Event rows since last backup.
• Requests INTERNET permission & Drive scopes after toggle.
No storage or contacts permissions.
8
Encouragement Tones
• 3 pre‑defined English tone packs (each pack contains 3–5 short phrases).
• Tone chosen via Settings (default “Friendly”).
No custom import in MVP.
9
Dark/Light Mode
• Toggle button in Settings.
• Applies static dark/light theme (no Material‑You).
No dynamic theme on API 26–35.
10
Accessibility
• All actionable UI widgets have TalkBack labels.
No RTL/RTL support required.
11
Privacy Notice
• Play‑Store listing shows short notice: “No data leaves device unless you enable backup.”
Legal compliance for indie release.
12
Export/Backup Permissions
• App declares no network permissions until user enables backup.
• Dynamic request for INTERNET and Drive scopes when toggle turned on.
Handles permission lifecycle cleanly.

3️⃣ Known Constraints & Non‑Requirements
Area
Constraint
Impact
App‑Level
No PII in DB or logs
Avoids privacy complaints & FDA wellness‑app classification.
API Target
API 26–35 (Android 8.0–12)
Allows use of setExactAndAllowWhileIdle() reliably.
Foreground Services
Not used
Keeps background‑abuse risk low.
Permissions
None until backup enabled; dynamic request for INTERNET + Drive scopes
Keeps install‑time permission count at 0.
Persistence
Room database for events (unencrypted) + EncryptedSharedPreferences for alarm state
Fast boot; no DataStore needed for scheduler.
Localization
English only
Future i18n is planned but not part of MVP.
Network
Only for optional Drive backup
No GET_ACCOUNTS or storage permission needed.
Battery
Scheduler pauses in extreme battery saver until boot or charge
No heavy background service.
Testing
Manual first, 2–3 Espresso tests for skip/snooze, no automated Doze/reboot tests initially
Regression plan defined.
Legal
Privacy policy included in Play‑Store listing only; no third‑party analytics.
Low‑risk indie release.

4️⃣ Input / Output (Data Flow)
Step
Input
Process
Output
App launch / Settings
User sets startAllowance (default 14 days * 5 cigarettes/day).
Store in SharedPreferences (plain, because not sensitive).
Updated UI shows current allowance and streak.
Alarm Trigger
System AlarmManager fires at 5‑6 pm.
AlarmReceiver receives broadcast → logs trigger (no heavy work).
NotificationHandler posts a single‑action notification (“Smoke in X min”).
Skip
User taps “Skip” button on notification.
Scheduler reschedules next day alarm unchanged.
Log entry: eventType = SKIP, allowance unchanged.
Snooze
User taps “Snooze” → chooses 15‑30 min delay.
New PendingIntent created; schedule for next normal cycle.
Log entry: eventType = SNOOZE, allowance same for next day.
Export
User selects “Export” → chooses CSV or JSON.
Read all Event rows; format to CSV/JSON; write to internal Downloads/StepDown/.
Plaintext file appears in Downloads; warning shown.
Backup
User toggles “Enable Backup”.
Dynamically request INTERNET + Drive scopes; push new Event rows via Drive “appfolder” API.
Incremental sync only; local DB remains unchanged.

5️⃣ Data Model (Room)
sql

Collapse
Save
Copy
1
2
3
4
5
6
7
8
9
10
⌄
TABLE Event (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    timestamp   INTEGER NOT NULL,          -- epoch ms
    eventType   TEXT NOT NULL,             -- TRIGGER, SKIP, SNOOZE, LOG
    remaining   INTEGER NOT NULL,          -- remaining allowance after this event
    streak      INTEGER NOT NULL,          -- consecutive days not skipping
    dayCount    INTEGER NOT NULL,          -- days since start
    INDEX idx_timestamp (timestamp),
    INDEX idx_eventType (eventType)
);
No PII fields are present.

6️⃣ Dependencies & Integrations
Library / API
Version
Reason
AndroidX AppCompat
1.7+
UI components
AndroidX Room
2.5+
Persistent event log
AndroidX DataStore (preferences‑data‑store)
1.0+
For optional settings (e.g., dark/light toggle)
Google Drive SDK (app‑folder scope)
v3
Incremental backup when toggle enabled
Jetpack WorkManager
2.7+
Nightly maintenance task (≈5 s)
EncryptedSharedPreferences (Jetpack Security)
1.1+
Store next trigger timestamp securely
Kotlin Coroutines
1.6+
Async DB writes, UI thread safety
Kotlin Flow
1.6+
For UI reactive state (e.g., current allowance)

7️⃣ Anti‑Requirements (Things we will NOT implement)
Category
Detail
Background Services
No long‑running background services or foreground services.
Battery‑Saver Pauses
Scheduler will not attempt to resume alarms while in “extreme battery saver”; it will simply wait until the next boot/charge.
Custom Tone Import
No import functionality; tone packs are baked into the app.
Multi‑Locale / RTL
MVP is English‑only; RTL support deferred.
Quick Settings Tile / Widget
These are optional “nice‑to‑have” items, not part of MVP.
Confetti Animation / Sarcasm Effects
Optional animations excluded for now.

8️⃣ Must‑Have (MVP) vs. Nice‑to‑Have (Post‑MVP)
Priority
Feature
Must‑Have
1. Linear Taper logic
2. Exact 5–6 pm alarm via AlarmManager
3. Skip/snooze without resetting taper
4. Reboot & time‑change resilience
5. EncryptedSharedPreferences persistence
6. Event logging to Room (with indexes)
7. CSV/JSON export (user‑initiated)
8. Incremental Drive backup (optional toggle)
9. Static dark/light theme toggle
10. TalkBack labels for all UI
Nice‑to‑Have
• “Next smoke in X min” widget
• Quick‑settings tile “Log cigarette”
• Sarcastic confetti animation for streaks
• Dynamic Material‑You dark‑mode
• Custom tone import (future)

9️⃣ QA & Release Checklist
Item
Test Strategy
Pass Criteria
Alarm Accuracy
Manual check on Pixel 5/6 + Espresso “fast‑forward 24 h” simulation
Alarm fires between 5–6 pm; UI shows correct remaining allowance.
Skip / Snooze Logic
Espresso integration test for double skip, snooze + skip combos
DaysSinceStart does not reset; next day allowance unchanged.
Reboot Resilience
Manual reboot + change system time + timezone change
Alarm reschedules correctly, no duplicate events.
Export Security
Verify file created in Downloads, contains correct CSV/JSON, plaintext
No encryption on file, warning shown.
Backup Toggle
Enable backup, login, check Drive “appfolder” contains incremental entries
Only new events are synced.
Battery Saver Pause
Simulate power‑saving mode (via adb shell dumpsys battery set AC 0)
Alarm pauses until charge or reboot.
Crash & Crash‑free
Run on emulator + real device for 2 weeks in CI
No ANRs; Crashlytics (if enabled) shows 0 reports.

🔧 Implementation Notes
Area
Guidance
Coroutines
All Room operations should be dispatched on Dispatchers.IO; UI state updates via Flow on Main.
PendingIntent
Use PendingIntent.FLAG_UPDATE_CURRENT to avoid duplicate intents.
Day‑Count Persistence
Store daysSinceStart in a plain SharedPreferences key; increment on each trigger.
Notification Actions
“SKIP”, “SNOOZE”, “LOG” actions map to broadcast intents handled in AlarmReceiver.
Dark Theme
Use AppCompatDelegate.setDefaultNightMode() with MODE_NIGHT_YES/NO.
Settings
Simple PreferenceFragmentCompat for toggle switches & theme.

📌 Legal & Compliance
No analytics SDKs (e.g., Google Analytics) included.
No user data collection beyond local event log.
Play‑Store listing includes a concise privacy statement.
Goal: Deliver a lightweight, privacy‑safe Android app that reliably reminds users of their smoking schedule, logs events, and allows optional Drive backup—all while maintaining a clean install‑time permission profile. Subsequent releases can roll out the nice‑to‑have items.