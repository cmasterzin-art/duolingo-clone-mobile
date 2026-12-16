package br.app.lingo

import android.app.ActivityManager
import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.app.lingo.core.BackupControls
import br.app.lingo.core.BoltIcon
import br.app.lingo.core.FlameIcon
import br.app.lingo.core.LingoBadge
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoFeedbackBanner
import br.app.lingo.core.LingoGoalRing
import br.app.lingo.core.LingoMetricStrip
import br.app.lingo.core.LingoPuppy
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoTile
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import br.app.lingo.core.LocalJsonDocument
import br.app.lingo.core.PuppyPose
import br.app.lingo.core.References
import br.app.lingo.core.TileState
import br.app.lingo.core.appTheme
import br.app.lingo.core.readLabel
import br.app.lingo.domain.learning.courseNames
import br.app.lingo.domain.nutrition.Amount
import br.app.lingo.domain.nutrition.Nutrition
import br.app.lingo.feature.engagement.EngagementStore
import br.app.lingo.feature.languages.DailyProgress
import br.app.lingo.feature.languages.DailySnapshot
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.languages.dailyGoalOptions
import br.app.lingo.feature.nutrition.MealDiary
import br.app.lingo.feature.nutrition.PersonalMeasureStore
import br.app.lingo.feature.nutrition.recordedNutritionTotals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale
import kotlin.math.absoluteValue

private val labels = listOf("Energia", "Proteínas", "Carboidratos totais", "Gorduras", "Fibras", "Manutenção estimada")
private val units = listOf("kcal", "g", "g", "g", "g", "kcal")

private data class ProfileUiState(
    val totalXp: Int,
    val lessonsDone: Int,
    val today: DailySnapshot,
    val sounds: Boolean,
    val refs: References,
    val personalMeasuresCount: Int,
    val planned: List<Amount>,
    val consumed: List<Amount>?,
    val complete: Boolean
)

private fun loadProfile(db: SQLiteDatabase, date: LocalDate): ProfileUiState {
    val store = LearningStore(db)
    val stats = courseNames.keys.map { store.stats(it) }
    val progress = DailyProgress(db)
    val diary = MealDiary(db)
    val rows = diary.existingDay(date)
    return ProfileUiState(
        totalXp = stats.sumOf { it.xp } + EngagementStore(db).totalBonusXp(),
        lessonsDone = stats.sumOf { it.completedLessons },
        today = progress.snapshot(date),
        sounds = progress.soundsEnabled(),
        refs = References.read(db),
        personalMeasuresCount = PersonalMeasureStore(db).all().size,
        planned = Nutrition.totals(rows.flatMap { it.planned.ingredients }),
        consumed = recordedNutritionTotals(rows),
        complete = diary.isDayComplete(date)
    )
}

