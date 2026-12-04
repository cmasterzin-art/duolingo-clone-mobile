package br.app.lingo.core

import android.app.Activity
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
    var pending by remember { mutableStateOf<LocalBackup.Document?>(null) }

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
                        LocalBackup.read(input).also(LocalBackup::validate)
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
        text = { Text("O arquivo contém seu histórico alimentar, estudos e preferências, sem criptografia. Escolha um local no aparelho que você controla.") },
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
            text = { Text("O backup foi validado. Ao restaurar, o histórico, os estudos e as preferências deste aparelho serão substituídos pelos dados do arquivo.") },
            confirmButton = { TextButton(onClick = {
                pending = null
                run("Backup restaurado.", "A restauração falhou. Os dados atuais foram preservados.", onRestore) {
                    LocalBackup.restore(db, backup)
                }
            }) { Text("Confirmar restauração") } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancelar") } }
        )
    }
}
