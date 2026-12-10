package com.rommdroid

import com.rommdroid.data.BiosChoice
import com.rommdroid.data.Game
import com.rommdroid.data.GameSource
import com.rommdroid.data.Platforms
import com.rommdroid.data.RommFirmware
import com.rommdroid.data.SettingsState
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Picking which BIOS a system or a game uses. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BiosChoiceTest {
    @get:Rule val tmp = TemporaryFolder()
    private val psx = Platforms.byId("psx")!!
    private val game = Game(key = "romm:1", title = "Crash", platformId = "psx", source = GameSource.ROMM, fileName = "crash.chd", rommId = 1)
    private fun bios(dir: File, name: String, size: Int = 524288, fill: Int = 1) = File(dir, name).apply { writeBytes(ByteArray(size) { fill.toByte() }) }

    @Test fun aGamesPickWinsOverTheSystems() {
        var s = SettingsState()
        assertNull(BiosChoice.effective(s, game))
        s = s.copy(biosChoices = mapOf("p:psx" to "scph1001.bin"))
        assertEquals("scph1001.bin", BiosChoice.effective(s, game))
        s = s.copy(biosChoices = s.biosChoices + ("g:romm:1" to "scph5502.bin"))
        assertEquals("scph5502.bin", BiosChoice.effective(s, game))
        s = s.copy(biosChoices = s.biosChoices + ("g:romm:1" to BiosChoice.AUTO))
        assertNull(BiosChoice.effective(s, game))
    }

    @Test fun listsOnlyThisSystemsBios() {
        val sys = tmp.newFolder("system")
        bios(sys, "scph1001.bin")
        bios(sys, "SCPH-70012.bin", size = 4 * 1024 * 1024) // a PS2 BIOS: wrong size
        bios(sys, "gba_bios.bin", size = 16384)
        bios(sys, "random.bin")                           // right size, not a PS1 name
        val fw = listOf(
            RommFirmware(1, 10, "scph5502.bin", 524288, null, true),
            RommFirmware(2, 11, "ps1_other_system.bin", 524288, null, true),
        )
        val plat = mapOf(10 to "psx", 11 to "ps2")
        val options = BiosChoice.options(psx, sys, fw, { plat[it.rommPlatformId] }, { false })
        assertEquals(listOf("scph1001.bin", "scph5502.bin"), options.map { it.fileName })
        assertTrue(options[0].installed)
        assertFalse(options[1].installed)
        assertEquals(1, options[1].firmware?.id)
        assertTrue(BiosChoice.options(Platforms.byId("nds")!!, sys, fw, { plat[it.rommPlatformId] }, { false }).isEmpty())
    }

    @Test fun theCoreOnlySeesThePickedBiosAndSavesComeBack() {
        val sys = tmp.newFolder("system")
        val run = File(tmp.root, "run")
        val chosen = bios(sys, "SCPH-7502 (Europe).bin", fill = 7)
        bios(sys, "scph5501.bin", fill = 1)
        bios(sys, "scph1001.bin", fill = 2)
        bios(sys, "gba_bios.bin", size = 16384)
        File(sys, "citra/sysdata").mkdirs(); File(sys, "citra/sysdata/aes_keys.txt").writeText("keys")

        BiosChoice.stage(sys, run, "psx", chosen, listOf("SCPH-7502 (Europe).bin", "scph5501.bin", "scph1001.bin"))
        // Every name PCSX ReARMed tries is the picked BIOS; other systems' files are still there.
        BiosChoice.rules.getValue("psx").names.forEach { assertArrayEquals(it, chosen.readBytes(), File(run, it).readBytes()) }
        assertEquals(16384L, File(run, "gba_bios.bin").length())
        assertEquals("keys", File(run, "citra/sysdata/aes_keys.txt").readText())

        // The core writes something; it ends up in the real folder and the launch folder is cleared.
        File(run, "pcsx-memcards").mkdirs(); File(run, "pcsx-memcards/card1.mcd").writeText("save")
        BiosChoice.restore(run, sys)
        assertEquals("save", File(sys, "pcsx-memcards/card1.mcd").readText())
        assertTrue(run.listFiles().orEmpty().isEmpty())
        // Nothing real was lost or overwritten.
        assertArrayEquals(ByteArray(524288) { 1 }, File(sys, "scph5501.bin").readBytes())
        assertArrayEquals(ByteArray(524288) { 2 }, File(sys, "scph1001.bin").readBytes())
        assertArrayEquals(ByteArray(524288) { 7 }, chosen.readBytes())
        assertEquals("keys", File(sys, "citra/sysdata/aes_keys.txt").readText())
        assertTrue(File(sys, "gba_bios.bin").exists())
    }
}
