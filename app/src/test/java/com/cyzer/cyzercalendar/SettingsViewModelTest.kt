package com.cyzer.cyzercalendar

import com.cyzer.cyzercalendar.data.security.LockSettingsStore
import com.cyzer.cyzercalendar.ui.screens.settings.SettingsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression coverage for the Settings screen state holder. The old crash path was
 * constructing the ViewModel through the nav-entry factory; these tests pin down that
 * the ViewModel is now a plain injected class whose reads tolerate an empty/corrupt store.
 */
class SettingsViewModelTest {

    private class FakeLockStore(
        override var lockEnabled: Boolean = false,
        override var biometricEnabled: Boolean = false,
        override var pinHash: String? = null
    ) : LockSettingsStore {
        override fun setPin(pin: String) { pinHash = "hashed:$pin" }
        override fun verifyPin(pin: String): Boolean = pinHash == "hashed:$pin"
        override fun disableLock() { lockEnabled = false; biometricEnabled = false; pinHash = null }
    }

    @Test
    fun emptyStoreStartsDisabledAndUnset() {
        val vm = SettingsViewModel(FakeLockStore())
        assertFalse(vm.lockEnabled.value)
        assertFalse(vm.pinSet.value)
    }

    @Test
    fun enablingLockWithPinUpdatesBothFlows() {
        val store = FakeLockStore()
        val vm = SettingsViewModel(store)
        vm.setLock(true, "1234")
        assertTrue(vm.lockEnabled.value)
        assertTrue(vm.pinSet.value)
        assertEquals("hashed:1234", store.pinHash)
    }

    @Test
    fun disablingLockClearsPinAndState() {
        val store = FakeLockStore(lockEnabled = true, pinHash = "hashed:9999")
        val vm = SettingsViewModel(store)
        vm.disableLock()
        assertFalse(vm.lockEnabled.value)
        assertFalse(vm.pinSet.value)
        assertFalse(store.lockEnabled)
        assertEquals(null, store.pinHash)
    }

    @Test
    fun fingerprintCannotBeEnabledWithoutAnActivePin() {
        val store = FakeLockStore()
        val vm = SettingsViewModel(store)

        // No lock/PIN yet: the convenience unlock has no fallback, so it must stay off.
        vm.setBiometricEnabled(true)
        assertFalse(vm.biometricEnabled.value)
        assertFalse(store.biometricEnabled)

        // Lock enabled but still no PIN.
        store.lockEnabled = true
        vm.setBiometricEnabled(true)
        assertFalse(vm.biometricEnabled.value)
        assertFalse(store.biometricEnabled)
    }

    @Test
    fun fingerprintCanBeEnabledWhenLockAndPinAreSet() {
        val store = FakeLockStore()
        val vm = SettingsViewModel(store)
        vm.setLock(true, "1234")

        vm.setBiometricEnabled(true)
        assertTrue(vm.biometricEnabled.value)
        assertTrue(store.biometricEnabled)

        // Disabling the PIN lock must also switch the convenience unlock off.
        vm.disableLock()
        assertFalse(vm.biometricEnabled.value)
        assertFalse(store.biometricEnabled)
        assertEquals(null, store.pinHash)
    }

    @Test
    fun turningOffLockViaSetLockAlsoClearsFingerprint() {
        val store = FakeLockStore()
        val vm = SettingsViewModel(store)
        vm.setLock(true, "1234")
        vm.setBiometricEnabled(true)
        assertTrue(vm.biometricEnabled.value)

        vm.setLock(false, null)
        assertFalse(vm.lockEnabled.value)
        assertFalse(vm.biometricEnabled.value)
        assertFalse(store.biometricEnabled)
    }

    @Test
    fun corruptStoreReadsDegradeSafelyInsteadOfCrashing() {
        val throwingStore = object : LockSettingsStore {
            override var lockEnabled: Boolean
                get() = throw IllegalStateException("keystore unavailable")
                set(_) = throw IllegalStateException("keystore unavailable")
            override var biometricEnabled: Boolean
                get() = throw IllegalStateException("keystore unavailable")
                set(_) = throw IllegalStateException("keystore unavailable")
            override val pinHash: String?
                get() = throw IllegalStateException("keystore unavailable")
            override fun setPin(pin: String) = throw IllegalStateException("keystore unavailable")
            override fun verifyPin(pin: String): Boolean = throw IllegalStateException("keystore unavailable")
            override fun disableLock() = throw IllegalStateException("keystore unavailable")
        }

        // Construction must not propagate the exception.
        val vm = SettingsViewModel(throwingStore)
        assertFalse(vm.lockEnabled.value)
        assertFalse(vm.pinSet.value)
        assertFalse(vm.biometricEnabled.value)

        // Mutations must also stay contained.
        vm.setLock(true, "1234")
        assertFalse(vm.lockEnabled.value)
        assertFalse(vm.pinSet.value)
        assertFalse(vm.biometricEnabled.value)
        vm.setBiometricEnabled(true)
        assertFalse(vm.biometricEnabled.value)
        vm.disableLock()
        assertFalse(vm.lockEnabled.value)
        assertFalse(vm.biometricEnabled.value)
    }

    @Test
    fun persistedFingerprintPreferenceIsRestored() {
        val store = FakeLockStore(
            lockEnabled = true,
            biometricEnabled = true,
            pinHash = "hashed:1234"
        )
        val vm = SettingsViewModel(store)
        assertTrue(vm.lockEnabled.value)
        assertTrue(vm.pinSet.value)
        assertTrue(vm.biometricEnabled.value)
    }
}
