package com.swordfish.lemuroid.metadata.libretrodb.db
import com.swordfish.lemuroid.metadata.libretrodb.db.entity.LibretroRom
class LibretroDBManager{ val arcadeTitles=mapOf("neogeo.zip" to ".Neo Geo","mslug.zip" to "Metal Slug"); val dbInstance=LibretroDatabase() }
class LibretroDatabase{ val rows=ArrayList<LibretroRom>(); fun gameDao()=this; suspend fun findByFileName(n:String)=rows.firstOrNull{it.romName==n}; suspend fun findAllByFileName(n:String)=rows.filter{it.romName.equals(n,true)}; suspend fun findByCRC(c:String)=rows.firstOrNull{it.crc32==c}; suspend fun findBySerial(s:String)=rows.firstOrNull{it.serial==s} }
