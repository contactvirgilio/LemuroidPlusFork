package com.swordfish.lemuroid.lib.library
import com.swordfish.lemuroid.lib.library.db.entity.Game
class HiddenGamesStash{ val m=HashMap<String,Game>(); fun put(l:List<Game>){l.forEach{m[it.fileUri]=it}}; fun restore(g:Game,free:(Int)->Boolean):Game{val o=m.remove(g.fileUri)?:return g;return g.copy(id=if(free(o.id))o.id else 0,isFavorite=o.isFavorite,lastPlayedAt=o.lastPlayedAt,customName=o.customName)} }
object Paprium{ fun isPapriumRom(n:String)=n.contains("paprium",true)&&n.endsWith(".bin") }
class ScanOptions(val scanByFilename:Boolean=true,val scanByUniqueExtension:Boolean=true,val scanByPathAndFilename:Boolean=false,val scanByPathAndSupportedExtensions:Boolean=true)
class GameSystem(val id:SystemID,val uniqueExtensions:List<String>,val supportedExtensions:List<String>,val scanOptions:ScanOptions){ companion object{
 private val R by lazy{ val src=java.io.File("/home/claude/lemuroidplusfork/retrograde-app-shared/src/main/java/com/swordfish/lemuroid/lib/library/GameSystem.kt").readText(); val body=src.substring(src.indexOf("SYSTEMS ="))
  val parts=Regex("GameSystem\\(\\s+SystemID\\.(\\w+),").findAll(body).toList(); parts.mapIndexed{i,p->val t=body.substring(p.range.first,if(i+1<parts.size)parts[i+1].range.first else body.indexOf("byIdCache"))
   fun l(k:String)=Regex("$k = listOf\\((.*?)\\)",RegexOption.DOT_MATCHES_ALL).find(t)?.groupValues?.get(1)?.let{Regex("\"(\\w+)\"").findAll(it).map{x->x.groupValues[1]}.toList()}
   fun b(k:String,d:Boolean)=Regex("$k = (true|false)").find(t)?.groupValues?.get(1)?.toBoolean()?:d
   val u=l("uniqueExtensions")?:listOf(); GameSystem(SystemID.valueOf(p.groupValues[1]),u,l("supportedExtensions")?:u,ScanOptions(b("scanByFilename",true),b("scanByUniqueExtension",true),b("scanByPathAndFilename",false),b("scanByPathAndSupportedExtensions",true)))} }
 fun findById(s:String)=R.first{it.id.dbname==s}; fun findByUniqueFileExtension(e:String)=R.firstOrNull{e.lowercase() in it.uniqueExtensions}; fun count()=R.size } }
