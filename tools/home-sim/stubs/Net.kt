package android.net
class Uri(val s: String) { override fun toString() = s; companion object { fun parse(s: String) = Uri(s) } }
