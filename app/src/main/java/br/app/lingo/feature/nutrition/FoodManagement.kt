package br.app.lingo.feature.nutrition

import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoEmptyState
import br.app.lingo.core.LingoTopBar
import br.app.lingo.domain.nutrition.ExtendedNutrient
import br.app.lingo.domain.nutrition.Food
import br.app.lingo.domain.nutrition.HouseholdMeasures
import br.app.lingo.domain.nutrition.Ingredient
import br.app.lingo.domain.nutrition.Nutrition
import br.app.lingo.domain.nutrition.validNutrientToken
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

private data class FoodEdit(val source: Food?, val editing: Boolean)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FoodLibrary(db: SQLiteDatabase, foods: List<Food>, onBack: () -> Unit, onChanged: () -> Unit) {
    val store = remember(db) { FoodStore(db) }
    val measureStore = remember(db) { PersonalMeasureStore(db) }
    var revision by remember { mutableIntStateOf(0) }
    val metadata = nutritionQuery(store, foods, revision = revision) { store.allMetadata() }
    if (metadata == null) {
        NutritionLoading()
        return
    }
    var query by rememberSaveable { mutableStateOf("") }
    var favorites by rememberSaveable { mutableStateOf(false) }
    var edit by remember { mutableStateOf<FoodEdit?>(null) }
    var selected by remember { mutableStateOf<Food?>(null) }
    var measureTarget by remember { mutableStateOf<Food?>(null) }
    var comparing by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = edit != null || selected != null || measureTarget != null || comparing) {
        when {
            selected != null -> selected = null
            measureTarget != null -> measureTarget = null
            comparing -> comparing = false
            else -> edit = null
        }
    }
    if (comparing) {
        FoodComparisonScreen(foods = foods, onBack = { comparing = false })
        return
    }
    val request = edit
    if (request != null) {
        val initial = request.source
        LocalFoodForm(initial, metadata[initial?.id.orEmpty()], request.editing, { edit = null }) { food, details ->
            store.save(food, details, request.editing)
            edit = null
            revision++
            onChanged()
        }
        return
    }
    selected?.let { FoodInfoDialog(it, { selected = null }) }
    measureTarget?.let { target ->
        FoodMeasuresDialog(
            food = target,
            measureStore = measureStore,
            onDismiss = { measureTarget = null }
        )
    }
    val results = remember(foods, metadata, query, favorites) {
        val q = query.trim()
        val names = QuickPortionStore.searchFoods(foods, q).mapTo(hashSetOf()) { it.id }
        foods.filter { food ->
            val details = metadata[food.id]
            (!favorites || details?.favorite == true) &&
                (q.isEmpty() || food.id in names || details?.brand.orEmpty().contains(q, true))
        }
    }
    Column(Modifier.fillMaxSize()) {
        LingoTopBar("Biblioteca de alimentos", onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                NutritionSearchField(query, { query = it }, "Buscar por nome, marca ou código")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NutritionAction("Cadastrar produto", onClick = { edit = FoodEdit(null, false) })
                    OutlinedButton(onClick = { comparing = true }, enabled = foods.size >= 2) { Text("Comparar") }
                    FilterChip(selected = favorites, onClick = { favorites = !favorites }, label = { Text("Favoritos") })
                }
            }
            items(results, key = { it.id }) { food ->
                val personal = food.id.startsWith("label-")
                val details = metadata[food.id]
                LingoCard(onClick = { selected = food }, containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(food.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                listOfNotNull(details?.brand?.takeIf { it.isNotBlank() }, food.category, food.preparation).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Box {
                            var showActions by remember { mutableStateOf(false) }
                            IconButton(onClick = { showActions = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Opções de ${food.name}")
                            }
                            DropdownMenu(expanded = showActions, onDismissRequest = { showActions = false }) {
                                if (personal) {
                                    DropdownMenuItem(text = { Text("Editar") }, onClick = {
                                        showActions = false
                                        edit = FoodEdit(food, true)
                                    })
                                    DropdownMenuItem(
                                        text = { Text(if (details?.favorite == true) "Desfavoritar" else "Favoritar") },
                                        onClick = {
                                            showActions = false
                                            store.favorite(food, details?.favorite != true)
                                            revision++
                                        }
                                    )
                                }
                                DropdownMenuItem(text = { Text("Medidas") }, onClick = {
                                    showActions = false
                                    measureTarget = food
                                })
                                DropdownMenuItem(text = { Text("Duplicar") }, onClick = {
                                    showActions = false
                                    edit = FoodEdit(food, false)
                                })
                            }
                        }
                    }
                }
            }
            if (results.isEmpty()) item { LingoEmptyState("Nenhum alimento encontrado.", "Confira os favoritos ou limpe a busca.") }
        }
    }
}

private val sameMassUnits = setOf("g", "kg", "mg")

