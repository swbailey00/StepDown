# ADR-004: Linear Taper Never Resets

Date: 2025-10-30

## Status
Accepted

## Context

The core feature of StepDown is helping users reduce cigarette consumption through a structured taper. The application needs to define clear rules for how the daily allowance changes over time, especially in edge cases like:
- User skips a day
- User snoozes the alarm
- User manually logs cigarettes
- User reaches zero allowance

Several tapering approaches were considered:
1. **Linear taper**: Decrease by 1 per day until 0, never reset
2. **Exponential taper**: Decrease by percentage (e.g., 5% per day)
3. **Flexible taper**: User can reset or modify the taper
4. **Plateau taper**: Decrease then maintain a minimum
5. **Adaptive taper**: Adjust based on user behavior

## Decision

We will implement a **pure linear taper that never resets**, defined by the formula:

```
allowance(day) = max(0, startAllowance - daysElapsed)
```

**Key rules:**
1. **Day zero**: `allowance = startAllowance` (e.g., 70 cigarettes)
2. **Each trigger**: `daysElapsed++`, allowance decreases by 1
3. **Skip**: `daysElapsed` unchanged, allowance unchanged next day
4. **Snooze**: `daysElapsed` unchanged, allowance unchanged
5. **Manual log**: No effect on `daysElapsed` or allowance calculation
6. **Terminal state**: Once `allowance = 0`, it stays 0 forever
7. **No reset**: No user action can increase `daysElapsed` or allowance

**Immutable progression:**
```
Day 0:  allowance = 70 (start)
Day 1:  allowance = 69 (trigger)
Day 2:  allowance = 68 (trigger)
Day 3:  allowance = 68 (skip - day counter doesn't increment)
Day 4:  allowance = 67 (trigger)
...
Day 70: allowance = 0 (trigger)
Day 71: allowance = 0 (trigger - terminal state)
Forever: allowance = 0
```

**Skip behavior example:**
```
Day 5: allowance = 65, user skips
Day 6: allowance = 65 (still 65! Day counter didn't move)
Day 7: allowance = 64 (back to normal decrement)
```

This means skipping gives you "one more day at current allowance" but doesn't reset the overall progression.

## Consequences

### Positive

1. **Predictable**: Users can calculate exactly when they reach zero
   - Formula: `days_to_zero = startAllowance - daysElapsed`
   - Example: Started at 70, currently day 20 → 50 days remaining

2. **Fair**: Skip doesn't penalize (allowance unchanged) but doesn't reward (no reset)

3. **Simple implementation**: Single formula, no complex state machine

4. **Goal-oriented**: User has a clear end date for the taper

5. **No gaming**: User can't reset or extend the taper indefinitely

6. **Testable**: Pure function, easy to unit test

7. **Transparent**: User always knows their exact position in the taper

### Negative

1. **Inflexible**: User cannot extend taper if they need more time
   - *Mitigation*: User can start a new taper with different parameters after reaching zero

2. **Harsh terminal state**: Once at zero, user can't go back without starting over
   - *Mitigation*: This is by design - encourages completion

3. **Skip limits**: User can only skip so many times before reaching zero anyway
   - *Mitigation*: This is intentional behavioral design

4. **No adaptation**: Doesn't respond to user struggling or succeeding
   - *Future*: Could add adaptive mode in post-MVP

### Risks

1. **User confusion about skip**: Users might expect skip to "buy them more time"
   - *Mitigation*: Clear UI explanation: "Skip pauses for one day"
   - *Example in notification*: "Skip today - you'll have 65 again tomorrow"

2. **Frustration at terminal state**: Users at zero might feel stuck
   - *Mitigation*: Show celebration UI, offer to start new taper with lower startAllowance
   - *Positive framing*: "You've completed your taper! Ready for the next phase?"

3. **Accidental terminal state**: User didn't realize they were close to zero
   - *Mitigation*: Warning notification when <7 days remaining
   - *UI indicator*: Progress bar showing days remaining

## Alternatives Considered

### Alternative 1: Flexible Taper (User Can Reset)
**Example:** User can add more days or reset to higher allowance

**Pros:**
- More forgiving for users who struggle
- Reduces frustration
- Higher retention

**Cons:**
- Defeats purpose of structured taper
- Users might reset repeatedly, never making progress
- Complex state management
- Unclear success criteria

**Verdict:** Rejected - undermines core behavioral design

### Alternative 2: Exponential Taper
**Example:** `allowance(day) = startAllowance * (0.95^day)`

**Pros:**
- Slower reduction at start (easier)
- Mimics nicotine replacement therapy curves
- More scientifically aligned with addiction treatment

**Cons:**
- Never reaches true zero (asymptotic)
- Complex math confuses users
- Harder to predict end date
- Fractional cigarettes problematic

