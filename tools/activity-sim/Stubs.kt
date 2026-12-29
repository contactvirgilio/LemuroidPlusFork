// Stand-ins for the Android parts Activity touches, with a clock the simulation sets.
@file:Suppress("UNUSED_PARAMETER", "UNCHECKED_CAST")
package sim
object FakeClock {
    @Volatile var wall = 0L
    @Volatile var up = 1_000_000L
    fun now() = wall
    fun calendar(): java.util.Calendar = java.util.Calendar.getInstance().apply { timeInMillis = wall }
    val queue = ArrayList<Pair<Long, Runnable>>()
    /** Time passes; whatever was posted runs when it's due. */
    fun pass(ms: Long) {
        val end = up + ms
        while (true) {
            val next = queue.filter { it.first <= end }.minByOrNull { it.first } ?: break
            queue.remove(next)
            wall += next.first - up; up = next.first
            next.second.run()
        }
        wall += end - up; up = end
    }
}
