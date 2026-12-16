package br.app.lingo.core

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Short answer cues synthesized on the device: nothing is downloaded or bundled.
 * Playback runs on one background thread and follows the media volume.
 */
object LingoSounds {
    enum class Cue { Correct, Wrong, Complete }

    private const val RATE = 44_100
    private val cache = ConcurrentHashMap<Cue, ShortArray>()
    private val player = Executors.newSingleThreadExecutor { Thread(it, "lingo-sounds").apply { isDaemon = true } }

    fun play(cue: Cue) {
        player.execute {
            runCatching {
                val pcm = cache.getOrPut(cue) { synthesize(cue) }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
                try {
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    Thread.sleep(pcm.size * 1000L / RATE + 60)
                } finally {
                    track.release()
                }
            }
        }
    }

    private data class Note(val hz: Double, val ms: Int, val overtone: Double = 0.18, val decay: Double = 7.0)

    private fun synthesize(cue: Cue): ShortArray {
        val notes = when (cue) {
            Cue.Correct -> listOf(Note(1046.5, 85), Note(1568.0, 190))
            Cue.Wrong -> listOf(Note(311.1, 120, overtone = 0.35, decay = 5.0), Note(233.1, 210, overtone = 0.35, decay = 4.0))
            Cue.Complete -> listOf(Note(784.0, 95), Note(1046.5, 95), Note(1318.5, 95), Note(1568.0, 120), Note(2093.0, 340))
        }
        val volume = if (cue == Cue.Wrong) 0.30 else 0.26
        val out = ShortArray(notes.sumOf { RATE * it.ms / 1000 })
        var offset = 0
        notes.forEach { note ->
            val count = RATE * note.ms / 1000
            for (i in 0 until count) {
                val t = i.toDouble() / RATE
                val attack = (i / (RATE * 0.004)).coerceAtMost(1.0)
                val envelope = attack * exp(-note.decay * t / (note.ms / 1000.0))
                val wave = sin(2 * PI * note.hz * t) + note.overtone * sin(2 * PI * note.hz * 2 * t)
                out[offset++] = (wave * envelope * volume * Short.MAX_VALUE).toInt().coerceIn(-32_000, 32_000).toShort()
            }
        }
        return out
    }
}

/** Short vibration tick tied to an answer; uses the system haptic setting, no permission needed. */
fun View.answerHaptic(correct: Boolean) {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        if (correct) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.REJECT
    } else {
        if (correct) HapticFeedbackConstants.KEYBOARD_TAP else HapticFeedbackConstants.LONG_PRESS
    }
    performHapticFeedback(constant)
}
