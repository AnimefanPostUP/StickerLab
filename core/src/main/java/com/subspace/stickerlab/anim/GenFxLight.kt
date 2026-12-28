package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import com.subspace.stickerlab.data.FLAME_DIR
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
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

// native (Rust) ports of passes below: app/src/main/rust/src/passes_fire.rs
private const val NP_POWER_AURA = 211
private const val NP_RAINBOW_GLOW = 212

/** The layer, then its bright parts (above [th]) tinted by [tr]/[tg]/[tb], blurred by [r] px and added [a] strong. */
private fun Gx.glowBright(c: Canvas, p: Paint, th: Float, r: Float, a: Float, tr: Float = 1f, tg: Float = 1f, tb: Float = 1f) {
    ctx.layer.draw(c, 0f, 0f, null)
    val k = 1f / (1f - th).coerceAtLeast(0.05f); val off = -th * k * 255f
    val s = fx.tempSurface()
    p.reset(); p.isFilterBitmap = true
    p.colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(k * tr, 0f, 0f, 0f, off * tr, 0f, k * tg, 0f, 0f, off * tg, 0f, 0f, k * tb, 0f, off * tb, 0f, 0f, 0f, 1f, 0f)))
    ctx.layer.draw(s.canvas, 0f, 0f, p)
    val bl = fx.blurred(s.finish(), r, true, true)
    p.reset(); p.isFilterBitmap = true; p.blendMode = BlendMode.PLUS
    p.alpha = (cl(a) * 255).toInt()
    bl.draw(c, 0f, 0f, p)
    if (a > 1f) { p.alpha = (cl(a - 1f) * 255).toInt(); bl.draw(c, 0f, 0f, p) }
}

/**
 * A color setting as r, g, b (0..1). While it is as added ([def]) the exact numbers the effect has
 * always used ([r], [g], [b]) are given, which the 8 bits of a color cannot hold.
 */
fun Gx.tintOf(key: String, def: Int, r: Float, g: Float, b: Float): FloatArray {
    val c = col(key)
    return if (c == def) floatArrayOf(r, g, b) else floatArrayOf(rf(c), gf(c), bf(c))
}

/** Halftone shadow: whether the place [fx], [fy] (−0.5..0.5 in its screen cell) is inked. */
private fun halftoneInk(shape: Int, fx: Float, fy: Float, fill: Float): Boolean = when (shape) {
    1 -> max(abs(fx), abs(fy)) < fill * 0.886f
    2 -> abs(fx) < fill * 0.7f
    3 -> abs(fx) + abs(fy) < fill * 1.25f
    4 -> (abs(fx) < fill * 0.35f && abs(fy) < fill * 1.2f) || (abs(fy) < fill * 0.35f && abs(fx) < fill * 1.2f)
    else -> sqrt(fx * fx + fy * fy) < fill
}

/** Firelight and underlight: 0 (far) .. 1 (at the light) for the side the light comes from (0 below, 1 above, 2 left, 3 right). */
fun Gx.litFrom(from: Int, x: Float, y: Float): Float = when (from) {
    1 -> 1f - cl((y - bounds.top) / bounds.height().coerceAtLeast(1f))
    2 -> 1f - cl((x - bounds.left) / bounds.width().coerceAtLeast(1f))
    3 -> cl((x - bounds.left) / bounds.width().coerceAtLeast(1f))
    else -> cl((y - bounds.top) / bounds.height().coerceAtLeast(1f))
}

/** Where the candle flame is now: the anchor, moved about by "Flame moves". */
fun Gx.candleAt(): Pair<Float, Float> {
    val s = p("sway")
    return if (s <= 0f) cx to cy
    else cx + s * 0.08f * u * sin(TAU * sp * t) to cy + s * 0.04f * u * sin(TAU * 2 * sp * t + 1f)
}

/** Dappled light: the noise values between which shade turns into sun. */
fun Gx.dappleEdges(): Pair<Float, Float> {
    val shift = (p("cover") - 0.5f) * 0.4f; val wide = (p("soft") - 1f) * 0.059f
    return 0.5f - shift - wide to 0.62f - shift + wide
}

