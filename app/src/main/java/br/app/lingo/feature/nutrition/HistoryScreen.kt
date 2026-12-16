package br.app.lingo.feature.nutrition

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoBadge
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoEmptyState
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import br.app.lingo.domain.nutrition.ExtendedNutrient
import br.app.lingo.domain.nutrition.Nutrition
import br.app.lingo.feature.engagement.WeeklyEnergyCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedWriter
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HistoryScreen(
    diary: MealDiary,
    initial: LocalDate,
    onDay: (LocalDate) -> Unit,
    onRecord: (LocalDate, String) -> Unit,
    onFeedback: (String) -> Unit
) {
    var cursor by rememberSaveable { mutableStateOf(initial.toString()) }
    var period by rememberSaveable { mutableStateOf("week") }
    val date = LocalDate.parse(cursor)
    val month = YearMonth.from(date)
    val first = when (period) {
        "month" -> month.atDay(1)
        "week" -> weekStart(date)
        else -> date
    }
    val last = when (period) {
        "month" -> month.atEndOfMonth()
        "week" -> first.plusDays(6)
        else -> date
    }
    val loaded = nutritionQuery(diary, first, last) {
        val days = diary.history(first, last)
        days to historySummary(days)
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exporting by remember { mutableStateOf(false) }
    var details by rememberSaveable(first, last) { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        exporting = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val rows = loaded?.first ?: diary.history(first, last)
                    val stream = context.contentResolver.openOutputStream(uri, "wt")
                        ?: error("Não foi possível abrir o arquivo selecionado.")
                    BufferedWriter(stream.writer(Charsets.UTF_8)).use { NutritionCsvExport.writeCsv(rows, it) }
                }
                onFeedback("CSV exportado com sucesso.")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onFeedback("Falha ao exportar CSV. Confira o acesso ao arquivo e o espaço disponível.")
            } finally {
                exporting = false
            }
        }
    }
    if (loaded == null) {
        NutritionLoading()
        return
    }
    val (days, summary) = loaded
    val largestKnownEnergy = remember(days) {
        days.filter { it.recorded }.maxOfOrNull { consumedTotals(it.meals)[0].known ?: 0.0 } ?: 0.0
    }
    fun step(offset: Long) {
        cursor = when (period) {
            "month" -> date.plusMonths(offset)
            "week" -> date.plusWeeks(offset)
            else -> date.plusDays(offset)
        }.toString()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(LingoTokens.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(LingoTokens.spacing.md)
    ) {
        item(key = "header") {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("day" to "Dia", "week" to "Semana", "month" to "Mês").forEach { (id, label) ->
                    FilterChip(selected = period == id, onClick = { period = id }, label = { Text(label) })
                }
                TextButton(
                    onClick = { exportLauncher.launch(NutritionCsvExport.suggestedFilename(first, last)) },
                    enabled = !exporting && days.any { it.meals.isNotEmpty() }
                ) { Text(if (exporting) "Exportando…" else "Exportar CSV") }
            }
            PeriodStepper(first, last, { step(-1) }, { step(1) })
        }
        item(key = "totals") {
            LingoCard(
                containerColor = LingoTokens.colors.successContainer,
                contentColor = LingoTokens.colors.onSuccessContainer,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                val count = when {
                    days.size > 1 -> "${summary.recordedDays} de ${days.size} dias com registros · " +
                        if (summary.confirmedDays == 1) "1 completo" else "${summary.confirmedDays} completos"
                    summary.confirmedDays == 1 -> "Dia completo"
                    summary.recordedDays == 1 -> "Registro parcial"
                    else -> "Sem registro"
                }
                Text(count, style = MaterialTheme.typography.titleSmall)
                Text("Consumido · " + (summary.consumed?.let(::summaryLine) ?: "Sem registros"),
                    style = MaterialTheme.typography.bodySmall)
                Text("Planejado · " + (summary.planned?.let(::summaryLine) ?: "Sem planejamento"),
                    style = MaterialTheme.typography.bodySmall)
                if (summary.recordedDays > 0) TextButton(onClick = { details = !details }) {
                    Text(if (details) "Ocultar detalhes" else "Ver médias e nutrientes")
                }
            }
        }
        if (details && summary.recordedDays > 0) item(key = "details") { HistoryDetails(summary, days) }
        if (period == "week") item(key = "week-energy") { WeeklyEnergyCard(days) }
        item(key = "days") { LingoSectionHeader(title = "Registros por dia") }
        if (summary.recordedDays == 0) item(key = "empty") {
            LingoEmptyState("Nenhum consumo no período", "Abra um dia para registrar o que você consumiu.")
        }
        items(days.reversed(), key = { it.date.toString() }) { day ->
            HistoryRow(day, largestKnownEnergy, { onDay(day.date) }, { onRecord(day.date, it) })
        }
    }
}

