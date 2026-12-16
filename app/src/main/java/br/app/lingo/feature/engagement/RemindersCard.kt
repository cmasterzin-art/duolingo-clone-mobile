package br.app.lingo.feature.engagement

import android.Manifest
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import br.app.lingo.widget.LingoWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoFeedbackBanner
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun RemindersCard(db: SQLiteDatabase, revision: Int = 0) {
    val context = LocalContext.current
    val store = remember(db) { EngagementStore(db) }
    var prefs by remember(db, revision) { mutableStateOf(ReminderKind.entries.associateWith { store.reminder(it) }) }
    var quiet by remember(db, revision) { mutableStateOf(store.quietHours()) }
    var showMeals by remember(db, revision) { mutableStateOf(store.showMealsOnWidget()) }
    var quietStart by remember { mutableStateOf<Boolean?>(null) }
    var denied by remember { mutableStateOf(false) }
    var pendingOn by rememberSaveable { mutableStateOf<ReminderKind?>(null) }
    var editing by remember { mutableStateOf<ReminderKind?>(null) }

    val scope = rememberCoroutineScope()
    fun save(kind: ReminderKind, value: ReminderPref) {
        prefs = prefs + (kind to value)
        scope.launch(Dispatchers.IO) {
            store.setReminder(kind, value)
            if (value.on) Reminders.schedule(context, kind, value.time) else Reminders.cancel(context, kind)
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val kind = pendingOn ?: return@rememberLauncherForActivityResult
        pendingOn = null
        denied = !granted
        if (granted) save(kind, prefs.getValue(kind).copy(on = true))
    }

    fun toggle(kind: ReminderKind, on: Boolean) {
        if (on && !Reminders.canNotify(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingOn = kind
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            denied = false
            save(kind, prefs.getValue(kind).copy(on = on))
        }
    }

    LingoCard {
        LingoSectionHeader(title = "Lembretes", subtitle = "O Android pode ajustar o horário para economizar bateria.")
        ReminderKind.entries.forEach { kind ->
            val detail = when (kind) {
                ReminderKind.STUDY -> "Se você ainda não estudou hoje."
                ReminderKind.MEAL -> "Se nenhuma refeição foi registrada hoje."
                ReminderKind.REVIEW -> "Quando houver cartões para revisar."
                ReminderKind.PLAN -> "Domingo, se faltar planejar a próxima semana."
            }
            ReminderRow(kind.title, detail, prefs.getValue(kind),
                onToggle = { toggle(kind, it) }, onEditTime = { editing = kind })
        }
        Text("Horário de silêncio", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { quietStart = true }, modifier = Modifier.weight(1f)) { Text("De ${quiet.start}") }
            OutlinedButton(onClick = { quietStart = false }, modifier = Modifier.weight(1f)) { Text("Até ${quiet.end}") }
        }
        Text("Avisos nesse período serão pulados. Horários iguais desativam o silêncio.",
            style = MaterialTheme.typography.bodySmall)
        Row(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                .toggleable(showMeals, role = Role.Switch) { enabled ->
                    showMeals = enabled
                    scope.launch(Dispatchers.IO) {
                        store.setShowMealsOnWidget(enabled)
                        LingoWidgetUpdater.refresh(context)
                    }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Mostrar refeições no widget", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Switch(checked = showMeals, onCheckedChange = null)
        }
        if (denied) {
            LingoFeedbackBanner(
                "Sem permissão de notificação. Ative as notificações do Lingo nas configurações do Android.",
                tone = LingoTone.Warning
            )
        }
    }

    quietStart?.let { start ->
        TimeDialog(
            initial = if (start) quiet.start else quiet.end,
            onDismiss = { quietStart = null },
            onConfirm = { time ->
                quietStart = null
                val changed = if (start) quiet.copy(start = time) else quiet.copy(end = time)
                quiet = changed
                scope.launch(Dispatchers.IO) { store.setQuietHours(changed) }
            }
        )
    }

    editing?.let { kind ->
        TimeDialog(
            initial = prefs.getValue(kind).time,
            onDismiss = { editing = null },
            onConfirm = { time ->
                editing = null
                save(kind, prefs.getValue(kind).copy(time = time))
            }
        )
    }
}

@Composable
private fun ReminderRow(
    title: String,
    detail: String,
    pref: ReminderPref,
    onToggle: (Boolean) -> Unit,
    onEditTime: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier
                .weight(1f)
                .defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                .toggleable(value = pref.on, role = Role.Switch, onValueChange = onToggle),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = pref.on, onCheckedChange = null)
        }
        OutlinedButton(onClick = onEditTime, modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)) {
            Text(pref.time.format(DateTimeFormatter.ofPattern("HH:mm")), fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: LocalTime, onDismiss: () -> Unit, onConfirm: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Horário do lembrete") },
        text = { Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { TimePicker(state) } },
        confirmButton = { TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
