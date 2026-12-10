package com.rommdroid

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.rommdroid.data.Platforms
import com.rommdroid.data.RommClient
import com.rommdroid.data.RommPlatforms
import com.rommdroid.game.ExternalEmulators
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class AllSystemsTest {
    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test fun everyRommSystemComesThrough() = runBlocking {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("""[
            {"id":1,"slug":"ngc","fs_slug":"gc","name":"Nintendo GameCube","rom_count":12},
            {"id":2,"slug":"ps2","fs_slug":"ps2","name":"PlayStation 2","rom_count":30},
            {"id":3,"slug":"ps3","fs_slug":"ps3","name":"PlayStation 3","rom_count":4},
            {"id":4,"slug":"atari7800","fs_slug":"atari7800","name":"Atari 7800","family_name":"Atari","first_release_year":1986,"category":"Console","generation":3,"rom_count":7},
            {"id":5,"slug":"empty","fs_slug":"empty","name":"Nothing here","rom_count":0}
        ]"""))
        server.start()
        val list = RommClient(OkHttpClient()).platforms(RommClient.Config(server.url("/").toString(), "u", "p"))
        server.shutdown()
        assertEquals(listOf("gc", "ps2", "ps3"), list.take(3).map { it.platform!!.id })
        val atari = list[3].platform!!
        assertTrue(atari.fromRomm)
        assertEquals("Atari 7800", atari.name)
        assertEquals("Atari", atari.maker)
        assertEquals(1986, atari.year)
        assertEquals(4, list.size) // systems with no games are skipped
    }

    @Test fun addedSystemsCanBeFoundById() {
        val p = RommPlatforms.create("vectrex", "vectrex", "Vectrex", "GCE", 1982, "Console", 2)
        Platforms.register(listOf(p))
        assertEquals(p, Platforms.byId(p.id))
        assertEquals(p, Platforms.byAlias("vectrex"))
        assertTrue(Platforms.all.contains(p))
        assertEquals("A7800", RommPlatforms.shortName("Atari 7800"))
        assertEquals("NGC", RommPlatforms.shortName("Neo Geo CD"))
    }

    private fun install(pkg: String) = shadowOf(app.packageManager).installPackage(PackageInfo().apply {
        packageName = pkg; applicationInfo = ApplicationInfo().apply { packageName = pkg }
    })

    @Test fun gameCubeOpensInDolphinTheWayEsDeDoes() {
        install("org.dolphinemu.dolphinemu")
        val gc = Platforms.byId("gc")!!
        val uri = Uri.parse("content://com.rommdroid.files/roms/gc/1/Game.rvz")
        val activity = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        ExternalEmulators.launch(activity, gc, uri, null)
        val started = shadowOf(activity).nextStartedActivity
        assertEquals("org.dolphinemu.dolphinemu/org.dolphinemu.dolphinemu.ui.main.TvMainActivity", started.component!!.flattenToString())
        assertEquals(Intent.ACTION_MAIN, started.action)
        assertTrue(started.hasCategory("android.intent.category.LEANBACK_LAUNCHER"))
        assertEquals(uri.toString(), started.getStringExtra("AutoStartFile"))
        assertEquals(uri, started.clipData!!.getItemAt(0).uri)
        assertTrue(started.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test fun pspGetsTheFileAsData() {
        install("org.ppsspp.ppsspp")
        val (app2, component) = ExternalEmulators.installed(app, Platforms.byId("psp")!!)!!
        val i = ExternalEmulators.intent(app2, component, Uri.parse("content://x/game.iso"))
        assertEquals(Uri.parse("content://x/game.iso"), i.data)
        assertEquals("org.ppsspp.ppsspp.PpssppActivity", i.component!!.className)
    }

    @Test fun saysWhichEmulatorToInstall() {
        val activity = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val e = runCatching { ExternalEmulators.launch(activity, Platforms.byId("ps2")!!, Uri.parse("content://x/g.iso"), null) }.exceptionOrNull()
        assertNotNull(e)
        assertTrue(e!!.message!!, e.message!!.contains("NetherSX2"))
    }
}
