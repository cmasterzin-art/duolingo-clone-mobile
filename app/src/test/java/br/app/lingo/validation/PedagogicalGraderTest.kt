package br.app.lingo.validation

import br.app.lingo.domain.learning.*
import org.junit.Assert.*
import org.junit.Test

class PedagogicalGraderTest {
    private fun ex(
        id: String,
        kind: Kind,
        target: String,
        portuguese: String = "Tradução",
        gap: String = "",
        note: String = "Nota pedagógica padrão.",
        altsTarget: List<String> = emptyList(),
        altsPt: List<String> = emptyList(),
        conceptId: String = ""
    ) = Exercise(
        id = id,
        kind = kind,
        phrase = Phrase(target, portuguese, gap, note, altsPt, altsTarget, conceptId),
        phrases = listOf(Phrase(target, portuguese, gap, note, altsPt, altsTarget, conceptId)),
        conceptId = conceptId
    )

    @Test fun coversAllSixVerdicts() {
        val sample = ex(
            "en-01-type", Kind.TYPE,
            target = "My name is Ana.",
            portuguese = "Meu nome é Ana.",
            altsTarget = listOf("I'm Ana.", "I am Ana.")
        )

        val exact = PedagogicalGrader.grade(sample, "My name is Ana.")
        assertEquals(GradeVerdict.CORRECT, exact.verdict)
        assertTrue(exact.accepted)
        assertNull(exact.errorCategory)

        val variant = PedagogicalGrader.grade(sample, "I'm Ana")
        assertEquals(GradeVerdict.VALID_VARIANT, variant.verdict)
        assertTrue(variant.accepted)
        assertEquals("I'm Ana.", variant.matchedVariant)

        val typoExercise = ex("en-01-type", Kind.TYPE, "See you tomorrow.", "Até amanhã.")
        val typo = PedagogicalGrader.grade(typoExercise, "See you tomorow.")
        assertEquals(GradeVerdict.MINOR_TYPO, typo.verdict)
        assertTrue(typo.accepted)
        assertNull(typo.errorCategory)

        val grammar = PedagogicalGrader.gradeText(
            "en", "She goes to school every day.", emptyList(),
            "She go to school every day."
        )
        assertEquals(GradeVerdict.GRAMMAR_ERROR, grammar.verdict)
        assertFalse(grammar.accepted)
        assertEquals(ErrorCategory.SUBJECT_VERB_AGREEMENT, grammar.errorCategory)

        val semantic = PedagogicalGrader.gradeText(
            "en", "The key is on the table.", emptyList(),
            "The cat is on the table."
        )
        assertEquals(GradeVerdict.SEMANTIC_ERROR, semantic.verdict)
        assertFalse(semantic.accepted)
        assertEquals(ErrorCategory.VOCABULARY, semantic.errorCategory)

        val gibberish = PedagogicalGrader.gradeText(
            "en", "She goes to school every day.", emptyList(),
            "blarg florp zxcvb qwert",
            note = "Revise a rotina."
        )
        assertEquals(GradeVerdict.UNDETERMINED, gibberish.verdict)
        assertFalse(gibberish.accepted)
        assertNull(gibberish.errorCategory)
        assertEquals("Revise a rotina.", gibberish.explanation)
        assertEquals(listOf("She goes to school every day."), gibberish.expectedAnswers)
    }

