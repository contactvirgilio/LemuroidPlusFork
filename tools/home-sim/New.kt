import com.swordfish.lemuroid.app.shared.library.NewGames
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.runBlocking

/** Home's New games, as a player would use it. */
private val A = "content://x/tree/primary%3AROMs"; private val A2 = "content://x/tree/primary%3AROMs2"; private val B = "content://x/tree/SD%3AGames"
private var wrong = 0

private class Phone {
    val c = android.content.Context(); val db = RetrogradeDatabase()
    fun folder(slot: Int, uri: String?) = c.getSharedPreferences("legacy", 0).edit().also { if (uri == null) it.remove("key$slot") else it.putString("key$slot", uri) }.apply()
    fun add(folder: String, vararg names: String, daysAgo: Int = 0) { Thread.sleep(3); val at = System.currentTimeMillis() - daysAgo * 86_400_000L; db.games.value += names.map { Game(it, "$folder/document/x%2F$it", at) }; Thread.sleep(3) }
    fun open() = NewGames.prepare(c, db)
    fun scanned() { NewGames.scanned(c, db); Thread.sleep(3) }
    fun shown() = runBlocking { NewGames.games(c, db, flowOf(1L), 4).first().map { it.title } }
    fun change(name: String, f: (Game) -> Game?) { db.games.value = db.games.value.mapNotNull { if (it.title == name) f(it) else it } }
}

private fun expect(what: String, got: List<String>, vararg want: String) { val ok = got == want.toList(); if (!ok) wrong++; println("${if (ok) "ok   " else "WRONG"} $what: ${got.ifEmpty { listOf("no section") }}") }

fun main() {
    Phone().run {
        folder(1, A); open(); expect("new install, nothing scanned", shown())
        add(A, "a", "b"); expect("in the middle of the first scan", shown())
        scanned(); expect("first scan done", shown())
        add(A, "c"); scanned(); expect("one game added", shown(), "c")
        add(A, "Zelda", "advance", "Mario", "Doom"); expect("four more, scan not finished", shown(), "advance", "Doom", "Mario", "Zelda")
        scanned(); change("Doom") { it.copy(lastPlayedAt = 5) }; expect("Doom played", shown(), "advance", "Mario", "Zelda", "c")
        change("Mario") { null }; expect("Mario deleted", shown(), "advance", "Zelda", "c")
        change("Zelda") { it.copy(lastIndexedAt = it.lastIndexedAt - 15 * 86_400_000L) }; expect("Zelda 15 days old", shown(), "advance", "c")
        folder(2, B); add(B, "sd1", "sd2"); expect("folder 2, first scan running", shown(), "advance", "c")
        scanned(); expect("folder 2 scanned", shown(), "advance", "c")
        add(B, "sd3"); scanned(); expect("one added to folder 2", shown(), "sd3", "advance", "c")
        folder(2, null); scanned(); expect("folder 2 removed", shown(), "advance", "c")
        db.games.value = db.games.value.filter { "SD" !in it.fileUri }; folder(2, B); add(B, "sd1", "sd2", "sd3"); scanned(); expect("folder 2 back, scanned anew", shown(), "advance", "c")
        folder(1, A2); db.games.value = db.games.value.filter { "SD" in it.fileUri }; add(A2, "q"); scanned(); expect("folder 1 changed", shown())
        add(A2, "r"); scanned(); expect("one added there", shown(), "r")
    }
    Phone().run {
        folder(1, A); add(A, "a", "b", daysAgo = 3); open(); expect("this update, with a library", shown())
        add(A, "c"); scanned(); expect("first game added after the update", shown(), "c")
    }
    Phone().run {
        folder(1, A); open(); scanned(); add(A, "a", "b"); scanned(); expect("empty folder, first games put in it", shown())
        folder(2, B); scanned(); expect("folder 2 on an SD card that is out", shown()); add(B, "s1", "s2"); scanned(); expect("SD card in, first scan", shown())
        folder(1, null); add(B, "s3"); scanned(); expect("only folder 2 left, one added", shown(), "s3")
        folder(2, null); expect("no folders", shown())
    }
    println(if (wrong == 0) "all right" else "$wrong wrong")
}
