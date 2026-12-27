package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import com.subspace.stickerlab.data.SharedFx
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/** What of [m] is a pattern of [ExtraKernels] as a layer: white with the field as its alpha, or ([gray]) solid gray. [cap]: how far from the edge it looks, for those that go by it. */
internal fun Effects.fieldLayer(layer: Layer, k: ExtraKernels.Field, q: FloatArray, cap: Float = 0f, gray: Boolean = false): Layer {
    if (this is GpuEffects) fieldOnGpu(layer, k, q, cap, gray)?.let { return it }
    val src = readPixels(layer, ScratchPool.ints(w * h))
    val out = ScratchPool.ints(w * h)
    try {
        val dist = k in ExtraKernels.DIST
        val far = if (dist) Px.distance(src, w, h, outside = true, cap = cap) else null
        val deep = if (dist) Px.distance(src, w, h, cap = cap) else null
        val kern = ExtraKernels(q.copyOf(ExtraKernels.ROOM), src, w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            // half a pixel to the edge between the first pixel outside and the last one inside
            val d = if (far == null || deep == null) 0f else if (deep[i] > 0f) 0.5f - deep[i] else far[i] - 0.5f
            val v = (kern.field(k, x + 0.5f, y + 0.5f, d).coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            out[i] = if (gray) (0xFF shl 24) or (v * 0x10101) else (v shl 24) or 0xFFFFFF
        }
        return BitmapLayer(Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888))
    } finally { ScratchPool.give(src); ScratchPool.give(out) }
}

private fun GpuEffects.fieldOnGpu(layer: Layer, k: ExtraKernels.Field, q: FloatArray, cap: Float, gray: Boolean): Layer? {
    val sh = GpuExtraKernels.field(k, q, gray, cap, w, h) ?: return null
    val s = tempSurface()
    if (k in ExtraKernels.DIST) {
        val pack = GpuDistance.pack(this, layer, outside = true, reach = cap, steps8 = true, outline = true) ?: return null
        GpuDistance.pass(this, pack, sh).draw(s.canvas, 0f, 0f, null)
    } else drawShader(layer, sh, s.canvas)
    return s.finish()
}

/** [layer] pulled about by a warp of [ExtraKernels], drawn into [c]. */
internal fun Effects.warped(layer: Layer, k: ExtraKernels.Warp, q: FloatArray, c: Canvas) {
    if (this is GpuEffects) GpuExtraKernels.warp(k, q, w, h)?.let { drawShader(layer, it, c); return }
    val src = readPixels(layer, ScratchPool.ints(w * h))
    val out = ScratchPool.ints(w * h)
    try {
        val kern = ExtraKernels(q.copyOf(ExtraKernels.ROOM), src, w, h)
        for (y in 0 until h) for (x in 0 until w) {
            kern.warp(k, x + 0.5f, y + 0.5f)
            val v = Px.sample(src, w, h, x + 0.5f + kern.ox, y + 0.5f + kern.oy)
            val l = kern.li
            out[y * w + x] = if (l == 0f || v ushr 24 == 0) v
            else if (l < 0f) { val f = max(0f, 1f + l); Px.argb(Px.a(v), (Px.r(v) * f).toInt(), (Px.g(v) * f).toInt(), (Px.b(v) * f).toInt()) }
            else Px.withAlpha(Px.lerp(Px.withAlpha(v, 255), -1, l), Px.a(v))
        }
        val b = Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
        c.drawBitmap(b, 0f, 0f, null)
    } finally { ScratchPool.give(src); ScratchPool.give(out) }
}

/** A layer of its own that [draw] fills. */
internal inline fun Effects.made(draw: (Canvas) -> Unit): Layer { val s = tempSurface(); draw(s.canvas); return s.finish() }

/** The settings every effect has ([SharedFx]), drawn around the effect. */
internal object SharedDraw {
    private val WAVES = intArrayOf(0xFFFF3B5C.toInt(), 0xFFFFB02E.toInt(), 0xFFF7F03C.toInt(), 0xFF3BE07A.toInt(), 0xFF35C9FF.toInt(), 0xFF8A6BFF.toInt(), 0xFFFF4FD8.toInt(), 0xFFFF3B5C.toInt())

