package br.app.lingo.feature.nutrition

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.app.lingo.domain.nutrition.Food


@Composable
internal fun FoodInfoDialog(food: Food, onBack: () -> Unit) {
    AlertDialog(onDismissRequest = onBack, title = { Text(food.name) }, text = {
        SelectionContainer {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(food.category + " · " + food.preparation)
                Text("Referência: ${grams(food.referenceGrams)} g", style = MaterialTheme.typography.titleSmall)
                food.values.forEachIndexed { index, raw ->
                    val label = if (index == 2) when (food.carbMethod) {
                        "available" -> "Carboidratos disponíveis"; "unknown" -> "Carboidratos (método desconhecido)"
                        else -> nutrientNames[index]
                    } else nutrientNames[index]
                    val value = when (raw) {
                        "?" -> "indisponível"; "NA" -> "não aplicável"; "Tr" -> "traços"
                        else -> (if (raw.startsWith("~")) "estimado · " else "") +
                            raw.removePrefix("~").replace('.', ',') + if (index == 0) " kcal" else " g"
                    }
                    Text("$label: $value")
                }
                if (food.extendedValues.isNotEmpty()) {
                    Text("Nutrientes estendidos", style = MaterialTheme.typography.titleSmall)
                    br.app.lingo.domain.nutrition.ExtendedNutrient.entries.forEach { nutrient ->
                        val raw = food.extendedValues[nutrient] ?: "?"
                        val formatted = when (raw) {
                            "?" -> "indisponível"; "NA" -> "não aplicável"; "Tr" -> "traços"
                            else -> (if (raw.startsWith("~")) "estimado · " else "") +
                                raw.removePrefix("~").replace('.', ',') + " " + nutrient.unit
                        }
                        val prov = food.extendedProvenance[nutrient]?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                        Text("${nutrient.labelPt}: $formatted$prov", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text("Fonte: ${food.source} · ${food.code} · ${food.version}")
                if (food.url.isNotBlank()) Text(food.url, style = MaterialTheme.typography.bodySmall)
                if (food.note.isNotBlank()) Text(food.note)
                if (food.synonyms.isNotEmpty()) Text("Outros nomes: ${food.synonyms.joinToString()}")
            }
        }
    }, confirmButton = { TextButton(onClick = onBack) { Text("Fechar") } })
}
