package br.app.lingo.feature.nutrition

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.app.lingo.domain.nutrition.Food
import br.app.lingo.domain.nutrition.Ingredient
import br.app.lingo.domain.nutrition.JuiceTechnique

@Composable
internal fun TapiocaPreparationDialog(foods: List<Food>, onClose: () -> Unit,
    onApply: (Ingredient, Double) -> Unit) {
    val options = foods.filter { it.id == "GOMA-GUACIRA" ||
        (it.id.startsWith("label-") && (it.name.contains("goma", true) || it.name.contains("tapioca", true))) }
    var selected by remember { mutableStateOf(options.firstOrNull()) }
    var raw by remember { mutableStateOf("") }
    var cooked by remember { mutableStateOf("") }
    val rawMass = validMass(raw)
    val cookedMass = validMass(cooked)
    val food = selected
    AlertDialog(onDismissRequest = onClose, title = { Text("Tapioca com rendimento medido") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text("Escolha o rótulo da goma hidratada. Pese a goma antes do preparo e o disco pronto sem recheio.")
                }
                items(options, key = { it.id }) { candidate ->
                    FilterChip(selected == candidate, { selected = candidate }, label = { Text(candidate.name) })
                }
                item {
                    WeightInput(raw, { raw = it }, "Goma hidratada usada (g)")
                    WeightInput(cooked, { cooked = it }, "Disco pronto sem recheio (g)")
                    Text("Recheio, óleo e manteiga podem ser incluídos separadamente no editor.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = rawMass != null && cookedMass != null && food != null, onClick = {
                if (rawMass != null && cookedMass != null && food != null) onApply(Ingredient(food, rawMass), cookedMass)
            }) { Text("Aplicar") }
        }, dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } })
}

@Composable
internal fun JuicePreparationDialog(technique: JuiceTechnique, foods: List<Food>, onClose: () -> Unit,
    onApply: (Ingredient, Double, Boolean) -> Unit) {
    var afterMixing by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Food?>(null) }
    var liquid by remember { mutableStateOf("") }
    var ready by remember { mutableStateOf("") }
    val generic = foods.first { it.id == "COADO" }
    val recipes = if (afterMixing) emptyList() else foods.filter { it.id in technique.liquidIds }
    val localLabels = foods.filter { it.id.startsWith("label-") && it.name.contains("suco", true) }
    val options = recipes + localLabels + generic
    val food = selected ?: recipes.firstOrNull() ?: generic
    val readyMass = validMass(ready)
    val sourceMass = if (afterMixing) readyMass else validMass(liquid)
    AlertDialog(onDismissRequest = onClose, title = { Text("Suco coado") },
        text = {
            LazyColumn(Modifier.heightIn(max = 440.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(!afterMixing, { afterMixing = false; selected = null }, label = { Text("Antes de diluir") })
                    FilterChip(afterMixing, { afterMixing = true; selected = null }, label = { Text("Depois de diluir") })
                    Text(if (afterMixing) "Use uma ficha compatível com a bebida final. A fruta, a água e o açúcar da receita original serão substituídos."
                        else "O peso do líquido extraído substitui o da polpa ou da fruta inteira. A água e o açúcar adicionados depois da coagem são preservados.")
                }
                items(options, key = { it.id }) { candidate ->
                    FilterChip(food == candidate, { selected = candidate }, label = { Text(candidate.name) })
                }
                item {
                    if (!afterMixing) WeightInput(liquid, { liquid = it }, "Líquido extraído da fruta (g)")
                    WeightInput(ready, { ready = it }, "Bebida final pronta (g)")
                    if (food.id == "COADO") Text("Sem ficha compatível, a composição da fração filtrada fica indisponível.")
                }
            }
        },
        confirmButton = {
            TextButton(enabled = readyMass != null && sourceMass != null, onClick = {
                if (readyMass != null && sourceMass != null) onApply(Ingredient(food, sourceMass), readyMass, afterMixing)
            }) { Text("Aplicar") }
        }, dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } })
}
