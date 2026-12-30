package sim
import android.content.Context
import android.net.Uri
import com.swordfish.lemuroid.app.shared.activity.PlayActivityLog
import com.swordfish.lemuroid.app.shared.backup.*
import com.swordfish.lemuroid.app.shared.game.GameSettings
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.zip.*
var bad = 0
fun check(what: String, ok: Boolean) { println((if (ok) "ok    " else "WRONG ") + what); if (!ok) bad++ }
class Device(n: String, games: List<Game>) { val c = Context(File(System.getProperty("java.io.tmpdir"), "bk-$n-${System.nanoTime()}").apply { mkdirs() }); val db = RetrogradeDatabase(games); val b = SavesBackupManager(c, db); val p = c.getSharedPreferences("harmony", 0)
    fun f(path: String) = File(c.root, "Lemuroid/$path").apply { parentFile.mkdirs() }
    fun log() = File(c.filesDir, "play_activity.csv"); fun hours() = db.games.associate { it.fileName to PlayActivityLog.totalFor(c, it) / 3_600_000 } }
const val H = 3_600_000L
val ALL = BackupPart.entries.toSet()
fun zip(f: File, vararg e: Pair<String, String>) = ZipOutputStream(f.outputStream()).use { z -> e.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
fun main() = runBlocking {
    val a = Device("a", listOf(Game(1, "Mario, the 2nd.nes", "nes", 500, true), Game(2, "Zelda.sfc", "snes", 900, false, "My Zelda"), Game(3, "FF7 (Disc 1).chd", "psx", 700, true), Game(4, "Old.gb", "gb", 100)))
    // Settings the old way, by number, given to their games.
    a.p.edit().putString("pref_key_game_button_filter_game_2", "SHARP").putBoolean("pref_key_game_muted_1", true).putInt("pref_key_game_shell_skin_2", 3).putString("cv_psx_lemuroidplus_preset_game_3", "quality").putBoolean("pref_key_game_immersive_77", false)
        .putString("external_folder", "content://a").putBoolean("pref_key_pixel_style", true).putBoolean("pref_key_kids_mode", true).putFloat("tilt", 0.25f).putLong("big", 9_999_999_999L).putStringSet("apps", setOf("x", "y")).putString("button_names_a.zip", "96\tPunch\n97\tKick").putString("pref_key_game_shortcuts_nested", "z").putString("pref_key_game_button_filter_snes", "CRT").apply()
    GameSettings.moveOldOnes(a.c, a.db); GameSettings.moveOldOnes(a.c, a.db)
    check("by number -> by file", a.p.map["pref_key_game_button_filter_game_snes/Zelda.sfc"] == "SHARP" && a.p.map["pref_key_game_muted_nes/Mario, the 2nd.nes"] == true && a.p.map["pref_key_game_shell_skin_snes/Zelda.sfc"] == 3 && a.p.map["cv_psx_lemuroidplus_preset_game_psx/FF7 (Disc 1).chd"] == "quality")
    check("none left by number, gone game dropped, others kept", a.p.map.keys.none { GameSettings.isByNumber(it) } && a.p.map["pref_key_game_button_filter_snes"] == "CRT" && a.p.map["pref_key_game_shortcuts_nested"] == "z")
    a.f("saves/Zelda.srm").writeText("A-save"); a.f("states/snes9x/Zelda.state").writeText("A-state"); a.f("Screenshots/Zelda [SNES].png").writeText("pic"); File(a.c.filesDir, "button_mapping.properties").writeText("k=v")
    a.log().writeText("10,2,snes,1000,${5 * H},Zelda.sfc\n11,1,nes,2000,${2 * H},Mario, the 2nd.nes\n12,4,gb,3000,${H}\n13,3,psx,4000,${3 * H},FF7 (Disc 1).chd\n14,55,gba,4100,${H},Gone.gba\n")
    a.c.getSharedPreferences("cartridge_styles", 0).edit().putString("snes/Zelda.sfc", "gold").apply(); a.c.getSharedPreferences("kids_colors", 0).edit().putInt("gb/Old.gb", 7).apply()
    a.c.getSharedPreferences("games_view_mode", 0).edit().putString("mode", "GRID").apply(); a.c.getSharedPreferences("default", 0).edit().putString("selection_color", "Red").apply()
    val amounts = a.b.amounts(); check("amounts $amounts", amounts[BackupPart.PLAY_TIME]!!.millis == 12 * H && amounts[BackupPart.SAVES]!!.bytes == 13L)
    val z = File(a.c.root, "all.zip"); var last = 0 to 0
    val r = a.b.export(Uri(z.path), ALL) { d, t -> last = d to t }; check("export $r, progress $last", last.first == last.second && r.files == last.second)
    val con = a.b.contents(Uri(z.path)); check("contents $con", con.parts.keys == ALL && con.parts[BackupPart.PLAY_TIME]!!.millis == 12 * H && con.parts[BackupPart.SAVES]!!.bytes == 13L && con.date != null)

    // Another device: other numbers, FF7 joined, Old.gb not there yet, its own things.
    val b = Device("b", listOf(Game(1, "Zelda.sfc", "snes"), Game(2, "Other.gb", "gb", 50, true), Game(3, "Mario, the 2nd.nes", "nes", 9000, false, "Mine"), Game(4, "FF7.m3u", "psx")))
    b.f("saves/Zelda.srm").writeText("B-save"); b.f("saves/Other.srm").writeText("B-other"); b.log().writeText("90,2,gb,5000,${4 * H},Other.gb\n")
    b.p.edit().putString("external_folder", "content://b").putBoolean("only_b", true).putBoolean("pref_key_settings_snapshot_checked", true).apply()
    b.b.import(Uri(z.path), ALL).let { check("import $it", it.parts == ALL && it.files == 3 && it.looseSaves.isEmpty()) }
    check("saves: replaced with a .bak, others stay", b.f("saves/Zelda.srm").readText() == "A-save" && b.f("saves/Zelda.srm.bak").readText() == "B-save" && b.f("saves/Other.srm").readText() == "B-other" && b.f("states/snes9x/Zelda.state").readText() == "A-state" && b.f("Screenshots/Zelda [SNES].png").readText() == "pic")
    fun g(n: String) = b.db.games.first { it.fileName == n }
    check("favorites and names ${b.db.games}", g("Mario, the 2nd.nes").let { it.isFavorite && it.customName == "Mine" && it.lastPlayedAt == 9000L } && g("Zelda.sfc").let { !it.isFavorite && it.customName == "My Zelda" && it.lastPlayedAt == 900L } && g("FF7.m3u").let { it.isFavorite && it.lastPlayedAt == 700L } && g("Other.gb").let { it.isFavorite && it.lastPlayedAt == 50L })
    check("hours ${b.hours()}", b.hours() == mapOf("Zelda.sfc" to 5L, "Other.gb" to 4L, "Mario, the 2nd.nes" to 2L, "FF7.m3u" to 3L))
    check("settings", b.p.map["external_folder"] == "content://b" && "only_b" !in b.p.map && b.p.map["pref_key_settings_snapshot_checked"] == true && "pref_key_kids_mode" !in b.p.map && b.p.map["tilt"] == 0.25f && b.p.map["big"] == 9_999_999_999L && b.p.map["apps"] == setOf("x", "y") && b.p.map["button_names_a.zip"] == "96\tPunch\n97\tKick" && b.p.map["pref_key_game_shell_skin_snes/Zelda.sfc"] == 3)
    check("more", b.c.getSharedPreferences("games_view_mode", 0).map["mode"] == "GRID" && b.c.getSharedPreferences("default", 0).map["selection_color"] == "Red" && File(b.c.filesDir, "button_mapping.properties").readText() == "k=v" && b.c.getSharedPreferences("kids_colors", 0).map["gb/Old.gb"] == 7 && b.c.getSharedPreferences("cartridge_styles", 0).map["snes/Zelda.sfc"] == "gold")
    b.db.games += Game(9, "Old.gb", "gb"); LibraryExtras.applyPending(b.c, b.db)
    check("a game that comes later: played ${g("Old.gb").lastPlayedAt}, ${b.hours()["Old.gb"]} h", g("Old.gb").lastPlayedAt == 100L && b.hours()["Old.gb"] == 1L)
    val before = b.log().readText(); b.b.import(Uri(z.path), ALL); check("twice: hours the same", b.log().readText() == before)
    a.b.import(Uri(z.path), ALL); check("back on the first device: hours the same ${a.hours()}", a.hours() == mapOf("Mario, the 2nd.nes" to 2L, "Zelda.sfc" to 5L, "FF7 (Disc 1).chd" to 3L, "Old.gb" to 1L))

    // Only some parts.
    val d = Device("d", listOf(Game(5, "Zelda.sfc", "snes"))); d.p.edit().putBoolean("mine", true).apply()
    d.b.import(Uri(z.path), setOf(BackupPart.LIBRARY)); check("only the library", d.db.games[0].customName == "My Zelda" && d.p.map == mapOf("mine" to true) && !d.f("saves/Zelda.srm").exists() && !d.log().exists())
    val some = File(a.c.root, "some.zip"); a.b.export(Uri(some.path), setOf(BackupPart.SETTINGS)); check("only settings: ${ZipFile(some).entries().toList().map { it.name }}", a.b.contents(Uri(some.path)).parts.keys == setOf(BackupPart.SETTINGS))

    // Zips from before, and others.
    val old = File(a.c.root, "old.zip"); zip(old, "saves/Zelda.srm" to "old!", "states/x/Zelda.state" to "s", "library.json" to """{ "favorites": ["snes/Zelda.sfc"], "cartridges": {"snes/Zelda.sfc": "blue"} }""")
    val e = Device("e", listOf(Game(5, "Zelda.sfc", "snes"))); val oc = e.b.contents(Uri(old.path)); check("old zip $oc", oc.parts.keys == setOf(BackupPart.SAVES, BackupPart.LIBRARY) && oc.parts[BackupPart.SAVES]!!.bytes == 5L && oc.date != null)
    e.b.import(Uri(old.path), oc.parts.keys); check("old zip in", e.db.games[0].isFavorite && e.f("saves/Zelda.srm").readText() == "old!")
    zip(old, "stuff/Zelda.sav" to "loose", "readme.txt" to "x"); check("zip of saves", e.b.contents(Uri(old.path)).parts.keys == setOf(BackupPart.SAVES) && e.b.import(Uri(old.path), setOf(BackupPart.SAVES)).looseSaves.single().first == "Zelda.sav")
    zip(old, "readme.txt" to "x"); check("nothing in it", runCatching { e.b.contents(Uri(old.path)) }.isFailure)
    zip(old, "saves/../../evil.srm" to "x", "screenshots/../../../evil.png" to "x", "saves/ok.srm" to "y"); e.b.import(Uri(old.path), ALL); check("can't write outside", e.f("saves/ok.srm").exists() && e.c.root.walk().none { it.name.startsWith("evil") } && !File(e.c.root.parentFile, "evil.png").exists())
    zip(old, "settings/settings.json" to """{"a":{"type":"boolean","value":"no"},"b":{"type":"int","value":1}}""", "saves/fine.srm" to "y"); e.p.edit().putBoolean("keep", true).apply(); val broken = e.b.import(Uri(old.path), ALL); check("broken settings leave yours, the rest comes in", e.p.map["keep"] == true && "b" !in e.p.map && broken.parts == setOf(BackupPart.SAVES))
    val five = Device("f", listOf(Game(5, "Zelda.sfc", "snes"))); zip(old, "settings/settings.json" to """{"pref_key_game_muted_5":{"type":"boolean","value":true},"x":{"type":"int","value":1}}"""); five.b.import(Uri(old.path), ALL); check("numbers in a settings file are left out", five.p.map == mapOf<String, Any?>("x" to 1))
    println(if (bad == 0) "ALL RIGHT" else "$bad WRONG")
}
