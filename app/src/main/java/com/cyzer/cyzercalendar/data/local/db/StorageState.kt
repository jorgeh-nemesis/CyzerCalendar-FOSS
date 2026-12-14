package com.cyzer.cyzercalendar.data.local.db

import android.content.Context
import com.cyzer.cyzercalendar.data.security.KeystoreManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/** Startup state of the encrypted database, so the UI can offer recovery instead of crashing. */
sealed interface StorageStatus {
    data object Opening : StorageStatus
    data object Ready : StorageStatus
    data class Failed(val reason: String?) : StorageStatus
}

object StorageState {
    private const val DB_NAME = "cyzercalendar.db"

    private val _status = MutableStateFlow<StorageStatus>(StorageStatus.Opening)
    val status: StateFlow<StorageStatus> = _status.asStateFlow()

    /** Attempts to open encrypted storage. Safe to call repeatedly; a successful open is sticky. */
    @Synchronized
    fun initialize(context: Context) {
        if (_status.value is StorageStatus.Ready) return
        _status.value = StorageStatus.Opening
        _status.value = try {
            CyzerCalendarDatabase.getInstance(context.applicationContext)
            StorageStatus.Ready
        } catch (t: Throwable) {
            StorageStatus.Failed(t.message ?: t.javaClass.simpleName)
        }
    }

    /** Retries opening without destroying any data (e.g. transient keystore/provider failure). */
    fun retry(context: Context) {
        CyzerCalendarDatabase.resetInstance()
        initialize(context)
    }

    /**
     * Destructive recovery: deletes the encrypted database and its passphrase, then creates a
     * fresh, empty store. Only call after the user explicitly confirms the data loss.
     */
    fun resetEncryptedStorage(context: Context) {
        CyzerCalendarDatabase.resetInstance()
        val app = context.applicationContext
        runCatching { app.deleteDatabase(DB_NAME) }
        // SQLCipher may leave journal/wal siblings behind on some devices.
        runCatching {
            app.getDatabasePath(DB_NAME).parent?.let { parent ->
                File(parent).listFiles()?.forEach { f ->
                    if (f.name.startsWith(DB_NAME)) f.delete()
                }
            }
        }
        KeystoreManager.resetPassphrase(app)
        initialize(app)
    }
}
