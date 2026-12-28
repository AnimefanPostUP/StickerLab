package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// Per-frame values (see bkV): v[7..11] are each material's own, read by its GPU port as P1..P5.

internal fun Gx.bkSilkV() = bkV(0.1f, 4f + p("density") * 10f, p("dew"), p("curve"), p("tint"), bkRad("turn"))
internal fun Gx.bkRubberV() = bkV(0.14f, p("dark"), p("squish") * 0.022f * elem, p("grain"), p("tint"), p("keep"))
internal fun Gx.bkSiliconeV() = bkV(0.2f, p("clear"), p("flex") * 0.03f * elem, p("tint"), p("gloss"))
internal fun Gx.bkVinylV() = bkV(0.05f, 0.48f + p("size") * 0.3f, p("groove"), p("shine"), if (p("own") > 0.5f) 1f else 0f)
internal fun Gx.bkLegoV() = bkV(0.075f, i("steps").toFloat(), p("gloss"), i("studs").toFloat(), bkRad("angle"))
internal fun Gx.bkAcrylicV() = bkV(0.09f, max(1f, p("blur") * 0.07f * elem), p("tint"), p("edge"), bkRad("angle"))
internal fun Gx.bkLeadV() = bkV(0.1f, max(8f, (0.14f + p("size") * 0.3f) * elem), max(1.2f, (0.006f + p("width") * 0.022f) * elem), p("jewel"), p("wavy"))
internal fun Gx.bkLavaV() = bkV(0.16f, 2f + (1f - p("size")) * 4f, 5f / p("vein"), 0.45f + (0.5f - p("pool")) * 0.8f)
internal fun Gx.bkBlownV() = bkV(0.3f, p("twist"), i("bands").toFloat(), p("thread"), p("body"))
internal fun Gx.bkSeaV() = bkV(0.2f, p("frost"), max(2f, elem * 0.022f), p("keep"), p("caustic"))
internal fun Gx.bkJellyV() = bkV(0.1f, 0.4f + p("size") * 0.16f, p("wobble") * 0.05f, p("depth"), p("round"), p("glow"))
internal fun Gx.bkDropV() = bkV(0.1f, max(7f, (0.1f + p("size") * 0.16f) * elem), p("density"), p("refract"), p("trickle"), p("shadow"))

private fun Gx.bkRad(key: String) = Math.toRadians(p(key).toDouble()).toFloat()

