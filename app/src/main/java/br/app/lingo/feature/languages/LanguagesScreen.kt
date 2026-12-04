package br.app.lingo.feature.languages

import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoAction
import br.app.lingo.core.LingoBadge
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoProgress
import br.app.lingo.core.LingoPuppy
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoStatusBadge
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import br.app.lingo.core.PuppyPose
import br.app.lingo.domain.learning.Lesson
import br.app.lingo.domain.learning.courseNames
import br.app.lingo.domain.learning.exercisesById
import br.app.lingo.domain.learning.learningLessons
import br.app.lingo.domain.learning.lessonsById
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class TrailSnapshot(
    val session: StudySession?,
    val stats: CourseStats,
    val completions: Map<String, Int>,
    val reviewCount: Int,
    val diagnostic: DiagnosticResult?
)

private fun LearningStore.trailSnapshot(course: String) = TrailSnapshot(
    session(course), stats(course), completionCounts(course), reviewIds(course).size, getDiagnostic(course)
)

private sealed interface TrailEntry {
    val key: String

    data class Chapter(val unit: String, val number: Int, val lessons: List<Lesson>) : TrailEntry {
        override val key get() = "chapter-$unit"
    }

    data class Node(
        val unit: String,
        val kind: TrailKind,
        val lesson: Lesson?,
        val position: Int,
        val last: Boolean
    ) : TrailEntry {
        override val key get() = lesson?.id ?: "$unit-$kind"
    }
}

private val earlyStations = listOf(TrailKind.STORY, TrailKind.DIALOGUE, TrailKind.LISTENING, TrailKind.SPEAKING)

