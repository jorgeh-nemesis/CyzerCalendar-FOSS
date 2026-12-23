package com.cyzer.cyzercalendar.data.io

import android.util.Base64
import com.cyzer.cyzercalendar.data.local.entity.CalendarEntity
import com.cyzer.cyzercalendar.data.local.entity.EventEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Raised when a backup cannot be decrypted with the supplied passphrase. */
class IncorrectPassphraseException(cause: Throwable? = null) :
    Exception("Incorrect passphrase", cause)

@Serializable
data class CalendarDto(
    val id: Long,
    val name: String,
    val colorHex: Long,
    val isVisible: Boolean,
    val isDefault: Boolean,
    val reminderMinutes: Int = 10
)

@Serializable
data class EventDto(
    val title: String,
    val description: String,
    val startEpochDay: Long,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val isAllDay: Boolean,
    val spanDays: Int,
    val recurrence: String,
    val recurrenceInterval: Int,
    val recurrenceEndType: String,
    val recurrenceEndCount: Int,
    val recurrenceEndEpochDay: Long,
    val calendarId: Long,
    val energyLevel: String,
    val state: String,
    val exceptionEpochDays: String,
    val uuid: String,
    val reminderMinutes: Int = -1
)

@Serializable
data class BackupDto(
    val version: Int = 1,
    val calendars: List<CalendarDto>,
    val events: List<EventDto>
)

object EncryptedBackup {
    private const val PBKDF2_ITERATIONS = 120_000
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val HEADER_SIZE = 5 + SALT_SIZE + IV_SIZE
    private const val MAGIC = "CCBK"

    fun export(backup: BackupDto, passphrase: CharArray): String =
        Base64.encodeToString(encryptBytes(backup, passphrase), Base64.DEFAULT)

    fun import(encoded: String, passphrase: CharArray): BackupDto {
        val data = runCatching { Base64.decode(encoded, Base64.DEFAULT) }
            .getOrElse { throw IllegalArgumentException("Not a valid backup file", it) }
        return decryptBytes(data, passphrase)
    }

    /** Binary `.ccb` envelope: CCBK + version + salt + IV + AES-GCM ciphertext. */
    internal fun encryptBytes(backup: BackupDto, passphrase: CharArray): ByteArray {
        val json = Json.encodeToString(backup)
        val salt = ByteArray(SALT_SIZE).apply { SecureRandom().nextBytes(this) }
        val iv = ByteArray(IV_SIZE).apply { SecureRandom().nextBytes(this) }

        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))

        val ciphertext = cipher.doFinal(json.toByteArray(Charsets.UTF_8))

        return MAGIC.toByteArray(Charsets.UTF_8) +
                byteArrayOf(1) + // version
                salt +
                iv +
                ciphertext
    }

    internal fun decryptBytes(data: ByteArray, passphrase: CharArray): BackupDto {
        validateHeader(data)
        val salt = data.copyOfRange(5, 5 + SALT_SIZE)
        val iv = data.copyOfRange(5 + SALT_SIZE, 5 + SALT_SIZE + IV_SIZE)
        val ciphertext = data.copyOfRange(5 + SALT_SIZE + IV_SIZE, data.size)

        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))

        // GCM authentication fails with AEADBadTagException when the key (passphrase)
        // is wrong, so translate it into a dedicated, user-actionable error.
        val plaintext = try {
            cipher.doFinal(ciphertext)
        } catch (e: AEADBadTagException) {
            throw IncorrectPassphraseException(e)
        }
        val json = String(plaintext, Charsets.UTF_8)

        return try {
            Json.decodeFromString(json)
        } catch (e: Exception) {
            throw IllegalArgumentException("Corrupted backup file", e)
        }
    }

    /** Validates the magic, length and version byte before any key derivation is attempted. */
    internal fun validateHeader(data: ByteArray) {
        if (data.size < HEADER_SIZE) {
            throw IllegalArgumentException("Not a valid backup file")
        }
        val magic = String(data.copyOfRange(0, 4), Charsets.UTF_8)
        if (magic != MAGIC) throw IllegalArgumentException("Not a valid backup file")

        val version = data[4].toInt() and 0xFF
        if (version != 1) throw IllegalArgumentException("Unsupported backup version")
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase, salt, PBKDF2_ITERATIONS, 256)
        val key = factory.generateSecret(spec).encoded
        return SecretKeySpec(key, "AES")
    }
}
