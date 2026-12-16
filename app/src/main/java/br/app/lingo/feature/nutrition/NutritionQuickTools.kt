package br.app.lingo.feature.nutrition

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoBadge
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoEmptyState
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import br.app.lingo.core.LingoTopBar
import br.app.lingo.domain.nutrition.Food
import br.app.lingo.domain.nutrition.HouseholdMeasures
import br.app.lingo.domain.nutrition.Ingredient
import br.app.lingo.domain.nutrition.Nutrition

internal data class MeasureOption(
    val id: String,
    val label: String,
    val unitLabel: String,
    val gramsPerUnit: Double,
    val sourceLabel: String
)

internal fun buildMeasureOptions(foodId: String, personal: List<PersonalMeasure>): List<MeasureOption> {
    val official = HouseholdMeasures.forFood(foodId).mapIndexed { index, m ->
        MeasureOption(
            id = "ibge-$index-${m.unitLabel}",
            label = m.utensil,
            unitLabel = m.unitLabel,
            gramsPerUnit = m.gramsPerUnit,
            sourceLabel = "${m.preparation} · ${m.sourceCitation}"
        )
    }
    val userCalibrated = personal.map { m ->
        MeasureOption(
            id = "pm-${m.id}",
            label = m.label,
            unitLabel = m.unit,
            gramsPerUnit = m.gramsPerUnit,
            sourceLabel = if (m.note.isNotBlank()) "Medida pessoal: ${m.note}" else "Medida pessoal calibrada"
        )
    }
    return userCalibrated + official
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickAddFoodDialog(
    slot: String,
    foods: List<Food>,
    quickPortions: QuickPortionStore,
    personalMeasures: PersonalMeasureStore,
    onDismiss: () -> Unit,
    onShowFoodInfo: (Food) -> Unit,
    onAddFood: (Food, Double) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var portionRevision by remember { mutableIntStateOf(0) }
    val foodsById = remember(foods) { foods.associateBy { it.id } }
    val favorites = nutritionQuery(quickPortions, revision = portionRevision) { quickPortions.favorites() }.orEmpty()
    val recent = nutritionQuery(quickPortions, revision = portionRevision) { quickPortions.recent(8) }.orEmpty()
    val matches = remember(foods, query) { QuickPortionStore.searchFoods(foods, query) }

    var selectedFood by remember { mutableStateOf<Food?>(null) }
    var gramsInput by remember { mutableStateOf("100") }
    var selectedMeasure by remember { mutableStateOf<MeasureOption?>(null) }

    val availableMeasures = nutritionQuery(personalMeasures, selectedFood?.id) {
        selectedFood?.let { f ->
            buildMeasureOptions(f.id, personalMeasures.forFood(f.id))
        }.orEmpty()
    }.orEmpty()

    val numericInput = validMass(gramsInput)
    val finalGrams = numericInput?.let { v ->
        selectedMeasure?.let { v * it.gramsPerUnit } ?: v
    }?.takeIf { it.isFinite() && it > 0.0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar em ${categoryNames[slot]}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (selectedFood == null) {
                    NutritionSearchField(query, { query = it }, "Buscar alimento (nome, código, sinônimo)")
                    if (query.isBlank() && (favorites.isNotEmpty() || recent.isNotEmpty())) {
                        if (favorites.isNotEmpty()) {
                            Text("Porções favoritas", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                favorites.take(6).forEach { qp ->
                                    val f = foodsById[qp.foodId]
                                    if (f != null) {
                                        FilterChip(
                                            selected = false,
                                            onClick = { onAddFood(f, qp.grams) },
                                            modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget),
                                            label = { Text("${f.name} · ${qp.label}") }
                                        )
                                    }
                                }
                            }
                        }
                        if (recent.isNotEmpty()) {
                            Text("Recentes", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                recent.take(6).forEach { qp ->
                                    val f = foodsById[qp.foodId]
                                    if (f != null) {
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                selectedFood = f
                                                selectedMeasure = null
                                                gramsInput = grams(qp.grams)
                                            },
                                            modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget),
                                            label = { Text("${f.name} · ${qp.label}") }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(matches.take(40), key = { it.id }) { food ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        selectedFood = food
                                        selectedMeasure = null
                                        gramsInput = grams(food.referenceGrams)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                                ) {
                                    Column(Modifier.fillMaxWidth()) {
                                        Text(food.name, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "${food.category} · ${food.preparation}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onShowFoodInfo(food) },
                                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = "Ver detalhes de ${food.name}"
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                        if (matches.isEmpty()) {
                            item { LingoEmptyState("Nenhum alimento encontrado.", "Tente outro termo ou código.") }
                        }
                    }
                } else {
                    val chosen = selectedFood!!
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(chosen.name, style = MaterialTheme.typography.titleMedium)
                            Text(chosen.preparation, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { selectedFood = null }) { Text("Trocar") }
                    }

                    if (availableMeasures.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedMeasure == null,
                                onClick = {
                                    selectedMeasure = null
                                    gramsInput = grams(chosen.referenceGrams)
                                },
                                modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget),
                                label = { Text("Gramas (g)") }
                            )
                            availableMeasures.forEach { m ->
                                FilterChip(
                                    selected = selectedMeasure?.id == m.id,
                                    onClick = {
                                        selectedMeasure = m
                                        gramsInput = "1"
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget),
                                    label = { Text("${m.label} (${grams(m.gramsPerUnit)} g)") }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = gramsInput,
                        onValueChange = { gramsInput = it.take(12) },
                        label = {
                            Text(
                                selectedMeasure?.let { "Quantidade (${it.unitLabel})" } ?: "Porção (g)"
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (finalGrams != null) {
                        val preview = remember(chosen, finalGrams) {
                            Nutrition.totals(listOf(Ingredient(chosen, finalGrams)))
                        }
                        Text(
                            text = "${grams(finalGrams)} g · ${summaryLine(preview)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    TextButton(
                        enabled = finalGrams != null,
                        onClick = {
                            finalGrams?.let { g ->
                                quickPortions.recordUse(
                                    food = chosen,
                                    grams = g,
                                    label = selectedMeasure?.let { "${gramsInput.trim()} ${it.unitLabel}" }
                                        ?: QuickPortionStore.defaultLabel(g),
                                    favorite = true
                                )
                                portionRevision++
                            }
                        },
                        modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Salvar porção favorita")
                    }
                }
            }
        },
        confirmButton = {
            if (selectedFood != null) {
                TextButton(
                    enabled = finalGrams != null,
                    onClick = {
                        val f = selectedFood
                        val g = finalGrams
                        if (f != null && g != null) onAddFood(f, g)
                    }
                ) { Text("Adicionar") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}

@Composable
internal fun PersonalMeasuresScreen(
    foods: List<Food>,
    measureStore: PersonalMeasureStore,
    onChanged: () -> Unit,
    onBack: () -> Unit
) {
    var revision by remember { mutableIntStateOf(0) }
    val measures = nutritionQuery(measureStore, revision = revision) { measureStore.all() }
    if (measures == null) {
        NutritionLoading()
        return
    }
    val foodsById = remember(foods) { foods.associateBy { it.id } }
    var adding by remember { mutableStateOf(false) }

    if (adding) {
        NewPersonalMeasureDialog(
            foods = foods,
            onDismiss = { adding = false },
            onSave = { foodId, label, unit, gramsPerUnit, note ->
                measureStore.save(foodId, label, unit, gramsPerUnit, note)
                revision++
                onChanged()
                adding = false
            }
        )
    }

    Column(Modifier.fillMaxSize()) {
        LingoTopBar("Medidas pessoais", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(LingoTokens.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Calibre utensílios reais da sua cozinha por alimento. Esta lista começa vazia por padrão e não altera as medidas oficiais IBGE.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(8.dp))
                Button(
                    onClick = { adding = true },
                    modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Nova medida pessoal")
                }
            }

            if (measures.isEmpty()) {
                item {
                    LingoEmptyState(
                        title = "Nenhuma medida pessoal salva",
                        message = "Quando pesar um utensílio seu (como sua concha ou xícara para um alimento específico), cadastre aqui para reutilizar nas porções."
                    )
                }
            } else {
                items(measures, key = { it.id }) { m ->
                    LingoCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = foodsById[m.foodId]?.name ?: m.foodId,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${m.label} (${m.unit}) · ${grams(m.gramsPerUnit)} g",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (m.note.isNotBlank()) {
                                    Text(
                                        text = m.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    measureStore.delete(m.id)
                                    revision++
                                    onChanged()
                                },
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Excluir medida ${m.label}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewPersonalMeasureDialog(
    foods: List<Food>,
    onDismiss: () -> Unit,
    onSave: (foodId: String, label: String, unit: String, gramsPerUnit: Double, note: String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var chosenFood by remember { mutableStateOf<Food?>(null) }
    var label by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("") }
    var gramsText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val filtered = remember(foods, query) { QuickPortionStore.searchFoods(foods, query) }
    val gramsValue = validMass(gramsText)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova medida pessoal") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (chosenFood == null) {
                    NutritionSearchField(query, { query = it }, "Escolher alimento")
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                        if (filtered.isEmpty()) item {
                            LingoEmptyState("Nenhum alimento encontrado.", "Tente outro termo ou código.")
                        }
                        items(filtered.take(30), key = { it.id }) { food ->
                            TextButton(
                                onClick = { chosenFood = food },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                            ) {
                                Text(
                                    text = "${food.name} · ${food.preparation}",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(chosenFood!!.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = { chosenFood = null }) { Text("Trocar") }
                    }
                    LocalFoodField(label, { label = it.take(80) }, "Nome (ex.: Minha concha)")
                    LocalFoodField(unit, { unit = it.take(40) }, "Unidade (ex.: concha)")
                    WeightInput(gramsText, { gramsText = it.take(12) }, "Gramas por 1 unidade", imeAction = ImeAction.Next)
                    LocalFoodField(note, { note = it.take(120) }, "Observação opcional", ImeAction.Done)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = chosenFood != null && label.isNotBlank() && unit.isNotBlank() && gramsValue != null,
                onClick = {
                    val f = chosenFood
                    val g = gramsValue
                    if (f != null && g != null) {
                        onSave(f.id, label.trim(), unit.trim(), g, note.trim())
                    }
                }
            ) { Text("Salvar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
