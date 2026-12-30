package com.swordfish.lemuroid.app.shared

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.documentfile.provider.DocumentFile
import com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lemuroid Plus crash log (2026-11-22): when something crashes, a text file with what happened is
 * written to Lemuroid/logs (or a "LemuroidPlus logs" folder inside the games folder, or the app's own files if no games
 * folder is set). Nothing runs until a crash happens, so it costs nothing while playing.
 */
object CrashLog {
    private const val FOLDER = "LemuroidPlus logs"
    private const val KEEP = 10

    @Volatile
    var currentGame: String? = null

    /** Catches crashes in any process the app runs, then lets Android handle them as before. */
    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            write(app, error, "Crash in ${thread.name}")
            previous?.uncaughtException(thread, error)
        }
        startFreezeWatch(app)
    }

    private const val FREEZE_MILLIS = 6_000L

    /**
     * Freezes leave no crash, and if the app is closed by hand Android keeps no record either. A small
     * background check asks the screen thread to answer once a second; if it stays stuck for 6 seconds,
     * what every thread is doing is written to a "freeze-" log right away, once per freeze
     * (owner, 2026-12-15).
     */
    private fun startFreezeWatch(context: Context) {
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        val screens = ScreensOnShow().also { (context as? android.app.Application)?.registerActivityLifecycleCallbacks(it) }
        Thread({
            val lastAnswer = java.util.concurrent.atomic.AtomicLong(android.os.SystemClock.uptimeMillis())
            var reported = false
            while (true) {
                if (screens.waitUntilNeeded()) {
                    lastAnswer.set(android.os.SystemClock.uptimeMillis())
                    reported = false
                }
                main.post { lastAnswer.set(android.os.SystemClock.uptimeMillis()) }
                val before = android.os.SystemClock.uptimeMillis()
                runCatching { Thread.sleep(1_000L) }
                val now = android.os.SystemClock.uptimeMillis()
                // If this 1 s nap itself took much longer, Android paused the whole app (it does that
                // to apps in the background): not a freeze, so start counting again (owner's logs,
                // 2026-12-18, showed 200+ s "freezes" right after leaving a game).
                if (now - before > 3_000L) {
                    lastAnswer.set(now)
                    reported = false
                    continue
                }
                val stuck = now - lastAnswer.get()
                if (stuck >= FREEZE_MILLIS && !reported) {
                    reported = true
                    runCatching { writeFreeze(context, stuck) }
                } else if (stuck < FREEZE_MILLIS) {
                    reported = false
                }
            }
        }, "LemuroidPlus-freeze-watch").apply { isDaemon = true }.start()
    }

    /**
     * Lets the freeze check sleep while the app isn't on screen (owner, 2026-12-30): as the home app it
     * is nearly always running. It stays awake a while after the last screen, for what closing a game does.
     */
    private class ScreensOnShow : android.app.Application.ActivityLifecycleCallbacks {
        private val lock = Object()
        private var started = 0
        private var needed = true
        private var lastSeen = android.os.SystemClock.uptimeMillis()

        /** Returns true after having slept. */
        fun waitUntilNeeded(): Boolean =
            synchronized(lock) {
                if (started > 0 || android.os.SystemClock.uptimeMillis() - lastSeen < STAY_AWAKE_MILLIS) return false
                needed = false
                while (!needed) lock.wait()
                true
            }

        private fun wake(more: Int) {
            synchronized(lock) {
                started += more
                lastSeen = android.os.SystemClock.uptimeMillis()
                needed = true
                lock.notifyAll()
            }
        }

        override fun onActivityCreated(
            activity: android.app.Activity,
            savedInstanceState: android.os.Bundle?,
        ) = wake(0)

        override fun onActivityStarted(activity: android.app.Activity) = wake(1)

        override fun onActivityStopped(activity: android.app.Activity) {
            synchronized(lock) {
                started--
                lastSeen = android.os.SystemClock.uptimeMillis()
            }
        }

        override fun onActivityResumed(activity: android.app.Activity) = Unit

        override fun onActivityPaused(activity: android.app.Activity) = Unit

        override fun onActivitySaveInstanceState(
            activity: android.app.Activity,
            outState: android.os.Bundle,
        ) = Unit

        override fun onActivityDestroyed(activity: android.app.Activity) = Unit
    }

    private const val STAY_AWAKE_MILLIS = 60_000L

    private fun writeFreeze(
        context: Context,
        stuckMillis: Long,
    ) {
        val now = Date()
        val mainThread = android.os.Looper.getMainLooper().thread
        val version =
            runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
        val text =
            buildString {
                appendLine("Lemuroid Plus freeze log")
                appendLine("Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(now)}")
                appendLine("App: $version")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                appendLine("Where: screen thread stuck for ${stuckMillis / 1000}s")
                currentGame?.let { appendLine("Game: $it") }
                appendLine()
                appendLine("Screen thread (${mainThread.name}):")
                mainThread.stackTrace.forEach { appendLine("    at $it") }
                Thread.getAllStackTraces().forEach { (thread, trace) ->
                    if (thread == mainThread || trace.isEmpty()) return@forEach
                    appendLine()
                    appendLine("${thread.name} (${thread.state}):")
                    trace.take(25).forEach { appendLine("    at $it") }
                }
                val lines = runCatching { readLogcat().takeLast(400) }.getOrDefault(emptyList())
                if (lines.isNotEmpty()) {
                    appendLine()
                    appendLine("Recent log lines:")
                    lines.forEach { appendLine(it) }
                }
            }
        val name = "freeze-" + SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(now) + ".txt"
        save(context, name, text)
    }

    /**
     * The picture stayed black after a save state was loaded while the game kept running
     * (owner, 2026-12-20: PS2 Xenosaga, SwanStation Quality). Writes blackscreen-<time>.txt with
     * what was loaded and the game's recent log lines (the core's own messages included).
     */
    fun writeBlackScreen(
        context: Context,
        details: List<String>,
    ) = writeReport(context, "black screen log", "the picture stayed black after loading a save state", "blackscreen", details)

    /** Leaving a game took long or a step failed (owner, 2026-12-29): slowquit-<time>.txt with each step's time. */
    fun writeSlowQuit(
        context: Context,
        details: List<String>,
    ) = writeReport(context, "slow quit log", "leaving a game", "slowquit", details)

    private fun writeReport(
        context: Context,
        title: String,
        where: String,
        filePrefix: String,
        details: List<String>,
    ) {
        runCatching {
            val now = Date()
            val version =
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
            val text =
                buildString {
                    appendLine("Lemuroid Plus $title")
                    appendLine("Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(now)}")
                    appendLine("App: $version")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    appendLine("Where: $where")
                    currentGame?.let { appendLine("Game: $it") }
                    details.forEach { appendLine(it) }
                    val lines = runCatching { readLogcat().takeLast(500) }.getOrDefault(emptyList())
                    if (lines.isNotEmpty()) {
                        appendLine()
                        appendLine("Recent log lines:")
                        lines.forEach { appendLine(it) }
                    }
                }
            val name = "$filePrefix-" + SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(now) + ".txt"
            save(context, name, text)
        }
    }

    fun write(
        context: Context,
        error: Throwable,
        where: String,
    ) {
        runCatching {
            val now = Date()
            val text = report(context, error, where, now)
            val name = "crash-" + SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(now) + ".txt"
            save(context, name, text)
        }
    }

    private fun report(
        context: Context,
        error: Throwable,
        where: String,
        now: Date,
    ): String {
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
        val version =
            runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
        return buildString {
            appendLine("Lemuroid Plus crash log")
            appendLine("Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(now)}")
            appendLine("App: $version")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Where: $where")
            currentGame?.let { appendLine("Game: $it") }
            appendLine()
            append(trace)
            // The app's own recent log lines too, so every crash log says what led up to it.
            val lines = runCatching { readLogcat().takeLast(300) }.getOrDefault(emptyList())
            if (lines.isNotEmpty()) {
                appendLine()
                appendLine("Recent log lines:")
                lines.forEach { appendLine(it) }
            }
        }
    }

    /**
     * Native crashes (inside an emulator core) kill the game without a Java exception. Android keeps a
     * record of each one; this writes the new ones to the crash log, with the crashed process's own log
     * lines (the core's messages included), so they can be read later. Android 11 and newer.
     */
    fun recordPreviousExits(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val app = context.applicationContext
        Thread { runCatching { recordExits(app) } }.start()
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private fun recordExits(context: Context) {
        val manager = context.getSystemService(android.app.ActivityManager::class.java) ?: return
        val prefs = context.getSharedPreferences("crash_log", Context.MODE_PRIVATE)
        val last = prefs.getLong("last_exit", 0L)
        val crashes =
            setOf(
                android.app.ApplicationExitInfo.REASON_CRASH_NATIVE,
                android.app.ApplicationExitInfo.REASON_CRASH,
                android.app.ApplicationExitInfo.REASON_ANR,
            )
        // The game screen runs in its own process: an emulator that quits with an error, or a game
        // screen Android shuts down (memory), closes it without a "crash" (owner, 2026-12-16).
        val gameEnds =
            setOf(
                android.app.ApplicationExitInfo.REASON_SIGNALED,
                android.app.ApplicationExitInfo.REASON_LOW_MEMORY,
                android.app.ApplicationExitInfo.REASON_EXIT_SELF,
                android.app.ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
            )
        val exits =
            manager.getHistoricalProcessExitReasons(context.packageName, 0, 10)
                .filter { it.timestamp > last }
                .filter {
                    it.reason in crashes ||
                        (
                            it.processName != context.packageName && it.reason in gameEnds &&
                                !(it.reason == android.app.ApplicationExitInfo.REASON_EXIT_SELF && it.status == 0)
                        )
                }
                .sortedBy { it.timestamp }
        if (exits.isEmpty()) return
        prefs.edit().putLong("last_exit", exits.last().timestamp).apply()

        val logcat = runCatching { readLogcat() }.getOrDefault(emptyList())
        exits.forEach { exit ->
            val time = Date(exit.timestamp)
            val reason =
                when (exit.reason) {
                    android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> "Native crash (inside an emulator or the video engine)"
                    android.app.ApplicationExitInfo.REASON_ANR -> "Not responding"
                    android.app.ApplicationExitInfo.REASON_SIGNALED -> "Stopped by signal ${exit.status}"
                    android.app.ApplicationExitInfo.REASON_LOW_MEMORY -> "Closed by Android (low memory)"
                    android.app.ApplicationExitInfo.REASON_EXIT_SELF -> "Emulator quit with error ${exit.status}"
                    android.app.ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "Failed to start"
                    else -> "Crash"
                }
            val text =
                buildString {
                    appendLine("Lemuroid Plus crash log (found after the crash)")
                    appendLine("Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(time)}")
                    val version =
                        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
                    appendLine("App: $version")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    appendLine("What: $reason")
                    appendLine("Process: ${exit.processName} (pid ${exit.pid})")
                    exit.description?.let { appendLine("Android says: $it") }
                    val trace = runCatching { exit.traceInputStream?.use { it.readBytes() } }.getOrNull()
                    if (trace != null) {
                        appendLine()
                        appendLine("--- Trace ---")
                        // Native traces are a binary record; its readable parts hold the stack.
                        if (exit.reason == android.app.ApplicationExitInfo.REASON_CRASH_NATIVE) {
                            readableParts(trace).take(400).forEach { appendLine(it) }
                        } else {
                            appendLine(String(trace).take(20_000))
                        }
                    }
                    val lines = logcat.filter { it.contains(" ${exit.pid} ") }.takeLast(400)
                    if (lines.isNotEmpty()) {
                        appendLine()
                        appendLine("--- Log of that process ---")
                        lines.forEach { appendLine(it) }
                    }
                }
            val name = "crash-" + SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(time) + "-native.txt"
            save(context, name, text)
        }
    }

    /** The app's own recent log lines (an app may read its own). */
    private fun readLogcat(): List<String> {
        val process = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-v", "threadtime", "-t", "5000"))
        return process.inputStream.bufferedReader().use { it.readLines() }
    }

    /** Runs of printable text (4+ characters) inside binary data. */
    private fun readableParts(bytes: ByteArray): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            if (c in 0x20..0x7E) {
                current.append(c.toChar())
            } else {
                if (current.length >= 4) parts += current.toString()
                current.setLength(0)
            }
        }
        if (current.length >= 4) parts += current.toString()
        return parts
    }

    /**
     * Where logs go: Lemuroid/logs next to Lemuroid/bios (owner, 2026-12-16), else the games folder,
     * else the app's own files.
     */
    private fun save(
        context: Context,
        name: String,
        text: String,
    ) {
        if (runCatching { writeToLemuroidFolder(context, name, text) }.getOrDefault(false)) return
        if (runCatching { writeToGamesFolder(context, name, text) }.getOrDefault(false)) return
        writeToAppFiles(context, name, text)
    }

    private fun writeToLemuroidFolder(
        context: Context,
        name: String,
        text: String,
    ): Boolean {
        if (!com.swordfish.lemuroid.lib.storage.DirectoriesManager.hasPublicStorageAccess(context)) return false
        val folder =
            File(com.swordfish.lemuroid.lib.storage.DirectoriesManager.getPublicRootDirectory(), "logs")
                .takeIf { it.isDirectory || it.mkdirs() } ?: return false
        File(folder, name).writeText(text)
        folder.listFiles()
            ?.filter { it.name.startsWith("crash-") || it.name.startsWith("freeze-") }
            ?.sortedByDescending { it.name }
            ?.drop(KEEP)
            ?.forEach { it.delete() }
        return true
    }

    private fun writeToGamesFolder(
        context: Context,
        name: String,
        text: String,
    ): Boolean {
        val prefs = SharedPreferencesHelper.getLegacySharedPreferences(context)
        val treeUri =
            prefs.getString(context.getString(com.swordfish.lemuroid.lib.R.string.pref_key_extenral_folder), null)
                ?.takeIf { it.isNotBlank() } ?: return false
        val root = DocumentFile.fromTreeUri(context, Uri.parse(treeUri)) ?: return false
        val folder = root.findFile(FOLDER) ?: root.createDirectory(FOLDER) ?: return false
        val file = folder.createFile("text/plain", name) ?: return false
        context.contentResolver.openOutputStream(file.uri)?.use { it.write(text.toByteArray()) } ?: return false
        // Keep only the newest logs.
        folder.listFiles().filter { it.name?.startsWith("crash-") == true || it.name?.startsWith("freeze-") == true }
            .sortedByDescending { it.name }
            .drop(KEEP)
            .forEach { it.delete() }
        return true
    }

    private fun writeToAppFiles(
        context: Context,
        name: String,
        text: String,
    ) {
        val folder = File(context.getExternalFilesDir(null) ?: context.filesDir, FOLDER).apply { mkdirs() }
        File(folder, name).writeText(text)
        folder.listFiles()?.sortedByDescending { it.name }?.drop(KEEP)?.forEach { it.delete() }
    }
}
