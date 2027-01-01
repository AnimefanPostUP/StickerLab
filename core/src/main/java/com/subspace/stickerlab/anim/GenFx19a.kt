package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The nineteenth set, part one: 30 spotlights. Those with a Darkness setting (blend REPLACE) draw the
 * element, darken the whole view but the lit spot, then add their light; the others only add light
 * (blend ADD). Everything that moves makes whole turns per loop.
 *
 * Lamps and spots are placed and sized by the frame. When the camera sees past it ([Gx.seen]), the
 * darkness covers all of that and beams go on out there ([beam]) instead of ending at the frame.
 */
fun GenReg.spotlightFx() {
    val L = EffectGroup.LIGHT
    fun warm() = col("color", "Light", 0xFFFFF1D0)
    fun bright(def: Float = 0.8f) = amount("Brightness", def)
    fun dark(def: Float = 0.65f) = f("dark", "Darkness", 0f, 1f, def, TrackHint.OPACITY)
    fun Gx.sway(k: Float) = if (sp == 0) 0f else osc(n) * k
    fun Gx.floorY() = bounds.bottom
    fun Gx.cover() = seen ?: frame
    // [ltCone] whose ends that are not inside the frame go on to the edge of what the camera sees
    // (the lamp end; the far end too with [onward])
    fun Gx.beam(c: Canvas, p: Paint, ox: Float, oy: Float, tx: Float, ty: Float, w0: Float, w1: Float, col: Int, a: Float, add: Boolean = false, onward: Boolean = false) {
        val v = seen
        var back = 0f; var on = 0f
        if (v != null) {
            val len = max(1f, hypot(tx - ox, ty - oy)); val dx = (tx - ox) / len; val dy = (ty - oy) / len
            fun inside(x: Float, y: Float) = x > frame.left && x < frame.right && y > frame.top && y < frame.bottom
            // how far from (x, y) along (ux, uy) until [v] is left
            fun out(x: Float, y: Float, ux: Float, uy: Float, wd: Float): Float {
                val kx = if (ux > 0.01f) (v.right - x) / ux else if (ux < -0.01f) (v.left - x) / ux else Float.MAX_VALUE
                val ky = if (uy > 0.01f) (v.bottom - y) / uy else if (uy < -0.01f) (v.top - y) / uy else Float.MAX_VALUE
                val k = min(kx, ky)
                return if (k <= 0f || k == Float.MAX_VALUE) 0f else k + wd * 2f
            }
            // (a pointed lamp only tapers off a little way behind itself)
            if (!inside(ox, oy)) back = out(ox, oy, -dx, -dy, w0).let { if (w0 < w1 * POINTED) min(it, len * 0.4f) else it }
            if (onward && !inside(tx, ty)) on = out(tx, ty, dx, dy, w1)
        }
        ltCone(c, p, ox, oy, tx, ty, w0, w1, col, a, add, back, on)
    }

    fx(
        EffectType.SPOT_STAGE, "Stage spotlight", L,
        "The stage goes dark and one spotlight shines down on the element, with a pool of light at its feet.",
        listOf(bright(), size("Spot size", 0.4f), dark(), speed("Sways / loop", 0, 4, 1), f("lamp", "Lamp position", -1f, 1f, 0f, TrackHint.WIDTH), n("lamps", "Lamps", 1, 5, 1, TrackHint.PLAIN)),
        draw { c, p ->
            val r = frame; val cc = col("color"); val s = p("size"); val x = cx + sway(rad * 0.25f); val fy = floorY()
            lay(c, p)
            ltDark(c, p, cover(), x, cy, rad * (1.2f + s * 1.6f), p("dark"))
            val lamps = i("lamps")
            for (k in 0 until lamps) beam(c, p, x + (p("lamp") + (k - (lamps - 1) / 2f) * 0.5f) * r.width() * 0.5f, r.top - rad * 0.2f, x, fy, rad * 0.08f, rad * (0.7f + s), cc, 0.5f * amt / kotlin.math.sqrt(lamps.toFloat()), add = true)
            ltPool(c, p, x, fy, rad * (0.9f + s), rad * 0.22f * (1f + s), cc, 0.7f * amt, add = true)
            ltPool(c, p, x, cy, rad * 1.1f, rad * 1.1f, cc, 0.2f * amt, add = true); true
        },
        colors = listOf(warm()), blend = ModBlend.REPLACE, clip = false,
    )
    fx(
        EffectType.SPOT_CROSS, "Crossing spotlights", L,
        "Two spotlights from the top corners sweep back and forth and cross over the element.",
        listOf(bright(), size("Beam width", 0.4f), speed("Sweeps / loop", 1, 6, 1), f("sweep", "Sweep width", 0f, 1f, 0.5f, TrackHint.WIDTH), ch("from", "Lamps", 0, "Above", "Below", "In all four corners")),
        draw { c, p ->
            val r = frame; val w = rad * (0.4f + p("size") * 0.9f); val fy = max(floorY(), cy + rad)
            for (k in 0..1) {
                val sg = if (k == 0) 1f else -1f; val ox = if (k == 0) r.left else r.right
                val tx = cx + sg * osc(n, 0.25f * k) * rad * 1.6f * (2f * p("sweep"))
                val cc = if (k == 0) col("a") else col("b")
                val from = i("from")
                if (from != 1) {
                    beam(c, p, ox, r.top, tx, fy, w * 0.08f, w, cc, 0.6f * amt, add = true)
                    ltPool(c, p, tx, fy, w * 1.1f, w * 0.3f, cc, 0.55f * amt, add = true)
                }
                // from the floor the light goes on past the element
                if (from != 0) beam(c, p, ox, r.bottom, tx, min(r.top, cy - rad), w * 0.08f, w, cc, 0.6f * amt, add = true)
            }
            true
        },
        colors = listOf(col("a", "Left", 0xFFFFE9B8), col("b", "Right", 0xFFBFD8FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SPOT_RGB, "RGB spotlights", L,
        "Red, green and blue spotlights circle the element; where they overlap they mix to white.",
        listOf(bright(), size("Spot size", 0.5f), f("spread", "Spread", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Turns / loop", -4, 4, 1)),
        draw { c, p ->
            val r = frame; val sz = rad * (0.6f + p("size") * 0.9f); val d = rad * (0.15f + p("spread") * 0.8f)
            val cols = intArrayOf(col("a"), col("b"), col("c"))
            for (k in 0..2) {
                val a = TAU * (sp * t + k / 3f)
                val tx = cx + cos(a) * d; val ty = cy + sin(a) * d * 0.7f
                val ox = r.left + r.width() * (0.2f + 0.3f * k)
                beam(c, p, ox, r.top, tx, ty, sz * 0.06f, sz * 0.8f, cols[k], 0.35f * amt, add = true)
                ltPool(c, p, tx, ty, sz, sz, cols[k], 0.6f * amt, add = true)
            }
            true
        },
        colors = listOf(col("a", "Light 1", 0xFFFF2A2A), col("b", "Light 2", 0xFF2AFF4A), col("c", "Light 3", 0xFF3A5AFF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SPOT_CHASE, "Chase downlights", L,
        "A row of downlights along the top switches on one after another, running across the stage.",
        listOf(bright(), n("count", "Lights", 3, 12, 6, TrackHint.PLAIN), b("rainbow", "Rainbow", false), speed("Runs / loop", 1, 8, 2), ch("dir", "Runs", 0, "Left to right", "Right to left")),
        draw { c, p ->
            val r = frame; val nk = i("count"); val fy = max(floorY(), cy + rad * 0.8f); val w = r.width() / nk * 0.45f; val rb = p("rainbow") > 0.5f
            for (k in 0 until nk) {
                val q = fr(n * t - k.toFloat() / nk); val on = exp(-q * 6f) + exp(-(1f - q) * 30f)
                val x = r.left + r.width() * ((if (i("dir") == 0) k else nk - 1 - k) + 0.5f) / nk; val cc = ltHue(rb, col("color"), k.toFloat() / nk)
                ltCone(c, p, x, r.top, x, fy, w * 0.1f, w, cc, 0.55f * amt * on, add = true)
                ltPool(c, p, x, fy, w * 1.1f, w * 0.28f, cc, 0.6f * amt * on, add = true)
                ltFlare(c, p, x, r.top, w * 0.4f, cc, 0.4f + 0.6f * on, add = true)
            }
            true
        },
        colors = listOf(warm()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SPOT_SEARCH, "Searching spotlight", L,
        "In the dark, a spotlight wanders around looking for the element, finds it and holds, then loses it again.",
        listOf(bright(), size("Spot size", 0.4f), dark(0.75f), speed("Searches / loop", 1, 4, 1), f("range", "Search area", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = frame; val q = fr(n * t); val land = sm(0.45f, 0.6f, q) * (1f - sm(0.88f, 0.98f, q))
            val wx = cx + sin(TAU * q * 2f) * r.width() * 0.32f * (2f * p("range")); val wy = cy + sin(TAU * q * 3f + 1f) * r.height() * 0.22f * (2f * p("range"))
            val x = lerp(wx, cx, land); val y = lerp(wy, cy, land); val sz = rad * (0.9f + p("size") * 1.2f)
            lay(c, p)
            ltDark(c, p, cover(), x, y, sz * 1.4f, p("dark"))
            ltPool(c, p, x, y, sz, sz, col("color"), 0.45f * amt, add = true); true
        },
        colors = listOf(warm()), blend = ModBlend.REPLACE, clip = false,
    )
    fx(
        EffectType.SPOT_SNAP, "Spot on!", L,
        "Total darkness, then the spotlight slams on with a flash, holds on the element, and goes dark again.",
        listOf(bright(), size("Spot size", 0.4f), dark(0.9f), speed("Times / loop", 1, 4, 1), f("flash", "Flash", 0f, 1f, 0.5f, TrackHint.OPACITY)),
        draw { c, p ->
            val r = frame; val q = fr(n * t); val on = sm(0.15f, 0.17f, q) * (1f - sm(0.88f, 0.96f, q))
            val flash = if (q > 0.15f) exp(-(q - 0.15f) * 25f) * (2f * p("flash")) else 0f; val sz = rad * (1f + p("size") * 1.4f)
            lay(c, p)
            ltDark(c, p, cover(), cx, cy, sz * 1.3f * on * (1f + 0.15f * flash), p("dark"))
            if (on > 0f) {
                beam(c, p, cx, r.top - rad * 0.2f, cx, floorY(), rad * 0.08f, sz * 0.7f, col("color"), 0.45f * amt * on, add = true)
                ltPool(c, p, cx, cy, sz, sz, col("color"), (0.25f + 0.6f * flash) * amt * on, add = true)
            }
            true
        },
        colors = listOf(warm()), blend = ModBlend.REPLACE, clip = false,
    )
    fx(
        EffectType.SPOT_IRIS, "Iris close", L,
        "The old cartoon ending: a black circle closes in on the element, holds, shuts, and opens again.",
        listOf(f("hold", "Hold size", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Closes / loop", 1, 4, 1), ch("shape", "Shape", 0, *IRIS_SHAPES.toTypedArray()), f("least", "Smallest opening", 0f, 1f, 0f, TrackHint.WIDTH), n("turn", "Turns / close", -3, 3, 0).copy(visible = { k -> k("shape") > 0.5f })),
        draw { c, p ->
            val r = frame; val q = fr(n * t); val big = hypot(r.width(), r.height())
            val hold = rad * (0.9f + p("hold") * 1.2f); val least = hold * p("least")
            var rr = when {
                q < 0.3f -> lerp(big, hold, sm(0f, 0.3f, q))
                q < 0.6f -> hold
                q < 0.7f -> lerp(hold, least, sm(0.6f, 0.7f, q))
                q < 0.78f -> least
                else -> lerp(least, big, sm(0.78f, 1f, q))
            }
            val v = cover()
            val all = hypot(max(cx - v.left, v.right - cx), max(cy - v.top, v.bottom - cy))
            // (the far end of its way only: well past the frame's corners)
            if (seen != null && all > big) rr += (all - big) * sm(big * 0.75f, big, rr)
            lay(c, p)
            val path = Path(); path.fillType = Path.FillType.EVEN_ODD
            path.addRect(v.left - 2f, v.top - 2f, v.right + 2f, v.bottom + 2f, Path.Direction.CW)
            val shape = i("shape")
            if (rr > 0.5f && shape == 0) path.addCircle(cx, cy, rr, Path.Direction.CW)
            else if (rr > 0.5f) {
                val hole = Path()
                irisHole(hole, shape, cx, cy, rr * lerp(1f, irisCover(shape), sm(hold, big, rr)))
                if (i("turn") != 0) hole.transform(android.graphics.Matrix().apply { setRotate(360f * i("turn") * q, cx, cy) })
                path.addPath(hole)
            }
            fill(p, col("color")); c.drawPath(path, p); true
        },
        colors = listOf(col("color", "Curtain", 0xFF000000)), blend = ModBlend.REPLACE, clip = false,
    )
    fx(
        EffectType.SPOT_WATCHTOWER, "Watchtower light", L,
        "A hard beam from a tower in the corner sweeps along the ground, back and forth.",
        listOf(bright(), size("Beam width", 0.35f), ch("from", "Tower", 0, "Right", "Left", "Both"), speed("Sweeps / loop", 1, 6, 1)),
        draw { c, p ->
            val r = frame; val from = i("from"); val fy = floorY(); val w = rad * (0.35f + p("size") * 0.8f)
            // two towers sweep against each other
            for (tower in 0..(if (from == 2) 1 else 0)) {
                val right = if (from == 2) tower == 0 else from == 0; val ox = if (right) r.right else r.left
                val x = r.left + r.width() * (0.5f + 0.42f * osc(n) * (if (tower == 0) 1f else -1f))
                ltCone(c, p, ox, r.top, x, fy, w * 0.05f, w, col("color"), 0.75f * amt, add = true)
                ltPool(c, p, x, fy, w * 1.25f, w * 0.4f, col("color"), 0.8f * amt, add = true)
                ltFlare(c, p, ox, r.top, w * 0.7f, col("color"), amt, add = true)
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFFEFF6FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SPOT_HELICOPTER, "Helicopter spotlight", L,
        "A shaky searchlight from a helicopter above locks onto the element, flickering with the rotor.",
        listOf(bright(), size("Spot size", 0.4f), dark(0.55f), speed("Shake", 1, 6, 2), f("flicker", "Rotor flicker", 0f, 3f, 1f, TrackHint.STROBE, "×%.1f"), f("wander", "Shake width", 0f, 4f, 1f, TrackHint.WIDTH, "×%.1f"), f("from", "Helicopter from the left", 0f, 1f, 0.3f, TrackHint.PLAIN)),
        draw { c, p ->
            val r = frame; val sz = rad * (0.9f + p("size") * 1.1f)
            val wd = p("wander"); val x = cx + osc(n * 3, 0.1f) * rad * 0.12f * wd + osc(n, 0.3f) * rad * 0.2f * wd; val y = cy + osc(n * 2, 0.6f) * rad * 0.1f * wd
            val ox = r.left + r.width() * (p("from") + 0.05f * osc(n)); val rotor = 0.85f + 0.15f * osc(n * 12) * p("flicker")
            lay(c, p)
            ltDark(c, p, cover(), x, y, sz * 1.4f, p("dark"))
            beam(c, p, ox, r.top - rad, x, y, rad * 0.05f, sz * 0.9f, col("color"), 0.4f * amt * rotor, add = true)
            ltPool(c, p, x, y, sz, sz, col("color"), 0.55f * amt * rotor, add = true); true
        },
        colors = listOf(col("color", "Light", 0xFFF2F6FF)), blend = ModBlend.REPLACE, clip = false,
    )
    fx(
        EffectType.SPOT_SHADOW, "Long shadow", L,
        "A low spotlight from the side throws the element's long shadow up the wall behind it; as the light swings, the shadow leans.",
        listOf(bright(), f("length", "Shadow length", 0f, 1f, 0.5f, TrackHint.HEIGHT), f("shade", "Shadow", 0f, 1f, 0.6f, TrackHint.OPACITY), dark(0.45f), speed("Swings / loop", 0, 4, 1), ch("side", "Light from", 0, "The left", "The right")),
        draw { c, p ->
            val r = frame; val fy = floorY(); val sw = if (sp == 0) 0f else osc(n)
            val kx = (if (i("side") == 0) -1f else 1f) * (0.45f + 0.35f * sw); val ox = cx + kx * rad * 2.6f
            val m = android.graphics.Matrix(); m.setScale(1f, 1f + p("length") * 1.3f, cx, fy); m.postSkew(kx, 0f, cx, fy)
            lay(c, p, m, p("shade"), scaleCm(0f, 0f, 0f))
            lay(c, p)
            ltDark(c, p, cover(), cx, cy, rad * 2.4f, p("dark"))
            ltCone(c, p, ox, fy - rad * 0.15f, cx, cy, rad * 0.08f, rad * 1.2f, col("color"), 0.45f * amt, add = true)
            ltFlare(c, p, ox, fy - rad * 0.15f, rad * 0.35f, col("color"), amt, add = true); true
        },
        colors = listOf(col("color", "Light", 0xFFFFE2B0)), blend = ModBlend.REPLACE, clip = false,
    )
    fx(
        EffectType.SPOT_UPLIGHTS, "Uplights", L,
        "Colored uplights on the floor shine up past the element, slowly fanning and changing color.",
        listOf(bright(0.7f), n("count", "Lights", 2, 8, 4, TrackHint.PLAIN), b("rainbow", "Rainbow", true), speed("Waves / loop", 1, 6, 1), f("fan", "Fan", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = frame; val nk = i("count"); val fy = max(floorY(), cy); val rb = p("rainbow") > 0.5f
            for (k in 0 until nk) {
                val f = (k + 0.5f) / nk; val ox = cx + (f - 0.5f) * rad * 3f
                val a = -PIF / 2f + (f - 0.5f) * 0.8f * (2f * p("fan")) + 0.18f * osc(n, f)
                val len = r.height() * 1.1f; val cc = ltHue(rb, col("color"), f + t)
                beam(c, p, ox, fy, ox + cos(a) * len, fy + sin(a) * len, rad * 0.06f, rad * 0.7f, cc, 0.5f * amt, add = true, onward = true)
                ltFlare(c, p, ox, fy, rad * 0.25f, cc, 0.8f * amt, add = true)
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFF8A5CFF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SPOT_BACK, "Back spotlight", L,
        "A strong light right behind the element turns it into a dark shape in a halo, with beams fanning upward.",
        listOf(bright(0.9f), size("Halo size", 0.5f), n("count", "Beams", 0, 12, 6, TrackHint.PLAIN), speed("Breaths / loop", 0, 4, 1), f("spread", "Spread", 0f, 1f, 0.5f, TrackHint.WIDTH), ch("round", "Beams go", 0, "Upward", "All around"), n("spin", "Turns / loop", -4, 4, 0)),
        draw { c, p ->
            val r = frame; val br = if (sp == 0) 1f else 0.85f + 0.15f * osc(n); val hs = rad * (1.2f + p("size") * 1.8f) * br; val nk = i("count")
            ltFlare(c, p, cx, cy, hs, col("color"), amt)
            val len = hypot(r.width(), r.height())
            for (k in 0 until nk) {
                val a = (if (i("round") == 1) TAU * k / nk else -PIF / 2f + ((k + 0.5f) / nk - 0.5f) * 2.2f * (2f * p("spread"))) + TAU * i("spin") * t
                beam(c, p, cx, cy, cx + cos(a) * len, cy + sin(a) * len, rad * 0.1f, rad * 0.8f, col("color"), 0.35f * amt * br, onward = true)
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFFFFF4DA)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SPOT_COLOR_WASH, "Drifting colors", L,
        "Big soft pools of colored light drift across the scene and over the element, changing hue.",
        listOf(bright(0.6f), n("count", "Pools", 2, 6, 3, TrackHint.PLAIN), size("Pool size", 0.5f), speed("Drifts / loop", 1, 4, 1), b("rainbow", "Rainbow", true)),
        draw { c, p ->
            val r = frame; val nk = i("count"); val sz = rad * (1.2f + p("size") * 2f)
            for (k in 0 until nk) {
                val ph = k.toFloat() / nk
                val x = r.centerX() + sin(TAU * (n * t + ph)) * r.width() * 0.32f; val y = cy + cos(TAU * (n * t + ph) * 2f) * rad * 0.5f
                ltPool(c, p, x, y, sz, sz * 0.8f, if (p("rainbow") > 0.5f) fromHsv(fr(ph + t), 0.85f, 1f) else col("color"), 0.5f * amt, add = true)
            }
            true
        },
        colors = listOf(col("color", "Color (no rainbow)", 0xFF7A5CFF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SPOT_PIN, "Pin spot", L,
        "A tight narrow beam from straight above picks out the top of the element, with dust sparkling in it.",
        listOf(bright(0.9f), size("Beam width", 0.25f), n("count", "Dust", 0, 60, 24, TrackHint.PLAIN), speed("Drifts / loop", 1, 4, 1), seed(), f("aim", "Aim height", 0f, 1f, 0.3f, TrackHint.HEIGHT)),
        draw { c, p ->
            val r = frame; val tgt = anchorAt(0.5f, p("aim")); val w = rad * (0.2f + p("size") * 0.6f); val cc = col("color")
            beam(c, p, tgt.x, r.top, tgt.x, tgt.y, w * 0.4f, w, cc, 0.6f * amt, add = true)
            ltPool(c, p, tgt.x, tgt.y, w * 1.3f, w * 1.1f, cc, 0.5f * amt, add = true)
            val h = tgt.y - r.top
            for (k in 0 until i("count")) {
                val s = fr(hash(k, 1) + n * t * (1 + k % 2)); val y = r.top + h * s
                val x = tgt.x + (hash(k, 3) - 0.5f) * 2f * lerp(w * 0.4f, w, s) * 0.9f + osc(n, hash(k, 4)) * w * 0.08f
                fill(p, withA19(-1, amt * (0.4f + 0.6f * abs(osc(n * 2, hash(k, 5)))))); ltAdd(p)
                c.drawCircle(x, y, max(0.7f, u * 0.0022f), p)
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFFFFF7E6)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SPOT_DUSTY, "Dusty beam", L,
        "One wide slanted beam falls across the element, full of slowly drifting, glinting dust.",
        listOf(bright(0.7f), size("Beam width", 0.5f), n("count", "Dust", 0, 120, 50, TrackHint.PLAIN), ch("from", "From", 0, "Top left", "Top right"), speed("Drifts / loop", 1, 4, 1), seed(), f("dust", "Dust size", 0.4f, 5f, 1f, TrackHint.WIDTH, "×%.1f"), f("lamp", "Lamp from the side", -0.3f, 1f, 0.1f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = frame; val left = i("from") == 0; val ox = if (left) r.left + r.width() * p("lamp") else r.right - r.width() * p("lamp")
            val tx = cx + (if (left) 1f else -1f) * rad * 0.6f; val ty = floorY(); val w = rad * (0.5f + p("size") * 1.2f); val cc = col("color"); val dc = if (A(col("dustc")) > 0) col("dustc") else cc
            beam(c, p, ox, r.top, tx, ty, w * 0.5f, w, cc, 0.55f * amt, add = true)
            for (k in 0 until i("count")) {
                val s = hash(k, 1); val across = (hash(k, 2) - 0.5f) * 1.8f
                val drift = fr(hash(k, 3) + n * t); val bx = lerp(ox, tx, s); val by = lerp(r.top, ty, s); val wd = lerp(w * 0.5f, w, s)
                val x = bx + across * wd + sin(TAU * drift) * w * 0.12f; val y = by + (drift - 0.5f) * w * 0.3f
                // (faded where it jumps back to drift again)
                val tw = (0.3f + 0.7f * abs(osc(n * 3, hash(k, 4)))) * min(1f, 5f * min(drift, 1f - drift))
                fill(p, withA19(dc, amt * tw * 0.9f)); ltAdd(p); c.drawCircle(x, y, max(0.7f, u * (0.0015f + 0.002f * hash(k, 5)) * p("dust")), p)
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFFFFE6B0), col("dustc", "Dust (see-through = light)", 0x00FFFFFF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SPOT_BALLROOM, "Ballroom spots", L,
        "A dim ballroom: soft pools of light glide over the floor around the element in waltzing circles.",
        listOf(bright(0.7f), n("count", "Spots", 2, 8, 4, TrackHint.PLAIN), dark(0.5f), speed("Turns / loop", -3, 3, 1), size("Floor ring", 0.5f), f("tones", "Many colors", 0f, 1f, 0.3f)),
        draw { c, p ->
            val r = frame; val nk = i("count"); val fy = floorY()
            lay(c, p)
            ltDark(c, p, cover(), cx, cy, rad * 1.6f, p("dark"))
            for (k in 0 until nk) {
                val a = TAU * (sp * t + k.toFloat() / nk); val small = TAU * (sp * t * 3 + k * 0.37f)
                val x = cx + cos(a) * rad * 1.8f * (0.5f + p("size")) + cos(small) * rad * 0.35f; val y = fy + sin(a) * rad * 0.35f * (0.5f + p("size")) + sin(small) * rad * 0.1f
                ltPool(c, p, x, y, rad * 0.7f, rad * 0.25f, mix19(col("color"), fromHsv(k.toFloat() / nk, 0.4f + 0.5f * (p("tones") - 0.3f).coerceAtLeast(0f), 1f), p("tones")), 0.6f * amt, add = true)
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFFFFEBC8)), blend = ModBlend.REPLACE, clip = false,
    )
    fx(
        EffectType.SPOT_CASCADE, "Spot cascade", L,
        "Like a game show reveal: spotlights pop on one by one across the stage, all blaze together, then cut out.",
        listOf(bright(), n("count", "Spots", 3, 10, 5, TrackHint.PLAIN), b("rainbow", "Rainbow", false), speed("Reveals / loop", 1, 4, 1), ch("order", "Order", 0, "Left to right", "Right to left", "Middle out")),
        draw { c, p ->
            val r = frame; val nk = i("count"); val q = fr(n * t); val fy = max(floorY(), cy + rad * 0.8f); val w = r.width() / nk * 0.5f; val rb = p("rainbow") > 0.5f
            for (k in 0 until nk) {
                val turn = when (i("order")) { 1 -> (nk - 1 - k).toFloat(); 2 -> abs(k - (nk - 1) / 2f) * 2f; else -> k.toFloat() }
                val st = turn / nk * 0.55f; val on = sm(st, st + 0.03f, q) * (1f - sm(0.88f, 0.93f, q))
                val blaze = 1f + 0.5f * exp(-abs(q - 0.65f) * 20f)
                val x = r.left + r.width() * (k + 0.5f) / nk; val cc = ltHue(rb, col("color"), k.toFloat() / nk)
                beam(c, p, x, r.top, x, fy, w * 0.08f, w, cc, 0.55f * amt * on * blaze, add = true)
                ltPool(c, p, x, fy, w * 1.1f, w * 0.28f, cc, 0.6f * amt * on, add = true)
            }
            true
        },
        colors = listOf(warm()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SPOT_HEARTBEAT, "Heartbeat spot", L,
        "The spotlight on the element pulses like a heartbeat: ba-dum, ba-dum.",
        listOf(bright(), size("Spot size", 0.4f), dark(0.7f), speed("Beats / loop", 1, 8, 2), f("beat", "Beat size", 0f, 4f, 1f, TrackHint.WIDTH, "×%.1f"), b("double", "Double beat", true), f("ring", "Pulse ring", 0f, 1f, 0f, TrackHint.OPACITY)),
        draw { c, p ->
            val r = frame; val q = fr(n * t)
            val beat = exp(-((q - 0.1f) / 0.04f).let { it * it }) + (if (i("double") == 1) 0.7f else 0f) * exp(-((q - 0.27f) / 0.04f).let { it * it })
            val sz = rad * (1f + p("size") * 1.2f) * (1f + 0.18f * beat * p("beat"))
            lay(c, p)
            ltDark(c, p, cover(), cx, cy, sz * 1.3f, p("dark") * (1f - 0.25f * beat))
            ltPool(c, p, cx, cy, sz, sz, col("color"), (0.25f + 0.35f * beat) * amt, add = true)
            if (p("ring") > 0f) {
                val rq = fr(q - 0.1f)
                ltAdd(stroke(p, withA19(col("color"), p("ring") * amt * (1f - rq) * sm(0f, 0.05f, rq)), max(1f, rad * 0.09f * (1f - 0.6f * rq))))
                c.drawCircle(cx, cy, sz * (0.75f + 1.6f * rq), p)
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFFFF8A8A)), blend = ModBlend.REPLACE, clip = false,
    )
    fx(
        EffectType.SPOT_FAILING, "Failing spotlight", L,
        "An old spotlight that keeps sputtering: it flickers, dies for a moment, and buzzes back on.",
        listOf(bright(), size("Spot size", 0.4f), dark(0.75f), speed("Fits / loop", 1, 6, 2), seed(), f("out", "Failing part", 0.05f, 0.45f, 0.25f, TrackHint.STROBE), f("lamp", "Lamp to the side", -1f, 1f, 0f, TrackHint.ANGLE), f("least", "Light while out", 0f, 0.7f, 0.05f, TrackHint.OPACITY)),
        draw { c, p ->
            val r = frame; val q = fr(n * t); val slot = floor(fr(t) * 48f).toInt()
            val fit = q in 0.55f..(0.8f + (p("out") - 0.25f)); val on = if (!fit) 1f else if (hash(slot, 7) > 0.55f) 0.8f else p("least")
            val buzz = 0.92f + 0.08f * osc(97); val sz = rad * (1f + p("size") * 1.2f)
            lay(c, p)
            ltDark(c, p, cover(), cx, cy, sz * 1.3f * on, p("dark"))
            beam(c, p, cx + p("lamp") * r.width() * 0.6f, r.top - rad * 0.2f, cx, floorY(), rad * 0.08f, sz * 0.7f, col("color"), 0.45f * amt * on * buzz, add = true)
            ltPool(c, p, cx, cy, sz, sz, col("color"), 0.3f * amt * on * buzz, add = true); true
        },
        colors = listOf(col("color", "Light", 0xFFFFF0C0)), blend = ModBlend.REPLACE, clip = false,
    )
    fx(
        EffectType.SPOT_GELS, "Color gels", L,
        "A stage spotlight on the element runs through colored gels, fading from one color to the next.",
        listOf(bright(), n("count", "Gels", 2, 8, 4, TrackHint.PLAIN), size("Spot size", 0.4f), speed("Rounds / loop", 1, 4, 1), f("hue", "Start hue", 0f, 1f, 0f, TrackHint.PLAIN)),
        draw { c, p ->
            val r = frame; val nk = i("count"); val pos = fr(n * t) * nk; val k = floor(pos).toInt()
            val f = sm(0.8f, 1f, pos - k); val cc = mix19(fromHsv(fr(k.toFloat() / nk + p("hue")), 0.8f, 1f), fromHsv(fr(((k + 1) % nk).toFloat() / nk + p("hue")), 0.8f, 1f), f)
            val sz = rad * (0.9f + p("size") * 1.2f)
            beam(c, p, cx, r.top - rad * 0.2f, cx, floorY(), rad * 0.08f, sz * 0.7f, cc, 0.5f * amt, add = true)
            ltPool(c, p, cx, cy, sz, sz, cc, 0.45f * amt, add = true)
            ltPool(c, p, cx, floorY(), sz, sz * 0.25f, cc, 0.6f * amt, add = true); true
        },
        blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SPOT_RING, "Ring of spots", L,
        "Spots on the floor in a ring around the element turn and light up one after another.",
        listOf(bright(), n("count", "Spots", 4, 16, 8, TrackHint.PLAIN), b("rainbow", "Rainbow", true), speed("Turns / loop", -4, 4, 1), size("Ring size", 0.5f)),
        draw { c, p ->
            val nk = i("count"); val fy = floorY(); val rx = rad * 1.8f * (0.5f + p("size")); val rb = p("rainbow") > 0.5f
            for (k in 0 until nk) {
                val f = k.toFloat() / nk; val a = TAU * (f + sp * t)
                val on = 0.35f + 0.65f * exp(-fr(n * t * 2 - f) * 5f)
                ltPool(c, p, cx + cos(a) * rx, fy + sin(a) * rx * 0.3f, rad * 0.35f, rad * 0.12f, ltHue(rb, col("color"), f), amt * on, add = true)
            }
            true
        },
        colors = listOf(warm()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SPOT_SPIRAL, "Spiral spots", L,
        "Spots of light spiral in toward the element from all around and melt into it.",
        listOf(bright(), n("count", "Spots", 3, 16, 8, TrackHint.PLAIN), b("rainbow", "Rainbow", true), speed("Spirals / loop", 1, 4, 1), ch("dir", "Spiral", 0, "Inward", "Outward"), f("turns", "Turns", 0f, 3f, 1.5f, TrackHint.ANGLE)),
        draw { c, p ->
            val r = frame; val nk = i("count"); val far = hypot(r.width(), r.height()) * 0.5f; val rb = p("rainbow") > 0.5f
            for (k in 0 until nk) {
                val f = k.toFloat() / nk; val life = fr(n * t + f); val q = if (i("dir") == 0) life else 1f - life; val d = far * (1f - q)
                val a = TAU * (q * p("turns") + f)
                ltPool(c, p, cx + cos(a) * d, cy + sin(a) * d * 0.8f, rad * (0.25f + 0.25f * (1f - q)), rad * (0.25f + 0.25f * (1f - q)), ltHue(rb, col("color"), f), amt * sin(PIF * q), add = true)
            }
            true
        },
        colors = listOf(warm()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SPOT_SIDE, "Side lights", L,
        "Theatre side lighting: a warm light from the left and a cool one from the right graze the element.",
        listOf(bright(0.7f), size("Beam width", 0.5f), speed("Breaths / loop", 0, 4, 1), f("height", "Lamp height", 0f, 1f, 0.5f, TrackHint.HEIGHT)),
        draw { c, p ->
            val r = frame; val w = rad * (0.6f + p("size") * 1.2f)
            for (k in 0..1) {
                val sg = if (k == 0) 1f else -1f; val ox = if (k == 0) r.left else r.right
                val br = if (sp == 0) 1f else 0.8f + 0.2f * osc(n, 0.5f * k)
                val cc = if (k == 0) col("a") else col("b")
                beam(c, p, ox, cy - rad * (1.2f * p("height")), cx + sg * rad * 0.2f, cy, w * 0.1f, w, cc, 0.5f * amt * br, add = true)
                ltPool(c, p, cx - sg * rad * 0.45f, cy, rad * 0.8f, rad * 1.1f, cc, 0.35f * amt * br, add = true)
            }
            true
        },
        colors = listOf(col("a", "Left", 0xFFFFB45A), col("b", "Right", 0xFF6AA8FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SPOT_MOONBEAM, "Moonbeam", L,
        "A pale blue moonbeam slants down onto the element, with tiny lights twinkling inside it.",
        listOf(bright(0.6f), size("Beam width", 0.45f), n("count", "Twinkles", 0, 40, 16, TrackHint.PLAIN), speed("Twinkles / loop", 1, 6, 2), seed(), ch("side", "Moon", 0, "On the right", "On the left")),
        draw { c, p ->
            val r = frame; val ox = if (i("side") == 0) r.right - r.width() * 0.12f else r.left + r.width() * 0.12f; val w = rad * (0.6f + p("size") * 1.1f); val cc = col("color")
            beam(c, p, ox, r.top, cx, floorY(), w * 0.45f, w, cc, 0.5f * amt, add = true)
            ltPool(c, p, cx, floorY(), w * 1.2f, w * 0.3f, cc, 0.45f * amt, add = true)
            for (k in 0 until i("count")) {
                val s = hash(k, 1); val x = lerp(ox, cx, s) + (hash(k, 2) - 0.5f) * lerp(w * 0.45f, w, s) * 1.6f; val y = lerp(r.top, floorY(), s)
                val tw = max(0f, osc(n, hash(k, 3)))
                ltFlare(c, p, x, y, u * 0.012f * (0.5f + hash(k, 4)), cc, amt * tw, add = true)
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFFBFD6FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SPOT_SWEEP, "Sweep reveal", L,
        "In the dark, a spotlight sweeps across the scene, catching the element as it passes.",
        listOf(bright(), size("Spot size", 0.4f), dark(0.85f), ch("dir", "Direction", 0, "Left to right", "Right to left", "Top to bottom", "Bottom to top"), speed("Sweeps / loop", 1, 4, 1)),
        draw { c, p ->
            val r = frame; val q = fr(n * t); val sz = rad * (0.9f + p("size") * 1.2f)
            val dir = i("dir"); val down = dir >= 2; val qq = if (dir % 2 == 0) q else 1f - q
            val x = if (down) cx else lerp(r.left - sz * 1.5f, r.right + sz * 1.5f, qq)
            val y = if (down) lerp(r.top - sz * 1.5f, r.bottom + sz * 1.5f, qq) else cy
            // gone while it cannot reach the frame: seen further off, the loop's jump back would show
            val off = if (down) max(r.top - y, y - r.bottom) else max(r.left - x, x - r.right)
            val vis = 1f - sm(sz * 1.36f, sz * 1.5f, off)
            lay(c, p)
            ltDark(c, p, cover(), x, y, sz * 1.35f * vis, p("dark"))
            ltPool(c, p, x, y, sz, sz, col("color"), 0.4f * amt * vis, add = true); true
        },
        colors = listOf(warm()), blend = ModBlend.REPLACE, clip = false,
    )
    fx(
        EffectType.SPOT_STAR_ENTRANCE, "Star entrance", L,
        "The spotlight lands on the element with a burst of sparkles, holds, and fades for the next entrance.",
        listOf(bright(), n("count", "Sparkles", 4, 30, 14, TrackHint.PLAIN), dark(0.7f), speed("Entrances / loop", 1, 4, 1), seed(), size("Sparkle size", 0.5f)),
        draw { c, p ->
            val r = frame; val q = fr(n * t); val on = sm(0.1f, 0.14f, q) * (1f - sm(0.85f, 0.97f, q)); val sz = rad * 1.5f
            lay(c, p)
            ltDark(c, p, cover(), cx, cy, sz * 1.3f * max(0.05f, on), p("dark"))
            ltPool(c, p, cx, cy, sz, sz, col("color"), 0.4f * amt * on, add = true)
            val bq = (q - 0.12f) / 0.4f
            if (bq in 0f..1f) for (k in 0 until i("count")) {
                val a = TAU * (k.toFloat() / i("count") + hash(k, 1) * 0.1f); val d = rad * (0.8f + 1.4f * bq) * (0.7f + 0.5f * hash(k, 2))
                val path = Path(); star(path, cx + cos(a) * d, cy + sin(a) * d, rad * 0.09f * (1f - bq) * (0.5f + p("size")))
                fill(p, withA19(mix19(col("color"), -1, 0.5f), amt * (1f - bq))); ltAdd(p); c.drawPath(path, p)
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFFFFE27A)), blend = ModBlend.REPLACE, clip = false,
    )
    fx(
        EffectType.SPOT_BOUNCE, "Bouncing spot", L,
        "A spot of light hops across the floor like a bouncing ball, its beam following from above.",
        listOf(bright(), size("Spot size", 0.35f), n("hops", "Hops", 1, 8, 4, TrackHint.PLAIN), speed("Crossings / loop", 1, 4, 1), f("height", "Hop height", 0f, 1f, 0.5f, TrackHint.HEIGHT)),
        draw { c, p ->
            val r = frame; val q = fr(n * t); val sz = rad * (0.4f + p("size") * 0.8f); val fy = floorY()
            val x = lerp(r.left - sz, r.right + sz, q); val hop = abs(sin(PIF * i("hops") * q)); val y = fy - hop * rad * 0.9f * (2f * p("height"))
            val vis = amt * sm(0f, 0.08f, q) * (1f - sm(0.92f, 1f, q)) // in and out at the edges, so the loop meets
            beam(c, p, r.centerX(), r.top, x, y, rad * 0.05f, sz * 0.8f, col("color"), 0.4f * vis, add = true)
            ltPool(c, p, x, y, sz, sz * (0.35f + 0.65f * hop), col("color"), 0.7f * vis, add = true)
            ltPool(c, p, x, fy, sz * (1f - 0.4f * hop), sz * 0.15f, col("color"), 0.3f * vis * (1f - hop), add = true); true
        },
        colors = listOf(col("color", "Light", 0xFFFFF0A0)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SPOT_CURTAIN, "Light curtain", L,
        "A curtain of thin beams hangs from the top of the scene, brightness rippling along it like a wave.",
        listOf(bright(0.6f), n("count", "Beams", 6, 40, 18, TrackHint.PLAIN), b("rainbow", "Rainbow", false), speed("Waves / loop", 1, 6, 1), f("slant", "Slant", -1f, 1f, 0f, TrackHint.ANGLE)),
        draw { c, p ->
            val r = frame; val nk = i("count"); val rb = p("rainbow") > 0.5f; val w = r.width() / nk * 0.18f
            val gap = r.width() / nk; val v = cover()
            for (k in -ceil((r.left - v.left) / gap).toInt() until nk + ceil((v.right - r.right) / gap).toInt()) {
                val f = (k + 0.5f) / nk; val x = r.left + r.width() * f; val a = 0.5f + 0.5f * sin(TAU * (f * 2f - n * t))
                beam(c, p, x, r.top, x + p("slant") * r.height() * 0.5f, r.bottom, w * 0.5f, w * 1.6f, ltHue(rb, col("color"), f + t), amt * (0.15f + 0.85f * a), add = true, onward = true)
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFFDDE8FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SPOT_BEAM_FAN, "Beam fan", L,
        "Wide beams fan out from behind the element's feet like a concert entrance, opening and closing.",
        listOf(bright(0.8f), n("count", "Beams", 3, 12, 7, TrackHint.PLAIN), b("rainbow", "Rainbow", false), speed("Opens / loop", 1, 4, 1), f("spread", "Spread", 0f, 1f, 0.5f, TrackHint.WIDTH), ch("from", "From", 0, "The floor", "Above", "Both")),
        draw { c, p ->
            val r = frame; val nk = i("count"); val ox = cx; val oy = floorY(); val len = hypot(r.width(), r.height())
            val spread = 0.5f + 0.45f * (0.5f + 0.5f * osc(n)); val rb = p("rainbow") > 0.5f
            for (k in 0 until nk) {
                val f = (k + 0.5f) / nk; val a = -PIF / 2f + (f - 0.5f) * 2f * spread * 1.4f * (2f * p("spread"))
                if (i("from") != 1) beam(c, p, ox, oy, ox + cos(a) * len, oy + sin(a) * len, rad * 0.04f, rad * 0.55f, ltHue(rb, col("color"), f), 0.45f * amt, onward = true)
                if (i("from") != 0) beam(c, p, ox, r.top, ox + cos(a) * len, r.top - sin(a) * len, rad * 0.04f, rad * 0.55f, ltHue(rb, col("color"), f), 0.45f * amt, onward = true)
            }
            if (i("from") != 1) ltFlare(c, p, ox, oy, rad * 0.6f, col("color"), amt)
            if (i("from") != 0) ltFlare(c, p, ox, r.top, rad * 0.6f, col("color"), amt)
            true
        },
        colors = listOf(col("color", "Light", 0xFFFFF4D6)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SPOT_ZOOM, "Zoom spot", L,
        "The spotlight's lens zooms: tight on the element, then wide over the whole stage, and back.",
        listOf(bright(), dark(0.7f), speed("Zooms / loop", 1, 4, 1), f("tight", "Tight size", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = frame; val z = 0.5f - 0.5f * cos(TAU * n * t); val big = hypot(r.width(), r.height()) * 0.6f
            val sz = lerp(rad * 0.8f * (0.5f + p("tight")), big, z)
            lay(c, p)
            ltDark(c, p, cover(), cx, cy, sz * 1.3f, p("dark"))
            ltPool(c, p, cx, cy, sz, sz, col("color"), lerp(0.55f, 0.2f, z) * amt, add = true); true
        },
        colors = listOf(warm()), blend = ModBlend.REPLACE, clip = false,
    )
}
