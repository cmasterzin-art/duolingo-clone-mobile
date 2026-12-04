package br.app.lingo.feature.nutrition

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.app.lingo.domain.nutrition.*
import java.time.LocalDate
import java.util.UUID

@Composable
internal fun FoodLibrary(foods: List<Food>, onBack: () -> Unit, onNew: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<Food?>(null) }
    selected?.let { FoodInfoDialog(it, { selected = null }) }
    val results = foods.filter { f -> f.name.contains(query, true) || f.code.contains(query, true) ||
        f.synonyms.any { it.contains(query, true) } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            PageHeader("Biblioteca de alimentos", onBack)
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Buscar por alimento ou código") })
            TextButton(onClick = onNew) { Text("Cadastrar rótulo") }
        }
        items(results, key = { it.id }) { food ->
            Surface(onClick = { selected = food }) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(food.name, style = MaterialTheme.typography.titleMedium)
                    Text("${food.code} · ${food.preparation}", style = MaterialTheme.typography.bodySmall)
                }
            }
            HorizontalDivider()
        }
        if (results.isEmpty()) item { Text("Nenhum alimento encontrado.") }
    }
}

@Composable
internal fun FoodInfoDialog(food: Food, onBack: () -> Unit) {
    AlertDialog(onDismissRequest = onBack, title = { Text(food.name) }, text = {
        SelectionContainer {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(food.category + " · " + food.preparation)
                Text("Referência: ${grams(food.referenceGrams)} g", style = MaterialTheme.typography.titleSmall)
                food.values.forEachIndexed { index, raw ->
                    val label = if (index == 2) when (food.carbMethod) {
                        "available" -> "Carboidratos disponíveis"; "unknown" -> "Carboidratos (método desconhecido)"
                        else -> nutrientNames[index]
                    } else nutrientNames[index]
                    val value = when (raw) {
                        "?" -> "indisponível"; "NA" -> "não aplicável"; "Tr" -> "traços"
                        else -> (if (raw.startsWith("~")) "estimado · " else "") +
                            raw.removePrefix("~").replace('.', ',') + if (index == 0) " kcal" else " g"
                    }
                    Text("$label: $value")
                }
                Text("Fonte: ${food.source} · ${food.code} · ${food.version}")
                if (food.url.isNotBlank()) Text(food.url, style = MaterialTheme.typography.bodySmall)
                if (food.note.isNotBlank()) Text(food.note)
                if (food.synonyms.isNotEmpty()) Text("Outros nomes: ${food.synonyms.joinToString()}")
            }
        }
    }, confirmButton = { TextButton(onClick = onBack) { Text("Fechar") } })
}

@Composable
internal fun LabelForm(onBack: () -> Unit, onSave: (Food) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var source by rememberSaveable { mutableStateOf("") }
    var preparation by rememberSaveable { mutableStateOf("") }
    var ref by rememberSaveable { mutableStateOf("100") }
    var method by rememberSaveable { mutableStateOf("unknown") }
    var methods by remember { mutableStateOf(false) }
    var inputs by rememberSaveable { mutableStateOf<List<String>>(arrayListOf("", "", "", "", "")) }
    var error by remember { mutableStateOf<String?>(null) }
    val options = mapOf("unknown" to "Não informado no rótulo", "available" to "Carboidratos disponíveis", "total" to "Carboidratos totais")
    fun parsed(s: String): String? {
        val raw = s.trim().replace(',', '.')
        if (raw.isEmpty() || raw == "?") return "?"
        if (raw.equals("tr", true)) return "Tr"
        if (raw.equals("na", true)) return "NA"
        return raw.takeIf(::validNutrientToken)
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { PageHeader("Cadastrar rótulo", onBack) }
        item {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nome do produto") })
            OutlinedTextField(source, { source = it }, Modifier.fillMaxWidth(), label = { Text("Marca e versão ou lote do rótulo") })
            OutlinedTextField(preparation, { preparation = it }, Modifier.fillMaxWidth(), label = { Text("Estado de preparo") })
            WeightInput(ref, { ref = it }, "Porção de referência (g)")
        }
        item {
            Text("Informe a composição dessa porção. Deixe em branco o que o rótulo não informa. Use Tr para traços e NA para não aplicável.",
                style = MaterialTheme.typography.bodySmall)
            Box {
                OutlinedButton(onClick = { methods = true }) { Text(options.getValue(method) + " ▾") }
                DropdownMenu(methods, { methods = false }) { options.forEach { (key, value) ->
                    DropdownMenuItem(text = { Text(value) }, onClick = { method = key; methods = false })
                } }
            }
        }
        items(5) { i ->
            val label = if (i == 2) "Carboidratos" else nutrientNames[i]
            OutlinedTextField(inputs[i], { s -> inputs = ArrayList(inputs).apply { this[i] = s } },
                Modifier.fillMaxWidth(), label = { Text("$label (${if (i == 0) "kcal" else "g"})") }, singleLine = true)
        }
        item {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = {
                val mass = validMass(ref)
                val values = inputs.map(::parsed)
                if (name.isBlank() || source.isBlank() || preparation.isBlank() || mass == null ||
                    values.any { it == null } || values.all { it == "?" }) {
                    error = "Confira nome, identificação do rótulo, preparo, porção e ao menos um nutriente."
                } else {
                    val id = "label-" + UUID.randomUUID()
                    onSave(Food(id, name.trim(), "Rótulo pessoal", preparation.trim(), "Rótulo: " + source.trim(),
                        id.takeLast(8), LocalDate.now().toString(), "", mass, values.filterNotNull(),
                        note = "Composição transcrita pelo usuário.", carbMethod = method))
                }
            }) { Text("Salvar alimento") }
        }
    }
}
