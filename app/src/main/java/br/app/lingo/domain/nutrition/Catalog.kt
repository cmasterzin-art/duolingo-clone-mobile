package br.app.lingo.domain.nutrition

/** Original recipe templates. Gram amounts are editable examples of edible mass. */
object Catalog {
    val foods: List<Food> = foodLibrary
    private val byId = foods.associateBy(Food::id)
    private fun ingredients(vararg portions: Pair<String, Int>): List<Ingredient> =
        portions.map { (id, grams) -> Ingredient(byId.getValue(id), grams.toDouble()) }

    private fun recipe(
        id: String, category: String, name: String, preparation: String,
        ingredients: List<Ingredient>, note: String = "", yieldGrams: Double? = null,
        drinkId: String? = null
    ) = Meal(id, category, name, preparation, yieldGrams ?: ingredients.sumOf { it.grams },
        ingredients, note, drinkId)

    private val drinks: List<Meal> = listOf(
        recipe("SU01", "drink", "Suco de acerola", "Bata a polpa e a água. Sirva sem coar.",
            ingredients("T170" to 80, "U173647" to 160)),
        recipe("SU02", "drink", "Suco de maracujá", "Misture a polpa, a água e o açúcar.",
            ingredients("T233" to 60, "U173647" to 170, "T492" to 10)),
        recipe("SU03", "drink", "Suco de goiaba", "Bata a goiaba com casca e a água. Sirva sem coar.",
            ingredients("T200" to 100, "U173647" to 140),
            "Para coar, troque os ingredientes por uma ficha da bebida após o descarte da polpa."),
        recipe("SU04", "drink", "Limonada", "Esprema o limão e misture o suco, a água e o açúcar.",
            ingredients("T218" to 40, "U173647" to 190, "T492" to 10)),
        recipe("CH01", "drink", "Chá de camomila", "Prepare a infusão, coe e pese a bebida pronta.",
            ingredients("U174156" to 200)),
        recipe("CH02", "drink", "Chá de erva-doce", "Prepare a infusão a 5%, coe e pese a bebida pronta.",
            ingredients("T475" to 200)),
        recipe("CH03", "drink", "Chá de cidreira", "Prepare a infusão, coe e pese a bebida pronta.",
            ingredients("U173232" to 200), "A composição usa chá de ervas genérico."),
        recipe("CH04", "drink", "Chá de cidreira adoçado", "Misture a infusão pronta e o açúcar até dissolver.",
            ingredients("U173232" to 188, "T492" to 12),
            "Receita estimada de 200 g. Os 12 g de açúcar já fazem parte da ficha. Ajuste a linha de açúcar se necessário."),
        recipe("BE01", "drink", "Leite com achocolatado", "Misture o leite e o achocolatado em pó.",
            ingredients("U172217" to 200, "T491" to 20),
            "Rendimento aproximado de 220 g. Substitua o pó genérico pelo rótulo do seu produto.")
    )

    private val breakfastBases = listOf(
        recipe("CF01", "breakfast", "Pão com ovo e requeijão",
            "Recheie o pão com ovo cozido e requeijão. Sirva com a banana.",
            ingredients("T53" to 60, "T488" to 100, "T468" to 30, "T182" to 100)),
        recipe("CF02", "breakfast", "Pão com queijo",
            "Recheie o pão com o queijo e sirva com a banana.",
            ingredients("T53" to 60, "T461" to 50, "T182" to 100)),
        recipe("CF03", "breakfast", "Tapioca com ovo",
            "Prepare a tapioca sem manteiga e recheie com ovo cozido. Sirva com a banana.",
            ingredients("TAPIOCA" to 60, "T488" to 100, "T182" to 100))
    )

    private fun breakfasts() = breakfastBases.flatMap { base ->
        drinks.filter { it.id.startsWith("SU") || (it.id == "BE01" && base.id != "CF03") }.map { drink ->
            recipe("${base.id}-${drink.id}", "breakfast", "${base.name} · ${drink.name}",
                base.preparation + " " + drink.preparation, base.ingredients + drink.ingredients,
                listOf("A bebida escolhida já está incluída.", drink.note).filter { it.isNotBlank() }.joinToString(" "),
                drinkId = drink.id)
        }
    }

