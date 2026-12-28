package com.swordfish.lemuroid.app.shared.game

import android.content.Context
import android.os.Build
import android.os.PerformanceHintManager
import android.os.Process
import androidx.annotation.RequiresApi
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.swordfish.libretrodroid.GLRetroView
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Tells Android how long each game frame may take and how long it really took, so the processor
 * speeds up as soon as a heavy scene starts instead of after it (owner, 2026-12-28). Android 12+,
 * and only on devices that support it; elsewhere it finds that out once and stops.
 *
 * Emulators spread the work over threads of their own (PS2, GameCube), so the busiest threads of
 * the game process are looked up now and then and handed over together with the drawing thread.
 * Light games (Game Boy...) are left alone: they never need it.
 */
@RequiresApi(Build.VERSION_CODES.S)
private class SpeedHints(
    private val manager: PerformanceHintManager,
    private val view: GLRetroView,
) {
    private val worker =
        Executors.newSingleThreadScheduledExecutor { r ->
            Thread({
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                r.run()
            }, THREAD_NAME).apply { isDaemon = true }
        }

    private val lock = Any()

    // Guarded by [lock]: a closed session must never be reported to.
    private var session: PerformanceHintManager.Session? = null
    private var stopped = false

    // Written by the drawing thread only.
    @Volatile private var drawingThread = 0
    @Volatile private var workTotal = 0L
    @Volatile private var workFrames = 0L

    // Worker thread only.
    private var threads: Set<Int> = emptySet()
    private var target = 0L

    fun start() {
        view.stepWorkListener = ::onStep
        CHECKS_SECONDS.forEach { worker.schedule(Runnable { check() }, it, TimeUnit.SECONDS) }
        worker.scheduleWithFixedDelay({ check() }, REPEAT_SECONDS, REPEAT_SECONDS, TimeUnit.SECONDS)
    }

    fun stop() {
        view.stepWorkListener = null
        worker.shutdownNow()
        val old =
            synchronized(lock) {
                stopped = true
                session.also { session = null }
            }
        runCatching { old?.close() }
    }

    private fun onStep(workNanos: Long) {
        if (drawingThread == 0) drawingThread = Process.myTid()
        workTotal += workNanos
        workFrames++
        synchronized(lock) {
            runCatching { session?.reportActualWorkDuration(workNanos) }
        }
    }

    private fun check() {
        try {
            val frame = view.frameIntervalNanos()
            if (frame <= 0L || drawingThread == 0) return
            val workBefore = workTotal
            val framesBefore = workFrames
            val before = threadTimes()
            Thread.sleep(MEASURE_MILLIS)
            val after = threadTimes()
            val frames = workFrames - framesBefore
            // Paused or in the menu: nothing to learn now.
            if (frames < MIN_FRAMES) return
            val average = (workTotal - workBefore) / frames

            val running = synchronized(lock) { session != null }
            if (average < frame * (if (running) LIGHT_STOP else LIGHT_START)) {
                if (running) {
                    replace(null)
                    threads = emptySet()
                    HiccupLog.note("speed hints off (light game)")
                }
                return
            }

            val busiest =
                after.mapNotNull { (id, time) -> before[id]?.let { id to time - it } }
                    .filter { it.second >= BUSY_TICKS }
                    .sortedByDescending { it.second }
                    .take(MAX_THREADS)
                    .map { it.first }
            val wanted = busiest.toSet() + drawingThread
            if (running && wanted == threads && frame == target) return

            val created = manager.createHintSession(wanted.toIntArray(), frame)
            if (created == null) {
                HiccupLog.note("speed hints: not supported by this device")
                view.stepWorkListener = null
                replace(null)
                worker.shutdownNow()
                return
            }
            replace(created)
            threads = wanted
            target = frame
            HiccupLog.note(
                "speed hints on: ${wanted.size} threads, work " +
                    "%.1f of %.1f ms".format(Locale.US, average / 1_000_000f, frame / 1_000_000f),
            )
        } catch (e: InterruptedException) {
            // The game closed.
        } catch (e: Exception) {
            // A thread ended between looking and asking: tried again at the next check.
        }
    }

    private fun replace(new: PerformanceHintManager.Session?) {
        val old =
            synchronized(lock) {
                if (stopped) {
                    new
                } else {
                    session.also { session = new }
                }
            }
        runCatching { old?.close() }
    }

    /** Processor time used by each thread of the game so far (1/100 s), Android's own left out. */
    private fun threadTimes(): Map<Int, Long> {
        val result = HashMap<Int, Long>()
        File("/proc/self/task").list()?.forEach { name ->
            val id = name.toIntOrNull() ?: return@forEach
            if (id == Process.myPid()) return@forEach
            runCatching {
                // "id (thread name) state ...": user and system time are the 12th and 13th after the name.
                val stat = File("/proc/self/task/$name/stat").readText()
                val thread = stat.substringAfter('(').substringBeforeLast(')')
                if (IGNORED.any { thread.startsWith(it) }) return@runCatching
                val fields = stat.substringAfterLast(") ").split(' ')
                result[id] = fields[11].toLong() + fields[12].toLong()
            }
        }
        return result
    }

    companion object {
        private const val THREAD_NAME = "SpeedHints"

        // Once the game is past its start, again after the intro, then every two minutes.
        private val CHECKS_SECONDS = listOf(4L, 20L)
        private const val REPEAT_SECONDS = 120L
        private const val MEASURE_MILLIS = 2_000L
        private const val MIN_FRAMES = 30L

        // Share of a frame's time the work must take to count as heavy, and to stay so.
        private const val LIGHT_START = 0.3
        private const val LIGHT_STOP = 0.2

        // 5% of one processor core over the measuring time.
        private const val BUSY_TICKS = 10L
        private const val MAX_THREADS = 8

        private val IGNORED =
            listOf(THREAD_NAME, "HiccupLog", "RenderThread", "binder:", "HeapTaskDaemon", "Jit thread", "AudioTrack", "AAudio", "hwuiTask")
    }
}

/** Starts the hints for this game view (Android 12+) and stops them when its screen closes. */
fun attachSpeedHints(
    context: Context,
    view: GLRetroView,
    lifecycle: Lifecycle,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    runCatching {
        val manager = context.getSystemService(PerformanceHintManager::class.java) ?: return
        val hints = SpeedHints(manager, view)
        hints.start()
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) = hints.stop()
            },
        )
    }
}
