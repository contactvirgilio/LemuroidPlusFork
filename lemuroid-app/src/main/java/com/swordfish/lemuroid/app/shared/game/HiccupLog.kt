package com.swordfish.lemuroid.app.shared.game

import android.content.Context
import android.os.Debug
import android.os.SystemClock
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Hiccup log (owner, 2026-12-23): writes Lemuroid/Logs/hiccups.txt while a game runs, to find
 * the short stutters seen every 10-15 seconds.
 *
 * Each slow frame (more than [SLOW_FRAME_MILLIS] since the previous one) gets a line with:
 * - gap: time since the previous frame; step: time the core and drawing took in this frame
 *   (a long step points at the core, a long gap with a short step at something else holding the
 *   phone or the GL thread),
 * - gc: garbage collections since the previous line (Android pausing the app to free memory),
 * - what the app did in the second before (picture capture, auto-save, ...).
 * Every minute a summary line counts frames and slow frames. The file keeps the last ~200 KB.
 */
object HiccupLog {
    // 25: also catches a single dropped frame (33 ms at 60 Hz), the first log showed only those.
    private const val SLOW_FRAME_MILLIS = 25L
    private const val SUMMARY_MILLIS = 60_000L
    private const val MAX_BYTES = 200_000L
    private const val EVENT_WINDOW_MILLIS = 1_000L

    private val writer = Executors.newSingleThreadExecutor()
    private val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    @Volatile private var file: File? = null
    private val events = ArrayDeque<Pair<Long, String>>()
    private var lastGcCount = gcCount()
    private var frames = 0
    private var slow = 0
    private var worst = 0L
    private var summaryAt = 0L

    fun start(
        context: Context,
        label: String,
    ) {
        file = folder(context)?.let { File(it, "hiccups.txt") }
        lastGcCount = gcCount()
        frames = 0
        slow = 0
        worst = 0L
        summaryAt = SystemClock.uptimeMillis()
        write("---- ${time.format(Date())} start: $label")
        lastExit(context)
        catchCrashes()
    }

    /**
     * Why the game's process ended last time, as Android recorded it (Android 11+): a native crash
     * in a core, the app's own crash, Android freeing memory, an ANR... (owner: the game closed to
     * Lemuroid's home with no message, 2026-12-23).
     */
    private fun lastExit(context: Context) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) return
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
            write(
                "last game exit: ${time.format(Date(exit.timestamp))} $reason, status ${exit.status}, " +
                    "memory ${exit.pss / 1024} MB" + (exit.description?.let { " ($it)" } ?: ""),
            )
            // A native crash comes with Android's crash report (where in the code it died): kept next
            // to the log as last-crash.tombstone, once per crash.
            if (exit.reason == android.app.ApplicationExitInfo.REASON_CRASH_NATIVE &&
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
            ) {
                val target = file?.parentFile?.let { File(it, "last-crash-${exit.timestamp}.tombstone") }
                if (target != null && !target.exists()) {
                    exit.traceInputStream?.use { input -> target.outputStream().use { input.copyTo(it) } }
                    if (target.exists()) write("crash report saved: ${target.name}")
                }
            }
        }
    }

    @Volatile private var crashHandlerSet = false

    /**
     * A crash in the app's own code is written to the log (owner saw a crash, 2026-12-23), straight
     * away since the app is about to close. A crash inside a core (native code) leaves no line here:
     * a log that just stops points there.
     */
    private fun catchCrashes() {
        if (crashHandlerSet) return
        crashHandlerSet = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                file?.appendText(
                    "${time.format(Date())} CRASH on ${thread.name}: ${android.util.Log.getStackTraceString(error)}\n",
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun stop() {
        write("---- ${time.format(Date())} stop")
        file = null
    }

    /** A core error that closes the game. */
    fun error(message: String) {
        runCatching { file?.appendText("${time.format(Date())} ERROR $message\n") }
    }

    /** Something the app did that could cause a stutter; shown on slow frames right after it. */
    fun note(event: String) {
        if (file == null) return
        synchronized(events) {
            events.addLast(SystemClock.uptimeMillis() to event)
            while (events.size > 20) events.removeFirst()
        }
    }

    /** Called on the GL thread after every frame. */
    fun onFrame(
        gapMillis: Long,
        stepMillis: Long,
    ) {
        if (file == null) return
        // A pause (menu, Home) isn't a hiccup.
        if (gapMillis > 2_000) return
        frames++
        if (gapMillis > worst) worst = gapMillis
        val now = SystemClock.uptimeMillis()
        if (gapMillis > SLOW_FRAME_MILLIS) {
            slow++
            val gc = gcCount()
            val gcs = gc - lastGcCount
            lastGcCount = gc
            val recent =
                synchronized(events) {
                    events.filter { now - it.first <= EVENT_WINDOW_MILLIS }.joinToString(", ") { it.second }
                }
            write(
                "${time.format(Date())} slow frame: gap ${gapMillis}ms step ${stepMillis}ms gc $gcs" +
                    (if (recent.isNotEmpty()) " | before: $recent" else ""),
            )
        }
        if (now - summaryAt >= SUMMARY_MILLIS) {
            write("${time.format(Date())} minute: $frames frames, $slow slow, worst gap ${worst}ms")
            summaryAt = now
            frames = 0
            slow = 0
            worst = 0L
        }
    }

    private fun gcCount(): Long = runCatching { Debug.getRuntimeStat("art.gc.gc-count").toLong() }.getOrDefault(0L)

    private fun write(line: String) {
        val target = file ?: return
        writer.execute {
            runCatching {
                if (target.length() > MAX_BYTES) {
                    val keep = target.readText().takeLast((MAX_BYTES / 2).toInt())
                    target.writeText(keep.substringAfter('\n'))
                }
                target.appendText(line + "\n")
            }
        }
    }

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
