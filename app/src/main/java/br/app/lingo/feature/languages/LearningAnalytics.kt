package br.app.lingo.feature.languages

import android.database.sqlite.SQLiteDatabase
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoProgress
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoTile
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.TileState
import br.app.lingo.domain.learning.courseNames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

internal data class TopicEvidence(val name: String, val hits: Int, val attempts: Int)

internal data class LearningWeek(
    val current: Int,
    val previous: Int,
    val lessons: Int,
    val seconds: Long?,
    val words: Int,
    val newWords: Int,
    val reviews: Int,
    val topics: List<TopicEvidence>
)

internal fun learningWeek(
    db: SQLiteDatabase, course: String, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()
): LearningWeek {
    val start = today.minusDays(6)
    val from = start.atStartOfDay(zone).toInstant().toEpochMilli()
    val until = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val weekArgs = arrayOf(course, start.toString(), today.toString())
    val attempts = db.rawQuery(
        """SELECT SUM(CASE WHEN local_day>=? THEN 1 ELSE 0 END), COUNT(*)
           FROM learn_attempt WHERE course=? AND local_day BETWEEN ? AND ?""",
        arrayOf(start.toString(), course, start.minusDays(7).toString(), today.toString())
    ).use {
        it.moveToFirst()
        it.getInt(0) to (it.getInt(1) - it.getInt(0))
    }
    val lessons = db.rawQuery(
        "SELECT COUNT(*) FROM learn_finish WHERE course=? AND local_day BETWEEN ? AND ?", weekArgs
    ).use { it.moveToFirst(); it.getInt(0) }
    val activeSeconds = db.rawQuery(
        "SELECT SUM(seconds) FROM study_time WHERE course=? AND local_day BETWEEN ? AND ?", weekArgs
    ).use { it.moveToFirst(); if (it.isNull(0)) null else it.getLong(0) }
    val words = db.rawQuery(
        """SELECT COUNT(*), SUM(CASE WHEN first_seen>=? AND first_seen<? THEN 1 ELSE 0 END)
           FROM lexical_word WHERE course=?""", arrayOf(from.toString(), until.toString(), course)
    ).use { it.moveToFirst(); it.getInt(0) to it.getInt(1) }
    val reviews = db.rawQuery(
        """SELECT COUNT(*) FROM memory_review r JOIN memory_card c ON c.id=r.card_id
           WHERE c.course=? AND r.stamp>=? AND r.stamp<?""", arrayOf(course, from.toString(), until.toString())
    ).use { it.moveToFirst(); it.getInt(0) }
    val scores = db.rawQuery(
        "SELECT exercise,SUM(correct),COUNT(*) FROM learn_attempt WHERE course=? AND local_day<=? GROUP BY exercise",
        arrayOf(course, today.toString())
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(TopicEvidence(exerciseTopic(cursor.getString(0)), cursor.getInt(1), cursor.getInt(2)))
            }
        }
    }.groupBy { it.name }.map { (name, rows) ->
        TopicEvidence(name, rows.sumOf { it.hits }, rows.sumOf { it.attempts })
    }.filter { it.attempts >= 5 }.sortedByDescending { it.attempts }.take(5)
    return LearningWeek(
        attempts.first, attempts.second, lessons, activeSeconds,
        words.first, words.second, reviews, scores
    )
}

@Composable
fun LearningAnalytics(db: SQLiteDatabase, date: LocalDate = LocalDate.now(), revision: Int = 0) {
    var course by rememberSaveable { mutableStateOf("en") }
    var expanded by rememberSaveable { mutableStateOf(false) }
    LingoCard {
        LingoSectionHeader(title = "Aprendizado por idioma")
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            courseNames.forEach { (id, label) ->
                LingoTile(
                    onClick = { course = id },
                    modifier = Modifier.weight(1f).semantics { selected = course == id },
                    state = if (course == id) TileState.Selected else TileState.Idle,
                    role = Role.Tab, contentDescription = label
                ) {
                    Text(label, Modifier.align(Alignment.Center).padding(12.dp).defaultMinSize(minHeight = 24.dp),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (course == id) LingoTokens.colors.onSkyContainer else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        val selectedCourse = course
        androidx.compose.runtime.key(db, selectedCourse, date, revision) {
            var data by remember { mutableStateOf<LearningWeek?>(null) }
            LaunchedEffect(db, selectedCourse, date, revision) {
                data = withContext(Dispatchers.IO) { learningWeek(db, selectedCourse, date) }
            }
            data?.let { week ->
                Text("Últimos 7 dias", style = MaterialTheme.typography.titleMedium)
                Text("Respostas · ${week.current}    Lições concluídas · ${week.lessons}")
                if (week.previous > 0) Text("Respostas nos 7 dias anteriores · ${week.previous}",
                    style = MaterialTheme.typography.bodyMedium)
                Text("Palavras novas · ${week.newWords}    Avaliações de cartões · ${week.reviews}")
                week.seconds?.let { seconds ->
                    val duration = if (seconds < 60) "$seconds s" else "${seconds / 60} min ${seconds % 60} s"
                    Text("Tempo estimado em exercícios · $duration")
                }
                Text("Vocabulário encontrado · ${week.words} no total",
                    style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Ocultar precisão" else "Precisão por tema")
                }
                if (expanded) {
                    Text("Histórico com pelo menos 5 respostas por tema.", style = MaterialTheme.typography.bodySmall)
                    if (week.topics.isEmpty()) Text("Ainda há poucas respostas para fazer a comparação.")
                    week.topics.forEach { topic ->
                        val ratio = topic.hits.toFloat() / topic.attempts
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(topic.name, style = MaterialTheme.typography.titleSmall)
                            LingoProgress(ratio, Modifier.fillMaxWidth())
                            Text("Acertos · ${topic.hits} de ${topic.attempts} · ${(ratio * 100).roundToInt()}%",
                                style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
