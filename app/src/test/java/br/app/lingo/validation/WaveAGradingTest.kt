package br.app.lingo.validation

import br.app.lingo.domain.learning.*
import br.app.lingo.domain.lexical.Lexicon
import org.junit.Assert.*
import org.junit.Test

class WaveAGradingTest {
    private fun grade(course: String, target: String, input: String) =
        PedagogicalGrader.gradeText(course, target, emptyList(), input)

    private fun variants(course: String, a: String, b: String) {
        for ((target, input) in listOf(a to b, b to a)) {
            val result = grade(course, target, input)
            assertTrue("$target / $input -> $result", result.accepted)
            assertNull(result.errorCategory)
            assertTrue(matchesAnswer(input, listOf(target)))
        }
    }

    @Test fun expandsContractionsSymmetricallyAndKeepsPossessives() {
        for ((short, long) in listOf(
            "I'm ready" to "I am ready", "We’re late" to "We are late",
            "They´ll come" to "They will come", "I`ve seen it" to "I have seen it",
            "I won't go" to "I will not go", "He can't walk" to "He cannot walk",
            "She doesn't work" to "She does not work", "I'd go" to "I would go",
            "We'd eaten" to "We had eaten", "He's here" to "He is here",
            "I'd read it" to "I would read it", "I'd read it" to "I had read it",
            "She's tired" to "She is tired", "It's red" to "It is red",
            "She's already gone" to "She has already gone", "What's your name?" to "What is your name?"
        )) variants("en", short, long)
        assertFalse(grade("en", "Ana's book", "Ana is book").accepted)
        assertFalse(grade("en", "Alice's book", "Alices book").accepted)
        assertFalse(grade("en", "It's mine", "Its mine").accepted)
        assertFalse(grade("en", "I can't go", "I can go").accepted)
        assertEquals(ErrorCategory.CONJUGATION, grade("en", "I didn't see it", "I did not saw it").errorCategory)
    }

    @Test fun subjectsAreOptionalButCannotReplaceAnotherSubjectOrADeterminer() {
        for (sentence in listOf("Yo trabajo aquí", "Tú hablas inglés", "Él vive aquí",
            "Ella estudia mucho", "Nosotros comemos pan", "Vosotros habláis español",
            "Ellos tienen hambre", "Ellas van a casa", "Yo no me llamo Ana")) {
            variants("es", sentence, sentence.substringAfter(' '))
        }
        assertFalse(grade("es", "Ella vive aquí", "Él vive aquí").accepted)
        assertFalse(grade("es", "El libro es azul", "Libro es azul").accepted)
        assertFalse(grade("es", "Trabajo aquí", "Ellos trabajo aquí").accepted)
        assertFalse(grade("en", "I work", "Work").accepted)
    }

    @Test fun timeAndCourtesyCanMoveOnlyAsWholeUnits() {
        listOf("today", "tomorrow", "yesterday", "now", "please").forEach {
            variants("en", "$it, call me", "call me $it")
        }
        listOf("hoy", "mañana", "ayer", "ahora", "por favor").forEach {
            variants("es", "$it yo trabajo", "trabajo $it")
        }
        assertFalse(grade("es", "Por favor llama", "favor llama por").accepted)
        assertFalse(grade("en", "Please call me", "Call me").accepted)
        assertFalse(grade("en", "I work today", "Today work I").accepted)
    }

    @Test fun distinguishesContrastFromAnAccentReminder() {
        for ((target, input) in listOf("Café" to "Cafe", "El teléfono" to "El telefono",
            "Sólo" to "solo", "Sólo quiero agua" to "Solo quiero agua", "Buenos días" to "Buenos dias")) {
            val result = grade("es", target, input)
            assertTrue(result.accepted)
            assertTrue(result.explanation.contains("acentua"))
            assertNull(result.errorCategory)
        }
        for ((target, input) in listOf("Él toma café" to "El toma cafe", "Tú" to "tu",
            "El café está frío" to "El cafe esta frio", "Habló" to "Hablo")) {
            val result = grade("es", target, input)
            assertFalse(result.accepted)
            assertEquals(ErrorCategory.ACCENTUATION, result.errorCategory)
        }
        assertFalse(grade("es", "año", "ano").accepted)
        assertFalse(grade("es", "mañana", "manana").accepted)
        assertFalse(grade("es", "español", "espanol").accepted)
        assertTrue(grade("es", "nin\u0303o", "niño").accepted)
    }

    @Test fun selectionIsExactAndDoesNotDiagnoseGrammarOrVocabulary() {
        val phrase = Phrase("ship", "navio", "", "", emptyList(), emptyList())
        for (kind in listOf(Kind.CHOICE, Kind.READING, Kind.LISTEN, Kind.PAIR, Kind.MINIMAL_PAIR)) {
            val ex = Exercise("en-test", kind, phrase, listOf(phrase))
            val result = PedagogicalGrader.grade(ex, "sheep")
            assertFalse(result.accepted)
            assertNull(result.errorCategory)
            assertFalse(kind.allowsDiagnosis)
            if (kind == Kind.MINIMAL_PAIR) {
                assertTrue(ex.accepts("ship"))
                assertTrue(result.explanation.contains("Você ouviu “ship”; escolheu “sheep”"))
            }
        }
        assertTrue(Kind.TYPE.allowsDiagnosis)
    }

    @Test fun knownFormsAndClozeTargets() {
        assertTrue(Lexicon.isKnownForm("en", "Walked"))
        assertTrue(Lexicon.isKnownForm("es", "NIN\u0303OS"))
        assertFalse(Lexicon.isKnownForm("en", "tomorow"))
        assertFalse(grade("en", "gloss", "glass").accepted)
        assertEquals(GradeVerdict.MINOR_TYPO, grade("en", "tomorrow", "tomorow").verdict)
        for ((id, word) in listOf("es-26-ex-10" to "jefe", "es-27-ex-4" to "rojo")) {
            val ex = exercisesById.getValue(id)
            assertEquals(Kind.GAP, ex.kind)
            assertEquals(word, ex.solution())
            assertEquals(ex.phrase.target, ex.cloze().replace("______", word))
            assertTrue(ex.accepts(word))
            assertFalse(ex.accepts(if (word == "jefe") "llegó" else "suéter"))
        }
    }
}
