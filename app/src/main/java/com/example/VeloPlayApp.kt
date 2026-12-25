package com.example

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.StrictMode
import android.os.SystemClock
import android.util.Log
import android.util.Printer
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class AppContainer(application: Application) {
    val appContext: Application = application
    val database: AppDatabase by lazy { AppDatabase.getInstance(application) }
    val settingsStore: SettingsStore by lazy { SettingsStore(application) }
    val mediaStoreScanner: MediaStoreScanner by lazy { MediaStoreScanner(application) }
    val libraryRepository: LibraryRepository by lazy {
        LibraryRepository(database.libraryDao(), settingsStore, mediaStoreScanner)
    }
    val audioFxEngine: AudioFxEngine by lazy { AudioFxEngine() }
    val audioFocusManager: AudioFocusManager by lazy { AudioFocusManager(application) }
    val livePillNotificationManager: LivePillNotificationManager by lazy {
        LivePillNotificationManager(application)
    }
    val playerController: PlayerController by lazy {
        PlayerController(
            context = application,
            repository = libraryRepository,
            audioFxEngine = audioFxEngine,
            audioFocusManager = audioFocusManager,
            livePillNotificationManager = livePillNotificationManager,
        )
    }
}

class VeloPlayApp : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        installCrashReporter(this)
        super.onCreate()
        val isDebuggable = BuildConfig.DEBUG ||
            ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0)
        if (isDebuggable) {
            runCatching {
                StrictMode.setThreadPolicy(
                    StrictMode.ThreadPolicy.Builder()
                        .detectDiskReads()
                        .detectDiskWrites()
                        .detectNetwork()
                        .penaltyLog()
                        .build(),
                )
                StrictMode.setVmPolicy(
                    StrictMode.VmPolicy.Builder()
                        .detectLeakedClosableObjects()
                        .detectLeakedSqlLiteObjects()
                        .penaltyLog()
                        .build(),
                )
            }
        }
        container = AppContainer(this)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) {
                startedActivityCount++
                isInForeground = startedActivityCount > 0
                startAnrWatchdog(this@VeloPlayApp)
            }
            override fun onActivityResumed(activity: Activity) {
                isInForeground = true
                startAnrWatchdog(this@VeloPlayApp)
            }
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) {
                startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                isInForeground = startedActivityCount > 0
                if (!isInForeground) {
                    stopAnrWatchdog()
                }
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })

        // Read historical ANR exit reasons off the main thread (API 30+)
        ioExecutor.execute {
            collectHistoricalAnrExitReasons(this@VeloPlayApp)
        }
    }

    /**
     * Configure Coil with bounded parallelism, capped memory (15% of RAM) & disk cache (128 MB)
     * so fast scrolling across 10,000+ media items stays smooth without ANRs or OOMs.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun newImageLoader(): ImageLoader {
        val boundedIo = Dispatchers.IO.limitedParallelism(2)
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
                add(AudioArtworkFetcher.Factory(this@VeloPlayApp))
            }
            .fetcherDispatcher(boundedIo)
            .decoderDispatcher(boundedIo)
            .transformationDispatcher(Dispatchers.Default.limitedParallelism(2))
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("media_thumb_cache"))
                    .maxSizeBytes(128L * 1024L * 1024L)
                    .build()
            }
            .allowHardware(true)
            .crossfade(false)
            .build()
    }

    companion object {
        private const val TAG = "VeloPlayCrash"
        private const val ANR_TAG = "VeloPlayANR"
        private const val CRASH_FILE_NAME = "last_crash.txt"
        private const val ANR_FILE_NAME = "last_anr.txt"
        private const val ANR_PREFS_NAME = "veloplay_anr_meta"
        private const val KEY_LAST_EXIT_TS = "last_recorded_anr_exit_ts"
        private const val WATCHDOG_INTERVAL_MS = 1000L
        private const val WATCHDOG_TIMEOUT_MS = 3000L
        private const val MAX_LOG_BYTES = 120_000L

        private val ioExecutor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "VeloPlay-StartupIO").apply { isDaemon = true }
        }

        private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
        private val anrFileLock = Any()
        private val watchdogRunning = AtomicBoolean(false)
        private val watchdogPongPending = AtomicBoolean(false)
        private val watchdogPingSentAtMs = AtomicLong(0L)
        private val watchdogReportedForStall = AtomicBoolean(false)
        private val _anrEventVersion = MutableStateFlow(0L)
        val anrEventVersion: StateFlow<Long> = _anrEventVersion.asStateFlow()
        @Volatile
        private var watchdogThread: Thread? = null

        @Volatile
        private var slowMainThreadLoggingEnabled: Boolean = false

        @Volatile
        private var crashReporterInstalled: Boolean = false

        @Volatile
        private var startedActivityCount: Int = 0

        @Volatile
        var isInForeground: Boolean = false
            private set

        @OptIn(coil.annotation.ExperimentalCoilApi::class)
        fun clearThumbnailCache(context: Context): Long {
            return runCatching {
                val loader = coil.Coil.imageLoader(context)
                val diskBytes = loader.diskCache?.size ?: 0L
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
                diskBytes
            }.getOrDefault(0L)
        }

        /**
         * Clears thumbnail cache, temporary cacheDir files, and stale oversized logs off the main thread.
         */
        @OptIn(coil.annotation.ExperimentalCoilApi::class)
        fun clearAllAppCache(context: Context): Long {
            var freed = clearThumbnailCache(context)
            runCatching {
                context.cacheDir?.listFiles()?.forEach { entry ->
                    if (entry.name == "media_thumb_cache") return@forEach
                    freed += computeSize(entry)
                    entry.deleteRecursively()
                }
            }
            runCatching {
                val anr = anrFile(context)
                if (anr.exists() && anr.length() > MAX_LOG_BYTES) {
                    freed += anr.length()
                    anr.delete()
                }
            }
            return freed
        }

        private fun computeSize(file: File): Long {
            return runCatching {
                if (file.isFile) file.length()
                else file.listFiles()?.sumOf { computeSize(it) } ?: 0L
            }.getOrDefault(0L)
        }

        fun getThumbnailCacheBytes(context: Context): Long {
            return runCatching {
                var total = coil.Coil.imageLoader(context).diskCache?.size ?: 0L
                context.cacheDir?.listFiles()?.forEach { entry ->
                    if (entry.name != "media_thumb_cache") {
                        total += computeSize(entry)
                    }
                }
                total
            }.getOrDefault(0L)
        }

        fun setSlowMainThreadLoggingEnabled(enabled: Boolean) {
            slowMainThreadLoggingEnabled = enabled
            val looper = Looper.getMainLooper()
            mainHandler.post {
                if (!enabled) {
                    looper.setMessageLogging(null)
                    return@post
                }
                var dispatchStartMs = 0L
                var currentMsg = ""
                looper.setMessageLogging(object : Printer {
                    override fun println(x: String?) {
                        if (x == null) return
                        if (x.startsWith(">>>>> Dispatching to")) {
                            dispatchStartMs = SystemClock.uptimeMillis()
                            currentMsg = x.take(180)
                        } else if (x.startsWith("<<<<< Finished to") && dispatchStartMs > 0L) {
                            val durationMs = SystemClock.uptimeMillis() - dispatchStartMs
                            if (durationMs > 100L) {
                                Log.w(ANR_TAG, "Slow main-thread work (${durationMs}ms): $currentMsg")
                            }
                            dispatchStartMs = 0L
                        }
                    }
                })
            }
        }

        private fun resolveBaseDir(context: Context): File {
            val externalDir = runCatching { context.getExternalFilesDir(null) }.getOrNull()
            return if (externalDir != null && (externalDir.exists() || externalDir.mkdirs())) {
                externalDir
            } else {
                context.filesDir
            }
        }

        private fun crashFile(context: Context): File = File(resolveBaseDir(context), CRASH_FILE_NAME)
        private fun anrFile(context: Context): File = File(resolveBaseDir(context), ANR_FILE_NAME)

        @Synchronized
        private fun startAnrWatchdog(context: Context) {
            if (watchdogRunning.get() && watchdogThread?.isAlive == true) return
            val appContext = context.applicationContext ?: context
            watchdogRunning.set(true)
            watchdogPongPending.set(false)
            watchdogPingSentAtMs.set(0L)
            watchdogReportedForStall.set(false)
            val pingRunnable = Runnable {
                watchdogPongPending.set(false)
                watchdogReportedForStall.set(false)
            }
            val thread = Thread({
                while (watchdogRunning.get() && isInForeground) {
                    val now = SystemClock.uptimeMillis()
                    if (watchdogPongPending.compareAndSet(false, true)) {
                        watchdogPingSentAtMs.set(now)
                        mainHandler.post(pingRunnable)
                    } else {
                        val elapsed = now - watchdogPingSentAtMs.get()
                        if (elapsed >= WATCHDOG_TIMEOUT_MS &&
                            watchdogReportedForStall.compareAndSet(false, true)
                        ) {
                            appendAnrSnapshot(
                                appContext,
                                "Watchdog stall (${elapsed}ms >= ${WATCHDOG_TIMEOUT_MS}ms)",
                            )
                        }
                    }
                    try {
                        Thread.sleep(WATCHDOG_INTERVAL_MS)
                    } catch (_: InterruptedException) {
                        break
                    }
                }
                watchdogRunning.set(false)
            }, "VeloPlay-ANRWatchdog").apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY
            }
            watchdogThread = thread
            thread.start()
        }

        @Synchronized
        private fun stopAnrWatchdog() {
            watchdogRunning.set(false)
            watchdogPongPending.set(false)
            watchdogReportedForStall.set(false)
            watchdogThread?.interrupt()
            watchdogThread = null
        }

        private fun appendAnrTextLocked(context: Context, text: String) {
            val file = anrFile(context)
            if (file.exists() && file.length() > MAX_LOG_BYTES) {
                val tail = file.readText().takeLast(32_000)
                file.writeText(tail)
            }
            file.appendText(text)
        }

        private fun appendAnrSnapshot(context: Context, reason: String) {
            runCatching {
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val mainThread = Looper.getMainLooper().thread
                val report = buildString {
                    appendLine()
                    appendLine("==== ANR DETECTED ($timestamp) ====")
                    appendLine("Reason: $reason")
                    appendLine("Model: ${Build.MANUFACTURER} ${Build.MODEL}")
                    appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                    appendLine("App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    appendLine("--- Main Thread (${mainThread.name} / ${mainThread.state}) ---")
                    mainThread.stackTrace.forEach { el -> appendLine("    at $el") }
                    appendLine("--- All Threads ---")
                    val allStacks = Thread.getAllStackTraces()
                    for ((t, trace) in allStacks) {
                        if (t == mainThread) continue
                        appendLine("Thread: ${t.name} (${t.state})")
                        trace.take(20).forEach { el -> appendLine("    at $el") }
                    }
                }
                synchronized(anrFileLock) {
                    appendAnrTextLocked(context, report)
                }
                _anrEventVersion.value = System.currentTimeMillis()
                Log.e(ANR_TAG, "Saved ANR snapshot to ${anrFile(context).absolutePath}")
            }
        }

        private fun collectHistoricalAnrExitReasons(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
            runCatching {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
                val prefs = context.getSharedPreferences(ANR_PREFS_NAME, Context.MODE_PRIVATE)
                val lastRecorded = prefs.getLong(KEY_LAST_EXIT_TS, 0L)
                var maxSeen = lastRecorded
                val reasons = am.getHistoricalProcessExitReasons(null, 0, 5)
                val buf = StringBuilder()
                val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                for (info in reasons) {
                    if (info.reason == ApplicationExitInfo.REASON_ANR && info.timestamp > lastRecorded) {
                        if (info.timestamp > maxSeen) maxSeen = info.timestamp
                        buf.appendLine()
                        buf.appendLine("==== SYSTEM EXIT ANR (${fmt.format(Date(info.timestamp))}) ====")
                        buf.appendLine("Description: ${info.description ?: "ANR"}")
                        val traceText = runCatching {
                            info.traceInputStream?.bufferedReader()?.use { reader ->
                                reader.readText().take(24_000)
                            }
                        }.getOrNull()
                        if (!traceText.isNullOrBlank()) {
                            buf.appendLine(traceText)
                        } else {
                            buf.appendLine("(No system trace stream available)")
                        }
                    }
                }
                if (buf.isNotEmpty()) {
                    synchronized(anrFileLock) {
                        appendAnrTextLocked(context, buf.toString())
                    }
                    prefs.edit().putLong(KEY_LAST_EXIT_TS, maxSeen).apply()
                    _anrEventVersion.value = System.currentTimeMillis()
                }
            }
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

        fun readLastAnr(context: Context): String? {
            return runCatching {
                val primary = anrFile(context)
                if (primary.exists() && primary.length() > 0L) {
                    return@runCatching primary.readText().takeLast(24_000)
                }
                val fallback = File(context.filesDir, ANR_FILE_NAME)
                if (fallback.exists() && fallback.length() > 0L) {
                    return@runCatching fallback.readText().takeLast(24_000)
                }
                null
            }.getOrNull()
        }

        fun lastAnrTimestampMs(context: Context): Long {
            return runCatching {
                val primary = anrFile(context)
                if (primary.exists() && primary.length() > 0L) return@runCatching primary.lastModified()
                val fallback = File(context.filesDir, ANR_FILE_NAME)
                if (fallback.exists() && fallback.length() > 0L) return@runCatching fallback.lastModified()
                0L
            }.getOrDefault(0L)
        }

        fun clearLastAnr(context: Context) {
            synchronized(anrFileLock) {
                runCatching { anrFile(context).takeIf { it.exists() }?.delete() }
                runCatching { File(context.filesDir, ANR_FILE_NAME).takeIf { it.exists() }?.delete() }
            }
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
