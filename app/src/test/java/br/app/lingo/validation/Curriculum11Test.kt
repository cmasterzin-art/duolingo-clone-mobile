package br.app.lingo.validation

import br.app.lingo.domain.learning.*
import org.junit.Assert.*
import org.junit.Test

class Curriculum11Test {
    @Test fun coversTheExpandedCurriculumWithUniqueExercisesAndMeaningfulTasks() {
        val english = learningLessons.filter { it.courseId == "en" }
        val spanish = learningLessons.filter { it.courseId == "es" }
        assertTrue(english.size >= 45)
        assertTrue(spanish.size >= 25)
        assertTrue(english.sumOf { it.exercises.size } >= 486)
        assertTrue(spanish.sumOf { it.exercises.size } >= 258)
        assertTrue(exercisesById.size >= 744)
        assertTrue(exercisesById.values.count { it.kind == Kind.DICTATION } >= 54)
        assertTrue(curriculumIssues().joinToString("\n"), curriculumIssues().isEmpty())
    }

    @Test fun retainsEveryLessonAndExerciseIdentifierFromVersionOne() {
        val originalIds = mapOf("en" to 9, "es" to 7)
        originalIds.forEach { (course, numberOfLessons) ->
            (1..numberOfLessons).forEach { number ->
                val lessonId = course + "-" + number.toString().padStart(2, '0')
                val lesson = lessonsById.getValue(lessonId)
                val expectedIds = listOf("choice", "type", "order", "gap", "pair", "listen")
                    .map { key -> "$lessonId-$key" }
                assertEquals(expectedIds, lesson.exercises.map { it.id })
                expectedIds.forEach { assertNotNull(exercisesById[it]) }
            }
        }
    }

    @Test fun vocabularyPreservesTheMeaningAndOriginOfTheReviewedUnit() {
        assertTrue(curriculumVocabulary.size >= 162)
        assertEquals(
            curriculumVocabulary.size,
            curriculumVocabulary.distinctBy { it.courseId to normalizedAnswer(it.term) }.size
        )
        curriculumVocabulary.forEach { entry ->
            val lesson = lessonsById.getValue(entry.lessonId)
            assertEquals(entry.courseId, lesson.courseId)
            assertEquals(entry.example.target, entry.term)
            assertEquals(entry.example.portuguese, entry.translation)
            assertTrue(lesson.exercises.any { it.phrase == entry.example })
        }
    }

    @Test fun storiesDialoguesAndGrammarHaveLinkedAnswersAndUnits() {
        val issues = scenarioIssues()
        assertTrue(issues.joinToString("\n"), issues.isEmpty())
        assertEquals(setOf("en", "es"), stories.map { it.courseId }.toSet())
        assertEquals(setOf("en", "es"), dialogues.map { it.courseId }.toSet())
        assertEquals(setOf("en", "es"), grammarNotes.map { it.courseId }.toSet())
    }

    @Test fun ambiguousTranslationAlternativesAreCaught() {
        val lesson = lessonsById.getValue("en-10")
        val item = lesson.exercises.first()
        val answer = item.phrase.copy(alternativesPt = listOf(item.phrases[1].portuguese))
        val alternatives = listOf(answer) + item.phrases.drop(1)
        val ambiguous = item.copy(phrase = answer, phrases = alternatives)
        val issues = curriculumIssues(listOf(lesson.copy(exercises = listOf(ambiguous))))
        assertTrue(issues.joinToString("\n"), issues.any { it.startsWith("Seleção sem resposta única") })
    }

    @Test fun acceptsWrittenDictationInTargetLanguageOnly() {
        val english = exercisesById.getValue("en-13-ex-9")
        assertTrue(english.accepts("I'm looking for a man in a gray coat."))
        assertTrue(english.accepts(english.phrase.target))
        assertFalse(english.accepts(english.phrase.portuguese))
        val spanish = exercisesById.getValue("es-24-ex-9")
        assertTrue(spanish.accepts("Mi hermana no sabe nadar"))
        assertFalse(spanish.accepts("Mi hermano no sabe nadar"))
    }
}
