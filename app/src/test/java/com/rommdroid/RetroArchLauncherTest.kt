package com.rommdroid

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import androidx.test.core.app.ApplicationProvider
import com.rommdroid.data.Game
import com.rommdroid.data.GameFiles
import com.rommdroid.data.GameSource
import com.rommdroid.game.RetroArchException
import com.rommdroid.game.RetroArchLauncher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class RetroArchLauncherTest {
    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    private fun installRetroArch(pkg: String) {
        val info = PackageInfo().apply {
            packageName = pkg
            applicationInfo = ApplicationInfo().apply { packageName = pkg; dataDir = "/data/user/0/$pkg"; sourceDir = "/data/app/$pkg/base.apk" }
        }
        shadowOf(app.packageManager).installPackage(info)
    }

    private val game = Game(
        key = "local:x", title = "Pixel Quest", platformId = "gb", source = GameSource.LOCAL,
        localUri = "content://com.android.externalstorage.documents/tree/primary%3ARoms/document/primary%3ARoms%2Fgb%2FPixel%20Quest.gb",
        fileName = "Pixel Quest.gb",
    )

    @Test fun launchesRetroArchWithGameAndCore() = runBlocking {
        installRetroArch("com.retroarch.aarch64")
        RetroArchLauncher(app, GameFiles(app)).launch(game)
        val intent = shadowOf(app).nextStartedActivity
        assertEquals("com.retroarch.aarch64", intent.component!!.packageName)
        assertEquals("com.retroarch.browser.retroactivity.RetroActivityFuture", intent.component!!.className)
        assertTrue(intent.getStringExtra("ROM")!!.endsWith("/Roms/gb/Pixel Quest.gb"))
        // Same three extras ES-DE sends, and nothing else.
        assertEquals("/data/data/com.retroarch.aarch64/cores/gambatte_libretro_android.so", intent.getStringExtra("LIBRETRO"))
        assertTrue(intent.getStringExtra("CONFIGFILE")!!.endsWith("/Android/data/com.retroarch.aarch64/files/retroarch.cfg"))
        assertEquals(setOf("ROM", "LIBRETRO", "CONFIGFILE"), intent.extras!!.keySet())
        // Fresh task, so a RetroArch left running never swallows the request.
        assertTrue(intent.flags and android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK != 0)
        assertTrue(intent.flags and android.content.Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test fun spotsTheGooglePlayBuild() {
        installRetroArch("com.retroarch")
        val launcher = RetroArchLauncher(app, GameFiles(app))
        shadowOf(app.packageManager).setInstallSourceInfo("com.retroarch", "com.android.vending", "com.android.vending")
        assertTrue(launcher.isPlayStoreBuild())
        shadowOf(app.packageManager).setInstallSourceInfo("com.retroarch", "org.fdroid.fdroid", "org.fdroid.fdroid")
        assertEquals(false, launcher.isPlayStoreBuild())
        assertEquals("Gambatte", launcher.coreDisplayName("gambatte"))
    }

    @Test fun prefersTheInstalledBuild() {
        installRetroArch("com.retroarch")
        assertEquals("com.retroarch", RetroArchLauncher(app, GameFiles(app)).installedPackage())
    }

    @Test(expected = RetroArchException::class) fun explainsWhenRetroArchIsMissing() = runBlocking<Unit> {
        RetroArchLauncher(app, GameFiles(app)).launch(game)
    }
}
