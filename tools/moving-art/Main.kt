import com.swordfish.lemuroid.app.mobile.shared.compose.ui.MovingArt
import java.io.*
fun main(a: Array<String>) { DataOutputStream(BufferedOutputStream(FileOutputStream(a[0]))).use { o -> for (art in MovingArt.values()) for ((w, h) in listOf(37 to 33, 27 to 25, 29 to 15, 4 to 38, 20 to 30)) for (k in 0 until 30) art.frame(w, h, k / 30.0).forEach { o.writeInt(it) } }
    for (r in 0..2) { val t = System.nanoTime(); for (art in MovingArt.values()) for (k in 0 until 30) art.frame(37, 33, k / 30.0); if (r == 2) println("all 30 steps of one, on average: %.1f ms".format((System.nanoTime() - t) / 1e6 / MovingArt.values().size)) } }
