package br.app.lingo.feature.radio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.app.lingo.domain.radio.RadioShow

/**
 * Original lightweight vector cover art for each Lingo Radio show.
 * Zero external image assets or network dependencies.
 */
@Composable
fun RadioShowCover(
    show: RadioShow,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp
) {
    val (topColor, bottomColor, accentColor) = when (show) {
        RadioShow.MORNING_WITH_LINGO -> Triple(Color(0xFFFFB74D), Color(0xFFF57C00), Color(0xFFFFF8E1))
        RadioShow.LINGO_NEWS -> Triple(Color(0xFF1E88E5), Color(0xFF0D47A1), Color(0xFFE3F2FD))
        RadioShow.AROUND_THE_WORLD -> Triple(Color(0xFF26A69A), Color(0xFF00695C), Color(0xFFE0F2F1))
        RadioShow.CAMPUS_LIFE -> Triple(Color(0xFF7E57C2), Color(0xFF4527A0), Color(0xFFEDE7F6))
        RadioShow.EVERYDAY_ENGLISH -> Triple(Color(0xFF58CC02), Color(0xFF2E7D32), Color(0xFFF1F8E9))
        RadioShow.HISTORIAS_DE_LINGO -> Triple(Color(0xFFEF5350), Color(0xFFC62828), Color(0xFFFFEBEE))
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height

            // Subtle radio wave rings in background
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = w * 0.44f,
                center = Offset(w * 0.85f, h * 0.18f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.09f),
                radius = w * 0.30f,
                center = Offset(w * 0.14f, h * 0.86f)
            )

            when (show) {
                RadioShow.MORNING_WITH_LINGO -> {
                    // Rising sun + steaming coffee cup
                    drawCircle(accentColor, radius = w * 0.17f, center = Offset(w * 0.32f, h * 0.30f))
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(w * 0.28f, h * 0.50f),
                        size = Size(w * 0.44f, h * 0.32f),
                        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
                    )
                    drawArc(
                        color = accentColor,
                        startAngle = -60f,
                        sweepAngle = 150f,
                        useCenter = false,
                        topLeft = Offset(w * 0.65f, h * 0.55f),
                        size = Size(w * 0.16f, h * 0.18f),
                        style = Stroke(width = w * 0.05f, cap = StrokeCap.Round)
                    )
                }
                RadioShow.LINGO_NEWS -> {
                    // Studio microphone + broadcast bars
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(w * 0.38f, h * 0.20f),
                        size = Size(w * 0.24f, h * 0.38f),
                        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
                    )
                    drawLine(
                        color = accentColor,
                        start = Offset(w * 0.50f, h * 0.58f),
                        end = Offset(w * 0.50f, h * 0.78f),
                        strokeWidth = w * 0.06f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = accentColor,
                        start = Offset(w * 0.34f, h * 0.78f),
                        end = Offset(w * 0.66f, h * 0.78f),
                        strokeWidth = w * 0.06f,
                        cap = StrokeCap.Round
                    )
                    // Sound waves
                    drawArc(
                        color = accentColor.copy(alpha = 0.75f),
                        startAngle = -35f,
                        sweepAngle = 70f,
                        useCenter = false,
                        topLeft = Offset(w * 0.55f, h * 0.24f),
                        size = Size(w * 0.26f, h * 0.28f),
                        style = Stroke(width = w * 0.045f, cap = StrokeCap.Round)
                    )
                }
                RadioShow.AROUND_THE_WORLD -> {
                    // Stylized globe with meridians
                    val r = w * 0.30f
                    val center = Offset(w * 0.50f, h * 0.50f)
                    drawCircle(accentColor.copy(alpha = 0.25f), radius = r, center = center)
                    drawCircle(accentColor, radius = r, center = center, style = Stroke(width = w * 0.055f))
                    drawLine(accentColor, Offset(w * 0.20f, h * 0.50f), Offset(w * 0.80f, h * 0.50f), w * 0.045f)
                    drawOval(
                        color = accentColor,
                        topLeft = Offset(w * 0.36f, h * 0.20f),
                        size = Size(w * 0.28f, h * 0.60f),
                        style = Stroke(width = w * 0.045f)
                    )
                }
                RadioShow.CAMPUS_LIFE -> {
                    // Open book + graduation tassel star
                    val leftPage = Path().apply {
                        moveTo(w * 0.20f, h * 0.36f)
                        lineTo(w * 0.48f, h * 0.42f)
                        lineTo(w * 0.48f, h * 0.76f)
                        lineTo(w * 0.20f, h * 0.70f)
                        close()
                    }
                    val rightPage = Path().apply {
                        moveTo(w * 0.80f, h * 0.36f)
                        lineTo(w * 0.52f, h * 0.42f)
                        lineTo(w * 0.52f, h * 0.76f)
                        lineTo(w * 0.80f, h * 0.70f)
                        close()
                    }
                    drawPath(leftPage, accentColor)
                    drawPath(rightPage, accentColor.copy(alpha = 0.85f))
                    drawCircle(Color(0xFFFFD54F), radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.25f))
                }
                RadioShow.EVERYDAY_ENGLISH -> {
                    // Two friendly speech bubbles
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(w * 0.18f, h * 0.24f),
                        size = Size(w * 0.46f, h * 0.30f),
                        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                    )
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.82f),
                        topLeft = Offset(w * 0.36f, h * 0.48f),
                        size = Size(w * 0.46f, h * 0.28f),
                        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                    )
                }
                RadioShow.HISTORIAS_DE_LINGO -> {
                    // Headphones + warm wave
                    drawArc(
                        color = accentColor,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(w * 0.22f, h * 0.24f),
                        size = Size(w * 0.56f, h * 0.52f),
                        style = Stroke(width = w * 0.07f, cap = StrokeCap.Round)
                    )
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(w * 0.18f, h * 0.48f),
                        size = Size(w * 0.14f, h * 0.28f),
                        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
                    )
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(w * 0.68f, h * 0.48f),
                        size = Size(w * 0.14f, h * 0.28f),
                        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
                    )
                }
            }
        }
    }
}
