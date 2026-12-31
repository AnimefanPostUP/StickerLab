package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.data.EffectType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Effects that are drawn pixel by pixel on the CPU, as AGSL shaders for the GPU renderer
 * ([GpuEffects]): there they need no copy of the layer back from the GPU, no loop over every
 * pixel in Kotlin and no upload of the result. The CPU renderer keeps the Kotlin versions.
 *
 * Shaders have no integer bit operations, so their noise uses a float hash instead of
 * [hash01]: the same kind of pattern, not the same one (as with the other GPU effects).
 *
 * Ported so far: Background styles [GpuBgStyles.BODIES], the generated warps ([warp], [GpuWarps]), Flame outline.
 */
object GpuPorts {
    /** Shader sources the driver would not compile: drawn on the CPU from then on (guarded by itself). */
    private val failed = HashSet<String>()

    /**
     * A shader of [src] ([name] for the log), uniforms set by [setup]; null = it does not compile
     * here (logged once; the effect is then drawn on the CPU).
     */
    fun make(name: String, src: String, setup: RuntimeShader.() -> Unit): RuntimeShader? {
        val full = EdgeClamp.source(src)
        if (synchronized(failed) { full in failed }) return null
        return try {
            val t0 = System.nanoTime()
            val sh = ShaderPool.get(full)
            val took = System.nanoTime() - t0
            // a new shader parses its AGSL source: once per source and render thread ([ShaderPool])
            if (took > 3_000_000L) android.util.Log.d("StickerLabPerf", "shader $name parsed in %.1f ms (%d chars)".format(took / 1e6, full.length))
            sh.apply(setup).also { if (full !== src) EdgeClamp.setEdge(it) }
        } catch (e: RuntimeException) {
            synchronized(failed) { failed += full }
            android.util.Log.w("GpuPorts", "shader $name does not compile, drawn on the CPU", e)
            null
        }
    }

    /** A seed as a small float (shaders lose precision on large numbers). */
    fun seedF(s: Int) = Math.floorMod(s, 9973).toFloat()

    /** Hash and value noise shared by the shaders (cells by whole numbers, like [Px.noise] and [BgStyles.vn]). */
    const val NOISE = """
float hsh(float a, float b, float s) {
    float3 p3 = fract(float3(a, b, s) * float3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}
float vnoise(float x, float y, float s) {
    float x0 = floor(x); float y0 = floor(y);
    float fx = x - x0; float fy = y - y0;
    float ux = fx * fx * (3.0 - 2.0 * fx); float uy = fy * fy * (3.0 - 2.0 * fy);
    float a = hsh(x0, y0, s); float b = hsh(x0 + 1.0, y0, s);
    float c = hsh(x0, y0 + 1.0, s); float e = hsh(x0 + 1.0, y0 + 1.0, s);
    return a + (b - a) * ux + (c - a) * uy + (a - b - c + e) * ux * uy;
}
"""

    // ---- warps (generated effects of the kind "warp", see GenFxCore) --------------------------------

    private const val LIQUID_WOBBLE = """
uniform shader content;
uniform float sc;
uniform float a0;
uniform float2 circle;
uniform float seed;
uniform float2 frameOrg;
uniform float axis;
""" + NOISE + """
half4 main(float2 p) {
    float nx = (p.x - frameOrg.x) / sc + circle.x; float ny = (p.y - frameOrg.y) / sc + circle.y;
    float2 s = float2(p.x + a0 * (vnoise(nx, ny, seed) - 0.5) * 2.0, p.y + a0 * (vnoise(nx, ny, seed + 7.0) - 0.5) * 2.0);
    if (axis > 1.5) s.x = p.x; else if (axis > 0.5) s.y = p.y;
    return content.eval(s);
}"""

