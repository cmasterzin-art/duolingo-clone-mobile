package br.app.lingo.feature.nutrition

import android.database.sqlite.SQLiteDatabase
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoProgress
import br.app.lingo.core.LingoTokens
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val shortDay = DateTimeFormatter.ofPattern("d MMM", pt)

internal data class FoodDay(val rows: List<DayMeal>, val complete: Boolean) {
    val count = rows.count { it.category in mainCategories && it.consumed != null }
}

internal enum class TodayMetric(val label: String) {
    ENERGY("Calorias"), PROTEIN("Proteínas"), CARBS("Carboidratos"), FAT("Gorduras"), FIBER("Fibras")
}

internal fun readTodayMetrics(db: SQLiteDatabase): Set<TodayMetric> =
    db.rawQuery("SELECT value FROM learn_pref WHERE name='nutrition_today_metrics'", null).use { cursor ->
        if (!cursor.moveToFirst()) return@use emptySet()
        val names = cursor.getString(0).split(',')
        TodayMetric.entries.filterTo(mutableSetOf()) { it.name in names }
    }

internal fun saveTodayMetrics(db: SQLiteDatabase, selected: Set<TodayMetric>) {
    db.execSQL(
        "INSERT OR REPLACE INTO learn_pref(name,value) VALUES ('nutrition_today_metrics',?)",
        arrayOf(selected.joinToString(",") { it.name })
    )
}

@Composable
internal fun NutritionHomeScreen(
    today: LocalDate,
    date: LocalDate,
    day: FoodDay,
    favorites: Map<String, RecipePreference>,
    metrics: Set<TodayMetric>,
    onSaveMetrics: (Set<TodayMetric>) -> Unit,
    onSelectDate: () -> Unit,
    onReturnToday: () -> Unit,
    onSummary: () -> Unit,
    onRecord: (String) -> Unit,
    onViewRecord: (String) -> Unit,
    onAction: (String, DailyMealAction) -> Unit,
    onAddDrink: () -> Unit,
    onComplete: (Boolean) -> Unit
) {
    val byCategory = remember(day.rows) { day.rows.associateBy { it.category } }
    val next = mainCategories.firstOrNull { category ->
        byCategory[category]?.let { it.consumed == null } == true
    }
    val categories = if ("drink" in byCategory) mainCategories + "drink" else mainCategories
    var menu by remember { mutableStateOf(false) }
    var customizing by rememberSaveable { mutableStateOf(false) }
    if (customizing) {
        TodayDisplayDialog(metrics, onDismiss = { customizing = false }) {
            onSaveMetrics(it)
            customizing = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item(key = "date") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onSelectDate,
                    modifier = Modifier.weight(1f).semantics {
                        heading()
                        text = AnnotatedString("Resumo do dia")
                    },
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    Icon(Icons.Default.DateRange, "Escolher data do cardápio", Modifier.size(19.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (date == today) "Hoje · ${date.format(shortDay)}" else date.format(DateTimeFormatter.ofPattern("dd/MM/yy")),
                        Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = { customizing = true },
                    modifier = Modifier.semantics {
                        contentDescription = "Personalizar Hoje"
                        val progress = "${day.count} de ${mainCategories.size} refeições registradas"
                        text = AnnotatedString(progress)
                        stateDescription = progress
                    }
                ) {
                    Text("${day.count}/${mainCategories.size}", style = MaterialTheme.typography.titleMedium)
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Opções do dia")
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Personalizar") }, onClick = {
                            menu = false
                            customizing = true
                        })
                        DropdownMenuItem(text = { Text("Resumo nutricional") }, onClick = {
                            menu = false
                            onSummary()
                        })
                        DropdownMenuItem(
                            text = { Text("Dia completo") },
                            modifier = Modifier.semantics {
                                stateDescription = if (day.complete) "Marcado" else "Desmarcado"
                            },
                            trailingIcon = { Checkbox(checked = day.complete, onCheckedChange = null) },
                            enabled = day.complete || day.rows.any { it.consumed != null },
                            onClick = {
                                menu = false
                                onComplete(!day.complete)
                            }
                        )
                    }
                }
            }
            LingoProgress(
                progress = day.count.toFloat() / mainCategories.size,
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                height = 7.dp
            )
            if (date != today) TextButton(onClick = onReturnToday) { Text("Voltar para hoje") }
            if (metrics.isNotEmpty()) RecordedMetrics(day, metrics)
        }
        items(categories, key = { it }) { category ->
            val meal = byCategory[category]
            DailyMealCard(
                category = category,
                meal = meal,
                isNext = category == next,
                favorite = meal?.planned?.id?.let(favorites::get) == RecipePreference.FAVORITE,
                onPrimary = {
                    if (meal == null) onAction(category, DailyMealAction.CHANGE)
                    else if (meal.consumed == null) onRecord(category)
                    else onViewRecord(category)
                },
                onAction = { onAction(category, it) }
            )
        }
        if ("drink" !in byCategory) item(key = "drink") {
            TextButton(onClick = onAddDrink, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Adicionar bebida")
            }
        }
    }
}

@Composable
private fun RecordedMetrics(day: FoodDay, metrics: Set<TodayMetric>) {
    val totals = remember(day.rows) { recordedNutritionTotals(day.rows) } ?: return
    val summary = remember(totals, metrics) {
        TodayMetric.entries.filter { it in metrics }.joinToString("  ·  ") { metric ->
            val amount = totals.getOrNull(metric.ordinal)
            val value = if (metric == TodayMetric.ENERGY) amountLabel(amount, 0, "kcal") else amountLabel(amount, 1, "g")
            "${metric.label} $value"
        }
    }
    Text("Consumido · $summary", style = MaterialTheme.typography.bodySmall, color = LingoTokens.colors.success)
}

@Composable
private fun TodayDisplayDialog(metrics: Set<TodayMetric>, onDismiss: () -> Unit, onSave: (Set<TodayMetric>) -> Unit) {
    var selected by rememberSaveable { mutableStateOf(metrics.map { it.name }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Personalizar Hoje") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Escolha os totais a exibir após registrar uma refeição.")
                TodayMetric.entries.forEach { metric ->
                    NutritionChecklist(metric.label, metric.name in selected, onCheckedChange = { checked ->
                        selected = if (checked) selected + metric.name else selected - metric.name
                    })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(TodayMetric.entries.filterTo(mutableSetOf()) { it.name in selected }) }) {
                Text("Salvar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
