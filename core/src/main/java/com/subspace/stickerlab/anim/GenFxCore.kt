package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.ColorSpec
import com.subspace.stickerlab.data.DirSpec
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectSpec
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The fourth set of effects (200, see GenFx*.kt): each is a small kernel run by one shared engine
 * instead of drawing code of its own. A kernel is one of six kinds: a color per pixel ([GenK.Recolor]),
 * a pixel taken from another place ([GenK.Warp]), a visibility per pixel ([GenK.Mask]), an overlay
 * computed at a lower resolution ([GenK.Field]), a free pixel pass ([GenK.Pass]) or canvas drawing
 * ([GenK.Draw]). Each kernel's maker runs once per frame (reads the settings, prepares tables) and
 * returns the per-pixel function, or null when the effect does nothing at these settings.
 * Everything that moves repeats a whole number of times per loop, so the loop stays seamless.
 */

fun interface PixFn { fun at(c: Int, x: Int, y: Int): Int }

/** Fills [o] with the source point (o[0], o[1], layer pixels); o[2] = alpha factor (starts 1), o[3] = light added (−1..1, starts 0). */
fun interface WarpFn { fun at(x: Float, y: Float, o: FloatArray) }

fun interface MaskFn { fun at(x: Float, y: Float): Float }

/** An overlay color (straight ARGB) at a point of the layer (pixels). */
fun interface FieldFn { fun at(x: Float, y: Float): Int }

fun interface PassFn { fun run(src: IntArray, dst: IntArray) }

/**
 * A pass that also has a native (Rust) version (app/src/main/rust/src/passes.rs, pass [id]): run
 * there with the per-frame values [ints] and [floats] when the native core is available, on the
 * layer's own pixels (no frame arrays on the Java heap); else [kotlin], which stays the reference.
 */
class NativePass(val id: Int, val ints: IntArray, val floats: FloatArray, private val kotlin: PassFn) : PassFn {
    override fun run(src: IntArray, dst: IntArray) = kotlin.run(src, dst)

    companion object {
        // keep in step with passes.rs
        const val ENAMEL_PIN = 101
    }
}

sealed class GenK {
    class Recolor(val make: Gx.() -> PixFn?) : GenK()
    /** [turn]: how far the whole warp is turned (degrees); null = no turning and shading by the engine ([warpT]). */
    class Warp(val make: Gx.() -> WarpFn?, val turn: (Gx.() -> Float)? = null) : GenK()
    class Mask(val make: Gx.() -> MaskFn?) : GenK()
    class Field(val res: Int, val make: Gx.() -> FieldFn?) : GenK()
    class Pass(val make: Gx.() -> PassFn?) : GenK()
    class Draw(val f: Gx.(c: Canvas, p: Paint) -> Boolean) : GenK()
}

class GenDef(val spec: EffectSpec, val k: GenK)

