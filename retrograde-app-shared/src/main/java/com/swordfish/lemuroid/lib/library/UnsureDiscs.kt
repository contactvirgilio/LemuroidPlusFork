package com.swordfish.lemuroid.lib.library

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Discs that couldn't be read and whose name fits several systems: they wait in Settings → Games for
 * the owner of the games to say which one (owner, 2026-12-31, pick B). An answer counts for all the
 * discs of a game, and is kept.
 */
object UnsureDiscs {
    /** A game to ask about: [key] is its name without disc number and extension, [systems] the choices. */
    data class Question(val key: String, val systems: List<SystemID>)

    private val state = MutableStateFlow<List<Question>?>(null)
    private val seenNow = HashSet<String>()

    fun questions(context: Context): StateFlow<List<Question>?> {
        if (state.value == null) refresh(context)
        return state
    }

    fun answerFor(
        context: Context,
        fileName: String,
    ): SystemID? = prefs(context).getString(ANSWER + keyOf(fileName).lowercase(), null)?.let { systemOf(it) }

    @Synchronized
    fun ask(
        context: Context,
        uri: String,
        fileName: String,
        systems: List<SystemID>,
    ) {
        seenNow += uri
        val text = systems.joinToString(" ") { it.dbname } + "\t" + keyOf(fileName)
        if (prefs(context).getString(WAITING + uri, null) != text) prefs(context).edit().putString(WAITING + uri, text).commit()
    }

    @Synchronized
    fun answer(
        context: Context,
        question: Question,
        system: SystemID,
    ) {
        val editor = prefs(context).edit().putString(ANSWER + question.key.lowercase(), system.dbname)
        waiting(context).filterValues { it.key.equals(question.key, ignoreCase = true) }.keys.forEach { editor.remove(WAITING + it) }
        editor.commit()
        refresh(context)
    }

    @Synchronized
    fun scanStarted() = seenNow.clear()

    /** After a complete scan: the ones that are gone, or known by now, no longer wait. [unread] were skipped. */
    @Synchronized
    fun scanFinished(
        context: Context,
        unread: Set<String>,
    ) {
        val gone = waiting(context).keys.filter { it !in seenNow && it !in unread }
        if (gone.isNotEmpty()) prefs(context).edit().apply { gone.forEach { remove(WAITING + it) } }.commit()
        refresh(context)
    }

    /** How many wait that weren't told about yet; they count as told from now on. */
    @Synchronized
    fun takeNew(context: Context): Int {
        val keys = waiting(context).values.map { it.key.lowercase() }.toSet()
        val told = prefs(context).getStringSet(TOLD, emptySet()).orEmpty()
        if (told != keys) prefs(context).edit().putStringSet(TOLD, keys).apply()
        return (keys - told).size
    }

    private fun refresh(context: Context) {
        state.value = waiting(context).values.distinctBy { it.key.lowercase() }.sortedBy { it.key.lowercase() }
    }

    /** By file address. */
    private fun waiting(context: Context): Map<String, Question> =
        prefs(context).all.mapNotNull { (name, value) ->
            if (!name.startsWith(WAITING) || value !is String) return@mapNotNull null
            val systems = value.substringBefore('\t').split(' ').mapNotNull { systemOf(it) }
            name.removePrefix(WAITING) to Question(value.substringAfter('\t'), systems)
        }.toMap()

    private fun keyOf(fileName: String) = DiscNames.parse(fileName)?.base ?: fileName.substringBeforeLast('.')

    private fun systemOf(dbname: String) = SystemID.values().firstOrNull { it.dbname == dbname }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private const val FILE = "unsure_discs"
    private const val WAITING = "waiting:"
    private const val ANSWER = "answer:"
    private const val TOLD = "told"
}
