package br.app.lingo.feature.engagement

import android.database.sqlite.SQLiteDatabase
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoPuppy
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LocalPuppyStyle
import br.app.lingo.core.PuppyAccessory
import br.app.lingo.core.PuppyPose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class PuppyReward(val accessory: PuppyAccessory, val requirement: String, val unlocked: Boolean)

internal fun puppyRewards(db: SQLiteDatabase): List<PuppyReward> {
    fun count(sql: String) = db.compileStatement(sql).use { it.simpleQueryForLong() }
    val lessons = count("SELECT count(DISTINCT lesson) FROM learn_finish")
    val corrections = count("SELECT count(*) FROM learn_attempt WHERE correct=1")
    val cards = count("SELECT count(DISTINCT card_id) FROM memory_review WHERE source='FLASHCARD'")
    val stories = count("SELECT count(*) FROM immersion_progress WHERE kind='story' AND completed_count>0")
    val days = count("SELECT count(DISTINCT local_day) FROM learn_attempt")
    return listOf(
        PuppyReward(PuppyAccessory.ORIGINAL, "Desde o início", true),
        PuppyReward(PuppyAccessory.SCARF, "Acerte um exercício", corrections >= 1),
        PuppyReward(PuppyAccessory.GLASSES, "Revise 3 cartões diferentes", cards >= 3),
        PuppyReward(PuppyAccessory.CAP, "Conclua uma lição", lessons >= 1),
        PuppyReward(PuppyAccessory.MEDAL, "Acerte 20 exercícios", corrections >= 20),
        PuppyReward(PuppyAccessory.BACKPACK, "Conclua duas histórias diferentes", stories >= 2),
        PuppyReward(PuppyAccessory.CROWN, "Pratique exercícios em 7 dias diferentes", days >= 7)
    )
}

internal fun equippedStyle(db: SQLiteDatabase): PuppyAccessory =
    db.rawQuery("SELECT value FROM learn_pref WHERE name='puppy_style'", null).use { cursor ->
        if (!cursor.moveToFirst()) return@use PuppyAccessory.ORIGINAL
        PuppyAccessory.entries.firstOrNull { it.name == cursor.getString(0) } ?: PuppyAccessory.ORIGINAL
    }

internal fun equipStyle(db: SQLiteDatabase, style: PuppyAccessory): Boolean {
    if (puppyRewards(db).none { it.accessory == style && it.unlocked }) return false
    db.execSQL("INSERT OR REPLACE INTO learn_pref(name,value) VALUES ('puppy_style',?)", arrayOf(style.name))
    return true
}

private val LocalStyleChange = compositionLocalOf<(PuppyAccessory) -> Unit> { {} }

@Composable
fun PuppyStyleProvider(db: SQLiteDatabase, restoreRevision: Int, content: @Composable () -> Unit) {
    var style by remember(db, restoreRevision) { mutableStateOf(PuppyAccessory.ORIGINAL) }
    LaunchedEffect(db, restoreRevision) { style = withContext(Dispatchers.IO) { equippedStyle(db) } }
    CompositionLocalProvider(
        LocalPuppyStyle provides style,
        LocalStyleChange provides { style = it },
        content = content
    )
}

@Composable
fun PuppyWardrobeCard(db: SQLiteDatabase, restoreRevision: Int) {
    val equipped = LocalPuppyStyle.current
    val change = LocalStyleChange.current
    val scope = rememberCoroutineScope()
    var open by rememberSaveable(restoreRevision) { mutableStateOf(false) }
    LingoCard(onClick = { open = true }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LingoPuppy(PuppyPose.HAPPY, Modifier.size(72.dp))
            Column(Modifier.weight(1f)) {
                LingoSectionHeader(title = "Estilo do cachorrinho", subtitle = equipped.title)
                Text("Personalizar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    if (!open) return
    var rewards by remember(db, restoreRevision) { mutableStateOf<List<PuppyReward>>(emptyList()) }
    LaunchedEffect(db, restoreRevision) { rewards = withContext(Dispatchers.IO) { puppyRewards(db) } }
    var preview by rememberSaveable(restoreRevision) { mutableStateOf(equipped) }
    var saving by remember { mutableStateOf(false) }
    val selected = rewards.find { it.accessory == preview }
    AlertDialog(
        onDismissRequest = { if (!saving) open = false },
        title = { Text("Acessórios") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LingoPuppy(PuppyPose.HAPPY, Modifier.size(108.dp), accessory = preview)
                LazyColumn(Modifier.selectableGroup().heightIn(max = 300.dp)) {
                    items(rewards, key = { it.accessory.name }) { reward ->
                        val active = preview == reward.accessory
                        Row(
                            Modifier.fillMaxWidth().selectable(active, enabled = !saving, role = Role.RadioButton) {
                                preview = reward.accessory
                            }.heightIn(min = 52.dp).padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = active, onClick = null)
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(reward.accessory.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (reward.unlocked) "Disponível" else reward.requirement,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !saving && selected?.unlocked == true, onClick = {
                saving = true
                scope.launch {
                    if (withContext(Dispatchers.IO) { equipStyle(db, preview) }) {
                        change(preview)
                        open = false
                    }
                    saving = false
                }
            }) { Text(if (selected?.unlocked == false) "Bloqueado" else "Usar") }
        },
        dismissButton = { TextButton(onClick = { open = false }, enabled = !saving) { Text("Voltar") } }
    )
}
