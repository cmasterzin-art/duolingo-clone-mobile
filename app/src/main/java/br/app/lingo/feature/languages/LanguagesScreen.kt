package br.app.lingo.feature.languages

import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import br.app.lingo.domain.learning.exercisesById
import br.app.lingo.domain.learning.learningLessons
import br.app.lingo.domain.learning.lessonsById
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    var course by rememberSaveable { mutableStateOf(store.selectedCourse()) }
    var page by rememberSaveable(resume) { mutableStateOf(if (resume) "resume" else "path") }
    var revision by remember { mutableIntStateOf(0) }
    val session = remember(course, revision) { store.session(course) }
    val stats = remember(course, revision) { store.stats(course) }
    val completions = remember(course, revision) { store.completionCounts(course) }
    val review = remember(course, revision) { store.reviewIds(course) }
    val diagnostic = remember(course, revision) { store.getDiagnostic(course) }
    val lessons = remember(course) { learningLessons.filter { it.courseId == course } }
    val groupedUnits = remember(lessons) { lessons.groupBy { it.unit } }
    val next = remember(lessons, completions) {
        lessons.firstOrNull { it.id !in completions } ?: lessons.first()
    }
    val trailComplete = stats.completedLessons == lessons.size
    val focusedUnit = session?.takeUnless { it.finished }?.lessonId?.let(lessonsById::get)?.unit ?: next.unit
    val pathState = rememberLazyListState()
    var practiceExpanded by rememberSaveable { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pair<String, String?>?>(null) }

    fun start(mode: String, id: String?) {
        store.start(course, mode, id)
        revision++
        page = "session"
    }

    fun requestStart(mode: String, id: String?) {
        if (session != null && !session.finished) {
            if (session.mode == mode && session.lessonId == id) page = "session"
            else pending = mode to id
        } else start(mode, id)
    }

    LaunchedEffect(page) {
        if (page == "resume") {
            if (session != null && !session.finished) page = "session"
            else start("lesson", next.id)
        }
    }
    BackHandler(enabled = page != "path") { page = "path" }

    when (page) {
        "resume" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        "session" -> if (session != null) key(session.token) {
            StudyScreen(
                session = session,
                courseXp = stats.xp,
                unitProgress = session.lessonId?.let(lessonsById::get)?.let { lesson ->
                    groupedUnits.getValue(lesson.unit).let { unit -> unit.count { it.id in completions } to unit.size }
                },
                nextTitle = next.title.takeIf { !trailComplete },
                onNext = { start("lesson", next.id) },
                grade = { correct -> store.grade(session, correct); revision++ },
                advance = { store.advance(session); revision++ },
                back = { page = "path" },
                onGradeResult = { result ->
                    val currentExercise = session.exercise
                    if (currentExercise != null && !result.accepted && result.errorCategory != null) {
                        store.recordErrorLog(
                            course = session.course,
                            exerciseId = currentExercise.id,
                            category = result.errorCategory,
                            conceptId = result.conceptId ?: currentExercise.resolvedConceptId
                        )
                    }
                }
            )
        }

        "history" -> StudyHistory(store, course) { page = "path" }
        "progress" -> ProgressView(stats, lessons.size, review.size) { page = "path" }

        else -> LazyColumn(
            state = pathState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = LingoTokens.spacing.xl, vertical = LingoTokens.spacing.lg)
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Idiomas",
                            modifier = Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        LingoBadge(text = "${stats.xp} XP", tone = LingoTone.Accent, icon = Icons.Default.Star)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        courseNames.forEach { (id, name) ->
                            FilterChip(
                                selected = course == id,
                                onClick = {
                                    store.selectCourse(id)
                                    course = id
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                label = { Text(name) }
                            )
                        }
                    }
                }
            }

            item(key = "hero") {
                val fontScale = LocalDensity.current.fontScale
                val active = session?.takeUnless { it.finished }
                val activeTitle = active?.lessonId?.let(lessonsById::get)?.title ?: when (active?.mode) {
                    "review" -> "Revisão de erros"
                    "practice" -> "Prática livre"
                    "concept" -> "Revisão por conceito"
                    "mixed", "unit" -> "Revisão cumulativa"
                    else -> next.title
                }
                val colors = LingoTokens.colors
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = MaterialTheme.shapes.large,
                    color = colors.heroBg,
                    contentColor = colors.heroOnBg
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val resumeLabel = when {
                                    active != null -> "Em andamento"
                                    trailComplete -> "Trilha concluída"
                                    else -> "Próxima lição"
                                }
                                Text(resumeLabel, style = MaterialTheme.typography.labelLarge, color = colors.heroAccent)
                                Text(activeTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    if (active != null) "Exercício ${active.position + 1} de ${active.ids.size}" else next.goal,
                                    color = colors.heroMuted,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (fontScale < 1.8f) {
                                LingoPuppy(
                                    pose = if (trailComplete) PuppyPose.PROUD else PuppyPose.ENCOURAGE,
                                    modifier = Modifier.size(if (fontScale >= 1.3f) 51.dp else 87.dp)
                                )
                            }
                        }
                        LingoAction(
                            text = when {
                                active != null -> "Retomar"
                                trailComplete -> "Praticar de novo"
                                else -> "Começar lição"
                            },
                            onClick = { if (active != null) page = "session" else start("lesson", next.id) },
                            modifier = Modifier.fillMaxWidth(),
                            icon = Icons.Default.PlayArrow,
                            containerColor = colors.heroAccent,
                            contentColor = colors.heroOnAccent
                        )
                    }
                }
            }

            item(key = "quick-actions") {
                FlowRow(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(onClick = openLibrary, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Imersão", modifier = Modifier.padding(start = 6.dp))
                    }
                    OutlinedButton(onClick = openSpeaking, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Prática oral", modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }

            item(key = "practice") {
                Column(Modifier.padding(vertical = 4.dp)) {
                    TextButton(
                        onClick = { practiceExpanded = !practiceExpanded },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            if (practiceExpanded) "Ocultar práticas e progresso" else "Revisão e progresso",
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        Icon(
                            if (practiceExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null
                        )
                    }
                    if (practiceExpanded) {
                        LingoCard {
                            Text("${stats.completedLessons} de ${lessons.size} lições · Nível ${stats.level}")
                            LingoProgress(stats.completedLessons.toFloat() / lessons.size, Modifier.fillMaxWidth())
                            if (diagnostic != null) {
                                LingoStatusBadge(
                                    text = "Unidade sugerida pelo diagnóstico: ${diagnostic.suggestedUnit}",
                                    tone = LingoTone.Info,
                                    icon = Icons.Default.Info
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = openMemory, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                                    Text("Vocabulário")
                                }
                                OutlinedButton(
                                    onClick = { requestStart("review", null) },
                                    enabled = review.isNotEmpty(),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) { Text("Revisar erros (${review.size})") }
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
                    TrailLesson(
                        lesson = lesson,
                        routePosition = index,
                        lastInChapter = index == rows.lastIndex,
                        timesCompleted = completions[lesson.id] ?: 0,
                        active = session?.let { !it.finished && it.lessonId == lesson.id } == true,
                        recommended = !trailComplete && next.id == lesson.id,
                        onClick = { requestStart("lesson", lesson.id) }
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
        }
    }

    pending?.let { (mode, id) ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Começar outra atividade?") },
            text = { Text("Os exercícios respondidos já estão no histórico. A nova atividade ocupará o lugar da sessão em andamento.") },
            confirmButton = {
                TextButton(onClick = { pending = null; start(mode, id) }) { Text("Começar") }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text("Voltar") }
            }
        )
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
    val rows = remember(course, limit) { store.history(course, limit + 1) }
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
