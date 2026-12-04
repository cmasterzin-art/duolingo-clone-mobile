package br.app.lingo

import android.app.ActivityManager
import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.app.lingo.core.BackupControls
import br.app.lingo.core.LingoBadge
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoFeedbackBanner
import br.app.lingo.core.LingoMetricStrip
import br.app.lingo.core.LingoPuppy
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import br.app.lingo.core.PuppyPose
import br.app.lingo.core.LocalJsonDocument
import br.app.lingo.core.References
import br.app.lingo.core.appTheme
import br.app.lingo.core.readLabel
import br.app.lingo.domain.nutrition.Nutrition
import br.app.lingo.feature.languages.learningSummary
import br.app.lingo.feature.nutrition.MealDiary
import br.app.lingo.feature.nutrition.PersonalMeasureStore
import br.app.lingo.feature.nutrition.consumedTotals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale
import kotlin.math.absoluteValue

private val labels = listOf("Energia", "Proteínas", "Carboidratos totais", "Gorduras", "Fibras", "Manutenção estimada")
private val units = listOf("kcal", "g", "g", "g", "g", "kcal")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(db: SQLiteDatabase, date: LocalDate, theme: String, setTheme: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val diary = remember(db) { MealDiary(db) }
    val measureStore = remember(db) { PersonalMeasureStore(db) }
    var refs by remember { mutableStateOf(References.read(db)) }
    var restoreRevision by remember { mutableIntStateOf(0) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var statusError by remember { mutableStateOf(false) }

    val personalMeasuresCount = remember(db, restoreRevision) { measureStore.all().size }

    val importer = rememberLauncherForActivityResult(LocalJsonDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val food = readLabel(ctx, uri)
                    diary.saveLabel(food)
                    false to ("Alimento importado: " + food.name)
                } catch (_: Exception) {
                    true to "Confira o formato JSON do rótulo e o acesso ao arquivo."
                }
            }
            statusError = result.first
            status = result.second
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LingoTokens.spacing.xl, vertical = LingoTokens.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(LingoTokens.spacing.lg)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = RoundedCornerShape(LingoTokens.radius.lg)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Meu perfil", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
                    Text("Progresso e preferências", style = MaterialTheme.typography.bodyMedium)
                }
                LingoPuppy(PuppyPose.PROUD, Modifier.size(86.dp))
            }
        }

        // Studies & Achievements
        LingoCard {
            LingoSectionHeader(
                title = "Estudos e conquistas",
                eyebrow = "Idiomas"
            )
            Text(
                text = remember(db, restoreRevision) { learningSummary(db) },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Appearance
        LingoCard {
            LingoSectionHeader(
                title = "Aparência",
                subtitle = "Escolha o tema de leitura do caderno."
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("system" to "Sistema", "light" to "Claro", "dark" to "Escuro").forEach { (id, name) ->
                    FilterChip(
                        selected = theme == id,
                        onClick = { setTheme(id) },
                        modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget),
                        label = { Text(name) }
                    )
                }
            }
        }

        // Optional Nutritional References
        LingoCard {
            LingoSectionHeader(
                title = "Metas e referências",
                eyebrow = "Alimentação"
            )
            if (refs.values.all { it == null }) {
                Text(
                    text = "As metas são opcionais. Você pode registrar refeições sem preencher estes campos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val rows = remember(db, date, restoreRevision) { diary.day(date) }
                val consumed = consumedTotals(rows)
                val planned = Nutrition.totals(rows.flatMap { it.planned.ingredients })
                Text(
                    text = "Referências de hoje",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    refs.values.take(5).forEachIndexed { i, value ->
                        if (value != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${labels[i]} · meta ${number(value)} ${units[i]}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                LingoMetricStrip(
                                    items = listOf(
                                        "Planejado" to "${Nutrition.format(planned[i], i)} ${units[i]}",
                                        "Consumido" to "${Nutrition.format(consumed[i], i)} ${units[i]}"
                                    )
                                )
                            }
                        }
                    }
                }
                refs.values[5]?.let { maintenance ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Manutenção informada: ${number(maintenance)} kcal/dia",
                        style = MaterialTheme.typography.labelLarge
                    )
                    val energy = consumed[0]
                    var allFood by remember(date, restoreRevision) {
                        mutableStateOf(diary.history(date, date).single().complete)
                    }
                    if (rows.any { it.consumed != null } && energy.known != null && !energy.partial && !energy.trace && !energy.notApplicable) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                                .clickable {
                                    val next = !allFood
                                    diary.markDayComplete(date, next)
                                    allFood = next
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = allFood,
                                onCheckedChange = {
                                    diary.markDayComplete(date, it)
                                    allFood = it
                                }
                            )
                            Text(
                                text = "Registrei toda a ingestão de hoje.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (allFood) {
                            val difference = energy.known - maintenance
                            val relation = if (difference >= 0) "acima" else "abaixo"
                            LingoFeedbackBanner(
                                message = "Ingestão registrada: ${number(difference.absoluteValue)} kcal $relation da manutenção estimada.",
                                tone = LingoTone.Info
                            )
                        }
                    } else {
                        Text(
                            text = "A comparação requer o registro completo do dia e energia disponível.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = { editing = true },
                modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
            ) {
                Text("Editar referências")
            }
        }

        // Personal Kitchen Measures summary
        LingoCard {
            LingoSectionHeader(
                title = "Medidas pessoais calibradas",
                eyebrow = "Cozinha",
                trailing = {
                    LingoBadge(
                        text = "$personalMeasuresCount ${if (personalMeasuresCount == 1) "medida" else "medidas"}",
                        tone = if (personalMeasuresCount > 0) LingoTone.Success else LingoTone.Neutral,
                        icon = if (personalMeasuresCount > 0) Icons.Default.CheckCircle else Icons.Default.Info
                    )
                }
            )
            Text(
                text = if (personalMeasuresCount == 0) {
                    "Nenhuma medida pessoal cadastrada ainda. As medidas oficiais IBGE permanecem separadas e você pode calibrar seus utensílios na Biblioteca ou no Cardápio."
                } else {
                    "Você possui $personalMeasuresCount calibração(ões) pessoal(is) salva(s) para uso rápido nas porções."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Local Data & Backup
        LingoCard {
            LingoSectionHeader(
                title = "Dados no aparelho",
                subtitle = "O histórico e os rótulos ficam no armazenamento privado deste aplicativo."
            )
            OutlinedButton(
                onClick = { importer.launch(arrayOf("application/json", "text/plain")) },
                modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
            ) {
                Text("Importar rótulo JSON")
            }
            BackupControls(db, date) {
                restoreRevision++
                refs = References.read(db)
                setTheme(appTheme(db))
            }
            if (status.isNotEmpty()) {
                LingoFeedbackBanner(
                    message = status,
                    tone = if (statusError) LingoTone.Error else LingoTone.Success
                )
            }
            TextButton(
                onClick = { confirming = true },
                modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
            ) {
                Text("Apagar meus dados locais", color = MaterialTheme.colorScheme.error)
            }
        }

        Text(
            text = "Lingo Mobile 1.3.1 · Organização pessoal. Para orientação nutricional individual, consulte um profissional.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (editing) {
        ReferenceDialog(refs, { editing = false }) { result ->
            result.save(db)
            refs = result
            editing = false
        }
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Apagar os dados deste aplicativo?") },
            text = {
                Text("Seu progresso, registros alimentares, rótulos e preferências serão apagados deste aparelho. O aplicativo será fechado.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirming = false
                        if (ctx.getSystemService(ActivityManager::class.java)?.clearApplicationUserData() != true) {
                            statusError = true
                            status = "O sistema não conseguiu apagar os dados."
                        }
                    }
                ) {
                    Text("Apagar dados", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

private fun number(value: Double): String =
    java.text.NumberFormat.getNumberInstance(Locale.forLanguageTag("pt-BR")).format(value)

@Composable
private fun ReferenceDialog(current: References, close: () -> Unit, save: (References) -> Unit) {
    var fields by remember { mutableStateOf(current.values.map { it?.toString()?.replace('.', ',') ?: "" }) }
    val parsed = fields.map { it.trim().replace(',', '.').toDoubleOrNull() }
    val valid = fields.indices.all { i ->
        val value = parsed[i]
        fields[i].isBlank() || (value != null && value.isFinite() && value >= 0 && (i != 5 || value > 0))
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Metas opcionais") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Informe suas próprias referências diárias. Deixe vazio o que preferir.")
                fields.forEachIndexed { i, value ->
                    OutlinedTextField(
                        value = value,
                        onValueChange = { v -> fields = fields.toMutableList().apply { this[i] = v } },
                        label = { Text("${labels[i]} (${units[i]})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { save(References(parsed)) }) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = close) { Text("Cancelar") }
        }
    )
}
