package br.app.lingo.feature.nutrition

import android.widget.Toast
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
import br.app.lingo.core.LingoFeedbackBanner
import br.app.lingo.core.LingoPuppy
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import br.app.lingo.core.PuppyPose
import br.app.lingo.domain.nutrition.ExtendedNutrient
import br.app.lingo.domain.nutrition.Nutrition
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HistoryScreen(
    diary: MealDiary,
    initial: LocalDate,
    onDay: (LocalDate) -> Unit,
    onRecord: (LocalDate, String) -> Unit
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
    val days = nutritionQuery(diary, first, last) { diary.history(first, last) }
    if (days == null) {
        NutritionLoading()
        return
    }
    val summary = remember(days) { historySummary(days) }
    val context = LocalContext.current
    var exportStatus by remember { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val csv = NutritionCsvExport.buildCsv(days)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(csv.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Não foi possível abrir o arquivo selecionado.")
        }.onSuccess {
            exportStatus = "CSV exportado com sucesso."
            Toast.makeText(context, "CSV exportado.", Toast.LENGTH_SHORT).show()
        }.onFailure { err ->
            exportStatus = "Falha ao exportar CSV: ${err.message ?: "erro de escrita"}"
        }
    }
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
            LingoSectionHeader(title = "Histórico nutricional")
            LingoCard(containerColor = LingoTokens.colors.surfaceCard) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("day" to "Dia", "week" to "Semana", "month" to "Mês").forEach { (id, label) ->
                        FilterChip(
                            selected = period == id,
                            onClick = { period = id },
                            label = { Text(label) },
                            modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                        )
                    }
                }
                PeriodStepper(first, last, { step(-1) }, { step(1) })
            }
        }
        item(key = "period") {
            LingoCard(
                containerColor = LingoTokens.colors.successContainer,
                contentColor = LingoTokens.colors.onSuccessContainer
            ) {
                Text("Registros no período", style = MaterialTheme.typography.titleMedium)
                Text("${summary.recordedDays} de ${days.size} dias com registros", style = MaterialTheme.typography.titleLarge)
                LingoBadge(
                    text = "${summary.confirmedDays} dias completos",
                    tone = if (summary.confirmedDays > 0) LingoTone.Success else LingoTone.Neutral
                )
                NutritionAction(
                    label = "Exportar CSV",
                    onClick = { exportLauncher.launch(NutritionCsvExport.suggestedFilename(first, last)) },
                    enabled = days.any { it.meals.isNotEmpty() }
                )
                exportStatus?.let { LingoFeedbackBanner(message = it) }
            }
        }
        item(key = "totals") { HistoryPeriodTotals(summary, days) }
        if (summary.frequency.isNotEmpty()) item(key = "frequency") {
            LingoCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                LingoSectionHeader(title = "Refeições mais registradas")
                summary.frequency.take(5).forEach { (name, count) ->
                    Text("$name · $count", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item(key = "days") { LingoSectionHeader(title = "Registros por dia") }
        if (summary.recordedDays == 0) item(key = "empty") {
            LingoCard(containerColor = LingoTokens.colors.surfaceMuted) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LingoPuppy(PuppyPose.SLEEP, modifier = Modifier.size(60.dp))
                    LingoSectionHeader(
                        title = "Nenhum consumo no período",
                        subtitle = "Abra um dia para registrar o que você consumiu."
                    )
                }
            }
        }
        items(days.reversed(), key = { it.date.toString() }) { day ->
            HistoryRow(day, largestKnownEnergy, { onDay(day.date) }, { onRecord(day.date, it) })
        }
    }
}

@Composable
private fun HistoryPeriodTotals(summary: HistorySummary, days: List<HistoryDay>) {
    val recordedMeals = remember(days) { days.filter { it.recorded }.flatMap { it.meals } }
    LingoCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Text("Planejado no período", style = MaterialTheme.typography.titleMedium)
        Text(summary.planned?.let(::summaryLine) ?: "Sem planejamento", style = MaterialTheme.typography.bodyMedium)
        HorizontalDivider()
        Text("Consumido registrado", style = MaterialTheme.typography.titleMedium)
        Text(summary.consumed?.let(::summaryLine) ?: "Sem registros", style = MaterialTheme.typography.bodyMedium)
        if (recordedMeals.isNotEmpty()) {
            val extended = remember(recordedMeals) { consumedExtendedTotals(recordedMeals) }
            Text("Nutrientes estendidos consumidos", style = MaterialTheme.typography.titleSmall)
            ExtendedNutrient.highPriority.forEach { nutrient ->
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
    LingoCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NutritionMark(NutritionSymbol.HISTORY)
            LingoSectionHeader(title = dated)
        }
        LingoBadge(text = state, tone = tone)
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
        TextButton(onClick = onOpen) { Text("Abrir cardápio do dia") }
    }
}
