import android.content.*;import com.swordfish.lemuroid.lib.library.*;import com.swordfish.lemuroid.lib.library.db.*;import com.swordfish.lemuroid.lib.storage.*;import com.swordfish.lemuroid.lib.bios.*;import com.swordfish.lemuroid.metadata.libretrodb.*;import com.swordfish.lemuroid.metadata.libretrodb.db.*;import com.swordfish.lemuroid.metadata.libretrodb.db.entity.*;import java.io.File;import kotlinx.coroutines.*;import java.util.zip.*
fun main()=runBlocking{ val root=File("/tmp/cmp/fs");root.deleteRecursively();Io.root=root;val db=RetrogradeDatabase();val p=Prov();val bios=BiosManager();val man=LibretroDBManager();val stash=HiddenGamesStash(man.c)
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
 // Discs made by tools/disc-sim/make.py, in one folder.
 val discs=File(System.getenv("DISCS")?:"/none");fun put(n:String,to:String){val s=File(discs,n);if(s.isFile)File(root,to).let{it.parentFile.mkdirs();s.copyTo(it)}}
 man.dbInstance.rows+=LibretroRom("Game From Database (USA)","Game From Database (USA).cue","psx",serial="SLUS-00594");man.dbInstance.rows+=LibretroRom("3 Ninjas Kick Back (USA)","x (Track 01).bin","scd",serial="T-93175")
 listOf("ps1.chd" to "Badly named.chd","ps1_zlib.chd" to "z.chd","ps1old.chd" to "An Early One.chd","ps2dvd.chd" to "Black (USA).chd","ps2.iso" to "Bully.iso","ps2cd.chd" to "cd2.chd","scd.chd" to "ninja.chd","psp.iso" to "p.iso","psp.cso" to "p2.cso","psp.chd" to "p3.chd","gc.iso" to "Luigi.iso","gc.rvz" to "Pikmin.rvz","wii.rvz" to "Wii Sports.rvz","wii.iso" to "Wii.iso","gc.ciso" to "gc.ciso","pce.chd" to "Ys Book I & II.chd","ps1_zstd.chd" to "Vagrant Story (USA).chd","ps1_flac.chd" to "Ico (USA).chd","short.chd" to "Fantastic Four.chd","junk.bin" to "Tekken 5 (USA).zso","ps2.cso" to "b.cso").forEach{(a,b)->put(a,"ROMs/Mixed/$b")}
 put("ps1.bin","ROMs/Mixed/Cue Game.bin");if(discs.isDirectory)t("ROMs/Mixed/Cue Game.cue","FILE \"Cue Game.bin\" BINARY\n");put("ps2cd.bin","ROMs/Mixed/loose2.bin");put("ps1.chd","ROMs/psx/My Own Name.chd");put("ps2.iso","ROMs/psx/wrong folder.iso")
 suspend fun scan(m:String){Io.bytes=0;Ops.queries=0;Ops.writes=0;Thread.sleep(5);val ok=lib.indexLibrary();println("== $m complete=$ok bios=${bios.found}");db.g.values.sortedBy{it.fileUri}.filter{"/gb/g" !in it.fileUri||it.isFavorite}.forEach{x->println("${x.fileName}|${x.fileUri}|${x.title}|${x.systemId}|${x.isFavorite}|${x.lastPlayedAt}|${x.customName}|${db.d.values.filter{it.gameId==x.id}.map{it.fileName+it.fileUri+it.path}.sorted()}")};println("total ${db.g.size} data ${db.d.size}");println("#cost $m: bytes=${Io.bytes} queries=${Ops.queries} writes=${Ops.writes}")}
 fun ch(n:String,k:(com.swordfish.lemuroid.lib.library.db.entity.Game)->com.swordfish.lemuroid.lib.library.db.entity.Game){val x=db.g.values.first{it.fileName==n};db.g[x.id]=k(x)}
 println("systems ${GameSystem.count()}")
 if(discs.isDirectory&&System.getenv("ASK")!=null){ val u=UnsureDiscs; fun q()=u.questions(man.c).value!!.map{it.key+it.systems}
  put("ps1_zstd.chd","ROMs/Mixed/Fantastic Four (Disc 1).chd");put("ps1_flac.chd","ROMs/Mixed/Fantastic Four (Disc 2).chd");put("ps1_flac.chd","ROMs/Mixed/Nobody Knows.chd");put("junk.bin","ROMs/Mixed/Odd.chd")
  lib.indexLibrary();println("asks ${q()} new ${u.takeNew(man.c)} then ${u.takeNew(man.c)}");lib.indexLibrary();println("again ${q()} new ${u.takeNew(man.c)}")
  u.answer(man.c,u.questions(man.c).value!!.first{it.key=="Fantastic Four"},SystemID.PS2);println("after answer ${q()}");lib.indexLibrary(everyFile=true);println("${q()} "+db.g.values.filter{"Fantastic" in it.fileName}.map{it.fileName+" "+it.systemId})
  File(root,"ROMs/Mixed/Nobody Knows.chd").delete();lib.indexLibrary();println("file gone ${q()}");return@runBlocking }
 scan("first");ch("g7.gb"){it.copy(isFavorite=true,lastPlayedAt=5)};ch("sd1.gba"){it.copy(isFavorite=true,lastPlayedAt=9,customName="My SD")};ch("XS.chd"){it.copy(lastPlayedAt=3)}
 scan("nothing changed");f("ROMs/new/n.sfc","n");File(root,"ROMs/any/a.nes").delete();File(root,"ROMs/gba/b.GBA").renameTo(File(root,"ROMs/gba/b2.gba"));scan("one added, one gone, one renamed")
 t("ROMs/psx/MGS.cue","FILE \"MGS.bin\" BINARY\nFILE \"MGS2.bin\" BINARY\n");f("ROMs/psx/MGS2.bin","m2");scan("cue with one more bin")
 t("ROMs/psx/LoD.m3u","LoD1.chd\n");scan("shorter m3u")
 if(System.getenv("AGE")!=null){ 
  suspend fun age():Map<String,Long>{return db.gameDao().selectAll().associate{it.fileName to it.lastIndexedAt}}
  val a=age()
  f("ROMs/new/fresh.gba","fresh"); File(root,"ROMs/gb/g7.gb").let{it.copyTo(File(root,"ROMs/moved/g7.gb"));it.delete()}
  lib.indexLibrary();p.out=setOf("SD");lib.indexLibrary();println("sd out: sd1 listed ${"sd1.gba" in age()}");p.out=setOf();lib.indexLibrary();val b=age()
  println("moved keeps its date ${a["g7.gb"]==b["g7.gb"]} (now in ${db.g.values.first{it.fileName=="g7.gb"}.fileUri}), sd card games ${a["sd1.gba"]==b["sd1.gba"]&&a["sd2.iso"]==b["sd2.iso"]}, all others ${a.all{(k,v)->b[k]==v}}, new date only for ${b.keys-a.keys}");return@runBlocking }
 p.out=setOf("SD");scan("sd out");p.out=setOf();scan("sd back")
 p.incomplete=true;File(root,"ROMs/gb/g3.gb").delete();scan("incomplete listing");p.incomplete=false;scan("complete again")
 f("SD/copy/g9.gb","g9",500);scan("same game twice");File(root,"SD/ps2/sd2.iso").delete();File(root,"ROMs/psx/MGS2.bin").delete();scan("bin missing");f("ROMs/x/readme.dat","now one the database knows",3001);man.dbInstance.rows+=LibretroRom("Late","Late.bin","md",crc32=crc(File(root,"ROMs/x/readme.dat").readBytes()));scan("a file that was no game becomes one");f("ROMs/any/stray.sav","sv",70000);scan("another stray");scan("last")
}
