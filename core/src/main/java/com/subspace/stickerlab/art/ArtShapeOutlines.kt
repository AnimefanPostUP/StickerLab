package com.subspace.stickerlab.art

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

private const val TAU = (2 * PI).toFloat()
private const val QUARTER = (PI / 2).toFloat()
/** Angles count from the top. */
private const val TOP = -QUARTER

/** Draws the primitive [s] into the box [w] × [h] around 0 / 0 (see [ArtShapes.outline]). Written clockwise. */
internal class ArtShapeOutlines(private val s: ArtShape, private val w: Float, private val h: Float) {
    private val hw = w / 2f
    private val hh = h / 2f

    private fun v(key: String) = ArtShapes.value(s, key)
    private fun on(key: String) = v(key) > 0.5f
    private fun rad(key: String) = v(key) * TAU / 360f

    fun build(): ArtPath = when (s.kind) {
        ArtShapeKind.RECT -> rect()
        ArtShapeKind.ELLIPSE -> one(oval(1f))
        ArtShapeKind.TRIANGLE -> cornered(poly(hw * v("tip"), -hh, hw, hh, -hw, hh))
        ArtShapeKind.POLYGON -> polygon()
        ArtShapeKind.STAR -> star()
        ArtShapeKind.HEART -> fill(one(heart(v("notch"), v("point"))))
        ArtShapeKind.RING -> sector(1f - v("thickness"), rad("start"), rad("sweep"))
        ArtShapeKind.PIE -> sector(v("inner"), rad("start"), rad("sweep"))
        ArtShapeKind.DIAMOND -> cornered(poly(0f, -hh, hw, 0f, 0f, hh, -hw, 0f))
        ArtShapeKind.PARALLELOGRAM -> {
            val o = w * v("slant")
            val l = max(o, 0f); val r = max(-o, 0f)
            cornered(poly(-hw + l, -hh, hw - r, -hh, hw - l, hh, -hw + r, hh))
        }
        ArtShapeKind.TRAPEZOID -> cornered(poly(-hw * v("top"), -hh, hw * v("top"), -hh, hw, hh, -hw, hh))
        ArtShapeKind.ARROW -> arrow()
        ArtShapeKind.CROSS -> {
            val a = hw * v("arm"); val b = hh * v("arm")
            cornered(poly(-a, -hh, a, -hh, a, -b, hw, -b, hw, b, a, b, a, hh, -a, hh, -a, b, -hw, b, -hw, -b, -a, -b))
        }
        ArtShapeKind.BURST -> burst()
        ArtShapeKind.GEAR -> gear()
        ArtShapeKind.FLOWER -> flower()
        ArtShapeKind.CLOUD -> fill(one(cloud(v("bumps").roundToInt(), v("puff"))))
        ArtShapeKind.DROP -> drop()
        ArtShapeKind.MOON -> moon()
        ArtShapeKind.BUBBLE -> bubble()
        ArtShapeKind.LINE -> line()
        ArtShapeKind.WAVE -> wave()
        ArtShapeKind.SPIRAL -> spiral()
    }

    private fun one(sub: ArtSub) = ArtPath(listOf(sub))

    private fun oval(size: Float) = ArtPen().apply { arc(0f, 0f, hw * size, hh * size, TOP, TAU) }.close()

    /** Stretched (with everything in it) so that it just fills the box. */
    private fun fill(p: ArtPath): ArtPath {
        val b = ArtGeometry.bounds(p) ?: return p
        val sx = w / (b[2] - b[0]).coerceAtLeast(1e-6f); val sy = h / (b[3] - b[1]).coerceAtLeast(1e-6f)
        return ArtGeometry.transform(p, ArtMatrix(sx, 0f, 0f, sy, -(b[0] + b[2]) / 2f * sx, -(b[1] + b[3]) / 2f * sy))
    }

    /** The settings "corner" and "soft" applied to a shape with straight sides. */
    private fun cornered(sub: ArtSub, inner: Float? = null): ArtPath {
        val cut = max(w, h) / 2f
        val a = v("corner") * cut; val b = (inner ?: v("corner")) * cut
        return one(trimCorners(sub, if (on("soft")) ArtCorner.SOFT else ArtCorner.ROUND) { i, _ -> if (i % 2 == 1) b else a })
    }

