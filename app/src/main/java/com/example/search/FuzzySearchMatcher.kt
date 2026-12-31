package com.example.search

import com.example.model.DebugFlags
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

/**
 * Tiered ranking constants grouped at the top of the matcher for easy calibration.
 */
object FuzzySearchScores {
    const val EXACT = 1000 // Exact full-string (or hyphen/space-compact) match — highest priority.
    const val PREFIX = 850 // Target starts with the query (word-boundary prefix scores slightly below at 780).
    const val CONTAINS = 650 // Query appears as a contiguous substring inside the target.
    const val SUBSEQUENCE = 450 // All query characters appear in order inside target (e.g. "wtsp" -> "WhatsApp").
    const val FUZZY = 250 // Damerau-Levenshtein match within allowed edit budget (e.g. "chorme" -> "Chrome").

    internal const val WORD_PREFIX = 780 // Individual word inside a multi-word label starts with the query.
}

/**
 * Live runtime tuning parameters for [computeFuzzyScore], exposed in the RepixelUI Debug panel.
 */
data class FuzzySearchConfig(
    val enabled: Boolean = DebugFlags.DEFAULT_FUZZY_SEARCH_ENABLED,
    val minQueryLength: Int = DebugFlags.DEFAULT_FUZZY_MIN_QUERY_LENGTH,
    val maxEdits: Int = DebugFlags.DEFAULT_FUZZY_MAX_EDITS,
) {
    companion object {
        fun from(debugFlags: DebugFlags): FuzzySearchConfig = FuzzySearchConfig(
            enabled = debugFlags.fuzzySearchEnabled,
            minQueryLength = DebugFlags.normalizeFuzzyMinQueryLength(debugFlags.fuzzyMinQueryLength),
            maxEdits = DebugFlags.normalizeFuzzyMaxEdits(debugFlags.fuzzyMaxEdits),
        )
    }
}

internal val SEARCH_DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
internal val SEARCH_WHITESPACE_REGEX = Regex("\\s+")
internal val SEARCH_WORD_SPLIT_REGEX = Regex("[\\s._\\-/&]+")

/**
 * Normalizes text for search comparisons: lowercase, diacritic/accent-free, trimmed, and with
 * repeated internal spaces collapsed into a single space.
 */
internal fun normalizeSearchText(input: String): String {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return ""
    val decomposed = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
    val stripped = SEARCH_DIACRITICS_REGEX.replace(decomposed, "").lowercase(Locale.ROOT)
    return SEARCH_WHITESPACE_REGEX.replace(stripped, " ")
}

private fun compactSearchText(normalized: String): String {
    if (normalized.indexOf('-') < 0 && normalized.indexOf(' ') < 0) return normalized
    val sb = StringBuilder(normalized.length)
    for (i in normalized.indices) {
        val c = normalized[i]
        if (c != '-' && c != ' ') sb.append(c)
    }
    return sb.toString()
}

/**
 * Shared tiered fuzzy search scorer used across installed apps, system settings, and app shortcuts.
 *
 * Evaluation order preserves strict relevance priority:
 * 1. Exact / starts-with (including word-prefix)
 * 2. Substring (`contains`)
 * 3. In-order subsequence (e.g. `"wtsp"` -> `"WhatsApp"`, `"cfg"` -> `"Configuración"`)
 * 4. Damerau-Levenshtein distance (adjacent transposition = 1 error, e.g. `"chorme"` -> `"Chrome"`),
 *    evaluated per word on multi-word targets so long labels never penalize a single-word match.
 *
 * Returns `null` when [target] does not match [query] under [config].
 */
fun computeFuzzyScore(
    query: String,
    target: String,
    config: FuzzySearchConfig = FuzzySearchConfig(),
): Int? {
    val normalizedQuery = normalizeSearchText(query)
    val normalizedTarget = normalizeSearchText(target)
    return computeFuzzyScoreNormalized(
        normalizedQuery = normalizedQuery,
        normalizedTarget = normalizedTarget,
        config = config,
    )
}

