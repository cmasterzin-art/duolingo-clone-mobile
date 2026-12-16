package br.app.lingo.core

import android.app.Activity
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun BackupControls(db: SQLiteDatabase, today: LocalDate, onRestore: () -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmExport by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<LocalBackup.Preview?>(null) }

    fun run(success: String, failure: String, after: () -> Unit = {}, action: () -> Unit) {
        busy = true
        message = null
        scope.launch {
            try {
                withContext(Dispatchers.IO) { action() }
                message = success
                after()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                message = failure
            } finally {
                busy = false
            }
        }
    }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            run("Backup salvo.", "Não foi possível gravar o backup completo.") {
                checkNotNull(resolver.openOutputStream(uri, "wt")).use { LocalBackup.export(db, it) }
            }
        }
    }
    val open = rememberLauncherForActivityResult(LocalJsonDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        message = null
        scope.launch {
            try {
                pending = withContext(Dispatchers.IO) {
                    checkNotNull(resolver.openInputStream(uri)).use { input ->
                        LocalBackup.preview(db, LocalBackup.read(input))
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                message = "Backup inválido ou incompatível. Os dados atuais foram preservados."
            } finally {
                busy = false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(onClick = { confirmExport = true }, enabled = !busy) { Text("Exportar backup") }
        OutlinedButton(onClick = { open.launch(arrayOf("*/*")) }, enabled = !busy) { Text("Restaurar backup") }
        if (busy) Text("Processando backup…", style = MaterialTheme.typography.bodySmall)
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }

    if (confirmExport) AlertDialog(
        onDismissRequest = { confirmExport = false },
        title = { Text("Exportar dados pessoais?") },
        text = { Text("O arquivo inclui estudos, rascunhos e versões anteriores, histórico alimentar e preferências. Ele não tem criptografia. Guarde-o em um local privado.") },
        confirmButton = { TextButton(onClick = {
            confirmExport = false
            save.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                putExtra(Intent.EXTRA_TITLE, "Lingo-Backup-$today.lingo")
            })
        }) { Text("Escolher local") } },
        dismissButton = { TextButton(onClick = { confirmExport = false }) { Text("Cancelar") } }
    )

    pending?.let { backup ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Substituir os dados atuais?") },
            text = { BackupComparison(backup) },
            confirmButton = { TextButton(onClick = {
                pending = null
                run("Backup restaurado.", "A restauração falhou. Os dados atuais foram preservados.", onRestore) {
                    LocalBackup.restore(db, backup.document)
                }
            }) { Text("Confirmar restauração") } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
internal fun BackupComparison(preview: LocalBackup.Preview) {
    val device = preview.device
    val file = preview.file
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("O backup foi validado. Confira o que vai mudar antes de restaurar.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Registros", Modifier.weight(1.5f), style = MaterialTheme.typography.labelLarge)
            Text("Aparelho", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End)
            Text("Arquivo", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End)
        }
        HorizontalDivider()
        listOf(
            Triple("Lições feitas", device.lessons, file.lessons),
            Triple("Refeições", device.meals, file.meals),
            Triple("Episódios", device.episodes, file.episodes),
            Triple("Textos", device.drafts, file.drafts),
            Triple("Versões", device.revisions, file.revisions)
        ).forEach { (label, current, incoming) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, Modifier.weight(1.5f))
                Text(current.toString(), Modifier.weight(1f), textAlign = TextAlign.End)
                Text(incoming.toString(), Modifier.weight(1f), textAlign = TextAlign.End)
            }
        }
        HorizontalDivider()
        Text("A restauração substitui todos os dados locais, inclusive as preferências. Registros ausentes do arquivo serão perdidos.",
            color = MaterialTheme.colorScheme.error)
    }
}
