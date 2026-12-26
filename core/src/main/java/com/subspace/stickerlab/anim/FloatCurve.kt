package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.CurveShapes

/**
 * The Float curve node (as Blender's): a value through a curve drawn on the card (points from
 * (0, 0) to (1, 1), up to [MAX]), mixed in by Factor. The points are kept by index in the
 * node's values (x: px0…, y: py0…, how many: the setting n); sorted by x when it runs.
 */
object FloatCurve {
    const val TYPE = "float_curve"
    const val MAX = 8
    /** The joints' handles ([CurveShapes.POINTS]) packed two bits each, in order of x. */
    const val TYPES_MAX = 65535
    /** The falloff of each part, four bits each in order of x (0 = the node's own): parts 0..3 in "falls", 4..6 in "falls2". */
    const val FALLS_MAX = 65535
    const val FALLS2_MAX = 4095

    /** The falloff of part [i] as packed in [falls] / [falls2], else [own]. */
    fun fallOf(i: Int, own: Int, falls: Int, falls2: Int): Int =
        (((if (i < 4) falls shr (i * 4) else falls2 shr ((i - 4) * 4)) and 15) - 1).let { if (it < 0) own else it }

    val defs: List<NodeDef> = with(NodeDsl) {
        listOf(
            NodeDef(
                TYPE, "Float curve", NodeCat.CONVERTER, "A value through a curve you draw on the card (tap: add a point, drag: move, double tap: remove).",
                listOf(fIn("fac", "Factor", 1f, 0f, 1f), fIn("value", "Value", 0.5f, 0f, 1f)) +
                    points(""),
                listOf(fOut("value", "Value")),
                listOf(choice("interp", "Falloff", 1, *CurveShapes.FALLOFFS.toTypedArray()), toggle("loop", "Closed loop", false), count("n", "Points", 2, 2, MAX), count("types", "Joint handles", 0, 0, TYPES_MAX),
                    count("falls", "Part falloffs", 0, 0, FALLS_MAX), count("falls2", "Part falloffs 2", 0, 0, FALLS2_MAX)),
            ) {
                outF("value") {
                    val x = f("value")
                    ir.mix(x, curve(x, "", prop("n"), prop("interp"), prop("types"), prop("loop") == 1, prop("falls"), prop("falls2")), f("fac"))
                }
            },
        )
    }

