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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import br.app.lingo.core.dbQuery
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    val resolvedCourse = dbQuery(store, initialActivityId, courseId) {
        speakingActivities.firstOrNull { it.id == initialActivityId }?.courseId
            ?: courseId
            ?: store.selectedCourse()
    } ?: return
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

    val initialRetention = dbQuery(db) { SpeakingPreferences.keepRecordings(db) } ?: return
    var keepRecordings by remember(db) { mutableStateOf(initialRetention) }
    val recorder = remember(context) { VoiceRecorder(context) }
    val engine = remember(context, asrEngine) { asrEngine ?: LocalSafOfflineAsrEngine(context) }
    val scope = rememberCoroutineScope()

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val recordingState by recorder.state.collectAsState()
    val isRecording = recordingState == VoiceRecorder.State.Recording
    val idle = recordingState == VoiceRecorder.State.Idle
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

    var advanced by rememberSaveable { mutableStateOf(false) }
    var advancing by remember { mutableStateOf(false) }
    var shadowingMode by rememberSaveable { mutableStateOf(false) }
    var activeShadowChunk by rememberSaveable(activity?.id) { mutableIntStateOf(0) }
    val path = recordedFilePath
    val recordedFile = if (idle && path != null) remember(path) {
        File(path).takeIf { it.isFile && it.length() > WavAudioFormat.HEADER_SIZE_BYTES }
    } else null

    LaunchedEffect(context, db, keepRecordings) {
        if (!keepRecordings) withContext(Dispatchers.IO) {
            SpeakingRecordingStorage.cleanupTempRecordings(context, db)
        }
    }

    DisposableEffect(recorder, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                recorder.stopRecording()
                recorder.stopPlayback()
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            recorder.finishAttempt(keepRecordings)
        }
    }

    fun startVoiceCapture(target: SpeakingActivity) {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) ||
            recorder.state.value != VoiceRecorder.State.Idle || asrBusy || advancing
        ) return
        recorder.finishAttempt(keepRecordings)
        asrTranscript = null
        asrStatusNote = null
        recordedFilePath = recorder.startRecording(target.id)?.absolutePath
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
            asrBusy = true
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) { engine.importModelZip(activity.courseId, uri) }
                    asrStatusNote = result.fold(
                        onSuccess = { "Modelo local '${it.modelName}' importado com sucesso." },
                        onFailure = { it.message ?: "Falha ao importar o modelo local." }
                    )
                    asrRevision++
                } finally {
                    asrBusy = false
                }
            }
        }
    }

    fun changeActivity(nextIndex: Int, markCompleted: Boolean) {
        if (advancing || asrBusy || activity == null) return
        advancing = true
        recorder.finishAttempt(keepRecordings)
        recordedFilePath = null
        scope.launch {
            try {
                if (markCompleted) withContext(Dispatchers.IO) {
                    store.recordImmersion(activity.id, activity.courseId, "speaking", 1)
                }
                currentIndex = nextIndex
            } finally {
                advancing = false
            }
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
                    recorder.finishAttempt(keepRecordings)
                    onBack()
                }
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Voltar", modifier = Modifier.padding(start = 6.dp))
            }
            LearningIntro(
                title = if (shadowingMode) "Shadowing Studio" else "Laboratório de Fala",
                subtitle = if (shadowingMode)
                    "Ouça o trecho em ritmo confortável, repita em voz alta e compare sua gravação sem notas artificiais."
                else
                    "Ouça a referência e compare com a sua voz.",
                pose = PuppyPose.ENCOURAGE
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !shadowingMode,
                    onClick = { shadowingMode = false },
                    label = { Text("Fala livre") }
                )
                FilterChip(
                    selected = shadowingMode,
                    onClick = { shadowingMode = true },
                    label = { Text("Shadowing Studio") }
                )
            }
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
            val chunks = remember(activity.id) {
                activity.target.split(Regex("(?<=[,.!?])\\s+")).filter { it.isNotBlank() }.ifEmpty { listOf(activity.target) }
            }
            val safeChunkIdx = activeShadowChunk.coerceIn(0, chunks.lastIndex)
            val playbackTarget = if (shadowingMode) chunks[safeChunkIdx] else activity.target
            val referenceController = rememberAudioPlayerController(activity.courseId, playbackTarget)
            val scheme = MaterialTheme.colorScheme
            LingoCard(containerColor = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        if (shadowingMode) "Fluxo Shadowing: 1. Ouça · 2. Acompanhe · 3. Repita · 4. Compare"
                        else "Frase de referência",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(activity.target, style = MaterialTheme.typography.titleLarge)
                    Text(activity.portuguese, style = MaterialTheme.typography.bodyMedium)
                    if (shadowingMode && chunks.size > 1) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            chunks.forEachIndexed { idx, chunk ->
                                FilterChip(
                                    selected = idx == safeChunkIdx,
                                    onClick = { activeShadowChunk = idx },
                                    label = { Text("Trecho ${idx + 1}: $chunk") }
                                )
                            }
                        }
                    }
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
                                Text(
                                    if (shadowingMode) "Repetir trecho (1.0x)" else "Ouvir referência (1.0x)",
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                            OutlinedButton(onClick = { referenceController.play(0.75f) }) {
                                Text(if (shadowingMode) "Trecho lento (0.75x)" else "Ouvir devagar (0.75x)")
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

                    if (idle) {
                        LingoAction(
                            enabled = !asrBusy && !advancing,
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
                    } else if (isRecording) {
                        LingoAction(text = "Parar gravação", onClick = { recorder.stopRecording() })
                    } else {
                        Text("Finalizando gravação…")
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (recordedFile != null) {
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
                            }
                        )
                    }
                }
            }
        }

        item(key = "compare-${activity.id}") {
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
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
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
                    TextButton(onClick = { advanced = !advanced }) {
                        Text("Central de modelos offline (EN / ES)")
                        Icon(
                            if (advanced) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (advanced) "Recolher" else "Expandir"
                        )
                    }
                    if (advanced) {
                        val asrState = dbQuery(engine, activity.courseId, asrRevision) {
                            engine.stateFor(activity.courseId)
                        }
                        val enInstalled = dbQuery(engine, "en", asrRevision) { engine.installedModel("en") }
                        val esInstalled = dbQuery(engine, "es", asrRevision) { engine.installedModel("es") }
                        val freeMb = remember(asrRevision) { engine.availableSpaceBytes() / (1024L * 1024L) }

                        Text(engine.label, style = MaterialTheme.typography.labelLarge)
                        Text(
                            "Status local: Inglês (${if (enInstalled != null) "${enInstalled.sizeBytes / (1024 * 1024)} MB" else "não instalado"}) · " +
                                "Espanhol (${if (esInstalled != null) "${esInstalled.sizeBytes / (1024 * 1024)} MB" else "não instalado"}) · " +
                                "Espaço livre: ${freeMb} MB (necessário ~70 MB/idioma).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Modelos oficiais compatíveis (Apache-2.0, alphacephei.com/vosk/models): " +
                                "vosk-model-small-en-us-0.15.zip (EN) e vosk-model-small-es-0.42.zip (ES). " +
                                "A importação valida a estrutura antes de substituir qualquer modelo existente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (asrBusy) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        when (asrState) {
                            null -> Text("Verificando modelo…")
                            is AsrState.Unavailable -> {
                                Text(
                                    "Motor de reconhecimento offline indisponível neste dispositivo. O Laboratório de Fala continua completo com gravação, reprodução e comparação textual.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            is AsrState.NoModel -> {
                                Text(
                                    "Nenhum modelo local importado para '${activity.courseId.uppercase()}'. Importe o arquivo ZIP oficial via seletor de arquivos (SAF) para ativar transcrição 100% offline.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                OutlinedButton(enabled = !asrBusy, onClick = { asrZipLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }) {
                                    Text("Importar modelo ${activity.courseId.uppercase()} (SAF)")
                                }
                            }
                            is AsrState.Ready -> {
                                Text(
                                    "Modelo ativo (${activity.courseId.uppercase()}): ${asrState.model.modelName} (${asrState.model.sizeBytes / (1024 * 1024)} MB)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        enabled = recordedFile != null && !asrBusy && !advancing,
                                        onClick = {
                                            val file = recordedFile ?: return@OutlinedButton
                                            asrBusy = true
                                            scope.launch {
                                                val result = engine.transcribeWav(activity.courseId, file)
                                                asrBusy = false
                                                result.onSuccess {
                                                    asrTranscript = it.transcript
                                                    if (it.transcript.isNotBlank() && manualDraft.isBlank()) {
                                                        manualDraft = it.transcript
                                                    }
                                                    val warn = it.lowConfidenceWarning?.let { w -> " $w" }.orEmpty()
                                                    asrStatusNote = "Transcrição offline (${it.latencyMs} ms · ${it.confidence.labelPt}).$warn"
                                                }.onFailure {
                                                    asrStatusNote = it.message ?: "Falha na transcrição local."
                                                }
                                            }
                                        }
                                    ) {
                                        Text(if (asrBusy) "Transcrevendo..." else "Testar reconhecimento")
                                    }
                                    OutlinedButton(enabled = !asrBusy, onClick = { asrZipLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }) {
                                        Text("Substituir modelo")
                                    }
                                    TextButton(enabled = !asrBusy, onClick = {
                                        asrBusy = true
                                        scope.launch {
                                            try {
                                                withContext(Dispatchers.IO) { engine.removeModel(activity.courseId) }
                                                asrStatusNote = "Modelo local removido com segurança."
                                                asrRevision++
                                            } finally {
                                                asrBusy = false
                                            }
                                        }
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
        }

        item(key = "nav-${activity.id}") {
            val hasPracticeEvidence = recordedFile != null || manualDraft.isNotBlank() || !asrTranscript.isNullOrBlank()
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = currentIndex > 0 && !advancing && !asrBusy,
                        onClick = { changeActivity(currentIndex - 1, markCompleted = false) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Anterior")
                    }
                    OutlinedButton(
                        enabled = !advancing && !asrBusy,
                        onClick = { changeActivity((currentIndex + 1) % activities.size, markCompleted = false) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Pular")
                    }
                }
                LingoAction(
                    text = if (hasPracticeEvidence) {
                        if (currentIndex + 1 < activities.size) "Concluir e avançar" else "Concluir e reiniciar"
                    } else {
                        "Grave ou compare para concluir"
                    },
                    enabled = hasPracticeEvidence && !advancing && !asrBusy,
                    onClick = { changeActivity((currentIndex + 1) % activities.size, markCompleted = true) }
                )
            }
        }
    }
}
