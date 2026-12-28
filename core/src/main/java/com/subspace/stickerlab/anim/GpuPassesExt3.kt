package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * The metals, stones and gems of `ext/Material1Fx.kt`: lit by the bevel height map exactly as the other material
 * looks ([GpuPassesStyle]: its helpers `nrmAt`, `hbl`, `sdiff`, `sspec`, `grad3`, `mx`). A.x = bevel px, A.y = light
 * (degrees); the rest per port. The noise is the GPU's hash noise: the same kind of pattern, not the same one.
 */
object GpuPassesExt3 {
    private fun lit(v: Long): String {
        val c = v.toInt()
        fun ch(k: Int) = "%.5f".format(java.util.Locale.ROOT, ((c shr k) and 0xFF) / 255f)
        return "float3(${ch(16)}, ${ch(8)}, ${ch(0)})"
    }

    /** Gx.fbm (3 octaves) of (x, y) with the seed offset [s]. */
    private fun fb(x: String, y: String, s: Int) =
        "(gnoise($x, $y, ${s}.0) * 0.57 + gnoise(($x) * 2.03, ($y) * 2.03, ${s + 7}.0) * 0.29 + gnoise(($x) * 4.1, ($y) * 4.1, ${s + 13}.0) * 0.14)"

    /** Gx.loopNoise: noise on a circle of radius [r] cells, [k] turns per loop. */
    private fun ln(x: String, y: String, k: String, r: String, s: Int) =
        "gnoise(($x) + $r * cos(T * $k * t), ($y) + $r * sin(T * $k * t), ${s}.0)"

    private const val EXTRA = """
float2 nrm2(float2 xy, float z) { return xy; }
float3 nrm3(float3 v) { float l = length(v); return l > 1e-6 ? v / l : float3(0.0, 0.0, 1.0); }
// the nearest jittered point (cells of size px): (dx, dy in cells to it, distance, id 0..1) as the CPU's m1Nearest
float4 nearest(float x, float y, float size, float s) {
    float sz = max(size, 1.0);
    float gx = x / sz; float gy = y / sz;
    float ix = floor(gx); float iy = floor(gy);
    float best = 99.0; float4 o = float4(0.0);
    for (int j = -1; j <= 1; j++) for (int kx = -1; kx <= 1; kx++) {
        float ax = ix + float(kx); float ay = iy + float(j);
        float px = ax + 0.15 + 0.7 * ghash(ax, ay, s); float py = ay + 0.15 + 0.7 * ghash(ax, ay, s + 1.0);
        float dx = gx - px; float dy = gy - py;
        float d = dx * dx + dy * dy;
        if (d < best) { best = d; o.x = dx; o.y = dy; o.w = ghash(ax, ay, s + 2.0); }
    }
    o.z = sqrt(best);
    return o;
}
float osc(float k, float ph) { return sin(T * (k * t + ph)); }
"""

    private const val PRE = """
    float ux = x - frameOrg.x; float uy = y - frameOrg.y;
    float4 c = here(p);
    if (none(c)) return half4(0);
    float3 nv = nrmAt(x, y, A.x, A.x);
    float d = sdiff(nv, A.y);
    float lm = lum(c.rgb) - 0.5;"""

    private fun bevelPx(g: Gx, scale: Float = 0.08f) = 2f + g.p("bevel") * scale * g.u
    private fun capOf(bv: Float) = bv * 1.5f + 2f

    private fun mat(body: String, scale: Float = 0.08f, extra: String = "", turn: Boolean = false, colors: List<Pair<String, String>> = emptyList(), set: android.graphics.RuntimeShader.(Gx) -> Unit = {}) =
        DistPort(Port("$PRE\n$body\n    return o4(mx(c.rgb, mo, amt), c.a);", GpuPassesStyle.HELP + EXTRA + decl(colors) + extra) { g ->
            f4("A", bevelPx(g, scale), g.p("light") + if (turn) 360f * g.sp * g.t else 0f)
            colors.forEach { color4(it.first, g.col(it.second)) }
            set(this, g)
        }, outside = false) { capOf(bevelPx(this, scale)) }

    private fun decl(colors: List<Pair<String, String>>) = colors.joinToString("") { "uniform float4 ${it.first};\n" }

