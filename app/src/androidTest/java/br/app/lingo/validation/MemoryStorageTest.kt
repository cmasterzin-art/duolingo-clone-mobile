package br.app.lingo.validation

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.lingo.domain.memory.MemorySchedule
import br.app.lingo.domain.memory.MemoryStage
import br.app.lingo.domain.memory.MemoryState
import br.app.lingo.domain.memory.MemoryVocabulary
import br.app.lingo.domain.memory.ReviewGrade
import br.app.lingo.feature.languages.createLearningSchema
import br.app.lingo.feature.memory.MemoryStore
import br.app.lingo.feature.memory.ReviewSource
import br.app.lingo.feature.memory.createMemorySchema
import br.app.lingo.feature.memory.recordMemoryExercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class MemoryStorageTest {
    private val at = Instant.parse("2026-12-04T13:00:00Z")
    private val clock = Clock.fixed(at, ZoneOffset.UTC)
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun cardHistoryAndFavoritesSurviveReopening() {
        val file = File(context.cacheDir, "memory-${UUID.randomUUID()}.db")
        val spanish = requireNotNull(MemoryVocabulary.forExercise("es-01-choice"))
        val english = requireNotNull(MemoryVocabulary.forExercise("en-01-choice"))
        try {
            val first = SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
                db.setForeignKeyConstraintsEnabled(true)
                createLearningSchema(db)
                createMemorySchema(db)
                val store = MemoryStore(db, clock)
                store.setFavorite(spanish, true)
                val graded = store.rate(spanish, ReviewGrade.GOOD, expectedReviews = 0)
                val repeatedTap = store.rate(spanish, ReviewGrade.EASY, expectedReviews = 0)
                assertEquals(graded, repeatedTap)
                recordMemoryExercise(db, "en-01-choice", correct = false, reviewedAtMs = at.toEpochMilli())
                graded
            }
            SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
                db.setForeignKeyConstraintsEnabled(true)
                val store = MemoryStore(db, clock)
                assertEquals(first, store.card(spanish).state)
                assertTrue(store.card(spanish).favorite)
                assertEquals(ReviewGrade.GOOD, store.history(spanish).single().grade)
                assertEquals(ReviewSource.FLASHCARD, store.history(spanish).single().source)
                assertEquals(ReviewSource.EXERCISE, store.history(english).single().source)
                assertEquals(1, store.card(english).state.reviews)
                assertFalse(store.cards("en").any { it.favorite })
                assertFalse(store.cards("en").any { it.entry.id == spanish.id })
                val early = store.rate(spanish, ReviewGrade.GOOD, at = at.plusSeconds(30), expectedReviews = 1)
                assertEquals(MemoryStage.REVIEW, early.stage)
                assertEquals(2, early.reviews)
            }
        } finally {
            SQLiteDatabase.deleteDatabase(file)
        }
    }

    @Test
    fun legacyErrorsPrioritizeNewCardsWithoutManufacturingReviews() {
        SQLiteDatabase.create(null).use { db ->
            createLearningSchema(db)
            db.execSQL("INSERT INTO learn_review(course,exercise,stamp) VALUES('en','en-03-choice',?)",
                arrayOf(at.toEpochMilli()))
            createMemorySchema(db)
            val store = MemoryStore(db, clock)
            val entry = requireNotNull(MemoryVocabulary.forExercise("en-03-choice"))
            val queue = store.queue(store.cards("en"), includeUpcoming = false)
            assertEquals(entry.id, queue.first().entry.id)
            assertEquals(0, queue.first().state.reviews)
            assertTrue(store.history(entry).isEmpty())
            assertTrue(store.cards("es").none { it.state.reviews != 0 })
        }
    }

    @Test
    fun personalEntriesPersistWithoutChangingTheBuiltInDictionary() {
        SQLiteDatabase.create(null).use { db ->
            createLearningSchema(db)
            createMemorySchema(db)
            val store = MemoryStore(db, clock)
            val entry = store.newPersonal("en").copy(term = "street market", translation = "feira de rua")
            store.savePersonal(entry)
            assertTrue(store.cards("en").any { it.entry == entry })
            assertFalse(store.cards("es").any { it.entry.id == entry.id })
            assertFalse(MemoryVocabulary.entries.any { it.id == entry.id })
            val reviewed = store.rate(entry, ReviewGrade.EASY)
            assertEquals(MemorySchedule.review(MemoryState(), ReviewGrade.EASY, at), reviewed)
            store.savePersonal(entry.copy(grammar = "Substantivo"))
            assertEquals(1, store.card(entry).state.reviews)
            assertEquals("Substantivo", store.cards("en").first { it.entry.id == entry.id }.entry.grammar)
        }
    }

}
