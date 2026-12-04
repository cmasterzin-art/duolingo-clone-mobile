package br.app.lingo.feature.nutrition

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoTokens
import br.app.lingo.domain.nutrition.Amount
import br.app.lingo.domain.nutrition.ExtendedNutrient
import br.app.lingo.domain.nutrition.Nutrition
import java.math.BigDecimal
import java.math.RoundingMode

internal fun amountLabel(amount: Amount?, scale: Int, unit: String, showDetails: Boolean = true): String {
    if (amount == null) return "Sem registro"
    val known = amount.known
    return buildString {
        if (known == null) {
            append(when {
                amount.trace -> "Traços"
                amount.notApplicable && !amount.partial -> "Não se aplica"
                else -> "Indisponível"
            })
        } else {
            val value = BigDecimal.valueOf(known).setScale(scale, RoundingMode.HALF_UP)
                .toPlainString().replace('.', ',')
            if (amount.estimated) append("≈ ")
            append("$value $unit")
            if (showDetails && amount.trace) append(" + traços")
        }
        if (showDetails && amount.notApplicable && (known != null || amount.trace || amount.partial)) append(" · itens n/a")
        if (amount.partial) append(" · parcial")
    }
}

@Composable
internal fun NutritionSummaryScreen(day: FoodDay, onBack: () -> Unit) {
    var showExtended by rememberSaveable { mutableStateOf(false) }
    val inputs = remember(day.rows) { day.rows.flatMap { it.planned.ingredients } }
    val planned = remember(inputs) { inputs.takeIf { it.isNotEmpty() }?.let(Nutrition::totals) }
    val consumed = remember(day.rows) {
        recordedNutritionTotals(day.rows)
    }
    val hasRecords = day.rows.any { it.consumed != null }
    val plannedExtended = remember(inputs, showExtended) {
        inputs.takeIf { showExtended && it.isNotEmpty() }?.let(Nutrition::extendedTotals)
    }
    val consumedExtended = remember(day.rows, showExtended) {
        if (hasRecords && showExtended) consumedExtendedTotals(day.rows) else null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "heading") {
            PageHeader("Resumo nutricional", onBack)
            Text(
                if (hasRecords) "${day.count} de ${mainCategories.size} refeições principais registradas" else "Nenhum consumo registrado neste dia.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        item(key = "macros") {
            LingoCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                LingoSectionHeader(title = "Planejado e consumido")
                nutrientNames.forEachIndexed { index, nutrient ->
                    if (index > 0) HorizontalDivider()
                    val scale = if (index == 0) 0 else 1
                    val unit = if (index == 0) "kcal" else "g"
                    NutrientComparison(
                        nutrient,
                        planned = planned?.getOrNull(index),
                        consumed = consumed?.getOrNull(index),
                        scale = scale,
                        unit = unit,
                        hasRecords = hasRecords
                    )
                }
            }
        }
        item(key = "extended") {
            LingoCard {
                TextButton(
                    onClick = { showExtended = !showExtended },
                    modifier = Modifier.fillMaxWidth().semantics {
                        stateDescription = if (showExtended) "Expandido" else "Recolhido"
                    },
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    Text("Nutrientes estendidos", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Text(if (showExtended) "Ocultar" else "Ver 10")
                }
                if (showExtended) {
                    ExtendedNutrient.entries.forEach { nutrient ->
                        HorizontalDivider()
                        NutrientComparison(
                            nutrient.labelPt,
                            plannedExtended?.get(nutrient),
                            consumedExtended?.get(nutrient),
                            nutrient.scale,
                            nutrient.unit,
                            hasRecords
                        )
                    }
                }
            }
        }
        item(key = "legend") {
            Text(
                "O consumo reflete somente refeições registradas. ≈ indica estimativa. Um valor parcial soma apenas os itens com informação disponível. Itens n/a identificam fontes em que o nutriente não se aplica.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NutrientComparison(
    label: String,
    planned: Amount?,
    consumed: Amount?,
    scale: Int,
    unit: String,
    hasRecords: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Planejado", style = MaterialTheme.typography.labelMedium)
                Text(
                    if (planned == null) "Sem planejamento" else amountLabel(planned, scale, unit),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Column(Modifier.weight(1f)) {
                Text("Consumido", style = MaterialTheme.typography.labelMedium, color = LingoTokens.colors.success)
                Text(
                    if (consumed == null && hasRecords) "Indisponível" else amountLabel(consumed, scale, unit),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
