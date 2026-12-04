package br.app.lingo.feature.nutrition

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoFeedbackBanner
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import br.app.lingo.domain.nutrition.*
import java.time.LocalDate
import java.util.UUID

@Composable
internal fun WeightInput(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    OutlinedTextField(value, onValueChange, modifier.fillMaxWidth(), label = { Text(label) },
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}

@Composable
internal fun MealDetails(
    meal: Meal,
    onBack: () -> Unit,
    choose: Boolean = false,
    canEdit: Boolean = true,
    actionLabel: String? = null,
    onCompare: (() -> Unit)? = null,
    onUse: () -> Unit
) {
    var detail by remember { mutableStateOf<Food?>(null) }
    var showAllExtended by remember { mutableStateOf(false) }
    detail?.let { FoodInfoDialog(it, { detail = null }) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            PageHeader(meal.name, onBack)
            Text(categoryNames.getValue(meal.category), style = MaterialTheme.typography.labelLarge)
            Text(meal.preparation)
            Text("Rendimento de referência: ${grams(meal.yieldGrams)} g")
            if (meal.note.isNotBlank()) Text(meal.note, style = MaterialTheme.typography.bodySmall)
            Text("Ingredientes e porções", style = MaterialTheme.typography.titleMedium)
        }
        items(meal.ingredients) { i ->
            Column {
                Text("${i.food.name} · ${grams(i.grams)} g")
                Text(summaryLine(Nutrition.totals(listOf(i))), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { detail = i.food }) { Text("Fonte e preparo · ${i.food.code}") }
                HorizontalDivider()
            }
        }
        item {
            Text("Composição da receita", style = MaterialTheme.typography.titleMedium)
            Text(summaryLine(Nutrition.totals(meal.ingredients)))
            AvailableCarbs(meal.ingredients)
            ExtendedNutrientsPreview(meal.ingredients, showAllExtended) { showAllExtended = !showAllExtended }
            if (canEdit) NutritionAction(actionLabel ?: if (choose) "Planejar esta refeição" else "Ajustar porções", onClick = onUse)
            if (onCompare != null) TextButton(onClick = onCompare) { Text("Comparar ingredientes") }
        }
    }
}

