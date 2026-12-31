package com.zerrio.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.zerrio.app.data.ZerrioRepository
import com.zerrio.app.data.local.ZerrioDatabase
import com.zerrio.app.data.preferences.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ZerrioApp : Application(), ImageLoaderFactory {
    lateinit var database: ZerrioDatabase
        private set
    lateinit var repository: ZerrioRepository
        private set
    lateinit var preferences: PreferencesRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = ZerrioDatabase.getInstance(this)
        repository = ZerrioRepository(this, database)
        preferences = PreferencesRepository(this)
    }

    /**
     * Global Coil ImageLoader with aggressive memory + disk caching and crossfade
     * so novel covers render instantaneously with zero flicker.
     */
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("cover_cache"))
                    .maxSizeBytes(128L * 1024L * 1024L) // 128 MB
                    .build()
            }
            .crossfade(180)
            .respectCacheHeaders(false)
            .build()
    }
}
