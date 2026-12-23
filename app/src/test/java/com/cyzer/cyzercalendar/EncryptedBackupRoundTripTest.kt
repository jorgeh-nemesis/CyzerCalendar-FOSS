package com.cyzer.cyzercalendar

import com.cyzer.cyzercalendar.data.io.BackupDto
import com.cyzer.cyzercalendar.data.io.CalendarDto
import com.cyzer.cyzercalendar.data.io.EncryptedBackup
import com.cyzer.cyzercalendar.data.io.EventDto
import com.cyzer.cyzercalendar.data.io.IncorrectPassphraseException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class EncryptedBackupRoundTripTest {

    private val backup = BackupDto(
        version = 1,
        calendars = listOf(
            CalendarDto(
                id = 1L,
                name = "Personal",
                colorHex = 0xFF2EFC54L,
                isVisible = true,
                isDefault = true,
                reminderMinutes = 10
            )
        ),
        events = listOf(
            EventDto(
                title = "Backup test",
                description = "Round trip",
                startEpochDay = 20_000L,
                startMinuteOfDay = 540,
                endMinuteOfDay = 600,
                isAllDay = false,
                spanDays = 1,
                recurrence = "WEEKLY",
                recurrenceInterval = 2,
                recurrenceEndType = "COUNT",
                recurrenceEndCount = 5,
                recurrenceEndEpochDay = 0L,
                calendarId = 1L,
                energyLevel = "MEDIUM",
                state = "ACTIVE",
                exceptionEpochDays = "",
                uuid = "test-uuid-1",
                reminderMinutes = -1
            )
        )
    )

    @Test
    fun roundTripRestoresPayloadAndEnvelope() {
        val bytes = EncryptedBackup.encryptBytes(backup, "correct horse".toCharArray())
        assertArrayEquals("CCBK".toByteArray(Charsets.UTF_8), bytes.copyOfRange(0, 4))
        assertEquals(1, bytes[4].toInt())
        assertEquals(backup, EncryptedBackup.decryptBytes(bytes, "correct horse".toCharArray()))
    }

    @Test
    fun wrongPassphraseIsReportedAsIncorrectPassphrase() {
        val bytes = EncryptedBackup.encryptBytes(backup, "correct horse".toCharArray())
        try {
            EncryptedBackup.decryptBytes(bytes, "wrong passphrase".toCharArray())
            fail("Expected IncorrectPassphraseException")
        } catch (_: IncorrectPassphraseException) {
            // Expected.
        }
    }

    @Test
    fun tamperedCiphertextIsRejected() {
        val bytes = EncryptedBackup.encryptBytes(backup, "correct horse".toCharArray())
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 0x01).toByte()
        try {
            EncryptedBackup.decryptBytes(bytes, "correct horse".toCharArray())
            fail("Expected IncorrectPassphraseException")
        } catch (_: IncorrectPassphraseException) {
            // Expected: GCM authentication rejects modified ciphertext.
        }
    }

    @Test
    fun unsupportedVersionIsRejectedBeforeDecryption() {
        val bytes = EncryptedBackup.encryptBytes(backup, "correct horse".toCharArray())
        bytes[4] = 2
        try {
            EncryptedBackup.decryptBytes(bytes, "correct horse".toCharArray())
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("Unsupported backup version"))
        }
    }
}
