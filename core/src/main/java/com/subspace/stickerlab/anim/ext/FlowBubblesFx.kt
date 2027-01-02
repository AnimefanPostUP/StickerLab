package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/* Bubbles that flow around the elements ([BubbleRun]). */

private const val SOAP = 0; private const val CLEAR = 1; private const val DRAWN = 2; private const val GLOWING = 3; private const val BLOBS = 4

private fun Gx.bubbles(c: Canvas, p: Paint): Boolean {
    val by = movers(still = true); val walls = walls()
    val large = 0.008f + 0.07f * cl(p("size"))
    val f = BubbleSetup(
        i("flow"), i("count").coerceIn(1, BubbleSetup.most(large)), large, cl(p("mixed")), i("speed"), cl(p("wobble")), 0.004f + 0.12f * cl(p("gap")),
        Math.toRadians(p("angle").toDouble()).toFloat(), cl(p("front")), i("seed"), if (by == null) 0.6f else cl(p("push")),
    )
    val s = LoopSim.of(listOf("bubbles", f, by?.key, walls?.key)) { BubbleRun(f, by, walls) }.at(t)
    // (without other elements it goes around the middle: as large as the element)
    val (mx, my, half) = place(if (simFramed) 1f else 2f)
    val k = 2 * half; val n = f.count; val look = i("look"); val shine = cl(p("shine")); val tint = col("tint"); val rim = col("rim"); val light = col("light")
    if (look == BLOBS) return blobs(c, s, n, mx, my, half, shine, tint, rim, light)
    var any = false
    // (made once, for a bubble of radius 1, and drawn larger: there can be a thousand of them)
    fun round(stops: FloatArray, vararg colors: Int) = RadialGradient(0f, 0f, 1f, colors, stops, Shader.TileMode.CLAMP)
    val glow = if (look == GLOWING) round(floatArrayOf(0f, 0.4f, 0.56f, 0.68f, 1f), fade(tint, 0.15f), fade(tint, 0.35f), rim, fade(rim, 0.35f), fade(rim, 0f)) else null
    val skin = if (look == SOAP || look == CLEAR) round(floatArrayOf(0f, 0.62f, 1f), fade(tint, 0.08f), fade(tint, 0.18f), fade(tint, 0.75f)) else null
    val film = if (look == SOAP) SweepGradient(0f, 0f, intArrayOf(0xFFFF7AD0.toInt(), 0xFFFFE27A.toInt(), 0xFF7AFFC8.toInt(), 0xFF7AB8FF.toInt(), 0xFFC78BFF.toInt(), 0xFFFF7AD0.toInt()), null) else null
    for (j in 0 until n) {
        val there = s[3 * n + j]; if (there <= 0.01f) continue
        val age = hash(j, 5); val r = s[2 * n + j] * k * (1f + 0.25f * (1f - there)); if (r < 0.4f) continue
        val x = mx + s[j] * k; val y = my + s[n + j] * k
        any = true
        p.reset(); p.isAntiAlias = true
        fun ring(color: Int, w: Float, a: Float) { p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = w; p.color = fade(color, a * there); c.drawCircle(x, y, max(0.1f, r - w / 2), p); p.style = Paint.Style.FILL }
        fun unit(s: Shader, large: Float, a: Float, at: Float = 1f, turn: Float = 0f) {
            p.shader = s; p.color = fade(-1, a * there)
            c.save(); c.translate(x, y); c.scale(large, large); if (turn != 0f) c.rotate(turn); c.drawCircle(0f, 0f, at, p); c.restore()
        }
        when (look) {
            DRAWN -> {
                p.color = fade(tint, there); c.drawCircle(x, y, r, p)
                ring(rim, max(1f, r * 0.14f), 1f)
                p.color = fade(light, there * shine); c.drawCircle(x - r * 0.36f, y - r * 0.38f, r * 0.2f, p); c.drawCircle(x - r * 0.05f, y - r * 0.56f, r * 0.09f, p)
            }
            GLOWING -> {
                unit(glow!!, r * 1.7f, 1f)
                ring(light, max(0.8f, r * 0.07f), 0.4f + 0.6f * shine)
            }
            else -> {
                // thin in the middle, thicker to its rim, light from the upper left
                unit(skin!!, r, 1f)
                if (film != null && r > 2f) {
                    p.style = Paint.Style.STROKE; p.strokeWidth = max(0.9f, r * 0.16f) / r
                    unit(film, r, 0.75f, 1f - p.strokeWidth / 2, 360f * fr(age + t)); p.style = Paint.Style.FILL
                }
                ring(rim, max(0.7f, r * 0.06f), 0.85f)
                p.shader = null; p.color = fade(light, there * shine)
                c.save(); c.rotate(-45f, x, y); c.drawOval(RectF(x - r * 0.34f, y - r * 0.76f, x + r * 0.34f, y - r * 0.5f), p); c.restore()
                if (r > 3f) { p.color = fade(light, there * shine * 0.6f); c.drawCircle(x + r * 0.42f, y + r * 0.46f, r * 0.09f, p) }
            }
        }
    }
    return any
}

