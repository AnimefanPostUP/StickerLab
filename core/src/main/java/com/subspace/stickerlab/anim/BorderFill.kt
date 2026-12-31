package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The "Fill" setting of every border: a gradient from its main to its accent color (or the rainbow)
 * instead of its own colors. The border is drawn alone into a layer, the gradient replaces its
 * colors there (its see-through parts stay), and that goes over the element.
 */
object BorderFill {
    val OPTIONS = listOf("Own colors", "Gradient around", "Gradient down", "Gradient across", "Gradient diagonal", "Gradient from center", "Rainbow around", "Rainbow across")

    /** Borders that are the picture itself redone (blurred, drained, bloomed): there is nothing of their own to fill. */
    private val PICTURE = setOf("BORDER_VIG_DREAMY", "BORDER_VIG_EDGE_BLUR", "BORDER_VIG_SEPIA", "BORDER_VIG_DESAT", "BORDER_GLO_BLOOM")

    private fun fills(t: EffectType) = t.name.startsWith("BORDER_") && t.name !in PICTURE

    fun on(m: Effect) = fills(m.type) && m.p("fill") >= 0.5f

    fun addTo(defs: MutableList<GenDef>) {
        val extra = listOf(
            ParamSpec("fill", "Fill", 0f, OPTIONS.size - 1f, 0f, ParamKind.CHOICE, OPTIONS),
            ParamSpec("flow", "Gradient flow", -4f, 4f, 0f, ParamKind.INT, track = TrackHint.SPEED, format = "%.0f"),
            ParamSpec("fillrep", "Gradient repeats", 1f, 6f, 1f, ParamKind.INT, format = "%.0f", visible = { k -> Math.round(k("fill")) >= 1 }),
        )
        for (i in defs.indices) {
            val d = defs[i]
            if (fills(d.spec.type) && d.spec.params.none { it.key == "fill" }) defs[i] = GenDef(d.spec.copy(params = d.spec.params + extra), d.k)
        }
    }

    /** Stored once: drawing it draws nothing. */
    internal val nothing by lazy { BitmapLayer(android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888)) }

    /** The gradient of [kind] (1..) over [g]'s frame, moved on by [flow] whole turns per loop. */
    internal fun shader(g: Gx, kind: Int, flow: Int): Shader {
        val f = g.frame
        // the rainbow fills are the gradient around and across with the hues for colors
        val rainbow = g.p("colorful") >= 0.5f || kind >= 6
        val style = when (kind) { 6 -> 1; 7 -> 3; else -> kind }
        val reps = g.i("fillrep").coerceIn(1, 6)
        val main = g.m.c("main") or (0xFF shl 24)
        val accent = g.m.c("accent") or (0xFF shl 24)
        // there and back, so that it has no edge and moves without a jump
        val once = if (rainbow) IntArray(7) { g.fromHsv(it / 6f, 0.75f, 1f) } else intArrayOf(main, accent, main)
        // several times over: each pass goes on from where the one before ended
        val step = once.size - 1
        val ring = IntArray(step * reps + 1) { once[if (it == step * reps) step else it % step] }
        val turn = flow * g.t
        if (style == 1) return SweepGradient(f.centerX(), f.centerY(), ring, null).apply {
            setLocalMatrix(Matrix().apply { setRotate(360f * turn, f.centerX(), f.centerY()) })
        }
        if (style == 5) {
            // from inside the border out to the corners
            val r = hypot(f.width(), f.height()) / 2f
            val n = 16 * reps
            val stops = FloatArray(n + 1) { 0.5f + 0.5f * it / n }
            val colors = IntArray(n + 1) { i ->
                val x = i / n.toFloat() * reps / 2f - turn
                val w = 1f - abs(1f - 2f * (x - kotlin.math.floor(x)))
                if (rainbow) g.fromHsv(w, 0.75f, 1f) else mix(main, accent, w)
            }
            return RadialGradient(f.centerX(), f.centerY(), r, colors, stops, Shader.TileMode.CLAMP)
        }
        val x1 = if (style == 2) f.left else f.right
        val y1 = if (style == 3) f.top else f.bottom
        val dx = x1 - f.left; val dy = y1 - f.top
        // one pass over the frame is half of the ring: there on the way down, back when it flows
        return LinearGradient(f.left, f.top, f.left + 2 * dx / reps, f.top + 2 * dy / reps, once, null, Shader.TileMode.REPEAT).apply {
            setLocalMatrix(Matrix().apply { setTranslate(2 * dx * turn, 2 * dy * turn) })
        }
    }

    private fun mix(a: Int, b: Int, k: Float): Int {
        fun ch(s: Int) = (((a ushr s) and 0xFF) + (((b ushr s) and 0xFF) - ((a ushr s) and 0xFF)) * k).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}

/** A border with a gradient [BorderFill]: the element, then over it the border alone, recolored. */
internal fun gradientBorder(g: Gx, k: GenK.Draw, c: Canvas, p: Paint): Boolean {
    val ctx = g.ctx
    val mode = g.m.blend
    val all = c.save()
    val outer = c.saveLayer(null, null)
    ctx.layer.draw(c, 0f, 0f, null)
    val own = c.saveLayer(null, if (mode == ModBlend.OVER || mode == ModBlend.REPLACE || mode == ModBlend.MASK) null else Paint().apply { blendMode = Effects.blendModeOf(mode) })
    // (the border drawn over nothing; its blend mode is this layer's)
    val alone = Gx(g.fx, g.m.copy(blend = ModBlend.OVER), ctx.withLayer(BorderFill.nothing), g.orgX, g.orgY).also { it.outlined = ctx.layer }
    val drawn = try { k.f(alone, c, p) } finally { alone.giveBack() }
    c.drawPaint(Paint().apply {
        shader = BorderFill.shader(g, g.p("fill").toInt(), g.p("flow").toInt())
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    })
    c.restoreToCount(own)
    // "Cut off outside" cuts the element too
    alone.cutDone?.let { mask ->
        c.save(); c.clipOutPath(mask); c.drawColor(0, PorterDuff.Mode.CLEAR); c.restore()
    }
    c.restoreToCount(outer)
    c.restoreToCount(all)
    return drawn
}
