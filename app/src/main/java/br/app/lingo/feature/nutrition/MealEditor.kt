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
import br.app.lingo.domain.nutrition.*
import java.time.LocalDate
import java.util.UUID

@Composable
internal fun WeightInput(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    OutlinedTextField(value, onValueChange, modifier.fillMaxWidth(), label = { Text(label) },
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}

@Composable
internal fun MealDetails(meal: Meal, onBack: () -> Unit, choose: Boolean = false, onUse: () -> Unit) {
    var detail by remember { mutableStateOf<Food?>(null) }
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
            Button(onClick = onUse) { Text(if (choose) "Planejar esta refeição" else "Editar esta ficha") }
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

private data class EditLine(val key: String, val food: Food, val mass: String)

@Composable
internal fun MealEditor(initial: Meal, foods: List<Food>, isRecord: Boolean, date: LocalDate,
    onBack: () -> Unit, onSave: (Meal) -> Unit) {
    var base by remember(initial) { mutableStateOf(initial) }
    var variantPicker by remember { mutableStateOf(false) }
    if (variantPicker) {
        AlertDialog(onDismissRequest = { variantPicker = false }, title = { Text("Refeição desta categoria") },
            text = {
                LazyColumn(Modifier.heightIn(max = 380.dp)) { items(Catalog.options(base.category), key = { it.id }) { m ->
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
        var validation by remember { mutableStateOf<String?>(null) }
        fun update(k: String, transform: (EditLine) -> EditLine) {
            val idx = lines.indexOfFirst { it.key == k }
            if (idx >= 0) lines[idx] = transform(lines[idx])
        }
        detail?.let { FoodInfoDialog(it, { detail = null }) }
        measure?.let { k ->
            val item = lines.firstOrNull { it.key == k }
            if (item != null) MeasureDialog(item.food.name, { measure = null }) { grams ->
                update(k) { it.copy(mass = decimalInput(grams)) }; measure = null
            }
        }
        picker?.let { target ->
            FoodPicker(foods, { picker = null }) { food ->
                if (target == "add") lines.add(EditLine(UUID.randomUUID().toString(), food, ""))
                else update(target) { it.copy(food = food) }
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
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                PageHeader(if (isRecord) "Confirmar o consumo" else "Editar planejamento", onBack)
                Text("${date.format(dateFormat)} · ${categoryNames.getValue(base.category)}",
                    style = MaterialTheme.typography.labelLarge)
                Text(base.name, style = MaterialTheme.typography.titleLarge)
                if (isRecord) TextButton(onClick = { variantPicker = true }) { Text("Consumiu outra refeição? Escolher") }
                if (base.note.isNotBlank()) Text(base.note, style = MaterialTheme.typography.bodySmall)
                Text("Ingredientes da receita", style = MaterialTheme.typography.titleMedium)
            }
            itemsIndexed(lines, key = { _, item -> item.key }) { _, line ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(line.food.name, style = MaterialTheme.typography.titleSmall)
                    WeightInput(line.mass, { s -> update(line.key) { it.copy(mass = s) } }, "Peso comestível (g)")
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        var menu by remember { mutableStateOf(false) }
                        TextButton(onClick = { picker = line.key }) { Text("Substituir") }
                        TextButton(onClick = { lines.removeAll { it.key == line.key } }) { Text("Remover") }
                        Box {
                            TextButton(onClick = { menu = true }) { Text("Mais ▾") }
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem(text = { Text("Ver fonte e composição") }, onClick = { menu = false; detail = line.food })
                                DropdownMenuItem(text = { Text("Usar medida equivalente") }, onClick = { menu = false; measure = line.key })
                            }
                        }
                    }
                    HorizontalDivider()
                }
            }
            item {
                OutlinedButton(onClick = { picker = "add" }) { Text("Adicionar ingrediente") }
                if (base.category == "drink" || base.drinkId != null)
                    Text("Se coar a fruta e descartar polpa, substitua-a pela opção de suco coado ou por um rótulo compatível.",
                        style = MaterialTheme.typography.bodySmall)
            }
            item {
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("Preparo efetivo") })
                WeightInput(yield, { yield = it }, "Rendimento total pronto (g)")
                WeightInput(serving, { serving = it }, "Porção ${if (isRecord) "consumida" else "planejada"} (g)")
                Text("Deixe a porção em branco para usar a receita inteira.", style = MaterialTheme.typography.bodySmall)
            }
            item {
                Text("Composição da porção", style = MaterialTheme.typography.titleMedium)
                if (draft != null) {
                    Text(summaryLine(Nutrition.totals(draft.ingredients)))
                    AvailableCarbs(draft.ingredients)
                } else Text("Preencha os pesos para calcular.")
                validation?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = {
                    if (draft == null) validation = "Informe pesos válidos, rendimento positivo e pelo menos um ingrediente."
                    else onSave(draft)
                }) { Text(if (isRecord) "Salvar consumo" else "Salvar planejamento") }
            }
        }
    }
}

private fun decimalInput(n: Double): String =
    java.math.BigDecimal.valueOf(n).stripTrailingZeros().toPlainString().replace('.', ',')

@Composable
private fun FoodPicker(foods: List<Food>, onBack: () -> Unit, select: (Food) -> Unit) {
    var query by remember { mutableStateOf("") }
    val matches = foods.filter { it.name.contains(query, true) || it.synonyms.any { s -> s.contains(query, true) } }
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
private fun MeasureDialog(food: String, onBack: () -> Unit, accept: (Double) -> Unit) {
    var quantity by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("") }
    var equivalence by remember { mutableStateOf("") }
    val converted = if (unit.isNotBlank() && validMass(quantity) != null) runCatching {
        Nutrition.convert(validMass(quantity)!!, unit, validMass(equivalence))
    }.getOrNull() else null
    AlertDialog(onDismissRequest = onBack, title = { Text("Medida de $food") }, text = {
        Column {
            OutlinedTextField(unit, { unit = it }, label = { Text("Unidade (g, kg, colher…)") }, singleLine = true)
            WeightInput(quantity, { quantity = it }, "Quantidade de medidas")
            if (unit.trim().lowercase() !in setOf("g", "mg", "kg"))
                WeightInput(equivalence, { equivalence = it }, "Gramas por medida deste alimento")
            converted?.let { Text("Peso da porção: ${grams(it)} g") }
        }
    }, confirmButton = { TextButton(onClick = { converted?.let(accept) }, enabled = converted != null) { Text("Aplicar") } },
        dismissButton = { TextButton(onClick = onBack) { Text("Voltar") } })
}
