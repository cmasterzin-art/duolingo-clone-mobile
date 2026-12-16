package br.app.lingo.validation

import br.app.lingo.domain.adventures.AdventureCatalog
import br.app.lingo.domain.adventures.AdventureEngine
import br.app.lingo.domain.learning.ErrorCategory
import br.app.lingo.domain.learning.Exercise
import br.app.lingo.domain.learning.GradeVerdict
import br.app.lingo.domain.learning.Kind
import br.app.lingo.domain.learning.PedagogicalGrader
import br.app.lingo.domain.learning.Phrase
import br.app.lingo.domain.memory.VocabularyEntry
import br.app.lingo.feature.memory.ConcreteVisualConcept
import br.app.lingo.feature.memory.VocabularyIllustrationCatalog
import br.app.lingo.feature.speaking.AsrConfidence
import br.app.lingo.feature.speaking.AsrResult
import br.app.lingo.feature.speaking.VoskJsonParser
import org.junit.Assert.*
import org.junit.Test

class Lingo15FeaturesTest {

    @Test fun dictationSeparatesCriteriaFromTranslationWhilePreservingValidVariants() {
        val esPhrase = Phrase("Yo trabajo aquí.", "Eu trabalho aqui.", "trabajo", "", emptyList(), emptyList())
        val translationEx = Exercise("es-t1", Kind.TYPE, esPhrase, listOf(esPhrase))
        val dictationEx = Exercise("es-d1", Kind.DICTATION, esPhrase, listOf(esPhrase))

        // Translation accepts Spanish pro-drop
        assertTrue(PedagogicalGrader.grade(translationEx, "Trabajo aquí.").accepted)
        // Dictation requires transcribing the spoken subject (does not silently drop "Yo")
        assertFalse(PedagogicalGrader.grade(dictationEx, "Trabajo aquí.").accepted)
        assertTrue(PedagogicalGrader.grade(dictationEx, "Yo trabajo aquí.").accepted)

        val enMove = Phrase("Today, call me.", "Hoje, ligue para mim.", "call", "", emptyList(), emptyList())
        assertTrue(PedagogicalGrader.grade(Exercise("en-t2", Kind.TYPE, enMove, listOf(enMove)), "Call me today.").accepted)
        assertFalse(PedagogicalGrader.grade(Exercise("en-d2", Kind.DICTATION, enMove, listOf(enMove)), "Call me today.").accepted)

        // Orthographic contractions remain valid in dictation
        val enContr = Phrase("I'm ready.", "Estou pronto.", "ready", "", emptyList(), emptyList())
        assertTrue(PedagogicalGrader.grade(Exercise("en-d3", Kind.DICTATION, enContr, listOf(enContr)), "I am ready.").accepted)
    }

    @Test fun explainMyAnswerProvidesContextualVerifiedFeedbackForSheDontLikeCoffee() {
        val res = PedagogicalGrader.gradeText(
            courseId = "en",
            expectedPrimary = "She doesn't like coffee.",
            alternatives = listOf("She does not like coffee."),
            userInput = "She don't like coffee."
        )
        assertFalse(res.accepted)
        assertEquals(ErrorCategory.SUBJECT_VERB_AGREEMENT, res.errorCategory)
        val rich = res.richExplanation
        assertNotNull("Expected richExplanation for third-person doesn't error", rich)
        assertTrue(rich!!.ruleSummary.contains("doesn't"))
        assertEquals("She doesn't like coffee.", rich.correctConstruction)
        assertTrue(rich.comparativeExample.contains("don't") && rich.comparativeExample.contains("doesn't"))
        assertNotNull(rich.brazilianTip)
        assertNotNull(rich.reinforcement)

        // Valid variant must still be accepted
        assertTrue(
            PedagogicalGrader.gradeText("en", "She doesn't like coffee.", emptyList(), "She does not like coffee.").accepted
        )

        // Unrelated gibberish must NOT fabricate an explanation
        val ambiguous = PedagogicalGrader.gradeText("en", "She doesn't like coffee.", emptyList(), "banana rocket purple")
        assertEquals(GradeVerdict.UNDETERMINED, ambiguous.verdict)
        assertNull(ambiguous.errorCategory)
        assertNull(ambiguous.richExplanation)
    }

