package com.cyzer.cyzercalendar.ui.screens.lock

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cyzer.cyzercalendar.data.security.LockManager
import com.cyzer.cyzercalendar.data.security.LockManagerProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LockUiState(
    val failedAttempts: Int = 0,
    val lockedOut: Boolean = false,
    val remainingLockoutMs: Long = 0L
)

class LockViewModel(application: Application) : AndroidViewModel(application) {
    private val lockManager = LockManagerProvider.get(application)

    val isLockEnabled: Boolean get() = lockManager.lockEnabled
    val hasPin: Boolean get() = lockManager.pinHash != null

    /** Fingerprint is only meaningful when the app lock (and its PIN fallback) is enabled. */
    val isBiometricUnlockEnabled: Boolean
        get() = lockManager.lockEnabled && lockManager.biometricEnabled && lockManager.pinHash != null

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<LockUiState> = _state.asStateFlow()

    val failedAttempts: StateFlow<Int> = state.map { it.failedAttempts }
        .stateIn(viewModelScope, SharingStarted.Eagerly, _state.value.failedAttempts)

    val isLockedOut: StateFlow<Boolean> = state.map { it.lockedOut }
        .stateIn(viewModelScope, SharingStarted.Eagerly, _state.value.lockedOut)

    init {
        // Keep the countdown live while the lock screen is visible.
        viewModelScope.launch {
            while (true) {
                _state.value = readState()
                if (_state.value.lockedOut) delay(1_000) else delay(2_000)
            }
        }
    }

    fun refresh() {
        _state.value = readState()
    }

    /** Called after the system confirms a fingerprint/face, so the shared failure counter is reset. */
    fun onBiometricSuccess() {
        runCatching { lockManager.clearFailures() }
        _state.value = readState()
    }

    fun verifyPin(pin: String): Boolean {
        val current = readState()
        _state.value = current
        if (current.lockedOut) return false
        return if (lockManager.verifyPin(pin)) {
            lockManager.clearFailures()
            _state.value = readState()
            true
        } else {
            lockManager.registerFailure()
            _state.value = readState()
            false
        }
    }

    private fun readState(): LockUiState {
        val now = System.currentTimeMillis()
        lockManager.refreshLockout(now)
        val remaining = lockManager.remainingLockoutMs(now)
        return LockUiState(
            failedAttempts = lockManager.failedAttempts,
            lockedOut = remaining > 0L,
            remainingLockoutMs = remaining
        )
    }

    companion object {
        val MAX_ATTEMPTS = LockManager.MAX_ATTEMPTS
    }
}
