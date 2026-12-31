package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Effects that are worked out from one moment to the next ([LoopSim]): water, waves, smoke and
 * stripes that make themselves. What is run is a small grid around the element, the same wherever
 * and however large the element is; a shader (on the CPU: [SimPicture.draw]) draws it smoothly.
 */

private const val WATER_N = 160
private const val SMOKE_N = 168
private const val INK_N = 176

/** How much of the slope of the water the picture's red and green hold (per cell). */
private const val SLOPE = 2.5f

/** A moment of a simulation as three smooth planes 0..1, and where its grid lies in the layer. */
class SimPicture(val n: Int, val r: FloatArray, val g: FloatArray, val b: FloatArray, val left: Float, val top: Float, val cells: Float, val tiled: Boolean = false) {
    private fun bitmap(): Bitmap {
        fun q(v: Float) = (v * 255f + 0.5f).toInt().coerceIn(0, 255)
        return Bitmap.createBitmap(IntArray(n * n) { (255 shl 24) or (q(r[it]) shl 16) or (q(g[it]) shl 8) or q(b[it]) }, n, n, Bitmap.Config.ARGB_8888)
    }

    fun set(sh: RuntimeShader, dx: Float = 0f, dy: Float = 0f) {
        val tile = if (tiled) Shader.TileMode.REPEAT else Shader.TileMode.CLAMP
        sh.setInputShader("field", BitmapShader(bitmap(), tile, tile).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
        sh.setFloatUniform("area", left + dx, top + dy, cells, n.toFloat())
    }

    companion object {
        /** Tests: the shader on the CPU too. */
        @Volatile var asShader = false
    }

    private fun cell(v: Int) = if (!tiled) v.coerceIn(0, n - 1) else Math.floorMod(v, n)

    /** The three planes at a place of the layer into [o], as `fld` in [SimShaders]; false = outside of the grid. */
    fun at(x: Float, y: Float, o: FloatArray): Boolean {
        val qx = (x - left) * cells; val qy = (y - top) * cells
        if (!tiled && (qx < 0f || qy < 0f || qx > n || qy > n)) return false
        val ix = floor(qx - 0.5f); val iy = floor(qy - 0.5f)
        val fx = qx - 0.5f - ix; val fy = qy - 0.5f - iy
        o[0] = 0f; o[1] = 0f; o[2] = 0f
        for (j in -1..2) {
            val wy = spline(j, fy); val row = cell(iy.toInt() + j) * n
            for (i in -1..2) {
                val w = spline(i, fx) * wy; val c = row + cell(ix.toInt() + i)
                o[0] += r[c] * w; o[1] += g[c] * w; o[2] += b[c] * w
            }
        }
        return true
    }

    private fun spline(i: Int, f: Float): Float = when (i) {
        -1 -> (1 - f) * (1 - f) * (1 - f) / 6f
        0 -> (4 - 6 * f * f + 3 * f * f * f) / 6f
        1 -> (1 + 3 * f + 3 * f * f - 3 * f * f * f) / 6f
        else -> f * f * f / 6f
    }

    /** Draws it over the whole layer: [color] (straight ARGB) of the three planes; [outside] = the planes past the grid (null = nothing there). */
    fun draw(g: Gx, c: Canvas, src: String, outside: FloatArray?, setup: RuntimeShader.() -> Unit, snap: Float = 0f, color: (FloatArray) -> Int): Boolean {
        val all = RectF(0f, 0f, g.w.toFloat(), g.h.toFloat())
        val on = if (tiled || outside != null) all else RectF(left, top, left + n / cells, top + n / cells).apply { if (!intersect(all)) return false }
        if (g.fx is GpuEffects || asShader) GpuPorts.make("simulation", src) { set(this); setFloatUniform("past", if (outside != null) 1f else 0f); setup() }?.let { sh ->
            c.drawRect(on, Paint().apply { shader = sh })
            return true
        }
        val st = max(1f, max(g.w, g.h) / 540f)
        val sw = ceil(on.width() / st).toInt().coerceAtLeast(1); val sh = ceil(on.height() / st).toInt().coerceAtLeast(1)
        val px = IntArray(sw * sh)
        simRows(sh) { j ->
            val o = FloatArray(3)
            for (i in 0 until sw) {
                var x = on.left + (i + 0.5f) * st; var y = on.top + (j + 0.5f) * st; var on1 = 1f
                if (snap > 0f) {
                    // the middle of the square it is in, dark between them
                    val a = (x - left) / snap; val b = (y - top) / snap
                    on1 = 1f - smooth(0.40f, 0.48f, max(abs(a - floor(a) - 0.5f), abs(b - floor(b) - 0.5f)))
                    x = left + (floor(a) + 0.5f) * snap; y = top + (floor(b) + 0.5f) * snap
                }
                if (!at(x, y, o)) { if (outside == null) continue; outside.copyInto(o) }
                if (on1 < 1f) for (q in 0..2) o[q] *= on1
                px[j * sw + i] = color(o)
            }
        }
        val bmp = Bitmap.createBitmap(px, sw, sh, Bitmap.Config.ARGB_8888)
        c.drawBitmap(bmp, null, RectF(on.left, on.top, on.left + sw * st, on.top + sh * st), Paint(Paint.FILTER_BITMAP_FLAG))
        return true
    }
}

/** The simulations' drawing on the GPU. */
object SimShaders {
    internal const val LIB = """
uniform shader field;
uniform float4 area;
// smooth between the cells (a cubic B-spline of four taps)
float3 fld(float2 p) {
    float2 q = (p - area.xy) * area.z - 0.5;
    float2 i = floor(q); float2 f = q - i; float2 e = 1.0 - f;
    float2 w0 = e * e * e / 6.0; float2 w1 = (4.0 - 6.0 * f * f + 3.0 * f * f * f) / 6.0;
    float2 w3 = f * f * f / 6.0; float2 w2 = 1.0 - w0 - w1 - w3;
    float2 g0 = w0 + w1; float2 g1 = w2 + w3;
    float2 a = i - 0.5 + w1 / g0; float2 b = i + 1.5 + w3 / g1;
    float3 t = float3(field.eval(a).rgb) * g0.x + float3(field.eval(float2(b.x, a.y)).rgb) * g1.x;
    float3 u = float3(field.eval(float2(a.x, b.y)).rgb) * g0.x + float3(field.eval(b).rgb) * g1.x;
    return t * g0.y + u * g1.y;
}
bool inside(float2 p) { float2 q = (p - area.xy) * area.z; return q.x >= 0.0 && q.y >= 0.0 && q.x <= area.w && q.y <= area.w; }
float sm(float a, float b, float v) { float k = clamp((v - a) / (b - a), 0.0, 1.0); return k * k * (3.0 - 2.0 * k); }
half4 pm(float4 c) { float a = clamp(c.a, 0.0, 1.0); return half4(clamp(c.rgb, 0.0, 1.0) * a, a); }
"""

