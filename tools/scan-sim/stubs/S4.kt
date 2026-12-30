package com.swordfish.lemuroid.lib.library.db.entity
data class Game(val id:Int=0,val fileName:String,val fileUri:String,val title:String,val systemId:String,val developer:String?=null,val coverFrontUrl:String?=null,val lastIndexedAt:Long,val lastPlayedAt:Long?=null,val isFavorite:Boolean=false,val customName:String?=null,val customCoverUri:String?=null)
data class DataFile(val id:Int=0,val gameId:Int,val fileName:String,val fileUri:String,val lastIndexedAt:Long,val path:String?)
