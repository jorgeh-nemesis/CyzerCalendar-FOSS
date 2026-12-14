package com.cyzer.cyzercalendar

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cyzer.cyzercalendar.data.security.LockManager
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LockManagerTest {

    private lateinit var lockManager: LockManager

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        lockManager = LockManager(context)
        lockManager.disableLock()
    }

    @Test
    fun testVerifyPin() {
        lockManager.setPin("1234")
        assertTrue(lockManager.verifyPin("1234"))
        assertFalse(lockManager.verifyPin("0000"))
    }

    @Test
    fun testDisableLockClearsHash() {
        lockManager.setPin("1234")
        assertNotNull(lockManager.pinHash)
        lockManager.disableLock()
        assertNull(lockManager.pinHash)
        assertFalse(lockManager.lockEnabled)
    }
}
