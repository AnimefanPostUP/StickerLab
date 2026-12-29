package com.subspace.stickerlab.ui.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Slider tracks for the animation parameters (same idea as [Tracks]: they show what the value does). */
object LabTracks {
    private val rainbow = listOf(
        0xFFFF3B3B, 0xFFFF9F1C, 0xFFFFE14D, 0xFF3DDC84, 0xFF2F9BFF, 0xFF8E5CFF, 0xFFFF3B3B,
    ).map { Color(it) }

    /** A wave that gets faster (more cycles) away from zero: speeds and counts. */
    val Speed = SliderTrack { s, _, z, accent ->
        drawRect(accent.copy(alpha = 0.10f), size = s)
        val p = Path()
        val cy = s.height / 2
        val zx = z * s.width
        var x = 0f
        p.moveTo(0f, cy)
        var phase = 0f
        val step = 1.5f * density
        while (x <= s.width) {
            // frequency grows with the distance from the neutral point
            val d = abs(x - zx) / s.width
            phase += step * (0.02f + d * 0.5f) / density
            p.lineTo(x, cy + sin(phase) * s.height * 0.3f)
            x += step
        }
        drawPath(p, accent.copy(alpha = 0.8f), style = Stroke(1.6f * density))
    }

    /** Rainbow bands. */
    val Rainbow = SliderTrack { s, _, _, _ ->
        drawRect(Brush.horizontalGradient(rainbow, 0f, s.width), size = s)
    }

    /** Black / white bars that flash faster to the right. */
    val Strobe = SliderTrack { s, _, _, _ ->
        drawRect(Color(0xFF202020), size = s)
        var x = 0f
        var on = true
        while (x < s.width) {
            val w = (14f - 11f * x / s.width) * density
            if (on) drawRect(Color(0xFFF5F5F5), Offset(x, 0f), Size(w, s.height))
            on = !on
            x += w
        }
    }

    /** Dark to bright to inverted. */
    val Invert = SliderTrack { s, _, _, _ ->
        drawRect(Brush.horizontalGradient(listOf(Color(0xFF6A4CFF), Color(0xFF95B300)), 0f, s.width), size = s)
    }

    /** An arc of a bounce: low on the left, high on the right. */
    val Height = SliderTrack { s, _, _, accent ->
        drawRect(accent.copy(alpha = 0.10f), size = s)
        val p = Path()
        val n = 40
        for (i in 0..n) {
            val f = i / n.toFloat()
            val y = s.height * (0.85f - 0.7f * f * abs(sin(f * 3 * PI.toFloat())))
            if (i == 0) p.moveTo(0f, y) else p.lineTo(f * s.width, y)
        }
        drawPath(p, accent.copy(alpha = 0.8f), style = Stroke(1.6f * density))
    }

    /** What a camera sees: a cone that opens to the right, from a slit to wide. */
    val ViewAngle = SliderTrack(dim = false) { s, _, _, accent ->
        drawRect(accent.copy(alpha = 0.10f), size = s)
        val cy = s.height / 2f; val n = 7
        val e = s.width / n
        for (i in 0 until n) {
            val x = e * (i + 0.18f); val w = e * 0.62f; val h = s.height * (0.06f + 0.44f * i / (n - 1f))
            drawPath(Path().apply { moveTo(x, cy); lineTo(x + w, cy - h); lineTo(x + w, cy + h); close() }, Brush.horizontalGradient(listOf(Color(0xFFFFD54F), Color(0x66FFD54F)), x, x + w))
            drawCircle(accent, 1.6f * density, Offset(x, cy))
        }
    }

    /** Sheets one behind the other, close together on the left, far apart on the right. */
    val Layers = SliderTrack(dim = false) { s, _, _, accent ->
        drawRect(accent.copy(alpha = 0.10f), size = s)
        var x = 3f * density; var i = 0
        val lean = s.height * 0.35f
        while (x < s.width) {
            val c = rainbow[i % 6]
            drawPath(
                Path().apply { moveTo(x, s.height * 0.95f); lineTo(x, s.height * 0.3f); lineTo(x + lean, s.height * 0.05f); lineTo(x + lean, s.height * 0.7f); close() },
                c.copy(alpha = 0.75f),
            )
            x += (3f + 26f * x / s.width) * density; i++
        }
    }

    /** From near to far: frames running back into the distance, smaller and fainter, between the edges of a tunnel. */
    val Depth = SliderTrack(dim = false) { s, _, _, accent ->
        drawRect(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.4f), accent.copy(alpha = 0.06f)), 0f, s.width), size = s)
        val cy = s.height / 2f
        fun half(f: Float) = s.height * (0.48f - 0.4f * f)
        for (k in listOf(-1f, 1f)) drawLine(accent.copy(alpha = 0.7f), Offset(0f, cy + k * half(0f)), Offset(s.width, cy + k * half(1f)), 1.2f * density)
        // closer together the further away
        val n = 14
        for (i in 0..n) {
            val f = 1f - (1f - i / (n + 1f)).let { it * it }
            drawLine(accent.copy(alpha = 1f - 0.65f * f), Offset(f * s.width, cy - half(f)), Offset(f * s.width, cy + half(f)), (2.2f - 1.4f * f) * density)
        }
    }

    /** A rotated line fan: angles. */
    val Angle = SliderTrack { s, _, _, accent ->
        drawRect(accent.copy(alpha = 0.10f), size = s)
        val n = 10
        for (i in 0 until n) {
            val f = i / (n - 1f)
            val x = s.width * (i + 0.5f) / n
            val a = f * PI.toFloat()
            val dx = kotlin.math.cos(a) * s.height * 0.4f
            val dy = sin(a) * s.height * 0.4f
            drawLine(accent.copy(alpha = 0.7f), Offset(x - dx, s.height / 2 + dy), Offset(x + dx, s.height / 2 - dy), 1.4f * density)
        }
    }
}
