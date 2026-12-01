package com.rommdroid.data

import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Downloads libretro emulator cores from the official libretro buildbot on first use
 * and keeps them in the app's private storage.
 */
class CoreManager(private val context: Context, private val http: OkHttpClient) {

    sealed interface CoreState {
        data object Missing : CoreState
        data class Downloading(val progress: Float) : CoreState
        data object Ready : CoreState
        data class Error(val message: String) : CoreState
    }

    private val dir = File(context.filesDir, "cores").apply { mkdirs() }
    private val _states = MutableStateFlow<Map<String, CoreState>>(emptyMap())
    val states: StateFlow<Map<String, CoreState>> = _states.asStateFlow()

    val abi: String = Build.SUPPORTED_ABIS.firstOrNull { it in setOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86") } ?: "arm64-v8a"

    init { refresh() }

    fun refresh() {
        val cores = Platforms.all.mapNotNull { it.core }.distinct()
        _states.value = cores.associateWith { if (file(it).exists()) CoreState.Ready else (_states.value[it] as? CoreState.Downloading ?: CoreState.Missing) }
    }

    fun file(core: String) = File(dir, "${core}_libretro_android.so")
    fun isReady(core: String) = file(core).exists()

    suspend fun ensure(core: String): File = withContext(Dispatchers.IO) {
        val target = file(core)
        if (target.exists()) return@withContext target
        set(core, CoreState.Downloading(0f))
        try {
            val url = "https://buildbot.libretro.com/nightly/android/latest/$abi/${core}_libretro_android.so.zip"
            http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) throw RommException("Core download failed (HTTP ${resp.code})")
                val body = resp.body ?: throw RommException("Empty core download")
                val total = body.contentLength()
                var read = 0L
                val counting = object : java.io.FilterInputStream(body.byteStream()) {
                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        val n = super.read(b, off, len)
                        if (n > 0) { read += n; if (total > 0) set(core, CoreState.Downloading(read.toFloat() / total)) }
                        return n
                    }
                }
                ZipInputStream(counting).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (entry.name.endsWith(".so")) {
                            val tmp = File(dir, "$core.tmp")
                            tmp.outputStream().use { zip.copyTo(it) }
                            tmp.renameTo(target)
                            break
                        }
                        entry = zip.nextEntry
                    }
                }
            }
            if (!target.exists()) throw RommException("Core archive had no library")
            set(core, CoreState.Ready)
            target
        } catch (e: Exception) {
            set(core, CoreState.Error(e.message ?: "Download failed"))
            throw e
        }
    }

    fun delete(core: String) { file(core).delete(); set(core, CoreState.Missing) }

    private fun set(core: String, s: CoreState) = _states.update { it + (core to s) }
}