    const val WATER = "uniform shader content;$LIB" + """
uniform float3 k;
half4 main(float2 p) {
    if (!inside(p)) return content.eval(p);
    float2 d = fld(p).xy * 2.0 - 1.0;
    float4 s = float4(content.eval(p + d * k.x));
    if (k.z > 0.0) {
        float4 r = float4(content.eval(p + d * k.x * (1.0 - k.z))); float4 b = float4(content.eval(p + d * k.x * (1.0 + k.z)));
        s = float4(r.r, s.g, b.b, max(s.a, max(r.a, b.a)));
    }
    if (s.a < 0.5 / 255.0) return half4(0);
    float l = clamp((d.x + d.y) * 0.7071, -1.0, 1.0);
    float o = k.y * (l * 0.35 + pow(max(l, 0.0), 3.0) * 1.3);
    s.rgb = clamp(s.rgb / s.a + o, 0.0, 1.0) * s.a;
    return half4(s);
}"""

    /** What is below the element: `back` leads from the layer's pixels to that picture's, `edge` = how wide it is. */
    const val LENS = "uniform shader content;$LIB" + """
uniform float3x3 back;
uniform float edge;
uniform float3 k;
uniform float4 c1;
float4 seen(float2 p) {
    float3 q = back * float3(p, 1.0);
    return float4(content.eval(clamp(q.xy / q.z, float2(0.5), float2(edge - 0.5))));
}
half4 main(float2 p) {
    float2 d = inside(p) ? fld(p).xy * 2.0 - 1.0 : float2(0.0);
    float4 s = seen(p + d * k.x);
    if (k.z > 0.0) {
        float4 r = seen(p + d * k.x * (1.0 - k.z)); float4 b = seen(p + d * k.x * (1.0 + k.z));
        s = float4(r.r, s.g, b.b, max(s.a, max(r.a, b.a)));
    }
    s = s * (1.0 - c1.a) + float4(c1.rgb * c1.a, c1.a);
    float l = clamp((d.x + d.y) * 0.7071, -1.0, 1.0);
    float o = k.y * (l * 0.35 + pow(max(l, 0.0), 3.0) * 1.3);
    s.rgb = clamp(s.rgb + o * s.a, 0.0, s.a);
    return half4(s);
}"""

    internal const val COLORS = """
uniform float past;
uniform float4 c1; uniform float4 c2; uniform float4 c3;
uniform float4 k;
"""

    const val WAVES = LIB + COLORS + """
half4 main(float2 p) {
    float3 v = inside(p) ? fld(p) : float3(0.5);
    float2 d = v.xy * 2.0 - 1.0; float h = v.z * 2.0 - 1.0;
    float slope = length(d) / 2.5;
    if (k.x < 0.5) {
        float l = clamp((d.x + d.y) * 0.7071, -1.0, 1.0);
        float4 c = mix(c1, c2, clamp(0.5 + 0.65 * h, 0.0, 1.0));
        c.rgb *= 1.0 + 0.45 * l * k.z;
        float w = clamp(pow(clamp(l * 1.5, 0.0, 1.0), 3.0) * k.z * 1.4 + sm(0.62, 0.95, h) * k.w, 0.0, 1.0);
        return pm(mix(c, float4(c3.rgb, max(c3.a, c.a)), w * c3.a));
    }
    if (k.x < 1.5) {
        float a = h * k.y * 0.5; float g = max(slope * k.y * 0.5, 1e-4);
        float far = abs(fract(a) - 0.5) / g;
        float w = (1.0 - sm(k.w - 0.35, k.w + 0.35, far)) * sm(0.004, 0.03, slope);
        float4 c = mix(c2, c3, clamp(0.5 + 0.6 * h, 0.0, 1.0));
        return pm(float4(mix(c1.rgb, c.rgb, c1.a <= 0.0 ? 1.0 : w), mix(c1.a, c.a, w)));
    }
    if (k.x < 2.5) {
        float a = sin(3.14159265 * (h * k.y * 0.5 + 0.25));
        float e = clamp(3.14159265 * k.y * 0.5 * slope * 0.3, 0.03, 0.8);
        return pm(mix(c1, c2, sm(-e, e, a)));
    }
    if (k.x > 3.5) {
        float4 c = mix(c1, c2, clamp(0.4 + 0.5 * h, 0.0, 1.0));
        return pm(mix(c, float4(c3.rgb, max(c3.a, c.a)), pow(clamp(h, 0.0, 1.0), 1.6) * k.z * c3.a));
    }
    float w = pow(clamp(h, 0.0, 1.0), 1.5);
    float4 c = mix(c2, c3, w);
    return pm(float4(mix(c1.rgb, c.rgb, c1.a <= 0.0 ? 1.0 : clamp(w * 2.0, 0.0, 1.0)), mix(c1.a, c.a, clamp(w * 2.0, 0.0, 1.0))));
}"""

    const val SMOKE = LIB + COLORS + """
half4 main(float2 p) {
    float3 v = inside(p) ? fld(p) : float3(0.0, 0.0, 0.5);
    float a = 1.0 - pow(1.0 - clamp(v.x, 0.0, 0.999), k.x);
    float4 c = mix(c1, c2, clamp(v.y, 0.0, 1.0));
    c.rgb *= 1.0 + (v.z * 2.0 - 1.0) * k.y;
    c.a *= a;
    return pm(c);
}"""

