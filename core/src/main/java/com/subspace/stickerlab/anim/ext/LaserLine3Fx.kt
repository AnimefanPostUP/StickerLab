package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Paint
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

internal fun GenReg.laserLine3Fx() {
    val B = EffectGroup.BACKGROUND
    fun scopeFx(
        type: EffectType,
        label: String,
        about: String,
        c1: Long = 0xFF00FF88,
        c2: Long = 0xFF00AAFF,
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
        colors = listOf(col("color", "Trace 1", c1), col("color2", "Trace 2", c2)),
        clip = false,
    )

    val types = listOf(
        EffectType.LASER_LINE_201, EffectType.LASER_LINE_202, EffectType.LASER_LINE_203, EffectType.LASER_LINE_204, EffectType.LASER_LINE_205,
        EffectType.LASER_LINE_206, EffectType.LASER_LINE_207, EffectType.LASER_LINE_208, EffectType.LASER_LINE_209, EffectType.LASER_LINE_210,
        EffectType.LASER_LINE_211, EffectType.LASER_LINE_212, EffectType.LASER_LINE_213, EffectType.LASER_LINE_214, EffectType.LASER_LINE_215,
        EffectType.LASER_LINE_216, EffectType.LASER_LINE_217, EffectType.LASER_LINE_218, EffectType.LASER_LINE_219, EffectType.LASER_LINE_220,
        EffectType.LASER_LINE_221, EffectType.LASER_LINE_222, EffectType.LASER_LINE_223, EffectType.LASER_LINE_224, EffectType.LASER_LINE_225,
        EffectType.LASER_LINE_226, EffectType.LASER_LINE_227, EffectType.LASER_LINE_228, EffectType.LASER_LINE_229, EffectType.LASER_LINE_230,
        EffectType.LASER_LINE_231, EffectType.LASER_LINE_232, EffectType.LASER_LINE_233, EffectType.LASER_LINE_234, EffectType.LASER_LINE_235,
        EffectType.LASER_LINE_236, EffectType.LASER_LINE_237, EffectType.LASER_LINE_238, EffectType.LASER_LINE_239, EffectType.LASER_LINE_240,
        EffectType.LASER_LINE_241, EffectType.LASER_LINE_242, EffectType.LASER_LINE_243, EffectType.LASER_LINE_244, EffectType.LASER_LINE_245,
        EffectType.LASER_LINE_246, EffectType.LASER_LINE_247, EffectType.LASER_LINE_248, EffectType.LASER_LINE_249, EffectType.LASER_LINE_250,
        EffectType.LASER_LINE_251, EffectType.LASER_LINE_252, EffectType.LASER_LINE_253, EffectType.LASER_LINE_254, EffectType.LASER_LINE_255,
        EffectType.LASER_LINE_256, EffectType.LASER_LINE_257, EffectType.LASER_LINE_258, EffectType.LASER_LINE_259, EffectType.LASER_LINE_260,
        EffectType.LASER_LINE_261, EffectType.LASER_LINE_262, EffectType.LASER_LINE_263, EffectType.LASER_LINE_264, EffectType.LASER_LINE_265,
        EffectType.LASER_LINE_266, EffectType.LASER_LINE_267, EffectType.LASER_LINE_268, EffectType.LASER_LINE_269, EffectType.LASER_LINE_270,
        EffectType.LASER_LINE_271, EffectType.LASER_LINE_272, EffectType.LASER_LINE_273, EffectType.LASER_LINE_274, EffectType.LASER_LINE_275,
        EffectType.LASER_LINE_276, EffectType.LASER_LINE_277, EffectType.LASER_LINE_278, EffectType.LASER_LINE_279, EffectType.LASER_LINE_280,
        EffectType.LASER_LINE_281, EffectType.LASER_LINE_282, EffectType.LASER_LINE_283, EffectType.LASER_LINE_284, EffectType.LASER_LINE_285,
        EffectType.LASER_LINE_286, EffectType.LASER_LINE_287, EffectType.LASER_LINE_288, EffectType.LASER_LINE_289, EffectType.LASER_LINE_290,
        EffectType.LASER_LINE_291, EffectType.LASER_LINE_292, EffectType.LASER_LINE_293, EffectType.LASER_LINE_294, EffectType.LASER_LINE_295,
        EffectType.LASER_LINE_296, EffectType.LASER_LINE_297, EffectType.LASER_LINE_298, EffectType.LASER_LINE_299, EffectType.LASER_LINE_300,
    )

    // 201-225: Lissajous Laser Curves
    for (idx in 0 until 25) {
        val fx = 2 + (idx % 5)
        val fy = 3 + ((idx / 5) % 5)
        scopeFx(types[idx], "Lissajous ${idx + 1}", "Thin-line laser Lissajous figure.") { c, p, _, sc, ph, c1, _ ->
            val fr0 = frame
            val lw = max(1f, u * 0.0022f)
            val rad = u * 0.42f * sc.coerceAtMost(1.2f)
            val segs = 90
            stroke(p, c1, lw)
            var px = fr0.centerX() + sin(ph) * rad
            var py = fr0.centerY() + sin(0f) * rad
            for (s in 1..segs) {
                val a = s * TAU / segs
                val nx = fr0.centerX() + sin(a * fx + ph) * rad
                val ny = fr0.centerY() + sin(a * fy) * rad
                c.drawLine(px, py, nx, ny, p)
                px = nx; py = ny
            }
        }
    }

    // 226-250: Spirograph / Guilloche Loops
    for (idx in 25 until 50) {
        val v = idx - 25
        val petals = 5 + (v % 8)
        scopeFx(types[idx], "Guilloche ${v + 1}", "Intricate thin-line guilloche rosette.") { c, p, _, sc, ph, c1, c2 ->
            val fr0 = frame
            val lw = max(1f, u * 0.0018f)
            val rad = u * 0.4f * sc.coerceAtMost(1.2f)
            val segs = 100
            for (s in 0 until segs) {
                val a0 = s * TAU / segs
                val a1 = (s + 1) * TAU / segs
                val r0 = rad * (0.65f + 0.35f * cos(a0 * petals + ph))
                val r1 = rad * (0.65f + 0.35f * cos(a1 * petals + ph))
                stroke(p, if (s % 2 == 0) c1 else c2, lw)
                c.drawLine(fr0.centerX() + cos(a0) * r0, fr0.centerY() + sin(a0) * r0, fr0.centerX() + cos(a1) * r1, fr0.centerY() + sin(a1) * r1, p)
            }
        }
    }

    // 251-275: Laser Barcode & Data Streams
    for (idx in 50 until 75) {
        val v = idx - 50
        val cols = 20 + (v % 6) * 5
        scopeFx(types[idx], "Data Lines ${v + 1}", "Repeating thin vertical data/barcode lines.") { c, p, _, sc, ph, c1, c2 ->
            val fr0 = frame
            val lw = max(1f, u * 0.002f)
            val n = max(8, (cols * sc).toInt())
            val step = fr0.width() / n
            val shift = ((ph / TAU) % 1f) * step
            for (i in 0..n) {
                val x = fr0.left + i * step + shift
                val h = fr0.height() * (0.3f + 0.6f * (0.5f + 0.5f * sin(i * 1.7f + ph)))
                stroke(p, if (i % 3 == 0) c2 else c1, lw)
                c.drawLine(x, fr0.centerY() - h * 0.5f, x, fr0.centerY() + h * 0.5f, p)
            }
        }
    }

    // 276-300: Radar & Sonar Sweeps
    for (idx in 75 until 100) {
        val v = idx - 75
        val rings = 4 + (v % 4)
        scopeFx(types[idx], "Laser Radar ${v + 1}", "Thin-line radar rings with sweeping laser arm.") { c, p, _, sc, ph, c1, c2 ->
            val fr0 = frame
            val lw = max(1f, u * 0.002f)
            val maxR = u * 0.45f * sc.coerceAtMost(1.2f)
            stroke(p, c1, lw)
            for (r in 1..rings) c.drawCircle(fr0.centerX(), fr0.centerY(), maxR * r / rings, p)
            stroke(p, c2, lw * 1.5f)
            c.drawLine(fr0.centerX(), fr0.centerY(), fr0.centerX() + cos(ph) * maxR, fr0.centerY() + sin(ph) * maxR, p)
        }
    }
}
