package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Shadow tendrils (distances outside and inside the shape; always, [GpuFast.tendrils]), and with
 * [GpuFast.passes] Relight ([relight]) and Neon edges ([neonEdges]): what those blur is blurred in
 * passes of their own, as is the surface of the material looks ([relief]); Smoldering edges
 * ([OUTLINED]).
 */
object GpuPassesEdges {
    /** Tendrils at most (the setting's most). */
    private const val TENDRILS = 40

    private const val TENDRIL_DECL = """
uniform float4 tdc;
uniform float2 tdl[$TENDRILS];
"""

    val DIST: Map<EffectType, DistPort> = mapOf(
        EffectType.SHADOW_TENDRILS to DistPort(Port("""
    float4 s = here(p);
    float4 o = float4(0.0);
    if (!none(s)) {
        float e = amt * 0.8 * (1.0 - clamp(distIn(x, y) / A.y, 0.0, 1.0));
        o = float4(mix(s.rgb, tdc.rgb, clamp(e, 0.0, 1.0)) * s.a, s.a);
    }
    float maxL = A.x; float dd = distOut(x, y);
    if (dd > 0.0 && dd <= maxL) {
        float a0 = turnsOf(y + 0.5 - ctr.y, x + 0.5 - ctr.x) * A.z;
        float j0 = floor(a0); float k = 0.0;
        // a tendril sways into its neighbors' room: the strongest of the three that can be here
        for (int i = 0; i < $TENDRILS; i++) {
            float lj = tdl[i].x;
            float jj = float(i);
            if (jj < j0 - 1.5) jj += A.z;
            if (jj > j0 + 1.5) jj -= A.z;
            if (float(i) < A.z && abs(jj - j0) < 1.5 && dd <= lj) {
                float wdt = 0.45 * B.x * (1.0 - dd / lj);
                float off = abs(a0 + 0.35 * B.y * sin(T * (1.6 * dd / maxL - A.w) + tdl[i].y) - jj - 0.5);
                if (off <= wdt) k = max(k, clamp((wdt - off) * 6.0, 0.0, 1.0) * (1.0 - 0.6 * dd / lj));
            }
        }
        k *= tdc.a;
        o = float4(tdc.rgb * k, k) + o * (1.0 - k);
    }
    return half4(o);""", TENDRIL_DECL) { g ->
            val maxL = reach(g); val k = g.i("count")
            f4("A", maxL, rim(g), k.toFloat(), g.fr(g.n * g.t)); f4("B", g.p("width"), g.p("curl"))
            color4("tdc", g.col("color"))
            // the CPU's own lengths and curls: the same tendrils
            setFloatUniform("tdl", FloatArray(2 * TENDRILS) { i ->
                val j = i / 2
                if (i % 2 == 1) TAU * g.hash(j, 9) else maxL * (0.4f + 0.6f * g.hash(j, 7)) * (0.8f + 0.2f * g.osc(g.n, g.hash(j, 8)))
            })
        }, outside = true, outline = true, cap = { max(reach(this), rim(this)) + 2f }),
    )

    /** On the outline's distances too, but with [GpuFast.passes]: on the CPU without. */
    val OUTLINED: Map<EffectType, DistPort> = mapOf(
        EffectType.SMOLDER to DistPort(Port("""
    float4 s = here(p);
    float fl = 0.6 + 0.4 * gnoise(x / A.y + 1.5 * cos(T * A.z * t), y / A.y + 1.5 * sin(T * A.z * t), 4.0);
    if (!none(s)) {
        float un = 0.6 + 0.8 * (gnoise(x / A.y, y / A.y, 3.0) * 0.65 + gnoise(x / A.y * 2.1, y / A.y * 2.1, 8.0) * 0.35);
        float rr = A.x * max(0.15, 1.0 + (un - 1.0) * A.w);
        float k = 1.0 - clamp(distIn(x, y) / rr, 0.0, 1.0);
        float3 o = mix(s.rgb, coal.rgb, sm(0.0, 0.7, k));
        return o4(mix(o, hot.rgb, clamp(sm(0.65, 1.0, k) * amt * fl, 0.0, 1.0)), s.a);
    }
    float dd = distOut(x, y); float r2 = A.x * 0.6 * B.x;
    if (dd <= 0.0 || dd >= r2) return half4(0.0);
    return o4(hot.rgb, amt * fl * 0.6 * (1.0 - dd / r2));""", "uniform float4 hot;\nuniform float4 coal;\n") { g ->
            f4("A", burn(g), max(3f, g.u * 0.03f), g.n.toFloat(), g.p("uneven")); f4("B", g.p("halo")); color4("coal", g.col("coal"))
            color4("hot", g.col("hot"))
        }, outside = true, outline = true, cap = { burn(this) * 2f + 2f }),
    )