    private fun rect(): ArtPath {
        val style = when (v("style").roundToInt()) { 1 -> ArtCorner.CUT; 2 -> ArtCorner.INWARD; else -> ArtCorner.ROUND }
        val each = on("each")
        val c = listOf("cornerTL", "cornerTR", "cornerBR", "cornerBL").map { v(if (each) it else "corner") * ArtShapes.boxCut(w, h) }
        return one(trimCorners(poly(-hw, -hh, hw, -hh, hw, hh, -hw, hh), style) { i, _ -> c[i] })
    }

    private fun polygon(): ArtPath {
        val n = v("points").roundToInt()
        val half = v("curve") * PI.toFloat() / n
        val raw = ArtPen().apply {
            line(0f, -1f)
            for (i in 1..n) (TOP + i * TAU / n).let { bulge(cos(it), sin(it), half) }
        }.close()
        return cornered(fill(one(raw)).subs[0])
    }

    private fun star(): ArtPath {
        val raw = radial(v("points").roundToInt(), v("inner"), v("twist"))
        return cornered(fill(one(raw)).subs[0], v("innerCorner"))
    }

    private fun burst(): ArtPath {
        val n = v("points").roundToInt(); val inner = v("inner")
        val raw = radial(n, inner, 0f)
        if (!on("round")) return fill(one(raw))
        // handles across the ray through each point turn the zigzag into a wave
        val k = PI.toFloat() / n * 0.6f
        return fill(one(ArtSub(raw.points.map { ArtPoint(it.x, it.y, it.y * k, -it.x * k, -it.y * k, it.x * k, true) })))
    }

    /** A ring, a piece of one or a piece of a disc ([inner] 0), in the box of the whole ellipse. */
    private fun sector(inner: Float, start: Float, sweep: Float): ArtPath {
        if (sweep >= TAU - 1e-3f) {
            return if (inner <= 0f) one(oval(1f)) else ArtPath(listOf(oval(1f), ArtGeometry.reverse(oval(inner))), true)
        }
        return one(ArtPen().apply {
            arc(0f, 0f, hw, hh, TOP + start, sweep)
            if (inner > 0f) arc(0f, 0f, hw * inner, hh * inner, TOP + start + sweep, -sweep) else line(0f, 0f)
        }.close())
    }

    private fun arrow(): ArtPath {
        val two = on("double")
        val head = w * min(v("head"), if (two) 0.5f else 1f)
        val b = hh * v("headWidth"); val a = min(hh * v("shaft"), b)
        val r = hw - head; val l = -hw + head
        return cornered(
            if (two) poly(l, -a, r, -a, r, -b, hw, 0f, r, b, r, a, l, a, l, b, -hw, 0f, l, -b)
            else poly(-hw, -a, r, -a, r, -b, hw, 0f, r, b, r, a, -hw, a),
        )
    }

    private fun gear(): ArtPath {
        val n = v("teeth").roundToInt()
        val step = TAU / n; val root = 1f - v("depth")
        // the teeth are a little narrower at the top
        val foot = step * v("width"); val top = foot * 0.72f
        val wheel = ArtPen().apply {
            for (i in 0 until n) {
                val c = TOP + i * step
                arc(0f, 0f, 1f, 1f, c - top / 2f, top)
                arc(0f, 0f, root, root, c + foot / 2f, step - foot)
            }
        }.close()
        return withHole(wheel, v("hole") * root)
    }

    private fun flower(): ArtPath {
        val n = v("petals").roundToInt(); val step = TAU / n
        val depth = v("depth"); val valley = 1f - depth
        val k = 4f / 3f * tan(step / 8f) * 1.25f
        val petals = ArtPen().apply {
            val a0 = TOP - step / 2f
            line(valley * cos(a0), valley * sin(a0))
            for (i in 0 until n) {
                val a = a0 + i * step; val t = a + step / 2f; val b = a + step
                val out = valley + depth * 0.8f
                curve(out * cos(a) * 0.98f, out * sin(a) * 0.98f, cos(t) + k * sin(t), sin(t) - k * cos(t), cos(t), sin(t))
                curve(cos(t) - k * sin(t), sin(t) + k * cos(t), out * cos(b) * 0.98f, out * sin(b) * 0.98f, valley * cos(b), valley * sin(b))
            }
        }.close()
        return withHole(petals, v("hole") * valley)
    }

    private fun withHole(outer: ArtSub, r: Float): ArtPath {
        if (r <= 0.005f) return fill(one(outer))
        val hole = ArtPen().apply { arc(0f, 0f, r, r, TOP, TAU) }.close()
        return fill(ArtPath(listOf(outer, ArtGeometry.reverse(hole)), true))
    }

