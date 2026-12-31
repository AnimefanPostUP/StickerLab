package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.common
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pixel effects whose CPU version goes over the picture more than once (a blur, a search down each
 * column, an average of the whole picture): a chain of shaders over a *sheet*, several layers wide.
 * Region 0 (x < wh.x) is the layer and is handed on untouched, the regions beside it hold numbers
 * in r, g, b ([LIB]'s `enc` / `fld`), and a strip after them the few numbers that hold for the
 * whole picture. The last shader draws the effect. With [GpuFast.passes].
 */
object GpuChains {
    /** Where the sheets are drawn: nodes on the GPU, bitmaps in tests. */
    interface Stage {
        fun sheet(w: Int, h: Int, draw: (Canvas) -> Unit): Layer
        /** [l] ([w] x [h]) through [name] / [src]; null = it does not compile here. */
        fun pass(l: Layer, w: Int, h: Int, name: String, src: String, set: RuntimeShader.() -> Unit): Layer?
        /** [GpuDistance.pack] of [l], counted in 8 directions. */
        fun distances(l: Layer, outside: Boolean, reach: Float, outline: Boolean): Layer?
    }

    /** Width of the strip after the regions. */
    private const val STRIP = 40
    /** Side of the tiles the whole picture's averages are gathered in. */
    private const val TILE = 16
    private const val BLOBS = 16

    /**
     * A number 0..1 in the three colors' bytes (alpha 1: nothing is premultiplied away), byte by byte. As one whole
     * number of 24 bits ([WHOLE]) it came back wrong on a phone (Adreno 750) though not in software, seemingly for its
     * constants past 65504, the most a half float holds: none here. [numbersOff] measures both.
     */
    private const val NUMBERS = """
half4 enc(float v) {
    float q = clamp(v, 0.0, 1.0) * 255.0; float hi = floor(q);
    q = (q - hi) * 256.0; float mid = min(floor(q), 255.0);
    return half4(float4(hi, mid, floor(clamp(q - mid, 0.0, 1.0) * 255.0 + 0.5), 255.0) / 255.0);
}
float dec(float4 c) { float3 b = floor(c.rgb * 255.0 + 0.5); return (b.x + (b.y + b.z / 255.0) / 256.0) / 255.0; }
"""
    private const val WHOLE = """
half4 enc(float v) {
    float q = floor(clamp(v, 0.0, 1.0) * 16777200.0 + 0.5);
    float hi = floor(q / 65536.0); q -= hi * 65536.0; float mid = floor(q / 256.0);
    return half4(float4(hi, mid, q - mid * 256.0, 255.0) / 255.0);
}
float dec(float4 c) { return dot(floor(c.rgb * 255.0 + 0.5), float3(65536.0, 256.0, 1.0)) / 16777200.0; }
"""

    /** How far off (of 1) 256 numbers from 0 to 1 are after a way through a picture on the graphics chip, at worst; [whole]: as numbers of 24 bits. Null = not drawn. */
    fun numbersOff(whole: Boolean): Float? {
        val numbers = if (whole) WHOLE else NUMBERS
        val pool = NodePool()
        try {
            val fx = GpuEffects(256, 4, pool)
            val write = GpuPorts.make("numbers", "uniform shader content;\n$numbers\nhalf4 main(float2 p) { return enc(floor(p.x) / 255.0); }") {} ?: return null
            // (what is off, in steps of 1/255: a byte shows it well enough)
            val read = GpuPorts.make("numbers read", "uniform shader content;\n$numbers\nhalf4 main(float2 p) { float d = dec(float4(content.eval(p))) - floor(p.x) / 255.0; return half4(half3(half(d >= 0.0 && d < 2.0 ? d : (d < 0.0 ? -d : 1.0))), 1.0); }") {} ?: return null
            val s = fx.nodeSurface(256, 4); s.canvas.drawColor(-1)
            val out = GpuDistance.pass(fx, GpuDistance.pass(fx, s.finish() as NodeLayer, write), read)
            val b = GpuFx.render(256, 4) { c -> out.draw(c, 0f, 0f, null) } ?: return null
            return (0 until 256).maxOf { (b.getPixel(it, 1) shr 8) and 255 } / 255f
        } finally { pool.reset() }
    }

    private const val LIB = GpuGen.UNIFORMS + "uniform float2 wh;\nuniform float4 Q;\nuniform float4 c1;\nuniform float4 c2;\n" + GpuGen.LIB + GpuPasses.PLIB + GpuDistance.CODE + """
$NUMBERS// region k at a pixel, clamped to it
float4 reg(float x, float y, float k) { return float4(content.eval(float2(clamp(x, 0.0, wh.x - 1.0) + 0.5 + wh.x * k, clamp(y, 0.0, wh.y - 1.0) + 0.5))); }
float fld(float x, float y) { return dec(reg(x, y, 1.0)); }
bool shape(float4 c) { return c.a * 255.0 > 128.5; }
// Gx.mix, Px.lerp
float3 mx(float3 a, float3 b, float f) { return mix(a, b, clamp(f, 0.0, 1.0)); }
// the distance a pack (its offsets in region k) has at a pixel, in 8 directions as Px.distance counts
float octd(float x, float y, float k) {
    float2 o = dfDec(reg(x, y, k));
    if (o.x < -2047.5) return 1e6;
    o = abs(o);
    return max(o.x, o.y) + 0.414 * min(o.x, o.y);
}
"""

    /** [Px.edges] of an amount [of] (x, y). */
    private fun sobelOf(name: String, of: String) = """
float ${name}V(float x, float y) { float4 v = atc(x, y); return $of; }
float $name(float x, float y) {
    float a = ${name}V(x - 1.0, y - 1.0); float b = ${name}V(x, y - 1.0); float c = ${name}V(x + 1.0, y - 1.0);
    float d = ${name}V(x - 1.0, y); float e = ${name}V(x + 1.0, y);
    float f = ${name}V(x - 1.0, y + 1.0); float g = ${name}V(x, y + 1.0); float h = ${name}V(x + 1.0, y + 1.0);
    return length(float2(c + 2.0 * e + h - a - 2.0 * d - f, f + 2.0 * g + h - a - 2.0 * b - c));
}
"""

    /** A pass that changes region 1 only: there, [body] returns its pixel at the whole (x, y). */
    private fun inRegion(body: String, decl: String = "", from: Int = 1, until: Int = 2) = "$LIB$decl\n" + """
half4 main(float2 p) {
    if (p.x < wh.x * $from.0 || p.x >= wh.x * $until.0) return content.eval(p);
    float x = floor(p.x - wh.x * $from.0); float y = floor(p.y);
$body
}"""

    /** The last pass: [body] draws the effect at the whole (x, y) of the layer. */
    private fun last(body: String, decl: String = "") = "$LIB$decl\n" + """
half4 main(float2 p) {
    if (p.x >= wh.x) return half4(0.0);
    float x = floor(p.x); float y = floor(p.y);
$body
}"""

    /**
     * Along (Q.x, Q.y) a triangle of 2 Q.z - 1 values, Q.w px apart, over [of] (x, y). Two of these
     * after each other (Q.w = 1, then Q.w = the first one's Q.z) are [Px.blur] with few reads and
     * without holes between them.
     */
    private fun blurOf(of: String, decl: String = "", region: Int = 1) = inRegion("""
    float sum = 0.0; float ws = 0.0;
    for (int i = -40; i <= 40; i++) {
        float wt = Q.z - abs(float(i));
        if (wt > 0.0) { float o = float(i) * Q.w; sum += wt * $of(x + o * Q.x, y + o * Q.y); ws += wt; }
    }
    return enc(sum / ws);""", decl, region, region + 1)

    private val BLUR = blurOf("fld")
    private val BLUR_2 = blurOf("fld2", "float fld2(float x, float y) { return dec(reg(x, y, 2.0)); }", 2)
    private val BLUR_LIGHT = blurOf("lw")
    private val BLUR_LIGHT_2 = blurOf("lw", region = 2)
    private val BLUR_ALPHA = blurOf("alphaAt", "float alphaAt(float x, float y) { return atc(x, y).a; }")
    private val BLUR_LUM = blurOf("lumAt", "float lumAt(float x, float y) { return lum(atc(x, y).rgb); }")
    private val BLUR_TONE = blurOf("toneAt", "float toneAt(float x, float y) { float4 v = atc(x, y); return lum(v.rgb) * 0.7 + v.a * 0.3; }")

    /** Region 1: how many px above a pixel the nearest one is that [mark] (x, y) picks; [CLIMB] doubles how far it was looked for. */
    private fun above(mark: String, decl: String) = inRegion("    return $mark(x, y) ? enc(0.0) : enc(1.0);", decl)
    private const val FAR = "4096.0"
    private val CLIMB = inRegion("""
    float d = fld(x, y);
    if (y - Q.x >= 0.0) d = min(d, fld(x, y - Q.x) + Q.x / $FAR);
    return enc(d);""")

    /** In a strip [TILE] x [TILE] tiles, each over the whole picture: the average color of what [pick] (x, y, color, tile) takes (premultiplied by its share). */
    private fun gather(at: Int, tiles: Int, pick: String, decl: String = "") = "$LIB$decl\n" + """
half4 main(float2 p) {
    float2 q = floor(p) - float2(wh.x * $at.0, 0.0);
    if (q.x < 0.0 || q.x >= $TILE.0 || q.y >= ${TILE * tiles}.0) return content.eval(p);
    float tile = floor(q.y / $TILE.0); q.y -= tile * $TILE.0;
    float2 size = wh / $TILE.0;
    float4 sum = float4(0.0);
    for (int j = 0; j < 12; j++) for (int i = 0; i < 12; i++) {
        float2 s = floor((q + (float2(float(i), float(j)) + 0.5) / 12.0) * size);
        float4 c = at(s.x, s.y);
        if ($pick) sum += float4(c.rgb, 1.0);
    }
    return half4(sum / 144.0);
}"""

    /** AGSL `average(tile, x0)`: the color of a gathered tile whose strip starts at x0 (0 = nothing in it). */
    private const val AVERAGE = """
float4 average(float tile, float x0) {
    float4 sum = float4(0.0);
    for (int j = 0; j < $TILE; j++) for (int i = 0; i < $TILE; i++) sum += float4(content.eval(float2(x0 + float(i) + 0.5, tile * $TILE.0 + float(j) + 0.5)));
    return sum.a > 0.0 ? float4(sum.rgb / sum.a, 1.0) : float4(0.0);
}
"""

    /** Moves the averages of [tiles] tiles into single pixels beside them. */
    private fun averages(at: Int, tiles: Int) = LIB + AVERAGE + """
half4 main(float2 p) {
    float2 q = floor(p) - float2(wh.x * $at.0, 0.0);
    if (q.x != $TILE.0 || q.y >= $tiles.0) return content.eval(p);
    return half4(average(q.y, wh.x * $at.0));
}"""

    // ---- e-ink, interlace: the layer beside a picture of another moment ---------------------------------

    private val E_INK = last("""
    float4 s = here(p); float4 g = unp(reg(x, y, 1.0)) * A.w;
    float al = max(s.a, g.a * amt * 0.35);
    if (al * 255.0 < 1.0) return half4(0.0);
    float v = 1.0;
    float2 m = mod(floor(float2(x, y) / B.x), 4.0); float2 lo = mod(m, 2.0); float2 hi = floor(m / 2.0);
    float bay = (4.0 * mod(2.0 * lo.x + 3.0 * lo.y, 4.0) + mod(2.0 * hi.x + 3.0 * hi.y, 4.0) + 0.5) / 16.0;
    if (!none(s)) v = floor(lum(s.rgb) * A.x + bay) / A.x;
    if (!none(g)) v = mix(v, lum(g.rgb), amt * 0.3);
    if (A.z > 0.5) v = 1.0 - v;
    return o4(A.y > 1.5 ? c2.rgb : (A.y > 0.5 ? c1.rgb : mx(c1.rgb, c2.rgb, v)), al);""")

    private val INTERLACE = last("""
    if (mod(floor((A.z > 0.5 ? x : y) / A.x), 2.0) < 0.5) { float4 s = float4(content.eval(p)); return half4(float4(min(s.rgb * A.w, float3(s.a)), s.a)); }
    if (A.z > 0.5) {
        float ys = y + 0.5 - A.y;
        return ys < 0.0 || ys >= wh.y ? half4(0.0) : content.eval(float2(x + 0.5 + wh.x, clamp(ys, 0.5, wh.y - 0.5)));
    }
    float xs = x + 0.5 - A.y;
    if (xs < 0.0 || xs >= wh.x) return half4(0.0);
    return content.eval(float2(clamp(xs, 0.5, wh.x - 0.5) + wh.x, y + 0.5));""")

    // ---- blurs ------------------------------------------------------------------------------------------

    private val INFLATE = last("""
    float gx = (fld(x + 1.0, y) - fld(x - 1.0, y)) * 0.5; float gy = (fld(x, y + 1.0) - fld(x, y - 1.0)) * 0.5;
    float2 q = float2(x + 0.5 + gx * A.z, y + 0.5 + gy * A.z);
    if (q.x < 0.0 || q.x >= wh.x) return half4(0.0);
    float4 s = smp(min(q.x, wh.x - 0.5), q.y);
    if (none(s)) return half4(0.0);
    float l = 0.0;
    if (A.w > 0.5) l = (clamp((gx * B.x + gy * B.y) * A.y * 1.4, 0.0, 1.0) * 0.35 * A.x - clamp(-(gx * B.x + gy * B.y) * A.y * 1.4, 0.0, 1.0) * 0.2 * A.x) * B.z;
    return o4(s.rgb + l, s.a);""")

    /** The way the strokes run, from the blurred brightness. */
    private val FLOW_WAY = inRegion("""
    float gx = fld(x + 1.0, y) - fld(x - 1.0, y); float gy = fld(x, y + 1.0) - fld(x, y - 1.0);
    float2 v = float2(-gy * 40.0 * B.w + B.x * 0.02, gx * 40.0 * B.w + B.y * 0.02);
    return dfEnc(floor(v / max(length(v), 1e-6) * 2000.0 + 0.5));""")

    private val FLOW_LINES = last("""
    float4 s = here(p);
    if (none(s)) return half4(0.0);
    float sum = 0.0; float wsum = 0.0;
    for (int d = 0; d < 2; d++) {
        float sg = d == 0 ? 1.0 : -1.0; float2 q = float2(x + 0.5, y + 0.5);
        for (int k = 0; k < 10; k++) {
            float wt = sp == 0.0 ? 1.0 : 0.55 + 0.45 * cos(T * (sg * float(k) * A.y / A.x - B.z));
            sum += ghash(tr(q.x / A.z), tr(q.y / A.z), 3.0) * wt; wsum += wt;
            q += dfDec(reg(tr(q.x), tr(q.y), 1.0)) / 2000.0 * A.y * sg;
        }
    }
    float v = 0.5 + (sum / max(wsum, 1e-6) - 0.5) * A.w;
    if (C.x > 0.5) return o4(mix(s.rgb, c1.rgb, clamp(v, 0.0, 1.0)), s.a);
    return o4(s.rgb * (0.6 + 0.6 * clamp(v, 0.0, 1.0)), s.a);""")

    private val TRACE = sobelOf("edA", "v.a") + sobelOf("edL", "v.a * lum(v.rgb)") + "float trace(float x, float y) { return sm(0.25, 0.7, edA(x, y) + edL(x, y) * 0.6); }\n"
    private val SCOPE_TRACE = inRegion("    return enc(trace(x, y));", TRACE)
    private val OSCILLOSCOPE = last("""
    float tr0 = trace(x, y);
    float de = sp == 0.0 ? 1.0 : 0.2 + 0.8 * exp(-fract(A.x - (A.w > 1.5 ? (y - bnd.y) / max(1.0, bnd.w - bnd.y) : (A.w > 0.5 ? (x - bnd.x) / max(1.0, bnd.z - bnd.x) : turnsOf(y - ctr.y, x - ctr.x)))) * B.x);
    float v = (tr0 + fld(x, y) * 1.8) * de * amt;
    float4 o = float4(0.0);
    if (v > 0.003) { float a = min(v, 1.0); o = float4(mx(c1.rgb, float3(1.0), tr0 * de - 0.45) * a, a); }
    if (A.y > 0.5 && x >= bnd.x - A.z && x <= bnd.z + A.z && y >= bnd.y - A.z && y <= bnd.w + A.z) o += float4(c2.rgb * c2.a, c2.a) * (1.0 - o.a);
    return half4(o);""", TRACE)

    // ---- averages of the whole picture ------------------------------------------------------------------

    private const val LEVEL = "float level(float x, float y) { return atc(x, y).a * 255.0 < 99.5 ? -1.0 : clamp(floor(fld(x, y) * A.x + 1e-4), 0.0, A.x - 1.0); }\n"
    private val PAPER_GATHER = gather(2, 8, "level(s.x, s.y) == tile", LEVEL)
    private val PAPER_AVERAGE = averages(2, 8)
    private val PAPER_LAYERS = last("""
    float l = level(x, y);
    if (l < 0.0) return half4(0.0);
    float shade = 0.0;
    for (int k = 1; k <= 3; k++) {
        float xx = tr(x + A.y * float(k)); float yy = tr(y + A.z * float(k));
        if (xx >= 0.0 && xx < wh.x && yy >= 0.0 && yy < wh.y && level(xx, yy) > l) shade += 1.0;
    }
    float3 c = float4(content.eval(float2(wh.x * 2.0 + $TILE.5, l + 0.5))).rgb;
    if (B.x > 0.5) c = mix(c1.rgb, c2.rgb, l / max(1.0, A.x - 1.0));
    return o4(c * (1.0 - shade / 3.0 * B.y) * (0.97 + 0.06 * ghash(x, y, 2.0)), here(p).a);""", LEVEL)

    private val GOO_GATHER = gather(2, 1, "shape(c)")
    /** The blobs' ways out (x, y), how far each is out now and its size: the CPU's own. */
    private const val BLOB = "uniform float4 gd[$BLOBS];\n"
    /** In the strip, from 20 on: pixel (x, y) = how far out blob y's way last meets the shape in the x-th [LOOK] px of it (0 = not), + 1. */
    private const val LOOK = 256
    private val GOO_REACH = "$LIB$BLOB" + """
half4 main(float2 p) {
    float2 q = floor(p) - float2(wh.x * 2.0 + 20.0, 0.0);
    if (q.x < 0.0 || q.x >= 16.0 || q.y >= A.x) return content.eval(p);
    float2 way = float2(1.0, 0.0);
    for (int i = 0; i < $BLOBS; i++) if (float(i) == q.y) way = gd[i].xy;
    float far = 0.0;
    for (int i = 0; i < $LOOK; i++) {
        float d = q.x * $LOOK.0 + float(i);
        float2 s = floor(ctr + way * d);
        if (d < rad * 2.5 && s.x >= 0.0 && s.y >= 0.0 && s.x < wh.x && s.y < wh.y && float(content.eval(s + 0.5).a) > 0.5) far = d + 1.0;
    }
    return enc(far / $FAR);
}"""
    /** At x = 36 how far out the shape goes, at 37 the color there, at (37, [BLOBS]) the picture's average. */
    private val GOO_COLOR = "$LIB$BLOB$AVERAGE" + """
half4 main(float2 p) {
    float2 q = floor(p) - float2(wh.x * 2.0 + 36.0, 0.0);
    if (q.x < 0.0 || q.x > 1.0 || q.y > $BLOBS.0) return content.eval(p);
    if (q.y < $BLOBS.0) {
        float far = 0.0;
        for (int i = 0; i < 16; i++) far = max(far, dec(float4(content.eval(float2(wh.x * 2.0 + 20.5 + float(i), q.y + 0.5)))));
        far = max(0.0, far * $FAR - 1.0);
        if (q.x < 0.5) return enc(far / $FAR);
        float2 way = float2(1.0, 0.0);
        for (int i = 0; i < $BLOBS; i++) if (float(i) == q.y) way = gd[i].xy;
        float2 s = ctr + way * max(0.0, far - 2.0);
        float4 c = s.x < 0.5 || s.x > wh.x - 0.5 ? float4(0.0) : smp(s.x, s.y);
        if (c.a * 255.0 >= 99.5) return half4(float4(c.rgb, 1.0));
    }
    return half4(average(0.0, wh.x * 2.0));
}"""
    private val GOOEY = last("""
    float v = fld(x, y); float bv = 0.0; float bk = $BLOBS.0;
    float2 q = float2(x + 0.5, y + 0.5);
    for (int k = 0; k < $BLOBS; k++) {
        if (float(k) >= A.x) break;
        float4 gk = gd[k];
        float far = dec(float4(content.eval(float2(wh.x * 2.0 + 36.5, float(k) + 0.5)))) * $FAR;
        float2 e = ctr + gk.xy * (far - A.y * 0.3); float2 way = gk.xy * gk.z; float2 b = e + way;
        float r = gk.w * 1.6; float2 d = q - b;
        float g1 = clamp(1.0 - dot(d, d) / (r * r), 0.0, 1.0); g1 *= g1;
        float2 n = q - e - way * clamp(dot(q - e, way) / max(dot(way, way), 1e-3), 0.0, 1.0);
        float nr = gk.w * 0.8;
        float g2 = clamp(1.0 - dot(n, n) / (nr * nr), 0.0, 1.0); g2 *= g2 * 0.8;
        float g = max(g1, g2);
        v += g;
        if (g > bv) { bv = g; bk = float(k); }
    }
    float a = sm(0.42, 0.58, v);
    float4 s = here(p);
    if (a <= 0.0 && none(s)) return half4(0.0);
    float3 o = s.rgb;
    if (s.a * 255.0 < 100.5) {
        o = float4(content.eval(float2(wh.x * 2.0 + 37.5, bk + 0.5))).rgb;
        if (B.x > 0.5) o = c1.rgb;
        if (A.z > 0.5) o += 0.3 * clamp(1.0 - abs(v - 0.62) * 8.0, 0.0, 1.0);
    }
    return o4(o, max(s.a, a));""", BLOB)

    private val MORPH_GATHER = gather(4, 1, "shape(c)")
    private val MORPH_AVERAGE = averages(4, 1)
    /** Regions: the layer, its outline's distances, the target, its outline's distances. */
    private val MORPH_SHAPE = last("""
    float a = clamp(mix(away(x, y, 0.0), away(x, y, 2.0), A.x) + 0.5, 0.0, 1.0);
    if (a <= 0.0) return half4(0.0);
    float4 o = here(p);
    if (o.a * 255.0 < 127.5) {
        o = float4(content.eval(float2(wh.x * 4.0 + $TILE.5, 0.5)));
        if (o.a < 0.5) o = c1;
        float2 s = float2(x + 0.5, y + 0.5);
        for (int k = 0; k < 5; k++) {
            s = ctr + (s - ctr) * 0.75;
            float4 v = s.x < 0.5 || s.x > wh.x - 0.5 ? float4(0.0) : smp(s.x, s.y);
            if (v.a * 255.0 >= 127.5) { o = v; break; }
        }
    }
    return o4(A.y > 0.5 ? mx(o.rgb, c1.rgb, A.x) : o.rgb, a);""", """
float away(float x, float y, float k) {
    float d = octd(x, y, k + 1.0);
    if (reg(x, y, k).a * 255.0 < 127.5) return 0.5 - min(d, A.z);
    return min(min(d, min(min(x, y), min(wh.x - 1.0 - x, wh.y - 1.0 - y))) + 1.0, A.z) - 0.5;
}
""")

    /** Regions: the layer, the distances inside it, those outside. (From one search of the outline a thin tube is off on slants.) */
    private val NEON_TUBE = last("""
    float4 c = here(p);
    float sd = c.a * 255.0 >= 127.5 ? -min(min(octd(x, y, 1.0), min(min(x, y), min(wh.x - 1.0 - x, wh.y - 1.0 - y)) + 1.0), A.x * 4.0) : min(octd(x, y, 2.0), A.y * 4.0);
    float q = (sd + A.x) / (A.x * 0.55);
    float core = exp(-q * q);
    float glow = (exp(-max(0.0, sd) / A.y) * 0.55 + exp(-abs(sd + A.x) / (A.x * 3.0)) * 0.3) * A.w;
    float3 lit = mix(c1.rgb, float3(1.0), core * 0.7);
    if (!none(c)) return o4(c.rgb * (1.0 - A.z) + lit * (core * A.w + glow), c.a);
    return glow > 0.01 ? o4(lit, glow) : half4(0.0);""")

    // ---- searches along rows and columns ----------------------------------------------------------------

    private val SNOW_EDGES = above("topEdge", "bool topEdge(float x, float y) { return y >= 1.0 && shape(at(x, y)) && !shape(at(x, y - 1.0)); }\n")
    private val SNOW_PILE = last("""
    float th = A.x * (1.0 - A.y * 0.7 + A.y * 1.4 * gnoise(x / A.z, 0.5, 3.0));
    float4 o = float4(content.eval(p));
    // the edge above or at this pixel, then the lowest one whose snow comes up here, over it
    o = pile(o, x, y, edgeAbove(x, y), th);
    float e = edgeAbove(x, min(ceil(y + 1.0 + th) - 1.0, wh.y - 1.0));
    if (e > y) o = pile(o, x, y, e, th);
    return half4(o);""", """
float edgeAbove(float x, float y) { float d = fld(x, y) * $FAR; return d > A.w ? -1.0 : floor(y - d + 0.5); }
float4 pile(float4 o, float x, float y, float e, float th) {
    if (e < 1.0) return o;
    float top = e - th; float bot = e + th * B.x; float y0 = max(0.0, floor(top));
    if (y < y0 || y > floor(bot) || (y > e && !shape(at(x, y)))) return o;
    float a = y == y0 ? clamp(1.0 - (top - y0), 0.0, 1.0) : 1.0;
    float3 c = mx(c1.rgb, c2.rgb, sm(0.55, 1.0, (y - top) / (bot - top)));
    if (sp != 0.0) {
        float g = ghash(x, y, 9.0);
        if (g > B.y) c = mx(c, float3(1.0), sin(T * (abs(sp) * t + g * 37.0)) * 1.5);
    }
    return float4(c * a, a) + o * (1.0 - a);
}
""")

    /** Region 1: how far to the shape at the right and the left, region 2: below and above (0 = on it). */
    private val FRAY_START = inRegion("    return shape(at(mod(x, wh.x), y)) ? dfEnc(float2(0.0)) : dfEnc(float2(2047.0));", until = 3)
    private val FRAY_STEP = inRegion("""
    bool down = x >= wh.x; float k = down ? 2.0 : 1.0; x = mod(x, wh.x);
    float2 way = down ? float2(0.0, Q.x) : float2(Q.x, 0.0);
    float2 d = dfDec(reg(x, y, k));
    if (x + way.x < wh.x && y + way.y < wh.y) d.x = min(d.x, dfDec(reg(x + way.x, y + way.y, k)).x + Q.x);
    if (x >= way.x && y >= way.y) d.y = min(d.y, dfDec(reg(x - way.x, y - way.y, k)).y + Q.x);
    return dfEnc(min(d, 2047.0));""", until = 3)
    private val FRAYED_EDGES = last("""
    float4 o = float4(content.eval(p));
    if (o.a * 255.0 > 128.5) return half4(o);
    // a thread waves into the rows (columns) beside the one it hangs from
    for (int j = -14; j <= 14; j++) {
        float w = float(j);
        if (B.x > 1.5 || abs(w) > A.w || y - w < 0.0 || y - w >= wh.y || ghash(y - w, 1.0, 0.0) > A.y) continue;
        float2 d = dfDec(reg(x, y - w, 1.0));
        o = thread(o, d.x, w, x + d.x, y - w, y - w, 10.0);
        o = thread(o, d.y, w, x - d.y, y - w, y - w, 20.0);
    }
    for (int j = -14; j <= 14; j++) {
        float w = float(j);
        if ((B.x > 0.5 && B.x < 1.5) || abs(w) > A.w || x - w < 0.0 || x - w >= wh.x || ghash(x - w, 2.0, 0.0) > A.y) continue;
        float2 d = dfDec(reg(x - w, y, 2.0));
        if (B.x < 2.5) o = thread(o, d.x, w, x - w, y + d.x, x - w, 30.0);
        o = thread(o, d.y, w, x - w, y - d.y, x - w, 40.0);
    }
    return half4(o);""", """
// the thread [d] px long up to here from the shape's pixel (sx, sy), if it is there after waving [w] px aside
float4 thread(float4 o, float d, float w, float sx, float sy, float key, float side) {
    float ln = floor(A.x * (0.3 + 0.7 * ghash(key, 4.0, side)));
    if (d < 1.0 || d > ln) return o;
    float q = d / ln;
    float wv = sp == 0.0 ? 0.0 : A.z * q * q * sin(T * (abs(sp) * t + ghash(key, 5.0, side)));
    if (tr(wv + 0.5) != w) return o;
    float a = 1.0 - q * 0.6;
    return float4(clamp((B.y > 0.5 ? c1.rgb : atc(sx, sy).rgb) * (0.9 - 0.2 * q), 0.0, 1.0) * a, a) + o * (1.0 - a);
}
""")

    /** The paint a pixel gets through the stencil: red = the first, green = the second. */
    private val STENCIL_INK = LIB + """
half4 main(float2 p) {
    float4 s = here(p);
    if (s.a * 255.0 < 127.5) return half4(0.0);
    float l = C.x > 0.5 ? 1.0 - lum(s.rgb) : lum(s.rgb);
    if (l < A.x) return half4(1.0, 0.0, 0.0, 1.0);
    return A.y > 0.5 && l < A.x + 0.25 ? half4(0.0, 1.0, 0.0, 1.0) : half4(0.0);
}"""
    private val STENCIL_ABOVE = above("inked", "bool inked(float x, float y) { return at(x, y).a > 0.5; }\n")
    /** Regions: the ink, how far above the next ink is, the distances to the ink. */
    private val STENCIL_SPRAY = last("""
    float4 k = float4(content.eval(p));
    if (k.a > 0.5) return o4(k.g > 0.5 ? c2.rgb : c1.rgb, 0.85 + 0.15 * ghash(x, y, 3.0));
    float gi = floor(x / B.x); float wd = 0.5 - abs(fract(x / B.x) - 0.5);
    float up = floor(fld(x, y) * $FAR + 0.5);
    if (ghash(gi, 0.0, 17.0) < A.w * 0.35 && wd > 0.2 && y - up >= 0.0 && up < B.y * (0.3 + 0.7 * ghash(gi, 1.0, 19.0)) * B.z * wd * 2.0)
        return o4(at(x, y - up).g > 0.5 ? c2.rgb : c1.rgb, 1.0);
    float d = octd(x, y, 2.0);
    float q = 1.0 - d / A.z;
    if (d < A.z && ghash(x, y, 7.0) < q * q * 0.55) return o4(c1.rgb, 200.0 / 255.0);
    return half4(0.0);""")

    /** Region 1: what shines, summed up fading from the left; region 2: from the right (averages, so they stay in 0..1). */
    private const val SHINE = "float shine(float x, float y) { float4 v = at(x, y); return max(0.0, lum(v.rgb) - A.x) / max(0.02, 1.0 - A.x) * v.a; }\n"
    private val STREAK_START = inRegion("    return enc(shine(mod(x, wh.x), y));", SHINE, until = 3)
    private val STREAK_STEP = inRegion("""
    float k = x >= wh.x ? 2.0 : 1.0; x = mod(x, wh.x);
    float xs = k > 1.5 ? x + Q.x : x - Q.x;
    float o = xs < 0.0 || xs >= wh.x ? 0.0 : dec(reg(xs, y, k));
    return enc((dec(reg(x, y, k)) + Q.y * o) / (1.0 + Q.y));""", until = 3)
    private val ANAMORPHIC = last("""
    float v = (streak(x, max(0.0, y - 1.0)) + 2.0 * streak(x, y) + streak(x, min(wh.y - 1.0, y + 1.0))) * 0.25;
    float st = (1.0 - exp(-v * B.x)) * A.y;
    float4 s = float4(content.eval(p));
    if (st <= 0.002) return half4(s);
    float a = max(s.a, min(1.0, st));
    return half4(float4(min(s.rgb + c1.rgb * st, a), a));""", SHINE +
        "float streak(float x, float y) { return (dec(reg(x, y, 1.0)) + dec(reg(x, y, 2.0))) * A.z - shine(x, y); }\n")

    // ---- shaped bokeh -----------------------------------------------------------------------------------

    /** Side of the shape's picture, and how many of its radii fit from its middle to its edge. */
    private const val STAMP = 128
    private const val ROOM = 1.5f
    /** (Region 1: [CELLS].) */
    private val SHAPED_BOKEH = last("""
    float4 s = float4(content.eval(p));
    float4 o = float4(0.0);
    float2 q = float2(x + 0.5, y + 0.5); float2 c0 = floor(q / A.x);
    for (int j = -4; j <= 4; j++) for (int i = -4; i <= 4; i++) {
        float2 c = c0 + float2(float(i), float(j));
        if (c.x < 0.0 || c.y < 0.0 || c.x * A.x >= wh.x || c.y * A.x >= wh.y) continue;
        float2 d = q - (c + 0.5) * A.x;
        if (max(abs(d.x), abs(d.y)) > A.y * 1.2 * ${ROOM}) continue;
        float4 cc = unp(reg(c.x, c.y, 1.0));
        float v = lum(cc.rgb) * cc.a;
        if (v <= A.z) continue;
        float k = (v - A.z) / max(0.02, 1.0 - A.z);
        float tw = sp == 0.0 ? 1.0 : 0.75 + 0.25 * sin(T * (abs(sp) * t + ghash(c.x, c.y, 1.0)));
        d /= A.y * (0.6 + 0.6 * k) * tw * ${ROOM};
        d = float2(d.x * B.x + d.y * B.y, d.y * B.x - d.x * B.y);
        if (max(abs(d.x), abs(d.y)) >= 0.98) continue;
        float a = clamp(amt * 0.45 * k * tw, 0.0, 1.0) * float(content.eval(float2(wh.x * 2.0, 0.0) + (d * 0.5 + 0.5) * $STAMP.0).a);
        o = float4(mix(cc.rgb, float3(1.0), B.z) * a, a) + o * (1.0 - a);
    }
    if (o.a <= 0.002) return half4(s);
    float a = max(s.a, o.a);
    return half4(float4(min(s.rgb + o.rgb, a), a));""")

    private val stamps = HashMap<Int, Bitmap>()

    /** Shape [k] blurred as the CPU blurs its middle-sized ones, white. */
    private fun stamp(g: Gx, k: Int): Bitmap = synchronized(stamps) {
        stamps.getOrPut(k) {
            Bitmap.createBitmap(STAMP, STAMP, Bitmap.Config.ARGB_8888).also { bmp ->
                val m = STAMP / 2f; val r = m / ROOM; val path = Path()
                when (k) {
                    0 -> g.heart(path, m, m, r * 0.7f)
                    1 -> g.star(path, m, m, r, 5, 0.45f)
                    2 -> for (i in 0..5) { val a = TAU * i / 6f + TAU / 12f; val px = m + cos(a) * r; val py = m + sin(a) * r; if (i == 0) path.moveTo(px, py) else path.lineTo(px, py) }
                    4 -> { path.moveTo(m, m - r); path.lineTo(m + r * 0.72f, m); path.lineTo(m, m + r); path.lineTo(m - r * 0.72f, m) }
                    5 -> { path.addCircle(m, m, r, Path.Direction.CW); path.addCircle(m, m, r * 0.6f, Path.Direction.CCW) }
                    else -> path.addCircle(m, m, r, Path.Direction.CW)
                }
                path.close()
                Canvas(bmp).drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1; maskFilter = BlurMaskFilter(r * 0.15f / 0.9f, BlurMaskFilter.Blur.NORMAL) })
            }
        }
    }

    // ---- cells ------------------------------------------------------------------------------------------

    private const val PREM = "float4 prem(float4 c) { return float4(c.rgb * c.a, c.a); }\n"
    /** Region 1: the average color of the grid's cell (x, y), cells of A.x px. */
    private val CELLS = inRegion("    return x * A.x < wh.x && y * A.x < wh.y ? half4(prem(blockAvg(x * A.x, y * A.x, A.x))) : half4(0.0);", PREM)
    private val PIXEL_OUTLINE = last("""
    float4 s = float4(content.eval(p));
    float i = floor(x / A.x); float j = floor(y / A.x);
    if (solid(i, j)) return half4(s);
    float ring = 0.0;
    for (int dj = -2; dj <= 2; dj++) for (int di = -2; di <= 2; di++) {
        float r = B.x > 0.5 ? abs(float(di)) + abs(float(dj)) : max(abs(float(di)), abs(float(dj)));
        if (r > 0.5 && r < 2.5 && (r < 1.5 || A.z > 0.5) && (ring < 0.5 || r < ring) && solid(i + float(di), j + float(dj))) ring = r;
    }
    if (ring < 0.5) return half4(s);
    float2 q = float2(x - i * A.x, y - j * A.x);
    if (min(q.x, q.y) < B.z || max(q.x, q.y) >= A.x - B.z) return half4(s);
    float4 c = ring > 1.5 || (A.w > 0.5 && mod((B.y < 0.5 ? i + j : (B.y < 1.5 ? 0.0 : j)) + A.y, 2.0) < 0.5) ? c2 : c1;
    return half4(s + float4(c.rgb, 1.0) * c.a * (1.0 - s.a));""", """
bool solid(float i, float j) { return i >= 0.0 && j >= 0.0 && i * A.x < wh.x && j * A.x < wh.y && a8(reg(i, j, 1.0)) > 100.0; }
""")

    /** Circle packing's sizes (sz) and the row in region 1 where the grid of each begins (og). */
    private const val PACK = PREM + """
uniform float4 sz;
uniform float4 og;
uniform float2 g0;
float size(int l) { return l == 0 ? sz.x : (l == 1 ? sz.y : (l == 2 ? sz.z : sz.w)); }
float2 begin(int l) { return float2(0.0, l == 0 ? og.x : (l == 1 ? og.y : (l == 2 ? og.z : og.w))); }
float2 cells(int l) { return ceil((wh - g0) / size(l)); }
float4 cell(int l, float2 c) {
    float2 n = cells(l);
    if (c.x < 0.0 || c.y < 0.0 || c.x >= n.x || c.y >= n.y) return float4(0.0);
    float2 q = begin(l) + c;
    return unp(reg(q.x, q.y, 1.0));
}
"""
    private val PACK_CELLS = inRegion("""
    for (int l = 0; l < 4; l++) {
        if (float(l) >= A.x) break;
        float2 c = float2(x, y) - begin(l); float2 n = cells(l);
        if (c.x >= 0.0 && c.y >= 0.0 && c.x < n.x && c.y < n.y) return half4(prem(blockAvg(g0.x + c.x * size(l), g0.y + c.y * size(l), size(l))));
    }
    return half4(0.0);""", PACK)
    private val CIRCLE_PACK = last("""
    for (int l = 0; l < 4; l++) {
        if (float(l) >= A.x) break;
        float s = size(l); float2 c = floor((float2(x, y) - g0) / s);
        float2 fc = c - floor((frameOrg - g0) / s + 0.5);
        float4 g = cell(l, c);
        bool even = a8(g) >= 128.0;
        if (float(l) < A.x - 1.5) {
            // one circle where it is covered and its four quarters look alike
            even = a8(g) >= 235.0;
            if (even) {
                float mn = 9.0; float mx = -9.0;
                for (int j = 0; j < 2; j++) for (int i = 0; i < 2; i++) {
                    float4 v = quarter(l, c * 2.0 + float2(float(i), float(j)));
                    if (a8(v) < 200.0) even = false;
                    mn = min(mn, lum(v.rgb)); mx = max(mx, lum(v.rgb));
                }
                if (mx - mn >= 0.1) even = false;
            }
        }
        if (!even) continue;
        float fl = float(l);
        float br = sp == 0.0 ? 1.0 : 0.92 + 0.08 * sin(T * (sp * t + ghash(fc.x, fc.y, fl)));
        float2 m = g0 + (c + 0.5) * s + (float2(ghash(fc.x, fc.y, fl + 7.0), ghash(fc.x, fc.y, fl + 9.0)) - 0.5) * s * A.w;
        float r = s * 0.5 * (1.0 - A.y * 0.6) * br;
        float2 d = float2(x, y) + 0.5 - m;
        float dl = shapeLen(d.x, d.y, B.x) * (B.x > 1.5 && B.x < 2.5 ? 1.4142 : 1.0);
        if (dl >= r + 0.5) return half4(0.0);
        return o4(g.rgb * (1.05 - 0.15 * ((d.x + d.y) / max(1.0, r) + 1.0) * 0.5), clamp(r + 0.5 - dl, 0.0, 1.0) * (A.z > 0.0 ? clamp(dl - r * A.z + 0.5, 0.0, 1.0) : 1.0));
    }
    return half4(0.0);""", SHAPE_LEN_AGSL + PACK + "float4 quarter(int l, float2 c) { return l == 0 ? cell(1, c) : (l == 1 ? cell(2, c) : cell(3, c)); }\n")

    /** Region 1: how far above the next top edge is ([SNOW_EDGES]). */
    private val DOWNPOUR = last("""
    float4 c = here(p);
    float4 o = float4(c.rgb * (1.0 - 0.18 * amt) * c.a, c.a);
    float xr = x - floor(y * B.w);
    if (mod(xr, A.x) < 0.5) for (int d = 0; d < 2; d++) {
        if (ghash(xr, float(d), 1.0) > amt) continue;
        float y0 = fract(B.y + ghash(xr, float(d), 2.0)) * (wh.y + A.y) - A.y;
        float k = y - floor(y0);
        if (k >= 0.0 && k < floor(A.y)) { float a = 0.45 * k / A.y; o = float4(c1.rgb * a, a) + o * (1.0 - a); }
    }
    float sr = A.w; float r = max(0.8, sr * 0.12); float side = sr * 1.2 + r + 1.0;
    float first = floor((x - side) / A.z);
    for (int q = 0; q < 6; q++) {
        float ci = first + float(q); float xc = floor(ci * A.z + A.z * 0.5);
        if (ci < 0.0 || xc >= wh.x || abs(xc - x) > side) continue;
        // the edges whose splashes come up here, the lowest first
        float ye = min(wh.y - 1.0, floor(y + sr * 0.9 + r + 1.0));
        for (int n = 0; n < 3; n++) {
            float d = fld(xc, ye) * $FAR;
            ye = floor(ye - d + 0.5);
            if (d > B.z || ye < y - r - 1.0 || ye < 1.0) break;
            float key = floor(ye / 6.0); float ph = fract(B.y + ghash(ci, key, 4.0));
            if (ghash(ci, key, 3.0) <= B.x && ph <= 0.3) {
                float e = ph / 0.3;
                for (int j = 0; j < 6; j++) {
                    float jj = floor(float(j) / 2.0); float sg = mod(float(j), 2.0) * 2.0 - 1.0;
                    float4 b = ballPx(x + 0.5, y + 0.5, xc + sg * e * sr * (0.6 + jj * 0.3), ye - sin(PI * e) * sr * (0.9 - jj * 0.2), r, c1.rgb, 1.0, (1.0 - e) * 0.9, 0.5);
                    o = b + o * (1.0 - b.a);
                }
            }
            ye -= 1.0;
            if (ye < 0.0) break;
        }
    }
    return half4(o);""", GpuPasses12.BALL)

    /** Regions 1 and 2: the brightness blurred for the rough and the clean lines. */
    private val SKETCH_LAYERS = last("""
    float4 s = here(p);
    float2 d = float2(gnoise(x / A.x + cos(T * A.z * t), y / A.x + sin(T * A.z * t), 1.0), gnoise(x / A.x + cos(T * A.z * t), y / A.x + sin(T * A.z * t), 2.0)) - 0.5;
    d *= u * 0.03 * A.y;
    float rough = max(clamp(lines(tr(x + d.x), tr(y + d.y), 1.0) * 2.5 - 0.35, 0.0, 1.0), clamp(lines(tr(x - d.y), tr(y + d.x), 1.0) * 2.5 - 0.35, 0.0, 1.0)) * A.w;
    float clean = clamp(lines(x, y, 2.0) * 3.0 - 0.4, 0.0, 1.0) * B.x;
    float a = none(s) ? floor(max(rough * 0.7, clean) * 255.0) / 255.0 : s.a;
    if (a <= 0.0) return half4(0.0);
    float3 pap = bg.rgb;
    if (B.y > 0.0 && (fract((x - frameOrg.x) / B.z) * B.z < 1.0 || fract((y - frameOrg.y) / B.z) * B.z < 1.0)) pap = mix(pap, c1.rgb, B.y * 0.6);
    return o4(mix(mix(pap, c1.rgb, rough * 0.7), c2.rgb, clean), a);""", """
uniform float4 bg;
float lines(float x, float y, float k) {
    x = clamp(x, 0.0, wh.x - 1.0); y = clamp(y, 0.0, wh.y - 1.0);
    float a = dec(reg(x - 1.0, y - 1.0, k)); float b = dec(reg(x, y - 1.0, k)); float c = dec(reg(x + 1.0, y - 1.0, k));
    float d = dec(reg(x - 1.0, y, k)); float e = dec(reg(x + 1.0, y, k));
    float f = dec(reg(x - 1.0, y + 1.0, k)); float g = dec(reg(x, y + 1.0, k)); float h = dec(reg(x + 1.0, y + 1.0, k));
    return length(float2(c + 2.0 * e + h - a - 2.0 * d - f, f + 2.0 * g + h - a - 2.0 * b - c));
}
""")

    // ---- the chains -------------------------------------------------------------------------------------

    /** Every shader by name ([GpuGen.selfCheck]). */
    fun sources(): Map<String, String> = mapOf(
        "chain blur" to BLUR, "chain blur alpha" to BLUR_ALPHA, "chain blur lum" to BLUR_LUM, "chain blur tone" to BLUR_TONE, "chain climb" to CLIMB,
        "chain blur 2" to BLUR_2, "chain blur light" to BLUR_LIGHT, "chain blur light 2" to BLUR_LIGHT_2, "chain neon_tube" to NEON_TUBE, "chain sketch_layers" to SKETCH_LAYERS,
        "chain cells" to CELLS, "chain pixel_outline" to PIXEL_OUTLINE, "chain pack cells" to PACK_CELLS, "chain circle_pack" to CIRCLE_PACK, "chain downpour" to DOWNPOUR,
        "chain e_ink" to E_INK, "chain interlace" to INTERLACE, "chain inflate" to INFLATE, "chain flow way" to FLOW_WAY, "chain flow_lines" to FLOW_LINES,
        "chain scope trace" to SCOPE_TRACE, "chain oscilloscope" to OSCILLOSCOPE, "chain paper gather" to PAPER_GATHER, "chain paper average" to PAPER_AVERAGE,
        "chain paper_layers" to PAPER_LAYERS, "chain goo gather" to GOO_GATHER, "chain goo reach" to GOO_REACH, "chain goo color" to GOO_COLOR, "chain gooey" to GOOEY,
        "chain morph gather" to MORPH_GATHER, "chain morph average" to MORPH_AVERAGE, "chain morph_shape" to MORPH_SHAPE,
        "chain snow edges" to SNOW_EDGES, "chain snow_pile" to SNOW_PILE, "chain fray start" to FRAY_START, "chain fray step" to FRAY_STEP,
        "chain frayed_edges" to FRAYED_EDGES, "chain stencil ink" to STENCIL_INK, "chain stencil above" to STENCIL_ABOVE, "chain stencil_spray" to STENCIL_SPRAY,
        "chain streak start" to STREAK_START, "chain streak step" to STREAK_STEP, "chain anamorphic" to ANAMORPHIC,
        "chain shaped_bokeh" to SHAPED_BOKEH,
    )

    private val NAMES: Map<String, String> by lazy { sources().entries.associate { (k, v) -> v to k } }

    /** One effect being drawn: the sheet so far, and the settings every shader of it gets. */
    private class Run(val st: Stage, val g: Gx, val set: RuntimeShader.(Gx) -> Unit) {
        var sheet: Layer? = null; var w = 0; val h = g.h

        /** [draw] on a new sheet [regions] layers wide ([strip]: and the strip), the layer at its left. */
        fun start(regions: Int, strip: Boolean = false, layer: Layer = g.ctx.layer, draw: (Canvas) -> Unit = {}) {
            w = g.w * regions + if (strip) STRIP else 0
            sheet = st.sheet(w, h) { c -> put(c, layer, 0); draw(c) }
        }

        /** [l] in region [at], [wide] regions wide, nothing of it beside them. */
        fun put(c: Canvas, l: Layer, at: Int, wide: Int = 1) = inside(c, at, wide) { l.draw(c, at * g.w.toFloat(), 0f, null) }

        fun inside(c: Canvas, at: Int, wide: Int = 1, draw: () -> Unit) {
            c.save(); c.clipRect(at * g.w, 0, (at + wide) * g.w, g.h); draw(); c.restore()
        }

        fun pass(src: String, a: Float = 0f, b: Float = 0f, c: Float = 0f, d: Float = 0f) {
            val l = sheet ?: return
            sheet = st.pass(l, w, h, NAMES.getValue(src), EdgeClamp.wide(src)) {
                common(g, PLAIN)
                setFloatUniform("wh", g.w.toFloat(), g.h.toFloat())
                f4("c1"); f4("c2"); f4("Q", a, b, c, d)
                set(g)
            }
        }

        /** Region 1 = [Px.blur] with radius [r] of what [first] reads ([again]: the same region read on). */
        fun blur(first: String, r: Int, again: String = BLUR) {
            val n = 2 * r + 1
            // a box of n = one of m over one of k that are m apart: the fewest reads that come within 3 % of its width
            var m = n; var k = 1
            if (n > 32) {
                val fits = (2..40).map { it to (n / it.toFloat()).roundToInt().coerceIn(1, 40) }.filter { (a, b) -> kotlin.math.abs(a * b - n) <= n * 0.03f }
                fits.minByOrNull { (a, b) -> a + b }?.let { m = it.first; k = it.second }
            }
            var src = first
            for ((dx, dy) in listOf(1f to 0f, 0f to 1f)) {
                pass(src, dx, dy, m.toFloat(), 1f); src = again
                if (k > 1) pass(again, dx, dy, k.toFloat(), m.toFloat())
            }
        }

        /** Region 1 = px up to the nearest one [first] marks, up to [reach]. */
        fun climb(first: String, reach: Float) {
            pass(first)
            var s = 1f; var seen = 0f
            while (seen < reach) { pass(CLIMB, s); seen += s; s *= 2f }
        }
    }

    private val PLAIN = Port("")

    /** [type] drawn into [c] by its chain; [Effects.Out.NONE] = it changes nothing now; null = not here, or its shaders do not compile. */
    fun draw(fx: GpuEffects, type: EffectType, g: Gx, c: Canvas): Effects.Out? {
        val l = try { run(Nodes(fx), type, g) ?: return null } catch (_: Nothing) { return Effects.Out.NONE }
        c.save(); c.clipRect(0, 0, g.w, g.h)
        l.draw(c, 0f, 0f, null)
        c.restore()
        return Effects.Out.DRAWN
    }

    /** The effect changes nothing (as the CPU's make returning null). */
    class Nothing : RuntimeException(null, null, false, false)

    private class Nodes(val fx: GpuEffects) : Stage {
        override fun sheet(w: Int, h: Int, draw: (Canvas) -> Unit): Layer {
            val s = fx.nodeSurface(w, h)
            draw(s.canvas)
            return s.finish()
        }

        override fun pass(l: Layer, w: Int, h: Int, name: String, src: String, set: RuntimeShader.() -> Unit): Layer? =
            GpuPorts.make(name, src, set)?.let { GpuDistance.pass(fx, l as NodeLayer, it) }

        override fun distances(l: Layer, outside: Boolean, reach: Float, outline: Boolean): Layer? =
            GpuDistance.pack(fx, l, outside, reach, steps8 = true, outline = outline)
    }

    /** The last sheet of [type] (its region 0 = the result); null = not here. */
    fun run(st: Stage, type: EffectType, g: Gx): Layer? = when (type) {
        EffectType.E_INK -> {
            val q = if (g.sp == 0) 0.5f else g.fr(g.n * g.t)
            val ghost = g.sp != 0 && g.amt > 0f
            val r = Run(st, g) {
                val on = g.sp != 0 && g.i("flash") != 2
                f4("A", (g.i("levels") - 1).coerceAtLeast(1).toFloat(), if (on && q < 0.05f) 1f + b(g.i("flash") == 1) else 0f, b(on && q >= 0.05f && q < 0.1f), b(ghost))
                f4("B", g.i("dots").toFloat())
                color4("c1", g.col("ink")); color4("c2", g.col("paper"))
            }
            r.start(2) { c -> if (ghost) r.inside(c, 1) { beside(g, c, kotlin.math.floor(g.n * g.t) / g.n) } }
            r.pass(E_INK); r.sheet
        }

        EffectType.INTERLACE -> {
            var moved = false
            val r = Run(st, g) {
                f4("A", max(1, ((0.002f + g.p("lines") * 0.012f) * g.u).toInt()).toFloat(), g.amt * 0.012f * g.u + (if (moved) 0f else g.amt * 0.01f * g.u), b(g.i("dir") == 1), g.p("shade"))
            }
            r.start(2) { c -> r.inside(c, 1) { moved = beside(g, c, g.t - (0.005f + g.p("lag") * 0.06f)) } }
            r.pass(INTERLACE); r.sheet
        }

        EffectType.INFLATE -> {
            val k = g.amt * g.pulse(g.sp); if (k <= 0.001f) throw Nothing()
            val rb = max(2f, (0.03f + g.p("round") * 0.1f) * g.u)
            val r = Run(st, g) { f4("A", k, rb, k * rb * rb * 1.2f, b(g.p("shine") > 0.5f)); val lv = g.inflateLight(); f4("B", lv[0], lv[1], g.p("gloss")) }
            r.start(2); r.blur(BLUR_ALPHA, max(1, (rb * 0.5f).toInt())); r.pass(INFLATE); r.sheet
        }

        EffectType.FLOW_LINES -> {
            val len = (0.015f + g.p("length") * 0.08f) * g.u; val a = Math.toRadians(g.p("angle").toDouble()).toFloat()
            val r = Run(st, g) {
                f4("A", len, len / 10f, max(1f, (0.002f + g.p("size") * 0.008f) * g.u), 1f + g.amt * 4f)
                f4("B", cos(a), sin(a), g.sp * g.t, g.p("follow")); f4("C", b(g.i("own") == 1)); color4("c1", g.col("color"))
            }
            r.start(2); r.blur(BLUR_TONE, max(1, (g.u * 0.01f).toInt())); r.pass(FLOW_WAY); r.pass(FLOW_LINES); r.sheet
        }

        EffectType.OSCILLOSCOPE -> {
            val gr = max(1, ((0.004f + g.p("width") * 0.02f) * g.u).toInt())
            val r = Run(st, g) { f4("A", g.fr(g.n * g.t), b(g.p("screen") > 0.5f), gr * 3f, g.i("beam").toFloat()); f4("B", g.p("decay")); color4("c1", g.col("color")); color4("c2", g.col("back")) }
            r.start(2); r.pass(SCOPE_TRACE); r.blur(BLUR, gr); r.pass(OSCILLOSCOPE); r.sheet
        }

        EffectType.PAPER_LAYERS -> if (g.h < TILE * 8) null else {
            val a = Math.toRadians((g.p("angle") + (if (g.sp == 0) 0f else 25f * g.osc(g.sp))).toDouble()).toFloat()
            val dp = (0.003f + g.p("depth") * 0.012f) * g.u
            val r = Run(st, g) { f4("A", g.i("layers").toFloat(), -cos(a) * dp, -sin(a) * dp); f4("B", b(g.i("own") == 1), g.p("shade")); color4("c1", g.col("low")); color4("c2", g.col("high")) }
            r.start(2, strip = true); r.blur(BLUR_LUM, max(1, (g.u * 0.005f).toInt()))
            r.pass(PAPER_GATHER); r.pass(PAPER_AVERAGE); r.pass(PAPER_LAYERS); r.sheet
        }

        EffectType.GOOEY -> if (g.h < TILE * 2 || g.i("count") > BLOBS) null else {
            val nb = g.i("count"); val size = g.rad * (0.05f + g.p("size") * 0.12f); val reach = g.p("reach") * g.rad * 0.7f
            val blobs = FloatArray(BLOBS * 4)
            for (k in 0 until nb) {
                val a = g.gooWay(k, nb); val q = sin(TAU / 2f * g.fr(g.n * g.t + g.hash(k, 2)))
                blobs[k * 4] = cos(a); blobs[k * 4 + 1] = sin(a); blobs[k * 4 + 2] = reach * q; blobs[k * 4 + 3] = size * (1f - 0.3f * q)
            }
            var goo = false
            val r = Run(st, g) { f4("A", nb.toFloat(), size, b(g.p("gloss") > 0.5f)); f4("B", b(g.i("own") == 1)); color4("c1", g.col("color")); if (goo) setFloatUniform("gd", blobs) }
            r.start(2, strip = true); r.blur(BLUR_ALPHA, max(1, (g.u * 0.012f).toInt())); r.pass(GOO_GATHER)
            goo = true; r.pass(GOO_REACH); r.pass(GOO_COLOR); r.pass(GOOEY); r.sheet
        }

        EffectType.MORPH_SHAPE -> if (g.h < TILE) null else {
            val k0 = g.amt * (if (g.sp == 0) 1f else g.pulse(g.sp)); if (k0 <= 0.001f) throw Nothing()
            val cap = min(g.rad * 2f, 2000f)
            val r = Run(st, g) { f4("A", k0 * k0 * (3f - 2f * k0), b(g.p("fill") > 0.5f), cap); color4("c1", g.col("color")) }
            val target = st.sheet(g.w, g.h) { c -> c.drawPath(target(g), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1 }) }
            val from = st.distances(g.ctx.layer, false, cap, true); val to = st.distances(target, false, cap, true)
            if (from == null || to == null) null else {
                r.start(4, strip = true, layer = NONE) { c -> r.put(c, from, 0, 2); r.put(c, to, 2, 2) }
                r.pass(MORPH_GATHER); r.pass(MORPH_AVERAGE); r.pass(MORPH_SHAPE); r.sheet
            }
        }

        EffectType.SNOW_PILE -> {
            val depth = max(2f, (0.015f + g.p("size") * 0.08f) * g.u); val reach = depth * (1f + g.p("lumps") * 0.7f) * (1f + g.p("hang")) + 2f
            val snow = g.col("snow")
            val r = Run(st, g) {
                f4("A", depth, g.p("lumps"), max(4f, g.u * 0.05f), reach)
                f4("B", g.p("hang"), 1f - g.p("glints"))
                color4("c1", snow); color4("c2", g.mix(snow, g.col("shade"), 0.35f))
            }
            r.start(2); r.climb(SNOW_EDGES, reach); r.pass(SNOW_PILE); r.sheet
        }

        EffectType.FRAYED_EDGES -> {
            val len = max(2f, (0.01f + g.p("length") * 0.08f) * g.u); val amp = max(1f, g.u * 0.006f) * g.p("wave")
            val r = Run(st, g) { f4("A", len, 0.15f + 0.6f * g.p("dense"), amp, if (g.sp == 0) 0.5f else amp + 1f); f4("B", g.i("sides").toFloat(), b(g.i("own") == 1)); color4("c1", g.col("color")) }
            if (amp > 13f) null else {
                r.start(3); r.pass(FRAY_START)
                var s = 1f; var seen = 0f
                while (seen < len) { r.pass(FRAY_STEP, s); seen += s; s *= 2f }
                r.pass(FRAYED_EDGES); r.sheet
            }
        }

        EffectType.STENCIL_SPRAY -> {
            val sr = (0.004f + g.p("spray") * 0.03f) * g.u; val dr = g.p("drips"); val long = (0.05f + dr * 0.25f) * g.u
            val grow = if (g.sp == 0) 1f else 0.25f + 0.75f * (0.5f - 0.5f * cos(TAU * g.n * g.t))
            val r = Run(st, g) {
                f4("A", g.p("level"), b(g.p("two") > 0.5f), sr, dr); f4("B", max(2, (g.u * 0.012f * g.p("dripW")).toInt()).toFloat(), long, grow); f4("C", b(g.i("invert") == 1))
                color4("c1", g.col("paint")); color4("c2", g.col("paint2"))
            }
            r.start(1); r.pass(STENCIL_INK)
            val ink = r.sheet; val far = ink?.let { st.distances(it, true, sr + 2f, false) }
            if (ink == null || far == null) null else {
                // (the ink is put on the sheet twice: the distances' own copy of it lies under region 1)
                r.start(3, layer = ink) { c -> r.inside(c, 2) { far.draw(c, g.w.toFloat(), 0f, null) } }
                r.climb(STENCIL_ABOVE, long * grow); r.pass(STENCIL_SPRAY); r.sheet
            }
        }

        EffectType.ANAMORPHIC -> if (g.i("dir") != 0) null else {
            if (g.amt <= 0f) throw Nothing()
            val len = max(2f, (0.03f + g.p("length") * 0.5f) * g.w); val dec = exp(-1f / len)
            // values summed up by the doubling steps below, weighing (1 - dec^count) / (1 - dec) together
            val steps = ArrayList<Int>(); var count = 1
            while (count < min(g.w.toFloat(), len * 7f)) { steps += count; count *= 2 }
            val r = Run(st, g) {
                f4("A", g.p("threshold"), g.amt * (if (g.sp == 0) 1f else 0.5f + 0.5f * g.pulse()), (1f - exp(-count / len)) / (1f - dec)); f4("B", g.p("gain"))
                color4("c1", g.col("color"))
            }
            r.start(3); r.pass(STREAK_START)
            for (s in steps) r.pass(STREAK_STEP, s.toFloat(), exp(-s / len))
            r.pass(ANAMORPHIC); r.sheet
        }

        EffectType.SHAPED_BOKEH -> if (g.h < STAMP) null else {
            if (g.amt <= 0f) throw Nothing()
            val cell = max(4, (g.u * 0.04f).toInt()); val size = (0.015f + g.p("size") * 0.05f) * g.u
            val r = Run(st, g) { f4("A", cell.toFloat(), size, g.p("threshold")); val ta = g.p("angle") * PIF / 180f; f4("B", cos(ta), sin(ta), g.p("white")) }
            r.w = g.w * 2 + STAMP
            r.sheet = st.sheet(r.w, g.h) { c -> r.put(c, g.ctx.layer, 0); c.drawBitmap(stamp(g, g.i("shape")), g.w * 2f, 0f, null) }
            r.pass(CELLS); r.pass(SHAPED_BOKEH); r.sheet
        }

        EffectType.NEON_TUBE -> if (g.i("look") != 0) null else {
            val tw = 1.5f + g.p("width") * 0.02f * g.u; val gp = 2f + g.p("glow") * 0.05f * g.u; val st0 = g.step(max(1, g.n * 4))
            val on = if (g.sp == 0) 1f else if (g.hash(st0, 1) < 0.18f) 0.15f else 0.85f + 0.15f * g.hash(st0, 2)
            val r = Run(st, g) { f4("A", tw, gp, g.p("dark"), on); color4("c1", g.col("color")) }
            val inside = st.distances(g.ctx.layer, false, tw * 4f, false); val outside = st.distances(g.ctx.layer, true, gp * 4f, false)
            if (inside == null || outside == null) null else {
                r.start(3, layer = NONE) { c -> r.put(c, inside, 0, 2); r.inside(c, 2) { outside.draw(c, g.w.toFloat(), 0f, null) } }
                r.pass(NEON_TUBE); r.sheet
            }
        }

        EffectType.PIXEL_OUTLINE -> {
            val r = Run(st, g) {
                f4("A", max(2, ((0.006f + g.p("size") * 0.025f) * g.u + 0.5f).toInt()).toFloat(), (if (g.sp == 0) 0 else g.step(g.n * 2)).toFloat(), b(g.i("double") == 1), b(g.sp != 0)); f4("B", b(g.i("corners") != 1), g.i("pattern").toFloat(), (g.p("loose") * 0.5f * max(2, ((0.006f + g.p("size") * 0.025f) * g.u + 0.5f).toInt()) + 0.5f).toInt().toFloat())
                color4("c1", g.col("a")); color4("c2", g.col("b"))
            }
            r.start(2); r.pass(CELLS); r.pass(PIXEL_OUTLINE); r.sheet
        }

        EffectType.CIRCLE_PACK -> {
            val s0 = max(4, ((0.03f + g.p("size") * 0.12f) * g.u).toInt()); val lv = g.i("levels").coerceIn(1, 4)
            val sizes = FloatArray(4) { max(2, s0 shr it).toFloat() }
            // the grids below each other
            val period = packPeriod(IntArray(lv) { sizes[it].toInt() })
            val x0 = g.gridStart(g.orgX, period); val y0 = g.gridStart(g.orgY, period)
            val at = FloatArray(4); var y = 0f
            for (l in 0 until lv) { at[l] = y; y += ceil((g.h - y0) / sizes[l]) }
            // (a grid that begins far outside does not fit beside the layer)
            val r = Run(st, g) { f4("A", lv.toFloat(), g.p("gap"), g.p("hollow"), g.p("jitter")); f4("B", g.i("shape").toFloat()); setFloatUniform("sz", sizes); setFloatUniform("og", at); setFloatUniform("g0", x0.toFloat(), y0.toFloat()) }
            if (y > g.h || (g.w - x0) / sizes[lv - 1] > g.w) null else { r.start(2); r.pass(PACK_CELLS); r.pass(CIRCLE_PACK); r.sheet }
        }

        EffectType.DOWNPOUR -> {
            val sr = max(2f, g.u * 0.025f * g.p("splash")); val reach = sr * 2.5f + 6f
            val rain = Run(st, g) {
                f4("A", max(2, (g.u * 0.012f).toInt()).toFloat(), max(4f, g.u * 0.06f * g.p("length")), max(3f, g.u * 0.03f), sr)
                f4("B", g.p("dense"), g.fr(g.n * g.t * 3f), reach, g.p("slant"))
                color4("c1", g.col("color"))
            }
            rain.start(2); rain.climb(SNOW_EDGES, reach); rain.pass(DOWNPOUR); rain.sheet
        }

        EffectType.SKETCH_LAYERS -> {
            var end = false
            val r = Run(st, g) {
                f4("A", max(2f, g.u * 0.05f * g.p("wave")), g.p("rough"), g.sp.toFloat(), g.p("construct"))
                f4("B", if (g.sp == 0) 1f else g.sm(0.2f, 0.7f, g.pulse(g.sp)), g.p("grid"), max(6f, g.u * 0.06f))
                color4("c1", g.col("rough")); color4("c2", g.col("clean"))
                if (end) color4("bg", g.col("paper"))
            }
            r.start(3); r.blur(BLUR_LIGHT, max(2, (g.u * 0.012f).toInt())); r.blur(BLUR_LIGHT_2, max(1, (g.u * 0.003f).toInt()), BLUR_2)
            end = true; r.pass(SKETCH_LAYERS); r.sheet
        }

        else -> null
    }

    private val NONE = object : Layer {
        override fun draw(c: Canvas, x: Float, y: Float, paint: Paint?) = Unit
        override fun draw(c: Canvas, m: android.graphics.Matrix, paint: Paint?) = Unit
        override fun draw(c: Canvas, src: android.graphics.Rect, dst: android.graphics.Rect, paint: Paint?) = Unit
        override fun drawPart(c: Canvas, part: android.graphics.Rect?, m: android.graphics.Matrix, paint: Paint?) = Unit
    }

    /** The layer as it is at loop time [t] ([drawAt]) in region 1; whether it is another one then. */
    private fun beside(g: Gx, c: Canvas, t: Float): Boolean {
        c.translate(g.w.toFloat(), 0f)
        return g.drawAt(c, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG), t)
    }

    /** What [EffectType.MORPH_SHAPE] turns into. */
    private fun target(g: Gx): Path {
        val cx = g.cx; val cy = g.cy; val r = g.rad * (0.6f + g.p("size") * 0.8f)
        return Path().also { path ->
            when (g.i("shape")) {
                0 -> path.addCircle(cx, cy, r, Path.Direction.CW)
                1 -> g.heart(path, cx, cy + r * 0.15f, r * 0.85f)
                2 -> g.star(path, cx, cy, r * 1.1f, 5, 0.5f)
                3 -> path.addRect(RectF(cx - r * 0.85f, cy - r * 0.85f, cx + r * 0.85f, cy + r * 0.85f), Path.Direction.CW)
                4 -> { path.moveTo(cx, cy - r * 1.15f); path.lineTo(cx + r * 0.9f, cy); path.lineTo(cx, cy + r * 1.15f); path.lineTo(cx - r * 0.9f, cy); path.close() }
                else -> morphExtra(path, g.i("shape"), cx, cy, r)
            }
        }
    }
}
