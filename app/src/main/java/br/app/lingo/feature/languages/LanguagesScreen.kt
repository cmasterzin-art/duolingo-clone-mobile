package br.app.lingo.feature.languages

import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.app.lingo.domain.learning.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun LanguagesScreen(db: SQLiteDatabase, resume: Boolean = false) {
    val store = remember(db) { LearningStore(db) }
    var course by rememberSaveable { mutableStateOf(store.selectedCourse()) }
    var page by rememberSaveable(resume) { mutableStateOf(if (resume) "resume" else "path") }
    var revision by remember { mutableIntStateOf(0) }
    val session = remember(course,revision) { store.session(course) }
    val stats = remember(course,revision) { store.stats(course) }
    val completions = remember(course,revision) { store.completionCounts(course) }
    val review = remember(course,revision) { store.reviewIds(course) }
    val lessons = remember(course) { learningLessons.filter { it.courseId == course } }
    val next = lessons.firstOrNull { it.id !in completions } ?: lessons.first()
    var pending by remember { mutableStateOf<Pair<String,String?>?>(null) }
    fun start(mode: String, id: String?) {
        store.start(course, mode, id)
        revision++
        page = "session"
    }
    fun requestStart(mode: String, id: String?) {
        if (session != null && !session.finished) {
            if (session.mode == mode && session.lessonId == id) page = "session"
            else pending = mode to id
        } else start(mode, id)
    }
    LaunchedEffect(page) {
        if (page == "resume") {
            if (session != null && !session.finished) page = "session"
            else start("lesson", next.id)
        }
    }
    BackHandler(enabled = page != "path") { page = "path" }
    when (page) {
        "resume" -> Box(Modifier.fillMaxSize(), contentAlignment=Alignment.Center) { CircularProgressIndicator() }
        "session" -> if (session != null) key(session.token, session.position) {
            StudyScreen(session, { correct -> store.grade(session, correct); revision++ },
                { store.advance(session); revision++ }, { page = "path" })
        }
        "history" -> StudyHistory(store,course) { page = "path" }
        "progress" -> ProgressView(stats, lessons.size, review.size) { page = "path" }
        else -> LazyColumn(modifier=Modifier.fillMaxSize(), contentPadding=PaddingValues(20.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            item {
                Text("Idiomas", style=MaterialTheme.typography.headlineLarge, fontWeight=FontWeight.Bold)
                Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    courseNames.forEach { (id, name) ->
                        FilterChip(selected=course==id,onClick={store.selectCourse(id); course=id}, label={Text(name)})
                    }
                }
            }
            item {
                Surface(shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.secondaryContainer) {
                    Column(modifier=Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        val active = session?.takeUnless { it.finished }
                        val activeTitle = active?.lessonId?.let(lessonsById::get)?.title ?: when(active?.mode) {
                            "review" -> "Revisão de erros"
                            "practice" -> "Prática livre"
                            else -> next.title
                        }
                        Text(if (active==null) "Próxima lição" else "Em andamento",
                            style=MaterialTheme.typography.labelLarge)
                        Text(activeTitle, style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold)
                        if (active!=null) Text("Exercício ${active.position+1} de ${active.ids.size}")
                        else Text(next.goal)
                        Button(onClick={ if (active!=null) page="session" else start("lesson",next.id) }) {
                            Text(if (active!=null) "Retomar" else "Começar lição")
                        }
                    }
                }
            }
            item {
                Text("${stats.completedLessons} de ${lessons.size} lições concluídas · ${stats.xp} XP",
                    style=MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(progress={ stats.completedLessons.toFloat()/lessons.size },
                    modifier=Modifier.fillMaxWidth().padding(vertical=8.dp))
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick={requestStart("practice",null)}) { Text("Prática livre") }
                    OutlinedButton(onClick={requestStart("review",null)},enabled=review.isNotEmpty()) {
                        Text("Revisar erros (${review.size})")
                    }
                }
            }
            lessons.groupBy { it.unit }.forEach { (unit, rows) ->
                item { Text(unit,modifier=Modifier.padding(top=12.dp),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold) }
                items(rows,key={it.id}) { lesson ->
                    val count = completions[lesson.id] ?: 0
                    Surface(onClick={requestStart("lesson",lesson.id)},shape=RoundedCornerShape(12.dp),
                        color=MaterialTheme.colorScheme.surfaceContainerLow,modifier=Modifier.fillMaxWidth()) {
                        Row(modifier=Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            Surface(color=if (count>0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape=RoundedCornerShape(10.dp)) {
                                Text(lesson.id.substringAfter('-'),modifier=Modifier.padding(10.dp),style=MaterialTheme.typography.titleSmall)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(lesson.title, style=MaterialTheme.typography.titleMedium)
                                Text(if (count==0) lesson.goal else "Concluída $count × · Repetir lição",
                                    style=MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick={page="progress"}) { Text("Conquistas") }
                    TextButton(onClick={page="history"}) { Text("Histórico") }
                }
            }
        }
    }
    pending?.let { (mode,id) ->
        AlertDialog(onDismissRequest={pending=null},title={Text("Começar outra atividade?")},
            text={Text("Os exercícios respondidos já estão no histórico. A nova atividade ocupará o lugar da sessão em andamento.")},
            confirmButton={TextButton(onClick={pending=null;start(mode,id)}){Text("Começar")}},
            dismissButton={TextButton(onClick={pending=null}){Text("Voltar")}})
    }
}

@Composable
private fun ProgressView(stats: CourseStats, lessonCount: Int, errors: Int, back: ()->Unit) {
    val achievements = listOf(
        "Primeira lição" to (stats.completedLessons >= 1), "Três lições diferentes" to (stats.completedLessons >= 3),
        "Trilha completa" to (stats.completedLessons == lessonCount), "Dez respostas certas" to (stats.correct >= 10)
    )
    LazyColumn(contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item { TextButton(onClick=back){Text("Voltar à trilha")} }
        item { Text("Seu progresso",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold) }
        item { Text("Nível ${stats.level} · ${stats.xp} XP\nSequência de estudo: ${stats.streak} dia(s)\n${stats.correct} acertos em ${stats.attempts} tentativas\n$errors exercícios para revisar") }
        item { Text("Conquistas",style=MaterialTheme.typography.titleLarge) }
        items(achievements) { (name,earned) ->
            ListItem(headlineContent={Text(name)},supportingContent={Text(if(earned) "Conquistada" else "Em andamento")})
        }
    }
}

@Composable
private fun StudyHistory(store: LearningStore, course: String, back: ()->Unit) {
    var limit by rememberSaveable { mutableIntStateOf(40) }
    val rows = remember(course,limit) { store.history(course,limit+1) }
    val whenFormat = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm",Locale.forLanguageTag("pt-BR")) }
    LazyColumn(contentPadding=PaddingValues(20.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
        item { TextButton(onClick=back){Text("Voltar à trilha")} }
        item { Text("Histórico de ${courseNames[course]}",style=MaterialTheme.typography.headlineMedium) }
        if (rows.isEmpty()) item { Text("Seus exercícios e lições vão aparecer aqui após a primeira resposta.") }
        items(rows.take(limit)) { row ->
            val exercise = exercisesById[row.key]
            val title = if (row.isLesson) lessonsById[row.key]?.title ?: row.key else exercise?.phrase?.target ?: row.key
            ListItem(headlineContent={Text(title)},supportingContent={
                val action = if (row.isLesson) "Lição concluída" else if(row.correct) "Acerto" else "Erro"
                Text("$action · ${Instant.ofEpochMilli(row.time).atZone(ZoneId.systemDefault()).format(whenFormat)}")
            })
        }
        if(rows.size>limit) item { TextButton(onClick={limit+=40}){Text("Carregar anteriores")} }
    }
}
