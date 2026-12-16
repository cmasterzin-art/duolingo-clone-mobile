package br.app.lingo.feature.languages

import android.database.sqlite.SQLiteDatabase
import br.app.lingo.domain.learning.*
import br.app.lingo.domain.lexical.Lexeme
import br.app.lingo.domain.lexical.Lexicon
import br.app.lingo.domain.memory.MemoryVocabulary
import br.app.lingo.domain.memory.ReviewGrade
import br.app.lingo.domain.memory.VocabularyEntry
import br.app.lingo.feature.memory.CardMemory
import br.app.lingo.feature.memory.MemoryStore
import java.util.Locale

internal data class WordContext(
    val course: String,
    val activity: String,
    val unit: String,
    val exercise: Exercise? = null
)

private val exerciseUnits by lazy {
    learningLessons.flatMap { lesson -> lesson.exercises.map { it.id to lesson.unit } }.toMap()
}

internal fun StudySession.wordContext() = WordContext(
    course, "study:$token:$position", exerciseUnits[exercise?.id].orEmpty(), exercise
)

internal data class FoundWord(
    val lexeme: Lexeme, val unit: String, val cardId: String?, val reviews: Int,
    val lapses: Int, val stage: String?, val lookups: Int, val exposures: Int, val due: Long?
) {
    val status get() = when {
        stage == "REVIEW" && reviews >= 4 && lapses * 4 < reviews -> "Familiar"
        stage == "REVIEW" || stage == "RELEARNING" -> "Em revisão"
        reviews > 0 || stage != null -> "Em aprendizado"
        else -> "Encontrada"
    }
}

private fun String.key() = trim().trim('.', ',', '!', '?', '¿', '¡').lowercase(Locale.ROOT)

private val bundledTerms by lazy {
    MemoryVocabulary.entries.groupBy { it.course to it.term.key() }
}

internal fun List<Lexeme>.translatedWords() = filter { it.translation != null }.distinctBy { it.id }

internal fun StudySession.answeredContext(): WordContext? =
    if (feedback != null && exercise != null) wordContext() else null

internal fun Exercise.importedWords(course: String, feedbackVisible: Boolean): List<Lexeme> {
    val prompt = when (kind) {
        Kind.CHOICE, Kind.READING -> listOf(phrase.target)
        Kind.PAIR, Kind.MINIMAL_PAIR -> phrases.map { it.target }
        Kind.ORDER -> words()
        Kind.DIALOGUE_GAP, Kind.GAP -> listOf(cloze())
        Kind.ERROR_FIX -> listOf(resolvedPromptHint.ifBlank { phrase.target })
        else -> emptyList()
    }
    val shown = if (feedbackVisible && kind != Kind.PAIR) prompt + phrase.target else prompt
    return shown.flatMap { Lexicon.analyze(course, it) }.translatedWords()
}

internal data class WordReview(val word: Lexeme, val card: CardMemory)

internal fun reviewQueue(words: List<FoundWord>, now: Long, preview: (Lexeme) -> CardMemory): List<WordReview> =
    words.asSequence().filter { it.lexeme.translation != null }
        .sortedWith(compareBy<FoundWord> {
            when {
                it.due != null && it.due <= now -> 0
                it.reviews == 0 -> 1
                else -> 2
            }
        }.thenBy { it.due })
        .map { WordReview(it.lexeme, preview(it.lexeme)) }
        .distinctBy { it.card.entry.id }.take(15).toList()

internal class LexicalStore(private val db: SQLiteDatabase) {
    private inline fun <T> atomic(block: () -> T): T {
        db.beginTransaction()
        try {
            val value = block()
            db.setTransactionSuccessful()
            return value
        } finally {
            db.endTransaction()
        }
    }

    // Only a rendered prompt or a revealed answer is passed in. All repeats in the same
    // step use the original flag, including after process death and on the feedback sheet.
    fun present(context: WordContext, words: List<Lexeme>, now: Long = System.currentTimeMillis()): Set<String> = atomic {
        val (course, activity) = context
        if (activity.startsWith("card:")) {
            db.delete("lexical_view", "course=? AND activity LIKE 'card:%' AND activity<>?", arrayOf(course, activity))
        }
        val seen = db.rawQuery("SELECT id,was_new FROM lexical_view WHERE course=? AND activity=?",
            arrayOf(course, activity)).use { c ->
            buildMap { while (c.moveToNext()) put(c.getString(0), c.getInt(1) == 1) }
        }
        val fresh = mutableSetOf<String>()
        words.translatedWords().forEach { word ->
            val new = seen[word.id] ?: record(context, word, now).also { first ->
                db.execSQL("INSERT INTO lexical_view(course,activity,id,was_new) VALUES(?,?,?,?)",
                    arrayOf(course, activity, word.id, if (first) 1 else 0))
            }
            if (new) fresh.add(word.id)
        }
        fresh
    }

