package br.app.lingo.feature.memory

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import br.app.lingo.domain.learning.GradeVerdict
import br.app.lingo.domain.memory.MemorySchedule
import br.app.lingo.domain.memory.MemoryStage
import br.app.lingo.domain.memory.MemoryState
import br.app.lingo.domain.memory.MemoryVocabulary
import br.app.lingo.domain.memory.ReviewGrade
import br.app.lingo.domain.memory.VocabularyEntry
import java.time.Clock
import java.time.Instant
import java.util.UUID

/** Created both on a fresh install and on the 1.0 -> 1.1 migration. */
fun createMemorySchema(db: SQLiteDatabase) {
    db.execSQL("""
        CREATE TABLE memory_vocab (
            id TEXT PRIMARY KEY NOT NULL,
            course TEXT NOT NULL CHECK(course IN ('en','es')),
            term TEXT NOT NULL CHECK(length(term) BETWEEN 1 AND 160),
            translation TEXT NOT NULL CHECK(length(translation) BETWEEN 1 AND 160),
            grammar TEXT NOT NULL,
            example TEXT NOT NULL,
            example_pt TEXT NOT NULL
        )
    """.trimIndent())
    db.execSQL("""
        CREATE TABLE memory_card (
            id TEXT PRIMARY KEY NOT NULL,
            course TEXT NOT NULL CHECK(course IN ('en','es')),
            stage TEXT NOT NULL DEFAULT 'NEW' CHECK(stage IN ('NEW','LEARNING','REVIEW','RELEARNING')),
            step INTEGER NOT NULL DEFAULT 0 CHECK(step BETWEEN 0 AND 1),
            stability REAL CHECK(stability > 0),
            difficulty REAL CHECK(difficulty BETWEEN 1 AND 10),
            last_review INTEGER CHECK(last_review >= 0),
            due INTEGER CHECK(due >= last_review),
            reviews INTEGER NOT NULL DEFAULT 0 CHECK(reviews >= 0),
            lapses INTEGER NOT NULL DEFAULT 0 CHECK(lapses BETWEEN 0 AND reviews),
            favorite INTEGER NOT NULL DEFAULT 0 CHECK(favorite IN (0,1)),
            CHECK(
                (stage = 'NEW' AND step = 0 AND stability IS NULL AND difficulty IS NULL
                    AND last_review IS NULL AND due IS NULL AND reviews = 0)
                OR
                (stage <> 'NEW' AND stability IS NOT NULL AND difficulty IS NOT NULL
                    AND last_review IS NOT NULL AND due IS NOT NULL AND reviews > 0)
            )
        )
    """.trimIndent())
    db.execSQL("CREATE INDEX memory_cards_course ON memory_card(course, due)")
    db.execSQL("""
        CREATE TABLE memory_review (
            id INTEGER PRIMARY KEY,
            card_id TEXT NOT NULL REFERENCES memory_card(id) ON DELETE CASCADE,
            stamp INTEGER NOT NULL CHECK(stamp >= 0),
            rating TEXT NOT NULL CHECK(rating IN ('AGAIN','HARD','GOOD','EASY')),
            source TEXT NOT NULL CHECK(source IN ('FLASHCARD','EXERCISE')),
            stage TEXT NOT NULL CHECK(stage IN ('LEARNING','REVIEW','RELEARNING')),
            due INTEGER NOT NULL CHECK(due >= stamp),
            stability REAL NOT NULL CHECK(stability > 0),
            difficulty REAL NOT NULL CHECK(difficulty BETWEEN 1 AND 10)
        )
    """.trimIndent())
    db.execSQL("CREATE INDEX memory_review_card ON memory_review(card_id, stamp DESC)")
}

data class CardMemory(val entry: VocabularyEntry, val state: MemoryState, val favorite: Boolean)
enum class ReviewSource { FLASHCARD, EXERCISE }
data class ReviewHistory(val grade: ReviewGrade, val source: ReviewSource, val at: Instant)

