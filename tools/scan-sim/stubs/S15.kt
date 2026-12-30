package com.swordfish.lemuroid.lib.library
import com.swordfish.lemuroid.lib.storage.BaseStorageFile
class UnknownFiles{ var m=mapOf<String,String>(); fun load()=m; fun save(f:Map<String,String>){m=HashMap(f)}; companion object{ fun mark(f:BaseStorageFile):String?=if(f.lastModified>0)"${f.size}:${f.lastModified}" else null } }