    private fun matchingCard(course: String, word: Lexeme): VocabularyEntry? {
        val meaning = word.translation?.key() ?: return null
        val terms = setOf(word.form.key(), word.lemma.key())
        fun matches(entry: VocabularyEntry) = entry.term.key() in terms &&
            (entry.translation.key() == meaning ||
                entry.translation.split(';', ',', '·', '/').any { it.key() == meaning })
        terms.forEach { term -> bundledTerms[course to term]?.firstOrNull(::matches)?.let { return it } }
        return db.rawQuery("SELECT id,term,translation,grammar,example,example_pt FROM memory_vocab WHERE course=?",
            arrayOf(course)).use { c ->
            while (c.moveToNext()) {
                if (c.getString(1).key() !in terms) continue
                val entry = VocabularyEntry(c.getString(0), course, c.getString(1), c.getString(2),
                    c.getString(3), c.getString(4), c.getString(5))
                if (matches(entry)) return@use entry
            }
            null
        }
    }

    private fun record(context: WordContext, word: Lexeme, now: Long, count: Int = 1, last: Long = now): Boolean {
        val course = context.course
        val ex = context.exercise
        require(word.id.startsWith("$course:"))
        val inserted = db.compileStatement("""INSERT OR IGNORE INTO lexical_word
            (course,id,form,lemma,translation,grammar,first_seen,last_seen,exposures,exercise,concept_id,unit)
            VALUES(?,?,?,?,?,?,?,?,?,?,?,?)""").use {
            val statement = it
            listOf(course, word.id, word.form, word.lemma, word.translation, word.grammar, now.toString(),
                last.toString(), count.toString(), ex?.id, ex?.resolvedConceptId, context.unit).forEachIndexed { index, value ->
                if (value == null) statement.bindNull(index + 1) else statement.bindString(index + 1, value)
            }
            it.executeInsert() != -1L
        }
        if (inserted) {
            matchingCard(course, word)?.let { entry ->
                db.execSQL("UPDATE lexical_word SET card_id=? WHERE course=? AND id=?", arrayOf(entry.id, course, word.id))
            }
        } else {
            db.execSQL("""UPDATE lexical_word SET last_seen=max(last_seen,?), exposures=exposures+?,
                first_seen=min(first_seen,?), exercise=coalesce(?,exercise), concept_id=coalesce(?,concept_id),
                translation=coalesce(?,translation) WHERE course=? AND id=?""",
                arrayOf(last, count, now, ex?.id, ex?.resolvedConceptId, word.translation, course, word.id))
        }
        db.execSQL("INSERT OR IGNORE INTO lexical_unit(course,unit,id) VALUES(?,?,?)", arrayOf(course, context.unit, word.id))
        return inserted
    }

    /** A prior attempt proves which prompt was shown. Never infer exposure from a lesson completion. */
    fun importPrompts() = atomic {
        val learning = LearningStore(db)
        val answered = courseNames.keys.mapNotNull { learning.session(it)?.answeredContext() }
            .associateBy { it.exercise?.id }
        val views = mutableListOf<Triple<WordContext, String, Long>>()
        db.rawQuery("""SELECT course,exercise,min(stamp),max(stamp),count(*) FROM learn_attempt
            WHERE stamp>=0 GROUP BY course,exercise ORDER BY min(stamp)""", null).use { cursor ->
            while (cursor.moveToNext()) {
                val course = cursor.getString(0)
                val ex = exercisesById[cursor.getString(1)] ?: continue
                val active = answered[ex.id]
                val context = active ?: WordContext(course, "", exerciseUnits[ex.id].orEmpty(), ex)
                val last = cursor.getLong(3)
                val prompt = ex.importedWords(course, false)
                prompt.forEach {
                    record(context, it, cursor.getLong(2), cursor.getInt(4), last)
                }
                if (active != null) {
                    // A revealed answer proves one additional set of tokens, only for this step.
                    val recorded = prompt.mapTo(mutableSetOf()) { it.id }
                    ex.importedWords(course, true).forEach {
                        if (it.id !in recorded) record(active, it, last)
                        views.add(Triple(active, it.id, last))
                    }
                }
            }
        }
        // FLASHCARD grading requires revealing the term first. Rated terms cannot be edited.
        db.rawQuery("""SELECT r.card_id, min(r.stamp), max(r.stamp), count(*), c.course, v.term
            FROM memory_review r JOIN memory_card c ON c.id=r.card_id
            LEFT JOIN memory_vocab v ON v.id=r.card_id WHERE r.source='FLASHCARD'
            GROUP BY r.card_id ORDER BY min(r.stamp)""", null).use { cursor ->
            while (cursor.moveToNext()) {
                val entry = MemoryVocabulary.byId[cursor.getString(0)]
                val course = cursor.getString(4)
                val term = entry?.term ?: cursor.getString(5) ?: continue
                val context = WordContext(course, "", entry?.unit.orEmpty().ifBlank { "Vocabulário" })
                Lexicon.analyze(course, term).translatedWords().forEach {
                    record(context, it, cursor.getLong(1), cursor.getInt(3), cursor.getLong(2))
                }
            }
        }
        // Restore after all sources so an earlier flashcard contact also affects was_new.
        for ((context, id, stamp) in views) {
            db.execSQL("""INSERT OR REPLACE INTO lexical_view(course,activity,id,was_new)
                SELECT course,?,id,CASE WHEN first_seen=? AND exposures=1 THEN 1 ELSE 0 END
                FROM lexical_word WHERE course=? AND id=?""",
                arrayOf(context.activity, stamp, context.course, id))
        }
    }

