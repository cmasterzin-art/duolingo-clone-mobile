package br.app.lingo.domain.learning

data class VocabularySeed(
    val courseId: String,
    val lessonId: String,
    val term: String,
    val translation: String,
    val grammar: String,
    val example: Phrase,
    val unit: String = "",
    val conceptId: String = ""
)

private data class CurriculumEntry(val lesson: Lesson, val vocabulary: List<VocabularySeed>)

private val exerciseKinds11 = listOf(
    Kind.CHOICE, Kind.GAP, Kind.ORDER, Kind.LISTEN, Kind.TYPE,
    Kind.GAP, Kind.CHOICE, Kind.ORDER, Kind.DICTATION, Kind.TYPE
)

private val exerciseKinds12 = listOf(
    Kind.CHOICE, Kind.GAP, Kind.ORDER, Kind.LISTEN, Kind.TYPE, Kind.GAP,
    Kind.CHOICE, Kind.ORDER, Kind.DICTATION, Kind.TYPE, Kind.LISTEN, Kind.DICTATION
)

private fun readUnits(source: String, phrasesPerUnit: Int, vocabCount: Int): List<CurriculumEntry> {
    val kinds = if (phrasesPerUnit == 10) exerciseKinds11 else exerciseKinds12
    return source.trim().lineSequence().map(String::trim).filter(String::isNotBlank)
        .toList().chunked(phrasesPerUnit + 1).map { block ->
            val header = block.first().split('|').map(String::trim)
            require(block.size == phrasesPerUnit + 1 && header.size == 5) {
                "Unidade inválida: ${block.first()}"
            }
            val (id, unit, title, aim, note) = header
            val course = id.substringBefore('-')
            val phrases = block.drop(1).map { line ->
                val fields = line.split('|').map(String::trim)
                require(fields.size in 3..6) { "Frase inválida em $id: $line" }
                Phrase(
                    target = fields[0],
                    portuguese = fields[1],
                    gap = fields[2],
                    note = fields.getOrNull(5)?.ifBlank { note } ?: note,
                    alternativesPt = fields.getOrNull(3).orEmpty().split('~').filter(String::isNotBlank),
                    alternativesTarget = fields.getOrNull(4).orEmpty().split('~').filter(String::isNotBlank)
                )
            }
            val tasks = phrases.mapIndexed { index, phrase ->
                val options = listOf(phrase) + (1..3).map { offset -> phrases[(index + offset) % phrases.size] }
                Exercise("$id-ex-${index + 1}", kinds[index], phrase, options)
            }
            val exercises = if (phrasesPerUnit == 10) {
                val first = listOf(phrases[0], phrases[1], phrases[3], phrases[4])
                val last = listOf(phrases[5], phrases[6], phrases[8], phrases[9])
                tasks.take(5) + Exercise("$id-pares-1", Kind.PAIR, first.first(), first) +
                    tasks.drop(5) + Exercise("$id-pares-2", Kind.PAIR, last.first(), last)
            } else {
                val first = listOf(phrases[0], phrases[1], phrases[3], phrases[4])
                val last = listOf(phrases[6], phrases[7], phrases[9], phrases[10])
                tasks.take(6) + Exercise("$id-pares-1", Kind.PAIR, first.first(), first) +
                    tasks.drop(6) + Exercise("$id-pares-2", Kind.PAIR, last.first(), last)
            }
            val selected = phrases.take(vocabCount).mapIndexed { index, phrase ->
                VocabularySeed(
                    courseId = course,
                    lessonId = id,
                    term = phrase.target,
                    translation = phrase.portuguese,
                    grammar = "Expressão em contexto",
                    example = phrase,
                    unit = unit,
                    conceptId = "$id-v${index + 1}"
                )
            }
            CurriculumEntry(Lesson(id, course, unit, title, aim, exercises), selected)
        }
}

private val curriculum: List<CurriculumEntry> by lazy {
    val units11 = listOf(
        English11Intro, English11Daily, English11Travel, English11Interaction,
        Spanish11Intro, Spanish11Daily
    ).flatMap { readUnits(it, phrasesPerUnit = 10, vocabCount = 3) }

    val units12 = listOf(
        English12A1Plus, English12A2Core, English12A2Daily,
        Spanish12Core, Spanish12A2
    ).flatMap { readUnits(it, phrasesPerUnit = 12, vocabCount = 10) }

    units11 + units12
}

internal val expandedLessons: List<Lesson> get() = curriculum.map(CurriculumEntry::lesson)
val curriculumVocabulary: List<VocabularySeed> by lazy { curriculum.flatMap(CurriculumEntry::vocabulary) }