    private fun drop(): ArtPath {
        val p = v("point")
        // the handles at the tip swing from flat (an egg) to straight down (a thin tip)
        val tx = 0.55f * (1f - p); val ty = 0.75f * p
        val up = 0.5523f + 0.25f * p
        return fill(one(ArtPen().apply {
            line(0f, -1.1f)
            curve(tx, -1.1f + ty, 1f, 0.4f - up, 1f, 0.4f)
            arc(0f, 0.4f, 1f, 1f, 0f, PI.toFloat())
            curve(-1f, 0.4f - up, -tx, -1.1f + ty, 0f, -1.1f)
        }.close()))
    }

    private fun moon(): ArtPath {
        val open = 50f * TAU / 360f
        val x = cos(open); val y = sin(open)
        // how far the inner side bends in from the straight line between the two tips
        val dent = x - (-1f + 2f * v("phase"))
        return fill(one(ArtPen().apply {
            arc(0f, 0f, 1f, 1f, open, TAU - 2f * open)
            bulge(x, y, -2f * atan(dent / y))
        }.close()))
    }

    private fun bubble(): ArtPath {
        val style = v("style").roundToInt()
        val tail = h * v("tail"); val bottom = hh - tail
        val rh = (bottom + hh) / 2f; val cy = bottom - rh
        val half = hw * v("tailWidth")
        val at = (hw * v("tailPos")).coerceIn(-hw * 0.97f + half, hw * 0.97f - half)
        val tip = (at + hw * v("lean")).coerceIn(-hw, hw)
        if (style == 2) {
            val body = bumps(9, hw, rh, cy)
            if (tail < h * 0.02f) return one(body)
            // smaller and smaller puffs on the way to the tip
            val r = min(half, tail) * 0.48f
            val y0 = ArtBubbleTail.bottom(body, at)
            fun puff(k: Float, size: Float): ArtSub {
                val y = y0 + r * 1.15f + (hh - r * 0.6f - y0 - r * 1.15f) * k
                return ArtPen().apply { arc((at + (tip - at) * k).coerceIn(-hw + r, hw - r), y, r * size, r * size, TOP, TAU) }.close()
            }
            return ArtPath(listOf(body, puff(0f, 1f), puff(1f, 0.6f)))
        }
        val body = if (style == 1) ArtPen().apply { arc(0f, cy, hw, rh, TOP, TAU) }.close()
        else trimCorners(poly(-hw, -hh, hw, -hh, hw, bottom, -hw, bottom), ArtCorner.ROUND) { _, _ -> v("corner") * min(hw, rh) }
        return one(if (tail < h * 0.005f) body else ArtBubbleTail.add(body, at - half, at + half, tip, hh))
    }

    private fun line(): ArtPath {
        val t = hh * v("thickness")
        val heads = v("heads").roundToInt()
        val atEnd = heads == 1 || heads == 3; val atStart = heads >= 2
        val head = min(h * v("head"), if (heads == 3) hw else w)
        val r = min(t, hw) * v("ends")
        val body = ArtPen().apply {
            if (atStart) { line(-hw, 0f); line(-hw + head, -hh); line(-hw + head, -t) } else line(-hw, -t)
            if (atEnd) { line(hw - head, -t); line(hw - head, -hh); line(hw, 0f); line(hw - head, hh); line(hw - head, t) } else { line(hw, -t); line(hw, t) }
            if (atStart) { line(-hw + head, t); line(-hw + head, hh) } else line(-hw, t)
        }.close()
        val pts = body.points
        // only the plain ends are rounded, not the heads
        return one(trimCorners(body, ArtCorner.ROUND) { i, _ ->
            val end = pts[i].x
            if ((!atStart && end <= -hw * 0.9999f) || (!atEnd && end >= hw * 0.9999f)) r else 0f
        })
    }

    /** A band of even thickness that swings in parts of circles, with straight stretches when it is steep. */
    private fun wave(): ArtPath {
        val round = on("ends")
        val halves = v("waves").roundToInt() * 2
        // neighbouring swings must not touch, however thick it should be
        val t = min(h * v("thickness"), 0.85f * w / (halves + 0.85f))
        val x0 = -hw + if (round) t / 2f else 0f
        val l = -x0 / halves
        val amp = (hh - t / 2f) * v("height")
        val angle = if (amp >= l) QUARTER else 2f * atan(amp / l)
        val r = if (angle < 0.01f) 0f else l / sin(angle)
        fun side(d: Float) = ArtPen().apply {
            // d = how far this side is above the middle line; over a crest it takes the wider way round
            if (r == 0f) { line(x0, -amp - d); line(-x0, -amp - d) }
            else for (i in 0 until halves) {
                val x = x0 + 2f * l * i
                if (i % 2 == 0) {
                    arc(x, -amp + r, r + d, r + d, TOP, angle)
                    arc(x + 2f * l, amp - r, r - d, r - d, QUARTER + angle, -angle)
                } else {
                    arc(x, amp - r, r - d, r - d, QUARTER, -angle)
                    arc(x + 2f * l, -amp + r, r + d, r + d, TOP - angle, angle)
                }
            }
        }.finish(false)
        return one(band(side(t / 2f), side(-t / 2f), round))
    }