fun recordMemoryExercise(db: SQLiteDatabase, exerciseId: String, correct: Boolean, reviewedAtMs: Long) {
    recordMemoryExercise(db, exerciseId, correct, reviewedAtMs, null, emptyList())
}

internal fun exerciseGrade(correct: Boolean, verdict: GradeVerdict?) = when {
    !correct -> ReviewGrade.AGAIN
    verdict == GradeVerdict.MINOR_TYPO -> ReviewGrade.HARD
    else -> ReviewGrade.GOOD
}

internal fun recordMemoryExercise(
    db: SQLiteDatabase, exerciseId: String, correct: Boolean, reviewedAtMs: Long,
    verdict: GradeVerdict?, completed: List<String>
) {
    val entry = MemoryVocabulary.firstInSession(exerciseId, completed) ?: return
    val grade = exerciseGrade(correct, verdict)
    MemoryStore(db).rate(entry, grade, ReviewSource.EXERCISE, Instant.ofEpochMilli(reviewedAtMs))
}

class MemoryStore(private val db: SQLiteDatabase, private val clock: Clock = Clock.systemUTC()) {
    private fun <T> transaction(block: () -> T): T {
        db.beginTransaction()
        try {
            val result = block()
            db.setTransactionSuccessful()
            return result
        } finally {
            db.endTransaction()
        }
    }

    fun newPersonal(course: String) = VocabularyEntry("personal:" + UUID.randomUUID(), course, "", "")

    fun savePersonal(entry: VocabularyEntry) = transaction {
        require(entry.id.startsWith("personal:") && entry.isPersonal && entry.course in setOf("en", "es"))
        require(entry.term.isNotBlank() && entry.term.length <= 160)
        require(entry.translation.isNotBlank() && entry.translation.length <= 160)
        require(entry.grammar.length <= 100 && entry.example.length <= 280 && entry.exampleTranslation.length <= 280)
        val values = ContentValues().apply {
            put("id", entry.id)
            put("course", entry.course)
            put("term", entry.term.trim())
            put("translation", entry.translation.trim())
            put("grammar", entry.grammar.trim())
            put("example", entry.example.trim())
            put("example_pt", entry.exampleTranslation.trim())
        }
        val current = db.query("memory_vocab", arrayOf("course","term","translation"), "id=?",
            arrayOf(entry.id), null, null, null).use { cursor ->
            if (cursor.moveToFirst()) Triple(cursor.getString(0), cursor.getString(1), cursor.getString(2)) else null
        }
        if (current == null) db.insertOrThrow("memory_vocab", null, values)
        else {
            require(current.first == entry.course)
            // A substantial content change creates a new card. Prior ratings remain attached to the prior content.
            require(current.second == entry.term.trim() && current.third == entry.translation.trim()
                || card(entry).state.reviews == 0) { "Expressão ou tradução já estudada. Duplique o cartão para alterá-la." }
            check(db.update("memory_vocab", values, "id=?", arrayOf(entry.id)) == 1)
        }
    }

