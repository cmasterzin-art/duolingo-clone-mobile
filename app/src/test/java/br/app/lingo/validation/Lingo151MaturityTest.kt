package br.app.lingo.validation

import br.app.lingo.domain.adventures.AdventureCatalog
import br.app.lingo.domain.adventures.AdventureEngine
import br.app.lingo.domain.learning.PedagogicalGrader
import br.app.lingo.domain.memory.VocabularyEntry
import br.app.lingo.feature.memory.ConcreteVisualConcept
import br.app.lingo.feature.memory.VocabularyIllustrationCatalog
import org.junit.Assert.*
import org.junit.Test

class Lingo151MaturityTest {

    @Test fun adventures2DistinguishesAffirmationNegationQuestionAndAmbiguity() {
        val cafe = AdventureCatalog.byId("adv-en-cafe")!!
        val n1 = cafe.nodeById("n1")!!

        // Affirmative order -> coffee branch
        val aff = AdventureEngine.evaluateResponse(cafe, n1, "I want coffee")
        assertTrue("Affirmative coffee order should match", aff.accepted)
        assertEquals("coffee", aff.matchedBranch?.id)

        // Negation -> MUST NOT match affirmative coffee branch!
        val neg = AdventureEngine.evaluateResponse(cafe, n1, "I don't want coffee")
        assertFalse("Negation must not match affirmative order", neg.accepted)
        assertNull(neg.matchedBranch)
        assertTrue("Expected negation feedback: ${neg.feedbackPt}", neg.feedbackPt.contains("negação"))

        // Pure info question -> MUST NOT match affirmative order!
        val quest = AdventureEngine.evaluateResponse(cafe, n1, "Do you have coffee?")
        assertFalse("Info question must not match order branch", quest.accepted)
        assertNull(quest.matchedBranch)
        assertTrue("Expected question feedback: ${quest.feedbackPt}", quest.feedbackPt.contains("pergunta"))

        // Ambiguous multi-branch input -> rejected with clarification
        val ambig = AdventureEngine.evaluateResponse(cafe, n1, "coffee or tea")
        assertFalse("Ambiguous input must be rejected", ambig.accepted)
        assertTrue("Expected ambiguity feedback: ${ambig.feedbackPt}", ambig.feedbackPt.contains("ambígua"))

        // Polite request form ("Can I have a coffee, please?") -> still accepted!
        val polite = AdventureEngine.evaluateResponse(cafe, n1, "Can I have a coffee, please?")
        assertTrue(polite.accepted)
        assertEquals("coffee", polite.matchedBranch?.id)
    }

    @Test fun all16AdventuresAreAcyclicReachableAndCompletable() {
        assertEquals(16, AdventureCatalog.scenarios.size)
        for (s in AdventureCatalog.scenarios) {
            val visited = mutableSetOf<String>()
            val onStack = mutableSetOf<String>()
            var reachedEnd = false

            fun dfs(nodeId: String) {
                assertFalse("Cycle detected in ${s.id} at $nodeId", nodeId in onStack)
                if (nodeId in visited) return
                visited.add(nodeId)
                onStack.add(nodeId)
                val node = requireNotNull(s.nodeById(nodeId)) { "Missing node $nodeId in ${s.id}" }
                for (b in node.branches) {
                    if (b.nextNodeId == null) reachedEnd = true
                    else dfs(b.nextNodeId)
                }
                onStack.remove(nodeId)
            }

            dfs(s.startNodeId)
            assertTrue("Scenario ${s.id} has no completion path", reachedEnd)
            val allIds = s.nodes.map { it.id }.toSet()
            assertEquals("Unreachable nodes in ${s.id}: ${allIds - visited}", allIds, visited)
        }
    }

    @Test fun imageFlashcardsPlusCovers42DistinctConcreteConcepts() {
        assertEquals(42, ConcreteVisualConcept.entries.size)
        assertEquals(ConcreteVisualConcept.EGG, VocabularyIllustrationCatalog.conceptFor(VocabularyEntry("e1", "en", "egg", "ovo")))
        assertEquals(ConcreteVisualConcept.BICYCLE, VocabularyIllustrationCatalog.conceptFor(VocabularyEntry("e2", "es", "bicicleta", "bicicleta")))
        assertEquals(ConcreteVisualConcept.FLOWER, VocabularyIllustrationCatalog.conceptFor(VocabularyEntry("e3", "en", "flower", "flor")))
        assertEquals(ConcreteVisualConcept.CHAIR, VocabularyIllustrationCatalog.conceptFor(VocabularyEntry("e4", "es", "la silla", "a cadeira")))
        assertNull(VocabularyIllustrationCatalog.conceptFor(VocabularyEntry("e5", "en", "I understand", "Eu entendo")))
    }

    @Test fun explainMyAnswer11ProvidesThreeLevelsAndNonRepetitiveReinforcement() {
        val res = PedagogicalGrader.gradeText("en", "She doesn't like coffee.", emptyList(), "She don't like coffee.")
        val rich = requireNotNull(res.richExplanation)
        assertTrue(rich.essentialReason.contains("doesn't"))
        assertEquals("She don't like coffee.", rich.userAttempt)
        assertEquals("She doesn't like coffee.", rich.correctConstruction)
        assertNotNull(rich.reinforcement)
        assertNotEquals(
            "Reinforcement should test a fresh sentence, not repeat the exact prompt",
            rich.correctConstruction,
            rich.reinforcement!!.expectedTarget
        )
    }
}
