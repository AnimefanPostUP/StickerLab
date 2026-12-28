package com.subspace.stickerlab.anim

import android.graphics.LinearGradient
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Light, batch 3B: skies, beams and glows behind the element (fields and draws), a pillow bevel and
 * a plankton wake (passes, ported in anim/GpuBatch3.kt). Sizes follow [elem], the element's own size.
 */

/** Height profile width, depth, light angle (degrees), strength. */
internal fun Gx.inflateV(): FloatArray {
    val br = 1f + 0.22f * sin(TAU * sp * t)
    val bevel = max(3f, elem * (0.04f + p("size") * 0.28f) * br)
    return floatArrayOf(bevel, bevel * (0.35f + 0.65f * amt), p("angle") + 25f * sin(TAU * sp * t), amt)
}

/** Reach, spark cell size, wake phase, strength, waves round the outline, glow. */
internal fun Gx.wakeV(): FloatArray {
    val e = elem
    return floatArrayOf(max(4f, e * (0.06f + p("size") * 0.22f)), max(3f, e * 0.045f) * p("grain"), sp * t, amt, i("waves").toFloat(), p("glow"))
}

private fun Gx.glowDot(c: android.graphics.Canvas, p: android.graphics.Paint, x: Float, y: Float, r: Float, color: Int, k: Float) {
    if (r < 0.5f || k <= 0.004f) return
    p.reset(); p.isAntiAlias = true
    p.shader = RadialGradient(x, y, r, intArrayOf(withA(color, ink(k)), withA(color, ink(k * 0.4f)), withA(color, 0)), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
    c.drawCircle(x, y, r, p)
    p.shader = null
}

internal fun GenReg.batch3BFx() {
    val L = EffectGroup.LIGHT
    fx(
        EffectType.LIGHT_CURTAIN, "Light curtain", L,
        "Vertical translucent bands of colored light drifting sideways behind the element.",
        listOf(amount(def = 0.75f), size("Band spacing", 0.45f), speed("Drift / loop", -4, 4, 1), f("angle", "Slant", -90f, 90f, 0f, TrackHint.ANGLE, "%.0f°"), scaleBy("width", "Band width", 0.3f, 2f), f("wave", "Waviness", 0f, 1f, 0f)),
        field(280) {
            if (amt <= 0f) return@field null
            val period = max(12f, elem * (0.45f + p("size") * 0.8f))
            val c1 = col("a"); val c2 = col("b"); val c3 = col("c")
            val cols = intArrayOf(c1, c2, c3)
            val widths = floatArrayOf(0.2f, 0.11f, 0.15f).also { for (i in it.indices) it[i] *= p("width") }
            val at = floatArrayOf(0f, 0.37f, 0.68f)
            val bx = bounds.centerX(); val by = bounds.centerY(); val wave = p("wave"); val e = elem
            val an = Math.toRadians(p("angle").toDouble()); val ca = cos(an).toFloat(); val sa0 = sin(an).toFloat()
            FieldFn { x, y ->
                var sa = 0f; var r = 0f; var g = 0f; var b = 0f
                var q = ((x - bx) * ca + (y - by) * sa0) / period
                if (wave > 0f) q += wave * 0.16f * sin(((y - by) * ca - (x - bx) * sa0) / (e * 0.16f) + TAU * sp * t)
                for (i in 0 until 3) {
                    val v = fr(q - sp * t * (if (i == 1) 2 else 1) - at[i]) - 0.5f
                    val hw = widths[i]
                    val k = sm(hw, hw * 0.55f, abs(v)) * (0.5f + 0.35f * sm(hw * 0.3f, hw, abs(v))) +
                        sm(0.018f, 0f, abs(v - hw * 0.62f)) * 0.5f
                    if (k <= 0f) continue
                    val cc = cols[i]; val m = cl(k) * (1f - sa * 0.5f)
                    r += rf(cc) * m; g += gf(cc) * m; b += bf(cc) * m; sa += m
                }
                if (sa <= 0.004f) 0 else rgb(ink(cl(sa) * amt), r / sa, g / sa, b / sa)
            }
        },
        colors = listOf(col("a", "Band A", 0xFF44E8FF), col("b", "Band B", 0xFFFF5CD0), col("c", "Band C", 0xFFFFE066)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.TYNDALL_BEAM, "Tyndall beam", L,
        "A thin laser-like beam crossing the element, made visible by drifting haze.",
        listOf(amount(def = 0.9f), size("Beam width", 0.35f), ang("angle", "Angle", -22f), f("haze", "Haze", 0f, 1f, 0.6f), speed("Drift / loop", 0, 4, 1), seed(), n("count", "Beams", 1, 7, 1, TrackHint.PLAIN), f("gap", "Beam spacing", 0f, 1f, 0.35f, TrackHint.WIDTH).shownWhen { it("count") > 1.5f }, f("dust", "Dust", 0f, 1f, 0.3f)),
        field(320) {
            if (amt <= 0f) return@field null
            val e = elem; val color = col("color")
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val wc = max(1.3f, e * (0.008f + p("size") * 0.035f))
            val haze = p("haze"); val dust = p("dust"); val beams = i("count"); val gap = max(wc * 9f, e * (0.12f + p("gap") * 0.5f))
            val sc = max(3f, e * 0.11f); val cell = max(4f, e * 0.055f); val dot = max(1f, cell * 0.17f)
            val bx = bounds.centerX(); val by = bounds.centerY() + e * 0.06f
            FieldFn { x, y ->
                val s = (x - bx) * ca + (y - by) * sa; var v = -(x - bx) * sa + (y - by) * ca
                if (beams > 1) {
                    val mid = (beams - 1) * 0.5f
                    v -= (floor(v / gap + mid + 0.5f).coerceIn(0f, beams - 1f) - mid) * gap
                }
                if (abs(v) > wc * 12f) return@FieldFn 0
                val q = v / wc
                val core = exp(-q * q)
                val halo = exp(-q * q / 30f)
                val nz = loopNoise(s / (sc * 2f), v / sc, sp, 1.3f, 3)
                var spark = 0f
                val gx = s / cell - sp * t; val gy = v / cell
                val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
                val id = if (sp == 0) ix else Math.floorMod(ix, abs(sp))
                if (hash(id, iy) < dust) {
                    val ox = (gx - ix - 0.3f - 0.4f * hash(id, iy, 1)) * cell; val oy = (gy - iy - 0.3f - 0.4f * hash(id, iy, 2)) * cell
                    spark = sm(dot * 1.5f, dot * 0.4f, sqrt(ox * ox + oy * oy)) * (0.5f + 0.5f * sin(TAU * (sp * t + hash(id, iy, 3))))
                }
                val k = cl(core * (0.85f + 0.15f * nz) + halo * (0.12f + haze * cl(nz * 1.8f - 0.45f)) + halo * spark * (0.4f + haze))
                if (k <= 0.004f) 0 else withA(mix(color, -1, cl(core * 0.85f + spark * halo)), ink(k * amt))
            }
        },
        colors = listOf(col("color", "Beam color", 0xFF3DFF7A)), blend = ModBlend.SCREEN, clip = false,
    )

    fx(
        EffectType.BACKLIT_SMOKE, "Back-lit smoke", L,
        "Dark puffs of smoke rising behind the element with glowing edges lit from behind.",
        listOf(amount(def = 0.9f), size("Puff size", 0.5f), speed("Rises / loop", 0, 3, 1), seed(), n("count", "Puffs", 4, 28, 16, TrackHint.PLAIN), scaleBy("wide", "Column width", 0.3f, 2f), ch("way", "Drifts", 0, "Up", "Down", "Left", "Right")),
        field(240) {
            if (amt <= 0f) return@field null
            val e = elem; val light = col("color"); val smoke = col("smoke")
            val bx = bounds.centerX(); val by = bounds.centerY()
            val count = i("count"); val wide = p("wide"); val way = i("way")
            val px = FloatArray(count); val py = FloatArray(count); val pr = FloatArray(count); val pw = FloatArray(count)
            for (k in 0 until count) {
                val q = fr((k + 0.6f * hash(k, 1)) / count + sp * t)
                val side = ((k * 0.618034f + 0.2f * hash(k, 2)) % 1f) - 0.5f
                val across = side * e * (1f + 0.4f * q) * wide; val sway = sin(TAU * (q + hash(k, 3))) * e * 0.07f
                when (way) {
                    1 -> { px[k] = bx + across + sway; py[k] = by - e * 0.55f + q * e * 1.25f }
                    2 -> { px[k] = bx + e * 0.55f - q * e * 1.25f; py[k] = by + across + sway }
                    3 -> { px[k] = bx - e * 0.55f + q * e * 1.25f; py[k] = by + across + sway }
                    else -> { px[k] = bx + across + sway; py[k] = by + e * 0.55f - q * e * 1.25f }
                }
                pr[k] = e * (0.1f + p("size") * 0.15f) * (0.65f + 0.8f * q) * (0.8f + 0.4f * hash(k, 4))
                pw[k] = sm(0f, 0.15f, q) * sm(1f, 0.65f, q)
            }
            val grain = max(2.5f, e * 0.085f)
            FieldFn { x, y ->
                var clear = 1f; var near = 9f
                for (k in 0 until count) {
                    val dx = x - px[k]; val dy = y - py[k]
                    val lim = pr[k] * 1.6f
                    if (pw[k] <= 0f || dx > lim || dx < -lim || dy > lim || dy < -lim) continue
                    // lumpy edge: noise that rides with its puff
                    val lump = (noise(dx / grain + k * 9f, dy / grain, 5) - 0.5f) * 0.55f + (noise(dx / grain * 2.3f, dy / grain * 2.3f + k * 7f, 6) - 0.5f) * 0.25f
                    val d = sqrt(dx * dx + dy * dy) / pr[k] + lump
                    val v = sm(1.2f, 0.7f, d) * pw[k]
                    if (v <= 0f) continue
                    clear *= 1f - v
                    near = min(near, d)
                }
                val dens = 1f - clear
                if (dens <= 0.01f) return@FieldFn 0
                val rim = sm(0.55f, 1f, near)
                withA(mix(smoke, light, cl(rim * 1.1f)), ink(cl(dens * (0.82f + 0.3f * rim)) * amt))
            }
        },
        colors = listOf(col("color", "Back light", 0xFFFFD9A0), col("smoke", "Smoke", 0xFF2A2338)), blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )

    fx(
        EffectType.CREPUSCULAR_BURST, "Crepuscular burst", L,
        "Soft sun rays with dark gaps fanning out from behind the element's edge.",
        listOf(amount(def = 0.9f), size("Ray length", 0.55f), speed("Turns / loop", -3, 3, 1), seed(), n("rays", "Rays", 3, 30, 9, TrackHint.PLAIN), f("sharp", "Sharp rays", 0f, 1f, 0f)),
        field(280) {
            if (amt <= 0f) return@field null
            val e = elem; val color = col("color"); val far = col("far")
            val s1 = hash(1) * TAU; val s2 = hash(2) * TAU; val s3 = hash(3) * TAU
            val r0 = min(bounds.width(), bounds.height()) * 0.42f
            val reach = e * (0.18f + p("size") * 0.6f)
            val ph = TAU * sp * t
            val n1 = i("rays"); val n2 = n1 * 14 / 9; val n3 = max(1, n1 * 5 / 9)
            val lo = -0.1f + 0.75f * p("sharp"); val hi = 1.5f - 0.6f * p("sharp")
            val o = anchorAt(0.5f, 0.3f)
            FieldFn { x, y ->
                val dx = x - o.x; val dy = y - o.y
                val d = sqrt(dx * dx + dy * dy)
                if (d > r0 + reach * 4f) return@FieldFn 0
                val a = atan2(dy, dx)
                val v = sin(a * n1 + ph + s1) + sin(a * n2 - ph + s2) * 0.8f + sin(a * n3 + s3) * 0.7f
                val ray = sm(lo, hi, v)
                val past = max(0f, d - r0)
                val fall = exp(-past / reach)
                val glow = exp(-past / (e * 0.09f))
                val k = cl((ray * 1.1f * fall + glow * 0.55f) * sm(r0 * 0.3f, r0 * 0.8f, d))
                if (k <= 0.006f) 0 else withA(mix(color, far, cl(past / (reach * 1.3f))), ink(k * amt))
            }
        },
        colors = listOf(col("color", "Ray color", 0xFFFFF2B8), col("far", "Outer color", 0xFFFF8A3C)), blend = ModBlend.BEHIND, clip = false, anchor = "Sun",
    )

    fx(
        EffectType.SPOT_CONE_PAIR, "Spot cone pair", L,
        "Two stage lamps in the upper corners cross their colored beams over the element.",
        listOf(amount(def = 0.8f), size("Beam width", 0.4f), f("sweep", "Sweep", 0f, 1f, 0.5f), speed("Sweeps / loop", 0, 4, 1), ch("from", "Lamps", 0, "Above", "Below"), scaleBy("apart", "Lamps apart", 0.2f, 2f), f("cross", "Beams cross", -4f, 4f, 1f)),
        field(300) {
            if (amt <= 0f) return@field null
            val e = elem; val c1 = col("a"); val c2 = col("b")
            val lx = e * 0.62f * p("apart"); val below = i("from") == 1; val ly = if (below) bounds.bottom + e * 0.18f else bounds.top - e * 0.18f
            val cross = p("cross")
            val bx = bounds.centerX()
            val tan = 0.06f + p("size") * 0.22f
            val lamp = max(2f, e * 0.06f)
            val sw = p("sweep") * e * 0.5f * sin(TAU * sp * t)
            val ox = floatArrayOf(bx - lx, bx + lx)
            val dirs = FloatArray(4)
            for (i in 0..1) {
                val tx = bx + (if (i == 0) e * 0.12f else -e * 0.12f) * cross + sw - ox[i]; val ty = (if (below) bounds.top else bounds.bottom) - ly
                val l = sqrt(tx * tx + ty * ty).coerceAtLeast(1f)
                dirs[i * 2] = tx / l; dirs[i * 2 + 1] = ty / l
            }
            FieldFn { x, y ->
                var sa = 0f; var r = 0f; var g = 0f; var b = 0f
                for (i in 0..1) {
                    val ux = x - ox[i]; val uy = y - ly
                    val dx = dirs[i * 2]; val dy = dirs[i * 2 + 1]
                    val s = ux * dx + uy * dy; val v = abs(-ux * dy + uy * dx)
                    var k = 0f
                    if (s > 0f) {
                        val wide = lamp * 0.6f + s * tan
                        k = sm(wide, wide * 0.6f, v) * (0.75f - 0.35f * cl(s / (e * 1.6f))) * (1f - sm(e * 1.5f, e * 2.3f, s))
                    }
                    val dl = sqrt(ux * ux + uy * uy)
                    val hot = sm(lamp * 1.4f, lamp * 0.5f, dl)
                    k = max(k, hot)
                    if (k <= 0f) continue
                    val cc = mix(if (i == 0) c1 else c2, -1, hot * 0.8f)
                    r += rf(cc) * k; g += gf(cc) * k; b += bf(cc) * k; sa += k
                }
                if (sa <= 0.004f) 0 else rgb(ink(cl(sa) * amt), r / sa, g / sa, b / sa)
            }
        },
        colors = listOf(col("a", "Left beam", 0xFFFF3D9A), col("b", "Right beam", 0xFF3DC8FF)), blend = ModBlend.SCREEN, clip = false,
    )

    fx(
        EffectType.INFLATE_BEVEL, "Inflate bevel", L,
        "The edges puff up round and are lit like a soft glossy pillow (Puffs: how often it swells per loop).",
        listOf(amount(def = 0.95f), size("Puff width", 0.55f), ang("angle", "Light from", -125f), speed("Puffs / loop", 0, 4, 1), f("gloss", "Shine", 0f, 1f, 0.55f), n("tight", "Shine sharpness", 3, 60, 18, TrackHint.PLAIN), f("smooth", "Smoothness", 0f, 1f, 0.5f, TrackHint.SOFTNESS)),
        pass {
            if (amt <= 0f) return@pass null
            val v = inflateV(); val gloss = p("gloss"); val tight = p("tight"); val lc = col("color")
            PassFn { src, dst ->
                val hg = heightOf(src, v[0], soft = puffSoft())
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val s = src[i]
                    if (s ushr 24 == 0) continue
                    val nv = normal(hg, x, y, v[1])
                    val light = 0.42f + 0.8f * diffuse(nv, v[2])
                    val spec = specular(nv, v[2], tight) * gloss
                    val lit = rgb(A(s), rf(s) * light + spec * rf(lc), gf(s) * light + spec * gf(lc), bf(s) * light + spec * bf(lc))
                    dst[i] = mixRgb(s, lit, v[3])
                }
            }
        },
        colors = listOf(col("color", "Shine color", 0xFFFFFFFF)),
    )

    fx(
        EffectType.SUNDOG_PAIR, "Sundog pair", L,
        "Two bright rainbow-tinged spots flank the element on a faint ice halo ring.",
        listOf(amount(def = 0.9f), size("Ring radius", 0.45f), speed("Glints / loop", 0, 6, 1), ang("angle", "Tilt", 0f), f("ring", "Ring strength", 0f, 1f, 0.34f), f("tail", "Tails", 0f, 1f, 0.8f)),
        field(300) {
            if (amt <= 0f) return@field null
            val e = elem; val ringC = col("color")
            val rr = e * (0.6f + p("size") * 0.32f)
            val band = max(1.5f, rr * 0.075f)
            val pl = if (sp == 0) 1f else 0.82f + 0.18f * sin(TAU * sp * t)
            val o = anchorAt(0.5f, 0.5f)
            val an = Math.toRadians(p("angle").toDouble()); val ca = cos(an).toFloat(); val sa = sin(an).toFloat()
            val ringK = p("ring"); val tailK = p("tail")
            FieldFn { x, y ->
                val ux = x - o.x; val uy = y - o.y
                val dx = ux * ca + uy * sa; val dy = uy * ca - ux * sa
                val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                val q = (d - rr) / band
                val ring = exp(-q * q * 1.4f) * ringK
                val side = dy / (rr * 0.2f)
                val near = if (abs(dx) > rr * 0.5f) exp(-side * side) else 0f
                val spot = near * exp(-q * q * 0.32f)
                val tail = if (d > rr) near * exp(-(dy * dy) / (band * band * 0.7f)) * exp(-(d - rr) / (rr * 0.28f)) * tailK else 0f
                val k = cl(max(ring, spot * pl) + tail * pl)
                if (k <= 0.006f) return@FieldFn 0
                // red inside, through yellow, to blue outside
                val hue = 0.0f + 0.6f * sm(-1.4f, 1.6f, q)
                val spec = fromHsv(hue, 0.75f, 1f)
                val cc = mix(mix(ringC, spec, cl(near * 1.3f + 0.3f)), -1, cl(tail * 0.7f + spot * exp(-q * q * 3f) * 0.5f))
                withA(cc, ink(k * amt))
            }
        },
        colors = listOf(col("color", "Halo ring", 0xFFDCEBFF)), blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )

    fx(
        EffectType.ICE_PILLARS, "Light pillars night", L,
        "Thin colored columns of light standing in freezing air around the element, gently wavering.",
        listOf(amount(def = 0.9f), size("Spacing", 0.35f), speed("Waves / loop", 0, 4, 1), seed(), scaleBy("height", "Height", 0.3f, 2f), scaleBy("width", "Thickness", 0.4f, 3f), ch("way", "Stand", 0, "Up", "Hang down")),
        field(320) {
            if (amt <= 0f) return@field null
            val e = elem
            val cw = max(7f, e * (0.11f + p("size") * 0.16f))
            val half = max(1.2f, cw * 0.13f) * p("width"); val high = p("height"); val down = i("way") == 1
            val bx = bounds.centerX(); val by = bounds.centerY()
            val ph = TAU * sp * t
            val cols = intArrayOf(col("a"), col("b"), col("c"))
            FieldFn { x, y0 ->
                val y = if (down) by * 2f - y0 else y0
                val i = floor((x - bx) / cw).toInt()
                if (hash(i, 0) > 0.82f) return@FieldFn 0
                val x0 = bx + (i + 0.3f + 0.4f * hash(i, 1)) * cw + sin(y / (e * 0.11f) + ph + i) * cw * 0.09f
                val dx = abs(x - x0)
                val base = by + e * (0.34f + 0.34f * hash(i, 2))
                val len = e * (0.55f + 0.75f * hash(i, 3)) * high
                val up = base - y
                var k = 0f
                if (up > 0f && up < len) {
                    val f = up / len
                    k = sm(half * 2.4f, half * 0.3f, dx) * (1f - f) * sm(0f, 0.04f, f) * (0.8f + 0.2f * sin(up / (e * 0.035f) - ph * 2f + i))
                }
                val dd = sqrt(dx * dx + up * up)
                val lamp = sm(half * 2.2f, half * 0.5f, dd)
                val al = cl(k * (1f + 0.25f * sin(ph + i * 2.1f)) * 1.25f + lamp)
                if (al <= 0.006f) return@FieldFn 0
                val cc = cols[Math.floorMod(i * 2 + (hash(i, 4) * 3f).toInt(), 3)]
                withA(mix(cc, -1, lamp * 0.85f), ink(al * amt))
            }
        },
        colors = listOf(col("a", "Color A", 0xFF7FD4FF), col("b", "Color B", 0xFFFFB56B), col("c", "Color C", 0xFFD59BFF)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.AURORA_BACKLIGHT, "Aurora backlight", L,
        "Slow folded curtains of green and violet light hanging behind the element.",
        listOf(amount(def = 0.9f), size("Curtain height", 0.5f), speed("Waves / loop", 0, 3, 1), seed(), n("layers", "Curtains", 1, 4, 2, TrackHint.PLAIN), scaleBy("folds", "Fold count", 0.2f, 2f), f("tilt", "Slant", -60f, 60f, 0f, TrackHint.ANGLE, "%.0f°")),
        field(280) {
            if (amt <= 0f) return@field null
            val e = elem; val low = col("low"); val high = col("high")
            val tall = e * (0.22f + p("size") * 0.45f)
            val bx = bounds.centerX(); val by = bounds.centerY()
            val ph = TAU * sp * t
            val layers = i("layers"); val lay = if (layers <= 2) 0.44f else 0.88f / layers; val folds = p("folds")
            val slant = p("tilt"); val an = Math.toRadians(slant.toDouble()); val ct = cos(an).toFloat(); val st = sin(an).toFloat()
            val s1 = hash(1) * 6f; val s2 = hash(2) * 6f
            FieldFn { x0, y0 ->
                var x = x0; var y = y0
                if (slant != 0f) { x = bx + (x0 - bx) * ct + (y0 - by) * st; y = by - (x0 - bx) * st + (y0 - by) * ct }
                var sa = 0f; var r = 0f; var g = 0f; var b = 0f
                val q = (x - bx) / e
                for (i in 0 until layers) {
                    val base = by + e * (0.34f - lay * i) + e * (0.11f * sin(q * 5.3f + ph + s1 + i * 2.6f) + 0.045f * sin(q * 13f - ph + s2 + i))
                    val up = base - y
                    val prof = if (up < 0f) exp(-up * up / (e * e * 0.0007f)) else exp(-up / tall) * (1f - sm(tall * 1.8f, tall * 2.6f, up))
                    if (prof < 0.01f) continue
                    val fold = 0.5f + 0.5f * sin(q * 46f * folds + 3.5f * sin(q * 11f + ph + i) + i * 4f)
                    val slow = 0.6f + 0.4f * sin(q * 7f - ph + i * 3f)
                    val k = prof * (0.45f + 0.55f * fold) * slow * (if (i == 0) 1.1f else 0.8f) + exp(-up * up / (e * e * 0.0004f)) * 0.45f * slow
                    val cc = mix(low, high, cl(up / tall * 0.95f + i * 0.25f))
                    val m = cl(k)
                    r += rf(cc) * m; g += gf(cc) * m; b += bf(cc) * m; sa += m
                }
                if (sa <= 0.006f) 0 else rgb(ink(cl(sa) * amt), r / sa, g / sa, b / sa)
            }
        },
        colors = listOf(col("low", "Lower edge", 0xFF3CFF9A), col("high", "Upper glow", 0xFF9A4CFF)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.FIREFLY_HALO, "Fireflies halo", L,
        "Small warm lights wander around the outline and blink.",
        listOf(amount(def = 0.95f), size("Glow size", 0.45f), n("count", "Fireflies", 4, 48, 18, TrackHint.PLAIN), speed("Wanders / loop", 0, 4, 1), seed(), scaleBy("far", "Distance", 0.2f, 2f), scaleBy("wander", "Wander width", 0f, 3f), f("share", "Second color", 0f, 1f, 0f)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val e = elem; val color = col("color")
            val count = i("count"); val dist = p("far"); val wander = p("wander"); val share = p("share"); val other = col("other")
            val r = max(3f, e * (0.035f + p("size") * 0.085f))
            val ph = TAU * sp * t
            for (k in 0 until count) {
                val a = TAU * (k + 0.6f * hash(k, 1)) / count + 0.28f * wander * sin(ph + hash(k, 2) * TAU)
                val far = 1.08f + 0.22f * wander * sin(ph * (1 + k % 2) + hash(k, 3) * TAU) + 0.18f * hash(k, 4)
                val cc = if (hash(k, 7) < share) other else color
                val x = bounds.centerX() + cos(a) * bounds.width() / 2f * far * dist + sin(ph * 2 + k) * e * 0.02f
                val y = bounds.centerY() + sin(a) * bounds.height() / 2f * far * dist + cos(ph + k * 1.7f) * e * 0.035f
                val blink = 0.22f + 0.78f * sm(-0.3f, 0.7f, sin(TAU * (max(1, abs(sp)) * (1 + k % 3) * t + hash(k, 5))))
                val sz = r * (0.7f + 0.6f * hash(k, 6))
                glowDot(c, p, x, y, sz, cc, blink * amt)
                c.drawCircle(x, y, max(0.8f, sz * 0.2f), fill(p, withA(mix(cc, -1, 0.75f), ink(blink * amt))))
            }
            true
        },
        colors = listOf(col("color", "Firefly", 0xFFEAFF5C), col("other", "Second color", 0xFF5CD8FF)), blend = ModBlend.OVER, clip = false,
    )

    fx(
        EffectType.MOONBOW_ARC, "Moonbow arc", L,
        "A pale soft rainbow arc stands over the element by moonlight.",
        listOf(amount(def = 0.8f), size("Arc width", 0.45f), f("color", "Color", 0f, 1f, 0.45f, TrackHint.SATURATION), speed("Shimmers / loop", 0, 4, 1), ch("shape", "Shape", 0, "Arch", "Full circle", "Upside down"), scaleBy("radius", "Radius", 0.4f, 1.6f), f("second", "Second bow", 0f, 1f, 0.32f)),
        field(300) {
            if (amt <= 0f) return@field null
            val e = elem; val moon = col("color")
            val shape = i("shape"); val outer = p("second")
            val ox = bounds.centerX(); val oy = when (shape) { 1 -> bounds.centerY(); 2 -> bounds.top + bounds.height() * 0.1f; else -> bounds.bottom - bounds.height() * 0.1f }
            val rr = max(bounds.height() * 1.02f, bounds.width() * 0.74f) * p("radius")
            val wd = e * (0.07f + p("size") * 0.12f)
            val colr = p("color")
            val ph = TAU * sp * t
            FieldFn { x, y ->
                val dx = x - ox; val dy = if (shape == 2) oy - y else y - oy
                if (dy > 0f && shape != 1) return@FieldFn 0
                val d = sqrt(dx * dx + dy * dy)
                val q = (d - rr) / wd
                val inner = if (d < rr) 0.13f * sm(rr - wd * 4f, rr, d) else 0f
                // a faint second bow outside, its colors the other way round
                val q2 = (d - rr - wd * 2.1f) / (wd * 0.7f)
                val main = sm(1.05f, 0.25f, abs(q)); val second = sm(1.1f, 0.2f, abs(q2)) * outer
                val fade = if (shape == 1) 1f else sm(0f, e * 0.3f, -dy)
                val a = atan2(-dy, dx)
                val shim = if (sp == 0) 1f else 0.82f + 0.18f * sin(a * 7f - ph)
                val k = cl((main * 0.85f + second + inner) * fade * shim)
                if (k <= 0.006f) return@FieldFn 0
                val v = if (main > second) cl(0.5f + q * 0.5f) else cl(0.5f - q2 * 0.5f)
                val spec = fromHsv(0.78f * (1f - v), 0.8f, 1f)
                val cc = if (main > 0f || second > 0f) mix(moon, spec, colr) else moon
                withA(cc, ink(k * amt))
            }
        },
        colors = listOf(col("color", "Moonlight", 0xFFDDE8FF)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.GLORY_RINGS, "Glory rings", L,
        "Faint colored rings centered behind the element, breathing outward.",
        listOf(amount(def = 0.8f), size("Ring spacing", 0.4f), speed("Rings / loop", -4, 4, 1), ch("shape", "Ring shape", 0, "Round", "Diamond", "Square", "Hexagon"), scaleBy("reach", "Reach", 0.4f, 2f), f("rainbow", "Rainbow", 0f, 1f, 1f, TrackHint.SATURATION)),
        field(300) {
            if (amt <= 0f) return@field null
            val e = elem
            val gap = max(6f, e * (0.12f + p("size") * 0.18f))
            val r0 = min(bounds.width(), bounds.height()) * 0.34f
            val reach = e * 0.95f * p("reach"); val shape = i("shape"); val vivid = p("rainbow")
            val o = anchorAt(0.5f, 0.5f)
            val pale = col("color")
            FieldFn { x, y ->
                val dx = x - o.x; val dy = y - o.y
                val d = when (shape) {
                    1 -> (abs(dx) + abs(dy)) * 0.8f
                    2 -> max(abs(dx), abs(dy)) * 1.1f
                    3 -> max(abs(dx), abs(dx) * 0.5f + abs(dy) * 0.866f) * 1.05f
                    else -> sqrt(dx * dx + dy * dy)
                }
                val env = sm(r0 * 0.6f, r0 * 1.3f, d) * (1f - sm(reach * 0.55f, reach * 1.2f, d))
                val halo = exp(-d * d / (e * e * 0.3f)) * 0.35f
                val v = fr(d / gap - sp * t)
                val band = 0.5f - 0.5f * cos(TAU * v)
                val k = cl(band * sqrt(band) * env * 0.95f + halo)
                if (k <= 0.006f) return@FieldFn 0
                // blue at the inner side of each ring, red at its outer side
                val spec = fromHsv(0.72f - 0.85f * sm(0.18f, 0.82f, v), 0.7f, 1f)
                withA(mix(pale, spec, cl(env * 1.2f) * band * vivid), ink(k * amt))
            }
        },
        colors = listOf(col("color", "Core glow", 0xFFFFF6E0)), blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )

    fx(
        EffectType.HORIZON_FLASH, "Green flash horizon", L,
        "A low sunset glow sweeps along a horizon under the element and flashes green (Flashes: how often per loop).",
        listOf(amount(def = 0.9f), size("Glow height", 0.45f), speed("Flashes / loop", 1, 4, 1), scaleBy("travel", "Sun travel", 0f, 2f), scaleBy("wide", "Sun width", 0.3f, 3f), scaleBy("power", "Flash strength", 0f, 2f)),
        field(300) {
            if (amt <= 0f) return@field null
            val e = elem; val sun = col("color"); val green = col("flash")
            val hy = anchorAt(0.5f, 0.9f).y
            val tall = max(3f, e * (0.08f + p("size") * 0.26f))
            val bx = bounds.centerX()
            val xs = bx + sin(TAU * n * t) * bounds.width() * 0.75f * p("travel")
            val c0 = max(0f, cos(TAU * (n * t - 0.62f)))
            var fl = c0; repeat(3) { fl *= fl }
            val flash = fl * p("power"); val wide = p("wide")
            val line = max(1f, e * 0.012f)
            FieldFn { x, y ->
                val dy = y - hy
                val dx = (x - xs) / (e * 0.55f * wide)
                val hot = exp(-dx * dx)
                val sky = if (dy < 0f) exp(dy / (tall * (0.7f + 0.8f * hot + 0.6f * flash))) else exp(-dy / (tall * 0.4f))
                val edge = exp(-(dy * dy) / (line * line))
                var k = sky * (0.4f + 0.6f * hot) + edge * (0.6f + 0.4f * hot)
                // the flash: a small green cap standing on the horizon
                val cx0 = (x - xs) / (e * 0.3f * wide); val cy0 = (dy + e * 0.03f) / (e * 0.09f)
                val cap = if (dy < line) exp(-(cx0 * cx0 + cy0 * cy0)) * flash else 0f
                k = cl(k + cap * 1.4f)
                if (k <= 0.006f) return@FieldFn 0
                val warm = mix(sun, -1, cl(edge * hot * 0.8f))
                withA(mix(warm, green, cl(flash * (hot * 1.3f + 0.25f) + cap)), ink(k * amt))
            }
        },
        colors = listOf(col("color", "Sunset", 0xFFFF7A2F), col("flash", "Flash", 0xFF39FF88)), blend = ModBlend.BEHIND, clip = false, anchor = "Horizon",
    )

    fx(
        EffectType.ZODIACAL_LIGHT, "Zodiacal cone", L,
        "A tall slanted cone of faint dawn light with glinting dust in it.",
        listOf(amount(def = 0.85f), size("Height", 0.55f), ang("angle", "Lean", 28f), speed("Dust drifts / loop", 0, 3, 1), seed(), scaleBy("width", "Cone width", 0.3f, 2f), f("dust", "Dust", 0f, 1f, 0.3f), ch("way", "Points", 0, "Up", "Down")),
        field(300) {
            if (amt <= 0f) return@field null
            val e = elem; val color = col("color"); val tip = col("tip")
            val a = Math.toRadians(p("angle").toDouble()); val ax = sin(a).toFloat(); val ay = -cos(a).toFloat()
            val bx = bounds.centerX() - ax * e * 0.45f; val by = bounds.bottom + e * 0.1f
            val fat = p("width"); val dust = p("dust"); val down = i("way") == 1; val my2 = bounds.centerY() * 2f
            val len = e * (1f + p("size") * 0.9f)
            val cell = max(4f, e * 0.06f); val dot = max(1f, cell * 0.16f)
            FieldFn { x, y0 ->
                val y = if (down) my2 - y0 else y0
                val ux = x - bx; val uy = y - by
                val s = ux * ax + uy * ay; val v = -ux * ay + uy * ax
                if (s < -e * 0.15f || s > len) return@FieldFn 0
                val f = cl(s / len)
                val wide = e * (0.72f - 0.55f * f) * fat
                val q = v / wide
                val cone = exp(-q * q * q * q * 1.4f - q * q * 0.6f) * (1f - sm(0.6f, 1f, f)) * sm(-e * 0.15f, e * 0.32f, s)
                if (cone <= 0.004f) return@FieldFn 0
                val gx = v / cell; val gy = s / cell - sp * t
                val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
                val id = if (sp == 0) iy else Math.floorMod(iy, abs(sp))
                var spark = 0f
                if (hash(ix, id) < dust) {
                    val ox = (gx - ix - 0.3f - 0.4f * hash(ix, id, 1)) * cell; val oy = (gy - iy - 0.3f - 0.4f * hash(ix, id, 2)) * cell
                    spark = sm(dot * 1.5f, dot * 0.4f, sqrt(ox * ox + oy * oy))
                }
                withA(mix(mix(color, tip, sm(0.1f, 0.75f, f)), -1, spark), ink(cl(cone * (1.2f + spark * 1.4f)) * amt))
            }
        },
        colors = listOf(col("color", "Base", 0xFFFFE3C4), col("tip", "Tip", 0xFF8FA8FF)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.LANTERN_GLOW, "Lantern swarm glow", L,
        "Soft paper lanterns rise behind the element and light its rim.",
        listOf(amount(def = 0.95f), size("Lantern size", 0.45f), n("count", "Lanterns", 3, 20, 9, TrackHint.PLAIN), speed("Rises / loop", 0, 3, 1), seed(), ch("shape", "Lantern", 0, "Paper", "Box", "Ball"), scaleBy("wide", "Swarm width", 0.3f, 2f), f("rim", "Light on the element", 0f, 1f, 1f)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val e = elem; val color = col("color"); val paper = col("paper")
            val count = i("count"); val shape = i("shape"); val wide = p("wide"); val rim = p("rim")
            val size = max(3f, e * (0.05f + p("size") * 0.1f))
            val low = bounds.bottom + e * 0.3f; val span = bounds.height() + e * 0.65f
            for (k in 0 until count) {
                val q = fr((k + 0.5f * hash(k, 1)) / count + sp * t)
                val side = ((k * 0.618034f + hash(k, 2) * 0.15f) % 1f) - 0.5f
                val x = bounds.centerX() + side * (bounds.width() * 1.7f) * wide + sin(TAU * (sp * t + hash(k, 3))) * e * 0.04f
                val y = low - q * span
                val fade = sm(0f, 0.12f, q) * sm(1f, 0.82f, q) * amt
                if (fade <= 0.01f) continue
                val s = size * (0.65f + 0.7f * hash(k, 4))
                val flick = 0.85f + 0.15f * sin(TAU * (3 * max(1, abs(sp)) * t + hash(k, 5)))
                glowDot(c, p, x, y, s * 2.1f, color, 0.6f * fade * flick)
                p.reset(); p.isAntiAlias = true
                p.shader = RadialGradient(x, y + s * 0.2f, s * 0.9f, intArrayOf(mix(paper, -1, 0.75f), paper, mix(paper, 0xFF7A1E10.toInt(), 0.45f)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
                p.alpha = ink(fade)
                if (shape == 2) c.drawCircle(x, y, s * 0.68f, p)
                else (if (shape == 1) s * 0.06f else s * 0.48f).let { c.drawRoundRect(x - s * 0.55f, y - s * 0.68f, x + s * 0.55f, y + s * 0.68f, it, it, p) }
                p.shader = null
                fill(p, withA(0xFF5A1C14.toInt(), ink(fade * 0.9f)))
                c.drawRect(x - s * 0.3f, y - s * 0.82f, x + s * 0.3f, y - s * 0.62f, p)
                c.drawRect(x - s * 0.3f, y + s * 0.62f, x + s * 0.3f, y + s * 0.82f, p)
            }
            val halo = fx.alphaMask(ctx.layer, max(1.5f, e * 0.035f))
            val breathe = 0.85f + 0.15f * sin(TAU * sp * t)
            val a = (255f * amt * breathe * rim).toInt().coerceIn(0, 255)
            fx.drawTinted(c, halo, 0f, e * 0.012f, color, a)
            fx.drawTinted(c, halo, 0f, e * 0.012f, color, a)
            ctx.layer.draw(c, 0f, 0f, null)
            true
        },
        colors = listOf(col("color", "Glow", 0xFFFFB040), col("paper", "Paper", 0xFFFF8A3A)), clip = false,
    )

    fx(
        EffectType.BIOLUME_WAKE, "Bioluminescent wake", L,
        "Blue-green sparks glitter around the outline as a wave of light runs round it, like disturbed plankton.",
        listOf(amount(def = 0.95f), size("Reach", 0.5f), speed("Waves / loop", -4, 4, 1), seed(), n("waves", "Waves around", 1, 8, 2, TrackHint.PLAIN), scaleBy("grain", "Spark size", 0.5f, 3f), scaleBy("glow", "Glow", 0f, 2f)),
        pass {
            if (amt <= 0f) return@pass null
            val v = wakeV(); val c1 = col("color"); val c2 = col("other")
            val reach = v[0]; val cell = v[1]
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = reach * 1.5f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val dd = d[i]
                    if (A(src[i]) >= 128 || dd >= reach * 1.4f) continue
                    val turn = turnsOf(y + 0.5f - bounds.centerY(), x + 0.5f - bounds.centerX())
                    val q = fr(turn * v[4] - v[2])
                    val wake = q * q
                    val gx = floor(x / cell); val gy = floor(y / cell)
                    val h1 = hash(gx.toInt(), gy.toInt())
                    var spark = 0f
                    if (h1 > 0.4f) {
                        val ox = x + 0.5f - (gx + 0.3f + 0.4f * hash(gx.toInt(), gy.toInt(), 1)) * cell
                        val oy = y + 0.5f - (gy + 0.3f + 0.4f * hash(gx.toInt(), gy.toInt(), 2)) * cell
                        spark = sm(cell * 0.46f, cell * 0.1f, sqrt(ox * ox + oy * oy)) * (1f - sm(reach * 0.5f, reach * 1.3f, dd))
                    }
                    val glow = exp(-dd / (reach * 0.25f)) * (0.2f + 0.8f * wake)
                    val k = cl(glow * 0.85f * v[5] + spark * (0.12f + 1.1f * wake)) * v[3]
                    if (k > 0.006f) dst[i] = withA(mix(mix(c1, c2, cl(dd / reach)), -1, cl(spark * wake * 0.8f)), ink(k))
                }
            }
        },
        colors = listOf(col("color", "Near", 0xFF38FFD0), col("other", "Far", 0xFF2E7BFF)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.IRIDESCENT_CLOUD, "Iridescent cloud", L,
        "Mother-of-pearl colored wisps drift behind the element.",
        listOf(amount(def = 0.9f), size("Cloud size", 0.5f), speed("Drifts / loop", 0, 3, 1), seed(), scaleBy("bands", "Color bands", 0f, 3f), scaleBy("vivid", "Color strength", 0f, 3f), scaleBy("stretch", "Stretch", 0.3f, 3f)),
        field(220) {
            if (amt <= 0f) return@field null
            val e = elem
            val sc = max(5f, e * 0.3f)
            val reach = e * (0.62f + p("size") * 0.45f)
            val bx = bounds.centerX(); val by = bounds.centerY()
            val tone = col("color"); val bands = p("bands"); val vivid = p("vivid"); val flat = p("stretch"); val pale = 1f - vivid
            FieldFn { x, y ->
                val dx = (x - bx) / reach; val dy = (y - by) / (reach * 0.85f)
                val env = 1f - sm(0.45f, 1.1f, sqrt(dx * dx + dy * dy))
                if (env <= 0f) return@FieldFn 0
                val px = (x - bx) / sc; val py = (y - by) / sc
                val qx = loopNoise(px, py, sp, 0.7f, 3); val qy = loopNoise(px + 5.2f, py + 1.3f, sp, 0.7f, 5)
                val nz = fbm(px * 0.8f + qx * 2.2f, py * 1.7f * flat + qy * 2.2f, 7)
                val d = sm(0.34f, 0.72f, nz) * sm(0f, 0.45f, env)
                if (d <= 0.01f) return@FieldFn 0
                val hue = nz * 9f * bands + qx * 2.5f
                val r = 0.78f + 0.22f * pale + 0.22f * vivid * cos(TAU * hue); val g = 0.8f + 0.2f * pale + 0.2f * vivid * cos(TAU * (hue + 0.34f)); val b = 0.84f + 0.16f * pale + 0.16f * vivid * cos(TAU * (hue + 0.67f))
                val shine = 1f - sm(0f, 0.035f, abs(nz - 0.55f))
                rgb(ink(cl(d * 0.92f + shine * 0.3f * env) * amt), r * rf(tone) + shine * 0.2f, g * gf(tone) + shine * 0.2f, b * bf(tone) + shine * 0.2f)
            }
        },
        colors = listOf(col("color", "Tint", 0xFFFFFFFF)), blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )

    fx(
        EffectType.SUN_GLADE, "Sun glade path", L,
        "A shimmering path of glitter runs down from the element like the sun on water.",
        listOf(amount(def = 0.95f), size("Path width", 0.45f), speed("Glints / loop", 0, 4, 1), seed(), ch("way", "Runs", 0, "Down", "Up", "Left", "Right"), scaleBy("length", "Path length", 0.3f, 2f), scaleBy("dash", "Glitter size", 0.6f, 3f)),
        field(320) {
            if (amt <= 0f) return@field null
            val e = elem; val color = col("color")
            val y0 = bounds.bottom - bounds.height() * 0.16f
            val bx = bounds.centerX(); val way = i("way"); val cy0 = bounds.centerY()
            val top0 = bounds.top + bounds.height() * 0.16f; val left0 = bounds.left + bounds.width() * 0.16f; val right0 = bounds.right - bounds.width() * 0.16f
            val row = max(2.5f, e * 0.036f) * p("dash")
            val w0 = e * (0.08f + p("size") * 0.28f)
            val len = e * 1.3f * p("length")
            FieldFn { x, y ->
                val dd = when (way) { 1 -> top0 - y; 2 -> left0 - x; 3 -> x - right0; else -> y - y0 }
                val ax = if (way >= 2) y - cy0 else x - bx
                if (dd < 0f) return@FieldFn 0
                val hw = w0 + dd * 0.38f
                val dx = abs(ax)
                if (dx > hw * 1.6f) return@FieldFn 0
                val fade = (1f - sm(len * 0.55f, len * 1.4f, dd)) * sm(0f, e * 0.06f, dd)
                // rows of dashes rolling toward the viewer, a whole set of 8 rows per turn
                val rv = dd / row - 8f * sp * t
                val iy = floor(rv).toInt()
                val id = Math.floorMod(iy, 8)
                val cw = row * 4.2f
                val cxv = ax / cw + hash(id, 1)
                val ix = floor(cxv).toInt()
                val tw = sin(TAU * (max(1, abs(sp)) * t + hash(ix, id, 2)))
                val long = (0.18f + 0.28f * hash(ix, id, 3)) * (0.55f + 0.45f * tw)
                val glint = sm(long, long * 0.5f, abs(cxv - ix - 0.5f)) * sm(0.48f, 0.2f, abs(rv - iy - 0.5f))
                val side = 1f - sm(0.5f, 1.35f, dx / hw)
                val sheen = (1f - sm(0f, 1.1f, dx / hw)) * 0.3f
                val k = cl((glint * side * 1.2f + sheen) * fade)
                if (k <= 0.006f) 0 else withA(mix(color, -1, cl(glint * (1f - dx / hw) * max(0f, tw))), ink(k * amt))
            }
        },
        colors = listOf(col("color", "Glitter", 0xFFFFC547)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.EMBER_UPLIGHT, "Ember updraft light", L,
        "Glowing motes rise from a fire below and warm the lower edge.",
        listOf(amount(def = 0.9f), size("Mote size", 0.4f), n("count", "Motes", 6, 80, 30, TrackHint.PLAIN), speed("Rises / loop", 1, 4, 1), seed(), scaleBy("wide", "Spread", 0.2f, 2.5f), scaleBy("sway", "Sway", 0f, 4f), scaleBy("fire", "Fire glow", 0f, 1.2f)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val e = elem; val color = col("color"); val hot = col("hot")
            val flick = 0.88f + 0.12f * tnoise(3 * n, 0.4f)
            val fire = p("fire"); val wide = p("wide"); val sway = p("sway")
            val bx = bounds.centerX(); val base = bounds.bottom + e * 0.14f
            // the fire's glow below, behind the element
            c.save(); c.translate(bx, base); c.scale(1f, 0.55f)
            glowDot(c, p, 0f, 0f, e * 0.8f, color, 0.85f * amt * flick * fire)
            c.restore()
            // the element, its lower part warmed
            val save = c.saveLayer(null, null)
            ctx.layer.draw(c, 0f, 0f, null)
            p.reset()
            p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            p.shader = LinearGradient(0f, bounds.bottom, 0f, bounds.top + bounds.height() * 0.4f,
                intArrayOf(withA(color, ink(0.9f * amt * flick * fire)), withA(color, ink(0.35f * amt * flick * fire)), withA(color, 0)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            c.drawRect(bounds.left - e, bounds.top - e, bounds.right + e, bounds.bottom + e, p)
            p.shader = null; p.xfermode = null
            c.restoreToCount(save)
            val r = max(1.2f, e * (0.008f + p("size") * 0.028f))
            val span = bounds.height() * 0.9f + e * 0.14f
            for (k in 0 until i("count")) {
                val q = fr(hash(k, 1) + sp * t)
                val x = bx + (hash(k, 2) - 0.5f) * bounds.width() * 1.25f * wide + sin(TAU * (q * 1.5f + hash(k, 3))) * e * 0.05f * sway
                val y = base + e * 0.06f - q * span * (0.55f + 0.45f * hash(k, 4))
                val k0 = sm(0f, 0.08f, q) * (1f - q * q) * amt
                val sz = r * (0.6f + 0.8f * hash(k, 5)) * (1f - 0.4f * q)
                glowDot(c, p, x, y, sz * 3.2f, color, k0 * 0.8f)
                c.drawCircle(x, y, sz, fill(p, withA(mix(hot, color, q), ink(k0))))
            }
            true
        },
        colors = listOf(col("color", "Fire light", 0xFFFF6A1A), col("hot", "Hot mote", 0xFFFFF0A0)), clip = false,
    )

    fx(
        EffectType.TWILIGHT_WEDGE, "Twilight wedge", L,
        "Layered dusk bands of color fan out from below the element.",
        listOf(amount(def = 0.9f), size("Spread", 0.55f), speed("Bands / loop", -3, 3, 1), ang("angle", "Direction", 0f), scaleBy("band", "Band width", 0.4f, 2.5f), f("blend", "Soft bands", 0f, 1f, 0f, TrackHint.SOFTNESS)),
        field(280) {
            if (amt <= 0f) return@field null
            val e = elem
            val o = anchorAt(0.5f, 1.02f)
            val spread = 0.6f + p("size") * 0.9f
            val gap = max(4f, e * 0.2f) * p("band"); val start = 0.78f * (1f - p("blend"))
            val an = Math.toRadians(p("angle").toDouble()); val ca = cos(an).toFloat(); val sa = sin(an).toFloat()
            val cols = intArrayOf(col("a"), col("b"), col("c"), col("d"))
            val reach = e * 1.55f
            FieldFn { x, y ->
                val ux = x - o.x; val uy = o.y - y
                val dx = ux * ca - uy * sa; val up = uy * ca + ux * sa
                val ang = abs(atan2(dx, up))
                if (ang > spread + 0.15f) return@FieldFn 0
                val d = sqrt(dx * dx + up * up)
                val edge = sm(spread + 0.12f, spread - 0.12f, ang)
                val fade = 1f - sm(reach * 0.55f, reach, d)
                val v = d / gap - 4f * sp * t
                val i = floor(v).toInt()
                val f = v - i
                val cc = mix(cols[Math.floorMod(i, 4)], cols[Math.floorMod(i + 1, 4)], sm(start, 1f, f))
                val k = cl(edge * fade * (0.95f - 0.3f * f))
                if (k <= 0.006f) 0 else withA(cc, ink(k * amt))
            }
        },
        colors = listOf(col("a", "Band 1", 0xFFFFD166), col("b", "Band 2", 0xFFFF6F59), col("c", "Band 3", 0xFFB5489F), col("d", "Band 4", 0xFF3E3A8C)),
        blend = ModBlend.BEHIND, clip = false, anchor = "Source",
    )
}
