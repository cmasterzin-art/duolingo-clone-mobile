package br.app.lingo.feature.nutrition

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoStepper
import br.app.lingo.domain.nutrition.Food

@Composable
internal fun PortionIngredientRow(
    food: Food,
    mass: Double,
    measure: MeasureOption?,
    onMass: (Double) -> Unit,
    onEditMass: () -> Unit,
    onMeasure: () -> Unit,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
    onInspect: () -> Unit
) {
    val step = measure?.gramsPerUnit ?: 10.0
    LingoCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(food.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Box {
                var showActions by remember { mutableStateOf(false) }
                IconButton(onClick = { showActions = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Opções de ${food.name}")
                }
                DropdownMenu(expanded = showActions, onDismissRequest = { showActions = false }) {
                    DropdownMenuItem(
                        text = { Text("Substituir ingrediente") },
                        onClick = { showActions = false; onReplace() }
                    )
                    DropdownMenuItem(
                        text = { Text("Fonte e composição") },
                        onClick = { showActions = false; onInspect() }
                    )
                    DropdownMenuItem(
                        text = { Text("Remover ingrediente") },
                        onClick = { showActions = false; onRemove() }
                    )
                }
            }
        }
        LingoStepper(
            valueText = if (measure == null) "${grams(mass)} g" else "${grams(mass / step)} ${measure.unitLabel}",
            onDecrement = { if (mass > 1.0) onMass(QuickPortionStore.adjustMass(mass, -step)) },
            onIncrement = { onMass(QuickPortionStore.adjustMass(mass, step)) },
            decrementDescription = "Diminuir ${food.name}",
            incrementDescription = "Aumentar ${food.name}",
            onValueClick = onEditMass
        )
        TextButton(onClick = onMeasure) { Text("Medida: ${measure?.label ?: "gramas"}") }
    }
}

@Composable
internal fun PortionUnitDialog(
    food: Food,
    selected: MeasureOption?,
    measures: List<MeasureOption>,
    onDismiss: () -> Unit,
    onManual: () -> Unit,
    onSelect: (MeasureOption?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Medida de ${food.name}") },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    TextButton(onClick = { onSelect(null) }) {
                        Text(if (selected == null) "Gramas (g) · selecionada" else "Gramas (g)")
                    }
                }
                items(measures, key = { it.id }) { measure ->
                    OutlinedButton(onClick = { onSelect(measure) }, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text("${measure.label} · ${grams(measure.gramsPerUnit)} g${if (selected?.id == measure.id) " · selecionada" else ""}")
                            Text(measure.sourceLabel, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item { TextButton(onClick = onManual) { Text("Outra medida ou equivalência") } }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Voltar") } }
    )
}

@Composable
internal fun PortionValueDialog(
    food: Food,
    mass: Double,
    measure: MeasureOption?,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    val conversion = measure?.gramsPerUnit ?: 1.0
    val initial = grams(mass / conversion)
    var input by remember(food.id, mass, measure) { mutableStateOf(initial) }
    val updated = if (input == initial) mass else number(input)?.let { it * conversion }?.takeIf { it.isFinite() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Porção de ${food.name}") },
        text = { WeightInput(input, { input = it.take(24) }, "Quantidade em ${measure?.unitLabel ?: "gramas"}") },
        confirmButton = {
            TextButton(enabled = updated != null, onClick = { updated?.let(onSave) }) { Text("Aplicar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
