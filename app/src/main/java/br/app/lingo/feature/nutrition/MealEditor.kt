package br.app.lingo.feature.nutrition

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoEmptyState
import br.app.lingo.core.LingoFeedbackBanner
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import br.app.lingo.core.LingoTopBar
import br.app.lingo.domain.nutrition.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

@Composable
internal fun WeightInput(value: String, onValueChange: (String) -> Unit, label: String,
    modifier: Modifier = Modifier, imeAction: ImeAction = ImeAction.Done) {
    OutlinedTextField(value, onValueChange, modifier.fillMaxWidth(), label = { Text(label) },
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction))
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
    var showNutrients by rememberSaveable(meal.id) { mutableStateOf(false) }
    var showAllExtended by rememberSaveable(meal.id) { mutableStateOf(false) }
    detail?.let { FoodInfoDialog(it, { detail = null }) }
    Column(Modifier.fillMaxSize()) {
        LingoTopBar(meal.name, onBack)
        LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                LingoCard {
                    LingoSectionHeader(
                        title = categoryNames.getValue(meal.category),
                        subtitle = "Rendimento de referência: ${grams(meal.yieldGrams)} g",
                        trailing = { NutritionMark(mealSymbol(meal.category)) }
                    )
                    if (meal.preparation.isNotBlank()) Text(meal.preparation)
                    if (meal.note.isNotBlank()) Text(meal.note, style = MaterialTheme.typography.bodySmall)
                    if (canEdit) NutritionAction(
                        actionLabel ?: if (choose) "Planejar esta refeição" else "Ajustar porções",
                        onClick = onUse, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item { LingoSectionHeader(title = "Ingredientes e porções") }
            items(meal.ingredients) { i ->
                LingoCard(onClick = { detail = i.food }, contentPadding = PaddingValues(12.dp)) {
                    Text("${i.food.name} · ${grams(i.grams)} g", style = MaterialTheme.typography.titleSmall)
                    Text(summaryLine(Nutrition.totals(listOf(i))), style = MaterialTheme.typography.bodySmall)
                    Text("Fonte e preparo · ${i.food.code}", color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
            item {
                LingoCard {
                    LingoSectionHeader(title = "Composição da receita")
                    Text(summaryLine(Nutrition.totals(meal.ingredients)))
                    AvailableCarbs(meal.ingredients)
                    TextButton(onClick = { showNutrients = !showNutrients }) {
                        Text(if (showNutrients) "Ocultar composição detalhada" else "Ver composição detalhada")
                    }
                    if (showNutrients) {
                        ExtendedNutrientsPreview(meal.ingredients, showAllExtended) { showAllExtended = !showAllExtended }
                    }
                    if (onCompare != null) TextButton(onClick = onCompare) { Text("Comparar ingredientes") }
                }
            }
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

// A saved meal may contain an older version of a label. Keep that exact food and the raw
// mass input (including incomplete decimals) instead of reconstructing from the current catalog.
private val editLinesSaver = Saver<SnapshotStateList<EditLine>, String>(
    save = { lines ->
        JSONArray().apply {
            lines.forEach { line ->
                put(JSONObject().apply {
                    put("key", line.key)
                    put("food", Snapshot.food(line.food))
                    put("mass", line.mass)
                    line.measure?.let { m ->
                        put("measure", JSONArray(listOf(m.id, m.label, m.unitLabel, m.gramsPerUnit, m.sourceLabel)))
                    }
                })
            }
        }.toString()
    },
    restore = { encoded ->
        val rows = JSONArray(encoded)
        mutableStateListOf<EditLine>().apply {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val measure = row.optJSONArray("measure")?.let {
                    MeasureOption(it.getString(0), it.getString(1), it.getString(2), it.getDouble(3), it.getString(4))
                }
                add(EditLine(row.getString("key"), Snapshot.readFood(row.getJSONObject("food")), row.getString("mass"), measure))
            }
        }
    }
)

@Composable
internal fun MealEditor(initial: Meal, foods: List<Food>, isRecord: Boolean, date: LocalDate,
    onBack: () -> Unit, onSave: (Meal) -> Unit, options: List<Meal> = Catalog.options(initial.category),
    personalMeasures: PersonalMeasureStore? = null, isCorrection: Boolean = false) {
    var variantId by rememberSaveable(initial, date) { mutableStateOf<String?>(null) }
    val base = options.firstOrNull { it.id == variantId } ?: initial
    var variantPicker by remember { mutableStateOf(false) }
    if (variantPicker) {
        AlertDialog(onDismissRequest = { variantPicker = false }, title = { Text("Refeição desta categoria") },
            text = {
                LazyColumn(Modifier.heightIn(max = 380.dp)) { items(options, key = { it.id }) { m ->
                    TextButton(onClick = { variantId = m.id; variantPicker = false }) { Text(m.name) }
                } }
            }, confirmButton = { TextButton(onClick = { variantPicker = false }) { Text("Voltar") } })
    }
    key(date.toString(), initial.id, variantId) {
        val lines = rememberSaveable(saver = editLinesSaver) { mutableStateListOf<EditLine>().apply {
            base.ingredients.forEach { add(EditLine(UUID.randomUUID().toString(), it.food, decimalInput(it.grams))) }
        } }
        var yield by rememberSaveable { mutableStateOf(decimalInput(base.yieldGrams)) }
        var serving by rememberSaveable { mutableStateOf("") }
        var note by rememberSaveable { mutableStateOf(base.preparation) }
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
        Column(Modifier.fillMaxSize()) {
            LingoTopBar(
                when {
                    isCorrection -> "Corrigir consumo"
                    isRecord -> "Ajustar consumo"
                    else -> "Editar planejamento"
                },
                onBack
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(LingoTokens.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(LingoTokens.spacing.md)
            ) {
                item(key = "header") {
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
                        var showPreparation by rememberSaveable { mutableStateOf(false) }
                        TextButton(onClick = { showPreparation = !showPreparation }) {
                            Text(if (showPreparation) "Ocultar preparo" else "Editar preparo")
                        }
                        if (showPreparation) {
                            OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("Preparo efetivo") },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
                        }
                        WeightInput(yield, { yield = it }, "Rendimento total pronto (g)", imeAction = ImeAction.Next)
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
}

private fun decimalInput(n: Double): String =
    java.math.BigDecimal.valueOf(n).stripTrailingZeros().toPlainString().replace('.', ',')

@Composable
private fun FoodPicker(foods: List<Food>, onBack: () -> Unit, select: (Food) -> Unit) {
    var query by remember { mutableStateOf("") }
    val matches = remember(foods, query) { QuickPortionStore.searchFoods(foods, query) }
    AlertDialog(onDismissRequest = onBack, title = { Text("Selecionar ingrediente") }, text = {
        Column {
            NutritionSearchField(query, { query = it }, "Buscar alimento")
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                items(matches, key = { it.id }) { food ->
                    TextButton(onClick = { select(food) }) { Text(food.name + " · " + food.code) }
                }
                if (matches.isEmpty()) item { LingoEmptyState("Nenhum alimento encontrado.", "Tente outro nome ou código.") }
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
                OutlinedTextField(unit, { unit = it; citation = null }, label = { Text("Unidade (g, kg, colher…)") },
                    singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
                val needsEquivalence = unit.trim().lowercase() !in setOf("g", "mg", "kg")
                WeightInput(quantity, { quantity = it }, "Quantidade de medidas",
                    imeAction = if (needsEquivalence) ImeAction.Next else ImeAction.Done)
                if (needsEquivalence)
                    WeightInput(equivalence, { equivalence = it }, "Gramas por medida deste alimento")
                citation?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                converted?.let { Text("Peso da porção: ${grams(it)} g", style = MaterialTheme.typography.labelLarge) }
            }
        }
    }, confirmButton = { TextButton(onClick = { converted?.let(accept) }, enabled = converted != null) { Text("Aplicar") } },
        dismissButton = { TextButton(onClick = onBack) { Text("Voltar") } })
}
