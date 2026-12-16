package br.app.lingo.core

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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

enum class PuppyPose {
    HAPPY, CELEBRATE, ENCOURAGE, STUDY, POINT, REVIEW, OOPS, PROUD, SLEEP, WAVE
}

enum class PuppyAccessory(val title: String) {
    ORIGINAL("Lenço clássico"), SCARF("Lenço de coral"), GLASSES("Óculos de leitura"),
    CAP("Boné do céu"), MEDAL("Medalha de ouro"), BACKPACK("Mochila de viagem"), CROWN("Coroa de estrelas")
}

internal val LocalPuppyStyle = compositionLocalOf { PuppyAccessory.ORIGINAL }

/** Decorative illustration. The surrounding screen supplies the status or action text. */
@Composable
fun LingoPuppy(pose: PuppyPose, modifier: Modifier = Modifier, accessory: PuppyAccessory = LocalPuppyStyle.current) {
    val movement = if (rememberReducedMotion()) null else when (pose) {
        PuppyPose.CELEBRATE, PuppyPose.WAVE -> remember { Animatable(0f) }
        else -> null
    }
    if (movement != null) {
        LaunchedEffect(pose) {
            movement.snapTo(0f)
            movement.animateTo(1f, tween(220))
            movement.animateTo(0f, tween(320))
        }
    }

    Canvas(modifier.defaultMinSize(minWidth = 96.dp, minHeight = 96.dp)) {
        val ratio = size.minDimension / IllustrationSize
        val left = (size.width - IllustrationSize * ratio) / 2f
        val top = (size.height - IllustrationSize * ratio) / 2f
        val progress = movement?.value ?: 0f

        translate(left, top) {
            scale(ratio, ratio, pivot = Offset.Zero) {
                fillOval(Shadow, 25f, 135f, 109f, 13f)
                val lift = if (pose == PuppyPose.CELEBRATE) -7f * progress else 0f
                translate(top = lift) { drawPuppy(pose, progress, accessory) }
            }
        }
    }
}

private const val IllustrationSize = 160f
private val Outline = Color(0xFF492B2C)
private val Ear = Color(0xFF96533A)
private val EarShade = Color(0xFFC37A57)
private val Coat = Color(0xFFE8A561)
private val CoatShade = Color(0xFFCD824B)
private val Cream = Color(0xFFFFEBCF)
private val CreamShade = Color(0xFFF6C495)
private val Blush = Color(0xFFE28D70)
private val Plum = Color(0xFF6D3F76)
private val Lilac = Color(0xFFD7A6E7)
private val Gold = Color(0xFFFFD883)
private val Teal = Color(0xFF2F7976)
private val LightTeal = Color(0xFF9ED9CA)
private val Shadow = Color(0x26492B2C)

internal fun DrawScope.drawPuppy(pose: PuppyPose, movement: Float, accessory: PuppyAccessory) {
    filled(Tail, CoatShade)
    if (accessory == PuppyAccessory.BACKPACK) {
        filled(Satchel, Teal)
        filled(Pocket, LightTeal, 2f)
        drawCircle(Gold, 3f, Offset(36f, 113f))
    }
    filled(Body, Coat)
    drawPath(Chest, Cream)
    filled(BackPaw, CoatShade)
    filled(LeftPaw, Cream)
    filled(RightPaw, Cream)
    drawPath(LeftToes, CreamShade, style = Stroke(2f, cap = StrokeCap.Round))
    drawPath(RightToes, CreamShade, style = Stroke(2f, cap = StrokeCap.Round))

    when (pose) {
        PuppyPose.CELEBRATE -> {
            filled(CheerPaw, Cream)
            scale(-1f, 1f, pivot = Offset(80f, 100f)) { filled(CheerPaw, Cream) }
        }
        PuppyPose.WAVE, PuppyPose.ENCOURAGE -> rotate(-12f * movement, pivot = Offset(110f, 113f)) {
            filled(WavePaw, Cream)
            fillOval(Blush, 121f, 87f, 13f, 12f)
        }
        PuppyPose.POINT -> filled(PointPaw, Cream)
        else -> Unit
    }

    val coral = accessory == PuppyAccessory.SCARF
    if (coral) filled(ScarfKnot, Coral, 2f)
    filled(Bandana, if (coral) Coral else Plum)
    drawPath(BandanaFold, if (coral) Cream else Lilac, style = Stroke(2f, cap = StrokeCap.Round))
    if (accessory == PuppyAccessory.BACKPACK) {
        drawPath(Strap, Outline, style = Stroke(9f, cap = StrokeCap.Round))
        drawPath(Strap, LightTeal, style = Stroke(5f, cap = StrokeCap.Round))
    }
    val headTilt = when (pose) {
        PuppyPose.SLEEP -> -9f
        PuppyPose.OOPS -> 6f
        PuppyPose.REVIEW -> -4f
        else -> 0f
    }
    rotate(headTilt, pivot = Offset(80f, 87f)) {
        drawHead(pose)
        when (accessory) {
            PuppyAccessory.GLASSES -> {
                ink(GlassesBridge, 3f)
                for (x in listOf(61f, 99f)) {
                    drawCircle(Outline, 14f, Offset(x, 67f), style = Stroke(4.5f))
                    drawCircle(Teal, 14f, Offset(x, 67f), style = Stroke(2f))
                    drawLine(Color.White, Offset(x - 8f, 63f), Offset(x - 5f, 60f), 2f, StrokeCap.Round)
                }
            }
            PuppyAccessory.CAP -> {
                filled(Cap, Teal)
                drawPath(CapSeams, LightTeal, style = Stroke(2f))
                filled(Visor, LightTeal)
                drawCircle(Gold, 3f, Offset(80f, 10f))
            }
            PuppyAccessory.CROWN -> {
                filled(Crown, Gold)
                drawPath(CrownBand, EarShade, style = Stroke(2f))
                drawCircle(Plum, 4f, Offset(81f, 24f))
                drawCircle(Cream, 1.5f, Offset(80f, 23f))
            }
            else -> Unit
        }
    }
    if (accessory == PuppyAccessory.MEDAL && pose != PuppyPose.PROUD && pose != PuppyPose.STUDY) drawMedal()

    when (pose) {
        PuppyPose.STUDY -> drawBook()
        PuppyPose.REVIEW -> drawMagnifier()
        PuppyPose.PROUD -> drawMedal()
        PuppyPose.SLEEP -> {
            filled(Moon, Gold, width = 1.8f)
            rotate(18f, pivot = Offset(137f, 24f)) { drawPath(TinySpark, Gold) }
        }
        PuppyPose.CELEBRATE -> {
            drawPath(LeftSpark, Gold)
            drawPath(RightSpark, Lilac)
            drawCircle(LightTeal, 3f, Offset(15f, 66f))
            drawCircle(Gold, 3f, Offset(144f, 72f))
        }
        PuppyPose.ENCOURAGE -> drawPath(RightSpark, Gold)
        PuppyPose.WAVE -> drawPath(WaveMarks, Lilac, style = Stroke(3f, cap = StrokeCap.Round))
        else -> Unit
    }
}

