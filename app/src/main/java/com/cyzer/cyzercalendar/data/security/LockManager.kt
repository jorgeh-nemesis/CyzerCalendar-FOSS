package com.cyzer.cyzercalendar.data.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import org.mindrot.jbcrypt.BCrypt

class LockManager(context: Context) : LockSettingsStore {
    // Never let a missing/broken Android Keystore or a corrupt encrypted-prefs file crash the
    // app or the Settings screen. If the encrypted store cannot be opened we degrade to a plain
    // local preferences file (still fully offline) and log the failure.
    private val prefs: SharedPreferences = createPreferences(context.applicationContext)

    override var lockEnabled: Boolean
        get() = prefs.getBoolean("lock_enabled", false)
        set(v) = prefs.edit().putBoolean("lock_enabled", v).apply()

    /** Optional fingerprint/face unlock alongside the Master PIN. */
    override var biometricEnabled: Boolean
        get() = prefs.getBoolean("biometric_enabled", false)
        set(v) = prefs.edit().putBoolean("biometric_enabled", v).apply()

    override var pinHash: String?
        get() = prefs.getString("pin_hash", null)
        private set(v) = prefs.edit().putString("pin_hash", v).apply()

    /** Persisted failed-attempt counter (survives process death / app restart). */
    var failedAttempts: Int
        get() = prefs.getInt("failed_attempts", 0)
        private set(v) = prefs.edit().putInt("failed_attempts", v).apply()

    /** Wall-clock epoch millis until which entry is blocked, or 0 when not locked out. */
    var lockoutUntil: Long
        get() = prefs.getLong("lockout_until", 0L)
        private set(v) = prefs.edit().putLong("lockout_until", v).apply()

    override fun setPin(pin: String) {
        pinHash = BCrypt.hashpw(pin, BCrypt.gensalt(12))
        clearFailures()
    }

    override fun verifyPin(pin: String): Boolean {
        val hash = runCatching { pinHash }.getOrNull() ?: return false
        return runCatching { BCrypt.checkpw(pin, hash) }.getOrDefault(false)
    }

    fun isLockedOut(now: Long = System.currentTimeMillis()): Boolean =
        lockoutUntil > now

    fun remainingLockoutMs(now: Long = System.currentTimeMillis()): Long =
        (lockoutUntil - now).coerceAtLeast(0L)

    /**
     * Records a failed attempt. After [MAX_ATTEMPTS] failures a persisted cooldown is applied.
     * The counter is reset once the cooldown expires so the user gets a fresh set of attempts.
     */
    fun registerFailure(now: Long = System.currentTimeMillis()): Int {
        var attempts = failedAttempts + 1
        if (attempts >= MAX_ATTEMPTS) {
            lockoutUntil = now + LOCKOUT_MS
        }
        failedAttempts = attempts
        return attempts
    }

    fun clearFailures() {
        failedAttempts = 0
        lockoutUntil = 0L
    }

    /** Lazily clears an expired lockout and returns the current failed-attempt count. */
    fun refreshLockout(now: Long = System.currentTimeMillis()): Int {
        if (lockoutUntil in 1..now) {
            clearFailures()
        }
        return failedAttempts
    }

    override fun disableLock() {
        lockEnabled = false
        biometricEnabled = false
        prefs.edit().remove("pin_hash").apply()
        clearFailures()
    }

    companion object {
        const val MAX_ATTEMPTS = 5
        const val LOCKOUT_MS = 60_000L

        private const val PREFS_NAME = "cyzercalendar_lock_prefs"
        private const val FALLBACK_PREFS_NAME = "cyzercalendar_lock_prefs_fallback"

        private fun createPreferences(context: Context): SharedPreferences =
            runCatching {
                val masterKey = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
                EncryptedSharedPreferences.create(
                    PREFS_NAME,
                    masterKey,
                    context,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            }.getOrElse { throwable ->
                Log.w("LockManager", "Encrypted preferences unavailable; using local fallback", throwable)
                context.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
            }
    }
}
