package br.app.lingo.feature.nutrition

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoTokens
import br.app.lingo.domain.nutrition.Food
import br.app.lingo.domain.nutrition.Meal
import br.app.lingo.domain.nutrition.Nutrition
import java.time.LocalDate

@Composable
internal fun MealRecordSheet(
    meal: Meal,
    onDismiss: () -> Unit,
    onAdjust: () -> Unit,
    onConfirm: () -> Unit
) {
    val amounts = remember(meal.ingredients) { Nutrition.totals(meal.ingredients) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Conferir refeição") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(meal.name, style = MaterialTheme.typography.titleLarge)
                meal.ingredients.forEach { ingredient ->
                    Text("${ingredient.food.name} · ${grams(ingredient.grams)} g", style = MaterialTheme.typography.bodyMedium)
                }
                HorizontalDivider()
                Text(summaryLine(amounts), style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = { NutritionAction("Confirmar consumo", onClick = onConfirm) },
        dismissButton = { TextButton(onClick = onAdjust) { Text("Ajustar quantidades") } }
    )
}

@Composable
internal fun MealRecordScreen(
    date: LocalDate,
    row: DayMeal,
    onBack: () -> Unit,
    onCorrect: () -> Unit,
    onUnmark: () -> Unit
) {
    val meal = row.consumed ?: return
    val time = remember(row.recordedAt) { nutritionTime(row.recordedAt) }
    val totals = remember(row) { row.savedTotals?.takeIf { it.size == nutrientNames.size } ?: Nutrition.totals(meal.ingredients) }
    var source by remember { mutableStateOf<Food?>(null) }
    source?.let { FoodInfoDialog(it, onBack = { source = null }) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            PageHeader("Consumo registrado", onBack)
            LingoCard(containerColor = LingoTokens.colors.successContainer) {
                LingoSectionHeader(
                    title = meal.name,
                    subtitle = listOfNotNull(date.format(dateFormat), time).joinToString(" · "),
                    trailing = { NutritionMark(mealSymbol(row.category)) }
                )
                Text(summaryLine(totals), style = MaterialTheme.typography.bodyMedium)
                NutritionAction("Corrigir consumo", onClick = onCorrect)
                TextButton(onClick = onUnmark) { Text("Desmarcar consumo") }
            }
        }
        item(key = "ingredients") {
            LingoSectionHeader(
                title = "Porções registradas",
                subtitle = "Quantidade pronta: ${grams(meal.yieldGrams)} g"
            )
        }
        items(meal.ingredients) { ingredient ->
            LingoCard(onClick = { source = ingredient.food }) {
                Text(ingredient.food.name, style = MaterialTheme.typography.titleMedium)
                Text("${grams(ingredient.grams)} g · Ver fonte e preparo", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (meal.preparation.isNotBlank()) item(key = "preparation") {
            LingoCard {
                LingoSectionHeader(title = "Preparo registrado")
                Text(meal.preparation, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
