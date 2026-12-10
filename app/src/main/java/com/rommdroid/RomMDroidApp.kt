package com.rommdroid

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.rommdroid.data.ArtworkCache
import com.rommdroid.data.CoreManager
import com.rommdroid.data.MetadataMatcher
import com.rommdroid.data.GameFiles
import com.rommdroid.data.LibraryRepository
import com.rommdroid.data.LocalLibrary
import com.rommdroid.data.RommClient
import com.rommdroid.data.Settings
import okhttp3.Interceptor

class RomMDroidApp : Application(), ImageLoaderFactory {
    lateinit var settings: Settings; private set
    lateinit var repo: LibraryRepository; private set
    lateinit var cores: CoreManager; private set
    lateinit var updates: com.rommdroid.update.UpdateManager; private set
    lateinit var ra: com.rommdroid.ra.RetroAchievements; private set
    lateinit var lists: com.rommdroid.data.GameLists; private set
    private val http by lazy { RommClient.defaultHttp() }

    override fun onCreate() {
        super.onCreate()
        instance = this
        settings = Settings(this)
        cores = CoreManager(this, http)
        updates = com.rommdroid.update.UpdateManager(this, http)
        ra = com.rommdroid.ra.RetroAchievements(this, com.rommdroid.ra.RaClient(http))
        lists = com.rommdroid.data.GameLists(this)
        repo = LibraryRepository(this, settings, RommClient(http), LocalLibrary(this), GameFiles(this), ArtworkCache(this, http), MetadataMatcher(this))
    }

    /** Cover art from RomM needs the same credentials as the API. */
    override fun newImageLoader(): ImageLoader {
        val authed = http.newBuilder().addInterceptor(Interceptor { chain ->
            val req = chain.request()
            val cfg = repo.rommConfig()
            if (cfg != null && req.url.toString().startsWith(cfg.baseUrl)) {
                val b = req.newBuilder()
                repo.coverHeaders().forEach { (k, v) -> b.header(k, v) }
                chain.proceed(b.build())
            } else chain.proceed(req)
        }).build()
        return ImageLoader.Builder(this).okHttpClient(authed).crossfade(true).build()
    }

    companion object {
        lateinit var instance: RomMDroidApp; private set
    }
}