    private const val STRETCH_SMEAR = """
uniform shader content;
uniform float dir;
uniform float line;
uniform float2 frameOrg;
uniform float2 ctr;
uniform float halfW;
uniform float fade;
uniform float span;
half4 main(float2 p) {
    p -= frameOrg;
    float2 s = p;
    float past = 0.0;
    if (dir < 0.5) { if (p.y > line) { past = p.y - line; s.y = line; } }
    else if (dir < 1.5) { if (p.y < line) { past = line - p.y; s.y = line; } }
    else if (dir < 2.5) { if (p.x < line) { past = line - p.x; s.x = line; } }
    else if (dir < 3.5) { if (p.x > line) { past = p.x - line; s.x = line; } }
    else if (dir < 4.5) { float d = abs(p.x - ctr.x); if (d > halfW) { past = d - halfW; s.x = p.x < ctr.x ? ctr.x - halfW : ctr.x + halfW; } }
    else { float d = abs(p.y - ctr.y); if (d > halfW) { past = d - halfW; s.y = p.y < ctr.y ? ctr.y - halfW : ctr.y + halfW; } }
    half4 c = content.eval(s + frameOrg);
    if (fade > 0.0 && past > 0.0) c *= 1.0 - min(1.0, past / span * fade * 2.0);
    return c;
}"""

    /**
     * [m]'s warp as a shader over the layer (its `content`), with [g]'s settings as the CPU
     * version computes them (see GenFxWarp); null = not ported (drawn on the CPU).
     */
    fun warp(type: EffectType, g: Gx): RuntimeShader? = when (type) {
        EffectType.LIQUID_WOBBLE -> {
            // loopNoise(x / sc, y / sc, sp): noise on a circle of 1.5 cells, sp turns per loop
            val a = TAU * g.sp * g.t
            make("liquid wobble", LIQUID_WOBBLE) {
                setFloatUniform("sc", (0.1f + g.p("size") * 0.5f) * g.u)
                setFloatUniform("a0", g.amt * 0.05f * g.u)
                setFloatUniform("circle", 1.5f * cos(a), 1.5f * sin(a))
                setFloatUniform("axis", g.i("axis").toFloat())
                setFloatUniform("seed", seedF(g.seed))
                setFloatUniform("frameOrg", g.orgX.toFloat(), g.orgY.toFloat())
            }
        }
        EffectType.STRETCH_SMEAR -> {
            val d = g.i("dir"); val k = g.p("position") + 0.45f * g.amt * sin(TAU * g.sp * g.t)
            val b = g.bounds
            val line = if (d <= 1) b.top + b.height() * (if (d == 1) 1f - k else k) else b.left + b.width() * (if (d == 2) 1f - k else k)
            make("stretch smear", STRETCH_SMEAR) {
                setFloatUniform("dir", d.coerceIn(0, 5).toFloat())
                setFloatUniform("line", line)
                setFloatUniform("ctr", g.cx, g.cy)
                setFloatUniform("halfW", (if (d == 4) b.width() else b.height()) * abs(k - 0.5f + 0.02f))
                setFloatUniform("fade", g.p("fade"))
                setFloatUniform("span", (if (d == 0 || d == 1 || d == 5) b.height() else b.width()).coerceAtLeast(1f))
                setFloatUniform("frameOrg", g.orgX.toFloat(), g.orgY.toFloat())
            }
        }
        EffectType.SIM_WATER -> SimShaders.water(g)
        else -> GpuWarps.shader(type, g)
    }

    // ---- Flame outline (LightFx) --------------------------------------------------------------------

    /** The farthest a flame reaches on the GPU (pixels); taller ones are drawn on the CPU. */
    const val MAX_FLAME = 128

