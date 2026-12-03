package com.rommdroid.game

import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.rommdroid.data.Game
import com.rommdroid.data.GameFiles
import com.rommdroid.data.GameSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class RetroArchException(message: String) : Exception(message)

/** How RetroArch's core downloader names each core. */
val CORE_NAMES = mapOf(
    "genesis_plus_gx" to "Genesis Plus GX", "picodrive" to "PicoDrive", "fceumm" to "FCEUmm", "snes9x" to "Snes9x",
    "mupen64plus_next_gles3" to "Mupen64Plus-Next", "gambatte" to "Gambatte", "mgba" to "mGBA", "melonds" to "melonDS",
    "pcsx_rearmed" to "PCSX-ReARMed", "mednafen_pce_fast" to "Beetle PCE FAST", "mednafen_ngp" to "Beetle NeoPop",
    "mednafen_wswan" to "Beetle WonderSwan", "handy" to "Handy", "stella2014" to "Stella 2014", "citra" to "Citra",
)

/**
 * Launches the installed RetroArch app straight into a game with the right core, the way
 * front-ends such as ES-DE do. RetroArch is an approved RetroAchievements emulator, so
 * achievements earned there count; RomMDroid only hands it the game.
 *
 * The extras are the ones RetroArch reads at start-up (frontend/drivers/platform_unix.c).
 */
class RetroArchLauncher(private val context: Context, private val files: GameFiles) {

    /** Play-store 64-bit build first, then the universal and 32-bit builds. */
    private val packages = listOf("com.retroarch.aarch64", "com.retroarch", "com.retroarch.ra32")

    fun installedPackage(): String? = packages.firstOrNull { pkg ->
        runCatching { context.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)
    }

    fun isInstalled() = installedPackage() != null

    /** Which store installed RetroArch ("com.android.vending" = Google Play), if Android says. */
    fun installer(pkg: String? = installedPackage()): String? = pkg?.let {
        runCatching {
            if (Build.VERSION.SDK_INT >= 30) context.packageManager.getInstallSourceInfo(it).installingPackageName
            else @Suppress("DEPRECATION") context.packageManager.getInstallerPackageName(it)
        }.getOrNull()
    }

    /**
     * The Google Play build of RetroArch is known not to start games from other apps on many
     * devices (it shows a black screen), and lacks some cores. ES-DE recommends the retroarch.com,
     * F-Droid or Galaxy Store builds instead.
     */
    fun isPlayStoreBuild(): Boolean = installer() == "com.android.vending"

    /** RetroArch's own name for the core a system uses, as shown in its core downloader. */
    fun coreDisplayName(core: String) = CORE_NAMES[core] ?: core

    /** Shared folder RomM downloads are copied to so RetroArch can read them. */
    val exportFolder = "${Environment.DIRECTORY_DOWNLOADS}/RomMDroid"

    suspend fun launch(game: Game, options: android.os.Bundle? = null) {
        val pkg = installedPackage() ?: throw RetroArchException("RetroArch isn't installed. Get it from the Play Store or retroarch.com, then try again.")
        val core = game.platform?.core ?: throw RetroArchException("No RetroArch core is set for ${game.platform?.name ?: "this system"}.")
        val rom = romPath(game)
        closeRunningRetroArch(pkg)
        // Exactly what ES-DE sends: config file, core and game (resources/systems/android/es_systems.xml).
        val intent = Intent(Intent.ACTION_MAIN)
            .setComponent(ComponentName(pkg, "com.retroarch.browser.retroactivity.RetroActivityFuture"))
            .putExtra("CONFIGFILE", "${Environment.getExternalStorageDirectory().absolutePath}/Android/data/$pkg/files/retroarch.cfg")
            .putExtra("LIBRETRO", "/data/data/$pkg/cores/${core}_libretro_android.so")
            .putExtra("ROM", rom)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent, options)
    }

    /**
     * A RetroArch that is already running reads a new game request, then calls finish() and
     * System.exit(0) "to let the launcher restart" it (RetroActivityFuture.onNewIntent) - which
     * leaves a black screen if nothing starts it again. Close it first so it starts fresh.
     * (Same as RetroArch's own behaviour, a game left open in RetroArch is closed without saving.)
     */
    private suspend fun closeRunningRetroArch(pkg: String) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        runCatching { am.killBackgroundProcesses(pkg) }
        kotlinx.coroutines.delay(700)
    }

    /** A path RetroArch (which has "All files access") can open. */
    private suspend fun romPath(game: Game): String = withContext(Dispatchers.IO) {
        if (game.source == GameSource.LOCAL) {
            sharedStoragePath(Uri.parse(game.localUri!!))?.let { return@withContext it }
        }
        // RomM downloads (and files from other storage providers) live where RetroArch can't see them.
        val prepared = files.playableFile(game)
        exportForRetroArch(game, prepared)
    }

    /** "content://…externalstorage…/document/primary:Roms/gb/x.gb" -> "/storage/emulated/0/Roms/gb/x.gb". */
    private fun sharedStoragePath(uri: Uri): String? {
        if (uri.authority != "com.android.externalstorage.documents") return null
        val id = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return null
        val volume = id.substringBefore(':')
        val path = id.substringAfter(':', "")
        val root = if (volume.equals("primary", true)) Environment.getExternalStorageDirectory().absolutePath else "/storage/$volume"
        return "$root/$path"
    }

    /** Copies the game's file(s) once to Download/RomMDroid/<system>/<id>/ and returns the launch file's path. */
    private fun exportForRetroArch(game: Game, launchFile: File): String {
        val folder = launchFile.parentFile ?: throw RetroArchException("Game file has no folder")
        val sub = "${game.platformId}/${game.rommId ?: game.key.hashCode().toUInt()}"
        val relative = "$exportFolder/$sub/"
        val all = folder.walkTopDown().filter { it.isFile && !it.name.endsWith(".part") }.toList()
        var launchName = launchFile.name
        for (f in all) {
            val saved = copyToShared(f, relative, f.relativeTo(folder).path.replace('/', '_'))
            if (f == launchFile) launchName = saved
        }
        return "${Environment.getExternalStorageDirectory().absolutePath}/$relative$launchName"
    }

    /** Returns the name the file was saved under (Android may add " (1)" to avoid a clash). */
    private fun copyToShared(src: File, relativeDir: String, name: String): String {
        if (Build.VERSION.SDK_INT >= 29) {
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            resolver.query(
                collection, arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.SIZE),
                "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.DISPLAY_NAME}=?", arrayOf(relativeDir, name), null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    if (c.getLong(1) == src.length()) return name
                    resolver.delete(android.content.ContentUris.withAppendedId(collection, c.getLong(0)), null, null)
                }
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(collection, values) ?: throw RetroArchException("Couldn't save the game to Downloads for RetroArch.")
            resolver.openOutputStream(uri)?.use { out -> src.inputStream().use { it.copyTo(out, 256 * 1024) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            return resolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: name
        } else {
            if (context.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                throw RetroArchException("Allow RomMDroid to use storage so it can hand games to RetroArch.")
            }
            val dir = File(Environment.getExternalStorageDirectory(), relativeDir).apply { mkdirs() }
            val target = File(dir, name)
            if (target.length() != src.length()) src.copyTo(target, overwrite = true)
            return name
        }
    }
}
