package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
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

/** Light effects of the fourth set. */
fun GenReg.lightFx() {
    val L = ModGroup.LIGHT
    fx(
        ModType.BLOOM, "Bloom", L, "Bright parts bleed light into a soft glow.",
        listOf(f("threshold", "Threshold", 0f, 0.95f, 0.6f, TrackHint.EXPOSURE), f("amount", "Strength", 0f, 2f, 1f), f("radius", "Radius", 0f, 1f, 0.4f, TrackHint.SOFTNESS), speed("Pulses", 0, 8, 0)),
        draw { c, p ->
            val a = amt * (if (sp == 0) 1f else 0.5f + 0.5f * pulse())
            glowBright(c, p, p("threshold"), 1f + p("radius") * 0.06f * u, a); true
        },
        clip = false,
    )
    fx(
        ModType.HALATION, "Halation", L, "The red-orange halo film gets around bright highlights.",
        listOf(f("threshold", "Threshold", 0f, 0.95f, 0.55f, TrackHint.EXPOSURE), amount(def = 0.8f), f("radius", "Radius", 0f, 1f, 0.3f, TrackHint.SOFTNESS)),
        draw { c, p -> glowBright(c, p, p("threshold"), 1f + p("radius") * 0.03f * u, amt, 1f, 0.35f, 0.12f); true },
        clip = false,
    )
    fx(
        ModType.DISCO_LIGHTS, "Disco lights", L, "Colored spotlights sweeping over the element.",
        listOf(amount(def = 0.7f), n("count", "Lights", 1, 8, 5, TrackHint.PLAIN), size("Spot size", 0.4f), speed("Sweeps", 1, 4, 1)),
        k = field(160) {
            val nc = i("count"); val bw = bounds.width(); val bh = bounds.height(); val r0 = (0.15f + p("size") * 0.4f) * rad
            val px = FloatArray(nc) { cx + bw * 0.45f * sin(TAU * ((1 + it % 2) * sp * t + it * 0.37f)) }
            val py = FloatArray(nc) { cy + bh * 0.45f * cos(TAU * ((1 + (it + 1) % 2) * sp * t + it * 0.61f)) }
            val cr = IntArray(nc) { fromHsv(it / nc.toFloat(), 0.9f, 1f) }
            FieldFn { x, y ->
                var r = 0f; var g = 0f; var b = 0f
                for (k in 0 until nc) {
                    val e = exp(-((x - px[k]) * (x - px[k]) + (y - py[k]) * (y - py[k])) / (r0 * r0))
                    r += rf(cr[k]) * e; g += gf(cr[k]) * e; b += bf(cr[k]) * e
                }
                rgb(255, r * amt, g * amt, b * amt)
            }
        },
        blend = ModBlend.ADD,
    )
    fx(
        ModType.POLICE_LIGHTS, "Police lights", L, "Red and blue lights flashing from either side.",
        listOf(amount(def = 0.7f), speed("Flashes", 1, 8, 2)),
        k = field(120) {
            val beat = step(n * 4); val sub = fr(fr(t) * n * 4f)
            val dbl = if (sub < 0.2f || (sub > 0.35f && sub < 0.55f)) 1f else 0.15f
            val left = if (beat % 2 == 0) dbl else 0.08f; val right = if (beat % 2 == 1) dbl else 0.08f
            val fl = frame.left; val fw = frame.width().coerceAtLeast(1f)
            FieldFn { x, _ ->
                val k = (x - fl) / fw
                val lr = left * exp(-k * k * 4f) * amt; val rb = right * exp(-(1f - k) * (1f - k) * 4f) * amt
                val a = cl(max(lr, rb))
                rgb((a * 200).toInt(), lr * 1f + rb * 0.1f, lr * 0.08f + rb * 0.3f, lr * 0.1f + rb * 1f)
            }
        },
        blend = ModBlend.ADD,
    )
    fx(
        ModType.NEON_FLICKER, "Neon flicker", L, "A neon-sign glow that buzzes and drops out now and then.",
        listOf(f("amount", "Glow", 0f, 2f, 1f), size("Glow size", 0.4f), speed("Flickers / loop", 1, 24, 8), seed()),
        draw { c, p ->
            val st = step(n); val r0 = hash(st, 1)
            val on = if (r0 < 0.15f) 0.1f else if (r0 < 0.3f) 0.55f else 1f
            val mask = fx.alphaMask(ctx.layer, 1f + p("size") * 0.05f * u)
            val g = col("color"); var a = amt * on
            while (a > 0f) { fx.drawTinted(c, mask, 0f, 0f, g, (min(1f, a) * 255).toInt()); a -= 1f }
            val k = 0.45f + 0.65f * on
            p.reset(); p.isFilterBitmap = true
            p.colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(k, 0f, 0f, 0f, 0f, 0f, k, 0f, 0f, 0f, 0f, 0f, k, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
            ctx.layer.draw(c, 0f, 0f, p); true
        },
        colors = listOf(col("color", "Glow color", 0xFFFF3EA5)), clip = false,
    )
    fx(
        ModType.CANDLELIGHT, "Candlelight", L, "Warm, flickering light falling off around the flame (the anchor).",
        listOf(amount(def = 0.7f), f("radius", "Reach", 0.2f, 2f, 1f, TrackHint.WIDTH), speed("Flicker", 1, 8, 3)),
        k = recolor {
            val fl = 0.85f + 0.15f * tnoise(n, 0.3f); val warm = col("color"); val rr = p("radius") * rad * fl
            PixFn { c, x, y ->
                val f = exp(-sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / rr)
                val k = lerp(1f, 0.45f + 0.75f * f * fl, amt)
                rgb(A(c), rf(c) * k + rf(warm) * f * 0.25f * amt, gf(c) * k + gf(warm) * f * 0.2f * amt, bf(c) * k * (1f - 0.2f * amt) + bf(warm) * f * 0.1f * amt)
            }
        },
        colors = listOf(col("color", "Flame color", 0xFFFFA040)), anchor = "Flame",
    )
    fx(
        ModType.GLINTS, "Glints", L, "Star-shaped glints twinkling on the brightest spots.",
        listOf(n("count", "Glints", 1, 24, 6, TrackHint.PLAIN), size("Glint size", 0.3f), speed("Twinkles", 1, 8, 2), seed()),
        draw { c, p ->
            val src = fx.readPixels(ctx.layer)
            val cnt = i("count"); val sz = (0.02f + p("size") * 0.1f) * u; val glint = col("color")
            val path = Path(); var found = 0; var k = 0
            while (found < cnt && k < cnt * 40) {
                val x = bounds.left + hash(k, 1) * bounds.width(); val y = bounds.top + hash(k, 2) * bounds.height()
                val v = at(src, x.toInt(), y.toInt())
                k++
                if (A(v) < 200 || lum(v) < 0.55f) continue
                val ph = fr(sp * t + hash(k, 3))
                val s = sz * sin(PIF * ph).pow(2)
                if (s > 0.5f) {
                    path.reset()
                    path.moveTo(x, y - s); path.lineTo(x + s * 0.12f, y - s * 0.12f); path.lineTo(x + s, y); path.lineTo(x + s * 0.12f, y + s * 0.12f)
                    path.lineTo(x, y + s); path.lineTo(x - s * 0.12f, y + s * 0.12f); path.lineTo(x - s, y); path.lineTo(x - s * 0.12f, y - s * 0.12f); path.close()
                    fill(p, glint); c.drawPath(path, p)
                    c.drawCircle(x, y, s * 0.15f, p)
                }
                found++
            }
            true
        },
        colors = listOf(col("color", "Glint color", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        ModType.WINDOW_LIGHT, "Window light", L, "Sunlight through a window falling across, panes and all (Drifts: the light slides).",
        listOf(amount(def = 0.5f), ang("angle", "Slant", 25f), size("Pane size", 0.4f), speed("Drifts", 0, 4, 0)),
        k = field(160) {
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val pw = (0.1f + p("size") * 0.3f) * u; val warm = col("color")
            FieldFn { x, y ->
                val uu = (x - cx) * ca + (y - cy) * sa + pw * sp * t; val vv = -(x - cx) * sa + (y - cy) * ca
                val inside = sm(pw * 2.2f, pw * 1.8f, abs(uu - pw * sp * t)) * sm(pw * 1.6f, pw * 1.3f, abs(vv))
                val pane = sm(0.04f, 0.08f, abs(fr(uu / pw) - 0.5f).let { 0.5f - it }) * sm(0.04f, 0.08f, 0.5f - abs(fr(vv / pw) - 0.5f))
                val k = inside * pane * amt
                rgb((k * 255).toInt(), rf(warm) * k, gf(warm) * k, bf(warm) * k)
            }
        },
        colors = listOf(col("color", "Light color", 0xFFFFE6B0)), blend = ModBlend.ADD,
    )
    fx(
        ModType.FIRELIGHT, "Firelight", L, "Orange light flickering up from a fire below.",
        listOf(amount(def = 0.7f), speed("Flicker", 1, 8, 3)),
        k = recolor {
            val top = bounds.top; val bh = bounds.height().coerceAtLeast(1f); val fire = col("color")
            val fl = 0.75f + 0.25f * tnoise(n, 0.1f)
            PixFn { c, x, y ->
                val k = cl((y - top) / bh).pow(1.5f) * (fl + 0.08f * sin(TAU * (x / u * 3f + 2 * sp * t)))
                val dim = lerp(1f, 0.55f + 0.35f * k, amt)
                rgb(A(c), rf(c) * dim + rf(fire) * k * 0.4f * amt, gf(c) * dim + gf(fire) * k * 0.3f * amt, bf(c) * dim * 0.9f + bf(fire) * k * 0.1f * amt)
            }
        },
        colors = listOf(col("color", "Fire color", 0xFFFF7A1A)),
    )
    fx(
        ModType.AURA, "Aura", L, "Waves of colored light pulsing outward from the outline.",
        listOf(amount(def = 0.8f), size("Reach", 0.5f), speed("Waves", 1, 8, 1), b("rainbow", "Rainbow", false)),
        draw { c, _ ->
            val reach = (0.01f + p("size") * 0.08f) * u; val base = col("color"); val rb = p("rainbow") > 0.5f
            for (k in 0..2) {
                val q = fr(sp * t + k / 3f)
                val mask = fx.alphaMask(ctx.layer, 1f + q * reach)
                val cc = if (rb) fromHsv(q + k / 3f, 0.8f, 1f) else base
                fx.drawTinted(c, mask, 0f, 0f, cc, ((1f - q) * amt * 255).toInt())
            }
            true
        },
        colors = listOf(col("color", "Aura color", 0xFF7DF9FF)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        ModType.POWER_AURA, "Power-up aura", L, "Streaks of energy rising around the outline, anime power-up style.",
        listOf(amount(def = 0.9f), size("Reach", 0.5f), speed("Rises", 1, 8, 2), seed()),
        k = pass {
            val reach = 2f + p("size") * 0.12f * u; val cc = col("color"); val colW = 0.012f * u; val sl = 0.12f * u
            NativePass(NP_POWER_AURA, intArrayOf(seed, cc, sp), floatArrayOf(reach, colW, sl, t, amt)) { src, dst ->
                val dOut = Px.distance(src, w, h, outside = true, cap = reach * 3f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    if (A(src[i]) >= 128) continue
                    val d = dOut[i]; if (d > reach * 2.5f) continue
                    val col0 = floor(x / colW).toInt()
                    val streak = 0.5f + 0.5f * sin(TAU * (y / sl + sp * t + hash(col0)))
                    val k = exp(-d / reach) * (0.35f + 0.65f * streak * streak) * amt
                    if (k < 0.02f) continue
                    dst[i] = withA(mix(cc, 0xFFFFFFFF.toInt(), exp(-d / (reach * 0.2f)) * 0.7f), (cl(k) * 255).toInt())
                }
            }
        },
        colors = listOf(col("color", "Aura color", 0xFFFFD23F)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        ModType.RAINBOW_GLOW, "Rainbow glow", L, "A glow around the outline in every color, going around.",
        listOf(amount(def = 0.9f), size("Glow size", 0.4f), speed("Turns", -4, 4, 1)),
        k = pass {
            val gs = 1f + p("size") * 0.08f * u
            NativePass(NP_RAINBOW_GLOW, intArrayOf(sp), floatArrayOf(gs, amt, cx, cy, t)) { src, dst ->
                val dOut = Px.distance(src, w, h, outside = true, cap = gs * 4f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    if (A(src[i]) >= 128) continue
                    val k = exp(-dOut[i] / gs) * amt
                    if (k < 0.02f) continue
                    dst[i] = fromHsv(turnsOf(y - cy, x - cx) + sp * t, 0.85f, 1f, (cl(k) * 255).toInt())
                }
            }
        },
        blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )
    fx(
        ModType.SWING_SHADOW, "Swinging lamp shadow", L, "A shadow that swings as if cast by a lamp on a swaying cord.",
        listOf(amount("Swing", 0.6f), f("distance", "Distance", 0f, 1f, 0.4f, TrackHint.WIDTH), f("blur", "Softness", 0f, 1f, 0.3f, TrackHint.SOFTNESS), speed("Swings", 1, 8, 1)),
        draw { c, _ ->
            val a = Math.toRadians((90f + amt * 40f * sin(TAU * sp * t)).toDouble())
            val d = p("distance") * 0.1f * u
            val mask = fx.alphaMask(ctx.layer, p("blur") * 0.04f * u)
            val sc = col("color")
            fx.drawTinted(c, mask, d * cos(a).toFloat(), d * sin(a).toFloat(), sc, A(sc)); true
        },
        colors = listOf(col("color", "Shadow", 0x99000000)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        ModType.PRISM_EDGES, "Prism edges", L, "Rainbow fringes split off the outline, as through a prism (Turns: the split goes around).",
        listOf(amount(def = 0.6f), f("spread", "Spread", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Turns", -4, 4, 1)),
        draw { c, _ ->
            val mask = fx.alphaMask(ctx.layer, 0.004f * u)
            val a = TAU * sp * t; val d = p("spread") * 0.03f * u
            for (k in 0 until 6) {
                val o = (k - 2.5f) / 2.5f * d
                fx.drawTinted(c, mask, o * cos(a), o * sin(a), fromHsv(k / 6f, 1f, 1f), (amt * 140).toInt())
            }
            true
        },
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        ModType.DAPPLED_LIGHT, "Dappled light", L, "Sun spots through leaves drifting over the element.",
        listOf(amount(def = 0.6f), size("Spot size", 0.4f), speed("Drifts", 1, 4, 1)),
        k = recolor {
            val s = (0.05f + p("size") * 0.3f) * u; val warm = col("color")
            PixFn { c, x, y ->
                val v = sm(0.5f, 0.62f, loopNoise((x - frame.left) / s, (y - frame.top) / s, sp, 1.2f))
                val k = lerp(1f, 0.55f + 0.7f * v, amt)
                rgb(A(c), rf(c) * k + rf(warm) * v * 0.12f * amt, gf(c) * k + gf(warm) * v * 0.1f * amt, bf(c) * k)
            }
        },
        colors = listOf(col("color", "Sun color", 0xFFFFE9A8)),
    )
    fx(
        ModType.CAMERA_FLASH, "Camera flash", L, "Blinding flashes that fade back, like paparazzi.",
        listOf(amount(def = 0.9f), speed("Flashes", 1, 8, 2)),
        k = recolor {
            val q = fr(n * t); val f = exp(-q * 12f) * amt
            if (f < 0.005f) null else PixFn { c, _, _ -> rgb(A(c), rf(c) + f, gf(c) + f, bf(c) + f * 1.05f) }
        },
    )
    fx(
        ModType.UNDERLIGHT, "Horror underlight", L, "Lit from below like a scary story by flashlight (Flicker: the light trembles).",
        listOf(amount(def = 0.8f), speed("Flicker", 0, 8, 0)),
        k = recolor {
            val top = bounds.top; val bh = bounds.height().coerceAtLeast(1f); val tint = col("color")
            val fl = if (sp == 0) 1f else 0.85f + 0.15f * tnoise(n, 0.6f)
            PixFn { c, _, y ->
                val k = cl((y - top) / bh)
                val b0 = (0.2f + 0.95f * k.pow(1.5f)) * fl
                val lit = rgb(255, rf(c) * b0 * (0.6f + 0.4f * rf(tint)), gf(c) * b0 * (0.6f + 0.4f * gf(tint)), bf(c) * b0 * (0.6f + 0.4f * bf(tint)))
                mixRgb(c, lit, amt)
            }
        },
        colors = listOf(col("color", "Light tint", 0xFFB6FF8A)),
    )
    fx(
        ModType.HALFTONE_SHADOW, "Halftone shadow", L, "A comic-book drop shadow made of dots.",
        listOf(f("distance", "Distance", 0f, 1f, 0.4f, TrackHint.WIDTH), ang("angle", "Direction", 45f), size("Dot size", 0.3f), speed("Wobbles", 0, 8, 0)),
        k = pass {
            val d = p("distance") * 0.06f * u * (if (sp == 0) 1f else 0.8f + 0.2f * sin(TAU * sp * t))
            val a = Math.toRadians(p("angle").toDouble()); val dx = d * cos(a).toFloat(); val dy = d * sin(a).toFloat()
            val s = max(3f, (0.006f + p("size") * 0.025f) * u); val sc = col("color")
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    if (A(at(src, (x - dx).toInt(), (y - dy).toInt())) < 128) continue
                    val rx = (x + y) * 0.7071f / s; val ry = (x - y) * 0.7071f / s
                    val dd = sqrt((fr(rx) - 0.5f) * (fr(rx) - 0.5f) + (fr(ry) - 0.5f) * (fr(ry) - 0.5f))
                    if (dd < 0.33f) dst[y * w + x] = sc
                }
            }
        },
        colors = listOf(col("color", "Dots", 0xFF1B1B3A)), blend = ModBlend.BEHIND, clip = false,
    )
}