    private fun burn(g: Gx) = max(2f, (0.01f + g.p("size") * 0.08f) * g.u)

    private fun reach(g: Gx) = max(3f, (0.05f + g.p("size") * 0.3f) * g.u)
    private fun rim(g: Gx) = max(2f, g.u * 0.05f) * g.p("rim")
    private fun bevel(g: Gx) = (0.02f + g.p("bevel") * 0.12f) * g.u

    // ---- neon edges -----------------------------------------------------------------------------------

    private const val HEAD = GpuGen.UNIFORMS + "uniform float2 wh;\n" + GpuGen.LIB + GpuPasses.PLIB + """
// a number 0..8 in two of the colors' bytes (alpha 1: nothing is premultiplied away)
half4 enc8(float v) { float q = floor(clamp(v / 8.0, 0.0, 1.0) * 65535.0 + 0.5); float hi = floor(q / 256.0); return half4(hi / 255.0, (q - hi * 256.0) / 255.0, 0.0, 1.0); }
float dec8(float4 c) { float2 b = floor(c.rg * 255.0 + 0.5); return (b.x * 256.0 + b.y) / 65535.0 * 8.0; }
uniform float4 nc1;
uniform float4 nc2;
float field(float x, float y) { return dec8(float4(content.eval(float2(clamp(x, 0.0, wh.x - 1.0) + 0.5 + wh.x, clamp(y, 0.0, wh.y - 1.0) + 0.5)))); }
// Px.blur of the field along one axis (a box of radius r twice = a triangle over -2r..2r), at most 49 taps
float line(float x, float y, float dx, float dy, float r) {
    float stp = max(1.0, r / 12.0); float rw = 2.0 * r + 1.0;
    float sum = 0.0; float ws = 0.0;
    for (int i = -24; i <= 24; i++) {
        float o = floor(float(i) * stp + 0.5);
        float wt = rw - abs(o);
        if (wt > 0.0) { sum += wt * field(x + o * dx, y + o * dy); ws += wt; }
    }
    return sum / ws;
}
"""

    /** On a pack like [GpuDistance]'s: the layer at the left, at the right how strong the edge is there. */
    const val EDGES = HEAD + """
half4 main(float2 p) {
    if (p.x < wh.x) return content.eval(p);
    return enc8(sobel(floor(p.x - wh.x), floor(p.y)));
}"""

    /** The right half blurred along x. */
    const val ACROSS = HEAD + """
half4 main(float2 p) {
    if (p.x < wh.x) return content.eval(p);
    return enc8(line(floor(p.x - wh.x), floor(p.y), 1.0, 0.0, A.x));
}"""

    /** Blurred along y, and the glowing picture. */
    const val NEON = HEAD + """
half4 main(float2 p) {
    if (p.x >= wh.x) return half4(0.0);
    float x = floor(p.x); float y = floor(p.y);
    float4 c = here(p);
    float ev = clamp(sobel(x, y) * 1.5 + line(x, y, 0.0, 1.0, A.x) * 3.0, 0.0, 1.0);
    if (ev < 0.01 && none(c)) return half4(0.0);
    float ph = fract((x - B.x) / u * 0.6 + (y - B.y) / u * 0.3 - A.z);
    float3 neon = B.z > 1.5 ? mix(nc1.rgb, nc2.rgb, 0.5 + 0.5 * sin(T * ph)) : (B.z > 0.5 ? nc1.rgb : hsv2rgb(ph, 0.9, 1.0));
    return o4(c.rgb * (1.0 - A.y) + neon * ev, max(c.a, ev));
}"""

    fun sources() = mapOf("relight across" to RELIGHT_ACROSS, "relight down" to RELIGHT_DOWN, "relight" to RELIGHT_LIGHT, "neon edges" to EDGES, "neon edges across" to ACROSS, "neon edges glow" to NEON)

    fun setNeon(rs: RuntimeShader, g: Gx) {
        rs.setFloatUniform("wh", g.w.toFloat(), g.h.toFloat())
        rs.setFloatUniform("u", g.u)
        rs.setFloatUniform("A", max(1, (g.p("width") * 0.012f * g.u).roundToInt()).toFloat(), g.p("dark"), g.fr(g.sp * g.t), 0f)
        rs.setFloatUniform("B", g.frame.left, g.frame.top, g.i("look").toFloat(), 0f)
        for ((name, key) in listOf("nc1" to "a", "nc2" to "b")) g.col(key).let { c ->
            rs.setFloatUniform(name, ((c shr 16) and 0xFF) / 255f, ((c shr 8) and 0xFF) / 255f, (c and 0xFF) / 255f, 1f)
        }
    }

