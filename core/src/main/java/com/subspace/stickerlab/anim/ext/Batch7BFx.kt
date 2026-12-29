package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

internal fun Gx.bkOilV() = bkV(0.1f, p("dark"), 1.5f + (1f - p("size")) * 3.5f, p("bands"), 1f - p("cover"), p("hue") / 360f)
internal fun Gx.bkMilkV() = bkV(0.16f, 1f + p("folds") * 3f, p("show"), bkAng("angle"), p("shade"))
internal fun Gx.bkChocV() = bkV(0.14f, p("gloss"), p("show"), bkAng("angle"), p("bands"), i("bar").toFloat())
internal fun Gx.bkCaramelV() = bkV(0.1f, p("cover"), p("drips"), max(4f, elem * 0.11f * p("width")), p("shine"), i("from").toFloat())
internal fun Gx.bkWaxV() = bkV(0.18f, p("glow"), max(1f, elem * 0.035f), p("drips"), i("ridges").toFloat(), p("high"))
internal fun Gx.bkIceV() = bkV(0.14f, max(9f, (0.1f + p("size") * 0.3f) * elem), p("bubbles"), p("width"), p("refract"), 1f - p("cracks"))
internal fun Gx.bkSnowV() = bkV(0.06f, max(3f, (0.04f + p("depth") * 0.18f) * elem), max(1.6f, elem * 0.014f * p("grain")), bkAng("wind"), 0.32f + (0.5f - p("cover")) * 1.5f, p("twinkle"))
internal fun Gx.bkCottonV() = bkV(0.14f, max(1.5f, (0.02f + p("fluff") * 0.08f) * elem), p("fiber"), p("show"), p("patch"))
internal fun Gx.bkCardV() = bkV(0.06f, max(4f, (0.035f + p("size") * 0.08f) * elem), p("torn"), bkAng("turn"), p("edge"))
internal fun Gx.bkBrickV() = bkV(0.06f, max(6f, (0.08f + p("size") * 0.14f) * elem), p("tint"), bkAng("turn"), i("bond").toFloat(), p("gap"))
internal fun Gx.bkTileV() = bkV(0.06f, max(7f, (0.11f + p("size") * 0.2f) * elem), p("checker"), bkAng("turn"), p("gap"), i("layout").toFloat())
internal fun Gx.bkRoadV() = bkV(0.06f, max(2f, (0.012f + p("size") * 0.035f) * elem), p("image"), bkAng("turn"), i("lanes").toFloat(), p("wear"))

private fun Gx.bkAng(key: String) = Math.toRadians(p(key).toDouble()).toFloat()

