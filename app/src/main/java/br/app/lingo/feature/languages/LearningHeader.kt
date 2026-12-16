package br.app.lingo.feature.languages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.app.lingo.core.BoltIcon
import br.app.lingo.core.FlameIcon
import br.app.lingo.core.LingoGoalRing
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.StatPill
import br.app.lingo.domain.learning.courseNames

/** Square course badge: language code on the course colour. */
@Composable
fun CourseBadge(courseId: String, modifier: Modifier = Modifier, size: Int = 34) {
    val tokens = LingoTokens.colors
    val color = if (courseId == "es") tokens.unitColors[3] else tokens.unitColors[2]
    Box(
        modifier
            .size(size.dp)
            .background(color, RoundedCornerShape((size / 4).dp))
            .semantics { contentDescription = "Curso de ${courseNames[courseId] ?: courseId}" },
        contentAlignment = Alignment.Center
    ) {
        Text(
            courseId.uppercase(),
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = (size * 0.38f).sp,
            letterSpacing = 0.5.sp
        )
    }
}

/**
 * Top strip shared by Home and the path: course, streak, XP and today's goal ring.
 */
@Composable
fun LingoStatusBar(
    courseId: String,
    daily: DailySnapshot,
    courseXp: Int,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null
) {
    val tokens = LingoTokens.colors
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (leading != null) leading() else CourseBadge(courseId)
        Spacer(Modifier.weight(1f))
        StatPill(
            icon = { FlameIcon(Modifier.size(26.dp), active = daily.studiedToday) },
            value = daily.streak.toString(),
            color = if (daily.studiedToday) tokens.flame else MaterialTheme.colorScheme.onSurfaceVariant,
            description = when (daily.streak) {
                0 -> "Sem sequência ativa"
                1 -> "Sequência de 1 dia"
                else -> "Sequência de ${daily.streak} dias"
            } + if (daily.studiedToday) ", estudo de hoje feito" else ", estude hoje para manter"
        )
        if (daily.freezes > 0) {
            StatPill(
                icon = { br.app.lingo.feature.engagement.FreezeIcon(Modifier.size(22.dp)) },
                value = daily.freezes.toString(),
                color = tokens.sky,
                description = if (daily.freezes == 1) "1 protetor de sequência" else "${daily.freezes} protetores de sequência"
            )
        }
        StatPill(
            icon = { BoltIcon(Modifier.size(24.dp)) },
            value = courseXp.toString(),
            color = tokens.goldInk,
            description = "$courseXp XP no curso"
        )
        Spacer(Modifier.width(2.dp))
        LingoGoalRing(
            progress = daily.goalProgress,
            modifier = Modifier
                .size(38.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = "Meta do dia: ${daily.xpToday} de ${daily.goal} XP"
                },
            color = if (daily.goalReached) tokens.grass else tokens.gold,
            stroke = 5.dp
        ) {
            Text(
                if (daily.goalReached) "✓" else daily.xpToday.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                color = if (daily.goalReached) tokens.grass else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 1.dp)
            )
        }
    }
}
