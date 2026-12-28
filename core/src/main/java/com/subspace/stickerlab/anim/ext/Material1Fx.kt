package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// ---- shared helpers of the metals and stones (bevel lit passes) ---------------------------------------

private fun GenReg.m1Bevel(def: Float = 0.4f) = f("bevel", "Bevel", 0f, 1f, def, TrackHint.WIDTH)
private fun GenReg.m1Light(def: Float = -135f) = ang("light", "Light from", def)
private fun GenReg.m1Params(bevelDef: Float, speedLabel: String, smin: Int, smax: Int, sdef: Int, vararg extra: ParamSpec): List<ParamSpec> =
    listOf(m1Bevel(bevelDef), m1Light(), amount(def = 1f), speed(speedLabel, smin, smax, sdef)) + extra.toList()

private fun GenReg.m1Size(label: String = "Pattern size") = f("scale", label, 0.4f, 4f, 1f, TrackHint.WIDTH, "×%.2f")

/** The three tones a material is shaded with, the middle one first. */
private fun GenReg.m1Tones(label: String, dark: Long, mid: Long, light: Long) =
    listOf(col("color", label, mid), col("dark", "Shadows", dark), col("light2", "Highlights", light))
private fun Gx.m1Rad(key: String) = Math.toRadians(p(key).toDouble()).toFloat()

/** Bevel width in pixels from the "bevel" slider. */
private fun Gx.m1Bv(scale: Float = 0.08f) = 2f + p("bevel") * scale * u

/** Light direction turning [sp] whole turns per loop. */
private fun Gx.m1Turn() = p("light") + 360f * sp * t

/** [c] lightened (or darkened) by [v] on every channel; opaque. */
private fun Gx.m1Add(c: Int, v: Float) = rgb(255, rf(c) + v, gf(c) + v, bf(c) + v)

private fun m1Norm(o: FloatArray) {
    val l = sqrt(o[0] * o[0] + o[1] * o[1] + o[2] * o[2])
    if (l > 1e-6f) { o[0] /= l; o[1] /= l; o[2] /= l } else { o[0] = 0f; o[1] = 0f; o[2] = 1f }
}

/** Nearest jittered point (cells of [size] px): o = (dx, dy in cells to it, distance, id 0..1). */
private fun Gx.m1Nearest(x: Float, y: Float, size: Float, s: Int, o: FloatArray) {
    val sz = if (size < 1f) 1f else size
    val gx = x / sz; val gy = y / sz
    val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
    var best = 99f
    for (j in -1..1) for (kx in -1..1) {
        val ax = ix + kx; val ay = iy + j
        val px = ax + 0.15f + 0.7f * hash(ax, ay, s); val py = ay + 0.15f + 0.7f * hash(ax, ay, s + 1)
        val dx = gx - px; val dy = gy - py
        val d = dx * dx + dy * dy
        if (d < best) { best = d; o[0] = dx; o[1] = dy; o[3] = hash(ax, ay, s + 2) }
    }
    o[2] = sqrt(best)
}

/** Bevel-lit pass: [f] gets the pixel, its surface normal, its height (0 edge .. 1 inside) and position, returns the material color. */
private inline fun Gx.m1Shade(src: IntArray, dst: IntArray, bv: Float, k: Float, f: (c: Int, nv: FloatArray, hv: Float, x: Int, y: Int) -> Int) {
    val hg = heightOf(src, bv)
    for (y in 0 until h) for (x in 0 until w) {
        val i = y * w + x; val c = src[i]
        if (A(c) == 0) continue
        val nv = normal(hg, x, y, bv)
        dst[i] = mixRgb(c, f(c, nv, hg[i], x - orgX, y - orgY), k)
    }
}

private fun m1Hex(v: Long) = v.toInt()

