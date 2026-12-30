// The few parts of org.json the backup uses.
package org.json
class JSONException(m: String) : Exception(m)
private fun q(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\t", "\\t") + "\""
private fun w(v: Any?): String = when (v) { is String -> q(v); is Float, is Double, is Number, is Boolean -> v.toString(); null -> "null"; else -> v.toString() }
class JSONArray() { val l = ArrayList<Any?>(); constructor(c: Collection<*>) : this() { l.addAll(c) }; fun length() = l.size; fun getString(i: Int) = l[i].toString(); override fun toString() = l.joinToString(",", "[", "]") { w(it) } }
class JSONObject() { val m = LinkedHashMap<String, Any?>(); constructor(t: String) : this() { m.putAll((P(t).also { it.ws() }.v() as? JSONObject ?: throw JSONException("not an object")).m) }
    fun put(k: String, v: Any?): JSONObject { if (v == null) m.remove(k) else m[k] = v; return this }; fun has(k: String) = k in m; fun keys(): Iterator<String> = m.keys.iterator(); fun length() = m.size; fun remove(k: String) = m.remove(k)
    fun get(k: String): Any = m[k] ?: throw JSONException("No value for $k"); fun getString(k: String) = get(k).toString(); fun getInt(k: String) = (get(k) as Number).toInt(); fun getLong(k: String) = (get(k) as Number).toLong(); fun getDouble(k: String) = (get(k) as Number).toDouble(); fun getBoolean(k: String) = get(k) as Boolean; fun getJSONObject(k: String) = get(k) as JSONObject; fun getJSONArray(k: String) = get(k) as JSONArray
    fun optString(k: String) = m[k]?.toString() ?: ""; fun optLong(k: String) = (m[k] as? Number)?.toLong() ?: 0L; fun optJSONObject(k: String) = m[k] as? JSONObject; fun optJSONArray(k: String) = m[k] as? JSONArray
    override fun toString() = m.entries.joinToString(",", "{", "}") { q(it.key) + ":" + w(it.value) }; fun toString(i: Int) = toString() }
private class P(val s: String) { var i = 0; fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
    fun v(): Any? { ws(); if (i >= s.length) throw JSONException("end"); return when (s[i]) { '{' -> { i++; val o = JSONObject(); ws(); if (s[i] == '}') i++ else while (true) { ws(); val k = str(); ws(); i++; o.put(k, v()); ws(); if (s[i++] == '}') break }; o }
        '[' -> { i++; val a = JSONArray(); ws(); if (s[i] == ']') i++ else while (true) { a.l += v(); ws(); if (s[i++] == ']') break }; a }
        '"' -> str(); else -> { val b = i; while (i < s.length && s[i] !in ",]} \n") i++; when (val t = s.substring(b, i)) { "true" -> true; "false" -> false; "null" -> null; else -> if (t.toLongOrNull() != null) t.toLong() else t.toDoubleOrNull() ?: throw JSONException(t) } } } }
    fun str(): String { i++; val b = StringBuilder(); while (s[i] != '"') { if (s[i] == '\\') { i++; b.append(when (s[i]) { 'n' -> '\n'; 't' -> '\t'; else -> s[i] }) } else b.append(s[i]); i++ }; i++; return b.toString() } }
