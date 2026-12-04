package br.app.lingo.feature.nutrition

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoFeedbackBanner
import br.app.lingo.core.LingoProgress
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val todayDate = DateTimeFormatter.ofPattern("d 'de' MMMM", pt)

internal data class FoodDay(val rows: List<DayMeal>, val complete: Boolean) {
    val count = rows.count { it.category in mainCategories && it.consumed != null }
}

@Composable
internal fun NutritionHomeScreen(
    today: LocalDate,
    date: LocalDate,
    day: FoodDay,
    favorites: Map<String, RecipePreference>,
    feedback: String?,
    onDismissFeedback: () -> Unit,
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item(key = "date") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (date == today) "Hoje, ${today.format(todayDate)}" else
                        date.format(dateFormat).replaceFirstChar { it.uppercase(pt) },
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall
                )
                if (date != today) TextButton(onClick = onReturnToday) { Text("Hoje") }
                IconButton(onClick = onSelectDate) {
                    Icon(Icons.Default.DateRange, contentDescription = "Escolher data do cardápio")
                }
            }
        }
        item(key = "summary") {
            DailyMealSummary(day, onSummary)
        }
        if (feedback != null) item(key = "feedback") {
            LingoFeedbackBanner(feedback, tone = LingoTone.Success, actionLabel = "Fechar", onAction = onDismissFeedback)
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
            OutlinedButton(onClick = onAddDrink, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Adicionar bebida")
            }
        }
        if (day.rows.any { it.consumed != null }) item(key = "complete") {
            NutritionChecklist("Todos os consumos do dia foram registrados.", day.complete, onComplete)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyMealSummary(day: FoodDay, onClick: () -> Unit) {
    val colors = LingoTokens.colors
    val energy = remember(day.rows) {
        recordedNutritionTotals(day.rows)?.firstOrNull()
    }
    val total = mainCategories.size
    LingoCard(
        containerColor = colors.successContainer,
        contentColor = colors.onSuccessContainer,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Resumo do dia",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.align(Alignment.CenterVertically).semantics { heading() }
                )
                Text("${day.count} de $total refeições registradas", style = MaterialTheme.typography.titleMedium)
            }
            LingoProgress(
                progress = day.count.toFloat() / total,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Refeições principais registradas" },
                color = colors.success,
                trackColor = colors.onSuccessContainer.copy(alpha = 0.25f)
            )
            FlowRow(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = when {
                        energy?.known != null -> "Registrado: ${amountLabel(energy, 0, "kcal", showDetails = false)}"
                        day.rows.any { it.consumed != null } -> "Energia indisponível"
                        else -> "Nenhum consumo"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                TextButton(
                    onClick = onClick,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.success),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) { Text("Ver resumo nutricional") }
            }
        }
    }
}
