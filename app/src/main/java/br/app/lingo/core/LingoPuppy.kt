package br.app.lingo.core

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class PuppyPose {
    HAPPY, CELEBRATE, ENCOURAGE, STUDY, POINT, REVIEW, OOPS, PROUD, SLEEP, WAVE
}

/** Decorative illustration. The surrounding screen supplies the status or action text. */
@Composable
fun LingoPuppy(pose: PuppyPose, modifier: Modifier = Modifier, animate: Boolean = true) {
    val movement = if (animate) when (pose) {
        PuppyPose.HAPPY, PuppyPose.CELEBRATE, PuppyPose.WAVE, PuppyPose.PROUD ->
            remember { Animatable(1f) }
        else -> null
    } else null
    if (movement != null) {
        LaunchedEffect(pose) {
            movement.snapTo(0f)
            movement.animateTo(1f, tween(640, easing = LinearEasing))
        }
    }

    Canvas(modifier.defaultMinSize(minWidth = 96.dp, minHeight = 96.dp)) {
        val ratio = size.minDimension / IllustrationSize
        val left = (size.width - IllustrationSize * ratio) / 2f
        val top = (size.height - IllustrationSize * ratio) / 2f
        val progress = movement?.value ?: 1f
        val arc = sin(PI * progress).toFloat()
        val sway = sin(4 * PI * progress).toFloat() * arc
        val compact = size.minDimension < 64.dp.toPx()

        translate(left, top) {
            scale(ratio, ratio, pivot = Offset.Zero) {
                val leap = if (pose == PuppyPose.CELEBRATE) arc else 0f
                fillOval(Shadow.copy(alpha = 0.18f - 0.08f * leap), 25f, 135f, 109f, 13f)
                translate(top = -12f * leap) {
                    drawPuppy(pose, progress, arc, sway, compact)
                }
            }
        }
    }
}

private const val IllustrationSize = 160f
private val Outline = Color(0xFF492B2C)
private val Ear = Color(0xFF96533A)
private val EarShade = Color(0xFFC37A57)
private val Coat = Color(0xFFE8A561)
private val CoatLight = Color(0xFFF2BC7C)
private val CoatShade = Color(0xFFCD824B)
private val Cream = Color(0xFFFFEBCF)
private val CreamShade = Color(0xFFF6C495)
private val Blush = Color(0xFFE28D70)
private val Plum = Color(0xFF6D3F76)
private val Lilac = Color(0xFFD7A6E7)
private val Gold = Color(0xFFFFD883)
private val Teal = Color(0xFF2F7976)
private val LightTeal = Color(0xFF9ED9CA)
private val Shadow = Color(0xFF63465A)
private val HeadCoat = Brush.linearGradient(
    colors = listOf(CoatLight, Coat, CoatShade),
    start = Offset(39f, 24f),
    end = Offset(121f, 107f)
)

