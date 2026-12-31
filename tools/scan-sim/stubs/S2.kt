package android.content
import java.io.*
class Context{ val contentResolver=ContentResolver(); val applicationContext get()=this; private val p=HashMap<String,SharedPreferences>(); fun getSharedPreferences(n:String,m:Int)=p.getOrPut(n){SharedPreferences()}; companion object{const val MODE_PRIVATE=0} }
class SharedPreferences{ private val m=java.util.concurrent.ConcurrentHashMap<String,Any>(); val all:Map<String,*> get()=HashMap(m); fun getString(k:String,d:String?)=m[k] as String??:d; @Suppress("UNCHECKED_CAST") fun getStringSet(k:String,d:Set<String>?)=m[k] as Set<String>??:d; fun edit()=E(); inner class E{ fun putString(k:String,v:String)=apply{m[k]=v}; fun putStringSet(k:String,v:Set<String>)=apply{m[k]=v}; fun remove(k:String)=apply{m.remove(k)}; fun commit()=true; fun apply(){} } }
object Io{ var bytes=0L; lateinit var root:File; fun file(u:android.net.Uri)=File(root,u.s.substringAfter("//x/")) }
class ContentResolver{ fun openFileDescriptor(u:android.net.Uri,m:String)=Pfd(RandomAccessFile(Io.file(u),"r")); fun openInputStream(u:android.net.Uri):InputStream?{ val f=FileInputStream(Io.file(u)); return object:FilterInputStream(BufferedInputStream(f,64)){ override fun read():Int{val r=super.read();if(r>=0)Io.bytes++;return r}; override fun read(b:ByteArray,o:Int,l:Int):Int{val r=super.read(b,o,l);if(r>0)Io.bytes+=r;return r} } } }

class Pfd(val r:RandomAccessFile):Closeable{ val fileDescriptor get()=r.fd; override fun close(){r.close()} }
