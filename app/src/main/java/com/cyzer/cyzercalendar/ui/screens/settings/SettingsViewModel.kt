package com.cyzer.cyzercalendar.ui.screens.settings

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.cyzer.cyzercalendar.data.security.LockManagerProvider
import com.cyzer.cyzercalendar.data.security.LockSettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Settings state holder. The lock store is injected (rather than reached through a
 * no-argument/AndroidViewModel constructor) so the screen can never fail to instantiate
 * because the nav entry has no [Application] in its creation extras, and so the
 * persistence layer can be faked in host-side unit tests.
 *
 * All reads are defensive: a corrupt/unavailable encrypted preference store must
 * degrade to "lock disabled" instead of crashing the Settings screen.
 */
class SettingsViewModel(
    private val lockStore: LockSettingsStore
) : ViewModel() {

    private val _lockEnabled = MutableStateFlow(readLockEnabled())
    val lockEnabled: StateFlow<Boolean> = _lockEnabled.asStateFlow()

    private val _pinSet = MutableStateFlow(readPinSet())
    val pinSet: StateFlow<Boolean> = _pinSet.asStateFlow()

    private val _biometricEnabled = MutableStateFlow(readBiometricEnabled())
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    fun setLock(enable: Boolean, pin: String?) {
        if (enable && pin != null) {
            runCatching { lockStore.setPin(pin) }
        }
        runCatching { lockStore.lockEnabled = enable }
        if (!enable) {
            runCatching { lockStore.biometricEnabled = false }
            _biometricEnabled.value = false
        }
        _lockEnabled.value = readLockEnabled()
        _pinSet.value = readPinSet()
        _biometricEnabled.value = readBiometricEnabled()
    }

    /**
     * Fingerprint/face unlock is a convenience fallback for the Master PIN, so it can only be
     * turned on while a PIN is actually set. Disabling it is always allowed.
     */
    fun setBiometricEnabled(enabled: Boolean) {
        val allowed = enabled && readLockEnabled() && readPinSet()
        runCatching { lockStore.biometricEnabled = allowed }
        _biometricEnabled.value = allowed
    }

    fun disableLock() {
        runCatching { lockStore.disableLock() }
        _lockEnabled.value = false
        _pinSet.value = false
        _biometricEnabled.value = false
    }

    private fun readLockEnabled(): Boolean =
        runCatching { lockStore.lockEnabled }.getOrDefault(false)

    private fun readPinSet(): Boolean =
        runCatching { lockStore.pinHash != null }.getOrDefault(false)

    private fun readBiometricEnabled(): Boolean =
        runCatching { lockStore.biometricEnabled }.getOrDefault(false)

    companion object {
        /**
         * Builds the production ViewModel at activity scope, where an Application is
         * always available. Keeping this out of the nav-entry default factory removes
         * the "Cannot create an instance of SettingsViewModel" crash path.
         */
        fun factory(application: Application): ViewModelProvider.Factory = viewModelFactory {
            initializer { SettingsViewModel(LockManagerProvider.get(application)) }
        }
    }
}
