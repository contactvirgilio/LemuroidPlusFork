package com.swordfish.lemuroid.metadata.libretrodb.db
import com.swordfish.lemuroid.metadata.libretrodb.db.entity.LibretroRom
class LibretroDBManager{ val arcadeTitles=mapOf("neogeo.zip" to ".Neo Geo","mslug.zip" to "Metal Slug"); val dbInstance=LibretroDatabase()
 private val A="/home/claude/lemuroidplusfork/lemuroid-metadata-libretro-db/src/main/assets/"
 val c=android.content.Context(); private val U=com.swordfish.lemuroid.lib.library.UnsureDiscs
 fun answerForDisc(n:String)=U.answerFor(c,n); fun askAboutDisc(f:com.swordfish.lemuroid.lib.storage.StorageFile,s:List<com.swordfish.lemuroid.lib.library.SystemID>)=U.ask(c,f.uri.toString(),f.name,s); fun scanStarted()=U.scanStarted(); fun scanFinished(u:Set<String>)=U.scanFinished(c,u)
 fun systemsWithDisc(key:String)=java.io.File(A+"disc_names.txt").useLines{l->l.firstOrNull{it.startsWith(key)&&it.getOrNull(key.length)=='\t'}}?.substringAfter('\t')?.split(' ').orEmpty()
 val morePsxTitles=java.io.File(A+"psx_titles.txt").readLines().associate{it.substringBefore('\t') to it.substringAfter('\t')} }
class LibretroDatabase{ val rows=ArrayList<LibretroRom>(); fun gameDao()=this; suspend fun findByFileName(n:String)=rows.firstOrNull{it.romName==n}; suspend fun findAllByFileName(n:String)=rows.filter{it.romName.equals(n,true)}; suspend fun findByCRC(c:String)=rows.firstOrNull{it.crc32==c}; suspend fun findBySerial(s:String)=rows.firstOrNull{it.serial==s} }
