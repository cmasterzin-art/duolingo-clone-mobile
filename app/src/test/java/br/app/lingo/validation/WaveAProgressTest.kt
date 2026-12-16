package br.app.lingo.validation

import br.app.lingo.domain.learning.*
import br.app.lingo.domain.lexical.Lexicon
import br.app.lingo.domain.memory.*
import br.app.lingo.feature.languages.*
import br.app.lingo.feature.memory.CardMemory
import br.app.lingo.feature.memory.exerciseGrade
import org.junit.Assert.*
import org.junit.Test

class WaveAProgressTest {
    @Test fun masteredExercisesStopDrivingListeningAndTargetedPractice() {
        val id = "en-01-listen"
        fun plan(summary: AttemptSummary) = AdaptivePlan("en", AdaptiveHistory(
            attempts = mapOf(id to summary), outstanding = setOf(id)
        ))
        val empty = AttemptSummary(0, 0, 0L, 0, null)
        val misses = empty.after(false, 1, 2).after(false, 2, 2).after(false, 3, 2)
        assertEquals(2, plan(misses).listeningMisses)
        val mastered = misses.after(true, 3, 2)
        assertEquals(4, mastered.attempts)
        assertEquals(1, mastered.hits)
        assertNull(mastered.lastMistake)
        assertFalse(plan(mastered).hasDifficulties)
        assertTrue(plan(mastered).session(null, focusOnly = true).isEmpty())
        val relapse = mastered.after(false, 4, 2)
        assertEquals(1, plan(relapse).listeningMisses)
        assertTrue(plan(relapse).hasDifficulties)
    }

    @Test fun firstEncounterRatesOncePerSessionEvenForDifferentExercises() {
        val first = "en-01-gap"
        val next = "en-01-listen"
        val card = requireNotNull(MemoryVocabulary.firstInSession(first, emptyList()))
        assertEquals(card.id, MemoryVocabulary.forExercise(next)?.id)
        assertNull(MemoryVocabulary.firstInSession(next, listOf(first)))
        assertNull(MemoryVocabulary.firstInSession(first, listOf(first)))
        assertEquals(card.id, MemoryVocabulary.firstInSession(next, emptyList())?.id)
        assertNotNull(MemoryVocabulary.firstInSession("en-01-choice", listOf(first)))
        assertEquals(ReviewGrade.HARD, exerciseGrade(true, GradeVerdict.MINOR_TYPO))
        assertEquals(ReviewGrade.GOOD, exerciseGrade(true, GradeVerdict.VALID_VARIANT))
        assertEquals(ReviewGrade.AGAIN, exerciseGrade(false, GradeVerdict.GRAMMAR_ERROR))
    }

    @Test fun contextualExceptionsPreserveTheIntendedSenses() {
        fun meaning(sentence: String, word: String, course: String = "en") =
            Lexicon.analyze(course, sentence).single { it.form.equals(word, true) }
        assertEquals("trabajo", meaning("Mi trabajo en la escuela", "trabajo", "es").lemma)
        assertEquals("trabajar", meaning("Yo trabajo en la escuela", "trabajo", "es").lemma)
        assertEquals("vinho", meaning("El vino a granel", "vino", "es").translation)
        assertEquals("veio", meaning("Él vino a casa", "vino", "es").translation)
        assertEquals("baixo", meaning("Es bajo en sal", "bajo", "es").translation)
        assertNull(meaning("Bajo en", "bajo", "es").translation)
        assertEquals("bem", meaning("It is right here", "right").translation)
        assertEquals("gostar de", meaning("I just like coffee", "like").translation)
        assertEquals("como", meaning("It looks just like you", "like").translation)
        assertNull(meaning("Just like", "like").translation)
        assertEquals("deixar", meaning("She left it here", "left").translation)
        assertEquals("troco", meaning("Keep the change", "change").translation)
        assertNull(meaning("The change", "change").translation)
        for (instrument in listOf("violin", "the violin", "drums", "the drums")) {
            assertEquals("tocar", meaning("They play $instrument", "play").translation)
        }
    }

    @Test fun untranslatedTokensNeverEnterTheExposureOrReviewQueue() {
        val words = Lexicon.analyze("en", "Qqqna, suitcase, suitcase")
        assertEquals("suitcase", words.translatedWords().single().lemma)
        val found = words.map { FoundWord(it, "", null, 0, 0, null, 0, 1, null) }
        val queue = reviewQueue(found, 1L) { word ->
            val draft = VocabularyEntry("personal:preview", "en", word.form, requireNotNull(word.translation))
            CardMemory(draft, MemoryState(), false)
        }
        assertEquals("suitcase", queue.single().word.lemma)
        assertEquals(0, queue.single().card.state.reviews)
        assertFalse(queue.single().card.favorite)
    }

    @Test fun legacyRestoreReconstructsOnlyTheAnsweredStepAndDeduplicatesFeedback() {
        val session = StudySession("en", "lesson", "en-01",
            listOf("en-01-choice", "en-01-type"), 1, false, 1, "token")
        val context = requireNotNull(session.answeredContext())
        assertEquals("study:token:1", context.activity)
        val exercise = requireNotNull(context.exercise)
        assertTrue(exercise.importedWords("en", false).isEmpty())
        assertEquals("good evening", exercise.importedWords("en", true).single().lemma)
        val first = exercisesById.getValue("en-01-choice")
        assertEquals("good morning", first.importedWords("en", true).single().lemma)
        val gap = exercisesById.getValue("es-27-ex-4")
        assertFalse(gap.importedWords("es", false).any { it.form == "rojo" })
        assertEquals(1, gap.importedWords("es", true).count { it.form == "rojo" })
        assertTrue(gap.importedWords("es", true).all { it.translation != null })
        assertNull(session.copy(feedback = null).answeredContext())
        assertNull(session.copy(position = 2).answeredContext())
        assertNotNull(session.copy(feedback = true).answeredContext())
    }
}
