package br.app.lingo.feature.languages

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoFeedbackBanner
import br.app.lingo.core.LingoTone
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.IOException
import java.security.MessageDigest

object EmbeddedSpeech {
    fun key(text: String): String = MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray(Charsets.UTF_8))
        .take(12)
        .joinToString("") { "%02x".format(it.toInt() and 255) }

    fun path(course: String, text: String): String {
        require(course in setOf("en", "es"))
        return "speech/$course/${key(text)}.m4a"
    }

    fun legacyWavPath(course: String, text: String): String {
        require(course in setOf("en", "es"))
        return "speech/$course/${key(text)}.wav"
    }

    fun openAsset(context: Context, course: String, text: String): AssetFileDescriptor {
        val m4aPath = path(course, text)
        return try {
            context.assets.openFd(m4aPath)
        } catch (m4aError: IOException) {
            try {
                context.assets.openFd(legacyWavPath(course, text))
            } catch (_: IOException) {
                throw m4aError
            }
        }
    }

    fun hasAsset(context: Context, course: String, text: String): Boolean =
        runCatching { openAsset(context, course, text).close(); true }.getOrDefault(false)

    fun player(context: Context, course: String, text: String): MediaPlayer {
        val player = MediaPlayer()
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            openAsset(context, course, text).use {
                player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            return player
        } catch (error: Exception) {
            player.release()
            throw error
        }
    }

    fun filePlayer(file: File): MediaPlayer {
        val player = MediaPlayer()
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            player.setDataSource(file.absolutePath)
            return player
        } catch (error: Exception) {
            player.release()
            throw error
        }
    }
}

@Stable
class AudioPlayerController(
    private val context: Context,
    private val course: String,
    private val text: String,
    val hasBundledAudio: Boolean
) {
    private val main = Handler(Looper.getMainLooper())
    private var disposed = false
    private var tts: TextToSpeech? = null
    private var mediaPlayer: MediaPlayer? = null

    var bundledFailed by mutableStateOf(false)
        private set
    var ttsReady by mutableStateOf(false)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var playbackFailed by mutableStateOf(false)
        private set

    val useBundled: Boolean get() = hasBundledAudio && !bundledFailed
    val canPlay: Boolean get() = useBundled || ttsReady

    fun initTtsIfNeeded(onError: () -> Unit) {
        if (useBundled || tts != null || disposed) return
        var created: TextToSpeech? = null
        created = runCatching {
            TextToSpeech(context) { status ->
                main.post {
                    if (!disposed && status == TextToSpeech.SUCCESS) {
                        val speech = created
                        val voice = runCatching {
                            speech?.voices?.filter {
                                it.locale.language == course &&
                                    !it.isNetworkConnectionRequired &&
                                    TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
                            }?.maxByOrNull { it.quality }
                        }.getOrNull()
                        if (voice != null && speech?.setVoice(voice) == TextToSpeech.SUCCESS) {
                            speech.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                override fun onStart(utteranceId: String?) {
                                    main.post { if (!disposed) isPlaying = true }
                                }

                                override fun onDone(utteranceId: String?) {
                                    main.post { if (!disposed) isPlaying = false }
                                }

                                @Suppress("OVERRIDE_DEPRECATION")
                                override fun onError(utteranceId: String?) {
                                    main.post {
                                        if (!disposed) {
                                            isPlaying = false
                                            playbackFailed = true
                                            onError()
                                        }
                                    }
                                }

                                override fun onError(utteranceId: String?, errorCode: Int) = onError(utteranceId)
                            })
                            tts = speech
                            ttsReady = true
                        }
                    }
                }
            }
        }.getOrNull()
        if (created != null && tts == null) {
            tts = created
        }
    }

    fun play(speed: Float, onFallbackRequired: () -> Unit = {}) {
        stop()
        if (useBundled) {
            try {
                val next = EmbeddedSpeech.player(context, course, text)
                mediaPlayer = next
                next.setOnPreparedListener { prepared ->
                    if (mediaPlayer === prepared && !disposed) {
                        runCatching {
                            prepared.playbackParams = PlaybackParams().allowDefaults().setSpeed(speed)
                            isPlaying = true
                            if (!prepared.isPlaying) prepared.start()
                        }.onFailure {
                            isPlaying = false
                            bundledFailed = true
                            playbackFailed = true
                            onFallbackRequired()
                        }
                    }
                }
                next.setOnCompletionListener {
                    if (mediaPlayer === it && !disposed) isPlaying = false
                }
                next.setOnErrorListener { _, _, _ ->
                    isPlaying = false
                    bundledFailed = true
                    playbackFailed = true
                    onFallbackRequired()
                    true
                }
                next.prepareAsync()
            } catch (_: Exception) {
                isPlaying = false
                bundledFailed = true
                playbackFailed = true
                onFallbackRequired()
            }
        } else {
            val result = runCatching {
                if (!ttsReady) return@runCatching null
                tts?.let {
                    it.setSpeechRate(speed)
                    it.speak(text, TextToSpeech.QUEUE_FLUSH, null, "lingo-phrase")
                }
            }.getOrNull()
            if (result != TextToSpeech.SUCCESS) {
                isPlaying = false
                playbackFailed = true
                onFallbackRequired()
            }
        }
    }

    fun playFile(file: File, speed: Float = 1f, onError: () -> Unit = {}) {
        stop()
        if (!file.exists() || file.length() <= 44L) {
            onError()
            return
        }
        try {
            val next = EmbeddedSpeech.filePlayer(file)
            mediaPlayer = next
            next.setOnPreparedListener { prepared ->
                if (mediaPlayer === prepared && !disposed) {
                    runCatching {
                        prepared.playbackParams = PlaybackParams().allowDefaults().setSpeed(speed)
                        isPlaying = true
                        if (!prepared.isPlaying) prepared.start()
                    }.onFailure {
                        isPlaying = false
                        onError()
                    }
                }
            }
            next.setOnCompletionListener {
                if (mediaPlayer === it && !disposed) isPlaying = false
            }
            next.setOnErrorListener { _, _, _ ->
                isPlaying = false
                onError()
                true
            }
            next.prepareAsync()
        } catch (_: Exception) {
            isPlaying = false
            onError()
        }
    }

    fun stop() {
        isPlaying = false
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        if (ttsReady) {
            runCatching { tts?.stop() }
        }
    }

    fun dispose() {
        disposed = true
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        ttsReady = false
    }
}

