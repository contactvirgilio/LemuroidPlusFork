package com.swordfish.lemuroid.lib.library.db
import com.swordfish.lemuroid.lib.library.db.entity.Game
class RetrogradeDatabase(var games: List<Game>) { inner class Dao { suspend fun selectAll() = games }
    fun gameDao() = Dao() }
