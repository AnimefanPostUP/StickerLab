package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Batch 6, set A: screen looks and fabrics. Each effect's per-frame values come from a k6...
 * function, which the GPU port (GpuBatch6*.kt) reads too, so both sides always agree.
 */

/** The settings the materials of this batch share. */
internal fun GenReg.k6Params(sizeLabel: String, sizeDef: Float, keep: Float, speedLabel: String, vararg extra: ParamSpec): List<ParamSpec> =
    listOf(amount(def = 1f), size(sizeLabel, sizeDef), f("keep", "Picture colors", 0f, 1f, keep, TrackHint.SATURATION), speed(speedLabel, 0, 4, 1), seed()) + extra

/**
 * The material's color [m] lit by the picture's brightness, mixed toward the picture's own color
 * by [keep], times [k] plus [add]; blended over [c] by the strength, alpha times [al].
 */
internal fun Gx.k6Out(c: Int, m: Int, keep: Float, k: Float, add: Float, al: Float = 1f): Int {
    val l = 0.5f + 0.65f * lum(c)
    val a = amt
    fun ch(s: Float, mc: Float) = lerp(s, lerp(mc * l, s, keep) * k + add, a).coerceIn(0f, 1f)
    val r = ch(rf(c), rf(m)); val g = ch(gf(c), gf(m)); val b = ch(bf(c), bf(m))
    return rgb((A(c) * lerp(1f, al, a) + 0.5f).toInt(), r, g, b)
}

/** A recolor kernel that gets its places as floats. */
internal fun interface PatFn { fun at(c: Int, x: Float, y: Float): Int }

/**
 * Where a pattern turned by the setting [key] about the center is read: x·o0 + y·o1 + o2 and
 * y·o0 − x·o1 + o3. The place itself at 0°.
 */
