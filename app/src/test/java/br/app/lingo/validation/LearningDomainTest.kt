package br.app.lingo.validation

import br.app.lingo.domain.learning.learningLessons
import br.app.lingo.domain.learning.matchesAnswer
import org.junit.Assert.*
import org.junit.Test

class LearningDomainTest {
    @Test fun acceptsExplicitAlternativesAndNormalizesOrthographyConservatively() {
        val alternatives = listOf("Hello!", "Hi.")
        assertTrue(matchesAnswer("  hI!  ", alternatives))
        assertTrue(matchesAnswer("HELLO", alternatives))
        assertFalse(matchesAnswer("Hi there", alternatives))
        assertFalse(matchesAnswer("   ", alternatives))
        assertFalse(matchesAnswer("hello", emptyList()))
        assertTrue(matchesAnswer("I’m ready.", listOf("I'm ready")))
        assertTrue(matchesAnswer("Buenos   días.", listOf("Buenos días")))
    }

    @Test fun grammaticalContrastsArePreserved() {
        assertFalse(matchesAnswer("el", listOf("él")))
        assertFalse(matchesAnswer("si", listOf("sí")))
        assertFalse(matchesAnswer("esta", listOf("está")))
        assertFalse(matchesAnswer("He is ready", listOf("She is ready")))
    }

    @Test fun completeCoursesHaveStableDistinctLessonAndExerciseIdentifiers() {
        assertTrue(learningLessons.count { it.courseId == "en" } >= 9)
        assertTrue(learningLessons.count { it.courseId == "es" } >= 6)
        assertEquals(learningLessons.size, learningLessons.map { it.id }.toSet().size)
        val exercises = learningLessons.flatMap { it.exercises }
        assertEquals(exercises.size, exercises.map { it.id }.toSet().size)
        for (lesson in learningLessons) {
            assertTrue(lesson.title.isNotBlank())
            assertTrue(lesson.exercises.isNotEmpty())
        }
    }
}
