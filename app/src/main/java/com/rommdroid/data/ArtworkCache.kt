package com.rommdroid.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

/**
 * Keeps cover art from RomM on the device, so the shelf looks complete offline
 * and does not re-download images on every launch.
 */
class ArtworkCache(context: Context, private val http: OkHttpClient) {
    private val dir = File(context.filesDir, "artwork").apply { mkdirs() }

    private fun fileFor(url: String) = File(dir, sha1(url) + ".img")

    /** The saved copy of [url], if there is one. */
    fun local(url: String?): File? = url?.let { fileFor(it) }?.takeIf { it.exists() && it.length() > 0 }

    fun count(): Int = dir.list()?.count { it.endsWith(".img") } ?: 0
    fun sizeBytes(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0

    fun clear() { dir.listFiles()?.forEach { it.delete() } }

    /**
     * Downloads every url that is not saved yet, 4 at a time.
     * [headers] carries the RomM login for images served by the RomM server.
     */
    suspend fun prefetch(
        urls: Collection<String>,
        headers: (String) -> Map<String, String>,
        progress: (done: Int, total: Int) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val missing = urls.distinct().filter { local(it) == null }
        val total = missing.size
        if (total == 0) { progress(0, 0); return@withContext }
        var done = 0
        val gate = Semaphore(4)
        coroutineScope {
            missing.map { url ->
                async {
                    gate.withPermit {
                        runCatching { download(url, headers(url)) }
                        synchronized(this@ArtworkCache) { done++; progress(done, total) }
                    }
                }
            }.awaitAll()
        }
    }

    /** Removes saved images that no longer belong to any game. */
    fun prune(keep: Collection<String>) {
        val wanted = keep.map { sha1(it) + ".img" }.toSet()
        dir.listFiles()?.filter { it.name.endsWith(".img") && it.name !in wanted }?.forEach { it.delete() }
    }

    private fun download(url: String, headers: Map<String, String>) {
        val req = Request.Builder().url(url).apply { headers.forEach { (k, v) -> header(k, v) } }.build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return
            val type = resp.header("Content-Type").orEmpty()
            if (type.isNotEmpty() && !type.startsWith("image/")) return
            val target = fileFor(url)
            val tmp = File(dir, target.name + ".part")
            resp.body?.byteStream()?.use { input -> tmp.outputStream().use { input.copyTo(it) } } ?: return
            if (tmp.length() > 0) tmp.renameTo(target) else tmp.delete()
        }
    }

    private fun sha1(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
