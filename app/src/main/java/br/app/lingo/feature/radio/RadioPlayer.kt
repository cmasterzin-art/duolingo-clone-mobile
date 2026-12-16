package br.app.lingo.feature.radio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import br.app.lingo.domain.radio.RadioEpisode
import br.app.lingo.domain.radio.track
import br.app.lingo.feature.languages.RadioProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class RadioPlaybackState(
    val episodeId: String? = null,
    val currentSegmentIndex: Int = 0,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val heard: String = "",
    val ready: Boolean = false,
    val isPlaying: Boolean = false,
    val speed: Float = 1f,
    val continuousPlay: Boolean = false,
    val repeatSegment: Boolean = false,
    val statusNote: String? = null
)

/** One bundled programme per player. All commands and media callbacks run on the main looper. */
internal class RadioPlayer(
    context: Context,
    private val onSave: (RadioEpisode, Int, String) -> Unit,
    private val onNext: (RadioEpisode) -> Unit
) {
    private val app = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attrs)
        .setOnAudioFocusChangeListener({ change -> if (change < 0) pause() }, handler)
        .setWillPauseWhenDucked(true).build()
    private var focused = false
    private var media: MediaPlayer? = null
    private var episode: RadioEpisode? = null
    private var playWhenReady = false
    private var seeking = false
    private var pendingSeek: Int? = null
    private var lastSavedAt = 0
    private var lastClock = 0L
    private var dirty = false
    private val current = MutableStateFlow(RadioPlaybackState())
    val state = current.asStateFlow()
    private var value: RadioPlaybackState
        get() = current.value
        set(next) { current.value = next }

    private val tick = object : Runnable {
        override fun run() {
            val player = media ?: return
            if (!value.isPlaying || seeking) return
            if (!attempt { advance(player.currentPosition) }) return
            if (value.isPlaying && !seeking) handler.postDelayed(this, 150)
        }
    }

    fun load(next: RadioEpisode, saved: RadioProgress?, autoPlay: Boolean = false) {
        release()
        playWhenReady = autoPlay
        episode = next
        val track = next.track
        val pos = saved?.resumeAt(next) ?: 0
        lastSavedAt = pos
        value = RadioPlaybackState(
            episodeId = next.id, currentSegmentIndex = track.segmentAt(pos), positionMs = pos,
            durationMs = track.durationMs, speed = value.speed, continuousPlay = value.continuousPlay,
            heard = saved?.heard?.takeIf(track::validCoverage) ?: track.emptyCoverage
        )
        attempt {
            val player = MediaPlayer()
            media = player
            player.setAudioAttributes(attrs)
            app.assets.openFd("radio/${next.id}.m4a").use {
                player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            player.setOnErrorListener { mp, _, _ ->
                if (mp === media) unavailable()
                true
            }
            player.setOnPreparedListener { mp ->
                if (mp !== media) return@setOnPreparedListener
                value = value.copy(ready = true)
                if (pos > 0) pendingSeek = pos
                if (playWhenReady) play()
                playWhenReady = false
            }
            player.setOnSeekCompleteListener { mp ->
                if (mp !== media) return@setOnSeekCompleteListener
                seeking = false
                resumeAudio()
            }
            player.setOnCompletionListener { mp ->
                if (mp !== media || seeking || !value.isPlaying) return@setOnCompletionListener
                advance(track.durationMs)
                if (seeking || !value.isPlaying) return@setOnCompletionListener
                value = value.copy(isPlaying = false)
                checkpoint()
                abandonFocus()
                if (value.continuousPlay) onNext(next)
            }
            player.prepareAsync()
        }
    }

    private fun advance(rawPosition: Int) {
        val track = episode?.track ?: return
        val from = value.positionMs
        val end = if (value.repeatSegment) track.endOf(value.currentSegmentIndex) else track.durationMs
        val to = rawPosition.coerceIn(from, end)
        if (to == from) return
        // A decoder may briefly report the position from a superseded seek. It is not listening time.
        val now = SystemClock.elapsedRealtime()
        if (to - from > (now - lastClock) * 1.25f + 300) return
        lastClock = now
        val heard = track.heardBetween(value.heard, from, to)
        val oldSegment = value.currentSegmentIndex
        val wrap = value.repeatSegment && to == end
        value = value.copy(
            positionMs = to, currentSegmentIndex = if (wrap) oldSegment else track.segmentAt(to), heard = heard
        )
        dirty = true
        if (wrap) {
            seek(track.starts[oldSegment])
        } else if (to - lastSavedAt >= 3000 || value.currentSegmentIndex != oldSegment) {
            checkpoint()
        }
    }

    fun togglePlayPause() = if (value.isPlaying) pause() else play()

    private fun play() {
        if (!value.ready || value.isPlaying) return
        focused = manager.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (!focused) {
            value = value.copy(statusNote = "O áudio está ocupado. Tente novamente.")
            return
        }
        value = value.copy(isPlaying = true, statusNote = null)
        if (value.positionMs >= value.durationMs) seek(0)
        else resumeAudio()
    }

    // While paused, only the latest slider position matters. Some Android decoders
    // acknowledge several seeks before the first start but actually play the first target.
    private fun resumeAudio() {
        if (!value.isPlaying || seeking) return
        val player = media ?: return
        val target = pendingSeek
        if (target == null) {
            startAudio()
            return
        }
        pendingSeek = null
        seeking = true
        attempt { player.seekTo(target.toLong(), MediaPlayer.SEEK_CLOSEST) }
    }

    private fun startAudio() {
        val player = media ?: return
        attempt {
            lastClock = SystemClock.elapsedRealtime()
            player.start()
            player.playbackParams = player.playbackParams.setSpeed(value.speed)
            handler.removeCallbacks(tick)
            handler.post(tick)
        }
    }

    fun pause() {
        playWhenReady = false
        val player = media
        if (player != null && value.isPlaying && !seeking) {
            attempt {
                player.pause()
                advance(player.currentPosition)
            }
        }
        value = value.copy(isPlaying = false)
        handler.removeCallbacks(tick)
        checkpoint()
        abandonFocus()
    }

    fun seekToSegment(index: Int) {
        episode?.track?.starts?.getOrNull(index)?.let { seek(it) }
    }

    fun seekBySeconds(delta: Int) {
        val track = episode?.track ?: return
        seek(track.seek(value.positionMs, delta))
    }

    /** Seeking never fills the gap in the listening record. Coalesce rapid taps while a seek is pending. */
    fun seek(position: Int, save: Boolean = true) {
        val player = media ?: return
        val track = episode?.track ?: return
        if (!value.ready) return
        val target = position.coerceIn(0, track.durationMs)
        handler.removeCallbacks(tick)
        if (target == track.durationMs) {
            value = value.copy(isPlaying = false)
            abandonFocus()
        }
        value = value.copy(positionMs = target, currentSegmentIndex = track.segmentAt(target))
        if (save) {
            dirty = true
            checkpoint()
        }
        pendingSeek = target
        if (!seeking && attempt { if (player.isPlaying) player.pause() }) resumeAudio()
    }

    fun setSpeed(speed: Float) {
        value = value.copy(speed = speed.coerceIn(.75f, 1.25f))
        if (value.isPlaying && !seeking) {
            val player = media ?: return
            attempt { player.playbackParams = player.playbackParams.setSpeed(value.speed) }
        }
    }

    fun setContinuousPlay(enabled: Boolean) {
        value = value.copy(continuousPlay = enabled, repeatSegment = value.repeatSegment && !enabled)
    }

    fun setRepeatSegment(enabled: Boolean) {
        value = value.copy(repeatSegment = enabled, continuousPlay = value.continuousPlay && !enabled)
        if (enabled) seekToSegment(value.currentSegmentIndex)
    }

    private fun checkpoint() {
        val ep = episode ?: return
        if (!dirty) return
        dirty = false
        lastSavedAt = value.positionMs
        onSave(ep, value.positionMs, value.heard)
    }

    private fun abandonFocus() {
        if (focused) manager.abandonAudioFocusRequest(focus)
        focused = false
    }

    private inline fun attempt(action: () -> Unit): Boolean = try {
        action()
        true
    } catch (_: java.io.IOException) {
        unavailable()
        false
    } catch (_: IllegalStateException) {
        unavailable()
        false
    } catch (_: IllegalArgumentException) {
        unavailable()
        false
    }

    private fun unavailable() {
        release()
        value = value.copy(statusNote = "Áudio indisponível. Você ainda pode acompanhar a transcrição.")
    }

    fun release() {
        handler.removeCallbacks(tick)
        checkpoint()
        abandonFocus()
        val player = media
        media = null
        episode = null
        playWhenReady = false
        pendingSeek = null
        seeking = false
        value = value.copy(ready = false, isPlaying = false)
        player?.release()
    }
}
