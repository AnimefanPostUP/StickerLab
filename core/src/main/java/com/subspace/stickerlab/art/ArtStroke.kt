package com.subspace.stickerlab.art

import android.graphics.Bitmap
import android.graphics.Rect
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * One stroke on [target], from finger down ([moveTo]) over [lineTo] to [finish]; every call returns
 * the area it changed (null = nothing) and leaves [target] showing the stroke so far.
 *
 * Paint and eraser collect their dabs in a mask of their own. What shows is always the layer as it
 * was before plus that mask at the brush's opacity, so a stroke that crosses itself never gets
 * denser than its opacity. Smudge, blur and sharpen change the pixels dab by dab instead.
 *
 * The layer as it was is only copied where the stroke gets to, tile by tile. An eraser does nothing
 * with [alphaLock]: there is no color to put in place of what it takes away. The alpha of [color]
 * lowers the opacity.
 */
class ArtStroke(
    val target: Bitmap,
    val brush: ArtBrush,
    val color: Int,
    val alphaLock: Boolean = false,
    val clip: ArtSelection? = null,
    val seed: Int = 1,
) {
    /** A square of the layer: how it was, and the stroke's mask on it. */
    private class Tile(val before: IntArray, val mask: CharArray?, val tint: IntArray?) {
        // What changed since it was last shown, in tile pixels
        var l = SIDE; var t = SIDE; var r = 0; var b = 0
        fun clean() { l = SIDE; t = SIDE; r = 0; b = 0 }
    }

    /** The whole area touched so far. */
    val dirty = Rect()

    private val w = target.width
    private val h = target.height
    private val across = (w + SIDE - 1) / SIDE
    private val tiles = arrayOfNulls<Tile>(across * ((h + SIDE - 1) / SIDE))
    private val changed = ArrayList<Tile>()
    private val changedAt = ArrayList<Int>()
    private val out = IntArray(SIDE * SIDE)

    private val random = ArtRandom(seed)
    private val dab = ArtDab(brush, random)
    private val masked = brush.mode == ArtBrushMode.PAINT || brush.mode == ArtBrushMode.ERASE
    private val wet = if (brush.mode == ArtBrushMode.PAINT) brush.wetness.coerceIn(0f, 1f) else 0f
    private val idle = alphaLock && brush.mode == ArtBrushMode.ERASE
    private val size = brush.size.coerceIn(1f, 400f)
    private val local = if (masked) null else ArtLocalDab(target, brush, size, alphaLock, clip)
    /** Where anything may change. */
    private val area: Rect = (if (clip == null) Rect(0, 0, w, h) else clip.bounds?.let { Rect(it) } ?: Rect())
        .also { if (!it.intersect(0, 0, w, h)) it.setEmpty() }

    // The hand: the last raw point, and the point the line really follows (pulled behind it on a string)
    private val string = brush.stabilize.coerceIn(0f, 1f).let { it * it * STRING }
    private var rawX = 0f; private var rawY = 0f
    private var handX = 0f; private var handY = 0f; private var handP = 1f
    // The line: where drawing stands now, how far it came and how far it is to the next dab
    private var atX = 0f; private var atY = 0f; private var atP = 1f
    private var way = 0f
    private var next = 0f
    private var tailFrom = 0f
    private var tail = 0f
    private var begun = false
    private var done = false
    private var dabs = 0
    // The wet brush's color, 0..255
    private var wetR = 0f; private var wetG = 0f; private var wetB = 0f
    private val shown = Rect()
    private val box = Rect()

    fun moveTo(x: Float, y: Float, pressure: Float = 1f): Rect? {
        if (begun || done || idle || !x.isFinite() || !y.isFinite()) return null
        begun = true
        rawX = near(x, w); rawY = near(y, h)
        handX = rawX; handY = rawY; handP = pressure.coerceIn(0f, 1f)
        atX = rawX; atY = rawY; atP = handP
        // A tip that turns with the line waits until it knows where the line goes
        if (brush.angleFollows) return null
        dabAt(atX, atY, atP, 0f, 0f)
        next = step(atP, 0f)
        return show()
    }

    fun lineTo(x: Float, y: Float, pressure: Float = 1f): Rect? {
        if (!begun) return moveTo(x, y, pressure)
        if (done || idle || !x.isFinite() || !y.isFinite()) return null
        rawX = near(x, w); rawY = near(y, h)
        val dx = rawX - handX; val dy = rawY - handY
        val far = hypot(dx, dy)
        if (far <= string + 0.05f) return null
        val k = (far - string) / far
        follow(handX + dx * k, handY + dy * k, handP + (pressure.coerceIn(0f, 1f) - handP) * 0.6f)
        return show()
    }

    fun finish(): Rect? {
        if (!begun || done) return null
        tail = hypot(handX - atX, handY - atY) + hypot(rawX - handX, rawY - handY)
        tailFrom = way
        walk(handX, handY, handP)
        walk(rawX, rawY, handP)
        // A tap has no length to grow over or to turn with: it is one whole dab
        if (dabs == 0 || (way < 1f && brush.taper > 0f)) { tail = 0f; dabAt(atX, atY, atP, 0f, Float.MAX_VALUE) }
        done = true
        return show()
    }

    /** Puts [target] back to how it was before the stroke. */
    fun cancel() {
        done = true
        eachTile(Rect(0, 0, w, h)) { i, l, t, r, b ->
            tiles[i]?.let { target.setPixels(it.before, 0, SIDE, l, t, r - l, b - t) }
        }
        dirty.setEmpty()
    }

    /** After [finish]: the pixels of [dirty] before and after; null = the stroke changed nothing. */
    fun undoPatch(): ArtPatch? {
        if (!done || dirty.isEmpty) return null
        val pw = dirty.width(); val ph = dirty.height()
        val after = IntArray(pw * ph)
        target.getPixels(after, 0, pw, dirty.left, dirty.top, pw, ph)
        val before = after.copyOf()
        eachTile(dirty) { i, l, t, r, b ->
            val old = tiles[i]?.before
            if (old != null) for (y in t until b) {
                System.arraycopy(old, (y % SIDE) * SIDE + l % SIDE, before, (y - dirty.top) * pw + l - dirty.left, r - l)
            }
        }
        return if (before.contentEquals(after)) null else ArtPatch(Rect(dirty), before, after)
    }

    /** Points far off the layer would only cost time. */
    private fun near(v: Float, edge: Int) = v.coerceIn(-edge - 2 * size, 2 * edge + 2 * size)

    /** The hand moved to a new point: a curve through the middles between points, so corners become round. */
    private fun follow(x: Float, y: Float, p: Float) {
        val fromX = atX; val fromY = atY; val fromP = atP
        val toX = (handX + x) / 2f; val toY = (handY + y) / 2f; val toP = (handP + p) / 2f
        val len = hypot(handX - fromX, handY - fromY) + hypot(toX - handX, toY - handY)
        val n = ceil(len / 3f).toInt().coerceIn(1, 200)
        for (i in 1..n) {
            val t = i / n.toFloat(); val s = 1f - t
            walk(
                s * s * fromX + 2f * s * t * handX + t * t * toX,
                s * s * fromY + 2f * s * t * handY + t * t * toY,
                s * s * fromP + 2f * s * t * handP + t * t * toP,
            )
        }
        handX = x; handY = y; handP = p
    }

    /** Straight on to [x] / [y], a dab every step, whatever the number of points the way came in. */
    private fun walk(x: Float, y: Float, p: Float) {
        val dx = x - atX; val dy = y - atY
        val len = hypot(dx, dy)
        if (len <= 0f) return
        val angle = if (brush.angleFollows) atan2(dy, dx) else 0f
        while (next <= len) {
            val t = next / len
            val dp = atP + (p - atP) * t
            dabAt(atX + dx * t, atY + dy * t, dp, angle, way + next)
            next += step(dp, way + next)
        }
        next -= len
        way += len
        atX = x; atY = y; atP = p
    }

    /** Thinner at the start of the line, and at its end while the string catches up. */
    private fun thin(at: Float): Float {
        val reach = brush.taper.coerceIn(0f, 1f) * size * 6f
        if (reach <= 0f) return 1f
        var k = min(1f, 0.12f + 0.88f * at / reach)
        if (tail > 1f && at > tailFrom) k *= 1f - 0.88f * min(1f, (at - tailFrom) / tail)
        return k
    }

    private fun sizeAt(p: Float, at: Float) =
        max(if (brush.antialias) 0.4f else 1f, size * (1f - brush.pressureSize.coerceIn(0f, 1f) * (1f - p)) * thin(at))

    private fun step(p: Float, at: Float) = max(0.5f, brush.spacing.coerceIn(0.01f, 4f) * sizeAt(p, at))

    private fun dabAt(x: Float, y: Float, p: Float, direction: Float, at: Float) {
        dabs++
        // Always the same count of random numbers, so changing one setting does not shuffle the others
        val r1 = random.next(); val r2 = random.next(); val r3 = random.next(); val r4 = random.next()
        val d = max(if (brush.antialias) 0.4f else 1f, sizeAt(p, at) * (1f - brush.sizeJitter.coerceIn(0f, 1f) * r1))
        val off = brush.scatter.coerceIn(0f, 1f) * size
        val turn = direction + (brush.angle + (r2 - 0.5f) * 360f * brush.angleJitter.coerceIn(0f, 1f)) * (PI / 180.0).toFloat()
        val strong = 1f - brush.pressureOpacity.coerceIn(0f, 1f) * (1f - p)
        val cx = x + (r3 * 2f - 1f) * off; val cy = y + (r4 * 2f - 1f) * off
        if (local != null) {
            // On whole pixels: what a smudge carries along is not resampled at every step
            val ix = floor(cx) + 0.5f; val iy = floor(cy) + 0.5f
            if (!dab.draw(ix, iy, d, turn, w, h)) return
            box.set(dab.left, dab.top, dab.left + dab.w, dab.top + dab.h)
            if (!box.intersect(area)) return
            eachTile(box) { i, _, _, _, _ -> tile(i) }
            if (local.apply(dab, floor(cx).toInt(), floor(cy).toInt(), strong)) shown.union(box)
            return
        }
        if (dab.draw(cx, cy, d, turn, w, h)) collect(strong, cx, cy, d)
    }

    /** The dab added to the stroke's mask: it moves toward the dab's own density by the flow, never past it. */
    private fun collect(strong: Float, cx: Float, cy: Float, d: Float) {
        val l0 = max(dab.left, area.left); val t0 = max(dab.top, area.top)
        val r0 = min(dab.left + dab.w, area.right); val b0 = min(dab.top + dab.h, area.bottom)
        if (l0 >= r0 || t0 >= b0) return
        val flow = brush.flow.coerceIn(0f, 1f)
        val cov = dab.cov
        val tint = if (wet > 0f) soak(cx, cy, d) else 0
        for (ty in t0 / SIDE..(b0 - 1) / SIDE) for (tx in l0 / SIDE..(r0 - 1) / SIDE) {
            val i = ty * across + tx
            val tile = tile(i)
            val mask = tile.mask!!; val tints = tile.tint
            val ox = tx * SIDE; val oy = ty * SIDE
            val l = max(l0, ox); val r = min(r0, ox + SIDE); val t = max(t0, oy); val b = min(b0, oy + SIDE)
            if (tile.r == 0) { changed += tile; changedAt += i }
            tile.l = min(tile.l, l - ox); tile.r = max(tile.r, r - ox)
            tile.t = min(tile.t, t - oy); tile.b = max(tile.b, b - oy)
            for (y in t until b) {
                var c = (y - dab.top) * dab.w + l - dab.left
                var m = (y - oy) * SIDE + l - ox
                for (x in l until r) {
                    val v = cov[c++]
                    if (v > 0f) {
                        val want = v * strong * 65535f
                        val has = mask[m].code.toFloat()
                        val now = if (want > has) has + (want - has) * flow else has
                        if (tints != null && now > 0f) {
                            tints[m] = if (has == 0f) tint else ArtBlendMath.lerpRgb(tints[m], tint, max(v * flow, (now - has) / now))
                        }
                        mask[m] = (now + 0.5f).toInt().toChar()
                    }
                    m++
                }
            }
        }
    }

    /** The wet brush takes up the layer's color under it; returns the color it paints with now. */
    private fun soak(cx: Float, cy: Float, d: Float): Int {
        var a = 0f; var r = 0f; var g = 0f; var b = 0f
        for (k in 0 until 9) {
            val x = (cx + (k % 3 - 1) * d * 0.3f).toInt().coerceIn(0, w - 1)
            val y = (cy + (k / 3 - 1) * d * 0.3f).toInt().coerceIn(0, h - 1)
            val c = tile(y / SIDE * across + x / SIDE).before[(y % SIDE) * SIDE + x % SIDE]
            val ca = (c ushr 24) / 255f
            a += ca; r += ca * (c shr 16 and 255); g += ca * (c shr 8 and 255); b += ca * (c and 255)
        }
        val take = wet * a / 9f
        val keep = if (dabs <= 1) 0f else 0.75f
        fun mix(own: Int, under: Float, old: Float): Float {
            val now = if (a > 0f) own + (under / a - own) * take else own.toFloat()
            return now + (old - now) * keep
        }
        wetR = mix(color shr 16 and 255, r, wetR); wetG = mix(color shr 8 and 255, g, wetG); wetB = mix(color and 255, b, wetB)
        return (ArtBlendMath.byte(wetR) shl 16) or (ArtBlendMath.byte(wetG) shl 8) or ArtBlendMath.byte(wetB)
    }

    private fun tile(i: Int): Tile = tiles[i] ?: run {
        val x = i % across * SIDE; val y = i / across * SIDE
        val before = IntArray(SIDE * SIDE)
        target.getPixels(before, 0, SIDE, x, y, min(SIDE, w - x), min(SIDE, h - y))
        Tile(before, if (masked) CharArray(SIDE * SIDE) else null, if (wet > 0f) IntArray(SIDE * SIDE) else null)
            .also { tiles[i] = it }
    }

    /** Everything collected since the last time put on the layer; returns that area. */
    private fun show(): Rect? {
        val opacity = brush.opacity.coerceIn(0f, 1f) * (color ushr 24) / 255f
        val erase = brush.mode == ArtBrushMode.ERASE
        // The color of an eraser means nothing, not even its alpha
        val full = (if (erase) brush.opacity.coerceIn(0f, 1f) else opacity) / 65535f
        for (k in changed.indices) {
            val tile = changed[k]
            val ox = changedAt[k] % across * SIDE; val oy = changedAt[k] / across * SIDE
            val mask = tile.mask!!; val before = tile.before; val tints = tile.tint
            for (y in tile.t until tile.b) for (i in y * SIDE + tile.l until y * SIDE + tile.r) {
                val m = mask[i].code
                val old = before[i]
                out[i] = if (m == 0) old else {
                    var a = m * full
                    if (clip != null) a *= clip.at(ox + i % SIDE, oy + y) / 255f
                    if (erase) ArtBlendMath.erase(old, a)
                    else ArtBlendMath.over(old, if (tints != null) tints[i] else color, a, brush.blend, alphaLock)
                }
            }
            target.setPixels(out, tile.t * SIDE + tile.l, SIDE, ox + tile.l, oy + tile.t, tile.r - tile.l, tile.b - tile.t)
            shown.union(ox + tile.l, oy + tile.t, ox + tile.r, oy + tile.b)
            tile.clean()
        }
        changed.clear(); changedAt.clear()
        if (shown.isEmpty) return null
        val now = Rect(shown)
        dirty.union(now)
        shown.setEmpty()
        return now
    }

    /** Every tile that [r] touches, with the part of [r] on it (left, top, right, bottom in layer pixels). */
    private inline fun eachTile(r: Rect, f: (Int, Int, Int, Int, Int) -> Unit) {
        if (r.isEmpty) return
        for (ty in r.top / SIDE..(r.bottom - 1) / SIDE) for (tx in r.left / SIDE..(r.right - 1) / SIDE) {
            f(ty * across + tx, max(r.left, tx * SIDE), max(r.top, ty * SIDE), min(r.right, (tx + 1) * SIDE), min(r.bottom, (ty + 1) * SIDE))
        }
    }

    private companion object {
        const val SIDE = 64
        /** The longest string of the line smoothing, in pixels. */
        const val STRING = 90f
    }
}

