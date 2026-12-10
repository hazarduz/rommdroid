package com.rommdroid

import androidx.test.core.app.ApplicationProvider
import com.rommdroid.data.GameFiles
import com.rommdroid.data.Platforms
import com.rommdroid.data.RommClient
import com.rommdroid.data.RommFirmware
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** BIOS files come straight from the RomM server into the emulator's system folder. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class RommBiosTest {
    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test fun listsAndDownloadsFirmware() = runBlocking {
        val bios = ByteArray(512 * 1024) { (it * 13).toByte() }
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("""[
            {"id":9,"platform_id":3,"file_name":"scph5501.bin","file_size_bytes":${bios.size},"md5_hash":"490f666e1afb15b7362b406ed1cea246","is_verified":true,"extra":"ignored"},
            {"id":10,"platform_id":4,"file_name":"aes_keys.txt","file_size_bytes":120,"is_verified":false}
        ]"""))
        server.enqueue(MockResponse().setBody(Buffer().write(bios)))
        server.start()
        val cfg = RommClient.Config(server.url("/").toString(), "u", "p")
        val client = RommClient(OkHttpClient())
        val list = client.firmware(cfg)
        assertEquals(2, list.size)
        val ps1 = list[0]
        assertEquals(RommFirmware(9, 3, "scph5501.bin", bios.size.toLong(), "490f666e1afb15b7362b406ed1cea246", true), ps1)
        assertEquals("/api/firmware", server.takeRequest().path)

        val files = GameFiles(app)
        val psx = Platforms.byId("psx")
        val dest = files.biosTarget(psx, ps1.fileName)
        assertFalse(files.isBiosInstalled(psx, ps1))
        client.downloadFirmware(cfg, ps1, dest)
        assertEquals("/api/firmware/9/content/scph5501.bin", server.takeRequest().path)
        assertArrayEquals(bios, dest.readBytes())
        assertEquals(File(files.systemDir, "scph5501.bin"), dest)
        assertTrue(files.isBiosInstalled(psx, ps1))
        server.shutdown()
    }

    @Test fun threeDsKeysGoToCitrasSysdata() {
        val files = GameFiles(app)
        val n3ds = Platforms.byId("3ds")
        assertEquals(File(files.systemDir, "citra/sysdata/aes_keys.txt"), files.biosTarget(n3ds, "aes_keys.txt"))
        assertEquals(File(files.systemDir, "scph1001.bin"), files.biosTarget(Platforms.byId("psx"), "scph1001.bin"))
    }

    @Test fun aWrongSizedFileIsNotTreatedAsInstalled() {
        val files = GameFiles(app)
        val fw = RommFirmware(1, 1, "gba_bios.bin", 16384, null, true)
        files.biosTarget(null, fw.fileName).apply { parentFile?.mkdirs(); writeBytes(ByteArray(10)) }
        assertFalse(files.isBiosInstalled(null, fw))
    }
}
