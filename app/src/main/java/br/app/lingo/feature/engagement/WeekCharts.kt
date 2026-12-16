package br.app.lingo.feature.engagement

import android.database.sqlite.SQLiteDatabase
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.rememberReducedMotion
import br.app.lingo.domain.nutrition.Amount
import br.app.lingo.domain.nutrition.Nutrition
import br.app.lingo.feature.languages.DailyProgress
import br.app.lingo.feature.nutrition.HistoryDay
import br.app.lingo.feature.nutrition.amountLabel
import br.app.lingo.feature.nutrition.recordedNutritionTotals
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.grouped
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.ColumnCartesianLayerModel
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries
import com.patrykandpatrick.vico.core.cartesian.decoration.HorizontalLine
import com.patrykandpatrick.vico.core.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.core.common.component.LineComponent
import com.patrykandpatrick.vico.core.common.data.ExtraStore
import com.patrykandpatrick.vico.core.common.shape.CorneredShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private val brazil = Locale.forLanguageTag("pt-BR")

private fun dayLetters(days: List<LocalDate>) =
    days.map { it.dayOfWeek.getDisplayName(TextStyle.NARROW, brazil).uppercase(brazil) }

private fun dayNames(days: List<LocalDate>) =
    days.map { it.dayOfWeek.getDisplayName(TextStyle.SHORT, brazil).trimEnd('.') }

/** XP (lessons + chest) for the last seven days, oldest first. */
fun weeklyXp(db: SQLiteDatabase, today: LocalDate): List<Pair<LocalDate, Int>> {
    val daily = DailyProgress(db)
    return (6 downTo 0).map { back -> today.minusDays(back.toLong()).let { it to daily.xpOn(it) } }
}

internal data class DailyEnergy(val date: LocalDate, val planned: Amount?, val consumed: Amount?)

internal fun weeklyEnergy(days: List<HistoryDay>): List<DailyEnergy> = days.map { day ->
    val ingredients = day.meals.flatMap { it.planned.ingredients }
    val planned = ingredients.takeIf { it.isNotEmpty() }?.let { Nutrition.totals(it).first() }
    DailyEnergy(day.date, planned, recordedNutritionTotals(day.meals)?.first())
}

@Composable
fun WeeklyXpCard(db: SQLiteDatabase, today: LocalDate, goal: Int, revision: Int = 0) {
    var days by remember(db, today) { mutableStateOf<List<Pair<LocalDate, Int>>?>(null) }
    LaunchedEffect(db, today, revision) { days = withContext(Dispatchers.IO) { weeklyXp(db, today) } }
    val data = days ?: return
    LingoCard {
        LingoSectionHeader(title = "XP da semana", subtitle = "Total de ${data.sumOf { it.second }} XP nos últimos 7 dias.")
        WeeklyXpChart(data, goal)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Legend(LingoTokens.colors.grass, "Meta batida")
            Legend(LingoTokens.colors.gold, "Meta de $goal XP")
        }
    }
}

