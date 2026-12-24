package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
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
    val M = ModGroup.MATERIAL

    fx(
        ModType.COPPER_PATINA, "Copper patina", M, "Orange copper with turquoise oxidation creeping into the crevices.",
        m1Params(0.45f, "Creep / loop", 0, 4, 1, f("patina", "Patina", 0f, 1f, 0.5f, TrackHint.NOISE), seed()),
        pass {
            val bv = m1Bv(); val ld = p("light"); val pat = p("patina"); val kk = sp
            val cu0 = m1Hex(0xFF4A1E0A); val cu1 = m1Hex(0xFFC8693A); val cu2 = m1Hex(0xFFFFC7A0)
            val g0 = m1Hex(0xFF0F4A44); val g1 = m1Hex(0xFF3FB8A0); val g2 = m1Hex(0xFFB8F0DC)
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, hv, x, y ->
                    val d = diffuse(nv, ld); val s = specular(nv, ld, 25f)
                    val tone = cl(0.2f + 0.6f * d + 0.3f * (lum(c) - 0.5f))
                    val cu = grad3(tone, cu0, cu1, cu2)
                    val nz = 0.55f * fbm(x / u * 7f, y / u * 7f, 3) + 0.45f * loopNoise(x / u * 14f, y / u * 14f, kk, 1.5f, 5)
                    val grow = pat * (if (kk == 0) 0.8f else 0.5f + 0.5f * pulse(kk))
                    val v = nz * 0.75f + (1f - hv) * 0.35f + grow * 0.45f
                    val mk = sm(0.55f, 0.75f, v)
                    val green = grad3(cl(0.25f + 0.6f * d + 0.3f * nz), g0, g1, g2)
                    m1Add(mix(cu, green, mk), s * (1f - mk) * 0.8f)
                }
            }
        },
    )

    fx(
        ModType.BRASS_POLISH, "Brass polish", M, "Warm yellow metal with sharp streak reflections gliding across it.",
        m1Params(0.35f, "Glints / loop", 0, 4, 1, f("streaks", "Streaks", 0f, 1f, 0.7f, TrackHint.NOISE)),
        pass {
            val bv = m1Bv(); val ld = p("light"); val st = p("streaks"); val kk = sp
            val la = Math.toRadians(ld.toDouble()); val lc = cos(la).toFloat(); val ls = sin(la).toFloat()
            val b0 = m1Hex(0xFF5A3A08); val b1 = m1Hex(0xFFDDAA33); val b2 = m1Hex(0xFFFFEFA0)
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, _, x, y ->
                    val d = diffuse(nv, ld); val s = specular(nv, ld, 35f)
                    val streak = noise(x / u * 3f, y / u * 180f, 2) * 0.7f + hash(y, 0, 3) * 0.3f
                    val tone = cl(0.25f + 0.5f * d + st * 0.35f * (streak - 0.5f) + 0.15f * (lum(c) - 0.5f))
                    val q = ((x - (cx - orgX)) * lc + (y - (cy - orgY)) * ls) / rad
                    val g = (fr(q * 0.5f - kk * t) - 0.5f) * 7f
                    val band = exp(-g * g) * (0.55f + st * 0.9f * streak)
                    m1Add(grad3(tone, b0, b1, b2), band * 0.45f + s * 0.5f)
                }
            }
        },
    )

    fx(
        ModType.CHROME_LIQUID, "Liquid chrome", M, "Mirror metal that ripples as if molten.",
        m1Params(0.5f, "Ripples / loop", 0, 4, 1, f("ripple", "Ripple", 0f, 1f, 0.6f, TrackHint.NOISE)),
        pass {
            val bv = m1Bv(0.1f); val ld = p("light"); val rip = p("ripple"); val kk = sp
            val sk0 = m1Hex(0xFFE8F2FF); val sk1 = m1Hex(0xFF5C86C8); val gr0 = m1Hex(0xFF8A7C68); val gr1 = m1Hex(0xFF14161A)
            PassFn { src, dst ->
                val tmp = FloatArray(3)
                m1Shade(src, dst, bv, amt) { _, nv, _, x, y ->
                    val ex = loopNoise(x / u * 4f, y / u * 4f, kk, 1.5f, 0) - 0.5f
                    val ey = loopNoise(x / u * 4f, y / u * 4f, kk, 1.5f, 9) - 0.5f
                    val rx = nv[0] * 1.5f + ex * rip * 2f
                    val ry = nv[1] * 1.5f + ey * rip * 2f + (y - (cy - orgY)) / rad * 0.35f
                    val g = cl(0.5f + 0.5f * ry)
                    val hz = sm(0.45f, 0.55f, g)
                    val sky = mix(sk0, sk1, cl((g - 0.5f) * 2f) * (0.8f + 0.2f * cl(0.5f + rx)))
                    val ground = mix(gr0, gr1, cl((0.5f - g) * 2f))
                    tmp[0] = nv[0] + ex * rip; tmp[1] = nv[1] + ey * rip; tmp[2] = nv[2]; m1Norm(tmp)
                    m1Add(mix(ground, sky, hz), specular(tmp, ld, 80f))
                }
            }
        },
    )

    fx(
        ModType.GUNMETAL, "Gunmetal", M, "Dark bluish steel with a subtle sheen.",
        m1Params(0.35f, "Sheens / loop", 0, 4, 1),
        pass {
            val bv = m1Bv(); val ld = p("light"); val kk = sp
            val g0 = m1Hex(0xFF06090E); val g1 = m1Hex(0xFF2C3A50); val g2 = m1Hex(0xFF8EA4C4)
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, _, x, y ->
                    val d = diffuse(nv, ld)
                    val tone = cl(0.1f + 0.45f * d + 0.12f * (lum(c) - 0.5f))
                    val grain = (noise(x / u * 90f, y / u * 90f, 4) - 0.5f) * 0.06f
                    val q = ((x - (cx - orgX)) * 0.8f + (y - (cy - orgY)) * 0.6f) / rad
                    val g = (fr(q * 0.4f - kk * t) - 0.5f) * 5f
                    val band = exp(-g * g) * 0.2f
                    m1Add(grad3(tone, g0, g1, g2), specular(nv, ld, 6f) * 0.18f + band + grain + specular(nv, ld, 40f) * 0.4f)
                }
            }
        },
    )

    fx(
        ModType.TITANIUM_ANODIZED, "Anodized titanium", M, "Rainbow-tinted metal from thin-film color (Color cycles: the hues travel around).",
        m1Params(0.4f, "Color cycles / loop", 0, 4, 1, f("range", "Color range", 0f, 2f, 1f, TrackHint.PLAIN)),
        pass {
            val bv = m1Bv(); val ld = p("light"); val rg = p("range"); val kk = sp
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, hv, x, y ->
                    val d = diffuse(nv, ld)
                    val th = 0.5f * hv + 0.5f * fbm(x / u * 3f, y / u * 3f, 6) + d * 0.3f
                    val hue = fr(th * rg * 1.2f + kk * t)
                    val v = cl(0.45f + 0.5f * d + 0.2f * (lum(c) - 0.5f))
                    m1Add(fromHsv(hue, 0.7f, v), specular(nv, ld, 30f) * 0.6f)
                }
            }
        },
    )

    fx(
        ModType.ROSE_GOLD, "Rose gold", M, "Soft pink metallic with bright specular edges and a glint circling the rim.",
        m1Params(0.5f, "Glints / loop", 0, 4, 1),
        pass {
            val bv = m1Bv(); val ld = p("light"); val kk = sp
            val r0 = m1Hex(0xFF5A2E32); val r1 = m1Hex(0xFFE0A090); val r2 = m1Hex(0xFFFFE6DC)
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, hv, x, y ->
                    val d = diffuse(nv, ld); val s = specular(nv, ld, 60f)
                    val tone = cl(0.2f + 0.6f * d + 0.25f * (lum(c) - 0.5f))
                    val e = (1f - hv).pow(3)
                    var add = s * 0.9f + e * 0.35f * (0.5f + 0.5f * d)
                    if (kk != 0) {
                        val g = (fr(turnsOf(y - (cy - orgY), x - (cx - orgX)) - kk * t) - 0.5f) * 9f
                        add += exp(-g * g) * e * 0.7f
                    }
                    m1Add(grad3(tone, r0, r1, r2), add)
                }
            }
        },
    )

    fx(
        ModType.HAMMERED_METAL, "Hammered metal", M, "Dimpled metal surface with small bright dents that catch the light.",
        m1Params(0.35f, "Glints / loop", 0, 4, 1, f("dent", "Dent size", 0f, 1f, 0.4f, TrackHint.WIDTH), f("depth", "Depth", 0f, 1f, 0.7f, TrackHint.PLAIN), seed()),
        pass {
            val bv = m1Bv(); val ld = p("light"); val kk = sp
            val cell = (0.02f + p("dent") * 0.07f) * u; val dep = p("depth")
            val m0 = m1Hex(0xFF30343A); val m1 = m1Hex(0xFFA8AEB8); val m2 = m1Hex(0xFFF4F6FA)
            PassFn { src, dst ->
                val o = FloatArray(4); val tmp = FloatArray(3)
                m1Shade(src, dst, bv, amt) { c, nv, _, x, y ->
                    m1Nearest(x + 0.5f, y + 0.5f, cell, 3, o)
                    val dd = o[2] / 0.55f
                    var glint = 0f
                    if (dd < 1f) {
                        val gk = 1.65f * dep * (1f - sm(0.8f, 1f, dd))
                        tmp[0] = nv[0] - gk * o[0]; tmp[1] = nv[1] - gk * o[1]; tmp[2] = nv[2]
                        if (kk != 0 && o[3] > 0.75f) glint = max(0f, osc(kk, o[3])).pow(8) * 0.45f
                    } else { tmp[0] = nv[0]; tmp[1] = nv[1]; tmp[2] = nv[2] }
                    m1Norm(tmp)
                    val d = diffuse(tmp, ld)
                    val tone = cl(0.2f + 0.6f * d + 0.2f * (lum(c) - 0.5f))
                    m1Add(grad3(tone, m0, m1, m2), specular(tmp, ld, 40f) * 0.9f + glint)
                }
            }
        },
    )

    fx(
        ModType.WROUGHT_IRON, "Wrought iron", M, "Black forged iron with a rough, pitted surface and faint hammer contours.",
        m1Params(0.5f, "Sheens / loop", 0, 4, 1, f("rough", "Roughness", 0f, 1f, 0.7f, TrackHint.NOISE)),
        pass {
            val bv = m1Bv(); val ld = p("light"); val rough = p("rough"); val kk = sp
            val i0 = m1Hex(0xFF050505); val i1 = m1Hex(0xFF1F1D1C); val i2 = m1Hex(0xFF6A645E)
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, hv, x, y ->
                    val rn = fbm(x / u * 30f, y / u * 30f, 2); val rn2 = noise(x / u * 90f, y / u * 90f, 8)
                    val d = diffuse(nv, ld)
                    var tone = 0.08f + 0.35f * d * (1f - rough * 0.4f + rough * 0.8f * rn) + rough * 0.12f * (rn - 0.5f)
                    if (rn2 > 0.78f) tone *= 1f - 0.5f * rough
                    val rim = (1f - sm(0.05f, 0.3f, hv)) * 0.2f
                    val ln = (1f - abs(fr(hv * 4f) - 0.5f) * 2f).pow(6) * 0.08f
                    val q = ((x - (cx - orgX)) + (y - (cy - orgY)) * 0.5f) / rad
                    val g = (fr(q * 0.4f - kk * t) - 0.5f) * 5f
                    m1Add(grad3(cl(tone + 0.04f * (lum(c) - 0.5f)), i0, i1, i2), rim + ln + exp(-g * g) * 0.06f + specular(nv, ld, 20f) * 0.12f * (0.4f + rn))
                }
            }
        },
    )

    fx(
        ModType.RUSTED_SHEET, "Rusted steel sheet", M, "Rust patches growing across a steel sheet and receding over the loop.",
        m1Params(0.3f, "Growth cycles / loop", 0, 4, 1, f("rust", "Rust amount", 0f, 1f, 0.6f, TrackHint.NOISE), seed()),
        pass {
            val bv = m1Bv(); val ld = p("light"); val rust = p("rust"); val kk = sp
            val grow = rust * (if (kk == 0) 0.85f else 0.15f + 0.85f * pulse(kk))
            val th = grow * 0.85f
            val s0 = m1Hex(0xFF2A2D32); val s1 = m1Hex(0xFF8A9098); val s2 = m1Hex(0xFFD8DCE2)
            val r0 = m1Hex(0xFF4A1A08); val r1 = m1Hex(0xFF9A4018); val r2 = m1Hex(0xFFD08030)
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, _, x, y ->
                    val d = diffuse(nv, ld)
                    val v1 = fbm(x / u * 5f, y / u * 5f, 1)
                    val mk = 1f - sm(th - 0.05f, th + 0.05f, v1)
                    val brush = noise(x / u * 4f, y / u * 200f, 3)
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
    )

    fx(
        ModType.MOLTEN_METAL, "Molten metal", M, "Bright orange liquid metal with a cooling black crust that drifts and cracks open.",
        m1Params(0.4f, "Flow cycles / loop", 0, 4, 1, f("crust", "Crust", 0f, 1f, 0.5f, TrackHint.NOISE), seed()),
        pass {
            val bv = m1Bv(); val ld = p("light"); val crust = p("crust"); val kk = sp
            val flick = if (kk == 0) 1f else 1f + 0.1f * osc(kk)
            val h0 = m1Hex(0xFFFFF2A0); val h1 = m1Hex(0xFFE84A00); val h2 = m1Hex(0xFF0E0605)
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { _, nv, _, x, y ->
                    val nz = 0.6f * fbm(x / u * 3.5f, y / u * 3.5f, 2) + 0.4f * loopNoise(x / u * 5f, y / u * 5f, kk, 1.2f, 4)
                    val v = sm(0.25f, 0.75f, cl(nz + (crust - 0.5f) * 0.8f))
                    val base = grad3(v, h0, h1, h2)
                    val lit = 0.6f + 0.6f * diffuse(nv, ld)
                    val kcrust = sm(0.55f, 0.9f, v)
                    val kl = (1f - kcrust) * flick + kcrust * lit
                    rgb(255, rf(base) * kl, gf(base) * kl, bf(base) * kl)
                }
            }
        },
    )

    fx(
        ModType.MERCURY_POOL, "Mercury pool", M, "Quick-moving silver drops that merge and split on a dark pool.",
        listOf(n("drops", "Drops", 3, 12, 7), size("Drop size", 0.4f), amount(def = 1f), speed("Orbits / loop", 1, 4, 1), seed()),
        pass {
            val nd = i("drops").coerceIn(1, 16); val kk = n
            val rr0 = u * (0.05f + p("size") * 0.12f)
            val dxs = FloatArray(nd); val dys = FloatArray(nd); val drs = FloatArray(nd)
            for (q in 0 until nd) {
                val bx = bounds.left + bounds.width() * (0.2f + 0.6f * hash(q, 1))
                val by = bounds.top + bounds.height() * (0.2f + 0.6f * hash(q, 2))
                val orb = bounds.width() * (0.08f + 0.12f * hash(q, 3))
                val ph = hash(q, 4); val ok = kk * (1 + q % 2)
                dxs[q] = bx + orb * cos(TAU * (ok * t + ph))
                dys[q] = by + orb * sin(TAU * (ok * t + ph * 1.7f)) * 0.8f
                drs[q] = rr0 * (0.7f + 0.6f * hash(q, 5))
            }
            val sk0 = m1Hex(0xFFE8F2FF); val sk1 = m1Hex(0xFF5C86C8); val gr0 = m1Hex(0xFF8A7C68); val gr1 = m1Hex(0xFF14161A)
            val ld = p("light"); val tilt = rr0 * 0.4f; val k = amt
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
    )

    fx(
        ModType.OPAL, "Opal", M, "Milky stone with shifting rainbow flecks inside.",
        m1Params(0.6f, "Shimmer / loop", 0, 4, 1, f("flecks", "Flecks", 0f, 1f, 0.6f, TrackHint.NOISE), seed()),
        pass {
            val bv = m1Bv(0.1f); val ld = p("light"); val fl = p("flecks"); val kk = sp
            val cell = u * 0.035f
            val ml0 = m1Hex(0xFFEFEAF0); val ml1 = m1Hex(0xFFD6E4F2)
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, _, x, y ->
                    val d = diffuse(nv, ld)
                    val nz = fbm(x / u * 3f, y / u * 3f, 5)
                    val v = vor(x.toFloat(), y.toFloat(), cell, 7)
                    val f1 = v[0]; val id = v[2]
                    val fleck = 1f - sm(0.12f, 0.4f, f1)
                    val tw = if (kk == 0) 1f else 0.5f + 0.5f * osc(kk, id)
                    val hue = fr(id + 0.5f * nz + d * 0.3f + kk * t)
                    val milk = mix(ml0, ml1, nz)
                    val k1 = 0.75f + 0.3f * d + 0.1f * (lum(c) - 0.5f)
                    val base = rgb(255, rf(milk) * k1, gf(milk) * k1, bf(milk) * k1)
                    m1Add(mix(base, fromHsv(hue, 0.55f, 1f), cl(fleck * fl * (0.4f + 0.6f * tw))), specular(nv, ld, 25f) * 0.4f)
                }
            }
        },
    )

    fx(
        ModType.OBSIDIAN, "Obsidian", M, "Black volcanic glass with curved, sharp reflections.",
        m1Params(0.5f, "Glints / loop", 0, 4, 1),
        pass {
            val bv = m1Bv(0.1f); val ld = p("light"); val kk = sp
            val la = Math.toRadians(ld.toDouble()); val lc = cos(la).toFloat(); val ls = sin(la).toFloat()
            val o0 = m1Hex(0xFF040406); val o1 = m1Hex(0xFF10121A); val o2 = m1Hex(0xFF343A52)
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { _, nv, hv, x, y ->
                    val d = diffuse(nv, ld)
                    val q = (nv[0] * lc + nv[1] * ls) * 3f + ((x - (cx - orgX)) * lc + (y - (cy - orgY)) * ls) / rad * 1.2f
                    val f1 = fr(q * 0.9f - kk * t)
                    val band = sm(0.40f, 0.43f, f1) * (1f - sm(0.47f, 0.5f, f1))
                    val base = grad3(cl(0.08f + 0.25f * d), o0, o1, o2)
                    val e = (1f - hv).pow(3) * 0.2f
                    rgb(255, rf(base) + band * 0.5f + specular(nv, ld, 90f) + e * 0.7f, gf(base) + band * 0.52f + specular(nv, ld, 90f) + e * 0.5f, bf(base) + band * 0.6f + specular(nv, ld, 90f) + e)
                }
            }
        },
    )

    fx(
        ModType.AMETHYST_CLUSTER, "Amethyst cluster", M, "Purple crystal facets with bright points that flash as the light turns.",
        m1Params(0.4f, "Turns", -4, 4, 1, f("facet", "Facet size", 0f, 1f, 0.4f, TrackHint.WIDTH), seed()),
        pass {
            val bv = m1Bv(); val ld = m1Turn()
            val cell = (0.03f + p("facet") * 0.12f) * u
            val tab = FloatArray(48)
            for (q in 0 until 16) {
                val a = TAU * hash(q, 11); val tl = 0.5f + 0.5f * hash(q, 12)
                tab[q * 3] = cos(a) * tl; tab[q * 3 + 1] = sin(a) * tl; tab[q * 3 + 2] = 0f
            }
            val a0 = m1Hex(0xFF1E0638); val a1 = m1Hex(0xFF7A32C8); val a2 = m1Hex(0xFFE8CCFF)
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
                    m1Add(grad3(tone, a0, a1, a2), e * 0.22f + specular(tmp, ld, 120f) * 1.2f + specular(tmp, ld, 25f) * 0.12f)
                }
            }
        },
    )

    fx(
        ModType.EMERALD_CUT, "Emerald cut", M, "Deep green gem faces with step-cut reflections that flash as the light turns.",
        listOf(m1Light(), amount(def = 1f), speed("Turns", -4, 4, 1), n("steps", "Steps", 2, 8, 4, com.subspace.stickerlab.data.TrackHint.PLAIN), f("tilt", "Facet tilt", 0f, 1f, 0.6f, TrackHint.PLAIN)),
        pass {
            val ld = m1Turn(); val steps = i("steps").coerceIn(2, 8); val tilt = p("tilt")
            val hw = bounds.width() * 0.5f + 1f; val hh = bounds.height() * 0.5f + 1f
            val e0 = m1Hex(0xFF021A10); val e1 = m1Hex(0xFF0B8A50); val e2 = m1Hex(0xFFA8FFD0)
            PassFn { src, dst ->
                val tmp = FloatArray(3)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val dxn = (x - cx) / hw; val dyn = (y - cy) / hh
                    val ax = abs(dxn); val ay = abs(dyn)
                    val r = cl(max(ax, ay))
                    val si = min(steps - 1, floor(r * steps).toInt())
                    val ring = fr(r * steps)
                    val tk = tilt * (si + 1f) / steps
                    if (ax > ay) { tmp[0] = (if (dxn > 0f) tk else -tk); tmp[1] = 0f } else { tmp[0] = 0f; tmp[1] = (if (dyn > 0f) tk else -tk) }
                    tmp[2] = 1f; m1Norm(tmp)
                    val d = diffuse(tmp, ld)
                    val tone = cl(0.1f + 0.65f * d + 0.15f * (lum(c) - 0.5f) + (if (si % 2 == 0) 0.04f else -0.04f))
                    var add = specular(tmp, ld, 40f) * 0.9f
                    if (ring < 0.05f && si > 0) add += 0.18f
                    if (abs(ax - ay) < 0.025f) add += 0.2f
                    dst[i] = mixRgb(c, m1Add(grad3(tone, e0, e1, e2), add), amt)
                }
            }
        },
    )

    fx(
        ModType.LAPIS_LAZULI, "Lapis lazuli", M, "Deep blue stone with pale veins and gold pyrite flecks that wink.",
        m1Params(0.4f, "Glints / loop", 0, 4, 1, f("pyrite", "Pyrite", 0f, 1f, 0.5f, TrackHint.NOISE), seed()),
        pass {
            val bv = m1Bv(); val ld = p("light"); val py = p("pyrite"); val kk = sp
            val bs = max(1, (u * 0.005f).toInt())
            val l0 = m1Hex(0xFF071448); val l1 = m1Hex(0xFF1B3A9E); val l2 = m1Hex(0xFF5B7EE0)
            val vein = m1Hex(0xFFC8D4F0); val gold = m1Hex(0xFFD8B040)
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, _, x, y ->
                    val d = diffuse(nv, ld)
                    val nz = fbm(x / u * 8f, y / u * 8f, 4)
                    var base = grad3(cl(0.25f + 0.45f * d + 0.2f * (nz - 0.5f) + 0.1f * (lum(c) - 0.5f)), l0, l1, l2)
                    val rid = 1f - abs(2f * fbm(x / u * 6f, y / u * 6f, 3) - 1f)
                    base = mix(base, vein, sm(0.86f, 0.95f, rid) * 0.35f)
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
    )

    fx(
        ModType.JADE_CARVED, "Carved jade", M, "Translucent green stone with a soft inner glow.",
        m1Params(0.6f, "Glow breaths / loop", 0, 4, 1, f("glow", "Inner glow", 0f, 1f, 0.6f, TrackHint.PLAIN)),
        pass {
            val bv = m1Bv(0.12f); val ld = p("light"); val gl = p("glow"); val kk = sp
            val breath = if (kk == 0) 1f else 0.8f + 0.2f * osc(kk)
            val j0 = m1Hex(0xFF0E3A26); val j1 = m1Hex(0xFF3E9A6A); val j2 = m1Hex(0xFFB0E8C8); val inner = m1Hex(0xFF9CF0B8)
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, hv, x, y ->
                    val d = diffuse(nv, ld)
                    val nz = fbm(x / u * 4f, y / u * 4f, 6)
                    var base = grad3(cl(0.2f + 0.5f * d + (nz - 0.5f) * 0.3f + 0.1f * (lum(c) - 0.5f)), j0, j1, j2)
                    base = mix(base, inner, sm(0f, 0.8f, hv) * gl * 0.5f * breath)
                    m1Add(base, (1f - hv).pow(2) * 0.2f + specular(nv, ld, 14f) * 0.15f + specular(nv, ld, 40f) * 0.3f)
                }
            }
        },
    )

    fx(
        ModType.PEARL_NACRE, "Pearl nacre", M, "Soft iridescent shell sheen with pink and green shifts.",
        m1Params(0.6f, "Shimmer / loop", 0, 4, 1),
        pass {
            val bv = m1Bv(0.12f); val ld = p("light"); val kk = sp
            val la = Math.toRadians(ld.toDouble()); val lc = cos(la).toFloat(); val ls = sin(la).toFloat()
            PassFn { src, dst ->
                m1Shade(src, dst, bv, amt) { c, nv, _, x, y ->
                    val d = diffuse(nv, ld)
                    val ph = 0.8f * fbm(x / u * 2.5f, y / u * 2.5f, 3) + (nv[0] * lc + nv[1] * ls) * 1.2f + ((x - (cx - orgX)) * lc + (y - (cy - orgY)) * ls) / rad * 0.3f + kk * t
                    val a = TAU * ph
                    val k = 0.78f + 0.3f * d + 0.08f * (lum(c) - 0.5f)
                    val r = (0.9f + 0.1f * cos(a)) * k
                    val g = (0.88f + 0.12f * cos(a + TAU * 0.33f)) * k
                    val b = (0.9f + 0.1f * cos(a + TAU * 0.66f)) * k
                    rgb(255, r + specular(nv, ld, 20f) * 0.3f, g + specular(nv, ld, 20f) * 0.3f, b + specular(nv, ld, 20f) * 0.3f)
                }
            }
        },
    )

    fx(
        ModType.AMBER_FOSSIL, "Fossil amber", M, "Honey-colored translucent resin with tiny trapped specks.",
        m1Params(0.6f, "Glow breaths / loop", 0, 4, 0, f("specks", "Specks", 0f, 1f, 0.5f, TrackHint.NOISE), seed()),
        pass {
            val bv = m1Bv(0.12f); val ld = p("light"); val sk = p("specks"); val kk = sp
            val cell = u * 0.045f
            val rmin = 1.3f / max(1f, cell)
            val breath = if (kk == 0) 1f else 1f + 0.06f * osc(kk)
            val hi = m1Hex(0xFFFFC040); val lo = m1Hex(0xFF8A3E00); val dark = m1Hex(0xFF2A1400)
            PassFn { src, dst ->
                val o = FloatArray(4)
                m1Shade(src, dst, bv, amt) { c, nv, hv, x, y ->
                    val d = diffuse(nv, ld)
                    val nz = fbm(x / u * 3f, y / u * 3f, 2)
                    var base = mix(hi, lo, cl(hv * 0.7f + (nz - 0.5f) * 0.4f))
                    val kl = (0.7f + 0.4f * d + 0.05f * (lum(c) - 0.5f)) * breath
                    base = rgb(255, rf(base) * kl, gf(base) * kl, bf(base) * kl)
                    m1Nearest(x + 0.5f, y + 0.5f, cell, 4, o)
                    if (o[3] < sk * 0.7f) {
                        val r = max(rmin, 0.04f + 0.1f * fr(o[3] * 17f))
                        base = mix(base, dark, 1f - sm(r * 0.6f, r, o[2]))
                    }
                    m1Add(base, specular(nv, ld, 30f) * 0.5f)
                }
            }
        },
    )

    fx(
        ModType.METEORITE, "Meteorite", M, "Dark metal with a crystalline Widmanstatten pattern.",
        m1Params(0.5f, "Sheens / loop", 0, 4, 1, f("scale", "Pattern size", 0f, 1f, 0.5f, TrackHint.WIDTH), seed()),
        pass {
            val bv = m1Bv(); val ld = p("light"); val kk = sp
            val cell = u * (0.12f + 0.3f * p("scale")); val freq = 18f + 40f * (1f - p("scale"))
            val ca = FloatArray(6); val sa = FloatArray(6)
            for (q in 0 until 6) { val a = Math.toRadians((q * 30.0 + 10.0)); ca[q] = cos(a).toFloat(); sa[q] = sin(a).toFloat() }
            val dk = m1Hex(0xFF3A3A44); val lt = m1Hex(0xFFC4C6CE)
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
                    base = mix(base, lt, ln * 0.45f)
                    val crust = 1f - sm(0.05f, 0.2f, hv)
                    base = mix(base, dk, crust * 0.5f)
                    val q = ((x - (cx - orgX)) + (y - (cy - orgY))) / rad
                    val g = (fr(q * 0.4f - kk * t) - 0.5f) * 5f
                    m1Add(base, specular(nv, ld, 25f) * 0.3f + exp(-g * g) * 0.06f)
                }
            }
        },
    )
}