@Composable
internal fun AvailableCarbs(ingredients: List<Ingredient>) {
    if (ingredients.any { it.food.carbMethod == "available" && it.grams > 0 }) {
        Text("Carboidratos disponíveis: ${Nutrition.format(Nutrition.availableCarbs(ingredients), 2)} g",
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun ExtendedNutrientsPreview(
    ingredients: List<Ingredient>,
    showAll: Boolean,
    onToggleAll: () -> Unit
) {
    val totals = remember(ingredients) { Nutrition.extendedTotals(ingredients) }
    val shown = if (showAll) ExtendedNutrient.entries else ExtendedNutrient.highPriority
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Nutrientes estendidos", style = MaterialTheme.typography.titleSmall)
        shown.forEach { nutrient ->
            Text(
                "${nutrient.labelPt}: ${Nutrition.formatExtended(totals.getValue(nutrient), nutrient)}",
                style = MaterialTheme.typography.bodySmall
            )
        }
        TextButton(onClick = onToggleAll) {
            Text(if (showAll) "Ocultar complementares" else "Ver minerais e vitaminas")
        }
    }
}

private data class EditLine(
    val key: String,
    val food: Food,
    val mass: String,
    val measure: MeasureOption? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MealEditor(initial: Meal, foods: List<Food>, isRecord: Boolean, date: LocalDate,
    onBack: () -> Unit, onSave: (Meal) -> Unit, options: List<Meal> = Catalog.options(initial.category),
    personalMeasures: PersonalMeasureStore? = null, isCorrection: Boolean = false) {
    var base by remember(initial) { mutableStateOf(initial) }
    var variantPicker by remember { mutableStateOf(false) }
    if (variantPicker) {
        AlertDialog(onDismissRequest = { variantPicker = false }, title = { Text("Refeição desta categoria") },
            text = {
                LazyColumn(Modifier.heightIn(max = 380.dp)) { items(options, key = { it.id }) { m ->
                    TextButton(onClick = { base = m; variantPicker = false }) { Text(m.name) }
                } }
            }, confirmButton = { TextButton(onClick = { variantPicker = false }) { Text("Voltar") } })
    }
    key(base) {
        val lines = remember { mutableStateListOf<EditLine>().apply {
            base.ingredients.forEach { add(EditLine(UUID.randomUUID().toString(), it.food, decimalInput(it.grams))) }
        } }
        var yield by remember { mutableStateOf(decimalInput(base.yieldGrams)) }
        var serving by remember { mutableStateOf("") }
        var note by remember { mutableStateOf(base.preparation) }
        var picker by remember { mutableStateOf<String?>(null) }
        var detail by remember { mutableStateOf<Food?>(null) }
        var measure by remember { mutableStateOf<String?>(null) }
        var manualMeasure by remember { mutableStateOf<String?>(null) }
        var editQuantity by remember { mutableStateOf<String?>(null) }
        var validation by remember { mutableStateOf<String?>(null) }
        var showTapioca by remember { mutableStateOf(false) }
        var showCoagem by remember { mutableStateOf(false) }
        var showNutrients by remember { mutableStateOf(false) }
        var showAllExtended by remember { mutableStateOf(false) }
        val tapiocaIndex = lines.indexOfFirst { it.food.id == "TAPIOCA" }
        val juiceId = base.drinkId ?: base.id
        val technique = juiceTechnique(juiceId)
        val drink = Catalog.options("drink").firstOrNull { it.id == juiceId }
        val extractable = technique != null && drink != null &&
            lines.takeLast(drink.ingredients.size).map { it.food.id } == drink.ingredients.map { it.food.id }

        fun applyPreparation(indices: Set<Int>, replacements: List<Ingredient>, readyMass: Double) {
            val currentYield = validMass(yield)
            if (currentYield == null || lines.any { number(it.mass) == null }) {
                validation = "Confira os pesos atuais antes de ajustar o preparo."
                return
            }
            val current = base.copy(yieldGrams = currentYield,
                ingredients = lines.map { Ingredient(it.food, checkNotNull(number(it.mass))) })
            val adjusted = try {
                replacePreparation(current, indices, replacements, readyMass)
            } catch (_: IllegalArgumentException) {
                validation = "Confira as massas e o rendimento informado."
                return
            }
            lines.clear()
            lines.addAll(adjusted.ingredients.map {
                EditLine(UUID.randomUUID().toString(), it.food, decimalInput(it.grams))
            })
            yield = decimalInput(adjusted.yieldGrams)
            validation = null
        }
        if (showTapioca && tapiocaIndex >= 0) {
            TapiocaPreparationDialog(foods, { showTapioca = false }) { raw, readyMass ->
                applyPreparation(setOf(tapiocaIndex), listOf(raw), readyMass)
                showTapioca = false
            }
        }
        if (showCoagem && extractable) {
            JuicePreparationDialog(technique, foods, { showCoagem = false }) { liquid, readyMass, mixed ->
                val beverageIndices = (lines.size - drink.ingredients.size until lines.size).toSet()
                val laterAdditions = if (mixed) emptyList() else beverageIndices.mapNotNull { index ->
                    val row = lines[index]
                    val mass = number(row.mass)
                    if (row.food.id == technique.sourceFruitId || mass == null || mass <= 0) null
                    else Ingredient(row.food, mass)
                }
                applyPreparation(beverageIndices, listOf(liquid) + laterAdditions, readyMass)
                showCoagem = false
            }
        }
        fun update(k: String, transform: (EditLine) -> EditLine) {
            val idx = lines.indexOfFirst { it.key == k }
            if (idx >= 0) lines[idx] = transform(lines[idx])
        }
        detail?.let { FoodInfoDialog(it, { detail = null }) }
        (measure ?: manualMeasure)?.let { target ->
            val current = lines.firstOrNull { it.key == target }
            if (current != null) {
                val calibrated = nutritionQuery(personalMeasures, current.food.id) {
                    personalMeasures?.forFood(current.food.id).orEmpty()
                }.orEmpty()
                if (measure != null) {
                    PortionUnitDialog(
                        food = current.food,
                        selected = current.measure,
                        measures = remember(current.food.id, calibrated) { buildMeasureOptions(current.food.id, calibrated) },
                        onDismiss = { measure = null },
                        onManual = { measure = null; manualMeasure = target },
                        onSelect = { option -> update(target) { it.copy(measure = option) }; measure = null }
                    )
                } else MeasureDialog(
                    food = current.food,
                    personalMeasures = calibrated,
                    onBack = { manualMeasure = null }
                ) { grams ->
                    update(target) { it.copy(mass = decimalInput(grams), measure = null) }
                    manualMeasure = null
                }
            }
        }
        editQuantity?.let { target ->
            lines.firstOrNull { it.key == target }?.let { line ->
                PortionValueDialog(
                    food = line.food,
                    mass = number(line.mass) ?: 0.0,
                    measure = line.measure,
                    onDismiss = { editQuantity = null },
                    onSave = { mass ->
                        update(target) { it.copy(mass = decimalInput(mass)) }
                        editQuantity = null
                    }
                )
            }
        }
        picker?.let { target ->
            FoodPicker(foods, { picker = null }) { food ->
                if (target == "add") lines.add(EditLine(UUID.randomUUID().toString(), food, ""))
                else update(target) { it.copy(food = food, measure = null) }
                picker = null
            }
        }

        val weightsValid = lines.all { number(it.mass) != null } && lines.any { (number(it.mass) ?: 0.0) > 0 }
        val yieldG = validMass(yield)
        val servingG = if (serving.isBlank()) yieldG else validMass(serving)
        val draft = if (weightsValid && yieldG != null && servingG != null) {
            val whole = base.copy(preparation = note, yieldGrams = yieldG,
                ingredients = lines.map { Ingredient(it.food, number(it.mass)!!) })
            if (serving.isBlank()) whole else try {
                whole.copy(yieldGrams = servingG, ingredients = Nutrition.serving(whole, servingG))
            } catch (_: IllegalArgumentException) {
                null
            }
        } else null
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(LingoTokens.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(LingoTokens.spacing.md)
        ) {
            item(key = "header") {
                PageHeader(
                    when {
                        isCorrection -> "Corrigir consumo"
                        isRecord -> "Ajustar consumo"
                        else -> "Editar planejamento"
                    },
                    onBack
                )
                LingoCard(containerColor = LingoTokens.colors.surfaceCard) {
                    LingoSectionHeader(
                        title = base.name,
                        subtitle = "${date.format(dateFormat)} · ${categoryNames.getValue(base.category)}",
                        trailing = { NutritionMark(mealSymbol(base.category)) }
                    )
                    if (isRecord) TextButton(onClick = { variantPicker = true }) { Text("Consumiu outra refeição? Escolher") }
                    if (base.note.isNotBlank()) Text(base.note, style = MaterialTheme.typography.bodySmall)
                    if (tapiocaIndex >= 0) TextButton(onClick = { showTapioca = true }) { Text("Calcular tapioca pela goma") }
                    if (extractable) TextButton(onClick = { showCoagem = true }) { Text("Ajustar suco coado") }
                }
            }
            item(key = "ingredients-heading") {
                LingoSectionHeader(title = "Ingredientes da receita")
            }
            itemsIndexed(lines, key = { _, item -> item.key }) { _, line ->
                PortionIngredientRow(
                    food = line.food,
                    mass = number(line.mass) ?: 0.0,
                    measure = line.measure,
                    onMass = { mass -> update(line.key) { it.copy(mass = decimalInput(mass)) } },
                    onEditMass = { editQuantity = line.key },
                    onMeasure = { measure = line.key },
                    onReplace = { picker = line.key },
                    onRemove = { lines.removeAll { it.key == line.key } },
                    onInspect = { detail = line.food }
                )
            }
            item {
                OutlinedButton(onClick = { picker = "add" }) { Text("Adicionar ingrediente") }
                if (base.category == "drink" || base.drinkId != null)
                    Text("Se coar a fruta e descartar polpa, substitua-a pela opção de suco coado ou por um rótulo compatível.",
                        style = MaterialTheme.typography.bodySmall)
            }
            item(key = "serving") {
                LingoCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                    LingoSectionHeader(title = "Preparo e porção")
                    var showPreparation by remember { mutableStateOf(false) }
                    TextButton(onClick = { showPreparation = !showPreparation }) {
                        Text(if (showPreparation) "Ocultar preparo" else "Editar preparo")
                    }
                    if (showPreparation) {
                        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("Preparo efetivo") })
                    }
                    WeightInput(yield, { yield = it }, "Rendimento total pronto (g)")
                    WeightInput(serving, { serving = it }, "Porção ${if (isRecord) "consumida" else "planejada"} (g)")
                    Text("Deixe a porção em branco para usar a receita inteira.", style = MaterialTheme.typography.bodySmall)
                }
            }
            item(key = "preview") {
                LingoCard(containerColor = LingoTokens.colors.successContainer, contentColor = LingoTokens.colors.onSuccessContainer) {
                    LingoSectionHeader(title = "Composição da porção")
                    if (draft != null) {
                        Text(summaryLine(Nutrition.totals(draft.ingredients)))
                        AvailableCarbs(draft.ingredients)
                        TextButton(onClick = { showNutrients = !showNutrients }) {
                            Text(if (showNutrients) "Ocultar composição detalhada" else "Ver composição detalhada")
                        }
                        if (showNutrients) {
                            ExtendedNutrientsPreview(draft.ingredients, showAllExtended) { showAllExtended = !showAllExtended }
                        }
                    } else Text("Preencha os pesos para calcular.")
                    validation?.let { LingoFeedbackBanner(message = it, tone = LingoTone.Error) }
                    NutritionAction(
                        label = if (isCorrection) "Salvar correção" else if (isRecord) "Salvar consumo" else "Salvar planejamento",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (draft == null) validation = "Informe pesos válidos, rendimento positivo e pelo menos um ingrediente."
                            else onSave(draft)
                        }
                    )
                }
            }
        }
    }
}

