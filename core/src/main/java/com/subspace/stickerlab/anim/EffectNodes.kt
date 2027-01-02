package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.CurveShapes


/*
 * Color and filter nodes other node systems have: keying, curves, color balance, dither, glow,
 * directional blurs, lens distortion, lighting from a height and painterly smoothing. All built
 * from the IR's plain operations (the same on the CPU and the GPU).
 */
object EffectNodes {
    private const val TAU = 6.2831855f

    /** Brightness of a color. */
    private fun NB.luma(a: V) = ir.add(ir.add(ir.mul(a.x, c(0.299f)), ir.mul(a.y, c(0.587f))), ir.mul(a.z, c(0.114f)))

    internal fun NB.pre(a: V) = V(ir.mul(a.x, a.w), ir.mul(a.y, a.w), ir.mul(a.z, a.w), a.w)
    internal fun NB.straight(a: V): V {
        val k = ir.max(a.w, c(1e-5f))
        return V(ir.div(a.x, k), ir.div(a.y, k), ir.div(a.z, k), ir.clamp01(a.w))
    }
    internal fun NB.sum(list: List<V>) = list.reduce { a, b -> vadd4(a, b) }
    internal fun NB.vadd4(a: V, b: V) = V(ir.add(a.x, b.x), ir.add(a.y, b.y), ir.add(a.z, b.z), ir.add(a.w, b.w))
    internal fun NB.times4(a: V, s: Int) = V(ir.mul(a.x, s), ir.mul(a.y, s), ir.mul(a.z, s), ir.mul(a.w, s))

    /** Image [im] at layer pixels ([x], [y]), premultiplied. */
    internal fun NB.at(im: Int, x: Int, y: Int, ext: Int = 0): V {
        val (ix, iy) = layerToImg(im, x, y)
        return pre(sample(im, ix, iy, ext))
    }

    private val colorIn = with(NodeDsl) { cIn("color", "Color", implicit = Implicit.ELEMENT_COLOR) }