    private const val FLAME = """
uniform shader content;
uniform float hgt;
uniform float f;
uniform float ph;
uniform float2 size;
uniform float4 inner;
uniform float4 outer;
uniform float4 mid;
uniform float swing;
bool solidAt(float x, float y) {
    return content.eval(float2(x + 0.5, y + 0.5)).a > 100.0 / 255.0;
}
// the distance to (x, y) counts from this row: the unswayed pixel at it (0), only the swayed one
// (1: from one row lower, so a clear pixel beside the shape still gets flame), or neither (-1)
float hitAt(float x, float y) {
    if (y >= size.y) return -1.0;
    if (solidAt(x, y)) return 0.0;
    float sway = floor(sin(y * f * 2.3 + ph) * swing + 0.5);
    float xs = clamp(x + sway, 0.0, size.x - 1.0);
    return xs != x && solidAt(xs, y) ? 1.0 : -1.0;
}
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    // walking down from the pixel: how far below the shape starts (inside it: no flame)
    if (solidAt(x, y)) return half4(0);
    float d = 0.0;
    for (int i = 0; i <= 128; i++) {
        float fi = float(i);
        if (fi > hgt) break;
        float hb = hitAt(x, y + fi);
        if (hb >= 0.0) { d = fi + hb; break; }
    }
    if (d <= 0.0 || d > hgt) return half4(0);
    float k = d / hgt;
    float n = 0.5 + 0.5 * sin(x * f * 5.0 + 2.0 * sin(y * f * 3.0 + ph) + ph * 2.0);
    float v = clamp((1.0 - k) * (0.4 + 0.6 * n) - k * 0.3, 0.0, 1.0);
    if (v <= 0.0) return half4(0);
    float4 col = mid.a <= 0.0 ? mix(inner, outer, k) : k < 0.5 ? mix(inner, mid, k * 2.0) : mix(mid, outer, k * 2.0 - 1.0);
    return half4(col.rgb * v, v);
}"""

    fun flame(hgt: Int, f: Float, ph: Float, w: Int, h: Int, inner: Int, outer: Int, swing: Float = 2f, mid: Int = 0): RuntimeShader? {
        if (hgt > MAX_FLAME) return null
        return make("flame outline", FLAME) {
            setFloatUniform("hgt", hgt.toFloat())
            setFloatUniform("f", f)
            setFloatUniform("ph", ph)
            setFloatUniform("size", w.toFloat(), h.toFloat())
            setColorUniform4("inner", inner)
            setColorUniform4("outer", outer)
            setColorUniform4("mid", mid)
            setFloatUniform("swing", swing)
        }
    }

    /** An ARGB color as a float4 uniform (straight, 0..1). */
    fun RuntimeShader.setColorUniform4(name: String, c: Int) =
        setFloatUniform(name, ((c shr 16) and 0xFF) / 255f, ((c shr 8) and 0xFF) / 255f, (c and 0xFF) / 255f, (c ushr 24) / 255f)
}

/**
 * Background styles ([BgStyles]) as shaders: the style's field (the same formula, in the
 * same cell units) and its palette, computed for every pixel of the layer at full size (the CPU
 * computes at most [BgStyles.MAX_RES] pixels and scales up).
 */
object GpuBgStyles {
    /** AGSL helpers named like those of [BgStyles] (cell units). */
    private const val LIB = GpuPorts.NOISE + """
const float T = 6.2831855;
float fr(float v) { return v - floor(v); }
float sn(float v) { return 0.5 + 0.5 * sin(T * v); }
float cl(float v) { return clamp(v, 0.0, 1.0); }
float ss(float a, float b, float v) { float k = cl((v - a) / (b - a)); return k * k * (3.0 - 2.0 * k); }
float len(float x, float y) { return sqrt(x * x + y * y); }
float h(float a, float b, float s) { return hsh(a, b, s); }
float cellH(float x, float y, float s) { return hsh(floor(x), floor(y), s); }
float dotD(float x, float y) { return len(fr(x) - 0.5, fr(y) - 0.5); }
float ang(float x, float y) { return (x == 0.0 && y == 0.0) ? 0.5 : atan(y, x) / T + 0.5; }
float fbm(float x, float y, float s, int oct) {
    float sum = 0.0; float amp = 0.5; float f = 1.0; float tot = 0.0;
    for (int i = 0; i < 8; i++) {
        if (i >= oct) break;
        float fi = float(i);
        sum += amp * vnoise(x * f + fi * 17.3, y * f - fi * 9.1, s + fi);
        tot += amp; amp *= 0.5; f *= 2.03;
    }
    return sum / tot;
}
float flow(float x, float y, float p, float dx, float dy, float s, int oct) {
    float q = fr(p);
    if (q == 0.0) return fbm(x, y, s, oct);
    float a = fbm(x + q * dx, y + q * dy, s, oct);
    float b = fbm(x + (q - 1.0) * dx, y + (q - 1.0) * dy, s, oct);
    float v = (1.0 - q) * a + q * b;
    return cl(0.5 + (v - 0.5) / sqrt((1.0 - q) * (1.0 - q) + q * q));
}
"""