private fun DrawScope.drawHead(pose: PuppyPose) {
    filled(Head, Coat)
    drawPath(Patch, EarShade)
    drawPath(Blaze, Cream)
    drawPath(Cheek, CreamShade)
    filled(LeftEar, Ear)
    drawPath(LeftEarLight, EarShade)
    filled(RightEar, Ear)
    drawPath(RightEarLight, EarShade)
    fillOval(Blush, 43f, 75f, 13f, 6f)
    fillOval(Blush, 105f, 75f, 12f, 6f)

    when (pose) {
        PuppyPose.SLEEP -> ink(SleepEyes, 2.8f)
        PuppyPose.CELEBRATE -> ink(CheerEyes, 3f)
        PuppyPose.ENCOURAGE -> {
            ink(Wink, 3f)
            eye(99f, 67f)
        }
        PuppyPose.STUDY -> {
            eye(61f, 68f, lookDown = true)
            eye(99f, 68f, lookDown = true)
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
        PuppyPose.OOPS -> ink(Frown, 2.4f)
        PuppyPose.SLEEP -> ink(RestMouth, 2.4f)
        PuppyPose.CELEBRATE, PuppyPose.HAPPY, PuppyPose.WAVE -> {
            drawPath(OpenMouth, Outline)
            fillOval(Blush, 76.5f, 92f, 10f, 3.5f)
        }
        else -> ink(Smile, 2.4f)
    }
}

private fun DrawScope.eye(x: Float, y: Float, lookDown: Boolean = false) {
    fillOval(Outline, x - 4.4f, y - 6f, 8.8f, 12f)
    drawCircle(Cream, 1.45f, Offset(x + 1.3f, y + if (lookDown) 1.2f else -2.3f))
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

private val Coral = Color(0xFFE7513C)
private val ScarfKnot = path("M57 106 Q42 104 34 118 L45 118 L42 126 Q55 123 57 106 Z")
private val GlassesBridge = path("M42 63 L47 65 M75 66 Q80 62 85 66 M113 65 L119 62")
private val Cap = path("M47 35 Q51 11 79 9 Q107 8 114 32 Q88 25 47 35 Z")
private val CapSeams = path("M80 10 Q66 17 67 30 M80 10 Q94 14 95 29")
private val Visor = path("M47 35 Q80 22 114 32 Q124 35 129 40 Q121 45 108 42 Q78 36 47 39 Z")
private val Crown = path("M57 12 L68 21 L80 6 L92 20 L106 10 L101 35 Q79 31 61 37 Z")
private val CrownBand = path("M62 32 Q80 27 101 31")
private val Satchel = path("M30 126 Q19 123 23 101 Q25 86 42 85 L60 87 L58 132 Z")
private val Pocket = path("M25 106 L44 107 L43 123 Q25 124 25 117 Z")
private val Strap = path("M50 100 Q55 119 70 123")

private val Tail = path("M55 123 C41 124 28 119 25 108 C24 103 19 104 18 110 C15 128 34 140 54 135 Z")
private val Body = path("M57 96 C66 90 96 91 106 101 C116 111 118 125 111 135 C103 146 57 148 48 134 C41 122 46 105 57 96 Z")
private val Chest = path("M64 105 C68 109 74 108 79 112 C85 108 91 107 96 105 C104 113 103 129 96 138 C89 144 70 144 62 136 C55 128 57 113 64 105 Z")
private val BackPaw = path("M108 123 C117 121 127 126 129 132 C131 140 121 142 110 140 L103 136 Z")
private val LeftPaw = path("M54 125 C62 121 71 125 73 132 C77 142 68 144 57 143 C50 143 43 141 44 135 C45 130 49 126 54 125 Z")
private val RightPaw = path("M100 125 C108 122 117 127 119 134 C123 142 113 144 104 144 C95 144 88 142 90 135 C91 130 95 127 100 125 Z")
private val LeftToes = path("M52 135 L52 140 M59 133 L59 141")
private val RightToes = path("M104 134 L104 141 M111 134 L112 140")
private val CheerPaw = path("M104 111 C111 101 115 94 115 87 C115 79 120 75 126 76 C134 77 137 84 134 91 C132 104 122 117 111 121 Z")
private val WavePaw = path("M105 120 C109 113 114 104 115 94 C115 86 119 80 126 80 C133 79 140 85 138 94 C136 109 126 118 115 124 Z")
private val PointPaw = path("M104 110 C113 104 123 100 136 99 C143 98 149 98 149 104 C149 111 135 111 128 113 C125 118 116 122 108 121 Z")

private val Bandana = path("M48 96 C71 106 93 108 110 96 L112 104 C104 115 92 118 79 126 C72 122 68 119 65 115 C58 114 52 110 48 105 Z")
private val BandanaFold = path("M58 108 C71 115 89 115 101 107")
private val Head = path("M37 47 C46 27 69 20 90 22 C109 23 124 32 130 51 C136 70 128 92 113 103 C100 112 76 114 56 108 C36 101 26 87 27 71 C27 61 30 54 37 47 Z")
private val Patch = path("M89 23 C108 22 125 36 130 53 C132 64 127 79 116 82 C103 86 93 80 89 68 C84 56 85 50 79 46 C73 40 79 29 89 23 Z")
private val Blaze = path("M71 24 C83 21 93 23 98 24 C84 30 77 37 81 47 C84 55 89 58 90 63 C93 70 96 72 106 76 C117 81 117 92 108 101 C98 111 72 113 56 104 C43 98 39 88 48 80 C55 74 67 73 70 64 C73 56 65 49 66 40 C66 34 67 29 71 24 Z")
private val Cheek = path("M54 97 C67 105 88 105 105 99 C94 111 68 112 54 104 Z")
private val LeftEar = path("M49 32 C38 26 28 30 24 41 C21 47 22 57 17 64 C14 71 15 82 22 87 C30 92 38 87 40 80 C43 71 39 60 44 50 C47 44 50 38 49 32 Z")
private val LeftEarLight = path("M42 34 C33 32 29 37 28 45 C27 54 27 59 23 65 C21 70 21 77 25 80 C30 82 33 77 33 71 C35 56 34 48 42 34 Z")
private val RightEar = path("M109 28 C116 19 128 22 133 31 C136 37 136 43 142 49 C148 55 148 66 141 70 C135 73 128 70 125 62 C123 55 123 50 118 44 C113 38 109 34 109 28 Z")
private val RightEarLight = path("M118 28 C126 24 129 32 130 37 C132 46 137 51 141 56 C144 62 140 65 136 63 C131 60 131 50 125 42 C122 37 119 35 118 28 Z")

private val Nose = path("M73 75 C77 72 85 72 89 75 C92 78 87 85 81 85 C75 85 70 79 73 75 Z")
private val Smile = path("M81 84 L81 89 M67 89 C68 96 76 96 81 89 C86 96 94 95 96 89")
private val OpenMouth = path("M68 86 C75 89 79 88 81 84 C85 89 90 89 95 86 C93 94 87 99 81 98 C74 98 70 93 68 86 Z")
private val Frown = path("M81 84 L81 88 M73 95 C75 89 86 88 92 94")
private val RestMouth = path("M80 90 C83 87 88 88 89 92 C86 95 82 94 80 90 Z")
private val SleepEyes = path("M55 67 C58 73 65 73 68 67 M93 67 C96 73 103 73 106 67")
private val CheerEyes = path("M54 68 C57 59 64 59 69 68 M92 68 C95 59 102 59 107 68")
private val Wink = path("M55 66 C58 71 65 72 68 66")
private val WorriedBrows = path("M53 59 C57 59 61 56 64 52 M96 52 C99 56 102 58 106 59")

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
