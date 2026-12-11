package com.rommdroid

import androidx.test.core.app.ApplicationProvider
import com.rommdroid.ui.LocalBios
import com.rommdroid.ui.guessBiosSystem
import com.rommdroid.update.PatchNotes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class PatchNotesTest {
    @Test fun versionsSortNumerically() {
        val sorted = listOf("0.9.2", "0.12.1", "0.3.1", "0.12.2", "0.10.0").sortedByDescending { PatchNotes.versionKey(it) }
        assertEquals(listOf("0.12.2", "0.12.1", "0.10.0", "0.9.2", "0.3.1"), sorted)
    }

    @Test fun patchNotesShipInTheApp() {
        val notes = PatchNotes.load(ApplicationProvider.getApplicationContext())
        assertTrue("bundled notes: ${notes.map { it.version }}", notes.size >= 20)
        assertEquals(notes.map { it.version }, notes.map { it.version }.sortedByDescending { PatchNotes.versionKey(it) })
        assertTrue(notes.first { it.version == "0.12.2" }.text.contains("PlayStation"))
    }

    @Test fun importedBiosIsFiledUnderItsSystem() {
        assertEquals("PlayStation", guessBiosSystem(LocalBios("scph5501.bin", 524288)))
        assertEquals("Mega-CD", guessBiosSystem(LocalBios("bios_CD_E.bin", 131072)))
        assertEquals("Nintendo DS", guessBiosSystem(LocalBios("bios7.bin", 16384)))
        assertEquals("Nintendo 3DS", guessBiosSystem(LocalBios("citra/sysdata/aes_keys.txt", 900)))
        assertEquals("Other files", guessBiosSystem(LocalBios("notes.txt", 10)))
    }
}
