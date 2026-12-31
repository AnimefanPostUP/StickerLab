package com.subspace.stickerlab.anim

import android.graphics.BlurMaskFilter
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The fourteenth set, part a (25): effects for the thin sections of the Effects tab: ice, goo and
 * energy, fire and smoke, outlines, and the first natural materials. Shared helpers below.
 */

// ---- helpers shared by the fourteenth set ----------------------------------------------------------

/** [col] (straight, its own alpha) laid over pixel [i] of [dst]. */
fun over14(dst: IntArray, i: Int, col: Int) {
    if (col ushr 24 == 0) return
    dst[i] = overPx(col, dst[i])
}

/** Distance of every clear pixel to the shape (0 on it), at most [cap] px. */
fun Gx.outDist14(src: IntArray, cap: Float) = Px.distance(src, w, h, outside = true, cap = cap)

/** Distance of every pixel of the shape to its edge (0 outside), at most [cap] px. */
fun Gx.inDist14(src: IntArray, cap: Float) = Px.distance(src, w, h, outside = false, cap = cap)

/** True when pixel ([x], [y]) of [src] is part of the shape. */
fun Gx.solid14(src: IntArray, x: Int, y: Int) = x in 0 until w && y in 0 until h && (src[y * w + x] ushr 24) > 128

/** [c] times [k] (brightness), alpha [a] 0..255. */
fun Gx.shade14(c: Int, k: Float, a: Int = 255) = rgb(a, rf(c) * k, gf(c) * k, bf(c) * k)

/** A shaded ball of [col] (radius [r]) over [dst] around ([bx], [by]), lit from the top left; [alpha] 0..1. */
fun Gx.ball14(dst: IntArray, bx: Float, by: Float, r: Float, col: Int, alpha: Float, gloss: Float = 0.8f) {
    if (r < 0.5f || alpha <= 0f) return
    val x0 = max(0, floor(bx - r).toInt()); val x1 = min(w - 1, (bx + r).toInt())
    val y0 = max(0, floor(by - r).toInt()); val y1 = min(h - 1, (by + r).toInt())
    for (y in y0..y1) for (x in x0..x1) {
        val dx = (x + 0.5f - bx) / r; val dy = (y + 0.5f - by) / r
        val d2 = dx * dx + dy * dy
        if (d2 >= 1f) continue
        val z = sqrt(1f - d2)
        val lit = 0.45f + 0.55f * cl(-0.45f * dx - 0.55f * dy + 0.7f * z)
        val sx = dx + 0.35f; val sy = dy + 0.4f
        val spec = gloss * cl(1f - (sx * sx + sy * sy) * 9f)
        val edge = cl((1f - sqrt(d2)) * r)
        val o = rgb(255, rf(col) * lit + spec, gf(col) * lit + spec, bf(col) * lit + spec)
        over14(dst, y * w + x, withA(o, ink(alpha * edge * (A(col) / 255f))))
    }
}

/** Angle around the center ([cx], [cy]) in turns 0..1. */
fun Gx.turn14(x: Float, y: Float) = turnsOf(y - cy, x - cx)

/** [k] dashes around the middle, moved on by [run] of them: 1 on a dash, 0 between. */
internal fun Gx.dashes14(x: Float, y: Float, k: Int, run: Float) = cl((0.3f - abs(fr(turn14(x, y) * k - run) - 0.5f)) * TAU * hypot(x - cx, y - cy) / k + 0.5f)