    /** The gradient of [m] over [box] at loop time [t]; [kind] as [SharedFx.GRAD]'s choices. */
    fun shader(m: VisualMod, kind: Int, box: RectF, t: Float): Shader {
        val cs = if (kind >= 4) WAVES else {
            val a = m.c("@g1"); val b = m.c("@g2"); val c = m.c("@g3")
            // there and back, so it can repeat and move without a jump
            if (Color.alpha(b) == 0) intArrayOf(a, c, a) else intArrayOf(a, b, c, b, a)
        }
        val reps = m.i("@grep").coerceIn(1, 6); val move = m.i("@gflow") * t
        val cx = box.centerX(); val cy = box.centerY()
        val still = m.i("@gflow") == 0 && reps == 1 && kind < 4
        return when (kind) {
            2 -> {
                val r = max(1f, hypot(box.width(), box.height()) / 2f)
                // one way out when it stands still: from the first to the last color
                if (still) RadialGradient(cx, cy, r, if (cs.size == 3) intArrayOf(cs[0], cs[1]) else intArrayOf(cs[0], cs[1], cs[2]), null, Shader.TileMode.CLAMP)
                else rings(cs, cx, cy, r / reps, move)
            }
            3, 5 -> {
                val step = cs.size - 1
                val ring = IntArray(step * reps + 1) { if (it == step * reps) cs[step] else cs[it % step] }
                SweepGradient(cx, cy, ring, null).apply { setLocalMatrix(Matrix().apply { setRotate(360f * move, cx, cy) }) }
            }
            else -> {
                val a = Math.toRadians(m.p("@gturn").toDouble()); val dx = cos(a).toFloat(); val dy = sin(a).toFloat()
                val half = max(1f, (kotlin.math.abs(dx) * box.width() + kotlin.math.abs(dy) * box.height()) / 2f)
                if (still) LinearGradient(cx - dx * half, cy - dy * half, cx + dx * half, cy + dy * half, if (cs.size == 3) intArrayOf(cs[0], cs[1]) else intArrayOf(cs[0], cs[1], cs[2]), null, Shader.TileMode.CLAMP)
                else {
                    val l = 2f * half / reps; val o = move * l - half
                    LinearGradient(cx + dx * o, cy + dy * o, cx + dx * (o + l), cy + dy * (o + l), cs, null, Shader.TileMode.REPEAT)
                }
            }
        }
    }

    /** Rings of [cs], [one] apart, moved outward by [move] of them. */
    private fun rings(cs: IntArray, cx: Float, cy: Float, one: Float, move: Float): Shader {
        val f = frac(move)
        // (a radial gradient cannot be moved out: its colors are, in fine steps)
        val n = 48
        val c = IntArray(n + 1) { i -> val x = frac(i / n.toFloat() - f) * (cs.size - 1); val k = x.toInt().coerceIn(0, cs.size - 2); Patterns.lerpColor(cs[k], cs[k + 1], x - k) }
        return RadialGradient(cx, cy, max(1f, one), c, null, Shader.TileMode.REPEAT)
    }

    /** What [m] drew into [c] in the colors of its gradient. */
    fun recolor(fx: Effects, m: VisualMod, ctx: ModContext, c: Canvas) {
        val kind = SharedFx.gradient(m)
        if (kind == 0) return
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        p.shader = shader(m, kind, if (m.spec.group == com.subspace.stickerlab.data.ModGroup.OVERLAY) ctx.frame else ctx.bounds, ctx.t)
        p.alpha = Math.round(m.p("@gmix").coerceIn(0f, 1f) * 255f)
        p.blendMode = BlendMode.SRC_ATOP
        c.drawRect(-fx.w.toFloat(), -fx.h.toFloat(), 2f * fx.w, 2f * fx.h, p)
    }