internal fun Gx.fxTurn(key: String = "turn"): FloatArray {
    val a = Math.toRadians(p(key).toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
    return floatArrayOf(ca, sa, cx - (cx * ca + cy * sa), cy - (cy * ca - cx * sa))
}

/** [fn] with its pattern turned ([fxTurn]); the GPU's is [Port.turned][turned]. */
internal fun Gx.turned(key: String = "turn", fn: PatFn): PixFn {
    val q = fxTurn(key); val q0 = q[0]; val q1 = q[1]; val q2 = q[2]; val q3 = q[3]
    return PixFn { c, x, y -> fn.at(c, x * q0 + y * q1 + q2, y * q0 - x * q1 + q3) }
}

internal fun GenReg.turnSpec() = ang("turn", "Pattern angle", 0f)

/** How near the shape's edge a pixel is, from alpha taps at [r] px: o = (coverage, outward x, outward y). */
internal fun Gx.k6Rim(src: IntArray, x: Int, y: Int, r: Float, o: FloatArray) {
    var cov = 0f; var nx = 0f; var ny = 0f
    for (k in 0 until 8) {
        val dx = K6_DIRX[k]; val dy = K6_DIRY[k]
        for (j in 0..2) {
            val rr = r * (1f - 0.3f * j)
            val a = (at(src, floor(x + dx * rr + 0.5f).toInt(), floor(y + dy * rr + 0.5f).toInt()) ushr 24) / 255f
            cov += a; nx -= a * dx; ny -= a * dy
        }
    }
    o[0] = cov / 24f; o[1] = nx / 7.7f; o[2] = ny / 7.7f
}

private val K6_DIRX = FloatArray(8) { cos(it * PI / 4).toFloat() }
private val K6_DIRY = FloatArray(8) { sin(it * PI / 4).toFloat() }

// ---- per-frame values ------------------------------------------------------------------------------

/** Color echo: two affine maps (from a pixel to where each delayed channel is read), for red and blue. */
internal fun Gx.k6Echo(): FloatArray {
    val delay = 0.02f + 0.1f * p("delay")
    val reach = p("drift") * 0.09f * ref1
    val path = i("path")
    val an = Math.toRadians(p("angle").toDouble()); val ca = cos(an).toFloat(); val sa = sin(an).toFloat()
    val out = FloatArray(12)
    for (j in 0 until 2) {
        val d = delay * (if (j == 0) 1f else -1f)
        val tt = fr(t - d)
        // a wander of its own, so a still picture shows the delay too
        val ph = TAU * (max(1, abs(sp)) * (t - d))
        val ex = cos(ph) * reach
        val ey = when (path) { 1 -> 0f; 2 -> sin(ph) * reach; else -> sin(ph * 2f) * reach * 0.6f }
        val wx = ex * ca - ey * sa; val wy = ex * sa + ey * ca
        // the element's own motion: where this pixel was at tt
        val mx = android.graphics.Matrix()
        val moved = if (sp != 0) ctx.moveTo?.invoke(tt) else null
        if (moved == null || !moved.invert(mx)) mx.reset()
        val v = FloatArray(9); mx.getValues(v)
        val o = j * 6
        out[o] = v[0]; out[o + 1] = v[1]; out[o + 2] = v[2] - (v[0] * wx + v[1] * wy)
        out[o + 3] = v[3]; out[o + 4] = v[4]; out[o + 5] = v[5] - (v[3] * wx + v[4] * wy)
    }
    return out
}

internal fun Gx.k6Stain(): FloatArray {
    val sc = max(10f, (0.2f + 0.55f * p("size")) * ref1)
    val a = TAU * sp * t
    return floatArrayOf(sc, p("cover"), 0.35f * cos(a), 0.35f * sin(a), 0.015f + 0.2f * p("soft"), p("rim"))
}

internal fun Gx.k6Door(): FloatArray {
    val cell = max(4f, (0.018f + 0.05f * p("size")) * ref1)
    val gap = max(1f, cell * (0.1f + 0.3f * p("gap")))
    val a = TAU * sp * t
    return floatArrayOf(cell, gap, cos(a) * cell * 0.7f, sin(a * 2f) * cell * 0.4f, i("shape").toFloat())
}

internal fun Gx.k6Stripes(): FloatArray {
    val cell = max(6f, (0.02f + 0.06f * p("size")) * ref1)
    return floatArrayOf(cell, fr(sp * t), bounds.top - orgY, bounds.height().coerceAtLeast(1f), i("layout").toFloat(), 1f - p("lines"))
}

internal fun Gx.k6Oled(): FloatArray {
    val off = (0.08f + 0.22f * p("shift")) * max(bounds.width(), bounds.height())
    val wipe = if (sp == 0) -10f else bounds.top + bounds.height() * (fr(n * t) * 1.6f - 0.3f)
    val an = Math.toRadians(p("angle").toDouble()); val ca = cos(an).toFloat(); val sa = sin(an).toFloat()
    val oy = -off * 0.45f
    return floatArrayOf(off * ca - oy * sa, off * sa + oy * ca, wipe, max(2f, bounds.height() * 0.1f))
}

internal fun Gx.k6Comp(): FloatArray {
    val bl = max(4f, (0.025f + 0.07f * p("size")) * ref1)
    val drop = if (sp == 0) 1f else 0.45f + 0.55f * pulse()
    val frameStep = (if (sp == 0) 0 else step(8 * n)).toFloat()
    val an = Math.toRadians(p("angle").toDouble()); val far = p("smear") * bl * 2.2f * drop
    return floatArrayOf(bl, far * cos(an).toFloat(), 26f - 20f * p("crush") * drop, frameStep, far * sin(an).toFloat(), p("big"))
}

internal fun Gx.k6Velvet(): FloatArray {
    val r = max(3f, (0.05f + 0.16f * p("size")) * ref1)
    val a = TAU * sp * t - 2.2f + Math.toRadians(p("light").toDouble()).toFloat()
    return floatArrayOf(r, cos(a), sin(a), max(4f, ref1 * 0.2f), p("keep"), p("rim"), p("crush"), if (p("own") > 0.5f) 1f else 0f)
}

internal fun Gx.k6Satin(): FloatArray {
    val len = max(10f, (0.18f + 0.4f * p("size")) * ref1)
    val a = Math.toRadians(p("angle").toDouble()).toFloat()
    return floatArrayOf(len, p("keep"), fr(sp * t), p("bend"), cos(a), sin(a), p("shine"))
}

internal fun Gx.k6Cord(): FloatArray {
    val pitch = max(5f, (0.03f + 0.08f * p("size")) * ref1)
    return floatArrayOf(pitch, p("keep"), fr(sp * t), max(2f, pitch * 0.22f), bounds.centerY(), rad, cx, rad, 0.72f + 0.25f * (1f - p("gap")), p("wave"))
}

internal fun Gx.k6Burlap(): FloatArray {
    val th = max(3.5f, (0.016f + 0.04f * p("size")) * ref1)
    val a = TAU * sp * t
    return floatArrayOf(th, p("keep"), 0.14f * sin(a), p("gaps"), p("stray"))
}

internal fun Gx.k6Wool(): FloatArray {
    val per = max(6f, (0.035f + 0.08f * p("size")) * ref1)
    val count = max(6, (TAU * rad / (per * 0.8f)).toInt()).toFloat()
    return floatArrayOf(per, p("keep"), fr(sp * t), count, p("fuzz"), i("stripe").toFloat())
}

internal fun Gx.k6Crochet(): FloatArray {
    val sw = max(7f, (0.055f + 0.1f * p("size")) * ref1)
    return floatArrayOf(sw, p("keep"), fr(sp * t), p("gaps"), cx, cy, rad, i("stripe").toFloat())
}

internal fun Gx.k6Terry(): FloatArray {
    val lp = max(5f, (0.03f + 0.07f * p("size")) * ref1)
    val bandY = bounds.top + bounds.height() * p("pos")
    return floatArrayOf(
        lp, p("keep"), TAU * fr(sp * t), if (p("band") > 0.5f) bandY else -1e5f, max(3f, bounds.height() * 0.11f), if (p("own") > 0.5f) 1f else 0f,
    )
}

internal fun GenReg.batch6AFx() {
    val M = EffectGroup.MATERIAL

    fx(
        EffectType.COLOR_ECHO, "Color echo", EffectGroup.COLOR,
        "Each channel is delayed differently in time, leaving color trails on motion.",
        listOf(amount(def = 1f), f("delay", "Delay", 0f, 1f, 0.45f), f("drift", "Own drift", 0f, 1f, 0.5f), ch("path", "Drift path", 0, "Figure eight", "Straight", "Circle"), ang(label = "Drift angle", def = 0f), speed("Drifts / loop", 0, 4, 1)),
        pass {
            val v = k6Echo(); val k = amt
            if (k <= 0f) return@pass null
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    val px = x + 0.5f; val py = y + 0.5f
                    val r = sample(src, v[0] * px + v[1] * py + v[2], v[3] * px + v[4] * py + v[5])
                    val b = sample(src, v[6] * px + v[7] * py + v[8], v[9] * px + v[10] * py + v[11])
                    val ra = A(r) / 255f; val ga = A(s) / 255f; val ba = A(b) / 255f
                    val al = max(ra, max(ga, ba))
                    if (al <= 0f) continue
                    val o = rgb((al * 255f + 0.5f).toInt(), rf(r) * ra / al, gf(s) * ga / al, bf(b) * ba / al)
                    dst[i] = if (k >= 1f) o else mix(s, o, k)
                }
            }
        },
        clip = false,
    )

    fx(
        EffectType.STAINED_TINT, "Stained tint", EffectGroup.COLOR,
        "A translucent color wash with irregular blotchy edges.",
        listOf(amount(def = 0.85f), size("Blotch size", 0.4f), f("cover", "Cover", 0f, 1f, 0.5f), soft(0f), f("rim", "Dark rims", 0f, 2f, 1f), speed("Seeps / loop", 0, 3, 1), seed()),
        recolor {
            val v = k6Stain(); val c1 = col("color"); val c2 = col("color2")
            if (amt <= 0f) return@recolor null
            PixFn { c, x, y ->
                var o = c
                for (j in 0..1) {
                    val sc = v[0] * (if (j == 0) 1f else 0.7f)
                    val s = j * 37
                    val q = x / sc + j * 3.7f; val r = y / sc + j * 1.9f
                    val f = fbm(q + v[2], r + v[3], s) + 0.12f * (noise(q * 9f, r * 9f, s + 5) - 0.5f)
                    val th = 0.74f - v[1] * 0.34f
                    val inside = sm(th - v[4], th + v[4], f)
                    if (inside <= 0f) continue
                    // pigment gathers at the rim of a drying blot
                    val rim = (1f - sm(0f, 0.07f, f - th)) * v[5]
                    val dens = cl((0.55f + 0.45f * rim) * inside * amt)
                    val tint = if (j == 0) c1 else c2
                    val dk = 1f - 0.22f * rim
                    o = rgb(
                        A(o), lerp(rf(o), rf(o) * rf(tint) * 0.55f + rf(tint) * 0.45f * dk, dens),
                        lerp(gf(o), gf(o) * gf(tint) * 0.55f + gf(tint) * 0.45f * dk, dens),
                        lerp(bf(o), bf(o) * bf(tint) * 0.55f + bf(tint) * 0.45f * dk, dens),
                    )
                }
                o
            }
        },
        colors = listOf(col("color", "Wash", 0xFF2FA8B8), col("color2", "Second wash", 0xFFB0439A)),
    )

    fx(
        EffectType.SCREEN_DOOR, "Screen door effect", EffectGroup.FILTER,
        "A fine visible grid between pixels, like a low-res VR headset (Head moves: the picture slides under the fixed grid).",
        listOf(amount(def = 1f), size("Pixel size", 0.35f), f("gap", "Grid width", 0f, 1f, 0.45f, TrackHint.WIDTH), ch("shape", "Pixel shape", 0, "Squares", "Dots", "Columns", "Rows"), speed("Head moves / loop", 0, 4, 1)),
        pass {
            val v = k6Door(); val cell = v[0]; val gap = v[1]; val k = amt
            if (k <= 0f) return@pass null
            val shape = v[4].toInt(); val gc = col("color"); val gr = rf(gc); val gg = gf(gc); val gb = bf(gc)
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    if (A(s) == 0) continue
                    val px = x + 0.5f - orgX; val py = y + 0.5f - orgY
                    val ix = floor(px / cell); val iy = floor(py / cell)
                    var q = sample(src, (ix + 0.5f) * cell + v[2] * 0.3f + orgX, (iy + 0.5f) * cell + v[3] * 0.3f + orgY)
                    if (A(q) == 0) q = s
                    val lx = px - ix * cell; val ly = py - iy * cell
                    // each lit pad is a little brighter in the middle
                    val dx = (lx - (cell + gap) / 2f) / cell; val dy = (ly - (cell + gap) / 2f) / cell
                    val line = when (shape) {
                        1 -> cl(hypot(dx, dy) * cell - (cell - gap) / 2f + 0.5f)
                        2 -> cl(gap - lx + 0.5f)
                        3 -> cl(gap - ly + 0.5f)
                        else -> max(cl(gap - lx + 0.5f), cl(gap - ly + 0.5f))
                    }
                    val b = (1.18f - 0.7f * (dx * dx + dy * dy)) * (1f - 0.9f * line)
                    val o = rgb(A(s), rf(q) * b + gr * line, gf(q) * b + gg * line, bf(q) * b + gb * line)
                    dst[i] = if (k >= 1f) o else mix(s, o, k)
                }
            }
        },
        colors = listOf(col("color", "Grid", 0xFF000000)),
    )

    fx(
        EffectType.SUBPIXEL_STRIPES, "Subpixel stripes", EffectGroup.FILTER,
        "Each pixel shown as red, green and blue vertical stripes (Refreshes: a bright refresh band rolls down).",
        listOf(amount(def = 1f), size("Pixel size", 0.35f), ch("layout", "Layout", 0, "Columns", "Rows", "Shifted rows", "Diagonal"), f("lines", "Dark gaps", 0f, 1f, 1f), speed("Refreshes / loop", 0, 4, 1)),
        pass {
            val v = k6Stripes(); val cell = v[0]; val k = amt; val layout = v[4].toInt(); val open = v[5]
            if (k <= 0f) return@pass null
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    if (A(s) == 0) continue
                    val px = x + 0.5f - orgX; val py = y + 0.5f - orgY
                    val ix = floor(px / cell); val iy = floor(py / cell)
                    var q = sample(src, (ix + 0.5f) * cell + orgX, (iy + 0.5f) * cell + orgY)
                    if (A(q) == 0) q = s
                    val qx = (px - ix * cell) / cell; val qy = (py - iy * cell) / cell
                    val lx = if (layout == 1) qy else qx; val ly = if (layout == 1) qx else qy
                    var band = floor(lx * 3f).toInt().coerceIn(0, 2)
                    if (layout == 2) band = (band + Math.floorMod(iy.toInt(), 2)) % 3
                    if (layout == 3) band = (band + Math.floorMod(iy.toInt(), 3)) % 3
                    val inStripe = fr(lx * 3f)
                    val edge = cl((0.5f - abs(inStripe - 0.5f)) * cell / 3f + 0.25f)
                    val row = cl((0.5f - abs(ly - 0.5f) - 0.04f) * cell + 0.5f)
                    var roll = 0f
                    if (sp != 0) { val d = fr((py - v[2]) / v[3] - v[1]); roll = 0.45f * cl(1f - abs(d - 0.5f) * 5f) }
                    val b = (0.1f + 0.9f * edge * row + 0.9f * (1f - edge * row) * open) * (1.55f + roll)
                    val o = rgb(
                        A(s), if (band == 0) rf(q) * b else 0.03f, if (band == 1) gf(q) * b else 0.03f,
                        if (band == 2) bf(q) * b else 0.03f,
                    )
                    dst[i] = if (k >= 1f) o else mix(s, o, k)
                }
            }
        },
    )

    fx(
        EffectType.OLED_GHOST, "Oled burn ghost", EffectGroup.FILTER,
        "A faint stuck copy of the picture, shifted and discolored, remains over it (Refreshes: a panel refresh line tries to clear it).",
        listOf(amount("Ghosting", 0.65f), f("shift", "Offset", 0f, 1f, 0.45f), ang(label = "Offset angle", def = 0f), speed("Refreshes / loop", 0, 3, 1)),
        pass {
            val v = k6Oled(); val k = amt; val gc = col("color"); val r1 = rf(gc); val g1 = gf(gc); val b1 = bf(gc)
            if (k <= 0f) return@pass null
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    val g = sample(src, x + 0.5f - v[0], y + 0.5f - v[1])
                    val ga = A(g) / 255f
                    val d = (y + 0.5f - v[2]) / v[3]
                    val wipe = cl(1f - abs(d))
                    // edges and bright parts wear the panel the most
                    val gl = if (ga > 0f) lum(g) else 0f
                    val wear = k * ga * (0.45f + 0.55f * gl) * (1f - 0.8f * wipe)
                    val sa = A(s) / 255f
                    if (sa <= 0f && wear <= 0f) continue
                    var r = rf(s); var gr = gf(s); var b = bf(s)
                    if (sa > 0f) {
                        r = lerp(r, r * 0.82f + 0.22f * (1f - gl), wear)
                        gr = lerp(gr, gr * 0.45f, wear)
                        b = lerp(b, b * 0.6f + 0.2f, wear)
                        val line = wipe * wipe * 0.3f
                        dst[i] = rgb(A(s), r + line, gr + line, b + line)
                    } else {
                        dst[i] = rgb((wear * 150f).toInt(), r1, g1, b1)
                    }
                }
            }
        },
        clip = false, colors = listOf(col("color", "Ghost outside", 0xFF8C408C)),
    )

    fx(
        EffectType.OVERCOMPRESSED, "Over-compressed stream", EffectGroup.FILTER,
        "Blocky smoothing and color smear, like a low-bitrate stream (Bitrate drops: the quality sags and recovers).",
        listOf(
            amount(def = 1f), size("Block size", 0.4f), f("smear", "Color smear", 0f, 1f, 0.6f), f("crush", "Banding", 0f, 1f, 0.7f),
            f("big", "Big blocks", 0f, 1f, 0.3f), ang(label = "Smear angle", def = 0f),
            speed("Bitrate drops / loop", 0, 4, 1), seed(),
        ),
        pass {
            val v = k6Comp(); val bl = v[0]; val k = amt
            if (k <= 0f) return@pass null
            val lv = max(3f, v[2])
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    if (A(s) == 0) continue
                    val px = x + 0.5f - orgX; val py = y + 0.5f - orgY
                    val ix = floor(px / bl); val iy = floor(py / bl)
                    // whole 2 x 2 groups fall back to one flat block now and then
                    val big = hash(floor(ix / 2f).toInt(), floor(iy / 2f).toInt(), v[3].toInt()) < v[5]
                    val bs = if (big) bl * 2f else bl
                    val bx = floor(px / bs) * bs; val by = floor(py / bs) * bs
                    var flat = blockAvg(src, (bx + orgX).toInt(), (by + orgY).toInt(), max(1, bs.toInt()))
                    if (A(flat) == 0) flat = s
                    val soft = sample(src, x + 0.5f + (noise(px / bl, py / bl) - 0.5f) * bl, y + 0.5f)
                    val detail = if (A(soft) == 0) s else soft
                    // color comes from further left, coarser than the brightness
                    var ch = sample(src, bx + orgX + bs * 0.5f - v[1], by + orgY + bs * 0.5f - v[4])
                    if (A(ch) == 0) ch = flat
                    val m = if (big) 0.95f else 0.65f
                    var lum0 = lerp(lum(detail), lum(flat), m)
                    lum0 = floor(lum0 * lv + 0.5f) / lv
                    val cl0 = lum(ch); val cf = lum(flat)
                    fun chn(a: Float, b: Float) = floor((lum0 + lerp(b - cf, a - cl0, 0.7f) * 1.15f) * lv * 2f + 0.5f) / (lv * 2f)
                    val o = rgb(A(s), chn(rf(ch), rf(flat)), chn(gf(ch), gf(flat)), chn(bf(ch), bf(flat)))
                    dst[i] = if (k >= 1f) o else mix(s, o, k)
                }
            }
        },
    )

    fx(
        EffectType.VELVET, "Velvet", M,
        "Deep soft cloth with edge-bright rim light (Light turns: the lit side travels round).",
        k6Params("Rim width", 0.45f, 0.3f, "Light turns / loop", f("rim", "Rim light", 0f, 1f, 0.9f), ang("light", "Light angle", 0f), f("crush", "Crushed pile", 0f, 2f, 1f), b("own", "Own rim color", false)),
        pass {
            val v = k6Velvet(); val dye = col("color"); val rimC = col("color2"); val own = v[7] > 0.5f; val k = amt
            if (k <= 0f) return@pass null
            val r = v[0]; val lx = v[1]; val ly = v[2]; val sc = v[3]
            PassFn { src, dst ->
                val o = FloatArray(3)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    k6Rim(src, x, y, r, o)
                    val rim = cl((1f - o[0]) * 2f)
                    val side = 0.35f + 1.3f * cl(o[1] * lx + o[2] * ly + 0.3f)
                    val px = (x - orgX).toFloat(); val py = (y - orgY).toFloat()
                    val crush = fbm(px / sc + py / (sc * 3f), py / sc, 4) - 0.5f
                    val pile = hash(x - orgX, y - orgY, 9) - 0.5f
                    val glow = rim * rim * side * v[5]
                    val shade = 0.75f + crush * 0.75f * v[6] + pile * 0.16f
                    val base = k6Out(c, dye, v[4], shade, 0f)
                    dst[i] = mix(base, if (own) withA(rimC, A(c)) else rgb(A(c), rf(dye) * 0.6f + 0.55f, gf(dye) * 0.6f + 0.42f, bf(dye) * 0.6f + 0.5f), cl(glow * 1.3f) * k)
                }
            }
        },
        colors = listOf(col("color", "Dye", 0xFFA81260), col("color2", "Rim light", 0xFFBFE6FF)),
    )

    fx(
        EffectType.SATIN, "Satin", M,
        "Smooth fabric with long flowing sheen.",
        listOf(
            amount(def = 1f), size("Fold size", 0.4f), f("keep", "Picture colors", 0f, 1f, 0.45f, TrackHint.SATURATION),
            ang(def = 30f), f("bend", "Fold waves", 0f, 3f, 1f, format = "×%.2f"), f("shine", "Shine", 0f, 2f, 1f, format = "×%.2f"), speed("Flows / loop", 0, 4, 1),
        ),
        recolor {
            val v = k6Satin(); val dye = col("color")
            if (amt <= 0f) return@recolor null
            val len = v[0]; val ca = v[4]; val sa = v[5]; val ph = v[2]
            PixFn { c, x, y ->
                val a = (x * ca + y * sa) / len; val b = (y * ca - x * sa) / len
                val bend = (0.22f * sin(TAU * (a * 0.55f + ph)) + 0.11f * sin(TAU * (a * 1.3f - ph + 0.3f))) * v[3]
                val f = TAU * (b + bend - ph)
                val s = 0.5f + 0.5f * sin(f)
                val s2 = 0.5f + 0.5f * sin(f * 2f + 1.3f + a * 2f)
                val shine = s * s * s * s * s * s
                k6Out(c, dye, v[1], 0.6f + 0.45f * s + 0.1f * s2, (shine * 0.5f + s2 * s2 * s2 * s2 * 0.08f) * v[6])
            }
        },
        colors = listOf(col("color", "Dye", 0xFF2F62C8)),
    )

    fx(
        EffectType.CORDUROY, "Corduroy", M,
        "Vertical ridged fabric with soft shading.",
        k6Params("Ridge size", 0.4f, 0.4f, "Sheens / loop", turnSpec(), f("gap", "Furrow width", 0f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("wave", "Waviness", 0f, 4f, 1f, format = "×%.2f")),
        recolor {
            val v = k6Cord(); val dye = col("color")
            if (amt <= 0f) return@recolor null
            val pitch = v[0]; val pile = v[3]
            turned { c, x, y ->
                val dy = (y + 0.5f - v[4]) / v[5]
                val px = x + 0.5f + sin(dy * 1.4f) * pitch * 0.5f * v[9]
                val q = fr(px / pitch) * 2f - 1f
                // a rounded wale with a narrow dark furrow beside it
                val wale = sqrt(max(0f, 1f - (q * q) / v[8]))
                val fuzz = noise(px / pile * 2f, y / pile, 3) - 0.5f
                val d = fr((x + 0.5f - v[6] + (y + 0.5f - v[4]) * 0.5f) / (v[7] * 3f) - v[2])
                val sheen = cl(1f - abs(d - 0.5f) * 4f)
                val k = 0.25f + 0.85f * wale - 0.22f * q * wale + fuzz * 0.35f * wale
                k6Out(c, dye, v[1], k, sheen * wale * 0.16f)
            }
        },
        colors = listOf(col("color", "Dye", 0xFF9C5B2A)),
    )

    fx(
        EffectType.BURLAP, "Burlap", M,
        "Coarse woven sack texture with loose threads (Stirs: the stray threads twitch).",
        k6Params("Thread size", 0.4f, 0.2f, "Stirs / loop", f("gaps", "Gaps", 0f, 1f, 0.6f, TrackHint.WIDTH), f("stray", "Loose threads", 0f, 1f, 0.6f), turnSpec()),
        recolor {
            val v = k6Burlap(); val sack = col("color")
            if (amt <= 0f) return@recolor null
            val th = v[0]; val gaps = v[3]
            turned { c, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                var gx = px / th + (noise(px / (th * 5f), py / (th * 2f), 1) - 0.5f) * 0.9f
                var gy = py / th + (noise(px / (th * 2f), py / (th * 5f), 2) - 0.5f) * 0.9f
                val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
                gx -= ix; gy -= iy
                val wx = 0.30f + 0.18f * hash(ix, 0, 3); val wy = 0.30f + 0.18f * hash(0, iy, 4)
                val ax = abs(gx - 0.5f); val ay = abs(gy - 0.5f)
                val inX = ax < wx; val inY = ay < wy
                val overX = (ix + iy) and 1 == 0
                val onX = inX && (overX || !inY)
                var k: Float
                var al = 1f
                if (inX || inY) {
                    val across = if (onX) ax / wx else ay / wy
                    val along = if (onX) gy else gx
                    val fib = noise(if (onX) px / th * 6f else px / th * 1.2f, if (onX) py / th * 1.2f else py / th * 6f, 5)
                    k = (1.08f - 0.4f * across * across) * (0.82f + 0.36f * fib)
                    if (inX && inY) k *= 0.8f + 0.28f * sin(PIF * along)
                } else {
                    k = 0.35f
                    al = 1f - gaps
                }
                // loose strands lying across the weave, a few per patch
                val big = th * 7f
                val bx = floor(px / big).toInt(); val by = floor(py / big).toInt()
                if (hash(bx, by, 6) < v[4]) {
                    val ang = hash(bx, by, 7) * PIF + v[2]
                    val dx = px - (bx + 0.5f) * big; val dy = py - (by + 0.5f) * big
                    val along = dx * cos(ang) + dy * sin(ang)
                    val off = dy * cos(ang) - dx * sin(ang) - sin(along / big * 5f) * big * 0.07f
                    if (abs(along) < big * 0.45f && abs(off) < max(0.8f, th * 0.17f)) { k = 1.35f; al = 1f }
                }
                k6Out(c, sack, v[1], k, 0f, al)
            }
        },
        colors = listOf(col("color", "Sack", 0xFFB59663)),
    )

    fx(
        EffectType.WOOL_YARN, "Wool yarn", M,
        "Fuzzy twisted threads following the shape (Twists: the plies crawl along the yarn).",
        k6Params("Yarn size", 0.4f, 0.6f, "Twists / loop", f("fuzz", "Fuzz", 0f, 2f, 1f, format = "×%.2f"), ch("stripe", "Stripes", 0, "None", "Every other thread", "Every third thread")),
        pass {
            val v = k6Wool(); val dye1 = col("color"); val dye2 = col("color2"); val every = v[5].toInt() + 1; val k = amt
            if (k <= 0f) return@pass null
            val per = v[0]
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, cap = rad * 1.5f + per)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val px = (x - orgX).toFloat(); val py = (y - orgY).toFloat()
                    val fz = (noise(px / (per * 0.16f), py / (per * 0.16f), 3) - 0.5f) * v[4]
                    val vv = d[i] / per + (noise(px / (per * 2f), py / (per * 2f), 1) - 0.5f) * 0.45f + fz * 0.3f
                    val id = floor(vv).toInt(); val q = (vv - id) * 2f - 1f; val dye = if (every > 1 && Math.floorMod(id, every) == 0) dye2 else dye1
                    val a = turnsOf(y + 0.5f - cy, x + 0.5f - cx) * v[3]
                    val tw = fr(a + q * 0.55f + hash(id, 2) - v[2])
                    val ply = sin(PIF * tw)
                    val round = sqrt(max(0f, 1f - q * q * 0.92f))
                    val sh = (0.3f + 0.75f * round) * (0.68f + 0.42f * ply) + fz * 0.45f + (hash(x - orgX, y - orgY, 8) - 0.5f) * 0.2f
                    val al = if (d[i] < per * 0.3f) cl(d[i] / (per * 0.3f) + fz * 2f) else 1f
                    val edge = k6Out(c, dye, v[1], sh, max(0f, fz) * 0.25f, al)
                    dst[i] = edge
                }
            }
        },
        colors = listOf(col("color", "Wool", 0xFFD9573F), col("color2", "Stripes", 0xFFF6E7C8)),
    )

    fx(
        EffectType.CROCHET, "Crochet", M,
        "Looped yarn stitches in rows with little gaps (Shimmers: light runs over the loops).",
        k6Params("Stitch size", 0.4f, 0.2f, "Shimmers / loop", f("gaps", "Gaps", 0f, 1f, 0.7f, TrackHint.WIDTH), turnSpec(), ch("stripe", "Stripes", 0, "None", "Every other row", "Every third row")),
        recolor {
            val v = k6Crochet(); val dye1 = col("color"); val dye2 = col("color2"); val every = v[7].toInt() + 1
            if (amt <= 0f) return@recolor null
            val sw = v[0]; val rh = sw * 0.78f
            turned { c, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                val j0 = floor(py / rh).toInt()
                var best = 0f; var tone = 0f; var row = j0
                for (j in j0 - 1..j0 + 1) {
                    val off = if (j and 1 == 0) 0f else 0.5f
                    val i = floor(px / sw - off).toInt()
                    val lx = px / sw - off - i - 0.5f
                    val ly = (py - (j + 0.5f) * rh) / sw
                    // two slanted loops make one stitch
                    for (s in 0..1) {
                        val sg = if (s == 0) -1f else 1f
                        val qx = lx - sg * 0.2f
                        val rx = qx * 0.82f + ly * sg * 0.57f
                        val ry = ly * 0.82f - qx * sg * 0.57f
                        val e = sqrt(rx * rx / (0.2f * 0.2f) + ry * ry / (0.43f * 0.43f))
                        val band = 1f - abs(e - 0.68f) / 0.42f
                        if (band > 0f) {
                            val hgt = sqrt(band) * (1f + 0.04f * s - 0.25f * ry)
                            if (hgt > best) { best = hgt; row = j; tone = hash(i, j, 3) - 0.5f + 0.25f * sin((atan2k(ry, rx)) * 5f + e * 9f) }
                        }
                    }
                }
                val d = fr(((px - v[4]) + (py - v[5])) / (v[6] * 3f) - v[2])
                val sheen = cl(1f - abs(d - 0.5f) * 4f); val dye = if (every > 1 && Math.floorMod(row, every) == 0) dye2 else dye1
                if (best <= 0f) k6Out(c, dye, v[1], 0.3f, 0f, 1f - v[3])
                else k6Out(c, dye, v[1], 0.45f + 0.65f * min(1f, best) + tone * 0.22f, sheen * best * 0.25f)
            }
        },
        colors = listOf(col("color", "Yarn", 0xFF35A08C), col("color2", "Stripes", 0xFFF4EBD6)),
    )

    fx(
        EffectType.TERRY_TOWEL, "Terry towel", M,
        "Loops of cotton with soft shadow between them, with a flat woven band (Ruffles: the loops sway).",
        k6Params("Loop size", 0.4f, 0.12f, "Ruffles / loop", b("band", "Woven band", true), ParamSpec("pos", "Band position", 0f, 1f, 0.76f, visible = { k -> k("band") > 0.5f }), ParamSpec("own", "Own band color", 0f, 1f, 0f, ParamKind.BOOL, visible = { k -> k("band") > 0.5f }), turnSpec()),
        recolor {
            val v = k6Terry(); val dye = col("color"); val stripe = if (v[5] > 0.5f) col("color2") else dye
            if (amt <= 0f) return@recolor null
            val lp = v[0]; val ph = v[2]
            turned { c, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                if (abs(py - v[3]) < v[4] / 2f) {
                    val tw = fr((px + py) / max(3f, lp * 0.55f))
                    val e = abs(py - v[3]) / v[4]
                    val rib = if (e > 0.34f) 0.7f else 0.98f + 0.16f * sin(TAU * tw)
                    return@turned k6Out(c, stripe, v[1], rib, 0.06f)
                }
                val gx = px / lp; val gy = py / lp
                val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
                var top = -1f; var sh = 0f; var lit = 0f
                for (j in -1..1) for (k in -1..1) {
                    val ax = ix + k; val ay = iy + j
                    val sway = 0.12f * sin(ph + hash(ax, ay, 2) * TAU)
                    val ox = gx - (ax + 0.2f + 0.6f * hash(ax, ay, 0))
                    val oy = gy - (ay + 0.2f + 0.6f * hash(ax, ay, 1))
                    val qx = ox - sway * -oy
                    val d = sqrt(qx * qx * 1.5f + oy * oy)
                    val band = 1f - abs(d - 0.45f) / 0.27f
                    // the lower side of a loop is tucked into the weave
                    if (band > 0f && oy < 0.3f) {
                        val pri = hash(ax, ay, 4)
                        if (pri > top) { top = pri; sh = sqrt(band); lit = -oy }
                    }
                }
                if (top < 0f) k6Out(c, dye, v[1], 0.5f + 0.2f * noise(gx * 3f, gy * 3f, 5), 0f)
                else k6Out(c, dye, v[1], 0.6f + 0.45f * sh + 0.35f * lit, 0.07f * sh)
            }
        },
        colors = listOf(col("color", "Cotton", 0xFF63B7E6), col("color2", "Band", 0xFFFFFFFF)),
    )
}

/** atan2 in radians, for the plies of a yarn loop. */
private fun atan2k(y: Float, x: Float) = kotlin.math.atan2(y, x)
