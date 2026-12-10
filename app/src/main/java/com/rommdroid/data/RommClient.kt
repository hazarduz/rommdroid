package com.rommdroid.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class RommException(message: String) : IOException(message)

/**
 * Minimal client for the RomM REST API (https://github.com/rommapp/romm).
 * Uses HTTP Basic auth, which RomM accepts on every API route.
 * Parsing is deliberately lenient so it works across RomM 3.x and 4.x responses.
 */
class RommClient(private val http: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    data class Config(val baseUrl: String, val user: String, val password: String) {
        val base: HttpUrl get() = baseUrl.trimEnd('/').toHttpUrl()
    }

    private fun Config.request(url: HttpUrl) = Request.Builder()
        .url(url)
        .header("Authorization", Credentials.basic(user, password))
        .header("Accept", "application/json")
        .build()

    private suspend fun get(cfg: Config, build: HttpUrl.Builder.() -> Unit): JsonElement = withContext(Dispatchers.IO) {
        val url = cfg.base.newBuilder().apply(build).build()
        http.newCall(cfg.request(url)).execute().use { resp ->
            checkOk(resp)
            json.parseToJsonElement(resp.body?.string().orEmpty())
        }
    }

    private fun checkOk(resp: Response) {
        if (resp.isSuccessful) return
        val msg = when (resp.code) {
            401, 403 -> "RomM rejected the username or password (${resp.code})."
            404 -> "RomM API not found at this address (404). Check the server URL."
            else -> "RomM returned HTTP ${resp.code}."
        }
        throw RommException(msg)
    }

    /** Returns the server version, and verifies the credentials. */
    suspend fun check(cfg: Config): String? {
        val hb = runCatching { get(cfg) { addPathSegments("api/heartbeat") } }.getOrNull()
        val version = hb?.obj?.get("SYSTEM")?.obj?.str("VERSION") ?: hb?.obj?.str("VERSION")
        get(cfg) { addPathSegments("api/platforms") } // throws on bad credentials
        return version
    }

    suspend fun platforms(cfg: Config): List<RommPlatform> {
        val arr = get(cfg) { addPathSegments("api/platforms") }.arr
        return arr.mapNotNull { it.obj }.map { o ->
            val slug = o.str("slug") ?: ""
            val fsSlug = o.str("fs_slug") ?: slug
            val name = o.str("display_name") ?: o.str("custom_name") ?: o.str("name") ?: slug
            RommPlatform(
                id = o.int("id") ?: 0,
                slug = slug,
                fsSlug = fsSlug,
                name = name,
                romCount = o.int("rom_count") ?: 0,
                // Known system, or a new one built from RomM's description so nothing is left out.
                platform = Platforms.byAlias(slug) ?: Platforms.byAlias(fsSlug) ?: RommPlatforms.create(
                    slug, fsSlug, name, o.str("family_name") ?: o.str("company"), o.int("first_release_year"),
                    o.str("category"), o.int("generation"),
                ),
            )
        }.filter { it.romCount > 0 }
    }

    /** Every BIOS / firmware file on the server (Settings → Firmware in RomM). */
    suspend fun firmware(cfg: Config): List<RommFirmware> {
        val arr = get(cfg) { addPathSegments("api/firmware") } as? JsonArray ?: return emptyList()
        return arr.mapNotNull { it.obj }.mapNotNull { o ->
            RommFirmware(
                id = o.int("id") ?: return@mapNotNull null,
                rommPlatformId = o.int("platform_id") ?: return@mapNotNull null,
                fileName = o.str("file_name") ?: return@mapNotNull null,
                sizeBytes = o.long("file_size_bytes") ?: 0,
                md5 = o.str("md5_hash")?.lowercase(),
                verified = o.bool("is_verified") ?: false,
            )
        }.filter { !it.fileName.startsWith(".") }
    }

    /** Downloads one firmware file to [dest]. */
    suspend fun downloadFirmware(cfg: Config, fw: RommFirmware, dest: File) = withContext(Dispatchers.IO) {
        val url = cfg.base.newBuilder().addPathSegments("api/firmware/${fw.id}/content").addPathSegment(fw.fileName).build()
        http.newCall(cfg.request(url).newBuilder().header("Accept", "*/*").build()).execute().use { resp ->
            checkOk(resp)
            dest.parentFile?.mkdirs()
            val tmp = File(dest.parentFile, dest.name + ".part")
            resp.body?.byteStream()?.use { input -> tmp.outputStream().use { input.copyTo(it) } } ?: throw RommException("Empty download")
            if (fw.sizeBytes > 0 && tmp.length() != fw.sizeBytes) { tmp.delete(); throw IOException("${fw.fileName} arrived incomplete") }
            if (!tmp.renameTo(dest)) throw RommException("Could not save ${fw.fileName}")
        }
    }

    /** Fetches every rom of a platform, page by page. */
    suspend fun roms(cfg: Config, platform: RommPlatform, pageSize: Int = 250): List<Game> {
        val out = mutableListOf<Game>()
        var offset = 0
        while (true) {
            val el = get(cfg) {
                addPathSegments("api/roms")
                addQueryParameter("platform_id", platform.id.toString())
                addQueryParameter("platform_ids", platform.id.toString())
                addQueryParameter("limit", pageSize.toString())
                addQueryParameter("offset", offset.toString())
                addQueryParameter("order_by", "name")
                addQueryParameter("with_char_index", "false")
                addQueryParameter("with_rom_id_index", "false")
                addQueryParameter("with_provider_metadata", "false")
            }
            val items: List<JsonElement> = when (el) {
                is JsonArray -> el
                is JsonObject -> el["items"]?.arr ?: emptyList()
                else -> emptyList()
            }
            items.mapNotNull { it.obj }.forEach { o -> toGame(cfg, o, platform)?.let(out::add) }
            val total = (el as? JsonObject)?.int("total")
            offset += items.size
            if (el is JsonArray || items.isEmpty() || items.size < pageSize || (total != null && offset >= total)) break
        }
        return out
    }

    suspend fun recent(cfg: Config, limit: Int = 20, known: List<RommPlatform>): List<Game> {
        val el = get(cfg) {
            addPathSegments("api/roms")
            addQueryParameter("limit", limit.toString())
            addQueryParameter("order_by", "created_at")
            addQueryParameter("order_dir", "desc")
            addQueryParameter("with_char_index", "false")
            addQueryParameter("with_rom_id_index", "false")
            addQueryParameter("with_provider_metadata", "false")
        }
        val items = (el as? JsonObject)?.get("items")?.arr ?: (el as? JsonArray) ?: emptyList()
        val byId = known.associateBy { it.id }
        return items.mapNotNull { it.obj }.mapNotNull { o ->
            val rp = byId[o.int("platform_id")] ?: return@mapNotNull null
            toGame(cfg, o, rp)
        }
    }

    private fun toGame(cfg: Config, o: JsonObject, rp: RommPlatform): Game? {
        val platform = rp.platform ?: return null
        val id = o.int("id") ?: return null
        val fsName = o.str("fs_name") ?: o.str("file_name") ?: return null
        val meta = o["metadatum"]?.obj
        val cover = o.str("path_cover_large") ?: o.str("path_cover_l") ?: o.str("path_cover_small") ?: o.str("path_cover_s")
        val coverUrl = cover?.takeIf { it.isNotBlank() }?.let { resourceUrl(cfg, it) } ?: o.str("url_cover")
        val releaseMs = meta?.long("first_release_date") ?: o.long("first_release_date")
        val year = releaseMs?.let { ms ->
            val secs = if (ms > 10_000_000_000L) ms / 1000 else ms
            java.util.Calendar.getInstance().apply { timeInMillis = secs * 1000 }.get(java.util.Calendar.YEAR)
        }
        val multi = o.bool("has_multiple_files") ?: o.bool("multi") ?: false
        return Game(
            key = "romm:$id",
            title = o.str("name")?.takeIf { it.isNotBlank() } ?: o.str("fs_name_no_ext") ?: fsName,
            platformId = platform.id,
            source = GameSource.ROMM,
            fileName = fsName,
            sizeBytes = o.long("fs_size_bytes") ?: o.long("file_size_bytes") ?: 0,
            rommId = id,
            coverUrl = coverUrl,
            summary = o.str("summary"),
            year = year,
            genres = meta.strings("genres"),
            regions = o["regions"]?.arrOrNull?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: emptyList(),
            multiFile = multi,
            developer = meta.strings("developers").firstOrNull() ?: meta.strings("companies").firstOrNull(),
            publisher = meta.strings("publishers").firstOrNull(),
            franchise = meta.strings("franchises").firstOrNull(),
            players = meta?.str("player_count")?.takeIf { it.isNotBlank() },
            rating = (meta?.get("average_rating") as? JsonPrimitive)?.contentOrNull?.toFloatOrNull()?.takeIf { it > 0f },
            ageRating = meta.strings("age_ratings").firstOrNull(),
            screenshots = (o["merged_screenshots"]?.arrOrNull ?: o["path_screenshots"]?.arrOrNull)
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { p -> p.isNotBlank() }?.let { p -> resourceUrl(cfg, p) } }
                ?.take(12) ?: emptyList(),
            raId = o.int("ra_id")?.takeIf { it > 0 },
            hashes = buildList {
                listOf("crc_hash", "md5_hash", "sha1_hash").forEach { k -> o.str(k)?.lowercase()?.takeIf { it.isNotBlank() }?.let(::add) }
                o["files"]?.arrOrNull?.mapNotNull { it.obj }?.forEach { f ->
                    listOf("crc_hash", "md5_hash", "sha1_hash").forEach { k -> f.str(k)?.lowercase()?.takeIf { it.isNotBlank() }?.let(::add) }
                }
            }.distinct(),
        )
    }

    private fun JsonObject?.strings(k: String): List<String> =
        this?.get(k)?.arrOrNull?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } } ?: emptyList()

    private fun resourceUrl(cfg: Config, path: String): String {
        if (path.startsWith("http")) return path
        val base = cfg.baseUrl.trimEnd('/')
        return if (path.startsWith("/")) base + path else "$base/assets/romm/resources/$path"
    }

    fun coverRequestHeaders(cfg: Config) = mapOf("Authorization" to Credentials.basic(cfg.user, cfg.password))

    /**
     * Downloads a rom into [dir], named as the server names it. Multi-file roms arrive as a zip.
     * [progress] gets values from 0 to 1 (or -1 when the size is unknown).
     */
    /**
     * Downloads a rom into [dir], named as the server names it. Multi-file roms arrive as a zip.
     *
     * Survives flaky connections: the partial file is kept as `.rommdroid-download.part` and each
     * retry asks the server for the rest with an HTTP Range request, up to [maxAttempts] tries with
     * growing pauses. A transfer that ends early is never accepted as a finished game.
     * [progress] gets 0..1 (or -1 when the size is unknown).
     */
    suspend fun download(
        cfg: Config, game: Game, dir: File, maxAttempts: Int = 6, retryDelayMs: Long = 2000, progress: (Float) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val id = game.rommId ?: throw RommException("Not a RomM game")
        // RomM adds ".zip" itself when it bundles several files.
        val name = game.fileName
        val url = cfg.base.newBuilder()
            .addPathSegments("api/roms/$id/content")
            .addPathSegment(name)
            .addQueryParameter("purpose", "play")
            .build()
        val client = http.newBuilder().readTimeout(2, TimeUnit.MINUTES).retryOnConnectionFailure(true).build()
        dir.mkdirs()
        val part = File(dir, PART_NAME)
        val nameFile = File(dir, PART_NAME + ".name.part")
        var lastError: Exception? = null
        for (attempt in 1..maxAttempts) {
            ensureActive()
            try {
                val have = if (part.exists()) part.length() else 0L
                val req = cfg.request(url).newBuilder().header("Accept", "*/*")
                    .apply { if (have > 0) header("Range", "bytes=$have-") }.build()
                client.newCall(req).execute().use { resp ->
                    if (resp.code == 416 && have > 0) {
                        // Asked past the end: the earlier attempt already had everything.
                        return@withContext finish(part, nameFile, dir, name, progress)
                    }
                    checkOk(resp)
                    val body = resp.body ?: throw IOException("Empty download")
                    contentDispositionName(resp.header("Content-Disposition"))?.let { if (!nameFile.exists()) nameFile.writeText(it) }
                    val resuming = resp.code == 206 && have > 0
                    if (!resuming && have > 0) part.delete() // server ignored the Range: start again
                    val start = if (resuming) have else 0L
                    val total = rangeTotal(resp.header("Content-Range"))
                        ?: body.contentLength().takeIf { it > 0 }?.let { it + start }
                        ?: game.sizeBytes.takeIf { it > 0 }
                    java.io.FileOutputStream(part, resuming).use { out ->
                        body.byteStream().use { input ->
                            val buf = ByteArray(256 * 1024)
                            var read = start
                            var last = 0L
                            while (true) {
                                ensureActive()
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                read += n
                                if (read - last > 512 * 1024) {
                                    last = read
                                    progress(if (total != null && total > 0) (read.toFloat() / total).coerceIn(0f, 1f) else -1f)
                                }
                            }
                        }
                    }
                    if (total != null && part.length() < total) throw IOException("Connection ended at ${part.length() * 100 / total}%")
                    return@withContext finish(part, nameFile, dir, name, progress)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: RommException) {
                throw e // wrong login, missing file…: retrying won't help
            } catch (e: IOException) {
                lastError = e
                if (attempt < maxAttempts) kotlinx.coroutines.delay(retryDelayMs * attempt)
            }
        }
        throw IOException("Download stopped after $maxAttempts tries: ${lastError?.message ?: "connection lost"}. Tap Resume to carry on.", lastError)
    }

    private fun finish(part: File, nameFile: File, dir: File, fallbackName: String, progress: (Float) -> Unit): File {
        val serverName = nameFile.takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() } ?: fallbackName
        val dest = File(dir, serverName.replace('/', '_').replace('\\', '_'))
        if (!part.renameTo(dest)) throw RommException("Could not save download")
        nameFile.delete()
        progress(1f)
        return dest
    }

    /** "bytes 1000-1999/5000" -> 5000 */
    private fun rangeTotal(header: String?): Long? = header?.substringAfterLast('/')?.trim()?.toLongOrNull()

    private fun contentDispositionName(header: String?): String? {
        if (header == null) return null
        Regex("filename\\*=(?:UTF-8'')?([^;]+)", RegexOption.IGNORE_CASE).find(header)?.let {
            return java.net.URLDecoder.decode(it.groupValues[1].trim().trim('"'), "UTF-8")
        }
        return Regex("filename=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE).find(header)?.groupValues?.get(1)?.trim()
    }

    companion object {
        /** Partial download, kept between attempts so the next one can resume. */
        const val PART_NAME = ".rommdroid-download.part"

        fun defaultHttp(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}

private val JsonElement.obj: JsonObject? get() = this as? JsonObject
private val JsonElement.arr: List<JsonElement> get() = (this as? JsonArray) ?: emptyList()
private val JsonElement.arrOrNull: JsonArray? get() = this as? JsonArray
private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull
private fun JsonObject.int(k: String) = (this[k] as? JsonPrimitive)?.intOrNull
private fun JsonObject.long(k: String) = (this[k] as? JsonPrimitive)?.longOrNull
private fun JsonObject.bool(k: String) = (this[k] as? JsonPrimitive)?.booleanOrNull
