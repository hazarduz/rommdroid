package com.rommdroid.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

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
                // RomM bundles multi-file games (bin + cue…) as a zip; spot it even if it wasn't named .zip.
                val exts = game.platform?.extensions.orEmpty()
                val zip = files.firstOrNull { it.extension.equals("zip", true) }
                    ?: files.singleOrNull()?.takeIf { it.extension.lowercase() !in exts && isZip(it) }
                if (zip != null) {
                    val stamp = dir.lastModified()
                    unzip(zip, dir)
                    zip.delete()
                    dir.setLastModified(stamp)
                }
                val file = pickLaunchFile(dir, game.platform) ?: throw IllegalStateException("No playable file found in download")
                prepareDisc(file, game.platform)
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
            return prepareDisc(pickLaunchFile(out, game.platform) ?: throw IllegalStateException("Nothing playable inside the zip"), game.platform)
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

    private fun isZip(f: File): Boolean = runCatching {
        f.inputStream().use { val b = ByteArray(4); it.read(b) == 4 && b[0] == 'P'.code.toByte() && b[1] == 'K'.code.toByte() && b[2] == 3.toByte() && b[3] == 4.toByte() }
    }.getOrDefault(false)

    /**
     * Makes a disc image something the core can open: a lone .bin gets a cue sheet, and a cue sheet
     * whose track names differ in upper/lower case from the files (fine on Windows, not on Android)
     * is corrected. Archives the cores can't read get a clear message.
     */
    internal fun prepareDisc(file: File, platform: Platform?): File {
        val ext = file.extension.lowercase()
        val dir = file.parentFile ?: return file
        if (ext in setOf("7z", "rar")) throw IllegalStateException("${file.name} is a .$ext archive, which the emulator can't open. Store the game unpacked (or as .zip / .chd) in RomM.")
        if (ext == "ecm") throw IllegalStateException("${file.name} is ECM-compressed, which the emulator can't open. Convert it to .chd or .bin/.cue.")
        if (ext == "bin" && platform?.id in setOf("psx", "segacd", "pce", "saturn")) {
            val cues = dir.listFiles().orEmpty().filter { it.extension.equals("cue", true) }
            if (cues.isEmpty()) {
                val mode = when {
                    file.length() % 2352 != 0L && file.length() % 2048 == 0L -> "MODE1/2048"
                    platform?.id == "psx" -> "MODE2/2352"
                    else -> "MODE1/2352"
                }
                val cue = File(dir, file.nameWithoutExtension + ".cue")
                cue.writeText("FILE \"${file.name}\" BINARY\n  TRACK 01 $mode\n    INDEX 01 00:00:00\n")
                return cue
            }
        }
        if (ext == "cue") fixCue(file)
        return file
    }

    private fun fixCue(cue: File) {
        val dir = cue.parentFile ?: return
        val present = dir.listFiles().orEmpty().filter { it.isFile }.map { it.name }
        var text = runCatching { cue.readText() }.getOrNull() ?: return
        val names = referencedNames(cue)
        var changed = false
        for (name in names) {
            if (File(dir, name).exists()) continue
            val match = present.firstOrNull { it.equals(name, true) }
                ?: present.firstOrNull { it.equals(name.substringAfterLast('\\').substringAfterLast('/'), true) } // a path in the cue: use the file next to it
                ?: present.filter { it.endsWith(".bin", true) }.singleOrNull()?.takeIf { names.size == 1 }
                ?: continue
            text = text.replace(name, match); changed = true
        }
        if (changed) cue.writeText(text)
    }

    /**
     * Unpacks using the zip's index (central directory) rather than reading it front to back:
     * RomM streams multi-file games uncompressed with each file's size written after its data,
     * which a front-to-back reader takes as "0 bytes" (an empty .bin and nothing after it).
     */
    private fun unzip(zip: File, outDir: File) {
        java.util.zip.ZipFile(zip).use { zf ->
            for (e in zf.entries()) {
                val f = File(outDir, e.name)
                if (!f.canonicalPath.startsWith(outDir.canonicalPath)) throw SecurityException("Bad zip entry")
                if (e.isDirectory) { f.mkdirs(); continue }
                f.parentFile?.mkdirs()
                zf.getInputStream(e).use { input -> f.outputStream().use { input.copyTo(it, 256 * 1024) } }
                if (e.size >= 0 && f.length() != e.size) { f.delete(); throw IOException("${e.name} didn't unpack completely") }
            }
        }
    }

    /**
     * A RomM download that was unpacked wrongly by an older version (empty disc files) or is far
     * smaller than RomM says the game is. Such a download is fetched again.
     */
    fun looksDamaged(game: Game): Boolean {
        if (game.source != GameSource.ROMM) return false
        val files = rommDir(game).walkTopDown().filter { it.isFile && !it.name.endsWith(".part") }.toList()
        if (files.isEmpty()) return false
        if (files.any { it.length() == 0L && it.extension.lowercase() in setOf("bin", "iso", "img", "chd", "pbp", "cue", "gdi", "cdi") }) return true
        val archive = files.any { it.extension.equals("zip", true) || it.extension.equals("7z", true) }
        return !archive && game.sizeBytes > 0 && files.sumOf { it.length() } < game.sizeBytes / 4
    }

    private fun pickLaunchFile(dir: File, platform: Platform?): File? {
        val files = dir.walkTopDown().filter { it.isFile && !it.name.endsWith(".part") }.toList()
        // Same preference as ES-DE / RetroArch: playlist, then sheets that list the tracks, then single images.
        val order = listOf("m3u", "cue", "ccd", "toc", "mds", "gdi", "chd", "pbp", "cbn", "cdi", "iso", "img")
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
