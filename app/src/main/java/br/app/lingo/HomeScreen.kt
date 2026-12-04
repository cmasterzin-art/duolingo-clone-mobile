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

private data class HomeCourse(val name: String, val stats: CourseStats, val lessons: Int)
private data class HomeStudy(
    val course: String,
    val title: String,
    val resume: Boolean,
    val due: Int,
    val courses: List<HomeCourse>
)
private data class HomeMenu(val next: String, val consumed: Int, val plannedKcal: String, val consumedKcal: String)
private data class HomeSnapshot(val study: HomeStudy, val menu: HomeMenu)

private fun readHome(db: SQLiteDatabase, date: LocalDate): HomeSnapshot {
    val store = LearningStore(db)
    val course = store.selectedCourse()
    val session = store.session(course)?.takeUnless { it.finished }
    val lessons = learningLessons.filter { it.courseId == course }
    val finished = store.completionCounts(course)
    val next = lessons.firstOrNull { it.id !in finished }
    val title = session?.lessonId?.let(lessonsById::get)?.title ?: when (session?.mode) {
        "review" -> "Revisão de erros"
        "practice" -> "Prática livre"
        "concept" -> "Revisão por conceito"
        "mixed", "unit" -> "Revisão cumulativa"
        else -> next?.title ?: "Revisitar ${lessons.first().title}"
    }
    val memory = MemoryStore(db)
    val study = HomeStudy(
        courseNames.getValue(course),
        title,
        session != null,
        memory.dueCount(memory.cards(course)),
        courseNames.map { (id, name) ->
            HomeCourse(name, store.stats(id, date), learningLessons.count { it.courseId == id })
        }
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
    return HomeSnapshot(study, HomeMenu(nextMeal, main.count { it.consumed != null }, planned, consumed))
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
    LaunchedEffect(db, date) {
        snapshot = withContext(Dispatchers.IO) { readHome(db, date) }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(painterResource(R.drawable.ic_lingo), null, Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)))
            Text("Lingo Mobile", style = MaterialTheme.typography.titleLarge)
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                remember(date) { date.format(homeDateFormat).replaceFirstChar { it.titlecase(brazil) } },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text("Meu dia", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
        }

        snapshot?.let { data ->
            StudyHero(data.study, study)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(openTrail, Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Trilha") }
                OutlinedButton(openImmersion, Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Imersão") }
                OutlinedButton(openSpeaking, Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Prática oral") }
                OutlinedButton(openMemory, Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text(if (data.study.due == 0) "Vocabulário" else "Revisar cartões (${data.study.due})")
                }
            }
            CourseOverview(data.study.courses)
            MenuOverview(data.menu, meals)
        }
    }
}

@Composable
private fun StudyHero(study: HomeStudy, start: () -> Unit) {
    val colors = LingoTokens.colors
    val fontScale = LocalDensity.current.fontScale
    Surface(shape = RoundedCornerShape(28.dp), color = colors.heroBg, contentColor = colors.heroOnBg) {
        Box {
            Canvas(Modifier.matchParentSize()) {
                val center = Offset(size.width * .94f, size.height * .23f)
                repeat(4) { ring ->
                    drawCircle(
                        color = colors.heroMuted.copy(alpha = .13f),
                        radius = (30 + ring * 17).dp.toPx(),
                        center = center,
                        style = Stroke(1.dp.toPx())
                    )
                }
                drawCircle(colors.heroAccent.copy(alpha = .65f), 3.dp.toPx(), Offset(size.width * .73f, size.height * .15f))
            }
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            if (study.resume) "EM ANDAMENTO · ${study.course}" else "PRÓXIMA LIÇÃO · ${study.course}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.heroMuted,
                            fontWeight = FontWeight.Bold
                        )
                        Text(study.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                    }
                    if (fontScale < 1.8f) {
                        LingoPuppy(
                            if (study.resume) PuppyPose.STUDY else PuppyPose.WAVE,
                            Modifier.size(if (fontScale >= 1.3f) 51.dp else 100.dp)
                        )
                    }
                }
                LingoAction(
                    if (study.resume) "Continuar estudo" else "Começar lição",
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
private fun CourseOverview(courses: List<HomeCourse>) {
    LingoCard(contentPadding = PaddingValues(14.dp)) {
        LingoSectionHeader("Meu progresso")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            courses.forEach { course ->
                Surface(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(course.name, style = MaterialTheme.typography.titleSmall)
                        LingoProgress(course.stats.completedLessons.toFloat() / course.lessons, Modifier.fillMaxWidth())
                        Text("${course.stats.completedLessons}/${course.lessons} lições", style = MaterialTheme.typography.bodySmall)
                        Text("${course.stats.xp} XP · Nível ${course.stats.level}", style = MaterialTheme.typography.bodySmall)
                        if (course.stats.streak > 0) {
                            val streak = course.stats.streak
                            Text(
                                if (streak == 1) "1 dia seguido" else "$streak dias seguidos",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuOverview(menu: HomeMenu, open: () -> Unit) {
    val colors = LingoTokens.colors
    LingoCard(contentPadding = PaddingValues(15.dp), containerColor = colors.successContainer) {
        LingoSectionHeader("Cardápio do dia")
        LingoBadge("${menu.consumed} de ${mainCategories.size} refeições registradas", tone = LingoTone.Success)
        Text(menu.next, style = MaterialTheme.typography.bodyMedium, color = colors.onSuccessContainer)
        LingoMetricStrip(listOf("Planejado" to menu.plannedKcal, "Consumido" to menu.consumedKcal))
        LingoAction(
            "Abrir cardápio do dia",
            open,
            modifier = Modifier.fillMaxWidth(),
            containerColor = colors.success,
            contentColor = colors.onSuccess
        )
    }
}
