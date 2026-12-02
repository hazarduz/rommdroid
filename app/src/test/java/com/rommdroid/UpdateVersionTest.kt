package com.rommdroid

import com.rommdroid.update.UpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateVersionTest {
    @Test fun comparesNumericallyNotAlphabetically() {
        assertTrue(UpdateManager.isNewer("0.10.0", "0.9.9"))
        assertTrue(UpdateManager.isNewer("v0.3.0", "0.2.1"))
        assertTrue(UpdateManager.isNewer("1.0", "0.99.99"))
        assertFalse(UpdateManager.isNewer("0.3.0", "0.3.0"))
        assertFalse(UpdateManager.isNewer("0.2.9", "0.3.0"))
        assertEquals(0, UpdateManager.compareVersions("0.3", "0.3.0"))
    }

    @Test fun ignoresSuffixesAndRejectsJunk() {
        assertEquals(listOf(0, 4, 0), UpdateManager.parseVersion("v0.4.0-beta+5"))
        assertNull(UpdateManager.parseVersion("nightly"))
        assertNull(UpdateManager.parseVersion("1.x"))
    }
}