private fun buildTrail(units: Map<String, List<Lesson>>): List<TrailEntry> = buildList {
    units.entries.forEachIndexed { index, (unit, lessons) ->
        add(TrailEntry.Chapter(unit, index + 1, lessons))
        val station = earlyStations.getOrNull(index)
        var position = 0
        lessons.forEachIndexed { lessonIndex, lesson ->
            add(TrailEntry.Node(unit, TrailKind.LESSON, lesson, position++, false))
            if (lessonIndex == minOf(1, lessons.lastIndex) && station != null) {
                add(TrailEntry.Node(unit, station, null, position++, false))
            }
        }
        add(TrailEntry.Node(unit, TrailKind.REVIEW, null, position, true))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanguagesScreen(
    db: SQLiteDatabase,
    resume: Boolean = false,
    openMemory: () -> Unit = {},
    openLibrary: () -> Unit = {},
    openSpeaking: () -> Unit = {},
    openImmersionSection: ((ImmersionSection) -> Unit)? = null
) {
    val store = remember(db) { LearningStore(db) }
    val scope = rememberCoroutineScope()
    val englishPath = rememberLazyListState()
    val spanishPath = rememberLazyListState()
    var englishAnchored by rememberSaveable { mutableStateOf(false) }
    var spanishAnchored by rememberSaveable { mutableStateOf(false) }
    var selectedCourse by rememberSaveable { mutableStateOf<String?>(null) }
    var page by rememberSaveable(resume) { mutableStateOf(if (resume) "resume" else "path") }
    var practiceExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedLessonId by rememberSaveable { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(store) {
        if (selectedCourse == null) {
            selectedCourse = withContext(Dispatchers.IO) { store.selectedCourse() }
        }
    }
    val course = selectedCourse
    if (course == null) {
        TrailLoading()
        return
    }

    var snapshot by remember(store, course) { mutableStateOf<TrailSnapshot?>(null) }
    LaunchedEffect(store, course) {
        snapshot = withContext(Dispatchers.IO) { store.trailSnapshot(course) }
    }
    val model = snapshot
    if (model == null) {
        TrailLoading()
        return
    }

    val pathState = if (course == "en") englishPath else spanishPath
    val session = model.session
    val active = session?.takeUnless { it.finished }
    val stats = model.stats
    val completions = model.completions
    val lessons = remember(course) { learningLessons.filter { it.courseId == course } }
    val units = remember(lessons) { lessons.groupBy { it.unit } }
    val entries = remember(units) { buildTrail(units) }
    val next = remember(lessons, completions) {
        lessons.firstOrNull { it.id !in completions } ?: lessons.first()
    }
    val trailComplete = stats.completedLessons >= lessons.size
    val anchorLesson = active?.lessonId?.let(lessonsById::get) ?: next
    val anchor = remember(entries, anchorLesson, active?.mode) {
        val lessonIndex = entries.indexOfFirst { it.key == anchorLesson.id }
        val chapterIndex = entries.indexOfFirst { it.key == "chapter-${anchorLesson.unit}" }
        // The practice tools and the resumable non-lesson session precede the chapter entries.
        when {
            active != null && active.mode != "lesson" -> 1
            lessonIndex - chapterIndex <= 2 -> chapterIndex.coerceAtLeast(0) + 2
            else -> lessonIndex + 1
        }
    }

    fun updateStudy(mutate: () -> Unit, onUpdated: (TrailSnapshot) -> Unit = {}) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val fresh = withContext(Dispatchers.IO) {
                    mutate()
                    store.trailSnapshot(course)
                }
                snapshot = fresh
                onUpdated(fresh)
            } finally {
                busy = false
            }
        }
    }

    fun start(mode: String, id: String?) {
        updateStudy({ store.start(course, mode, id) }) { fresh ->
            page = if (fresh.session != null) "session" else "path"
        }
    }

    fun requestStart(mode: String, id: String?) {
        if (busy) return
        if (active != null) {
            if (active.mode == mode && active.lessonId == id) page = "session"
            else pending = mode to id
        } else start(mode, id)
    }

    fun continueLesson(lesson: Lesson) {
        if (active?.lessonId == lesson.id) page = "session" else requestStart("lesson", lesson.id)
    }

    LaunchedEffect(page, course) {
        if (page == "resume") {
            if (active != null) page = "session" else start("lesson", next.id)
        }
    }
    BackHandler(enabled = page != "path") { if (!busy) page = "path" }

    when (page) {
        "resume" -> TrailLoading()
        "session" -> if (session != null) key(session.token) {
            StudyScreen(
                session = session,
                courseXp = stats.xp,
                unitProgress = session.lessonId?.let(lessonsById::get)?.let { lesson ->
                    units.getValue(lesson.unit).let { unit -> unit.count { it.id in completions } to unit.size }
                },
                nextTitle = next.title.takeIf { !trailComplete },
                onNext = { start("lesson", next.id) },
                grade = { correct -> updateStudy({ store.grade(session, correct) }) },
                gradeResult = { result ->
                    updateStudy({
                        val concept = result.conceptId ?: session.exercise?.resolvedConceptId
                        store.gradeWithResult(session, if (concept == result.conceptId) result else result.copy(conceptId = concept))
                    })
                },
                advance = { updateStudy({ store.advance(session) }) },
                back = { if (!busy) page = "path" }
            )
        }
        "history" -> StudyHistory(store, course) { page = "path" }
        "progress" -> ProgressView(stats, lessons.size, model.reviewCount) { page = "path" }
        else -> {
            LaunchedEffect(course) {
                val anchored = if (course == "en") englishAnchored else spanishAnchored
                if (!anchored) {
                    pathState.scrollToItem(anchor)
                    if (course == "en") englishAnchored = true else spanishAnchored = true
                }
            }
            Column(Modifier.fillMaxSize()) {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp).padding(top = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Idiomas",
                                modifier = Modifier.weight(1f).semantics { heading() },
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            LingoBadge("${stats.xp} XP", tone = LingoTone.Accent, icon = Icons.Default.Star)
                            TrailJumpButton("Início da trilha", Icons.Default.Home) {
                                scope.launch { pathState.animateScrollToItem(0) }
                            }
                            TrailJumpButton("Atividade atual", Icons.Default.LocationOn) {
                                if (active != null && active.mode != "lesson") page = "session"
                                else scope.launch { pathState.animateScrollToItem(anchor) }
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            courseNames.forEach { (id, name) ->
                                FilterChip(
                                    selected = course == id,
                                    onClick = {
                                        if (course != id && !busy) {
                                            busy = true
                                            scope.launch {
                                                try {
                                                    withContext(Dispatchers.IO) { store.selectCourse(id) }
                                                    selectedLessonId = null
                                                    selectedCourse = id
                                                } finally {
                                                    busy = false
                                                }
                                            }
                                        }
                                    },
                                    label = { Text(name) }
                                )
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TrailShortcut("Imersão", openLibrary)
                            TrailShortcut("Prática oral", openSpeaking)
                            TrailShortcut("Revisão e progresso") {
                                practiceExpanded = !practiceExpanded
                                if (practiceExpanded) scope.launch { pathState.animateScrollToItem(0) }
                            }
                        }
                    }
                }
                HorizontalDivider()
                BoxWithConstraints(
                    Modifier.weight(1f).widthIn(max = 620.dp).fillMaxWidth().align(Alignment.CenterHorizontally)
                ) {
                    val horizontalPadding = 16.dp
                    val trackWidth = maxWidth - horizontalPadding * 2
                    LazyColumn(
                        state = pathState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 5.dp)
                    ) {
                        item(key = "practice") {
                            if (practiceExpanded) {
                                PracticeActions(
                                    stats = stats,
                                    lessonCount = lessons.size,
                                    review = model.reviewCount,
                                    diagnostic = model.diagnostic,
                                    openMemory = openMemory,
                                    requestStart = { mode -> requestStart(mode, null) },
                                    progress = { page = "progress" },
                                    history = { page = "history" }
                                )
                            }
                        }
                        item(key = "non-lesson-session") {
                            if (active != null && active.mode != "lesson") {
                                val label = when (active.mode) {
                                    "review" -> "Revisão de erros"
                                    "concept" -> "Revisão por conceito"
                                    "practice" -> "Prática livre"
                                    else -> "Revisão cumulativa"
                                }
                                Surface(
                                    onClick = { page = "session" },
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                    shape = MaterialTheme.shapes.medium,
                                    color = LingoTokens.colors.warningContainer,
                                    contentColor = LingoTokens.colors.onWarningContainer
                                ) {
                                    Row(
                                        Modifier.defaultMinSize(minHeight = 48.dp).padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                                    ) {
                                        LingoPuppy(PuppyPose.ENCOURAGE, Modifier.size(42.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("Retomar · ${active.position + 1}/${active.ids.size}", style = MaterialTheme.typography.labelMedium)
                                        }
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                    }
                                }
                            }
                        }
                        items(items = entries, key = { it.key }, contentType = { if (it is TrailEntry.Chapter) "chapter" else "node" }) { entry ->
                            when (entry) {
                                is TrailEntry.Chapter -> TrailChapter(
                                    entry.unit, entry.number, entry.lessons.size,
                                    entry.lessons.count { it.id in completions },
                                    !trailComplete && entry.unit == anchorLesson.unit
                                )
                                is TrailEntry.Node -> {
                                    val lesson = entry.lesson
                                    val state = when {
                                        lesson == null -> TrailState.AVAILABLE
                                        active?.lessonId == lesson.id -> TrailState.ACTIVE
                                        lesson.id in completions -> TrailState.COMPLETE
                                        active == null && !trailComplete && lesson.id == next.id -> TrailState.NEXT
                                        else -> TrailState.AVAILABLE
                                    }
                                    TrailTrackNode(
                                        trackWidth = trackWidth,
                                        position = entry.position,
                                        last = entry.last,
                                        title = lesson?.title ?: entry.kind.label,
                                        kind = entry.kind,
                                        state = state,
                                        progress = active?.takeIf { state == TrailState.ACTIVE }?.let {
                                            (it.position + if (it.feedback == null) 0 else 1).toFloat() / it.ids.size
                                        },
                                        decorate = entry.position == 1 || (entry.position == 4 && entry.kind == TrailKind.LESSON),
                                        unit = entry.unit,
                                        onOpen = {
                                            when (entry.kind) {
                                                TrailKind.LESSON -> selectedLessonId = requireNotNull(lesson).id
                                                TrailKind.REVIEW -> requestStart("unit", entry.unit)
                                                TrailKind.SPEAKING -> openSpeaking()
                                                TrailKind.STORY, TrailKind.DIALOGUE, TrailKind.LISTENING -> {
                                                    val section = when (entry.kind) {
                                                        TrailKind.STORY -> ImmersionSection.STORIES
                                                        TrailKind.DIALOGUE -> ImmersionSection.DIALOGUES
                                                        else -> ImmersionSection.LISTENING
                                                    }
                                                    openImmersionSection?.invoke(section) ?: openLibrary()
                                                }
                                            }
                                        },
                                        onContinue = { lesson?.let(::continueLesson) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedLessonId?.let(lessonsById::get)?.let { lesson ->
        val count = completions[lesson.id] ?: 0
        val running = active?.takeIf { it.lessonId == lesson.id }
        val action = when {
            running != null -> "Retomar"
            count > 0 -> "Praticar novamente"
            else -> "Começar lição"
        }
        AlertDialog(
            onDismissRequest = { selectedLessonId = null },
            title = { Text(lesson.title, Modifier.semantics { heading() }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (running != null) Text("Em andamento · ${running.position + 1}/${running.ids.size}")
                    else if (count > 0) Text("Concluída $count ×")
                    Text(lesson.goal)
                }
            },
            confirmButton = {
                LingoAction(action, onClick = {
                    selectedLessonId = null
                    continueLesson(lesson)
                }, enabled = !busy)
            },
            dismissButton = {
                TextButton(onClick = { selectedLessonId = null }) { Text("Fechar") }
            }
        )
    }

    pending?.let { (mode, id) ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Começar outra atividade?") },
            text = { Text("Os exercícios respondidos já estão no histórico. A nova atividade ocupará o lugar da sessão em andamento.") },
            confirmButton = {
                TextButton(enabled = !busy, onClick = { pending = null; start(mode, id) }) { Text("Começar") }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text("Voltar") }
            }
        )
    }
}

@Composable
private fun TrailLoading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrailJumpButton(label: String, icon: ImageVector, jump: () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState()
    ) {
        IconButton(onClick = jump) { Icon(icon, contentDescription = label) }
    }
}

@Composable
private fun TrailShortcut(label: String, open: () -> Unit) {
    TextButton(
        onClick = open,
        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        contentPadding = PaddingValues(horizontal = 7.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PracticeActions(
    stats: CourseStats,
    lessonCount: Int,
    review: Int,
    diagnostic: DiagnosticResult?,
    openMemory: () -> Unit,
    requestStart: (String) -> Unit,
    progress: () -> Unit,
    history: () -> Unit
) {
    LingoCard {
        Text("${stats.completedLessons} de $lessonCount lições · Nível ${stats.level}")
        LingoProgress(stats.completedLessons.toFloat() / lessonCount, Modifier.fillMaxWidth())
        if (diagnostic != null) {
            LingoStatusBadge(
                text = "Unidade sugerida pelo diagnóstico: ${diagnostic.suggestedUnit}",
                tone = LingoTone.Info,
                icon = Icons.Default.Info
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = openMemory) { Text("Vocabulário") }
            OutlinedButton(onClick = { requestStart("review") }, enabled = review > 0) { Text("Revisar erros ($review)") }
            OutlinedButton(onClick = { requestStart("mixed") }) { Text("Revisão mista") }
            OutlinedButton(onClick = { requestStart("practice") }) { Text("Prática livre") }
            TextButton(onClick = progress) { Text("Conquistas") }
            TextButton(onClick = history) { Text("Histórico") }
        }
    }
}


@Composable
private fun ProgressView(stats: CourseStats, lessonCount: Int, errors: Int, back: () -> Unit) {
    val achievements = listOf(
        "Primeira lição" to (stats.completedLessons >= 1),
        "Três lições diferentes" to (stats.completedLessons >= 3),
        "Dez lições concluídas" to (stats.completedLessons >= 10),
        "Trilha completa" to (stats.completedLessons == lessonCount),
        "Dez respostas certas" to (stats.correct >= 10),
        "Cem respostas certas" to (stats.correct >= 100)
    )
    LazyColumn(
        contentPadding = PaddingValues(LingoTokens.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(LingoTokens.spacing.md)
    ) {
        item {
            TextButton(onClick = back, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text("Voltar à trilha")
            }
        }
        item {
            Text(
                text = "Seu progresso",
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
        }
        item {
            LingoCard {
                LingoPuppy(pose = if (stats.completedLessons > 0) PuppyPose.PROUD else PuppyPose.ENCOURAGE, modifier = Modifier.size(76.dp))
                Text("Nível ${stats.level} · ${stats.xp} XP", style = MaterialTheme.typography.titleMedium)
                Text("Sequência de estudo: ${stats.streak} dia(s)")
                Text("${stats.correct} acertos em ${stats.attempts} tentativas")
                Text("$errors exercícios pendentes para revisar")
            }
        }
        item(key = "achievements-header") { LingoSectionHeader(title = "Conquistas") }
        items(achievements, key = { it.first }) { (name, earned) ->
            LingoCard(contentPadding = PaddingValues(LingoTokens.spacing.md)) {
                ListItem(
                    headlineContent = { Text(name) },
                    supportingContent = { Text(if (earned) "Conquistada" else "Em andamento") },
                    trailingContent = {
                        LingoStatusBadge(
                            text = if (earned) "Conquistada" else "Em andamento",
                            tone = if (earned) LingoTone.Success else LingoTone.Neutral
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun StudyHistory(store: LearningStore, course: String, back: () -> Unit) {
    var limit by rememberSaveable { mutableIntStateOf(40) }
    var rows by remember(course) { mutableStateOf<List<ActivityRow>>(emptyList()) }
    LaunchedEffect(store, course, limit) {
        rows = withContext(Dispatchers.IO) { store.history(course, limit + 1) }
    }
    val whenFormat = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm", Locale.forLanguageTag("pt-BR")) }
    LazyColumn(
        contentPadding = PaddingValues(LingoTokens.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            TextButton(onClick = back, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text("Voltar à trilha")
            }
        }
        item {
            Text(
                text = "Histórico de ${courseNames[course]}",
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium
            )
        }
        if (rows.isEmpty()) {
            item {
                LingoCard {
                    LingoPuppy(pose = PuppyPose.SLEEP, modifier = Modifier.size(76.dp))
                    Text("Seus exercícios e lições vão aparecer aqui após a primeira resposta.")
                }
            }
        }
        itemsIndexed(rows.take(limit), key = { idx, row -> "${row.isLesson}-${row.key}-${row.time}-$idx" }) { _, row ->
            val exercise = exercisesById[row.key]
            val title = if (row.isLesson) lessonsById[row.key]?.title ?: row.key
            else exercise?.phrase?.target ?: row.key
            ListItem(
                headlineContent = { Text(title) },
                supportingContent = {
                    val action = if (row.isLesson) "Lição concluída" else if (row.correct) "Acerto" else "Erro"
                    Text("$action · ${Instant.ofEpochMilli(row.time).atZone(ZoneId.systemDefault()).format(whenFormat)}")
                }
            )
        }
        if (rows.size > limit) {
            item {
                TextButton(onClick = { limit += 40 }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text("Carregar anteriores")
                }
            }
        }
    }
}