/** Smudge, blur and sharpen: each dab reads the layer as it is now and changes it. All mixing is premultiplied. */
private class ArtLocalDab(
    private val target: Bitmap, private val brush: ArtBrush, size: Float, private val alphaLock: Boolean, private val clip: ArtSelection?,
) {
    private val strength = brush.strength.coerceIn(0f, 1f)
    private val blur = ArtBlur()
    /** How far around a pixel blur and sharpen look. */
    private val soft = max(2, (size * (if (brush.mode == ArtBrushMode.BLUR) strength * 0.1f else 0.05f) + 0.5f).toInt()).coerceAtMost(12)
    private var px = IntArray(0)
    private var smooth = IntArray(0)
    /** SMUDGE: the paint on the finger, a square around the dab's middle: alpha, red, green, blue. */
    private val reach = ceil(size / 2f * if (brush.tip == ArtTip.SQUARE || brush.tip == ArtTip.FLAT) 1.42f else 1f).toInt() + 1
    private val side = 2 * reach + 1
    private var finger: FloatArray? = null

    /** [dab] around pixel [cx] / [cy], [strong] = the share the pressure leaves of it. False = nothing changed. */
    fun apply(dab: ArtDab, cx: Int, cy: Int, strong: Float): Boolean =
        if (brush.mode == ArtBrushMode.SMUDGE) smudge(dab, cx, cy, strong) else around(dab, strong)

    private fun room(n: Int) { if (px.size < n) { px = IntArray(n * 5 / 4); smooth = IntArray(n * 5 / 4) } }

    /** How much of the dab lands on layer pixel [x] / [y]. */
    private fun share(dab: ArtDab, x: Int, y: Int, strong: Float): Float {
        val ix = x - dab.left; val iy = y - dab.top
        if (ix < 0 || iy < 0 || ix >= dab.w || iy >= dab.h) return 0f
        val c = dab.cov[iy * dab.w + ix] * strong
        return if (clip == null || c == 0f) c else c * clip.at(x, y) / 255f
    }

    /** New premultiplied channels in place of [old]. */
    private fun result(old: Int, a: Float, r: Float, g: Float, b: Float): Int {
        val c = ArtBlendMath.straight(a, r, g, b)
        if (!alphaLock) return c
        return if (old ushr 24 == 0 || c ushr 24 == 0) old else (old and -0x1000000) or (c and 0xFFFFFF)
    }

    private fun smudge(dab: ArtDab, cx: Int, cy: Int, strong: Float): Boolean {
        val w = target.width; val h = target.height
        val l = max(0, cx - reach); val t = max(0, cy - reach)
        val rw = min(w, cx + reach + 1) - l; val rh = min(h, cy + reach + 1) - t
        if (rw <= 0 || rh <= 0) return false
        room(rw * rh)
        target.getPixels(px, 0, rw, l, t, rw, rh)
        val first = finger == null
        val f = finger ?: FloatArray(side * side * 4).also { finger = it }
        // Past the layer's edge the finger keeps what the edge has: there is no transparency to drag in
        for (iy in 0 until side) {
            val y = cy - reach + iy
            val row = (y - t).coerceIn(0, rh - 1) * rw
            var k = iy * side * 4
            for (ix in 0 until side) {
                val x = cx - reach + ix
                val at = row + (x - l).coerceIn(0, rw - 1)
                // Past the right and lower edge this reads pixels changed just now, which are as good
                val old = px[at]
                val c = ArtBlendMath.premultiplied(old)
                val a = (c ushr 24).toFloat(); val r = (c shr 16 and 255).toFloat()
                val g = (c shr 8 and 255).toFloat(); val b = (c and 255).toFloat()
                val keep = if (first) 0f else strength
                f[k] = a + (f[k] - a) * keep; f[k + 1] = r + (f[k + 1] - r) * keep
                f[k + 2] = g + (f[k + 2] - g) * keep; f[k + 3] = b + (f[k + 3] - b) * keep
                if (!first && x in 0 until w && y in 0 until h) {
                    val s = share(dab, x, y, strong)
                    if (s > 0f) px[at] = result(old, a + (f[k] - a) * s, r + (f[k + 1] - r) * s, g + (f[k + 2] - g) * s, b + (f[k + 3] - b) * s)
                }
                k += 4
            }
        }
        if (first) return false
        target.setPixels(px, 0, rw, l, t, rw, rh)
        return true
    }

    /** Blur, or sharpen (away from the blurred picture). */
    private fun around(dab: ArtDab, strong: Float): Boolean {
        val l = max(0, dab.left - soft); val t = max(0, dab.top - soft)
        val rw = min(target.width, dab.left + dab.w + soft) - l; val rh = min(target.height, dab.top + dab.h + soft) - t
        room(rw * rh)
        target.getPixels(px, 0, rw, l, t, rw, rh)
        for (i in 0 until rw * rh) smooth[i] = ArtBlendMath.premultiplied(px[i])
        blur.run(smooth, rw, rh, soft, 1)
        // Overlapping dabs sharpen again what is sharp already, so less than the full step; much smaller
        // ones would be lost to rounding on soft slopes
        val amount = if (brush.mode == ArtBrushMode.BLUR) strength else -0.8f * strength
        for (y in dab.top until dab.top + dab.h) for (x in dab.left until dab.left + dab.w) {
            val s = share(dab, x, y, strong) * amount
            if (s == 0f) continue
            val i = (y - t) * rw + x - l
            val c = ArtBlendMath.premultiplied(px[i]); val m = smooth[i]
            val a = (toward(c, m, 24, s)).coerceIn(0f, 255f)
            px[i] = result(px[i], a, toward(c, m, 16, s).coerceIn(0f, a), toward(c, m, 8, s).coerceIn(0f, a), toward(c, m, 0, s).coerceIn(0f, a))
        }
        val at = (dab.top - t) * rw + dab.left - l
        target.setPixels(px, at, rw, dab.left, dab.top, dab.w, dab.h)
        return true
    }

    private fun toward(from: Int, to: Int, shift: Int, s: Float): Float {
        val v = (from ushr shift and 255).toFloat()
        return v + ((to ushr shift and 255) - v) * s
    }
}

