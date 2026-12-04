package br.app.lingo.validation

import br.app.lingo.domain.memory.MemoryVocabulary
import br.app.lingo.domain.memory.memorySearchText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryVocabularyTest {
    @Test
    fun vocabularyKeepsDistinctStableCardsAcrossBothCourses() {
        val cards = MemoryVocabulary.entries
        assertEquals(cards.size, cards.map { it.id }.distinct().size)
        assertTrue(cards.count { it.course == "en" } >= 100)
        assertTrue(cards.count { it.course == "es" } >= 60)
        assertTrue(cards.all { it.course == it.id.substringBefore(':') && !it.isPersonal })
        assertTrue(cards.all { it.term.isNotBlank() && it.translation.isNotBlank() })
    }

    @Test
    fun objectiveExercisesHaveSingleClearAssociations() {
        val english = requireNotNull(MemoryVocabulary.forExercise("en-01-choice"))
        val spanish = requireNotNull(MemoryVocabulary.forExercise("es-01-choice"))
        assertEquals("en", english.course)
        assertEquals("es", spanish.course)
        assertNotEquals(english.id, spanish.id)
        assertNull(MemoryVocabulary.forExercise("en-01-pair"))
        assertTrue(MemoryVocabulary.byId.containsKey(english.id))
        assertTrue(MemoryVocabulary.byId.containsKey(spanish.id))
    }

    @Test
    fun searchFindsAccentedExpressionsFromUnaccentedInput() {
        assertEquals("cancao", memorySearchText("Canção"))
        assertEquals("manana", memorySearchText("Mañana"))
    }
}
