package br.app.lingo.validation

import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.app.lingo.domain.radio.RadioCatalog
import br.app.lingo.domain.radio.track
import br.app.lingo.feature.languages.RadioProgress
import br.app.lingo.feature.radio.RadioPlayer
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class Lingo153RadioPlayerTest {
    private fun await(label: String, test: () -> Boolean) {
        val until = SystemClock.elapsedRealtime() + 8_000
        while (!test() && SystemClock.elapsedRealtime() < until) SystemClock.sleep(40)
        assertTrue(label, test())
    }

    @Test fun everyLocalTrackPreparesAndPausingCancelsAnOutstandingAutoplay() {
        ActivityScenario.launch(ComponentActivity::class.java).use { foreground ->
            lateinit var player: RadioPlayer
            foreground.onActivity { player = RadioPlayer(it, { _, _, _ -> }, {}) }
            try {
                for (ep in RadioCatalog.episodes) {
                    foreground.onActivity {
                        player.load(ep, null, autoPlay = true)
                        player.pause()
                    }
                    await(ep.id) { player.state.value.ready }
                    val state = player.state.value
                    assertFalse(state.isPlaying)
                    assertNull(state.statusNote)
                    assertEquals(ep.track.durationMs, state.durationMs)
                }
            } finally {
                foreground.onActivity { player.release() }
            }
        }
    }

    @Test fun playbackSeeksRepeatsAndAdvancesOnlyOnNaturalCompletion() {
        val ep = RadioCatalog.episodes.first()
        val track = ep.track
        val lastSave = AtomicInteger(-1)
        val nextCount = AtomicInteger()
        ActivityScenario.launch(ComponentActivity::class.java).use { foreground ->
            lateinit var player: RadioPlayer
            foreground.onActivity {
                player = RadioPlayer(it, { _, position, _ -> lastSave.set(position) }, { nextCount.incrementAndGet() })
                player.load(ep, RadioProgress(ep.id, ep.courseId, positionSegment = 1))
            }
            try {
                await("prepare") { player.state.value.ready }
                foreground.onActivity {
                    assertEquals(track.starts[1], player.state.value.positionMs)
                    player.seekBySeconds(10)
                    assertEquals(track.starts[1] + 10_000, player.state.value.positionMs)
                    player.seekBySeconds(-10)
                    assertEquals(track.starts[1], player.state.value.positionMs)
                    player.seek(0)
                    assertEquals(track.emptyCoverage, player.state.value.heard)
                    player.setSpeed(1.25f)
                    player.togglePlayPause()
                }
                await("moving clock") { player.state.value.positionMs in 600..3_000 }
                foreground.onActivity {
                    player.seek(track.starts[2])
                    player.seekBySeconds(10)
                    player.seek(100)
                }
                await("position after rapid jumps") { player.state.value.positionMs in 650..3_000 }
                foreground.onActivity {
                    player.pause()
                    val state = player.state.value
                    assertTrue(state.heard.contains('1'))
                    assertFalse(track.heardProgramme(state.heard))
                    assertEquals(state.positionMs, lastSave.get())
                    player.setRepeatSegment(true)
                    assertEquals(0, player.state.value.positionMs)
                    player.seek(track.endOf(0) - 450)
                    player.togglePlayPause()
                }
                await("loop to beginning") { player.state.value.positionMs < 3_000 }
                foreground.onActivity {
                    assertEquals(0, player.state.value.currentSegmentIndex)
                    assertTrue(player.state.value.isPlaying)
                    player.pause()
                    player.setContinuousPlay(true)
                    assertFalse(player.state.value.repeatSegment)
                    player.seek(track.durationMs)
                    assertEquals(0, nextCount.get())
                    player.seek(track.durationMs - 800)
                    player.togglePlayPause()
                }
                await("continuous playback") { nextCount.get() == 1 }
                assertEquals(track.durationMs, lastSave.get())
                assertFalse(track.heardProgramme(player.state.value.heard))
                assertFalse(player.state.value.isPlaying)
            } finally {
                foreground.onActivity { player.release() }
            }
        }
    }
}
