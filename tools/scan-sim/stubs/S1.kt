package android.net
class Uri(val s:String){ override fun toString()=s; val path:String? get()=s.substringAfter("//x"); override fun equals(other:Any?)=other is Uri&&other.s==s; override fun hashCode()=s.hashCode(); companion object{ fun parse(s:String)=Uri(s)} }
