package com.stepdown.ui

import android.os.Bundle
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.stepdown.DependencyContainer
import com.stepdown.R
import kotlinx.coroutines.launch

/**
 * Main activity for StepDown.
 *
 * Displays:
 * - Current cigarette allowance
 * - Streak counter
 * - Days until zero
 * - Progress bar
 *
 * Actions:
 * - Log cigarette manually
 * - Navigate to settings
 *
 * Uses ViewModel + Flow for reactive UI updates.
 *
 * See docs/ARCHITECTURE.md#1-ui-layer for UI architecture.
 * See docs/DATA_FLOW.md for state flow details.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var viewModel: MainViewModel

    // Views
    private lateinit var tvAllowance: TextView
    private lateinit var tvRemainingText: TextView
    private lateinit var tvStreak: TextView
    private lateinit var tvDaysUntilZero: TextView
    private lateinit var tvProgressPercent: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var btnLogCigarette: Button
    private lateinit var btnSettings: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Initialize ViewModel
        viewModel = MainViewModel(
            eventRepository = DependencyContainer.eventRepository,
            preferencesManager = DependencyContainer.preferencesManager
        )

        // Bind views
        bindViews()

        // Set up click listeners
        setupClickListeners()

        // Collect UI state
        observeUiState()

        // Check if onboarding needed
        checkOnboarding()

        // Schedule alarm if not already scheduled
        scheduleAlarmIfNeeded()
    }

    /**
     * Bind views from layout.
     */
    private fun bindViews() {
        tvAllowance = findViewById(R.id.tvAllowance)
        tvRemainingText = findViewById(R.id.tvRemainingText)
        tvStreak = findViewById(R.id.tvStreak)
        tvDaysUntilZero = findViewById(R.id.tvDaysUntilZero)
        tvProgressPercent = findViewById(R.id.tvProgressPercent)
        progressBar = findViewById(R.id.progressBar)
        btnLogCigarette = findViewById(R.id.btnLogCigarette)
        btnSettings = findViewById(R.id.btnSettings)
    }

    /**
     * Set up click listeners.
     */
    private fun setupClickListeners() {
        btnLogCigarette.setOnClickListener {
            viewModel.logCigarette()
        }

        btnSettings.setOnClickListener {
            // TODO: Navigate to SettingsActivity (task 18)
            // startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    /**
     * Observe UI state from ViewModel.
     */
    private fun observeUiState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    updateUI(state)
                }
            }
        }
    }

    /**
     * Update UI with new state.
     */
    private fun updateUI(state: MainUiState) {
        // Allowance
        tvAllowance.text = state.allowance.toString()
        tvRemainingText.text = getString(R.string.cigarettes_remaining, state.allowance)

        // Streak
        tvStreak.text = getString(R.string.streak_counter, state.streak)

        // Days until zero
        if (state.isTerminal) {
            tvDaysUntilZero.text = getString(R.string.terminal_state_reached)
        } else {
            tvDaysUntilZero.text = getString(R.string.days_until_zero, state.daysUntilZero)
        }

        // Progress
        progressBar.progress = state.progressPercent.toInt()
        tvProgressPercent.text = "${state.progressPercent.toInt()}%"

        // Disable log button at terminal state
        btnLogCigarette.isEnabled = !state.isTerminal
    }

    /**
     * Check if onboarding is needed.
     */
    private fun checkOnboarding() {
        if (viewModel.needsOnboarding()) {
            // TODO: Show onboarding dialog/activity
            // For now, just set default start allowance
            viewModel.completeOnboarding(startAllowance = 70)
        }
    }

    /**
     * Schedule alarm if not already scheduled.
     */
    private fun scheduleAlarmIfNeeded() {
        val alarmScheduler = DependencyContainer.alarmScheduler

        if (!alarmScheduler.isAlarmScheduled()) {
            // Check permission and schedule
            if (alarmScheduler.canScheduleExactAlarms()) {
                alarmScheduler.scheduleNextAlarm()
            } else {
                // TODO: Request SCHEDULE_EXACT_ALARM permission (task 19)
                // For now, just log
                android.util.Log.w("MainActivity", "Cannot schedule exact alarms - permission needed")
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Reload state when returning to activity
        viewModel.loadState()
    }
}
