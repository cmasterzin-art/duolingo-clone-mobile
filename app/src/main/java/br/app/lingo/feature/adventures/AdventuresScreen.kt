package br.app.lingo.feature.adventures

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoAction
import br.app.lingo.core.LingoCard
import androidx.activity.compose.BackHandler
import br.app.lingo.core.LingoPuppy
import br.app.lingo.core.LingoSounds
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.PuppyPose
import br.app.lingo.core.answerHaptic
import br.app.lingo.domain.adventures.AdventureCatalog
import br.app.lingo.domain.adventures.AdventureEngine
import br.app.lingo.domain.adventures.AdventureEvaluation
import br.app.lingo.domain.adventures.AdventureScenario
import br.app.lingo.domain.adventures.AdventureTurnRecord
import br.app.lingo.domain.lexical.Lexicon
import br.app.lingo.feature.languages.rememberAudioPlayerController
import br.app.lingo.feature.speaking.SpeakingAnswerPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import org.json.JSONArray
import org.json.JSONObject

data class SavedAdventureSession(
    val adventureId: String,
    val currentNodeId: String,
    val history: List<AdventureTurnRecord>
)

/**
 * Persistence for completed Lingo Adventures (adventure_progress) and interrupted sessions (adventure_session).
 * Tables are formally created in LingoDb schema v5 and validated in LocalBackup v4.
 */
object AdventureProgressStore {
    fun completedIds(db: SQLiteDatabase): Set<String> = buildSet {
        db.rawQuery("SELECT adventure_id FROM adventure_progress", null).use { c ->
            while (c.moveToNext()) add(c.getString(0))
        }
    }

    fun activeSessionIds(db: SQLiteDatabase): Set<String> = buildSet {
        db.rawQuery("SELECT adventure_id FROM adventure_session", null).use { c ->
            while (c.moveToNext()) add(c.getString(0))
        }
    }

    fun loadSession(db: SQLiteDatabase, adventureId: String): SavedAdventureSession? =
        db.rawQuery(
            "SELECT current_node_id, history_json FROM adventure_session WHERE adventure_id=?",
            arrayOf(adventureId)
        ).use { c ->
            if (!c.moveToFirst()) return@use null
            val nodeId = c.getString(0)
            val arr = runCatching { JSONArray(c.getString(1)) }.getOrNull() ?: JSONArray()
            val hist = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        AdventureTurnRecord(
                            nodeId = o.optString("nodeId"),
                            speakerLine = o.optString("speakerLine"),
                            userResponse = o.optString("userResponse"),
                            matchedBranchId = o.optString("matchedBranchId"),
                            intentLabelPt = o.optString("intentLabelPt"),
                            viaVoice = o.optBoolean("viaVoice", false)
                        )
                    )
                }
            }
            SavedAdventureSession(adventureId, nodeId, hist)
        }

    fun saveSession(db: SQLiteDatabase, scenario: AdventureScenario, currentNodeId: String, history: List<AdventureTurnRecord>) {
        val arr = JSONArray()
        history.forEach { t ->
            arr.put(
                JSONObject()
                    .put("nodeId", t.nodeId)
                    .put("speakerLine", t.speakerLine)
                    .put("userResponse", t.userResponse)
                    .put("matchedBranchId", t.matchedBranchId)
                    .put("intentLabelPt", t.intentLabelPt)
                    .put("viaVoice", t.viaVoice)
            )
        }
        db.execSQL(
            """
            INSERT INTO adventure_session(adventure_id, course_id, current_node_id, history_json, updated_ms)
            VALUES(?, ?, ?, ?, ?)
            ON CONFLICT(adventure_id) DO UPDATE SET
                current_node_id = excluded.current_node_id,
                history_json = excluded.history_json,
                updated_ms = excluded.updated_ms
            """.trimIndent(),
            arrayOf(scenario.id, scenario.courseId, currentNodeId, arr.toString(), System.currentTimeMillis())
        )
    }

    fun clearSession(db: SQLiteDatabase, adventureId: String) {
        db.delete("adventure_session", "adventure_id=?", arrayOf(adventureId))
    }

    fun markCompleted(db: SQLiteDatabase, scenario: AdventureScenario) {
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            db.execSQL(
                """
                INSERT INTO adventure_progress(adventure_id, course_id, completions, last_completed_ms)
                VALUES(?, ?, 1, ?)
                ON CONFLICT(adventure_id) DO UPDATE SET
                    completions = completions + 1,
                    last_completed_ms = excluded.last_completed_ms
                """.trimIndent(),
                arrayOf(scenario.id, scenario.courseId, now)
            )
            db.delete("adventure_session", "adventure_id=?", arrayOf(scenario.id))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}

