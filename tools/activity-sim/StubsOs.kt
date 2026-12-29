package android.os
class Looper { companion object { fun getMainLooper() = Looper() } }
class Handler(l: Looper) {
    fun postDelayed(r: Runnable, ms: Long) { sim.FakeClock.queue.add(sim.FakeClock.up + ms to r) }
    fun removeCallbacks(r: Runnable) { sim.FakeClock.queue.removeAll { it.second === r } }
}
object SystemClock { fun elapsedRealtime() = sim.FakeClock.up }
