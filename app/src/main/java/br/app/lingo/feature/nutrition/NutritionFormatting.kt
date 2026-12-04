package br.app.lingo.feature.nutrition

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoTokens
import br.app.lingo.domain.nutrition.Amount
import br.app.lingo.domain.nutrition.Nutrition
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val pt: Locale = Locale.forLanguageTag("pt-BR")
internal val dateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d 'de' MMMM", pt)
private val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val recordTime = DateTimeFormatter.ofPattern("HH:mm", pt)
internal fun nutritionTime(recordedAt: String?): String? =
    recordedAt?.let { timestamp -> runCatching { ZonedDateTime.parse(timestamp).format(recordTime) }.getOrNull() }

internal fun recordedNutritionTotals(rows: List<DayMeal>): List<Amount>? {
    val sources = rows.mapNotNull { row ->
        row.consumed?.let { meal ->
            if (row.savedTotals?.size == nutrientNames.size) row
            else row.copy(savedTotals = Nutrition.totals(meal.ingredients))
        }
    }
    return sources.takeIf { it.isNotEmpty() }?.let(::consumedTotals)
}

internal val nutrientNames = listOf("Energia", "Proteína", "Carboidratos totais", "Gorduras", "Fibras")

internal fun grams(n: Double): String =
    java.text.DecimalFormat("0.###", java.text.DecimalFormatSymbols(pt)).format(n)

private val decimalMass = Regex("(?:[0-9]+(?:[.][0-9]*)?|[.][0-9]+)")
internal fun number(s: String): Double? = s.trim().replace(',', '.')
    .takeIf(decimalMass::matches)
    ?.toDoubleOrNull()
    ?.takeIf { it.isFinite() && it >= 0 }

internal fun validMass(s: String): Double? = number(s)?.takeIf { it > 0 }

internal fun summaryLine(amounts: List<Amount>): String = amounts.mapIndexed { index, amount ->
    val names = listOf("kcal", "g prot.", "g carb.", "g gord.", "g fibra")
    "${Nutrition.format(amount, index)} ${names[index]}"
}.joinToString("  ·  ")

@Composable
internal fun PageHeader(title: String, onBack: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(
            onClick = onBack,
            modifier = Modifier
                .defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                .semantics { contentDescription = "Voltar" }
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.size(6.dp))
            Text("Voltar")
        }
        Text(
            text = title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
    }
}
