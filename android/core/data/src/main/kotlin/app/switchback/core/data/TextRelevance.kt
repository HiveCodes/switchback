package app.switchback.core.data

import app.switchback.core.model.Trail
import java.text.Normalizer

/**
 * Relevance scoring for free-text trail search. Case and accents are ignored ("Zürich" matches
 * "zurich"). The query is split into words and every word must match somewhere; each word scores
 * by the best place it matches, in this order: name prefix, name word prefix, elsewhere in the
 * name, region, tag.
 */
object TextRelevance {
    const val NAME_PREFIX = 50
    const val NAME_WORD = 40
    const val NAME_CONTAINS = 30
    const val REGION = 20
    const val TAG = 10
    /** Added when the whole query is a prefix of the name, so "lake loop" beats "loop around lake". */
    const val WHOLE_QUERY_PREFIX_BONUS = 100

    private val ACCENTS = Regex("\\p{M}+")
    private val SEPARATORS = Regex("[^\\p{L}\\p{N}]+")

    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(ACCENTS, "").lowercase().trim()

    fun tokens(query: String): List<String> = normalize(query).split(SEPARATORS).filter { it.isNotEmpty() }

    /** Score of [trail] for the already-split [tokens], or null if any token matches nothing. */
    fun score(trail: Trail, tokens: List<String>): Int? {
        if (tokens.isEmpty()) return 0
        val name = normalize(trail.name)
        val nameWords = name.split(SEPARATORS).filter { it.isNotEmpty() }
        val region = normalize(trail.region)
        val regionWords = region.split(SEPARATORS).filter { it.isNotEmpty() }
        val tags = trail.tags.map(::normalize)
        var total = 0
        for (t in tokens) {
            total += when {
                name.startsWith(t) -> NAME_PREFIX
                nameWords.any { it.startsWith(t) } -> NAME_WORD
                t in name -> NAME_CONTAINS
                regionWords.any { it.startsWith(t) } -> REGION
                tags.any { it.startsWith(t) } -> TAG
                else -> return null
            }
        }
        if (name.startsWith(tokens.joinToString(" "))) total += WHOLE_QUERY_PREFIX_BONUS
        return total
    }
}
