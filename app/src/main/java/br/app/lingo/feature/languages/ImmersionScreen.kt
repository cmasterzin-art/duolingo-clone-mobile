package br.app.lingo.feature.languages

import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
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
import br.app.lingo.core.LingoProgress
import br.app.lingo.core.LingoPuppy
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import br.app.lingo.core.PuppyPose
import br.app.lingo.core.dbQuery
import br.app.lingo.domain.learning.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ImmersionSection(val label: String, val icon: ImageVector) {
    STORIES("Histórias", Icons.AutoMirrored.Filled.List),
    DIALOGUES("Diálogos", Icons.Filled.Email),
    LISTENING("Escuta", Icons.Filled.PlayArrow),
    SPEAKING("Prática oral", Icons.Filled.Call),
    GRAMMAR("Gramática", Icons.Filled.Create),
    REVIEWS("Revisões contextualizadas", Icons.Filled.Refresh)
}

private enum class ContextualReviewKind(val label: String) {
    ERROR_FIX("Corrigir erros"),
    TRANSFORM("Transformações"),
    GUIDED_WRITING("Escrita guiada"),
    MINIMAL_PAIR("Pares mínimos")
}

private data class ResumeItem(val module: String, val id: String, val title: String, val updated: Long)

@Composable
fun ImmersionScreen(
    db: SQLiteDatabase,
    onBack: () -> Unit,
    openSpeakingLab: ((String) -> Unit)? = null,
    openModule: ((String, String) -> Unit)? = null,
    resumeItem: ((String, String) -> Unit)? = null,
    onStartConceptReview: ((String, String) -> Unit)? = null,
    initialSection: ImmersionSection = ImmersionSection.STORIES
) {
    val store = remember(db) { LearningStore(db) }
    val immersionStore = remember(db) { ImmersionDataStore(db) }
    val scope = rememberCoroutineScope()
    val initialCourse = dbQuery(store) { store.selectedCourse() } ?: return
    var course by rememberSaveable { mutableStateOf(initialCourse) }
    var section by rememberSaveable(initialSection) { mutableStateOf(initialSection) }
    var selectedKind by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var visit by rememberSaveable(selectedId) { mutableStateOf("immersion:" + java.util.UUID.randomUUID()) }
    LaunchedEffect(visit) {
        withContext(Dispatchers.IO) {
            db.execSQL("DELETE FROM lexical_view WHERE activity LIKE 'immersion:%' AND activity NOT LIKE ?", arrayOf("$visit%"))
        }
    }
    var runningDiagnostic by rememberSaveable { mutableStateOf(false) }
    var diagnosticAttempt by rememberSaveable { mutableIntStateOf(0) }
    var revision by remember { mutableIntStateOf(0) }

    val language = course
    val overview = dbQuery(store, language, revision = revision, dispatcher = immersionIo) {
        Triple(
            store.immersionProgress(language),
            store.getDiagnostic(language),
            immersionStore.readerProgressByCourse(language)
        )
    }
    if (overview == null) return
    val progress = overview.first
    val savedDiagnostic = overview.second
    val readerProgressById = remember(overview.third) {
        overview.third.orEmpty().associateBy { it.storyId }
    }
    val resume = dbQuery(immersionStore, language, revision = revision, dispatcher = immersionIo) {
        val radio = immersionStore.radioProgressByCourse(language).firstOrNull { it.inProgress }
        val writing = immersionStore.writingDraftsByCourse(language).firstOrNull {
            !it.completed && it.draftText.isNotBlank()
        }
        val reading = immersionStore.readerProgressByCourse(language).firstOrNull {
            !it.completed && it.positionIndex > 0
        }
        listOfNotNull(
            radio?.let { entry -> br.app.lingo.domain.radio.RadioCatalog.byId(entry.episodeId)?.let {
                ResumeItem("radio", it.id, it.title, entry.lastPlayedMs)
            } },
            writing?.let { entry -> br.app.lingo.domain.writing.WritingCatalog.byId(entry.activityId)?.let {
                ResumeItem("writing", it.id, it.titlePt, entry.updatedMs)
            } },
            reading?.let { entry -> stories.firstOrNull { it.id == entry.storyId }?.let {
                ResumeItem("story", it.id, it.title, entry.updatedMs)
            } }
        ).maxByOrNull { it.updated }
    }
    var onlyFavoriteStories by rememberSaveable { mutableStateOf(false) }

    var readerError by remember { mutableStateOf(false) }
    fun saveReaderState(storyItem: Story, position: Int? = null, toggleFavorite: Boolean = false, score: Int? = null) {
        scope.saveImmersion(
            write = { immersionStore.updateReader(storyItem, position, toggleFavorite, score) },
            onFailure = { readerError = true },
            onSaved = { readerError = false; revision++ }
        )
    }

    fun record(id: String, courseId: String, kind: String, points: Int) {
        scope.launch {
            withContext(Dispatchers.IO) { store.recordImmersion(id, courseId, kind, points) }
            revision++
        }
    }

    fun closeDetail() {
        when {
            runningDiagnostic -> runningDiagnostic = false
            selectedId != null -> {
                selectedId = null
                selectedKind = null
            }
            else -> onBack()
        }
    }
    BackHandler(onBack = ::closeDetail)

    val story = if (selectedKind == "story") stories.firstOrNull { it.id == selectedId } else null
    val dialogue = if (selectedKind == "dialogue") dialogues.firstOrNull { it.id == selectedId } else null
    val listening = if (selectedKind == "listening") listeningSessions.firstOrNull { it.id == selectedId } else null
    val speaking = if (selectedKind == "speaking") speakingActivities.firstOrNull { it.id == selectedId } else null
    val grammar = if (selectedKind == "grammar") grammarNotes.firstOrNull { it.id == selectedId } else null

    // The navigation callback starts the session immediately, so check before invoking it.
    var pendingConcept by rememberSaveable(selectedId) { mutableStateOf(false) }
    var checkingSession by remember(selectedId) { mutableStateOf(false) }
    if (pendingConcept && grammar != null && onStartConceptReview != null) {
        ConfirmSessionReplacement(
            onDismiss = { pendingConcept = false },
            onConfirm = {
                pendingConcept = false
                onStartConceptReview(grammar.courseId, grammar.id)
            }
        )
    }

    val libraryState = rememberLazyListState()
    val detailState = rememberLazyListState()
    val inDetail = selectedId != null || runningDiagnostic
    LaunchedEffect(selectedId, runningDiagnostic) {
        if (inDetail) detailState.scrollToItem(0)
    }
    val showResume = resume != null && resumeItem != null
    LazyColumn(
        state = if (inDetail) detailState else libraryState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(onClick = ::closeDetail, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Voltar")
            }
        }
        item {
            val header = when {
                runningDiagnostic -> "Teste diagnóstico opcional"
                story != null -> story.title
                dialogue != null -> dialogue.title
                listening != null -> listening.title
                speaking != null -> speaking.title
                grammar != null -> grammar.title
                else -> "Imersão e prática"
            }
            LearningIntro(
                title = header,
                subtitle = if (selectedId == null && !runningDiagnostic) "Histórias, conversas e escuta para praticar em contexto." else null,
                pose = if (runningDiagnostic) PuppyPose.REVIEW else PuppyPose.STUDY
            )
        }

        when {
            runningDiagnostic -> item(key = "diagnostic-$course-$diagnosticAttempt") {
                DiagnosticQuizRunner(
                    course = course,
                    onComplete = { assessment ->
                        runningDiagnostic = false
                        scope.launch {
                            withContext(Dispatchers.IO) { store.saveDiagnostic(assessment) }
                            revision++
                        }
                    }
                )
            }
            story != null -> {
                item(key = story.id) {
                    if (readerError) Text("Não foi possível guardar seu progresso.", color = MaterialTheme.colorScheme.error)
                    ReaderCard(
                        db = db, story = story, visit = visit, saved = readerProgressById[story.id],
                        onBookmark = { saveReaderState(story, position = it) },
                        onFavorite = { saveReaderState(story, toggleFavorite = true) }
                    )
                }
                item { Text("Vocabulário", style = MaterialTheme.typography.titleLarge) }
                items(story.vocabulary, key = { "${story.id}:${it.target}:${it.portuguese}" }) { phrase ->
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            WordText(db, WordContext(story.courseId, visit, story.title), phrase.target, MaterialTheme.typography.titleMedium)
                            Text(phrase.portuguese, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                item {
                    ScenarioRunner(
                        id = story.id,
                        courseId = story.courseId,
                        questions = story.questions,
                        withAudio = false,
                        onCompleted = { points ->
                            saveReaderState(story, score = points)
                        }
                    )
                }
            }
            dialogue != null -> item(key = dialogue.id) {
                ScenarioRunner(
                    id = dialogue.id,
                    courseId = dialogue.courseId,
                    questions = dialogue.steps,
                    withAudio = true,
                    onRepeat = { visit = "immersion:" + java.util.UUID.randomUUID() },
                    dialogueLine = { step, scene ->
                        WordText(db, WordContext(dialogue.courseId, "$visit:$step", dialogue.title), scene, revealExamples = false)
                    },
                    onCompleted = { points ->
                        record(dialogue.id, dialogue.courseId, "dialogue", points)
                    }
                )
            }
            listening != null -> {
                item(key = listening.id) {
                    var showTranscript by rememberSaveable(listening.id) { mutableStateOf(false) }
                    var showTranslation by rememberSaveable(listening.id) { mutableStateOf(false) }
                    Text("${listening.unit} · ${listening.focus}", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    SpeechControls(listening.courseId, listening.promptAudio)
                    if (listening.minimalPairContrast.isNotBlank()) {
                        Text("Contraste: ${listening.minimalPairContrast}", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { showTranscript = !showTranscript }) {
                            Text(if (showTranscript) "Ocultar transcrição" else "Ver transcrição")
                        }
                        TextButton(onClick = { showTranslation = !showTranslation }) {
                            Text(if (showTranslation) "Ocultar tradução" else "Ver tradução")
                        }
                    }
                    if (showTranscript) WordText(db, WordContext(listening.courseId, visit, listening.unit), listening.transcript)
                    if (showTranslation) Text(listening.translation, style = MaterialTheme.typography.bodyMedium)
                }
                item {
                    ScenarioRunner(
                        id = listening.id,
                        courseId = listening.courseId,
                        questions = listening.questions,
                        withAudio = false,
                        onCompleted = { points ->
                            record(listening.id, listening.courseId, "listening", points)
                        }
                    )
                }
            }
            speaking != null -> item(key = speaking.id) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(speaking.unit, style = MaterialTheme.typography.labelLarge)
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            WordText(db, WordContext(speaking.courseId, visit, speaking.unit), speaking.target, MaterialTheme.typography.titleLarge)
                            Text(speaking.portuguese, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    SpeechControls(speaking.courseId, speaking.target)
                    Text("Dica: ${speaking.tip}", style = MaterialTheme.typography.bodyMedium)
                    if (speaking.contrastHint.isNotBlank()) {
                        Text("Contraste: ${speaking.contrastHint}", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(onClick = {
                        record(speaking.id, speaking.courseId, "speaking", 1)
                        selectedId = null
                        selectedKind = null
                    }) {
                        Text("Concluir prática")
                    }
                }
            }
            grammar != null -> {
                item { Text(grammar.unit, style = MaterialTheme.typography.labelLarge) }
                item { Text(grammar.body, style = MaterialTheme.typography.bodyLarge) }
                items(grammar.examples, key = { "${grammar.id}:${it.target}:${it.portuguese}" }) { phrase ->
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            WordText(db, WordContext(grammar.courseId, visit, grammar.unit), phrase.target, MaterialTheme.typography.titleMedium)
                            Text(phrase.portuguese)
                            SpeechControls(grammar.courseId, phrase.target)
                        }
                    }
                }
                item {
                    Text("Erro frequente", style = MaterialTheme.typography.titleMedium)
                    Text(grammar.typicalError)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            record(grammar.id, grammar.courseId, "grammar", 1)
                        }) {
                            Text(if (grammar.id in progress) "Revisado (${progress[grammar.id]?.completedCount ?: 1}×)" else "Marcar como revisado")
                        }
                        if (onStartConceptReview != null) {
                            OutlinedButton(enabled = !checkingSession, onClick = {
                                if (checkingSession) return@OutlinedButton
                                checkingSession = true
                                scope.launch {
                                    val session = withContext(Dispatchers.IO) { store.session(grammar.courseId) }
                                    checkingSession = false
                                    if (selectedId != grammar.id) return@launch
                                    if (session != null && !session.finished) pendingConcept = true
                                    else onStartConceptReview(grammar.courseId, grammar.id)
                                }
                            }) {
                                Text("Praticar conceito")
                            }
                        }
                    }
                }
            }
            else -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        courseNames.forEach { (language, name) ->
                            FilterChip(
                                selected = language == course,
                                onClick = { course = language },
                                label = { Text(name) }
                            )
                        }
                    }
                }
                if (resume != null && resumeItem != null) item(key = "continue-immersion") {
                    OutlinedButton(onClick = {
                        if (resume.module == "story") {
                            selectedKind = "story"
                            selectedId = resume.id
                        } else resumeItem(resume.module, resume.id)
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Retomar · ${resume.title}")
                    }
                }
                item(key = "hub-2-0-destinations") {
                    ImmersionHubDestinations(
                        onListen = { openModule?.invoke("radio", course) ?: run { section = ImmersionSection.LISTENING } },
                        onRead = {
                            section = ImmersionSection.STORIES
                            // Back button, title, language, optional resume button and destination grid.
                            scope.launch { libraryState.animateScrollToItem(if (showResume) 5 else 4) }
                        },
                        onWrite = { openModule?.invoke("writing", course) ?: run { section = ImmersionSection.REVIEWS } },
                        onConverse = { openModule?.invoke("adventures", course) ?: run { section = ImmersionSection.DIALOGUES } },
                        onSpeak = {
                            openModule?.invoke("speaking", course) ?: run { section = ImmersionSection.SPEAKING }
                        },
                        onReview = { openModule?.invoke("memory", course) ?: run { section = ImmersionSection.REVIEWS } }
                    )
                }
                item {
                    var showMoreSections by rememberSaveable { mutableStateOf(section != ImmersionSection.STORIES) }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (section == ImmersionSection.STORIES) "Lingo Reader · Histórias" else section.label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { heading() }
                            )
                            TextButton(onClick = { showMoreSections = !showMoreSections }) {
                                Text(if (showMoreSections) "Ocultar seções" else "Mais práticas")
                            }
                        }
                        if (showMoreSections) {
                            val sections = rememberLazyListState(initialFirstVisibleItemIndex = initialSection.ordinal)
                            LazyRow(state = sections, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ImmersionSection.entries, key = { it.name }) { item ->
                                    FilterChip(
                                        selected = section == item,
                                        onClick = { section = item },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                        leadingIcon = { Icon(item.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text(item.label) }
                                    )
                                }
                            }
                        }
                    }
                }
                when (section) {
                    ImmersionSection.STORIES -> {
                        item(key = "reader-filter") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !onlyFavoriteStories,
                                    onClick = { onlyFavoriteStories = false },
                                    label = { Text("Todas as histórias") }
                                )
                                FilterChip(
                                    selected = onlyFavoriteStories,
                                    onClick = { onlyFavoriteStories = true },
                                    label = { Text("Favoritas") }
                                )
                            }
                        }
                        val list = stories.filter {
                            it.courseId == course && (!onlyFavoriteStories || readerProgressById[it.id]?.favorite == true)
                        }
                        if (list.isEmpty() && onlyFavoriteStories) item {
                            LingoFeedbackBanner("Abra uma história e toque no coração para encontrá-la aqui.")
                        }
                        items(list, key = { it.id }) { item ->
                            val rProg = readerProgressById[item.id]
                            val resumeSuffix = when {
                                rProg?.completed == true -> " · Concluída"
                                rProg != null && rProg.positionIndex > 0 -> " · Retomar frase ${rProg.positionIndex + 1}"
                                else -> ""
                            }
                            ImmersionListCard(
                                title = if (rProg?.favorite == true) "♥ ${item.title}" else item.title,
                                subtitle = "${item.questions.size} perguntas · ${item.vocabulary.size} expressões$resumeSuffix",
                                progress = progress[item.id],
                                icon = section.icon,
                                onClick = { selectedKind = "story"; selectedId = item.id }
                            )
                        }
                    }
                    ImmersionSection.DIALOGUES -> {
                        val list = dialogues.filter { it.courseId == course }
                        items(list, key = { it.id }) { item ->
                            ImmersionListCard(
                                title = item.title,
                                subtitle = "${item.steps.size} etapas em cena",
                                progress = progress[item.id],
                                icon = section.icon,
                                onClick = { selectedKind = "dialogue"; selectedId = item.id }
                            )
                        }
                    }
                    ImmersionSection.LISTENING -> {
                        val list = listeningSessions.filter { it.courseId == course }
                        items(list, key = { it.id }) { item ->
                            ImmersionListCard(
                                title = item.title,
                                subtitle = "${item.unit} · ${item.focus}",
                                progress = progress[item.id],
                                icon = section.icon,
                                onClick = { selectedKind = "listening"; selectedId = item.id }
                            )
                        }
                    }
                    ImmersionSection.SPEAKING -> {
                        val list = speakingActivities.filter { it.courseId == course }
                        items(list, key = { it.id }) { item ->
                            ImmersionListCard(
                                title = item.title,
                                subtitle = "${item.unit} · ${item.target}",
                                progress = progress[item.id],
                                icon = section.icon,
                                onClick = {
                                    if (openSpeakingLab != null) {
                                        openSpeakingLab(item.id)
                                    } else {
                                        selectedKind = "speaking"
                                        selectedId = item.id
                                    }
                                }
                            )
                        }
                    }
                    ImmersionSection.GRAMMAR -> {
                        val list = grammarNotes.filter { it.courseId == course }
                        items(list, key = { it.id }) { item ->
                            ImmersionListCard(
                                title = item.title,
                                subtitle = item.unit,
                                progress = progress[item.id],
                                icon = section.icon,
                                onClick = { selectedKind = "grammar"; selectedId = item.id }
                            )
                        }
                    }
                    ImmersionSection.REVIEWS -> {
                        item {
                            DiagnosticCard(
                                course = course,
                                saved = savedDiagnostic,
                                onStart = {
                                    diagnosticAttempt++
                                    runningDiagnostic = true
                                }
                            )
                        }
                        item {
                            ContextualReviewsBoard(course = course)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LearningIntro(title: String, subtitle: String?, pose: PuppyPose) {
    val colors = LingoTokens.colors
    LingoCard(containerColor = colors.infoContainer, contentColor = colors.onInfoContainer) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    title,
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            }
            LingoPuppy(pose = pose, modifier = Modifier.size(76.dp))
        }
    }
}

