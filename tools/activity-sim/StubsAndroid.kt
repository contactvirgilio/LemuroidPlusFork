package android.content
open class Context(val filesDir: java.io.File) { val applicationContext: Context get() = this
    fun getString(id: Int) = "Mon,Tue,Wed,Thu,Fri,Sat,Sun" }
