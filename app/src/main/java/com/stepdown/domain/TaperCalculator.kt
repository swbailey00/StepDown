package com.stepdown.domain

import kotlin.math.max

/**
 * TaperCalculator implements the core linear taper logic for StepDown.
 *
 * Formula: allowance(day) = max(0, startAllowance - daysElapsed)
 *
 * Key Principles (see ADR-004):
 * 1. Linear progression: Decreases by 1 each day
 * 2. Never resets: Skip/snooze don't change daysElapsed
 * 3. Terminal state: Once 0, stays 0 forever
 * 4. Monotonic: daysElapsed never decreases
 *
 * Examples:
 * ```
 * startAllowance = 70 (14 days * 5 cigarettes/day)
 *
 * Day 0:  allowance = 70
 * Day 1:  allowance = 69
 * Day 5:  allowance = 65
 * Day 5:  SKIP (dayCount unchanged)
 * Day 6:  allowance = 65 (same as yesterday!)
 * Day 7:  allowance = 64 (continues decrement)
 * Day 70: allowance = 0  (terminal state)
 * Day 71: allowance = 0  (stays at 0 forever)
 * ```
 *
 * See docs/ARCHITECTURE.md#2-domain-layer for business logic architecture.
 * See docs/DATA_FLOW.md#10-data-state-transitions for state machine.
 * See ADR-004 for why taper never resets.
 */
object TaperCalculator {

    /**
     * Calculate current allowance based on linear taper.
     *
     * Formula: max(0, startAllowance - daysElapsed)
     *
     * @param startAllowance Initial cigarettes (e.g., 70)
     * @param daysElapsed Days since start (NOT calendar days)
     * @return Current allowance, minimum 0
     * @throws IllegalArgumentException if startAllowance or daysElapsed is negative
     *
     * Usage:
     * ```
     * val allowance = TaperCalculator.calculateAllowance(70, 5)
     * // Returns 65
     * ```
     *
     * Edge cases:
     * - calculateAllowance(70, 0) = 70   (start)
     * - calculateAllowance(70, 70) = 0   (terminal)
     * - calculateAllowance(70, 100) = 0  (beyond terminal)
     * - calculateAllowance(0, 0) = 0     (already at zero)
     */
    fun calculateAllowance(startAllowance: Int, daysElapsed: Int): Int {
        require(startAllowance >= 0) {
            "startAllowance must be non-negative, got: $startAllowance"
        }
        require(daysElapsed >= 0) {
            "daysElapsed must be non-negative, got: $daysElapsed"
        }

        return max(0, startAllowance - daysElapsed)
    }

    /**
     * Calculate days remaining until zero allowance.
     *
     * @param startAllowance Initial cigarettes
     * @param daysElapsed Days since start
     * @return Days until allowance reaches 0, or 0 if already at zero
     * @throws IllegalArgumentException if startAllowance or daysElapsed is negative
     *
     * Usage:
     * ```
     * val daysLeft = TaperCalculator.daysUntilZero(70, 20)
     * // Returns 50
     * ```
     *
     * Edge cases:
     * - daysUntilZero(70, 0) = 70   (all days remaining)
     * - daysUntilZero(70, 69) = 1   (last day)
     * - daysUntilZero(70, 70) = 0   (at terminal)
     * - daysUntilZero(70, 100) = 0  (past terminal)
     */
    fun daysUntilZero(startAllowance: Int, daysElapsed: Int): Int {
        val remaining = calculateAllowance(startAllowance, daysElapsed)
        return remaining
    }

    /**
     * Check if user is in terminal state (zero allowance forever).
     *
     * Terminal state is reached when daysElapsed >= startAllowance.
     * Once reached, allowance stays at 0 permanently.
     *
     * @param startAllowance Initial cigarettes
     * @param daysElapsed Days since start
     * @return true if in terminal state (allowance = 0 forever)
     * @throws IllegalArgumentException if startAllowance or daysElapsed is negative
     *
     * Usage:
     * ```
     * if (TaperCalculator.isTerminal(70, 70)) {
     *     showCelebration("You've completed your taper!")
     * }
     * ```
     *
     * Edge cases:
     * - isTerminal(70, 69) = false  (one day left)
     * - isTerminal(70, 70) = true   (reached zero)
     * - isTerminal(70, 100) = true  (past zero)
     * - isTerminal(0, 0) = true     (started at zero)
     */
    fun isTerminal(startAllowance: Int, daysElapsed: Int): Boolean {
        require(startAllowance >= 0) {
            "startAllowance must be non-negative, got: $startAllowance"
        }
        require(daysElapsed >= 0) {
            "daysElapsed must be non-negative, got: $daysElapsed"
        }

        return daysElapsed >= startAllowance
    }

