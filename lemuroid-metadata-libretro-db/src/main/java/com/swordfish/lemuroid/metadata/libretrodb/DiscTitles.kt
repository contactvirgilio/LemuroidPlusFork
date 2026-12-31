package com.swordfish.lemuroid.metadata.libretrodb

import java.text.Normalizer

/** Titles of disc games boiled down to letters and numbers, to compare file names with a list of them. */
object DiscTitles {
    private val TAGS = Regex("\\([^)]*\\)|\\[[^\\]]*\\]")
    private val ARTICLE_AFTER = Regex("^(.*?), ?(the|an|a)(?![a-z])(.*)$", RegexOption.IGNORE_CASE)
    private val ACCENTS = Regex("\\p{Mn}")
    private val ARTICLE_BEFORE = Regex("^\\s*(the|an|a)[\\s_]+")
    private val OTHERS = Regex("[^a-z0-9]")

    /** "Legend of Dragoon, The (USA) (Disc 1)" and "The Legend of Dragoon" are both "legendofdragoon". */
    fun key(title: String): String {
        val plain = title.replace(TAGS, " ").let { name -> ARTICLE_AFTER.find(name)?.let { it.groupValues[1] + it.groupValues[3] } ?: name }
        return Normalizer.normalize(plain, Normalizer.Form.NFD)
            .replace(ACCENTS, "")
            .lowercase()
            .replace("&", "and")
            .replace(ARTICLE_BEFORE, "")
            .replace(OTHERS, "")
    }
}
