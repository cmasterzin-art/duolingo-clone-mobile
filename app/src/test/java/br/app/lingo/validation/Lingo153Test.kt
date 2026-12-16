package br.app.lingo.validation

import br.app.lingo.domain.radio.*
import br.app.lingo.domain.lexical.Lexicon
import br.app.lingo.domain.learning.stories
import br.app.lingo.domain.learning.passages
import br.app.lingo.domain.writing.WritingCatalog
import br.app.lingo.domain.writing.WritingEngine
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class Lingo153Test {
    private fun digest(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test fun bundledProgrammesMatchEveryLineAndBoundary() {
        val root = File("src/main/assets/radio")
        assertEquals(RadioCatalog.episodes.map { it.id }.toSet(), radioTracks.keys)
        assertEquals(radioTracks.keys, root.listFiles()!!.map { it.nameWithoutExtension }.toSet())
        for (episode in RadioCatalog.episodes) {
            val track = episode.track
            val script = episode.segments.joinToString("\n") { "${it.id}|${it.speaker}|${it.text}" }
            assertEquals(episode.id, track.transcriptHash, digest(script.toByteArray()))
            assertEquals(episode.id, track.audioHash, digest(File(root, "${episode.id}.m4a").readBytes()))
            assertEquals(episode.segments.size, track.starts.size)
            for (i in track.starts.indices) {
                assertEquals(i, track.segmentAt(track.starts[i]))
                assertEquals(i, track.segmentAt(track.endOf(i) - 1))
            }
            assertEquals(episode.segments.lastIndex, track.segmentAt(track.durationMs))
        }
    }

    @Test fun everyReaderPassageHasItsOwnLocalRecordingAndTranslation() {
        val root = File("src/main/assets/reader")
        val recordings = mutableSetOf<File>()
        for (story in stories) {
            val parts = story.passages()
            assertTrue(story.id, parts.size > 1)
            assertEquals(story.target, parts.joinToString(" ") { it.target })
            assertEquals(story.translation, parts.joinToString(" ") { it.translation })
            for (passage in parts) {
                val id = digest(passage.target.toByteArray()).take(24)
                assertTrue(passage.translation.isNotBlank())
                val file = File(root, "${story.courseId}/$id.m4a")
                assertTrue("Missing $file", file.length() > 1000)
                recordings += file
            }
        }
        assertEquals(119, recordings.size)
        assertEquals(recordings, root.walk().filter(File::isFile).toSet())
    }

    @Test fun seekingAndReplayingOnePartDoNotGrantFullCredit() {
        val track = RadioCatalog.episodes.first().track
        assertEquals(10_000, track.seek(0, 10))
        assertEquals(0, track.seek(7_320, -10))
        assertEquals(track.durationMs, track.seek(track.durationMs - 5, 10))
        assertEquals(3_241, track.seek(13_241, -10))
        assertFalse(track.heardSegment(track.emptyCoverage))
        val part = track.heardBetween(track.emptyCoverage, 0, track.starts[1])
        assertTrue(track.heardSegment(part))
        assertFalse(track.heardProgramme(part))
        assertEquals(part, track.heardBetween(part, 0, track.starts[1]))
        val skipped = track.heardBetween(part, track.durationMs - 500, track.durationMs)
        assertFalse(track.heardProgramme(skipped))
        assertEquals(track.starts[1], track.resumeAt(track.durationMs, track.starts.lastIndex, skipped, false))
        assertEquals(0, track.resumeAt(track.durationMs, track.starts.lastIndex, skipped, true))
        assertEquals(0, track.percentHeard(track.emptyCoverage))
        assertEquals(100, track.percentHeard("1".repeat(part.length)))
        assertFalse(track.validCoverage(skipped + "0"))
        assertFalse(track.validCoverage("x".repeat(part.length)))
        assertTrue(track.heardProgramme(track.heardBetween(part, track.starts[1], track.durationMs)))
        assertEquals("1:03", radioTime(63_750))
    }

    @Test fun radioAndWritingLookupCoverage() {
        for (course in listOf("en", "es")) {
            val lines = RadioCatalog.forCourse(course).flatMap { ep ->
                ep.segments.map { it.text } + ep.vocabulary.flatMap { listOf(it.term, it.contextExample) }
            } + WritingCatalog.byCourse(course).flatMap { it.sampleResponses + it.supportVocabulary }
            val tokens = lines.flatMap { Lexicon.analyze(course, it) }
            val missing = tokens.filter { it.translation.isNullOrBlank() || it.grammar.isBlank() }
                .map { it.form.lowercase() }.distinct().sorted()
            println("$course · ${tokens.size} ocorrências · ${missing.size} formas sem tradução · $missing")
            assertTrue("$course · $missing", missing.isEmpty())
        }
    }

    @Test fun contextDistinguishesCoffeeOrdersFromOrdinaryVerbs() {
        fun meaning(text: String, form: String) =
            Lexicon.analyze("en", text).single { it.form == form }.translation
        assertEquals("para viagem", meaning("For here or to go?", "to go"))
        assertEquals("ir", meaning("I want to go home.", "go"))
        assertEquals("pedir", meaning("I always order an iced latte.", "order"))
        assertEquals("agrupar", meaning("I group my list by section.", "group"))
        assertEquals("grupo", meaning("My study group meets on Fridays.", "group"))
        assertEquals("cheiro", meaning("I love the smell of bread.", "smell"))
        assertEquals("sentir o cheiro de", meaning("You could smell the bread.", "smell"))
    }

    @Test fun wordCounterRespectsPunctuationAndContractions() {
        assertEquals(0, WritingEngine.wordCount("... !"))
        assertEquals(3, WritingEngine.wordCount("I’m Ana, hello!"))
        assertEquals(4, WritingEngine.wordCount("¿Qué tal? ¡Muy bien!"))
    }
}