    @Test fun diagnosesAllThirteenErrorCategoriesDeterministically() {
        // 1. SUBJECT_VERB_AGREEMENT
        val sva = PedagogicalGrader.gradeText(
            "en", "She goes to school every day.", emptyList(),
            "She go to school every day."
        )
        assertEquals(ErrorCategory.SUBJECT_VERB_AGREEMENT, sva.errorCategory)
        assertFalse(sva.accepted)

        // 2. CONJUGATION
        val conj = PedagogicalGrader.gradeText(
            "en", "I went to the park.", emptyList(),
            "I goed to the park."
        )
        assertEquals(ErrorCategory.CONJUGATION, conj.errorCategory)
        assertFalse(conj.accepted)

        // 3. PREPOSITION
        val prep = PedagogicalGrader.gradeText(
            "en", "I work on Monday.", emptyList(),
            "I work in Monday."
        )
        assertEquals(ErrorCategory.PREPOSITION, prep.errorCategory)
        assertFalse(prep.accepted)

        // 4. WORD_ORDER
        val order = PedagogicalGrader.gradeText(
            "en", "She bought a red scarf.", emptyList(),
            "She bought a scarf red."
        )
        assertEquals(ErrorCategory.WORD_ORDER, order.errorCategory)
        assertFalse(order.accepted)

        // 5. ARTICLES
        val art = PedagogicalGrader.gradeText(
            "en", "I want an apple.", emptyList(),
            "I want a apple."
        )
        assertEquals(ErrorCategory.ARTICLES, art.errorCategory)
        assertFalse(art.accepted)

        // 6. PRONOUNS
        val pron = PedagogicalGrader.gradeText(
            "en", "My name is Ana.", emptyList(),
            "Me name is Ana."
        )
        assertEquals(ErrorCategory.PRONOUNS, pron.errorCategory)
        assertFalse(pron.accepted)

        // 7. VOCABULARY
        val vocab = PedagogicalGrader.gradeText(
            "es", "Mi hermana no sabe nadar.", emptyList(),
            "Mi hermano no sabe nadar."
        )
        assertEquals(ErrorCategory.VOCABULARY, vocab.errorCategory)
        assertEquals(GradeVerdict.SEMANTIC_ERROR, vocab.verdict)
        assertFalse(vocab.accepted)

        // 8. SPELLING
        val spell = PedagogicalGrader.gradeText(
            "en", "He is my friend.", emptyList(),
            "He is my freind."
        )
        assertEquals(ErrorCategory.SPELLING, spell.errorCategory)
        assertFalse(spell.accepted)

        // 9. ACCENTUATION
        val accent = PedagogicalGrader.gradeText(
            "es", "La tienda está abierta.", emptyList(),
            "La tienda esta abierta."
        )
        assertEquals(ErrorCategory.ACCENTUATION, accent.errorCategory)
        assertFalse(accent.accepted)

        // 10. MISSING_WORDS
        val missing = PedagogicalGrader.gradeText(
            "en", "She goes to school every day.", emptyList(),
            "She goes to school day."
        )
        assertEquals(ErrorCategory.MISSING_WORDS, missing.errorCategory)
        assertFalse(missing.accepted)

        // 11. EXTRA_WORDS
        val extra = PedagogicalGrader.gradeText(
            "en", "She goes to school every day.", emptyList(),
            "She goes to school every single day."
        )
        assertEquals(ErrorCategory.EXTRA_WORDS, extra.errorCategory)
        assertFalse(extra.accepted)

        // 12. INTERROGATIVE
        val interr = PedagogicalGrader.gradeText(
            "en", "Do you have tea?", emptyList(),
            "You have tea?"
        )
        assertEquals(ErrorCategory.INTERROGATIVE, interr.errorCategory)
        assertFalse(interr.accepted)

        // 13. NEGATION
        val neg = PedagogicalGrader.gradeText(
            "es", "No entiendo.", emptyList(),
            "Entiendo."
        )
        assertEquals(ErrorCategory.NEGATION, neg.errorCategory)
        assertFalse(neg.accepted)
    }

    @Test fun neverAcceptsSpanishAccentMinimalPairsOrInflectionsAsTypos() {
        val pairs = listOf(
            "esta" to "está", "tu" to "tú", "el" to "él", "si" to "sí",
            "como" to "cómo", "que" to "qué", "quien" to "quién", "donde" to "dónde",
            "cuando" to "cuándo", "mas" to "más", "mi" to "mí", "se" to "sé",
            "te" to "té", "de" to "dé"
        )
        for ((wrong, expected) in pairs) {
            val result = PedagogicalGrader.gradeText("es", expected, emptyList(), wrong)
            assertFalse("'$wrong' must NOT be accepted for '$expected'", result.accepted)
            assertNotEquals(GradeVerdict.MINOR_TYPO, result.verdict)
            assertEquals(ErrorCategory.ACCENTUATION, result.errorCategory)
        }
        // RAE 2010 abolished the mandatory diacritic on "sólo"
        assertTrue(PedagogicalGrader.gradeText("es", "sólo", emptyList(), "solo").accepted)

        val sheGo = PedagogicalGrader.gradeText("en", "She goes", emptyList(), "She go")
        assertFalse(sheGo.accepted)
        assertNotEquals(GradeVerdict.MINOR_TYPO, sheGo.verdict)

        val hermano = PedagogicalGrader.gradeText(
            "es", "Mi hermana no sabe nadar.", emptyList(), "Mi hermano no sabe nadar."
        )
        assertFalse(hermano.accepted)
        assertNotEquals(GradeVerdict.MINOR_TYPO, hermano.verdict)
    }

