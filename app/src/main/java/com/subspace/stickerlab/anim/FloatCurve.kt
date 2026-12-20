package com.subspace.stickerlab.anim

/**
 * The Float curve node (as Blender's): a value through a curve drawn on the card (points from
 * (0, 0) to (1, 1), up to [MAX]), mixed in by Factor. The points are kept by index in the
 * node's values (x: px0…, y: py0…, how many: the setting n); sorted by x when it runs.
 */
internal object FloatCurve {
    const val TYPE = "float_curve"
    const val MAX = 8

    val defs: List<NodeDef> = with(NodeDsl) {
        listOf(
            NodeDef(
                TYPE, "Float curve", NodeCat.CONVERTER, "A value through a curve you draw on the card (tap: add a point, drag: move, double tap: remove).",
                listOf(fIn("fac", "Factor", 1f, 0f, 1f), fIn("value", "Value", 0.5f, 0f, 1f)) +
                    (0 until MAX).map { fIn("px$it", "Point ${it + 1} x", if (it == 0) 0f else if (it == 1) 1f else 0.5f, 0f, 1f, hidden = true) } +
                    (0 until MAX).map { fIn("py$it", "Point ${it + 1} y", if (it == 0) 0f else if (it == 1) 1f else 0.5f, 0f, 1f, hidden = true) },
                listOf(fOut("value", "Value")),
                listOf(choice("interp", "Interpolation", 1, "Linear", "Smooth"), count("n", "Points", 2, 2, MAX)),
            ) {
                outF("value") {
                    val x = f("value")
                    val n = prop("n").coerceIn(2, MAX)
                    val pts = (0 until n).map { f("px$it") to f("py$it") }.toMutableList()
                    // sorted by x (a sorting network: with fixed points it runs once a frame)
                    for (i in 0 until n) for (j in 0 until n - 1 - i) {
                        val (ax, ay) = pts[j]; val (bx, by) = pts[j + 1]
                        val sw = ir.lt(bx, ax)
                        pts[j] = ir.sel(sw, bx, ax) to ir.sel(sw, by, ay)
                        pts[j + 1] = ir.sel(sw, ax, bx) to ir.sel(sw, ay, by)
                    }
                    val xs = pts.map { it.first }; val ys = pts.map { it.second }
                    // each part's slope, and (Smooth) the slopes at the points of a curve that never
                    // overshoots between two points (Fritsch–Carlson, as the curve builder draws it)
                    fun safeDiv(p: Int, q: Int) = ir.div(p, ir.sel(ir.gt(ir.abs(q), c(1e-6f)), q, c(1e-6f)))
                    val d = (0 until n - 1).map { safeDiv(ir.sub(ys[it + 1], ys[it]), ir.sub(xs[it + 1], xs[it])) }
                    val smooth = prop("interp") == 1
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
                        val seg = if (!smooth) ir.mix(y0, y1, t) else {
                            // a cubic Hermite part
                            val t2 = ir.mul(t, t); val t3 = ir.mul(t2, t)
                            val h00 = ir.add(ir.sub(ir.mul(c(2f), t3), ir.mul(c(3f), t2)), c(1f))
                            val h10 = ir.add(ir.sub(t3, ir.mul(c(2f), t2)), t)
                            val h01 = ir.add(ir.mul(c(-2f), t3), ir.mul(c(3f), t2))
                            val h11 = ir.sub(t3, t2)
                            ir.add(ir.add(ir.mul(h00, y0), ir.mul(ir.mul(h10, h), m[i - 1])), ir.add(ir.mul(h01, y1), ir.mul(ir.mul(h11, h), m[i])))
                        }
                        y = ir.sel(ir.lt(x, x0), y, seg)
                    }
                    ir.mix(x, y, f("fac"))
                }
            },
        )
    }
}