    private fun spiral(): ArtPath {
        val turns = v("turns")
        val round = on("ends")
        val pitch = (1f - v("inner")) / (turns + 0.5f)
        val t = pitch * v("thickness")
        val r0 = v("inner") + pitch * 0.5f; val r1 = 1f - t / 2f
        val total = TAU * turns; val grow = (r1 - r0) / total
        val steps = kotlin.math.ceil(total / (TAU / 8f)).toInt().coerceAtLeast(2)
        val step = total / steps
        fun side(d: Float) = ArtSub(List(steps + 1) { i ->
            val a = TOP + i * step; val r = r0 + grow * i * step + d
            val k = 4f / 3f * tan(step / 4f)
            val dx = (grow * cos(a) - r * sin(a)) * k; val dy = (grow * sin(a) + r * cos(a)) * k
            ArtPoint(r * cos(a), r * sin(a), if (i > 0) -dx else 0f, if (i > 0) -dy else 0f, if (i < steps) dx else 0f, if (i < steps) dy else 0f)
        }, false)
        return fill(one(band(side(t / 2f), side(-t / 2f), round)))
    }

    /** Two sides running the same way ([left] = the outer one) joined to one closed outline. */
    private fun band(left: ArtSub, right: ArtSub, round: Boolean): ArtSub {
        val back = ArtGeometry.reverse(right).points
        val pen = ArtPen()
        fun write(p: List<ArtPoint>, first: Boolean) {
            if (first) pen.line(p[0].x, p[0].y) else if (round) pen.bulge(p[0].x, p[0].y, QUARTER) else pen.line(p[0].x, p[0].y)
            for (i in 1 until p.size) {
                val a = p[i - 1]; val b = p[i]
                if (a.hasOut || b.hasIn) pen.curve(a.x + a.ox, a.y + a.oy, b.x + b.ix, b.y + b.iy, b.x, b.y) else pen.line(b.x, b.y)
            }
        }
        write(left.points, true)
        write(back, false)
        val s = left.points[0]
        if (round) pen.bulge(s.x, s.y, QUARTER)
        return pen.close()
    }

