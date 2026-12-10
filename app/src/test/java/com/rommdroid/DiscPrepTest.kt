package com.rommdroid

import androidx.test.core.app.ApplicationProvider
import com.rommdroid.data.Game
import com.rommdroid.data.GameFiles
import com.rommdroid.data.GameSource
import com.rommdroid.data.Platforms
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** PS1 games from RomM reach the emulator as something it can open. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class DiscPrepTest {
    private val files = GameFiles(ApplicationProvider.getApplicationContext())
    private fun game(id: Int, name: String) = Game(key = "romm:$id", title = "Disc $id", platformId = "psx", source = GameSource.ROMM, fileName = name, rommId = id)
    private fun fresh(g: Game) = files.rommDir(g).apply { deleteRecursively(); mkdirs() }

    @Test fun aZipWithoutZipInItsNameIsUnpacked() = runBlocking {
        val g = game(1, "Spyro (USA)")
        val dir = fresh(g)
        ZipOutputStream(File(dir, "Spyro (USA)").outputStream()).use { z ->
            z.putNextEntry(ZipEntry("Spyro (USA).cue")); z.write("FILE \"Spyro (USA).bin\" BINARY\n  TRACK 01 MODE2/2352\n    INDEX 01 00:00:00\n".toByteArray()); z.closeEntry()
            z.putNextEntry(ZipEntry("Spyro (USA).bin")); z.write(ByteArray(2352 * 10)); z.closeEntry()
        }
        val f = files.playableFile(g)
        assertEquals("Spyro (USA).cue", f.name)
        assertTrue(File(dir, "Spyro (USA).bin").exists())
    }

    @Test fun aLoneBinGetsACueSheet() = runBlocking {
        val g = game(2, "Crash (USA).bin")
        val dir = fresh(g)
        File(dir, "Crash (USA).bin").writeBytes(ByteArray(2352 * 4))
        val f = files.playableFile(g)
        assertEquals("Crash (USA).cue", f.name)
        assertEquals("FILE \"Crash (USA).bin\" BINARY\n  TRACK 01 MODE2/2352\n    INDEX 01 00:00:00\n", f.readText())
    }

    @Test fun cueTrackNamesAreMatchedToTheRealFiles() = runBlocking {
        val g = game(3, "Tekken.zip")
        val dir = fresh(g)
        File(dir, "Tekken.cue").writeText("FILE \"TEKKEN (TRACK 1).BIN\" BINARY\r\n  TRACK 01 MODE2/2352\r\nFILE \"C:\\rips\\Tekken (Track 2).bin\" BINARY\r\n  TRACK 02 AUDIO\r\n")
        File(dir, "Tekken (Track 1).bin").writeBytes(ByteArray(2352))
        File(dir, "Tekken (Track 2).bin").writeBytes(ByteArray(2352))
        val f = files.playableFile(g)
        val text = f.readText()
        assertTrue(text, text.contains("FILE \"Tekken (Track 1).bin\" BINARY"))
        assertTrue(text, text.contains("FILE \"Tekken (Track 2).bin\" BINARY"))
    }

    @Test fun romMsStreamedZipUnpacksCompletely() = runBlocking {
        // Stored entries whose sizes follow the data, the way RomM (nginx mod_zip) streams them.
        val g = game(5, "Game (USA)").copy(sizeBytes = 2352L * 25)
        val dir = fresh(g)
        javaClass.classLoader!!.getResourceAsStream("streamed-stored.zip")!!.use { i -> File(dir, "Game (USA).zip").outputStream().use { i.copyTo(it) } }
        val f = files.playableFile(g)
        assertEquals("Game (USA).cue", f.name)
        assertEquals(2352L * 20, File(dir, "Game (USA) (Track 1).bin").length())
        assertEquals(2352L * 5, File(dir, "Game (USA) (Track 2).bin").length())
        assertEquals((0 until 2352 * 20).map { (it * 7 % 251).toByte() }, File(dir, "Game (USA) (Track 1).bin").readBytes().toList())
        assertEquals(false, files.looksDamaged(g))
    }

    @Test fun anEarlierBrokenUnpackIsSpotted() {
        val g = game(6, "Castlevania (USA)").copy(sizeBytes = 600_000_000)
        val dir = fresh(g)
        File(dir, "Castlevania (USA) (Track 1).bin").writeBytes(ByteArray(0))
        File(dir, "Castlevania (USA) (Track 1).cue").writeText("FILE \"Castlevania (USA) (Track 1).bin\" BINARY\n")
        assertTrue(files.looksDamaged(g))
        File(dir, "Castlevania (USA) (Track 1).bin").writeBytes(ByteArray(1000))
        assertTrue(files.looksDamaged(g)) // far smaller than RomM says
        assertEquals(false, files.looksDamaged(game(7, "x.gb")))
    }

    @Test fun sevenZipGetsAClearMessage() = runBlocking {
        val g = game(4, "Game.7z")
        File(fresh(g), "Game.7z").writeBytes(ByteArray(100))
        try { files.playableFile(g); fail() } catch (e: IllegalStateException) { assertTrue(e.message!!.contains(".7z")) }
    }
}
