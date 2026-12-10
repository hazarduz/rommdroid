package com.rommdroid.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipInputStream

/** Turns a library entry into a real file path that a libretro core can open. */
class GameFiles(private val context: Context) {

    val downloadsRoot: File get() = File(context.getExternalFilesDir(null) ?: context.filesDir, "roms")
    private val playCache = File(context.cacheDir, "play")
    val systemDir: File get() = File(context.filesDir, "system").apply { mkdirs() }
    /** System folder built for one launch when a BIOS was picked (see [BiosChoice]). */
    val runSystemDir: File get() = File(context.filesDir, "system-run")
    val savesDir: File get() = File(context.filesDir, "saves").apply { mkdirs() }
    val statesDir: File get() = File(context.filesDir, "states").apply { mkdirs() }

    fun rommDir(game: Game) = File(downloadsRoot, "${game.platformId}/${game.rommId}")

    fun isDownloaded(game: Game): Boolean =
        game.source == GameSource.ROMM && rommDir(game).listFiles()?.any { !it.name.endsWith(".part") } == true

    /** How much of a stopped download is already on the device (0..1), or null when none. */
    fun partialFraction(game: Game): Float? {
        if (game.source != GameSource.ROMM) return null
        val part = File(rommDir(game), RommClient.PART_NAME)
        if (!part.exists() || part.length() == 0L) return null
        return if (game.sizeBytes > 0) (part.length().toFloat() / game.sizeBytes).coerceIn(0f, 0.99f) else 0f
    }

    fun downloadedSize(game: Game): Long = rommDir(game).walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun deleteDownload(game: Game) { rommDir(game).deleteRecursively() }

    /** Returns the file to hand to the core, preparing it if needed. */
    suspend fun playableFile(game: Game): File = withContext(Dispatchers.IO) {
        when (game.source) {
            GameSource.ROMM -> {
                val dir = rommDir(game)
                val files = dir.listFiles()?.filter { !it.name.endsWith(".part") }.orEmpty()
                val zip = files.firstOrNull { it.extension.equals("zip", true) }
                if (zip != null) {
                    val stamp = dir.lastModified()
                    unzip(zip, dir)
                    zip.delete()
                    dir.setLastModified(stamp)
                }
                pickLaunchFile(dir, game.platform) ?: throw IllegalStateException("No playable file found in download")
            }
            GameSource.LOCAL -> copyLocal(game)
        }
    }

    private fun copyLocal(game: Game): File {
        val uri = Uri.parse(game.localUri!!)
        val dir = File(playCache, game.key.hashCode().toUInt().toString(16)).apply { mkdirs() }
        val ext = game.fileName.substringAfterLast('.', "").lowercase()
        val target = File(dir, game.fileName)
        if (!(target.exists() && (game.sizeBytes <= 0 || target.length() == game.sizeBytes))) {
            copyUri(uri, target)
        }
        if (ext == "zip") {
            val out = File(dir, "x").apply { mkdirs() }
            if (out.listFiles().isNullOrEmpty()) unzip(target, out)
            return pickLaunchFile(out, game.platform) ?: throw IllegalStateException("Nothing playable inside the zip")
        }
        if (ext in setOf("cue", "m3u", "ccd", "gdi")) copySiblings(uri, target, dir)
        trimCache(keep = dir)
        return target
    }

    /** Copies the track files a cue sheet / playlist refers to from the same folder. */
    private fun copySiblings(docUri: Uri, sheet: File, dir: File) {
        val referenced = referencedNames(sheet)
        if (referenced.isEmpty()) return
        val docId = DocumentsContract.getDocumentId(docUri)
        val parentId = docId.substringBeforeLast('/', "")
        if (parentId.isEmpty()) return
        val tree = docUri
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        val wanted = referenced.map { it.lowercase() }.toMutableSet()
        context.contentResolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_SIZE),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(1) ?: continue
                if (name.lowercase() !in wanted) continue
                val f = File(dir, name)
                if (!f.exists() || f.length() != c.getLong(2)) copyUri(DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)), f)
                if (name.endsWith(".cue", true)) wanted += referencedNames(f).map { it.lowercase() }
            }
        }
    }

    private fun referencedNames(sheet: File): List<String> {
        val text = runCatching { sheet.readText() }.getOrDefault("")
        return if (sheet.extension.equals("m3u", true)) {
            text.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        } else {
            Regex("FILE\\s+\"?([^\"\\n]+?)\"?\\s+\\w+\\s*$", RegexOption.MULTILINE).findAll(text).map { it.groupValues[1].trim() }.toList()
        }
    }

    private fun copyUri(uri: Uri, target: File) {
        val tmp = File(target.parentFile, target.name + ".part")
        context.contentResolver.openInputStream(uri)!!.use { input -> tmp.outputStream().use { input.copyTo(it, 256 * 1024) } }
        tmp.renameTo(target)
    }

    private fun unzip(zip: File, outDir: File) {
        ZipInputStream(zip.inputStream().buffered()).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                val f = File(outDir, e.name)
                if (!f.canonicalPath.startsWith(outDir.canonicalPath)) throw SecurityException("Bad zip entry")
                if (e.isDirectory) f.mkdirs() else { f.parentFile?.mkdirs(); f.outputStream().use { zis.copyTo(it) } }
                e = zis.nextEntry
            }
        }
    }

    private fun pickLaunchFile(dir: File, platform: Platform?): File? {
        val files = dir.walkTopDown().filter { it.isFile && !it.name.endsWith(".part") }.toList()
        val order = listOf("m3u", "cue", "ccd", "chd", "pbp", "iso")
        order.forEach { ext -> files.firstOrNull { it.extension.equals(ext, true) }?.let { return it } }
        platform?.extensions?.let { exts -> files.filter { it.extension.lowercase() in exts }.maxByOrNull { it.length() }?.let { return it } }
        return files.filter { !it.extension.equals("zip", true) }.maxByOrNull { it.length() }
    }

    /** Keep the copy cache for local games under ~4 GB. */
    private fun trimCache(keep: File) {
        val dirs = playCache.listFiles()?.filter { it.isDirectory && it != keep }?.sortedBy { it.lastModified() } ?: return
        var total = dirs.sumOf { d -> d.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
        for (d in dirs) {
            if (total < 4L * 1024 * 1024 * 1024) break
            total -= d.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            d.deleteRecursively()
        }
        keep.setLastModified(System.currentTimeMillis())
    }

    /**
     * Where a BIOS / firmware file goes so the built-in cores find it: the BIOS folder, except the
     * 3DS (Citra) system files, which live in citra/sysdata/.
     */
    fun biosTarget(platform: Platform?, fileName: String): File {
        val citraSysdata = setOf("aes_keys.txt", "seeddb.bin", "secret_sectors.bin", "boot9.bin", "boot11.bin", "sector0x96.bin", "otp.bin", "movable.sed")
        return if (platform?.core == "citra" && fileName.lowercase() in citraSysdata) File(systemDir, "citra/sysdata/$fileName")
        else File(systemDir, fileName)
    }

    fun isBiosInstalled(platform: Platform?, fw: RommFirmware): Boolean =
        biosTarget(platform, fw.fileName).let { it.exists() && (fw.sizeBytes <= 0 || it.length() == fw.sizeBytes) }

    fun stateFile(game: Game, slot: Int) = File(statesDir, "${safe(game.key)}.slot$slot")
    fun sramFile(game: Game) = File(savesDir, "${safe(game.key)}.srm")
    private fun safe(key: String) = key.hashCode().toUInt().toString(16) + "_" + key.takeLast(40).replace(Regex("[^A-Za-z0-9._-]"), "_")
}