    /**
     * Calculate progress percentage (0-100).
     *
     * Useful for progress bars and UI indicators.
     *
     * @param startAllowance Initial cigarettes
     * @param daysElapsed Days since start
     * @return Progress percentage (0.0 to 100.0)
     * @throws IllegalArgumentException if startAllowance or daysElapsed is negative
     * @throws IllegalArgumentException if startAllowance is 0 (division by zero)
     *
     * Usage:
     * ```
     * val progress = TaperCalculator.calculateProgressPercent(70, 35)
     * // Returns 50.0 (halfway through)
     *
     * progressBar.progress = progress.toInt()
     * ```
     *
     * Edge cases:
     * - calculateProgressPercent(70, 0) = 0.0     (start)
     * - calculateProgressPercent(70, 35) = 50.0   (halfway)
     * - calculateProgressPercent(70, 70) = 100.0  (terminal)
     * - calculateProgressPercent(70, 100) = 100.0 (capped at 100%)
     */
    fun calculateProgressPercent(startAllowance: Int, daysElapsed: Int): Float {
        require(startAllowance >= 0) {
            "startAllowance must be non-negative, got: $startAllowance"
        }
        require(daysElapsed >= 0) {
            "daysElapsed must be non-negative, got: $daysElapsed"
        }
        require(startAllowance > 0) {
            "startAllowance must be positive to calculate percentage, got: $startAllowance"
        }

        val progress = (daysElapsed.toFloat() / startAllowance.toFloat()) * 100f
        return progress.coerceIn(0f, 100f)
    }

    /**
     * Calculate streak after an event.
     *
     * Streak is consecutive days without skipping.
     * - TRIGGER: increment streak (if no skip in last 24h)
     * - SKIP: reset streak to 0
     * - SNOOZE: no effect on streak
     * - LOG: no effect on streak
     *
     * @param currentStreak Current streak value
     * @param wasSkip Whether this event is a SKIP
     * @return New streak value
     *
     * Usage:
     * ```
     * val newStreak = TaperCalculator.calculateStreak(5, wasSkip = false)
     * // Returns 6 (streak incremented)
     *
     * val resetStreak = TaperCalculator.calculateStreak(5, wasSkip = true)
     * // Returns 0 (streak reset)
     * ```
     */
    fun calculateStreak(currentStreak: Int, wasSkip: Boolean): Int {
        return if (wasSkip) {
            0
        } else {
            currentStreak + 1
        }
    }

    /**
     * Validate taper parameters.
     *
     * Ensures startAllowance and daysElapsed are valid before calculations.
     *
     * @param startAllowance Initial cigarettes
     * @param daysElapsed Days since start
     * @return true if parameters are valid
     *
     * Usage:
     * ```
     * if (TaperCalculator.isValidParameters(startAllowance, daysElapsed)) {
     *     val allowance = TaperCalculator.calculateAllowance(startAllowance, daysElapsed)
     * }
     * ```
     */
    fun isValidParameters(startAllowance: Int, daysElapsed: Int): Boolean {
        return startAllowance >= 0 && daysElapsed >= 0
    }

    /**
     * Calculate expected end date.
     *
     * Given start timestamp and startAllowance, calculate when user reaches zero.
     *
     * @param startTimestamp Start date in epoch milliseconds
     * @param startAllowance Initial cigarettes
     * @return End date in epoch milliseconds
     *
     * Usage:
     * ```
     * val startDate = 1698765432000L  // Some date
     * val endDate = TaperCalculator.calculateEndDate(startDate, 70)
     * // Returns startDate + (70 days in milliseconds)
     * ```
     */
    fun calculateEndDate(startTimestamp: Long, startAllowance: Int): Long {
        require(startAllowance >= 0) {
            "startAllowance must be non-negative, got: $startAllowance"
        }

        val daysInMillis = startAllowance.toLong() * 24L * 60L * 60L * 1000L
        return startTimestamp + daysInMillis
    }

    /**
     * Calculate days elapsed from start timestamp.
     *
     * Converts calendar days to daysElapsed for taper calculation.
     *
     * @param startTimestamp Start date in epoch milliseconds
     * @param currentTimestamp Current date in epoch milliseconds
     * @return Days elapsed (always >= 0)
     *
     * Usage:
     * ```
     * val startDate = 1698765432000L
     * val now = System.currentTimeMillis()
     * val daysElapsed = TaperCalculator.calculateDaysElapsed(startDate, now)
     * ```
     */
    fun calculateDaysElapsed(startTimestamp: Long, currentTimestamp: Long): Int {
        require(currentTimestamp >= startTimestamp) {
            "currentTimestamp must be >= startTimestamp"
        }

        val diffMillis = currentTimestamp - startTimestamp
        val days = (diffMillis / (24L * 60L * 60L * 1000L)).toInt()
        return max(0, days)
    }
}