/** What a generated effect sees while it runs, with the helpers kernels share. */
class Gx(
    val fx: Effects, val m: Effect, val ctx: EffectContext,
    /** Where the frame starts in the layer (pixels): patterns are placed from here, not from the layer's 0,0. */
    val orgX: Int = ctx.frame.left.roundToInt(),
    val orgY: Int = ctx.frame.top.roundToInt(),
) {
    /** Arrays borrowed from the [ScratchPool] during a pass; given back by [giveBack] after it. */
    val lent = ArrayList<Any>(2)

    /** Borders: the "Cut off outside" shape [endBlend] masks with, and the layer it closes. */
    var cutMask: android.graphics.Path? = null
    /** Borders: the cut the border drawn last made, for the one who draws the element apart ([gradientBorder]). */
    var cutDone: android.graphics.Path? = null
    var cutLayer = -1
    /** Whose outline is followed ([contours]) when this draws over nothing ([gradientBorder]); null = the layer's own. */
    var outlined: Layer? = null

    fun giveBack() {
        for (a in lent) when (a) { is IntArray -> ScratchPool.give(a); is FloatArray -> ScratchPool.give(a) }
        lent.clear()
    }

    /** The one layer of copies to draw ([CopyDepth]; 0 = what is not a copy); null = everything. */
    val only: Int? = m.params[NodeCopies.PASS]?.toInt()
    /** False for the copies of layer [k] while another layer is drawn. */
    fun own(k: Int) = only == null || only == k
    /** The element itself is drawn: not among its copies, and not when only those are to be seen ([CopyDepth.HIDE]). */
    val itself = own(0) && !CopyDepth.hides(m)

    val w = fx.w
    val h = fx.h
    val t = ctx.t
    val u = ctx.unit.coerceAtLeast(1f)
    /**
     * Where a grid of [period] px cells begins in the layer (0 or less) so that the frame's 0,0
     * ([org]: [orgX] or [orgY]) is a corner of it.
     */
    fun gridStart(org: Int, period: Int): Int = Math.floorMod(org, period).let { if (it == 0) 0 else it - period }

    /** "speed" as set (can be negative) and its size (at least 1). */
    val sp = m.i("speed")
    val n = abs(sp).coerceAtLeast(1)
    val ctr: PointF = fx.anchorOr(ctx, m, ctx.center)
    val cx = ctr.x
    val cy = ctr.y
    val rad = ctx.radius.coerceAtLeast(1f)
    val bounds: RectF = if (ctx.bounds.width() > 1f && ctx.bounds.height() > 1f) ctx.bounds else RectF(0f, 0f, w.toFloat(), h.toFloat())
    val frame: RectF = ctx.frame
    /**
     * The frame together with what the camera sees past it ([EffectContext.view], at most three
     * frames to each side), for weather that draws itself across all of it; null = only the frame.
     */
    val seen: RectF? get() = ctx.view?.let { v ->
        val f = ctx.frame
        RectF(
            v.left.coerceIn(f.left - 3 * f.width(), f.left), v.top.coerceIn(f.top - 3 * f.height(), f.top),
            v.right.coerceIn(f.right, f.right + 3 * f.width()), v.bottom.coerceIn(f.bottom, f.bottom + 3 * f.height()),
        )
    }
    val seed = m.i("seed") * 7919 + ctx.seed * 31 + 17
    val amt = m.p("amount")

    fun p(k: String) = m.p(k)
    fun i(k: String) = m.i(k)
    fun col(k: String) = m.c(k)

    /** The anchor, or the point at ([fx], [fy]) of the element's bounds (0..1 each) by default. */
    fun anchorAt(fx0: Float, fy0: Float): PointF =
        if (m.anchor.mode == AnchorMode.DEFAULT) PointF(bounds.left + bounds.width() * fx0, bounds.top + bounds.height() * fy0)
        else ctx.anchor(m.anchor) ?: PointF(bounds.left + bounds.width() * fx0, bounds.top + bounds.height() * fy0)

    // ---- time ---------------------------------------------------------------------------------------

    /** How far a transition is shown (0..1) and whether it is coming in. */
    val rev: Pair<Float, Boolean> by lazy { revAs ?: revealOf(t, sp, m.p("hold")) }
    /** Stands in for [rev] when set before it is first read (a wipe run inside out, [wipeView]). */
    var revAs: Pair<Float, Boolean>? = null

    /** 0..1 and back [k] times per loop (1 when [k] is 0: steady). */
    fun pulse(k: Int = sp) = if (k == 0) 1f else 0.5f - 0.5f * cos(TAU * k * t)

    /** sin of [k] whole turns per loop plus [ph] turns. */
    fun osc(k: Int, ph: Float = 0f) = sin(TAU * (k * t + ph))

    /** Which of [steps] equal parts of the loop this is. */
    fun step(steps: Int) = (fr(t) * steps.coerceAtLeast(1)).toInt()

    /** Smooth looping noise over time: −1..1, [k] wobbles per loop, [s] picks which. */
    fun tnoise(k: Int, s: Float): Float =
        (sin(TAU * (k * t + s)) * 0.6f + sin(TAU * (2 * k * t + s * 2.3f)) * 0.3f + sin(TAU * (3 * k * t + s * 4.1f)) * 0.1f)

    // ---- math ---------------------------------------------------------------------------------------

    fun fr(v: Float) = v - floor(v)
    fun cl(v: Float) = if (v < 0f) 0f else if (v > 1f) 1f else v
    fun sm(e0: Float, e1: Float, v: Float): Float { val k = cl((v - e0) / (e1 - e0)); return k * k * (3f - 2f * k) }
    fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f
    fun hash(a: Int, b: Int = 0, c: Int = 0) = hash01(a, b, c + seed)
    fun noise(x: Float, y: Float, s: Int = 0) = Px.noise(x, y, seed + s)
    fun fbm(x: Float, y: Float, s: Int = 0) = Px.fbm(x, y, seed + s)
    /** Noise that loops over time: sampled on a circle ([k] turns per loop) in a second noise plane. */
    fun loopNoise(x: Float, y: Float, k: Int, r: Float = 1.5f, s: Int = 0): Float {
        val a = TAU * k * t
        return Px.noise(x + r * cos(a), y + r * sin(a), seed + s)
    }
    fun easeOutBack(v: Float): Float { val k = cl(v) - 1f; return 1f + k * k * (2.7f * k + 1.7f) }

    /** Distance to the nearest of jittered points in cells of [size] px: (nearest, second nearest − nearest, id 0..1). */
    private val vo = FloatArray(3)
    fun vor(x: Float, y: Float, size: Float, s: Int = 0): FloatArray {
        val gx = x / size; val gy = y / size
        val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
        var f1 = 9f; var f2 = 9f; var id = 0f
        for (j in -1..1) for (k in -1..1) {
            val ax = ix + k; val ay = iy + j
            val px = ax + 0.15f + 0.7f * hash(ax, ay, s); val py = ay + 0.15f + 0.7f * hash(ax, ay, s + 1)
            val d = sqrt((gx - px) * (gx - px) + (gy - py) * (gy - py))
            if (d < f1) { f2 = f1; f1 = d; id = hash(ax, ay, s + 2) } else if (d < f2) f2 = d
        }
        vo[0] = f1; vo[1] = f2 - f1; vo[2] = id
        return vo
    }

    // ---- colors -------------------------------------------------------------------------------------

    fun A(c: Int) = c ushr 24
    fun R(c: Int) = (c shr 16) and 0xFF
    fun G(c: Int) = (c shr 8) and 0xFF
    fun B(c: Int) = c and 0xFF
    fun rf(c: Int) = R(c) / 255f
    fun gf(c: Int) = G(c) / 255f
    fun bf(c: Int) = B(c) / 255f
    fun lum(c: Int) = (0.299f * R(c) + 0.587f * G(c) + 0.114f * B(c)) / 255f

    /** A color from 0..1 channels (clamped) with alpha [a] (0..255). */
    fun rgb(a: Int, r: Float, g: Float, b: Float): Int {
        fun ch(v: Float) = (v * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (a.coerceIn(0, 255) shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }

    /** [c]'s color moved toward [to]'s by [f], keeping [c]'s alpha. */
    fun mixRgb(c: Int, to: Int, f: Float): Int {
        if (f <= 0f) return c
        val k = cl(f)
        return rgb(A(c), lerp(rf(c), rf(to), k), lerp(gf(c), gf(to), k), lerp(bf(c), bf(to), k))
    }

    fun mix(a: Int, b: Int, f: Float) = Px.lerp(a, b, f)

    fun withA(c: Int, a: Int) = (a.coerceIn(0, 255) shl 24) or (c and 0xFFFFFF)

    /** [c] with its alpha scaled by [f]. */
    fun fade(c: Int, f: Float) = withA(c, (A(c) * cl(f) + 0.5f).toInt())

    /** Saturation scaled by [k] (0 = gray, 1 = as is, more = stronger). */
    fun sat(c: Int, k: Float): Int {
        val l = lum(c)
        return rgb(A(c), l + (rf(c) - l) * k, l + (gf(c) - l) * k, l + (bf(c) - l) * k)
    }

    /** Hue turned by [deg] degrees (luminance about kept). */
    fun hueRot(c: Int, deg: Float): Int {
        if (deg == 0f) return c
        val a = Math.toRadians(deg.toDouble())
        val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
        val r = rf(c); val g = gf(c); val b = bf(c)
        return rgb(
            A(c),
            r * (0.213f + ca * 0.787f - sa * 0.213f) + g * (0.715f - ca * 0.715f - sa * 0.715f) + b * (0.072f - ca * 0.072f + sa * 0.928f),
            r * (0.213f - ca * 0.213f + sa * 0.143f) + g * (0.715f + ca * 0.285f + sa * 0.140f) + b * (0.072f - ca * 0.072f - sa * 0.283f),
            r * (0.213f - ca * 0.213f - sa * 0.787f) + g * (0.715f - ca * 0.715f + sa * 0.715f) + b * (0.072f + ca * 0.928f + sa * 0.072f),
        )
    }

    /** Hue, saturation and value of [c] (each 0..1) into [o]. */
    fun hsv(c: Int, o: FloatArray): FloatArray {
        val r = rf(c); val g = gf(c); val b = bf(c)
        val mx = max(r, max(g, b)); val mn = min(r, min(g, b)); val d = mx - mn
        var hh = when {
            d < 1e-5f -> 0f
            mx == r -> ((g - b) / d) / 6f
            mx == g -> ((b - r) / d + 2f) / 6f
            else -> ((r - g) / d + 4f) / 6f
        }
        if (hh < 0f) hh += 1f
        o[0] = hh; o[1] = if (mx <= 0f) 0f else d / mx; o[2] = mx
        return o
    }

    /** A color from hue, saturation, value (0..1 each, hue wraps) with alpha [a]. */
    fun fromHsv(hh: Float, s: Float, v: Float, a: Int = 255): Int {
        val hx = fr(hh) * 6f
        val k = floor(hx).toInt(); val f = hx - k
        val vv = cl(v); val ss = cl(s)
        val p0 = vv * (1f - ss); val q = vv * (1f - ss * f); val tt = vv * (1f - ss * (1f - f))
        return when (k % 6) {
            0 -> rgb(a, vv, tt, p0); 1 -> rgb(a, q, vv, p0); 2 -> rgb(a, p0, vv, tt)
            3 -> rgb(a, p0, q, vv); 4 -> rgb(a, tt, p0, vv); else -> rgb(a, vv, p0, q)
        }
    }

    /** Distance (0..0.5) between two hues on the circle. */
    fun hueDist(a: Float, b: Float): Float { val d = abs(a - b) % 1f; return min(d, 1f - d) }

    /** Value [v] (0..1) through a 3-color gradient. */
    fun grad3(v: Float, a: Int, b: Int, c: Int): Int = if (v < 0.5f) mix(a, b, v * 2f) else mix(b, c, v * 2f - 2f * 0.5f)

    // ---- shapes from the alpha ------------------------------------------------------------------------

    /**
     * How far (in bevels) an inflated surface is smoothed: the distance to an uneven outline has a fold
     * running in from every bump of it, and a ridge down the middle of every arm.
     */
    fun puffSoft(): Float = 0.05f + 0.6f * p("smooth")

    /** A height 0..1 per pixel that rises over [bevel] px from the shape's edge (round = a dome profile). */
    fun heightOf(src: IntArray, bevel: Float, round: Boolean = true, soft: Float = 0.15f): FloatArray {
        val d = Px.distance(src, w, h, cap = bevel * 1.5f + 2f)
        val b = bevel.coerceAtLeast(1f)
        for (i in d.indices) {
            val k = cl(d[i] / b)
            d[i] = if (round) sqrt(1f - (1f - k) * (1f - k)) else k
        }
        return Px.blur(d, w, h, max(1, (b * soft).roundToInt()))
    }

    private val nrm = FloatArray(3)

    /** The surface normal of height map [hg] (scaled by [depth] px) at a pixel: x, y, z (unit). */
    fun normal(hg: FloatArray, x: Int, y: Int, depth: Float): FloatArray {
        val xl = hg[y * w + max(0, x - 1)]; val xr = hg[y * w + min(w - 1, x + 1)]
        val yu = hg[max(0, y - 1) * w + x]; val yd = hg[min(h - 1, y + 1) * w + x]
        val nx = (xl - xr) * depth * 0.5f; val ny = (yu - yd) * depth * 0.5f
        val l = sqrt(nx * nx + ny * ny + 1f)
        nrm[0] = nx / l; nrm[1] = ny / l; nrm[2] = 1f / l
        return nrm
    }

    /** Diffuse light (0..1) and a specular highlight of [power] for a normal and a light at [deg] degrees (screen, 0 = right). */
    fun diffuse(nv: FloatArray, deg: Float, elev: Float = 0.7f): Float {
        val a = Math.toRadians(deg.toDouble())
        val lx = cos(a).toFloat() * sqrt(1f - elev * elev); val ly = sin(a).toFloat() * sqrt(1f - elev * elev)
        return max(0f, nv[0] * lx + nv[1] * ly + nv[2] * elev)
    }

    fun specular(nv: FloatArray, deg: Float, power: Float, elev: Float = 0.7f): Float {
        val a = Math.toRadians(deg.toDouble())
        val lx = cos(a).toFloat() * sqrt(1f - elev * elev); val ly = sin(a).toFloat() * sqrt(1f - elev * elev)
        // half vector between the light and the viewer (0, 0, 1)
        var hx = lx; var hy = ly; var hz = elev + 1f
        val hl = sqrt(hx * hx + hy * hy + hz * hz); hx /= hl; hy /= hl; hz /= hl
        val d = max(0f, nv[0] * hx + nv[1] * hy + nv[2] * hz)
        return Math.pow(d.toDouble(), power.toDouble()).toFloat()
    }

    /** The average color (alpha weighted) of the [s] × [s] block at ([x0], [y0]); alpha = coverage. */
    fun blockAvg(src: IntArray, x0: Int, y0: Int, s: Int, high: Int = s): Int {
        var sa = 0f; var sr = 0f; var sg = 0f; var sb = 0f; var cnt = 0
        val st = max(1, s / 6); val su = max(1, high / 6)
        var yy = y0
        while (yy < min(h, y0 + high)) {
            var xx = x0
            while (xx < min(w, x0 + s)) {
                if (xx >= 0 && yy >= 0) {
                    val v = src[yy * w + xx]; val al = A(v).toFloat()
                    sa += al; sr += R(v) * al; sg += G(v) * al; sb += B(v) * al
                }
                cnt++
                xx += st
            }
            yy += su
        }
        if (sa <= 0.5f || cnt == 0) return 0
        return (((sa / cnt).roundToInt().coerceIn(0, 255)) shl 24) or ((sr / sa).roundToInt().coerceIn(0, 255) shl 16) or
            ((sg / sa).roundToInt().coerceIn(0, 255) shl 8) or (sb / sa).roundToInt().coerceIn(0, 255)
    }

    fun at(src: IntArray, x: Int, y: Int) = if (x in 0 until w && y in 0 until h) src[y * w + x] else 0
    /** Told where each [sample] reads, while [SampleReach] asks. */
    var noted: ((Float, Float) -> Unit)? = null
    fun sample(src: IntArray, x: Float, y: Float): Int { noted?.invoke(x, y); return Px.sample(src, w, h, x, y) }

    // ---- drawing ----------------------------------------------------------------------------------

    fun star(path: Path, x: Float, y: Float, r: Float, points: Int = 5, inner: Float = 0.45f, turn: Float = 0f) {
        if (OwnShape.instead("star", path, x, y, r, turn)) return
        path.reset()
        for (k in 0 until points * 2) {
            val a = -PIF / 2f + turn + PIF * k / points
            val rr = if (k % 2 == 0) r else r * inner
            val px = x + rr * cos(a); val py = y + rr * sin(a)
            if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }

    fun heart(path: Path, x: Float, y: Float, s: Float) {
        if (OwnShape.instead("heart", path, x, y, s)) return
        path.reset()
        path.moveTo(x, y + s * 0.9f)
        path.cubicTo(x - s * 1.4f, y - s * 0.1f, x - s * 0.6f, y - s * 1.1f, x, y - s * 0.35f)
        path.cubicTo(x + s * 0.6f, y - s * 1.1f, x + s * 1.4f, y - s * 0.1f, x, y + s * 0.9f)
        path.close()
    }

    /** A cartoon cloud of circles around ([x], [y]), [s] wide. */
    fun cloud(c: Canvas, p: Paint, x: Float, y: Float, s: Float) {
        c.drawCircle(x, y, s * 0.28f, p)
        c.drawCircle(x - s * 0.28f, y + s * 0.08f, s * 0.2f, p)
        c.drawCircle(x + s * 0.28f, y + s * 0.06f, s * 0.22f, p)
        c.drawRoundRect(x - s * 0.45f, y + s * 0.02f, x + s * 0.48f, y + s * 0.26f, s * 0.13f, s * 0.13f, p)
    }

    /** Text centered at ([x], [y]) with an outline ([edge] alpha 0 = none). */
    fun text(c: Canvas, p: Paint, s: String, x: Float, y: Float, size: Float, fill: Int, edge: Int = 0, bold: Boolean = true, mono: Boolean = false) {
        if (s.isEmpty() || size < 1f) return
        p.reset(); p.isAntiAlias = true
        p.textSize = size
        p.typeface = if (mono) Typeface.MONOSPACE else Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        p.textAlign = Paint.Align.CENTER
        val base = y - (p.ascent() + p.descent()) / 2f
        if (A(edge) > 0) {
            p.style = Paint.Style.STROKE; p.strokeWidth = size * 0.14f; p.strokeJoin = Paint.Join.ROUND; p.color = edge
            c.drawText(s, x, base, p)
        }
        p.style = Paint.Style.FILL; p.color = fill
        c.drawText(s, x, base, p)
    }

    fun fill(p: Paint, color: Int): Paint { p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = color; return p }

    /** The "Line thickness" setting (×, 1 when the effect has none): every [stroke] and [lineW] is scaled by it. */
    val lineMul: Float = if (m.spec.param("lineW") != null) m.p("lineW") else 1f
    /** The "Line softness" setting (0..1, 0 when the effect has none): blurs the lines drawn by [stroke]. */
    val lineSoft: Float = if (m.spec.param("lineSoft") != null) m.p("lineSoft") else 0f

    /** [width] (pixels) as set by the effect's "Line thickness". For effects that set `strokeWidth` themselves. */
    fun lineW(width: Float): Float = width * lineMul

    fun stroke(p: Paint, color: Int, width: Float): Paint {
        val wd = width * lineMul
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.color = color
        p.strokeWidth = wd; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        if (lineSoft > 0.01f) p.maskFilter = android.graphics.BlurMaskFilter(max(0.5f, (wd * 0.5f + u * 0.004f) * lineSoft * 3f), android.graphics.BlurMaskFilter.Blur.NORMAL)
        return p
    }
}

/** The generated effects (fourth to seventh set): their specs and kernels, built once. */
object GenFx {
    private val defs: List<GenDef> by lazy {
        GenReg().apply {
            colorFx(); filterFx(); stylizeFx(); materialFx(); lightFx(); distortFx(); cameraFx(); transitionFx()
            overlayFx(); reactionFx(); memeFx(); fifthFx(); decalFx(); decalFx2(); decalFx3(); decalFx4(); decalFx5(); decalFx6()
            fireFx(); smearFx(); borderFx(); eleventhFxA(); eleventhFxB(); twelfthFxA(); twelfthFxB()
            thirteenthFxA(); thirteenthFxB(); thirteenthFxC(); thirteenthFxD(); fourteenthFxA(); fourteenthFxB(); fourteenthFxC(); fourteenthFxD(); fifteenthFx()
            seventeenthFxA(); seventeenthFxB(); seventeenthFxC(); seventeenthFxD(); seventeenthFxE(); eighteenthFx(); spotlightFx(); laserFx()
            extFx()
        }.out
    }
    private val byType: Map<EffectType, GenDef> by lazy { defs.associateBy { it.spec.type } }

    val specs: List<EffectSpec> get() = defs.map { it.spec }

    /** The ones that work pixel by pixel (Performance mode skips them in the preview). */
    val heavy: Set<EffectType> by lazy { defs.filter { it.k !is GenK.Draw && it.k !is GenK.Recolor }.map { it.spec.type }.toSet() }

    fun kernel(t: EffectType): GenK? = byType[t]?.k
}

/** Collects the generated effects with the slider helpers of the spec files. */
class GenReg {
    val out = ArrayList<GenDef>(200)

    fun f(key: String, label: String, min: Float, max: Float, def: Float, track: TrackHint = TrackHint.PLAIN, format: String? = null) =
        ParamSpec(key, label, min, max, def, ParamKind.FLOAT, track = track, format = format)
    fun n(key: String, label: String, min: Int, max: Int, def: Int, track: TrackHint = TrackHint.SPEED) =
        ParamSpec(key, label, min.toFloat(), max.toFloat(), def.toFloat(), ParamKind.INT, track = track, format = "%.0f")
    fun ch(key: String, label: String, def: Int, vararg options: String) =
        ParamSpec(key, label, 0f, (options.size - 1).toFloat(), def.toFloat(), ParamKind.CHOICE, options.toList())
    fun b(key: String, label: String, def: Boolean) = ParamSpec(key, label, 0f, 1f, if (def) 1f else 0f, ParamKind.BOOL)
    fun col(key: String, label: String, def: Long) = ColorSpec(key, label, def.toInt())
    fun amount(label: String = "Strength", def: Float = 0.7f, track: TrackHint = TrackHint.PLAIN) = f("amount", label, 0f, 1f, def, track)
    fun speed(label: String = "Speed", min: Int = 0, max: Int = 8, def: Int = 1) = n("speed", label, min, max, def)
    fun ang(key: String = "angle", label: String = "Angle", def: Float = 45f) = f(key, label, -180f, 180f, def, TrackHint.ANGLE, "%.0f°")
    fun size(label: String = "Size", def: Float = 0.4f) = f("size", label, 0f, 1f, def, TrackHint.WIDTH)
    fun seed() = n("seed", "Seed", 0, 99, 1, TrackHint.PLAIN)
    fun hold(def: Float = 0.4f) = f("hold", "Hold", 0f, 0.9f, def, TrackHint.WIDTH)
    fun soft(def: Float = 0.2f) = f("soft", "Soft edge", 0f, 1f, def, TrackHint.SOFTNESS)
    /** The two settings of any effect that draws lines (see [Gx.stroke]): how thick they are, how soft. */
    fun lineW() = f("lineW", "Line thickness", 0.2f, 4f, 1f, TrackHint.WIDTH, "×%.2f")
    fun lineSoft() = f("lineSoft", "Line softness", 0f, 1f, 0f, TrackHint.SOFTNESS)
    /** The direction choice of the fire, glow and smear effects ([com.subspace.stickerlab.data.FLAME_DIR]); [def] = the option at first. */
    fun dir(def: Int = 0) = listOf(
        ch("dir", "Direction", def, "Up", "Down", "Left", "Right", "Free"),
        ParamSpec("rot", "Rotation", -180f, 180f, 0f, ParamKind.FLOAT, track = TrackHint.ANGLE, format = "%.0f°", visible = { k -> Math.round(k("dir")) == 4 }),
    )
    /** The parameters every transition has. */
    fun reveal(vararg more: ParamSpec) = listOf(speed("Times / loop", 1, 4, 1), hold()) + more.toList()

    fun fx(
        type: EffectType, label: String, group: EffectGroup, description: String, params: List<ParamSpec>, k: GenK,
        colors: List<ColorSpec> = emptyList(), blend: ModBlend = ModBlend.REPLACE, clip: Boolean = true,
        anchor: String? = null, text: String? = null, direction: DirSpec? = null,
    ) {
        out += GenDef(EffectSpec(type, label, group, params, colors, text, blend, clip, anchor, description, direction), k)
    }

    fun recolor(make: Gx.() -> PixFn?) = GenK.Recolor(make)
    fun warp(make: Gx.() -> WarpFn?) = GenK.Warp(make)
    fun mask(make: Gx.() -> MaskFn?) = GenK.Mask(make)
    fun field(res: Int = 200, make: Gx.() -> FieldFn?) = GenK.Field(res, make)
    fun pass(make: Gx.() -> PassFn?) = GenK.Pass(make)
    fun draw(f: Gx.(c: Canvas, p: Paint) -> Boolean) = GenK.Draw(f)
}

/** Red of [r], green of [g] and blue of [b] in one, as much as each covers. */
internal fun Gx.split(r: Int, g: Int, b: Int): Int {
    val a = maxOf(A(r), A(g), A(b))
    return if (a == 0) 0 else rgb(a, rf(r) * A(r) / a, gf(g) * A(g) / a, bf(b) * A(b) / a)
}

/** Runs a generated effect (null-safe: an unknown type draws nothing). */
fun Effects.drawGen(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val k = GenFx.kernel(m.type) ?: return Effects.Out.NONE
    // lasers and spotlights place themselves
    val own = m.type.name.startsWith("LASER_") || m.type.name.startsWith("SPOT_")
    var g = if (own) Gx(this, m, ctx, 0, 0) else Gx(this, m, ctx)
    // kernels asked place by place get places counted from the frame ([EffectContext.atFrame]);
    // passes and drawings work on the layer's own pixels
    var kx = 0; var ky = 0
    if ((g.orgX != 0 || g.orgY != 0) && k !is GenK.Pass && k !is GenK.Draw) {
        kx = g.orgX; ky = g.orgY
        g = Gx(this, m, ctx.atFrame(), kx, ky)
    }
    return when (k) {
        is GenK.Recolor -> {
            val f = k.make(g) ?: return Effects.Out.NONE
            if (this is GpuEffects && collecting) return gives(GpuRecolors.part(m.type, g))
            if (this is GpuEffects && GpuFast.ends) GpuRecolors.part(m.type, g)?.let { if (whole("recolor ${m.type.name.lowercase()}", it.src, ctx.layer, c, setup = it.set)) return Effects.Out.DRAWN }
            if (this is GpuEffects) GpuRecolors.recolor(m.type, g)?.let { drawLinked(ctx.layer, it, c, onIt = true); return Effects.Out.DRAWN }
            pixelOp(ctx, c) { src, dst ->
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val s = src[row + x]
                        if (s ushr 24 == 0) continue
                        dst[row + x] = f.at(s, x - kx, y - ky)
                    }
                }
            }
        }
        is GenK.Warp -> {
            val f = k.make(g) ?: return Effects.Out.NONE
            // ported to the GPU: no copy of the layer back to the CPU
            if (this is GpuEffects) GpuPorts.warp(m.type, g)?.let { drawLinked(ctx.layer, it, c, cut = true); return Effects.Out.DRAWN }
            pixelOp(ctx, c) { src, dst ->
                // (o[4], o[5]: how much further blue is looked up, and red less far)
                val o = FloatArray(6)
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        o[0] = x - kx + 0.5f; o[1] = y - ky + 0.5f; o[2] = 1f; o[3] = 0f; o[4] = 0f; o[5] = 0f
                        f.at(x - kx + 0.5f, y - ky + 0.5f, o)
                        if (o[2] <= 0f) continue
                        var s = Px.sample(src, w, h, o[0] + kx, o[1] + ky)
                        if (o[4] != 0f || o[5] != 0f) s = g.split(Px.sample(src, w, h, o[0] - o[4] + kx, o[1] - o[5] + ky), s, Px.sample(src, w, h, o[0] + o[4] + kx, o[1] + o[5] + ky))
                        if (s ushr 24 == 0) continue
                        if (o[3] != 0f) s = g.rgb(s ushr 24, g.rf(s) + o[3], g.gf(s) + o[3], g.bf(s) + o[3])
                        dst[row + x] = if (o[2] < 1f) g.fade(s, o[2]) else s
                    }
                }
            }
        }
        is GenK.Mask -> {
            val f = k.make(g) ?: return Effects.Out.NONE
            if (this is GpuEffects && collecting) return gives(GpuRecolors.part(m.type, g))
            if (this is GpuEffects && GpuFast.ends) GpuRecolors.part(m.type, g)?.let { if (whole("mask ${m.type.name.lowercase()}", it.src, ctx.layer, c, setup = it.set)) return Effects.Out.DRAWN }
            if (this is GpuEffects) GpuRecolors.mask(m.type, g)?.let { drawLinked(ctx.layer, it, c, onIt = true); return Effects.Out.DRAWN }
            pixelOp(ctx, c) { src, dst ->
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val s = src[row + x]
                        if (s ushr 24 == 0) continue
                        val v = f.at(x - kx + 0.5f, y - ky + 0.5f)
                        if (v <= 0f) continue
                        dst[row + x] = if (v >= 1f) s else g.fade(s, v)
                    }
                }
            }
        }
        is GenK.Field -> {
            val f = k.make(g) ?: return Effects.Out.NONE
            val st = max(1f, max(w, h) / k.res.toFloat())
            val sw = ceil(w / st).toInt().coerceAtLeast(1); val sh = ceil(h / st).toInt().coerceAtLeast(1)
            val px = IntArray(sw * sh)
            for (j in 0 until sh) for (i in 0 until sw) px[j * sw + i] = f.at((i + 0.5f) * st - kx, (j + 0.5f) * st - ky)
            val bmp = Bitmap.createBitmap(px, sw, sh, Bitmap.Config.ARGB_8888)
            val pt = Paint(Paint.FILTER_BITMAP_FLAG)
            c.drawBitmap(bmp, null, RectF(0f, 0f, sw * st, sh * st), pt)
            Effects.Out.DRAWN
        }
        is GenK.Pass -> {
            // (before [make]: some of these draw pictures there that only the CPU needs)
            if (this is GpuEffects && GpuFast.passesFor(m.type, max(w, h))) GpuChains.draw(this, m.type, g, c)?.let { return it }
            val f = k.make(g) ?: return Effects.Out.NONE
            if (this is GpuEffects) GpuPasses.draw(this, m.type, g, c)?.let { return it }
            try {
                if (f is NativePass && NativeCore.passesAvailable) nativePass(ctx, c, f)?.let { return it }
                pixelOp(ctx, c) { src, dst -> f.run(src, dst) }
            } finally { g.giveBack() }
        }
        is GenK.Draw -> {
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val drawn = if (BorderFill.on(m)) gradientBorder(g, k, c, p) else k.f(g, c, p)
            if (!drawn) Effects.Out.NONE else if (m.type in PatternMakers.TYPES) with(PatternMakers) { kept(m, ctx, c) } else Effects.Out.DRAWN
        }
    }
}

/** atan2 as turns 0..1. */
fun turnsOf(y: Float, x: Float): Float { val a = atan2(y, x) / TAU; return if (a < 0f) a + 1f else a }