@Composable
fun ProfileScreen(db: SQLiteDatabase, date: LocalDate, theme: String, onRestore: () -> Unit = {}, setTheme: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val diary = remember(db) { MealDiary(db) }
    val progress = remember(db) { DailyProgress(db) }
    val writes = remember(db) { Mutex() }
    var profile by remember(db, date) { mutableStateOf<ProfileUiState?>(null) }
    var restoreRevision by remember { mutableIntStateOf(0) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var showChanges by rememberSaveable { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var statusError by remember { mutableStateOf(false) }

    var loadFailed by remember { mutableStateOf(false) }
    LaunchedEffect(db, date, restoreRevision) {
        loadFailed = false
        try {
            profile = writes.withLock { withContext(Dispatchers.IO) { loadProfile(db, date) } }
        } catch (_: android.database.sqlite.SQLiteException) {
            loadFailed = true
        }
    }

    fun update(change: (ProfileUiState) -> ProfileUiState, persist: () -> Unit) {
        profile = change(profile ?: return)
        scope.launch {
            try {
                writes.withLock { withContext(Dispatchers.IO) { persist() } }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                statusError = true
                status = "Não foi possível salvar a alteração. Tente novamente."
                restoreRevision++
            }
        }
    }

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

    val state = profile
    if (state == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (loadFailed) TextButton(onClick = { restoreRevision++ }) { Text("Tentar carregar o perfil novamente") }
            else CircularProgressIndicator()
        }
        return
    }
    val (totalXp, lessonsDone, today, sounds, refs, personalMeasuresCount) = state
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LingoTokens.spacing.xl, vertical = LingoTokens.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(LingoTokens.spacing.lg)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier
                    .size(92.dp)
                    .background(LingoTokens.colors.skyContainer, CircleShape)
                    .border(3.dp, LingoTokens.colors.sky, CircleShape),
                contentAlignment = Alignment.Center
            ) { LingoPuppy(PuppyPose.PROUD, Modifier.size(80.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Meu perfil", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
                TextButton(onClick = { showChanges = true }) {
                    Text("Novidades da versão ${BuildConfig.VERSION_NAME}")
                }
                Text(
                    "${courseNames.values.joinToString(" e ")} · Progresso neste aparelho",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LingoSectionHeader(title = "Estatísticas")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProfileStat("${today.streak}", "Sequência", Modifier.weight(1f)) {
                    FlameIcon(Modifier.size(28.dp), active = today.studiedToday)
                }
                ProfileStat("$totalXp", "XP total", Modifier.weight(1f)) { BoltIcon(Modifier.size(28.dp)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProfileStat("$lessonsDone", "Lições", Modifier.weight(1f)) {
                    Icon(Icons.Default.Star, null, tint = LingoTokens.colors.grass, modifier = Modifier.size(28.dp))
                }
                ProfileStat("${today.xpToday}/${today.goal}", "XP de hoje", Modifier.weight(1f)) {
                    LingoGoalRing(today.goalProgress, Modifier.size(26.dp), color = if (today.goalReached) LingoTokens.colors.grass else LingoTokens.colors.gold, stroke = 4.dp)
                }
            }
        }

        var analytics by rememberSaveable { mutableStateOf(false) }
        TextButton(onClick = { analytics = !analytics }) {
            Text(if (analytics) "Ocultar detalhes de estudo" else "Ver detalhes de estudo")
        }
        if (analytics) {
            br.app.lingo.feature.engagement.WeeklyXpCard(db, date, today.goal, restoreRevision)
            br.app.lingo.feature.languages.LearningAnalytics(db, date, restoreRevision)
        }

        LingoSectionHeader(title = "Estudo e lembretes")
        LingoCard {
            LingoSectionHeader(
                title = "Meta diária",
                subtitle = "Quantos XP você quer fazer por dia. Uma lição completa vale cerca de 40 XP."
            )
            Row(
                Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                dailyGoalOptions.forEach { (xp, name) ->
                    LingoTile(
                        onClick = {
                            update({ it.copy(today = it.today.copy(goal = xp)) }) {
                                progress.setDailyGoal(xp)
                            }
                        },
                        modifier = Modifier.weight(1f).semantics { selected = today.goal == xp },
                        state = if (today.goal == xp) TileState.Selected else TileState.Idle,
                        role = Role.RadioButton,
                        contentDescription = "$name, $xp XP por dia"
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("$xp", style = MaterialTheme.typography.titleLarge,
                                color = if (today.goal == xp) LingoTokens.colors.onSkyContainer else MaterialTheme.colorScheme.onSurface)
                            Text(name, style = MaterialTheme.typography.labelMedium,
                                color = if (today.goal == xp) LingoTokens.colors.onSkyContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                    .toggleable(value = sounds, role = Role.Switch) {
                        val enabled = it
                        update({ it.copy(sounds = enabled) }) { progress.setSoundsEnabled(enabled) }
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Sons nas lições", style = MaterialTheme.typography.titleMedium)
                    Text("Toque curto ao acertar, errar e concluir.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = sounds, onCheckedChange = null)
            }
        }

        br.app.lingo.feature.engagement.RemindersCard(db, restoreRevision)

        LingoSectionHeader(title = "Personalização")
        LingoCard {
            LingoSectionHeader(
                title = "Aparência",
                subtitle = "Tema claro, escuro ou o mesmo do sistema."
            )
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("system" to "Sistema", "light" to "Claro", "dark" to "Escuro").forEach { (id, name) ->
                    LingoTile(
                        onClick = { setTheme(id) },
                        modifier = Modifier.weight(1f).semantics { selected = theme == id },
                        state = if (theme == id) TileState.Selected else TileState.Idle,
                        role = Role.RadioButton,
                        contentDescription = "Tema $name"
                    ) {
                        Text(
                            name,
                            Modifier.align(Alignment.Center).padding(vertical = 12.dp),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (theme == id) LingoTokens.colors.onSkyContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        br.app.lingo.feature.engagement.PuppyWardrobeCard(db, restoreRevision)

        LingoSectionHeader(title = "Alimentação")
        LingoCard {
            LingoSectionHeader(
                title = "Metas e referências"
            )
            if (refs.values.all { it == null }) {
                Text(
                    text = "As metas são opcionais. Você pode registrar refeições sem preencher estes campos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val consumed = state.consumed
                val planned = state.planned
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
                                        "Consumido" to (consumed?.let { "${Nutrition.format(it[i], i)} ${units[i]}" } ?: "Sem registro")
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
                    val energy = consumed?.firstOrNull()
                    val allFood = state.complete
                    if (energy?.known != null && !energy.partial && !energy.trace && !energy.notApplicable) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                                .toggleable(value = allFood, role = Role.Checkbox) { checked ->
                                    update({ it.copy(complete = checked) }) { diary.markDayComplete(date, checked) }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(checked = allFood, onCheckedChange = null)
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

        LingoCard {
            LingoSectionHeader(
                title = "Medidas pessoais",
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
                    "Calibre seus utensílios na Biblioteca ou no Cardápio."
                } else {
                    "Suas medidas estão disponíveis ao ajustar porções."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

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
                onRestore()
                scope.launch {
                    setTheme(withContext(Dispatchers.IO) { appTheme(db) })
                    withContext(Dispatchers.IO) {
                        br.app.lingo.feature.engagement.Reminders.apply(ctx, EngagementStore(db))
                        br.app.lingo.widget.LingoWidgetUpdater.refresh(ctx)
                    }
                }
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
            text = "Lingo Mobile · Organização pessoal. Para orientação nutricional individual, consulte um profissional.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (editing) {
        ReferenceDialog(refs, { editing = false }) { result ->
            update({ it.copy(refs = result) }) { result.save(db) }
            editing = false
        }
    }

    if (showChanges) {
        AlertDialog(
            onDismissRequest = { showChanges = false },
            title = { Text("Lingo Mobile ${BuildConfig.VERSION_NAME}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Em Idiomas, abra Imersão para retomar sua última atividade.")
                    Text("Na rádio, ouça episódios offline e repita uma fala. Nas histórias, use Frase por frase para ouvir e conferir a tradução de cada trecho.")
                    Text("Na escrita, crie uma versão com as correções e compare até cinco versões anteriores.")
                    Text("No cardápio, toque em Desfazer logo após mudar um registro de consumo.")
                    Text("Compilação ${BuildConfig.VERSION_CODE} · Dados locais", style = MaterialTheme.typography.labelMedium)
                }
            },
            confirmButton = { TextButton(onClick = { showChanges = false }) { Text("Fechar") } }
        )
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
    var fields by rememberSaveable { mutableStateOf(current.values.map { it?.toString()?.replace('.', ',') ?: "" }) }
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
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = if (i == fields.lastIndex) ImeAction.Done else ImeAction.Next
                        )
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

@Composable
private fun ProfileStat(value: String, label: String, modifier: Modifier = Modifier, icon: @Composable () -> Unit) {
    LingoTile(onClick = null, modifier = modifier, contentDescription = "$label: $value") {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            icon()
            Column {
                Text(value, style = MaterialTheme.typography.titleLarge)
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
