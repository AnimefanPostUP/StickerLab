package com.subspace.stickerlab.art

import android.graphics.Bitmap
import android.graphics.Rect
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Changes of whole areas of a pixel layer: magic wand, bucket, gradient and simple adjustments. */
object ArtFill {
    /**
     * The area around pixel [x] / [y] whose color is within [tolerance] (0..1) of it; not [contiguous]:
     * that color everywhere. Lines with openings up to [gapClose] pixels still hold the area in, and
     * [grow] makes the result larger. The pixels along the edge are partly in, by how close their
     * color is, so a fill reaches under anti-aliased lines and leaves no pale rim.
     */
    fun wand(b: Bitmap, x: Int, y: Int, tolerance: Float, contiguous: Boolean = true, gapClose: Int = 0, grow: Int = 0): ArtSelection {
        val w = b.width; val h = b.height
        if (x !in 0 until w || y !in 0 until h) return ArtSelection(w, h, ByteArray(w * h))
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        val seed = px[y * w + x]
        val like = BooleanArray(w * h) { ArtBlendMath.distance(px[it], seed) <= tolerance }
        val start = y * w + x
        val area = if (!contiguous) like else (if (gapClose > 0) held(like, w, h, start, gapClose) else null) ?: flood(like, w, h, start)
        val mask = ByteArray(w * h)
        for (i in mask.indices) mask[i] = if (area[i]) -1 else if (!like[i] && touches(area, i, w, h)) {
            ArtBlendMath.byte((1f - ArtBlendMath.distance(px[i], seed)) * 255f).toByte()
        } else 0
        return ArtSelection(w, h, mask).grown(grow)
    }

    private fun touches(area: BooleanArray, i: Int, w: Int, h: Int): Boolean {
        val x = i % w; val y = i / w
        return (x > 0 && area[i - 1]) || (x < w - 1 && area[i + 1]) || (y > 0 && area[i - w]) || (y < h - 1 && area[i + w])
    }

    /** Everything that hangs together with [start] in [open], found run by run with an own stack. */
    private fun flood(open: BooleanArray, w: Int, h: Int, start: Int): BooleanArray {
        val out = BooleanArray(open.size)
        if (!open[start]) return out
        var stack = IntArray(256); var n = 0
        stack[n++] = start
        while (n > 0) {
            val i = stack[--n]
            if (out[i]) continue
            val row = i / w * w
            var l = i; var r = i
            while (l > row && open[l - 1] && !out[l - 1]) l--
            while (r < row + w - 1 && open[r + 1] && !out[r + 1]) r++
            for (k in l..r) out[k] = true
            for (step in intArrayOf(-w, w)) {
                if (row + step < 0 || row + step >= w * h) continue
                // One start for each run above and below
                var inRun = false
                for (k in l + step..r + step) {
                    val free = open[k] && !out[k]
                    if (free && !inRun) { if (n == stack.size) stack = stack.copyOf(n * 2); stack[n++] = k }
                    inRun = free
                }
            }
        }
        return out
    }

    /**
     * A flood that openings of up to [gap] pixels do not let out: it first runs only where it is wide
     * enough, then goes down toward the lines from there. In an opening it stops at the narrowest
     * place, as from there on the lines get further away again. Null = [start] is in a place that is
     * narrow everywhere.
     */
    private fun held(open: BooleanArray, w: Int, h: Int, start: Int, gap: Int): BooleanArray? {
        val far = ArtDistance.squared(BooleanArray(open.size) { !open[it] }, w, h)
        val wide = (gap + 1) / 2f * ((gap + 1) / 2f)
        var at = start
        // A tap close to a line: away from the lines until there is room
        while (far[at] <= wide) {
            var best = at
            val x = at % w; val y = at / w
            for (ny in max(0, y - 1)..min(h - 1, y + 1)) for (nx in max(0, x - 1)..min(w - 1, x + 1)) {
                if (far[ny * w + nx] > far[best]) best = ny * w + nx
            }
            if (best == at) return null
            at = best
        }
        val out = flood(BooleanArray(open.size) { far[it] > wide }, w, h, at)
        var stack = IntArray(1024); var n = 0
        fun push(i: Int) { if (n == stack.size) stack = stack.copyOf(n * 2); stack[n++] = i }
        for (i in out.indices) if (out[i] && far[i] < ArtDistance.FAR) push(i)
        while (n > 0) {
            val i = stack[--n]
            val x = i % w; val y = i / w
            for (ny in max(0, y - 1)..min(h - 1, y + 1)) for (nx in max(0, x - 1)..min(w - 1, x + 1)) {
                val k = ny * w + nx
                if (!out[k] && open[k] && far[k] < far[i]) { out[k] = true; push(k) }
            }
        }
        return out
    }