@Composable
fun rememberAudioPlayerController(
    course: String,
    text: String,
    onFallbackRequired: () -> Unit = {}
): AudioPlayerController {
    val context = LocalContext.current.applicationContext
    val hasBundled = remember(context, course, text) {
        EmbeddedSpeech.hasAsset(context, course, text)
    }
    val controller = remember(context, course, text, hasBundled) {
        AudioPlayerController(context, course, text, hasBundled)
    }
    DisposableEffect(controller, controller.useBundled) {
        if (!controller.useBundled) {
            controller.initTtsIfNeeded(onFallbackRequired)
        }
        onDispose { }
    }
    DisposableEffect(controller) {
        onDispose { controller.dispose() }
    }
    return controller
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeechControls(course: String, text: String) {
    var showScript by rememberSaveable(course, text) { mutableStateOf(false) }
    val controller = rememberAudioPlayerController(course, text) {
        showScript = true
    }

    LingoCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        if (controller.canPlay) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { controller.play(1f) { showScript = true } },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Ouvir frase", Modifier.padding(start = 4.dp))
                }
                OutlinedButton(
                    onClick = { controller.play(0.75f) { showScript = true } },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Ouvir devagar") }
            }
            if (controller.isPlaying) {
                LingoFeedbackBanner("Reproduzindo áudio", tone = LingoTone.Info)
            }
            TextButton(onClick = { showScript = !showScript }) {
                Text(if (showScript) "Ocultar texto" else "Mostrar texto")
            }
        }
        if (!controller.canPlay || showScript) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (controller.canPlay) "Transcrição" else "Atividade de leitura · áudio indisponível",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(text, style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}