fun GenReg.fourteenthFxA() {
    val L = EffectGroup.LIGHT
    val M = EffectGroup.MATERIAL

    // ---- ice, goo & energy ---------------------------------------------------------------------------
    fx(
        EffectType.ICICLES, "Icicles", L,
        "Icicles hang from every lower edge, and now and then a drop falls from a tip.",
        listOf(size("Length", 0.45f), f("width", "Icicle width", 0f, 1f, 0.35f, TrackHint.WIDTH), speed("Drips / loop", 0, 6, 1), seed(),
            ch("shape", "Shape", 0, "Pointed", "Rounded"), f("fill", "How many", 0f, 1f, 1f), b("two", "Own tip color", false)),
        pass {
            val len = max(3f, (0.04f + p("size") * 0.22f) * u); val cw = max(3f, (0.012f + p("width") * 0.05f) * u)
            val ice = col("ice"); val round = i("shape") == 1; val fill = p("fill"); val two = i("two") == 1; val tip = col("tip")
            PassFn { src, dst ->
                System.arraycopy(src, 0, dst, 0, src.size)
                for (x in 0 until w) {
                    val cell = floor(x / cw).toInt(); val fx = x / cw - cell
                    val prof = 1f - abs(fx * 2f - 1f)
                    val ln = len * (0.35f + 0.65f * hash(cell, 1)) * (if (round) sqrt(prof) else prof)
                    if (ln < 1f || hash(cell, 5) > fill) continue
                    val mid = (cell * cw + cw * 0.5f).toInt() == x
                    for (y in 0 until h - 1) {
                        if ((src[y * w + x] ushr 24) <= 128 || (src[(y + 1) * w + x] ushr 24) > 128) continue
                        val li = ln.toInt()
                        for (k in 1..li) {
                            val yy = y + k
                            if (yy >= h) break
                            val i = yy * w + x
                            if ((src[i] ushr 24) > 128) break
                            val q = k / ln
                            val sh = 0.78f + 0.4f * (1f - fx) * prof + 0.12f * (1f - q)
                            over14(dst, i, shade14(if (two) mix(ice, tip, q) else ice, sh, ink(0.95f - 0.3f * q)))
                        }
                        if (mid && sp != 0 && hash(cell, 2) < 0.6f) {
                            val q = fr(n * t + hash(cell, 3))
                            val dy = y + len * prof + q * len * 2.5f
                            ball14(dst, x + 0.5f, dy, max(1f, cw * 0.16f), ice, 1f - q, 0.6f)
                        }
                    }
                }
            }
        },
        colors = listOf(col("ice", "Ice", 0xFFCFF2FF), col("tip", "Tips", 0xFF5AA9FF)), clip = false,
    )
    fx(
        EffectType.SNOW_PILE, "Snow-covered", L,
        "Lumpy snow piled on every top edge, with a few glints twinkling in it.",
        listOf(size("Depth", 0.4f), f("lumps", "Lumpiness", 0f, 1f, 0.5f, TrackHint.NOISE), speed("Twinkles / loop", 0, 8, 2), seed(),
            f("hang", "Hangs over", 0f, 2.5f, 0.45f, TrackHint.HEIGHT), f("glints", "Glints", 0f, 0.3f, 0.015f, TrackHint.STROBE).copy(visible = { k -> k("speed") > 0f })),
        pass {
            val depth = max(2f, (0.015f + p("size") * 0.08f) * u); val lump = p("lumps"); val sc = max(4f, u * 0.05f); val hang = p("hang"); val gl = if (p("glints") == 0.015f) 0.985f else 1f - p("glints")
            val snow = col("snow"); val shadow = mix(snow, col("shade"), 0.35f)
            PassFn { src, dst ->
                System.arraycopy(src, 0, dst, 0, src.size)
                for (x in 0 until w) {
                    val th = depth * (1f - lump * 0.7f + lump * 1.4f * noise(x / sc, 0.5f, 3))
                    for (y in 1 until h) {
                        if ((src[y * w + x] ushr 24) <= 128 || (src[(y - 1) * w + x] ushr 24) > 128) continue
                        val top = y - th; val bot = y + th * hang
                        val y0 = max(0, floor(top).toInt()); val y1 = min(h - 1, bot.toInt())
                        for (yy in y0..y1) {
                            val i = yy * w + x
                            if (yy > y && (src[i] ushr 24) <= 128) break
                            val q = (yy - top) / (bot - top)
                            val a = if (yy == y0) 1f - (top - y0) else 1f
                            var c0 = mix(snow, shadow, sm(0.55f, 1f, q))
                            if (sp != 0) {
                                val g = hash(x, yy, 9)
                                if (g > gl) c0 = mix(c0, -1, cl(sin(TAU * (n * t + g * 37f)) * 1.5f))
                            }
                            over14(dst, i, withA(c0, ink(a)))
                        }
                    }
                }
            }
        },
        colors = listOf(col("snow", "Snow", 0xFFF7FBFF), col("shade", "Shadow", 0xFF7FA6D9)), clip = false,
    )
    fx(
        EffectType.CRYSTAL_SPIKES, "Crystal spikes", L,
        "Sharp crystals grow out all around the edge, each with a light and a dark facet and a shimmer.",
        listOf(size("Length", 0.45f), n("count", "Crystals", 6, 60, 22, TrackHint.PLAIN), speed("Pulses / loop", 0, 6, 1), seed(),
            f("sharp", "Sharpness", 0.3f, 4f, 1f), f("even", "Even lengths", 0f, 1f, 0f), f("facet", "Facets", 0f, 3f, 1f, TrackHint.CONTRAST, "×%.2f")),
        pass {
            val maxL = max(3f, (0.04f + p("size") * 0.25f) * u); val k = i("count")
            val shp = p("sharp"); val even = p("even"); val hi = 1f + 0.15f * p("facet"); val lo = 1f - 0.25f * p("facet"); val ca = col("a"); val cb = col("b")
            PassFn { src, dst ->
                val d = outDist14(src, maxL + 2f)
                System.arraycopy(src, 0, dst, 0, src.size)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val dd = d[i]
                    if (dd <= 0f || dd > maxL) continue
                    val a = turn14(x + 0.5f, y + 0.5f) * k
                    val j = floor(a).toInt(); val s = a - j
                    val grow = if (sp == 0) 1f else 0.8f + 0.2f * osc(n, hash(j, 4))
                    val lj = maxL * (0.35f + 0.65f * hash(j, 5)).let { it + (1f - it) * even } * grow
                    val prof = (1f - abs(s * 2f - 1f)).let { if (shp == 1f) it else it.pow(shp) }
                    val reach = lj * prof
                    if (dd > reach) continue
                    val q = dd / lj
                    var cc = mix(ca, cb, q)
                    cc = shade14(cc, if (s < 0.5f) hi else lo)
                    val shim = if (sp == 0) 0f else cl(1f - abs(fr(q - n * t + hash(j, 6)) - 0.5f) * 8f) * 0.5f
                    cc = mix(cc, -1, shim)
                    over14(dst, i, withA(cc, ink(0.92f * cl(reach - dd + 0.5f))))
                }
            }
        },
        colors = listOf(col("a", "Base", 0xFF7FE3FF), col("b", "Tips", 0xFFE9D2FF)), clip = false,
    )
    fx(
        EffectType.SHADOW_TENDRILS, "Shadow tendrils", L,
        "Dark wispy tendrils creep and curl out of the edges while the rim darkens with shadow.",
        listOf(size("Length", 0.5f), n("count", "Tendrils", 4, 40, 16, TrackHint.PLAIN), amount("Rim darkness", 0.6f), speed("Curls / loop", 1, 6, 1), seed(),
            f("width", "Tendril width", 0.2f, 1.25f, 1f, TrackHint.WIDTH, "×%.2f"), f("curl", "Curl", 0f, 1.2f, 1f, TrackHint.NOISE, "×%.2f"), f("rim", "Rim width", 0.2f, 5f, 1f, TrackHint.WIDTH, "×%.2f").copy(visible = { k -> k("amount") > 0f })),
        pass {
            val maxL = max(3f, (0.05f + p("size") * 0.3f) * u); val k = i("count"); val rim = max(2f, u * 0.05f) * p("rim"); val wk = 0.45f * p("width"); val ck = 0.35f * p("curl")
            val sc = col("color")
            // tendril j's length and where in its curl it is
            val len = FloatArray(k) { j -> maxL * (0.4f + 0.6f * hash(j, 7)) * (0.8f + 0.2f * osc(n, hash(j, 8))) }
            val turn = FloatArray(k) { j -> TAU * hash(j, 9) }
            PassFn { src, dst ->
                val dOut = outDist14(src, maxL + 2f); val dIn = inDist14(src, rim + 2f)
                for (i in src.indices) {
                    val s = src[i]
                    if ((s ushr 24) == 0) continue
                    val e = amt * 0.8f * (1f - cl(dIn[i] / rim))
                    dst[i] = withA(mixRgb(s, sc, e), s ushr 24)
                }
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val dd = dOut[i]
                    if (dd <= 0f || dd > maxL) continue
                    val a0 = turn14(x + 0.5f, y + 0.5f) * k
                    // a tendril sways into its neighbors' room: the strongest of the three that can be here
                    var a1 = 0f
                    val j0 = floor(a0).toInt()
                    for (jj in j0 - 1..j0 + 1) {
                        val j = Math.floorMod(jj, k)
                        val lj = len[j]
                        if (dd > lj) continue
                        val wdt = wk * (1f - dd / lj)
                        val off = abs(a0 + ck * sin(TAU * (1.6f * dd / maxL - n * t) + turn[j]) - jj - 0.5f)
                        if (off <= wdt) a1 = max(a1, cl((wdt - off) * 6f) * (1f - 0.6f * dd / lj))
                    }
                    if (a1 <= 0f) continue
                    over14(dst, i, withA(sc, ink(a1 * (A(sc) / 255f))))
                }
            }
        },
        colors = listOf(col("color", "Shadow", 0xFF1A0B2E)), clip = false,
    )
    fx(
        EffectType.GOO_BUBBLES, "Bubbling goo", L,
        "The element turns to thick goo: shiny bubbles swell on its surface and pop.",
        listOf(amount("Goo color", 0.55f), size("Bubble size", 0.4f), f("count", "Bubbles", 0f, 1f, 0.5f), speed("Pops / loop", 1, 6, 1), seed(),
            f("gloss", "Shine", 0f, 1.6f, 0.8f, TrackHint.EXPOSURE), f("burst", "Pop size", 0f, 1.5f, 0.6f, TrackHint.WIDTH), b("own", "Own bubble color", false)),
        pass {
            val cs = max(4f, (0.04f + p("size") * 0.09f) * u); val dens = p("count"); val goo = col("color"); val gloss = p("gloss"); val burst = p("burst"); val bc = if (i("own") == 1) col("bubble") else goo
            PassFn { src, dst ->
                for (i in src.indices) {
                    val s = src[i]
                    if ((s ushr 24) == 0) continue
                    val l = 0.45f + 0.75f * lum(s)
                    dst[i] = withA(mixRgb(s, shade14(goo, l), amt), s ushr 24)
                }
                val cw = (w / cs).toInt() + 1; val chh = (h / cs).toInt() + 1
                for (cj in 0 until chh) for (ci in 0 until cw) {
                    if (hash(ci, cj, 1) > dens) continue
                    val bx = (ci + 0.2f + 0.6f * hash(ci, cj, 2)) * cs; val by = (cj + 0.2f + 0.6f * hash(ci, cj, 3)) * cs
                    if (!solid14(src, bx.toInt(), by.toInt())) continue
                    val q = fr(n * t + hash(ci, cj, 4))
                    val r = cs * 0.45f * (0.4f + 0.6f * hash(ci, cj, 5))
                    if (q < 0.85f) {
                        ball14(dst, bx, by, r * sm(0f, 0.85f, q), mix(bc, -1, 0.15f), 0.9f, gloss)
                    } else {
                        val e = (q - 0.85f) / 0.15f; val rr = r * (1f + e * burst)
                        val x0 = max(0, (bx - rr - 1).toInt()); val x1 = min(w - 1, (bx + rr + 1).toInt())
                        val y0 = max(0, (by - rr - 1).toInt()); val y1 = min(h - 1, (by + rr + 1).toInt())
                        for (y in y0..y1) for (x in x0..x1) {
                            val dd = abs(hypot(x + 0.5f - bx, y + 0.5f - by) - rr)
                            if (dd < 1.2f) over14(dst, y * w + x, withA(mix(bc, -1, 0.5f), ink((1f - e) * (1.2f - dd))))
                        }
                    }
                }
            }
        },
        colors = listOf(col("color", "Goo", 0xFF6BE04A), col("bubble", "Bubbles", 0xFFFF7AC8)), clip = false,
    )
    fx(
        EffectType.PETRIFY, "Turn to stone", L,
        "Grey cracked stone creeps up over the element from the bottom, holds, then crumbles back down.",
        listOf(hold(0.3f), size("Grain", 0.4f), speed("Times / loop", 1, 4, 1), seed(),
            ch("from", "Starts at", 0, "Bottom", "Top", "Left", "Right"), f("cracks", "Cracks", 0f, 1.6f, 0.55f, TrackHint.OPACITY)),
        recolor {
            val q = fr(n * t); val hd = p("hold")
            val up = (1f - hd) / 2f
            val e = if (q < up) sm(0f, 1f, q / up) else if (q < up + hd) 1f else 1f - sm(0f, 1f, (q - up - hd) / up)
            val b = bounds; val sc = max(3f, (0.02f + p("size") * 0.06f) * u); val edge = max(2f, u * 0.03f)
            val from = i("from"); val ck = p("cracks"); val sumV = b.top + b.bottom; val sumH = b.left + b.right
            val front = (if (from < 2) b.bottom else b.right) + edge - e * ((if (from < 2) b.height() else b.width()) + edge * 3f)
            val stone = col("color")
            PixFn { c, x, y ->
                val yy = (when (from) { 0 -> y.toFloat(); 1 -> sumV - y; 2 -> sumH - x; else -> x.toFloat() }) + (noise(x / (sc * 3f), y / (sc * 3f), 5) - 0.5f) * edge * 2f
                val k = sm(front - edge * 0.5f, front + edge * 0.5f, yy)
                if (k <= 0f) return@PixFn c
                val v = vor(x.toFloat(), y.toFloat(), sc * 4f, 7)
                val crack = 1f - sm(0f, 0.06f, v[1])
                val l = (0.35f + 0.55f * lum(c)) * (0.85f + 0.3f * (fbm(x / sc, y / sc, 9) - 0.5f)) * max(0f, 1f - ck * crack)
                val dust = cl(1f - abs(yy - front) / edge) * 0.35f
                mixRgb(c, mix(shade14(stone, l), -1, dust), k)
            }
        },
        colors = listOf(col("color", "Stone", 0xFFA8A49C)),
    )
    fx(
        EffectType.MAGNET_FIELD, "Magnetic field", L,
        "Looping field lines curve from pole to pole around the element, with dashes flowing along them.",
        listOf(n("count", "Lines", 1, 6, 3, TrackHint.PLAIN), size("Spread", 0.4f), ang(def = 0f), speed("Flows / loop", -6, 6, 1), lineW(), lineSoft(), f("dash", "Dash length", 0.3f, 4f, 1f, TrackHint.WIDTH)),
        draw { c, p ->
            val nl = i("count"); val cc = col("color"); val lw = max(1f, u * 0.006f)
            val dash = max(3f, u * 0.025f * p("dash")); val per = dash * 2f
            c.save(); c.rotate(p("angle"), cx, cy)
            for (k in 0 until nl) {
                val big = rad * (0.9f + (0.3f + p("size") * 0.6f) * (k + 1))
                for (side in intArrayOf(-1, 1)) {
                    val path = Path()
                    for (s in 0..48) {
                        val th = PIF * s / 48f
                        val r = big * sin(th) * sin(th)
                        val px = cx + side * r * sin(th); val py = cy - r * cos(th)
                        if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    stroke(p, withA(cc, ink(0.25f)), lw * 3.5f); p.maskFilter = BlurMaskFilter(lw * 2f, BlurMaskFilter.Blur.NORMAL)
                    c.drawPath(path, p); p.maskFilter = null
                    stroke(p, cc, lw)
                    p.pathEffect = DashPathEffect(floatArrayOf(dash, dash), -side * sp * t * per * 3f)
                    c.drawPath(path, p); p.pathEffect = null
                }
            }
            fill(p, col("n")); c.drawCircle(cx, cy - rad * 0.05f, lw * 3f, p)
            c.restore(); true
        },
        colors = listOf(col("color", "Lines", 0xFF8FD8FF), col("n", "Pole", 0xFFFF5A5A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.PUDDLE_RIPPLES, "Puddle ripples", L,
        "The element stands in a shallow puddle with its rippling reflection and rings spreading from its feet.",
        listOf(size("Puddle size", 0.5f), amount("Reflection", 0.45f), n("count", "Rings", 1, 5, 3, TrackHint.PLAIN), speed("Rings / loop", 1, 6, 1), lineW(), lineSoft(), f("depth", "Puddle depth", 0.08f, 0.6f, 0.22f, TrackHint.HEIGHT)),
        draw { c, p ->
            val b = bounds; val pw = b.width() * (0.7f + p("size") * 0.9f); val flat = p("depth"); val ph = pw * flat
            val px = b.centerX(); val py = b.bottom
            val oval = RectF(px - pw / 2f, py - ph / 2f, px + pw / 2f, py + ph / 2f)
            val wc = col("water")
            fill(p, wc); c.drawOval(oval, p)
            c.save(); c.clipPath(Path().apply { addOval(oval, Path.Direction.CW) })
            val mx = Matrix(); mx.setScale(1f, -0.6f, 0f, py)
            mx.postTranslate(rad * 0.01f * osc(n * 2), 0f)
            lay(c, p, mx, amt * 0.8f)
            val nr = i("count")
            for (k in 0 until nr) {
                val q = fr(n * t + k.toFloat() / nr)
                val rw = pw * (0.15f + 0.5f * q)
                stroke(p, withA(col("ring"), ink(0.6f * (1f - q))), max(1f, u * 0.005f))
                c.drawOval(px - rw / 2f, py - rw * flat / 2f, px + rw / 2f, py + rw * flat / 2f, p)
            }
            c.restore(); true
        },
        colors = listOf(col("water", "Water", 0x885A8FB8), col("ring", "Rings", 0xFFFFFFFF)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.CHARGE_UP, "Charging up", L,
        "Streaks of energy rush in, a glow builds around the element, then bursts out in a ring.",
        listOf(n("count", "Streaks", 6, 60, 24, TrackHint.PLAIN), amount("Glow", 0.7f), speed("Charges / loop", 1, 4, 1), seed(), lineW(), lineSoft(), f("length", "Streak length", 0.2f, 3f, 1f, TrackHint.WIDTH)),
        draw { c, p ->
            val q = fr(n * t); val cc = col("color"); val lw = max(1f, u * 0.006f)
            val g = amt * sm(0f, 0.9f, q) * (if (q > 0.92f) 0f else 1f)
            if (g > 0f) {
                radGrad(p, cx, cy, rad * 1.5f, intArrayOf(withA(cc, ink(g * 0.7f)), withA(cc, ink(g * 0.35f)), withA(cc, 0)))
                c.drawCircle(cx, cy, rad * 1.5f, p); p.shader = null
            }
            if (q < 0.88f) for (k in 0 until i("count")) {
                val a = TAU * hash(k, 1); val f = fr(q * 3f + hash(k, 2))
                val r0 = rad * 2.4f; val r = lerp(r0, rad * 0.55f, f * f); val len = rad * 0.35f * p("length") * (1f - f)
                stroke(p, withA(mix(cc, -1, 0.5f), ink(sin(PIF * f))), lw)
                c.drawLine(cx + cos(a) * r, cy + sin(a) * r, cx + cos(a) * (r + len), cy + sin(a) * (r + len), p)
            }
            if (q > 0.88f) {
                val e = (q - 0.88f) / 0.12f
                stroke(p, withA(col("burst"), ink(1f - e)), lw * 4f * (1f - e) + lw)
                c.drawCircle(cx, cy, rad * (0.8f + 1.8f * e), p)
            }
            true
        },
        colors = listOf(col("color", "Energy", 0xFF5AD1FF), col("burst", "Burst ring", 0xFFFFFFFF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.PLASMA_SKIN, "Plasma skin", L,
        "Swirling bands of plasma flow through the element, with bright electric filaments.",
        listOf(amount(def = 0.75f), size("Band size", 0.4f), speed("Flows / loop", 1, 6, 1),
            f("lines", "Filament density", 0.25f, 5f, 0.75f), f("bright", "Filaments", 0f, 1f, 0.8f, TrackHint.EXPOSURE)),
        recolor {
            val s = max(4f, (0.03f + p("size") * 0.12f) * u); val ca = col("a"); val cb = col("b")
            val ph = TAU * n * t; val ln = p("lines"); val br = p("bright"); val fc = col("core")
            PixFn { c, x, y ->
                val fx = (x - frame.left) / s; val fy = (y - frame.top) / s
                val v = sin(fx + ph) + sin(fy * 0.8f - ph) + sin((fx + fy) * 0.6f + ph) + sin(hypot(x - cx, y - cy) / s - ph)
                val k = 0.5f + 0.125f * v
                val core = sm(0.88f, 1f, 1f - abs(fr(v * ln) - 0.5f) * 2f)
                val pc = mix(mix(ca, cb, k), fc, core * br)
                val l = 0.4f + 0.8f * lum(c)
                mixRgb(c, shade14(pc, l), amt)
            }
        },
        colors = listOf(col("a", "First", 0xFFFF3FD2), col("b", "Second", 0xFF3F7BFF), col("core", "Filaments", 0xFFFFFFFF)),
    )

    // ---- fire & smoke --------------------------------------------------------------------------------
    fx(
        EffectType.SMOLDER, "Smoldering edges", L,
        "The edges are charred black and glow orange like burnt paper, the glow flickering.",
        listOf(size("Burn depth", 0.35f), amount("Glow", 0.8f), speed("Flickers / loop", 1, 8, 2), seed(),
            f("uneven", "Uneven edge", 0f, 2f, 1f, TrackHint.NOISE, "×%.2f"), f("halo", "Glow around", 0f, 3f, 1f, TrackHint.WIDTH, "×%.2f").copy(visible = { k -> k("amount") > 0f })),
        pass {
            val rim = max(2f, (0.01f + p("size") * 0.08f) * u); val sc = max(3f, u * 0.03f)
            val hot = col("hot"); val coal = col("coal"); val unev = p("uneven"); val out = rim * 0.6f * p("halo")
            PassFn { src, dst ->
                val dIn = inDist14(src, rim * 2f + 2f); val dOut = outDist14(src, out + 2f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    if ((s ushr 24) > 0) {
                        val rr = rim * (0.6f + 0.8f * fbm2(x / sc, y / sc, 3)).let { if (unev == 1f) it else max(0.15f, 1f + (it - 1f) * unev) }
                        val k = 1f - cl(dIn[i] / rr)
                        var o = mixRgb(s, coal, sm(0f, 0.7f, k))
                        val fl = 0.6f + 0.4f * loopNoise(x / sc, y / sc, n, 1.5f, 4)
                        val g = sm(0.65f, 1f, k) * amt * fl
                        o = mixRgb(o, hot, g)
                        dst[i] = withA(o, s ushr 24)
                    } else {
                        val dd = dOut[i]
                        if (dd > 0f && dd < out) {
                            val fl = 0.6f + 0.4f * loopNoise(x / sc, y / sc, n, 1.5f, 4)
                            dst[i] = withA(hot, ink(amt * fl * 0.6f * (1f - dd / out)))
                        }
                    }
                }
            }
        },
        colors = listOf(col("hot", "Glow", 0xFFFF7A1A), col("coal", "Char", 0xFF1C120C)), clip = false,
    )
    fx(
        EffectType.COMET_TAIL, "Comet tail", L,
        "A blazing tail streams out behind the element as if it rockets across the sky.",
        listOf(ch("dir", "Flying", 0, "Right", "Left", "Up", "Down"), size("Tail length", 0.5f), f("rough", "Turbulence", 0f, 1f, 0.5f, TrackHint.NOISE), speed("Flows / loop", 1, 8, 2), seed(),
            f("full", "Fullness", 0.5f, 2f, 1f, TrackHint.OPACITY, "×%.2f"), f("gaps", "Gaps in the flame", 0f, 2f, 0.75f, TrackHint.NOISE)),
        pass {
            val dir = i("dir"); val len = max(4f, (0.08f + p("size") * 0.6f) * u); val sc = max(3f, u * (0.02f + 0.04f * (1f - p("rough"))))
            val c1 = col("a"); val c2 = col("b"); val c3 = col("c"); val q = fr(n * t); val full = p("full"); val gaps = p("gaps")
            PassFn { src, dst ->
                val d = FloatArray(w * h)
                d.fill(FAR)
                when (dir) {
                    0 -> for (y in 0 until h) { var last = -1; for (x in w - 1 downTo 0) { if ((src[y * w + x] ushr 24) > 128) last = x; if (last >= 0) d[y * w + x] = (last - x).toFloat() } }
                    1 -> for (y in 0 until h) { var last = -1; for (x in 0 until w) { if ((src[y * w + x] ushr 24) > 128) last = x; if (last >= 0) d[y * w + x] = (x - last).toFloat() } }
                    2 -> for (x in 0 until w) { var last = -1; for (y in 0 until h) { if ((src[y * w + x] ushr 24) > 128) last = y; if (last >= 0) d[y * w + x] = (y - last).toFloat() } }
                    else -> for (x in 0 until w) { var last = -1; for (y in h - 1 downTo 0) { if ((src[y * w + x] ushr 24) > 128) last = y; if (last >= 0) d[y * w + x] = (last - y).toFloat() } }
                }
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val dd = d[i]
                    if (dd <= 0f || dd > len) continue
                    val across = if (dir < 2) y.toFloat() else x.toFloat()
                    val v = flowUp(across / sc, -dd / sc, q, 11)
                    val k = 1f - dd / len
                    val fire = k * 1.35f * full - (1f - v) * gaps
                    if (fire <= 0f) continue
                    over14(dst, i, withA(grad3(cl(fire), c3, c2, c1), ink(cl(fire * 2.2f))))
                }
                for (i in src.indices) if ((src[i] ushr 24) > 0) dst[i] = overPx(src[i], dst[i])
            }
        },
        colors = listOf(col("a", "Core", 0xFFFFF6C2), col("b", "Flame", 0xFFFF9A1F), col("c", "Tip", 0xFFB3200E)), clip = false,
    )
    fx(
        EffectType.SMOKE_RINGS, "Smoke rings", L,
        "Round smoke rings puff up from the top of the element, widen and fade.",
        listOf(n("count", "Rings", 1, 6, 3, TrackHint.PLAIN), size("Ring size", 0.4f), f("rise", "Rise", 0f, 1f, 0.5f, TrackHint.HEIGHT), speed("Puffs / loop", 1, 4, 1), lineW(), f("wind", "Wind", -1f, 1f, 0f), f("flat", "Ring tilt", 0.15f, 1f, 0.38f, TrackHint.HEIGHT)),
        draw { c, p ->
            val nr = i("count"); val cc = col("color"); val s0 = rad * (0.1f + p("size") * 0.25f)
            for (k in 0 until nr) {
                val q = fr(n * t + k.toFloat() / nr)
                val y = cy - q * rad * (1.2f + p("rise") * 2.5f)
                val x = cx + sin(TAU * (q + k * 0.37f)) * rad * 0.15f + p("wind") * q * rad * 1.5f
                val rr = s0 * (0.6f + 1.4f * q)
                val a = (1f - q) * sm(0f, 0.08f, q)
                stroke(p, withA(cc, ink(a * (A(cc) / 255f))), rr * 0.28f)
                p.maskFilter = BlurMaskFilter(max(0.5f, rr * 0.12f), BlurMaskFilter.Blur.NORMAL)
                c.drawOval(x - rr, y - rr * p("flat"), x + rr, y + rr * p("flat"), p); p.maskFilter = null
            }
            true
        },
        colors = listOf(col("color", "Smoke", 0xDDE8E8EC)), blend = ModBlend.OVER, clip = false, anchor = "Head top",
    )
    fx(
        EffectType.SPARKLER, "Sparkler", L,
        "A sparkler fizzes at a point, spraying bright sparks that arc, branch and fade.",
        listOf(n("count", "Sparks", 10, 120, 50, TrackHint.PLAIN), size("Spray size", 0.5f), speed("Bursts / loop", 1, 8, 3), seed(), lineW(), lineSoft(), f("gravity", "Gravity", -0.5f, 1.5f, 0.4f), f("branch", "Forking sparks", 0f, 1f, 0.3f)),
        draw { c, p ->
            val cc = col("color"); val reach = rad * (0.3f + p("size") * 1.2f); val lw = max(1f, u * 0.004f)
            val fl = 0.75f + 0.25f * loopNoise(0.3f, 0.7f, n * 3)
            radGrad(p, cx, cy, reach * 0.5f, intArrayOf(withA(-1, ink(0.9f * fl)), withA(cc, ink(0.5f * fl)), withA(cc, 0)))
            c.drawCircle(cx, cy, reach * 0.5f, p); p.shader = null
            for (k in 0 until i("count")) {
                val q = fr(n * t + hash(k, 1))
                val a = TAU * hash(k, 2); val sp0 = reach * (0.5f + 0.5f * hash(k, 3))
                val vx = cos(a) * sp0; val vy = sin(a) * sp0
                val x = cx + vx * q; val grav = p("gravity"); val y = cy + vy * q + reach * grav * q * q
                val tx = x - vx * 0.15f; val ty = y - (vy + reach * 2f * grav * q) * 0.15f
                stroke(p, withA(mix(cc, -1, 1f - q), ink(1f - q)), lw * (1.5f - q))
                c.drawLine(tx, ty, x, y, p)
                if (hash(k, 4) < p("branch") && q > 0.5f) {
                    val bl = reach * 0.08f
                    for (b in 0 until 3) {
                        val ba = TAU * (b / 3f + hash(k, 5))
                        c.drawLine(x, y, x + cos(ba) * bl, y + sin(ba) * bl, p)
                    }
                }
            }
            true
        },
        colors = listOf(col("color", "Sparks", 0xFFFFC94A)), blend = ModBlend.ADD, clip = false, anchor = "Where the sparks start",
    )

    // ---- outlines ------------------------------------------------------------------------------------
    fx(
        EffectType.PEARL_OUTLINE, "Pearl outline", L,
        "A string of shiny pearls set all around the shape, their shine sliding over them.",
        listOf(size("Pearl size", 0.35f), f("gap", "Gap", 0f, 1f, 0.2f, TrackHint.WIDTH), speed("Shines / loop", 0, 6, 1),
            n("rows", "Rows", 1, 4, 1, TrackHint.PLAIN), f("tint", "Rainbow shimmer", 0f, 1f, 0.15f, TrackHint.HUE), b("two", "Two colors in turn", false)),
        pass {
            val s = max(3f, (0.015f + p("size") * 0.05f) * u); val gap = p("gap") * s; val pc = col("color")
            val more = (i("rows") - 1) * s; val tint = p("tint"); val pc2 = if (i("two") == 1) col("color2") else pc
            val sh = if (sp == 0) 0f else 0.25f * osc(n)
            PassFn { src, dst ->
                val d = outDist14(src, gap + s * 1.6f + more)
                System.arraycopy(src, 0, dst, 0, src.size)
                // the grid starts at the frame's corner and goes on over the room around it
                val fl = frame.left; val ft = frame.top
                val rows = ((h - ft) / s).toInt() + 1; val cols = ((w - fl) / s).toInt() + 2
                for (j in -(ft / s).toInt() - 1 until rows) for (ii in -(fl / s).toInt() - 2 until cols) {
                    val bx = fl + (ii + 0.5f + (j and 1) * 0.5f) * s; val by = ft + (j + 0.5f) * s
                    val xi = bx.toInt(); val yi = by.toInt()
                    if (xi !in 0 until w || yi !in 0 until h) continue
                    val dc = d[yi * w + xi]
                    if (dc < gap + s * 0.3f || dc > gap + s * 1.1f + more) continue
                    ball14(dst, bx + sh * s * 0.2f, by, s * 0.48f, mix(if ((ii and 1) == 0) pc else pc2, fromHsv(fr(hash(ii, j) + t), 0.25f, 1f), tint), 1f, 0.95f)
                }
            }
        },
        colors = listOf(col("color", "Pearl", 0xFFF3ECE4), col("color2", "Every other pearl", 0xFF6E7BA8)), clip = false,
    )
    fx(
        EffectType.ZIGZAG_OUTLINE, "Zigzag outline", L,
        "A sharp zigzag line runs all around the shape like a comic shock border, its teeth marching along.",
        listOf(n("count", "Teeth", 8, 120, 48, TrackHint.PLAIN), size("Tooth height", 0.35f), f("width", "Line width", 0f, 1f, 0.3f, TrackHint.WIDTH), speed("Marches / loop", -6, 6, 1),
            ch("shape", "Line", 0, "Zigzag", "Waves", "Scallops"), f("gap", "Gap", 0f, 1f, 0f, TrackHint.WIDTH), b("two", "Second line", false),
            f("mess", "Uneven teeth", 0f, 1f, 0f, TrackHint.NOISE), f("filled", "Filled up to it", 0f, 1f, 0f, TrackHint.OPACITY)),
        pass {
            val k = i("count"); val amp = max(1f, (0.006f + p("size") * 0.04f) * u); val lw = max(1f, (0.003f + p("width") * 0.012f) * u)
            val shape = i("shape"); val two = i("two") == 1; val c2 = col("color2"); val step2 = lw * 1.6f + amp * 0.4f
            val base = lw + amp * 0.3f + p("gap") * 0.08f * u; val cc = col("color"); val mess = p("mess"); val filled = p("filled"); val cf = col("fill")
            PassFn { src, dst ->
                val maxD = base + amp + lw + 2f + (if (two) step2 else 0f)
                val d = outDist14(src, maxD)
                System.arraycopy(src, 0, dst, 0, src.size)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val dd = d[i]
                    if (dd <= 0f || dd >= maxD) continue
                    val place = turn14(x + 0.5f, y + 0.5f); val s = fr(place * k - sp * t)
                    val big = if (mess > 0f) 1f - mess * (0.5f + 0.5f * sin(TAU * 11f * place) * cos(TAU * 4f * place)) else 1f
                    val o = base + amp * big * (when (shape) { 0 -> 1f - abs(s * 2f - 1f); 1 -> 0.5f - 0.5f * cos(TAU * s); else -> sin(PIF * s) })
                    if (filled > 0f) { val af = cl(o - dd + 0.5f) * filled; if (af > 0f) over14(dst, i, withA(cf, ink(af))) }
                    val a = cl(lw * 0.5f + 0.5f - abs(dd - o))
                    if (a > 0f) over14(dst, i, withA(cc, ink(a)))
                    if (two) {
                        val a2 = cl(lw * 0.5f + 0.5f - abs(dd - o - step2))
                        if (a2 > 0f) over14(dst, i, withA(c2, ink(a2)))
                    }
                }
            }
        },
        colors = listOf(col("color", "Line", 0xFF111111), col("color2", "Second line", 0xFFFF4D6D), col("fill", "Filling", 0xFFFFD21F)), clip = false,
    )
    fx(
        EffectType.STITCH_OUTLINE, "Stitched edge", L,
        "A row of sewing stitches runs just inside the edge, like a sewn patch.",
        listOf(size("Stitch length", 0.35f), f("inset", "Inset", 0f, 1f, 0.3f, TrackHint.WIDTH), speed("Runs / loop", -6, 6, 0),
            f("thick", "Thread thickness", 0.4f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), f("cover", "Stitch to gap", 0.2f, 0.95f, 0.62f, TrackHint.WIDTH), b("two", "Two rows", false),
            ch("kind", "Stitches", 0, "Straight", "Slanted", "Crossed", "Zigzag"), f("groove", "Pressed in", 0f, 1f, 0.25f, TrackHint.OPACITY)),
        pass {
            val sl = max(2f, (0.01f + p("size") * 0.04f) * u); val inset = max(2f, (0.008f + p("inset") * 0.04f) * u)
            val tw = max(1f, u * 0.005f * p("thick")); val cov = p("cover"); val two = i("two") == 1; val per = TAU * rad / (sl * 1.7f)
            val nper = max(4f, floor(per)); val th = col("color")
            val kind = i("kind"); val hh = if (kind == 0) 0f else sl * 0.35f; val groove = p("groove"); val rowUp = if (kind == 0) tw * 3.5f else tw * 2.5f + hh * 2f
            PassFn { src, dst ->
                val d = inDist14(src, (if (two) inset + rowUp else inset) + tw * 3f + hh)
                System.arraycopy(src, 0, dst, 0, src.size)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val dd = d[i]
                    if (dd <= 0f) continue
                    val rel = if (two && dd > inset + rowUp * 0.5f) dd - inset - rowUp else dd - inset
                    if (abs(rel) > tw * 1.6f + hh) continue
                    val s = fr(turn14(x + 0.5f, y + 0.5f) * nper - sp * t * 2f)
                    if (kind != 3 && s > cov) continue
                    val q = hh * (s / cov * 2f - 1f)
                    val off = when (kind) { 0 -> abs(rel); 1 -> abs(rel - q) * 0.85f; 2 -> min(abs(rel - q), abs(rel + q)) * 0.85f; else -> abs(rel - hh * (abs(s * 2f - 1f) * 2f - 1f)) * 0.75f }
                    if (off > tw * 1.6f) continue
                    val a = cl(tw * 0.5f + 0.5f - off) * (if (kind == 3) 1f else cl(min(s, cov - s) * 12f))
                    if (a <= 0f) {
                        over14(dst, i, withA(0xFF000000.toInt(), ink(groove * (1f - off / (tw * 1.6f)))))
                        continue
                    }
                    over14(dst, i, withA(shade14(th, 0.85f + 0.3f * (1f - off / tw)), ink(a)))
                }
            }
        },
        colors = listOf(col("color", "Thread", 0xFFFFFFFF)),
    )
    fx(
        EffectType.BRUSH_OUTLINE, "Brush outline", L,
        "A thick ink brush stroke around the shape, swelling and thinning, with dry-brush streaks.",
        listOf(size("Width", 0.45f), f("dry", "Dry brush", 0f, 1f, 0.4f, TrackHint.NOISE), speed("Boils / loop", 0, 12, 0), seed(),
            f("swell", "Swelling", 0f, 1.4f, 1f, TrackHint.NOISE, "×%.2f"), f("gap", "Gap", 0f, 1f, 0f, TrackHint.WIDTH), b("two", "Own outer color", false)),
        pass {
            val wd = max(1.5f, (0.006f + p("size") * 0.03f) * u); val dry = p("dry"); val sc = max(4f, u * 0.08f)
            val st = if (sp == 0) 0 else step(n); val ink0 = col("color"); val c2 = if (i("two") == 1) col("color2") else ink0; val sw = p("swell"); val gap = p("gap") * 0.06f * u
            PassFn { src, dst ->
                val d = outDist14(src, wd * 2f + 2f + gap)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val dd = d[i] - gap
                    if (dd <= 0f) continue
                    val wv = wd * (0.35f + 1.3f * noise(x / sc, y / sc, 3 + st * 5)).let { if (sw == 1f) it else 1f + (it - 1f) * sw }
                    if (dd > wv + 1f) continue
                    val streak = noise(x / (sc * 0.08f), y / (sc * 0.08f), 21 + st)
                    if (streak < dry * 0.45f) continue
                    dst[i] = withA(if (c2 == ink0) ink0 else mix(ink0, c2, cl(dd / max(1f, wv))), ink(cl(wv + 0.5f - dd)))
                }
                for (i in src.indices) if ((src[i] ushr 24) > 0) dst[i] = overPx(src[i], dst[i])
            }
        },
        colors = listOf(col("color", "Ink", 0xFF101014), col("color2", "Outside", 0xFFE0324B)), clip = false,
    )
    fx(
        EffectType.RAINBOW_OUTLINE, "Rainbow layers", L,
        "Several outlines stacked around the shape, each a color of the rainbow, the colors cycling outward.",
        listOf(n("count", "Layers", 2, 8, 5, TrackHint.PLAIN), size("Layer width", 0.3f), f("sat", "Saturation", 0f, 1f, 0.75f, TrackHint.SATURATION), speed("Cycles / loop", -6, 6, 1),
            f("start", "First hue", 0f, 1f, 0f, TrackHint.HUE), f("range", "Hue range", 0f, 1f, 1f, TrackHint.HUE), f("fade", "Fades outward", 0f, 1f, 0f, TrackHint.OPACITY),
            f("gap", "Gap", 0f, 1f, 0f, TrackHint.WIDTH), f("blend", "Colors flow together", 0f, 1f, 0f, TrackHint.SOFTNESS), f("wavy", "Wavy", 0f, 1f, 0f, TrackHint.HEIGHT)),
        pass {
            val nb = i("count"); val bw = max(1f, (0.004f + p("size") * 0.02f) * u); val s = p("sat"); val h0 = p("start"); val hr = p("range"); val fd = p("fade"); val gap = p("gap") * 0.08f * u; val bl = p("blend"); val wv = p("wavy") * 0.02f * u
            PassFn { src, dst ->
                val d = outDist14(src, nb * bw + 2f + gap + wv)
                System.arraycopy(src, 0, dst, 0, src.size)
                for (i in src.indices) {
                    if (d[i] <= 0f) continue
                    val dd = d[i] - gap - (if (wv > 0f) wv * (0.5f + 0.5f * sin(TAU * (turn14(i % w + 0.5f, i / w + 0.5f) * 14f + sp * t))) else 0f)
                    if (dd <= 0f || dd > nb * bw + 0.5f) continue
                    val idx = min(nb - 1, ((dd - 0.01f) / bw).toInt())
                    val a = cl(nb * bw + 0.5f - dd) * (1f - fd * idx / nb)
                    over14(dst, i, fromHsv(fr((idx + bl * (dd / bw - idx - 0.5f)) / nb * hr - sp * t + h0), s, 1f, ink(a)))
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.PIXEL_OUTLINE, "Pixel outline", L,
        "A chunky 8-bit outline made of square pixels, with an optional flashing two-color pattern.",
        listOf(size("Pixel size", 0.3f), b("double", "Second ring", false), speed("Flashes / loop", 0, 12, 0),
            b("corners", "Fill the corners", true), f("loose", "Gaps between pixels", 0f, 0.8f, 0f, TrackHint.WIDTH), ch("pattern", "Flashing", 0, "Checkered", "All at once", "In rows").copy(visible = { k -> k("speed") > 0f })),
        pass {
            val s = max(2, ((0.006f + p("size") * 0.025f) * u + 0.5f).toInt()); val dbl = i("double") == 1
            val full = i("corners") == 1; val pat = i("pattern"); val c1 = col("a"); val c2 = col("b"); val lo = (p("loose") * 0.5f * s + 0.5f).toInt(); val st = if (sp == 0) 0 else step(n * 2)
            PassFn { src, dst ->
                val g = cellGrid(src, s)
                fun solid(i: Int, j: Int) = A(g.at(i, j)) > 100
                fun near(i: Int, j: Int, r: Int): Boolean {
                    for (dj in -r..r) for (di in -r..r) if ((di != 0 || dj != 0) && (full || abs(di) + abs(dj) <= r) && solid(i + di, j + dj)) return true
                    return false
                }
                for (j in 0 until g.ch) for (ii in 0 until g.cw) {
                    if (solid(ii, j)) continue
                    val ring = if (near(ii, j, 1)) 1 else if (dbl && near(ii, j, 2)) 2 else 0
                    if (ring == 0) continue
                    val cc = if (ring == 2) c2 else if (sp != 0 && ((when (pat) { 0 -> ii + j; 1 -> 0; else -> j }) + st) % 2 == 0) c2 else c1
                    for (y in j * s + lo until min(h, (j + 1) * s - lo)) for (x in ii * s + lo until min(w, (ii + 1) * s - lo)) dst[y * w + x] = cc
                }
                for (i in src.indices) if ((src[i] ushr 24) > 0) dst[i] = overPx(src[i], dst[i])
            }
        },
        colors = listOf(col("a", "Outline", 0xFF111111), col("b", "Second", 0xFFFFFFFF)), clip = false,
    )
    fx(
        EffectType.BULB_OUTLINE, "Bulb outline", L,
        "Little glowing light bulbs all around the shape, chasing on and off like a theater sign.",
        listOf(size("Bulb size", 0.35f), n("pattern", "Chase every", 2, 5, 3, TrackHint.PLAIN), speed("Chases / loop", 0, 12, 4),
            f("glow", "Glow", 0f, 2f, 1f, TrackHint.OPACITY, "×%.2f"), b("two", "Two colors in turn", false),
            f("dim", "Unlit ones", 0f, 1f, 0.45f, TrackHint.EXPOSURE), f("gap", "Gap", 0f, 1f, 0f, TrackHint.WIDTH)),
        pass {
            val s = max(4f, (0.02f + p("size") * 0.05f) * u); val pat = i("pattern"); val st = if (sp == 0) 0 else step(n * pat)
            val onA = col("color"); val dim = p("dim"); val gap = p("gap") * 0.1f * u; val offA = shade14(sat(onA, 0.4f), dim); val glow = 0.5f * p("glow")
            val onB = if (i("two") == 1) col("color2") else onA; val offB = shade14(sat(onB, 0.4f), dim)
            PassFn { src, dst ->
                val d = outDist14(src, s * 1.6f + gap)
                System.arraycopy(src, 0, dst, 0, src.size)
                val rows = (h / s).toInt() + 1; val cols = (w / s).toInt() + 2
                for (j in 0 until rows) for (ii in -1 until cols) {
                    val bx = (ii + 0.5f + (j and 1) * 0.5f) * s; val by = (j + 0.5f) * s
                    val xi = bx.toInt(); val yi = by.toInt()
                    if (xi !in 0 until w || yi !in 0 until h) continue
                    val dc = d[yi * w + xi]
                    if (dc < s * 0.35f + gap || dc > s * 1.2f + gap) continue
                    val on = if ((ii and 1) == 0) onA else onB; val off = if ((ii and 1) == 0) offA else offB
                    val lit = sp == 0 || (ii + j + st) % pat != 0
                    if (lit) {
                        val gr = s * 0.95f
                        val x0 = max(0, (bx - gr).toInt()); val x1 = min(w - 1, (bx + gr).toInt())
                        val y0 = max(0, (by - gr).toInt()); val y1 = min(h - 1, (by + gr).toInt())
                        for (y in y0..y1) for (x in x0..x1) {
                            val k = 1f - hypot(x + 0.5f - bx, y + 0.5f - by) / gr
                            if (k > 0f) over14(dst, y * w + x, withA(on, ink(k * k * glow)))
                        }
                    }
                    ball14(dst, bx, by, s * 0.3f, if (lit) mix(on, -1, 0.45f) else off, 1f, if (lit) 0.9f else 0.4f)
                }
            }
        },
        colors = listOf(col("color", "Light", 0xFFFFC24A), col("color2", "Every other bulb", 0xFFFF4D6D)), clip = false,
    )
    fx(
        EffectType.OUTLINE_RIPPLE, "Outline ripples", L,
        "Copies of the outline ripple outward from the shape and fade, like rings on water.",
        listOf(size("Reach", 0.5f), n("count", "Rings", 1, 8, 3, TrackHint.PLAIN), size("Line width", 0.3f).copy(key = "width"), speed("Ripples / loop", 1, 6, 1),
            ch("way", "Ripples run", 0, "Outward", "Inward"), n("dashes", "Dashes", 0, 80, 0, TrackHint.PLAIN), b("two", "Own outer color", false),
            f("gap", "Starts at", 0f, 1f, 0f, TrackHint.WIDTH), f("wobble", "Wobbly rings", 0f, 1f, 0f, TrackHint.NOISE), f("thin", "Thinner outward", 0f, 1f, 0f, TrackHint.WIDTH)),
        pass {
            val reach = max(4f, (0.05f + p("size") * 0.35f) * u); val nr = i("count"); val lw = max(1f, (0.003f + p("width") * 0.012f) * u)
            val cc = col("color"); val c2 = if (i("two") == 1) col("color2") else cc; val sg = if (i("way") == 1) -1f else 1f; val ds = i("dashes"); val per = reach / nr
            val gap = p("gap") * 0.15f * u; val wob = p("wobble") * per * 0.35f; val thin = p("thin")
            PassFn { src, dst ->
                val d = outDist14(src, reach + 2f + gap + wob)
                System.arraycopy(src, 0, dst, 0, src.size)
                for (i in src.indices) {
                    if (d[i] <= 0f) continue
                    var dd = d[i] - gap
                    if (wob > 0f) { val a = TAU * turn14(i % w + 0.5f, i / w + 0.5f); dd += wob * sin(5f * a) * cos(3f * a + TAU * n * t) }
                    if (dd <= 0f || dd > reach) continue
                    val ph = fr(dd / per - sg * n * t)
                    val off = min(ph, 1f - ph) * per
                    if (ds > 0 && fr(turn14(i % w + 0.5f, i / w + 0.5f) * ds) > 0.6f) continue
                    val co = if (c2 == cc) cc else mix(cc, c2, dd / reach)
                    val a = cl(lw * (1f - thin * dd / reach) * 0.5f + 0.5f - off) * (1f - dd / reach)
                    if (a > 0f) over14(dst, i, withA(co, ink(a * (A(co) / 255f))))
                }
            }
        },
        colors = listOf(col("color", "Ripple", 0xFFFFFFFF), col("color2", "Outside", 0xFF39D6FF)), clip = false,
    )

    // ---- natural & worn ------------------------------------------------------------------------------
    fx(
        EffectType.MOSS, "Moss", M,
        "Patches of soft green moss grow over the element, fuzzy and speckled, keeping its shading.",
        listOf(amount("Cover", 0.6f), size("Patch size", 0.4f), speed("Grows / loop", 0, 4, 0), seed(),
            ch("grow", "Grows", 0, "All over", "From the bottom", "From the top"), f("soft", "Soft patches", 0.005f, 0.3f, 0.04f, TrackHint.SOFTNESS), f("fuzz", "Fuzz", 0f, 3f, 1f, TrackHint.NOISE, "×%.2f")),
        recolor {
            val sc = max(4f, (0.04f + p("size") * 0.2f) * u); val g1 = col("a"); val g2 = col("b")
            val cover = amt * (if (sp == 0) 1f else 0.6f + 0.4f * pulse())
            val soft = p("soft"); val fk = p("fuzz"); val gw = i("grow"); val bt = bounds.top; val bh = max(1f, bounds.height())
            val th = 0.72f - cover * 0.5f
            PixFn { c, x, y ->
                val v = fbm(x / sc, y / sc, 3) + (when (gw) { 1 -> cl((y - bt) / bh) - 0.5f; 2 -> 0.5f - cl((y - bt) / bh); else -> 0f }) * 0.7f
                val k = sm(th - soft, th + soft, v)
                if (k <= 0f) return@PixFn c
                val fz = hash(x, y, 5)
                val m0 = mix(g1, g2, cl(fbm(x / (sc * 0.15f), y / (sc * 0.15f), 7) * 1.2f - 0.1f))
                val l = (0.55f + 0.6f * lum(c)) * (1f - 0.2f * fk + 0.4f * fk * fz) * (0.85f + 0.3f * cl((v - th) * 6f))
                mixRgb(c, shade14(m0, l), k)
            }
        },
        colors = listOf(col("a", "Moss", 0xFF4F7A26), col("b", "Light moss", 0xFFA8C94A)),
    )
    fx(
        EffectType.DENIM, "Denim", M,
        "Made of faded blue denim: diagonal twill weave, white flecks and lighter worn spots.",
        listOf(amount(def = 0.85f), size("Weave size", 0.3f), f("wear", "Worn", 0f, 1f, 0.4f, TrackHint.NOISE), seed(),
            ch("weave", "Weave", 0, "Right twill", "Left twill", "Herringbone"), f("flecks", "Flecks", 0f, 0.6f, 0.07f, TrackHint.NOISE)),
        recolor {
            val per = max(2f, (0.004f + p("size") * 0.012f) * u); val wear = p("wear"); val sc = max(4f, u * 0.12f)
            val indigo = col("color"); val thr = col("thread"); val wv = i("weave"); val fl = if (p("flecks") == 0.07f) 0.93f else 1f - p("flecks"); val band = per * 8f
            PixFn { c, x, y ->
                val tw = 0.5f + 0.5f * sin(TAU * (if (wv == 0 || wv == 2 && (floor(x / band).toInt() and 1) == 0) x - y else x + y) / per)
                val fleck = if (hash(x / 2, y, 3) > fl) 0.35f else 0f
                val worn = wear * sm(0.45f, 0.8f, fbm(x / sc, y / (sc * 0.6f), 9))
                val l = (0.45f + 0.7f * lum(c)) * (0.82f + 0.25f * tw)
                val o = mix(shade14(indigo, l), thr, cl(worn * 0.8f + fleck))
                mixRgb(c, o, amt)
            }
        },
        colors = listOf(col("color", "Denim", 0xFF2D4C7C), col("thread", "Worn thread", 0xFFD7E1EC)),
    )
    fx(
        EffectType.CARDBOARD, "Cardboard", M,
        "Cut from brown corrugated cardboard: faint ridges, paper fibers and the picture printed faintly on.",
        listOf(amount(def = 0.8f), size("Ridge size", 0.35f), f("print", "Print", 0f, 1f, 0.4f, TrackHint.OPACITY), seed(),
            ch("dir", "Ridges", 0, "Level", "Upright"), f("ridges", "Ridge depth", 0f, 4f, 1f, TrackHint.CONTRAST, "×%.2f"), f("fibers", "Fibers", 0f, 5f, 1f, TrackHint.NOISE, "×%.2f")),
        recolor {
            val per = max(3f, (0.01f + p("size") * 0.04f) * u); val pr = p("print"); val up = i("dir") == 1; val rk = 0.12f * p("ridges"); val fk = 0.12f * p("fibers"); val kraft = col("color"); val sc = max(2f, u * 0.01f)
            PixFn { c, x, y ->
                val ridge = 0.5f + 0.5f * sin(TAU * (if (up) x else y) / per)
                val fib = noise(x / (sc * 6f), y / sc, 3) * 0.6f + hash(x, y, 4) * 0.4f
                val base = shade14(kraft, 0.86f + rk * ridge + fk * (fib - 0.5f))
                val o = mixRgb(base, shade14(c, 0.8f), pr * 0.6f * (1f - lum(c) * 0.5f))
                mixRgb(c, o, amt)
            }
        },
        colors = listOf(col("color", "Cardboard", 0xFFC49A6C)),
    )
}