    companion object {
        /** Straight lines through x, y, x, y …; points on the same spot count once. */
        private fun poly(vararg xy: Float): ArtSub = ArtPen().apply { for (i in xy.indices step 2) line(xy[i], xy[i + 1]) }.close()

        /** [n] points on a circle of 1, first at the top; with [inner] one at that distance after each, turned by [twist]. */
        private fun radial(n: Int, inner: Float?, twist: Float) = ArtPen().apply {
            for (i in 0 until n) {
                val a = TOP + i * TAU / n
                line(cos(a), sin(a))
                if (inner != null) (a + (1f + twist) * TAU / n / 2f).let { line(inner * cos(it), inner * sin(it)) }
            }
        }.close()

        private fun box(s: ArtSub) = ArtGeometry.bounds(ArtPath(listOf(s)))!!.let { floatArrayOf(it[2] - it[0], it[3] - it[1]) }

        /** Width and height a star or polygon has inside a circle of 1. */
        fun radialBox(n: Int, inner: Float?) = box(radial(n, inner, 0f))
        fun heartBox() = box(heart(0.5f, 0.5f))

        fun heart(notch: Float, point: Float): ArtSub {
            val ny = -0.8f + 0.6f * notch
            // the handle at the tip: a round chin, the usual heart, a drawn out tip
            fun mix(a: Float, b: Float, c: Float) = if (point < 0.5f) a + (b - a) * point * 2f else b + (c - b) * (point * 2f - 1f)
            val tx = mix(0.62f, 0.55f, 0.22f); val ty = mix(0.92f, 0.55f, 0.6f)
            return ArtPen().apply {
                line(0f, ny)
                curve(0.18f, -1.05f, 0.92f, -0.95f, 0.98f, -0.38f)
                curve(1.05f, 0.05f, tx, ty, 0f, 1f)
                curve(-tx, ty, -1.05f, 0.05f, -0.98f, -0.38f)
                curve(-0.92f, -0.95f, -0.18f, -1.05f, 0f, ny)
            }.close()
        }

        /** [n] puffs over a flat base, the larger ones in the middle. */
        fun cloud(n: Int, puff: Float): ArtSub {
            val size = List(n) { 0.55f + 0.75f * sin(PI.toFloat() * (it + 0.5f) / n) + if (it % 2 == 1) 0.16f else -0.06f }
            val sum = size.sum()
            val half = (35f + 50f * puff) * TAU / 360f
            return ArtPen().apply {
                var x = -1f; var y = 0f; var a = -PI.toFloat()
                line(x, y)
                size.forEachIndexed { i, s ->
                    a += s / sum * PI.toFloat()
                    val nx = if (i == n - 1) 1f else cos(a); val ny = if (i == n - 1) 0f else 1.05f * sin(a)
                    // the outer puffs run into the flat base without a corner
                    val b = if (i == 0 || i == n - 1) acos((-(nx - x) / hypot(nx - x, ny - y)).coerceIn(-1f, 1f)) else half
                    bulge(nx, ny, b)
                    x = nx; y = ny
                }
            }.close()
        }

        /** [n] puffs all around, just inside [rx] × [ry] around 0 / [cy]. */
        private fun bumps(n: Int, rx: Float, ry: Float, cy: Float): ArtSub {
            val half = 62f * TAU / 360f
            val raw = ArtPen().apply {
                line(0f, -1f)
                for (i in 1..n) (TOP + i * TAU / n).let { bulge(cos(it), sin(it), half) }
            }.close()
            val b = ArtGeometry.bounds(ArtPath(listOf(raw)))!!
            val sx = 2f * rx / (b[2] - b[0]); val sy = 2f * ry / (b[3] - b[1])
            return ArtGeometry.transform(ArtPath(listOf(raw)), ArtMatrix(sx, 0f, 0f, sy, -(b[0] + b[2]) / 2f * sx, cy - (b[1] + b[3]) / 2f * sy)).subs[0]
        }
    }
}

/** The tail of a speech bubble, grown out of the lower side of its body. */
internal object ArtBubbleTail {
    private class Spot(val piece: Int, val t: Float, val y: Float)

    /** The lowest place of [body] at [x]. */
    private fun spot(body: ArtSub, x: Float): Spot? {
        var best: Spot? = null
        for (i in 0 until body.pieces) {
            val c = body.piece(i)
            for (k in 0 until 24) {
                var a = k / 24f; var b = (k + 1) / 24f
                val up = c.x(b) > c.x(a)
                if ((c.x(a) - x) * (c.x(b) - x) > 0f) continue
                repeat(16) { val m = (a + b) / 2f; if ((c.x(m) > x) == up) b = m else a = m }
                val y = c.y(a)
                if (best == null || y > best!!.y) best = Spot(i, a, y)
            }
        }
        return best
    }

    fun bottom(body: ArtSub, x: Float): Float = spot(body, x)?.y ?: 0f

    /** [body] opened between [left] and [right], with a straight tail to [tipX] / [tipY]. */
    fun add(body: ArtSub, left: Float, right: Float, tipX: Float, tipY: Float): ArtSub {
        var p = ArtPath(listOf(body))
        for (x in listOf(right, left)) {
            val s = spot(p.subs[0], x) ?: return body
            p = ArtGeometry.insertPoint(p, 0, s.piece, s.t)
        }
        val pts = p.subs[0].points
        val y = pts.sumOf { it.y.toDouble() }.toFloat() / pts.size
        val l = pts.indices.filter { pts[it].y > y }.minByOrNull { kotlin.math.abs(pts[it].x - left) } ?: return body
        val r = pts.indices.filter { pts[it].y > y }.minByOrNull { kotlin.math.abs(pts[it].x - right) } ?: return body
        if (l == r) return body
        val out = ArrayList<ArtPoint>()
        var i = l
        while (true) {
            out += pts[i]
            if (i == r) break
            i = (i + 1) % pts.size
        }
        out[0] = out[0].copy(ix = 0f, iy = 0f, smooth = false)
        out[out.size - 1] = out.last().copy(ox = 0f, oy = 0f, smooth = false)
        out += ArtPoint(tipX, tipY)
        return ArtSub(out)
    }
}
