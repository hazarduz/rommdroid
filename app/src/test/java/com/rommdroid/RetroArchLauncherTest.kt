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
        assertEquals("/data/user/0/com.retroarch.aarch64/cores/gambatte_libretro_android.so", intent.getStringExtra("LIBRETRO"))
        assertTrue(intent.getStringExtra("CONFIGFILE")!!.endsWith("/Android/data/com.retroarch.aarch64/files/retroarch.cfg"))
        assertEquals("/data/user/0/com.retroarch.aarch64", intent.getStringExtra("DATADIR"))
    }

    @Test fun prefersTheInstalledBuild() {
        installRetroArch("com.retroarch")
        assertEquals("com.retroarch", RetroArchLauncher(app, GameFiles(app)).installedPackage())
    }

    @Test(expected = RetroArchException::class) fun explainsWhenRetroArchIsMissing() = runBlocking<Unit> {
        RetroArchLauncher(app, GameFiles(app)).launch(game)
    }
}