internal fun computeFuzzyScoreNormalized(
    normalizedQuery: String,
    normalizedTarget: String,
    config: FuzzySearchConfig = FuzzySearchConfig(),
): Int? {
    if (normalizedQuery.isEmpty() || normalizedTarget.isEmpty()) return null

    val compactQuery = compactSearchText(normalizedQuery)
    val compactTarget = compactSearchText(normalizedTarget)

    // Tier 1: Exact or starts-with (including hyphen/space-compact equality like "wifi" -> "Wi-Fi").
    if (normalizedTarget == normalizedQuery ||
        (compactQuery.isNotEmpty() && compactTarget == compactQuery)
    ) {
        return FuzzySearchScores.EXACT
    }
    if (normalizedTarget.startsWith(normalizedQuery) ||
        (compactQuery.isNotEmpty() && compactTarget.startsWith(compactQuery))
    ) {
        return FuzzySearchScores.PREFIX
    }

    val targetWords = splitSearchWords(normalizedTarget)
    for (word in targetWords) {
        if (word.startsWith(normalizedQuery)) {
            return FuzzySearchScores.WORD_PREFIX
        }
    }

    // Tier 2: Contiguous substring (contains).
    if (normalizedTarget.contains(normalizedQuery) ||
        (compactQuery.length >= 2 && compactTarget.contains(compactQuery))
    ) {
        return FuzzySearchScores.CONTAINS
    }

    if (!config.enabled) return null

    // Tier 3: In-order subsequence (e.g. "wtsp" -> "WhatsApp", "cfg" -> "Configuración").
    val subsequenceScore = scoreSubsequenceMatch(
        compactQuery = compactQuery,
        targetWords = targetWords,
        compactTarget = compactTarget,
    )
    if (subsequenceScore != null) {
        return subsequenceScore
    }

    // Tier 4: Damerau-Levenshtein distance (adjacent transposition = 1 error).
    val minLen = DebugFlags.normalizeFuzzyMinQueryLength(config.minQueryLength)
    val configuredMaxEdits = DebugFlags.normalizeFuzzyMaxEdits(config.maxEdits)
    if (configuredMaxEdits <= 0 || compactQuery.length < minLen) {
        return null
    }

    return scoreDamerauLevenshteinMatch(
        normalizedQuery = normalizedQuery,
        compactQuery = compactQuery,
        normalizedTarget = normalizedTarget,
        compactTarget = compactTarget,
        targetWords = targetWords,
        configuredMaxEdits = configuredMaxEdits,
    )
}

private fun splitSearchWords(normalizedText: String): List<String> =
    normalizedText.split(SEARCH_WORD_SPLIT_REGEX).filter { it.isNotEmpty() }

private fun scoreSubsequenceMatch(
    compactQuery: String,
    targetWords: List<String>,
    compactTarget: String,
): Int? {
    if (compactQuery.length < 2) return null

    // 1. Prefer an in-order subsequence contained within a single word (e.g. "wtsp" -> "whatsapp", "cfg" -> "configuracion").
    var bestWordScore = -1
    for (word in targetWords) {
        if (word.length <= compactQuery.length) continue
        val span = findSubsequenceSpan(query = compactQuery, target = word) ?: continue
        val startsAtWordBegin = span.first == 0
        if (!startsAtWordBegin && compactQuery.length < 3) continue
        val extraSpan = (span.second - span.first + 1) - compactQuery.length
        val penalty = (extraSpan * 6 + if (startsAtWordBegin) 0 else 18).coerceAtMost(85)
        val candidate = FuzzySearchScores.SUBSEQUENCE - penalty
        if (candidate > bestWordScore) {
            bestWordScore = candidate
        }
    }
    if (bestWordScore > 0) return bestWordScore

    // 2. Multi-word subsequence (e.g. "gmaps" -> "Google Maps" or initials like "ap" -> "About Phone").
    if (targetWords.size < 2 || compactTarget.length <= compactQuery.length) return null

    // Check word-initial match for short 2-char abbreviations (e.g. "ap" -> "About Phone").
    if (compactQuery.length == 2) {
        var qIdx = 0
        for (word in targetWords) {
            if (word[0] == compactQuery[qIdx]) {
                qIdx += 1
                if (qIdx == compactQuery.length) {
                    return FuzzySearchScores.SUBSEQUENCE - 35
                }
            }
        }
        return null
    }

    // For 3+ char multi-word abbreviations, require the first query character to anchor a word start
    // so scattered unrelated letters across long setting labels do not produce noisy hits.
    var offset = 0
    for (word in targetWords) {
        if (word[0] == compactQuery[0]) {
            val subTarget = compactTarget.substring(offset)
            val span = findSubsequenceSpan(query = compactQuery, target = subTarget)
            if (span != null && span.first == 0) {
                val extraSpan = (span.second - span.first + 1) - compactQuery.length
                val penalty = (20 + extraSpan * 5).coerceAtMost(95)
                return FuzzySearchScores.SUBSEQUENCE - penalty
            }
        }
        offset += word.length
    }
    return null
}

/**
 * Finds the first index and last index of [query] matched as an in-order subsequence in [target],
 * or `null` if [query] is not a subsequence of [target].
 */
private fun findSubsequenceSpan(query: String, target: String): Pair<Int, Int>? {
    if (query.isEmpty() || query.length > target.length) return null
    var qIdx = 0
    var firstIdx = -1
    var lastIdx = -1
    for (tIdx in target.indices) {
        if (target[tIdx] == query[qIdx]) {
            if (firstIdx < 0) firstIdx = tIdx
            lastIdx = tIdx
            qIdx += 1
            if (qIdx == query.length) {
                return firstIdx to lastIdx
            }
        }
    }
    return null
}

