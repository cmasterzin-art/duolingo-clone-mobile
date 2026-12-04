package br.app.lingo.domain.nutrition

data class NutritionFinding(val item: String, val reason: String)

data class NutritionAudit(val errors: List<NutritionFinding>, val limited: List<NutritionFinding>)

object NutritionCatalogValidator {
    private val tacoId = Regex("T[1-9][0-9]{0,2}")
    private val fdcId = Regex("U[1-9][0-9]{5}")
    private val categories = setOf("breakfast", "lunch", "snack", "dinner", "drink")
    private val fats = setOf("T260", "T261", "T272")
    private val proteins = setOf("U175177", "U171477", "T377", "T401")

    fun audit(
        foods: List<Food>,
        meals: List<Meal>,
        measures: List<HouseholdMeasure> = HouseholdMeasures.all
    ): NutritionAudit {
        val errors = mutableListOf<NutritionFinding>()
        val limited = mutableListOf<NutritionFinding>()
        fun reject(id: String, reason: String) { errors += NutritionFinding(id, reason) }

        foods.groupingBy { it.id }.eachCount().filterValues { it > 1 }.keys.forEach {
            reject(it, "Identificador de alimento duplicado.")
        }
        meals.groupingBy { it.id }.eachCount().filterValues { it > 1 }.keys.forEach {
            reject(it, "Identificador de receita duplicado.")
        }

        val knownFood = foods.associateBy { it.id }
        val knownDrink = meals.filter { it.category == "drink" }.associateBy { it.id }
        foods.forEach { food ->
            if (food.source.isBlank() || food.preparation.isBlank() || food.version.isBlank()) {
                reject(food.id, "Fonte, edição e estado de preparo são obrigatórios.")
            }
            if (food.extendedValues.values.any { !validNutrientToken(it) }) {
                reject(food.id, "Marcador inválido nos nutrientes estendidos.")
            }
            if (food.extendedProvenance.any { (nutrient, citation) ->
                    citation.isBlank() || nutrient !in food.extendedValues
                }
            ) {
                reject(food.id, "Proveniência estendida inválida ou sem nutriente correspondente.")
            }
            when {
                tacoId.matches(food.id) -> if (food.code != food.id || !food.url.contains("nepa.unicamp.br") ||
                    food.referenceGrams != 100.0 || food.carbMethod != "total"
                ) reject(food.id, "Código, base, unidade ou método TACO inválido.")
                fdcId.matches(food.id) -> if (food.code != "FDC " + food.id.drop(1) || !food.url.contains("fdc.nal.usda.gov") ||
                    food.referenceGrams != 100.0 || food.carbMethod != "total"
                ) reject(food.id, "Código, base, unidade ou método FDC inválido.")
                food.id in setOf("TAPIOCA", "COADO") -> if (food.values.any { it != "?" } || food.note.isBlank()) {
                    reject(food.id, "Composição indisponível exige motivo e campos em aberto.")
                }
                food.id == "GOMA-GUACIRA" -> if (food.code != "GUACIRA-ALMOFADA-500" ||
                    !food.url.contains("guacira.com.br") || food.carbMethod != "available"
                ) reject(food.id, "Rótulo da goma incompatível.")
                else -> reject(food.id, "Código desconhecido.")
            }
            if ("?" in food.values || food.carbMethod != "total") {
                limited += NutritionFinding(food.id, "Composição parcialmente disponível ou com carboidrato em metodologia separada.")
            }
        }
        meals.forEach { meal ->
            val ingredients = meal.ingredients
            if (meal.category !in categories || ingredients.isEmpty() || meal.yieldGrams <= 0.0 ||
                !meal.yieldGrams.isFinite() || ingredients.any { it.grams <= 0 || !it.grams.isFinite() }
            ) reject(meal.id, "Categoria, massa ou rendimento inválido.")
            if (ingredients.any { knownFood[it.food.id] != it.food }) reject(meal.id, "Ficha incorreta ou ingrediente ausente do catálogo.")
            val repeated = ingredients.groupingBy { it.food.id }.eachCount().filterValues { it > 1 }.keys
            if (repeated.isNotEmpty()) reject(meal.id, "Ingredientes redundantes: " + repeated.joinToString())
            if (repeated.any { it == "T492" || it in fats }) reject(meal.id, "Açúcar ou gordura contabilizados duas vezes.")
            if (meal.category == "breakfast") {
                val drink = knownDrink[meal.drinkId]
                val suffix = meal.id.substringAfter('-', "")
                val drinkLines = drink?.ingredients.orEmpty()
                if (drink == null || suffix != drink.id || !ingredients.containsAll(drinkLines)) {
                    reject(meal.id, "O café deve conter uma única bebida compatível com sua variante.")
                }
                val competing = ingredients.any { line -> knownDrink.values.filter { it.id != meal.drinkId }
                    .flatMap { it.ingredients }.any {
                        it.food.id == line.food.id && it.food.id !in setOf("U173647", "T492") &&
                            drinkLines.none { drinkLine -> drinkLine.food.id == line.food.id }
                    }
                }
                if (competing) reject(meal.id, "A receita contém componente exclusivo de outra bebida.")
            }
            if (meal.category == "lunch") {
                val ids = ingredients.map { it.food.id }.toSet()
                if (ids.intersect(proteins).size != 1 || "T91" !in ids || "T3" !in ids || "T561" !in ids) {
                    reject(meal.id, "O almoço requer um acompanhamento, uma proteína e a base cozida.")
                }
                val cooked = ingredients.filter { it.food.id in setOf("T3", "T561", "T91") }
                if (cooked.any { !it.food.preparation.contains("cozid", ignoreCase = true) }) {
                    reject(meal.id, "Foi usada uma ficha de alimento cru no lugar de uma massa cozida.")
                }
                if ("T401" in ids && "T272" in ids) reject(meal.id, "A gordura da fritura já está na ficha do empanado.")
            }
            if (ingredients.isNotEmpty() && ingredients.all { it.grams > 0 }) {
                val total = Nutrition.totals(ingredients)
                for (index in 0..4) {
                    val lost = ingredients.any { line -> line.food.values[index] == "?" ||
                        (index == 2 && line.food.carbMethod != "total") }
                    if (lost && !total[index].partial) reject(meal.id, "Valor desconhecido somado como zero.")
                }
            }
        }
        measures.groupingBy { it.foodId to it.unitLabel.trim().lowercase() }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .forEach { (foodId, unitLabel) ->
                reject(foodId, "Medida caseira duplicada para '$unitLabel'.")
            }
        measures.forEach { measure ->
            val food = knownFood[measure.foodId]
            if (food == null) {
                reject(measure.foodId, "Medida caseira referencia alimento ausente do catálogo.")
            }
            if (!measure.gramsPerUnit.isFinite() || measure.gramsPerUnit <= 0.0 || measure.sourceCitation.isBlank()) {
                reject(measure.foodId, "Medida caseira com massa inválida ou sem citação oficial.")
            }
        }
        return NutritionAudit(errors, limited)
    }
}