    /** k = how large the lit squares are (pixels; 0 = none), how bright. */
    const val CHANGES = LIB + COLORS + """
half4 main(float2 p) {
    float on1 = 1.0;
    if (k.x > 0.0) {
        float2 b = (p - area.xy) / k.x;
        float2 f = abs(fract(b) - 0.5);
        on1 = 1.0 - sm(0.40, 0.48, max(f.x, f.y));
        p = area.xy + (floor(b) + 0.5) * k.x;
    }
    if (!inside(p)) return half4(0);
    float3 v = clamp(fld(p) * on1 * k.y, 0.0, 1.0);
    return half4(v, max(v.r, max(v.g, v.b)));
}"""

    const val INK = LIB + COLORS + """
half4 main(float2 p) { return pm(mix(c1, c2, sm(0.5 - k.x, 0.5 + k.x, fld(p).x))); }"""

    fun sources() = mapOf("sim water" to WATER, "sim lens" to LENS, "sim waves" to WAVES, "sim smoke" to SMOKE, "sim ink" to INK, "sim fall" to FALL_WATER, "changes" to CHANGES)

    fun RuntimeShader.color(name: String, c: Int) = setFloatUniform(name, ((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f, (c ushr 24) / 255f)

    /** Water surface as a shader over the layer ([GpuPorts.warp]). */
    fun water(g: Gx): RuntimeShader? {
        val pic = g.waterPicture(even = true) ?: return null
        return GpuPorts.make("sim water", WATER) { pic.set(this, g.orgX.toFloat(), g.orgY.toFloat()); setFloatUniform("k", g.amt * WATER_PUSH * g.u, g.p("light"), g.p("fringe") * 0.5f) }
    }
}

/** Waves lower than this stay low when only movement makes them. */
private const val QUIET = 0.1f
/** How high the waves of a brisk movement are. */
private const val LIVELY = 0.22f

/** How far (shares of the frame) the steepest water moves the picture. */
private const val WATER_PUSH = 0.07f

/** The effect fills the frame and stands still in it, whatever the element does. */
internal val Gx.simFramed get() = m.spec.param(Movers.FILL) == null || i(Movers.FILL) == 1
/** What moves it ([Movers.REACT]); null = nothing. */
internal fun Gx.movers(still: Boolean = false): Movers? = if (Movers.used(m) && p("push") > 0f) ctx.movers?.invoke(i(Movers.REACT) + if (still) Movers.STILL else 0, m.cutElement) else null
/** The Colliders of the hierarchy it meets ([FlowWalls.USE]); null = none, or they are not used. */
internal fun Gx.walls(): FlowWalls? = if (simFramed && p(FlowWalls.USE) > 0.5f) ctx.walls?.invoke() else null
/** The setting for [walls]. */
internal fun GenReg.colliders(background: Boolean) = ParamSpec(FlowWalls.USE, "Use Colliders", 0f, 1f, 0f, ParamKind.BOOL, visible = { k -> background || Math.round(k(Movers.FILL)) == 1 })
/** Middle of the grid and half its width, in pixels. */
internal fun Gx.place(area: Float): FloatArray = if (simFramed) floatArrayOf(frame.centerX(), frame.centerY(), area * frame.width() / 2) else floatArrayOf(cx, cy, area * rad)

/** The water around the effect's point now; null = nothing to see. [even]: long, flat waves are held as steeply as short ones (they bend the picture as much). [caustic]: light on the ground instead of the height. */
private fun Gx.waterPicture(even: Boolean = false, caustic: Boolean = false): SimPicture? {
    val area = p("area").coerceIn(1f, 4f)
    val n = WATER_N
    val by = movers()
    val faster = if (by == null) 0f else cl(p("faster"))
    val shape = if (by == null) 0f else cl(p("shaped")); val echoes = if (shape > 0f) i("echoes").coerceIn(1, 24) else 8
    val key = listOf("water", i("source"), i("count"), i("speed"), p("calm"), p("size"), i("edge"), p("angle"), i("seed"), area, by?.key, p("push"), faster)
    val sim = LoopSim.of(key) {
        WaterRun(n, i("source"), i("count").coerceAtLeast(1), i("speed"), p("calm"), p("size"), i("edge") == 1, Math.toRadians(p("angle").toDouble()).toFloat(), i("seed") * 7919 + 17, n / 2f / area, by, p("push"), faster)
    }
    val h = sim.at(t)
    // the few strongest places (right at a drop) are held back, or everything else would hardly show
    // (little movement makes little waves: they are not made larger than they are)
    // (stronger when faster: measured against waves that are the same for all movements)
    val level = if (by == null) sim.level else lerp(max(sim.level, QUIET), LIVELY, faster)
    val k = 0.75f / level
    val steep = if (by == null) sim.steep else lerp(max(sim.steep, QUIET * 0.2f), LIVELY * sim.steep / sim.level, faster)
    val up = SLOPE * if (even) (0.16f / max(steep * k, shape * 0.35f / (1.3f + 3f * p("size")))).coerceIn(0.7f, 8f) else 1f
    val wide = 1.3f + 3f * p("size")
    val rings = if (shape > 0f) outlines(by!!, n, n / area, echoes, wide, i("speed"), p("calm"), faster) else null
    val less = 1f - 0.6f * shape
    for (q in h.indices) { val v = if (rings == null) h[q] * k else h[q] * k * less + rings[q] * shape; h[q] = v / sqrt(1f + v * v) }
    val dx = FloatArray(n * n); val dy = FloatArray(n * n); val z = FloatArray(n * n)
    val rim = 5f
    simRows(n) { y ->
        for (x in 0 until n) {
            val q = y * n + x
            val f = min(1f, (min(min(x, n - 1 - x), min(y, n - 1 - y)) + 0.0f) / rim)
            val sx = h[y * n + min(n - 1, x + 1)] - h[y * n + max(0, x - 1)]; val sy = h[min(n - 1, y + 1) * n + x] - h[max(0, y - 1) * n + x]
            dx[q] = (0.5f + sx * 0.25f * up * f).coerceIn(0f, 1f); dy[q] = (0.5f + sy * 0.25f * up * f).coerceIn(0f, 1f)
            z[q] = if (!caustic) 0.5f + 0.5f * h[q] * f else {
                // light gathers where the water is bent like a lens
                val r = y * n; val l = h[r + max(0, x - 1)] + h[r + min(n - 1, x + 1)] + h[max(0, y - 1) * n + x] + h[min(n - 1, y + 1) * n + x] - 4 * h[q]
                val v = -l / (steep * k) * 0.9f
                0.5f + 0.5f * f * v / sqrt(1f + v * v)
            }
        }
    }
    val (mx, my, half) = place(area)
    return SimPicture(n, dx, dy, z, mx - half, my - half, n / (2 * half))
}

/** What is drawn below the element, seen through the water ([SimShaders.LENS]). With no element below it is the element itself. */
private fun Gx.bendBelow(c: Canvas): Boolean {
    val pic = waterPicture(even = true) ?: return false
    val l = GrabPass.current.get()
    val chosen = com.subspace.stickerlab.data.Grabs.bendsChosen(m)
    val name = com.subspace.stickerlab.data.Grabs.bent(m)
    if (name.isEmpty()) return false
    val below = l?.grab(name, ctx.seed, false)
    val own = !chosen && (l == null || !l.has(name, ctx.seed))
    val n = frame.width().roundToInt().coerceAtLeast(1)
    // from the layer to the picture of the frame, as the camera shows it
    val back = Matrix().apply { setTranslate(-frame.left, -frame.top) }
    if (l != null && !l.onScreen) l.readerView(ctx.seed)?.let { back.postConcat(MatrixMath.inverse(it)) }
    fun paint(to: Canvas) {
        below?.inFrame(to, n.toFloat(), true, Paint(Paint.FILTER_BITMAP_FLAG))
        if (own) { to.concat(back); ctx.layer.draw(to, 0f, 0f, null) }
    }
    val m9 = FloatArray(9).also { back.getValues(it) }
    val push = amt * WATER_PUSH * u; val light = p("light"); val fringe = p("fringe") * 0.5f
    val tint = col("tint"); val cover = cl(p("tinted")) * A(tint) / 255f
    fun setup(sh: RuntimeShader) {
        pic.set(sh)
        sh.setFloatUniform("back", floatArrayOf(m9[0], m9[3], m9[6], m9[1], m9[4], m9[7], m9[2], m9[5], m9[8]))
        sh.setFloatUniform("edge", n.toFloat()); sh.setFloatUniform("k", push, light, fringe)
        with(SimShaders) { sh.color("c1", withA(tint, (cover * 255f + 0.5f).toInt())) }
    }
    val gpu = fx as? GpuEffects
    if (gpu != null) GpuPorts.make("sim lens", SimShaders.LENS) { setup(this) }?.let { sh -> gpu.drawThrough(max(n, max(w, h)), sh, c, ::paint); return true }
    val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
    // (pictures recorded for the GPU cannot be drawn here)
    if (l?.gpu == true) return false
    paint(Canvas(bmp))
    if (SimPicture.asShader) GpuPorts.make("sim lens", SimShaders.LENS) { setup(this); setInputShader("content", BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }) }?.let { sh ->
        c.drawPaint(Paint().apply { shader = sh })
        return true
    }
    val src = IntArray(n * n).also { bmp.getPixels(it, 0, n, 0, 0, n, n) }
    val px = IntArray(w * h)
    simRows(h) { j ->
        val o = FloatArray(3)
        for (i in 0 until w) {
            val x = i + 0.5f; val y = j + 0.5f
            var dx = 0f; var dy = 0f
            if (pic.at(x, y, o)) { dx = o[0] * 2 - 1; dy = o[1] * 2 - 1 }
            fun seen(k: Float): Int {
                val qx = x + dx * push * k; val qy = y + dy * push * k
                val z = m9[6] * qx + m9[7] * qy + m9[8]
                return Px.sample(src, n, n, ((m9[0] * qx + m9[1] * qy + m9[2]) / z).coerceIn(0.5f, n - 0.5f), ((m9[3] * qx + m9[4] * qy + m9[5]) / z).coerceIn(0.5f, n - 0.5f))
            }
            val s = if (fringe > 0f && (dx != 0f || dy != 0f)) split(seen(1f - fringe), seen(1f), seen(1f + fringe)) else seen(1f)
            val a = A(s) / 255f; val e = a * (1f - cover) + cover
            if (e <= 0f) continue
            val lit = ((dx + dy) * 0.7071f).coerceIn(-1f, 1f).let { light * (it * 0.35f + max(it, 0f).pow(3) * 1.3f) }
            fun one(v: Float, t: Float) = (v * a * (1f - cover) + t * cover) / e + lit
            px[j * w + i] = rgb((e * 255f + 0.5f).toInt(), one(rf(s), rf(tint)), one(gf(s), gf(tint)), one(bf(s), bf(tint)))
        }
    }
    c.drawBitmap(Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888), 0f, 0f, null)
    return true
}

private fun Gx.smokePicture(): SimPicture {
    val area = p("area").coerceIn(1f, 5f)
    val n = SMOKE_N; val nn = n * n
    val by = movers()
    val key = listOf("smoke", i("source"), i("speed"), p("length"), p("curl"), p("curlSize"), p("spread"), i("puffs"), p("width"), p("angle"), i("seed"), area, by?.key, p("push"))
    val sim = LoopSim.of(key) {
        SmokeRun(n, i("source"), i("speed"), p("length"), p("curl"), p("curlSize"), p("spread"), i("puffs"), p("width"), Math.toRadians(p("angle").toDouble()).toFloat(), i("seed") * 7919 + 17, n / 2f / area, by, p("push"))
    }
    val s = sim.at(t)
    val a = FloatArray(nn); val f = FloatArray(nn); val l = FloatArray(nn)
    simRows(n) { y ->
        for (x in 0 until n) {
            val q = y * n + x
            val d = s[q]
            a[q] = 1f - exp(-d * 0.8f)
            f[q] = if (d > 1e-4f) (s[nn + q] / d).coerceIn(0f, 1f) else 0f
            // lit from the upper left: darker where there is more smoke on that side
            val u = s[max(0, y - 2) * n + max(0, x - 2)]; val w = s[min(n - 1, y + 2) * n + min(n - 1, x + 2)]
            l[q] = 0.5f + 0.5f * ((w - u) / (0.35f + d)).coerceIn(-1f, 1f)
        }
    }
    val (mx, my, half) = place(area)
    return SimPicture(n, a, f, l, mx - half, my - half, n / (2 * half))
}

private fun smooth(a: Float, b: Float, v: Float): Float { val k = ((v - a) / (b - a)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

/**
 * Waves in the outline of what moves, on [n] × [n] cells ([scale] per frame): [count] times per loop one leaves it where it is
 * then, and grows without losing its shape (real water makes everything round before long). About −1..1.
 */
private fun Gx.outlines(by: Movers, n: Int, scale: Float, count: Int, wide: Float, speed: Int, calm: Float, faster: Float): FloatArray {
    val out = FloatArray(n * n)
    val mid = (n - 1) / 2f
    // cells it goes per loop, and until it is gone
    val go = scale * 0.6f * speed.coerceIn(1, 8)
    val far = min(scale * (1.1f - 0.75f * calm), go * (MOST_OUTLINES - 1) / count)
    val now = t - floor(t)
    val newest = floor(now * count).toInt()
    val pose = FloatArray(6); val next = FloatArray(6)
    for (e in by.list.filter { it.moves }.take(4)) for (j in 0 until min(MOST_OUTLINES, ceil(far / go * count).toInt() + 1)) {
        val born = (newest - j) / count.toFloat()
        val way = (now - born) * go
        if (way >= far) break
        e.at(born, scale, mid, pose)
        val det = pose[0] * pose[4] - pose[1] * pose[3]
        val r = e.radius(pose)
        if (abs(det) < 0.5f || r < 0.5f) continue
        var amp = cl(way / (2 * wide)) * (1f - way / far).pow(1.2f) * 1.1f
        if (faster > 0f) { e.at(born + 0.01f, scale, mid, next); amp *= lerp(1f, (hypot(next[2] - pose[2], next[5] - pose[5]) / scale / 0.01f / 1.6f).pow(1.2f).coerceAtMost(1.6f), faster) }
        val grown = 1f + way / r
        val mx = e.x(pose); val my = e.y(pose)
        val most = e.reach(pose) * grown + 4 * wide
        val top = max(0, floor(my - most).toInt()); val end = min(n, ceil(my + most).toInt() + 1)
        val first = max(0, floor(mx - most).toInt()); val last = min(n, ceil(mx + most).toInt() + 1)
        if (end > top && last > first) simRows(end - top) { row ->
            val y = row + top
            for (x in first until last) {
                val dx = x - mx; val dy = y - my
                // how often its outline has to be made larger to go through here
                val rho = e.outline((dx * pose[4] - dy * pose[1]) / det, (dy * pose[0] - dx * pose[3]) / det)
                val d = sqrt(dx * dx + dy * dy)
                val q = if (rho < 1e-3f) -grown * r / wide else (rho - grown) * d / rho / wide
                if (q > -4f && q < 4f) out[y * n + x] += amp * (1f - q * q) * exp(-q * q / 2)
            }
        }
    }
    return out
}

private const val MOST_OUTLINES = 24

/** The light on what changes, of the pictures of [Moments]: every pixel that is another one than a moment before is lit, and fades. */
private fun Gx.changes(): SimPicture? {
    val of = ctx.moments?.invoke(i(Moments.OF), m.cutElement) ?: return null
    val n = Moments.N
    val now = (t - floor(t)) * Moments.COUNT
    val last = floor(now).toInt(); val frac = now - last
    val trail = cl(p("trail"))
    // moments until a third of the light is left
    val fades = 0.6f + 7f * trail * trail
    val old = min(ceil(fades * 3.2f).toInt() + 1, 24)
    val least = 0.008f + 0.4f * (1f - cl(p("sense"))).pow(3)
    val own = cl(p("own")); val hot = col("hot"); val cold = col("cold")
    val heat = FloatArray(n * n); val from = IntArray(n * n)
    var next = of.at(last + 1)
    for (age in 0..old) {
        val before = of.at(last - age)
        // the newest one comes in while the next moment comes near
        val a = age + frac
        val w = if (a < 1f) a else exp(-(a - 1f) / fades) * (1f - cl((a - old) / 1f))
        val after = next
        if (w > 0.004f) simRows(n) { y ->
            for (q in y * n until (y + 1) * n) {
                val b = after[q]; val c = before[q]
                if (b == c) continue
                val ba = b ushr 24; val ca = c ushr 24
                val d = max(abs(ba - ca) * 255, max(abs(((b shr 16) and 255) * ba - ((c shr 16) and 255) * ca), max(abs(((b shr 8) and 255) * ba - ((c shr 8) and 255) * ca), abs((b and 255) * ba - (c and 255) * ca)))) / 65025f
                val v = w * smooth(least, 2 * least + 0.05f, d)
                if (v > heat[q]) { heat[q] = v; from[q] = if (ba >= ca) b else c }
            }
        }
        next = before
    }
    val r = FloatArray(n * n); val g = FloatArray(n * n); val b = FloatArray(n * n)
    for (q in heat.indices) {
        val v = heat[q]; if (v <= 0f) continue
        val c = from[q]
        // its own color as light: as bright as it gets
        val m = max(rf(c), max(gf(c), bf(c))).coerceAtLeast(0.25f)
        r[q] = v * lerp(lerp(rf(cold), rf(hot), v), rf(c) / m, own); g[q] = v * lerp(lerp(gf(cold), gf(hot), v), gf(c) / m, own); b[q] = v * lerp(lerp(bf(cold), bf(hot), v), bf(c) / m, own)
    }
    val glow = p("glow")
    if (glow > 0f) {
        val wide = 1 + (glow * 7f).toInt()
        for (v in listOf(r, g, b)) {
            var s = v.copyOf()
            repeat(3) { s = boxed(s, n, wide) }
            val k = 0.8f + 1.2f * glow
            for (q in v.indices) v[q] = v[q] * 0.85f + s[q] * k
        }
    }
    return SimPicture(n, r, g, b, frame.left, frame.top, n / frame.width())
}

/** The mean of the cells up to [r] away, both ways. */
private fun boxed(v: FloatArray, n: Int, r: Int): FloatArray {
    val h = FloatArray(n * n); val o = FloatArray(n * n); val k = 1f / (2 * r + 1)
    simRows(n) { y -> var s = 0f; val row = y * n; for (x in -r until n + r) { if (x + r < n && x + r >= 0) s += v[row + x + r]; if (x - r - 1 >= 0) s -= v[row + x - r - 1]; if (x in 0 until n) h[row + x] = s * k } }
    simRows(n) { x -> var s = 0f; for (y in -r until n + r) { if (y + r < n && y + r >= 0) s += h[(y + r) * n + x]; if (y - r - 1 >= 0) s -= h[(y - r - 1) * n + x]; if (y in 0 until n) o[y * n + x] = s * k } }
    return o
}

/** [Gx.mix] of straight colors and alpha both, as `mix` in a shader. */
private fun Gx.blend4(a: Int, b: Int, f: Float) = rgb((A(a) + (A(b) - A(a)) * f + 0.5f).toInt(), lerp(rf(a), rf(b), f), lerp(gf(a), gf(b), f), lerp(bf(a), bf(b), f))
private fun Gx.lit(c: Int, k: Float) = rgb(A(c), rf(c) * k, gf(c) * k, bf(c) * k)
/** The color of [c], its cover [f] of the way from [under]'s. */
private fun Gx.onto(under: Int, c: Int, f: Float) = if (A(under) == 0) withA(c, (A(c) * f + 0.5f).toInt()) else blend4(under, c, f)

/** As [SimShaders.WAVES]. */
private fun Gx.waveColor(o: FloatArray, style: Int, bands: Float, shine: Float, extra: Float, c1: Int, c2: Int, c3: Int): Int {
    val dx = o[0] * 2 - 1; val dy = o[1] * 2 - 1; val h = o[2] * 2 - 1
    val slope = sqrt(dx * dx + dy * dy) / SLOPE
    return when (style) {
        0 -> {
            val l = ((dx + dy) * 0.7071f).coerceIn(-1f, 1f)
            val c = lit(blend4(c1, c2, cl(0.5f + 0.65f * h)), 1f + 0.45f * l * shine)
            val w = cl(cl(l * 1.5f).pow(3) * shine * 1.4f + smooth(0.62f, 0.95f, h) * extra)
            blend4(c, withA(c3, max(A(c3), A(c))), w * A(c3) / 255f)
        }
        1 -> {
            val v = h * bands * 0.5f; val g = max(slope * bands * 0.5f, 1e-4f)
            val far = abs(fr(v) - 0.5f) / g
            onto(c1, blend4(c2, c3, cl(0.5f + 0.6f * h)), (1f - smooth(extra - 0.35f, extra + 0.35f, far)) * smooth(0.004f, 0.03f, slope))
        }
        2 -> {
            val v = sin(PIF * (h * bands * 0.5f + 0.25f))
            val e = (PIF * bands * 0.5f * slope * 0.3f).coerceIn(0.03f, 0.8f)
            blend4(c1, c2, smooth(-e, e, v))
        }
        4 -> blend4(blend4(c1, c2, cl(0.4f + 0.5f * h)), withA(c3, max(A(c3), A(blend4(c1, c2, cl(0.4f + 0.5f * h))))), cl(h).pow(1.6f) * shine * A(c3) / 255f)
        else -> { val w = cl(h).pow(1.5f); onto(c1, blend4(c2, c3, w), cl(w * 2)) }
    }
}

/** The settings of all of them that say where they are and what moves them. */
internal fun GenReg.moved(background: Boolean, waves: Boolean = false, fill: Int = 0, react: Int = 1) = listOfNotNull(
    if (background) null else ch(Movers.FILL, "Fills", fill, "The element", "The whole frame"),
    ParamSpec(Movers.REACT, "Moved by", 0f, 4f, react.toFloat(), ParamKind.CHOICE, listOf("Nothing", "All elements", "Only this element", "Only the others", "A chosen element"), visible = { k -> background || Math.round(k(Movers.FILL)) == 1 }),
    ParamSpec("push", "How strongly", 0f, 1f, 0.6f, ParamKind.FLOAT, visible = { k -> (background || Math.round(k(Movers.FILL)) == 1) && k(Movers.REACT) > 0.5f }),
    if (!waves) null else ParamSpec("faster", "Stronger when faster", 0f, 1f, 0f, ParamKind.FLOAT, visible = { k -> (background || Math.round(k(Movers.FILL)) == 1) && k(Movers.REACT) > 0.5f }),
    if (!waves) null else ParamSpec("shaped", "Shape of the object", 0f, 1f, 0f, ParamKind.FLOAT, visible = { k -> (background || Math.round(k(Movers.FILL)) == 1) && k(Movers.REACT) > 0.5f }),
    if (!waves) null else ParamSpec("echoes", "Waves in its shape / loop", 1f, 24f, 8f, ParamKind.INT, format = "%.0f", visible = { k -> (background || Math.round(k(Movers.FILL)) == 1) && k(Movers.REACT) > 0.5f && k("shaped") > 0.001f }),
)

internal fun GenReg.simFx() {
    val sources = arrayOf("Drops anywhere", "From the middle", "From the rim inward", "From one side", "Two points", "Something circling", "Nothing (only what moves)")
    fun aberration() = f("fringe", "Chromatic aberration", 0f, 2f, 0f, TrackHint.RAINBOW)
    fun water(count: Int, from: Int, speed: Int, area: Float = 1.5f) = listOf(
        ch("source", "Waves come from", from, *sources),
        n("count", "Drops / waves per loop", 1, 24, count),
        n("speed", "How fast they run", 1, 8, speed),
        f("size", "Wave size", 0f, 1f, 0.3f, TrackHint.WIDTH),
        f("calm", "Calms down", 0f, 1f, 0.3f),
        ch("edge", "At the edge", 0, "Run out", "Bounce back"),
        f("area", "Area", 1f, 4f, area, TrackHint.WIDTH, "×%.1f"),
        ang(def = 0f), seed(),
    )
    fx(
        EffectType.SIM_WATER, "Water surface", EffectGroup.DISTORT,
        "The element seen through real water: drops fall in, the waves spread, meet and bounce back.",
        listOf(amount("Strength", 0.5f), aberration(), f("light", "Light on the waves", 0f, 1f, 0.5f)) + water(6, 0, 2) + moved(false, waves = true),
        warp {
            if (amt <= 0f && p("light") <= 0f) return@warp null
            val pic = waterPicture(even = true) ?: return@warp null
            val push = amt * WATER_PUSH * u; val light = p("light"); val fringe = p("fringe") * 0.5f; val v = FloatArray(3)
            WarpFn { x, y, o ->
                if (pic.at(x, y, v)) {
                    val dx = v[0] * 2 - 1; val dy = v[1] * 2 - 1
                    o[0] = x + dx * push; o[1] = y + dy * push
                    if (o.size > 5) { o[4] = dx * push * fringe; o[5] = dy * push * fringe }
                    val l = ((dx + dy) * 0.7071f).coerceIn(-1f, 1f)
                    o[3] = light * (l * 0.35f + max(l, 0f).pow(3) * 1.3f)
                }
            }
        },
        anchor = "Middle of the water",
    )
    val lens = draw { c, _ -> bendBelow(c) }
    fun lenses(count: Int, area: Float, tinted: Float) = listOf(
        ch(com.subspace.stickerlab.data.Grabs.BENT, "Bends", 0, "What is behind it", "A chosen element"),
        ParamSpec(com.subspace.stickerlab.data.Grabs.BENT_HIDE, "Show it only bent", 0f, 1f, 1f, ParamKind.BOOL, visible = { k -> k(com.subspace.stickerlab.data.Grabs.BENT) > 0.5f }),
        amount("Strength", 0.5f), aberration(), f("light", "Light on the waves", 0f, 1f, 0.5f), f("tinted", "Color of the water", 0f, 1f, tinted)) + water(count, 0, 2, area)
    fun lensColors() = listOf(col("tint", "Water", 0xFF2FA6DE))
    fx(
        EffectType.SIM_LENS, "Water glass", EffectGroup.STYLIZE,
        "The element turns into moving water or glass: what lies below it shows through, bent by the waves (refraction).",
        lenses(4, 1.5f, 0.12f) + moved(false, waves = true), lens, colors = lensColors(), blend = ModBlend.REPLACE, anchor = "Middle of the water",
    )
    fx(
        EffectType.SIM_LENS_BG, "Water over what's behind", EffectGroup.BACKGROUND,
        "Bends the whole scene behind this element as if under water: every element that moves makes waves in it (distortion, refraction).",
        moved(true, waves = true) + lenses(3, 1.25f, 0f), lens, colors = lensColors(), blend = ModBlend.BEHIND, clip = false,
    )
    val waves = draw { c, _ ->
        val style = i("style")
        val pic = waterPicture(caustic = style == 4) ?: return@draw false
        val bands = p("bands"); val shine = p("shine")
        val extra = if (style == 1) 0.2f + 1.6f * p("foam") else p("foam")
        val c1 = col("deep"); val c2 = col("crest"); val c3 = col("foamC")
        pic.draw(this, c, SimShaders.WAVES, floatArrayOf(0.5f, 0.5f, 0.5f), {
            with(SimShaders) { color("c1", c1); color("c2", c2); color("c3", c3) }
            setFloatUniform("k", style.toFloat(), bands, shine, extra)
        }) { o -> waveColor(o, style, bands, shine, extra, c1, c2, c3) }
    }
    fun looks(style: Int) = listOf(
        ch("style", "Drawn as", style, "Water", "Lines", "Stripes", "Glowing crests", "Light on a pool floor"),
        f("bands", "Lines / stripes", 1f, 16f, 5f, TrackHint.PLAIN, "%.1f"),
        f("shine", "Light", 0f, 1f, 0.7f), f("foam", "Foam / line width", 0f, 1f, 0.4f),
    )
    fun waveColors() = listOf(col("deep", "Deep", 0xFF0B4F8A), col("crest", "Crest", 0xFF39B7E6), col("foamC", "Foam & light", 0xFFF2FCFF))
    fx(
        EffectType.SIM_WAVES, "Waves", EffectGroup.STYLIZE,
        "A surface of waves that spread, cross and add up, drawn as water, lines, stripes or glowing crests.",
        looks(0) + water(6, 0, 2) + moved(false, waves = true), waves, colors = waveColors(), blend = ModBlend.OVER, anchor = "Middle of the waves",
    )
    fx(
        EffectType.SIM_WAVES_BG, "Living water", EffectGroup.BACKGROUND,
        "Water behind the scene: every element that moves makes waves and leaves a wake.",
        moved(true, waves = true) + looks(0) + water(3, 0, 2, 1.25f), waves, colors = waveColors(), blend = ModBlend.BEHIND, clip = false,
    )
    val changes = draw { c, _ ->
        val bright = p("bright") * 2f
        val pic = (if (bright > 0f) changes() else null) ?: return@draw false
        val snap = if (i("squares") < 4) 0f else frame.width() / i("squares")
        pic.draw(this, c, SimShaders.CHANGES, null, {
            with(SimShaders) { color("c1", 0); color("c2", 0); color("c3", 0) }
            setFloatUniform("k", snap, bright, 0f, 0f)
        }, snap) { o ->
            val r = cl(o[0] * bright); val g = cl(o[1] * bright); val b = cl(o[2] * bright); val a = max(r, max(g, b))
            if (a <= 0f) 0 else rgb((a * 255f + 0.5f).toInt(), r / a, g / a, b / a)
        }
    }
    fun glows(of: Int) = listOf(
        ch(Moments.OF, "Watches", of, "This element", "What is behind it", "Both", "A chosen element"),
        f("bright", "Brightness", 0f, 1f, 0.6f), f("trail", "Afterglow", 0f, 1f, 0.5f),
        f("glow", "Glow around it", 0f, 1f, 0.4f, TrackHint.SOFTNESS), f("sense", "Small changes count", 0f, 1f, 0.7f),
        f("own", "In its own color", 0f, 1f, 0.25f),
        n("squares", "Lit squares (0 = none)", 0, 96, 0),
    )
    fun glowColors() = listOf(col("hot", "Just changed", 0xFFE8FBFF), col("cold", "Afterglow", 0xFF1E8BFF))
    fx(
        EffectType.CHANGE_GLOW, "Light up changes", EffectGroup.LIGHT,
        "Pixels that change start to glow and fade again: whatever moves, turns or changes its color lights up.",
        glows(0), changes, colors = glowColors(), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.CHANGE_GLOW_BG, "Changes light up", EffectGroup.BACKGROUND,
        "Over the scene behind this element: every pixel that changes there starts to glow and fades again.",
        glows(1), changes, colors = glowColors(), blend = ModBlend.BEHIND, clip = false,
    )
    val smoke = draw { c, _ ->
        val thick = p("thick"); if (thick <= 0f) return@draw false
        val k = 0.3f + 5f * thick * thick; val shade = p("shade") * 0.7f
        val c1 = col("color"); val c2 = col("fresh")
        smokePicture().draw(this, c, SimShaders.SMOKE, null, {
            with(SimShaders) { color("c1", c1); color("c2", c2); color("c3", 0) }
            setFloatUniform("k", k, shade, 0f, 0f)
        }) { o ->
            val a = 1f - (1f - o[0].coerceIn(0f, 0.999f)).pow(k)
            fade(lit(blend4(c1, c2, cl(o[1])), 1f + (o[2] * 2 - 1) * shade), a)
        }
    }
    fun smokes(from: Int, whole: String, thick: Float, speed: Int, area: Float) = listOf(
        ch("source", "Comes from", from, "One point", "Along the bottom", "Around the $whole", "The whole $whole", "Everywhere", "What moves"),
        f("thick", "Density", 0f, 1f, thick), f("length", "How far it gets", 0f, 1f, 0.5f),
        n("speed", "Speed", 1, 8, speed),
        f("curl", "Eddies", 0f, 1f, 0.5f), f("curlSize", "Eddy size", 0f, 1f, 0.4f),
        f("spread", "Spreads out", -1f, 1f, if (from == 4) 0f else 0.15f), f("width", "Source width", 0f, 1f, 0.5f, TrackHint.WIDTH),
        n("puffs", "Puffs / loop (0 = steady)", 0, 8, 0), f("shade", "Light and shade", 0f, 1f, 0.5f),
        f("area", "Area", 1f, 5f, area, TrackHint.WIDTH, "×%.1f"),
        ang(label = "Direction", def = -90f), seed(),
    )
    fun smokeColors() = listOf(col("color", "Smoke", 0xFFC9CDD6), col("fresh", "Fresh smoke", 0xFFFFFFFF))
    fx(
        EffectType.SIM_SMOKE, "Flowing smoke", EffectGroup.LIGHT,
        "Smoke that is really carried along: it rises, curls into eddies, thins out and is gone.",
        smokes(1, "element", 0.5f, 2, 2.4f) + moved(false), smoke, colors = smokeColors(), blend = ModBlend.OVER, clip = false, anchor = "Where it comes from",
    )
    fx(
        EffectType.SIM_SMOKE_BG, "Stirred mist", EffectGroup.BACKGROUND,
        "Mist behind the scene: elements that move push it aside, and it closes again behind them.",
        moved(true) + smokes(4, "frame", 0.5f, 1, 1.4f), smoke, colors = smokeColors(), blend = ModBlend.BEHIND, clip = false,
    )
    val ink = draw { c, _ ->
        val n = INK_N
        val by = movers(); val full = simFramed; val area = if (full) 1.2f else 1.5f
        val sim = LoopSim.of(listOf("ink", i("pattern"), p("size"), i("moves"), i("speed"), p("angle"), i("seed"), by?.key, p("push"), full)) {
            InkRun(n, i("pattern"), p("size"), i("moves"), i("speed"), Math.toRadians(p("angle").toDouble()).toFloat(), i("seed") * 7919 + 17, by, p("push"), n / area)
        }
        val v = sim.at(t); val mid = if (full) place(area) else floatArrayOf(cx, cy, area * rad); val half = mid[2]
        val k = 0.1f + 0.4f * p("soft"); val c1 = col("dark"); val c2 = col("bright")
        SimPicture(n, v, v, v, mid[0] - half, mid[1] - half, n / (2 * half), tiled = true).draw(this, c, SimShaders.INK, null, {
            with(SimShaders) { color("c1", c1); color("c2", c2); color("c3", 0) }
            setFloatUniform("k", k, 0f, 0f, 0f)
        }) { o -> blend4(c1, c2, smooth(0.5f - k, 0.5f + k, o[0])) }
    }
    fun inks(moves: Int) = listOf(
        ch("pattern", "Pattern", 0, "Stripes", "Spots", "Holes"),
        f("size", "Pattern size", 0f, 1f, 0.35f, TrackHint.WIDTH),
        ch("moves", "Moves", moves, "Flows", "Grows out of the middle", "Runs into the middle", "Turns", "Drifts", "Stands still"),
        n("speed", "Speed", 1, 4, 1), f("soft", "Soft edges", 0f, 1f, 0.1f, TrackHint.SOFTNESS),
        ang(def = 0f), seed(),
    )
    fun inkColors() = listOf(col("dark", "Dark", 0xFF000000), col("bright", "Bright", 0xFFFFFFFF))
    fx(
        EffectType.SIM_INK, "Black & white flow", EffectGroup.STYLIZE,
        "Stripes and spots that make themselves, split, join and flow around, in two colors.",
        inks(0) + moved(false), ink, colors = inkColors(), blend = ModBlend.OVER, anchor = "Middle",
    )
    fx(
        EffectType.SIM_INK_BG, "Living stripes", EffectGroup.BACKGROUND,
        "Black and white stripes behind the scene that make themselves: elements that move drag them along.",
        moved(true) + inks(0), ink, colors = inkColors(), blend = ModBlend.BEHIND, clip = false,
    )
}
