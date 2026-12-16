package br.app.lingo.validation

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.lingo.core.LingoDb
import br.app.lingo.domain.learning.ErrorCategory
import br.app.lingo.domain.learning.PedagogicalGrader
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.languages.learningWeek
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AdaptivePersistenceTest {
    @Test fun adaptiveGradesAreAtomicAndCanResumeAfterReopening() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "adaptive-${UUID.randomUUID()}.db"
        try {
            val saved = LingoDb(context, name).use { helper ->
                val db = helper.writableDatabase
                val store = LearningStore(db)
                store.start("en", "lesson", "en-01")
                val before = requireNotNull(store.session("en"))
                assertFalse(store.startAdaptive("en", 5, true))
                assertEquals(before, store.session("en"))
                val result = PedagogicalGrader.grade(before.exercise!!, "frase sem relação")
                repeat(2) { store.gradeWithResult(before, result, seconds = 15) }
                // Recognition tasks (CHOICE) must not invent a guessed grammar/vocab error category
                assertNull(result.errorCategory)
                assertTrue(store.errorSummary("en").isEmpty())
                val week = learningWeek(db, "en", LocalDate.now())
                assertEquals(1, week.current)
                assertEquals(15L, week.seconds)
                assertTrue(week.topics.isEmpty())
                assertTrue(store.startAdaptive("en", null, true))
                val review = requireNotNull(store.session("en"))
                assertEquals("difficulties", review.mode)
                assertEquals(before.exercise, review.exercise)
                store.grade(review, true)
                store.advance(requireNotNull(store.session("en")))
                requireNotNull(store.session("en"))
            }
            LingoDb(context, name).use { helper ->
                val store = LearningStore(helper.writableDatabase)
                assertEquals(saved, store.session("en"))
                assertEquals(0, store.stats("en").completedLessons)
                assertNull(store.session("es"))
                repeat(2) {
                    assertTrue(store.startAdaptive("en", 15, false))
                    assertEquals(30, store.session("en")!!.ids.size)
                }
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
