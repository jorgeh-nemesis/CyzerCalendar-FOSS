package com.cyzer.cyzercalendar.data.security

import android.content.Context
import android.os.Build
import android.util.Base64
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.SecureRandom

object KeystoreManager {
    private const val PASSPHRASE_PREFS = "cyzercalendar_db_passphrase"
    private const val PASSPHRASE_KEY = "db_passphrase"

    /**
     * Builds the AES256-GCM MasterKey backed by Android Keystore, preferring a
     * StrongBox-backed key (dedicated secure-element hardware) on API 28+ devices that
     * support it. Falls back to the standard TEE-backed Keystore key otherwise.
     *
     * The StrongBox attempt is gated behind an SDK check (rather than a targeted catch on
     * StrongBoxUnavailableException, which only exists from API 28) and uses a generic
     * catch, since referencing an API-28-only exception type directly can trip bytecode
     * verification on the minSdk-24 devices this app also targets.
     */
    private fun buildMasterKey(context: Context): MasterKey {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                return MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .setRequestStrongBoxBacked(true)
                    .build()
            } catch (e: Exception) {
                Log.i("KeystoreManager", "StrongBox unavailable on this device, falling back to TEE-backed Keystore", e)
            }
        }
        return MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
    }

    fun getOrCreatePassphrase(context: Context): ByteArray {
        val masterKey = buildMasterKey(context)
        val prefs = EncryptedSharedPreferences.create(
            context,
            PASSPHRASE_PREFS,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
        val existing = prefs.getString(PASSPHRASE_KEY, null)
        if (existing != null) return Base64.decode(existing, Base64.DEFAULT)

        val passphrase = ByteArray(32).also { SecureRandom().nextBytes(it) }
        prefs.edit().putString(PASSPHRASE_KEY, Base64.encodeToString(passphrase, Base64.DEFAULT)).apply()
        return passphrase
    }

    /**
     * Recovery path for unreadable encrypted storage: removes the stored passphrase so a fresh
     * one can be generated. The encrypted database file must be deleted separately by the caller
     * because it may be unreadable without the old key.
     */
    fun resetPassphrase(context: Context) {
        runCatching {
            val masterKey = buildMasterKey(context)
            val prefs = EncryptedSharedPreferences.create(
                context,
                PASSPHRASE_PREFS,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            prefs.edit().clear().apply()
        }.onFailure {
            Log.w("KeystoreManager", "Could not clear encrypted passphrase preferences", it)
        }
        // Also remove the on-disk encrypted preference file so a corrupt file cannot block reopen.
        runCatching { context.deleteSharedPreferences(PASSPHRASE_PREFS) }
    }
}