/** Camera flash: how bright the flash is now. */
fun Gx.flashNow(): Float {
    val rate = 12f / p("fade")
    var k = exp(-fr(n * t) * rate)
    if (i("pattern") == 1) k = max(k, exp(-fr(n * t - 0.18f) * rate))
    return k * amt
}

/** Light effects of the fourth set. */
fun GenReg.lightFx() {
    val L = EffectGroup.LIGHT
    fx(
        EffectType.BLOOM, "Bloom", L, "Bright parts bleed light into a soft glow.",
        listOf(f("threshold", "Threshold", 0f, 0.95f, 0.6f, TrackHint.EXPOSURE), f("amount", "Strength", 0f, 2f, 1f), f("radius", "Radius", 0f, 1f, 0.4f, TrackHint.SOFTNESS), speed("Pulses", 0, 8, 0)),
        draw { c, p ->
            val a = amt * (if (sp == 0) 1f else 0.5f + 0.5f * pulse())
            val cc = col("color")
            glowBright(c, p, p("threshold"), 1f + p("radius") * 0.06f * u, a, rf(cc), gf(cc), bf(cc)); true
        },
        colors = listOf(col("color", "Glow tint", 0xFFFFFFFF)), clip = false,
    )
    fx(
        EffectType.HALATION, "Halation", L, "The red-orange halo film gets around bright highlights.",
        listOf(f("threshold", "Threshold", 0f, 0.95f, 0.55f, TrackHint.EXPOSURE), amount(def = 0.8f), f("radius", "Radius", 0f, 1f, 0.3f, TrackHint.SOFTNESS)),
        draw { c, p ->
            val cc = tintOf("color", 0xFFFF591F.toInt(), 1f, 0.35f, 0.12f)
            glowBright(c, p, p("threshold"), 1f + p("radius") * 0.03f * u, amt, cc[0], cc[1], cc[2]); true
        },
        colors = listOf(col("color", "Halo color", 0xFFFF591F)), clip = false,
    )
    fx(
        EffectType.DISCO_LIGHTS, "Disco lights", L, "Colored spotlights sweeping over the element.",
        listOf(amount(def = 0.7f), n("count", "Lights", 1, 8, 5, TrackHint.PLAIN), size("Spot size", 0.4f), speed("Sweeps", 1, 4, 1),
            ch("palette", "Colors", 0, "Rainbow", "My two colors"), ch("move", "Movement", 0, "Sweep", "Circle", "Side to side")),
        k = field(160) {
            val nc = i("count"); val bw = bounds.width(); val bh = bounds.height(); val r0 = (0.15f + p("size") * 0.4f) * rad
            val move = i("move")
            val px = FloatArray(nc) {
                when (move) {
                    1 -> cx + bw * 0.4f * cos(TAU * (sp * t + it / nc.toFloat()))
                    2 -> cx + bw * 0.45f * sin(TAU * (sp * t + it / nc.toFloat()))
                    else -> cx + bw * 0.45f * sin(TAU * ((1 + it % 2) * sp * t + it * 0.37f))
                }
            }
            val py = FloatArray(nc) {
                when (move) {
                    1 -> cy + bh * 0.4f * sin(TAU * (sp * t + it / nc.toFloat()))
                    2 -> cy + bh * 0.8f * ((it + 0.5f) / nc - 0.5f)
                    else -> cy + bh * 0.45f * cos(TAU * ((1 + (it + 1) % 2) * sp * t + it * 0.61f))
                }
            }
            val own = i("palette") == 1
            val cr = IntArray(nc) { if (own) col(if (it % 2 == 0) "a" else "b") else fromHsv(it / nc.toFloat(), 0.9f, 1f) }
            FieldFn { x, y ->
                var r = 0f; var g = 0f; var b = 0f
                for (k in 0 until nc) {
                    val e = exp(-((x - px[k]) * (x - px[k]) + (y - py[k]) * (y - py[k])) / (r0 * r0))
                    r += rf(cr[k]) * e; g += gf(cr[k]) * e; b += bf(cr[k]) * e
                }
                rgb(255, r * amt, g * amt, b * amt)
            }
        },
        colors = listOf(col("a", "Color 1 (my colors)", 0xFFFF2D7A), col("b", "Color 2 (my colors)", 0xFF2AD4FF)), blend = ModBlend.ADD,
    )
    fx(
        EffectType.POLICE_LIGHTS, "Police lights", L, "Red and blue lights flashing from either side.",
        listOf(amount(def = 0.7f), speed("Flashes", 1, 8, 2), ch("layout", "Sides", 0, "Left and right", "Top and bottom"),
            ch("pattern", "Pattern", 0, "Double flash", "Single flash", "Smooth sweep")),
        k = field(120) {
            val beat = step(n * 4); val sub = fr(fr(t) * n * 4f)
            val pat = i("pattern")
            val dbl = if (pat == 1) { if (sub < 0.5f) 1f else 0.15f } else if (sub < 0.2f || (sub > 0.35f && sub < 0.55f)) 1f else 0.15f
            var left = if (beat % 2 == 0) dbl else 0.08f; var right = if (beat % 2 == 1) dbl else 0.08f
            if (pat == 2) { left = 0.54f + 0.46f * cos(TAU * n * t); right = 0.54f - 0.46f * cos(TAU * n * t) }
            val down = i("layout") == 1
            val fl = if (down) frame.top else frame.left; val fw = (if (down) frame.height() else frame.width()).coerceAtLeast(1f)
            val c1 = tintOf("left", 0xFFFF141A.toInt(), 1f, 0.08f, 0.1f); val c2 = tintOf("right", 0xFF1A4DFF.toInt(), 0.1f, 0.3f, 1f)
            FieldFn { x, y ->
                val k = ((if (down) y else x) - fl) / fw
                val lr = left * exp(-k * k * 4f) * amt; val rb = right * exp(-(1f - k) * (1f - k) * 4f) * amt
                val a = cl(max(lr, rb))
                rgb((a * 200).toInt(), lr * c1[0] + rb * c2[0], lr * c1[1] + rb * c2[1], lr * c1[2] + rb * c2[2])
            }
        },
        colors = listOf(col("left", "First light", 0xFFFF141A), col("right", "Second light", 0xFF1A4DFF)), blend = ModBlend.ADD,
    )
    fx(
        EffectType.NEON_FLICKER, "Neon flicker", L, "A neon-sign glow that buzzes and drops out now and then.",
        listOf(f("amount", "Glow", 0f, 2f, 1f), size("Glow size", 0.4f), speed("Flickers / loop", 1, 24, 8), seed(), f("drop", "Drop-outs", 0f, 1f, 0.5f, TrackHint.STROBE)),
        draw { c, p ->
            val st = step(n); val r0 = hash(st, 1)
            val drop = p("drop")
            val on = if (r0 < drop * 0.3f) 0.1f else if (r0 < drop * 0.6f) 0.55f else 1f
            val mask = fx.alphaMask(ctx.layer, 1f + p("size") * 0.05f * u)
            val other = col("color2")
            val g = if (A(other) > 0 && hash(st, 2) < 0.5f) other else col("color")
            fx.drawTintedTimes(c, mask, g, amt * on) { (it * 255).toInt() }
            val k = 0.45f + 0.65f * on
            p.reset(); p.isFilterBitmap = true
            p.colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(k, 0f, 0f, 0f, 0f, 0f, k, 0f, 0f, 0f, 0f, 0f, k, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
            ctx.layer.draw(c, 0f, 0f, p); true
        },
        colors = listOf(col("color", "Glow color", 0xFFFF3EA5), col("color2", "Jumps to (see-through = off)", 0x0029F2FF)), clip = false,
    )
    fx(
        EffectType.CANDLELIGHT, "Candlelight", L, "Warm, flickering light falling off around the flame (the anchor).",
        listOf(amount(def = 0.7f), f("radius", "Reach", 0.2f, 2f, 1f, TrackHint.WIDTH), speed("Flicker", 1, 8, 3),
            f("shade", "Darkness around", 0f, 1f, 0.55f), f("sway", "Flame moves", 0f, 1f, 0f, TrackHint.WIDTH),
            f("stretch", "Glow shape (wide to tall)", -1f, 1f, 0f, TrackHint.HEIGHT)),
        k = recolor {
            val fl = 0.85f + 0.15f * tnoise(n, 0.3f); val warm = col("color"); val rr = p("radius") * rad * fl
            val low = 1f - p("shade"); val at = candleAt(); val sy = 2f.pow(-p("stretch"))
            PixFn { c, x, y ->
                val dx = x - at.first; val dy = (y - at.second) * sy
                val f = exp(-sqrt(dx * dx + dy * dy) / rr)
                val k = lerp(1f, low + 0.75f * f * fl, amt)
                rgb(A(c), rf(c) * k + rf(warm) * f * 0.25f * amt, gf(c) * k + gf(warm) * f * 0.2f * amt, bf(c) * k * (1f - 0.2f * amt) + bf(warm) * f * 0.1f * amt)
            }
        },
        colors = listOf(col("color", "Flame color", 0xFFFFA040)), anchor = "Flame",
    )
    fx(
        EffectType.GLINTS, "Glints", L, "Star-shaped glints twinkling on the brightest spots.",
        listOf(n("count", "Glints", 1, 24, 6, TrackHint.PLAIN), size("Glint size", 0.3f), speed("Twinkles", 1, 8, 2), seed(),
            ch("shape", "Shape", 0, "4-point star", "6-point star", "Cross flare", "Ring", "Heart"), ang("turn", "Turn", 0f),
            f("threshold", "Only above brightness", 0f, 0.95f, 0.55f, TrackHint.EXPOSURE), b("rainbow", "Colorful", false)),
        draw { c, p ->
            val src = fx.readPixels(ctx.layer)
            val cnt = i("count"); val sz = (0.02f + p("size") * 0.1f) * u; val glint = col("color")
            val path = Path(); var found = 0; var k = 0
            val shape = i("shape"); val turn = p("turn"); val least = p("threshold"); val rainbow = p("rainbow") > 0.5f
            while (found < cnt && k < cnt * 40) {
                val x = bounds.left + hash(k, 1) * bounds.width(); val y = bounds.top + hash(k, 2) * bounds.height()
                val v = at(src, x.toInt(), y.toInt())
                k++
                if (A(v) < 200 || lum(v) < least) continue
                val ph = fr(sp * t + hash(k, 3))
                val s = sz * sin(PIF * ph).pow(2)
                if (s > 0.5f) {
                    val tint = if (rainbow) fromHsv(hash(found, 4), 0.55f, 1f, A(glint)) else glint
                    c.save()
                    if (turn != 0f) c.rotate(turn, x, y)
                    path.reset()
                    when (shape) {
                        1 -> Shapes.star(path, x, y, s, 6, 0.14f)
                        2 -> {
                            path.addOval(x - s * 1.8f, y - s * 0.07f, x + s * 1.8f, y + s * 0.07f, Path.Direction.CW)
                            path.addOval(x - s * 0.07f, y - s * 0.9f, x + s * 0.07f, y + s * 0.9f, Path.Direction.CW)
                        }
                        3 -> { path.addCircle(x, y, s * 0.7f, Path.Direction.CW); path.addCircle(x, y, s * 0.55f, Path.Direction.CCW) }
                        4 -> Shapes.heart(path, x, y, s * 0.8f)
                        else -> {
                            path.moveTo(x, y - s); path.lineTo(x + s * 0.12f, y - s * 0.12f); path.lineTo(x + s, y); path.lineTo(x + s * 0.12f, y + s * 0.12f)
                            path.lineTo(x, y + s); path.lineTo(x - s * 0.12f, y + s * 0.12f); path.lineTo(x - s, y); path.lineTo(x - s * 0.12f, y - s * 0.12f); path.close()
                        }
                    }
                    fill(p, tint); c.drawPath(path, p)
                    c.drawCircle(x, y, s * 0.15f, p)
                    c.restore()
                }
                found++
            }
            true
        },
        colors = listOf(col("color", "Glint color", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.WINDOW_LIGHT, "Window light", L, "Sunlight through a window falling across, panes and all (Drifts: the light slides).",
        listOf(amount(def = 0.5f), ang("angle", "Slant", 25f), size("Pane size", 0.4f), speed("Drifts", 0, 4, 0),
            ch("panes", "Window", 0, "Panes", "Upright blinds", "Level blinds", "Round window", "Arched window"),
            f("bar", "Frame thickness", 0.2f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("soft", "Edge softness", 0.2f, 5f, 1f, TrackHint.SOFTNESS, "×%.2f")),
        k = field(160) {
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val pw = (0.1f + p("size") * 0.3f) * u; val warm = col("color")
            val kind = i("panes"); val lo = 0.04f * p("bar"); val hi = 0.08f * p("bar"); val e = (p("soft") - 1f) * 0.2f * pw
            FieldFn { x, y ->
                val uu = (x - cx) * ca + (y - cy) * sa + pw * sp * t; val vv = -(x - cx) * sa + (y - cy) * ca
                val still = uu - pw * sp * t
                val inside = when (kind) {
                    3 -> sm(pw * 1.8f + e, pw * 1.6f - e, sqrt(still * still + vv * vv))
                    4 -> {
                        // a half circle on top of an upright rectangle
                        val above = max(0f, -0.4f * pw - vv)
                        sm(pw * 1.6f + e, pw * 1.35f - e, sqrt(still * still + above * above)) * sm(pw * 1.8f + e, pw * 1.5f - e, vv)
                    }
                    else -> sm(pw * 2.2f + e, pw * 1.8f - e, abs(still)) * sm(pw * 1.6f + e, pw * 1.3f - e, abs(vv))
                }
                val pane = when (kind) {
                    1 -> sm(lo * 2, hi * 2, 0.5f - abs(fr(uu / (pw * 0.5f)) - 0.5f))
                    2 -> sm(lo * 2, hi * 2, 0.5f - abs(fr((vv + pw * sp * t) / (pw * 0.5f)) - 0.5f))
                    else -> sm(lo, hi, abs(fr(uu / pw) - 0.5f).let { 0.5f - it }) * sm(lo, hi, 0.5f - abs(fr(vv / pw) - 0.5f))
                }
                val k = inside * pane * amt
                rgb((k * 255).toInt(), rf(warm) * k, gf(warm) * k, bf(warm) * k)
            }
        },
        colors = listOf(col("color", "Light color", 0xFFFFE6B0)), blend = ModBlend.ADD,
    )
    fx(
        EffectType.FIRELIGHT, "Firelight", L, "Orange light flickering up from a fire below.",
        listOf(amount(def = 0.7f), speed("Flicker", 1, 8, 3), ch("from", "Fire is", 0, "Below", "Above", "Left", "Right"),
            f("reach", "Reach", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f")),
        k = recolor {
            val fire = col("color"); val from = i("from"); val curve = 1.5f / p("reach")
            val fl = 0.75f + 0.25f * tnoise(n, 0.1f)
            PixFn { c, x, y ->
                val k = litFrom(from, x.toFloat(), y.toFloat()).pow(curve) * (fl + 0.08f * sin(TAU * ((if (from >= 2) y else x) / u * 3f + 2 * sp * t)))
                val dim = lerp(1f, 0.55f + 0.35f * k, amt)
                rgb(A(c), rf(c) * dim + rf(fire) * k * 0.4f * amt, gf(c) * dim + gf(fire) * k * 0.3f * amt, bf(c) * dim * 0.9f + bf(fire) * k * 0.1f * amt)
            }
        },
        colors = listOf(col("color", "Fire color", 0xFFFF7A1A)),
    )
    fx(
        EffectType.AURA, "Aura", L, "Waves of colored light pulsing outward from the outline.",
        listOf(amount(def = 0.8f), size("Reach", 0.5f), speed("Waves", 1, 8, 1), b("rainbow", "Rainbow", false),
            n("waves", "Rings at once", 1, 6, 3, TrackHint.PLAIN), f("rise", "Rise like heat", 0f, 1f, 0f, TrackHint.HEIGHT)),
        draw { c, _ ->
            val reach = (0.01f + p("size") * 0.08f) * u; val base = col("color"); val outer = col("color2"); val rb = p("rainbow") > 0.5f
            val rings = i("waves").coerceAtLeast(1); val rise = p("rise") * reach * 2f
            for (k in 0 until rings) {
                val q = fr(sp * t + k / rings.toFloat())
                val mask = fx.alphaMask(ctx.layer, 1f + q * reach)
                val cc = if (rb) fromHsv(q + k / rings.toFloat(), 0.8f, 1f) else if (A(outer) > 0) mix(base, outer, q) else base
                fx.drawTinted(c, mask, 0f, -q * rise, cc, ((1f - q) * amt * 255).toInt())
            }
            true
        },
        colors = listOf(col("color", "Aura color", 0xFF7DF9FF), col("color2", "Outer color (see-through = off)", 0x00FF3EA5)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.POWER_AURA, "Power-up aura", L, "Streaks of energy rising around the outline, anime power-up style.",
        listOf(amount(def = 0.9f), size("Reach", 0.5f), speed("Rises", 1, 8, 2), seed(),
            f("streak", "Streak width", 0.3f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), f("stretch", "Streak length", 0.3f, 4f, 1f, TrackHint.HEIGHT, "×%.2f"),
            f("fill", "Fill between streaks", 0f, 1f, 0.35f)) + dir(),
        k = pass {
            val reach = 2f + p("size") * 0.12f * u; val cc = col("color"); val colW = 0.012f * u * p("streak"); val sl = 0.12f * u * p("stretch")
            val core = col("core"); val low = p("fill"); val high = 0.65f - (low - 0.35f)
            val plain = PassFn { src, dst ->
                val dOut = Px.distance(src, w, h, outside = true, cap = reach * 3f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    if (A(src[i]) >= 128) continue
                    val d = dOut[i]; if (d > reach * 2.5f) continue
                    val col0 = floor(x / colW).toInt()
                    val streak = 0.5f + 0.5f * sin(TAU * (y / sl + sp * t + hash(col0)))
                    val k = exp(-d / reach) * (low + high * streak * streak) * amt
                    if (k < 0.02f) continue
                    dst[i] = withA(mix(cc, core, exp(-d / (reach * 0.2f)) * 0.7f), (cl(k) * 255).toInt())
                }
            }
            // the native pass knows only the white core and the usual fill
            if (core == -1 && low == 0.35f) NativePass(NP_POWER_AURA, intArrayOf(seed, cc, sp), floatArrayOf(reach, colW, sl, t, amt), plain) else plain
        },
        colors = listOf(col("color", "Aura color", 0xFFFFD23F), col("core", "Core color", 0xFFFFFFFF)), blend = ModBlend.BEHIND, clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.RAINBOW_GLOW, "Rainbow glow", L, "A glow around the outline in every color, going around.",
        listOf(amount(def = 0.9f), size("Glow size", 0.4f), speed("Turns", -4, 4, 1), n("bands", "Times around", 1, 6, 1, TrackHint.PLAIN),
            ch("mode", "Colors", 0, "Rainbow", "Two colors")),
        k = pass {
            val gs = 1f + p("size") * 0.08f * u
            val bands = i("bands"); val two = i("mode") == 1; val a = col("a"); val b = col("b")
            val plain = PassFn { src, dst ->
                val dOut = Px.distance(src, w, h, outside = true, cap = gs * 4f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    if (A(src[i]) >= 128) continue
                    val k = exp(-dOut[i] / gs) * amt
                    if (k < 0.02f) continue
                    val hue = turnsOf(y - cy, x - cx) * bands + sp * t
                    val alpha = (cl(k) * 255).toInt()
                    dst[i] = if (two) withA(mix(a, b, 0.5f - 0.5f * cos(TAU * hue)), alpha) else fromHsv(hue, 0.85f, 1f, alpha)
                }
            }
            if (bands == 1 && !two) NativePass(NP_RAINBOW_GLOW, intArrayOf(sp), floatArrayOf(gs, amt, cx, cy, t), plain) else plain
        },
        colors = listOf(col("a", "Color 1 (two colors)", 0xFFFF3EA5), col("b", "Color 2 (two colors)", 0xFF29F2FF)),
        blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )
    fx(
        EffectType.SWING_SHADOW, "Swinging lamp shadow", L, "A shadow that swings as if cast by a lamp on a swaying cord.",
        listOf(amount("Swing", 0.6f), f("distance", "Distance", 0f, 1f, 0.4f, TrackHint.WIDTH), f("blur", "Softness", 0f, 1f, 0.3f, TrackHint.SOFTNESS), speed("Swings", 1, 8, 1),
            ang("angle", "Shadow direction", 90f), f("arc", "Swing width", 0f, 180f, 40f, TrackHint.ANGLE, "%.0f°"),
            ch("motion", "Lamp", 0, "Swings", "Circles")),
        draw { c, _ ->
            val turn = if (i("motion") == 1) 360f * fr(sp * t) else amt * p("arc") * sin(TAU * sp * t)
            val a = Math.toRadians((p("angle") + turn).toDouble())
            val d = p("distance") * 0.1f * u
            val mask = fx.alphaMask(ctx.layer, p("blur") * 0.04f * u)
            val sc = col("color")
            fx.drawTinted(c, mask, d * cos(a).toFloat(), d * sin(a).toFloat(), sc, A(sc)); true
        },
        colors = listOf(col("color", "Shadow", 0x99000000)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.PRISM_EDGES, "Prism edges", L, "Rainbow fringes split off the outline, as through a prism (Turns: the split goes around).",
        listOf(amount(def = 0.6f), f("spread", "Spread", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Turns", -4, 4, 1),
            n("colors", "Fringes", 2, 12, 6, TrackHint.PLAIN), ang("angle", "Angle", 0f), ch("split", "Split", 0, "Along a line", "All around")),
        draw { c, _ ->
            val mask = fx.alphaMask(ctx.layer, 0.004f * u)
            val a = TAU * sp * t + Math.toRadians(p("angle").toDouble()).toFloat(); val d = p("spread") * 0.03f * u
            val nc = i("colors").coerceAtLeast(2); val half = (nc - 1) / 2f; val around = i("split") == 1
            for (k in 0 until nc) {
                val o = if (around) d else (k - half) / half * d
                val at = if (around) a + TAU * k / nc else a
                fx.drawTinted(c, mask, o * cos(at), o * sin(at), fromHsv(k / nc.toFloat(), 1f, 1f), (amt * 140).toInt())
            }
            true
        },
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.DAPPLED_LIGHT, "Dappled light", L, "Sun spots through leaves drifting over the element.",
        listOf(amount(def = 0.6f), size("Spot size", 0.4f), speed("Drifts", 1, 4, 1), f("cover", "Sunlit share", 0f, 1f, 0.5f),
            f("soft", "Spot softness", 0.2f, 4f, 1f, TrackHint.SOFTNESS, "×%.2f"), f("shade", "Shade darkness", 0f, 1f, 0.45f)),
        k = recolor {
            val s = (0.05f + p("size") * 0.3f) * u; val warm = col("color")
            val edge = dappleEdges(); val low = 1f - p("shade")
            PixFn { c, x, y ->
                val v = sm(edge.first, edge.second, loopNoise((x - frame.left) / s, (y - frame.top) / s, sp, 1.2f))
                val k = lerp(1f, low + 0.7f * v, amt)
                rgb(A(c), rf(c) * k + rf(warm) * v * 0.12f * amt, gf(c) * k + gf(warm) * v * 0.1f * amt, bf(c) * k)
            }
        },
        colors = listOf(col("color", "Sun color", 0xFFFFE9A8)),
    )
    fx(
        EffectType.CAMERA_FLASH, "Camera flash", L, "Blinding flashes that fade back, like paparazzi.",
        listOf(amount(def = 0.9f), speed("Flashes", 1, 8, 2), f("fade", "Fade time", 0.25f, 4f, 1f, TrackHint.PLAIN, "×%.2f"),
            ch("pattern", "Pattern", 0, "Single", "Double")),
        k = recolor {
            val f = flashNow(); val tint = col("color"); val tr = rf(tint); val tg = gf(tint); val tb = bf(tint)
            if (f < 0.005f) null else PixFn { c, _, _ -> rgb(A(c), rf(c) + f * tr, gf(c) + f * tg, bf(c) + f * tb * 1.05f) }
        },
        colors = listOf(col("color", "Flash color", 0xFFFFFFFF)),
    )
    fx(
        EffectType.UNDERLIGHT, "Horror underlight", L, "Lit from below like a scary story by flashlight (Flicker: the light trembles).",
        listOf(amount(def = 0.8f), speed("Flicker", 0, 8, 0), ch("from", "Light from", 0, "Below", "Above", "Left", "Right"),
            f("lift", "Brightness in the dark", 0f, 1f, 0.2f)),
        k = recolor {
            val tint = col("color"); val from = i("from"); val lift = p("lift")
            val fl = if (sp == 0) 1f else 0.85f + 0.15f * tnoise(n, 0.6f)
            PixFn { c, x, y ->
                val k = litFrom(from, x.toFloat(), y.toFloat())
                val b0 = (lift + 0.95f * k.pow(1.5f)) * fl
                val lit = rgb(255, rf(c) * b0 * (0.6f + 0.4f * rf(tint)), gf(c) * b0 * (0.6f + 0.4f * gf(tint)), bf(c) * b0 * (0.6f + 0.4f * bf(tint)))
                mixRgb(c, lit, amt)
            }
        },
        colors = listOf(col("color", "Light tint", 0xFFB6FF8A)),
    )
    fx(
        EffectType.HALFTONE_SHADOW, "Halftone shadow", L, "A comic-book drop shadow made of dots.",
        listOf(f("distance", "Distance", 0f, 1f, 0.4f, TrackHint.WIDTH), ang("angle", "Direction", 45f), size("Dot size", 0.3f), speed("Wobbles", 0, 8, 0),
            ch("shape", "Pattern", 0, "Dots", "Squares", "Lines", "Diamonds", "Crosses"), ang("grid", "Screen angle", 45f),
            f("fill", "Ink amount", 0.1f, 0.7f, 0.33f, TrackHint.WIDTH)),
        k = pass {
            val shape = i("shape"); val fill = p("fill"); val grid = p("grid")
            val ga = Math.toRadians(grid.toDouble()); val gc = cos(ga).toFloat(); val gs = sin(ga).toFloat()
            val d = p("distance") * 0.06f * u * (if (sp == 0) 1f else 0.8f + 0.2f * sin(TAU * sp * t))
            val a = Math.toRadians(p("angle").toDouble()); val dx = d * cos(a).toFloat(); val dy = d * sin(a).toFloat()
            val s = max(3f, (0.006f + p("size") * 0.025f) * u); val sc = col("color")
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    if (A(at(src, (x - dx).toInt(), (y - dy).toInt())) < 128) continue
                    val rx = if (grid == 45f) (x + y) * 0.7071f / s else (x * gc + y * gs) / s
                    val ry = if (grid == 45f) (x - y) * 0.7071f / s else (x * gs - y * gc) / s
                    if (halftoneInk(shape, fr(rx) - 0.5f, fr(ry) - 0.5f, fill)) dst[y * w + x] = sc
                }
            }
        },
        colors = listOf(col("color", "Dots", 0xFF1B1B3A)), blend = ModBlend.BEHIND, clip = false,
    )
}