@Composable
private fun ImmersionListCard(
    title: String,
    subtitle: String,
    progress: ImmersionProgressRow?,
    icon: ImageVector,
    onClick: () -> Unit
) {
    LingoCard(onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                shape = MaterialTheme.shapes.medium
            ) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(21.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
                if (progress != null && progress.completedCount > 0) {
                    val best = progress.bestScore?.let { " · Melhor pontuação: $it" } ?: ""
                    LingoBadge(
                        text = "Concluído ${progress.completedCount}×$best",
                        tone = LingoTone.Success,
                        icon = Icons.Default.Check
                    )
                }
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun DiagnosticCard(
    course: String,
    saved: DiagnosticResult?,
    onStart: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Teste diagnóstico opcional", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            if (saved != null) {
                Text("Último resultado (${courseNames[course]}): ${saved.score}/${saved.total} · Unidade sugerida: ${saved.suggestedUnit}")
            } else {
                Text("12 questões rápidas para sugerir um ponto de partida confortável. Nenhuma lição é bloqueada.")
            }
            Button(onClick = onStart) {
                Text(if (saved == null) "Fazer teste diagnóstico" else "Refazer teste diagnóstico")
            }
        }
    }
}

@Composable
private fun DiagnosticQuizRunner(
    course: String,
    onComplete: (DiagnosticAssessment) -> Unit
) {
    val questions = remember(course) { DiagnosticQuiz.questions(course) }
    val answers = rememberSaveable(course, saver = listSaver<SnapshotStateList<Int>, Int>(
        save = { it.toList() },
        restore = { saved ->
            val invalid = saved.indices.firstOrNull { i ->
                i !in questions.indices || saved[i] !in questions[i].options.indices
            }
            saved.take(invalid ?: saved.size).toMutableStateList()
        }
    )) { mutableStateListOf<Int>() }
    val index = answers.size
    var selected by rememberSaveable(course, index) { mutableIntStateOf(-1) }
    var checked by rememberSaveable(course, index) { mutableStateOf(false) }
    val result = remember(course, index) {
        if (index == questions.size) DiagnosticQuiz.evaluate(course, answers.toList()) else null
    }
    if (result != null) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Resultado: ${result.score} de ${result.total} (${result.cefrLabel})",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Unidade sugerida: ${result.suggestedUnit}", style = MaterialTheme.typography.titleMedium)
            Text(result.summary)
            Button(onClick = { onComplete(result) }) { Text("Salvar sugestão e voltar") }
        }
        return
    }

    val question = questions.getOrNull(index) ?: return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LinearProgressIndicator(progress = { (index + 1).toFloat() / questions.size }, modifier = Modifier.fillMaxWidth())
        Text("Questão ${index + 1} de ${questions.size} · ${question.cefrLevel}", style = MaterialTheme.typography.labelLarge)
        Text(question.prompt, style = MaterialTheme.typography.titleMedium)
        question.options.forEachIndexed { pos, option ->
            OutlinedCard(
                onClick = { if (!checked) selected = pos },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = selected == pos, onClick = null)
                    Text(option, modifier = Modifier.padding(start = 10.dp))
                }
            }
        }
        if (!checked) {
            Button(onClick = { checked = true }, enabled = selected >= 0) { Text("Conferir") }
        } else {
            val isCorrect = selected == question.answerIndex
            Surface(
                color = if (isCorrect) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                shape = MaterialTheme.shapes.medium
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (isCorrect) "Correto!" else "Resposta esperada: ${question.options[question.answerIndex]}",
                        fontWeight = FontWeight.SemiBold)
                    Text(question.explanation)
                }
            }
            Button(onClick = {
                if (checked && answers.size == index && selected in question.options.indices) {
                    answers.add(selected)
                }
            }) {
                Text(if (index + 1 == questions.size) "Ver resultado" else "Próxima questão")
            }
        }
    }
}

