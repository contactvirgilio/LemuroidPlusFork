package com.swordfish.lemuroid.lib.library.db
import com.swordfish.lemuroid.lib.library.db.entity.Game
class RetrogradeDatabase(var games: List<Game>) { inner class Dao { suspend fun selectAll() = games; fun update(l: List<Game>) { games = games.map { g -> l.firstOrNull { it.id == g.id } ?: g } } }; fun gameDao() = Dao() }
