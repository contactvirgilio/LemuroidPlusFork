package com.swordfish.lemuroid.lib.storage
import com.swordfish.lemuroid.lib.library.db.entity.*
import android.net.Uri
import android.content.*
import kotlinx.coroutines.flow.*
class RomFiles
interface StorageProvider{ fun listBaseStorageFiles():Flow<List<BaseStorageFile>>; fun getInputStream(uri:Uri):java.io.InputStream?; fun unavailableUriPrefixes():List<String>; fun isListingIncomplete():Boolean; fun getStorageFile(b:BaseStorageFile):StorageFile?; fun getGameRomFiles(g:Game,d:List<DataFile>,v:Boolean):RomFiles }
class Prov:StorageProvider{ var out=setOf<String>(); var incomplete=false; val c=Context()
 override fun listBaseStorageFiles()=flow{ Io.root.listFiles()!!.sorted().filter{it.name !in out}.forEach{r-> r.walkTopDown().filter{it.isDirectory}.sorted().forEach{dir->emit(dir.listFiles()!!.filter{it.isFile}.sorted().map{val u=Uri("content://x/"+it.relativeTo(Io.root).path);BaseStorageFile(it.name,it.length(),u,u.path,it.lastModified())})} } }
 override fun getInputStream(uri:Uri)=c.contentResolver.openInputStream(uri); override fun unavailableUriPrefixes()=out.map{"content://x/$it/"}; override fun isListingIncomplete()=incomplete
 override fun getStorageFile(b:BaseStorageFile)=com.swordfish.lemuroid.lib.storage.local.DocumentFileParser.parseDocumentFile(c,b); override fun getGameRomFiles(g:Game,d:List<DataFile>,v:Boolean)=RomFiles() }
class StorageProviderRegistry(val p:Prov){ val enabledProviders:Iterable<StorageProvider> get()=listOf(p); fun getProvider(g:Game):StorageProvider=p }