@Composable
private fun HistoryDetails(summary: HistorySummary, days: List<HistoryDay>) {
    val extended = nutritionQuery(days) { consumedExtendedTotals(days.flatMap { it.meals }) }
    LingoCard {
        if (extended != null) {
            Text("Nutrientes estendidos consumidos", style = MaterialTheme.typography.titleSmall)
            ExtendedNutrient.entries.forEach { nutrient ->
                val formatted = Nutrition.formatExtended(extended.getValue(nutrient), nutrient)
                Text("${nutrient.labelPt}: $formatted", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (summary.averageRecorded != null) {
            HorizontalDivider()
            Text("Média dos dias com valores", style = MaterialTheme.typography.titleMedium)
            Text("Inclui registros parciais. Dias sem registro ficam fora da média.", style = MaterialTheme.typography.bodySmall)
            summary.averageRecorded.forEachIndexed { index, amount ->
                val unit = if (index == 0) "kcal" else "g"
                val rendered = Nutrition.format(amount, index)
                Text("${nutrientNames[index]} · $rendered $unit · ${summary.knownDays[index]} dias com valor numérico",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        if (summary.frequency.isNotEmpty()) {
            HorizontalDivider()
            Text("Refeições mais registradas", style = MaterialTheme.typography.titleMedium)
            summary.frequency.take(5).forEach { (name, count) ->
                Text("$name · $count", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun HistoryRow(day: HistoryDay, max: Double, onOpen: () -> Unit, onRecord: (String) -> Unit) {
    val dated = day.date.format(dateFormat).replaceFirstChar { it.uppercase(pt) }
    val state = when {
        day.complete -> "Dia completo"
        day.recorded -> "Registro parcial"
        else -> "Sem registro"
    }
    val tone = when {
        day.complete -> LingoTone.Success
        day.recorded -> LingoTone.Info
        else -> LingoTone.Neutral
    }
    val totals = remember(day) { if (day.recorded) consumedTotals(day.meals) else null }
    LingoCard(onClick = onOpen, contentPadding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(dated, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            LingoBadge(text = state, tone = tone)
        }
        if (totals != null) {
            Text(summaryLine(totals), style = MaterialTheme.typography.bodySmall)
            val energy = totals[0].known
            if (max > 0 && energy != null) {
                LinearProgressIndicator(
                    progress = { (energy / max).coerceIn(0.0, 1.0).toFloat() },
                    modifier = Modifier.fillMaxWidth().semantics {
                        contentDescription = "Energia relativa ao maior registro do período"
                    },
                    color = LingoTokens.colors.success,
                    trackColor = LingoTokens.colors.successContainer
                )
            }
            day.meals.forEach { row ->
                row.consumed?.let { meal ->
                    val time = nutritionTime(row.recordedAt).orEmpty()
                    TextButton(onClick = { onRecord(row.category) }) {
                        Text(("$time ${meal.name}").trim(), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        Text("Abrir cardápio do dia", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
    }
}
