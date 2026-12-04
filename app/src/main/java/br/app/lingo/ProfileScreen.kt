package br.app.lingo

import android.app.ActivityManager
import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.app.lingo.core.*
import br.app.lingo.domain.nutrition.Nutrition
import br.app.lingo.feature.languages.learningSummary
import br.app.lingo.feature.nutrition.MealDiary
import br.app.lingo.feature.nutrition.consumedTotals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale
import kotlin.math.absoluteValue

private val labels = listOf("Energia","Proteínas","Carboidratos totais","Gorduras","Fibras","Manutenção estimada")
private val units = listOf("kcal","g","g","g","g","kcal")

@Composable
fun ProfileScreen(db: SQLiteDatabase, date: LocalDate, theme: String, setTheme:(String)->Unit) {
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    val diary=remember(db){ MealDiary(db) }
    var refs by remember { mutableStateOf(References.read(db)) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val importer=rememberLauncherForActivityResult(LocalJsonDocument()) { uri ->
        if (uri != null) scope.launch {
            status=withContext(Dispatchers.IO) {
                try {
                    val food=readLabel(ctx,uri)
                    diary.saveLabel(food)
                    "Alimento importado: "+food.name
                } catch (_: Exception) { "Confira o formato JSON do rótulo e o acesso ao arquivo." }
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Meu perfil",Modifier.semantics { heading() },style=MaterialTheme.typography.headlineLarge)
        Text("Estudos e conquistas",style=MaterialTheme.typography.titleLarge)
        Text(remember(db) { learningSummary(db) })
        HorizontalDivider()
        Text("Aparência",style=MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            listOf("system" to "Sistema","light" to "Claro","dark" to "Escuro").forEach { (id,name) ->
                FilterChip(selected=theme==id,onClick={setTheme(id)},label={Text(name)})
            }
        }
        HorizontalDivider()
        Text("Metas e referências",style=MaterialTheme.typography.titleLarge)
        if(refs.values.all { it==null }) Text("As metas são opcionais. Você pode registrar refeições sem preencher estes campos.")
        else {
            val rows=remember(db,date){ diary.day(date) }
            val consumed=consumedTotals(rows)
            val planned=Nutrition.totals(rows.flatMap { it.planned.ingredients })
            Text("Referências de hoje",style=MaterialTheme.typography.titleMedium)
            refs.values.take(5).forEachIndexed { i,value ->
                if (value!=null) {
                    Text(labels[i]+" · meta "+number(value)+" "+units[i],style=MaterialTheme.typography.labelLarge)
                    Text("Planejado "+Nutrition.format(planned[i],i)+" "+units[i]+"   ·   Consumido "+
                        Nutrition.format(consumed[i],i)+" "+units[i])
                }
            }
            refs.values[5]?.let { maintenance ->
                Text("Manutenção informada: "+number(maintenance)+" kcal/dia")
                val energy=consumed[0]
                var allFood by rememberSaveable(date.toString()) { mutableStateOf(false) }
                if (rows.any { it.consumed!=null } && energy.known!=null && !energy.partial && !energy.trace && !energy.notApplicable) {
                    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked=allFood,onCheckedChange={allFood=it})
                        Text("Registrei toda a ingestão de hoje.")
                    }
                    if (allFood) {
                        val difference=energy.known-maintenance
                        val relation=if(difference >= 0) "acima" else "abaixo"
                        Text("Ingestão registrada: "+number(difference.absoluteValue)+" kcal "+relation+" da manutenção estimada.")
                    }
                } else Text("A comparação requer o registro completo do dia e energia disponível.")
            }
        }
        OutlinedButton(onClick={editing=true}) { Text("Editar referências") }
        HorizontalDivider()
        Text("Dados no aparelho",style=MaterialTheme.typography.titleLarge)
        Text("O histórico e os rótulos ficam no armazenamento privado deste aplicativo.")
        OutlinedButton(onClick={importer.launch(arrayOf("application/json","text/plain"))}) { Text("Importar rótulo JSON") }
        if(status.isNotEmpty()) Text(status, color=MaterialTheme.colorScheme.primary)
        TextButton(onClick={confirming=true}) { Text("Apagar meus dados locais",color=MaterialTheme.colorScheme.error) }
        Text("Lingo Mobile 1.0 · Organização pessoal. Para orientação nutricional individual, consulte um profissional.",
            style=MaterialTheme.typography.bodySmall)
    }
    if(editing) ReferenceDialog(refs,{editing=false}) { result ->
        result.save(db); refs=result; editing=false
    }
    if(confirming) AlertDialog(onDismissRequest={confirming=false},title={Text("Apagar os dados deste aplicativo?")},
        text={Text("Seu progresso, registros alimentares, rótulos e preferências serão apagados deste aparelho. O aplicativo será fechado.")},
        confirmButton={TextButton(onClick={
            confirming=false
            if (ctx.getSystemService(ActivityManager::class.java)?.clearApplicationUserData() != true)
                status="O sistema não conseguiu apagar os dados."
        }){Text("Apagar dados",color=MaterialTheme.colorScheme.error)}},
        dismissButton={TextButton(onClick={confirming=false}){Text("Cancelar")}})
}

private fun number(value:Double):String = java.text.NumberFormat.getNumberInstance(Locale.forLanguageTag("pt-BR")).format(value)

@Composable
private fun ReferenceDialog(current:References,close:()->Unit,save:(References)->Unit) {
    var fields by remember { mutableStateOf(current.values.map { it?.toString()?.replace('.',',') ?: "" }) }
    val parsed=fields.map { it.trim().replace(',','.').toDoubleOrNull() }
    val valid=fields.indices.all { i ->
        val value=parsed[i]
        fields[i].isBlank() || (value!=null && value.isFinite() && value>=0 && (i!=5 || value>0))
    }
    AlertDialog(onDismissRequest=close,title={Text("Metas opcionais")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Informe suas próprias referências diárias. Deixe vazio o que preferir.")
            fields.forEachIndexed { i,value ->
                OutlinedTextField(value=value,onValueChange={v->fields=fields.toMutableList().apply { this[i]=v }},
                    label={Text(labels[i]+" ("+units[i]+")")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
            }
        }
    },confirmButton={TextButton(enabled=valid,onClick={save(References(parsed))}) {Text("Salvar")}},
    dismissButton={TextButton(onClick=close){Text("Cancelar")}})
}
