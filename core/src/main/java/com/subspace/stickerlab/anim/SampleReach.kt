package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.RectF
import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * How far past the frame an effect reads the picture it works on (a fisheye, a peephole, a zoom
 * out, a shake…): what is below it has to be drawn that far too, or it shows an edge there.
 *
 * Nothing is listed by hand for the kernel effects: a [GenK.Warp] is asked where each pixel reads
 * from, a [GenK.Pass] is run on a small blank layer while its [Gx.sample] calls are noted. Down a
 * stack it adds up ([margins]): the effect on top needs the frame, the one below what that reads…
 * Transitions are left out (their empty outside is the point).
 */
object SampleReach {
    /** The probe's frame (px): everything is measured on this and scaled. */
    private const val N = 64
    /** Times over the loop a moving effect is asked at. */
    private const val TIMES = 8
    /** Less than this share of the frame: not worth a bigger layer. */
    private const val LEAST = 0.02f
    /** The most room, in frames on each side. */
    const val MOST = 0.5f

    /** Off: nothing is drawn past the frame for effects that read it (tests compare). */
    @Volatile var enabled = true

    /** Where the effects work, in frame shares: the element's middle, radius and box. */
    class Area(val cx: Float, val cy: Float, val radius: Float, val box: RectF, val seed: Int, val anchor: (com.subspace.stickerlab.data.AnchorRef) -> PointF? = { null }) {
        companion object {
            fun frame(seed: Int) = Area(0.5f, 0.5f, 0.5f, RectF(0f, 0f, 1f, 1f), seed)

            fun of(ctx: ModContext): Area {
                val f = ctx.frame
                val s = f.width().coerceAtLeast(1f)
                return Area(
                    (ctx.center.x - f.left) / s, (ctx.center.y - f.top) / s, ctx.radius / s,
                    RectF((ctx.bounds.left - f.left) / s, (ctx.bounds.top - f.top) / s, (ctx.bounds.right - f.left) / s, (ctx.bounds.bottom - f.top) / s),
                    ctx.seed, { ref -> ctx.anchor(ref)?.let { PointF((it.x - f.left) / s, (it.y - f.top) / s) } },
                )
            }
        }
    }

