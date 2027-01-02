package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Paint
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

internal fun GenReg.laserLine2Fx() {
    val B = EffectGroup.BACKGROUND
    fun lineFx(
        type: EffectType,
        label: String,
        about: String,
        c1: Long = 0xFF3DE0FF,
        c2: Long = 0xFFFF4D9E,
        fn: Gx.(c: Canvas, p: Paint, k: Float, sc: Float, ph: Float, c1: Int, c2: Int) -> Unit,
    ) = fx(
        type, label, B, about,
        listOf(amount("Opacity", 0.85f), size("Density", 0.5f), speed("Speed / loop", -4, 4, 1), lineW(), ang("angle", "Angle", 0f)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val sc = 0.35f + p("size") * 1.3f
            val ph = sp * t * TAU
            c.save()
            c.rotate(p("angle"), frame.centerX(), frame.centerY())
            fn(c, p, amt, sc, ph, withA(col("color"), (amt * 255).toInt()), withA(col("color2"), (amt * 255).toInt()))
            c.restore()
            true
        },
        colors = listOf(col("color", "Line 1", c1), col("color2", "Line 2", c2)),
        clip = false,
    )

    val types = listOf(
        EffectType.LASER_LINE_101, EffectType.LASER_LINE_102, EffectType.LASER_LINE_103, EffectType.LASER_LINE_104, EffectType.LASER_LINE_105,
        EffectType.LASER_LINE_106, EffectType.LASER_LINE_107, EffectType.LASER_LINE_108, EffectType.LASER_LINE_109, EffectType.LASER_LINE_110,
        EffectType.LASER_LINE_111, EffectType.LASER_LINE_112, EffectType.LASER_LINE_113, EffectType.LASER_LINE_114, EffectType.LASER_LINE_115,
        EffectType.LASER_LINE_116, EffectType.LASER_LINE_117, EffectType.LASER_LINE_118, EffectType.LASER_LINE_119, EffectType.LASER_LINE_120,
        EffectType.LASER_LINE_121, EffectType.LASER_LINE_122, EffectType.LASER_LINE_123, EffectType.LASER_LINE_124, EffectType.LASER_LINE_125,
        EffectType.LASER_LINE_126, EffectType.LASER_LINE_127, EffectType.LASER_LINE_128, EffectType.LASER_LINE_129, EffectType.LASER_LINE_130,
        EffectType.LASER_LINE_131, EffectType.LASER_LINE_132, EffectType.LASER_LINE_133, EffectType.LASER_LINE_134, EffectType.LASER_LINE_135,
        EffectType.LASER_LINE_136, EffectType.LASER_LINE_137, EffectType.LASER_LINE_138, EffectType.LASER_LINE_139, EffectType.LASER_LINE_140,
        EffectType.LASER_LINE_141, EffectType.LASER_LINE_142, EffectType.LASER_LINE_143, EffectType.LASER_LINE_144, EffectType.LASER_LINE_145,
        EffectType.LASER_LINE_146, EffectType.LASER_LINE_147, EffectType.LASER_LINE_148, EffectType.LASER_LINE_149, EffectType.LASER_LINE_150,
        EffectType.LASER_LINE_151, EffectType.LASER_LINE_152, EffectType.LASER_LINE_153, EffectType.LASER_LINE_154, EffectType.LASER_LINE_155,
        EffectType.LASER_LINE_156, EffectType.LASER_LINE_157, EffectType.LASER_LINE_158, EffectType.LASER_LINE_159, EffectType.LASER_LINE_160,
        EffectType.LASER_LINE_161, EffectType.LASER_LINE_162, EffectType.LASER_LINE_163, EffectType.LASER_LINE_164, EffectType.LASER_LINE_165,
        EffectType.LASER_LINE_166, EffectType.LASER_LINE_167, EffectType.LASER_LINE_168, EffectType.LASER_LINE_169, EffectType.LASER_LINE_170,
        EffectType.LASER_LINE_171, EffectType.LASER_LINE_172, EffectType.LASER_LINE_173, EffectType.LASER_LINE_174, EffectType.LASER_LINE_175,
        EffectType.LASER_LINE_176, EffectType.LASER_LINE_177, EffectType.LASER_LINE_178, EffectType.LASER_LINE_179, EffectType.LASER_LINE_180,
        EffectType.LASER_LINE_181, EffectType.LASER_LINE_182, EffectType.LASER_LINE_183, EffectType.LASER_LINE_184, EffectType.LASER_LINE_185,
        EffectType.LASER_LINE_186, EffectType.LASER_LINE_187, EffectType.LASER_LINE_188, EffectType.LASER_LINE_189, EffectType.LASER_LINE_190,
        EffectType.LASER_LINE_191, EffectType.LASER_LINE_192, EffectType.LASER_LINE_193, EffectType.LASER_LINE_194, EffectType.LASER_LINE_195,
        EffectType.LASER_LINE_196, EffectType.LASER_LINE_197, EffectType.LASER_LINE_198, EffectType.LASER_LINE_199, EffectType.LASER_LINE_200,
    )

    // 101-125: Repeating Parallel & Diagonal Hatching
    for (idx in 0 until 25) {
        val deg = (idx * 15f) % 180f
        val count = 14 + (idx % 6) * 4
        lineFx(types[idx], "Thin Hatch ${idx + 1}", "Repeating parallel thin lines.") { c, p, _, sc, ph, c1, c2 ->
            val fr0 = frame
            val lw = max(1f, u * 0.002f)
            val n = max(6, (count * sc).toInt())
            val step = u * 1.4f / n
            val shift = ((ph / TAU) % 1f) * step
            c.save()
            c.rotate(deg, fr0.centerX(), fr0.centerY())
            for (i in -n..n) {
                val y = fr0.centerY() + i * step + shift
                stroke(p, if (i % 2 == 0) c1 else c2, lw)
                c.drawLine(fr0.left - u, y, fr0.right + u, y, p)
            }
            c.restore()
        }
    }

    // 126-150: Crosshatch & Moire Interference
    for (idx in 25 until 50) {
        val v = idx - 25
        val deg = 20f + (v % 6) * 12f
        val count = 14 + (v % 5) * 3
        lineFx(types[idx], "Moire Lines ${v + 1}", "Intersecting thin lines creating moire interference.") { c, p, _, sc, ph, c1, c2 ->
            val fr0 = frame
            val lw = max(1f, u * 0.0018f)
            val n = max(6, (count * sc).toInt())
            val step = u * 1.3f / n
            c.save()
            c.rotate(deg + sin(ph) * 6f, fr0.centerX(), fr0.centerY())
            stroke(p, c1, lw)
            for (i in -n..n) {
                val y = fr0.centerY() + i * step
                c.drawLine(fr0.left - u, y, fr0.right + u, y, p)
            }
            c.restore()
            c.save()
            c.rotate(-deg + cos(ph) * 6f, fr0.centerX(), fr0.centerY())
            stroke(p, c2, lw)
            for (i in -n..n) {
                val y = fr0.centerY() + i * step
                c.drawLine(fr0.left - u, y, fr0.right + u, y, p)
            }
            c.restore()
        }
    }

    // 151-175: Concentric Thin-Line Rings
    for (idx in 50 until 75) {
        val v = idx - 50
        val rings = 12 + (v % 6) * 4
        lineFx(types[idx], "Thin Rings ${v + 1}", "Expanding concentric thin-line rings.") { c, p, _, sc, ph, c1, c2 ->
            val fr0 = frame
            val lw = max(1f, u * 0.002f)
            val n = max(6, (rings * sc).toInt())
            val shift = ((ph / TAU) % 1f + 1f) % 1f
            for (i in 0 until n) {
                val r = ((i + shift) / n) * u * 0.9f
                stroke(p, if (i % 2 == 0) c1 else c2, lw)
                c.drawCircle(fr0.centerX(), fr0.centerY(), r, p)
            }
        }
    }

    // 176-200: Repeating Sine Wave Lines
    for (idx in 75 until 100) {
        val v = idx - 75
        val rows = 10 + (v % 5) * 3
        val amp = 0.03f + (v % 4) * 0.015f
        lineFx(types[idx], "Wave Lines ${v + 1}", "Repeating undulating thin sine-wave lines.") { c, p, _, sc, ph, c1, c2 ->
            val fr0 = frame
            val lw = max(1f, u * 0.002f)
            val n = max(5, (rows * sc).toInt())
            val segs = 24
            for (r in 0 until n) {
                val y0 = fr0.top + (r + 0.5f) * (fr0.height() / n)
                stroke(p, if (r % 2 == 0) c1 else c2, lw)
                var px = fr0.left
                var py = y0 + sin(ph + r * 0.5f) * u * amp
                for (s in 1..segs) {
                    val nx = fr0.left + s * (fr0.width() / segs)
                    val ny = y0 + sin(s * 0.4f + ph + r * 0.5f) * u * amp
                    c.drawLine(px, py, nx, ny, p)
                    px = nx; py = ny
                }
            }
        }
    }
}