    /** [sel] filled with [color] (its alpha counts). */
    fun fill(target: Bitmap, sel: ArtSelection, color: Int, opacity: Float = 1f, alphaLock: Boolean = false, blend: ArtBlend = ArtBlend.NORMAL) {
        val a = (color ushr 24) / 255f * opacity.coerceIn(0f, 1f)
        edit(target, sel) { _, _, old, c -> ArtBlendMath.over(old, color, a * c, blend, alphaLock) }
    }

    fun clear(target: Bitmap, sel: ArtSelection) = edit(target, sel) { _, _, old, c -> ArtBlendMath.erase(old, c) }

    /** From [color] at [x0] / [y0] to [color2] at [x1] / [y1], or [radial]: around the first point out to the second. */
    fun gradient(
        target: Bitmap, x0: Float, y0: Float, x1: Float, y1: Float, color: Int, color2: Int, radial: Boolean,
        opacity: Float = 1f, sel: ArtSelection? = null, alphaLock: Boolean = false,
    ) {
        val dx = x1 - x0; val dy = y1 - y0
        val len2 = dx * dx + dy * dy
        val a0 = (color ushr 24) / 255f; val a1 = (color2 ushr 24) / 255f
        edit(target, sel) { x, y, old, c ->
            val px = x + 0.5f - x0; val py = y + 0.5f - y0
            val t = if (len2 <= 0f) 1f
                else (if (radial) sqrt((px * px + py * py) / len2) else (px * dx + py * dy) / len2).coerceIn(0f, 1f)
            val a = a0 + (a1 - a0) * t
            // Each end weighs as much as it is opaque: fading to transparent keeps the color clean
            val mixed = if (a <= 0f) color else ArtBlendMath.lerpRgb(color, color2, a1 * t / a)
            ArtBlendMath.over(old, mixed, a * opacity.coerceIn(0f, 1f) * c, lock = alphaLock)
        }
    }

    /** The color of a pixel, transparent outside. */
    fun pick(b: Bitmap, x: Int, y: Int): Int = if (x in 0 until b.width && y in 0 until b.height) b.getPixel(x, y) else 0

    /** Softer by [radius] pixels; with [sel] only there, but with what is around it flowing in. */
    fun blur(target: Bitmap, radius: Float, sel: ArtSelection? = null) {
        val box = ArtBlur.boxFor(radius)
        val at = area(target, sel) ?: return
        if (box == 0) return
        val r = Rect(at.left - box * 3, at.top - box * 3, at.right + box * 3, at.bottom + box * 3)
        if (!r.intersect(0, 0, target.width, target.height)) return
        val w = r.width(); val h = r.height()
        val px = IntArray(w * h)
        target.getPixels(px, 0, w, r.left, r.top, w, h)
        for (i in px.indices) px[i] = ArtBlendMath.premultiplied(px[i])
        ArtBlur().run(px, w, h, box)
        edit(target, sel) { x, y, old, c ->
            val n = px[(y - r.top) * w + x - r.left]
            val o = ArtBlendMath.premultiplied(old)
            fun mix(shift: Int): Float { val v = (o ushr shift and 255).toFloat(); return v + ((n ushr shift and 255) - v) * c }
            ArtBlendMath.straight(mix(24), mix(16), mix(8), mix(0))
        }
    }

    /** The opposite colors; transparency stays. */
    fun invert(target: Bitmap, sel: ArtSelection? = null) = edit(target, sel) { _, _, old, c -> recolor(old, old.inv(), c) }