    private val lunchBase = ingredients("T3" to 180, "T561" to 150, "T78" to 50,
        "T157" to 100, "T260" to 5)

    private fun lunches(): List<Meal> {
        val sides = listOf(
            recipe("AC01", "side", "Batata cozida", "Cozinhe a batata descascada em água.",
                ingredients("T91" to 120)),
            recipe("AC02", "side", "Purê de batata", "Amasse a batata cozida e incorpore leite e manteiga.",
                ingredients("T91" to 100, "U172217" to 25, "T261" to 5))
        )
        val proteins = listOf("PR01" to "U175177", "PR02" to "U171477",
            "PR03" to "T377", "PR04" to "T401")
        return sides.flatMap { side ->
            proteins.map { (code, foodId) ->
                val protein = byId.getValue(foodId)
                recipe("AL00-${side.id}-$code", "lunch", "${protein.name} com ${side.name.lowercase(java.util.Locale.ROOT)}",
                    "Pese arroz e feijão cozidos em água. Tempere a salada com o azeite indicado. " +
                        side.preparation + " Pese a proteína pronta.",
                    lunchBase + side.ingredients + Ingredient(protein, 150.0), protein.note)
            }
        }
    }

    private fun snacks(): List<Meal> {
        val smoothie = listOf("T182", "T200", "T239").map { fruit ->
            recipe("LN01-$fruit", "snack", "Vitamina de ${byId.getValue(fruit).name} com biscoito",
                "Bata o leite com a fruta e sirva com o biscoito à parte.",
                ingredients("U172217" to 200, fruit to 100, "T13" to 25),
                "A vitamina rende cerca de 300 g, além dos 25 g de biscoito.")
        }
        val yoghurt = listOf("T229", "T182", "T256").map { fruit ->
            recipe("LN02-$fruit", "snack", "${byId.getValue(fruit).name} com iogurte e aveia",
                "Misture a fruta com o iogurte, a aveia, a chia e o leite condensado, sem cocção.",
                ingredients("T448" to 170, "T7" to 30, "U170554" to 10, "T453" to 15, fruit to 100),
                "Para misturar frutas, divida a porção de 100 g como preferir. Os 15 g de leite condensado são uma referência editável.")
        }
        return smoothie + yoghurt + listOf(
            recipe("LN03", "snack", "Salada de frutas", "Corte as frutas e misture. Sirva sem calda.",
                ingredients("T222" to 50, "T182" to 50, "T229" to 50, "T256" to 50)),
            recipe("LN04", "snack", "Laranja com bagaço", "Descasque e pese a parte comestível.",
                ingredients("T214" to 150)))
    }

    private val dinners = listOf(
        recipe("JT01", "dinner", "Hambúrguer artesanal", "Grelhe a carne sem óleo adicional e monte o pão com alface e tomate.",
            ingredients("U172796" to 70, "T326" to 120, "T78" to 30, "T157" to 50),
            "O acém moído cozido aproxima o hambúrguer pronto. Peso, corte e teor de gordura podem variar. Maionese opcional (15 g), disponível na biblioteca."),
        recipe("JT02", "dinner", "Cuscuz temperado com carne", "Prepare o cuscuz com água e sal. Pese o cuscuz e a carne já cozidos. Refogue cebola e tomate no óleo e misture tudo.",
            ingredients("T533" to 200, "T326" to 150, "T107" to 20, "T157" to 30, "T272" to 5),
            "Os ingredientes somam 405 g. O rendimento final estima uma pequena perda de água e pode ser substituído pelo peso medido.", 400.0),
        recipe("JT03", "dinner", "Pão com ovo e requeijão", "Recheie o pão com o ovo cozido e o requeijão, sem óleo ou manteiga adicional.",
            ingredients("T53" to 60, "T488" to 100, "T468" to 30))
    )

    val meals: List<Meal> = breakfasts() + lunches() + snacks() + dinners + drinks
    fun options(category: String): List<Meal> = meals.filter { it.category == category }
}