    @Test fun randomGibberishAndUnrelatedSentencesReturnUndetermined() {
        val inputs = listOf(
            "xyzzy plugh 12345",
            "purple elephants dancing quietly",
            "qwerty asdfgh zxcvbn"
        )
        for (input in inputs) {
            val res = PedagogicalGrader.gradeText(
                "en",
                "The park is near the school.",
                emptyList(),
                input,
                note = "Near indica proximidade."
            )
            assertEquals("Expected UNDETERMINED for '$input'", GradeVerdict.UNDETERMINED, res.verdict)
            assertFalse(res.accepted)
            assertNull(res.errorCategory)
            assertEquals("Near indica proximidade.", res.explanation)
            assertEquals(listOf("The park is near the school."), res.expectedAnswers)
        }
    }

    @Test fun rejectsWrongTenseInfinitivesSemanticOppositesAndFixesFalseDiagnoses() {
        // Wrong tense, unconjugated infinitives, and different real words must NEVER pass as MINOR_TYPO
        val neverTypos = listOf(
            Triple("es", "Ayer hablé con mi jefe sobre el proyecto.", "Ayer hablo con mi jefe sobre el proyecto."),
            Triple("es", "Ellos viajan en autobús por la costa.", "Ellos viajar en autobús por la costa."),
            Triple("en", "I felt really tired after the hike.", "I felt really fired after the hike."),
            Triple("en", "She might arrive later because of traffic.", "She right arrive later because of traffic."),
            Triple("en", "He tries to save money every month.", "He tries to save honey every month."),
            Triple("en", "I am making coffee for our guests.", "I am taking coffee for our guests."),
            Triple("en", "I am going to travel tomorrow.", "I am doing to travel tomorrow.")
        )
        for ((course, expected, wrong) in neverTypos) {
            val res = PedagogicalGrader.gradeText(course, expected, emptyList(), wrong)
            assertFalse("'$wrong' must NOT be accepted for '$expected'", res.accepted)
            assertNotEquals(GradeVerdict.MINOR_TYPO, res.verdict)
        }

        // Valid "did not" with wrong verb form must diagnose CONJUGATION, not NEGATION
        val didNotSaw = PedagogicalGrader.gradeText(
            "en",
            "I didn't see anyone.",
            listOf("I did not see anyone."),
            "I did not saw anyone."
        )
        assertFalse(didNotSaw.accepted)
        assertEquals(ErrorCategory.CONJUGATION, didNotSaw.errorCategory)

        // Plural noun "Two book please" must not diagnose SUBJECT_VERB_AGREEMENT
        val twoBook = PedagogicalGrader.gradeText("en", "Two books please.", emptyList(), "Two book please.")
        assertFalse(twoBook.accepted)
        assertNotEquals(ErrorCategory.SUBJECT_VERB_AGREEMENT, twoBook.errorCategory)

        // Spanish "El exame fue fácil" must diagnose SPELLING, not SUBJECT_VERB_AGREEMENT
        val exame = PedagogicalGrader.gradeText("es", "El examen fue fácil.", emptyList(), "El exame fue fácil.")
        assertFalse(exame.accepted)
        assertEquals(ErrorCategory.SPELLING, exame.errorCategory)

        // Spanish "talle" vs "taller" must not diagnose CONJUGATION
        val taller = PedagogicalGrader.gradeText("es", "El taller abre temprano.", emptyList(), "El talle abre temprano.")
        assertFalse(taller.accepted)
        assertNotEquals(ErrorCategory.CONJUGATION, taller.errorCategory)

        // Kind.GAP accepts valid alternative gap word from alternativesTarget
        val esGap = exercisesById.getValue("es-36-ex-6")
        val gapAlt = PedagogicalGrader.grade(esGap, "tomar")
        assertTrue(gapAlt.accepted)
        assertTrue(esGap.accepts("tomar"))
    }
}
