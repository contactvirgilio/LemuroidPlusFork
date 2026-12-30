package com.swordfish.lemuroid.lib.library.db.entity
data class Game(val id: Int, val fileName: String, val systemId: String, val lastPlayedAt: Long? = null, val isFavorite: Boolean = false, val customName: String? = null) { fun settingsKey() = "$systemId/$fileName" }
