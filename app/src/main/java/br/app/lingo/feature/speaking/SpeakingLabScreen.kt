package br.app.lingo.feature.speaking

import android.Manifest
import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoAction
import br.app.lingo.core.LingoBadge
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoFeedbackBanner
import br.app.lingo.core.LingoTone
import br.app.lingo.core.PuppyPose
import br.app.lingo.domain.learning.SpeakingActivity
import br.app.lingo.domain.learning.speakingActivities
import br.app.lingo.feature.languages.LearningIntro
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.languages.rememberAudioPlayerController
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeakingLabScreen(
    db: SQLiteDatabase,
    initialActivityId: String? = null,
    courseId: String? = null,
    asrEngine: OfflineAsrEngine? = null,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current.applicationContext
    val store = remember(db) { LearningStore(db) }
    val resolvedCourse = remember(initialActivityId, courseId) {
        speakingActivities.firstOrNull { it.id == initialActivityId }?.courseId
            ?: courseId
            ?: store.selectedCourse()
    }
    val activities = remember(resolvedCourse) {
        speakingActivities.filter { it.courseId == resolvedCourse }
    }
    val initialIndex = remember(activities, initialActivityId) {
        val found = activities.indexOfFirst { it.id == initialActivityId }
        if (found >= 0) found else 0
    }

    var currentIndex by rememberSaveable(resolvedCourse, initialActivityId) {
        mutableIntStateOf(initialIndex)
    }
    val activity: SpeakingActivity? = activities.getOrNull(currentIndex)

    var keepRecordings by remember { mutableStateOf(SpeakingPreferences.keepRecordings(db)) }
    val recorder = remember(context) { VoiceRecorder(context) }
    val engine = remember(context, asrEngine) { asrEngine ?: LocalSafOfflineAsrEngine(context) }
    val scope = rememberCoroutineScope()

    val isRecording by recorder.isRecording.collectAsState()
    val isPlayingOwn by recorder.isPlaying.collectAsState()
    val amplitude by recorder.amplitude.collectAsState()
    val durationMs by recorder.durationMs.collectAsState()
    val recorderError by recorder.lastError.collectAsState()

    var recordedFilePath by rememberSaveable(activity?.id) { mutableStateOf<String?>(null) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var manualDraft by rememberSaveable(activity?.id) { mutableStateOf("") }
    var asrTranscript by rememberSaveable(activity?.id) { mutableStateOf<String?>(null) }
    var asrStatusNote by rememberSaveable(activity?.id) { mutableStateOf<String?>(null) }
    var asrBusy by remember { mutableStateOf(false) }
    var asrRevision by remember { mutableIntStateOf(0) }

    LaunchedEffect(context, db) {
        SpeakingRecordingStorage.cleanupTempRecordings(context, db)
    }

    DisposableEffect(recorder, context, db) {
        onDispose {
            recorder.release()
            SpeakingRecordingStorage.cleanupTempRecordings(context, db)
        }
    }

    fun startVoiceCapture(target: SpeakingActivity) {
        val prevPath = recordedFilePath
        if (!keepRecordings && prevPath != null) {
            SpeakingRecordingStorage.deleteFileQuietly(File(prevPath))
        }
        asrTranscript = null
        asrStatusNote = null
        val file = recorder.startRecording(target.id)
        recordedFilePath = file?.absolutePath
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionDenied = !granted
        if (granted && activity != null) {
            startVoiceCapture(activity)
        }
    }

    val asrZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && activity != null) {
            val result = engine.importModelZip(activity.courseId, uri)
            asrStatusNote = result.fold(
                onSuccess = { "Modelo local '${it.modelName}' importado com sucesso." },
                onFailure = { it.message ?: "Falha ao importar o modelo local." }
            )
            asrRevision++
        }
    }

    fun advanceToNext(markCompleted: Boolean) {
        recorder.stopRecording()
        recorder.stopPlayback()
        if (!keepRecordings) {
            SpeakingRecordingStorage.deleteFileQuietly(recordedFilePath?.let(::File))
            recordedFilePath = null
        }
        if (markCompleted && activity != null) {
            store.recordImmersion(activity.id, activity.courseId, "speaking", 1)
        }
        if (activities.isNotEmpty()) {
            currentIndex = (currentIndex + 1) % activities.size
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                onClick = {
                    recorder.release()
                    onBack()
                }
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Voltar", modifier = Modifier.padding(start = 6.dp))
            }
            LearningIntro(
                title = "Laboratório de Fala",
                subtitle = "Ouça a referência e compare com a sua voz.",
                pose = PuppyPose.ENCOURAGE
            )
        }

        if (activity == null) {
            item {
                LingoFeedbackBanner("Nenhuma atividade de fala disponível para este idioma.")
            }
            return@LazyColumn
        }

        item(key = "header-${activity.id}") {
            LingoBadge("Atividade ${currentIndex + 1} de ${activities.size}", tone = LingoTone.Info)
            Spacer(Modifier.height(8.dp))
            Text(
                activity.title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(4.dp))
            Text(activity.unit, style = MaterialTheme.typography.labelLarge)
        }

        item(key = "reference-${activity.id}") {
            val referenceController = rememberAudioPlayerController(activity.courseId, activity.target)
            val scheme = MaterialTheme.colorScheme
            LingoCard(containerColor = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Frase de referência", style = MaterialTheme.typography.labelLarge)
                    Text(activity.target, style = MaterialTheme.typography.titleLarge)
                    Text(activity.portuguese, style = MaterialTheme.typography.bodyMedium)
                    HorizontalDivider()
                    Text("Dica de pronúncia: ${activity.tip}", style = MaterialTheme.typography.bodyMedium)
                    if (activity.contrastHint.isNotBlank()) {
                        Text(
                            "Contraste sugerido: ${activity.contrastHint}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (referenceController.canPlay) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { referenceController.play(1f) }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("Ouvir referência (1.0x)", modifier = Modifier.padding(start = 4.dp))
                            }
                            OutlinedButton(onClick = { referenceController.play(0.75f) }) {
                                Text("Ouvir devagar (0.75x)")
                            }
                        }
                    } else {
                        Text(
                            "Áudio indisponível neste aparelho · use a leitura acima como referência.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        item(key = "recorder-${activity.id}") {
            val recordedFile = recordedFilePath?.let(::File)?.takeIf {
                it.exists() && it.length() > WavAudioFormat.HEADER_SIZE_BYTES
            }
            LingoCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Sua voz (100% offline)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "O áudio fica apenas no aparelho e é apagado ao sair, salvo se você ativar a opção de manter gravações.",
                        style = MaterialTheme.typography.bodySmall
                    )

                    if (permissionDenied) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "Sem permissão de microfone",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Você pode praticar ouvindo a referência em voz alta e avançar normalmente, ou conceder o acesso ao microfone quando preferir.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    if (isRecording) {
                        Text(
                            "Gravação em andamento",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                        LinearProgressIndicator(
                            progress = { amplitude.coerceIn(0.05f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp)
                        )
                        Text(
                            String.format(
                                Locale.ROOT,
                                "Gravando... %.1fs",
                                durationMs / 1000.0
                            ),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    if (!isRecording) {
                        LingoAction(
                            text = if (recordedFile == null) "Gravar voz" else "Gravar novamente",
                            onClick = {
                                if (recorder.hasRecordPermission()) {
                                    permissionDenied = false
                                    startVoiceCapture(activity)
                                } else {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        )
                    } else {
                        LingoAction(
                            text = "Parar gravação",
                            onClick = {
                                val finished = recorder.stopRecording()
                                recordedFilePath = finished?.absolutePath
                            }
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (recordedFile != null && !isRecording) {
                            OutlinedButton(onClick = { recorder.playRecording(recordedFile, 1f) }) {
                                Text(if (isPlayingOwn) "Reproduzindo..." else "Ouvir minha voz")
                            }
                            OutlinedButton(onClick = { recorder.playRecording(recordedFile, 0.75f) }) {
                                Text("Minha voz (0.75x)")
                            }
                        }
                    }

                    recorderError?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Manter gravações localmente", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Desativado por padrão por privacidade",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = keepRecordings,
                            onCheckedChange = { enabled ->
                                keepRecordings = enabled
                                SpeakingPreferences.setKeepRecordings(db, enabled)
                                if (!enabled) {
                                    SpeakingRecordingStorage.cleanupTempRecordings(context, keepRecordings = false)
                                }
                            }
                        )
                    }
                }
            }
        }

        item(key = "compare-${activity.id}") {
            val asrState = remember(activity.courseId, asrRevision) {
                engine.stateFor(activity.courseId)
            }
            val recordedFile = recordedFilePath?.let(::File)?.takeIf {
                it.exists() && it.length() > WavAudioFormat.HEADER_SIZE_BYTES
            }
            val activeTranscript = manualDraft.ifBlank { asrTranscript.orEmpty() }
            val comparison = remember(activity.target, activeTranscript) {
                if (activeTranscript.isBlank()) null
                else TextComparison.compare(activity.target, activeTranscript)
            }

            LingoCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Comparação lado a lado", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text("Referência", style = MaterialTheme.typography.labelLarge)
                                Text(activity.target, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text("Sua tentativa", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    when {
                                        manualDraft.isNotBlank() -> manualDraft
                                        !asrTranscript.isNullOrBlank() -> asrTranscript!!
                                        recordedFile != null -> "Áudio gravado pronto para comparar ouvindo."
                                        else -> "Grave sua voz ou digite o que você pronunciou para comparar palavra por palavra."
                                    },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = manualDraft,
                        onValueChange = { manualDraft = it },
                        label = { Text("Texto para conferir palavras (opcional)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (comparison != null) {
                        Text(
                            "Reconhecidas: ${comparison.recognizedCount} · Omitidas: ${comparison.omittedCount} · Diferentes: ${comparison.differentCount} · Extras: ${comparison.extraCount}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            comparison.matches.forEach { item ->
                                val (bg, label) = when (item.status) {
                                    WordStatus.RECOGNIZED ->
                                        MaterialTheme.colorScheme.primaryContainer to item.word
                                    WordStatus.OMITTED ->
                                        MaterialTheme.colorScheme.secondaryContainer to "Omitida: ${item.word}"
                                    WordStatus.DIFFERENT ->
                                        MaterialTheme.colorScheme.errorContainer to "${item.word} → ${item.spokenWord.orEmpty()}"
                                    WordStatus.EXTRA ->
                                        MaterialTheme.colorScheme.tertiaryContainer to "Extra: ${item.word}"
                                }
                                Surface(color = bg, shape = MaterialTheme.shapes.small) {
                                    Text(
                                        label,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider()
                    Text(engine.label, style = MaterialTheme.typography.labelLarge)
                    when (asrState) {
                        is AsrState.Unavailable -> {
                            Text(
                                "Motor de reconhecimento offline não incluído neste APK para manter o app leve e 100% offline. O Laboratório de Fala continua completo com gravação, reprodução e comparação.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        is AsrState.NoModel -> {
                            Text(
                                "Nenhum modelo local importado para '${activity.courseId}'. Você pode importar um arquivo ZIP de modelo offline do dispositivo.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            OutlinedButton(onClick = { asrZipLauncher.launch(arrayOf("application/zip", "application/octet-stream")) }) {
                                Text("Importar modelo local (ZIP)")
                            }
                        }
                        is AsrState.Ready -> {
                            Text(
                                "Modelo local ativo: ${asrState.model.modelName}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    enabled = recordedFile != null && !asrBusy && !isRecording,
                                    onClick = {
                                        val file = recordedFile ?: return@OutlinedButton
                                        asrBusy = true
                                        scope.launch {
                                            val result = engine.transcribeWav(activity.courseId, file)
                                            asrBusy = false
                                            result.onSuccess {
                                                asrTranscript = it.transcript
                                                asrStatusNote = "Transcrição local concluída em ${it.latencyMs} ms."
                                            }.onFailure {
                                                asrStatusNote = it.message ?: "Falha na transcrição local."
                                            }
                                        }
                                    }
                                ) {
                                    Text(if (asrBusy) "Transcrevendo..." else "Verificar com modelo local")
                                }
                                TextButton(onClick = {
                                    engine.removeModel(activity.courseId)
                                    asrStatusNote = "Modelo local removido."
                                    asrRevision++
                                }) {
                                    Text("Remover modelo")
                                }
                            }
                        }
                        is AsrState.Failed -> {
                            Text(asrState.reason, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    asrStatusNote?.let { note ->
                        Text(note, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item(key = "nav-${activity.id}") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    enabled = currentIndex > 0,
                    onClick = {
                        recorder.stopRecording()
                        recorder.stopPlayback()
                        if (!keepRecordings) {
                            SpeakingRecordingStorage.deleteFileQuietly(recordedFilePath?.let(::File))
                            recordedFilePath = null
                        }
                        currentIndex--
                    }
                ) {
                    Text("Anterior")
                }
                LingoAction(
                    text = if (currentIndex + 1 < activities.size) "Concluir e avançar" else "Concluir e reiniciar",
                    onClick = { advanceToNext(markCompleted = true) }
                )
            }
        }
    }
}