    /** The three tones of `m1Tones`, and the gradient through them. */
    private val TONES = listOf("k0" to "dark", "k1" to "color", "k2" to "light2")
    private val DARK = TONES.take(2)
    private val PAIR = listOf("k1" to "color", "k2" to "color2")
    private val THREE = PAIR + ("k3" to "color3")
    private fun tones(name: String) = "grad3($name, k0.rgb, k1.rgb, k2.rgb)"
    private fun rad(g: Gx, key: String) = Math.toRadians(g.p(key).toDouble()).toFloat()

    val PORTS: Map<EffectType, DistPort> = mapOf(
        EffectType.COPPER_PATINA to mat("""
    float s = sspec(nv, A.y, 25.0);
    float hv = hbl(x, y, A.x);
    float tone = clamp(0.2 + 0.6 * d + 0.3 * lm, 0.0, 1.0);
    float3 cu = grad3(tone, ${lit(0xFF4A1E0A)}, k1.rgb, ${lit(0xFFFFC7A0)});
    float nz = 0.55 * ${fb("ux / u * 7.0 * B.z", "uy / u * 7.0 * B.z", 3)} + 0.45 * ${ln("ux / u * 14.0 * B.z", "uy / u * 14.0 * B.z", "B.x", "1.5", 5)};
    float v = nz * 0.75 + (1.0 - hv) * B.y + A.z * 0.45;
    float mk = sm(0.55, 0.75, v);
    float3 green = grad3(clamp(0.25 + 0.6 * d + 0.3 * nz, 0.0, 1.0), ${lit(0xFF0F4A44)}, k2.rgb, ${lit(0xFFB8F0DC)});
    float3 mo = mix(cu, green, mk) + s * (1.0 - mk) * 0.8;""", colors = PAIR) { g ->
            val kk = g.sp
            f4("A", bevelPx(g), g.p("light"), g.p("patina") * (if (kk == 0) 0.8f else 0.5f + 0.5f * g.pulse(kk)))
            f4("B", kk.toFloat(), g.p("crevice"), 1f / g.p("scale"))
        },
        EffectType.BRASS_POLISH to mat("""
    float s = sspec(nv, A.y, 35.0);
    float bx = ux * C.x + uy * C.y; float by = uy * C.x - ux * C.y; float streak = gnoise(bx / u * 3.0, by / u * 180.0, 2.0) * 0.7 + ghash(floor(by), 0.0, 3.0) * 0.3;
    float tone = clamp(0.25 + 0.5 * d + A.z * 0.35 * (streak - 0.5) + 0.15 * lm, 0.0, 1.0);
    float q = ((x - ctr.x) * B.x + (y - ctr.y) * B.y) / rad;
    float g = (fract(q * 0.5 - B.z * t) - 0.5) * B.w;
    float band = exp(-g * g) * (0.55 + A.z * 0.9 * streak);
    float3 mo = ${tones("tone")} + band * 0.45 + s * 0.5;""", colors = TONES) { g ->
            val la = Math.toRadians(g.p("light").toDouble())
            f4("A", bevelPx(g), g.p("light"), g.p("streaks"))
            f4("B", cos(la).toFloat(), sin(la).toFloat(), g.sp.toFloat(), 7f / g.p("wide")); val ta = rad(g, "turn"); f4("C", cos(ta), sin(ta))
        },
        EffectType.CHROME_LIQUID to mat("""
    float ex = ${ln("ux / u * 4.0 * B.x", "uy / u * 4.0 * B.x", "A.w", "1.5", 0)} - 0.5;
    float ey = ${ln("ux / u * 4.0 * B.x", "uy / u * 4.0 * B.x", "A.w", "1.5", 9)} - 0.5;
    float rx = nv.x * 1.5 + ex * A.z * 2.0;
    float ry = nv.y * 1.5 + ey * A.z * 2.0 + (y - ctr.y) / rad * 0.35;
    float g = clamp(0.5 + 0.5 * ry, 0.0, 1.0);
    float hz = sm(0.45 - B.y, 0.55 + B.y, g);
    float3 sky = mix(${lit(0xFFE8F2FF)}, k1.rgb, clamp((g - 0.5) * 2.0, 0.0, 1.0) * (0.8 + 0.2 * clamp(0.5 + rx, 0.0, 1.0)));
    float3 ground = mix(k2.rgb, ${lit(0xFF14161A)}, clamp((0.5 - g) * 2.0, 0.0, 1.0));
    float3 tn = nrm3(float3(nv.x + ex * A.z, nv.y + ey * A.z, nv.z));
    float3 mo = mix(ground, sky, hz) + sspec(tn, A.y, 80.0);""", 0.1f, colors = PAIR) { g ->
            f4("A", bevelPx(g, 0.1f), g.p("light"), g.p("ripple"), g.sp.toFloat()); f4("B", 1f / g.p("scale"), g.p("soft"))
        },
        EffectType.GUNMETAL to mat("""
    float tone = clamp(0.1 + 0.45 * d + 0.12 * lm, 0.0, 1.0);
    float grain = (gnoise(ux / u * 90.0, uy / u * 90.0, 4.0) - 0.5) * 0.06 * B.w;
    float q = ((x - ctr.x) * B.x + (y - ctr.y) * B.y) / rad;
    float g = (fract(q * 0.4 - A.z * t) - 0.5) * 5.0;
    float band = exp(-g * g) * 0.2 * B.z;
    float3 mo = ${tones("tone")} + sspec(nv, A.y, 6.0) * 0.18 + band + grain + sspec(nv, A.y, 40.0) * 0.4;""", colors = TONES) { g ->
            f4("A", bevelPx(g), g.p("light"), g.sp.toFloat()); val ta = rad(g, "turn"); f4("B", 0.8f * cos(ta) - 0.6f * sin(ta), 0.6f * cos(ta) + 0.8f * sin(ta), g.p("sheen"), g.p("grain"))
        },
        EffectType.TITANIUM_ANODIZED to mat("""
    float hv = hbl(x, y, A.x);
    float th = 0.5 * hv + 0.5 * ${fb("ux / u * 3.0 * B.z", "uy / u * 3.0 * B.z", 6)} + d * 0.3;
    float hue = fract(th * A.z * 1.2 + A.w * t + B.x);
    float v = clamp(0.45 + 0.5 * d + 0.2 * lm, 0.0, 1.0);
    float3 mo = hsv2rgb(hue, B.y, v) + sspec(nv, A.y, 30.0) * 0.6;""") { g ->
            f4("A", bevelPx(g), g.p("light"), g.p("range"), g.sp.toFloat()); f4("B", g.p("hue") / 360f, g.p("sat"), 1f / g.p("scale"))
        },
        EffectType.ROSE_GOLD to mat("""
    float s = sspec(nv, A.y, 60.0);
    float hv = hbl(x, y, A.x);
    float tone = clamp(0.2 + 0.6 * d + 0.25 * lm, 0.0, 1.0);
    float e = pow(max(1.0 - hv, 0.0), 3.0);
    float add = s * 0.9 + e * A.w * (0.5 + 0.5 * d);
    if (A.z != 0.0) { float g = (fract(turnsOf(y - ctr.y, x - ctr.x) - A.z * t) - 0.5) * B.y; add += exp(-g * g) * e * B.x; }
    float3 mo = ${tones("tone")} + add;""", colors = TONES) { g ->
            f4("A", bevelPx(g), g.p("light"), g.sp.toFloat(), g.p("rim")); f4("B", g.p("glint"), 9f / g.p("wide"))
        },
        EffectType.HAMMERED_METAL to mat("""
    float4 o = nearest(ux + 0.5, uy + 0.5, A.z, 3.0);
    float dd = o.z / B.y;
    float glint = 0.0;
    float3 tmp = nv;
    if (dd < 1.0) {
        float gk = 1.65 * A.w * (1.0 - sm(0.8, 1.0, dd));
        tmp = float3(nv.x - gk * o.x, nv.y - gk * o.y, nv.z);
        if (B.x != 0.0 && o.w > B.z) glint = pow(max(0.0, osc(B.x, o.w)), 8.0) * 0.45;
    }
    tmp = nrm3(tmp);
    float d2 = sdiff(tmp, A.y);
    float tone = clamp(0.2 + 0.6 * d2 + 0.2 * lm, 0.0, 1.0);
    float3 mo = ${tones("tone")} + sspec(tmp, A.y, 40.0) * 0.9 + glint;""", colors = TONES) { g ->
            f4("A", bevelPx(g), g.p("light"), (0.02f + g.p("dent") * 0.07f) * g.u, g.p("depth"))
            f4("B", g.sp.toFloat(), g.p("round"), 1f - g.p("share"))
        },
        EffectType.WROUGHT_IRON to mat("""
    float hv = hbl(x, y, A.x);
    float rn = ${fb("ux / u * 30.0", "uy / u * 30.0", 2)}; float rn2 = gnoise(ux / u * 90.0, uy / u * 90.0, 8.0);
    float tone = 0.08 + 0.35 * d * (1.0 - A.z * 0.4 + A.z * 0.8 * rn) + A.z * 0.12 * (rn - 0.5);
    if (rn2 > B.x) tone *= 1.0 - 0.5 * A.z;
    float rim = (1.0 - sm(0.05, 0.3, hv)) * 0.2;
    float lnn = pow(max(0.0, 1.0 - abs(fract(hv * B.y) - 0.5) * 2.0), 6.0) * 0.08 * B.z;
    float q = ((x - ctr.x) + (y - ctr.y) * 0.5) / rad;
    float g = (fract(q * 0.4 - A.w * t) - 0.5) * 5.0;
    float3 mo = grad3(clamp(tone + 0.04 * lm, 0.0, 1.0), k0.rgb, k1.rgb, ${lit(0xFF6A645E)}) + rim + lnn + exp(-g * g) * 0.06 + sspec(nv, A.y, 20.0) * 0.12 * (0.4 + rn);""", colors = DARK) { g ->
            f4("A", bevelPx(g), g.p("light"), g.p("rough"), g.sp.toFloat()); f4("B", 0.78f + (0.22f - g.p("pits")), g.p("rings"), if (g.i("rings") == 0) 0f else g.p("ring"))
        },
        EffectType.RUSTED_SHEET to mat("""
    float v1 = ${fb("ux / u * 5.0 * B.x", "uy / u * 5.0 * B.x", 1)};
    float mk = 1.0 - sm(A.z - B.w, A.z + B.w, v1);
    float brush = gnoise((ux * B.y + uy * B.z) / u * 4.0, (uy * B.y - ux * B.z) / u * 200.0, 3.0);
    float3 steel = grad3(clamp(0.2 + 0.5 * d + 0.15 * (brush - 0.5) + 0.15 * lm, 0.0, 1.0), ${lit(0xFF2A2D32)}, k1.rgb, ${lit(0xFFD8DCE2)});
    float rr = ${fb("ux / u * 20.0", "uy / u * 20.0", 3)};
    float3 rustC = grad3(rr, ${lit(0xFF4A1A08)}, k2.rgb, ${lit(0xFFD08030)}) * (0.6 + 0.4 * d);
    float rim = 1.0 - sm(0.0, 0.12, abs(v1 - A.z));
    float3 mo = mix(steel, rustC, mk) + (sspec(nv, A.y, 20.0) * 0.2 * (1.0 - mk) - rim * 0.06 * mk);""", colors = PAIR) { g ->
            val kk = g.sp
            val grow = g.p("rust") * (if (kk == 0) 0.85f else 0.15f + 0.85f * g.pulse(kk))
            f4("A", bevelPx(g), g.p("light"), grow * 0.85f); val ta = rad(g, "turn"); f4("B", 1f / g.p("scale"), cos(ta), sin(ta), g.p("edge"))
        },
        EffectType.MOLTEN_METAL to mat("""
    float nz = 0.6 * ${fb("ux / u * 3.5 * B.y", "uy / u * 3.5 * B.y", 2)} + 0.4 * ${ln("ux / u * 5.0 * B.y", "uy / u * 5.0 * B.y", "A.w", "1.2", 4)};
    float v = sm(0.25, 0.75, clamp(nz + (A.z - 0.5) * 0.8, 0.0, 1.0));
    float3 base = grad3(v, k1.rgb, k2.rgb, k3.rgb);
    float lt = 0.6 + 0.6 * d;
    float kc = sm(0.55, 0.9, v);
    float kl = (1.0 - kc) * B.x + kc * lt;
    float3 mo = base * kl;""", colors = THREE) { g ->
            f4("A", bevelPx(g), g.p("light"), g.p("crust"), g.sp.toFloat())
            f4("B", if (g.sp == 0) 1f else 1f + g.p("flicker") * g.osc(g.sp), 1f / g.p("scale"))
        },
        EffectType.OPAL to mat("""
    float nz = ${fb("ux / u * 3.0", "uy / u * 3.0", 5)};
    float3 v = vor(ux, uy, A.z, 7.0);
    float fleck = 1.0 - sm(0.12, 0.4, v.x);
    float tw = A.w == 0.0 ? 1.0 : 0.5 + 0.5 * osc(A.w, v.z);
    float hue = fract(v.z + 0.5 * nz + d * 0.3 + A.w * t + B.y);
    float3 milk = mix(k1.rgb, k2.rgb, nz);
    float3 base = clamp(milk * (0.75 + 0.3 * d + 0.1 * lm), 0.0, 1.0);
    float3 mo = mix(base, hsv2rgb(hue, B.z, 1.0), clamp(fleck * B.x * (0.4 + 0.6 * tw), 0.0, 1.0)) + sspec(nv, A.y, 25.0) * 0.4;""", 0.1f, colors = PAIR) { g ->
            f4("A", bevelPx(g, 0.1f), g.p("light"), g.u * 0.035f * g.p("scale"), g.sp.toFloat())
            f4("B", g.p("flecks"), g.p("hue") / 360f, g.p("sat"))
        },
        EffectType.OBSIDIAN to mat("""
    float hv = hbl(x, y, A.x);
    float q = (nv.x * A.z + nv.y * A.w) * 3.0 + ((x - ctr.x) * A.z + (y - ctr.y) * A.w) / rad * 1.2;
    float f1 = fract(q * 0.9 * B.y - B.x * t);
    float band = sm(0.40, 0.43, f1) * (1.0 - sm(0.47 + B.z, 0.5 + B.z, f1)) * B.w;
    float3 base = grad3(clamp(0.08 + 0.25 * d, 0.0, 1.0), k0.rgb, k1.rgb, ${lit(0xFF343A52)});
    float e = pow(max(1.0 - hv, 0.0), 3.0) * 0.2;
    float sp0 = sspec(nv, A.y, 90.0);
    float3 mo = float3(base.r + band * 0.5 + sp0 + e * 0.7, base.g + band * 0.52 + sp0 + e * 0.5, base.b + band * 0.6 + sp0 + e);""", 0.1f, colors = DARK) { g ->
            val la = Math.toRadians(g.p("light").toDouble())
            f4("A", bevelPx(g, 0.1f), g.p("light"), cos(la).toFloat(), sin(la).toFloat())
            f4("B", g.sp.toFloat(), g.p("bands"), g.p("wide"), g.p("shine"))
        },
        EffectType.AMETHYST_CLUSTER to mat("""
    float3 v = vor(ux, uy, A.z, 5.0);
    int fi = int(clamp(floor(v.z * 15.99), 0.0, 15.0));
    float2 tb = float2(0.0);
    for (int q = 0; q < 16; q++) { if (q == fi) tb = tab[q].xy; }
    float3 tn = nrm3(float3(nv.x * 0.5 + tb.x, nv.y * 0.5 + tb.y, nv.z));
    float d2 = sdiff(tn, A.y);
    float tone = clamp(0.1 + 0.75 * d2 + 0.15 * lm, 0.0, 1.0);
    float e = 1.0 - sm(0.0, 0.06, v.y);
    float3 mo = ${tones("tone")} + e * A.w + sspec(tn, A.y, 120.0) * B.x + sspec(tn, A.y, 25.0) * 0.12;""",
            extra = "uniform float4 tab[16];\n", turn = true, colors = TONES) { g ->
            val a = FloatArray(64)
            for (q in 0 until 16) {
                val an = TAU * g.hash(q, 11); val tl = (0.5f + 0.5f * g.hash(q, 12)) * g.p("tilt")
                a[q * 4] = cos(an) * tl; a[q * 4 + 1] = sin(an) * tl
            }
            setFloatUniform("tab", a)
            f4("A", bevelPx(g), g.p("light") + 360f * g.sp * g.t, (0.03f + g.p("facet") * 0.12f) * g.u, g.p("edge")); f4("B", g.p("flash"))
        },
        EffectType.LAPIS_LAZULI to mat("""
    float nz = ${fb("ux / u * 8.0", "uy / u * 8.0", 4)};
    float3 base = grad3(clamp(0.25 + 0.45 * d + 0.2 * (nz - 0.5) + 0.1 * lm, 0.0, 1.0), ${lit(0xFF071448)}, k1.rgb, ${lit(0xFF5B7EE0)});
    float rid = 1.0 - abs(2.0 * ${fb("ux / u * 6.0", "uy / u * 6.0", 3)} - 1.0);
    base = mix(base, k2.rgb, sm(0.86, 0.95, rid) * B.y);
    float qx = floor(ux / A.w); float qy = floor(uy / A.w);
    float dens = A.z * 0.03 * sm(0.4, 0.7, gnoise(ux / u * 8.0, uy / u * 8.0, 9.0));
    float3 outc = base;
    if (ghash(qx, qy, 5.0) < dens) {
        float tw = B.x == 0.0 ? 1.0 : 0.4 + 0.8 * pow(max(0.0, osc(B.x, ghash(qx, qy, 6.0))), 2.0);
        outc = k3.rgb * tw;
    }
    float3 mo = outc + sspec(nv, A.y, 30.0) * 0.25;""", colors = THREE) { g ->
            f4("A", bevelPx(g), g.p("light"), g.p("pyrite"), max(1, (g.u * 0.005f * g.p("fleck")).toInt()).toFloat())
            f4("B", g.sp.toFloat(), g.p("veins"))
        },
        EffectType.JADE_CARVED to mat("""
    float hv = hbl(x, y, A.x);
    float nz = ${fb("ux / u * 4.0 * B.y", "uy / u * 4.0 * B.y", 6)};
    float3 base = grad3(clamp(0.2 + 0.5 * d + (nz - 0.5) * B.x + 0.1 * lm, 0.0, 1.0), ${lit(0xFF0E3A26)}, k1.rgb, ${lit(0xFFB0E8C8)});
    base = mix(base, k2.rgb, clamp(sm(0.0, 0.8, hv) * A.z * 0.5 * A.w, 0.0, 1.0));
    float3 mo = base + pow(max(1.0 - hv, 0.0), 2.0) * 0.2 + sspec(nv, A.y, 14.0) * 0.15 + sspec(nv, A.y, 40.0) * 0.3;""", 0.12f, colors = PAIR) { g ->
            f4("A", bevelPx(g, 0.12f), g.p("light"), g.p("glow"), if (g.sp == 0) 1f else 0.8f + 0.2f * g.osc(g.sp)); f4("B", g.p("cloud"), 1f / g.p("scale"))
        },
        EffectType.PEARL_NACRE to mat("""
    float ph = (0.8 * ${fb("ux / u * 2.5", "uy / u * 2.5", 3)} + (nv.x * A.z + nv.y * A.w) * 1.2 + ((x - ctr.x) * A.z + (y - ctr.y) * A.w) / rad * 0.3) * B.y + B.x * t;
    float a = T * ph;
    float k = 0.78 + 0.3 * d + 0.08 * lm;
    float s3 = sspec(nv, A.y, 20.0) * 0.3;
    float3 mo = float3(0.9 + 0.1 * B.z * cos(a), 0.88 + 0.12 * B.z * cos(a + T * 0.33), 0.9 + 0.1 * B.z * cos(a + T * 0.66)) * k * k1.rgb + s3;""", 0.12f, colors = listOf("k1" to "color")) { g ->
            val la = Math.toRadians(g.p("light").toDouble())
            f4("A", bevelPx(g, 0.12f), g.p("light"), cos(la).toFloat(), sin(la).toFloat())
            f4("B", g.sp.toFloat(), g.p("bands"), g.p("shift"))
        },
        EffectType.AMBER_FOSSIL to mat("""
    float hv = hbl(x, y, A.x);
    float nz = ${fb("ux / u * 3.0", "uy / u * 3.0", 2)};
    float3 base = mix(k1.rgb, k2.rgb, clamp(hv * 0.7 + (nz - 0.5) * B.z, 0.0, 1.0));
    base = clamp(base * ((0.7 + 0.4 * d + 0.05 * lm) * A.w), 0.0, 1.0);
    float4 o = nearest(ux + 0.5, uy + 0.5, A.z, 4.0);
    if (o.w < B.x * 0.7) {
        float r = max(B.y, (0.04 + 0.1 * fract(o.w * 17.0)) * B.w);
        base = mix(base, k3.rgb, 1.0 - sm(r * 0.6, r, o.z));
    }
    float3 mo = base + sspec(nv, A.y, 30.0) * 0.5;""", 0.12f, colors = THREE) { g ->
            val cell = g.u * 0.045f
            f4("A", bevelPx(g, 0.12f), g.p("light"), cell, if (g.sp == 0) 1f else 1f + 0.06f * g.osc(g.sp))
            f4("B", g.p("specks"), 1.3f / max(1f, cell), g.p("cloud"), g.p("fleck"))
        },
        EffectType.METEORITE to mat("""
    float hv = hbl(x, y, A.x);
    float3 v = vor(ux, uy, A.z, 3.0);
    float ix = clamp(floor(v.z * 5.99), 0.0, 5.0);
    float ang = radians(ix * 30.0 + 10.0 + B.y);
    float perp = (-ux * sin(ang) + uy * cos(ang)) / u * A.w;
    float kam = sm(-0.15, 0.15, sin(T * (perp + v.z * 7.0)));
    float3 base = mix(k1.rgb, k2.rgb, kam * 0.85);
    float gn = (gnoise(ux / u * 70.0, uy / u * 70.0, 5.0) - 0.5) * 0.12;
    base = clamp(base * (0.55 + 0.6 * d + gn + 0.1 * lm), 0.0, 1.0);
    base = mix(base, k2.rgb, (1.0 - sm(0.0, 0.05, v.y)) * B.z);
    base = mix(base, k1.rgb, (1.0 - sm(0.05, 0.2, hv)) * 0.5);
    float q = ((x - ctr.x) + (y - ctr.y)) / rad;
    float g = (fract(q * 0.4 - B.x * t) - 0.5) * 5.0;
    float3 mo = base + sspec(nv, A.y, 25.0) * 0.3 + exp(-g * g) * 0.06;""", colors = PAIR) { g ->
            f4("A", bevelPx(g), g.p("light"), g.u * (0.12f + 0.3f * g.p("scale")), (18f + 40f * (1f - g.p("scale"))) * g.p("fine"))
            f4("B", g.sp.toFloat(), g.p("turn"), g.p("seams"))
        },
    )

