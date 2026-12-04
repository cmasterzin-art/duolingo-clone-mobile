package br.app.lingo.feature.speaking

import java.text.Normalizer
import java.util.Locale

enum class WordStatus {
    RECOGNIZED,
    OMITTED,
    DIFFERENT,
    EXTRA
}

data class WordMatch(
    val word: String,
    val status: WordStatus,
    val spokenWord: String? = null
)

data class TextComparisonResult(
    val matches: List<WordMatch>,
    val recognizedCount: Int,
    val omittedCount: Int,
    val differentCount: Int,
    val extraCount: Int
)

object TextComparison {
    private val stripPunctuation = Regex("[.!?¿¡,;:«»“”\"()\\[\\]]")
    private val whitespace = Regex("[\\s\\p{Z}]+")

    fun normalizeToken(token: String): String = Normalizer.normalize(token, Normalizer.Form.NFC)
        .lowercase(Locale.ROOT)
        .replace('’', '\'')
        .replace('‘', '\'')
        .replace(stripPunctuation, "")
        .trim('\'', '-', ' ')

    fun tokenize(text: String): List<Pair<String, String>> = Normalizer.normalize(text, Normalizer.Form.NFC)
        .replace('’', '\'')
        .replace('‘', '\'')
        .replace(stripPunctuation, " ")
        .trim()
        .split(whitespace)
        .mapNotNull { raw ->
            val cleanedDisplay = raw.trim()
            val norm = normalizeToken(cleanedDisplay)
            if (norm.isBlank()) null else cleanedDisplay to norm
        }

    /**
     * Aligns reference tokens against recognized/transcribed tokens using minimum edit distance.
     * Intentionally reports only word-level matches, omissions, substitutions, and insertions—
     * never pronunciation, fluency, or accent scores.
     */
    fun compare(reference: String, recognized: String): TextComparisonResult {
        val ref = tokenize(reference)
        val hyp = tokenize(recognized)
        val n = ref.size
        val m = hyp.size

        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) dp[i][0] = i
        for (j in 0..m) dp[0][j] = j

        for (i in 1..n) {
            for (j in 1..m) {
                val subCost = if (ref[i - 1].second == hyp[j - 1].second) 0 else 1
                val matchOrSub = dp[i - 1][j - 1] + subCost
                val omit = dp[i - 1][j] + 1
                val extra = dp[i][j - 1] + 1
                dp[i][j] = minOf(matchOrSub, omit, extra)
            }
        }

        val aligned = ArrayList<WordMatch>(maxOf(n, m))
        var i = n
        var j = m
        while (i > 0 || j > 0) {
            if (i > 0 && j > 0) {
                val same = ref[i - 1].second == hyp[j - 1].second
                val subCost = if (same) 0 else 1
                if (dp[i][j] == dp[i - 1][j - 1] + subCost) {
                    aligned.add(
                        WordMatch(
                            word = ref[i - 1].first,
                            status = if (same) WordStatus.RECOGNIZED else WordStatus.DIFFERENT,
                            spokenWord = if (same) null else hyp[j - 1].first
                        )
                    )
                    i--
                    j--
                    continue
                }
            }
            if (i > 0 && dp[i][j] == dp[i - 1][j] + 1) {
                aligned.add(WordMatch(word = ref[i - 1].first, status = WordStatus.OMITTED))
                i--
            } else {
                aligned.add(
                    WordMatch(
                        word = hyp[j - 1].first,
                        status = WordStatus.EXTRA,
                        spokenWord = hyp[j - 1].first
                    )
                )
                j--
            }
        }

        val ordered = aligned.asReversed()
        return TextComparisonResult(
            matches = ordered,
            recognizedCount = ordered.count { it.status == WordStatus.RECOGNIZED },
            omittedCount = ordered.count { it.status == WordStatus.OMITTED },
            differentCount = ordered.count { it.status == WordStatus.DIFFERENT },
            extraCount = ordered.count { it.status == WordStatus.EXTRA }
        )
    }
}
