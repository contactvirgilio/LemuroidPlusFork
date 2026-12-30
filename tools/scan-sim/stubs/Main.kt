import android.content.*;import com.swordfish.lemuroid.lib.library.*;import com.swordfish.lemuroid.lib.library.db.*;import com.swordfish.lemuroid.lib.storage.*;import com.swordfish.lemuroid.lib.bios.*;import com.swordfish.lemuroid.metadata.libretrodb.*;import com.swordfish.lemuroid.metadata.libretrodb.db.*;import com.swordfish.lemuroid.metadata.libretrodb.db.entity.*;import java.io.File;import kotlinx.coroutines.*;import java.util.zip.*
fun main()=runBlocking{ val root=File("/tmp/cmp/fs");root.deleteRecursively();Io.root=root;val db=RetrogradeDatabase();val p=Prov();val bios=BiosManager();val man=LibretroDBManager();val stash=HiddenGamesStash()
 fun crc(b:ByteArray)=CRC32().apply{update(b)}.value.let{"%08X".format(it)}
 fun f(path:String,seed:String,size:Int=3000):ByteArray{val b=ByteArray(size){(seed.hashCode()*31+it*7+it/251).toByte()};File(root,path).apply{parentFile.mkdirs();writeBytes(b)};return b}
 fun t(path:String,s:String){File(root,path).apply{parentFile.mkdirs();writeText(s)}}
 val lib=LemuroidLibrary(stash,db,{StorageProviderRegistry(p)},{LibretroDBMetadataProvider(man)},bios/*UNKNOWN*/)
 man.dbInstance.rows+=LibretroRom("Super Mario World","Super Mario World (USA).sfc","snes",crc32=crc(f("ROMs/any/renamed.sfc","smw")))
 man.dbInstance.rows+=LibretroRom("Sonic","Sonic.md","md",crc32=crc(f("ROMs/x/unk.bin","sonic",524288)))
 man.dbInstance.rows+=LibretroRom("Pitfall","Pitfall.bin","atari2600",crc32=crc(f("ROMs/x/pit.bin","pit",4096)));f("ROMs/x/empty.bin","e",0)
 man.dbInstance.rows+=LibretroRom("Metal Slug DB","mslug.zip","fbneo")
 (1..300).forEach{f("ROMs/gb/g$it.gb","g$it",500)};f("ROMs/any/a.nes","a");f("ROMs/gba/b.GBA","b")
 f("ROMs/ps2/ICO (USA).iso","ico",900000);f("ROMs/ps2/XS.chd","xs",900000);f("ROMs/ps2/scph5501.bin","bios",524288);f("ROMs/gc/RE4.rvz","re4",900000);f("ROMs/gc/W.iso","w",400000);f("ROMs/psx/FF7 (Disc 1).chd","f1",900000);f("ROMs/psx/FF7 (Disc 2).chd","f2",900000);f("ROMs/stray.chd","st",900000);f("ROMs/psp/c.cso","cso",500000)
 t("ROMs/psx/MGS.cue","FILE \"MGS.bin\" BINARY\n");f("ROMs/psx/MGS.bin","mgs",90000);t("ROMs/psx/Bad.cue","FILE \"no.bin\" BINARY\n")
 f("ROMs/psx/LoD1.chd","l1");f("ROMs/psx/LoD2.chd","l2");t("ROMs/psx/LoD.m3u","LoD1.chd\nLoD2.chd\n")
 f("ROMs/Arcade/mslug.zip","ms");f("ROMs/Arcade/neogeo.zip","ng");f("ROMs/Arcade/zz.zip","zz");f("ROMs/x/scph5501.bin","bios2",524288);f("ROMs/x/tiny.bin","tiny",3000);f("ROMs/ps2/tiny2.bin","tiny2",3000);f("ROMs/x/pic.png","p");f("ROMs/x/readme.dat","r")
 ZipOutputStream(File(root,"ROMs/any/z.zip").outputStream()).use{z->val b=ByteArray(3000){(it*it*31+it/3).toByte()};z.setLevel(0);val e=ZipEntry("Inner.gba");e.method=ZipEntry.STORED;e.size=3000;e.compressedSize=3000;e.crc=CRC32().apply{update(b)}.value;z.putNextEntry(e);z.write(b);z.closeEntry()}
 f("SD/sd1.gba","s1");f("SD/ps2/sd2.iso","s2",50000);f("SD/g1.gb","g1",500)
 suspend fun scan(m:String){Io.bytes=0;Ops.queries=0;Ops.writes=0;Thread.sleep(5);val ok=lib.indexLibrary();println("== $m complete=$ok bios=${bios.found}");db.g.values.sortedBy{it.fileUri}.filter{"/gb/g" !in it.fileUri||it.isFavorite}.forEach{x->println("${x.fileName}|${x.fileUri}|${x.title}|${x.systemId}|${x.isFavorite}|${x.lastPlayedAt}|${x.customName}|${db.d.values.filter{it.gameId==x.id}.map{it.fileName+it.fileUri+it.path}.sorted()}")};println("total ${db.g.size} data ${db.d.size}");println("#cost $m: bytes=${Io.bytes} queries=${Ops.queries} writes=${Ops.writes}")}
 fun ch(n:String,k:(com.swordfish.lemuroid.lib.library.db.entity.Game)->com.swordfish.lemuroid.lib.library.db.entity.Game){val x=db.g.values.first{it.fileName==n};db.g[x.id]=k(x)}
 println("systems ${GameSystem.count()}")
 scan("first");ch("g7.gb"){it.copy(isFavorite=true,lastPlayedAt=5)};ch("sd1.gba"){it.copy(isFavorite=true,lastPlayedAt=9,customName="My SD")};ch("XS.chd"){it.copy(lastPlayedAt=3)}
 scan("nothing changed");f("ROMs/new/n.sfc","n");File(root,"ROMs/any/a.nes").delete();File(root,"ROMs/gba/b.GBA").renameTo(File(root,"ROMs/gba/b2.gba"));scan("one added, one gone, one renamed")
 t("ROMs/psx/MGS.cue","FILE \"MGS.bin\" BINARY\nFILE \"MGS2.bin\" BINARY\n");f("ROMs/psx/MGS2.bin","m2");scan("cue with one more bin")
 t("ROMs/psx/LoD.m3u","LoD1.chd\n");scan("shorter m3u")
 p.out=setOf("SD");scan("sd out");p.out=setOf();scan("sd back")
 p.incomplete=true;File(root,"ROMs/gb/g3.gb").delete();scan("incomplete listing");p.incomplete=false;scan("complete again")
 f("SD/copy/g9.gb","g9",500);scan("same game twice");File(root,"SD/ps2/sd2.iso").delete();File(root,"ROMs/psx/MGS2.bin").delete();scan("bin missing");f("ROMs/x/readme.dat","now one the database knows",3001);man.dbInstance.rows+=LibretroRom("Late","Late.bin","md",crc32=crc(File(root,"ROMs/x/readme.dat").readBytes()));scan("a file that was no game becomes one");f("ROMs/any/stray.sav","sv",70000);scan("another stray");scan("last")
}
