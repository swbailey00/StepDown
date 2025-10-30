package com.stepdown.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stepdown.data.EventType
import com.stepdown.domain.EventRepository
import com.stepdown.domain.TaperCalculator
import com.stepdown.utils.PreferencesManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel for MainActivity.
 *
 * Manages UI state using Kotlin Flow for reactive updates.
 * All database operations run on IO dispatcher (handled by repository).
 *
 * State:
 * - Current allowance
 * - Streak
 * - Days until zero
 * - Progress percentage
 *
 * See docs/ARCHITECTURE.md#1-ui-layer for ViewModel pattern.
 * See docs/DATA_FLOW.md for how state updates flow through the system.
 */
class MainViewModel(
    private val eventRepository: EventRepository,
    private val preferencesManager: PreferencesManager
) : ViewModel() {

    // UI State
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        loadState()
    }

    /**
     * Load current state and update UI.
     */
    fun loadState() {
        viewModelScope.launch {
            val startAllowance = preferencesManager.getStartAllowance()
            val daysElapsed = preferencesManager.getDaysElapsed()

            // Calculate current allowance using TaperCalculator
            val allowance = TaperCalculator.calculateAllowance(startAllowance, daysElapsed)
            val daysUntilZero = TaperCalculator.daysUntilZero(startAllowance, daysElapsed)
            val progressPercent = if (startAllowance > 0) {
                TaperCalculator.calculateProgressPercent(startAllowance, daysElapsed)
            } else {
                0f
            }
            val isTerminal = TaperCalculator.isTerminal(startAllowance, daysElapsed)

            // Get current streak from latest event
            val streak = eventRepository.calculateCurrentStreak()

            _uiState.value = MainUiState(
                allowance = allowance,
                streak = streak,
                daysUntilZero = daysUntilZero,
                progressPercent = progressPercent,
                isTerminal = isTerminal,
                isLoading = false
            )
        }
    }

    /**
     * Log a cigarette manually.
     *
     * Creates LOG event with remaining = current allowance - 1.
     * Does NOT affect dayCount or alarm schedule.
     */
    fun logCigarette() {
        viewModelScope.launch {
            val currentState = _uiState.value
            val startAllowance = preferencesManager.getStartAllowance()
            val daysElapsed = preferencesManager.getDaysElapsed()

            // Log event
            eventRepository.logEvent(
                eventType = EventType.LOG,
                remaining = maxOf(0, currentState.allowance - 1),
                streak = currentState.streak,
                dayCount = daysElapsed
            )

            // Reload state to reflect change
            loadState()
        }
    }

    /**
     * Check if this is first run and show onboarding if needed.
     *
     * @return true if onboarding needed
     */
    fun needsOnboarding(): Boolean {
        return preferencesManager.isFirstRun() || !preferencesManager.isOnboardingComplete()
    }

    /**
     * Complete onboarding and set up initial taper.
     *
     * @param startAllowance Total cigarettes to start with (e.g., 70)
     */
    fun completeOnboarding(startAllowance: Int) {
        preferencesManager.setStartAllowance(startAllowance)
        preferencesManager.setStartDate(System.currentTimeMillis())
        preferencesManager.setDaysElapsed(0)
        preferencesManager.setOnboardingComplete()
        preferencesManager.setFirstRunComplete()

        // Reload state
        loadState()
    }

    /**
     * Reset taper and start over.
     *
     * @param newStartAllowance Optional new start allowance
     */
    fun resetTaper(newStartAllowance: Int? = null) {
        viewModelScope.launch {
            // Reset preferences
            preferencesManager.resetTaperState()

            if (newStartAllowance != null) {
                preferencesManager.setStartAllowance(newStartAllowance)
            }

            preferencesManager.setStartDate(System.currentTimeMillis())
            preferencesManager.setDaysElapsed(0)

            // Optionally clear events (ask user first in UI)
            // eventRepository.deleteAll()

            // Reload state
            loadState()
        }
    }
}

/**
 * UI state data class.
 */
data class MainUiState(
    val allowance: Int = 0,
    val streak: Int = 0,
    val daysUntilZero: Int = 0,
    val progressPercent: Float = 0f,
    val isTerminal: Boolean = false,
    val isLoading: Boolean = true
)
