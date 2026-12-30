package android.content
import java.io.File
class ContentResolver { fun openOutputStream(u: android.net.Uri, m: String): java.io.OutputStream? = File(u.path).outputStream(); fun openInputStream(u: android.net.Uri): java.io.InputStream? = File(u.path).inputStream() }
open class Context(val root: File) { val applicationContext: Context get() = this; val filesDir = File(root, "files").apply { mkdirs() }; val contentResolver = ContentResolver()
    val prefs = HashMap<String, SharedPreferences>(); fun getSharedPreferences(n: String, m: Int) = prefs.getOrPut(n) { SharedPreferences() }; companion object { const val MODE_PRIVATE = 0 } }
class SharedPreferences { val map = LinkedHashMap<String, Any?>(); val all: MutableMap<String, *> get() = LinkedHashMap(map)
    fun getString(k: String, d: String?) = map[k] as String? ?: d; fun getInt(k: String, d: Int) = map[k] as Int? ?: d; fun getBoolean(k: String, d: Boolean) = map[k] as Boolean? ?: d
    @Suppress("UNCHECKED_CAST") fun getStringSet(k: String, d: Set<String>?): Set<String>? = map[k] as Set<String>? ?: d
    fun edit() = Editor()
    inner class Editor { private val ops = ArrayList<() -> Unit>(); private fun op(o: () -> Unit) = apply { ops += o }
        fun put(k: String, v: Any?) = op { map[k] = v }; fun putString(k: String, v: String?) = put(k, v); fun putInt(k: String, v: Int) = put(k, v); fun putBoolean(k: String, v: Boolean) = put(k, v); fun putLong(k: String, v: Long) = put(k, v); fun putFloat(k: String, v: Float) = put(k, v); fun putStringSet(k: String, v: Set<String>?) = put(k, v)
        fun remove(k: String) = op { map.remove(k) }; fun clear() = op { map.clear() }; fun commit(): Boolean { ops.forEach { it() }; return true }; fun apply() { commit() } } }
