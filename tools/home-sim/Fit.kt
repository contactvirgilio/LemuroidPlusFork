import com.swordfish.lemuroid.app.mobile.feature.home.HomeFit
import kotlin.math.roundToInt

/** Checks HomeFit.kt on many screens. The sizes of the parts are those of PixelStyle.kt and PixelFrontend.kt. */
class Screen(val name: String, val w: Int, val h: Int, val density: Float, val top: Int = 0)

val screens = listOf(
    Screen("moto g84 upright", 1080, 2400, 2.5f, 106), Screen("moto g84 on its side", 2400, 1080, 2.5f),
    Screen("Small phone 720x1280", 720, 1280, 2f, 48), Screen("Tall phone 1440x3200", 1440, 3200, 3.5f, 140),
    Screen("Foldable open 1840x2208", 1840, 2208, 2.6f, 100), Screen("Tablet 2560x1600", 2560, 1600, 2f, 48),
    Screen("Tablet upright 1600x2560", 1600, 2560, 2f, 48),
    Screen("Retroid Pocket Classic", 1240, 1080, 2.5f), Screen("Pocket Vert, 3 px/dp", 1600, 1440, 3f),
    Screen("Pocket Vert, 4 px/dp", 1600, 1440, 4f), Screen("Retroid Pocket 5, 2.5 px/dp", 1920, 1080, 2.5f),
    Screen("Retroid Pocket 5, 3 px/dp", 1920, 1080, 3f), Screen("4:3 640x480", 640, 480, 1.5f), Screen("TV 1920x1080", 1920, 1080, 2f),
)

class Parts(val height: Int, val title: Int, val row: Int)

fun parts(s: Screen, text: Float, stacked: Boolean): Parts {
    fun dp(v: Float) = (v * s.density).roundToInt()
    val line = kotlin.math.ceil(24 * s.density * text).toInt()
    val bar = maxOf(dp(22f), line) + 2 * dp(7f) + dp(6f) + dp(4f)
    val hints = if (s.h > s.w) 0 else 2 * dp(8f) + maxOf(dp(20f), line)
    val pane = s.h - s.top - bar - hints
    val preview = if (s.w <= pane) (pane * .29f).roundToInt() else if (stacked) (pane * .4f).roundToInt() else 0
    return Parts(pane - preview - 2 * dp(6f), dp(8f) + dp(4f) + maxOf(line, dp(13.2f)), 2 * dp(2f) + 2 * dp(6f) + maxOf(line, dp(12f)))
}

fun main() {
    var cases = 0; var tooSmall = 0; val bad = mutableListOf<String>()
    for (s in screens) for (text in listOf(.7f, .85f, 1f, 1.15f, 1.3f)) for (stacked in listOf(false, true)) {
        val p = parts(s, text, stacked)
        for (r in 0..6) for (n in 0..5) for (d in 0..5) {
            cases++
            val c = HomeFit.fit(p.height, p.title, p.row, r, n, d)
            val shown = listOf(c.recent, c.new, c.discover); val have = listOf(r, n, d); val most = listOf(5, 4, 5)
            fun size(l: List<Int>) = l.sumOf { it * p.row } + l.count { it > 0 } * p.title
            val at = "${s.name} text $text stacked $stacked have $have shown $shown"
            if (size(shown) > p.height) { if (shown.sum() == 1) tooSmall++ else bad += "scrolls: $at" }
            for (i in 0..2) if (shown[i] > minOf(have[i], most[i])) bad += "too many: $at"
            // More of each than of those after it, unless it has no more; one each on a small screen is fine.
            for (i in 0..1) for (j in i + 1..2) if (shown[j] > 1 && shown[i] <= shown[j] && !(shown[i] == have[i] && have[i] < most[i])) bad += "order: $at"
            if (r + n + d > 0 && shown.sum() == 0) bad += "empty: $at"
            // Nothing more could have been added without breaking the order.
            for (i in 0..2) if (shown[i] in 1 until minOf(have[i], most[i]) && (0 until i).all { shown[i] + 1 < shown[it] || (shown[it] == have[it] && have[it] < most[it]) }) {
                val more = shown.toMutableList().also { it[i]++ }
                if (size(more) <= p.height) bad += "room left: $at"
            }
        }
    }
    println("$cases cases, ${bad.size} wrong, $tooSmall with no room for even one game"); bad.take(12).forEach { println(it) }
    println("\nrecent+new+discover           side by side/phone   nothing new   stacked      only 1 recent, 2 new")
    for (s in screens) {
        fun f(st: Boolean, r: Int, n: Int, d: Int) = parts(s, .85f, st).let { HomeFit.fit(it.height, it.title, it.row, r, n, d) }.let { "${it.recent}+${it.new}+${it.discover}" }
        println(s.name.padEnd(30) + f(false, 5, 4, 5).padEnd(21) + f(false, 5, 0, 5).padEnd(14) + (if (s.w > s.h) f(true, 5, 4, 5) else "-").padEnd(13) + f(false, 1, 2, 5))
    }
}
