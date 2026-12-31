package com.swordfish.lemuroid.lib.library.db
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.flow.*
/** Does what the two queries of GameDao.kt do (those are run on SQLite by sql.py). */
class RetrogradeDatabase { val games = MutableStateFlow(listOf<Game>()); fun gameDao() = this
    fun hasGamesIn(f: String) = games.value.any { it.fileUri.startsWith(f) }
    fun selectNewGames(f1: String, s1: Long, f2: String, s2: Long, n: Int) = games.map { all -> all.filter { it.lastPlayedAt == null && ((it.lastIndexedAt > s1 && it.fileUri.startsWith(f1)) || (it.lastIndexedAt > s2 && it.fileUri.startsWith(f2))) }.sortedWith(compareByDescending<Game> { it.lastIndexedAt }.thenBy { it.title.lowercase() }).take(n) } }
