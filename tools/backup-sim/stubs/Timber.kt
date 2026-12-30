package timber.log
object Timber { fun e(t: Throwable, m: String) { println("LOG $m: $t") }; fun i(m: String) {} }
