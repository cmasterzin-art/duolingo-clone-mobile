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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.lipOf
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
                context.assets.openFd("reader/$course/${key(text)}.m4a")
            } catch (_: IOException) {
                try {
                    context.assets.openFd(legacyWavPath(course, text))
                } catch (_: IOException) {
                    throw m4aError
                }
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
        if (disposed) return
        stop()
        if (useBundled) {
            fun fallback() {
                releasePlayer()
                bundledFailed = true
                onFallbackRequired()
            }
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
                            fallback()
                        }
                    }
                }
                next.setOnCompletionListener { if (mediaPlayer === it) releasePlayer() }
                next.setOnErrorListener { failed, _, _ ->
                    if (mediaPlayer === failed) fallback()
                    true
                }
                next.prepareAsync()
            } catch (_: Exception) {
                fallback()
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
                onFallbackRequired()
            }
        }
    }

    private fun releasePlayer() {
        val player = mediaPlayer
        mediaPlayer = null
        isPlaying = false
        runCatching { player?.release() }
    }

    fun stop() {
        releasePlayer()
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

@Composable
fun SpeechControls(course: String, text: String, transcript: (@Composable () -> Unit)? = null) {
    var showScript by rememberSaveable(course, text) { mutableStateOf(false) }
    val controller = rememberAudioPlayerController(course, text) {
        showScript = true
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (controller.canPlay) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SoundButton(
                    size = 104.dp,
                    slow = false,
                    playing = controller.isPlaying,
                    description = "Ouvir frase"
                ) { controller.play(1f) { showScript = true } }
                SoundButton(
                    size = 68.dp,
                    slow = true,
                    playing = false,
                    description = "Ouvir devagar"
                ) { controller.play(0.75f) { showScript = true } }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { showScript = !showScript }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text(if (showScript) "Ocultar texto" else "Mostrar texto", fontWeight = FontWeight.Bold)
                }
            }
        }
        if (!controller.canPlay || showScript) {
            LingoCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                Text(
                    if (controller.canPlay) "Transcrição" else "Áudio indisponível neste aparelho: leia a frase",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (transcript == null) Text(text, style = MaterialTheme.typography.titleLarge) else transcript()
            }
        }
    }
}

/** Chunky blue speaker button; the slow variant adds a small "0,75×" tag. */
@Composable
private fun SoundButton(
    size: Dp,
    slow: Boolean,
    playing: Boolean,
    description: String,
    onClick: () -> Unit
) {
    val tokens = LingoTokens.colors
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val depth = 5.dp
    val travel by animateDpAsState(if (pressed) depth else 0.dp, tween(70), label = "sound travel")
    val pulse by animateFloatAsState(if (playing) 1.06f else 1f, tween(180), label = "sound pulse")
    val shape = RoundedCornerShape(if (slow) 16.dp else 22.dp)
    val face = tokens.sky
    Box(
        Modifier
            .size(size, size + depth)
            .graphicsLayer { scaleX = pulse; scaleY = pulse }
            .clip(shape)
            .clickable(interactionSource = interactions, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
    ) {
        Box(Modifier.align(Alignment.BottomCenter).size(size).background(lipOf(face), shape))
        Box(
            Modifier.size(size).offset { IntOffset(0, travel.roundToPx()) }.background(face, shape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(size * 0.5f)) {
                scale(this.size.width / 24f, this.size.height / 24f, Offset.Zero) {
                    drawPath(Path().apply {
                        moveTo(3f, 9f); lineTo(7f, 9f); lineTo(12f, 4.5f); lineTo(12f, 19.5f); lineTo(7f, 15f); lineTo(3f, 15f); close()
                    }, Color.White)
                    val wave = Stroke(2.2f, cap = StrokeCap.Round)
                    drawArc(Color.White, -50f, 100f, false, Offset(10f, 8f), Size(8f, 8f), style = wave)
                    if (!slow) drawArc(Color.White, -55f, 110f, false, Offset(9f, 4.5f), Size(14f, 15f), style = wave)
                }
            }
            if (slow) {
                Text(
                    "0,75×",
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}