    /** Neon edges of [g]'s layer, a pack whose left half is the picture; null = the shaders do not compile here. */
    internal fun neonEdges(fx: GpuEffects, g: Gx): NodeLayer? {
        val shaders = listOf("neon edges" to EDGES, "neon edges across" to ACROSS, "neon edges glow" to NEON)
            .map { (name, src) -> GpuPorts.make(name, EdgeClamp.wide(src)) { setNeon(this, g) } ?: return null }
        val s = fx.nodeSurface(g.w * 2, g.h)
        s.canvas.clipRect(0, 0, g.w, g.h)
        g.ctx.layer.draw(s.canvas, 0f, 0f, null)
        return shaders.fold(s.finish() as NodeLayer) { l, sh -> GpuDistance.pass(fx, l, sh) }
    }

    // ---- relight --------------------------------------------------------------------------------------

    private const val RELIEF = GpuGen.UNIFORMS + "uniform float2 wh;\n" + GpuGen.LIB + GpuPasses.PLIB + GpuDistance.LIB + """
// a height 0..1 in two of the colors' bytes
half4 enc1(float v) { float q = floor(clamp(v, 0.0, 1.0) * 65535.0 + 0.5); float hi = floor(q / 256.0); return half4(hi / 255.0, (q - hi * 256.0) / 255.0, 0.0, 1.0); }
float2 onLayer(float x, float y) { return float2(clamp(x, 0.0, wh.x - 1.0), clamp(y, 0.0, wh.y - 1.0)); }
float height(float x, float y) {
    float2 b = floor(float4(content.eval(onLayer(x, y) + float2(0.5 + wh.x, 0.5))).rg * 255.0 + 0.5);
    return (b.x * 256.0 + b.y) / 65535.0;
}
// Gx.heightOf before its blur: a dome over the distance, measured in 8 directions as Px.distance does
float dome(float x, float y) {
    float2 q = onLayer(x, y);
    float2 o = dfDec(float4(content.eval(q + float2(0.5 + wh.x, 0.5))));
    float d = 1e9;
    if (o.x > -2047.5) { o = abs(o); d = max(o.x, o.y) + 0.414 * min(o.x, o.y); }
    d = min(d, min(min(q.x, q.y), min(wh.x - 1.0 - q.x, wh.y - 1.0 - q.y)) + 1.0);
    float k = 1.0 - clamp(min(d, dfCap) / B.x, 0.0, 1.0);
    return sqrt(1.0 - k * k);
}
"""

    /** Px.blur along one axis (a box of radius B.y twice = a triangle over -2r..2r), at most 97 taps of [of]. */
    private fun blurOf(of: String, dx: Int, dy: Int) = """
half4 main(float2 p) {
    if (p.x < wh.x) return content.eval(p);
    float x = floor(p.x - wh.x); float y = floor(p.y);
    float stp = max(1.0, B.y / 24.0); float rw = 2.0 * B.y + 1.0;
    float sum = 0.0; float ws = 0.0;
    for (int i = -48; i <= 48; i++) {
        float o = floor(float(i) * stp + 0.5);
        float wt = rw - abs(o);
        if (wt > 0.0) { sum += wt * $of(x + o * $dx.0, y + o * $dy.0); ws += wt; }
    }
    return enc1(sum / ws);
}"""

    /** On a [GpuDistance] pack: the height at the right, blurred along x. */
    val RELIGHT_ACROSS = RELIEF + blurOf("dome", 1, 0)
    val RELIGHT_DOWN = RELIEF + blurOf("height", 0, 1)

    val RELIGHT_LIGHT = RELIEF + """
uniform float4 rlc;
uniform float4 rlc2;
half4 main(float2 p) {
    if (p.x >= wh.x) return half4(0.0);
    float x = floor(p.x); float y = floor(p.y);
    float4 c = here(p);
    if (none(c)) return half4(0.0);
    float dp = B.z * 0.35;
    float3 nv = normalize(float3((height(x - 1.0, y) - height(x + 1.0, y)) * dp, (height(x, y - 1.0) - height(x, y + 1.0)) * dp, 1.0));
    float sq = sqrt(1.0 - A.x * A.x);
    float3 l = float3(cos(A.y) * sq, sin(A.y) * sq, A.x);
    float di = max(0.0, dot(nv, l)) * amt;
    float sv = pow(max(0.0, dot(nv, normalize(l + float3(0.0, 0.0, 1.0)))), 10.0 + A.w * 40.0) * A.w * amt;
    // the second lamp (a = there is one), across from the first
    float3 l2 = float3(-l.xy, l.z);
    float d2 = max(0.0, dot(nv, l2)) * amt * rlc2.a;
    float s2 = pow(max(0.0, dot(nv, normalize(l2 + float3(0.0, 0.0, 1.0)))), 10.0 + A.w * 40.0) * A.w * amt * rlc2.a;
    return o4(c.rgb * (A.z + (di * rlc.rgb + d2 * rlc2.rgb) * 1.2) + sv * rlc.rgb + s2 * rlc2.rgb, c.a);
}"""