    /** [x] through the curve whose points are the node's inputs "[prefix]px0…" / "[prefix]py0…", [count] of them. */
    fun NB.curve(x: Int, prefix: String, count: Int, falloff: Int, types: Int, loop: Boolean, falls: Int = 0, falls2: Int = 0): Int {
        fun type(i: Int) = (types shr (i * 2)) and 3
        val n = count.coerceIn(2, MAX)
        fun fall(i: Int) = fallOf(i, falloff, falls, falls2)
        val smooth = (0 until n - 1).any { fall(it) == CurveShapes.SMOOTH }
        val pts = (0 until n).map { f("${prefix}px$it") to f("${prefix}py$it") }.toMutableList()
        // sorted by x (a sorting network: with fixed points it runs once a frame)
        for (i in 0 until n) for (j in 0 until n - 1 - i) {
            val (ax, ay) = pts[j]; val (bx, by) = pts[j + 1]
            val sw = ir.lt(bx, ax)
            pts[j] = ir.sel(sw, bx, ax) to ir.sel(sw, by, ay)
            pts[j + 1] = ir.sel(sw, ax, bx) to ir.sel(sw, ay, by)
        }
        val xs = pts.map { it.first }; val ys = pts.map { it.second }.toMutableList()
        if (loop) ys[n - 1] = ys[0]
        // each part's slope, and (Smooth) the slopes at the points of a curve that never
        // overshoots between two points (Fritsch–Carlson, as the curve builder draws it)
        fun safeDiv(p: Int, q: Int) = ir.div(p, ir.sel(ir.gt(ir.abs(q), c(1e-6f)), q, c(1e-6f)))
        val d = (0 until n - 1).map { safeDiv(ir.sub(ys[it + 1], ys[it]), ir.sub(xs[it + 1], xs[it])) }
        val m = IntArray(n)
        if (smooth) {
            m[0] = d[0]; m[n - 1] = d[n - 2]
            for (k in 1 until n - 1) m[k] = ir.sel(ir.gt(ir.mul(d[k - 1], d[k]), c(0f)), ir.mul(ir.add(d[k - 1], d[k]), c(0.5f)), c(0f))
            for (k in 0 until n - 1) {
                val flat = ir.lt(ir.abs(d[k]), c(1e-9f))
                val a = safeDiv(m[k], d[k]); val b = safeDiv(m[k + 1], d[k])
                val r = ir.add(ir.mul(a, a), ir.mul(b, b))
                val tau = ir.div(c(3f), ir.sqrt(ir.max(r, c(1e-9f))))
                val big = ir.gt(r, c(9f))
                val mk = ir.sel(big, ir.mul(ir.mul(tau, a), d[k]), m[k])
                val mk1 = ir.sel(big, ir.mul(ir.mul(tau, b), d[k]), m[k + 1])
                m[k] = ir.sel(flat, c(0f), mk); m[k + 1] = ir.sel(flat, c(0f), mk1)
            }
        }
        // before the first point: its height; between two: along them; after the last: its height
        var y = ys[0]
        for (i in 1 until n) {
            val x0 = xs[i - 1]; val x1 = xs[i]; val y0 = ys[i - 1]; val y1 = ys[i]
            val h = ir.sub(x1, x0)
            val t = ir.sel(ir.gt(h, c(1e-6f)), ir.clamp01(ir.div(ir.sub(x, x0), h)), ir.sel(ir.lt(x, x1), c(0f), c(1f)))
            val part = fall(i - 1)
            val seg = if (type(i - 1) == CurveShapes.STEP || part == CurveShapes.CONSTANT) ir.sel(ir.lt(x, x1), y0, y1)
            else if (part != CurveShapes.SMOOTH) ir.mix(y0, y1, when (part) {
                2 -> ir.mul(t, t)
                3 -> ir.sub(c(1f), ir.mul(ir.sub(c(1f), t), ir.sub(c(1f), t)))
                4 -> ir.mul(ir.mul(t, t), ir.sub(c(3f), ir.mul(c(2f), t)))
                5 -> ir.sqrt(t)
                6 -> ir.sqrt(ir.mul(t, ir.sub(c(2f), t)))
                7 -> ir.mul(ir.mul(t, t), ir.mul(t, t))
                else -> t
            }) else {
                // a cubic Hermite part
                val t2 = ir.mul(t, t); val t3 = ir.mul(t2, t)
                val h00 = ir.add(ir.sub(ir.mul(c(2f), t3), ir.mul(c(3f), t2)), c(1f))
                val h10 = ir.add(ir.sub(t3, ir.mul(c(2f), t2)), t)
                val h01 = ir.add(ir.mul(c(-2f), t3), ir.mul(c(3f), t2))
                val h11 = ir.sub(t3, t2)
                fun slope(k: Int): Int = when {
                    type(k) == CurveShapes.CORNER -> d[i - 1]
                    type(k) == CurveShapes.FLAT -> c(0f)
                    // a closed loop runs through its seam without a kink
                    loop && (k == 0 || k == n - 1) -> ir.mul(ir.add(d[0], d[n - 2]), c(0.5f))
                    else -> m[k]
                }
                ir.add(ir.add(ir.mul(h00, y0), ir.mul(ir.mul(h10, h), slope(i - 1))), ir.add(ir.mul(h01, y1), ir.mul(ir.mul(h11, h), slope(i))))
            }
            y = ir.sel(ir.lt(x, x0), y, seg)
        }
return y
    }

    /** The hidden inputs of one curve's points. */
    fun points(prefix: String): List<Sock> = with(NodeDsl) {
        (0 until MAX).map { fIn("${prefix}px$it", "Point ${it + 1} x", if (it == 1) 1f else if (it == 0) 0f else 0.5f, 0f, 1f, hidden = true) } +
            (0 until MAX).map { fIn("${prefix}py$it", "Point ${it + 1} y", if (it == 1) 1f else if (it == 0) 0f else 0.5f, 0f, 1f, hidden = true) }
    }
}