    @Test fun lingoAdventuresCatalogIsCompleteValidAndBranchesDeterministically() {
        val all = AdventureCatalog.scenarios
        assertTrue("Expected 12..24 adventures, got ${all.size}", all.size in 12..24)
        assertTrue(AdventureCatalog.byCourse("en").size >= 12)
        assertTrue(AdventureCatalog.byCourse("es").size >= 4)

        // Graph integrity: every startNodeId and nextNodeId exists and every scenario reaches completion
        for (scenario in all) {
            assertNotNull("Missing start node for ${scenario.id}", scenario.nodeById(scenario.startNodeId))
            val nodeIds = scenario.nodes.map { it.id }.toSet()
            assertEquals("Duplicate node ids in ${scenario.id}", scenario.nodes.size, nodeIds.size)
            for (node in scenario.nodes) {
                assertTrue("Node ${node.id} has no branches", node.branches.isNotEmpty())
                for (branch in node.branches) {
                    if (branch.nextNodeId != null) {
                        assertTrue("Broken nextNodeId ${branch.nextNodeId} in ${scenario.id}", branch.nextNodeId in nodeIds)
                    }
                }
            }
        }

        // Deterministic branching in Cafe adventure
        val cafe = AdventureCatalog.byId("adv-en-cafe")!!
        val start = cafe.nodeById(cafe.startNodeId)!!
        val evalCoffee = AdventureEngine.evaluateResponse(cafe, start, "I'd like a coffee, please.")
        val evalTea = AdventureEngine.evaluateResponse(cafe, start, "A tea, please.")
        assertTrue(evalCoffee.accepted)
        assertTrue(evalTea.accepted)
        assertEquals("n2_coffee", evalCoffee.matchedBranch?.nextNodeId)
        assertEquals("n2_tea", evalTea.matchedBranch?.nextNodeId)

        // Invalid input does not advance and reports supported intents honestly
        val evalWrong = AdventureEngine.evaluateResponse(cafe, start, "purple elephant")
        assertFalse(evalWrong.accepted)
        assertNull(evalWrong.matchedBranch)
        assertTrue(evalWrong.feedbackPt.contains("Intenções aceitas"))
    }

    @Test fun speakingEngine2ParsesConfidenceAndHandlesLowConfidenceHonestly() {
        val highJson = """{"result":[{"conf":0.95,"word":"good"},{"conf":0.92,"word":"morning"}],"text":"good morning"}"""
        val high = VoskJsonParser.parse(highJson)
        assertEquals("good morning", high.text)
        assertEquals(AsrConfidence.HIGH, high.confidence)
        assertNull(high.warning)

        val lowJson = """{"result":[{"conf":0.42,"word":"good"},{"conf":0.50,"word":"warning"}],"text":"good warning"}"""
        val low = VoskJsonParser.parse(lowJson)
        assertEquals(AsrConfidence.LOW, low.confidence)
        assertNotNull(low.warning)

        val empty = VoskJsonParser.parse("""{"text":""}""")
        assertEquals(AsrConfidence.LOW, empty.confidence)
        assertNotNull(empty.warning)

        val assessed = VoskJsonParser.assessTranscript(
            courseId = "en",
            reference = "I'm ready.",
            alternatives = emptyList(),
            asrResult = AsrResult("i am ready", 120L, "Vosk", AsrConfidence.HIGH, 0.94)
        )
        assertTrue(assessed.matchedReference)
        assertFalse(assessed.lowConfidence)
    }

    @Test fun imageFlashcardsMapOnlyUnambiguousConcreteVocabulary() {
        assertEquals(ConcreteVisualConcept.COFFEE, VocabularyIllustrationCatalog.conceptFor(VocabularyEntry("c1", "en", "coffee", "café")))
        assertEquals(ConcreteVisualConcept.COFFEE, VocabularyIllustrationCatalog.conceptFor(VocabularyEntry("c2", "es", "El café", "O café")))
        assertEquals(ConcreteVisualConcept.KEY, VocabularyIllustrationCatalog.conceptFor(VocabularyEntry("c3", "en", "the key", "a chave")))
        assertEquals(ConcreteVisualConcept.TRAIN, VocabularyIllustrationCatalog.conceptFor(VocabularyEntry("c4", "es", "tren", "trem")))
        // Abstract / multi-word expressions must return null (no artificial imagery)
        assertNull(VocabularyIllustrationCatalog.conceptFor(VocabularyEntry("c5", "en", "Nice to meet you.", "Prazer em conhecer você.")))
        assertNull(VocabularyIllustrationCatalog.conceptFor(VocabularyEntry("c6", "es", "¿Cuánto cuesta?", "Quanto custa?")))
    }
}
