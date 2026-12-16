package br.app.lingo.core

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Darker edge drawn under every pressable surface. */
fun lipOf(fill: Color): Color = lerp(fill, Color.Black, 0.24f)

/** True when the person turned animations off in the Android accessibility settings. */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Chunky 3D button: a coloured face sitting on a darker lip. Pressing pushes the face down
 * onto the lip; the touch area never moves.
 */
@Composable
fun LingoAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    containerColor: Color = LingoTokens.colors.action,
    contentColor: Color = LingoTokens.colors.onAction,
    uppercase: Boolean = true,
    compact: Boolean = false
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val reduced = rememberReducedMotion()
    val depth = if (compact) 3.dp else LingoTokens.controlDepth
    val travel = if (reduced) 0.dp else animateDpAsState(
        if (pressed && enabled) depth else 0.dp, tween(70), label = "button travel"
    ).value
    val shape = RoundedCornerShape(if (compact) LingoTokens.radius.sm else LingoTokens.radius.md)
    val horizontal = if (compact) 20.dp else 18.dp
    val vertical = if (compact) 6.dp else 12.dp
    val fill = if (enabled) containerColor else MaterialTheme.colorScheme.surfaceContainerHigh
    val ink = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .heightIn(min = if (compact) LingoTokens.minTouchTarget else 50.dp + depth)
            .clip(shape)
            .semantics { contentDescription = text }
            .clickable(
                interactionSource = interactions,
                indication = if (reduced) null else ripple(color = ink),
                enabled = enabled, role = Role.Button, onClick = onClick
            )
            .then(if (compact) Modifier.padding(vertical = 5.dp) else Modifier)
            .background(if (enabled) lipOf(fill) else lerp(fill, Color.Black, 0.06f), shape),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.matchParentSize().padding(bottom = depth)
                .offset { IntOffset(0, travel.roundToPx()) }
                .background(fill, shape)
        )
        Row(
            modifier = Modifier.padding(start = horizontal, end = horizontal, top = vertical, bottom = vertical + depth)
                .offset { IntOffset(0, travel.roundToPx()) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = ink)
            Text(
                if (uppercase) text.uppercase() else text,
                color = ink,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = if (uppercase) 0.8.sp else 0.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** White 3D button with a grey rim: the quiet sibling of [LingoAction]. */
@Composable
fun LingoSecondaryAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    contentColor: Color = LingoTokens.colors.info
) {
    LingoTile(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        role = Role.Button,
        contentDescription = text
    ) {
        Row(
            Modifier.align(Alignment.Center).padding(horizontal = 18.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val ink = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant
            if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = ink)
            Text(
                text.uppercase(),
                color = ink,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

enum class TileState { Idle, Selected, Correct, Wrong, Disabled }

/**
 * The tactile surface of the app: 2 dp rim plus a 4 dp lip below. Used by answer options,
 * word bank chips, match pairs and shortcut tiles.
 */
@Composable
fun LingoTile(
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    state: TileState = TileState.Idle,
    enabled: Boolean = true,
    role: Role = Role.Button,
    shape: Shape = RoundedCornerShape(LingoTokens.radius.md),
    contentDescription: String? = null,
    fill: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LingoTokens.colors
    val scheme = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val depth = 4.dp
    val active = enabled && onClick != null && state != TileState.Disabled
    val reduced = rememberReducedMotion()
    val travel = if (reduced) 0.dp else animateDpAsState(
        if (pressed && active) depth - 1.dp else 0.dp, tween(70), label = "tile travel"
    ).value
    val (rimTarget, faceTarget) = when (state) {
        TileState.Selected -> tokens.sky to tokens.skyContainer
        TileState.Correct -> tokens.grass to tokens.correctSheet
        TileState.Wrong -> tokens.coral to tokens.wrongSheet
        TileState.Disabled -> tokens.tileBorder to scheme.surface
        TileState.Idle -> tokens.tileBorder to (fill ?: scheme.surface)
    }
    val rim = if (reduced) rimTarget else animateColorAsState(rimTarget, tween(140), label = "tile rim").value
    val face = if (reduced) faceTarget else animateColorAsState(faceTarget, tween(140), label = "tile face").value
    val lip = if (state == TileState.Idle || state == TileState.Disabled) rim else lipOf(rim)
    Box(
        modifier
            .clip(shape)
            .then(
                if (onClick != null) Modifier.clickable(
                    interactionSource = interactions,
                    indication = if (reduced) null else ripple(color = rim),
                    enabled = active,
                    role = role,
                    onClick = onClick
                ) else Modifier
            )
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier),
        propagateMinConstraints = true
    ) {
        Box(Modifier.matchParentSize().padding(top = depth).background(lip, shape))
        Box(
            Modifier
                .padding(bottom = depth)
                .offset { IntOffset(0, travel.roundToPx()) }
                .background(face, shape)
                .border(BorderStroke(2.dp, rim), shape)
                .heightIn(min = 44.dp),
            content = content
        )
    }
}

/**
 * Thick rounded progress bar with a glossy highlight stripe, springing to its new value.
 */
@Composable
fun LingoProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = LingoTokens.colors.grass,
    trackColor: Color = LingoTokens.colors.track,
    height: Dp = 12.dp
) {
    val target = progress.coerceIn(0f, 1f)
    val animated = if (rememberReducedMotion()) target else animateFloatAsState(
        target,
        spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "progress"
    ).value
    Canvas(
        modifier
            .height(height)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(target, 0f..1f) }
    ) {
        val radius = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(trackColor, cornerRadius = radius)
        val width = (size.width * animated.coerceIn(0f, 1f))
        if (width > 0f) {
            val w = width.coerceAtLeast(size.height)
            drawRoundRect(color, size = Size(w, size.height), cornerRadius = radius)
            val stripeH = size.height * 0.26f
            val inset = size.height * 0.4f
            if (w > inset * 2 + stripeH) {
                drawRoundRect(
                    Color.White.copy(alpha = 0.32f),
                    topLeft = Offset(inset, size.height * 0.2f),
                    size = Size(w - inset * 2, stripeH),
                    cornerRadius = CornerRadius(stripeH / 2, stripeH / 2)
                )
            }
        }
    }
}

/** Ring that fills toward the daily XP goal. */
@Composable
fun LingoGoalRing(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = LingoTokens.colors.gold,
    trackColor: Color = LingoTokens.colors.track,
    stroke: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val target = progress.coerceIn(0f, 1f)
    val animated = if (rememberReducedMotion()) target else animateFloatAsState(
        target,
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessVeryLow),
        label = "goal ring"
    ).value
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val w = stroke.toPx()
            val inset = w / 2
            val arcSize = Size(size.width - w, size.height - w)
            drawArc(trackColor, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
            if (animated > 0f) {
                drawArc(color, -90f, 360f * animated, false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

/** Streak flame drawn on a 24-unit grid. */
@Composable
fun FlameIcon(modifier: Modifier = Modifier, active: Boolean = true) {
    val tokens = LingoTokens.colors
    val outer = if (active) tokens.flame else tokens.flameInactive
    val inner = if (active) tokens.gold else lerp(tokens.flameInactive, Color.White, 0.35f)
    Canvas(modifier) {
        scale(size.width / 24f, size.height / 24f, Offset.Zero) {
            drawPath(Path().apply {
                moveTo(12f, 1.5f)
                cubicTo(13.2f, 5.6f, 19.5f, 8.6f, 19.5f, 14.6f)
                cubicTo(19.5f, 19f, 16.2f, 22.5f, 12f, 22.5f)
                cubicTo(7.8f, 22.5f, 4.5f, 19f, 4.5f, 14.6f)
                cubicTo(4.5f, 11.6f, 6f, 9.4f, 7.6f, 8f)
                cubicTo(7.7f, 10f, 8.5f, 11.4f, 9.6f, 12f)
                cubicTo(9.4f, 8.2f, 10.4f, 4.6f, 12f, 1.5f)
                close()
            }, outer)
            drawPath(Path().apply {
                moveTo(12f, 11f)
                cubicTo(13.4f, 13.2f, 15.6f, 14.6f, 15.6f, 17.4f)
                cubicTo(15.6f, 19.4f, 14f, 20.8f, 12f, 20.8f)
                cubicTo(10f, 20.8f, 8.4f, 19.4f, 8.4f, 17.4f)
                cubicTo(8.4f, 15f, 10.6f, 13.6f, 12f, 11f)
                close()
            }, inner)
        }
    }
}

/** XP bolt drawn on a 24-unit grid. */
@Composable
fun BoltIcon(modifier: Modifier = Modifier, color: Color = LingoTokens.colors.gold) {
    Canvas(modifier) {
        scale(size.width / 24f, size.height / 24f, Offset.Zero) {
            drawPath(Path().apply {
                moveTo(13.8f, 1.8f)
                lineTo(4.6f, 13.4f)
                lineTo(10.8f, 13.4f)
                lineTo(9.6f, 22.2f)
                lineTo(19.4f, 9.8f)
                lineTo(13f, 9.8f)
                close()
            }, color)
            drawPath(Path().apply {
                moveTo(13.8f, 1.8f)
                lineTo(4.6f, 13.4f)
                lineTo(10.8f, 13.4f)
                lineTo(9.6f, 22.2f)
                lineTo(19.4f, 9.8f)
                lineTo(13f, 9.8f)
                close()
            }, lipOf(color), style = Stroke(1.2f))
        }
    }
}

/** Label slot used by top stat pills: icon + bold number. */
@Composable
fun StatPill(
    icon: @Composable () -> Unit,
    value: String,
    color: Color,
    description: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier
            .clip(RoundedCornerShape(LingoTokens.radius.sm))
            .then(if (onClick != null) Modifier.heightIn(min = 48.dp).clickable(onClick = onClick, role = Role.Button) else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(PaddingValues(horizontal = 6.dp, vertical = 6.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        icon()
        Text(value, color = color, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
    }
}