    fun lookup(course: String, id: String) {
        db.execSQL("UPDATE lexical_word SET lookups=lookups+1 WHERE course=? AND id=?", arrayOf(course, id))
    }

    private fun existing(course: String, word: Lexeme): VocabularyEntry? {
        require(word.id.startsWith("$course:"))
        requireNotNull(word.translation)
        val saved = db.rawQuery("SELECT card_id FROM lexical_word WHERE course=? AND id=?", arrayOf(course, word.id))
            .use { if (it.moveToFirst()) it.getString(0) else null }
        val linked = if (saved == null) null else MemoryVocabulary.byId[saved] ?:
            db.rawQuery("SELECT term,translation,grammar,example,example_pt FROM memory_vocab WHERE id=? AND course=?",
                arrayOf(saved, course)).use { c ->
                if (!c.moveToFirst()) null else VocabularyEntry(saved, course, c.getString(0), c.getString(1),
                    c.getString(2), c.getString(3), c.getString(4))
            }
        return linked ?: matchingCard(course, word)
    }

    private fun draft(course: String, word: Lexeme) = MemoryStore(db).newPersonal(course).copy(
        term = word.form.take(160), translation = requireNotNull(word.translation).take(160),
        grammar = word.grammar.take(100), example = word.example.orEmpty().take(280),
        exampleTranslation = word.examplePt.orEmpty().take(280))

    fun preview(course: String, word: Lexeme): CardMemory =
        MemoryStore(db).card(existing(course, word) ?: draft(course, word))

    fun rate(review: WordReview, grade: ReviewGrade, reviews: Int) = atomic {
        val entry = add(review.card.entry.course, review.word, favorite = false)
        MemoryStore(db).rate(entry, grade, expectedReviews = reviews)
    }

    fun add(course: String, word: Lexeme, favorite: Boolean = true): VocabularyEntry = atomic {
        val memory = MemoryStore(db)
        val entry = existing(course, word) ?: draft(course, word).also(memory::savePersonal)
        if (favorite) memory.setFavorite(entry, true)
        db.execSQL("UPDATE lexical_word SET card_id=? WHERE course=? AND id=?", arrayOf(entry.id, course, word.id))
        entry
    }

    fun words(course: String, unit: String? = null): List<FoundWord> {
        val filter = if (unit == null) "" else "AND EXISTS (SELECT 1 FROM lexical_unit u WHERE u.id=w.id AND u.course=w.course AND u.unit=?)"
        return db.rawQuery("""SELECT w.id,w.form,w.lemma,w.translation,w.grammar,w.unit,w.card_id,
            c.reviews,c.lapses,c.stage,w.lookups,w.exposures,c.due FROM lexical_word w
            LEFT JOIN memory_card c ON c.id=w.card_id AND c.course=w.course
            WHERE w.course=? AND w.translation IS NOT NULL $filter ORDER BY w.last_seen DESC,w.form""",
            if (unit == null) arrayOf(course) else arrayOf(course, unit)).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val form = c.getString(1)
                    val lexeme = Lexeme(c.getString(0), 0, form.length, form, c.getString(2), c.getString(3), c.getString(4))
                    add(FoundWord(Lexicon.details(course, lexeme), c.getString(5), c.getString(6), c.getInt(7), c.getInt(8),
                        c.getString(9), c.getInt(10), c.getInt(11), if (c.isNull(12)) null else c.getLong(12)))
                }
            }
        }
    }
}