    /** Where [m] applies on [layer]: alpha 1 = fully; null = everywhere. */
    fun area(fx: Effects, m: VisualMod, ctx: ModContext, layer: Layer): Layer? = with(fx) {
        val u = ctx.unit; val size = m.p("@size"); val soft = m.p("@soft")
        val b = ctx.bounds
        when (SharedFx.where(m)) {
            SharedFx.EDGE, SharedFx.MIDDLE -> {
                val wide = 1f + size * 0.2f * u; val blur = max(1f, soft * 0.15f * u)
                val rim = fieldLayer(layer, ExtraKernels.Field.RIM, floatArrayOf(wide, blur), wide + blur + 2f)
                if (SharedFx.where(m) == SharedFx.EDGE) rim else inside(rim)
            }
            SharedFx.SIDE -> made { c ->
                val a = Math.toRadians(m.p("@turn") + 90.0); val dx = cos(a).toFloat(); val dy = sin(a).toFloat()
                val half = max(1f, (kotlin.math.abs(dx) * b.width() + kotlin.math.abs(dy) * b.height()) / 2f)
                val at = size * 2f - 1f; val s = max(0.004f, soft)
                fun x(k: Float) = b.centerX() + dx * half * k
                fun y(k: Float) = b.centerY() + dy * half * k
                val p = Paint(); p.shader = LinearGradient(x(at - s), y(at - s), x(at + s), y(at + s), -1, 0x00FFFFFF, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            }
            SharedFx.BRIGHT -> fieldLayer(layer, ExtraKernels.Field.BRIGHT, floatArrayOf((1f - size) - soft * 0.25f, soft * 0.5f, 0f, 1f))
            SharedFx.DARK -> fieldLayer(layer, ExtraKernels.Field.BRIGHT, floatArrayOf(size - soft * 0.25f, soft * 0.5f, 1f, 1f))
            SharedFx.COLOR -> { val cc = m.c("@wcolor"); fieldLayer(layer, ExtraKernels.Field.ONECOLOR, floatArrayOf(Color.red(cc) / 255f, Color.green(cc) / 255f, Color.blue(cc) / 255f, size * 0.7f, soft * 0.4f)) }
            SharedFx.AROUND -> made { c ->
                val at = anchorOr(ctx, m, ctx.center)
                val r = max(2f, size * 1.6f * ctx.radius); val s = soft.coerceIn(0.01f, 1f)
                val p = Paint(); p.shader = RadialGradient(at.x, at.y, r, intArrayOf(-1, -1, 0x00FFFFFF), floatArrayOf(0f, 1f - s, 1f), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            }
            else -> null
        }
    }

    /** All of the layer but [part]. */
    private fun Effects.inside(part: Layer): Layer = made { c -> c.drawColor(-1); part.draw(c, 0f, 0f, Paint().apply { blendMode = BlendMode.DST_OUT }) }

    /** [before], and [after] in its place as far as [area] (of [m]) says. */
    fun mixed(fx: Effects, m: VisualMod, before: Layer, after: Layer, area: Layer): Layer = with(fx) {
        val flip = m.p("@flip") > 0.5f
        val new = made { c ->
            after.draw(c, 0f, 0f, null)
            area.draw(c, 0f, 0f, Paint().apply { blendMode = if (flip) BlendMode.DST_OUT else BlendMode.DST_IN })
        }
        made { c ->
            before.draw(c, 0f, 0f, null)
            area.draw(c, 0f, 0f, Paint().apply { blendMode = if (flip) BlendMode.DST_IN else BlendMode.DST_OUT })
            new.draw(c, 0f, 0f, Paint().apply { blendMode = BlendMode.PLUS })
        }
    }
}

/** The colors of [layer] in one color [color], as strong as the layer's alpha times [a]. */
internal fun Effects.stain(c: Canvas, layer: Layer, color: Int, a: Float = 1f, mode: BlendMode? = null, dx: Float = 0f, dy: Float = 0f) {
    val p = Paint(Paint.FILTER_BITMAP_FLAG)
    p.colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
        0f, 0f, 0f, 0f, Color.red(color).toFloat(), 0f, 0f, 0f, 0f, Color.green(color).toFloat(), 0f, 0f, 0f, 0f, Color.blue(color).toFloat(),
        0f, 0f, 0f, Color.alpha(color) / 255f * a.coerceIn(0f, 1f), 0f,
    )))
    p.blendMode = mode
    layer.draw(c, dx, dy, p)
}
