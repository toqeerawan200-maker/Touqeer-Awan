package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsStore
import com.example.data.repository.LibraryRepository
import com.example.data.repository.MediaStoreScanner
import com.example.player.AudioFocusManager
import com.example.player.AudioFxEngine
import com.example.player.LivePillNotificationManager
import com.example.player.PlayerController

class AppContainer(application: Application) {
    val database = AppDatabase.getInstance(application)
    val settingsStore = SettingsStore(application)
    val mediaStoreScanner = MediaStoreScanner(application)
    val libraryRepository = LibraryRepository(database.libraryDao(), settingsStore, mediaStoreScanner)
    val audioFxEngine = AudioFxEngine()
    val audioFocusManager = AudioFocusManager(application)
    val livePillNotificationManager = LivePillNotificationManager(application)
    val playerController = PlayerController(
        context = application,
        repository = libraryRepository,
        audioFxEngine = audioFxEngine,
        audioFocusManager = audioFocusManager,
        livePillNotificationManager = livePillNotificationManager,
    )
}

class VeloPlayApp : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    /**
     * Configure Coil with video frame extraction and disk/memory thumbnail caching
     * for smooth scrolling across large media libraries.
     */
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("media_thumb_cache"))
                    .maxSizeBytes(128L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