    val defs: List<NodeDef> = with(NodeDsl) {
        listOf(
            // ---- color ----------------------------------------------------------------------------------
            NodeDef(
                "color_key", "Color key", NodeCat.COLOR,
                "Cuts a picked color out (green screen, a white background). Tolerance: how far from it still goes; Softness: a soft edge; Spill: takes the key's tint off what stays.",
                listOf(colorIn, cIn("key", "Key color", 0xFF00FF00), fIn("tolerance", "Tolerance", 0.25f, 0f, 1.5f), fIn("soft", "Softness", 0.1f, 0f, 1f), fIn("spill", "Spill", 0.5f, 0f, 1f)),
                listOf(cOut("result", "Color"), fOut("matte", "Matte")),
                listOf(toggle("invert", "Keep the key instead", false)),
            ) {
                val col = col("color"); val key = col("key")
                val matte by lazy {
                    val kl = luma(key); val cl = luma(col)
                    // the color apart from the brightness counts most, so shadows of the screen go too
                    fun d(a: Int, b: Int) = ir.sub(ir.sub(a, cl), ir.sub(b, kl))
                    val chroma = ir.add(ir.mul(d(col.x, key.x), d(col.x, key.x)), ir.add(ir.mul(d(col.y, key.y), d(col.y, key.y)), ir.mul(d(col.z, key.z), d(col.z, key.z))))
                    val light = ir.mul(ir.sub(cl, kl), c(0.3f))
                    val dist = ir.sqrt(ir.add(chroma, ir.mul(light, light)))
                    val t = f("tolerance"); val s = ir.max(f("soft"), c(1e-3f))
                    val keep = ir.smooth(t, ir.add(t, s), dist)
                    if (prop("invert") == 1) ir.sub(c(1f), keep) else keep
                }
                outF("matte") { matte }
                out("result") {
                    // spill: the key's strongest channel is held down to the mean of the other two
                    val g = ir.mul(f("spill"), c(if (prop("invert") == 1) 0f else 1f))
                    val main = ir.max(key.x, ir.max(key.y, key.z))
                    fun limit(v: Int, k: Int, o1: Int, o2: Int) = ir.mix(v, ir.min(v, ir.mul(ir.add(o1, o2), c(0.5f))), ir.mul(g, ir.mul(ir.gt(k, ir.sub(main, c(1e-4f))), ir.gt(k, c(0.3f)))))
                    V(limit(col.x, key.x, col.y, col.z), limit(col.y, key.y, col.x, col.z), limit(col.z, key.z, col.x, col.y), ir.mul(col.w, matte))
                }
            },
            NodeDef(
                RGB_CURVES, "RGB curves", NodeCat.COLOR,
                "Tones through curves you draw: all channels together, then red, green and blue. Edit: whose curve the card shows.",
                listOf(fIn("fac", "Factor", 1f, 0f, 1f), colorIn) + FloatCurve.points("") + FloatCurve.points("r_") + FloatCurve.points("g_") + FloatCurve.points("b_"),
                listOf(cOut("result", "Color")),
                listOf(
                    choice("channel", "Edit", 0, "All", "Red", "Green", "Blue"), choice("interp", "Falloff", 1, *CurveShapes.FALLOFFS.toTypedArray()), toggle("loop", "Closed loop", false),
                    count("n", "Points", 2, 2, FloatCurve.MAX), count("r_n", "Red points", 2, 2, FloatCurve.MAX),
                    count("g_n", "Green points", 2, 2, FloatCurve.MAX), count("b_n", "Blue points", 2, 2, FloatCurve.MAX),
                    count("types", "Joint handles", 0, 0, FloatCurve.TYPES_MAX), count("r_types", "Red handles", 0, 0, FloatCurve.TYPES_MAX),
                    count("g_types", "Green handles", 0, 0, FloatCurve.TYPES_MAX), count("b_types", "Blue handles", 0, 0, FloatCurve.TYPES_MAX),
                    count("falls", "Part falloffs", 0, 0, FloatCurve.FALLS_MAX), count("falls2", "Part falloffs 2", 0, 0, FloatCurve.FALLS2_MAX),
                    count("r_falls", "Red part falloffs", 0, 0, FloatCurve.FALLS_MAX), count("r_falls2", "Red part falloffs 2", 0, 0, FloatCurve.FALLS2_MAX),
                    count("g_falls", "Green part falloffs", 0, 0, FloatCurve.FALLS_MAX), count("g_falls2", "Green part falloffs 2", 0, 0, FloatCurve.FALLS2_MAX),
                    count("b_falls", "Blue part falloffs", 0, 0, FloatCurve.FALLS_MAX), count("b_falls2", "Blue part falloffs 2", 0, 0, FloatCurve.FALLS2_MAX),
                ),
            ) {
                out("result") {
                    val col = col("color"); val fall = prop("interp"); val loop = prop("loop") == 1
                    fun ch(v: Int, prefix: String) = with(FloatCurve) {
                    curve(curve(v, "", prop("n"), fall, prop("types"), loop, prop("falls"), prop("falls2")), prefix, prop("${prefix}n"), fall, prop("${prefix}types"), loop, prop("${prefix}falls"), prop("${prefix}falls2"))
                }
                    lerpC(col, V(ch(col.x, "r_"), ch(col.y, "g_"), ch(col.z, "b_"), col.w), ir.clamp01(f("fac")))
                }
            },
            NodeDef(
                "color_balance", "Color balance", NodeCat.COLOR,
                "Tints the shadows, midtones and highlights each on their own (mid gray = unchanged).",
                listOf(colorIn, cIn("shadows", "Shadows", 0xFF808080), cIn("mids", "Midtones", 0xFF808080), cIn("highs", "Highlights", 0xFF808080), fIn("fac", "Factor", 1f, 0f, 1f)),
                listOf(cOut("result", "Color")),
            ) {
                out("result") {
                    val col = col("color"); val l = luma(col)
                    val low = ir.sub(c(1f), ir.smooth(c(0f), c(0.6f), l)); val high = ir.smooth(c(0.4f), c(1f), l)
                    val mid = ir.clamp01(ir.sub(ir.sub(c(1f), low), high))
                    val s = col("shadows"); val m = col("mids"); val h = col("highs")
                    fun ch(v: Int, a: Int, b: Int, d: Int) = ir.clamp01(ir.add(v, ir.add(ir.add(ir.mul(ir.sub(a, c(0.502f)), low), ir.mul(ir.sub(b, c(0.502f)), mid)), ir.mul(ir.sub(d, c(0.502f)), high))))
                    lerpC(col, V(ch(col.x, s.x, m.x, h.x), ch(col.y, s.y, m.y, h.y), ch(col.z, s.z, m.z, h.z), col.w), ir.clamp01(f("fac")))
                }
            },
            NodeDef(
                "replace_color", "Replace color", NodeCat.COLOR,
                "Swaps one color for another. Tolerance: how close counts; Keep shading: the new color takes over the old one's light and dark.",
                listOf(colorIn, cIn("from", "From", 0xFFFF0000), cIn("to", "To", 0xFF0000FF), fIn("tolerance", "Tolerance", 0.3f, 0f, 1.8f), fIn("soft", "Softness", 0.15f, 0f, 1f)),
                listOf(cOut("result", "Color"), fOut("matte", "Matte")),
                listOf(toggle("shade", "Keep shading", true)),
            ) {
                val col = col("color"); val from = col("from"); val to = col("to")
                val matte by lazy {
                    fun sq(a: Int, b: Int) = ir.mul(ir.sub(a, b), ir.sub(a, b))
                    val d = ir.sqrt(ir.add(sq(col.x, from.x), ir.add(sq(col.y, from.y), sq(col.z, from.z))))
                    val t = f("tolerance")
                    ir.sub(c(1f), ir.smooth(t, ir.add(t, ir.max(f("soft"), c(1e-3f))), d))
                }
                outF("matte") { matte }
                out("result") {
                    val new = if (prop("shade") == 0) to else {
                        val k = ir.sub(luma(col), luma(from))
                        V(ir.clamp01(ir.add(to.x, k)), ir.clamp01(ir.add(to.y, k)), ir.clamp01(ir.add(to.z, k)), to.w)
                    }
                    lerpC(col, V(new.x, new.y, new.z, col.w), matte)
                }
            },
            NodeDef(
                "dither", "Dither", NodeCat.COLOR,
                "Few color steps, the in-betweens made of a pattern (retro pixel art). Pixel: the size of one dot (1 = the element's size).",
                listOf(colorIn, fIn("levels", "Levels", 3f, 2f, 32f, 1f), fIn("pixel", "Pixel", 0.015f, 0.002f, 0.3f, 0.001f), fIn("amount", "Amount", 1f, 0f, 1f)),
                listOf(cOut("result", "Color"), fOut("pattern", "Pattern")),
                listOf(choice("type", "Pattern", 0, "Ordered", "Noise", "Lines", "Dots")),
            ) {
                val cell = ir.max(ir.mul(f("pixel"), unit), c(1f))
                val x = ir.floor(ir.div(ir.sub(px, b(NodeBuiltin.BL)), cell)); val y = ir.floor(ir.div(ir.sub(py, b(NodeBuiltin.BT)), cell))
                val pattern by lazy {
                    fun two(a: Int, b: Int) = ir.mod(ir.add(ir.mul(a, c(2f)), ir.mul(b, c(3f))), c(4f))
                    when (prop("type")) {
                        1 -> ir.hash(x, y, c(3f))
                        2 -> ir.div(ir.add(ir.mod(y, c(4f)), c(0.5f)), c(4f))
                        3 -> {
                            val dx = ir.sub(ir.mod(x, c(4f)), c(1.5f)); val dy = ir.sub(ir.mod(y, c(4f)), c(1.5f))
                            ir.clamp01(ir.div(ir.len2(dx, dy), c(2.2f)))
                        }
                        else -> {
                            val fine = two(ir.mod(x, c(2f)), ir.mod(y, c(2f)))
                            val coarse = two(ir.mod(ir.floor(ir.div(x, c(2f))), c(2f)), ir.mod(ir.floor(ir.div(y, c(2f))), c(2f)))
                            ir.div(ir.add(ir.add(ir.mul(fine, c(4f)), coarse), c(0.5f)), c(16f))
                        }
                    }
                }
                outF("pattern") { pattern }
                out("result") {
                    val col = col("color")
                    val steps = ir.max(ir.sub(ir.floor(f("levels")), c(1f)), c(1f))
                    val off = ir.mul(ir.sub(pattern, c(0.5f)), ir.clamp01(f("amount")))
                    fun q(v: Int) = ir.clamp01(ir.div(ir.floor(ir.add(ir.add(ir.mul(v, steps), c(0.5f)), off)), steps))
                    V(q(col.x), q(col.y), q(col.z), col.w)
                }
            },

            // ---- filters ----------------------------------------------------------------------------------
            NodeDef(
                "glare", "Glare / bloom", NodeCat.FILTER,
                "Light spilling from the bright parts: a soft bloom, star streaks or both. Threshold: how bright gives light. Glow alone: the light without the picture, as a mask or to color.",
                listOf(
                    iIn(), fIn("threshold", "Threshold", 0.7f, 0f, 1f), fIn("size", "Size", 0.12f, 0f, 1f, 0.002f, uniform = true), fIn("strength", "Strength", 1.2f, 0f, 8f),
                    fIn("angle", "Angle", 45f, -360f, 360f, 1f), cIn("tint", "Tint", 0xFFFFFFFF),
                ),
                listOf(cOut("color", "Color"), cOut("glow", "Glow alone")),
                listOf(choice("type", "Type", 0, "Bloom", "Streaks", "Both"), count("rays", "Streaks", 4, 2, 8)),
                shown = { p -> setOfNotNull("image", "threshold", "size", "strength", "tint", "angle".takeIf { p("type") != 0 }) },
            ) {
                val src by lazy { img("image") }
                val bright by lazy {
                    val s = here(src)
                    val t = f("threshold")
                    val pass = ir.smooth(t, ir.add(t, c(0.15f)), luma(s))
                    bake(V(s.x, s.y, s.z, ir.mul(s.w, pass)))
                }
                val light by lazy {
                    val type = prop("type")
                    val r = ir.max(ir.mul(uni("size"), unit), c(1f))
                    val parts = ArrayList<V>()
                    if (type != 1) {
                        val blurred = blur(bright, ir.mul(r, c(0.5f)), ir.mul(r, c(0.5f)))
                        parts += pre(here(blurred))
                    }
                    if (type != 0) {
                        val n = prop("rays"); val taps = 8
                        for (k in 0 until n) {
                            val a = ir.add(deg(f("angle")), c(TAU * k / n))
                            val dx = ir.cos(a); val dy = ir.sin(a)
                            for (j in 1..taps) {
                                val d = ir.mul(r, c(j * 1.5f / taps))
                                val w = c((1f - j / (taps + 1f)) * 2.2f / taps)
                                parts += times4(at(bright, ir.sub(px, ir.mul(dx, d)), ir.sub(py, ir.mul(dy, d))), w)
                            }
                        }
                    }
                    val tint = col("tint"); val k = f("strength")
                    val l = sum(parts)
                    V(ir.mul(l.x, ir.mul(tint.x, k)), ir.mul(l.y, ir.mul(tint.y, k)), ir.mul(l.z, ir.mul(tint.z, k)), ir.clamp01(ir.mul(l.w, k)))
                }
                out("glow") { straight(light) }
                out("color") {
                    val s = pre(here(src))
                    straight(V(ir.min(ir.add(s.x, light.x), c(1f)), ir.min(ir.add(s.y, light.y), c(1f)), ir.min(ir.add(s.z, light.z), c(1f)), ir.clamp01(ir.add(s.w, light.w))))
                }
            },
            NodeDef(
                "motion_blur", "Directional blur", NodeCat.FILTER,
                "Smears the image along a direction (speed lines), away from a point (zoom, impact) or around it (spin). Trail: only behind, not to both sides.",
                listOf(iIn(), fIn("length", "Length", 0.15f, -2f, 2f, 0.005f), fIn("angle", "Angle", 0f, -360f, 360f, 1f), vIn("center", "Center"), fIn("fade", "Fade", 0f, 0f, 1f)),
                listOf(cOut("color", "Color")),
                listOf(choice("type", "Type", 0, "Direction", "Zoom", "Spin"), count("quality", "Samples", 12, 3, 24), toggle("trail", "Trail", false)),
                shown = { p -> setOfNotNull("image", "length", "fade", "angle".takeIf { p("type") == 0 }, "center".takeIf { p("type") != 0 }) },
            ) {
                out("color") {
                    val im = img("image"); val n = prop("quality"); val type = prop("type"); val trail = prop("trail") == 1
                    val len = f("length"); val a = deg(f("angle"))
                    val at = v("center")
                    val cx = ir.add(b(NodeBuiltin.CX), ir.mul(at.x, unit)); val cy = ir.add(b(NodeBuiltin.CY), ir.mul(at.y, unit))
                    val rx = ir.sub(px, cx); val ry = ir.sub(py, cy)
                    var total = c(0f)
                    val taps = (0 until n).map { i ->
                        val t = i / (n - 1f)
                        val s = ir.mul(len, c(if (trail) t else t - 0.5f))
                        val (x, y) = when (type) {
                            1 -> { val k = ir.sub(c(1f), s); ir.add(cx, ir.mul(rx, k)) to ir.add(cy, ir.mul(ry, k)) }
                            2 -> { val (qx, qy) = rot(rx, ry, ir.mul(s, c(-2f))); ir.add(cx, qx) to ir.add(cy, qy) }
                            else -> { val d = ir.mul(s, unit); ir.sub(px, ir.mul(ir.cos(a), d)) to ir.sub(py, ir.mul(ir.sin(a), d)) }
                        }
                        val w = ir.sub(c(1f), ir.mul(f("fade"), c(if (trail) t else kotlin.math.abs(t - 0.5f) * 2f)))
                        total = ir.add(total, w)
                        times4(at(im, x, y), w)
                    }
                    straight(times4(sum(taps), ir.div(c(1f), ir.max(total, c(1e-4f)))))
                }
            },
            NodeDef(
                "lens", "Lens distortion", NodeCat.FILTER,
                "Fisheye bulge (+) or pinch (−) with color fringes. Vector: where each pixel reads from, to bend a texture the same way.",
                listOf(iIn(), fIn("distort", "Distortion", 0.3f, -2f, 4f), fIn("fringe", "Fringe", 0.04f, -0.5f, 0.5f, 0.002f), fIn("zoom", "Zoom", 1f, 0.1f, 5f), vIn("center", "Center")),
                listOf(cOut("color", "Color"), vOut("vector", "Vector")),
            ) {
                val at = v("center")
                val cx = ir.add(b(NodeBuiltin.CX), ir.mul(at.x, unit)); val cy = ir.add(b(NodeBuiltin.CY), ir.mul(at.y, unit))
                val rx = ir.sub(px, cx); val ry = ir.sub(py, cy)
                val u = ir.div(rx, unit); val w = ir.div(ry, unit)
                val r2 = ir.add(ir.mul(u, u), ir.mul(w, w))
                fun scale(extra: Int) = ir.div(ir.add(c(1f), ir.mul(ir.add(f("distort"), extra), r2)), ir.max(f("zoom"), c(0.1f)))
                out("vector") { val k = scale(c(0f)); ir.vec(ir.add(at.x, ir.mul(u, k)), ir.add(at.y, ir.mul(w, k))) }
                out("color") {
                    val im = img("image"); val fr = f("fringe")
                    fun tap(extra: Int): V { val k = scale(extra); return at(im, ir.add(cx, ir.mul(rx, k)), ir.add(cy, ir.mul(ry, k))) }
                    val red = tap(fr); val green = tap(c(0f)); val blue = tap(ir.neg(fr))
                    straight(V(red.x, green.y, blue.z, ir.max(green.w, ir.max(red.w, blue.w))))
                }
            },
            NodeDef(
                "relief", "Relief light", NodeCat.FILTER,
                "Lights a surface whose height is the brightness of Height (any noise or picture): embossed, glossy, wet. Normal: which way the surface faces; Light: the lighting alone.",
                listOf(
                    iIn("height", "Height"), colorIn, fIn("strength", "Strength", 2f, -20f, 20f, 0.05f), fIn("detail", "Detail", 0.008f, 0.002f, 0.2f, 0.001f),
                    fIn("angle", "Light angle", 225f, -360f, 360f, 1f), fIn("height_of", "Light height", 45f, 1f, 90f, 1f), fIn("ambient", "Ambient", 0.35f, 0f, 1f),
                    fIn("shine", "Shine", 0.4f, 0f, 2f), cIn("light", "Light color", 0xFFFFFFFF),
                ),
                listOf(cOut("color", "Color"), vOut("normal", "Normal"), fOut("lit", "Light")),
            ) {
                val im by lazy { img("height") }
                val normal by lazy {
                    val d = ir.max(ir.mul(f("detail"), unit), c(1f))
                    fun h(dx: Int, dy: Int): Int { val s = at(im, ir.add(px, dx), ir.add(py, dy), 1); return luma(s) }
                    val none = c(0f)
                    val gx = ir.mul(ir.sub(h(d, none), h(ir.neg(d), none)), f("strength")); val gy = ir.mul(ir.sub(h(none, d), h(none, ir.neg(d))), f("strength"))
                    val l = ir.sqrt(ir.add(ir.add(ir.mul(gx, gx), ir.mul(gy, gy)), c(1f)))
                    ir.vec(ir.div(ir.neg(gx), l), ir.div(ir.neg(gy), l), ir.div(c(1f), l))
                }
                val dir by lazy {
                    val a = deg(f("angle")); val e = deg(f("height_of"))
                    val flat = ir.cos(e)
                    ir.vec(ir.mul(ir.cos(a), flat), ir.mul(ir.sin(a), flat), ir.sin(e))
                }
                val diffuse by lazy { ir.max(dot(normal, dir), c(0f)) }
                val spec by lazy {
                    // the half way between the light and the eye (straight ahead)
                    val hz = ir.add(dir.z, c(1f))
                    val l = ir.sqrt(ir.add(ir.add(ir.mul(dir.x, dir.x), ir.mul(dir.y, dir.y)), ir.mul(hz, hz)))
                    val s = ir.max(dot(normal, ir.vec(ir.div(dir.x, l), ir.div(dir.y, l), ir.div(hz, l))), c(0f))
                    ir.mul(ir.pow(s, c(30f)), f("shine"))
                }
                val lit by lazy {
                    val amb = f("ambient")
                    // flat ground keeps its own brightness
                    ir.add(amb, ir.mul(ir.sub(c(1f), amb), ir.div(diffuse, ir.max(dir.z, c(0.1f)))))
                }
                outF("lit") { ir.clamp01(ir.add(ir.mul(lit, c(0.5f)), spec)) }
                out("normal") { normal }
                out("color") {
                    val col = col("color"); val lc = col("light")
                    fun ch(v: Int, k: Int) = ir.clamp01(ir.add(ir.mul(v, ir.mul(lit, k)), ir.mul(spec, k)))
                    V(ch(col.x, lc.x), ch(col.y, lc.y), ch(col.z, lc.z), col.w)
                }
            },
            NodeDef(
                "smooth_paint", "Median / Kuwahara", NodeCat.FILTER,
                "Smooths away noise but keeps edges: Median removes specks; Kuwahara makes flat brush strokes, a painted look. Radius: 1 = the element's size.",
                listOf(iIn(), fIn("radius", "Radius", 0.02f, 0f, 0.2f, 0.001f, uniform = true), fIn("fac", "Factor", 1f, 0f, 1f)),
                listOf(cOut("color", "Color")),
                listOf(choice("type", "Type", 1, "Median", "Kuwahara")),
            ) {
                out("color") {
                    val im = img("image")
                    val r = ir.max(ir.mul(uni("radius"), unit), c(1f))
                    fun tap(x: Float, y: Float) = at(im, ir.add(px, ir.mul(r, c(x))), ir.add(py, ir.mul(r, c(y))), 1)
                    val center = tap(0f, 0f)
                    val res = if (prop("type") == 0) {
                        val t = (0 until 9).map { tap((it % 3 - 1).toFloat(), (it / 3 - 1).toFloat()) }
                        fun median(sel: (V) -> Int): Int {
                            val v = t.map(sel).toMutableList()
                            fun sort(a: Int, b: Int) { val lo = ir.min(v[a], v[b]); v[b] = ir.max(v[a], v[b]); v[a] = lo }
                            // the 19 exchanges that leave the median of nine in the middle
                            for ((a, b) in listOf(1 to 2, 4 to 5, 7 to 8, 0 to 1, 3 to 4, 6 to 7, 1 to 2, 4 to 5, 7 to 8, 0 to 3, 5 to 8, 4 to 7, 3 to 6, 1 to 4, 2 to 5, 4 to 7, 4 to 2, 6 to 4, 4 to 2)) sort(a, b)
                            return v[4]
                        }
                        V(median { it.x }, median { it.y }, median { it.z }, median { it.w })
                    } else {
                        // four overlapping squares around the pixel: the calmest one's mean
                        val grid = Array(5) { y -> Array(5) { x -> if (x == 2 && y == 2) center else tap((x - 2) * 0.6f, (y - 2) * 0.6f) } }
                        var best: V? = null; var least = c(0f)
                        for ((ox, oy) in listOf(0 to 0, 2 to 0, 0 to 2, 2 to 2)) {
                            val q = (0 until 9).map { grid[oy + it / 3][ox + it % 3] }
                            val mean = times4(sum(q), c(1f / 9f))
                            val ml = luma(mean)
                            var spread = c(0f)
                            for (s in q) { val d = ir.sub(luma(s), ml); spread = ir.add(spread, ir.mul(d, d)) }
                            val b = best
                            if (b == null) { best = mean; least = spread } else {
                                val calmer = ir.lt(spread, least)
                                best = V(ir.sel(calmer, mean.x, b.x), ir.sel(calmer, mean.y, b.y), ir.sel(calmer, mean.z, b.z), ir.sel(calmer, mean.w, b.w))
                                least = ir.min(spread, least)
                            }
                        }
                        best!!
                    }
                    straight(lerpC(center, res, ir.clamp01(f("fac"))))
                }
            },
        )
    }

    const val RGB_CURVES = "rgb_curves"
}
