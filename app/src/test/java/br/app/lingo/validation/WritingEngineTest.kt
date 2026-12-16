package br.app.lingo.validation

import br.app.lingo.domain.writing.WritingCatalog
import br.app.lingo.domain.writing.WritingCriterion
import br.app.lingo.domain.writing.WritingEngine
import br.app.lingo.domain.writing.WritingFeedbackKind.*
import br.app.lingo.domain.writing.WritingModality
import org.junit.Assert.*
import org.junit.Test

class WritingEngineTest {
    private val en = requireNotNull(WritingCatalog.byId("en-late"))
    private val es = requireNotNull(WritingCatalog.byId("es-square"))

    @Test fun highlightsOnlyTheAgreementErrorAndPreservesTheMessage() {
        val result = WritingEngine.evaluate(en, "Hi! I will arrive late because my bus are delayed.")
        val error = result.items.single { it.kind == CONFIRMED_ERROR }
        assertTrue(result.hasConfirmedErrors)
        assertEquals("my bus are", error.highlightedSpan)
        assertEquals("Concordância verbal: como “my bus” está no singular, utilize “is” em vez de “are”.",
            error.essentialExplanationPt)
        assertEquals("Hi! I will arrive late because my bus is delayed.", error.suggestedConstruction)
        assertEquals(result.totalCriteriaCount, result.metCriteriaCount)
    }

    @Test fun correctsOnlyVerifiableEnglishPatterns() {
        val cases = mapOf(
            "He don't know." to "He doesn't know.",
            "She don’t dance." to "She doesn't dance.",
            "She have a book." to "She has a book.",
            "It are late." to "It is late.",
            "They is ready." to "They are ready.",
            "A apple and an book." to "An apple and a book.",
            "An university is a hour away." to "A university is an hour away.",
            "I no like tea." to "I don't like tea.",
            "I don't have no time." to "I don't have any time.",
            "I didn't see nobody." to "I didn't see anybody.",
            "I've eated already." to "I've eaten already.",
            "She has goed home." to "She has gone home.",
            "I goed home, buyed fruit and eated it." to "I went home, bought fruit and ate it."
        )
        for ((input, expected) in cases) {
            val result = WritingEngine.evaluate(en, input)
            assertTrue(input, result.hasConfirmedErrors)
            val errors = result.items.filter { it.kind == CONFIRMED_ERROR }
            assertTrue(input, errors.isNotEmpty())
            errors.forEach {
                assertTrue(it.highlightedSpan.isNotBlank() && it.highlightedSpan in input)
                assertEquals(input, expected, it.suggestedConstruction)
            }
        }
    }

    @Test fun spanishAccentsAndLocationsRequireContext() {
        val coffee = WritingEngine.evaluate(es, "el cafe esta frio")
        assertEquals("el café está frío", coffee.items.first().suggestedConstruction)
        assertTrue(coffee.items.any { it.kind == CONFIRMED_ERROR && it.highlightedSpan == "esta" &&
            it.suggestedConstruction?.contains("está") == true })
        val cases = mapOf(
            "Yo soy en casa." to "Yo estoy en casa.",
            "El libro es en la mesa." to "El libro está en la mesa.",
            "Madrid es en España." to "Madrid está en España.",
            "Tu eres mi amiga." to "Tú eres mi amiga.",
            "El es mi amigo." to "Él es mi amigo.",
            "¿Donde esta la estación?" to "¿Dónde está la estación?"
        )
        for ((input, expected) in cases) {
            val result = WritingEngine.evaluate(es, input)
            assertEquals(input, expected, result.items.first { it.kind == CONFIRMED_ERROR }.suggestedConstruction)
        }
    }