/** Bubbles that run into each other: soft hills added up, cut where they are high enough. */
private fun Gx.blobs(c: Canvas, s: FloatArray, count: Int, mx: Float, my: Float, half: Float, shine: Float, tint: Int, rim: Int, light: Int): Boolean {
    val n = 160; val h = FloatArray(n * n); val area = 1.15f
    for (j in 0 until count) {
        val r = s[2 * count + j] * s[3 * count + j] / area * n * 1.75f; if (r < 0.5f) continue
        val x = (s[j] / area + 0.5f) * n; val y = (s[count + j] / area + 0.5f) * n
        for (b in max(0, floor(y - r).toInt())..min(n - 1, (y + r).toInt())) for (a in max(0, floor(x - r).toInt())..min(n - 1, (x + r).toInt())) {
            val dx = a + 0.5f - x; val dy = b + 0.5f - y; val q = 1f - (dx * dx + dy * dy) / (r * r)
            if (q > 0f) h[b * n + a] += q * q
        }
    }
    val r = FloatArray(n * n); val g = FloatArray(n * n); val l = FloatArray(n * n)
    for (y in 0 until n) for (x in 0 until n) {
        val q = y * n + x; r[q] = min(1f, h[q] * 0.5f)
        val d = h[min(n - 1, y + 1) * n + min(n - 1, x + 1)] - h[max(0, y - 1) * n + max(0, x - 1)]
        l[q] = 0.5f + 0.5f * (d * 1.7f / (0.5f + h[q])).coerceIn(-1f, 1f) * min(1f, h[q] * h[q] * 1.4f)
    }
    val w = half * area
    return waterDrawn(SimPicture(n, r, g, l, mx - w, my - w, n / (2 * w)), c, THICK_LOOK, shine, 0f, rim, tint, light)
}

internal fun GenReg.flowBubblesFx() {
    fun list(background: Boolean, flow: Int, count: Int, size: Float, gap: Float, react: Int, front: Float) = listOf(
        ch("flow", "They flow", flow, "Past it", "Around it", "Out of it", "Cling to it", "Whirl into it"),
        n("count", "Bubbles", 1, BubbleSetup.MOST, count, TrackHint.PLAIN), f("size", "Bubble size", 0f, 1f, size, TrackHint.WIDTH), f("mixed", "Mixed sizes", 0f, 1f, 0.7f),
        n("speed", "Rounds / loop", 1, 6, 1), f("wobble", "Bubbles wobble", 0f, 1f, 0.3f), f("gap", "Distance to it", 0f, 1f, gap, TrackHint.WIDTH),
        ch("look", "Drawn as", SOAP, "Soap bubble", "Air in water", "Cartoon", "Glowing", "Melting blobs"), f("shine", "Light", 0f, 1f, 0.8f),
        ang(label = "Direction", def = -90f), seed(),
    ) + moved(background, fill = 1, react = react) + colliders(background) + ParamSpec("front", "Some pass in front", 0f, 1f, front, ParamKind.FLOAT, visible = { k -> Math.round(k("flow")) == BubbleSetup.PAST && k(Movers.REACT) > 0.5f })
    fun colors() = listOf(col("tint", "Bubbles", 0xFFBFE9FF), col("rim", "Rim", 0xFFF2FBFF), col("light", "Light", 0xFFFFFFFF))
    val draws = draw { c, p -> bubbles(c, p) }
    fx(
        EffectType.SIM_BUBBLES, "Bubbles around it", EffectGroup.LIGHT,
        "Bubbles that flow around the outline of the element, make room for each other and pop.",
        list(false, BubbleSetup.AROUND, 45, 0.4f, 0.35f, Movers.OWN, 0f), draws, colors = colors(), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.SIM_BUBBLES_BG, "Stream of bubbles", EffectGroup.BACKGROUND,
        "Bubbles rise behind the scene and part around every element in their way.",
        list(true, BubbleSetup.PAST, 80, 0.35f, 0.2f, Movers.ALL, 0f), draws, colors = colors(), blend = ModBlend.BEHIND, clip = false,
    )
}
