package br.app.lingo.feature.languages

import android.speech.tts.TextToSpeech
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.app.lingo.domain.learning.*
import kotlin.random.Random

@Composable
internal fun StudyScreen(session: StudySession, grade: (Boolean)->Unit, advance: ()->Unit, back: ()->Unit) {
    val exercise = session.exercise
    val title = session.lessonId?.let(lessonsById::get)?.title ?: if(session.mode=="review") "Revisão de erros" else "Prática livre"
    if(session.finished || exercise==null) {
        Column(modifier=Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.Center) {
            Text("Atividade concluída",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
            Text(title,style=MaterialTheme.typography.titleLarge)
            Text("${session.hits} acerto(s) em ${session.ids.size} exercícios.",modifier=Modifier.padding(vertical=12.dp))
            Button(onClick=back){Text("Voltar à trilha")}
        }
        return
    }
    val phrase=exercise.phrase
    val feedback=session.feedback
    val language=courseNames.getValue(session.course)
    val instruction=when(exercise.kind) {
        Kind.TYPE -> "Traduza para ${language.lowercase()}"
        Kind.CHOICE -> "Escolha a tradução"
        Kind.LISTEN -> "Identifique o significado"
        Kind.ORDER -> "Organize as palavras"
        Kind.GAP -> "Complete a lacuna"
        Kind.PAIR -> "Associe as frases"
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        TextButton(onClick=back) { Text("Voltar à trilha") }
        Text(title,style=MaterialTheme.typography.labelLarge)
        LinearProgressIndicator(progress={session.position.toFloat()/session.ids.size},modifier=Modifier.fillMaxWidth())
        Text("Exercício ${session.position+1} de ${session.ids.size}",style=MaterialTheme.typography.bodySmall)
        Text(instruction,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
        when(exercise.kind) {
            Kind.TYPE, Kind.ORDER -> Text(phrase.portuguese,style=MaterialTheme.typography.titleLarge)
            Kind.CHOICE -> Text(phrase.target,style=MaterialTheme.typography.titleLarge)
            Kind.GAP -> { Text(exercise.cloze(),style=MaterialTheme.typography.titleLarge); Text(phrase.portuguese) }
            Kind.LISTEN -> LocalSpeech(session.course,phrase.target)
            Kind.PAIR -> Text("Selecione uma frase e toque na tradução correspondente.")
        }
        if(feedback==null) {
            when(exercise.kind) {
                Kind.TYPE, Kind.GAP -> {
                    var answer by rememberSaveable { mutableStateOf("") }
                    OutlinedTextField(value=answer,onValueChange={answer=it},modifier=Modifier.fillMaxWidth(),
                        label={Text(if(exercise.kind==Kind.GAP) "Palavra que falta" else "Sua tradução")},singleLine=true)
                    Button(onClick={grade(exercise.accepts(answer))}, enabled=answer.isNotBlank()) { Text("Conferir") }
                }
                Kind.CHOICE, Kind.LISTEN -> {
                    val choices = remember(session.token,exercise.id) {
                        val options = exercise.phrases.map { it.portuguese }.distinct()
                        options.shuffled(Random((session.token + exercise.id).hashCode()))
                    }
                    var selected by rememberSaveable { mutableStateOf("") }
                    choices.forEach { choice ->
                        OutlinedCard(onClick={selected=choice},modifier=Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(10.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                                RadioButton(selected==choice,onClick=null)
                                Text(choice,modifier=Modifier.padding(start=12.dp))
                            }
                        }
                    }
                    Button(onClick={ grade(exercise.accepts(selected)) },enabled=selected.isNotEmpty()) { Text("Conferir") }
                }
                Kind.ORDER -> WordOrder(exercise, session.token, grade)
                Kind.PAIR -> MatchPairs(exercise,session.token,grade)
            }
        } else {
            Surface(modifier=Modifier.fillMaxWidth().semantics { liveRegion=LiveRegionMode.Polite },
                color=if(feedback) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                shape=MaterialTheme.shapes.large) {
                Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text(if(feedback) "Correto!" else "Vamos revisar",style=MaterialTheme.typography.titleLarge)
                    if(exercise.kind==Kind.PAIR) exercise.phrases.forEach { Text("${it.target} · ${it.portuguese}") }
                    else { Text("Resposta: ${exercise.solution()}"); Text(phrase.note) }
                }
            }
            Button(onClick=advance) { Text(if(session.position+1==session.ids.size) "Concluir atividade" else "Continuar") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordOrder(exercise: Exercise, token: String, grade: (Boolean)->Unit) {
    val words=exercise.words()
    val order=remember(exercise.id,token) {
        val indices=words.indices.toList()
        val shuffle=indices.shuffled(Random((token+exercise.id).hashCode()))
        if(shuffle==indices && indices.size>1) indices.drop(1)+indices.first() else shuffle
    }
    var chosen by rememberSaveable { mutableStateOf(intArrayOf()) }
    Text("Sua frase",style=MaterialTheme.typography.labelLarge)
    if(chosen.isEmpty()) Text("Toque nas palavras abaixo.")
    else FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        chosen.forEach { i -> InputChip(selected=true,onClick={chosen=chosen.filter { it!=i }.toIntArray()},
            label={Text(words[i])}) }
    }
    HorizontalDivider()
    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        order.forEach { i -> AssistChip(onClick={chosen+=i},enabled=i !in chosen,label={Text(words[i])}) }
    }
    Button(onClick={grade(exercise.accepts(chosen.joinToString(" "){words[it]}))},enabled=chosen.size==words.size) {
        Text("Conferir")
    }
}

@Composable
private fun MatchPairs(exercise: Exercise, token:String, grade: (Boolean)->Unit) {
    val phrases=exercise.phrases
    val order=remember(exercise.id,token) { phrases.indices.shuffled(Random((token+exercise.id).hashCode())) }
    var matched by rememberSaveable { mutableStateOf(intArrayOf()) }
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    Text("Frases",style=MaterialTheme.typography.titleMedium)
    phrases.forEachIndexed { i, phrase ->
        if(i !in matched) FilterChip(selected=selected==i,onClick={selected=i},label={Text(phrase.target)})
    }
    Text("Traduções · ${matched.size}/${phrases.size} pares",style=MaterialTheme.typography.titleMedium)
    order.filter { it !in matched }.forEach { i ->
        OutlinedButton(enabled=selected>=0,onClick={
            if(selected!=i) grade(false)
            else {
                matched+=i
                selected=-1
                if(matched.size==phrases.size) grade(true)
            }
        },modifier=Modifier.fillMaxWidth()) { Text(phrases[i].portuguese) }
    }
}

@Composable
private fun LocalSpeech(course: String, text: String) {
    val context=LocalContext.current.applicationContext
    var engine by remember { mutableStateOf<TextToSpeech?>(null) }
    var showScript by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(context,course) {
        var active=true
        var instance: TextToSpeech?=null
        val main=Handler(Looper.getMainLooper())
        instance=runCatching { TextToSpeech(context) { status ->
            main.post {
                if(active && status==TextToSpeech.SUCCESS) {
                    val speech=instance
                    val local=runCatching { speech?.voices?.filter { voice ->
                        voice.locale.language==course && !voice.isNetworkConnectionRequired &&
                            TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in voice.features.orEmpty()
                    }?.maxByOrNull { it.quality } }.getOrNull()
                    if(local!=null && speech?.setVoice(local)==TextToSpeech.SUCCESS) engine=speech
                }
            }
        } }.getOrNull()
        onDispose { active=false; instance?.stop(); instance?.shutdown() }
    }
    if(engine!=null) {
        Button(onClick={
            val result=runCatching { engine?.speak(text, TextToSpeech.QUEUE_FLUSH,null,"sample") }.getOrNull()
            if(result!=TextToSpeech.SUCCESS) showScript=true
        }){Text("Ouvir frase")}
        TextButton(onClick={showScript=!showScript}) { Text(if(showScript) "Ocultar texto" else "Mostrar texto") }
    }
    if(engine==null || showScript) {
        Text(if(engine==null) "Leitura da frase" else "Transcrição",style=MaterialTheme.typography.labelLarge)
        Text(text,style=MaterialTheme.typography.titleLarge)
    }
}
