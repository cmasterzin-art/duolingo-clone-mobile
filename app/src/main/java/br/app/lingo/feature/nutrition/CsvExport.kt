package br.app.lingo.feature.nutrition

import br.app.lingo.domain.nutrition.Amount
import br.app.lingo.domain.nutrition.ExtendedNutrient
import br.app.lingo.domain.nutrition.Meal
import br.app.lingo.domain.nutrition.Nutrition
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

internal object NutritionCsvExport {
    private val coreHeaders = listOf(
        "data",
        "categoria",
        "status",
        "refeicao",
        "energia_kcal",
        "proteina_g",
        "carboidratos_totais_g",
        "gorduras_g",
        "fibras_g"
    )

    private val extendedHeaders = listOf(
        ExtendedNutrient.SODIUM to "sodio_mg",
        ExtendedNutrient.TOTAL_SUGARS to "acucares_totais_g",
        ExtendedNutrient.ADDED_SUGARS to "acucares_adicionados_g",
        ExtendedNutrient.SATURATED_FAT to "gorduras_saturadas_g",
        ExtendedNutrient.CALCIUM to "calcio_mg",
        ExtendedNutrient.IRON to "ferro_mg",
        ExtendedNutrient.POTASSIUM to "potassio_mg",
        ExtendedNutrient.MAGNESIUM to "magnesio_mg",
        ExtendedNutrient.VITAMIN_C to "vitamina_c_mg",
        ExtendedNutrient.VITAMIN_B12 to "vitamina_b12_ug"
    )

    fun suggestedFilename(first: LocalDate, last: LocalDate): String =
        if (first == last) "lingo-nutricao-$first.csv" else "lingo-nutricao-${first}_a_$last.csv"

    fun buildCsv(days: List<HistoryDay>): String = buildString { writeCsv(days, this) }

    fun writeCsv(days: List<HistoryDay>, out: Appendable) = with(out) {
        appendLine((coreHeaders + extendedHeaders.map { it.second } + "observacoes_cobertura").joinToString(",") { escapeCsv(it) })
        days.forEach { day ->
            day.meals.forEach { row ->
                appendMealRow(
                    date = day.date,
                    category = row.category,
                    status = "planejado",
                    meal = row.planned,
                    macros = Nutrition.totals(row.planned.ingredients),
                    extended = Nutrition.extendedTotals(row.planned.ingredients)
                )
                row.consumed?.let { consumed ->
                    appendMealRow(
                        date = day.date,
                        category = row.category,
                        status = "consumido",
                        meal = consumed,
                        macros = row.savedTotals ?: Nutrition.totals(consumed.ingredients),
                        extended = row.savedExtendedTotals ?: Nutrition.extendedTotals(consumed.ingredients)
                    )
                }
            }
        }
    }

    private fun Appendable.appendMealRow(
        date: LocalDate,
        category: String,
        status: String,
        meal: Meal,
        macros: List<Amount>,
        extended: Map<ExtendedNutrient, Amount>
    ) {
        val coreCells = (0 until 5).map { idx ->
            formatCell(macros.getOrNull(idx), scale = if (idx == 0) 0 else 1)
        }
        val extCells = extendedHeaders.map { (nutrient, _) ->
            formatCell(extended[nutrient], scale = nutrient.scale)
        }
        val flags = buildList {
            if (macros.any { it.partial } || extended.values.any { it.partial }) add("parcial")
            if (macros.any { it.estimated } || extended.values.any { it.estimated }) add("estimado")
            if (macros.any { it.trace } || extended.values.any { it.trace }) add("tracos")
            if (macros.any { it.notApplicable } || extended.values.any { it.notApplicable }) add("na")
            if (meal.ingredients.any { it.food.carbMethod == "available" }) add("carb_disponivel_separado")
        }.joinToString(";")
        val cells = listOf(
            date.toString(),
            categoryNames[category] ?: category,
            status,
            sanitizeText(meal.name)
        ) + coreCells + extCells + flags
        appendLine(cells.joinToString(",") { escapeCsv(it) })
    }

    private fun formatCell(amount: Amount?, scale: Int): String {
        if (amount == null) return "?"
        val known = amount.known
        if (known == null) {
            return when {
                amount.trace -> "Tr"
                amount.notApplicable && !amount.partial -> "NA"
                else -> "?"
            }
        }
        return BigDecimal.valueOf(known).setScale(scale, RoundingMode.HALF_UP).toPlainString()
    }

    private fun sanitizeText(value: String): String =
        if (value.isNotEmpty() && value[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) "'$value" else value

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (!needsQuotes) value else "\"" + value.replace("\"", "\"\"") + "\""
    }
}