    /** The dots and lines of [BgStyles] ([BgStyles.dotAt] and on) as they are; or [shape]: as a particle shape, [trail]: as a trail texture. */
    private fun looks(shape: Boolean, trail: Boolean) = "const float DOTS_SHAPED = ${if (shape) "1.0" else "0.0"};\n" +
        FIT + (if (shape) ShapeField.AGSL_SHAPE + "float dotAt(float x, float y, float r) { return r + ownCell(fitX(x), fitY(y), r); }\n" +
            "float shp(float u, float v, float size, float r, float own) { return r + ownCell(u, v, size); }\n"
        else "float dotAt(float x, float y, float r) { return len(fitX(x), fitY(y)); }\nfloat shp(float u, float v, float size, float r, float own) { return own; }\n") + """
float bare() { return 1.0 - DOTS_SHAPED; }
float ptIn(float dist) { return cl(0.5 - dist * 6.0); }
float diaM(float lx, float ly, float r) { float u = fitX(lx); float v = fitY(ly); return shp(u, v, r, r, abs(u) + abs(v)); }
float boxM(float lx, float ly, float r) { float u = fitX(lx); float v = fitY(ly); return shp(u, v, r, r, max(abs(u), abs(v))); }
bool whole() { return DOTS_SHAPED < 0.5 && shpFit.z == 1.0; }
float tileOn(float x, float y) { return mod(floor(x) + floor(y), 2.0); }
float tileIn(float cu, float cv, float lx, float ly) {
    if (DOTS_SHAPED > 0.5) return ptIn(shp(fitX(lx), fitY(ly), 0.42, 0.0, 0.0));
    return cl(0.5 + (0.5 - max(abs(cu), abs(cv)) / shpFit.z) * 24.0);
}
float tileAt(float x, float y) { float u = fr(x) - 0.5; float v = fr(y) - 0.5; return tileIn(u, v, u, v); }
float tileAtD(float x, float y) { float u = fr(x) - 0.5; float v = fr(y) - 0.5; return tileIn(u, v, (u + v) * 0.7071, (u - v) * 0.7071); }
float chkr(float x, float y) { float on = tileOn(x, y); return on < 0.5 || whole() ? on : tileAt(x, y); }
float chkd(float x, float y) { float on = tileOn(x, y); return on < 0.5 || whole() ? on : tileAtD(x, y); }
float chke(float x, float y, float own) { if (whole()) return own; return tileOn(x, y) > 0.5 ? 0.0 : tileAt(x, y); }
float chkde(float x, float y, float own) { if (whole()) return own; return tileOn(x, y) > 0.5 ? 0.0 : tileAtD(x, y); }
float dotD(float x, float y, float r) { return dotAt(fr(x) - 0.5, fr(y) - 0.5, r); }
float dotIn(float x, float y, float r) { return cl(0.5 + (r - dotD(x, y, r)) * 6.0); }
""" + (if (trail) ShapeField.AGSL_TRAIL + """
uniform float trailWide;
float trailOn(float s, float hw, float along) { return trailAt(along, s / max(min(hw * trailWide, 0.5), 0.001)); }
float lineS(float s, float w, float along) { return trailOn(s, w * 2.5, along); }
float lineC(float u, float w, float along) { return trailOn(fr(u + 0.5) - 0.5, w * 2.5, along); }
float lineG(float s, float k, float along) { return trailOn(s, 1.6 / k, along); }
float band(float u, float along) { return trailOn(fr(u + 0.25) - 0.5, 0.3, along); }
""" else """
float lineS(float s, float w, float along) { return cl(0.5 + (w - abs(s)) * 12.0); }
float lineC(float u, float w, float along) { return cl(0.5 + (w - (0.5 - abs(fr(u) - 0.5))) * 12.0); }
float lineG(float s, float k, float along) { return exp(-abs(s) * k); }
float band(float u, float along) { return sn(u); }
""")

    /** [BgStyles.Grid]: what a place in a cell is multiplied by for the shape in it, and that shape's size. */
    private const val FIT = """
uniform float3 shpFit;
float fitX(float v) { return v * shpFit.x; }
float fitY(float v) { return v * shpFit.y; }
"""