/** Metals, stones and gems (second material set). */
fun GenReg.material1Fx() {
    val M = EffectGroup.MATERIAL

    fx(
        EffectType.COPPER_PATINA, "Copper patina", M, "Orange copper with turquoise oxidation creeping into the crevices.",
        m1Params(0.45f, "Creep / loop", 0, 4, 1, f("patina", "Patina", 0f, 1f, 0.5f, TrackHint.NOISE), f("crevice", "Starts at the edges", 0f, 1.2f, 0.35f), m1Size(), seed()),
        pass {
            val bv = m1Bv(); val ld = p("light"); val pat = p("patina"); val crev = p("crevice"); val pz = 1f / p("scale"); val kk = sp
            val cu0 = m1Hex(0xFF4A1E0A); val cu1 = col("color"); val cu2 = m1Hex(0xFFFFC7A0)
            val g0 = m1Hex(0xFF0F4A44); val g1 = col("color2"); val g2 = m1Hex(0xFFB8F0DC)
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, hv, x, y ->
                    val d = diffuse(nv, ld); val s = specular(nv, ld, 25f)
                    val tone = cl(0.2f + 0.6f * d + 0.3f * (lum(c) - 0.5f))
                    val cu = grad3(tone, cu0, cu1, cu2)
                    val nz = 0.55f * fbm(x / u * 7f * pz, y / u * 7f * pz, 3) + 0.45f * loopNoise(x / u * 14f * pz, y / u * 14f * pz, kk, 1.5f, 5)
                    val grow = pat * (if (kk == 0) 0.8f else 0.5f + 0.5f * pulse(kk))
                    val v = nz * 0.75f + (1f - hv) * crev + grow * 0.45f
                    val mk = sm(0.55f, 0.75f, v)
                    val green = grad3(cl(0.25f + 0.6f * d + 0.3f * nz), g0, g1, g2)
                    m1Add(mix(cu, green, mk), s * (1f - mk) * 0.8f)
                }
            }
        },
        colors = listOf(col("color", "Copper", 0xFFC8693A), col("color2", "Patina", 0xFF3FB8A0)),
    )

    fx(
        EffectType.BRASS_POLISH, "Brass polish", M, "Warm yellow metal with sharp streak reflections gliding across it.",
        m1Params(0.35f, "Glints / loop", 0, 4, 1, f("streaks", "Streaks", 0f, 1f, 0.7f, TrackHint.NOISE), ang("turn", "Brushing angle", 0f), f("wide", "Glint width", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            val bv = m1Bv(); val ld = p("light"); val st = p("streaks"); val ta = m1Rad("turn"); val ca = cos(ta); val sa = sin(ta); val gw = 7f / p("wide"); val kk = sp
            val la = Math.toRadians(ld.toDouble()); val lc = cos(la).toFloat(); val ls = sin(la).toFloat()
            val b0 = col("dark"); val b1 = col("color"); val b2 = col("light2")
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, _, x, y ->
                    val d = diffuse(nv, ld); val s = specular(nv, ld, 35f)
                    val bx = x * ca + y * sa; val by = y * ca - x * sa; val streak = noise(bx / u * 3f, by / u * 180f, 2) * 0.7f + hash(floor(by).toInt(), 0, 3) * 0.3f
                    val tone = cl(0.25f + 0.5f * d + st * 0.35f * (streak - 0.5f) + 0.15f * (lum(c) - 0.5f))
                    val q = ((x - (cx - orgX)) * lc + (y - (cy - orgY)) * ls) / rad
                    val g = (fr(q * 0.5f - kk * t) - 0.5f) * gw
                    val band = exp(-g * g) * (0.55f + st * 0.9f * streak)
                    m1Add(grad3(tone, b0, b1, b2), band * 0.45f + s * 0.5f)
                }
            }
        },
        colors = m1Tones("Brass", 0xFF5A3A08, 0xFFDDAA33, 0xFFFFEFA0),
    )

    fx(
        EffectType.CHROME_LIQUID, "Liquid chrome", M, "Mirror metal that ripples as if molten.",
        m1Params(0.5f, "Ripples / loop", 0, 4, 1, f("ripple", "Ripple", 0f, 1f, 0.6f, TrackHint.NOISE), m1Size("Ripple size"), f("soft", "Soft horizon", 0f, 0.4f, 0f, TrackHint.SOFTNESS)),
        pass {
            val bv = m1Bv(0.1f); val ld = p("light"); val rip = p("ripple"); val pz = 1f / p("scale"); val so = p("soft"); val kk = sp
            val sk0 = m1Hex(0xFFE8F2FF); val sk1 = col("color"); val gr0 = col("color2"); val gr1 = m1Hex(0xFF14161A)
            PassFn { src, dst ->
                val tmp = FloatArray(3)
                m1Shade(src, dst, bv, amt) { _, nv, _, x, y ->
                    val ex = loopNoise(x / u * 4f * pz, y / u * 4f * pz, kk, 1.5f, 0) - 0.5f
                    val ey = loopNoise(x / u * 4f * pz, y / u * 4f * pz, kk, 1.5f, 9) - 0.5f
                    val rx = nv[0] * 1.5f + ex * rip * 2f
                    val ry = nv[1] * 1.5f + ey * rip * 2f + (y - (cy - orgY)) / rad * 0.35f
                    val g = cl(0.5f + 0.5f * ry)
                    val hz = sm(0.45f - so, 0.55f + so, g)
                    val sky = mix(sk0, sk1, cl((g - 0.5f) * 2f) * (0.8f + 0.2f * cl(0.5f + rx)))
                    val ground = mix(gr0, gr1, cl((0.5f - g) * 2f))
                    tmp[0] = nv[0] + ex * rip; tmp[1] = nv[1] + ey * rip; tmp[2] = nv[2]; m1Norm(tmp)
                    m1Add(mix(ground, sky, hz), specular(tmp, ld, 80f))
                }
            }
        },
        colors = listOf(col("color", "Sky", 0xFF5C86C8), col("color2", "Ground", 0xFF8A7C68)),
    )

    fx(
        EffectType.GUNMETAL, "Gunmetal", M, "Dark bluish steel with a subtle sheen.",
        m1Params(0.35f, "Sheens / loop", 0, 4, 1, ang("turn", "Sheen angle", 0f), f("sheen", "Sheen", 0f, 4f, 1f, format = "×%.2f"), f("grain", "Grain", 0f, 5f, 1f, TrackHint.NOISE, "×%.2f")),
        pass {
            val bv = m1Bv(); val ld = p("light"); val kk = sp
            val g0 = col("dark"); val g1 = col("color"); val g2 = col("light2"); val ta = m1Rad("turn"); val dx = 0.8f * cos(ta) - 0.6f * sin(ta); val dy = 0.6f * cos(ta) + 0.8f * sin(ta); val sheen = p("sheen"); val gr = p("grain")
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, _, x, y ->
                    val d = diffuse(nv, ld)
                    val tone = cl(0.1f + 0.45f * d + 0.12f * (lum(c) - 0.5f))
                    val grain = (noise(x / u * 90f, y / u * 90f, 4) - 0.5f) * 0.06f * gr
                    val q = ((x - (cx - orgX)) * dx + (y - (cy - orgY)) * dy) / rad
                    val g = (fr(q * 0.4f - kk * t) - 0.5f) * 5f
                    val band = exp(-g * g) * 0.2f * sheen
                    m1Add(grad3(tone, g0, g1, g2), specular(nv, ld, 6f) * 0.18f + band + grain + specular(nv, ld, 40f) * 0.4f)
                }
            }
        },
        colors = m1Tones("Steel", 0xFF06090E, 0xFF2C3A50, 0xFF8EA4C4),
    )

    fx(
        EffectType.TITANIUM_ANODIZED, "Anodized titanium", M, "Rainbow-tinted metal from thin-film color (Color cycles: the hues travel around).",
        m1Params(0.4f, "Color cycles / loop", 0, 4, 1, f("range", "Color range", 0f, 2f, 1f, TrackHint.PLAIN), ang("hue", "Hue shift", 0f), f("sat", "Color strength", 0f, 1f, 0.7f, TrackHint.SATURATION), m1Size("Patch size")),
        pass {
            val bv = m1Bv(); val ld = p("light"); val rg = p("range"); val hs = p("hue") / 360f; val sat = p("sat"); val pz = 1f / p("scale"); val kk = sp
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, hv, x, y ->
                    val d = diffuse(nv, ld)
                    val th = 0.5f * hv + 0.5f * fbm(x / u * 3f * pz, y / u * 3f * pz, 6) + d * 0.3f
                    val hue = fr(th * rg * 1.2f + kk * t + hs)
                    val v = cl(0.45f + 0.5f * d + 0.2f * (lum(c) - 0.5f))
                    m1Add(fromHsv(hue, sat, v), specular(nv, ld, 30f) * 0.6f)
                }
            }
        },
    )

    fx(
        EffectType.ROSE_GOLD, "Rose gold", M, "Soft pink metallic with bright specular edges and a glint circling the rim.",
        m1Params(0.5f, "Glints / loop", 0, 4, 1, f("glint", "Glint", 0f, 2f, 0.7f), f("wide", "Glint width", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("rim", "Bright edge", 0f, 1.5f, 0.35f)),
        pass {
            val bv = m1Bv(); val ld = p("light"); val kk = sp
            val r0 = col("dark"); val r1 = col("color"); val r2 = col("light2"); val glint = p("glint"); val gw = 9f / p("wide"); val rim = p("rim")
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, hv, x, y ->
                    val d = diffuse(nv, ld); val s = specular(nv, ld, 60f)
                    val tone = cl(0.2f + 0.6f * d + 0.25f * (lum(c) - 0.5f))
                    val e = (1f - hv).pow(3)
                    var add = s * 0.9f + e * rim * (0.5f + 0.5f * d)
                    if (kk != 0) {
                        val g = (fr(turnsOf(y - (cy - orgY), x - (cx - orgX)) - kk * t) - 0.5f) * gw
                        add += exp(-g * g) * e * glint
                    }
                    m1Add(grad3(tone, r0, r1, r2), add)
                }
            }
        },
        colors = m1Tones("Rose gold", 0xFF5A2E32, 0xFFE0A090, 0xFFFFE6DC),
    )

    fx(
        EffectType.HAMMERED_METAL, "Hammered metal", M, "Dimpled metal surface with small bright dents that catch the light.",
        m1Params(0.35f, "Glints / loop", 0, 4, 1, f("dent", "Dent size", 0f, 1f, 0.4f, TrackHint.WIDTH), f("depth", "Depth", 0f, 1f, 0.7f, TrackHint.PLAIN), f("round", "Dent width", 0.25f, 0.9f, 0.55f, TrackHint.WIDTH), f("share", "Dents that glint", 0f, 1f, 0.25f), seed()),
        pass {
            val bv = m1Bv(); val ld = p("light"); val kk = sp
            val cell = (0.02f + p("dent") * 0.07f) * u; val dep = p("depth"); val wide = p("round"); val from = 1f - p("share")
            val m0 = col("dark"); val m1 = col("color"); val m2 = col("light2")
            PassFn { src, dst ->
                val o = FloatArray(4); val tmp = FloatArray(3)
                m1Shade(src, dst, bv, amt) { c, nv, _, x, y ->
                    m1Nearest(x + 0.5f, y + 0.5f, cell, 3, o)
                    val dd = o[2] / wide
                    var glint = 0f
                    if (dd < 1f) {
                        val gk = 1.65f * dep * (1f - sm(0.8f, 1f, dd))
                        tmp[0] = nv[0] - gk * o[0]; tmp[1] = nv[1] - gk * o[1]; tmp[2] = nv[2]
                        if (kk != 0 && o[3] > from) glint = max(0f, osc(kk, o[3])).pow(8) * 0.45f
                    } else { tmp[0] = nv[0]; tmp[1] = nv[1]; tmp[2] = nv[2] }
                    m1Norm(tmp)
                    val d = diffuse(tmp, ld)
                    val tone = cl(0.2f + 0.6f * d + 0.2f * (lum(c) - 0.5f))
                    m1Add(grad3(tone, m0, m1, m2), specular(tmp, ld, 40f) * 0.9f + glint)
                }
            }
        },
        colors = m1Tones("Metal", 0xFF30343A, 0xFFA8AEB8, 0xFFF4F6FA),
    )

    fx(
        EffectType.WROUGHT_IRON, "Wrought iron", M, "Black forged iron with a rough, pitted surface and faint hammer contours.",
        m1Params(0.5f, "Sheens / loop", 0, 4, 1, f("rough", "Roughness", 0f, 1f, 0.7f, TrackHint.NOISE), f("pits", "Pits", 0f, 0.6f, 0.22f, TrackHint.NOISE), n("rings", "Contours", 0, 12, 4, TrackHint.PLAIN), f("ring", "Contour strength", 0f, 6f, 1f, format = "×%.2f")),
        pass {
            val bv = m1Bv(); val ld = p("light"); val rough = p("rough"); val pit = 0.78f + (0.22f - p("pits")); val rings = i("rings"); val ring = if (rings == 0) 0f else p("ring"); val kk = sp
            val i0 = col("dark"); val i1 = col("color"); val i2 = m1Hex(0xFF6A645E)
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, hv, x, y ->
                    val rn = fbm(x / u * 30f, y / u * 30f, 2); val rn2 = noise(x / u * 90f, y / u * 90f, 8)
                    val d = diffuse(nv, ld)
                    var tone = 0.08f + 0.35f * d * (1f - rough * 0.4f + rough * 0.8f * rn) + rough * 0.12f * (rn - 0.5f)
                    if (rn2 > pit) tone *= 1f - 0.5f * rough
                    val rim = (1f - sm(0.05f, 0.3f, hv)) * 0.2f
                    val ln = (1f - abs(fr(hv * rings) - 0.5f) * 2f).pow(6) * 0.08f * ring
                    val q = ((x - (cx - orgX)) + (y - (cy - orgY)) * 0.5f) / rad
                    val g = (fr(q * 0.4f - kk * t) - 0.5f) * 5f
                    m1Add(grad3(cl(tone + 0.04f * (lum(c) - 0.5f)), i0, i1, i2), rim + ln + exp(-g * g) * 0.06f + specular(nv, ld, 20f) * 0.12f * (0.4f + rn))
                }
            }
        },
        colors = listOf(col("color", "Iron", 0xFF1F1D1C), col("dark", "Shadows", 0xFF050505)),
    )

    fx(
        EffectType.RUSTED_SHEET, "Rusted steel sheet", M, "Rust patches growing across a steel sheet and receding over the loop.",
        m1Params(0.3f, "Growth cycles / loop", 0, 4, 1, f("rust", "Rust amount", 0f, 1f, 0.6f, TrackHint.NOISE), m1Size("Patch size"), ang("turn", "Brushing angle", 0f), f("edge", "Soft rust edge", 0.01f, 0.3f, 0.05f, TrackHint.SOFTNESS, "%.2f"), seed()),
        pass {
            val bv = m1Bv(); val ld = p("light"); val rust = p("rust"); val kk = sp
            val grow = rust * (if (kk == 0) 0.85f else 0.15f + 0.85f * pulse(kk))
            val th = grow * 0.85f
            val s0 = m1Hex(0xFF2A2D32); val s1 = col("color"); val s2 = m1Hex(0xFFD8DCE2)
            val r0 = m1Hex(0xFF4A1A08); val r1 = col("color2"); val pz = 1f / p("scale"); val ta = m1Rad("turn"); val ca = cos(ta); val sa = sin(ta); val so = p("edge"); val r2 = m1Hex(0xFFD08030)
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, _, x, y ->
                    val d = diffuse(nv, ld)
                    val v1 = fbm(x / u * 5f * pz, y / u * 5f * pz, 1)
                    val mk = 1f - sm(th - so, th + so, v1)
                    val brush = noise((x * ca + y * sa) / u * 4f, (y * ca - x * sa) / u * 200f, 3)
                    val steel = grad3(cl(0.2f + 0.5f * d + 0.15f * (brush - 0.5f) + 0.15f * (lum(c) - 0.5f)), s0, s1, s2)
                    val rr = fbm(x / u * 20f, y / u * 20f, 3)
                    var rustC = grad3(rr, r0, r1, r2)
                    rustC = rgb(255, rf(rustC) * (0.6f + 0.4f * d), gf(rustC) * (0.6f + 0.4f * d), bf(rustC) * (0.6f + 0.4f * d))
                    val rim = 1f - sm(0f, 0.12f, abs(v1 - th))
                    val out = mix(steel, rustC, mk)
                    m1Add(out, specular(nv, ld, 20f) * 0.2f * (1f - mk) - rim * 0.06f * mk)
                }
            }
        },
        colors = listOf(col("color", "Steel", 0xFF8A9098), col("color2", "Rust", 0xFF9A4018)),
    )

    fx(
        EffectType.MOLTEN_METAL, "Molten metal", M, "Bright orange liquid metal with a cooling black crust that drifts and cracks open.",
        m1Params(0.4f, "Flow cycles / loop", 0, 4, 1, f("crust", "Crust", 0f, 1f, 0.5f, TrackHint.NOISE), m1Size(), f("flicker", "Flicker", 0f, 0.6f, 0.1f), seed()),
        pass {
            val bv = m1Bv(); val ld = p("light"); val crust = p("crust"); val kk = sp
            val flick = if (kk == 0) 1f else 1f + p("flicker") * osc(kk)
            val h0 = col("color"); val h1 = col("color2"); val h2 = col("color3"); val pz = 1f / p("scale")
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { _, nv, _, x, y ->
                    val nz = 0.6f * fbm(x / u * 3.5f * pz, y / u * 3.5f * pz, 2) + 0.4f * loopNoise(x / u * 5f * pz, y / u * 5f * pz, kk, 1.2f, 4)
                    val v = sm(0.25f, 0.75f, cl(nz + (crust - 0.5f) * 0.8f))
                    val base = grad3(v, h0, h1, h2)
                    val lit = 0.6f + 0.6f * diffuse(nv, ld)
                    val kcrust = sm(0.55f, 0.9f, v)
                    val kl = (1f - kcrust) * flick + kcrust * lit
                    rgb(255, rf(base) * kl, gf(base) * kl, bf(base) * kl)
                }
            }
        },
        colors = listOf(col("color", "Hottest", 0xFFFFF2A0), col("color2", "Glow", 0xFFE84A00), col("color3", "Crust", 0xFF0E0605)),
    )

    fx(
        EffectType.MERCURY_POOL, "Mercury pool", M, "Quick-moving silver drops that merge and split on a dark pool.",
        listOf(n("drops", "Drops", 3, 12, 7), size("Drop size", 0.4f), amount(def = 1f), speed("Orbits / loop", 1, 4, 1), f("roam", "Orbit size", 0f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("dome", "Roundness", 0.2f, 3f, 1f, format = "×%.2f"), m1Light(0f), seed()),
        pass {
            val nd = i("drops").coerceIn(1, 16); val kk = n
            val rr0 = u * (0.05f + p("size") * 0.12f)
            val dxs = FloatArray(nd); val dys = FloatArray(nd); val drs = FloatArray(nd)
            for (q in 0 until nd) {
                val bx = bounds.left + bounds.width() * (0.2f + 0.6f * hash(q, 1))
                val by = bounds.top + bounds.height() * (0.2f + 0.6f * hash(q, 2))
                val orb = bounds.width() * (0.08f + 0.12f * hash(q, 3)) * p("roam")
                val ph = hash(q, 4); val ok = kk * (1 + q % 2)
                dxs[q] = bx + orb * cos(TAU * (ok * t + ph))
                dys[q] = by + orb * sin(TAU * (ok * t + ph * 1.7f)) * 0.8f
                drs[q] = rr0 * (0.7f + 0.6f * hash(q, 5))
            }
            val sk0 = m1Hex(0xFFE8F2FF); val sk1 = col("color"); val gr0 = col("color2"); val gr1 = m1Hex(0xFF14161A)
            val ld = p("light"); val tilt = rr0 * 0.4f * p("dome"); val k = amt
            PassFn { src, dst ->
                val tmp = FloatArray(3)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    var fsum = 0f; var gx = 0f; var gy = 0f
                    for (q in 0 until nd) {
                        val dx = x - dxs[q]; val dy = y - dys[q]
                        val r2 = drs[q] * drs[q]
                        val d2 = dx * dx + dy * dy + 1f
                        fsum += r2 / d2
                        val f2 = -2f * r2 / (d2 * d2)
                        gx += f2 * dx; gy += f2 * dy
                    }
                    val bg = 0.06f + 0.12f * lum(c)
                    val pool = rgb(255, bg * 0.8f, bg * 0.9f, bg * 1.2f + 0.03f)
                    val m = sm(0.9f, 1.1f, fsum)
                    if (m <= 0f) { dst[i] = mixRgb(c, pool, k); continue }
                    val sc = tilt / (1f + fsum * 0.8f)
                    tmp[0] = -gx * sc; tmp[1] = -gy * sc
                    val l2 = tmp[0] * tmp[0] + tmp[1] * tmp[1]
                    if (l2 > 0.81f) { val s = 0.9f / sqrt(l2); tmp[0] *= s; tmp[1] *= s }
                    tmp[2] = sqrt(max(0.05f, 1f - tmp[0] * tmp[0] - tmp[1] * tmp[1]))
                    val g = cl(0.5f + 0.5f * (tmp[1] * 1.6f + (y - cy) / rad * 0.3f))
                    val sky = mix(sk0, sk1, cl((g - 0.5f) * 2f))
                    val ground = mix(gr0, gr1, cl((0.5f - g) * 2f))
                    val silver = m1Add(mix(ground, sky, sm(0.45f, 0.55f, g)), specular(tmp, ld, 70f))
                    dst[i] = mixRgb(c, mix(pool, silver, m), k)
                }
            }
        },
        colors = listOf(col("color", "Sky", 0xFF5C86C8), col("color2", "Ground", 0xFF8A7C68)),
    )

    fx(
        EffectType.OPAL, "Opal", M, "Milky stone with shifting rainbow flecks inside.",
        m1Params(0.6f, "Shimmer / loop", 0, 4, 1, f("flecks", "Flecks", 0f, 1f, 0.6f, TrackHint.NOISE), m1Size("Fleck size"), ang("hue", "Hue shift", 0f), f("sat", "Color strength", 0f, 1f, 0.55f, TrackHint.SATURATION), seed()),
        pass {
            val bv = m1Bv(0.1f); val ld = p("light"); val fl = p("flecks"); val kk = sp
            val cell = u * 0.035f * p("scale"); val hs = p("hue") / 360f; val sat = p("sat")
            val ml0 = col("color"); val ml1 = col("color2")
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, _, x, y ->
                    val d = diffuse(nv, ld)
                    val nz = fbm(x / u * 3f, y / u * 3f, 5)
                    val v = vor(x.toFloat(), y.toFloat(), cell, 7)
                    val f1 = v[0]; val id = v[2]
                    val fleck = 1f - sm(0.12f, 0.4f, f1)
                    val tw = if (kk == 0) 1f else 0.5f + 0.5f * osc(kk, id)
                    val hue = fr(id + 0.5f * nz + d * 0.3f + kk * t + hs)
                    val milk = mix(ml0, ml1, nz)
                    val k1 = 0.75f + 0.3f * d + 0.1f * (lum(c) - 0.5f)
                    val base = rgb(255, rf(milk) * k1, gf(milk) * k1, bf(milk) * k1)
                    m1Add(mix(base, fromHsv(hue, sat, 1f), cl(fleck * fl * (0.4f + 0.6f * tw))), specular(nv, ld, 25f) * 0.4f)
                }
            }
        },
        colors = listOf(col("color", "Stone", 0xFFEFEAF0), col("color2", "Stone clouds", 0xFFD6E4F2)),
    )

    fx(
        EffectType.OBSIDIAN, "Obsidian", M, "Black volcanic glass with curved, sharp reflections.",
        m1Params(0.5f, "Glints / loop", 0, 4, 1, f("bands", "Reflections", 0.3f, 4f, 1f, format = "×%.2f"), f("wide", "Reflection width", 0f, 0.4f, 0f, TrackHint.WIDTH), f("shine", "Reflection strength", 0f, 2f, 1f, format = "×%.2f")),
        pass {
            val bv = m1Bv(0.1f); val ld = p("light"); val kk = sp
            val la = Math.toRadians(ld.toDouble()); val lc = cos(la).toFloat(); val ls = sin(la).toFloat()
            val o0 = col("dark"); val o1 = col("color"); val o2 = m1Hex(0xFF343A52); val fq = p("bands"); val wd = p("wide"); val sh = p("shine")
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { _, nv, hv, x, y ->
                    val d = diffuse(nv, ld)
                    val q = (nv[0] * lc + nv[1] * ls) * 3f + ((x - (cx - orgX)) * lc + (y - (cy - orgY)) * ls) / rad * 1.2f
                    val f1 = fr(q * 0.9f * fq - kk * t)
                    val band = sm(0.40f, 0.43f, f1) * (1f - sm(0.47f + wd, 0.5f + wd, f1)) * sh
                    val base = grad3(cl(0.08f + 0.25f * d), o0, o1, o2)
                    val e = (1f - hv).pow(3) * 0.2f
                    rgb(255, rf(base) + band * 0.5f + specular(nv, ld, 90f) + e * 0.7f, gf(base) + band * 0.52f + specular(nv, ld, 90f) + e * 0.5f, bf(base) + band * 0.6f + specular(nv, ld, 90f) + e)
                }
            }
        },
        colors = listOf(col("color", "Glass", 0xFF10121A), col("dark", "Shadows", 0xFF040406)),
    )

    fx(
        EffectType.AMETHYST_CLUSTER, "Amethyst cluster", M, "Purple crystal facets with bright points that flash as the light turns.",
        m1Params(0.4f, "Turns", -4, 4, 1, f("facet", "Facet size", 0f, 1f, 0.4f, TrackHint.WIDTH), f("tilt", "Facet tilt", 0f, 2.5f, 1f, format = "×%.2f"), f("edge", "Edge light", 0f, 1f, 0.22f), f("flash", "Flashes", 0f, 3f, 1.2f), seed()),
        pass {
            val bv = m1Bv(); val ld = m1Turn()
            val cell = (0.03f + p("facet") * 0.12f) * u
            val tab = FloatArray(48)
            for (q in 0 until 16) {
                val a = TAU * hash(q, 11); val tl = (0.5f + 0.5f * hash(q, 12)) * p("tilt")
                tab[q * 3] = cos(a) * tl; tab[q * 3 + 1] = sin(a) * tl; tab[q * 3 + 2] = 0f
            }
            val a0 = col("dark"); val a1 = col("color"); val a2 = col("light2"); val line = p("edge"); val flash = p("flash")
            PassFn { src, dst ->
                val tmp = FloatArray(3)
                m1Shade(src, dst, bv, amt) { c, nv, _, x, y ->
                    val v = vor(x.toFloat(), y.toFloat(), cell, 5)
                    val edge = v[1]; val id = v[2]
                    val fi = (id * 15.99f).toInt().coerceIn(0, 15)
                    tmp[0] = nv[0] * 0.5f + tab[fi * 3]; tmp[1] = nv[1] * 0.5f + tab[fi * 3 + 1]; tmp[2] = nv[2]; m1Norm(tmp)
                    val d = diffuse(tmp, ld)
                    val tone = cl(0.1f + 0.75f * d + 0.15f * (lum(c) - 0.5f))
                    val e = 1f - sm(0f, 0.06f, edge)
                    m1Add(grad3(tone, a0, a1, a2), e * line + specular(tmp, ld, 120f) * flash + specular(tmp, ld, 25f) * 0.12f)
                }
            }
        },
        colors = m1Tones("Crystal", 0xFF1E0638, 0xFF7A32C8, 0xFFE8CCFF),
    )

    fx(
        EffectType.EMERALD_CUT, "Emerald cut", M, "Deep green gem faces with step-cut reflections that flash as the light turns.",
        listOf(m1Light(), amount(def = 1f), speed("Turns", -4, 4, 1), n("steps", "Steps", 2, 8, 4, com.subspace.stickerlab.data.TrackHint.PLAIN), f("tilt", "Facet tilt", 0f, 1f, 0.6f, TrackHint.PLAIN), ch("cut", "Cut", 0, "Rectangle", "Oval", "Diamond"), f("lines", "Facet lines", 0f, 4f, 1f, format = "×%.2f")),
        pass {
            val ld = m1Turn(); val steps = i("steps").coerceIn(2, 8); val tilt = p("tilt"); val cut = i("cut"); val ln = p("lines")
            val hw = bounds.width() * 0.5f + 1f; val hh = bounds.height() * 0.5f + 1f
            val e0 = col("dark"); val e1 = col("color"); val e2 = col("light2")
            PassFn { src, dst ->
                val tmp = FloatArray(3)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val dxn = (x - cx) / hw; val dyn = (y - cy) / hh
                    val ax = abs(dxn); val ay = abs(dyn)
                    val r = cl(if (cut == 1) sqrt(ax * ax + ay * ay) else if (cut == 2) ax + ay else max(ax, ay))
                    val si = min(steps - 1, floor(r * steps).toInt())
                    val ring = fr(r * steps)
                    val tk = tilt * (si + 1f) / steps
                    if (cut == 1) { val l = max(1e-4f, sqrt(ax * ax + ay * ay)); tmp[0] = dxn / l * tk; tmp[1] = dyn / l * tk } else if (cut == 2) { tmp[0] = (if (dxn > 0f) tk else -tk) * 0.7071f; tmp[1] = (if (dyn > 0f) tk else -tk) * 0.7071f } else if (ax > ay) { tmp[0] = (if (dxn > 0f) tk else -tk); tmp[1] = 0f } else { tmp[0] = 0f; tmp[1] = (if (dyn > 0f) tk else -tk) }
                    tmp[2] = 1f; m1Norm(tmp)
                    val d = diffuse(tmp, ld)
                    val tone = cl(0.1f + 0.65f * d + 0.15f * (lum(c) - 0.5f) + (if (si % 2 == 0) 0.04f else -0.04f))
                    var add = specular(tmp, ld, 40f) * 0.9f
                    if (ring < 0.05f && si > 0) add += 0.18f * ln
                    if (cut == 0 && abs(ax - ay) < 0.025f || cut == 2 && min(ax, ay) < 0.018f) add += 0.2f * ln
                    dst[i] = mixRgb(c, m1Add(grad3(tone, e0, e1, e2), add), amt)
                }
            }
        },
        colors = m1Tones("Gem", 0xFF021A10, 0xFF0B8A50, 0xFFA8FFD0),
    )

    fx(
        EffectType.LAPIS_LAZULI, "Lapis lazuli", M, "Deep blue stone with pale veins and gold pyrite flecks that wink.",
        m1Params(0.4f, "Glints / loop", 0, 4, 1, f("pyrite", "Pyrite", 0f, 1f, 0.5f, TrackHint.NOISE), f("fleck", "Fleck size", 1f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), f("veins", "Veins", 0f, 1f, 0.35f), seed()),
        pass {
            val bv = m1Bv(); val ld = p("light"); val py = p("pyrite"); val kk = sp
            val bs = max(1, (u * 0.005f * p("fleck")).toInt())
            val l0 = m1Hex(0xFF071448); val l1 = col("color"); val l2 = m1Hex(0xFF5B7EE0)
            val vein = col("color2"); val gold = col("color3"); val vs = p("veins")
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, _, x, y ->
                    val d = diffuse(nv, ld)
                    val nz = fbm(x / u * 8f, y / u * 8f, 4)
                    var base = grad3(cl(0.25f + 0.45f * d + 0.2f * (nz - 0.5f) + 0.1f * (lum(c) - 0.5f)), l0, l1, l2)
                    val rid = 1f - abs(2f * fbm(x / u * 6f, y / u * 6f, 3) - 1f)
                    base = mix(base, vein, sm(0.86f, 0.95f, rid) * vs)
                    val qx = x / bs; val qy = y / bs
                    val dens = py * 0.03f * sm(0.4f, 0.7f, noise(x / u * 8f, y / u * 8f, 9))
                    var out = base
                    if (hash(qx, qy, 5) < dens) {
                        val tw = if (kk == 0) 1f else 0.4f + 0.8f * max(0f, osc(kk, hash(qx, qy, 6))).pow(2)
                        out = rgb(255, rf(gold) * tw, gf(gold) * tw, bf(gold) * tw)
                    }
                    m1Add(out, specular(nv, ld, 30f) * 0.25f)
                }
            }
        },
        colors = listOf(col("color", "Stone", 0xFF1B3A9E), col("color2", "Veins", 0xFFC8D4F0), col("color3", "Pyrite", 0xFFD8B040)),
    )

    fx(
        EffectType.JADE_CARVED, "Carved jade", M, "Translucent green stone with a soft inner glow.",
        m1Params(0.6f, "Glow breaths / loop", 0, 4, 1, f("glow", "Inner glow", 0f, 1f, 0.6f, TrackHint.PLAIN), f("cloud", "Clouds", 0f, 2f, 0.3f, TrackHint.NOISE), m1Size("Cloud size")),
        pass {
            val bv = m1Bv(0.12f); val ld = p("light"); val gl = p("glow"); val kk = sp
            val breath = if (kk == 0) 1f else 0.8f + 0.2f * osc(kk)
            val j0 = m1Hex(0xFF0E3A26); val j1 = col("color"); val j2 = m1Hex(0xFFB0E8C8); val inner = col("color2"); val cloud = p("cloud"); val pz = 1f / p("scale")
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, hv, x, y ->
                    val d = diffuse(nv, ld)
                    val nz = fbm(x / u * 4f * pz, y / u * 4f * pz, 6)
                    var base = grad3(cl(0.2f + 0.5f * d + (nz - 0.5f) * cloud + 0.1f * (lum(c) - 0.5f)), j0, j1, j2)
                    base = mix(base, inner, sm(0f, 0.8f, hv) * gl * 0.5f * breath)
                    m1Add(base, (1f - hv).pow(2) * 0.2f + specular(nv, ld, 14f) * 0.15f + specular(nv, ld, 40f) * 0.3f)
                }
            }
        },
        colors = listOf(col("color", "Jade", 0xFF3E9A6A), col("color2", "Inner glow", 0xFF9CF0B8)),
    )

    fx(
        EffectType.PEARL_NACRE, "Pearl nacre", M, "Soft iridescent shell sheen with pink and green shifts.",
        m1Params(0.6f, "Shimmer / loop", 0, 4, 1, f("bands", "Color bands", 0f, 5f, 1f, format = "×%.2f"), f("shift", "Color strength", 0f, 5f, 1f, TrackHint.SATURATION, "×%.2f")),
        pass {
            val bv = m1Bv(0.12f); val ld = p("light"); val kk = sp
            val la = Math.toRadians(ld.toDouble()); val lc = cos(la).toFloat(); val ls = sin(la).toFloat(); val bands = p("bands"); val k0 = 0.1f * p("shift"); val k1 = 0.12f * p("shift"); val pc = col("color"); val pr = rf(pc); val pg = gf(pc); val pb = bf(pc)
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, _, x, y ->
                    val d = diffuse(nv, ld)
                    val ph = (0.8f * fbm(x / u * 2.5f, y / u * 2.5f, 3) + (nv[0] * lc + nv[1] * ls) * 1.2f + ((x - (cx - orgX)) * lc + (y - (cy - orgY)) * ls) / rad * 0.3f) * bands + kk * t
                    val a = TAU * ph
                    val k = 0.78f + 0.3f * d + 0.08f * (lum(c) - 0.5f)
                    val r = (0.9f + k0 * cos(a)) * k * pr
                    val g = (0.88f + k1 * cos(a + TAU * 0.33f)) * k * pg
                    val b = (0.9f + k0 * cos(a + TAU * 0.66f)) * k * pb
                    rgb(255, r + specular(nv, ld, 20f) * 0.3f, g + specular(nv, ld, 20f) * 0.3f, b + specular(nv, ld, 20f) * 0.3f)
                }
            }
        },
        colors = listOf(col("color", "Pearl", 0xFFFFFFFF)),
    )

    fx(
        EffectType.AMBER_FOSSIL, "Fossil amber", M, "Honey-colored translucent resin with tiny trapped specks.",
        m1Params(0.6f, "Glow breaths / loop", 0, 4, 0, f("specks", "Specks", 0f, 1f, 0.5f, TrackHint.NOISE), f("fleck", "Speck size", 0.5f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("cloud", "Clouds", 0f, 2f, 0.4f, TrackHint.NOISE), seed()),
        pass {
            val bv = m1Bv(0.12f); val ld = p("light"); val sk = p("specks"); val kk = sp
            val cell = u * 0.045f
            val rmin = 1.3f / max(1f, cell)
            val breath = if (kk == 0) 1f else 1f + 0.06f * osc(kk)
            val hi = col("color"); val lo = col("color2"); val dark = col("color3"); val big = p("fleck"); val cloud = p("cloud")
            PassFn { src, dst ->
                val o = FloatArray(4)
                m1Shade(src, dst, bv, amt) { c, nv, hv, x, y ->
                    val d = diffuse(nv, ld)
                    val nz = fbm(x / u * 3f, y / u * 3f, 2)
                    var base = mix(hi, lo, cl(hv * 0.7f + (nz - 0.5f) * cloud))
                    val kl = (0.7f + 0.4f * d + 0.05f * (lum(c) - 0.5f)) * breath
                    base = rgb(255, rf(base) * kl, gf(base) * kl, bf(base) * kl)
                    m1Nearest(x + 0.5f, y + 0.5f, cell, 4, o)
                    if (o[3] < sk * 0.7f) {
                        val r = max(rmin, (0.04f + 0.1f * fr(o[3] * 17f)) * big)
                        base = mix(base, dark, 1f - sm(r * 0.6f, r, o[2]))
                    }
                    m1Add(base, specular(nv, ld, 30f) * 0.5f)
                }
            }
        },
        colors = listOf(col("color", "Edge", 0xFFFFC040), col("color2", "Inside", 0xFF8A3E00), col("color3", "Specks", 0xFF2A1400)),
    )

    fx(
        EffectType.METEORITE, "Meteorite", M, "Dark metal with a crystalline Widmanstatten pattern.",
        m1Params(0.5f, "Sheens / loop", 0, 4, 1, f("scale", "Pattern size", 0f, 1f, 0.5f, TrackHint.WIDTH), f("fine", "Stripes", 0.3f, 3f, 1f, format = "×%.2f"), turnSpec(), f("seams", "Crystal edges", 0f, 1f, 0.45f), seed()),
        pass {
            val bv = m1Bv(); val ld = p("light"); val kk = sp
            val cell = u * (0.12f + 0.3f * p("scale")); val freq = (18f + 40f * (1f - p("scale"))) * p("fine"); val seam = p("seams")
            val ca = FloatArray(6); val sa = FloatArray(6)
            for (q in 0 until 6) { val a = Math.toRadians((q * 30.0 + 10.0 + p("turn"))); ca[q] = cos(a).toFloat(); sa[q] = sin(a).toFloat() }
            val dk = col("color"); val lt = col("color2")
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, hv, x, y ->
                    val v = vor(x.toFloat(), y.toFloat(), cell, 3)
                    val edge = v[1]; val id = v[2]
                    val ix = (id * 5.99f).toInt().coerceIn(0, 5)
                    val perp = (-x * sa[ix] + y * ca[ix]) / u * freq
                    val kam = sm(-0.15f, 0.15f, sin(TAU * (perp + id * 7f)))
                    var base = mix(dk, lt, kam * 0.85f)
                    val gn = (noise(x / u * 70f, y / u * 70f, 5) - 0.5f) * 0.12f
                    val d = diffuse(nv, ld)
                    val k1 = 0.55f + 0.6f * d + gn + 0.1f * (lum(c) - 0.5f)
                    base = rgb(255, rf(base) * k1, gf(base) * k1, bf(base) * k1)
                    val ln = 1f - sm(0f, 0.05f, edge)
                    base = mix(base, lt, ln * seam)
                    val crust = 1f - sm(0.05f, 0.2f, hv)
                    base = mix(base, dk, crust * 0.5f)
                    val q = ((x - (cx - orgX)) + (y - (cy - orgY))) / rad
                    val g = (fr(q * 0.4f - kk * t) - 0.5f) * 5f
                    m1Add(base, specular(nv, ld, 25f) * 0.3f + exp(-g * g) * 0.06f)
                }
            }
        },
        colors = listOf(col("color", "Dark bands", 0xFF3A3A44), col("color2", "Light bands", 0xFFC4C6CE)),
    )
}
