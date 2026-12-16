package br.app.lingo.validation

import br.app.lingo.domain.learning.*
import br.app.lingo.feature.languages.EmbeddedSpeech
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class WaveAAudioTest {
    @Test fun everySpokenPromptHasTheRightTextCoursePathAndLocalClip() {
        val assets = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
        val manifest = assets.resolve("speech/manifest.json").readText()
        val field = Regex(""""(course|path|text|file_sha256)"\s*:\s*"([^"]*)"""")
        val parsedEntries = Regex("""\{[^{}]*}""").findAll(manifest.substringAfter("\"entries\"")).map { entry ->
            field.findAll(entry.value).associate { it.groupValues[1] to it.groupValues[2] }
        }.toList()
        val clips = parsedEntries.associate { fields ->
            (fields.getValue("course") to fields.getValue("text")) to fields.getValue("path")
        }
        // Verify SHA-256 integrity of every single audio file listed in manifest.json
        val digest = MessageDigest.getInstance("SHA-256")
        for (fields in parsedEntries) {
            val relPath = fields.getValue("path")
            val expectedHash = fields["file_sha256"].orEmpty()
            if (expectedHash.isNotEmpty()) {
                val actualHash = digest.digest(assets.resolve(relPath).readBytes())
                    .joinToString("") { "%02x".format(it) }
                assertEquals("SHA-256 mismatch for $relPath", expectedHash, actualHash)
            }
        }
        val spoken = buildSet {
            val kinds = setOf(Kind.LISTEN, Kind.DICTATION, Kind.CONTEXT_DICTATION, Kind.MINIMAL_PAIR)
            learningLessons.forEach { lesson ->
                lesson.exercises.filter { it.kind in kinds }.forEach { add(lesson.courseId to it.phrase.target) }
                // Original lessons also ship every phrase as flashcard audio.
                if (lesson.exercises.any { it.id.endsWith("-choice") }) {
                    lesson.exercises.flatMap { it.phrases }.forEach { add(lesson.courseId to it.target) }
                }
            }
            curriculumVocabulary.forEach {
                val lastAudioUnit = if (it.courseId == "en") 45 else 25
                if (it.lessonId.substringAfter('-').toInt() <= lastAudioUnit) add(it.courseId to it.term)
            }
            speakingActivities.forEach { add(it.courseId to it.target) }
            listeningSessions.forEach { add(it.courseId to it.promptAudio) }
            minimalPairItems.forEach {
                add(it.courseId to it.targetWord)
                add(it.courseId to it.wordA)
                add(it.courseId to it.wordB)
            }
            stories.forEach { story ->
                add(story.courseId to story.target)
                story.vocabulary.forEach { add(story.courseId to it.target) }
            }
            grammarNotes.forEach { note -> note.examples.forEach { add(note.courseId to it.target) } }
            dialogues.forEach { dialogue ->
                dialogue.steps.forEach {
                    val line = it.scene.substringAfter(": ").trim()
                    if (line.isNotEmpty()) add(dialogue.courseId to line)
                }
            }
        }
        assertTrue(spoken.size >= 1000)
        for ((course, text) in spoken) {
            val path = EmbeddedSpeech.path(course, text)
            assertEquals("[$course] $text", path, clips[course to text])
            assertTrue(path, assets.resolve(path).length() > 500)
        }
    }
}