internal fun GenReg.batch7BFx() {
    val M = EffectGroup.MATERIAL

    fx(
        EffectType.OIL_SLICK, "Oil slick", M,
        "Rainbow swirls on dark water.",
        listOf(amount(def = 1f), f("dark", "Darkness", 0f, 1f, 0.7f), size("Swirl size", 0.5f), f("cover", "Coverage", 0f, 1f, 0.7f), f("bands", "Color bands", 0.5f, 8f, 3.2f, format = "%.1f"), ang("hue", "Hue", 0f), speed("Drifts / loop", 0, 4, 1), seed()),
        pass {
            val v = bkOilV(); val dk = v[7]; val fq = v[8]
            bkShell(v) {
                val x = qx * fq; val y = qy * fq
                val wx = bkLoop(x, y, 1) - 0.5f
                val wy = bkLoop(x, y, 9) - 0.5f
                val f0 = noise(x + wx * 2.6f, y + wy * 2.6f, 4)
                val f1 = noise(x * 1.7f - wy * 2f, y * 1.7f + wx * 2f, 6)
                val l = lumIn()
                set(0.015f + l * 0.12f, 0.03f + l * 0.16f, 0.07f + l * 0.24f)
                mixTo(cr, cg, cb, 1f - dk)
                val phase = f0 * v[9] + f1 * 0.8f + v[11]
                val ir = 0.5f + 0.5f * cos(TAU * phase); val ig = 0.5f + 0.5f * cos(TAU * (phase + 0.67f)); val ib = 0.5f + 0.5f * cos(TAU * (phase + 0.33f))
                val where0 = cl((noise(x * 0.9f + wx, y * 0.9f + wy, 11) - v[10]) * 2.6f)
                mixTo(ir, ig, ib, where0 * 0.85f)
                // water glints
                add(cl(1f - abs(f1 - 0.5f) * 14f) * 0.16f)
                add(spec(30f) * 0.5f + (1f - k).pow(2) * 0.1f)
            }
        },
    )

    fx(
        EffectType.MILK_POUR, "Milk pour", M,
        "Creamy flow with soft lighting and folds.",
        listOf(amount(def = 1f), f("folds", "Folds", 0f, 1f, 0.5f, TrackHint.NOISE), f("show", "Picture through", 0f, 1f, 0.3f), ang(label = "Flow angle", def = 0f), f("shade", "Fold depth", 0f, 3f, 1f, format = "×%.2f"), speed("Flow / loop", 0, 4, 1), seed()),
        pass {
            val v = bkMilkV(); val fq = v[7]; val show = v[8]; val kk = sp; val fca = cos(v[9]); val fsa = kotlin.math.sin(v[9]); val deep = v[10]
            val milk = bkRgb(col("color"))
            bkShell(v) {
                val qx = this.qx * fca + this.qy * fsa; val qy = this.qy * fca - this.qx * fsa
                val wr = noise(qx * 3f, qy * 1.6f, 1) * 2.2f
                val wr2 = noise(qx * 2f, qy * 2.5f, 5) * 2f
                // the fold field and its slope
                val ph1 = TAU * (qx * fq * 0.9f + wr + 0.3f * bkSin(qy * 1.3f - kk * t))
                val ph2 = TAU * (qy * fq * 0.55f - qx * 0.7f + wr2 - kk * t)
                val s1 = kotlin.math.sin(ph1); val s2 = kotlin.math.sin(ph2)
                val h0 = s1 * 0.65f + s2 * 0.35f
                val slope = cos(ph1) * 0.65f - cos(ph2) * 0.25f
                val light = 0.86f + slope * 0.15f * deep + h0 * 0.05f * deep
                set(milk[0] * light, milk[1] * light, milk[2] * (light + (1f - light) * 0.25f))
                val crease = cl((-h0 - 0.45f) * 2f)
                mixTo(milk[0] * 0.72f, milk[1] * 0.64f, milk[2] * 0.6f, crease * 0.55f * deep)
                add(cl((h0 - 0.55f) * 2.5f) * cl(slope + 0.5f) * 0.16f)
                r *= 1f - show * (1f - cr); g *= 1f - show * (1f - cg); b *= 1f - show * (1f - cb)
                mul(0.84f + 0.22f * dif())
                add(spec(24f) * 0.2f)
            }
        },
        colors = listOf(col("color", "Milk", 0xFFFFF6E6)),
    )

    fx(
        EffectType.CHOCOLATE_MELT, "Chocolate melt", M,
        "Dark glossy chocolate with slowly sliding highlights.",
        listOf(amount(def = 1f), f("gloss", "Gloss", 0f, 1f, 0.75f), f("show", "Picture relief", 0f, 1f, 0.5f), n("bar", "Bar pieces across", 0, 8, 0, TrackHint.PLAIN),
            ang(label = "Slide angle", def = 0f), f("bands", "Highlight count", 0.5f, 4f, 1f, format = "×%.2f"), speed("Slides / loop", 0, 4, 1), seed()),
        pass {
            val v = bkChocV(); val gl = v[7]; val show = v[8]; val kk = sp; val fca = cos(v[9]); val fsa = kotlin.math.sin(v[9]); val bar = v[11]
            val choc = bkRgb(col("color"))
            bkShell(v) {
                val wr = noise(qx * 3f, qy * 3f, 1) - 0.5f
                val wr2 = bkLoop(qx * 2.5f, qy * 2.5f, 3) - 0.5f
                val l = lumIn()
                val shade = 0.75f + l * show * 0.85f + wr2 * 0.35f
                set(choc[0] * shade, choc[1] * shade, choc[2] * shade)
                mul(0.6f + 0.6f * dif())
                if (bar > 0f) {
                    val bx = fr(qx * bar) - 0.5f; val by = fr(qy * bar) - 0.5f
                    val e = 0.5f - max(abs(bx), abs(by))
                    val bev = cl(1f - e * 6f)
                    mul(1f - 0.35f * bev - 0.4f * cl(1f - e * 22f))
                    val lit = bev * (if (abs(bx) > abs(by)) -bx else -by) * gl * 0.35f
                    r += lit; g += lit * 0.8f; b += lit * 0.65f
                }
                val p1 = fr((qy * fca - qx * fsa) * 1.25f * v[10] + (qx * fca + qy * fsa) * 0.25f * v[10] + wr * 0.9f - kk * t) - 0.5f
                val band = max(0f, 1f - abs(p1) * 7f)
                val thin = max(0f, 1f - abs(p1 - 0.14f) * 24f)
                val across = cl(noise(qx * 4f + wr2 * 2f, qy * 2f, 7) * 2.2f - 0.6f)
                val hi = (band * band * 0.45f + thin * 0.55f) * across * gl
                r += hi * 0.95f; g += hi * 0.72f; b += hi * 0.55f
                val s0 = spec(28f) * gl * 0.7f
                r += s0; g += s0 * 0.85f; b += s0 * 0.72f
            }
        },
        colors = listOf(col("color", "Chocolate", 0xFF5C2E17)),
    )

    fx(
        EffectType.CARAMEL_DRIP, "Caramel drip", M,
        "Amber sauce running over the shape.",
        listOf(amount(def = 1f), f("cover", "Coverage", 0f, 1f, 0.4f), f("drips", "Drips", 0f, 1f, 0.6f, TrackHint.WIDTH), f("width", "Drip width", 0.5f, 3f, 1f, TrackHint.WIDTH, "×%.2f"),
            ch("from", "Runs from", 0, "Top", "Bottom", "Left", "Right"), f("shine", "Shine", 0f, 2f, 1f, format = "×%.2f"), speed("Runs / loop", 0, 4, 1), seed()),
        pass {
            val v = bkCaramelV(); val s = v[0]; val cover = v[7]; val dr = v[8]; val cw = v[9]; val kk = sp; val from = v[11].toInt(); val gloss = v[10]
            val amber = bkRgb(col("color"))
            bkShell(v) {
                // signed distance (pixels) to the sauce: the poured cap and a tongue per column
                val ex = px - v[1]; val ey = py - v[2]; val x = if (from < 2) ex else ey; val y = when (from) { 1 -> -ey; 2 -> ex; 3 -> -ex; else -> ey }
                val base = (-0.5f + cover * 0.7f) * s + (noise(x / cw * 0.8f, 0.5f, 3) - 0.5f) * s * 0.08f
                var sd = y - base
                val i0 = floor(x / cw).toInt()
                for (j in -1..1) {
                    val c = i0 + j
                    val len = s * dr * (0.08f + 0.4f * hash(c, 0, 1)) * (0.8f + 0.2f * bkSin(kk * t + hash(c, 0, 2)))
                    val cx0 = (c + 0.25f + 0.5f * hash(c, 0, 4)) * cw
                    val rr = cw * (0.2f + 0.14f * hash(c, 0, 5))
                    val ty = max(base - rr, min(base + len, y))
                    val dd = sqrt((x - cx0) * (x - cx0) + (y - ty) * (y - ty)) - rr * (1f + 0.25f * cl((ty - base) / max(1f, len) * 3f - 2f))
                    val kb = cl(0.5f + 0.5f * (sd - dd) / (cw * 0.3f))
                    sd = sd + (dd - sd) * kb - cw * 0.3f * kb * (1f - kb)
                }
                val inside = cl(0.5f - sd)
                val lip = max(2f, s * 0.035f)
                if (inside < 1f) {
                    // shadow cast by the sauce
                    mul(1f - cl(1f - sd / lip) * 0.35f)
                }
                if (inside > 0f) {
                    val edge = cl(1f + sd / lip)
                    val flow = noise(x / s * 9f, fr(y / s * 0.8f - kk * t) * 6f, 6) * (1f - fr(y / s * 0.8f - kk * t)) +
                        noise(x / s * 9f, fr(y / s * 0.8f - kk * t) * 6f - 6f, 6) * fr(y / s * 0.8f - kk * t)
                    var rr = amber[0] * (0.82f + 0.35f * flow); var gg = amber[1] * (0.75f + 0.5f * flow); var bb = amber[2] * (0.8f + 0.3f * flow)
                    val thick = 0.78f + edge * 0.17f
                    rr = cr * 0.9f * (1f - thick) + rr * thick; gg = cg * 0.7f * (1f - thick) + gg * thick; bb = cb * 0.4f * (1f - thick) + bb * thick
                    val dark = cl((edge - 0.65f) * 3f)
                    rr *= 1f - dark * 0.35f; gg *= 1f - dark * 0.5f; bb *= 1f - dark * 0.55f
                    val shine = cl(1f - abs(edge - 0.45f) * 5f) * cl(noise(x / cw * 2f, y / cw * 1.2f, 8) * 3f - 1f) * gloss
                    val sp0 = spec(20f) * 0.45f * gloss
                    rr += shine * 0.6f + sp0; gg += shine * 0.52f + sp0 * 0.85f; bb += shine * 0.35f + sp0 * 0.5f
                    mixTo(rr, gg, bb, inside)
                }
            }
        },
        colors = listOf(col("color", "Caramel", 0xFFD97E12)),
    )

    fx(
        EffectType.WAX_CANDLE, "Wax candle", M,
        "Soft translucent wax with a warm inner glow.",
        listOf(amount(def = 1f), f("glow", "Glow", 0f, 1f, 0.7f), f("high", "Glow height", -0.5f, 0.5f, 0.22f), f("drips", "Wax drips", 0f, 2f, 1f, format = "×%.2f"), n("ridges", "Drips across", 3, 20, 9, TrackHint.PLAIN), speed("Flickers / loop", 0, 8, 2), seed()),
        pass {
            val v = bkWaxV(); val s = v[0]; val gl = v[7]; val br = v[8]; val kk = sp
            val wax = bkRgb(col("color")); val warm = bkRgb(col("core"))
            bkShell(v) {
                var sr = 0f; var sg = 0f; var sb = 0f; var sa = 0f
                for (j in 0 until 8) {
                    val an = j * 0.785398f
                    tap(px + cos(an) * br, py + kotlin.math.sin(an) * br)
                    sr += tr * ta; sg += tg * ta; sb += tb * ta; sa += ta
                }
                sa = max(sa, 0.001f)
                set(sr / sa, sg / sa, sb / sa)
                val l = 0.55f + 0.55f * lum()
                mixTo(wax[0] * l, wax[1] * l, wax[2] * l, 0.6f)
                add((noise(qx * 7f, qy * 7f, 2) - 0.5f) * 0.09f)
                mul(0.66f + 0.3f * dif())
                val flick = if (kk == 0) 1f else 0.86f + 0.1f * bkSin(kk * t) + 0.06f * bkSin(kk * 3f * t + 0.4f)
                val dy = qy + v[11]
                val glow = cl(1f - sqrt(qx * qx * 1.6f + dy * dy) * 2f) * gl * flick
                r += warm[0] * glow * 0.8f; g += warm[1] * glow * 0.8f; b += warm[2] * glow * 0.8f
                add(glow * glow * 0.35f)
                // light seeping through the thin edges
                val rim = (1f - k).pow(2) * gl * flick * cl(0.8f - qy)
                r += warm[0] * rim * 0.45f; g += warm[1] * rim * 0.45f; b += warm[2] * rim * 0.45f
                // run-down wax: rounded ridges from the top
                val col0 = floor(qx * v[10]).toInt()
                val len = -0.42f + 0.34f * hash(col0, 0, 5)
                val across = 1f - abs(fr(qx * v[10]) - 0.5f) * 2.4f
                val bead = cl((across - cl((qy - len + 0.07f) * 14f)) * 3f) * cl((len - qy) * s * 0.5f + 1f)
                mixTo(wax[0], wax[1] * 0.96f, wax[2] * 0.9f, bead * 0.45f * v[9])
                add(bead * cl(1f - abs(fr(qx * v[10]) - 0.33f) * 9f) * 0.22f * v[9])
                add(spec(14f) * 0.16f)
            }
        },
        colors = listOf(col("color", "Wax", 0xFFF5E3BC), col("core", "Glow", 0xFFFF9A2E)),
    )

    fx(
        EffectType.ICE_CRACKED, "Ice cracked", M,
        "Clear ice with white fracture lines and trapped bubbles.",
        listOf(amount(def = 1f), size("Shard size", 0.45f), f("bubbles", "Bubbles", 0f, 1f, 0.55f, TrackHint.NOISE), f("cracks", "Cracks", 0f, 1f, 0.45f), f("width", "Crack width", 0.4f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), f("refract", "Refraction", 0f, 4f, 1f, format = "×%.2f"), speed("Glints / loop", 0, 4, 1), seed()),
        pass {
            val v = bkIceV(); val s = v[0]; val cell = v[7]; val bub = v[8]; val kk = sp
            val lw = max(0.8f, s * 0.006f * v[9])
            val bc = max(5f, s * 0.1f)
            bkShell(v) {
                val x = (px - v[1]) / cell; val y = (py - v[2]) / cell
                val jx = x + (noise(x * 3f, y * 3f, 1) - 0.5f) * 0.3f
                val jy = y + (noise(x * 3f, y * 3f, 2) - 0.5f) * 0.3f
                val edge = bkEdge(jx, jy, 4) * cell
                tap(px - nx * s * 0.035f * v[10], py - ny * s * 0.035f * v[10])
                if (ta < 0.3f) { tr = cr; tg = cg; tb = cb }
                set(tr * 0.72f + 0.1f, tg * 0.82f + 0.17f, tb * 0.82f + 0.27f)
                add((noise(x * 2f, y * 2f, 3) - 0.5f) * 0.14f)
                val vis = cl(noise(x * 1.3f, y * 1.3f, 5) * 2.4f - v[11])
                val crack = cl(lw - edge + 0.5f) * vis
                add(cl(1f - edge / (lw * 5f)) * vis * 0.18f)
                mixTo(0.96f, 0.99f, 1f, crack * 0.95f)
                // trapped bubbles
                val gx = (px - v[1]) / bc; val gy = (py - v[2]) / bc
                val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
                if (hash(ix, iy, 11) < bub * 0.6f) {
                    val rr = 0.12f + 0.2f * hash(ix, iy, 12)
                    val ox = gx - ix - 0.5f
                    val oy = gy - iy - 0.5f - 0.08f * bkSin(kk * t + hash(ix, iy, 13))
                    val e = sqrt(ox * ox + oy * oy) / rr
                    if (e < 1f) {
                        add(cl((e - 0.45f) * 2f) * 0.55f)
                        val hx = ox / rr + 0.35f; val hy = oy / rr + 0.35f
                        add(cl(1f - (hx * hx + hy * hy) * 7f) * 0.8f)
                    }
                }
                val rim = (1f - k).pow(2)
                mixTo(0.82f, 0.94f, 1f, rim * 0.6f)
                val g2 = fr((qx + qy * 0.6f) * 0.55f - kk * t) - 0.5f
                add(spec(50f) * 0.8f + (if (kk != 0) max(0f, 1f - abs(g2) * 9f) * 0.3f else 0f))
            }
        },
    )

    fx(
        EffectType.SNOW_POWDER, "Snow powder", M,
        "Soft white dusting in the upward-facing parts.",
        listOf(amount(def = 1f), f("depth", "Depth", 0f, 1f, 0.55f, TrackHint.WIDTH), f("cover", "Coverage", 0f, 1f, 0.5f), ang("wind", "Falls from", 0f), f("grain", "Grain size", 0.6f, 4f, 1f, format = "×%.2f"),
            f("twinkle", "Twinkles", 0f, 0.5f, 0.05f), speed("Twinkles / loop", 0, 4, 1), seed()),
        pass {
            val v = bkSnowV(); val dep = v[7]; val grain = v[8]; val kk = sp; val sideX = kotlin.math.sin(v[9]); val upY = cos(v[9])
            bkShell(v) {
                // how much open sky or how dark a ledge lies just above
                var sky = 0f
                var ledge = 0f
                val l0 = lumIn()
                for (j in 1..6) {
                    val f = j / 6f
                    tap(px + dep * f * sideX, py - dep * f * upY)
                    sky = max(sky, (1f - ta) * (1f - (j - 1) / 6f))
                    if (j < 4) ledge = max(ledge, ta * cl((l0 - (0.299f * tr + 0.587f * tg + 0.114f * tb) - 0.18f) * 3f) * (1f - (j - 1) / 4f))
                }
                val gx = (px - v[1]) / grain; val gy = (py - v[2]) / grain
                val n1 = noise(gx, gy, 1)
                val clump = noise(gx * 0.22f, gy * 0.22f, 2)
                mixTo(0.82f, 0.88f, 0.97f, 0.14f)
                var am = max(sky, ledge * 0.8f) * 1.7f + (clump - 0.5f) * 0.5f + (n1 - 0.5f) * 0.6f - v[10]
                am = max(cl(am * 1.8f), cl((noise(gx * 0.8f, gy * 0.8f, 3) - 0.78f) * 7f) * 0.6f)
                val shade = 0.93f + 0.1f * n1
                mixTo(shade * 0.97f, shade * 0.99f, shade * 1.03f, am)
                val ix = floor(gx * 0.5f).toInt(); val iy = floor(gy * 0.5f).toInt()
                if (hash(ix, iy, 5) < v[11] && am > 0.3f) add(max(0f, bkSin(kk * t + hash(ix, iy, 6))).pow(6) * 0.6f)
            }
        },
    )

    fx(
        EffectType.COTTON_CANDY, "Cotton candy", M,
        "Fluffy pastel fibers with a feathery edge.",
        listOf(amount(def = 1f), f("fluff", "Fluff", 0f, 1f, 0.55f, TrackHint.WIDTH), f("fiber", "Fiber size", 0.6f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("show", "Picture colors", 0f, 1f, 0.34f, TrackHint.SATURATION), f("patch", "Color patches", 0.5f, 8f, 3f, format = "%.1f"), speed("Drifts / loop", 0, 4, 1), seed()),
        pass {
            val v = bkCottonV(); val s = v[0]; val fl = v[7]; val kk = sp
            val c1 = bkRgb(col("color")); val c2 = bkRgb(col("color2"))
            val fib = max(2f, s * 0.018f * v[8])
            bkShell(v, dist = false, all = true) {
                val x = px - v[1]; val y = py - v[2]
                val wx = noise(x / (fl * 1.3f), y / (fl * 1.3f), 1) - 0.5f + (noise(x / fib, y / fib, 3) - 0.5f) * 0.7f
                val wy = noise(x / (fl * 1.3f), y / (fl * 1.3f), 2) - 0.5f + (noise(x / fib, y / fib, 4) - 0.5f) * 0.7f
                var sr = 0f; var sg = 0f; var sb = 0f; var sa = 0f
                for (j in 0 until 7) {
                    val an = j * 1.0472f
                    val rr = if (j == 6) 0f else fl * 0.9f
                    tap(px + wx * fl * 1.8f + cos(an) * rr, py + wy * fl * 1.8f + kotlin.math.sin(an) * rr)
                    sr += tr * ta; sg += tg * ta; sb += tb * ta; sa += ta
                }
                val cov = sa / 7f
                if (cov <= 0.01f) a = 0f else {
                    sa = max(sa, 0.001f)
                    val l = 0.299f * sr / sa + 0.587f * sg / sa + 0.114f * sb / sa
                    val sw = bkLoop(qx * v[10], qy * v[10], 5)
                    val mixv = cl((sw - 0.5f) * 3f + 0.5f + (0.55f - l) * 0.8f)
                    set(c1)
                    mixTo(c2, mixv)
                    mixTo(sr / sa, sg / sa, sb / sa, v[9])
                    // spun fibres winding around
                    val wind = noise(qx * 4f, qy * 4f, 6) * 5f
                    val f1 = noise((x * 0.8f + y * 0.6f) / (fib * 6f) + wind, (-x * 0.6f + y * 0.8f) / fib + wind * 2f, 7)
                    add((f1 - 0.5f) * 0.32f)
                    add(cl(1f - abs(f1 - 0.62f) * 12f) * 0.2f)
                    add(-qy * 0.14f + (1f - cov) * 0.22f)
                    a = cl(cov * 1.5f + (f1 - 0.55f) * 1.5f * (1f - cov)) * cl(cov * 4f)
                }
            }
        },
        colors = listOf(col("color", "Pink", 0xFFFF9FCB), col("color2", "Blue", 0xFF9FD4FF)), clip = false,
    )

    fx(
        EffectType.CARDBOARD_CORRUGATED, "Cardboard corrugated", M,
        "Ridged brown board with torn layers showing.",
        listOf(amount(def = 1f), size("Ridge width", 0.4f), f("torn", "Torn away", 0f, 1f, 0.5f, TrackHint.NOISE), ang("turn", "Ridge angle", 0f), f("edge", "Cut edge", 0f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), speed("Light sways / loop", 0, 4, 1), seed()),
        pass {
            val v = bkCardV(); val s = v[0]; val rw = v[7]; val torn = v[8]; val kk = sp; val tca = cos(v[9]); val tsa = kotlin.math.sin(v[9])
            val kraft = bkRgb(col("color"))
            bkShell(v) {
                val ex = px - v[1]; val ey = py - v[2]; val x = ex * tca + ey * tsa; val y = ey * tca - ex * tsa
                val grain = noise(x / s * 90f, y / s * 30f, 1) - 0.5f
                val l = lumIn()
                val shade = 0.55f + 0.55f * l
                set(kraft[0] * shade, kraft[1] * shade, kraft[2] * shade)
                mixTo(cr * kraft[0], cg * kraft[1], cb * kraft[2], 0.35f)
                val sway = 0.22f * bkSin(kk * t)
                add(grain * 0.14f + bkSin(x / rw + sway) * 0.035f)
                // the top liner is torn off in ragged patches
                val f0 = noise(qx * 2.6f, qy * 2.6f, 2) * 0.82f + noise(qx * 11f, qy * 11f, 3) * 0.18f
                val cut = (f0 - (1f - torn * 0.72f)) * s * 0.28f
                if (cut > 0f) {
                    val ph = x / rw + sway * 0.3f
                    val wave = bkSin(ph)
                    val lit = bkSin(ph + 0.25f)
                    val m = 0.62f + 0.3f * wave + 0.2f * lit
                    set(kraft[0] * m, kraft[1] * m, kraft[2] * m)
                    add(grain * 0.1f)
                    add(-cl(1f - cut / (rw * 0.45f)) * 0.22f)
                }
                val fibre = cl(1f - abs(cut + 1f) / max(1.5f, s * 0.016f))
                mixTo(0.93f, 0.82f, 0.62f, fibre * (0.6f + grain * 2f))
                // the cut side of the board shows liner, flute, liner
                val band = rw * 1.1f * v[10]
                if (d < band) {
                    val f = d / band
                    val wv = 0.5f + 0.3f * bkSin((x + y) / (rw * 1.1f))
                    val flute = cl((0.17f - abs(f - wv)) * band * 0.7f)
                    val liner = if (f < 0.18f || f > 0.84f) 1f else 0f
                    val m = max(flute, liner)
                    mixTo(kraft[0] * 0.35f, kraft[1] * 0.3f, kraft[2] * 0.25f, 0.85f)
                    mixTo(kraft[0] * 1.15f, kraft[1] * 1.12f, kraft[2] * 1.05f, m)
                }
                add((dif() - 0.6f) * 0.2f)
            }
        },
        colors = listOf(col("color", "Board", 0xFFC79A62)),
    )

    fx(
        EffectType.BRICK_WALL, "Brick wall", M,
        "Rows of brick and mortar tinted by the image.",
        listOf(amount(def = 1f), size("Brick size", 0.4f), f("tint", "Picture tint", 0f, 1f, 0.7f), ch("bond", "Laid", 0, "Half offset", "Stacked", "Third offset"),
            f("gap", "Mortar width", 0.2f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), ang("turn", "Wall angle", 0f), speed("Light sweeps / loop", 0, 4, 1), seed()),
        pass {
            val v = bkBrickV(); val s = v[0]; val bh = v[7]; val tint = v[8]; val kk = sp; val tca = cos(v[9]); val tsa = kotlin.math.sin(v[9]); val bond = v[10].toInt()
            val brick = bkRgb(col("color")); val mortar = bkRgb(col("mortar"))
            val gap = max(1f, bh * 0.1f * v[11])
            val bw = bh * 2.1f
            bkShell(v) {
                val ex = px - v[1]; val ey = py - v[2]; val x = ex * tca + ey * tsa; val y = ey * tca - ex * tsa
                val row = floor(y / bh).toInt()
                val shift = when (bond) { 1 -> 0f; 2 -> Math.floorMod(row, 3) / 3f; else -> if (row and 1 == 0) 0f else 0.5f }
                val cx0 = floor(x / bw + shift).toInt()
                val fx0 = (x / bw + shift - cx0) * bw
                val fy0 = y - row * bh
                val rough = (noise(x / bh * 6f, y / bh * 6f, 1) - 0.5f) * gap * 1.2f
                val e = min(min(fx0, bw - fx0), min(fy0, bh - fy0)) + rough - gap * 0.6f
                val mx = (cx0 - shift + 0.5f) * bw; val my = (row + 0.5f) * bh; tap(v[1] + (mx * tca - my * tsa), v[2] + (my * tca + mx * tsa))
                if (ta < 0.4f) { tr = cr; tg = cg; tb = cb }
                val jit = 0.8f + 0.4f * hash(cx0, row, 3)
                val pit = noise(x / bh * 9f, y / bh * 9f, 4) - 0.5f
                if (e > 0f) {
                    set(brick[0] * jit, brick[1] * jit, brick[2] * jit)
                    mixTo(tr * (0.55f + 0.45f * jit), tg * (0.55f + 0.45f * jit), tb * (0.55f + 0.45f * jit), tint)
                    mixTo(cr, cg, cb, tint * 0.35f)
                    add(pit * 0.22f)
                    val top = cl(1f - fy0 / (gap * 2f))
                    val bot = cl(1f - (bh - fy0) / (gap * 2f))
                    add(top * 0.2f - bot * 0.22f)
                    add(cl(1f - e / gap) * -0.08f)
                } else {
                    val grit = noise(x / bh * 14f, y / bh * 14f, 5) - 0.5f
                    set(mortar)
                    add(grit * 0.25f)
                    mixTo(cr, cg, cb, 0.18f)
                    if (fy0 < gap * 1.5f) add(-0.1f)
                }
                val g2 = fr((x + y) / s * 0.55f - kk * t) - 0.5f
                if (kk != 0) add(max(0f, 1f - abs(g2) * 3.5f) * 0.14f)
                add((dif() - 0.6f) * 0.22f)
            }
        },
        colors = listOf(col("color", "Brick", 0xFFB0492F), col("mortar", "Mortar", 0xFFD8D0C2)),
    )

    fx(
        EffectType.TILE_FLOOR, "Tile floor", M,
        "Ceramic square tiles with grout lines.",
        listOf(amount(def = 1f), size("Tile size", 0.4f), f("checker", "Checker", 0f, 1f, 0.5f), ch("layout", "Laid", 0, "Grid", "Offset rows"),
            f("gap", "Grout width", 0.2f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), ang("turn", "Tile angle", 0f), speed("Reflections / loop", 0, 4, 1), seed()),
        pass {
            val v = bkTileV(); val s = v[0]; val cell = v[7]; val chk = v[8]; val kk = sp; val tca = cos(v[9]); val tsa = kotlin.math.sin(v[9]); val offset = v[11] > 0.5f
            val grout = bkRgb(col("color"))
            val gap = max(1f, cell * 0.055f * v[10])
            bkShell(v) {
                val ex = px - v[1]; val ey = py - v[2]
                val y = (ey * tca - ex * tsa) / cell + 0.5f; val iy = floor(y).toInt()
                val slide = if (offset && iy and 1 != 0) 0.5f else 0f
                val x = (ex * tca + ey * tsa) / cell + 0.5f + slide; val ix = floor(x).toInt()
                val fx0 = x - ix; val fy0 = y - iy
                val e = min(min(fx0, 1f - fx0), min(fy0, 1f - fy0)) * cell
                val mx = (ix - slide) * cell; val my = iy * cell; tap(v[1] + (mx * tca - my * tsa), v[2] + (my * tca + mx * tsa))
                if (ta < 0.4f) { tr = cr; tg = cg; tb = cb }
                mixTo(tr, tg, tb, 0.45f)
                val white = if ((ix + iy) and 1 == 0) 1f else 0f
                if (white > 0f) mixTo(0.97f, 0.96f, 0.92f, chk * 0.55f) else mul(1f - chk * 0.45f)
                mul(0.93f + 0.14f * hash(ix, iy, 1))
                add((noise(x * 3.5f, y * 3.5f, 2) - 0.5f) * 0.1f)
                val glaze = cl(1f - abs(fx0 + fy0 - 0.55f) * 3.5f) * 0.14f
                add(glaze)
                val bev = max(1.5f, cell * 0.1f)
                val up = cl(1f - min(fx0, fy0) * cell / bev)
                val down = cl(1f - (1f - max(fx0, fy0)) * cell / bev)
                add(up * 0.25f - down * 0.22f)
                val g2 = fr((px - v[1] - (py - v[2]) * 0.6f) / s * 0.7f - kk * t) - 0.5f
                if (kk != 0) add(max(0f, 1f - abs(g2) * 6f) * 0.28f + max(0f, 1f - abs(g2 - 0.22f) * 16f) * 0.16f)
                val gm = cl(gap - e + 0.5f)
                if (gm > 0f) {
                    val grit = (noise(x * 14f, y * 14f, 3) - 0.5f) * 0.2f
                    mixTo(grout[0] + grit, grout[1] + grit, grout[2] + grit, gm)
                }
                add((dif() - 0.6f) * 0.2f)
            }
        },
        colors = listOf(col("color", "Grout", 0xFF77726B)),
    )

    fx(
        EffectType.ASPHALT_ROAD, "Asphalt road", M,
        "Dark gravelly surface with faded lane paint.",
        listOf(amount(def = 1f), size("Gravel size", 0.35f), f("image", "Picture stain", 0f, 1f, 0.25f), ch("lanes", "Paint", 0, "Dashes and sides", "Dashes", "Double line", "Crosswalks"),
            f("wear", "Worn paint", 0f, 4f, 1f, format = "×%.2f"), ang("turn", "Road angle", 0f), speed("Driving / loop", 0, 6, 1), seed()),
        pass {
            val v = bkRoadV(); val s = v[0]; val gs = v[7]; val img = v[8]; val kk = sp; val tca = cos(v[9]); val tsa = kotlin.math.sin(v[9]); val lanes = v[10].toInt()
            val paint = bkRgb(col("color"))
            val o = FloatArray(5)
            bkShell(v) {
                val x = (px - v[1]) / gs; val y = (py - v[2]) / gs
                bkVor(x, y, 2, o)
                val id = hash(floor(o[3]).toInt(), floor(o[4]).toInt(), 6)
                val l = lumIn()
                val stone = cl(1f - o[0] * 1.3f)
                val base = 0.14f + id * id * 0.26f * stone + (noise(x * 2.5f, y * 2.5f, 3) - 0.5f) * 0.1f + (noise(qx * 3f, qy * 3f, 4) - 0.5f) * 0.09f
                set(base, base * 1.01f, base * 1.07f)
                mixTo(cr * (0.3f + base), cg * (0.3f + base), cb * (0.3f + base), img)
                add((l - 0.5f) * img * 0.14f)
                if (id > 0.9f && stone > 0.45f) add(0.2f)
                // lane paint: dashes down the middle, solid lines at the sides
                val jag = (noise(x * 0.9f, y * 0.9f, 7) - 0.5f) * 0.016f
                val rx = qx * tca + qy * tsa; val ry = qy * tca - qx * tsa
                val dash = fr(ry * 2.2f - kk * t)
                var lane = when (lanes) {
                    2 -> cl((0.016f - abs(abs(rx + jag) - 0.035f)) * s + 0.5f)
                    3 -> {
                        val zone = fr(ry * 1.1f - kk * t)
                        cl((0.27f - abs(fr(rx * 6f) - 0.5f)) * s / 6f + 0.5f) * cl((zone - 0.2f) * s * 0.9f) * cl((0.7f - zone) * s * 0.9f)
                    }
                    else -> cl((0.04f - abs(rx + jag)) * s) * cl((dash - 0.1f) * s * 0.45f) * cl((0.65f - dash) * s * 0.45f)
                }
                if (lanes == 0) lane = max(lane, cl((0.018f - abs(abs(rx + jag) - 0.34f)) * s + 0.5f))
                if (lane > 0f) {
                    val wear = cl(noise(x * 0.6f, y * 0.6f, 8) * 2.6f - 0.35f * v[11]) * (0.72f + 0.28f * stone)
                    mixTo(paint, lane * wear * 0.95f)
                }
                add((dif() - 0.6f) * 0.2f)
            }
        },
        colors = listOf(col("color", "Lane paint", 0xFFF2C53D)),
    )
}
