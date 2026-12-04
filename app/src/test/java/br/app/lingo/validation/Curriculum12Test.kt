package br.app.lingo.validation

import br.app.lingo.domain.learning.*
import br.app.lingo.domain.memory.MemoryVocabulary
import org.junit.Assert.*
import org.junit.Test

class Curriculum12Test {
    @Test fun coversExpanded12CoursesWithAtLeast100EnAnd50EsLessonsAnd1800Exercises() {
        val english = learningLessons.filter { it.courseId == "en" }
        val spanish = learningLessons.filter { it.courseId == "es" }
        assertTrue("Expected >= 100 EN lessons, got ${english.size}", english.size >= 100)
        assertTrue("Expected >= 50 ES lessons, got ${spanish.size}", spanish.size >= 50)
        assertTrue("Expected >= 1800 exercises, got ${exercisesById.size}", exercisesById.size >= 1800)

        (1..100).forEach { n ->
            val id = "en-" + n.toString().padStart(2, '0')
            assertNotNull("Missing lesson $id", lessonsById[id])
        }
        (1..50).forEach { n ->
            val id = "es-" + n.toString().padStart(2, '0')
            assertNotNull("Missing lesson $id", lessonsById[id])
        }
        assertTrue(curriculumIssues().joinToString("\n"), curriculumIssues().isEmpty())
    }

    @Test fun preservesVersion10And11IdentifiersAndDictationChecks() {
        val originalIds = mapOf("en" to 9, "es" to 7)
        originalIds.forEach { (course, numberOfLessons) ->
            (1..numberOfLessons).forEach { number ->
                val lessonId = course + "-" + number.toString().padStart(2, '0')
                val lesson = lessonsById.getValue(lessonId)
                val expectedIds = listOf("choice", "type", "order", "gap", "pair", "listen")
                    .map { key -> "$lessonId-$key" }
                assertEquals(expectedIds, lesson.exercises.map { it.id })
            }
        }
        val english = exercisesById.getValue("en-13-ex-9")
        assertTrue(english.accepts("I'm looking for a man in a gray coat."))
        assertFalse(english.accepts(english.phrase.portuguese))
        val spanish = exercisesById.getValue("es-24-ex-9")
        assertTrue(spanish.accepts("Mi hermana no sabe nadar"))
        assertFalse(spanish.accepts("Mi hermano no sabe nadar"))
    }

    @Test fun vocabularyContainsAtLeast700UniqueEntriesWithValidOrigins() {
        val uniqueCurated = curriculumVocabulary.distinctBy { it.courseId to normalizedAnswer(it.term) }
        assertTrue("Expected >= 700 unique curated vocabulary seeds, got ${uniqueCurated.size}", uniqueCurated.size >= 700)
        assertTrue("Expected >= 700 MemoryVocabulary entries, got ${MemoryVocabulary.entries.size}", MemoryVocabulary.entries.size >= 700)
        curriculumVocabulary.forEach { entry ->
            val lesson = lessonsById.getValue(entry.lessonId)
            assertEquals(entry.courseId, lesson.courseId)
            assertEquals(entry.example.target, entry.term)
            assertEquals(entry.example.portuguese, entry.translation)
            assertTrue(lesson.exercises.any { it.phrase == entry.example })
        }
    }

    @Test fun scenariosMeet12TargetsAndPreserveOriginalIds() {
        assertEquals(24, stories.size)
        assertEquals(30, dialogues.size)
        assertEquals(45, grammarNotes.size)
        val preservedStories = listOf(
            "story-en-park", "story-en-ticket", "story-en-shirt",
            "story-es-restaurante", "story-es-bus", "story-es-reserva"
        )
        val preservedDialogues = listOf(
            "dialogue-en-order", "dialogue-en-directions", "dialogue-en-shop",
            "dialogue-es-hotel", "dialogue-es-intro", "dialogue-es-plans"
        )
        val preservedGrammar = listOf(
            "grammar-en-be", "grammar-en-possessive", "grammar-en-time", "grammar-en-a",
            "grammar-en-do", "grammar-en-ing", "grammar-en-direction",
            "grammar-es-ser", "grammar-es-posesivos", "grammar-es-hora",
            "grammar-es-reflexivos", "grammar-es-cuanto", "grammar-es-preguntas"
        )
        val storyIds = stories.map { it.id }.toSet()
        val dialogueIds = dialogues.map { it.id }.toSet()
        val grammarIds = grammarNotes.map { it.id }.toSet()
        preservedStories.forEach { assertTrue("Missing $it", it in storyIds) }
        preservedDialogues.forEach { assertTrue("Missing $it", it in dialogueIds) }
        preservedGrammar.forEach { assertTrue("Missing $it", it in grammarIds) }
        assertTrue(scenarioIssues().joinToString("\n"), scenarioIssues().isEmpty())
    }

    @Test fun immersionCatalogMeetsAll12TargetsAndPassesValidation() {
        assertEquals(40, listeningSessions.size)
        assertEquals(60, speakingActivities.size)
        assertTrue("Expected >= 30 errorFixItems, got ${errorFixItems.size}", errorFixItems.size >= 30)
        assertTrue("Expected >= 30 transformItems, got ${transformItems.size}", transformItems.size >= 30)
        assertTrue("Expected >= 24 guidedWritingItems, got ${guidedWritingItems.size}", guidedWritingItems.size >= 24)
        assertTrue("Expected >= 24 minimalPairItems, got ${minimalPairItems.size}", minimalPairItems.size >= 24)
        assertTrue(immersionIssues().joinToString("\n"), immersionIssues().isEmpty())
    }
}
