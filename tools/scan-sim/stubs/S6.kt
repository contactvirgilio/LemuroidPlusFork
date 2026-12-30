package com.swordfish.lemuroid.lib.bios
import com.swordfish.lemuroid.lib.storage.StorageFile
class BiosManager{ val found=sortedSetOf<String>(); fun tryAddBiosAfter(f:StorageFile,i:java.io.InputStream,t:Long):Boolean{ if(f.name=="scph5501.bin"||f.crc=="AAAA"){found+=f.name;return true};return false}; fun importFromBiosFolder(t:Long)=0; fun deleteBiosBefore(t:Long){} }
