package com.swordfish.lemuroid.app.shared.game

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.SystemClock
import com.swordfish.lemuroid.BuildConfig
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Hiccup log (owner, 2026-12-23; rebuilt to stay out of the game's way, 2026-12-24):
 * Lemuroid/Logs/hiccups.txt while a game runs.
 *
 * The game's drawing thread only bumps counters and copies numbers into a fixed ring: no text, no
 * dates, no memory allocated, no file access. A separate low-priority thread reads them once a
 * second, writes the lines, and saves to the file every 10 seconds (and right away on pause, stop,
 * errors and crashes).
 *
 * What it records:
 * - slow frames (more than [SLOW_FRAME_MILLIS] since the previous one): gap, step (time the core
 *   and drawing took), garbage collections in that second, and what happened in the second before;
 * - a timeline: menu opened / closed, game paused / resumed, screen surface created / changed /
 *   destroyed, phone heating up (thermal), Android short on memory, auto-saves, core options;
 * - audio gaps / cuts / late audio, each second they happen;
 * - every minute: frames, average fps, how slow frames spread (25-34, 34-50, 50+ ms), worst gap,
 *   audio, heat level and battery;
 * - at start: phone, Android, app version, screen refresh rate, battery saver, and why the game
 *   closed last time (with the crash report for a native crash).
 * The file keeps the last ~200 KB.
 */
object HiccupLog {
    /** Settings > Advanced switch, off by default (owner, 2026-12-26): turned on to catch a problem. */
    const val KEY = "pref_key_hiccup_log"

    fun enabled(context: Context): Boolean =
        runCatching {
            com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper.getSharedPreferences(context.applicationContext).getBoolean(KEY, false)
        }.getOrDefault(false)

    // 25: also catches a single dropped frame (33 ms at 60 Hz).
    private const val SLOW_FRAME_MILLIS = 25L
    private const val SUMMARY_MILLIS = 60_000L
    private const val FLUSH_MILLIS = 10_000L
    private const val MAX_BYTES = 200_000L
    private const val EVENT_WINDOW_MILLIS = 1_000L
    private const val RING = 256

    private val writer =
        Executors.newSingleThreadScheduledExecutor { r ->
            Thread({
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
                r.run()
            }, "HiccupLog").apply { isDaemon = true }
        }
    private val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    @Volatile private var file: File? = null
    @Volatile private var running = false
    private var ticker: ScheduledFuture<*>? = null
    private var appContext: Context? = null

    // Written only by the GL thread (plain fields); read once a second by the writer thread.
    // A count read a frame late is fine for a log.
    @Volatile private var frames = 0
    @Volatile private var worst = 0L
    @Volatile private var slow25 = 0
    @Volatile private var slow34 = 0
    @Volatile private var slow50 = 0
    @Volatile private var activeMillis = 0L
    @Volatile private var skipNextFrame = false

    // Slow frames: when (uptime ms), gap, step. The GL thread writes, then moves [ringHead].
    private val ringAt = LongArray(RING)
    private val ringGap = LongArray(RING)
    private val ringStep = LongArray(RING)
    @Volatile private var ringHead = 0
    private var ringTail = 0

    // Writer thread only.
    private val pending = StringBuilder()
    private var lastFlush = 0L
    private var summaryAt = 0L
    private var lastFrames = 0
    private var lastActive = 0L
    private var last25 = 0
    private var last34 = 0
    private var last50 = 0
    private var lastGc = 0L
    private var gcThisSecond = 0L
    private var lastAudio = IntArray(3)
    private var audioMinute = IntArray(3)
    @Volatile private var audioStats: (() -> IntArray)? = null

    private val events = ArrayDeque<Pair<Long, String>>()

    // Sound silenced (muted or fast forward): Android then reports a steady ~38 "gaps" a second,
    // which aren't hiccups (ICO, owner's log 2026-12-25), so sound isn't counted meanwhile.
    @Volatile private var soundOn = true

    // Game on screen: screen refresh changes are only noted then (in the background Android
    // switches 60/90/120 Hz all the time).
    @Volatile private var visible = false

    fun start(
        context: Context,
        label: String,
        audio: (() -> IntArray)? = null,
    ) {
        val app = context.applicationContext
        appContext = app
        audioStats = audio
        writer.execute {
            file = folder(app)?.let { File(it, "hiccups.txt") }
            pending.setLength(0)
            frames = 0
            worst = 0L
            slow25 = 0
            slow34 = 0
            slow50 = 0
            lastFrames = 0
            lastActive = 0L
            last25 = 0
            last34 = 0
            last50 = 0
            ringTail = ringHead
            lastAudio = runCatching { audio?.invoke() }.getOrNull()?.takeIf { it.size >= 3 } ?: IntArray(3)
            audioMinute = IntArray(3)
            lastGc = gcCount()
            visible = true
            summaryAt = SystemClock.uptimeMillis()
            lastFlush = summaryAt
            line("---- ${stamp()} start: $label")
            line("phone: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}, app ${BuildConfig.VERSION_NAME}" + screen(app) + power(app))
            lastExit(app)
            flush()
            running = true
        }
        catchCrashes()
        watchPhone(app)
        ticker?.cancel(false)
        ticker = writer.scheduleWithFixedDelay({ runCatching { tick() } }, 1, 1, TimeUnit.SECONDS)
    }

    fun stop() {
        ticker?.cancel(false)
        ticker = null
        writer.execute {
            if (!running) return@execute
            running = false
            drain(SystemClock.uptimeMillis())
            line("---- ${stamp()} stop")
            flush()
            file = null
        }
    }

    /** A core error that closes the game: written straight away. */
    fun error(message: String) {
        writer.execute {
            line("${stamp()} ERROR $message")
            flush()
        }
    }

    /**
     * Something the app did. It gets its own timeline line, and is shown on slow frames right after
     * it. Quiet notes (frequent ones, like the shortcut bar) only show on slow frames.
     */
    fun note(
        event: String,
        quiet: Boolean = false,
    ) {
        if (!running) return
        val now = SystemClock.uptimeMillis()
        synchronized(events) {
            events.addLast(now to event)
            while (events.size > 30) events.removeFirst()
        }
        if (!quiet) writer.execute { line("${stamp()} $event") }
    }

    /** Sound on or silenced, noted when it changes. */
    fun soundPlaying(
        playing: Boolean,
        why: String,
    ) {
        if (playing == soundOn) return
        soundOn = playing
        note(if (playing) "sound on" else "sound off ($why)")
    }

    /** Game paused (menu, Home, screen off): saved to the file now, in case it doesn't come back. */
    fun paused(why: String) {
        visible = false
        note(why)
        writer.execute { flush() }
    }

    /**
     * Game back on screen: the first frame's gap holds the time spent in the menu or Home, not a
     * hiccup (it showed as "gap 1552ms" after the menu, owner 2026-12-24).
     */
    fun resumed(why: String) {
        skipNextFrame = true
        visible = true
        note(why)
    }

    /** Called on the GL thread after every frame: counters and numbers only. */
    fun onFrame(
        gapMillis: Long,
        stepMillis: Long,
    ) {
        if (!running) return
        // A pause (menu, Home) isn't a hiccup.
        if (gapMillis > 2_000) return
        if (skipNextFrame) {
            skipNextFrame = false
            return
        }
        frames++
        activeMillis += gapMillis
        if (gapMillis > worst) worst = gapMillis
        if (gapMillis <= SLOW_FRAME_MILLIS) return
        when {
            gapMillis < 34 -> slow25++
            gapMillis < 50 -> slow34++
            else -> slow50++
        }
        val head = ringHead
        val slot = head % RING
        ringAt[slot] = SystemClock.uptimeMillis()
        ringGap[slot] = gapMillis
        ringStep[slot] = stepMillis
        ringHead = head + 1
    }

    // ---- Writer thread

    private fun tick() {
        if (!running) return
        val now = SystemClock.uptimeMillis()
        val gc = gcCount()
        gcThisSecond = gc - lastGc
        lastGc = gc
        drain(now)
        checkAudio(now)
        if (now - summaryAt >= SUMMARY_MILLIS) summary(now)
        if (now - lastFlush >= FLUSH_MILLIS) flush()
    }

    private fun drain(now: Long) {
        val head = ringHead
        if (head - ringTail > RING) ringTail = head - RING
        while (ringTail < head) {
            val slot = ringTail % RING
            val at = ringAt[slot]
            val recent = recentEvents(at, EVENT_WINDOW_MILLIS)
            line(
                "${stamp(at, now)} slow frame: gap ${ringGap[slot]}ms step ${ringStep[slot]}ms gc $gcThisSecond" +
                    (if (recent.isNotEmpty()) " | before: $recent" else ""),
            )
            ringTail++
        }
    }

    private fun summary(now: Long) {
        val f = frames
        val s25 = slow25
        val s34 = slow34
        val s50 = slow50
        val count = f - lastFrames
        // fps over the time the game was running: menu and Home time left out (owner, 2026-12-24).
        val active = activeMillis
        val seconds = ((active - lastActive) / 1000f).coerceAtLeast(0.001f)
        lastActive = active
        if (count == 0) {
            summaryAt = now
            return
        }
        line(
            "${stamp()} minute: $count frames in ${"%.0f".format(Locale.US, seconds)} s played (${"%.1f".format(Locale.US, count / seconds)} fps), " +
                "slow ${s25 - last25} / ${s34 - last34} / ${s50 - last50} (25-34 / 34-50 / 50+ ms), worst gap ${worst}ms" +
                (if (soundOn) " | audio gaps ${audioMinute[0]}, cut ${audioMinute[1]}, late ${audioMinute[2]}" else " | sound off") +
                // Vulkan games: the emulator goes on while the GPU draws, or stands still for it.
                when (lastAudio.getOrNull(3)) {
                    1 -> " | vulkan waits"
                    2 -> " | vulkan overlapped"
                    else -> ""
                } +
                (appContext?.let { heatAndBattery(it) } ?: ""),
        )
        lastFrames = f
        last25 = s25
        last34 = s34
        last50 = s50
        worst = 0L
        audioMinute = IntArray(3)
        summaryAt = now
    }

    /** A line for each second with sound gaps (game too slow), cuts (too much) or late audio. */
    private fun checkAudio(now: Long) {
        val stats = runCatching { audioStats?.invoke() }.getOrNull() ?: return
        if (stats.size < 3) return
        val delta = IntArray(3) { (stats[it] - lastAudio[it]).coerceAtLeast(0) }
        lastAudio = stats
        if (!soundOn) return
        for (i in 0 until 3) audioMinute[i] += delta[i]
        if (delta.all { it == 0 }) return
        val recent = recentEvents(now, EVENT_WINDOW_MILLIS * 2)
        line(
            "${stamp()} audio: gaps ${delta[0]}, cut ${delta[1]}, late ${delta[2]}" +
                (if (recent.isNotEmpty()) " | before: $recent" else ""),
        )
    }

    private fun recentEvents(
        at: Long,
        window: Long,
    ): String =
        synchronized(events) {
            events.filter { it.first <= at && at - it.first <= window }.map { it.second }
        }.let { list ->
            // Core options come in batches (8 for PS2): one short entry instead of every name.
            val options = list.count { it.startsWith("core option ") }
            if (options <= 2) {
                list.joinToString(", ")
            } else {
                (list.filterNot { it.startsWith("core option ") } + "$options core options").joinToString(", ")
            }
        }

    private fun line(text: String) {
        if (file == null) return
        pending.append(text).append('\n')
    }

    private fun flush() {
        lastFlush = SystemClock.uptimeMillis()
        val target = file ?: return
        if (pending.isEmpty()) return
        runCatching {
            if (target.length() > MAX_BYTES) {
                val keep = target.readText().takeLast((MAX_BYTES / 2).toInt())
                target.writeText(keep.substringAfter('\n'))
            }
            target.appendText(pending.toString())
        }
        pending.setLength(0)
    }

    /** Clock time of an uptime moment (slow frames are written up to a second after they happen). */
    private fun stamp(
        at: Long = 0L,
        now: Long = 0L,
    ): String = time.format(Date(System.currentTimeMillis() - (if (at == 0L) 0L else now - at)))

    // ---- Phone state

    @Volatile private var phoneWatched = false

    /** Heat level and low-memory warnings, as Android reports them (no polling). */
    private fun watchPhone(context: Context) {
        if (phoneWatched) return
        phoneWatched = true
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.getSystemService(PowerManager::class.java)?.addThermalStatusListener(writer) { status ->
                    note("phone heat: ${heatName(status)}")
                }
            }
            // Screen refresh rate changes (it went to 90/120 Hz after turning the phone, 2026-12-24).
            context.getSystemService(android.hardware.display.DisplayManager::class.java)?.let { displays ->
                var lastHz = displays.getDisplay(0)?.mode?.refreshRate ?: 0f
                displays.registerDisplayListener(
                    object : android.hardware.display.DisplayManager.DisplayListener {
                        override fun onDisplayChanged(displayId: Int) {
                            val hz = displays.getDisplay(displayId)?.mode?.refreshRate ?: return
                            if (displayId != 0 || kotlin.math.abs(hz - lastHz) < 1f) return
                            lastHz = hz
                            if (visible) note("screen refresh ${"%.0f".format(Locale.US, hz)} Hz")
                        }

                        override fun onDisplayAdded(displayId: Int) = Unit

                        override fun onDisplayRemoved(displayId: Int) = Unit
                    },
                    android.os.Handler(android.os.Looper.getMainLooper()),
                )
            }
            context.registerComponentCallbacks(
                object : ComponentCallbacks2 {
                    override fun onTrimMemory(level: Int) {
                        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW &&
                            level < ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
                        ) {
                            note("Android low on memory ($level)")
                        }
                    }

                    override fun onConfigurationChanged(newConfig: Configuration) = Unit

                    @Deprecated("Deprecated in Java")
                    override fun onLowMemory() = note("Android out of memory")
                },
            )
        }
    }

    private fun heatName(status: Int): String =
        when (status) {
            PowerManager.THERMAL_STATUS_NONE -> "normal"
            PowerManager.THERMAL_STATUS_LIGHT -> "warm"
            PowerManager.THERMAL_STATUS_MODERATE -> "hot, may slow down"
            PowerManager.THERMAL_STATUS_SEVERE -> "very hot, slowing down"
            PowerManager.THERMAL_STATUS_CRITICAL -> "critical"
            PowerManager.THERMAL_STATUS_EMERGENCY, PowerManager.THERMAL_STATUS_SHUTDOWN -> "shutting down"
            else -> "level $status"
        }

    private fun heatAndBattery(context: Context): String =
        runCatching {
            val power = context.getSystemService(PowerManager::class.java)
            val heat =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && power != null) ", heat ${heatName(power.currentThermalStatus)}" else ""
            val battery =
                context.getSystemService(android.os.BatteryManager::class.java)
                    ?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    ?.takeIf { it > 0 }
                    ?.let { ", battery $it%" } ?: ""
            heat + battery
        }.getOrDefault("")

    private fun screen(context: Context): String =
        runCatching {
            val display = context.getSystemService(android.hardware.display.DisplayManager::class.java)?.getDisplay(0) ?: return ""
            val mode = display.mode
            ", screen ${mode.physicalWidth}x${mode.physicalHeight} ${"%.0f".format(Locale.US, mode.refreshRate)} Hz"
        }.getOrDefault("")

    private fun power(context: Context): String =
        runCatching {
            val power = context.getSystemService(PowerManager::class.java) ?: return ""
            (if (power.isPowerSaveMode) ", battery saver ON" else "") + (heatAndBattery(context))
        }.getOrDefault("")

    /**
     * Why the game's process ended last time, as Android recorded it (Android 11+), plus the crash
     * report for a native crash (owner: the game closed to Lemuroid's home with no message, 2026-12-23).
     */
    private fun lastExit(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        runCatching {
            val manager = context.getSystemService(android.app.ActivityManager::class.java) ?: return
            val exit = manager.getHistoricalProcessExitReasons(context.packageName, 0, 5).firstOrNull { it.processName.endsWith(":game") } ?: return
            val reason =
                when (exit.reason) {
                    android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> "native crash (inside a core or the emulator)"
                    android.app.ApplicationExitInfo.REASON_CRASH -> "app crash"
                    android.app.ApplicationExitInfo.REASON_LOW_MEMORY -> "Android freed memory"
                    android.app.ApplicationExitInfo.REASON_ANR -> "not responding (ANR)"
                    android.app.ApplicationExitInfo.REASON_SIGNALED -> "killed by a signal"
                    android.app.ApplicationExitInfo.REASON_EXIT_SELF -> "closed normally"
                    android.app.ApplicationExitInfo.REASON_USER_REQUESTED -> "closed by the user"
                    android.app.ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "too much CPU / resources"
                    else -> "reason ${exit.reason}"
                }
            line(
                "last game exit: ${time.format(Date(exit.timestamp))} $reason, status ${exit.status}, " +
                    "memory ${exit.pss / 1024} MB" + (exit.description?.let { " ($it)" } ?: ""),
            )
            if (exit.reason == android.app.ApplicationExitInfo.REASON_CRASH_NATIVE &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            ) {
                val target = file?.parentFile?.let { File(it, "last-crash-${exit.timestamp}.tombstone") }
                if (target != null && !target.exists()) {
                    exit.traceInputStream?.use { input -> target.outputStream().use { input.copyTo(it) } }
                    if (target.exists()) line("crash report saved: ${target.name}")
                }
            }
        }
    }

    @Volatile private var crashHandlerSet = false

    /** A crash in the app's own code: what's pending plus the crash, written on the spot. */
    private fun catchCrashes() {
        if (crashHandlerSet) return
        crashHandlerSet = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val text = synchronized(pending) { pending.toString() }
                file?.appendText(text + "${time.format(Date())} CRASH on ${thread.name}: ${android.util.Log.getStackTraceString(error)}\n")
            }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun gcCount(): Long = runCatching { Debug.getRuntimeStat("art.gc.gc-count").toLong() }.getOrDefault(0L)

    private fun folder(context: Context): File? {
        val public =
            if (DirectoriesManager.hasPublicStorageAccess(context)) {
                File(DirectoriesManager.getPublicRootDirectory(), "Logs").takeIf { it.isDirectory || it.mkdirs() }
            } else {
                null
            }
        return public ?: File(context.getExternalFilesDir(null) ?: context.filesDir, "Logs").takeIf { it.isDirectory || it.mkdirs() }
    }
}