private fun DrawScope.drawPuppy(
    pose: PuppyPose,
    progress: Float,
    arc: Float,
    sway: Float,
    compact: Boolean
) {
    rotate(sway * 16f, pivot = Offset(52f, 129f)) {
        filled(Tail, CoatShade)
        drawPath(TailTip, CreamShade)
    }
    filled(Body, Coat)
    drawPath(Chest, Cream)
    filled(BackPaw, CoatShade)
    filled(LeftPaw, Cream)
    filled(RightPaw, Cream)
    if (!compact) {
        drawPath(LeftToes, CreamShade, style = Stroke(2f, cap = StrokeCap.Round))
        drawPath(RightToes, CreamShade, style = Stroke(2f, cap = StrokeCap.Round))
    }

    when (pose) {
        PuppyPose.CELEBRATE -> {
            rotate(-11f * arc, pivot = Offset(111f, 112f)) { drawCheerPaw() }
            scale(-1f, 1f, pivot = Offset(80f, 100f)) {
                rotate(-7f * arc, pivot = Offset(111f, 112f)) { drawCheerPaw() }
            }
        }
        PuppyPose.WAVE, PuppyPose.ENCOURAGE -> rotate(-18f * sway, pivot = Offset(113f, 113f)) {
            filled(WavePaw, Cream)
            fillOval(Blush, 130f, 87f, 10f, 9f)
            drawCircle(Blush, 1.7f, Offset(134f, 84f))
            drawCircle(Blush, 1.7f, Offset(139f, 85f))
        }
        PuppyPose.POINT -> filled(PointPaw, Cream)
        else -> Unit
    }

    filled(Bandana, Plum)
    drawPath(BandanaFold, Lilac, style = Stroke(2f, cap = StrokeCap.Round))
    val headTilt = when (pose) {
        PuppyPose.SLEEP -> -9f
        PuppyPose.OOPS -> 6f
        PuppyPose.REVIEW -> -4f
        PuppyPose.CELEBRATE -> -3f - 5f * arc
        PuppyPose.PROUD -> -3f + 8f * arc
        else -> 0f
    }
    val blink = if (pose == PuppyPose.HAPPY) {
        (1f - abs(progress - 0.51f) / 0.09f).coerceIn(0f, 1f)
    } else {
        0f
    }
    rotate(headTilt, pivot = Offset(80f, 87f)) { drawHead(pose, blink, compact) }

    when (pose) {
        PuppyPose.STUDY -> drawBook()
        PuppyPose.REVIEW -> drawMagnifier()
        PuppyPose.PROUD -> drawMedal()
        PuppyPose.SLEEP -> {
            filled(Moon, Gold, width = 1.8f)
            rotate(18f, pivot = Offset(137f, 24f)) { drawPath(TinySpark, Gold) }
        }
        PuppyPose.CELEBRATE -> {
            translate(left = -4f * arc, top = -2f * arc) { drawPath(LeftSpark, Gold) }
            translate(left = 3f * arc, top = 6f * arc) { drawPath(RightSpark, Lilac) }
            if (!compact) {
                drawCircle(LightTeal, 2.8f, Offset(15f, 66f))
                drawCircle(Gold, 2.8f, Offset(146f, 63f))
            }
        }
        PuppyPose.ENCOURAGE -> drawPath(RightSpark, Gold)
        PuppyPose.WAVE -> drawPath(WaveMarks, Lilac, style = Stroke(3f, cap = StrokeCap.Round))
        else -> Unit
    }
}

private fun DrawScope.drawCheerPaw() {
    filled(CheerPaw, Cream)
    fillOval(Blush, 136f, 82f, 8f, 7f)
}

private fun DrawScope.drawHead(pose: PuppyPose, blink: Float, compact: Boolean) {
    drawPath(Head, HeadCoat)
    drawPath(Patch, EarShade)
    drawPath(Blaze, Cream)
    drawPath(Cheek, CreamShade)
    ink(Head, 2.8f)
    filled(LeftEar, Ear)
    drawPath(LeftEarLight, EarShade)
    filled(RightEar, Ear)
    drawPath(RightEarLight, EarShade)
    fillOval(Blush.copy(alpha = 0.8f), 44f, 77f, 13f, 6f)
    fillOval(Blush.copy(alpha = 0.8f), 105f, 77f, 12f, 6f)
    if (!compact) {
        drawPath(MuzzleDots, EarShade, style = Stroke(2f, cap = StrokeCap.Round))
    }

    when (pose) {
        PuppyPose.SLEEP -> ink(SleepEyes, 2.8f)
        PuppyPose.CELEBRATE -> ink(CheerEyes, 3f)
        PuppyPose.ENCOURAGE -> {
            ink(Wink, 3.4f)
            eye(99f, 67f)
        }
        PuppyPose.STUDY, PuppyPose.REVIEW -> {
            eye(61f, 68f, lookDown = true)
            eye(99f, 68f, lookDown = true)
        }
        PuppyPose.HAPPY -> {
            eye(61f, 67f, blink = blink)
            eye(99f, 67f, blink = blink)
        }
        else -> {
            eye(61f, 67f)
            eye(99f, 67f)
        }
    }
    if (pose == PuppyPose.OOPS) ink(WorriedBrows, 2.4f)
    drawPath(Nose, Outline)
    fillOval(EarShade, 76f, 75.5f, 7f, 2.5f)
    when (pose) {
        PuppyPose.OOPS -> ink(ThoughtfulMouth, 2.6f)
        PuppyPose.SLEEP -> ink(RestMouth, 2.4f)
        PuppyPose.CELEBRATE, PuppyPose.HAPPY, PuppyPose.WAVE -> {
            drawPath(OpenMouth, Outline)
            fillOval(Blush, 76.5f, 92f, 10f, 3.5f)
        }
        else -> ink(Smile, 2.4f)
    }
}