    /** Mirrored left to right ([horizontal]) or top to bottom. */
    fun flip(target: Bitmap, horizontal: Boolean) {
        val w = target.width; val h = target.height
        val a = IntArray(w)
        if (horizontal) {
            for (y in 0 until h) { target.getPixels(a, 0, w, 0, y, w, 1); a.reverse(); target.setPixels(a, 0, w, 0, y, w, 1) }
            return
        }
        val b = IntArray(w)
        for (y in 0 until h / 2) {
            target.getPixels(a, 0, w, 0, y, w, 1); target.getPixels(b, 0, w, 0, h - 1 - y, w, 1)
            target.setPixels(b, 0, w, 0, y, w, 1); target.setPixels(a, 0, w, 0, h - 1 - y, w, 1)
        }
    }

    /**
     * [from] becomes [to] wherever a pixel is within [tolerance] (0..1) of it, whatever its opacity.
     * Shades keep their difference to it, and just past the tolerance the change fades out.
     */
    fun replaceColor(target: Bitmap, from: Int, to: Int, tolerance: Float, sel: ArtSelection? = null) {
        val fade = tolerance.coerceAtLeast(0f) * 0.5f
        edit(target, sel) { _, _, old, c ->
            val d = ArtBlendMath.distance(old or OPAQUE, from or OPAQUE)
            val k = if (d <= tolerance) 1f else if (fade <= 0f) 0f else (1f - (d - tolerance) / fade).coerceIn(0f, 1f)
            if (k == 0f) old else {
                fun move(shift: Int) = ((old shr shift and 255) + (to shr shift and 255) - (from shr shift and 255)).coerceIn(0, 255) shl shift
                recolor(old, move(16) or move(8) or move(0), k * c)
            }
        }
    }

    /** Hue turned by [hueDeg], saturation and brightness from −1 (none) over 0 (as is) to 1. */
    fun hsv(target: Bitmap, hueDeg: Float, sat: Float, value: Float, sel: ArtSelection? = null) {
        val hsv = FloatArray(3)
        val s = sat.coerceIn(-1f, 1f); val v = value.coerceIn(-1f, 1f)
        edit(target, sel) { _, _, old, c ->
            android.graphics.Color.colorToHSV(old, hsv)
            hsv[0] = ((hsv[0] + hueDeg) % 360f + 360f) % 360f
            // Stronger by a factor, so that gray stays gray
            hsv[1] = (hsv[1] * if (s < 0f) 1f + s else 1f + 2f * s).coerceIn(0f, 1f)
            hsv[2] = if (v < 0f) hsv[2] * (1f + v) else hsv[2] + (1f - hsv[2]) * v
            recolor(old, android.graphics.Color.HSVToColor(hsv), c)
        }
    }

    private const val OPAQUE = -0x1000000

    private fun recolor(old: Int, new: Int, share: Float) = ArtBlendMath.over(old, new, share, lock = true)

    /** The part of [target] that [sel] (null = everything) covers; null = none. */
    private fun area(target: Bitmap, sel: ArtSelection?): Rect? {
        val r = Rect(0, 0, target.width, target.height)
        if (sel == null) return r
        return if (r.intersect(sel.bounds ?: return null)) r else null
    }

    /** Every pixel in [sel] replaced by [f] (x, y, color, coverage 0..1), a few rows at a time to need little memory. */
    private inline fun edit(target: Bitmap, sel: ArtSelection?, f: (Int, Int, Int, Float) -> Int) {
        val r = area(target, sel) ?: return
        val w = r.width()
        val px = IntArray(w * min(STRIP, r.height()))
        for (top in r.top until r.bottom step STRIP) {
            val n = min(STRIP, r.bottom - top)
            target.getPixels(px, 0, w, r.left, top, w, n)
            for (y in 0 until n) for (x in 0 until w) {
                val c = sel?.at(r.left + x, top + y) ?: 255
                if (c > 0) px[y * w + x] = f(r.left + x, top + y, px[y * w + x], c / 255f)
            }
            target.setPixels(px, 0, w, r.left, top, w, n)
        }
    }

    private const val STRIP = 32
}