/** The pixels of [rect] before and after a change: one step of undo. */
class ArtPatch(val rect: Rect, val before: IntArray, val after: IntArray) {
    val bytes: Int get() = (before.size + after.size) * 4

    fun undo(b: Bitmap) = put(b, before)
    fun redo(b: Bitmap) = put(b, after)

    private fun put(b: Bitmap, px: IntArray) = b.setPixels(px, 0, rect.width(), rect.left, rect.top, rect.width(), rect.height())

    companion object {
        /** The smallest rectangle in which two bitmaps of the same size differ; null = they are equal. */
        fun of(before: Bitmap, after: Bitmap): ArtPatch? {
            val w = before.width; val h = before.height
            require(w == after.width && h == after.height) { "Both pictures must have the same size" }
            val p = IntArray(w); val q = IntArray(w)
            var l = w; var t = -1; var r = 0; var b = 0
            for (y in 0 until h) {
                before.getPixels(p, 0, w, 0, y, w, 1); after.getPixels(q, 0, w, 0, y, w, 1)
                if (p.contentEquals(q)) continue
                if (t < 0) t = y
                b = y + 1
                var x = 0
                while (p[x] == q[x]) x++
                l = min(l, x)
                x = w - 1
                while (p[x] == q[x]) x--
                r = max(r, x + 1)
            }
            if (t < 0) return null
            val rect = Rect(l, t, r, b)
            fun cut(m: Bitmap) = IntArray((r - l) * (b - t)).also { m.getPixels(it, 0, r - l, l, t, r - l, b - t) }
            return ArtPatch(rect, cut(before), cut(after))
        }
    }
}