private fun DrawScope.eye(x: Float, y: Float, lookDown: Boolean = false, blink: Float = 0f) {
    val height = 13f - 10.6f * blink
    fillOval(Outline, x - 4.9f, y - height / 2, 9.8f, height)
    if (blink < 0.35f) {
        drawCircle(Cream, 1.75f, Offset(x + 1.45f, y + if (lookDown) 1.2f else -2.6f))
    }
}

private fun DrawScope.drawBook() {
    filled(Book, Plum)
    drawPath(BookPages, Lilac)
    drawPath(BookSpine, Plum, style = Stroke(2f, cap = StrokeCap.Round))
    drawPath(BookLines, Plum, style = Stroke(1.5f, cap = StrokeCap.Round))
    fillOval(Cream, 54f, 132f, 12f, 9f)
    fillOval(Cream, 95f, 132f, 12f, 9f)
}

private fun DrawScope.drawMagnifier() {
    filled(MagnifierHandle, Teal, width = 2f)
    drawCircle(Outline, 13f, Offset(110f, 107f))
    drawCircle(LightTeal, 10.5f, Offset(110f, 107f))
    drawPath(LensGlint, Cream, style = Stroke(2.4f, cap = StrokeCap.Round))
    fillOval(Cream, 114f, 120f, 12f, 8f)
}

private fun DrawScope.drawMedal() {
    drawCircle(Outline, 10f, Offset(81f, 119f))
    drawCircle(Gold, 8f, Offset(81f, 119f))
    drawPath(MedalSpark, Ear)
}

private fun DrawScope.fillOval(color: Color, x: Float, y: Float, width: Float, height: Float) {
    drawOval(color, topLeft = Offset(x, y), size = Size(width, height))
}

private fun DrawScope.filled(path: Path, color: Color, width: Float = 2.6f) {
    drawPath(path, color)
    ink(path, width)
}

