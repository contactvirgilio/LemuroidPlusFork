package com.swordfish.lemuroid.lib.library.db.entity
data class Game(val title: String, val fileUri: String, val lastIndexedAt: Long, val lastPlayedAt: Long? = null)
