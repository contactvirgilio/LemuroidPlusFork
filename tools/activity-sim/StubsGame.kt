package com.swordfish.lemuroid.lib.library.db.entity
data class Game(val id: Int, val fileName: String, val systemId: String, val lastPlayedAt: Long?, val title: String = fileName)