private fun DrawScope.ink(path: Path, width: Float) {
    drawPath(path, Outline, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun path(data: String): Path = PathParser().parsePathString(data).toPath()

private val Tail = path("M55 123 C41 124 28 119 25 108 C24 103 19 104 18 110 C15 128 34 140 54 135 Z")
private val TailTip = path("M22 106 C24 106 24 112 28 116 C25 118 22 119 19 118 C18 113 19 107 22 106 Z")
private val Body = path("M57 96 C66 90 96 91 106 101 C116 111 118 125 111 135 C103 146 57 148 48 134 C41 122 46 105 57 96 Z")
private val Chest = path("M64 105 C68 109 74 108 79 112 C85 108 91 107 96 105 C104 113 103 129 96 138 C89 144 70 144 62 136 C55 128 57 113 64 105 Z")
private val BackPaw = path("M108 123 C117 121 127 126 129 132 C131 140 121 142 110 140 L103 136 Z")
private val LeftPaw = path("M54 125 C62 121 71 125 73 132 C77 142 68 144 57 143 C50 143 43 141 44 135 C45 130 49 126 54 125 Z")
private val RightPaw = path("M100 125 C108 122 117 127 119 134 C123 142 113 144 104 144 C95 144 88 142 90 135 C91 130 95 127 100 125 Z")
private val LeftToes = path("M52 135 L52 140 M59 133 L59 141")
private val RightToes = path("M104 134 L104 141 M111 134 L112 140")
private val CheerPaw = path("M104 113 C115 107 126 94 130 84 C132 78 136 75 141 76 C148 77 152 83 149 89 C143 103 127 115 112 121 Z")
private val WavePaw = path("M105 120 C115 112 124 102 125 92 C125 83 130 78 137 78 C144 78 148 85 145 93 C141 107 129 120 115 124 Z")
private val PointPaw = path("M104 110 C113 104 123 100 136 99 C143 98 149 98 149 104 C149 111 135 111 128 113 C125 118 116 122 108 121 Z")

private val Bandana = path("M48 96 C71 106 93 108 110 96 L112 104 C104 115 92 118 79 126 C72 122 68 119 65 115 C58 114 52 110 48 105 Z")
private val BandanaFold = path("M58 108 C71 115 89 115 101 107")
private val Head = path("M37 47 C46 27 69 20 90 22 C109 23 124 32 130 51 C136 70 128 92 113 103 C100 112 76 114 56 108 C36 101 26 87 27 71 C27 61 30 54 37 47 Z")
private val Patch = path("M89 23 C108 22 125 36 130 53 C132 64 127 79 116 82 C103 86 93 80 89 68 C84 56 85 50 79 46 C73 40 79 29 89 23 Z")
private val Blaze = path("M71 24 C83 21 93 23 98 24 C84 30 77 37 81 47 C84 55 89 58 90 63 C93 70 96 72 106 76 C117 81 117 92 108 101 C98 111 72 113 56 104 C43 98 39 88 48 80 C55 74 67 73 70 64 C73 56 65 49 66 40 C66 34 67 29 71 24 Z")
private val Cheek = path("M47 92 C56 103 68 105 85 105 C99 105 108 100 114 94 C108 105 95 110 79 109 C63 109 53 104 47 92 Z")
private val LeftEar = path("M49 32 C38 26 28 30 24 41 C21 47 22 57 17 64 C14 71 15 82 22 87 C30 92 38 87 40 80 C43 71 39 60 44 50 C47 44 50 38 49 32 Z")
private val LeftEarLight = path("M42 34 C33 32 29 37 28 45 C27 54 27 59 23 65 C21 70 21 77 25 80 C30 82 33 77 33 71 C35 56 34 48 42 34 Z")
private val RightEar = path("M109 28 C116 19 128 22 133 31 C136 37 136 43 142 49 C148 55 148 66 141 70 C135 73 128 70 125 62 C123 55 123 50 118 44 C113 38 109 34 109 28 Z")
private val RightEarLight = path("M118 28 C126 24 129 32 130 37 C132 46 137 51 141 56 C144 62 140 65 136 63 C131 60 131 50 125 42 C122 37 119 35 118 28 Z")

private val Nose = path("M73 75 C77 72 85 72 89 75 C92 78 87 85 81 85 C75 85 70 79 73 75 Z")
private val Smile = path("M81 84 L81 89 M67 89 C68 96 76 96 81 89 C86 96 94 95 96 89")
private val OpenMouth = path("M68 86 C75 89 79 88 81 84 C85 89 90 89 95 86 C93 94 87 99 81 98 C74 98 70 93 68 86 Z")
private val ThoughtfulMouth = path("M81 84 L81 89 M74 94 C79 91 85 93 91 91")
private val RestMouth = path("M80 90 C83 87 88 88 89 92 C86 95 82 94 80 90 Z")
private val SleepEyes = path("M55 67 C58 73 65 73 68 67 M93 67 C96 73 103 73 106 67")
private val CheerEyes = path("M54 68 C57 59 64 59 69 68 M92 68 C95 59 102 59 107 68")
private val Wink = path("M55 66 C58 71 65 72 68 66")
private val WorriedBrows = path("M54 59 C57 58 61 55 64 53 M95 52 C99 52 103 53 106 56")
private val MuzzleDots = path("M62 86 L62.5 86 M57 89 L57.5 89 M97 86 L97.5 86 M102 89 L102.5 89")

private val Book = path("M49 115 C61 111 72 112 80 120 C90 112 103 110 113 114 L115 136 C99 134 90 137 81 143 C72 137 61 136 46 137 Z")
private val BookPages = path("M52 117 C62 114 73 116 80 123 C88 116 100 113 110 117 L111 132 C99 131 89 135 81 139 C71 135 63 132 50 133 Z")
private val BookSpine = path("M80 122 L81 138")
private val BookLines = path("M57 121 C62 120 68 122 72 124 M57 126 C62 125 68 127 72 129 M89 124 C94 121 100 120 105 121 M89 129 C96 126 101 125 105 126")
private val MagnifierHandle = path("M116 114 C117 112 120 112 122 114 L131 126 C133 129 130 132 127 131 L117 119 C116 118 115 116 116 114 Z")
private val LensGlint = path("M104 107 C104 104 106 102 110 101")
private val MedalSpark = path("M81 113 L83 117 L87 119 L83 121 L81 125 L79 121 L75 119 L79 117 Z")
private val Moon = path("M124 10 C117 15 121 26 130 27 C126 32 119 32 114 28 C108 23 111 12 118 10 C120 9 122 9 124 10 Z")
private val TinySpark = path("M137 19 L139 22 L142 24 L139 26 L137 29 L135 26 L132 24 L135 22 Z")
private val LeftSpark = path("M23 18 L26 25 L33 28 L26 31 L23 38 L20 31 L13 28 L20 25 Z")
private val RightSpark = path("M134 7 L137 14 L144 17 L137 20 L134 27 L131 20 L124 17 L131 14 Z")
private val WaveMarks = path("M142 83 L147 77 M145 91 L153 89")
