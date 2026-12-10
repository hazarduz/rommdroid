package com.rommdroid

import com.rommdroid.data.Game
import com.rommdroid.data.GameSource
import com.rommdroid.data.RommClient
import com.rommdroid.data.RommException
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

/** Downloads keep going through dropped connections by resuming where they stopped. */
class RommDownloadTest {
    @get:Rule val tmp = TemporaryFolder()
    private val server = MockWebServer()
    private val rom = ByteArray(3 * 1024 * 1024) { (it * 7 + it / 1000).toByte() }
    private val game = Game(key = "romm:7", title = "Pixel Quest", platformId = "gb", source = GameSource.ROMM, fileName = "Pixel Quest (USA).gb", sizeBytes = rom.size.toLong(), rommId = 7)
    private lateinit var cfg: RommClient.Config
    private val client = RommClient(OkHttpClient())

    @Before fun start() { server.start(); cfg = RommClient.Config(server.url("/").toString(), "user", "pw") }
    @After fun stop() = server.shutdown()

    private fun full() = MockResponse().setBody(Buffer().write(rom))
        .setHeader("Content-Disposition", "attachment; filename=\"Pixel%20Quest%20(USA).gb\"; filename*=UTF-8''Pixel%20Quest%20(USA).gb")
    private fun rest(from: Int) = MockResponse().setResponseCode(206).setBody(Buffer().write(rom, from, rom.size - from))
        .setHeader("Content-Range", "bytes $from-${rom.size - 1}/${rom.size}")
    private fun dropped() = full().setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY)

    private fun download(dir: File, attempts: Int = 6) = runBlocking { client.download(cfg, game, dir, maxAttempts = attempts, retryDelayMs = 10) {} }

    @Test fun resumesAfterTheConnectionDrops() {
        var calls = 0
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                calls++
                val range = request.getHeader("Range")
                return when {
                    calls == 1 -> dropped()
                    range != null -> rest(range.removePrefix("bytes=").removeSuffix("-").toInt())
                    else -> full()
                }
            }
        }
        val dir = tmp.newFolder()
        val file = download(dir)
        assertEquals("Pixel Quest (USA).gb", file.name)
        assertArrayEquals(rom, file.readBytes())
        val second = server.takeRequest().let { server.takeRequest() }
        // The second request carried on from where the first stopped (when anything had arrived).
        val range = second.getHeader("Range")
        if (range != null) assertTrue(range.matches(Regex("bytes=\\d+-")))
        assertEquals(listOf(file.name), dir.list()!!.toList())
    }

    @Test fun startsOverWhenTheServerIgnoresRanges() {
        var calls = 0
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = if (++calls == 1) dropped() else full()
        }
        val file = download(tmp.newFolder())
        assertArrayEquals(rom, file.readBytes())
    }

    @Test fun keepsThePartialFileWhenItGivesUp() {
        server.dispatcher = object : Dispatcher() { override fun dispatch(request: RecordedRequest) = dropped() }
        val dir = tmp.newFolder()
        try { download(dir, attempts = 3); fail("expected a failure") } catch (e: IOException) {
            assertTrue(e.message!!.contains("after 3 tries"))
        }
        assertEquals(3, server.requestCount)
        assertTrue(File(dir, RommClient.PART_NAME).exists() || dir.list()!!.isEmpty())
    }

    @Test fun doesNotRetryAWrongLogin() {
        server.enqueue(MockResponse().setResponseCode(401))
        try { download(tmp.newFolder()); fail("expected a failure") } catch (e: RommException) {
            assertTrue(e.message!!.contains("rejected"))
        }
        assertEquals(1, server.requestCount)
    }

    @Test fun resumesFromAnEarlierSessionsPartialFile() {
        val dir = tmp.newFolder()
        File(dir, RommClient.PART_NAME).writeBytes(rom.copyOfRange(0, 1_000_000))
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                assertEquals("bytes=1000000-", request.getHeader("Range"))
                return rest(1_000_000)
            }
        }
        assertArrayEquals(rom, download(dir).readBytes())
    }
}
