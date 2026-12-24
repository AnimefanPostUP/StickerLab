package com.subspace.stickerlab.art

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Outlines as SVG path data (the text of a path's "d"), and back. */
internal object ArtSvg {
    fun write(p: ArtPath): String {
        val s = StringBuilder()
        fun n(v: Float): String {
            val r = Math.round((if (v.isFinite()) v else 0f) * 1000.0)
            if (r % 1000 == 0L) return (r / 1000).toString()
            val text = (if (r < 0) "-" else "") + abs(r) / 1000 + "." + (abs(r) % 1000).toString().padStart(3, '0').trimEnd('0')
            return text
        }
        for (sub in p.subs) {
            if (sub.points.size < 2) continue
            if (s.isNotEmpty()) s.append(' ')
            s.append("M ").append(n(sub.points[0].x)).append(' ').append(n(sub.points[0].y))
            for (i in 0 until sub.pieces) {
                val c = sub.piece(i)
                if (c.line) { if (i < sub.points.size - 1) s.append(" L ").append(n(c.x3)).append(' ').append(n(c.y3)) }
                else s.append(" C ").append(listOf(c.x1, c.y1, c.x2, c.y2, c.x3, c.y3).joinToString(" ") { n(it) })
            }
            if (sub.closed) s.append(" Z")
        }
        return s.toString()
    }

    private class Broken : Exception()

    fun read(d: String): ArtPath? = try { Reader(d).run() } catch (_: Broken) { null }

    private class Reader(private val d: String) {
        private var at = 0
        private val subs = ArrayList<ArtSub>()
        private var pen = ArtPen()
        private var written = 0
        private var x = 0f; private var y = 0f
        private var startX = 0f; private var startY = 0f
        /** The last handle, for the commands that mirror it (S after C, T after Q). */
        private var hx = 0f; private var hy = 0f

        private fun skip() { while (at < d.length && (d[at].isWhitespace() || d[at] == ',')) at++ }
        private fun more(): Boolean { skip(); return at < d.length && (d[at].isDigit() || d[at] in "+-.") }

        private fun number(): Float {
            skip()
            val from = at
            if (at < d.length && d[at] in "+-") at++
            while (at < d.length && d[at].isDigit()) at++
            if (at < d.length && d[at] == '.') { at++; while (at < d.length && d[at].isDigit()) at++ }
            if (at < d.length && d[at] in "eE") {
                val e = at++
                if (at < d.length && d[at] in "+-") at++
                if (at < d.length && d[at].isDigit()) while (at < d.length && d[at].isDigit()) at++ else at = e
            }
            return d.substring(from, at).toFloatOrNull()?.takeIf { it.isFinite() } ?: throw Broken()
        }

        /** The two flags of an arc are single digits that may be written without a gap. */
        private fun flag(): Boolean {
            skip()
            return when (d.getOrNull(at++)) { '1' -> true; '0' -> false; else -> throw Broken() }
        }

        private fun finish(closed: Boolean) {
            if (written > 0) subs += pen.finish(closed)
            pen = ArtPen(); written = 0
        }

        /** A line after "Z" goes on from the start of the one just closed. */
        private fun begin() { if (written == 0) { pen.line(x, y); startX = x; startY = y } }

        private fun lineTo(nx: Float, ny: Float) { begin(); pen.line(nx, ny); written++; x = nx; y = ny }

        private fun curveTo(x1: Float, y1: Float, x2: Float, y2: Float, nx: Float, ny: Float) {
            begin(); pen.curve(x1, y1, x2, y2, nx, ny); written++; x = nx; y = ny
        }

        private fun quadTo(cx: Float, cy: Float, nx: Float, ny: Float) =
            curveTo(x + (cx - x) * 2 / 3, y + (cy - y) * 2 / 3, nx + (cx - nx) * 2 / 3, ny + (cy - ny) * 2 / 3, nx, ny)

        fun run(): ArtPath? {
            var last = ' '
            skip()
            while (at < d.length) {
                var c = d[at]
                if (c.isLetter()) at++
                else {
                    // numbers without a letter repeat the command; after a move they are lines
                    if (!more() || last == ' ' || last in "zZ") throw Broken()
                    c = when (last) { 'M' -> 'L'; 'm' -> 'l'; else -> last }
                }
                if (last == ' ' && c !in "mM") throw Broken()
                command(c, last.uppercaseChar())
                last = c
                skip()
            }
            finish(false)
            return if (subs.isEmpty()) null else ArtPath(subs)
        }

        private fun command(c: Char, before: Char) {
            val ox = if (c.isLowerCase()) x else 0f; val oy = if (c.isLowerCase()) y else 0f
            fun px() = ox + number()
            fun py() = oy + number()
            when (c.uppercaseChar()) {
                'M' -> { val nx = px(); val ny = py(); finish(false); x = nx; y = ny; startX = x; startY = y }
                'L' -> { val nx = px(); lineTo(nx, py()) }
                'H' -> lineTo(px(), y)
                'V' -> lineTo(x, py())
                'C' -> { val a = px(); val b = py(); hx = px(); hy = py(); val nx = px(); val ny = py(); curveTo(a, b, hx, hy, nx, ny) }
                'S' -> {
                    val a = if (before in "CS") 2 * x - hx else x; val b = if (before in "CS") 2 * y - hy else y
                    hx = px(); hy = py(); val nx = px(); val ny = py(); curveTo(a, b, hx, hy, nx, ny)
                }
                'Q' -> { hx = px(); hy = py(); val nx = px(); val ny = py(); quadTo(hx, hy, nx, ny) }
                'T' -> {
                    val a = if (before in "QT") 2 * x - hx else x; val b = if (before in "QT") 2 * y - hy else y
                    hx = a; hy = b; val nx = px(); val ny = py(); quadTo(a, b, nx, ny)
                }
                'A' -> { val rx = number(); val ry = number(); val turn = number(); val large = flag(); val sweep = flag(); val nx = px(); arcTo(rx, ry, turn, large, sweep, nx, py()) }
                'Z' -> { finish(true); x = startX; y = startY }
                else -> throw Broken()
            }
        }

        /** An SVG arc: its middle is worked out from its ends (SVG 1.1, F.6.5), then it is written as curves. */
        private fun arcTo(rx0: Float, ry0: Float, turn: Float, large: Boolean, sweep: Boolean, nx: Float, ny: Float) {
            var rx = abs(rx0.toDouble()); var ry = abs(ry0.toDouble())
            if (nx == x && ny == y) return
            if (rx < 1e-6 || ry < 1e-6) return lineTo(nx, ny)
            val f = Math.toRadians(turn.toDouble()); val cs = cos(f); val sn = sin(f)
            val dx = (x - nx) / 2.0; val dy = (y - ny) / 2.0
            val px = cs * dx + sn * dy; val py = -sn * dx + cs * dy
            val over = px * px / (rx * rx) + py * py / (ry * ry)
            if (over > 1) { rx *= sqrt(over); ry *= sqrt(over) }
            val low = rx * rx * py * py + ry * ry * px * px
            var k = sqrt(((rx * rx * ry * ry - low) / low).coerceAtLeast(0.0))
            if (large == sweep) k = -k
            val cx = k * rx * py / ry; val cy = -k * ry * px / rx
            val mx = cs * cx - sn * cy + (x + nx) / 2.0; val my = sn * cx + cs * cy + (y + ny) / 2.0
            val a0 = atan2((py - cy) / ry, (px - cx) / rx)
            var way = atan2((-py - cy) / ry, (-px - cx) / rx) - a0
            if (sweep && way < 0) way += 2 * Math.PI else if (!sweep && way > 0) way -= 2 * Math.PI
            val n = ceil(abs(way) / (Math.PI / 2) - 1e-6).toInt().coerceAtLeast(1)
            val step = way / n; val h = 4.0 / 3.0 * tan(step / 4)
            fun xAt(u: Double, v: Double) = (mx + cs * rx * u - sn * ry * v).toFloat()
            fun yAt(u: Double, v: Double) = (my + sn * rx * u + cs * ry * v).toFloat()
            for (i in 0 until n) {
                val a = a0 + step * i; val b = a + step
                val u1 = cos(a) - h * sin(a); val v1 = sin(a) + h * cos(a)
                val u2 = cos(b) + h * sin(b); val v2 = sin(b) - h * cos(b)
                val end = i == n - 1
                curveTo(xAt(u1, v1), yAt(u1, v1), xAt(u2, v2), yAt(u2, v2), if (end) nx else xAt(cos(b), sin(b)), if (end) ny else yAt(cos(b), sin(b)))
            }
        }
    }
}
