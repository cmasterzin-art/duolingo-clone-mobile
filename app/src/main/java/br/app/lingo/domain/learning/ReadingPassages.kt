package br.app.lingo.domain.learning

internal data class ReadingPassage(val target: String, val translation: String)

// Keep the boundaries used for bookmarks in 1.5.2, including dialogue turns inside quotations.
private val passageBoundary = Regex("""(?<=[.!?])\s+""")

internal fun Story.passages(): List<ReadingPassage> {
    val lines = target.trim().split(passageBoundary)
    val translated = translation.trim().split(passageBoundary)
    // An unaligned translation should never be shown under a different sentence.
    if (lines.size != translated.size) return listOf(ReadingPassage(target, translation))
    return lines.zip(translated, ::ReadingPassage)
}
