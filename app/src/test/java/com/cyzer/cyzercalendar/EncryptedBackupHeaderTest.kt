package com.cyzer.cyzercalendar

import com.cyzer.cyzercalendar.data.io.EncryptedBackup
import org.junit.Assert.fail
import org.junit.Test

class EncryptedBackupHeaderTest {

    private fun header(version: Int, magic: String = "CCBK", extraBytes: Int = 28): ByteArray =
        magic.toByteArray(Charsets.UTF_8) + byteArrayOf(version.toByte()) + ByteArray(extraBytes)

    private fun assertInvalid(block: () -> Unit) {
        try {
            block()
            fail("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // Expected.
        }
    }

    @Test
    fun validVersionOneHeaderIsAccepted() {
        EncryptedBackup.validateHeader(header(version = 1))
    }

    @Test
    fun wrongMagicIsRejected() {
        assertInvalid { EncryptedBackup.validateHeader(header(version = 1, magic = "NOPE")) }
    }

    @Test
    fun unsupportedVersionIsRejected() {
        assertInvalid { EncryptedBackup.validateHeader(header(version = 2)) }
    }

    @Test
    fun truncatedHeaderIsRejected() {
        assertInvalid { EncryptedBackup.validateHeader(header(version = 1, extraBytes = 27)) }
    }
}
