package br.app.lingo.validation

import br.app.lingo.domain.adventures.AdventureCatalog
import br.app.lingo.domain.learning.ConnectionTargetKind
import br.app.lingo.domain.learning.LearningConnections
import br.app.lingo.domain.radio.RadioCatalog
import br.app.lingo.domain.radio.RadioQuestionType
import br.app.lingo.domain.radio.RadioShow
import br.app.lingo.domain.writing.WritingCatalog
import br.app.lingo.domain.writing.WritingEngine
import br.app.lingo.domain.writing.WritingFeedbackKind
import br.app.lingo.domain.writing.WritingModality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Lingo152ImmersionTest {

    @Test
    fun radioCatalogHas24ValidOriginalEpisodes16En8Es() {
        val all = RadioCatalog.episodes
        assertEquals(24, all.size)
        assertEquals(24, all.map { it.id }.toSet().size)
        assertEquals(16, RadioCatalog.forCourse("en").size)
        assertEquals(8, RadioCatalog.forCourse("es").size)

        all.forEach { ep ->
            assertTrue("Invalid level ${ep.level} on ${ep.id}", ep.level in setOf("A1", "A2"))
            assertTrue("Duration 1..4 min on ${ep.id}", ep.estimatedMinutes in 1..4)
            assertTrue("Segments non-empty on ${ep.id}", ep.segments.size >= 5)
            assertTrue("Vocabulary non-empty on ${ep.id}", ep.vocabulary.size >= 3)
            assertEquals("3 comprehension questions on ${ep.id}", 3, ep.questions.size)
            assertTrue("Estimated ms positive on ${ep.id}", ep.totalEstimatedDurationMs > 0L)

            val types = ep.questions.map { it.type }.toSet()
            assertTrue("Must include GLOBAL on ${ep.id}", RadioQuestionType.GLOBAL in types)
            assertTrue("Must include SPECIFIC on ${ep.id}", RadioQuestionType.SPECIFIC in types)
            assertTrue("Must include VOCABULARY on ${ep.id}", RadioQuestionType.VOCABULARY in types)

            ep.questions.forEach { q ->
                assertTrue("Valid correctIndex on ${ep.id}:${q.id}", q.correctIndex in q.options.indices)
                assertTrue("Explanation non-blank on ${ep.id}:${q.id}", q.explanationPt.isNotBlank())
            }
            if (ep.show == RadioShow.LINGO_NEWS) {
                assertTrue("Lingo News must be marked fictional: ${ep.id}", ep.isFictionalNews)
            }
        }
    }

    @Test
    fun writingCatalogAndCanonicalBusAgreementExample() {
        assertEquals(40, WritingCatalog.activities.size)
        assertEquals(28, WritingCatalog.byCourse("en").size)
        assertEquals(12, WritingCatalog.byCourse("es").size)

        val modalities = WritingCatalog.activities.map { it.defaultModality }.toSet()
        assertEquals(WritingModality.entries.toSet(), modalities)

        val lateActivity = WritingCatalog.byId("en-late")
        assertNotNull(lateActivity)
        val eval = WritingEngine.evaluate(
            lateActivity!!,
            "Hi! I will arrive late because my bus are delayed."
        )
        assertTrue(eval.hasConfirmedErrors)
        val err = eval.items.firstOrNull { it.kind == WritingFeedbackKind.CONFIRMED_ERROR }
        assertNotNull(err)
        assertTrue(err!!.essentialExplanationPt.contains("is"))
        assertEquals("Hi! I will arrive late because my bus is delayed.", err.suggestedConstruction)

        val fixedEval = WritingEngine.evaluate(
            lateActivity,
            "Hi! I will arrive late because my bus is delayed."
        )
        assertFalse(fixedEval.hasConfirmedErrors)
    }

    @Test
    fun learningConnectionsResolveToRealTargetsWithoutBrokenIds() {
        val radioWithLinks = RadioCatalog.episodes.count { ep ->
            val links = LearningConnections.forRadioEpisode(ep)
            links.forEach { conn ->
                when (conn.kind) {
                    ConnectionTargetKind.ADVENTURE -> assertNotNull(AdventureCatalog.byId(conn.targetId))
                    ConnectionTargetKind.WRITING -> assertNotNull(WritingCatalog.byId(conn.targetId))
                    ConnectionTargetKind.RADIO -> assertNotNull(RadioCatalog.byId(conn.targetId))
                    ConnectionTargetKind.READER -> Unit
                }
            }
            links.isNotEmpty()
        }
        assertTrue("Expected most radio episodes to have cross-module connections", radioWithLinks >= 18)

        val writingWithLinks = WritingCatalog.activities.count { act ->
            val links = LearningConnections.forWritingActivity(act)
            links.forEach { conn ->
                when (conn.kind) {
                    ConnectionTargetKind.RADIO -> assertNotNull(RadioCatalog.byId(conn.targetId))
                    ConnectionTargetKind.ADVENTURE -> assertNotNull(AdventureCatalog.byId(conn.targetId))
                    ConnectionTargetKind.WRITING -> assertNotNull(WritingCatalog.byId(conn.targetId))
                    ConnectionTargetKind.READER -> Unit
                }
            }
            links.isNotEmpty()
        }
        assertTrue("Expected writing activities to connect to Radio/Adventures", writingWithLinks >= 15)
    }
}