@Composable
private fun LocalFoodForm(initial: Food?, metadata: FoodMetadata?, editing: Boolean, onBack: () -> Unit,
    onSave: (Food, FoodMetadata) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    var brand by rememberSaveable { mutableStateOf(metadata?.brand.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(initial?.category.orEmpty()) }
    var preparation by rememberSaveable { mutableStateOf(initial?.preparation.orEmpty()) }
    var source by rememberSaveable { mutableStateOf(initial?.source.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(initial?.note.orEmpty()) }
    var quantity by rememberSaveable { mutableStateOf(metadata?.portion?.let(::exactDecimal) ?: "100") }
    var unit by rememberSaveable { mutableStateOf(metadata?.unit ?: "g") }
    var equivalence by rememberSaveable { mutableStateOf(metadata?.gramsPerUnit?.let(::exactDecimal).orEmpty()) }
    var carbMethod by rememberSaveable { mutableStateOf(initial?.carbMethod ?: "unknown") }
    var values by rememberSaveable { mutableStateOf<List<String>>(ArrayList(initial?.values.orEmpty().ifEmpty {
        List(5) { "" }
    }.map { if (it == "?") "" else it.replace('.', ',') })) }
    var extendedInputs by remember {
        mutableStateOf(
            ExtendedNutrient.entries.associateWith { nutrient ->
                val raw = initial?.extendedValues?.get(nutrient).orEmpty()
                if (raw == "?" || raw.isEmpty()) "" else raw.replace('.', ',')
            }
        )
    }
    var showExtendedFields by rememberSaveable { mutableStateOf(false) }
    var showAllExtendedPreview by rememberSaveable { mutableStateOf(false) }
    var previewPortion by rememberSaveable { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val units = unit.trim().lowercase(Locale.ROOT)
    val ref = validMass(quantity)
    val equivalent = validMass(equivalence)
    val spec = ref?.let { FoodMetadata(brand.trim(), it, units,
        if (units in sameMassUnits) null else equivalent, editing && metadata?.favorite == true) }
    val mass = spec?.let { runCatching { it.referenceGrams() }.getOrNull() }
    val nutrients = values.map(::labelToken)
    val extendedTokens = extendedInputs.mapValues { (_, raw) -> labelToken(raw) }
    val extendedValid = extendedTokens.values.none { it == null }
    val required = listOf(name, category, preparation, source).all { it.isNotBlank() }
    val newId = rememberSaveable { "label-" + UUID.randomUUID() }
    val food = if (required && mass != null && nutrients.none { it == null } && extendedValid) {
        val extMap = extendedTokens.mapValues { it.value!! }
        val extProv = extMap.filterValues { it != "?" }.mapValues { source.trim() }
        Food(if (editing) checkNotNull(initial).id else newId, name.trim(), category.trim(), preparation.trim(),
            source.trim(), (if (editing) checkNotNull(initial).code else newId.takeLast(8)), LocalDate.now().toString(),
            initial?.url.orEmpty(), mass, nutrients.filterNotNull(), note.trim(), carbMethod, initial?.synonyms.orEmpty(),
            extendedValues = extMap, extendedProvenance = extProv)
    } else null
    val methods = mapOf("unknown" to "Método desconhecido", "available" to "Carboidratos disponíveis",
        "total" to "Carboidratos totais")

    Column(Modifier.fillMaxSize()) {
        LingoTopBar(if (editing) "Editar alimento" else "Cadastrar alimento", onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                LocalFoodField(name, { name = it }, "Nome")
                LocalFoodField(brand, { brand = it }, "Marca opcional")
                LocalFoodField(category, { category = it }, "Categoria")
                LocalFoodField(preparation, { preparation = it }, "Estado de preparo")
                LocalFoodField(source, { source = it }, "Fonte ou identificação do rótulo")
                LocalFoodField(note, { note = it }, "Observações")
            }
            item {
                Text("Porção de referência", style = MaterialTheme.typography.titleMedium)
                WeightInput(quantity, { quantity = it }, "Quantidade", imeAction = ImeAction.Next)
                LocalFoodField(unit, { unit = it }, "Unidade (g, mg, kg, mL, unidade…)")
                if (units !in sameMassUnits) {
                    WeightInput(equivalence, { equivalence = it }, "Gramas por 1 $unit", imeAction = ImeAction.Next)
                    Text("Para volume ou medidas caseiras, informe a equivalência do alimento.",
                        style = MaterialTheme.typography.bodySmall)
                }
                if (mass != null) Text("Referência calculada: ${grams(mass)} g")
                Text("Composição na porção de referência", style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 12.dp))
                Text("Campos vazios ficam indisponíveis.")
                Box {
                    OutlinedButton(onClick = { menu = true }) { Text(methods.getValue(carbMethod)) }
                    DropdownMenu(menu, { menu = false }) {
                        methods.forEach { (method, title) ->
                            DropdownMenuItem(text = { Text(title) }, onClick = { carbMethod = method; menu = false })
                        }
                    }
                }
            }
            items(5) { index ->
                val title = if (index == 2) "Carboidratos" else nutrientNames[index]
                OutlinedTextField(values[index], { newValue ->
                    values = ArrayList(values).apply { this[index] = newValue }
                }, Modifier.fillMaxWidth(), label = { Text("$title (${if (index == 0) "kcal" else "g"})") },
                    singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), isError = nutrients[index] == null)
            }
            item {
                TextButton(onClick = { showExtendedFields = !showExtendedFields }) {
                    Text(if (showExtendedFields) "Ocultar nutrientes estendidos do rótulo" else "Informar sódio, açúcares, saturadas e micronutrientes")
                }
            }
            if (showExtendedFields) {
                items(ExtendedNutrient.entries, key = { it.name }) { nutrient ->
                    val raw = extendedInputs.getValue(nutrient)
                    OutlinedTextField(
                        value = raw,
                        onValueChange = { updated -> extendedInputs = extendedInputs + (nutrient to updated) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("${nutrient.labelPt} (${nutrient.unit})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        isError = extendedTokens[nutrient] == null
                    )
                }
            }
            item {
                Text("Prévia", style = MaterialTheme.typography.titleMedium)
                WeightInput(previewPortion, { previewPortion = it }, "Porção para cálculo em gramas")
                if (food != null) {
                    val serving = validMass(previewPortion) ?: if (previewPortion.isBlank()) food.referenceGrams else null
                    serving?.let {
                        val ingredients = listOf(Ingredient(food, it))
                        Text(summaryLine(Nutrition.totals(ingredients)))
                        AvailableCarbs(ingredients)
                        if (showExtendedFields) {
                            ExtendedNutrientsPreview(ingredients, showAllExtendedPreview) {
                                showAllExtendedPreview = !showAllExtendedPreview
                            }
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = {
                    if (food == null || spec == null) error = "Confira os campos obrigatórios, a porção e os valores nutricionais."
                    else onSave(food, spec)
                }) { Text("Salvar alimento") }
            }
        }
    }
}

private fun labelToken(raw: String): String? {
    val value = raw.trim().replace(',', '.')
    return when {
        value.isEmpty() || value == "?" -> "?"
        value.equals("tr", true) -> "Tr"
        value.equals("na", true) -> "NA"
        else -> value.takeIf(::validNutrientToken)
    }
}

@Composable
internal fun LocalFoodField(value: String, onChange: (String) -> Unit, label: String, imeAction: ImeAction = ImeAction.Next) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = imeAction))
}

internal fun exactDecimal(value: Double): String =
    java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString().replace('.', ',')

@Composable
private fun FoodMeasuresDialog(
    food: Food,
    measureStore: PersonalMeasureStore,
    onDismiss: () -> Unit
) {
    val official = remember(food.id) { HouseholdMeasures.forFood(food.id) }
    var revision by remember { mutableIntStateOf(0) }
    val personal = nutritionQuery(measureStore, food.id, revision = revision) { measureStore.forFood(food.id) }
    var label by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("") }
    var gramsText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val gramsValue = validMass(gramsText)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Medidas de ${food.name}") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text("Medidas oficiais (somente leitura)", style = MaterialTheme.typography.titleSmall)
                    if (official.isEmpty()) {
                        Text(
                            "Sem medida caseira oficial verificada para este alimento/preparo. Use gramas ou mililitros, ou calibre sua própria medida abaixo.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                items(official, key = { it.unitLabel + it.utensil }) { item ->
                    Column {
                        Text("${item.utensil} · ${grams(item.gramsPerUnit)} g", style = MaterialTheme.typography.bodyMedium)
                        Text("${item.preparation} · ${item.sourceCitation}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                item {
                    HorizontalDivider()
                    Text("Minhas medidas calibradas", style = MaterialTheme.typography.titleSmall)
                    if (personal != null && personal.isEmpty()) {
                        LingoEmptyState("Nenhuma calibração pessoal salva.", "Adicione uma medida abaixo.")
                    }
                }
                items(personal.orEmpty(), key = { it.id }) { item ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("${item.label} (${item.unit}) · ${grams(item.gramsPerUnit)} g")
                            if (item.note.isNotBlank()) Text(item.note, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = {
                            measureStore.delete(item.id)
                            revision++
                        }) { Text("Excluir") }
                    }
                }
                item {
                    HorizontalDivider()
                    Text("Adicionar calibração pessoal", style = MaterialTheme.typography.titleSmall)
                    LocalFoodField(label, { label = it.take(80) }, "Nome (ex.: Minha concha)")
                    LocalFoodField(unit, { unit = it.take(40) }, "Unidade (ex.: concha)")
                    WeightInput(gramsText, { gramsText = it }, "Gramas por 1 unidade", imeAction = ImeAction.Next)
                    LocalFoodField(note, { note = it.take(120) }, "Observação opcional", ImeAction.Done)
                    TextButton(
                        enabled = label.isNotBlank() && unit.isNotBlank() && gramsValue != null,
                        onClick = {
                            gramsValue?.let { g ->
                                measureStore.save(food.id, label, unit, g, note)
                                label = ""; unit = ""; gramsText = ""; note = ""
                                revision++
                            }
                        }
                    ) { Text("Salvar medida pessoal") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } }
    )
}
