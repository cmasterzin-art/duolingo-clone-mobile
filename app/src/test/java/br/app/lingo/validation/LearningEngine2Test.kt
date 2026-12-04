package br.app.lingo.validation

import br.app.lingo.domain.learning.*
import br.app.lingo.domain.memory.MemoryVocabulary
import org.junit.Assert.*
import org.junit.Test

class LearningEngine2Test {
    @Test fun diagnosticQuizCoversTwelveQuestionsAndSuggestsValidUnitsWithoutLocking() {
        for (course in listOf("en", "es")) {
            val questions = DiagnosticQuiz.questions(course)
            assertEquals(12, questions.size)
            assertEquals(setOf("Pré-A1", "A1", "A2"), questions.map { it.cefrLevel }.toSet())
            questions.forEach { q ->
                assertEquals(course, q.courseId)
                assertTrue(q.answerIndex in q.options.indices)
                assertTrue(q.prompt.isNotBlank() && q.explanation.isNotBlank())
            }
            val courseUnits = learningLessons.filter { it.courseId == course }.map { it.unit }.toSet()

            val low = DiagnosticQuiz.evaluate(course, questions.map { (it.answerIndex + 1) % it.options.size })
            assertEquals(0, low.score)
            assertEquals("Pré-A1", low.cefrLabel)
            assertTrue(low.suggestedUnit in courseUnits)

            val mid = DiagnosticQuiz.evaluate(
                course,
                questions.mapIndexed { idx, q -> if (idx < 5) q.answerIndex else (q.answerIndex + 1) % q.options.size }
            )
            assertEquals(5, mid.score)
            assertEquals("A1", mid.cefrLabel)
            assertTrue(mid.suggestedUnit in courseUnits)

            val high = DiagnosticQuiz.evaluate(course, questions.map { it.answerIndex })
            assertEquals(12, high.score)
            assertEquals("A2", high.cefrLabel)
            assertTrue(high.suggestedUnit in courseUnits)
        }
    }

    @Test fun memoryVocabularyExpandsBeyond700EntriesAndSupportsUnitAndConceptFiltering() {
        val entries = MemoryVocabulary.entries
        assertTrue("Expected >= 700 vocabulary entries, got ${entries.size}", entries.size >= 700)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { !it.isPersonal && it.unit.isNotBlank() })

        // Story and dialogue vocabulary are integrated
        assertTrue(entries.any { it.lessonId == "story-en-park" })
        assertTrue(entries.any { it.lessonId == "dialogue-en-order" })

        val enUnits = MemoryVocabulary.units("en")
        assertTrue(enUnits.isNotEmpty())
        val firstUnit = enUnits.first()
        assertTrue(MemoryVocabulary.byUnit("en", firstUnit).all { it.unit == firstUnit && it.course == "en" })

        val enConcepts = MemoryVocabulary.concepts("en")
        assertTrue(enConcepts.isNotEmpty())
        val firstConcept = enConcepts.first()
        assertTrue(MemoryVocabulary.byConcept("en", firstConcept).all { it.conceptId == firstConcept && it.course == "en" })
    }

    @Test fun courseContentPreserves11OrderAndGradesAllEightNewKinds() {
        val enIds = learningLessons.filter { it.courseId == "en" }.map { it.id }
        val en11Count = enIds.take(45)
        assertTrue(en11Count.all { it.substringAfter('-').toInt() <= 45 })
        val en12 = enIds.drop(45)
        assertEquals(en12.sortedBy { it.substringAfter('-').toInt() }, en12)
        assertTrue(en12.all { it.substringAfter('-').toInt() >= 46 })

        val esIds = learningLessons.filter { it.courseId == "es" }.map { it.id }
        val es11 = esIds.take(25)
        assertTrue(es11.all { it.substringAfter('-').toInt() <= 25 })
        val es12 = esIds.drop(25)
        assertEquals(es12.sortedBy { it.substringAfter('-').toInt() }, es12)
        assertTrue(es12.all { it.substringAfter('-').toInt() >= 26 })

        val newKinds = listOf(
            Kind.READING, Kind.DIALOGUE_GAP, Kind.ERROR_FIX, Kind.TRANSFORM,
            Kind.CONTEXT_DICTATION, Kind.GUIDED_WRITING, Kind.MINIMAL_PAIR, Kind.SIMULATION
        )
        for (kind in newKinds) {
            val phrase = Phrase(
                target = "She goes to work.",
                portuguese = "Ela vai trabalhar.",
                gap = "goes",
                note = "Terceira pessoa recebe -es.",
                alternativesPt = listOf("Ela vai ao trabalho."),
                alternativesTarget = listOf("She goes to her job."),
                conceptId = "grammar-en-be",
                promptHint = "She go to work."
            )
            val exercise = Exercise("en-99-${kind.name.lowercase()}", kind, phrase, listOf(phrase))
            val expected = exercise.solution()
            assertTrue("Exercise $kind should accept its own solution", exercise.accepts(expected))
            val ok = PedagogicalGrader.grade(exercise, expected)
            assertEquals(GradeVerdict.CORRECT, ok.verdict)
            assertTrue(ok.accepted)
        }
    }
}
