package sim
object FakeClock { val queue = ArrayList<Pair<Long, Runnable>>(); var up = 0L }
