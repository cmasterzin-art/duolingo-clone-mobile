package br.app.lingo.feature.writing

import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoAction
import br.app.lingo.core.LingoBadge
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoFeedbackBanner
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import br.app.lingo.core.PuppyPose
import br.app.lingo.core.dbQuery
import br.app.lingo.domain.learning.ConnectionTargetKind
import br.app.lingo.domain.learning.LearningConnections
import br.app.lingo.domain.writing.WritingActivity
import br.app.lingo.domain.writing.WritingCatalog
import br.app.lingo.domain.writing.WritingEngine
import br.app.lingo.domain.writing.WritingEvaluation
import br.app.lingo.domain.writing.WritingFeedbackItem
import br.app.lingo.domain.writing.WritingFeedbackKind
import br.app.lingo.domain.writing.WritingModality
import br.app.lingo.feature.languages.ImmersionDataStore
import br.app.lingo.feature.languages.immersionIo
import br.app.lingo.feature.languages.LearningIntro
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.languages.WordContext
import br.app.lingo.feature.languages.WordText
import br.app.lingo.feature.languages.WritingDraft
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import br.app.lingo.feature.languages.saveImmersion
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WritingLabScreen(
    db: SQLiteDatabase,
    initialActivityId: String? = null,
    courseId: String? = null,
    onBack: () -> Unit,
    openRadioEpisode: (String) -> Unit = {},
    openAdventures: (String) -> Unit = {}
) {
    val learningStore = remember(db) { LearningStore(db) }
    val immersionStore = remember(db) { ImmersionDataStore(db) }
    val scope = rememberCoroutineScope()

    val initialCourse = dbQuery(learningStore, initialActivityId, courseId) {
        initialActivityId?.let { WritingCatalog.byId(it)?.courseId } ?: courseId ?: learningStore.selectedCourse()
    } ?: return

    var course by rememberSaveable { mutableStateOf(initialCourse) }
    var selectedActivityId by rememberSaveable { mutableStateOf(initialActivityId) }
    var levelFilter by rememberSaveable { mutableStateOf("ALL") }
    var revision by remember { mutableIntStateOf(0) }

    val drafts = dbQuery(immersionStore, course, revision = revision, dispatcher = immersionIo) {
        immersionStore.writingDraftsByCourse(course)
    } ?: return
    val draftsById = remember(drafts) { drafts.associateBy { it.activityId } }

    val selectedActivity = remember(selectedActivityId) { selectedActivityId?.let { WritingCatalog.byId(it) } }

    fun handleBack() {
        if (selectedActivity != null) {
            selectedActivityId = null
        } else {
            onBack()
        }
    }
    BackHandler(onBack = ::handleBack)

    val listState = rememberLazyListState()
    val editorState = rememberLazyListState()
    LaunchedEffect(selectedActivityId) {
        if (selectedActivityId != null) editorState.scrollToItem(0)
    }
    LazyColumn(
        state = if (selectedActivity == null) listState else editorState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(onClick = ::handleBack, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (selectedActivity != null) "Todas as atividades" else "Voltar")
            }
        }

        if (selectedActivity == null) {
            item {
                LearningIntro(
                    title = "Writing Lab",
                    subtitle = "Escreva, confira as sugestões e compare suas versões. O rascunho fica neste dispositivo.",
                    pose = PuppyPose.STUDY
                )
            }
            item {
                val enCount = remember { WritingCatalog.byCourse("en").size }
                val esCount = remember { WritingCatalog.byCourse("es").size }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = course == "en",
                        onClick = { course = "en"; levelFilter = "ALL" },
                        label = { Text("Inglês ($enCount)") }
                    )
                    FilterChip(
                        selected = course == "es",
                        onClick = { course = "es"; levelFilter = "ALL" },
                        label = { Text("Espanhol ($esCount)") }
                    )
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val filters = listOf(
                        "ALL" to "Todos",
                        "Pré-A1" to "Pré-A1",
                        "A1" to "A1",
                        "A2" to "A2",
                        "DRAFTS" to "Em andamento",
                        "DONE" to "Concluídas"
                    )
                    items(filters, key = { it.first }) { (key, label) ->
                        FilterChip(
                            selected = levelFilter == key,
                            onClick = { levelFilter = key },
                            label = { Text(label) }
                        )
                    }
                }
            }

            val courseActivities = WritingCatalog.byCourse(course)
            val filtered = courseActivities.filter { act ->
                when (levelFilter) {
                    "ALL" -> true
                    "DRAFTS" -> draftsById[act.id]?.let { !it.completed && it.draftText.isNotBlank() } == true
                    "DONE" -> draftsById[act.id]?.completed == true
                    else -> act.level == levelFilter
                }
            }

            if (filtered.isEmpty()) {
                item {
                    LingoFeedbackBanner("Nenhuma atividade encontrada neste filtro. Seus rascunhos salvos aparecem aqui para continuar depois.")
                }
            }

            val recent = drafts.firstOrNull { !it.completed && it.draftText.isNotBlank() }
            val ordered = if (levelFilter == "ALL" && recent != null)
                filtered.sortedByDescending { it.id == recent.activityId } else filtered
            items(ordered, key = { it.id }) { activity ->
                val draft = draftsById[activity.id]
                WritingActivityCard(
                    activity = activity,
                    draft = draft,
                    onOpen = { selectedActivityId = activity.id }
                )
            }
        } else {
            val savedDraft = draftsById[selectedActivity.id]
            item(key = "editor-${selectedActivity.id}") {
                WritingEditorBody(
                    db = db,
                    activity = selectedActivity,
                    savedDraft = savedDraft,
                    onSaveDraft = { payload, previous, onSaved, onError ->
                        scope.saveImmersion(
                            write = { immersionStore.saveProduction(payload, previous) },
                            onFailure = onError,
                            onSaved = { revision++; onSaved() }
                        )
                    },
                    openRadioEpisode = openRadioEpisode,
                    openAdventures = openAdventures
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WritingActivityCard(
    activity: WritingActivity,
    draft: WritingDraft?,
    onOpen: () -> Unit
) {
    LingoCard(modifier = Modifier.clickable(onClick = onOpen)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LingoBadge(activity.level, tone = LingoTone.Info)
                LingoBadge(activity.categoryPt, tone = LingoTone.Success)
                when {
                    draft?.completed == true -> LingoBadge("Concluída", tone = LingoTone.Success)
                    draft != null && draft.draftText.isNotBlank() -> LingoBadge("Retomar", tone = LingoTone.Warning)
                    else -> LingoBadge(activity.defaultModality.labelPt, tone = LingoTone.Info)
                }
            }
            Text(activity.titlePt, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(activity.goalPt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WritingEditorBody(
    db: SQLiteDatabase,
    activity: WritingActivity,
    savedDraft: WritingDraft?,
    onSaveDraft: (WritingDraft, String?, () -> Unit, () -> Unit) -> Unit,
    openRadioEpisode: (String) -> Unit,
    openAdventures: (String) -> Unit
) {
    var modalityName by rememberSaveable(activity.id) {
        mutableStateOf(savedDraft?.modality?.name ?: activity.defaultModality.name)
    }
    val modality = remember(modalityName) {
        WritingModality.entries.firstOrNull { it.name == modalityName } ?: activity.defaultModality
    }

    var text by rememberSaveable(activity.id) {
        mutableStateOf(savedDraft?.draftText ?: "")
    }
    var revisionCount by rememberSaveable(activity.id) {
        mutableIntStateOf(savedDraft?.revisionCount ?: 0)
    }
    var evaluation by remember(activity.id) { mutableStateOf<WritingEvaluation?>(null) }
    var analyzed by remember(activity.id) { mutableStateOf<String?>(null) }
    val evaluationStale = evaluation != null && text != analyzed
    var showSample by rememberSaveable(activity.id) { mutableStateOf(false) }
    var showHistory by rememberSaveable(activity.id) { mutableStateOf(false) }
    var dirty by rememberSaveable(activity.id) { mutableStateOf(false) }
    var saveBanner by remember(activity.id) { mutableStateOf<String?>(null) }
    var saveId by remember(activity.id) { mutableIntStateOf(0) }
    var historyRevision by remember(activity.id) { mutableIntStateOf(0) }
    val history = dbQuery(db, activity.id, revision = historyRevision, dispatcher = immersionIo) {
        ImmersionDataStore(db).revisions(activity.id)
    }.orEmpty()
    fun save(
        complete: Boolean = false, previous: String? = null,
        message: String = "Rascunho salvo neste dispositivo."
    ) {
        val draft = WritingDraft(activity.id, activity.courseId,
            WritingModality.valueOf(modalityName), text, revisionCount, complete)
        val ticket = ++saveId
        dirty = false
        saveBanner = "Salvando…"
        onSaveDraft(draft, previous, {
            if (previous != null) historyRevision++
            if (ticket == saveId) saveBanner = message
        }, {
            if (ticket == saveId) {
                saveBanner = "Não foi possível salvar. Toque em Salvar para tentar de novo."
                dirty = true
            }
        })
    }
    fun change(next: String, mode: WritingModality = modality) {
        if (next == text && mode.name == modalityName) return
        text = next
        modalityName = mode.name
        saveId++
        saveBanner = null
        dirty = true
    }
    fun rewrite(next: String) {
        val prior = text
        if (prior.isNotBlank() && revisionCount < Int.MAX_VALUE) revisionCount++
        change(next, WritingModality.REWRITE)
        evaluation = null
        showHistory = false
        save(previous = prior, message = "Versão guardada. Você pode comparar e voltar ao texto anterior.")
    }
    LaunchedEffect(text, modalityName) {
        if (dirty) {
            delay(650)
            if (dirty) save()
        }
    }
    val flush by rememberUpdatedState { if (dirty) save() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, activity.id) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) flush()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            flush()
        }
    }
    val keyboardController = LocalSoftwareKeyboardController.current
    val wordCount = remember(text) {
        WritingEngine.wordCount(text)
    }
    val connections = remember(activity.id) { LearningConnections.forWritingActivity(activity) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LingoCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LingoBadge(activity.level, tone = LingoTone.Info)
                    LingoBadge(activity.categoryPt, tone = LingoTone.Success)
                }
                Text(
                    activity.titlePt,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() }
                )
                Text(activity.goalPt, style = MaterialTheme.typography.titleSmall)
                Text(
                    activity.instructionsPt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Modality selector
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WritingModality.entries.forEach { mode ->
                FilterChip(
                    selected = modality == mode,
                    onClick = { change(text, mode) },
                    label = { Text(mode.labelPt) }
                )
            }
        }

        // Support vocabulary & guided starter
        if (modality == WritingModality.GUIDED || modality == WritingModality.SEMI_GUIDED) {
            LingoCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Vocabulário de apoio (toque para inserir)", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        activity.supportVocabulary.forEach { vocab ->
                            AssistChip(
                                onClick = {
                                    change(if (text.isBlank()) vocab else "${text.trimEnd()} $vocab")
                                },
                                label = { Text(vocab) }
                            )
                        }
                    }
                    if (modality == WritingModality.GUIDED && activity.guidedStarter.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                if (text.isBlank()) change("${activity.guidedStarter} ")
                            }
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Usar início: \"${activity.guidedStarter}...\"")
                        }
                    }
                }
            }
        }

        // Focused editor
        LingoCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Seu texto", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text(
                        if (wordCount == 1) "1 palavra" else "$wordCount palavras",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = { change(it.replace("\u0000", "")) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 5,
                    maxLines = 12,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        autoCorrectEnabled = false
                    ),
                    label = {
                        Text(
                            if (activity.courseId == "es") "Texto em espanhol (${modality.labelPt})"
                            else "Texto em inglês (${modality.labelPt})"
                        )
                    },
                    placeholder = {
                        Text(
                            if (activity.courseId == "es") "Escriba su respuesta aquí..."
                            else "Write your response here..."
                        )
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LingoAction(
                        text = "Analisar texto",
                        onClick = {
                            keyboardController?.hide()
                            val result = WritingEngine.evaluate(activity, text)
                            evaluation = result
                            analyzed = text
                            val hasInconclusive = result.items.any { it.kind == WritingFeedbackKind.INCONCLUSIVE }
                            val autoComplete = !result.hasConfirmedErrors && !hasInconclusive &&
                                result.metCriteriaCount == result.totalCriteriaCount && wordCount > 0
                            save(complete = autoComplete, message = if (autoComplete)
                                "Atividade concluída e salva." else "Rascunho salvo neste dispositivo.")
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            save()
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Salvar")
                    }
                }

                saveBanner?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }

                if (history.isNotEmpty()) {
                    TextButton(onClick = { showHistory = !showHistory }) {
                        Text(if (showHistory) "Fechar versões" else "Comparar versões (${history.size})")
                    }
                    if (showHistory) {
                        Text("Últimas cinco versões antes de reescrever", style = MaterialTheme.typography.labelLarge)
                        history.forEach { version ->
                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text("Versão ${version.number}", style = MaterialTheme.typography.labelMedium)
                                    Text(version.text, style = MaterialTheme.typography.bodyMedium)
                                    TextButton(onClick = { rewrite(version.text) }, enabled = version.text != text) {
                                        Text("Retomar esta versão")
                                    }
                                }
                            }
                        }
                    }
                }
                TextButton(onClick = { showSample = !showSample }) {
                    Text(if (showSample) "Ocultar exemplo revisado" else "Ver exemplo revisado (referência)")
                }
                if (showSample) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Exemplo de referência (não é a única resposta válida):", style = MaterialTheme.typography.labelSmall)
                            activity.sampleResponses.forEach { sample ->
                                WordText(
                                    db = db,
                                    context = WordContext(activity.courseId, "writing:${activity.id}", activity.titlePt),
                                    text = sample
                                )
                            }
                        }
                    }
                }
            }
        }

        // Progressive disclosure evaluation
        evaluation?.let { eval ->
            LingoCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Feedback verificável",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.semantics { heading() }
                        )
                        LingoBadge(
                            "${eval.metCriteriaCount}/${eval.totalCriteriaCount} critérios",
                            tone = if (eval.metCriteriaCount == eval.totalCriteriaCount) LingoTone.Success else LingoTone.Info
                        )
                    }
                    val hasInconclusive = eval.items.any { it.kind == WritingFeedbackKind.INCONCLUSIVE }
                    if (evaluationStale) {
                        LingoBadge("Feedback da versão anterior — analise novamente", tone = LingoTone.Warning)
                    }
                    Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                        LingoFeedbackBanner(
                            message = eval.summaryPt,
                            tone = when {
                                eval.hasConfirmedErrors -> LingoTone.Warning
                                hasInconclusive -> LingoTone.Info
                                else -> LingoTone.Success
                            }
                        )
                    }

                    eval.items.forEach { item ->
                        WritingFeedbackCard(item = item)
                    }

                    if (!evaluationStale && eval.hasConfirmedErrors) {
                        eval.items.firstNotNullOfOrNull { it.suggestedConstruction }?.let { corrected ->
                            OutlinedButton(onClick = { rewrite(corrected) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Criar versão com as correções")
                            }
                        }
                    }
                    if (!evaluationStale && !eval.hasConfirmedErrors && eval.metCriteriaCount == eval.totalCriteriaCount &&
                        hasInconclusive && savedDraft?.completed != true
                    ) {
                        LingoAction(
                            text = "Confirmar atividade concluída",
                            onClick = {
                                save(complete = true, message = "Atividade concluída após sua revisão.")
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            rewrite(text)
                        },
                        enabled = !evaluationStale && text.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reescrever e testar novamente")
                    }
                }
            }
        }

        if (connections.isNotEmpty()) {
            LingoCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Pratique o mesmo tema em outros módulos (opcional)",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.semantics { heading() }
                    )
                    connections.forEach { conn ->
                        OutlinedButton(
                            onClick = {
                                when (conn.kind) {
                                    ConnectionTargetKind.RADIO -> openRadioEpisode(conn.targetId)
                                    ConnectionTargetKind.ADVENTURE -> openAdventures(conn.targetId)
                                    else -> Unit
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${conn.kind.labelPt}: ${conn.titlePt}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WritingFeedbackCard(item: WritingFeedbackItem) {
    var expanded by remember(item) { mutableStateOf(false) }
    val tone = when (item.kind) {
        WritingFeedbackKind.CONFIRMED_ERROR -> LingoTone.Warning
        WritingFeedbackKind.SUGGESTION -> LingoTone.Info
        WritingFeedbackKind.INCONCLUSIVE -> LingoTone.Info
    }
    val container = when (item.kind) {
        WritingFeedbackKind.CONFIRMED_ERROR -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        WritingFeedbackKind.SUGGESTION -> LingoTokens.colors.skyContainer.copy(alpha = 0.65f)
        WritingFeedbackKind.INCONCLUSIVE -> MaterialTheme.colorScheme.surfaceContainerHigh
    }

    Surface(
        color = container,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val icon = when (item.kind) {
                    WritingFeedbackKind.CONFIRMED_ERROR -> Icons.Filled.Warning
                    WritingFeedbackKind.SUGGESTION -> Icons.Filled.Edit
                    WritingFeedbackKind.INCONCLUSIVE -> Icons.Filled.Info
                }
                Icon(icon, contentDescription = item.kind.labelPt, modifier = Modifier.size(16.dp))
                LingoBadge(item.kind.labelPt, tone = tone)
                Text(item.categoryLabelPt, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            if (item.highlightedSpan.isNotBlank()) {
                Text(
                    "Trecho destacado: “${item.highlightedSpan}”",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(item.essentialExplanationPt, style = MaterialTheme.typography.bodyMedium)

            if (!item.suggestedConstruction.isNullOrBlank()) {
                HorizontalDivider()
                Text("Sugestão comparativa (seu texto não é alterado automaticamente):", style = MaterialTheme.typography.labelSmall)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp), tint = LingoTokens.colors.grass)
                    Text(item.suggestedConstruction, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
            }

            if (!item.deepDivePt.isNullOrBlank()) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Ocultar aprofundamento" else "Ver aprofundamento")
                }
                if (expanded) {
                    Text(item.deepDivePt, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
