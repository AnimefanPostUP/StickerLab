package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.PointF
import android.graphics.RectF
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.GroupFx
import com.subspace.stickerlab.data.ModBlend
import kotlin.math.abs
import kotlin.math.max

/** How the beams and pools of light of [GenReg.spotlightFx] look while an effect with [GroupFx.BEAM] / [GroupFx.POOL] is drawn. */
internal class LightLook(val beam: Int, val stripes: Int, val pool: Int, val t: Float) {
    companion object {
        private val current = ThreadLocal<LightLook?>()
        val now: LightLook? get() = current.get()
        inline fun <T> during(look: LightLook?, draw: () -> T): T {
            if (look == null) return draw()
            val was = swap(look)
            try { return draw() } finally { swap(was) }
        }
        fun swap(to: LightLook?): LightLook? { val was = current.get(); current.set(to); return was }
    }
}

/**
 * Draws [m] with the settings its kind of effect shares ([GroupFx]): around the effect's own drawing, the same for the CPU
 * and the GPU. The effect itself knows nothing of them.
 */
internal fun Effects.drawGrouped(m: Effect, ctx0: EffectContext, c: Canvas): Effects.Out {
    val now = GroupFx.time(m, ctx0.t)
    val ctx = if (now == ctx0.t) ctx0 else ctx0.withTime(now)
    val colors = GroupFx.colors(m, ctx.t)
    val lit = GroupFx.burning(m, ctx.t)
    // a spotlight on a dark stage: only the lamp goes out, the stage stays dark
    val stage = lit < 0.999f && m.type.name.startsWith("SPOT_") && m.spec.param("dark") != null && m.spec.param("amount") != null
    val own = GroupFx.plain(m).let { if (colors == null) it else it.copy(colors = it.colors + colors) }.let { if (!stage) it else it.copy(params = it.params + ("amount" to it.p("amount") * lit)) }
    fun set(key: String) = m.params[key]?.let { it != 0f } == true
    val look = if (set(GroupFx.BEAM) || set(GroupFx.POOL)) LightLook(m.i(GroupFx.BEAM), m.i(GroupFx.STRIPES).coerceAtLeast(2), m.i(GroupFx.POOL), ctx.t) else null
    val burn = if (stage) 1f else lit
    val turn = if (set(GroupFx.TURN)) m.p(GroupFx.TURN) else 0f
    val flip = set(GroupFx.FLIP)
    val cells = if (m.params[GroupFx.CELLS] != null) m.i(GroupFx.CELLS).coerceIn(1, 4) else 1
    val blur = if (set(GroupFx.BLUR)) m.p(GroupFx.BLUR) else 0f
    val apart = if (set(GroupFx.APART)) m.p(GroupFx.APART) else 0f
    val behind = if (set(GroupFx.BEHIND)) m.i(GroupFx.BEHIND) else 0
    val wanders = set(GroupFx.WANDER)
    return LightLook.during(look) {
        // only its time, its colors, its light's look: drawn as it always is
        if (burn >= 0.999f && turn == 0f && !flip && cells == 1 && blur == 0f && apart == 0f && behind == 0 && !wanders) return@during draw(own, ctx, c)
        val replaces = blendFor(m) == ModBlend.REPLACE
        // (what is cut to the element's shape on its own is so here too)
        var cut = false
        // the effect at loop time [t] on a layer of its own; null = it draws nothing then
        fun shot(t: Float): Layer? {
            var at = if (t == ctx.t) ctx else ctx.withTime(t)
            if (wanders) GroupFx.wandered(m, t)?.let { (x, y) -> at = at.slid(x * at.unit, y * at.unit) }
            fun one(e: EffectContext): Layer? {
                if (turn != 0f || flip) {
                    var o = Effects.Out.NONE
                    val l = made { o = drawFree(own, turn, e, it, flip) }
                    if (nestedOut != Effects.Out.DRAWN_NO_CLIP) cut = true
                    return if (o == Effects.Out.NONE) null else l
                }
                val l = only(own, e)
                if (nestedOut != Effects.Out.DRAWN_NO_CLIP) cut = true
                return if (drewNothing) null else l
            }
            if (cells == 1) return one(at)
            val b = at.bounds
            return made { cc ->
                for (j in 0 until cells) for (i in 0 until cells) {
                    val r = RectF(b.left + b.width() * i / cells, b.top + b.height() * j / cells, b.left + b.width() * (i + 1) / cells, b.top + b.height() * (j + 1) / cells)
                    val l = one(at.inCell(r, cells)) ?: ctx.layer
                    cc.save()
                    // (those at the rim go on outside the box)
                    cc.clipRect(if (i == 0) -1f else r.left, if (j == 0) -1f else r.top, if (i == cells - 1) w + 1f else r.right, if (j == cells - 1) h + 1f else r.bottom)
                    l.draw(cc, 0f, 0f, null)
                    cc.restore()
                }
            }
        }
        fun orAsItIs(l: Layer?): Layer? = l ?: if (replaces) ctx.layer else null
        val pace = max(1, if (m.spec.param("speed") != null) abs(m.i("speed")) else 1)
        fun smeared(t: Float): Layer? {
            if (blur == 0f) return orAsItIs(shot(t))
            val n = if (apart > 0f) 5 else 8
            return made { cc -> for (k in 0 until n) orAsItIs(shot(t - blur * 0.1f / pace * k / (n - 1f)))?.draw(cc, 0f, 0f, paintOf(BlendMode.PLUS, 1f / n)) }
        }
        val out = if (apart == 0f) smeared(ctx.t) else made { cc -> for (k in 0..2) smeared(ctx.t - (k - 1f) * apart * 0.05f / pace)?.draw(cc, 0f, 0f, channel(k)) }
        if (out == null) return@during Effects.Out.NONE
        if (behind != 0) when (behind) {
            1 -> softened(ctx.layer, 0.06f * ctx.unit).draw(c, about(ctx, 1.25f), paintOf())
            2 -> ctx.layer.draw(c, about(ctx, 1f), paintOf().also { it.colorFilter = DARK })
            else -> ctx.layer.draw(c, 0f, 0f, paintOf())
        }
        if (burn >= 0.999f) out.draw(c, 0f, 0f, paintOf())
        else {
            // a light that darkens the rest too goes back to the picture as it was
            if (replaces) ctx.layer.draw(c, 0f, 0f, paintOf(null, 1f - burn))
            out.draw(c, 0f, 0f, paintOf(if (replaces) BlendMode.PLUS else null, burn))
        }
        drewFar()
        if (cut) Effects.Out.DRAWN else Effects.Out.DRAWN_NO_CLIP
    }
}

private val DARK = ColorMatrixColorFilter(ColorMatrix().apply { setScale(0.28f, 0.28f, 0.28f, 1f) })
private fun about(ctx: EffectContext, by: Float) = Matrix().apply { setScale(by, by, ctx.bounds.centerX(), ctx.bounds.centerY()) }

/** The same context with where the effect works moved by ([dx], [dy]) pixels; the picture stays. */
private fun EffectContext.slid(dx: Float, dy: Float) = placed(RectF(bounds).apply { offset(dx, dy) }, radius, unit) { PointF(it.x + dx, it.y + dy) }

/** The same context with cell [r] (one of [n] × [n]) as the element's box, everything in it that much smaller. */
private fun EffectContext.inCell(r: RectF, n: Int): EffectContext {
    val b = bounds
    return placed(r, radius / n, unit / n) { PointF(r.left + (it.x - b.left) / n, r.top + (it.y - b.top) / n) }
}