**Verdict:** Rejected - too complex for MVP

### Alternative 3: Plateau Taper
**Example:** Decrease to 5, maintain 5 forever

**Pros:**
- Provides maintenance phase
- Reduces fear of terminal state
- Realistic for harm reduction (vs. cessation)

**Cons:**
- Not aligned with "stepdown to zero" goal
- User might stay at plateau indefinitely
- Unclear when taper is "complete"

**Verdict:** Rejected - conflicts with product goal

### Alternative 4: Adaptive Taper
**Example:** Speed up if user succeeds, slow down if user struggles

**Pros:**
- Personalized to user behavior
- More supportive experience
- Higher success rate (potentially)

**Cons:**
- Complex algorithm to determine "struggling"
- May reward bad behavior (more skips → slower taper)
- Unpredictable end date
- Difficult to implement correctly
- Requires data science / ML expertise

**Verdict:** Rejected for MVP - could consider for v2.0

## Implementation Details

### TaperCalculator Class
```kotlin
object TaperCalculator {
    /**
     * Calculates current allowance.
     * @param startAllowance Initial cigarettes (e.g., 70)
     * @param daysElapsed Days since start (NOT calendar days)
     * @return Current allowance, minimum 0
     */
    fun calculateAllowance(startAllowance: Int, daysElapsed: Int): Int {
        require(startAllowance >= 0) { "startAllowance must be non-negative" }
        require(daysElapsed >= 0) { "daysElapsed must be non-negative" }
        return max(0, startAllowance - daysElapsed)
    }

    /**
     * Calculates days until zero allowance.
     * @return Days remaining, or 0 if already at zero
     */
    fun daysUntilZero(startAllowance: Int, daysElapsed: Int): Int {
        val remaining = calculateAllowance(startAllowance, daysElapsed)
        return max(0, remaining)
    }

    /**
     * Checks if user is in terminal state (zero forever).
     */
    fun isTerminal(startAllowance: Int, daysElapsed: Int): Boolean {
        return daysElapsed >= startAllowance
    }
}
```

### State Persistence
```kotlin
// SharedPreferences
val startAllowance = prefs.getInt("start_allowance", 70)
val startDate = prefs.getLong("start_date", System.currentTimeMillis())
val daysElapsed = prefs.getInt("days_elapsed", 0)

// On each TRIGGER event
val newDaysElapsed = daysElapsed + 1
prefs.edit()
    .putInt("days_elapsed", newDaysElapsed)
    .apply()

// On SKIP event
// Do NOT modify daysElapsed
// Next TRIGGER will use same daysElapsed, resulting in same allowance
```

### UI Indicators
```kotlin
// Progress calculation
val progressPercent = (daysElapsed.toFloat() / startAllowance.toFloat()) * 100f

// Days remaining
val daysRemaining = max(0, startAllowance - daysElapsed)

// Warning threshold
if (daysRemaining <= 7 && daysRemaining > 0) {
    showWarning("Only $daysRemaining days left in your taper")
}

// Terminal state
if (daysRemaining == 0) {
    showCelebration("You've completed your taper!")
}
```

## User Communication Strategy

### Onboarding
"StepDown helps you reduce gradually. Your allowance decreases by 1 each day until you reach zero. Skipping a day pauses your progress for one day, but your goal stays the same."

### Skip Confirmation
"Skip today? Your allowance will stay at [X] tomorrow, then continue decreasing."

### Terminal State
"Congratulations! You've reached the end of your taper. You can start a new taper with different parameters, or continue tracking manually."

### Progress Screen
```
Day 20 of your taper
Current allowance: 50
Days until zero: 50
You've reduced by 28.6%
```

## Implementation Checklist

- [x] Document decision in ADR
- [ ] Implement TaperCalculator.kt
- [ ] Write unit tests for all edge cases:
  - [ ] Normal progression
  - [ ] Terminal state (day >= startAllowance)
  - [ ] Boundary (day = startAllowance - 1)
  - [ ] Skip scenario (daysElapsed unchanged)
  - [ ] Negative inputs (should throw exception)
- [ ] Update UI to show:
  - [ ] Current allowance
  - [ ] Days remaining
  - [ ] Progress percentage
  - [ ] Warning at <7 days
  - [ ] Celebration at zero
- [ ] Document skip behavior in user help
- [ ] Add skip confirmation dialog with explanation

## Related Decisions
- ADR-001: Alarm triggers drive day counter increment
- ADR-005: Event log stores dayCount for each event

## References
- Product requirements: StepDownBuildPlan.md section 2, feature #1
- Behavioral design principles: commitment devices, structured reduction
- Tapering literature: gradual reduction for smoking cessation

---

**Reviewed by:** [Pending]
**Approved by:** [Pending]
**Implementation status:** Not started