    /** No bevel (no distances): the emerald's concentric steps and the mercury drops. */
    const val LIGHT = """
float sdiff2(float3 n, float deg) { float a = radians(deg); float sq = sqrt(1.0 - 0.49); return max(0.0, n.x * cos(a) * sq + n.y * sin(a) * sq + n.z * 0.7); }
float sspec2(float3 n, float deg, float power) {
    float a = radians(deg); float sq = sqrt(1.0 - 0.49);
    float3 hv = normalize(float3(cos(a) * sq, sin(a) * sq, 1.7));
    return pow(max(0.0, dot(n, hv)), power);
}
float3 grad3b(float v, float3 a, float3 b, float3 c) { return v < 0.5 ? mix(a, b, v * 2.0) : mix(b, c, v * 2.0 - 1.0); }
float3 mxb(float3 c, float3 tg, float f) { return f <= 0.0 ? c : mix(c, clamp(tg, 0.0, 1.0), clamp(f, 0.0, 1.0)); }
float3 nrm3b(float3 v) { float l = length(v); return l > 1e-6 ? v / l : float3(0.0, 0.0, 1.0); }
"""

    val PORTS_PLAIN: Map<EffectType, Port> = mapOf(
        EffectType.EMERALD_CUT to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float dxn = (x - ctr.x) / A.x; float dyn = (y - ctr.y) / A.y;
    float ax = abs(dxn); float ay = abs(dyn);
    float ln0 = length(float2(ax, ay));
    float r = clamp(B.y > 1.5 ? ax + ay : (B.y > 0.5 ? ln0 : max(ax, ay)), 0.0, 1.0);
    float si = min(A.z - 1.0, floor(r * A.z));
    float ring = fract(r * A.z);
    float tk = A.w * (si + 1.0) / A.z;
    float3 tmp = ax > ay ? float3(dxn > 0.0 ? tk : -tk, 0.0, 1.0) : float3(0.0, dyn > 0.0 ? tk : -tk, 1.0);
    if (B.y > 0.5) tmp = float3(float2(dxn, dyn) / max(0.0001, ln0) * tk, 1.0);
    if (B.y > 1.5) tmp = float3(dxn > 0.0 ? 0.7071 * tk : -0.7071 * tk, dyn > 0.0 ? 0.7071 * tk : -0.7071 * tk, 1.0);
    tmp = nrm3b(tmp);
    float d = sdiff2(tmp, B.x);
    float tone = clamp(0.1 + 0.65 * d + 0.15 * (lum(c.rgb) - 0.5) + (mod(si, 2.0) < 0.5 ? 0.04 : -0.04), 0.0, 1.0);
    float add = sspec2(tmp, B.x, 40.0) * 0.9;
    if (ring < 0.05 && si > 0.0) add += 0.18 * B.z;
    if (B.y < 0.5 ? abs(ax - ay) < 0.025 : (B.y > 1.5 && min(ax, ay) < 0.018)) add += 0.2 * B.z;
    float3 mo = grad3b(tone, k0.rgb, k1.rgb, k2.rgb) + add;
    return o4(mxb(c.rgb, mo, amt), c.a);""", LIGHT + decl(TONES)) { g ->
            val steps = g.i("steps").coerceIn(2, 8)
            f4("A", g.bounds.width() * 0.5f + 1f, g.bounds.height() * 0.5f + 1f, steps.toFloat(), g.p("tilt"))
            f4("B", g.p("light") + 360f * g.sp * g.t, g.i("cut").toFloat(), g.p("lines")); TONES.forEach { color4(it.first, g.col(it.second)) }
        },
        EffectType.MERCURY_POOL to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float fsum = 0.0; float gx = 0.0; float gy = 0.0;
    for (int q = 0; q < 16; q++) {
        if (float(q) >= A.x) break;
        float4 dr = drops[q];
        float dx = x - dr.x; float dy = y - dr.y;
        float r2 = dr.z * dr.z;
        float d2 = dx * dx + dy * dy + 1.0;
        fsum += r2 / d2;
        float f2 = -2.0 * r2 / (d2 * d2);
        gx += f2 * dx; gy += f2 * dy;
    }
    float bg = 0.06 + 0.12 * lum(c.rgb);
    float3 pool = float3(bg * 0.8, bg * 0.9, bg * 1.2 + 0.03);
    float m = sm(0.9, 1.1, fsum);
    if (m <= 0.0) return o4(mxb(c.rgb, pool, amt), c.a);
    float sc = A.y / (1.0 + fsum * 0.8);
    float2 tn = float2(-gx * sc, -gy * sc);
    float l2 = dot(tn, tn);
    if (l2 > 0.81) tn *= 0.9 / sqrt(l2);
    float3 tmp = float3(tn, sqrt(max(0.05, 1.0 - dot(tn, tn))));
    float g = clamp(0.5 + 0.5 * (tmp.y * 1.6 + (y - ctr.y) / rad * 0.3), 0.0, 1.0);
    float3 sky = mix(${lit(0xFFE8F2FF)}, k1.rgb, clamp((g - 0.5) * 2.0, 0.0, 1.0));
    float3 ground = mix(k2.rgb, ${lit(0xFF14161A)}, clamp((0.5 - g) * 2.0, 0.0, 1.0));
    float3 silver = mix(ground, sky, sm(0.45, 0.55, g)) + sspec2(tmp, A.z, 70.0);
    return o4(mxb(c.rgb, mix(pool, clamp(silver, 0.0, 1.0), m), amt), c.a);""", LIGHT + "uniform float4 drops[16];\n" + decl(PAIR)) { g ->
            val nd = g.i("drops").coerceIn(1, 16); val kk = g.n
            val rr0 = g.u * (0.05f + g.p("size") * 0.12f)
            val a = FloatArray(64)
            for (q in 0 until nd) {
                val bx = g.bounds.left + g.bounds.width() * (0.2f + 0.6f * g.hash(q, 1))
                val by = g.bounds.top + g.bounds.height() * (0.2f + 0.6f * g.hash(q, 2))
                val orb = g.bounds.width() * (0.08f + 0.12f * g.hash(q, 3)) * g.p("roam")
                val ph = g.hash(q, 4); val ok = kk * (1 + q % 2)
                a[q * 4] = bx + orb * cos(TAU * (ok * g.t + ph))
                a[q * 4 + 1] = by + orb * sin(TAU * (ok * g.t + ph * 1.7f)) * 0.8f
                a[q * 4 + 2] = rr0 * (0.7f + 0.6f * g.hash(q, 5))
            }
            setFloatUniform("drops", a)
            f4("A", nd.toFloat(), rr0 * 0.4f * g.p("dome"), g.p("light")); PAIR.forEach { color4(it.first, g.col(it.second)) }
        },
    )
}