    /** The palettes of [BgStyles.color]: value 0..1 → straight color. */
    private const val PALETTE = """
uniform float pal;
uniform float soft;
uniform float4 c1;
uniform float4 c2;
uniform float4 c3;
float4 grad(float v) { return v < 0.5 ? mix(c1, c2, cl(v * 2.0)) : mix(c2, c3, cl((v - 0.5) * 2.0)); }
float3 hsv(float hh) { float3 k = clamp(abs(fract(hh + float3(1.0, 2.0 / 3.0, 1.0 / 3.0)) * 6.0 - 3.0) - 1.0, 0.0, 1.0); return mix(float3(1.0), k, 0.85); }
float4 paint(float v) {
    if (pal < 0.5) return grad(v);
    if (pal < 1.5) return mix(c1, c2, ss(0.5 - soft, 0.5 + soft, v));
    if (pal < 2.5) return mix(mix(c1, c2, ss(0.3333 - soft, 0.3333 + soft, v)), c3, ss(0.6667 - soft, 0.6667 + soft, v));
    if (pal < 3.5) { float g = v * v; return g < 0.6 ? mix(c1, c2, cl(g / 0.6)) : mix(c2, c3, cl((g - 0.6) / 0.4)); }
    if (pal < 4.5) {
        float q = fr(v) * 3.0;
        if (q < 1.0) return mix(c1, c2, q);
        if (q < 2.0) return mix(c2, c3, q - 1.0);
        return mix(c3, c1, q - 2.0);
    }
    if (pal < 5.5) { float q = v * 4.0; float i = floor(q); return grad((i + ss(0.5 - soft * 2.0, 0.5 + soft * 2.0, q - i)) / 4.0); }
    return float4(hsv(fr(v)), 1.0);
}
"""

    /** The frame: layer pixels → the style's cell units, as [BgStyles.renderInto] maps them. */
    private const val MAIN = """
uniform float2 center;
uniform float kcell;
uniform float2 rot;
uniform float2 gridBy;
uniform float phase;
uniform float detail;
uniform float zseed;
half4 main(float2 q) {
    float dx = (q.x - center.x) * kcell; float dy = (q.y - center.y) * kcell;
    float v = field((dx * rot.x + dy * rot.y) / gridBy.x, (-dx * rot.y + dy * rot.x) / gridBy.y, phase, detail, zseed);
    float4 c = paint(cl(v));
    return half4(c.rgb * c.a, c.a);
}"""

    /** Ported styles by name: the body of `float field(float x, float y, float p, float d, float z)`. */
    val BODIES = mapOf(
        "Starfield" to """
    float v = 0.0;
    for (int l = 0; l <= 2; l++) {
        float fl = float(l);
        float sc = 2.0 + fl * 1.5; float xx = x * sc; float yy = y * sc;
        float ix = floor(xx); float iy = floor(yy);
        float hh = h(ix, iy, z + fl);
        float ox = 0.2 + 0.6 * hh + 0.08 * sin(T * (p + hh)); float oy = 0.2 + 0.6 * h(ix, iy, z + 10.0 + fl) + 0.08 * cos(T * (p + hh));
        v = max(v, exp(-len(fr(xx) - ox, fr(yy) - oy) * (25.0 + fl * 10.0)) * (0.5 + 0.5 * sn(p + hh * 3.0)));
    }
    return v;""",
        "Milky way" to """
    float band = exp(-abs(y * 0.7 + x * 0.35) * 0.8) * flow(x * 0.5, y * 0.5, p, 0.4, 0.0, z, 4);
    float st = cellH(x * 8.0, y * 8.0, z + 3.0) > 0.95 ? exp(-dotD(x * 8.0, y * 8.0) * 10.0) : 0.0;
    return max(band * 1.3, st);""",
        "Moonlight" to """
    float dd = len(x - 1.2, y + 1.0);
    if (dd < 0.7) return 1.0;
    return 0.45 * exp(-(dd - 0.7) * 0.6) + 0.1 * sn(p + fbm(x * 0.3, y * 0.3, z, 2));""",
    )

