package com.cyzer.cyzercalendar.data.security

/**
 * Minimal abstraction over the persisted lock state. Production is backed by
 * [LockManager]; unit tests can supply a pure in-memory fake so Settings state
 * changes are verifiable without Android/Keystore dependencies.
 */
interface LockSettingsStore {
    var lockEnabled: Boolean
    var biometricEnabled: Boolean
    val pinHash: String?

    fun setPin(pin: String)
    fun verifyPin(pin: String): Boolean
    fun disableLock()
}