private fun scoreDamerauLevenshteinMatch(
    normalizedQuery: String,
    compactQuery: String,
    normalizedTarget: String,
    compactTarget: String,
    targetWords: List<String>,
    configuredMaxEdits: Int,
): Int? {
    var bestScore = -1
    val isSingleWordQuery = normalizedQuery.indexOf(' ') < 0

    if (isSingleWordQuery) {
        // Evaluate each word independently so long multi-word labels do not penalize a single-word match.
        for (word in targetWords) {
            val allowed = maxAllowedEditsForWord(word.length, configuredMaxEdits)
            if (allowed <= 0) continue
            val dist = damerauLevenshteinDistance(normalizedQuery, word, allowed)
            if (dist in 1..allowed) {
                val candidate = computeEditDistanceScore(dist, abs(normalizedQuery.length - word.length))
                if (candidate > bestScore) bestScore = candidate
            }
        }

        // Also check compact target for hyphenated/joined words (e.g. "wiif" -> "Wi-Fi").
        if (compactTarget != normalizedTarget && targetWords.size <= 3) {
            val allowed = maxAllowedEditsForWord(compactTarget.length, configuredMaxEdits)
            if (allowed > 0) {
                val dist = damerauLevenshteinDistance(compactQuery, compactTarget, allowed)
                if (dist in 1..allowed) {
                    val candidate = computeEditDistanceScore(dist, abs(compactQuery.length - compactTarget.length))
                    if (candidate > bestScore) bestScore = candidate
                }
            }
        }
    } else {
        // Multi-word query: compare against full normalized target (e.g. "take slefie" -> "Take selfie").
        val allowed = maxAllowedEditsForWord(normalizedTarget.length, configuredMaxEdits)
        if (allowed > 0) {
            val dist = damerauLevenshteinDistance(normalizedQuery, normalizedTarget, allowed)
            if (dist in 1..allowed) {
                bestScore = computeEditDistanceScore(dist, abs(normalizedQuery.length - normalizedTarget.length))
            }
        }
    }

    return bestScore.takeIf { it > 0 }
}

private fun computeEditDistanceScore(distance: Int, lengthDiff: Int): Int {
    val penalty = (distance - 1) * 55 + lengthDiff.coerceAtMost(4) * 6
    return (FuzzySearchScores.FUZZY - penalty).coerceAtLeast(100)
}

/**
 * Allows up to 1 error on words of 3–5 letters and up to 2 errors on words of 6+ letters,
 * always capped by [configuredMaxEdits].
 */
internal fun maxAllowedEditsForWord(wordLength: Int, configuredMaxEdits: Int): Int {
    if (configuredMaxEdits <= 0) return 0
    val lengthCap = when {
        wordLength >= 6 -> 2
        wordLength >= 3 -> 1
        else -> 0
    }
    return minOf(lengthCap, configuredMaxEdits)
}

/**
 * Computes Optimal String Alignment (Damerau-Levenshtein) distance where adjacent character
 * transpositions count as 1 error (e.g. `"chorme"` -> `"chrome"` = 1).
 *
 * Uses three flat `IntArray` rows with length-difference pre-check and early row-minimum exit
 * to keep memory and CPU overhead minimal. Returns `-1` when distance exceeds [maxDistance].
 */
internal fun damerauLevenshteinDistance(
    source: String,
    target: String,
    maxDistance: Int,
): Int {
    if (maxDistance < 0) return -1
    val m = source.length
    val n = target.length
    if (abs(m - n) > maxDistance) return -1
    if (m == 0) return if (n <= maxDistance) n else -1
    if (n == 0) return if (m <= maxDistance) m else -1

    var prevPrev = IntArray(n + 1)
    var prev = IntArray(n + 1) { it }
    var curr = IntArray(n + 1)

    for (i in 1..m) {
        curr[0] = i
        var rowMin = i
        val sChar = source[i - 1]
        for (j in 1..n) {
            val tChar = target[j - 1]
            val cost = if (sChar == tChar) 0 else 1
            var best = minOf(
                prev[j] + 1,
                curr[j - 1] + 1,
                prev[j - 1] + cost,
            )
            if (
                i > 1 && j > 1 &&
                sChar == target[j - 2] &&
                source[i - 2] == tChar
            ) {
                val transposition = prevPrev[j - 2] + 1
                if (transposition < best) {
                    best = transposition
                }
            }
            curr[j] = best
            if (best < rowMin) rowMin = best
        }
        val tmp = prevPrev
        prevPrev = prev
        prev = curr
        curr = tmp
        // Safe early exit accounting for a potential transposition on the very next row.
        if (rowMin > maxDistance + 1) return -1
    }

    val distance = prev[n]
    return if (distance <= maxDistance) distance else -1
}
