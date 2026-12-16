package br.app.lingo.widget

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import br.app.lingo.LingoApplication
import br.app.lingo.MainActivity
import br.app.lingo.core.PuppyAccessory
import br.app.lingo.core.PuppyPose
import br.app.lingo.core.drawPuppy
import br.app.lingo.domain.learning.courseNames
import br.app.lingo.domain.learning.learningLessons
import br.app.lingo.domain.learning.lessonsById
import br.app.lingo.feature.engagement.EXTRA_TAB
import br.app.lingo.feature.engagement.EngagementStore
import br.app.lingo.feature.engagement.equippedStyle
import br.app.lingo.feature.languages.DailyProgress
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.nutrition.MealDiary
import br.app.lingo.feature.nutrition.categoryNames
import br.app.lingo.feature.nutrition.mainCategories
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

internal data class WidgetData(
    val title: String,
    val detail: String,
    val footer: String,
    val progress: Float? = null,
    val puppy: Bitmap? = null
)

private fun puppyImage(accessory: PuppyAccessory): Bitmap {
    val image = ImageBitmap(160, 160)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(160f, 160f)) {
        drawPuppy(PuppyPose.HAPPY, 0f, accessory)
    }
    return image.asAndroidBitmap()
}

internal fun loadWidgetData(db: SQLiteDatabase, tab: String, today: LocalDate = LocalDate.now()): WidgetData {
    if (tab == "meals") {
        if (!EngagementStore(db).showMealsOnWidget()) {
            return WidgetData("Alimentação", "Detalhes ocultos", "Abrir cardápio")
        }
        val rows = MealDiary(db).existingDay(today).filter { it.category in mainCategories }
        val checked = rows.filter { it.consumed != null }.map { it.category }
        val next = rows.firstOrNull { it.consumed == null }
        val checklist = mainCategories.zip(listOf("Café", "Almoço", "Lanche", "Jantar"))
            .joinToString("   ") { (id, label) -> (if (id in checked) "✓ " else "○ ") + label }
        return WidgetData(
            next?.let { categoryNames.getValue(it.category) } ?: "Hoje",
            next?.planned?.name ?: if (checked.size == 4) "Refeições registradas" else "Abrir cardápio",
            checklist, checked.size / 4f
        )
    }
    val daily = DailyProgress(db).snapshot(today, persist = false)
    val goal = "${daily.xpToday}/${daily.goal} XP"
    if (tab == "resume") {
        val streak = if (daily.streak == 1) "1 dia seguido" else "${daily.streak} dias seguidos"
        return WidgetData(streak, goal, "Continuar estudos", daily.goalProgress, puppyImage(equippedStyle(db)))
    }
    val store = LearningStore(db)
    val course = store.selectedCourse()
    val active = store.session(course)?.takeUnless { it.finished }
    val next = if (active == null) {
        val done = store.completionCounts(course)
        learningLessons.firstOrNull { it.courseId == course && it.id !in done }?.title ?: "Rever a trilha"
    } else active.lessonId?.let { lessonsById[it]?.title } ?: "Retomar treino"
    val due = db.rawQuery("SELECT COUNT(*) FROM memory_card WHERE course=? AND due<=?",
        arrayOf(course, System.currentTimeMillis().toString())).use { it.moveToFirst(); it.getInt(0) }
    val zone = ZoneId.systemDefault()
    val from = today.atStartOfDay(zone).toInstant().toEpochMilli()
    val until = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val words = db.rawQuery("SELECT COUNT(*) FROM lexical_word WHERE course=? AND first_seen>=? AND first_seen<?",
        arrayOf(course, from.toString(), until.toString())).use { it.moveToFirst(); it.getInt(0) }
    val newToday = if (words == 1) "1 nova hoje" else "$words novas hoje"
    return WidgetData("${courseNames.getValue(course)} · $goal", next,
        "$due para revisar · $newToday", daily.goalProgress)
}

private val Surface = ColorProvider(Color(0xFFFFFFFF), Color(0xFF1A262C))
private val Ink = ColorProvider(Color(0xFF26343B), Color(0xFFE9F0F2))
private val Muted = ColorProvider(Color(0xFF465967), Color(0xFFD1DFE3))
private val Grass = ColorProvider(Color(0xFF58C21A), Color(0xFF7BCB45))
private val Track = ColorProvider(Color(0xFFE8ECEE), Color(0xFF2C3A41))

abstract class RoutineWidget(private val tab: String) : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(110.dp, 110.dp), DpSize(240.dp, 110.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val storage = (context.applicationContext as LingoApplication).storage
        suspend fun snapshot() = withContext(Dispatchers.IO) {
            runCatching { loadWidgetData(storage.writableDatabase, tab) }.getOrNull()
        }
        val initialRevision = LingoWidgetUpdater.revision.value
        val first = snapshot()
        provideContent {
            val revision by LingoWidgetUpdater.revision.collectAsState()
            var data by remember { mutableStateOf(first) }
            LaunchedEffect(revision) {
                if (revision != initialRevision) data = snapshot()
            }
            WidgetContent(data)
        }
    }

    @Composable
    private fun WidgetContent(data: WidgetData?) {
        val wide = LocalSize.current.width >= 240.dp
        val open = actionStartActivity<MainActivity>(actionParametersOf(ActionParameters.Key<String>(EXTRA_TAB) to tab))
        Column(
            GlanceModifier.fillMaxSize().background(Surface).cornerRadius(22.dp)
                .padding(if (wide) 12.dp else 7.dp).clickable(open),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (data == null) {
                Text("Abrir Lingo", style = TextStyle(color = Ink, fontSize = 14.sp))
                return@Column
            }
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                data.puppy?.let {
                    Image(ImageProvider(it), "Cachorrinho do Lingo", GlanceModifier.size(if (wide) 56.dp else 32.dp))
                    Spacer(GlanceModifier.width(5.dp))
                }
                Column(GlanceModifier.defaultWeight()) {
                    Text(data.title, style = TextStyle(color = Ink, fontSize = if (wide) 16.sp else 12.sp,
                        fontWeight = FontWeight.Bold), maxLines = 2)
                    Text(data.detail, style = TextStyle(color = Muted, fontSize = if (wide) 14.sp else 11.sp), maxLines = 2)
                }
            }
            data.progress?.let { progress ->
                Spacer(GlanceModifier.height(5.dp))
                LinearProgressIndicator(progress = progress, modifier = GlanceModifier.fillMaxWidth().height(6.dp),
                    color = Grass, backgroundColor = Track)
            }
            Spacer(GlanceModifier.height(5.dp))
            Text(data.footer, style = TextStyle(color = Muted, fontSize = if (wide) 12.sp else 10.sp),
                maxLines = if (wide) 1 else 2)
        }
    }
}

class LingoWidget : RoutineWidget("resume")
class LanguagesWidget : RoutineWidget("learning")
class MealsWidget : RoutineWidget("meals")

class LingoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LingoWidget()
}

class LanguagesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LanguagesWidget()
}

class MealsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MealsWidget()
}
