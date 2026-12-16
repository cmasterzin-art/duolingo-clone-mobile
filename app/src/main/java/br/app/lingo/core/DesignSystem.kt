package br.app.lingo.core

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Place above the scrolling content, inside the insets provided by the app scaffold. */
@Composable
fun LingoTopBar(title: String, onBack: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
            }
            Text(
                title, Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

enum class LingoTone {
    Neutral,
    Success,
    Warning,
    Info,
    Error,
    Accent
}

@Composable
private fun toneColors(tone: LingoTone): Pair<Color, Color> {
    val tokens = LingoTokens.colors
    return when (tone) {
        LingoTone.Neutral -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        LingoTone.Success -> tokens.successContainer to tokens.onSuccessContainer
        LingoTone.Warning -> tokens.warningContainer to tokens.onWarningContainer
        LingoTone.Info -> tokens.infoContainer to tokens.onInfoContainer
        LingoTone.Error -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        LingoTone.Accent -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
}

/**
 * Flat white card with a 2 dp rim and a 3 dp lip, matching the tactile tiles.
 */
@Composable
fun LingoCard(
    modifier: Modifier = Modifier,
    containerColor: Color = LingoTokens.colors.surfaceCard,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = LingoTokens.colors.notebookBorder,
    shape: Shape = RoundedCornerShape(LingoTokens.radius.md),
    contentPadding: PaddingValues = PaddingValues(LingoTokens.spacing.lg),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val border = BorderStroke(2.dp, borderColor)
    val lip = 3.dp
    Box(modifier.fillMaxWidth()) {
        Box(Modifier.matchParentSize().padding(top = lip).background(borderColor, shape))
        if (onClick != null) {
            Surface(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().padding(bottom = lip),
                color = containerColor,
                contentColor = contentColor,
                shape = shape,
                border = border
            ) {
                Column(
                    modifier = Modifier.padding(contentPadding),
                    verticalArrangement = Arrangement.spacedBy(LingoTokens.spacing.sm),
                    content = content
                )
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(bottom = lip),
                color = containerColor,
                contentColor = contentColor,
                shape = shape,
                border = border
            ) {
                Column(
                    modifier = Modifier.padding(contentPadding),
                    verticalArrangement = Arrangement.spacedBy(LingoTokens.spacing.sm),
                    content = content
                )
            }
        }
    }
}

/**
 * Section header with explicit TalkBack heading semantics, optional eyebrow and trailing slot.
 */
@Composable
fun LingoSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LingoTokens.spacing.md),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (!eyebrow.isNullOrBlank()) {
                Text(
                    text = eyebrow.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * Accessible status pill that pairs text with an optional leading icon (never color-only).
 */
@Composable
fun LingoBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: LingoTone = LingoTone.Neutral,
    icon: ImageVector? = null,
    contentDescription: String? = null
) {
    val (bg, fg) = toneColors(tone)
    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {
            if (!contentDescription.isNullOrBlank()) {
                this.contentDescription = contentDescription
            }
        },
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(LingoTokens.radius.pill)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = fg
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LingoStatusBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: LingoTone = LingoTone.Neutral,
    icon: ImageVector? = null,
    contentDescription: String? = null
) = LingoBadge(
    text = text,
    modifier = modifier,
    tone = tone,
    icon = icon,
    contentDescription = contentDescription
)

/**
 * Feedback surface with polite TalkBack live-region announcements and icon + label clarity.
 */
@Composable
fun LingoFeedbackBanner(
    message: String,
    modifier: Modifier = Modifier,
    tone: LingoTone = LingoTone.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val (bg, fg) = toneColors(tone)
    val icon = when (tone) {
        LingoTone.Success -> Icons.Default.CheckCircle
        LingoTone.Warning, LingoTone.Error -> Icons.Default.Warning
        else -> Icons.Default.Info
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(LingoTokens.radius.sm)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = fg
            )
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = fg
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                TextButton(
                    onClick = onAction,
                    modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget),
                    colors = ButtonDefaults.textButtonColors(contentColor = fg)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun LingoFeedbackSurface(
    message: String,
    modifier: Modifier = Modifier,
    tone: LingoTone = LingoTone.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) = LingoFeedbackBanner(
    message = message,
    modifier = modifier,
    tone = tone,
    actionLabel = actionLabel,
    onAction = onAction
)

/**
 * Metric row designed to prevent horizontal text collisions even under large font scaling.
 */
@Composable
fun LingoMetricRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    badgeText: String? = null,
    badgeTone: LingoTone = LingoTone.Neutral
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!supporting.isNullOrBlank()) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!badgeText.isNullOrBlank()) {
                LingoBadge(text = badgeText, tone = badgeTone)
            }
        }
    }
}

/**
 * Compact multi-column metric strip with equal weighted cells and generous gap spacing.
 */
@Composable
fun LingoMetricStrip(
    items: List<Pair<String, String>>,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.forEach { (label, value) ->
            Surface(
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(LingoTokens.radius.sm),
                border = BorderStroke(2.dp, LingoTokens.colors.notebookBorder)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/**
 * Accessible `-` / `+` quantity stepper with >= 48dp touch targets and optional tap-to-edit center value.
 */
@Composable
fun LingoStepper(
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    decrementDescription: String,
    incrementDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    decrementLabel: String = "−",
    incrementLabel: String = "+",
    onValueClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedButton(
            onClick = onDecrement,
            enabled = enabled,
            modifier = Modifier
                .sizeIn(minWidth = LingoTokens.minTouchTarget, minHeight = LingoTokens.minTouchTarget)
                .semantics { contentDescription = decrementDescription },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            shape = RoundedCornerShape(LingoTokens.radius.sm)
        ) {
            Text(decrementLabel, style = MaterialTheme.typography.labelLarge)
        }
        Surface(
            modifier = Modifier
                .weight(1f, fill = false)
                .defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                .then(
                    if (enabled && onValueClick != null) {
                        Modifier.clickable(
                            onClickLabel = "Editar valor manualmente",
                            onClick = onValueClick
                        )
                    } else Modifier
                ),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(LingoTokens.radius.sm),
            border = BorderStroke(2.dp, LingoTokens.colors.notebookBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        OutlinedButton(
            onClick = onIncrement,
            enabled = enabled,
            modifier = Modifier
                .sizeIn(minWidth = LingoTokens.minTouchTarget, minHeight = LingoTokens.minTouchTarget)
                .semantics { contentDescription = incrementDescription },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            shape = RoundedCornerShape(LingoTokens.radius.sm)
        ) {
            Text(incrementLabel, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun LingoEmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    LingoCard(
        modifier = modifier,
        containerColor = LingoTokens.colors.surfaceMuted
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                LingoPuppy(PuppyPose.SLEEP, Modifier.size(56.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.width(2.dp))
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
            ) {
                Text(actionLabel)
            }
        }
    }
}