@Composable
internal fun WeeklyEnergyCard(days: List<HistoryDay>) {
    val data = remember(days) { weeklyEnergy(days) }
    if (data.none { it.planned?.known != null || it.consumed?.known != null }) return
    LingoCard {
        LingoSectionHeader(title = "Energia da semana", subtitle = "Planejado e consumido, em kcal.")
        WeeklyEnergyChart(data)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Legend(LingoTokens.colors.sky, "Planejado")
            Legend(LingoTokens.colors.grass, "Consumido")
        }
        if (data.any { it.planned?.partial == true || it.consumed?.partial == true }) {
            Text("Há valores parciais nesta semana.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun WeeklyXpChart(days: List<Pair<LocalDate, Int>>, goal: Int, modifier: Modifier = Modifier) {
    val tokens = LingoTokens.colors
    val reduced = rememberReducedMotion()
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(days) { producer.runTransaction { columnSeries { series(days.map { it.second }) } } }
    val shape = CorneredShape.rounded(40)
    val met = rememberLineComponent(fill(tokens.grass), 22.dp, shape)
    val below = rememberLineComponent(fill(tokens.track), 22.dp, shape)
    val provider = remember(met, below, goal) {
        object : ColumnCartesianLayer.ColumnProvider {
            override fun getColumn(entry: ColumnCartesianLayerModel.Entry, seriesIndex: Int, extraStore: ExtraStore): LineComponent =
                if (entry.y >= goal) met else below
            override fun getWidestSeriesColumn(seriesIndex: Int, extraStore: ExtraStore): LineComponent = met
        }
    }
    val goalLine = rememberLineComponent(fill(tokens.gold), 2.dp)
    val labels = remember(days) { dayLetters(days.map { it.first }) }
    val axisText = rememberTextComponent(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val chart = rememberCartesianChart(
        rememberColumnCartesianLayer(provider),
        bottomAxis = HorizontalAxis.rememberBottom(
            label = axisText,
            line = null,
            tick = null,
            guideline = null,
            valueFormatter = CartesianValueFormatter { _, x, _ -> labels.getOrElse(x.roundToInt()) { "" } }
        ),
        decorations = listOf(remember(goal, goalLine) { HorizontalLine({ goal.toDouble() }, goalLine) })
    )
    val description = remember(days) {
        dayNames(days.map { it.first }).zip(days).joinToString(", ") { (name, day) -> "$name ${day.second}" }
    }
    CartesianChartHost(
        chart,
        producer,
        modifier.fillMaxWidth().height(170.dp).semantics { contentDescription = "XP por dia: $description. Meta de $goal XP." },
        animationSpec = if (reduced) snap() else tween(500),
        animateIn = !reduced
    )
}

@Composable
private fun WeeklyEnergyChart(days: List<DailyEnergy>, modifier: Modifier = Modifier) {
    val tokens = LingoTokens.colors
    val reduced = rememberReducedMotion()
    val producer = remember { CartesianChartModelProducer() }
    val planned = remember(days) { days.mapIndexedNotNull { i, day -> day.planned?.known?.let { i to it } }.toMap() }
    val consumed = remember(days) { days.mapIndexedNotNull { i, day -> day.consumed?.known?.let { i to it } }.toMap() }
    LaunchedEffect(days) {
        producer.runTransaction {
            columnSeries {
                if (planned.isNotEmpty()) series(planned.keys, planned.values)
                if (consumed.isNotEmpty()) series(consumed.keys, consumed.values)
            }
        }
    }
    val shape = CorneredShape.rounded(40)
    val labels = remember(days) { dayLetters(days.map { it.date }) }
    val axisText = rememberTextComponent(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val chart = rememberCartesianChart(
        rememberColumnCartesianLayer(
            ColumnCartesianLayer.ColumnProvider.series(
                rememberLineComponent(fill(if (planned.isEmpty()) tokens.grass else tokens.sky), 10.dp, shape),
                rememberLineComponent(fill(tokens.grass), 10.dp, shape)
            ),
            rangeProvider = CartesianLayerRangeProvider.fixed(minX = 0.0, maxX = days.lastIndex.toDouble()),
            mergeMode = { ColumnCartesianLayer.MergeMode.grouped(3.dp) }
        ),
        startAxis = VerticalAxis.rememberStart(
            label = axisText,
            line = null,
            tick = null,
            valueFormatter = CartesianValueFormatter { _, y, _ -> "${y.roundToInt()}" }
        ),
        bottomAxis = HorizontalAxis.rememberBottom(
            label = axisText,
            line = null,
            tick = null,
            guideline = null,
            valueFormatter = CartesianValueFormatter { _, x, _ -> labels.getOrElse(x.roundToInt()) { "" } }
        )
    )
    val description = remember(days) {
        dayNames(days.map { it.date }).zip(days).joinToString(", ") { (name, day) ->
            "$name, planejado ${amountLabel(day.planned, 0, "kcal")}, consumido ${amountLabel(day.consumed, 0, "kcal")}"
        }
    }
    CartesianChartHost(
        chart,
        producer,
        modifier.fillMaxWidth().height(190.dp).semantics { contentDescription = "Energia por dia em kcal. $description." },
        animationSpec = if (reduced) snap() else tween(500),
        animateIn = !reduced
    )
}