    /** [d]'s shader with the height read instead of worked out ([GpuPassesStyle.HEIGHT]); null = it has none, or reads the distances too (they are not in that picture). */
    fun onRelief(d: DistPort): String? = GpuPasses.distSrc(d).takeIf {
        GpuPassesStyle.HEIGHT in it && !DISTANCE.containsMatchIn(d.port.body + d.port.decl.replace(GpuPassesStyle.HEIGHT, ""))
    }?.replace(GpuPassesStyle.HEIGHT, """
float hbl(float x, float y, float bv) {
    float2 b = floor(float4(content.eval(float2(clamp(x, 0.0, wh.x - 1.0) + 0.5 + wh.x, clamp(y, 0.0, wh.y - 1.0) + 0.5))).rg * 255.0 + 0.5);
    return (b.x * 256.0 + b.y) / 65535.0;
}
""")

    private val DISTANCE = Regex("""\bdist\(""")

    /** The height passes of a bevel [bv] px wide ([Gx.heightOf]) over distances reaching [cap] px, smoothed by [soft] of it. */
    fun setRelief(rs: RuntimeShader, g: Gx, bv: Float, cap: Float, soft: Float = 0.15f) {
        val b = max(1f, bv)
        rs.setFloatUniform("wh", g.w.toFloat(), g.h.toFloat())
        rs.setFloatUniform("B", b, max(1, (b * soft).roundToInt()).toFloat(), bv, 0f)
        rs.setFloatUniform("dfCap", cap)
    }

    /** The bevel of a material reaching [cap] px ([Gx.heightOf] reaches 1.5 bevels + 2). */
    fun bevelOf(cap: Float) = (cap - 2f) / 1.5f

    /** [g]'s layer beside its height for a bevel reaching [cap] px; null = the shaders do not compile here. */
    internal fun relief(fx: GpuEffects, g: Gx, cap: Float, soft: Float = 0.15f): NodeLayer? {
        val shaders = listOf("relight across" to RELIGHT_ACROSS, "relight down" to RELIGHT_DOWN)
            .map { (name, src) -> GpuPorts.make(name, EdgeClamp.wide(src)) { setRelief(this, g, bevelOf(cap), cap, soft) } ?: return null }
        val pack = GpuDistance.pack(fx, g.ctx.layer, false, cap, steps8 = true) ?: return null
        return shaders.fold(pack) { l, sh -> GpuDistance.pass(fx, l, sh) }
    }

    /** How far in the distances reach. */
    fun reliefReach(g: Gx) = bevel(g) * 1.5f + 2f

    fun setRelight(rs: RuntimeShader, g: Gx, light: Boolean) {
        setRelief(rs, g, bevel(g), reliefReach(g))
        if (!light) return
        rs.setFloatUniform("amt", g.amt)
        rs.setFloatUniform("A", g.p("height"), Math.toRadians(((g.p("angle") + 360f * g.sp * g.t) % 360f).toDouble()).toFloat(), g.p("ambient"), g.p("shine"))
        rs.color4("rlc", g.col("color"))
        rs.color4("rlc2", if (g.i("two") == 1) g.col("color2") or (0xFF shl 24) else 0)
    }

    /** Relight drawn with its cut and blend ([GpuEffects.whole]). */
    internal fun relightWhole(fx: GpuEffects, g: Gx, c: android.graphics.Canvas): Boolean =
        fx.whole("relight", RELIGHT_WIDE, g.ctx.layer, c, { relief(fx, g, reliefReach(g)) }) { setRelight(this, g, true) }

    private val RELIGHT_WIDE by lazy { EdgeClamp.wide(RELIGHT_LIGHT) }

    /** Relight of [g]'s layer, a pack whose left half is the picture; null = the shaders do not compile here. */
    internal fun relight(fx: GpuEffects, g: Gx): NodeLayer? {
        val light = GpuPorts.make("relight", EdgeClamp.wide(RELIGHT_LIGHT)) { setRelight(this, g, true) } ?: return null
        return GpuDistance.pass(fx, relief(fx, g, reliefReach(g)) ?: return null, light)
    }
}