internal fun GenReg.batch7AFx() {
    val M = EffectGroup.MATERIAL

    fx(
        EffectType.SPIDER_SILK, "Spider silk", M,
        "Fine glistening threads with tiny dew drops.",
        listOf(amount(def = 1f), f("density", "Threads", 0f, 1f, 0.35f, TrackHint.NOISE), f("dew", "Dew drops", 0f, 1f, 0.45f), f("curve", "Sag", 0f, 3f, 1f, format = "×%.2f"),
            ang("turn", "Thread angle", 0f), f("tint", "Silk tint", 0f, 1f, 0f), speed("Glints / loop", 0, 4, 1), seed()),
        pass {
            val v = bkSilkV(); val s = v[0]; val nT = v[7]; val kk = sp; val tint = bkRgb(col("color"))
            val lw = max(0.7f, s * 0.0024f)
            bkShell(v) {
                val l = lumIn()
                mixTo(l * 0.45f + 0.12f, l * 0.45f + 0.15f, l * 0.45f + 0.22f, 0.55f)
                var thr = 0f
                var dew = 0f
                var glint = 0f
                var shine = 0f
                for (j in 0 until 4) {
                    val an = 0.35f + j * 0.83f + v[11]
                    val ca = cos(an); val sa = sin(an)
                    val along = qx * ca + qy * sa
                    val n = nT * (1f - j * 0.12f)
                    val u0 = (-qx * sa + qy * ca) * n + 0.9f * noise(qx * 2.5f, qy * 2.5f, j) + along * along * 1.5f * v[9]
                    val cell = floor(u0).toInt()
                    val fu = u0 - cell - 0.5f
                    val px0 = abs(fu) / n * s
                    val wide = lw * (0.6f + 0.8f * hash(cell, j, 3))
                    val a0 = cl(wide - px0 + 0.5f) * (0.45f + 0.55f * hash(cell, j, 4))
                    if (a0 > thr) thr = a0
                    glint = max(glint, a0 * max(0f, bkSin(along * 1.6f - kk * t + hash(cell, j, 5))).pow(12))
                    if (j < 3) {
                        val m = along * nT * 0.75f + hash(cell, j, 6)
                        val mc = floor(m).toInt()
                        if (hash(cell * 31 + mc, j, 7) < v[8]) {
                            val dx = (m - mc - 0.5f) / (nT * 0.75f) * s
                            val dy = fu / n * s
                            val rr = max(1.6f, s * 0.017f) * (0.7f + 0.6f * hash(mc, cell, 8))
                            val dist = sqrt(dx * dx + dy * dy) / rr
                            if (dist < 1f) {
                                dew = max(dew, cl((1f - dist) * rr))
                                val hx = dx / rr + 0.3f; val hy = dy / rr + 0.3f
                                shine = max(shine, cl(1f - (hx * hx + hy * hy) * 5f))
                            }
                        }
                    }
                }
                mixTo(0.93f, 0.95f, 1f, thr * 0.9f)
                if (v[10] > 0f) mixTo(tint, thr * v[10])
                add(glint * 0.8f)
                mixTo(lumIn() * 0.4f + 0.55f, lumIn() * 0.4f + 0.62f, lumIn() * 0.4f + 0.72f, dew * 0.75f)
                add(shine * 0.9f + (1f - k) * 0.18f)
            }
        },
        colors = listOf(col("color", "Silk", 0xFFFFC94D)),
    )

    fx(
        EffectType.MATTE_RUBBER, "Matte rubber", M,
        "Soft dark rubber with no gloss and slight squishy edges.",
        listOf(amount(def = 1f), f("dark", "Darkness", 0f, 1f, 0.75f), f("squish", "Squish", 0f, 1f, 0.5f, TrackHint.WIDTH), f("keep", "Picture colors", 0f, 1f, 0.35f, TrackHint.SATURATION), f("tint", "Rubber color", 0f, 1f, 0f), f("grain", "Grain", 0f, 4f, 1f, format = "×%.2f"), speed("Squeezes / loop", 0, 4, 1)),
        pass {
            val v = bkRubberV(); val s = v[0]; val dk = v[7]; val sq = v[8]; val kk = sp
            val grain = max(1.6f, s * 0.012f); val tint = bkRgb(col("color"))
            bkShell(v, all = true) {
                val wx = sq * bkSin(qy * 1.3f + kk * t)
                val wy = sq * bkSin(qx * 1.4f + kk * t + 0.3f)
                tap(px + wx, py + wy)
                val l = 0.299f * tr + 0.587f * tg + 0.114f * tb
                set(l + (tr - l) * v[11], l + (tg - l) * v[11], l + (tb - l) * v[11])
                if (v[10] > 0f) mixTo(tint[0] * (0.5f + l), tint[1] * (0.5f + l), tint[2] * (0.5f + l), v[10])
                mul(1f - dk * 0.75f)
                add(0.07f)
                mul(0.55f + 0.6f * dif())
                add((noise((px - v[1]) / grain, (py - v[2]) / grain, 3) - 0.5f) * 0.07f * v[9])
                add((1f - k).pow(2) * 0.05f)
                a = ta
            }
        },
        clip = false, colors = listOf(col("color", "Rubber", 0xFFE0392B)),
    )

    fx(
        EffectType.SILICONE_SOFT, "Silicone soft", M,
        "Smooth translucent flexible surface.",
        listOf(amount(def = 1f), f("clear", "Translucency", 0f, 1f, 0.5f), f("flex", "Flex", 0f, 1f, 0.5f, TrackHint.WIDTH), f("tint", "Tint", 0f, 1.6f, 1f, format = "×%.2f"), f("gloss", "Gloss", 0f, 3f, 1f, format = "×%.2f"), speed("Flexes / loop", 0, 4, 1)),
        pass {
            val v = bkSiliconeV(); val s = v[0]; val clear = v[7]; val fl = v[8]; val kk = sp
            val br = s * 0.035f
            val tint = bkRgb(col("color"))
            bkShell(v, all = true) {
                val wx = fl * bkSin(qy * 1.4f - kk * t)
                val wy = fl * 0.6f * bkSin(qx * 1.2f - kk * t + 0.25f)
                var sr = 0f; var sg = 0f; var sb = 0f; var sa = 0f
                for (j in 0 until 9) {
                    val an = j * 0.785398f
                    val rr = if (j == 8) 0f else br
                    tap(px + wx + cos(an) * rr, py + wy + sin(an) * rr)
                    sr += tr * ta; sg += tg * ta; sb += tb * ta; sa += ta
                }
                tap(px + wx, py + wy)
                if (ta <= 0f) a = 0f else {
                    sa = max(sa, 0.001f)
                    set(sr / sa, sg / sa, sb / sa)
                    mixTo(tr, tg, tb, 0.25f)
                    mixTo(tint, (0.2f + clear * 0.4f) * v[9])
                    mul(0.82f + 0.25f * dif())
                    val rim = (1f - k).pow(2)
                    mixTo(tint[0] * 0.5f + 0.5f, tint[1] * 0.5f + 0.5f, tint[2] * 0.5f + 0.5f, rim * 0.7f)
                    add(spec(9f) * 0.3f * v[10])
                    a = ta * (1f - clear * 0.4f * k)
                }
            }
        },
        colors = listOf(col("color", "Silicone", 0xFFF6B8D0)), clip = false,
    )

    fx(
        EffectType.VINYL_RECORD, "Vinyl record", M,
        "Black grooved disc with rotating reflections.",
        listOf(amount(def = 1f), f("size", "Label size", 0f, 1f, 0.4f, TrackHint.WIDTH), f("groove", "Groove spacing", 0.7f, 4f, 1f, format = "×%.2f"), f("shine", "Shine", 0f, 3f, 1f, format = "×%.2f"), b("own", "Colored vinyl", false), speed("Turns / loop", 0, 4, 1)),
        pass {
            val v = bkVinylV(); val s = v[0]; val lab = v[7] * 0.52f; val kk = sp
            val ring = bkRgb(col("color")); val disc = bkRgb(col("disc"))
            val groove = max(3.2f, s * 0.022f * v[8])
            bkShell(v, dist = false, all = true) {
                val rq = sqrt(qx * qx + qy * qy)
                val rr = rq * s
                val edge = cl((0.62f - rq) * s + 0.5f)
                if (edge <= 0f) a = 0f else {
                    val an = atan2(qy, qx)
                    if (v[10] > 0.5f) set(disc) else set(0.055f, 0.055f, 0.065f)
                    val gr = bkSin(rr / groove)
                    val spin = (PI * kk * t).toFloat()
                    val wedge = max(0f, cos(2f * (an + 0.7f - spin))).pow(10)
                    val wedge2 = max(0f, cos(2f * (an - 0.2f - spin))).pow(40)
                    val band = if (rq > lab * 1.12f && rq < 0.58f) 1f else 0f
                    add((0.06f * gr + wedge * (0.22f + 0.14f * gr) * v[9] + wedge2 * 0.2f * v[9]) * band + wedge * 0.06f * v[9])
                    add(cl(1.5f - abs(rq - 0.605f) * s) * 0.18f)
                    if (rq < lab) {
                        val ang = an - TAU * kk * t
                        val sc = rr / (lab * s) * 0.5f * s
                        tap(v[1] + cos(ang) * sc, v[2] + sin(ang) * sc)
                        set(ring)
                        mul(0.8f + 0.2f * cos(2f * ang))
                        mixTo(tr, tg, tb, ta)
                    }
                    mixTo(ring, cl((lab * s * 0.07f - abs(rr - lab * s)) + 0.5f))
                    if (rr < max(1.5f, s * 0.02f)) set(0.85f, 0.85f, 0.88f)
                    a = edge
                }
            }
        },
        colors = listOf(col("color", "Label", 0xFFE0463C), col("disc", "Vinyl", 0xFF1E4FC2)), clip = false,
    )

    fx(
        EffectType.LEGO_PLASTIC, "Lego plastic", M,
        "Shiny hard ABS with crisp small highlights.",
        listOf(amount(def = 1f), n("steps", "Color steps", 2, 8, 3, TrackHint.PLAIN), f("gloss", "Gloss", 0f, 1f, 0.8f), n("studs", "Studs across", 0, 10, 0, TrackHint.PLAIN), ang(label = "Glint angle", def = 0f), speed("Glints / loop", 0, 4, 1)),
        pass {
            val v = bkLegoV(); val s = v[0]; val st = v[7] - 1f; val gl = v[8]; val kk = sp; val studs = v[9]; val gca = cos(v[10]); val gsa = sin(v[10])
            bkShell(v) {
                val l = lumIn()
                set(l + (cr - l) * 1.6f, l + (cg - l) * 1.6f, l + (cb - l) * 1.6f)
                r = floor(cl(r) * st + 0.5f) / st; g = floor(cl(g) * st + 0.5f) / st; b = floor(cl(b) * st + 0.5f) / st
                mul(0.88f)
                add(0.04f)
                mul(0.62f + 0.55f * dif())
                add(spec(60f) * gl)
                if (studs > 0f) {
                    val sx = fr(qx * studs) - 0.5f; val sy = fr(qy * studs) - 0.5f
                    val sr = sqrt(sx * sx + sy * sy)
                    val lit = sx + sy
                    if (sr < 0.3f) add(0.05f) else add(-cl(1f - (sr - 0.3f) * 8f) * cl(lit * 2f) * 0.35f)
                    add(-cl(1f - abs(sr - 0.3f) * 18f) * lit * 0.6f)
                }
                // the mould seam just inside the edge
                add(-0.18f * cl(1.5f - abs(d - v[3] * 1.1f)) + 0.1f * cl(1.5f - abs(d - v[3] * 1.1f - 2f)))
                // two small window reflections that slide a little
                val sh = 0.05f * bkSin(kk * t)
                val ux = qx + 0.17f - sh; val uy = qy + 0.2f
                val sl = ux + uy * 0.35f
                val w1 = cl((0.065f - abs(sl)) * s) * cl((0.035f - abs(uy)) * s)
                val w2 = cl((0.018f - abs(sl - 0.11f)) * s) * cl((0.035f - abs(uy)) * s)
                add((w1 + w2) * gl * 0.95f)
                val g2 = fr(((qx * gca + qy * gsa) + (qy * gca - qx * gsa)) * 0.6f - kk * t) - 0.5f
                if (kk != 0) add(max(0f, 1f - abs(g2) * 14f) * 0.25f * gl)
            }
        },
    )

    fx(
        EffectType.FROSTED_ACRYLIC, "Frosted acrylic", M,
        "Translucent colored plastic with a blur inside.",
        listOf(amount(def = 1f), f("blur", "Blur", 0f, 1f, 0.55f, TrackHint.SOFTNESS), f("tint", "Tint", 0f, 1f, 0.55f), f("edge", "Bright edge", 0f, 1f, 0.85f), ang(label = "Sheen angle", def = 0f), speed("Sheens / loop", 0, 4, 1)),
        pass {
            val v = bkAcrylicV(); val s = v[0]; val br = v[7]; val kk = sp; val gca = cos(v[10]); val gsa = sin(v[10])
            val tint = bkRgb(col("color"))
            val grain = max(1.5f, s * 0.01f)
            bkShell(v) {
                var sr = 0f; var sg = 0f; var sb = 0f; var sa = 0f
                for (j in 0 until 16) {
                    val an = j * 2.399963f
                    val rr = br * sqrt((j + 0.5f) / 16f)
                    tap(px + cos(an) * rr, py + sin(an) * rr)
                    sr += tr * ta; sg += tg * ta; sb += tb * ta; sa += ta
                }
                sa = max(sa, 0.001f)
                set(sr / sa, sg / sa, sb / sa)
                val l = lum()
                mixTo(tint[0] * (0.45f + l * 0.75f), tint[1] * (0.45f + l * 0.75f), tint[2] * (0.45f + l * 0.75f), v[8])
                add((noise((px - v[1]) / grain, (py - v[2]) / grain, 4) - 0.5f) * 0.12f + 0.05f)
                // the cut edge carries the light
                val rim = cl((v[3] * 0.55f - d) / max(1f, v[3] * 0.25f))
                mixTo(tint[0] * 0.3f + 0.75f, tint[1] * 0.3f + 0.75f, tint[2] * 0.3f + 0.75f, rim * v[9])
                val g2 = fr(((qx * gca + qy * gsa) * 0.8f + (qy * gca - qx * gsa)) * 0.55f - kk * t) - 0.5f
                add(max(0f, 1f - abs(g2) * 7f) * 0.2f)
                a = ca * (0.82f + 0.18f * rim)
            }
        },
        colors = listOf(col("color", "Plastic", 0xFF35C8E8)),
    )

    fx(
        EffectType.STAINED_LEAD, "Stained glass lead", M,
        "Colored glass panes separated by dark lead lines.",
        listOf(amount(def = 1f), size("Pane size", 0.35f), f("width", "Lead width", 0f, 1f, 0.5f, TrackHint.WIDTH), f("jewel", "Glass colors", 0f, 1f, 0.32f, TrackHint.SATURATION), f("wavy", "Wavy glass", 0f, 2.5f, 1f, format = "×%.2f"), speed("Shimmers / loop", 0, 4, 1), seed()),
        pass {
            val v = bkLeadV(); val cell = v[7]; val lw = v[8]; val kk = sp
            val lead = bkRgb(col("color"))
            val o = FloatArray(5)
            bkShell(v) {
                val x = (px - v[1]) / cell; val y = (py - v[2]) / cell
                bkVor(x, y, 2, o)
                val edge = bkEdge(x, y, 2) * cell
                tap(v[1] + o[3] * cell, v[2] + o[4] * cell)
                if (ta < 0.4f) { tr = cr; tg = cg; tb = cb }
                val l = 0.299f * tr + 0.587f * tg + 0.114f * tb
                val ix = floor(o[3]).toInt(); val iy = floor(o[4]).toInt()
                val hue = hash(ix, iy, 7)
                set(l + (tr - l) * 1.8f, l + (tg - l) * 1.8f, l + (tb - l) * 1.8f)
                // jewel tint per pane
                val jr = 0.5f + 0.5f * cos(TAU * hue); val jg = 0.5f + 0.5f * cos(TAU * (hue + 0.33f)); val jb = 0.5f + 0.5f * cos(TAU * (hue + 0.67f))
                mixTo(jr, jg, jb, v[9])
                val wavy = noise(x * 4f + noise(x * 2f, y * 2f, 3) * 3f, y * 4f, 5)
                val glow = 0.85f + 0.4f * wavy * v[10] + 0.14f * bkSin(kk * t + hue + (x + y) * 0.2f)
                mul(glow)
                add(cl(1f - ((x - o[3] + 0.18f) * (x - o[3] + 0.18f) + (y - o[4] + 0.18f) * (y - o[4] + 0.18f)) * 9f) * 0.22f)
                val joint = cl((lw * 2.2f - (o[2] - o[0]) * cell * 0.8f) * 0.7f)
                val line = max(cl(lw - edge + 0.5f), max(cl(lw * 1.4f - d + 0.5f), joint))
                if (line > 0f) {
                    val ed = min(edge, max(0f, d - lw * 0.4f))
                    val round = cl(1f - ed / lw)
                    val sheen = 0.55f + 0.55f * round + 0.25f * noise(x * 9f, y * 9f, 8) + joint * 0.25f
                    mixTo(lead[0] * sheen, lead[1] * sheen, lead[2] * sheen, line)
                }
            }
        },
        colors = listOf(col("color", "Lead", 0xFF3A3C42)),
    )

    fx(
        EffectType.LAVA_GLASS, "Lava glass", M,
        "Glass with slow glowing swirls inside.",
        listOf(amount(def = 1f), size("Swirl size", 0.5f), f("vein", "Vein width", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("pool", "Glow pools", 0f, 1f, 0.5f), speed("Churns / loop", 0, 4, 1), seed()),
        pass {
            val v = bkLavaV(); val fq = v[7]; val kk = sp
            val hot = bkRgb(col("color")); val core = bkRgb(col("core"))
            bkShell(v) {
                val x = (qx - nx * 0.08f) * fq; val y = (qy - ny * 0.08f) * fq
                val wx = bkLoop(x, y, 1) - 0.5f
                val wy = bkLoop(x, y, 9) - 0.5f
                val f0 = noise(x + wx * 3.2f, y + wy * 3.2f, 4)
                val vein = cl(1f - abs(f0 - 0.5f) * v[8])
                val pool = cl((noise(x * 0.8f + wy * 2f, y * 0.8f - wx * 2f, 6) - v[9]) * 3f)
                val l = lumIn()
                set(0.09f + cr * 0.22f + l * 0.05f, 0.02f + cg * 0.12f, 0.04f + cb * 0.15f)
                mixTo(hot[0] * 0.7f, hot[1] * 0.7f, hot[2] * 0.7f, pool * 0.65f)
                mixTo(hot, vein * 0.95f)
                mixTo(core, cl(vein * vein * vein * (0.35f + pool)))
                val rim = (1f - k).pow(2)
                mul(1f - rim * 0.4f)
                add(spec(40f) * 0.85f + cl(1f - abs(k - 0.25f) * 8f) * max(0f, -ny * 0.7f - nx * 0.5f) * 0.45f)
                r += hot[0] * rim * max(0f, ny) * 0.6f; g += hot[1] * rim * max(0f, ny) * 0.6f; b += hot[2] * rim * max(0f, ny) * 0.6f
            }
        },
        colors = listOf(col("color", "Glow", 0xFFFF5A14), col("core", "Core", 0xFFFFE266)),
    )

    fx(
        EffectType.BLOWN_GLASS, "Blown glass", M,
        "Thin curved glass with swirled color and bright rim.",
        listOf(amount(def = 1f), f("twist", "Twist", 0f, 1f, 0.55f, TrackHint.ANGLE), n("bands", "Swirl bands", 1, 8, 3, TrackHint.PLAIN), f("thread", "White threads", 0f, 1f, 0.55f), f("body", "Thickness", 0f, 1f, 0.36f), speed("Turns / loop", 0, 4, 1)),
        pass {
            val v = bkBlownV(); val tw = v[7]; val kk = sp
            val c1 = bkRgb(col("color")); val c2 = bkRgb(col("color2"))
            bkShell(v) {
                val rq = sqrt(qx * qx + qy * qy)
                val an = atan2(qy, qx) / TAU
                val s1 = bkSin(an * v[8] + rq * (1f + tw * 5f) - kk * t + 0.15f * bkSin(rq * 2f + an * 2f))
                val s2 = bkSin(an * 5f - rq * (2f + tw * 3f) + kk * t)
                val band = cl(0.5f + s1 * 1.6f)
                val rim = (1f - k).pow(2)
                set(c1)
                mixTo(c2, band)
                val thread = cl((s2 - 0.75f) * 5f)
                mixTo(1f, 1f, 1f, thread * v[9])
                val l = lumIn()
                mul(0.7f + l * 0.5f)
                mixTo(cr, cg, cb, 0.25f)
                mixTo(1f, 1f, 1f, rim * 0.75f)
                val cres = cl(1f - abs(k - 0.45f) * 6f) * cl((-nx * 0.6f - ny * 0.8f - 0.25f) * 3f)
                val low = cl(1f - abs(k - 0.25f) * 8f) * cl((nx * 0.6f + ny * 0.8f - 0.45f) * 3f)
                add(cres * 0.9f + low * 0.55f + spec(80f))
                a = ca * cl(v[10] + rim * 0.6f + band * 0.14f + thread * 0.3f + cres + low)
            }
        },
        colors = listOf(col("color", "Glass", 0xFF1FB6C9), col("color2", "Swirl", 0xFFE83E9C)),
    )

    fx(
        EffectType.SEA_GLASS, "Sea glass", M,
        "Frosted, softly colored tumbled glass.",
        listOf(amount(def = 1f), f("frost", "Frost", 0f, 1f, 0.6f, TrackHint.NOISE), f("keep", "Picture colors", 0f, 1f, 0.18f, TrackHint.SATURATION), f("caustic", "Water light", 0f, 4f, 1f, format = "×%.2f"), speed("Ripples / loop", 0, 4, 1), seed()),
        pass {
            val v = bkSeaV(); val fr0 = v[7]; val cell = v[8]; val kk = sp
            val tint = bkRgb(col("color"))
            bkShell(v) {
                val x = (px - v[1]) / cell; val y = (py - v[2]) / cell
                tap(px + (noise(x, y, 1) - 0.5f) * cell * 2.4f * fr0, py + (noise(x, y, 2) - 0.5f) * cell * 2.4f * fr0)
                if (ta < 0.5f) { tr = cr; tg = cg; tb = cb }
                val l = 0.299f * tr + 0.587f * tg + 0.114f * tb
                set(tint[0] * (0.5f + 0.65f * l), tint[1] * (0.5f + 0.65f * l), tint[2] * (0.5f + 0.65f * l))
                mixTo(tr, tg, tb, v[9])
                mixTo(0.92f, 0.96f, 0.95f, 0.16f + fr0 * 0.14f)
                val speck = noise(x * 2.1f, y * 2.1f, 3)
                add((speck - 0.5f) * 0.3f * fr0)
                add(cl((noise(x * 0.9f, y * 0.9f, 4) - 0.74f) * 6f) * 0.22f * fr0)
                // water light wandering through it
                val c0 = bkSin(qx * 2.2f + 0.3f * bkSin(qy * 1.7f + kk * t) + kk * t)
                val c1 = bkSin(qy * 2.6f + 0.3f * bkSin(qx * 1.9f - kk * t))
                add(max(0f, 1f - abs(c0 + c1) * 1.8f) * 0.13f * v[10])
                mul(0.82f + 0.26f * dif())
                add((1f - k).pow(2) * 0.16f)
                a = ca * (0.85f + 0.1f * (1f - k))
            }
        },
        colors = listOf(col("color", "Glass", 0xFF5FD3B2)),
    )

    fx(
        EffectType.JELLY_CUBE, "Jelly cube", M,
        "Wobbling translucent gel with inner glow.",
        listOf(amount(def = 1f), size("Cube size", 0.4f), f("wobble", "Wobble", 0f, 1f, 0.6f, TrackHint.WIDTH), f("depth", "Depth", 0f, 0.8f, 0.34f), f("round", "Round corners", 0.05f, 1f, 0.28f), f("glow", "Glow", 0f, 3f, 1f, format = "×%.2f"), speed("Wobbles / loop", 0, 4, 2)),
        pass {
            val v = bkJellyV(); val s = v[0]; val hs = v[7]; val wb = v[8]; val kk = sp
            val tint = bkRgb(col("color"))
            val dep = hs * v[9]
            bkShell(v, dist = false, all = true) {
                val bob = bkSin(kk * t)
                // the cube stands on its base and shears and squashes
                val up = cl((hs - qy) / (2f * hs))
                val x = qx + dep * 0.5f - wb * up * bkSin(kk * t + 0.25f) * 1.6f
                val y0 = qy - dep * 0.5f
                val y = (y0 - hs) / (1f + wb * bob * 1.2f) + hs
                val x1 = x / (1f - wb * bob * 0.7f)
                val rc = hs * v[10]
                fun box(bx: Float, by: Float): Float {
                    val ax = abs(bx) - (hs - rc); val ay = abs(by) - (hs - rc)
                    val ox = max(ax, 0f); val oy = max(ay, 0f)
                    return sqrt(ox * ox + oy * oy) + min(max(ax, ay), 0f) - rc
                }
                val front = box(x1, y)
                var side = 9f
                var at0 = 1f
                for (j in 1..6) {
                    val f = j / 6f
                    val dd = box(x1 - dep * f, y + dep * f)
                    if (dd < side) { side = dd; if (dd < 0f && at0 == 1f) at0 = f }
                }
                val inF = cl(0.5f - front * s)
                val inS = cl(0.5f - min(side, front) * s)
                if (inS <= 0f) a = 0f else {
                    tap(px - qx * s + x1 * 0.6f * s / hs, py - qy * s + y * 0.6f * s / hs)
                    val glow = cl(1f - (x1 * x1 + y * y) / (hs * hs * 1.3f)) * (0.75f + 0.25f * bkSin(kk * t + 0.5f)) * v[11]
                    set(tint)
                    var al = 0.72f
                    if (inF > 0f) {
                        mixTo(tr, tg, tb, ta * inF * 0.78f)
                        r += tint[0] * glow * 0.3f + glow * 0.12f; g += tint[1] * glow * 0.3f + glow * 0.12f; b += tint[2] * glow * 0.3f + glow * 0.12f
                        al = 0.72f + ta * 0.2f
                        add(cl(1f - abs(front + hs * 0.14f) / (hs * 0.07f)) * cl((-x1 - y) / hs) * 0.55f)
                        add(cl(1f + front * s / max(1.5f, s * 0.018f)) * 0.4f)
                    }
                    if (inF < 1f) {
                        val top = y < -hs + dep * 0.2f && x1 - dep * 0.5f < hs
                        val shade = if (top) 1.25f else 0.68f
                        val mxv = 1f - inF
                        r += (tint[0] * shade + (if (top) 0.12f else 0f) - r) * mxv
                        g += (tint[1] * shade + (if (top) 0.12f else 0f) - g) * mxv
                        b += (tint[2] * shade + (if (top) 0.12f else 0f) - b) * mxv
                        add(cl(1f + side * s / max(1.5f, s * 0.018f)) * 0.3f)
                        add((1f - at0) * 0.06f)
                    }
                    a = al * inS
                }
            }
        },
        colors = listOf(col("color", "Jelly", 0xFF7CE04A)), clip = false,
    )

    fx(
        EffectType.GELATIN_WOBBLE, "Gelatin wobble", M,
        "Gel surface that jiggles with a bright top.",
        listOf(amount(def = 0.8f), f("gloss", "Shine", 0f, 1f, 0.7f), f("waves", "Ripples", 0f, 5f, 1.3f, format = "%.1f"), f("squash", "Squash", 0f, 3f, 1f, format = "×%.2f"), speed("Jiggles / loop", 0, 6, 2)),
        warp {
            if (amt <= 0f) return@warp null
            val gl = p("gloss"); val kk = sp; val waves = p("waves"); val sqk = p("squash")
            val bx = bounds.centerX(); val bot = bounds.bottom
            val bw = max(4f, bounds.width()); val bh = max(4f, bounds.height())
            val sway = if (kk == 0) 0.55f else sin(TAU * kk * t)
            val squash = if (kk == 0) 0.4f else sin(TAU * kk * t + 1.7f)
            val shear = sway * amt * bw * 0.14f
            val sy = 1f + squash * amt * 0.12f * sqk
            val sx = 1f - squash * amt * 0.08f * sqk
            WarpFn { x, y, o ->
                val up = max(0f, (bot - y) / bh)
                val jig = sin(TAU * (up * waves - kk * t)) * amt * bw * 0.025f * up
                val qx = (x - bx - shear * up * up - jig) / sx + bx
                val qy = bot - (bot - y) / sy
                o[0] = qx; o[1] = qy
                val hx = (qx - bx) / bw
                val hy = (qy - bot) / bh + 1f
                // a wet band across the top and a small glint under it
                val arc = hy - 0.17f - hx * hx * 0.55f
                var light = cl(1f - abs(arc) / 0.065f) * cl((0.34f - abs(hx)) * 6f) * 0.75f
                val gx = (hx + 0.22f) / 0.06f; val gy = (hy - 0.33f) / 0.045f
                light += cl(1.6f - (gx * gx + gy * gy)) * 0.7f
                light += cl(1f - hy * 2.2f) * 0.22f
                light -= cl((hy - 0.72f) * 2.5f) * 0.18f
                o[3] = light * gl * amt
            }
        },
        clip = false,
    )

    fx(
        EffectType.WATER_DROPLET_SKIN, "Water droplet skin", M,
        "Beads of water refracting the image beneath.",
        listOf(amount(def = 1f), size("Drop size", 0.75f), f("density", "Density", 0f, 1f, 0.65f, TrackHint.NOISE), f("refract", "Refraction", 0f, 1.6f, 1f, format = "×%.2f"), f("trickle", "Trickle", 0f, 3f, 1f, format = "×%.2f"), f("shadow", "Shadow", 0f, 1f, 0.3f), speed("Trickles / loop", 0, 3, 1), seed()),
        pass {
            val v = bkDropV(); val cell = v[7]; val den = v[8]; val kk = sp
            bkShell(v) {
                mul(0.94f)
                var best = 9f
                var shadow = 0f
                var dx = 0f
                var dy = 0f
                var rad0 = 1f
                for (layer in 0..1) {
                    val cs = cell * (if (layer == 0) 1f else 0.45f)
                    val gx = (px - v[1]) / cs; val gy = (py - v[2]) / cs
                    val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
                    for (j in -1..1) for (i in -1..1) {
                        val ax = ix + i; val ay = iy + j
                        if (hash(ax, ay, layer * 5) > den) continue
                        val rr = 0.2f + 0.2f * hash(ax, ay, layer * 5 + 1)
                        val ox = gx - (ax + 0.2f + 0.6f * hash(ax, ay, layer * 5 + 2))
                        var oy = gy - (ay + 0.2f + 0.6f * hash(ax, ay, layer * 5 + 3))
                        // some drops breathe as if about to run
                        if (hash(ax, ay, layer * 5 + 4) < 0.35f) oy -= 0.1f * v[10] * bkSin(kk * t + hash(ax, ay, 21))
                        val e = sqrt(ox * ox + oy * oy * 0.85f) / rr
                        if (e < 1f && e < best) { best = e; dx = ox * cs; dy = oy * cs; rad0 = rr * cs }
                        val sx = ox - rr * 0.25f; val sy = oy - rr * 0.35f
                        val se = sqrt(sx * sx + sy * sy * 0.85f) / rr
                        shadow = max(shadow, cl((1.15f - se) * 3f))
                    }
                }
                if (best < 1f) {
                    val pull = 0.55f * (1f - best * best) * v[9] + 0.1f
                    tap(px - dx * pull, py - dy * pull)
                    if (ta > 0.3f) set(tr, tg, tb) else set(cr, cg, cb)
                    mul(1.04f)
                    val ex = dx / rad0; val ey = dy / rad0
                    add(-cl((best - 0.6f) * 2.5f) * cl(0.6f - ey) * 0.4f)
                    add(cl((ey - 0.15f) * 1.6f) * cl(1f - abs(best - 0.65f) * 3f) * 0.4f)
                    val hx = ex + 0.36f; val hy = ey + 0.4f
                    add(cl((0.3f - sqrt(hx * hx + hy * hy)) * 7f) * 0.95f)
                } else mul(1f - shadow * v[11])
                add((1f - k) * 0.08f)
            }
        },
    )
}
