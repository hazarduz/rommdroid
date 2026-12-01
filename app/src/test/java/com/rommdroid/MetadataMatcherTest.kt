package com.rommdroid

import androidx.test.core.app.ApplicationProvider
import com.rommdroid.data.Game
import com.rommdroid.data.GameSource
import com.rommdroid.data.MetadataMatcher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.CRC32

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class MetadataMatcherTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    private fun romm(id: Int, name: String, file: String, platform: String, hashes: List<String> = emptyList()) = Game(
        key = "romm:$id", title = name, platformId = platform, source = GameSource.ROMM, fileName = file, rommId = id,
        coverUrl = "http://romm/cover/$id.png", summary = "About $name", year = 1992, genres = listOf("Action"),
        developer = "Studio $id", screenshots = listOf("http://romm/shot/$id.png"), hashes = hashes,
    )

    private fun local(file: String, platform: String, uri: String = "content://x/$file", size: Long = 1000) = Game(
        key = "local:$uri", title = file.substringBeforeLast('.'), platformId = platform, source = GameSource.LOCAL,
        localUri = uri, fileName = file, sizeBytes = size,
    )

    @Test fun normalizesNames() {
        assertEquals("pixel quest", MetadataMatcher.normalize("Pixel Quest (USA) [!].gba"))
        assertEquals("neon rally 2", MetadataMatcher.normalize("The Neon_Rally-2 (Europe) (Rev 1).md"))
    }

    @Test fun matchesByFileNameThenByTidiedName() = runBlocking {
        val r = listOf(romm(1, "Pixel Quest", "Pixel Quest (USA).gb", "gb"), romm(2, "Neon Rally", "Neon Rally (Europe).md", "md"))
        val out = MetadataMatcher(ctx).enrich(listOf(local("pixel quest (usa).gb", "gb"), local("Neon Rally (USA) [!].md", "md"), local("Unknown.md", "md")), r, useHashes = false)
        assertEquals(1, out[0].matchedRommId)
        assertEquals("http://romm/cover/1.png", out[0].coverUrl)
        assertEquals("Studio 1", out[0].developer)
        assertEquals("content://x/pixel quest (usa).gb", out[0].localUri) // still plays its own file
        assertEquals(2, out[1].matchedRommId)
        assertEquals("Neon Rally", out[1].title)
        assertNull(out[2].matchedRommId)
    }

    @Test fun doesNotMatchAcrossSystemsByName() = runBlocking {
        val out = MetadataMatcher(ctx).enrich(listOf(local("Pixel Quest.gba", "gba")), listOf(romm(1, "Pixel Quest", "Pixel Quest.gb", "gb")), useHashes = false)
        assertNull(out[0].matchedRommId)
    }

    @Test fun matchesRenamedFileByCrc() = runBlocking {
        val f = File(ctx.cacheDir, "my renamed rom.gb").apply { writeBytes(ByteArray(4096) { (it * 7).toByte() }) }
        val crc = CRC32().apply { update(f.readBytes()) }.value.let { "%08x".format(it) }
        val out = MetadataMatcher(ctx).enrich(
            listOf(local(f.name, "gb", uri = android.net.Uri.fromFile(f).toString(), size = f.length())),
            listOf(romm(9, "Lunar Courier", "Lunar Courier (Japan).gb", "gb", hashes = listOf(crc))),
            useHashes = true,
        )
        assertEquals(9, out[0].matchedRommId)
        assertEquals("Lunar Courier", out[0].title)
    }

    @Test fun removingRommRestoresPlainLocalGame() = runBlocking {
        val m = MetadataMatcher(ctx)
        val matched = m.enrich(listOf(local("Pixel Quest (USA).gb", "gb")), listOf(romm(1, "Pixel Quest", "Pixel Quest (USA).gb", "gb")), false)
        val plain = m.enrich(matched, emptyList(), false)
        assertNull(plain[0].matchedRommId)
        assertNull(plain[0].coverUrl)
        assertEquals("Pixel Quest", plain[0].title)
    }
}
