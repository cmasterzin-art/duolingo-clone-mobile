package br.app.lingo.feature.nutrition

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoTokens

internal enum class DailyMealAction {
    CHANGE, SHUFFLE, PORTIONS, REPEAT, PIN, FAVORITE, ADD_FOOD, DETAILS, REMOVE_DRINK, CLEAR
}

@Composable
internal fun DailyMealCard(
    category: String,
    meal: DayMeal?,
    isNext: Boolean,
    favorite: Boolean,
    onPrimary: () -> Unit,
    onAction: (DailyMealAction) -> Unit
) {
    val label = categoryNames.getValue(category)
    val record = meal?.consumed
    val colors = LingoTokens.colors
    val scheme = MaterialTheme.colorScheme
    val canChange = meal?.pinned != true

    LingoCard(
        containerColor = if (isNext) colors.successContainer else scheme.surfaceContainerLowest,
        contentColor = if (isNext) colors.onSuccessContainer else scheme.onSurface,
        borderColor = if (isNext) colors.success.copy(alpha = 0.45f) else colors.notebookBorder,
        contentPadding = PaddingValues(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 2.dp)
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                NutritionMark(mealSymbol(category), size = 34.dp)
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    val status = when {
                        record != null -> "Registrada"
                        meal?.pinned == true -> "Fixada"
                        isNext -> "A seguir"
                        else -> null
                    }
                    Text(
                        text = if (status == null) label else "$label · $status",
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (record != null || isNext) colors.success else scheme.onSurfaceVariant
                    )
                    Text(record?.name ?: meal?.planned?.name ?: "Em aberto", style = MaterialTheme.typography.titleMedium)
                }
            }
            val primary = when {
                meal == null -> "Escolher refeição"
                record == null -> "Fiz esta refeição"
                else -> "Ver registro"
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 35.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (isNext) {
                        FilledTonalButton(
                            onClick = onPrimary,
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = colors.success, contentColor = colors.onSuccess)
                        ) { Text(primary) }
                    } else {
                        TextButton(
                            onClick = onPrimary,
                            colors = ButtonDefaults.textButtonColors(contentColor = colors.success)
                        ) {
                            if (record != null) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(primary)
                        }
                    }
                }
                Box {
                    var expanded by remember { mutableStateOf(false) }
                    IconButton(onClick = { expanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Opções de $label")
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        fun pick(action: DailyMealAction) {
                            expanded = false
                            onAction(action)
                        }
                        if (meal != null && canChange) {
                            DropdownMenuItem(text = { Text("Trocar refeição") }, onClick = { pick(DailyMealAction.CHANGE) })
                        }
                        if (canChange) {
                            DropdownMenuItem(text = { Text("Sortear outra") }, onClick = { pick(DailyMealAction.SHUFFLE) })
                            DropdownMenuItem(text = { Text("Repetir de ontem") }, onClick = { pick(DailyMealAction.REPEAT) })
                        }
                        if (meal != null) {
                            DropdownMenuItem(text = { Text("Ver ficha da refeição") }, onClick = { pick(DailyMealAction.DETAILS) })
                            if (canChange) {
                                DropdownMenuItem(text = { Text("Ajustar porções") }, onClick = { pick(DailyMealAction.PORTIONS) })
                                DropdownMenuItem(text = { Text("Adicionar alimento") }, onClick = { pick(DailyMealAction.ADD_FOOD) })
                            }
                            DropdownMenuItem(
                                text = { Text(if (canChange) "Fixar refeição" else "Desafixar refeição") },
                                onClick = { pick(DailyMealAction.PIN) }
                            )
                            DropdownMenuItem(
                                text = { Text(if (favorite) "Remover dos favoritos" else "Favoritar receita") },
                                onClick = { pick(DailyMealAction.FAVORITE) }
                            )
                            if (canChange && category == "drink") {
                                DropdownMenuItem(text = { Text("Retirar bebida") }, onClick = { pick(DailyMealAction.REMOVE_DRINK) })
                            }
                            if (record != null) {
                                DropdownMenuItem(text = { Text("Desmarcar consumo") }, onClick = { pick(DailyMealAction.CLEAR) })
                            }
                        }
                    }
                }
            }
        }
    }
}
