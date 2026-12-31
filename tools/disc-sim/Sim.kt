import com.swordfish.lemuroid.lib.storage.scanner.*
import java.io.*
fun main(a: Array<String>) {
    a.forEach { p -> var reads = 0; var bytes = 0L; val f = RandomAccessFile(p, "r")
        val s = RandomSource { o, n -> reads++; if (o >= f.length() || o < 0) ByteArray(0) else { f.seek(o); val b = ByteArray(n.toLong().coerceAtMost(f.length() - o).toInt()); f.readFully(b); bytes += b.size; b } }
        val d = DiscIdentifier.identify(s); println("%-22s %-6s %-11s %s  (%d reads, %d KB)".format(File(p).name, d.system, d.serial, d.candidates, reads, bytes / 1024)) } }