    @Test fun acceptsVariantsQuestionsCompoundSubjectsAndSoundExceptions() {
        val english = listOf(
            "Hi! I'll be late because my bus is delayed.", "Does she have time?",
            "What does she have in her bag?", "I suggest that she have a rest.",
            "My train and my bus are delayed.", "The people on my bus are ready.",
            "She doesn't like milk. He has a dog. They are here.",
            "An honest student spent an hour at a university in a European city.",
            "I brought a uniform, an umbrella and a one-way ticket.",
            "She never said anything.", "I don't think it's impossible.", "I planted a seed.",
            "I can't say no to a good book."
        )
        val spanish = listOf(
            "Esta mañana el café está frío.", "Esta casa es azul.", "Tu libro está en la mesa.",
            "La fiesta es en casa.", "La reunión de mi hermano es en la escuela.",
            "El concierto es en el parque.", "Soy de Madrid.", "No veo a nadie.", "Él está aquí.",
            "¿Como esta manzana?"
        )
        for ((activity, sentences) in listOf(en to english, es to spanish)) {
            for (sentence in sentences) {
                val result = WritingEngine.evaluate(activity, sentence)
                assertFalse(sentence, result.hasConfirmedErrors)
                assertTrue(sentence, result.items.none { it.kind == CONFIRMED_ERROR })
            }
        }
    }

    @Test fun criteriaAreObjectiveAndUnknownProseIsNotAnError() {
        val activity = en.copy(defaultModality = WritingModality.FREE, criteria = listOf(
            WritingCriterion("length", "Escreva quatro palavras.", minWords = 4),
            WritingCriterion("drink", "Mencione uma bebida.", listOf("tea", "hot chocolate")),
            WritingCriterion("thanks", "Agradeça.", listOf("thanks", "thank you"), minWords = 3)
        ))
        val short = WritingEngine.evaluate(activity, "Thanks, team!")
        assertEquals(0, short.metCriteriaCount)
        assertEquals(3, short.items.count { it.kind == SUGGESTION })
        assertFalse(short.hasConfirmedErrors)
        val free = WritingEngine.evaluate(activity, "Hot chocolate, THANK   YOU!")
        assertEquals(3, free.metCriteriaCount)
        assertEquals(listOf(INCONCLUSIVE), free.items.map { it.kind })
        val blank = WritingEngine.evaluate(activity, "  ... ")
        assertFalse(blank.hasConfirmedErrors)
        assertEquals(0, blank.metCriteriaCount)
        val error = WritingEngine.evaluate(activity, "She have tea.")
        assertTrue(error.items.any { it.kind == SUGGESTION })
        assertTrue(error.items.any { it.kind == CONFIRMED_ERROR })
    }

    @Test fun graderRecognizesEquivalentContractionsWithoutRejectingOtherAnswers() {
        val variant = WritingEngine.evaluate(en, "Hi! I'll arrive late because my bus is delayed.")
        assertTrue(variant.items.isEmpty())
        assertFalse(WritingEngine.evaluate(en, "Sorry, traffic is terrible. I'll be a little late.").hasConfirmedErrors)
    }

    @Test fun allActivitiesAreCompleteAndExamplesMeetTheirOwnCriteria() {
        val activities = WritingCatalog.activities
        assertEquals(40, activities.size)
        assertEquals(40, activities.map { it.id }.toSet().size)
        assertEquals(28, WritingCatalog.byCourse("en").size)
        assertEquals(12, WritingCatalog.byCourse("es").size)
        assertNull(WritingCatalog.byId("unknown"))
        for (course in listOf("en", "es")) {
            val group = WritingCatalog.byCourse(course)
            assertEquals(setOf("Pré-A1", "A1", "A2"), group.map { it.level }.toSet())
            assertEquals(WritingModality.entries.toSet(), group.map { it.defaultModality }.toSet())
        }
        for (activity in activities) {
            assertEquals(activity, WritingCatalog.byId(activity.id))
            assertTrue(activity.id.isNotBlank() && activity.goalPt.isNotBlank())
            assertTrue(activity.instructionsPt.isNotBlank() && activity.guidedStarter.isNotBlank())
            assertTrue(activity.supportVocabulary.isNotEmpty() && activity.criteria.isNotEmpty())
            assertEquals(activity.criteria.size, activity.criteria.distinctBy { it.id }.size)
            assertTrue(activity.sampleResponses.isNotEmpty())
            activity.sampleResponses.forEach { sample ->
                assertTrue(sample.isNotBlank())
                val result = WritingEngine.evaluate(activity, sample)
                assertEquals(activity.id, activity.criteria.size, result.metCriteriaCount)
                assertTrue("${activity.id} ${result.items}", result.items.isEmpty())
            }
        }
    }
}
