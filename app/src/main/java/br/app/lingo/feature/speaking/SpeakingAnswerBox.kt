package br.app.lingo.feature.speaking

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import br.app.lingo.core.LingoAction
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoTokens
import kotlinx.coroutines.launch
import java.io.File

/**
 * Reusable Speaking Engine 2.0 oral-input panel for exercises, Lingo Adventures, and Image Flashcards.
 * Supports on-demand RECORD_AUDIO permission, local recording, own-voice playback, optional offline
 * Vosk transcription with honest low-confidence handling, and instant switch back to written input.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeakingAnswerPanel(
    courseId: String,
    activityKey: String,
    referenceHint: String? = null,
    onTranscriptReady: (String) -> Unit,
    onSwitchToText: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val colors = LingoTokens.colors

    val recorder = remember { VoiceRecorder(context) }
    val asr = remember { LocalSafOfflineAsrEngine(context) }
    val recState by recorder.state.collectAsState()
    val isPlaying by recorder.isPlaying.collectAsState()
    val amplitude by recorder.amplitude.collectAsState()
    val durationMs by recorder.durationMs.collectAsState()
    val recorderError by recorder.lastError.collectAsState()

    var recordedFile by remember(activityKey) { mutableStateOf<File?>(null) }
    var transcribing by remember(activityKey) { mutableStateOf(false) }
    var asrResult by remember(activityKey) { mutableStateOf<AsrResult?>(null) }
    var asrError by remember(activityKey) { mutableStateOf<String?>(null) }
    var permissionDenied by remember { mutableStateOf(false) }
    var asrState by remember(courseId) { mutableStateOf(asr.stateFor(courseId)) }

    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = asr.importModelZip(courseId, uri)
                asrState = asr.stateFor(courseId)
                asrError = res.exceptionOrNull()?.message
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            permissionDenied = false
            asrResult = null
            asrError = null
            recordedFile = recorder.startRecording(activityKey)
        } else {
            permissionDenied = true
        }
    }

    LaunchedEffect(activityKey) {
        recorder.finishAttempt(keepRecordings = false)
        recordedFile = null
        asrResult = null
        asrError = null
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                recorder.stopRecording()
                recorder.stopPlayback()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            recorder.finishAttempt(keepRecordings = false)
            asr.releaseCachedModels()
        }
    }

    // Automatically transcribe once recording finishes and a local Vosk model is installed
    LaunchedEffect(recState, recordedFile) {
        val file = recordedFile
        if (recState == VoiceRecorder.State.Idle && file != null && file.exists() &&
            file.length() > WavAudioFormat.HEADER_SIZE_BYTES && asrResult == null && !transcribing
        ) {
            val currentState = asr.stateFor(courseId)
            asrState = currentState
            if (currentState is AsrState.Ready) {
                transcribing = true
                asrError = null
                val result = asr.transcribeWav(courseId, file)
                transcribing = false
                result.onSuccess { res ->
                    asrResult = res
                    if (res.transcript.isNotBlank()) {
                        onTranscriptReady(res.transcript)
                    }
                }.onFailure { err ->
                    asrError = err.message ?: "Não foi possível transcrever offline."
                }
            }
        }
    }

    LingoCard(
        modifier = modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Resposta falada · offline",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        when (asrState) {
                            is AsrState.Ready -> "Modelo local ativo (${courseId.uppercase()}). Fale e confira o texto antes de enviar."
                            is AsrState.NoModel -> "Grave e ouça sua voz. Para transcrição automática, importe um modelo Vosk via SAF ou digite."
                            else -> "Gravação e reprodução locais ativas. Alterne para teclado quando preferir."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = onSwitchToText,
                    label = { Text("Escrever") }
                )
            }

            if (recState == VoiceRecorder.State.Recording) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(amplitude.coerceIn(0.06f, 1f))
                                .height(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.grass)
                        )
                    }
                    Text(
                        "Gravando… ${"%.1f".format(durationMs / 1000f)} s",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.grass
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LingoAction(
                    text = when (recState) {
                        VoiceRecorder.State.Recording -> "Parar gravação"
                        VoiceRecorder.State.Stopping -> "Finalizando…"
                        VoiceRecorder.State.Idle -> if (recordedFile == null) "Gravar voz" else "Gravar novamente"
                    },
                    onClick = {
                        if (recState == VoiceRecorder.State.Recording) {
                            recorder.stopRecording()
                        } else if (recState == VoiceRecorder.State.Idle) {
                            if (recorder.hasRecordPermission()) {
                                asrResult = null
                                asrError = null
                                recordedFile = recorder.startRecording(activityKey)
                            } else {
                                permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    enabled = recState != VoiceRecorder.State.Stopping && !transcribing
                )

                val file = recordedFile
                if (file != null && recState == VoiceRecorder.State.Idle && file.exists() &&
                    file.length() > WavAudioFormat.HEADER_SIZE_BYTES
                ) {
                    OutlinedButton(
                        onClick = {
                            if (isPlaying) recorder.stopPlayback()
                            else recorder.playRecording(file)
                        }
                    ) {
                        Text(if (isPlaying) "Parar áudio" else "Ouvir gravação")
                    }
                }

                if (asrState is AsrState.NoModel) {
                    OutlinedButton(onClick = { modelPicker.launch(arrayOf("application/zip", "*/*")) }) {
                        Text("Importar modelo (SAF)")
                    }
                }
            }

            if (transcribing) {
                Text(
                    "Transcrevendo localmente (offline)…",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.info
                )
            }

            if (permissionDenied) {
                Text(
                    "Permissão de microfone negada. Você pode concedê-la depois ou responder por escrito sem perda de progresso.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.warning
                )
            }

            val err = recorderError ?: asrError
            if (!err.isNullOrBlank()) {
                Text(
                    err,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.warning
                )
            }

            asrResult?.let { res ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            if (res.transcript.isBlank()) "Transcrição vazia" else "Transcrição: “${res.transcript}”",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${res.confidence.labelPt} · ${res.latencyMs} ms · comparação textual (não é nota de pronúncia)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        res.lowConfidenceWarning?.let { warn ->
                            Text(
                                warn,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.warning
                            )
                        }
                        if (!referenceHint.isNullOrBlank() && res.transcript.isNotBlank()) {
                            val cmp = TextComparison.compare(referenceHint, res.transcript)
                            Text(
                                "Palavras reconhecidas: ${cmp.recognizedCount} · diferentes: ${cmp.differentCount} · omitidas: ${cmp.omittedCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
