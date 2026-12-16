package br.app.lingo.feature.languages

import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import br.app.lingo.core.LingoTile
import br.app.lingo.core.TileState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.animation.AnimatedVisibility
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoAction
import br.app.lingo.core.LingoProgress
import br.app.lingo.core.LingoPuppy
import br.app.lingo.core.PuppyPose
import br.app.lingo.core.LingoBadge
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoStatusBadge
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import br.app.lingo.domain.learning.courseNames
import br.app.lingo.domain.learning.GradeResult
import br.app.lingo.domain.learning.exercisesById
import br.app.lingo.domain.learning.learningLessons
import br.app.lingo.domain.learning.lessonsById
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class LanguageView(
    val course: String,
    val session: StudySession?,
    val stats: CourseStats,
    val daily: DailySnapshot,
    val soundsOn: Boolean,
    val completions: Map<String, Int>,
    val review: List<String>,
    val diagnostic: DiagnosticResult?
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanguagesScreen(
    db: SQLiteDatabase,
    day: java.time.LocalDate = java.time.LocalDate.now(),
    resume: Boolean = false,
    openMemory: () -> Unit = {},
    openLibrary: () -> Unit = {},
    openSpeaking: () -> Unit = {},
    openAdventures: () -> Unit = {},
    openImmersionSection: ((ImmersionSection) -> Unit)? = null,
    onImmersiveChange: (Boolean) -> Unit = {}
) {
    val store = remember(db) { LearningStore(db) }
    val daily = remember(db) { DailyProgress(db) }
    val scope = rememberCoroutineScope()
    var page by rememberSaveable(resume) { mutableStateOf(if (resume) "resume" else "path") }
    var revision by remember { mutableIntStateOf(0) }
    var loaded by remember(db) { mutableStateOf<LanguageView?>(null) }
    var busy by remember(db) { mutableStateOf(false) }
    fun load(): LanguageView {
        val selected = store.selectedCourse()
        return LanguageView(
            selected, store.session(selected), store.stats(selected, day), daily.snapshot(day),
            daily.soundsEnabled(), store.completionCounts(selected), store.reviewIds(selected),
            store.getDiagnostic(selected)
        )
    }
    LaunchedEffect(db, day, revision) {
        loaded = withContext(Dispatchers.IO) { load() }
    }
    val view = loaded
    if (view == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val (course, session, stats, today, soundsOn, completions, review, diagnostic) = view
    fun update(openSession: Boolean = false, action: () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val nextView = withContext(Dispatchers.IO) {
                    action()
                    load()
                }
                loaded = nextView
                if (openSession && nextView.session != null) page = "session"
            } finally {
                busy = false
            }
        }
    }
    val lessons = remember(course) { learningLessons.filter { it.courseId == course } }
    val groupedUnits = remember(lessons) { lessons.groupBy { it.unit } }
    val next = remember(lessons, completions) {
        lessons.firstOrNull { it.id !in completions } ?: lessons.first()
    }
    val trailComplete = stats.completedLessons == lessons.size
    val focusedUnit = session?.takeUnless { it.finished }?.lessonId?.let(lessonsById::get)?.unit ?: next.unit
    var practiceExpanded by rememberSaveable { mutableStateOf(false) }
    var expandedLesson by rememberSaveable(course) { mutableStateOf<String?>(null) }
    var pending by rememberSaveable(course) { mutableStateOf<Pair<String, String?>?>(null) }
    val activeSession = session?.takeUnless { it.finished }

    fun start(mode: String, id: String?) {
        update(openSession = true) {
            when (mode) {
                "adaptive", "difficulties" -> store.startAdaptive(course, id?.toInt(), mode == "difficulties")
                else -> store.start(course, mode, id)
            }
        }
    }

    fun requestStart(mode: String, id: String?) {
        if (activeSession != null) {
            if (activeSession.mode == mode && activeSession.lessonId == id && mode != "concept") page = "session"
            else pending = mode to id
        } else start(mode, id)
    }

    LaunchedEffect(page) {
        if (page == "resume") {
            if (session != null && !session.finished) page = "session"
            else start("lesson", next.id)
        }
    }
    fun back() { page = if (page == "difficulties") "adaptive" else "path" }
    BackHandler(enabled = page != "path") { back() }
    val immersive = page == "session" || page == "resume"
    LaunchedEffect(immersive) { onImmersiveChange(immersive) }
    val immersiveNow by rememberUpdatedState(immersive)
    // Only the screen that hid the tab bar may bring it back, so a fading-out copy cannot undo it.
    DisposableEffect(Unit) { onDispose { if (immersiveNow) onImmersiveChange(false) } }

    // Restore the user's position on return. Only a new course needs an initial target.
    val pathState = key(course) {
        val initialIndex = remember {
            val preceding = groupedUnits.keys.takeWhile { it != focusedUnit }
            if (preceding.isEmpty()) 0 else {
                // Header, practice, immersion stations and optional review.
                val extra = if (activeSession != null && activeSession.lessonId == null) 1 else 0
                3 + extra + preceding.sumOf { 1 + groupedUnits.getValue(it).size }
            }
        }
        rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    }

    when (page) {
        "resume" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        "session" -> if (session != null) key(session.token) {
            var graded: GradeResult? = null
            StudyScreen(
                db = db,
                session = session,
                courseXp = stats.xp,
                daily = today,
                soundsOn = soundsOn,
                unitProgress = session.lessonId?.let(lessonsById::get)?.let { lesson ->
                    groupedUnits.getValue(lesson.unit).let { unit -> unit.count { it.id in completions } to unit.size }
                },
                nextTitle = next.title.takeIf { !trailComplete },
                onNext = { start("lesson", next.id) },
                grade = { correct, seconds ->
                    val result = graded
                    update {
                        if (result == null) store.grade(session, correct, seconds = seconds)
                        else store.gradeWithResult(session, result, seconds = seconds)
                    }
                },
                advance = { update { store.advance(session) } },
                back = { page = "path" },
                onGradeResult = { graded = it }
            )
        }

        "words" -> PersonalWordsScreen(db, course) { page = "path" }
        "adaptive", "difficulties" -> key(page) {
            AdaptiveScreen(
                store, course, focusOnly = page == "difficulties", onBack = ::back,
                onDifficulties = { page = "difficulties" },
                onStart = { minutes -> requestStart(page, minutes?.toString()) }
            )
        }
        "history" -> StudyHistory(store, course) { page = "path" }
        "progress" -> ProgressView(stats, lessons.size, review.size) { page = "path" }

        else -> LazyColumn(
            state = pathState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = LingoTokens.spacing.lg, vertical = LingoTokens.spacing.md)
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    LingoStatusBar(courseId = course, daily = today, courseXp = stats.xp, leading = {
                        Text("Idiomas", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
                    })
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.selectableGroup()) {
                        courseNames.forEach { (id, name) ->
                            LingoTile(
                                onClick = {
                                    if (course != id) update { store.selectCourse(id) }
                                },
                                modifier = Modifier.weight(1f).semantics { selected = course == id },
                                state = if (course == id) TileState.Selected else TileState.Idle,
                                role = Role.Tab,
                                contentDescription = name
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CourseBadge(id, size = 28)
                                    Text(
                                        name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (course == id) LingoTokens.colors.onSkyContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    val missionDay = day
                    var missionsDone by remember { mutableIntStateOf(0) }
                    LaunchedEffect(revision, missionDay) {
                        missionsDone = withContext(Dispatchers.IO) { br.app.lingo.feature.engagement.missionsDoneCount(db, missionDay) }
                    }
                    var showMissions by rememberSaveable { mutableStateOf(false) }
                    LingoTile(
                        onClick = { showMissions = !showMissions },
                        contentDescription = "Missões do dia, $missionsDone de 3 concluídas"
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            br.app.lingo.feature.engagement.ChestArt(Modifier.size(30.dp), open = false, animate = false)
                            Text("Missões do dia", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            Text(
                                "$missionsDone/3",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (missionsDone == 3) LingoTokens.colors.grass else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    AnimatedVisibility(showMissions) {
                        br.app.lingo.feature.engagement.MissionsCard(db, missionDay, soundsOn, onChanged = { revision++ })
                    }
                }
            }

            if (activeSession != null && activeSession.lessonId == null) {
                item(key = "resume-review") {
                    val title = when (activeSession.mode) {
                        "adaptive" -> "Estudo personalizado"
                        "difficulties" -> "Minhas dificuldades"
                        "review" -> "Revisão de erros"
                        "practice" -> "Prática livre"
                        "concept" -> "Revisão por conceito"
                        else -> "Revisão cumulativa"
                    }
                    LingoCard(modifier = Modifier.padding(top = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            LingoPuppy(PuppyPose.REVIEW, Modifier.size(64.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Em andamento", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(title, style = MaterialTheme.typography.titleLarge)
                                Text("Exercício ${activeSession.position + 1} de ${activeSession.ids.size}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        LingoAction("Continuar", onClick = { page = "session" }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            item(key = "practice") {
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LingoTile(
                            onClick = { page = "adaptive" },
                            modifier = Modifier.weight(1.7f),
                            fill = LingoTokens.colors.skyContainer,
                            contentDescription = "Estudo personalizado"
                        ) {
                            Text("Estudo personalizado",
                                Modifier.align(Alignment.Center).padding(12.dp).defaultMinSize(minHeight = 24.dp),
                                style = MaterialTheme.typography.titleSmall, color = LingoTokens.colors.onSkyContainer)
                        }
                        LingoTile(
                            onClick = { page = "words" }, modifier = Modifier.weight(1f),
                            contentDescription = "Palavras"
                        ) {
                            Text("Palavras", Modifier.align(Alignment.Center).padding(12.dp).defaultMinSize(minHeight = 24.dp),
                                style = MaterialTheme.typography.titleSmall, color = LingoTokens.colors.info)
                        }
                    }
                    LingoTile(
                        onClick = openAdventures,
                        modifier = Modifier.fillMaxWidth(),
                        fill = LingoTokens.colors.successContainer,
                        contentDescription = "Lingo Adventures: diálogos ramificados offline"
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp).defaultMinSize(minHeight = 28.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Lingo Adventures",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = LingoTokens.colors.onSuccessContainer
                                )
                                Text(
                                    "Diálogos ramificados em situações reais",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LingoTokens.colors.onSuccessContainer.copy(alpha = 0.85f)
                                )
                            }
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = LingoTokens.colors.onSuccessContainer
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PracticeTile(
                            label = if (review.isEmpty()) "Erros" else "Erros (${review.size})",
                            icon = Icons.Default.Refresh,
                            tint = LingoTokens.colors.coral,
                            enabled = review.isNotEmpty(),
                            description = if (review.isEmpty()) "Nenhum erro para revisar" else "Revisar ${review.size} erros",
                            modifier = Modifier.weight(1f)
                        ) { requestStart("review", null) }
                        PracticeTile("Cartões", Icons.Default.Star, LingoTokens.colors.goldInk, description = "Vocabulário", modifier = Modifier.weight(1f), onClick = openMemory)
                        PracticeTile("Fala", Icons.Default.Call, LingoTokens.colors.sky, description = "Prática oral", modifier = Modifier.weight(1f), onClick = openSpeaking)
                        PracticeTile("Imersão", Icons.AutoMirrored.Filled.List, unitColor(1), modifier = Modifier.weight(1f), onClick = openLibrary)
                    }
                    TextButton(
                        onClick = { practiceExpanded = !practiceExpanded },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            if (practiceExpanded) "Ocultar mais opções" else "Mais treinos e progresso",
                            modifier = Modifier.padding(end = 4.dp),
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            if (practiceExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null
                        )
                    }
                    if (practiceExpanded) {
                        LingoCard {
                            Text("${stats.completedLessons} de ${lessons.size} lições, nível ${stats.level}", style = MaterialTheme.typography.titleMedium)
                            LingoProgress(stats.completedLessons.toFloat() / lessons.size, Modifier.fillMaxWidth())
                            if (diagnostic != null) {
                                LingoStatusBadge(
                                    text = "Unidade sugerida pelo diagnóstico: ${diagnostic.suggestedUnit}",
                                    tone = LingoTone.Info,
                                    icon = Icons.Default.Info
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { requestStart("mixed", null) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) { Text("Revisão mista") }
                                OutlinedButton(
                                    onClick = { requestStart("practice", null) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) { Text("Prática livre") }
                                TextButton(
                                    onClick = { page = "progress" },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) { Text("Conquistas") }
                                TextButton(
                                    onClick = { page = "history" },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) { Text("Histórico") }
                            }
                        }
                    }
                }
            }

            groupedUnits.entries.forEachIndexed { unitIndex, (unit, rows) ->
                item(key = "unit-$unit", contentType = "chapter") {
                    TrailChapter(
                        unit = unit,
                        number = unitIndex + 1,
                        total = rows.size,
                        done = rows.count { (completions[it.id] ?: 0) > 0 },
                        current = !trailComplete && focusedUnit == unit,
                        review = { requestStart("unit", unit) }
                    )
                }
                itemsIndexed(rows, key = { _, lesson -> lesson.id }, contentType = { _, _ -> "lesson" }) { index, lesson ->
                    val isActive = activeSession?.lessonId == lesson.id
                    TrailLesson(
                        lesson = lesson,
                        unitIndex = unitIndex,
                        routePosition = index,
                        chapterSize = rows.size,
                        timesCompleted = completions[lesson.id] ?: 0,
                        active = isActive,
                        recommended = activeSession?.lessonId == null && !trailComplete && next.id == lesson.id,
                        activeProgress = if (isActive) activeSession.position.toFloat() / activeSession.ids.size else 0f,
                        expanded = expandedLesson == lesson.id,
                        onToggle = { expandedLesson = if (expandedLesson == lesson.id) null else lesson.id },
                        onStart = {
                            expandedLesson = null
                            requestStart("lesson", lesson.id)
                        }
                    )
                }
                if (unitIndex == 0) {
                    item(key = "immersion-stations") {
                        TrailImmersionStations(
                            openSection = { section -> openImmersionSection?.invoke(section) ?: openLibrary() }
                        )
                    }
                }
            }
            item(key = "trail-end") { Spacer(Modifier.height(24.dp)) }
        }
    }

    pending?.let { (mode, id) ->
        ConfirmSessionReplacement(
            onDismiss = { pending = null },
            onConfirm = { pending = null; start(mode, id) }
        )
    }
}

@Composable
internal fun ConfirmSessionReplacement(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Começar outra atividade?") },
        text = { Text("Os exercícios respondidos já estão no histórico. A nova atividade ocupará o lugar da sessão em andamento.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Começar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Voltar") } }
    )
}

@Composable
internal fun PracticeTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String = label,
    onClick: () -> Unit
) {
    LingoTile(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        state = if (enabled) TileState.Idle else TileState.Disabled,
        contentDescription = description
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (enabled) tint else MaterialTheme.colorScheme.outline, modifier = Modifier.size(24.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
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
    var history by remember(store, course) { mutableStateOf<List<ActivityRow>?>(null) }
    LaunchedEffect(store, course, limit) {
        history = withContext(Dispatchers.IO) { store.history(course, limit + 1) }
    }
    val rows = history ?: return
    val entries = remember(rows, limit) {
        val duplicates = mutableMapOf<ActivityRow, Int>()
        rows.take(limit).map { row ->
            val occurrence = duplicates.getOrDefault(row, 0)
            duplicates[row] = occurrence + 1
            "${row.isLesson}-${row.key}-${row.time}-${row.correct}-$occurrence" to row
        }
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
        items(entries, key = { it.first }) { (_, row) ->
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
