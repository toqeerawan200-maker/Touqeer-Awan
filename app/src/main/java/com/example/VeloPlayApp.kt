package com.example

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsStore
import com.example.data.repository.AudioArtworkFetcher
import com.example.data.repository.LibraryRepository
import com.example.data.repository.MediaStoreScanner
import com.example.player.AudioFocusManager
import com.example.player.AudioFxEngine
import com.example.player.LivePillNotificationManager
import com.example.player.PlayerController
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppContainer(application: Application) {
    val appContext: Application = application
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
        installCrashReporter(this)
        super.onCreate()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) {
                startedActivityCount++
                isInForeground = startedActivityCount > 0
            }
            override fun onActivityResumed(activity: Activity) {
                isInForeground = true
            }
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) {
                startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                isInForeground = startedActivityCount > 0
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
        container = AppContainer(this)
    }

    /**
     * Configure Coil with video frame extraction, embedded audio cover extraction,
     * and disk/memory thumbnail caching for smooth scrolling across large media libraries.
     */
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
                add(AudioArtworkFetcher.Factory(this@VeloPlayApp))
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

    companion object {
        private const val TAG = "VeloPlayCrash"
        private const val CRASH_FILE_NAME = "last_crash.txt"

        @Volatile
        private var crashReporterInstalled: Boolean = false

        @Volatile
        private var startedActivityCount: Int = 0

        @Volatile
        var isInForeground: Boolean = false
            private set

        private fun crashFile(context: Context): File {
            val externalDir = runCatching { context.getExternalFilesDir(null) }.getOrNull()
            val baseDir = if (externalDir != null && (externalDir.exists() || externalDir.mkdirs())) {
                externalDir
            } else {
                context.filesDir
            }
            return File(baseDir, CRASH_FILE_NAME)
        }

        private fun installCrashReporter(context: Context) {
            if (crashReporterInstalled) return
            crashReporterInstalled = true
            val appContext = context.applicationContext ?: context
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    val stackTrace = StringWriter().use { sw ->
                        PrintWriter(sw).use { pw -> throwable.printStackTrace(pw) }
                        sw.toString()
                    }
                    val versionName = runCatching { BuildConfig.VERSION_NAME }.getOrDefault("unknown")
                    val versionCode = runCatching { BuildConfig.VERSION_CODE.toString() }.getOrDefault("?")
                    val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                    val report = buildString {
                        appendLine("Time: $timestamp")
                        appendLine("Model: ${Build.MANUFACTURER} ${Build.MODEL}")
                        appendLine("Android SDK: ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})")
                        appendLine("App Version: $versionName ($versionCode)")
                        appendLine("Thread: ${thread.name}")
                        appendLine("--- Stack Trace ---")
                        append(stackTrace)
                    }
                    crashFile(appContext).writeText(report)
                    Log.e(TAG, "Saved crash report to ${crashFile(appContext).absolutePath}", throwable)
                }
                previousHandler?.uncaughtException(thread, throwable)
            }
        }

        fun readLastCrash(context: Context): String? {
            return runCatching {
                val primary = crashFile(context)
                if (primary.exists() && primary.length() > 0L) {
                    return@runCatching primary.readText().take(24_000)
                }
                val fallback = File(context.filesDir, CRASH_FILE_NAME)
                if (fallback.exists() && fallback.length() > 0L) {
                    return@runCatching fallback.readText().take(24_000)
                }
                null
            }.getOrNull()
        }

        fun lastCrashTimestampMs(context: Context): Long {
            return runCatching {
                val primary = crashFile(context)
                if (primary.exists() && primary.length() > 0L) {
                    return@runCatching primary.lastModified()
                }
                val fallback = File(context.filesDir, CRASH_FILE_NAME)
                if (fallback.exists() && fallback.length() > 0L) {
                    return@runCatching fallback.lastModified()
                }
                0L
            }.getOrDefault(0L)
        }

        fun clearLastCrash(context: Context) {
            runCatching {
                val primary = crashFile(context)
                if (primary.exists()) primary.delete()
            }
            runCatching {
                val fallback = File(context.filesDir, CRASH_FILE_NAME)
                if (fallback.exists()) fallback.delete()
            }
        }
    }
}
