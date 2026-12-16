package br.app.lingo

import android.database.sqlite.SQLiteDatabase
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.app.lingo.core.*
import br.app.lingo.domain.learning.courseNames
import br.app.lingo.domain.learning.learningLessons
import br.app.lingo.domain.learning.lessonsById
import br.app.lingo.domain.nutrition.Nutrition
import br.app.lingo.feature.languages.CourseStats
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.languages.CourseBadge
import br.app.lingo.feature.languages.DailyProgress
import br.app.lingo.feature.languages.DailySnapshot
import br.app.lingo.feature.languages.LingoStatusBar
import br.app.lingo.feature.languages.PracticeTile
import br.app.lingo.feature.languages.StreakCard
import br.app.lingo.feature.engagement.MissionsCard
import androidx.compose.foundation.background
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.graphics.Color
import br.app.lingo.feature.memory.MemoryStore
import br.app.lingo.feature.nutrition.MealDiary
import br.app.lingo.feature.nutrition.categoryNames
import br.app.lingo.feature.nutrition.consumedTotals
import br.app.lingo.feature.nutrition.mainCategories
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val brazil = Locale.forLanguageTag("pt-BR")
private val homeDateFormat = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", brazil)

private data class HomeCourse(val id: String, val name: String, val stats: CourseStats, val lessons: Int)
private data class HomeStudy(
    val courseId: String,
    val courseXp: Int,
    val course: String,
    val title: String,
    val resume: Boolean,
    val due: Int,
    val courses: List<HomeCourse>
)
private data class HomeMenu(val next: String, val consumed: Int, val plannedKcal: String, val consumedKcal: String)
private data class HomeSnapshot(val study: HomeStudy, val menu: HomeMenu, val daily: DailySnapshot)

private fun readHome(db: SQLiteDatabase, date: LocalDate): HomeSnapshot {
    val store = LearningStore(db)
    val course = store.selectedCourse()
    val session = store.session(course)?.takeUnless { it.finished }
    val lessons = learningLessons.filter { it.courseId == course }
    val finished = store.completionCounts(course)
    val next = lessons.firstOrNull { it.id !in finished }
    val title = session?.lessonId?.let(lessonsById::get)?.title ?: when (session?.mode) {
        "adaptive" -> "Estudo personalizado"
        "difficulties" -> "Minhas dificuldades"
        "review" -> "Revisão de erros"
        "practice" -> "Prática livre"
        "concept" -> "Revisão por conceito"
        "mixed", "unit" -> "Revisão cumulativa"
        else -> next?.title ?: "Revisitar ${lessons.first().title}"
    }
    val memory = MemoryStore(db)
    val courseStats = courseNames.map { (id, name) ->
        HomeCourse(id, name, store.stats(id, date), learningLessons.count { it.courseId == id })
    }
    val study = HomeStudy(
        course,
        courseStats.first { it.id == course }.stats.xp,
        courseNames.getValue(course),
        title,
        session != null,
        memory.dueCount(memory.cards(course)),
        courseStats
    )
    val rows = MealDiary(db).day(date)
    val main = rows.filter { it.category in mainCategories }
    val pending = main.firstOrNull { it.consumed == null }
    val nextMeal = when {
        pending != null -> "${categoryNames[pending.category]} · ${pending.planned.name}"
        main.size < mainCategories.size -> "Há refeições sem sugestão para os filtros atuais."
        else -> "Todas as refeições principais foram registradas."
    }
    val planned = rows.takeIf { it.isNotEmpty() }
        ?.let { Nutrition.totals(it.flatMap { row -> row.planned.ingredients }) }
        ?.getOrNull(0)?.let { "${Nutrition.format(it, 0)} kcal" } ?: "—"
    val consumed = if (rows.any { it.consumed != null }) {
        "${Nutrition.format(consumedTotals(rows)[0], 0)} kcal"
    } else "—"
    return HomeSnapshot(study, HomeMenu(nextMeal, main.count { it.consumed != null }, planned, consumed), DailyProgress(db).snapshot(date))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    db: SQLiteDatabase,
    date: LocalDate,
    study: () -> Unit,
    meals: () -> Unit,
    openTrail: () -> Unit,
    openMemory: () -> Unit,
    openImmersion: () -> Unit,
    openSpeaking: () -> Unit
) {
    var snapshot by remember(db, date) { mutableStateOf<HomeSnapshot?>(null) }
    var revision by remember { mutableStateOf(0) }
    val soundsOn = remember(db) { DailyProgress(db).soundsEnabled() }
    LaunchedEffect(db, date, revision) {
        snapshot = withContext(Dispatchers.IO) { readHome(db, date) }
    }
    val hour = remember { java.time.LocalTime.now().hour }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        snapshot?.let { data ->
            LingoStatusBar(courseId = data.study.courseId, daily = data.daily, courseXp = data.study.courseXp)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                remember(date) { date.format(homeDateFormat).replaceFirstChar { it.titlecase(brazil) } },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                when (hour) {
                    in 5..11 -> "Bom dia!"
                    in 12..17 -> "Boa tarde!"
                    else -> "Boa noite!"
                },
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineLarge
            )
        }

        snapshot?.let { data ->
            StudyHero(data.study, study)
            DailyGoalCard(data.daily)
            MissionsCard(db, date, soundsOn, onChanged = { revision++ })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PracticeTile("Trilha", Icons.Default.Star, LingoTokens.colors.grass, modifier = Modifier.weight(1f), onClick = openTrail)
                PracticeTile("Imersão", Icons.AutoMirrored.Filled.List, LingoTokens.colors.unitColors[1], modifier = Modifier.weight(1f), onClick = openImmersion)
                PracticeTile("Fala", Icons.Default.Call, LingoTokens.colors.sky, description = "Prática oral", modifier = Modifier.weight(1f), onClick = openSpeaking)
                PracticeTile(
                    if (data.study.due == 0) "Cartões" else "Cartões (${data.study.due})",
                    Icons.Default.Refresh,
                    LingoTokens.colors.flame,
                    description = if (data.study.due == 0) "Vocabulário" else "Revisar ${data.study.due} cartões",
                    modifier = Modifier.weight(1f),
                    onClick = openMemory
                )
            }
            StreakCard(data.daily)
            CourseOverview(data.study.courses)
            MenuOverview(data.menu, meals)
        }
    }
}