@Composable
fun AdventuresHubScreen(
    db: SQLiteDatabase,
    courseId: String,
    initialScenarioId: String? = null,
    onBack: () -> Unit
) {
    var selectedScenarioId by rememberSaveable { mutableStateOf(initialScenarioId) }
    var completed by remember(courseId) { mutableStateOf<Set<String>>(emptySet()) }
    var inProgress by remember(courseId) { mutableStateOf<Set<String>>(emptySet()) }
    var refreshKey by remember { mutableStateOf(0) }

    LaunchedEffect(courseId, refreshKey) {
        val pair = withContext(Dispatchers.IO) {
            runCatching {
                AdventureProgressStore.completedIds(db) to AdventureProgressStore.activeSessionIds(db)
            }.getOrDefault(emptySet<String>() to emptySet())
        }
        completed = pair.first
        inProgress = pair.second
    }

    val activeScenario = selectedScenarioId?.let { AdventureCatalog.byId(it) }
    if (activeScenario != null) {
        BackHandler { selectedScenarioId = null }
        AdventurePlayScreen(
            db = db,
            scenario = activeScenario,
            onCompleted = {
                refreshKey++
            },
            onBack = { selectedScenarioId = null }
        )
        return
    }

    val scenarios = remember(courseId) { AdventureCatalog.byCourse(courseId) }
    val colors = LingoTokens.colors

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Lingo Adventures",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "Diálogos ramificados offline · ${completed.count { id -> scenarios.any { it.id == id } }}/${scenarios.size} concluídas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onBack) { Text("Voltar") }
            }
        }

        items(scenarios, key = { it.id }) { scenario ->
            val isDone = scenario.id in completed
            val hasResume = scenario.id in inProgress
            LingoCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedScenarioId = scenario.id }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colors.grass.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    scenario.level,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.action,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                scenario.scene.labelPt,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (hasResume) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colors.skyContainer
                            ) {
                                Text(
                                    "Continuar",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSkyContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else if (isDone) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colors.grass.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    "Concluída",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.action,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Text(
                        scenario.titlePt,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        scenario.goalPt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdventurePlayScreen(
    db: SQLiteDatabase,
    scenario: AdventureScenario,
    onCompleted: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = LingoTokens.colors
    var currentNodeId by rememberSaveable(scenario.id) { mutableStateOf<String?>(scenario.startNodeId) }
    var userInput by rememberSaveable(scenario.id, currentNodeId) { mutableStateOf("") }
    var useVoiceInput by rememberSaveable(scenario.id) { mutableStateOf(false) }
    var showHint by rememberSaveable(scenario.id, currentNodeId) { mutableStateOf(false) }
    var showTranslation by rememberSaveable(scenario.id, currentNodeId) { mutableStateOf(false) }
    var clickedWordInfo by remember(scenario.id, currentNodeId) { mutableStateOf<Pair<String, String>?>(null) }
    var lastEvaluation by remember(scenario.id, currentNodeId) { mutableStateOf<AdventureEvaluation?>(null) }
    var history by remember(scenario.id) { mutableStateOf<List<AdventureTurnRecord>>(emptyList()) }
    var finished by rememberSaveable(scenario.id) { mutableStateOf(false) }
    var completionRecorded by rememberSaveable(scenario.id) { mutableStateOf(false) }
    var sessionLoaded by remember(scenario.id) { mutableStateOf(false) }

    LaunchedEffect(scenario.id) {
        if (!sessionLoaded) {
            val saved = withContext(Dispatchers.IO) {
                runCatching { AdventureProgressStore.loadSession(db, scenario.id) }.getOrNull()
            }
            if (saved != null && scenario.nodeById(saved.currentNodeId) != null) {
                currentNodeId = saved.currentNodeId
                history = saved.history
            }
            sessionLoaded = true
        }
    }

    val node = currentNodeId?.let { scenario.nodeById(it) }

    LaunchedEffect(finished) {
        if (finished && !completionRecorded) {
            completionRecorded = true
            withContext(Dispatchers.IO) {
                runCatching { AdventureProgressStore.markCompleted(db, scenario) }
            }
            onCompleted()
        }
    }

    LaunchedEffect(currentNodeId, history.size, sessionLoaded) {
        val activeNodeId = currentNodeId
        if (sessionLoaded && !finished && activeNodeId != null && history.isNotEmpty()) {
            val snapshotHistory = history
            withContext(Dispatchers.IO) {
                runCatching {
                    AdventureProgressStore.saveSession(
                        db, scenario, activeNodeId, snapshotHistory
                    )
                }
            }
        }
    }

    fun submit(text: String, viaVoice: Boolean) {
        val activeNode = node ?: return
        val eval = AdventureEngine.evaluateResponse(scenario, activeNode, text, history)
        lastEvaluation = eval
        if (eval.accepted && eval.matchedBranch != null) {
            view.answerHaptic(true)
            LingoSounds.play(LingoSounds.Cue.Correct)
            val branch = eval.matchedBranch
            history = history + AdventureTurnRecord(
                nodeId = activeNode.id,
                speakerLine = activeNode.promptTarget,
                userResponse = text.trim(),
                matchedBranchId = branch.id,
                intentLabelPt = branch.intentLabelPt,
                viaVoice = viaVoice
            )
            userInput = ""
            if (branch.nextNodeId == null) {
                currentNodeId = null
                finished = true
            } else {
                currentNodeId = branch.nextNodeId
            }
        } else {
            view.answerHaptic(false)
            LingoSounds.play(LingoSounds.Cue.Wrong)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(scenario.titlePt, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "Objetivo: ${scenario.goalPt}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onBack) { Text("Sair") }
            }
        }

        if (finished) {
            item {
                LingoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LingoPuppy(pose = PuppyPose.CELEBRATE, modifier = Modifier.padding(top = 4.dp))
                        Text(
                            "Aventura concluída!",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.action
                        )
                        Text(scenario.completionSummaryPt, style = MaterialTheme.typography.bodyMedium)
                        lastEvaluation?.feedbackPt?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = {
                                currentNodeId = scenario.startNodeId
                                history = emptyList()
                                lastEvaluation = null
                                userInput = ""
                                finished = false
                                completionRecorded = false
                            }) {
                                Text("Repetir aventura")
                            }
                            LingoAction(text = "Outras aventuras", onClick = onBack)
                        }
                    }
                }
            }
        } else if (node != null) {
            item {
                AdventureSceneBanner(
                    scene = scenario.scene,
                    speakerName = node.speakerName,
                    role = node.speakerRole,
                    level = scenario.level
                )
            }

            // Character dialogue bubble with audio & clickable words
            item {
                LingoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "${node.speakerName} diz (toque em uma palavra para consultar):",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            node.promptTarget.split(' ').forEach { rawWord ->
                                val clean = rawWord.trim { it in ".,!?¿¡\"“”" }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.clickable {
                                        if (clean.isNotBlank()) {
                                            val lexeme = Lexicon.analyze(scenario.courseId, clean).firstOrNull()
                                            val meaning = lexeme?.translation ?: "Sem tradução isolada — observe o contexto da frase."
                                            clickedWordInfo = clean to meaning
                                        }
                                    }
                                ) {
                                    Text(
                                        rawWord,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        clickedWordInfo?.let { (word, meaning) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.info.copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "“$word” → $meaning",
                                    modifier = Modifier.padding(10.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        if (showTranslation) {
                            Text(
                                node.promptPt,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        var audioUnavailable by remember(node.id) { mutableStateOf(false) }
                        val audioCtrl = rememberAudioPlayerController(scenario.courseId, node.promptTarget) {
                            audioUnavailable = true
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { audioUnavailable = false; audioCtrl.play(1f) }) {
                                Text("Ouvir")
                            }
                            OutlinedButton(onClick = { audioUnavailable = false; audioCtrl.play(0.75f) }) {
                                Text("Lento")
                            }
                            FilterChip(
                                selected = showTranslation,
                                onClick = { showTranslation = !showTranslation },
                                label = { Text(if (showTranslation) "Ocultar PT" else "Tradução") }
                            )
                            FilterChip(
                                selected = showHint,
                                onClick = { showHint = !showHint },
                                label = { Text(if (showHint) "Ocultar dica" else "Dica") }
                            )
                        }
                        if (audioUnavailable) {
                            Text(
                                "Áudio TTS indisponível neste aparelho; use o texto e as palavras clicáveis acima.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (showHint) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.warning.copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    node.contextHintPt,
                                    modifier = Modifier.padding(10.dp),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            // Explicit communicative branches (honest bounded dialogue, never fake free-form AI)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Escolha sua intenção (respostas guiadas nesta cena):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        node.branches.forEach { branch ->
                            FilterChip(
                                selected = false,
                                onClick = { userInput = branch.sampleResponse },
                                label = { Text("${branch.intentLabelPt}: “${branch.sampleResponse}”") }
                            )
                        }
                    }
                }
            }

            // Written or Spoken answer area
            item {
                if (useVoiceInput) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SpeakingAnswerPanel(
                            courseId = scenario.courseId,
                            activityKey = "${scenario.id}_${node.id}",
                            referenceHint = node.branches.firstOrNull()?.sampleResponse,
                            onTranscriptReady = { transcript -> userInput = transcript },
                            onSwitchToText = { useVoiceInput = false }
                        )
                        if (userInput.isNotBlank()) {
                            OutlinedTextField(
                                value = userInput,
                                onValueChange = { userInput = it },
                                label = { Text("Texto captado (edite se necessário)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            LingoAction(
                                text = "Enviar resposta",
                                onClick = { submit(userInput, viaVoice = true) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = userInput,
                            onValueChange = { userInput = it },
                            label = { Text("Sua resposta em ${if (scenario.courseId == "en") "inglês" else "espanhol"}") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submit(userInput, viaVoice = false) })
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LingoAction(
                                text = "Responder",
                                onClick = { submit(userInput, viaVoice = false) },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(onClick = { useVoiceInput = true }) {
                                Text("Falar")
                            }
                        }
                    }
                }
            }

            lastEvaluation?.let { eval ->
                item {
                    LingoCard(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                if (eval.accepted) "Ótima resposta!" else "Tente ajustar sua resposta",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(eval.feedbackPt, style = MaterialTheme.typography.bodySmall)
                            eval.gradeResult?.richExplanation?.let { rich ->
                                Text(
                                    "${rich.title}: ${rich.comparativeExample}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Previous turns log
        if (history.isNotEmpty()) {
            item {
                Text(
                    "Diálogo até agora",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            items(history) { turn ->
                LingoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(turn.speakerLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "Você (${if (turn.viaVoice) "voz" else "texto"}): ${turn.userResponse}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.action
                        )
                    }
                }
            }
        }
    }
}
