package br.app.lingo.validation

import br.app.lingo.domain.learning.exercisesById
import br.app.lingo.domain.learning.learningLessons
import br.app.lingo.domain.memory.MemoryVocabulary
import br.app.lingo.feature.languages.AdaptiveHistory
import br.app.lingo.feature.languages.AdaptivePlan
import br.app.lingo.feature.languages.AttemptSummary
import org.junit.Assert.*
import org.junit.Test

class AdaptiveLearningTest {
    @Test fun coldStartOffersVariedRoundsWithNoInventedDifficulty() {
        for (course in listOf("en", "es")) {
            val plan = AdaptivePlan(course, AdaptiveHistory())
            assertFalse(plan.hasDifficulties)
            assertTrue(plan.session(null, focusOnly = true).isEmpty())
            for ((minutes, size) in listOf(5 to 10, 10 to 20, 15 to 30, null to 12)) {
                val ids = plan.session(minutes)
                assertEquals(size, ids.distinct().size)
                assertTrue(ids.all { it.startsWith("$course-") })
                assertTrue(ids.map { exercisesById.getValue(it).kind }.distinct().size > 2)
            }
        }
    }

    @Test fun mistakesDueCardsNewWordsAndProgressGuideSelection() {
        val lessons = learningLessons.filter { it.courseId == "en" }
        val difficult = lessons[7].exercises.first().id
        val due = lessons[6].exercises.first { MemoryVocabulary.forExercise(it.id) != null }.id
        val recent = lessons[5].exercises.last().id
        val plan = AdaptivePlan("en", AdaptiveHistory(
            attempts = mapOf(difficult to AttemptSummary(3, 1, 12, 2, 12)),
            outstanding = setOf(difficult),
            dueCards = listOf(MemoryVocabulary.forExercise(due)!!.id),
            newWords = listOf(recent, "es-01-choice"),
            finishedLessons = setOf(lessons.first().id)
        ))
        val ids = plan.session(5)
        assertTrue(ids.containsAll(listOf(difficult, due, recent)))
        assertTrue(lessons[1].exercises.any { it.id in ids })
        assertEquals(1, plan.recentCount)
        assertEquals(difficult, ids.first())
        assertTrue(plan.session(null, true).all { id -> lessons[7].exercises.any { it.id == id } })
    }

    @Test fun overduePersonalWordsCanBringBackTheirSourceAfterTheFirstWeek() {
        val source = learningLessons.last { it.courseId == "es" }.exercises.first().id
        val plan = AdaptivePlan("es", AdaptiveHistory(
            dueCards = listOf("personal:uno", "personal:dos"),
            dueWordSources = mapOf("personal:uno" to source, "personal:dos" to source)
        ))
        assertEquals(1, plan.dueCount)
        assertEquals(1, plan.session(5).count { it == source })
        assertEquals(0, plan.recentCount)
    }
}