@Composable
private fun StudyHero(study: HomeStudy, start: () -> Unit) {
    val colors = LingoTokens.colors
    val fontScale = LocalDensity.current.fontScale
    val shape = RoundedCornerShape(24.dp)
    Box(Modifier.fillMaxWidth()) {
        Box(Modifier.matchParentSize().padding(top = 5.dp).background(lipOf(colors.heroBg), shape))
        Box(Modifier.fillMaxWidth().padding(bottom = 5.dp).background(colors.heroBg, shape)) {
            Canvas(Modifier.matchParentSize()) {
                // Soft sun behind the puppy.
                drawCircle(Color.White.copy(alpha = .10f), radius = 92.dp.toPx(), center = Offset(size.width * .86f, size.height * .26f))
                drawCircle(Color.White.copy(alpha = .08f), radius = 60.dp.toPx(), center = Offset(size.width * .86f, size.height * .26f))
            }
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (study.resume) "Continue de onde parou" else "Próxima lição de ${study.course.lowercase()}",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.heroMuted
                        )
                        Text(study.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium, color = colors.heroOnBg)
                    }
                    if (fontScale < 1.8f) {
                        LingoPuppy(
                            if (study.resume) PuppyPose.STUDY else PuppyPose.WAVE,
                            Modifier.size(if (fontScale >= 1.3f) 56.dp else 104.dp)
                        )
                    }
                }
                LingoAction(
                    if (study.resume) "Continuar" else "Começar",
                    start,
                    Modifier.fillMaxWidth(),
                    icon = Icons.Default.PlayArrow,
                    containerColor = colors.heroAccent,
                    contentColor = colors.heroOnAccent
                )
            }
        }
    }
}

@Composable
private fun DailyGoalCard(daily: DailySnapshot) {
    val tokens = LingoTokens.colors
    LingoCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LingoGoalRing(
                daily.goalProgress,
                Modifier.size(64.dp),
                color = if (daily.goalReached) tokens.grass else tokens.gold,
                stroke = 8.dp
            ) {
                BoltIcon(Modifier.size(26.dp), color = if (daily.goalReached) tokens.grass else tokens.gold)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Meta do dia", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (daily.goalReached) "Meta batida: ${daily.xpToday} XP hoje"
                    else "${daily.xpToday} de ${daily.goal} XP. Faltam ${daily.goal - daily.xpToday}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (daily.goalReached) tokens.success else MaterialTheme.colorScheme.onSurfaceVariant
                )
                LingoProgress(daily.goalProgress, Modifier.fillMaxWidth().padding(top = 6.dp), color = if (daily.goalReached) tokens.grass else tokens.gold)
            }
        }
    }
}

@Composable
private fun CourseOverview(courses: List<HomeCourse>) {
    LingoCard(contentPadding = PaddingValues(16.dp)) {
        LingoSectionHeader("Meus cursos")
        courses.forEach { course ->
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CourseBadge(course.id, size = 40)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(course.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(
                            "Nível ${course.stats.level}",
                            style = MaterialTheme.typography.labelMedium,
                            color = LingoTokens.colors.goldInk
                        )
                    }
                    LingoProgress(course.stats.completedLessons.toFloat() / course.lessons, Modifier.fillMaxWidth(), height = 10.dp)
                    Text(
                        "${course.stats.completedLessons} de ${course.lessons} lições, ${course.stats.xp} XP",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuOverview(menu: HomeMenu, open: () -> Unit) {
    val colors = LingoTokens.colors
    LingoCard(contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(44.dp).background(colors.successContainer, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(painterResource(R.drawable.ic_plate_botanical), null, Modifier.size(28.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("Cardápio do dia", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                Text(
                    "${menu.consumed} de ${mainCategories.size} refeições registradas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        LingoProgress(menu.consumed.toFloat() / mainCategories.size, Modifier.fillMaxWidth(), height = 10.dp)
        Text(menu.next, style = MaterialTheme.typography.bodyMedium)
        LingoMetricStrip(listOf("Planejado" to menu.plannedKcal, "Consumido" to menu.consumedKcal))
        LingoAction("Abrir cardápio", open, modifier = Modifier.fillMaxWidth())
    }
}