private fun decimalInput(n: Double): String =
    java.math.BigDecimal.valueOf(n).stripTrailingZeros().toPlainString().replace('.', ',')

@Composable
private fun FoodPicker(foods: List<Food>, onBack: () -> Unit, select: (Food) -> Unit) {
    var query by remember { mutableStateOf("") }
    val matches = remember(foods, query) { QuickPortionStore.searchFoods(foods, query) }
    AlertDialog(onDismissRequest = onBack, title = { Text("Selecionar ingrediente") }, text = {
        Column {
            OutlinedTextField(query, { query = it }, singleLine = true, label = { Text("Buscar alimento") })
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                items(matches, key = { it.id }) { food ->
                    TextButton(onClick = { select(food) }) { Text(food.name + " · " + food.code) }
                }
                if (matches.isEmpty()) item { Text("Nenhum alimento encontrado.") }
            }
        }
    }, confirmButton = { TextButton(onClick = onBack) { Text("Voltar") } })
}

@Composable
internal fun MeasureDialog(
    food: Food,
    personalMeasures: List<PersonalMeasure> = emptyList(),
    onBack: () -> Unit,
    accept: (Double) -> Unit
) {
    val official = remember(food.id) { HouseholdMeasures.forFood(food.id) }
    var quantity by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("") }
    var equivalence by remember { mutableStateOf("") }
    var citation by remember { mutableStateOf<String?>(null) }
    val converted = if (unit.isNotBlank() && validMass(quantity) != null) runCatching {
        Nutrition.convert(validMass(quantity)!!, unit, validMass(equivalence))
    }.getOrNull() else null
    AlertDialog(onDismissRequest = onBack, title = { Text("Medida de ${food.name}") }, text = {
        LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (official.isNotEmpty()) {
                item { Text("Medidas oficiais (IBGE POF / fonte)", style = MaterialTheme.typography.labelLarge) }
                items(official, key = { it.unitLabel + it.utensil }) { item ->
                    TextButton(onClick = {
                        unit = item.unitLabel
                        equivalence = decimalInput(item.gramsPerUnit)
                        citation = item.sourceCitation
                    }) {
                        Text("${item.utensil} · ${grams(item.gramsPerUnit)} g")
                    }
                }
            }
            if (personalMeasures.isNotEmpty()) {
                item { Text("Minhas medidas calibradas", style = MaterialTheme.typography.labelLarge) }
                items(personalMeasures, key = { it.id }) { item ->
                    TextButton(onClick = {
                        unit = item.unit
                        equivalence = decimalInput(item.gramsPerUnit)
                        citation = "Calibração pessoal: ${item.label}"
                    }) {
                        Text("${item.label} (${item.unit}) · ${grams(item.gramsPerUnit)} g")
                    }
                }
            }
            item {
                OutlinedTextField(unit, { unit = it; citation = null }, label = { Text("Unidade (g, kg, colher…)") }, singleLine = true)
                WeightInput(quantity, { quantity = it }, "Quantidade de medidas")
                if (unit.trim().lowercase() !in setOf("g", "mg", "kg"))
                    WeightInput(equivalence, { equivalence = it }, "Gramas por medida deste alimento")
                citation?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                converted?.let { Text("Peso da porção: ${grams(it)} g", style = MaterialTheme.typography.labelLarge) }
            }
        }
    }, confirmButton = { TextButton(onClick = { converted?.let(accept) }, enabled = converted != null) { Text("Aplicar") } },
        dismissButton = { TextButton(onClick = onBack) { Text("Voltar") } })
}
