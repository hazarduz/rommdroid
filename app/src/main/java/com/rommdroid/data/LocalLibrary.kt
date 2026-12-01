package com.rommdroid.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Scans folders the user granted through the system folder picker (Storage Access Framework).
 * Platform is detected from the file extension, falling back to the folder names
 * (e.g. ".../psx/Game.chd" or ".../Mega Drive/Game.bin").
 */
class LocalLibrary(private val context: Context) {

    private val archiveExt = setOf("zip", "7z")
    private val ignoredForDisc = setOf("bin", "img", "mdf", "ecm") // tracks referenced by a .cue/.ccd/.mds

    suspend fun scan(treeUris: List<String>): List<Game> = withContext(Dispatchers.IO) {
        val out = mutableListOf<Game>()
        treeUris.forEach { uriString ->
            runCatching {
                val tree = Uri.parse(uriString)
                val rootId = DocumentsContract.getTreeDocumentId(tree)
                walk(tree, rootId, emptyList(), out, depth = 0)
            }
        }
        out.distinctBy { it.key }.sortedBy { it.title.lowercase() }
    }

    private data class Entry(val id: String, val name: String, val mime: String, val size: Long)

    private fun list(tree: Uri, docId: String): List<Entry> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
        )
        val res = mutableListOf<Entry>()
        context.contentResolver.query(children, cols, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                res += Entry(c.getString(0), c.getString(1) ?: "", c.getString(2) ?: "", if (c.isNull(3)) 0 else c.getLong(3))
            }
        }
        return res
    }

    private fun walk(tree: Uri, docId: String, folders: List<String>, out: MutableList<Game>, depth: Int) {
        if (depth > 6) return
        val entries = list(tree, docId)
        val folderPlatform = folders.asReversed().firstNotNullOfOrNull { folderHint(it) }
        val hasSheet = entries.any { it.name.substringAfterLast('.', "").lowercase() in setOf("cue", "ccd", "mds", "m3u") }
        val hasM3u = entries.any { it.name.endsWith(".m3u", true) }
        for (e in entries) {
            if (e.mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                if (!e.name.startsWith(".")) walk(tree, e.id, folders + e.name, out, depth + 1)
                continue
            }
            if (e.name.startsWith(".")) continue
            val ext = e.name.substringAfterLast('.', "").lowercase()
            val platform = when {
                ext in Platforms.discExtensions -> {
                    if (hasSheet && ext in ignoredForDisc) null
                    else if (hasM3u && ext in setOf("cue", "chd", "ccd")) null // the playlist represents the game
                    else folderPlatform?.takeIf { it.media == MediaStyle.DISC || it.id == "3ds" || it.id == "psx" }
                        ?: folderPlatform ?: if (ext == "iso" || ext == "chd" || ext == "cue") Platforms.byId("psx") else null
                }
                ext in archiveExt -> folderPlatform
                ext == "m3u" -> folderPlatform ?: Platforms.byId("psx")
                else -> Platforms.byExtension(ext)?.let { byExt ->
                    // Folder wins when both are known handheld/console variants (e.g. .gb inside "gbc").
                    if (folderPlatform != null && folderPlatform.core == byExt.core) folderPlatform else byExt
                }
            } ?: continue
            val uri = DocumentsContract.buildDocumentUriUsingTree(tree, e.id)
            out += Game(
                key = "local:$uri",
                title = cleanTitle(e.name),
                platformId = platform.id,
                source = GameSource.LOCAL,
                localUri = uri.toString(),
                fileName = e.name,
                sizeBytes = e.size,
                regions = regionTags(e.name),
            )
        }
    }

    private fun folderHint(name: String): Platform? {
        val n = name.lowercase().trim()
        Platforms.byAlias(n)?.let { return it }
        val compact = n.replace(Regex("[^a-z0-9]"), "")
        return Platforms.all.firstOrNull { p ->
            p.aliases.any { it.replace(Regex("[^a-z0-9]"), "") == compact } ||
                p.name.lowercase().replace(Regex("[^a-z0-9]"), "") == compact
        }
    }

    companion object {
        fun cleanTitle(fileName: String): String =
            fileName.substringBeforeLast('.')
                .replace(Regex("\\s*[(\\[][^)\\]]*[)\\]]"), "")
                .replace('_', ' ')
                .trim()
                .ifBlank { fileName }

        fun regionTags(fileName: String): List<String> {
            val tags = Regex("\\(([^)]*)\\)").findAll(fileName).flatMap { it.groupValues[1].split(',') }.map { it.trim() }
            val known = setOf("USA", "Europe", "Japan", "World", "Australia", "Korea", "Brazil", "Germany", "France", "Spain", "Italy")
            return tags.filter { it in known }.toList()
        }
    }
}
