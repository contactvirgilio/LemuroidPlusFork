package android.content
import java.io.*
class Context{ val contentResolver=ContentResolver() }
object Io{ var bytes=0L; lateinit var root:File; fun file(u:android.net.Uri)=File(root,u.s.substringAfter("//x/")) }
class ContentResolver{ fun openFileDescriptor(u:android.net.Uri,m:String)=Pfd(RandomAccessFile(Io.file(u),"r")); fun openInputStream(u:android.net.Uri):InputStream?{ val f=FileInputStream(Io.file(u)); return object:FilterInputStream(BufferedInputStream(f,64)){ override fun read():Int{val r=super.read();if(r>=0)Io.bytes++;return r}; override fun read(b:ByteArray,o:Int,l:Int):Int{val r=super.read(b,o,l);if(r>0)Io.bytes+=r;return r} } } }

class Pfd(val r:RandomAccessFile):Closeable{ val fileDescriptor get()=r.fd; override fun close(){r.close()} }
