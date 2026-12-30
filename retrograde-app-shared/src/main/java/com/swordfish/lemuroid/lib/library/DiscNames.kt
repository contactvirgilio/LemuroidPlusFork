package com.swordfish.lemuroid.lib.library

/**
 * Games on several discs, told by their file names: "Final Fantasy VII (USA) (Disc 1).chd". Only a
 * number in brackets counts, so a series of demo discs ("Demo Disc 1") stays separate games.
 */
object DiscNames {
    /** [base] is the name without the disc and the extension; [total] is the 2 of "(Disc 1 of 2)". */
    data class Disc(val base: String, val number: Int, val total: Int?, val extension: String)

    private val TAG =
        Regex(
            """\s*[(\[]\s*(?:disc|disk|disco|cd)[\s_.#-]*(\d{1,2})(?:\s*(?:of|de|/)\s*(\d{1,2}))?\s*[)\]]""",
            RegexOption.IGNORE_CASE,
        )

    fun parse(fileName: String): Disc? {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        if (extension.isEmpty()) return null
        val name = fileName.substringBeforeLast('.')
        val tag = TAG.findAll(name).singleOrNull() ?: return null
        val base = name.removeRange(tag.range).trim()
        if (base.isEmpty()) return null
        return Disc(base, tag.groupValues[1].toInt(), tag.groupValues[2].toIntOrNull(), extension)
    }

    /** The one file that stands for all the discs, or null for a name without a disc number. */
    fun playlistFor(fileName: String): String? = parse(fileName)?.let { "${it.base}.$PLAYLIST" }

    /** A title without its disc number. */
    fun withoutDisc(title: String): String = title.replace(TAG, "").trim().ifEmpty { title }

    /** All of them there: 1, 2, 3... with none missing or twice, and as many as the names say. */
    fun isWholeSet(discs: List<Disc>): Boolean =
        discs.size >= 2 &&
            discs.map { it.number }.sorted() == (1..discs.size).toList() &&
            discs.all { it.total == null || it.total == discs.size }

    /** The files a playlist names, leaving out its remarks and empty lines. */
    fun playlistEntries(lines: List<String>): List<String> =
        lines.map { it.trim().removePrefix("\uFEFF") }.filter { it.isNotEmpty() && !it.startsWith("#") }

    const val PLAYLIST = "m3u"
}