    private val cache = object : LinkedHashMap<Any, Float>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Any, Float>?) = size > 256
    }

    private fun may(m: VisualMod): Boolean {
        if (!m.on || m.opacity <= 0f) return false
        when (m.type) {
            ModType.FISHEYE, ModType.TWIRL, ModType.RIPPLE, ModType.WAVE, ModType.RGB_SPLIT, ModType.KALEIDOSCOPE -> return true
            else -> {}
        }
        if (m.spec.group == ModGroup.TRANSITION) return false
        val k = GenFx.kernel(m.type)
        return k is GenK.Warp || k is GenK.Pass
    }

    /**
     * For each effect of [mods], how far past the frame (shares of it) its result has to reach, for
     * a stack whose result has to reach [from]; [margins].last is how far the picture under the
     * stack has to. Null = no effect needs anything past the frame.
     */
    fun margins(mods: List<VisualMod>, area: () -> Area, from: Float = 0f): FloatArray? {
        if (!enabled || from <= 0f && mods.none(::may)) return null
        val a = area()
        val out = FloatArray(mods.size + 1)
        var need = from
        for (i in mods.indices.reversed()) {
            out[i] = need
            if (may(mods[i])) need = max(need, reads(mods[i], a, need))
        }
        out[mods.size] = need
        // (the picture under the stack is what the first effect reads)
        return if (need > 0f) out else null
    }

    /** How far past the frame what lies under [mods] has to be drawn (shares of the frame). */
    fun of(mods: List<VisualMod>, area: () -> Area, from: Float = 0f): Float = margins(mods, area, from)?.last() ?: from

    /** How far past the frame [m] reads when its result covers [margin] past it. */
    private fun reads(m: VisualMod, exact: Area, margin: Float): Float {
        // rounded, and asked with the rounded values: the answer never depends on what was asked before
        fun q(v: Float) = (v * 16f).roundToInt() / 16f
        val box = exact.box
        val a = Area(q(exact.cx), q(exact.cy), q(exact.radius), RectF(q(box.left), q(box.top), q(box.right), q(box.bottom)), exact.seed, exact.anchor)
        val anchor = exact.anchor(m.anchor)?.let { q(it.x) to q(it.y) }
        val key = listOf(m.type, m.params, m.colors, m.anchor, anchor, m.timing, m.offset, a.cx, a.cy, a.radius, a.box.left, a.box.top, a.box.right, a.box.bottom, margin, a.seed)
        synchronized(cache) { cache[key] }?.let { return it }
        var far = 0f
        for (k in 0 until TIMES) far = max(far, runCatching { at(m, a, margin, k / TIMES.toFloat()) }.getOrDefault(0f))
        if (far < margin + LEAST) far = if (far < LEAST) 0f else min(far, margin)
        far = min(far, MOST)
        synchronized(cache) { cache[key] = far }
        return far
    }

    private val probes = ThreadLocal<HashMap<Int, ModRenderer>>()

    private fun at(m: VisualMod, a: Area, margin: Float, t: Float): Float {
        val pad = ceil(margin * N).toInt()
        val size = N + 2 * pad
        val o = pad.toFloat()
        var far = 0f
        fun note(x: Float, y: Float) {
            // (in frame pixels of the probe)
            val d = max(max(-(x - o), x - o - N), max(-(y - o), y - o - N))
            if (d > far && d.isFinite()) far = d
        }
        fun pt(x: Float, y: Float) = PointF(o + x * N, o + y * N)
        val box = RectF(o + a.box.left * N, o + a.box.top * N, o + a.box.right * N, o + a.box.bottom * N)
        val renderers = probes.get() ?: HashMap<Int, ModRenderer>().also { probes.set(it) }
        val fx = renderers.getOrPut(size) { ModRenderer(size, size) }
        val blank = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val ctx = ModContext(
            size, size, t, N.toFloat(), BitmapLayer(blank), pt(a.cx, a.cy), a.radius * N, box,
            anchor = { ref -> a.anchor(ref)?.let { pt((it.x * 16f).roundToInt() / 16f, (it.y * 16f).roundToInt() / 16f) } },
            seed = a.seed, frame = RectF(o, o, o + N, o + N),
        )
        // the result covers this: the frame and the margin around it
        val lo = o - margin * N; val hi = o + N + margin * N
        fun over(step: Float, f: (Float, Float) -> Unit) {
            var y = lo
            while (y <= hi) {
                var x = lo
                while (x <= hi) { f(min(x, hi - 0.5f), min(y, hi - 0.5f)); x += step }
                y += step
            }
        }
        val src = FloatArray(4)
        when (m.type) {
            ModType.FISHEYE, ModType.TWIRL, ModType.RIPPLE -> {
                val c = fx.anchorOr(ctx, m, ctx.center)
                val r = max(2f, m.p("radius") * ctx.radius)
                val sp = m.i("speed")
                val pulse = if (sp == 0) 1f else 0.5f - 0.5f * cos(TAU * sp * t)
                val kind: Int; val p0: Float; val p1: Float; val p2: Float
                when (m.type) {
                    ModType.FISHEYE -> { val k = m.p("amount") * pulse; kind = Warp.BULGE; p0 = if (k >= 0f) 1f + 1.5f * k else 1f / (1f - 1.5f * k); p1 = 0f; p2 = 0f }
                    ModType.TWIRL -> { kind = Warp.TWIRL; p0 = m.p("angle") * (if (sp == 0) 1f else sin(TAU * sp * t)); p1 = 0f; p2 = 0f }
                    else -> { kind = Warp.RIPPLE; p0 = m.p("amount") * 0.03f * N; p1 = max(2f, m.p("length") * N); p2 = sp * t }
                }
                over(2f) { x, y -> if (Warp.source(kind, x, y, c.x, c.y, r, p0, p1, p2, src)) note(src[0], src[1]) }
            }
            // wedges turned around the middle: what is as far from it as the result's corner is
            ModType.KALEIDOSCOPE -> {
                val c = fx.anchorOr(ctx, m, ctx.center)
                val corner = kotlin.math.hypot(max(c.x - lo, hi - c.x), max(c.y - lo, hi - c.y)) / m.p("zoom").coerceAtLeast(0.05f)
                note(c.x - corner, c.y); note(c.x + corner, c.y); note(c.x, c.y - corner); note(c.x, c.y + corner)
            }
            ModType.WAVE -> far = margin * N + m.p("amount") * 0.06f * N
            ModType.RGB_SPLIT -> far = margin * N + m.p("amount") * 0.04f * N * 1.2f
            else -> {
                val g = Gx(fx, m, ctx)
                when (val k = GenFx.kernel(m.type)) {
                    is GenK.Warp -> {
                        val warp = k.make(g) ?: return 0f
                        over(1.5f) { x, y ->
                            val px = x - g.orgX + g.orgX; val py = y - g.orgY + g.orgY
                            src[0] = px; src[1] = py; src[2] = 1f; src[3] = 0f
                            warp.at(px, py, src)
                            if (src[2] > 0.05f && src[3] > -0.95f) note(src[0], src[1])
                        }
                    }
                    is GenK.Pass -> {
                        val pass = k.make(g) ?: return 0f
                        g.noted = ::note
                        try { pass.run(IntArray(size * size), IntArray(size * size)) } finally { g.giveBack() }
                    }
                    else -> {}
                }
            }
        }
        return far / N
    }
}
