package org.json
/** Keeps what was written under a number, which is its text. */
class JSONObject() { private val m = LinkedHashMap<String, Any?>(); constructor(s: String) : this() { m.putAll(kept[s.toInt()]) }
    fun put(k: String, v: Any?) = apply { m[k] = v }; fun isNull(k: String) = m[k] == null || m[k] === NULL; fun getInt(k: String) = m[k] as Int; fun getLong(k: String) = m[k] as Long; fun getBoolean(k: String) = m[k] as Boolean; fun getString(k: String) = m[k] as String
    fun optLong(k: String, d: Long) = m[k] as Long? ?: d; override fun toString(): String { kept += LinkedHashMap(m); return "${kept.size - 1}" }
    companion object { @JvmField val NULL = Any(); private val kept = ArrayList<Map<String, Any?>>() } }
