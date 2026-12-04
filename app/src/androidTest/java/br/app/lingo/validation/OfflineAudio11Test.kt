package br.app.lingo.validation

import android.media.MediaPlayer
import android.media.PlaybackParams
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.lingo.domain.learning.Kind
import br.app.lingo.domain.learning.learningLessons
import br.app.lingo.feature.languages.EmbeddedSpeech
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineAudio11Test {
    @Test fun everyListeningAndDictationPromptHasPlayableLocalBytes() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val phrases = learningLessons.flatMap { lesson ->
            lesson.exercises.filter { it.kind == Kind.LISTEN || it.kind == Kind.DICTATION }
                .map { lesson.courseId to it.phrase.target }
        }.distinct()
        assertTrue(phrases.count { it.first == "en" } >= 70)
        phrases.forEach { (course, phrase) ->
            context.assets.openFd(EmbeddedSpeech.path(course, phrase)).use { assertTrue(it.length > 1_000) }
        }
    }

    @Test fun localMediaPlayerAdvancesAndCompletesEnglishAtBothSpeedsAndSpanish() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val examples = listOf(Triple("en", "Good night.", 1f), Triple("en", "Good night.", 0.75f))
        val firstSpanish = learningLessons.first { it.courseId == "es" }.exercises.first { it.kind == Kind.LISTEN }.phrase.target
        (examples + Triple("es", firstSpanish, 1f)).forEach { (course, phrase, speed) ->
            val player = AtomicReference<MediaPlayer>()
            val error = AtomicReference<Throwable>()
            val completed = CountDownLatch(1)
            instrumentation.runOnMainSync {
                try {
                    val media = EmbeddedSpeech.player(context, course, phrase)
                    player.set(media)
                    media.setOnErrorListener { _, what, extra ->
                        error.set(IllegalStateException("MediaPlayer error $what / $extra"))
                        completed.countDown()
                        true
                    }
                    media.setOnCompletionListener { completed.countDown() }
                    media.setOnPreparedListener {
                        try {
                            assertTrue(it.duration > 400)
                            it.playbackParams = PlaybackParams().allowDefaults().setSpeed(speed)
                            if (!it.isPlaying) it.start()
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
                assertTrue("Playback did not complete", completed.await(12, TimeUnit.SECONDS))
                assertNull(error.get())
            } finally {
                instrumentation.runOnMainSync { player.get()?.release() }
            }
        }
    }
}