    /** Ported bodies with the extra helpers they need: these and those of GpuBgBasics, GpuBgMore, GpuBgExtra. */
    private val SETS: List<Pair<String, Map<String, String>>> by lazy {
        listOf("" to BODIES, GpuBgBasics.EXTRA to GpuBgBasics.BODIES, GpuBgMore.EXTRA to GpuBgMore.BODIES, GpuBgExtra.EXTRA to GpuBgExtra.BODIES, GpuBgNew.EXTRA to GpuBgNew.BODIES)
    }

    private fun source(extra: String, body: String, shape: Boolean = false, trail: Boolean = false) =
        LIB + looks(shape, trail) + extra + "\n" + PALETTE + "float field(float x, float y, float p, float d, float z) {" + body + "\n}\n" + MAIN

    /** Full shader sources by style index, made once. */
    private val sources: Map<Int, String> by lazy {
        SETS.flatMap { (extra, bodies) ->
            bodies.mapNotNull { (name, body) ->
                val i = BgStyles.indexOf(name)
                if (i < 0) { android.util.Log.w("GpuPorts", "no background style named $name"); null } else i to source(extra, body)
            }
        }.toMap()
    }

    /** Every ported style's shader source by name (for [GpuGen.selfCheck]). */
    fun sources(): Map<String, String> =
        SETS.flatMap { (extra, bodies) -> bodies.map { (name, body) -> "background $name" to source(extra, body) } }.toMap()

    fun has(style: Int) = style in sources

    private val picked = java.util.concurrent.ConcurrentHashMap<Int, String>()

    /** [style]'s source with its dots as a shape and / or its lines as a trail; null = not ported. */
    fun pickedSource(style: Int, shape: Boolean, trail: Boolean): String? {
        val name = BgStyles.get(style).name
        val (extra, bodies) = SETS.lastOrNull { name in it.second } ?: return null
        return picked.getOrPut(style * 4 + (if (shape) 1 else 0) + (if (trail) 2 else 0)) { source(extra, bodies.getValue(name), shape, trail) }
    }

    /**
     * Style [style] as a shader in layer pixels (see [BgStyles.render] for the settings): the
     * field centered on ([cx], [cy]) with [unit] pixels per frame side; null = not ported.
     */
    fun shader(
        style: Int, cx: Float, cy: Float, unit: Float, t: Float, speed: Int,
        scale: Float, angle: Float, detail: Float, soft: Float, seed: Int, c1: Int, c2: Int, c3: Int,
        shape: Int? = null, trail: Int? = null, wide: Float = 1f, sparks: FloatArray? = null, grid: BgStyles.Grid = BgStyles.Grid.PLAIN,
    ): RuntimeShader? {
        val src = (if (shape == null && trail == null) sources[style] else pickedSource(style, shape != null, trail != null)) ?: return null
        val st = BgStyles.get(style)
        if (st.flat) return null
        val rad = Math.toRadians(angle.toDouble())
        return GpuPorts.make("background ${st.name}", src) {
            if (shape != null) ShapeField.setShape(this, shape)
            if (BgPicks.hasSparkles(style)) setFloatUniform("exSparks", sparks?.get(0) ?: 1f, sparks?.get(1) ?: 0f)
            if (trail != null) { ShapeField.setTrail(this, trail); setFloatUniform("trailWide", wide) }
            setFloatUniform("center", cx, cy)
            setFloatUniform("gridBy", grid.x, grid.y); setFloatUniform("shpFit", grid.fitX, grid.fitY, grid.size)
            // cells across the frame's short side: 12 (small) … 1 (large), as in renderInto
            setFloatUniform("kcell", 12f * kotlin.math.exp(-2.5f * scale.coerceIn(0f, 1f)) / unit.coerceAtLeast(1f))
            setFloatUniform("rot", cos(rad).toFloat(), sin(rad).toFloat())
            setFloatUniform("phase", t * speed)
            setFloatUniform("detail", detail.coerceIn(0f, 1f))
            setFloatUniform("zseed", GpuPorts.seedF(seed * 101 + 7))
            setFloatUniform("pal", st.pal.toFloat())
            setFloatUniform("soft", 0.03f + soft.coerceIn(0f, 1f) * 0.3f)
            with(GpuPorts) {
                setColorUniform4("c1", c1); setColorUniform4("c2", c2); setColorUniform4("c3", c3)
            }
        }
    }
}