    fun cards(course: String): List<CardMemory> {
        val states = db.query("memory_card", null, "course=?", arrayOf(course), null, null, null).use { cursor ->
            buildMap { while (cursor.moveToNext()) put(cursor.string("id"), cursor.memory() to cursor.favorite()) }
        }
        val personal = db.query("memory_vocab", null, "course=?", arrayOf(course), null, null, "term").use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(VocabularyEntry(
                    cursor.string("id"), course, cursor.string("term"), cursor.string("translation"),
                    cursor.string("grammar"), cursor.string("example"), cursor.string("example_pt")
                ))
            }
        }
        return (personal + MemoryVocabulary.entries.filter { it.course == course }).map { entry ->
            val stored = states[entry.id]
            CardMemory(entry, stored?.first ?: MemoryState(), stored?.second == true)
        }
    }

    fun card(entry: VocabularyEntry): CardMemory = db.query(
        "memory_card", null, "id=? AND course=?", arrayOf(entry.id, entry.course), null, null, null
    ).use { cursor ->
        if (cursor.moveToFirst()) CardMemory(entry, cursor.memory(), cursor.favorite())
        else CardMemory(entry, MemoryState(), false)
    }

    private fun ensureCard(entry: VocabularyEntry) {
        val available = if (entry.isPersonal) db.query("memory_vocab", arrayOf("id"), "id=? AND course=?",
            arrayOf(entry.id, entry.course), null, null, null).use { it.moveToFirst() }
        else MemoryVocabulary.byId[entry.id]?.course == entry.course
        require(available)
        db.execSQL("INSERT OR IGNORE INTO memory_card(id,course) VALUES(?,?)", arrayOf(entry.id, entry.course))
    }

    fun setFavorite(entry: VocabularyEntry, favorite: Boolean) = transaction {
        ensureCard(entry)
        db.execSQL("UPDATE memory_card SET favorite=? WHERE id=? AND course=?",
            arrayOf(if (favorite) 1 else 0, entry.id, entry.course))
    }

    fun rate(
        entry: VocabularyEntry,
        grade: ReviewGrade,
        source: ReviewSource = ReviewSource.FLASHCARD,
        at: Instant = clock.instant(),
        expectedReviews: Int? = null
    ): MemoryState = transaction {
        ensureCard(entry)
        val previous = card(entry).state
        if (expectedReviews != null && expectedReviews != previous.reviews) {
            return@transaction previous
        }
        val next = MemorySchedule.review(previous, grade, at)
        val lastReview = requireNotNull(next.lastReview).toEpochMilli()
        val due = requireNotNull(next.due).toEpochMilli()
        db.execSQL(
            """
                UPDATE memory_card
                SET stage=?,step=?,stability=?,difficulty=?,last_review=?,due=?,reviews=?,lapses=?
                WHERE id=? AND course=?
            """.trimIndent(),
            arrayOf(next.stage.name, next.step, next.stability, next.difficulty, lastReview, due,
                next.reviews, next.lapses, entry.id, entry.course)
        )
        db.execSQL(
            """
                INSERT INTO memory_review(card_id,stamp,rating,source,stage,due,stability,difficulty)
                VALUES (?,?,?,?,?,?,?,?)
            """.trimIndent(),
            arrayOf(entry.id, lastReview, grade.name, source.name, next.stage.name, due,
                next.stability, next.difficulty)
        )
        next
    }

    fun dueCount(cards: List<CardMemory>): Int {
        val now = clock.instant()
        return cards.count { it.state.due?.let { due -> due <= now } == true }
    }

    fun weakConceptIds(course: String): Set<String> {
        val hasErrorLog = db.rawQuery(
            "SELECT 1 FROM sqlite_master WHERE type='table' AND name='learn_error_log'", null
        ).use { it.moveToFirst() }
        if (!hasErrorLog) return emptySet()
        val grammarUnits = br.app.lingo.domain.learning.grammarNotes
            .filter { it.courseId == course }
            .associate { it.id to it.unit }
        val vocabByUnit = MemoryVocabulary.units(course).associateWith { MemoryVocabulary.byUnit(course, it) }
        return db.rawQuery(
            """SELECT exercise, concept_id FROM learn_error_log e
               WHERE course=? AND NOT EXISTS (SELECT 1 FROM learn_attempt a
                   WHERE a.course=e.course AND a.exercise=e.exercise AND a.correct=1 AND a.stamp>=e.stamp)
               ORDER BY stamp DESC LIMIT 30""",
            arrayOf(course)
        ).use { cursor ->
            buildSet {
                while (cursor.moveToNext()) {
                    val exId = cursor.getString(0)
                    val concept = cursor.getString(1)
                    if (!concept.isNullOrBlank()) {
                        add(concept)
                        grammarUnits[concept]?.let { unit ->
                            vocabByUnit[unit].orEmpty().forEach { entry ->
                                if (entry.conceptId.isNotBlank()) add(entry.conceptId)
                            }
                        }
                    }
                    MemoryVocabulary.forExercise(exId)?.let { entry ->
                        if (entry.conceptId.isNotBlank()) add(entry.conceptId)
                    }
                }
            }
        }
    }

    fun filteredCards(
        course: String,
        unit: String? = null,
        conceptId: String? = null,
        onlyWeakConcepts: Boolean = false
    ): List<CardMemory> {
        val all = cards(course)
        val weak = if (onlyWeakConcepts) weakConceptIds(course) else emptySet()
        return all.filter { card ->
            val matchesUnit = unit.isNullOrBlank() || card.entry.unit == unit
            val matchesConcept = conceptId.isNullOrBlank() || card.entry.conceptId == conceptId
            val matchesWeak = !onlyWeakConcepts || (card.entry.conceptId.isNotBlank() && card.entry.conceptId in weak)
            matchesUnit && matchesConcept && matchesWeak
        }
    }

    fun availableUnits(cards: List<CardMemory>): List<String> =
        cards.mapNotNull { it.entry.unit.takeIf(String::isNotBlank) }.distinct()

    fun availableConcepts(cards: List<CardMemory>): List<String> =
        cards.mapNotNull { it.entry.conceptId.takeIf(String::isNotBlank) }.distinct()

    fun conceptQueue(course: String, conceptId: String, includeUpcoming: Boolean = true): List<CardMemory> =
        queue(filteredCards(course, conceptId = conceptId), includeUpcoming)

    fun queue(cards: List<CardMemory>, includeUpcoming: Boolean): List<CardMemory> {
        if (cards.isEmpty()) return emptyList()
        val now = clock.instant()
        val course = cards.first().entry.course
        val legacyPriority = db.query("learn_review", arrayOf("exercise"), "course=?",
            arrayOf(course), null, null, "stamp").use { cursor ->
            buildSet {
                while (cursor.moveToNext()) MemoryVocabulary.forExercise(cursor.getString(0))?.let { add(it.id) }
            }
        }
        val weakConcepts = weakConceptIds(course)
        return cards.filter { card ->
            val due = card.state.due
            includeUpcoming || due == null || due <= now
        }.sortedWith(compareBy<CardMemory> { card ->
            val due = card.state.due
            when {
                due != null && due <= now -> 0
                due == null && card.entry.id in legacyPriority -> 1
                due == null && card.entry.conceptId.isNotBlank() && card.entry.conceptId in weakConcepts -> 2
                due == null -> 3
                else -> 4
            }
        }.thenBy { it.state.due }.thenByDescending { it.favorite })
    }

    fun history(entry: VocabularyEntry, limit: Int = 50): List<ReviewHistory> {
        val cap = limit.coerceIn(1, 500)
        return db.query("memory_review", arrayOf("rating", "source", "stamp"),
            "card_id=?", arrayOf(entry.id), null, null, "stamp DESC,id DESC", cap.toString()).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(ReviewHistory(ReviewGrade.valueOf(cursor.getString(0)),
                    ReviewSource.valueOf(cursor.getString(1)), Instant.ofEpochMilli(cursor.getLong(2))))
            }
        }
    }

    private fun Cursor.string(column: String): String = getString(getColumnIndexOrThrow(column))
    private fun Cursor.favorite(): Boolean = getInt(getColumnIndexOrThrow("favorite")) == 1
    private fun Cursor.memory(): MemoryState {
        fun int(column: String) = getInt(getColumnIndexOrThrow(column))
        fun number(column: String) = getColumnIndexOrThrow(column).let { if (isNull(it)) null else getDouble(it) }
        fun timestamp(column: String) = getColumnIndexOrThrow(column).let {
            if (isNull(it)) null else Instant.ofEpochMilli(getLong(it))
        }
        return MemoryState(MemoryStage.valueOf(string("stage")), int("step"),
            number("stability"), number("difficulty"), timestamp("last_review"), timestamp("due"),
            int("reviews"), int("lapses"))
    }
}
