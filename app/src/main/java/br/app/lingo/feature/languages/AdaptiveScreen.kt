package br.app.lingo.feature.languages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoAction
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoPuppy
import br.app.lingo.core.LingoTile
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.PuppyPose
import br.app.lingo.core.TileState
import br.app.lingo.domain.learning.courseNames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdaptiveScreen(
    store: LearningStore,
    course: String,
    focusOnly: Boolean,
    onBack: () -> Unit,
    onDifficulties: () -> Unit,
    onStart: (Int?) -> Unit
) {
    var loaded by remember(store, course) { mutableStateOf<AdaptivePlan?>(null) }
    LaunchedEffect(store, course) {
        loaded = withContext(Dispatchers.IO) { store.adaptivePlan(course) }
    }
    val plan = loaded
    if (plan == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    var minutes by rememberSaveable(course) { mutableStateOf<Int?>(10) }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TextButton(onClick = onBack) {
                Text(if (focusOnly) "Voltar ao estudo personalizado" else "Voltar à trilha")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(courseNames.getValue(course), style = MaterialTheme.typography.labelLarge,
                        color = LingoTokens.colors.info)
                    Text(
                        if (focusOnly) "Central de dificuldades" else "Estudo personalizado",
                        Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium
                    )
                }
                LingoPuppy(if (focusOnly) PuppyPose.ENCOURAGE else PuppyPose.REVIEW, Modifier.size(82.dp))
            }
        }
        if (focusOnly) {
            item {
                LingoCard {
                    Text("Para praticar", style = MaterialTheme.typography.titleLarge)
                    when {
                        plan.hasDifficulties -> {
                            Text(plan.focusTopics.take(4).joinToString(" · "))
                            Text("Você vai refazer exercícios e praticar outros do mesmo tema.")
                            LingoAction("Praticar minhas dificuldades", { onStart(null) },
                                Modifier.fillMaxWidth(), uppercase = false)
                        }
                        plan.answers == 0 -> Text("Responda a alguns exercícios para descobrir o que vale praticar.")
                        else -> Text("Sem erros pendentes ou recentes em ${plan.answers} respostas registradas.")
                    }
                }
            }
            val categories = plan.history.categories
            if (categories.isNotEmpty() || plan.listeningMisses > 0) {
                item {
                    LingoCard {
                        Text("Últimos 30 dias", style = MaterialTheme.typography.titleLarge)
                        if (categories.isNotEmpty()) {
                            Text("Erros identificados", style = MaterialTheme.typography.titleMedium)
                            categories.entries.sortedByDescending { it.value }.forEach { (category, count) ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(category.labelPt, Modifier.weight(1f))
                                    Text(count.toString(), style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                        if (plan.listeningMisses > 0) {
                            val mistakes = if (plan.listeningMisses == 1) "1 resposta incorreta"
                                else "${plan.listeningMisses} respostas incorretas"
                            Text("Em atividades de escuta, $mistakes.",
                                style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            if (plan.focusTerms.isNotEmpty()) {
                item {
                    LingoCard {
                        Text("Expressões para retomar", style = MaterialTheme.typography.titleMedium)
                        plan.focusTerms.forEach { Text(it) }
                    }
                }
            }
        } else {
            item {
                LingoCard {
                    Text("Quanto tempo você tem?", style = MaterialTheme.typography.titleLarge)
                    FlowRow(
                        Modifier.fillMaxWidth().selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        maxItemsInEachRow = 2
                    ) {
                        listOf(5, 10, 15, null).forEach { duration ->
                            val label = duration?.let { "$it min" } ?: "Prática livre"
                            val active = minutes == duration
                            LingoTile(
                                onClick = { minutes = duration },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 52.dp)
                                    .semantics { selected = active },
                                role = Role.RadioButton,
                                state = if (active) TileState.Selected else TileState.Idle,
                                contentDescription = label
                            ) {
                                Text(label, Modifier.align(Alignment.Center).padding(10.dp),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (active) LingoTokens.colors.onSkyContainer else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    val size = minutes?.times(2) ?: 12
                    Text("$size exercícios por rodada. O tempo é uma estimativa e você pode seguir no seu ritmo.",
                        style = MaterialTheme.typography.bodyMedium)
                    LingoAction("Começar treino", { onStart(minutes) }, Modifier.fillMaxWidth())
                }
            }
            item {
                LingoCard(onClick = onDifficulties) {
                    Text("Central de dificuldades", style = MaterialTheme.typography.titleLarge)
                    Text(when {
                        plan.hasDifficulties -> plan.focusTopics.take(3).joinToString(" · ")
                        plan.answers == 0 -> "Faça seu primeiro treino para identificar temas de revisão."
                        else -> "Você está em dia com a revisão de erros."
                    })
                    Text("Ver detalhes", style = MaterialTheme.typography.labelLarge, color = LingoTokens.colors.info)
                }
            }
            item {
                val sources = listOfNotNull(
                    "lições da trilha",
                    "atividades pouco praticadas".takeIf { plan.answers > 0 },
                    "erros recentes".takeIf { plan.hasDifficulties },
                    "revisões de cartões".takeIf { plan.dueCount > 0 },
                    "palavras novas".takeIf { plan.recentCount > 0 }
                )
                Text("O treino combina ${sources.joinToString(", ")}.", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
