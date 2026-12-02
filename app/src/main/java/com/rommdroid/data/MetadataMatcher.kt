package com.rommdroid.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.util.zip.CRC32

/**
 * Gives games found in local folders the artwork and info of the same game in RomM.
 *
 * Matching, most certain first:
 *  1. the same file name on the same system,
 *  2. the same name once region/revision tags and punctuation are removed,
 *  3. the same CRC32 as a file RomM hashed (cartridge-sized files only; results are cached).
 */
class MetadataMatcher(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val crcFile = File(context.filesDir, "library/crc.json")
    private val crcCache: MutableMap<String, String> = runCatching {
        json.decodeFromString(MapSerializer(String.serializer(), String.serializer()), crcFile.readText()).toMutableMap()
    }.getOrDefault(mutableMapOf())

    suspend fun enrich(local: List<Game>, romm: List<Game>, useHashes: Boolean): List<Game> = withContext(Dispatchers.IO) {
        if (romm.isEmpty()) return@withContext local.map { it.stripRommInfo() }
        val byFile = HashMap<String, Game>()
        val byName = HashMap<String, MutableList<Game>>()
        val byHash = HashMap<String, Game>()
        romm.forEach { g ->
            byFile.putIfAbsent("${g.platformId}|${g.fileName.lowercase()}", g)
            byName.getOrPut("${g.platformId}|${normalize(g.fileName)}") { mutableListOf() } += g
            g.hashes.forEach { byHash.putIfAbsent(it, g) }
        }
        var cacheChanged = false
        val out = local.map { l ->
            val base = l.stripRommInfo()
            val match = byFile["${l.platformId}|${l.fileName.lowercase()}"]
                ?: byName["${l.platformId}|${normalize(l.fileName)}"]?.singleOrNull()
                ?: if (useHashes && hashable(l)) {
                    val key = "${l.localUri}|${l.sizeBytes}"
                    val crc = crcCache[key] ?: crc32(l)?.also { crcCache[key] = it; cacheChanged = true }
                    crc?.let { byHash[it] }
                } else null
            if (match != null) base.withInfoFrom(match) else base
        }
        if (cacheChanged) runCatching {
            crcFile.parentFile?.mkdirs()
            crcFile.writeText(json.encodeToString(MapSerializer(String.serializer(), String.serializer()), crcCache))
        }
        out
    }

    private fun hashable(g: Game): Boolean {
        val ext = g.fileName.substringAfterLast('.', "").lowercase()
        return g.localUri != null && g.sizeBytes in 1..(64L * 1024 * 1024) &&
            ext !in Platforms.discExtensions && ext !in setOf("zip", "7z", "m3u", "pbp")
    }

    private fun crc32(g: Game): String? = runCatching {
        val crc = CRC32()
        context.contentResolver.openInputStream(Uri.parse(g.localUri))?.use { input ->
            val buf = ByteArray(256 * 1024)
            while (true) { val n = input.read(buf); if (n < 0) break; crc.update(buf, 0, n) }
        } ?: return null
        "%08x".format(crc.value)
    }.getOrNull()

    companion object {
        /** "Pixel Quest (USA) [!].gba" -> "pixel quest" */
        fun normalize(fileName: String): String =
            fileName.substringBeforeLast('.')
                .replace(Regex("[(\\[][^)\\]]*[)\\]]"), " ")
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), " ")
                .trim()
                .removePrefix("the ")
    }
}

/** The local game, keeping its own file, with RomM's title, artwork and info. */
fun Game.withInfoFrom(r: Game): Game = copy(
    title = r.title,
    coverUrl = r.coverUrl,
    summary = r.summary,
    year = r.year,
    genres = r.genres,
    regions = regions.ifEmpty { r.regions },
    developer = r.developer,
    publisher = r.publisher,
    franchise = r.franchise,
    players = r.players,
    rating = r.rating,
    ageRating = r.ageRating,
    screenshots = r.screenshots,
    matchedRommId = r.rommId,
    raId = r.raId,
)

/** Back to what the folder scan alone knows. */
fun Game.stripRommInfo(): Game = if (source != GameSource.LOCAL || matchedRommId == null) this else copy(
    title = LocalLibrary.cleanTitle(fileName), coverUrl = null, summary = null, year = null, genres = emptyList(),
    developer = null, publisher = null, franchise = null, players = null, rating = null, ageRating = null,
    screenshots = emptyList(), matchedRommId = null, raId = null,
)