@Composable
private fun ContextualReviewsBoard(course: String) {
    var reviewKind by rememberSaveable(course) { mutableStateOf(ContextualReviewKind.ERROR_FIX) }
    var itemIndex by rememberSaveable(course, reviewKind) { mutableIntStateOf(0) }
    var input by rememberSaveable(course, reviewKind, itemIndex) { mutableStateOf("") }
    var gradeResult by remember(course, reviewKind, itemIndex) { mutableStateOf<GradeResult?>(null) }
    var selectedPairOption by rememberSaveable(course, reviewKind, itemIndex) { mutableStateOf("") }
    var pairChecked by rememberSaveable(course, reviewKind, itemIndex) { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Prática contextualizada", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ContextualReviewKind.entries, key = { it.name }) { kind ->
                FilterChip(
                    selected = reviewKind == kind,
                    onClick = { reviewKind = kind; itemIndex = 0 },
                    label = { Text(kind.label) }
                )
            }
        }
        when (reviewKind) {
            ContextualReviewKind.ERROR_FIX -> {
                val items = remember(course) { errorFixItems.filter { it.courseId == course } }
                val item = items.getOrNull(itemIndex)
                if (item == null) {
                    Text("Nenhum item disponível neste idioma.")
                } else {
                    Text("${itemIndex + 1}/${items.size} · ${item.unit}", style = MaterialTheme.typography.labelLarge)
                    Text(item.promptPt, style = MaterialTheme.typography.titleMedium)
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text("Frase com erro (${item.errorCategory})", style = MaterialTheme.typography.labelMedium)
                            Text(item.buggySentence, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    if (gradeResult == null) {
                        OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(), label = { Text("Frase corrigida") })
                        Button(onClick = {
                            gradeResult = PedagogicalGrader.gradeText(
                                item.courseId, item.correctedSentence, item.alternatives, input, item.explanation, item.conceptId
                            )
                        }, enabled = input.isNotBlank()) { Text("Conferir") }
                    } else {
                        ContextualGradeCard(gradeResult!!)
                        Button(onClick = {
                            itemIndex = (itemIndex + 1) % items.size
                            input = ""
                            gradeResult = null
                        }) { Text("Próximo item") }
                    }
                }
            }
            ContextualReviewKind.TRANSFORM -> {
                val items = remember(course) { transformItems.filter { it.courseId == course } }
                val item = items.getOrNull(itemIndex)
                if (item == null) {
                    Text("Nenhum item disponível neste idioma.")
                } else {
                    Text("${itemIndex + 1}/${items.size} · ${item.unit}", style = MaterialTheme.typography.labelLarge)
                    Text(item.instruction, style = MaterialTheme.typography.titleMedium)
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
                        Text(item.sourceSentence, Modifier.fillMaxWidth().padding(12.dp), style = MaterialTheme.typography.titleMedium)
                    }
                    if (gradeResult == null) {
                        OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(), label = { Text("Frase transformada") })
                        Button(onClick = {
                            gradeResult = PedagogicalGrader.gradeText(
                                item.courseId, item.expectedSentence, item.alternatives, input, item.explanation, item.conceptId
                            )
                        }, enabled = input.isNotBlank()) { Text("Conferir") }
                    } else {
                        ContextualGradeCard(gradeResult!!)
                        Button(onClick = {
                            itemIndex = (itemIndex + 1) % items.size
                            input = ""
                            gradeResult = null
                        }) { Text("Próximo item") }
                    }
                }
            }
            ContextualReviewKind.GUIDED_WRITING -> {
                val items = remember(course) { guidedWritingItems.filter { it.courseId == course } }
                val item = items.getOrNull(itemIndex)
                if (item == null) {
                    Text("Nenhum item disponível neste idioma.")
                } else {
                    Text("${itemIndex + 1}/${items.size} · ${item.unit}", style = MaterialTheme.typography.labelLarge)
                    Text(item.promptPt, style = MaterialTheme.typography.titleMedium)
                    Text("Dica: ${item.goalHint}", style = MaterialTheme.typography.bodySmall)
                    if (gradeResult == null) {
                        OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(), label = { Text("Sua resposta") })
                        Button(onClick = {
                            gradeResult = PedagogicalGrader.gradeText(
                                item.courseId,
                                item.expectedAnswers.firstOrNull().orEmpty(),
                                item.expectedAnswers.drop(1),
                                input,
                                item.explanation,
                                item.conceptId
                            )
                        }, enabled = input.isNotBlank()) { Text("Conferir") }
                    } else {
                        ContextualGradeCard(gradeResult!!)
                        Button(onClick = {
                            itemIndex = (itemIndex + 1) % items.size
                            input = ""
                            gradeResult = null
                        }) { Text("Próximo item") }
                    }
                }
            }
            ContextualReviewKind.MINIMAL_PAIR -> {
                val items = remember(course) { minimalPairItems.filter { it.courseId == course } }
                val item = items.getOrNull(itemIndex)
                if (item == null) {
                    Text("Nenhum item disponível neste idioma.")
                } else {
                    Text("${itemIndex + 1}/${items.size} · ${item.unit}", style = MaterialTheme.typography.labelLarge)
                    SpeechControls(item.courseId, item.targetWord)
                    val pairOptions = listOf(item.wordA to item.meaningA, item.wordB to item.meaningB)
                    pairOptions.forEach { (word, meaning) ->
                        OutlinedCard(
                            onClick = { if (!pairChecked) selectedPairOption = word },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = selectedPairOption == word, onClick = null)
                                Column(Modifier.padding(start = 10.dp)) {
                                    Text(word, style = MaterialTheme.typography.titleMedium)
                                    Text(meaning, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    if (!pairChecked) {
                        Button(onClick = { pairChecked = true }, enabled = selectedPairOption.isNotBlank()) { Text("Conferir") }
                    } else {
                        val ok = normalizedAnswer(selectedPairOption) == normalizedAnswer(item.targetWord)
                        Surface(
                            color = if (ok) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(if (ok) "Correto!" else "Palavra esperada: ${item.targetWord}", fontWeight = FontWeight.SemiBold)
                                Text(item.tip)
                            }
                        }
                        Button(onClick = {
                            itemIndex = (itemIndex + 1) % items.size
                            selectedPairOption = ""
                            pairChecked = false
                        }) { Text("Próximo par") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextualGradeCard(result: GradeResult) {
    Surface(
        color = if (result.accepted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
        shape = MaterialTheme.shapes.medium
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val title = when (result.verdict) {
                GradeVerdict.CORRECT -> "Correto!"
                GradeVerdict.VALID_VARIANT -> "Variante aceita"
                GradeVerdict.MINOR_TYPO -> "Pequeno erro de digitação"
                else -> result.errorCategory?.let { "Vamos revisar · ${it.labelPt}" } ?: "Vamos revisar"
            }
            Text(title, fontWeight = FontWeight.SemiBold)
            if (!result.accepted && result.expectedAnswers.isNotEmpty()) {
                Text("Resposta esperada: ${result.expectedAnswers.first()}")
            }
            Text(result.explanation)
        }
    }
}

@Composable
private fun ScenarioRunner(
    id: String,
    courseId: String,
    questions: List<ScenarioQuestion>,
    withAudio: Boolean,
    onRepeat: () -> Unit = {},
    dialogueLine: (@Composable (Int, String) -> Unit)? = null,
    onCompleted: (Int) -> Unit
) {
    var index by rememberSaveable(id) { mutableIntStateOf(0) }
    var answer by rememberSaveable(id) { mutableIntStateOf(-1) }
    var checked by rememberSaveable(id) { mutableStateOf(false) }
    var points by rememberSaveable(id) { mutableIntStateOf(0) }
    var recorded by rememberSaveable(id) { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val question = questions.getOrNull(index)
        if (question == null) {
            LaunchedEffect(id, points) {
                if (!recorded) {
                    recorded = true
                    onCompleted(points)
                }
            }
            LearningIntro("Atividade concluída", "$points de ${questions.size} respostas corretas", PuppyPose.CELEBRATE)
            OutlinedButton(onClick = { onRepeat(); index = 0; answer = -1; checked = false; points = 0; recorded = false }) {
                Text("Repetir")
            }
        } else {
            if (question.scene.isNotBlank()) {
                LingoCard(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                    if (dialogueLine == null) Text(question.scene, style = MaterialTheme.typography.bodyLarge)
                    else {
                        if (": " in question.scene) Text(question.scene.substringBefore(": "), style = MaterialTheme.typography.labelLarge)
                        dialogueLine(index, question.scene.substringAfter(": "))
                    }
                }
                if (withAudio) {
                    val spokenLine = question.scene.substringAfter(": ").trim()
                    if (spokenLine.isNotBlank()) SpeechControls(courseId, spokenLine)
                }
            }
            Text("Etapa ${index + 1} de ${questions.size}", style = MaterialTheme.typography.labelLarge)
            LingoProgress((index + if (checked) 1 else 0).toFloat() / questions.size)
            Text(question.prompt, style = MaterialTheme.typography.titleMedium)
            if (!checked) {
                question.options.forEachIndexed { position, option ->
                    LessonOption(option, answer == position) { answer = position }
                }
                LingoAction(
                    "Conferir",
                    onClick = {
                        checked = true
                        if (answer == question.answerIndex) points++
                    },
                    enabled = answer >= 0
                )
            } else {
                val correct = answer == question.answerIndex
                LingoFeedbackBanner(
                    message = if (correct) question.feedback else "${question.feedback}\nResposta: ${question.options[question.answerIndex]}",
                    tone = if (correct) LingoTone.Success else LingoTone.Error
                )
                LingoAction(
                    if (index + 1 == questions.size) "Concluir" else "Continuar",
                    onClick = { index++; answer = -1; checked = false }
                )
            }
        }
    }
}

private data class HubDestination(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accentColor: androidx.compose.ui.graphics.Color,
    val onClick: () -> Unit
)

@Composable
private fun ImmersionHubDestinations(
    onListen: () -> Unit,
    onRead: () -> Unit,
    onWrite: () -> Unit,
    onConverse: () -> Unit,
    onSpeak: () -> Unit,
    onReview: () -> Unit
) {
    val tokens = LingoTokens.colors
    val destinations = listOf(
        HubDestination("Ouvir", "Lingo Radio", Icons.Filled.PlayArrow, tokens.sky, onListen),
        HubDestination("Ler", "Lingo Reader", Icons.AutoMirrored.Filled.List, tokens.grass, onRead),
        HubDestination("Escrever", "Writing Lab", Icons.Filled.Create, tokens.warning, onWrite),
        HubDestination("Conversar", "Aventuras", Icons.Filled.Email, tokens.coral, onConverse),
        HubDestination("Falar", "Fala e Shadowing", Icons.Filled.Call, tokens.info, onSpeak),
        HubDestination("Revisar", "Vocabulário", Icons.Filled.Refresh, MaterialTheme.colorScheme.primary, onReview)
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Central de Imersão",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() }
        )
        destinations.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { dest ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, LingoTokens.colors.tileBorder),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 76.dp)
                            .clickable(role = Role.Button, onClick = dest.onClick)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = dest.accentColor.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        dest.icon,
                                        contentDescription = null,
                                        tint = dest.accentColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(dest.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    dest.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
