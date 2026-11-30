package com.ayach.rafiq.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.ayach.rafiq.Mood
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// Artwork coordinates: 260 x 226 (same blob as the web test page).
private const val ART_W = 260f
private const val ART_H = 226f
private val BLOB: Path = PathParser().parsePathString(
    "M58 190c-30 0-46-22-40-48 4-17 16-26 28-29-6-30 14-58 44-60 12-26 44-38 70-22 26-8 54 10 58 38 " +
        "26 6 38 32 30 56 10 14 6 38-14 50-8 10-20 15-34 15z"
).toPath()

/**
 * Rafiq, placeholder 2D companion. Breathes when idle, eyes widen while listening,
 * mouth opens with the voice level while speaking.
 * [levels] is read every frame: (input level, output level), both 0..1.
 */
@Composable
fun Companion(mood: () -> Mood, levels: () -> Pair<Float, Float>, modifier: Modifier = Modifier) {
    var t by remember { mutableFloatStateOf(0f) }
    var mouth by remember { mutableFloatStateOf(0f) }
    var eyes by remember { mutableFloatStateOf(1f) }
    var bounce by remember { mutableFloatStateOf(0f) }
    var currentMood by remember { mutableStateOf(Mood.Idle) }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else (now - last) / 1e9f
                last = now
                t += dt
                val (inL, outL) = levels()
                currentMood = mood()
                // smooth towards targets so motion stays soft
                mouth += (min(1f, outL * 3f) - mouth) * min(1f, dt * 18f)
                val eyeTarget = if (currentMood == Mood.Listening && inL > 0.06f) 1.15f else 1f
                eyes += (eyeTarget - eyes) * min(1f, dt * 10f)
                bounce += (max(inL, outL) - bounce) * min(1f, dt * 12f)
            }
        }
    }

    Canvas(modifier.fillMaxWidth().height(220.dp)) {
        val s = min(size.width / ART_W, size.height / ART_H) * 0.92f
        val breathe = 1f + 0.015f * sin(t * 2f * PI.toFloat() / 3.2f) + min(0.12f, bounce * 0.35f)
        val ox = (size.width - ART_W * s) / 2f
        val oy = (size.height - ART_H * s) / 2f
        translate(ox, oy) {
            scale(s, pivot = Offset.Zero) { scale(breathe, pivot = Offset(ART_W / 2f, ART_H)) {
                // ground shadow
                drawOval(Color(0x1A000000), Offset(52f, 205f), Size(156f, 18f))
                // body
                drawPath(BLOB, Brush.verticalGradient(listOf(C.Blob1, C.Blob2), startY = 20f, endY = 200f))
                drawPath(
                    BLOB,
                    Brush.radialGradient(listOf(Color(0xA6FFFFFF), Color.Transparent), center = Offset(90f, 60f), radius = 120f)
                )
                // eyes (blink every ~5 s)
                val blinkPhase = (t % 5f)
                val blink = if (blinkPhase > 4.85f) 0.12f else 1f
                val eh = 22f * eyes * blink
                val ew = 18f * eyes
                for (cx in listOf(104f, 156f)) {
                    drawOval(C.Face, Offset(cx - ew / 2, 108f - eh / 2), Size(ew, eh))
                    if (blink == 1f) drawCircle(Color.White, 3f, Offset(cx + 3f, 104f))
                }
                // cheeks
                drawOval(C.Cheek, Offset(78f, 122f), Size(20f, 12f))
                drawOval(C.Cheek, Offset(162f, 122f), Size(20f, 12f))
                // mouth: a small smile at rest, opens with the voice
                if (currentMood == Mood.Speaking || mouth > 0.05f) {
                    val mh = 4f + mouth * 22f
                    drawOval(C.Face, Offset(118f, 140f - mh / 2), Size(24f, mh))
                } else {
                    val smile = Path().apply {
                        moveTo(116f, 136f)
                        quadraticTo(130f, 150f, 144f, 136f)
                        quadraticTo(130f, 142f, 116f, 136f)
                        close()
                    }
                    drawPath(smile, C.Face)
                }
            } }
        }
    }
}

/** Scalloped cloud edge between the sky and the cream sheet. */
@Composable
fun CloudEdge(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(34.dp)) {
        val w = size.width
        val h = size.height
        val bumps = 6
        val bw = w / bumps
        val p = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.55f)
            for (i in 0 until bumps) {
                val x0 = i * bw
                cubicTo(x0 + bw * 0.15f, -h * 0.25f, x0 + bw * 0.85f, -h * 0.25f, x0 + bw, h * 0.55f)
            }
            lineTo(w, h)
            close()
        }
        drawPath(p, C.Sheet)
    }
}
