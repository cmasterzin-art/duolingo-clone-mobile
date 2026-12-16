package br.app.lingo.feature.nutrition

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoAction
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
        containerColor = if (record != null) colors.successContainer else scheme.surfaceContainerLowest,
        contentColor = if (record != null) colors.onSuccessContainer else scheme.onSurface,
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
                    Text(record?.name ?: meal?.planned?.name ?: "Em aberto", style = MaterialTheme.typography.titleSmall)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 43.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (isNext) {
                        LingoAction(
                            text = "Fiz",
                            onClick = onPrimary,
                            modifier = Modifier.semantics {
                                text = AnnotatedString("Fiz esta refeição")
                                contentDescription = "Fiz esta refeição, $label"
                            },
                            compact = true,
                            uppercase = false
                        )
                    } else {
                        TextButton(
                            onClick = onPrimary,
                            contentPadding = PaddingValues(horizontal = 0.dp),
                            colors = ButtonDefaults.textButtonColors(contentColor = colors.success)
                        ) {
                            if (record != null) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(when {
                                meal == null -> "Escolher refeição"
                                record != null -> "Ver registro"
                                else -> "Fiz esta refeição"
                            })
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
                            if (canChange) HorizontalDivider()
                            DropdownMenuItem(text = { Text("Ver ficha da refeição") }, onClick = { pick(DailyMealAction.DETAILS) })
                            if (canChange) {
                                DropdownMenuItem(text = { Text("Ajustar porções") }, onClick = { pick(DailyMealAction.PORTIONS) })
                                DropdownMenuItem(text = { Text("Adicionar alimento") }, onClick = { pick(DailyMealAction.ADD_FOOD) })
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(if (canChange) "Fixar refeição" else "Desafixar refeição") },
                                onClick = { pick(DailyMealAction.PIN) }
                            )
                            DropdownMenuItem(
                                text = { Text(if (favorite) "Remover dos favoritos" else "Favoritar receita") },
                                onClick = { pick(DailyMealAction.FAVORITE) }
                            )
                            if (canChange && category == "drink" && record == null) {
                                HorizontalDivider()
                                DropdownMenuItem(text = { Text("Retirar bebida", color = scheme.error) }, onClick = { pick(DailyMealAction.REMOVE_DRINK) })
                            }
                            if (record != null) {
                                HorizontalDivider()
                                DropdownMenuItem(text = { Text("Desmarcar consumo", color = scheme.error) }, onClick = { pick(DailyMealAction.CLEAR) })
                            }
                        }
                    }
                }
            }
        }
    }
}
