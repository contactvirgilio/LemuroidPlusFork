package com.swordfish.lemuroid.lib.library.db
import com.swordfish.lemuroid.lib.library.db.entity.*
object Ops{ var queries=0; var writes=0 }
class RetrogradeDatabase{ val g=java.util.TreeMap<Int,Game>(); val d=java.util.TreeMap<Int,DataFile>(); var n=0; var m=0; val gd=GD(); val dd=DD(); fun gameDao()=gd; fun dataFileDao()=dd
 inner class GD{ suspend fun selectAll():List<Game>{Ops.queries++;return g.values.toList()}; fun selectByFileUri(u:String):Game?{Ops.queries++;return g.values.firstOrNull{it.fileUri==u}}; fun selectByLastIndexedAtLessThan(t:Long):List<Game>{Ops.queries++;return g.values.filter{it.lastIndexedAt<t}}; fun selectExistingIds(i:List<Int>)=i.filter{it in g}
  fun insert(l:List<Game>):List<Long>{Ops.writes+=l.size;return l.map{x->check(g.values.none{it.fileUri==x.fileUri});val i=if(x.id!=0)x.id else {n=maxOf(n,g.keys.maxOrNull()?:0)+1;n};check(i !in g);g[i]=x.copy(id=i);i.toLong()}}
  fun update(l:List<Game>){Ops.writes+=l.size;l.forEach{if(it.id in g)g[it.id]=it}}; suspend fun update(x:Game){update(listOf(x))}
  fun delete(l:List<Game>){Ops.writes+=l.size;l.forEach{x->g.remove(x.id);d.values.removeAll{it.gameId==x.id}}} }
 inner class DD{ fun selectAll():List<DataFile>{Ops.queries++;return d.values.toList()}; fun selectByLastIndexedAtLessThan(t:Long):List<DataFile>{Ops.queries++;return d.values.filter{it.lastIndexedAt<t}}
  fun insert(l:List<DataFile>){Ops.writes+=l.size;l.forEach{check(it.gameId in g);m++;d[m]=it.copy(id=m)}}; fun delete(l:List<DataFile>){Ops.writes+=l.size;l.forEach{d.remove(it.id)}} } }
