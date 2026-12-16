package br.app.lingo.feature.nutrition

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTopBar
import br.app.lingo.domain.nutrition.Food
import br.app.lingo.domain.nutrition.Meal
import br.app.lingo.domain.nutrition.Nutrition
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MealRecordSheet(
    meal: Meal,
    date: LocalDate,
    onDismiss: () -> Unit,
    onAdjust: () -> Unit,
    saving: Boolean,
    onConfirm: () -> Unit
) {
    var expanded by rememberSaveable(meal.id) { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                LingoSectionHeader(
                    title = meal.name,
                    eyebrow = categoryNames[meal.category],
                    subtitle = date.format(dateFormat)
                )
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Ocultar porções" else "Ver porções (${meal.ingredients.size})")
                }
                if (expanded) meal.ingredients.forEach { ingredient ->
                    Text("${ingredient.food.name} · ${grams(ingredient.grams)} g", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onAdjust, enabled = !saving) { Text("Ajustar") }
                NutritionAction("Confirmar consumo", onClick = onConfirm, enabled = !saving, modifier = Modifier.weight(1f))
            }
        }
    }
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

    Column(Modifier.fillMaxSize()) {
        LingoTopBar("Consumo registrado", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                LingoCard(containerColor = LingoTokens.colors.successContainer) {
                    LingoSectionHeader(
                        title = meal.name,
                        subtitle = listOfNotNull(date.format(dateFormat), time).joinToString(" · "),
                        trailing = { NutritionMark(mealSymbol(row.category)) }
                    )
                    Text(summaryLine(totals), style = MaterialTheme.typography.bodyMedium)
                    NutritionAction("Corrigir consumo", onClick = onCorrect)
                    TextButton(onClick = onUnmark) { Text("Desmarcar consumo", color = MaterialTheme.colorScheme.error) }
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
}
