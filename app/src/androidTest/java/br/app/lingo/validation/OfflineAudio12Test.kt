package br.app.lingo.validation

import android.media.MediaPlayer
import android.media.PlaybackParams
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.lingo.domain.learning.Kind
import br.app.lingo.domain.learning.dialogues
import br.app.lingo.domain.learning.learningLessons
import br.app.lingo.domain.learning.listeningSessions
import br.app.lingo.domain.learning.minimalPairItems
import br.app.lingo.domain.learning.speakingActivities
import br.app.lingo.domain.learning.stories
import br.app.lingo.feature.languages.EmbeddedSpeech
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class OfflineAudio12Test {
    @Test
    fun every12ListeningDictationSpeakingAndImmersionPromptHasPlayableM4aAsset() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val lessonAudioKinds = setOf(
            Kind.LISTEN,
            Kind.DICTATION,
            Kind.CONTEXT_DICTATION,
            Kind.MINIMAL_PAIR
        )
        val lessonPrompts = learningLessons.flatMap { lesson ->
            lesson.exercises.filter { it.kind in lessonAudioKinds }
                .map { lesson.courseId to it.phrase.target }
        }
        val speakingPrompts = speakingActivities.map { it.courseId to it.target }
        val listeningPrompts = listeningSessions.map { it.courseId to it.promptAudio }
        val minimalPairPrompts = minimalPairItems.map { it.courseId to it.targetWord }
        val storyPrompts = stories.map { it.courseId to it.target }
        val dialoguePrompts = dialogues.flatMap { dialogue ->
            dialogue.steps.mapNotNull { step ->
                val line = step.scene.substringAfter(": ").trim()
                if (line.isBlank()) null else dialogue.courseId to line
            }
        }

        val allPrompts = (lessonPrompts + speakingPrompts + listeningPrompts +
            minimalPairPrompts + storyPrompts + dialoguePrompts).distinct()

        assertTrue("Expected >= 600 distinct audio prompts, got ${allPrompts.size}", allPrompts.size >= 600)
        allPrompts.forEach { (course, phrase) ->
            assertTrue("Path should be .m4a for $course", EmbeddedSpeech.path(course, phrase).endsWith(".m4a"))
            EmbeddedSpeech.openAsset(context, course, phrase).use { afd ->
                assertTrue("Asset too small for [$course] $phrase", afd.length > 500L)
            }
        }

        context.assets.open("licenses/kokoro/LICENSE-Apache-2.0.txt").use { stream ->
            val licenseText = stream.bufferedReader().readText()
            assertTrue(licenseText.contains("Apache License"))
        }
        context.assets.open("speech/manifest.json").use { stream ->
            assertTrue(stream.bufferedReader().readText().contains("hexgrad/Kokoro-82M"))
        }
    }

    @Test
    fun kokoroM4aMediaPlayerPlaysAndCompletesAt100And075SpeedInEnglishAndSpanish() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val enSpeaking = speakingActivities.first { it.courseId == "en" }.target
        val esSpeaking = speakingActivities.first { it.courseId == "es" }.target
        val cases = listOf(
            Triple("en", enSpeaking, 1.0f),
            Triple("en", enSpeaking, 0.75f),
            Triple("es", esSpeaking, 1.0f),
            Triple("es", esSpeaking, 0.75f)
        )

        cases.forEach { (course, phrase, speed) ->
            val player = AtomicReference<MediaPlayer>()
            val error = AtomicReference<Throwable>()
            val completed = CountDownLatch(1)
            instrumentation.runOnMainSync {
                try {
                    val media = EmbeddedSpeech.player(context, course, phrase)
                    player.set(media)
                    media.setOnErrorListener { _, what, extra ->
                        error.set(IllegalStateException("MediaPlayer error $what / $extra for $course/$phrase"))
                        completed.countDown()
                        true
                    }
                    media.setOnCompletionListener { completed.countDown() }
                    media.setOnPreparedListener { prepared ->
                        try {
                            assertTrue(prepared.duration > 300)
                            prepared.playbackParams = PlaybackParams().allowDefaults().setSpeed(speed)
                            if (!prepared.isPlaying) prepared.start()
                        } catch (problem: Throwable) {
                            error.set(problem)
                            completed.countDown()
                        }
                    }
                    media.prepareAsync()
                } catch (problem: Throwable) {
                    error.set(problem)
                    completed.countDown()
                }
            }
            try {
                assertTrue("Playback did not complete for $course @ $speed", completed.await(15, TimeUnit.SECONDS))
                assertNull(error.get())
            } finally {
                instrumentation.runOnMainSync { player.get()?.release() }
            }
        }
    }
}
