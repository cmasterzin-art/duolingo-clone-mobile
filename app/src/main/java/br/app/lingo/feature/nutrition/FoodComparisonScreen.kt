package br.app.lingo.feature.nutrition

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.app.lingo.domain.nutrition.*

private enum class ComparisonMode(val label: String) {
    PORTION("Porção de referência"),
    ENERGY("Equivalência em kcal"),
    PROTEIN("Equivalência em proteína")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FoodComparisonScreen(
    foods: List<Food>,
    initialSelection: List<Food> = emptyList(),
    onBack: () -> Unit
) {
    var selected by remember {
        mutableStateOf(
            if (initialSelection.size in 2..3) initialSelection
            else foods.take(2)
        )
    }
    var mode by remember { mutableStateOf(ComparisonMode.PORTION) }
    var targetText by remember { mutableStateOf("100") }
    var pickerOpen by remember { mutableStateOf(false) }

    if (pickerOpen) {
        FoodComparisonPickerDialog(
            foods = foods,
            current = selected,
            onDismiss = { pickerOpen = false },
            onConfirm = { picked ->
                selected = picked
                pickerOpen = false
            }
        )
    }

    val targetValue = validMass(targetText) ?: when (mode) {
        ComparisonMode.ENERGY -> 100.0
        ComparisonMode.PROTEIN -> 10.0
        ComparisonMode.PORTION -> 100.0
    }
    val basis = when (mode) {
        ComparisonMode.PORTION -> ComparisonBasis.ReferencePortion
        ComparisonMode.ENERGY -> ComparisonBasis.EnergyEquivalence(targetValue)
        ComparisonMode.PROTEIN -> ComparisonBasis.ProteinEquivalence(targetValue)
    }
    val comparison = remember(selected, basis) {
        if (selected.size in 2..3) FoodComparison.compare(selected, basis) else null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader("Comparar alimentos", onBack)
            Text(
                "Compare de 2 a 3 alimentos lado a lado por porção de referência, equivalência energética ou proteica.",
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedButton(onClick = { pickerOpen = true }) {
                Text("Selecionar alimentos (${selected.size}/3)")
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ComparisonMode.entries.forEach { candidate ->
                    FilterChip(
                        selected = mode == candidate,
                        onClick = {
                            mode = candidate
                            if (candidate == ComparisonMode.ENERGY) targetText = "100"
                            else if (candidate == ComparisonMode.PROTEIN) targetText = "10"
                        },
                        label = { Text(candidate.label) }
                    )
                }
            }
            if (mode != ComparisonMode.PORTION) {
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it.take(12) },
                    label = {
                        Text(
                            if (mode == ComparisonMode.ENERGY) "Alvo energético (kcal)"
                            else "Alvo proteico (g)"
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (comparison != null) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = comparison.notice,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        if (comparison != null) {
            item {
                ComparisonHeaderRow(comparison.columns)
                HorizontalDivider()
            }
            item {
                Text("Composição principal", style = MaterialTheme.typography.titleMedium)
                nutrientNames.forEachIndexed { index, label ->
                    val unit = if (index == 0) "kcal" else "g"
                    ComparisonRow(
                        label = "$label ($unit)",
                        cells = comparison.columns.map { col ->
                            col.macros.getOrNull(index)?.let { Nutrition.format(it, index) } ?: "—"
                        }
                    )
                }
                if (comparison.columns.any { it.availableCarbs != null }) {
                    ComparisonRow(
                        label = "Carboidratos disponíveis (g)",
                        cells = comparison.columns.map { col ->
                            col.availableCarbs?.let { Nutrition.format(it, 2) } ?: "—"
                        }
                    )
                }
                HorizontalDivider(Modifier.padding(top = 8.dp))
            }
            item {
                Text("Nutrientes estendidos", style = MaterialTheme.typography.titleMedium)
                ExtendedNutrient.entries.forEach { nutrient ->
                    ComparisonRow(
                        label = "${nutrient.labelPt} (${nutrient.unit})",
                        cells = comparison.columns.map { col ->
                            col.extended[nutrient]?.let { Nutrition.formatExtended(it, nutrient) } ?: "—"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ComparisonHeaderRow(columns: List<FoodComparisonColumn>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Nutriente", Modifier.weight(1.1f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
        columns.forEach { col ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(col.food.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                Text(
                    col.grams?.let { "${grams(it)} g" } ?: (col.unavailableReason ?: "indisponível"),
                    style = MaterialTheme.typography.labelSmall
                )
                if (col.badges.isNotEmpty()) {
                    Text(
                        "Dados: ${col.badges.joinToString(" · ")}",
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun ComparisonRow(label: String, cells: List<String>) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, Modifier.weight(1.1f), style = MaterialTheme.typography.bodySmall)
        cells.forEach { cell ->
            Text(cell, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun FoodComparisonPickerDialog(
    foods: List<Food>,
    current: List<Food>,
    onDismiss: () -> Unit,
    onConfirm: (List<Food>) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf(current) }
    val filtered = remember(foods, query) { QuickPortionStore.searchFoods(foods, query) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Escolher 2 ou 3 alimentos") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Buscar alimento") },
                    singleLine = true
                )
                Text("Selecionados: ${chosen.size}/3", style = MaterialTheme.typography.labelMedium)
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(filtered, key = { it.id }) { food ->
                        val isSelected = chosen.any { it.id == food.id }
                        Row(Modifier.fillMaxWidth()) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    chosen = if (checked && chosen.size < 3) chosen + food
                                    else if (!checked) chosen.filterNot { it.id == food.id }
                                    else chosen
                                }
                            )
                            Column(Modifier.padding(top = 10.dp)) {
                                Text(food.name, style = MaterialTheme.typography.bodyMedium)
                                Text(food.preparation, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = chosen.size in 2..3,
                onClick = { onConfirm(chosen) }
            ) { Text("Comparar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
