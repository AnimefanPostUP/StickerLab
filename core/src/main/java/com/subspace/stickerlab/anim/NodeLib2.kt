package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.NodeGraph

/*
 * Color, converter, vector, filter, output and layout nodes of the Node effect (see NodeLib.kt).
 * Formulas follow Blender's nodes unless the comment says otherwise.
 */
object NodeLib2 {
    private const val TAU = 6.2831855f
    private const val PI = 3.1415927f

    val BLENDS = listOf(
        "Mix", "Darken", "Multiply", "Color burn", "Lighten", "Screen", "Color dodge", "Add", "Overlay", "Soft light",
        "Linear light", "Difference", "Exclusion", "Subtract", "Divide", "Hue", "Saturation", "Color", "Value",
    )

    val MATH = listOf(
        "Add", "Subtract", "Multiply", "Divide", "Multiply add", "Power", "Logarithm", "Square root", "Inverse square root",
        "Absolute", "Exponent", "Minimum", "Maximum", "Less than", "Greater than", "Sign", "Compare", "Smooth minimum",
        "Smooth maximum", "Round", "Floor", "Ceil", "Truncate", "Fraction", "Truncated modulo", "Floored modulo", "Wrap",
        "Snap", "Ping-pong", "Sine", "Cosine", "Tangent", "Arcsine", "Arccosine", "Arctangent", "Arctan2", "Sinh", "Cosh",
        "Tanh", "To radians", "To degrees",
    )

    /** Math operations that read only A / also C (the rest read A and B). */
    val MATH_UNARY = setOf(7, 8, 9, 10, 15, 19, 20, 21, 22, 23, 29, 30, 31, 32, 33, 34, 36, 37, 38, 39, 40)
    val MATH_C = setOf(4, 16, 17, 18, 26)

    val VMATH = listOf(
        "Add", "Subtract", "Multiply", "Divide", "Multiply add", "Cross product", "Project", "Reflect", "Dot product",
        "Distance", "Length", "Scale", "Normalize", "Absolute", "Minimum", "Maximum", "Floor", "Ceil", "Fraction",
        "Modulo", "Wrap", "Snap", "Sine", "Cosine", "Tangent",
        // added later (keep the order: stored by index)
        "Rotate", "Mapping", "Refract", "Faceforward",
    )
    val VMATH_UNARY = setOf(10, 12, 13, 16, 17, 18, 22, 23, 24)

    /** Blender's smooth minimum. */
    private fun NB.smin(a: Int, b: Int, k: Int): Int {
        val h = ir.div(ir.max(ir.sub(k, ir.abs(ir.sub(a, b))), c(0f)), k)
        return ir.sub(ir.min(a, b), ir.div(ir.mul(ir.mul(ir.mul(h, h), h), k), c(6f)))
    }

    fun NB.math(which: Int, a: Int, b: Int, cc: Int): Int = with(ir) {
        when (which) {
            0 -> add(a, b)
            1 -> sub(a, b)
            2 -> mul(a, b)
            3 -> div(a, b)
            4 -> add(mul(a, b), cc)
            5 -> pow(a, b)
            6 -> sel(mul(gt(a, c(0f)), gt(b, c(0f))), div(op(Op.LOG, a), op(Op.LOG, b)), c(0f))
            7 -> sqrt(a)
            8 -> sel(gt(a, c(0f)), div(c(1f), sqrt(a)), c(0f))
            9 -> abs(a)
            10 -> op(Op.EXP, a)
            11 -> min(a, b)
            12 -> max(a, b)
            13 -> lt(a, b)
            14 -> gt(a, b)
            15 -> op(Op.SIGN, a)
            16 -> op(Op.LT, op(Op.ABS, sub(a, b)), add(max(cc, c(1e-5f)), c(1e-9f)))
            17 -> sel(gt(abs(cc), c(0f)), smin(a, b, cc), min(a, b))
            18 -> sel(gt(abs(cc), c(0f)), neg(smin(neg(a), neg(b), cc)), max(a, b))
            19 -> floor(add(a, c(0.5f)))
            20 -> floor(a)
            21 -> op(Op.CEIL, a)
            22 -> op(Op.TRUNC, a)
            23 -> fract(a)
            24 -> op(Op.FMOD, a, b)
            25 -> mod(a, b)
            26 -> { val r = sub(b, cc); sel(gt(abs(r), c(0f)), sub(a, mul(r, floor(div(sub(a, cc), r)))), cc) }
            27 -> mul(floor(div(a, b)), b)
            28 -> { val b2 = mul(b, c(2f)); sel(gt(abs(b), c(0f)), abs(sub(mul(fract(div(sub(a, b), b2)), b2), b)), c(0f)) }
            29 -> sin(a)
            30 -> cos(a)
            31 -> op(Op.TAN, a)
            32 -> op(Op.ASIN, a)
            33 -> op(Op.ACOS, a)
            34 -> op(Op.ATAN, a)
            35 -> op(Op.ATAN2, a, b)
            36, 37, 38 -> {
                val x = clamp(a, c(-20f), c(20f))
                val ep = op(Op.EXP, x); val en = op(Op.EXP, neg(x))
                when (which) { 36 -> mul(sub(ep, en), c(0.5f)); 37 -> mul(add(ep, en), c(0.5f)); else -> div(sub(ep, en), add(ep, en)) }
            }
            39 -> mul(a, c(PI / 180f))
            40 -> mul(a, c(180f / PI))
            else -> a
        }
    }

    /** One channel of blend mode [mode] (rgb only; the HSV modes are done on the whole color). */
    private fun NB.blendCh(mode: Int, a: Int, b: Int, f: Int): Int = with(ir) {
        val one = c(1f)
        when (mode) {
            1 -> mix(a, min(a, b), f)
            2 -> mix(a, mul(a, b), f)
            3 -> mix(a, sel(gt(b, c(0f)), clamp01(sub(one, div(sub(one, a), b))), c(0f)), f)
            4 -> mix(a, max(a, b), f)
            5 -> mix(a, sub(one, mul(sub(one, a), sub(one, b))), f)
            6 -> mix(a, sel(lt(b, one), clamp01(div(a, sub(one, b))), one), f)
            7 -> add(a, mul(f, b))
            8 -> mix(a, sel(lt(a, c(0.5f)), mul(mul(c(2f), a), b), sub(one, mul(mul(c(2f), sub(one, a)), sub(one, b)))), f)
            9 -> { val scr = sub(one, mul(sub(one, b), sub(one, a))); add(mul(sub(one, f), a), mul(f, add(mul(mul(sub(one, a), b), a), mul(a, scr)))) }
            10 -> add(a, mul(f, sub(mul(c(2f), b), one)))
            11 -> mix(a, abs(sub(a, b)), f)
            12 -> mix(a, sub(add(a, b), mul(mul(c(2f), a), b)), f)
            13 -> sub(a, mul(f, b))
            14 -> mix(a, div(a, b), f)
            else -> mix(a, b, f)
        }
    }

    private fun NB.blend(mode: Int, a: V, b: V, fac: Int, useAlpha: Boolean, clampOut: Boolean): V {
        val f = if (useAlpha) ir.mul(ir.clamp01(fac), b.w) else ir.clamp01(fac)
        val rgb: V = if (mode in 15..18) {
            val ha = rgb2hsv(a); val hb = rgb2hsv(b)
            val m = when (mode) {
                15 -> hsv2rgb(ir.sel(ir.gt(hb.y, c(0f)), hb.x, ha.x), ha.y, ha.z, a.w)
                16 -> hsv2rgb(ha.x, ir.sel(ir.gt(ha.y, c(0f)), hb.y, ha.y), ha.z, a.w)
                17 -> hsv2rgb(hb.x, hb.y, ha.z, a.w)
                else -> hsv2rgb(ha.x, ha.y, hb.z, a.w)
            }
            V(ir.mix(a.x, m.x, f), ir.mix(a.y, m.y, f), ir.mix(a.z, m.z, f), a.w)
        } else V(blendCh(mode, a.x, b.x, f), blendCh(mode, a.y, b.y, f), blendCh(mode, a.z, b.z, f), a.w)
        val al = if (mode == 0) ir.mix(a.w, b.w, ir.clamp01(fac)) else a.w
        return if (clampOut) V(ir.clamp01(rgb.x), ir.clamp01(rgb.y), ir.clamp01(rgb.z), al) else V(rgb.x, rgb.y, rgb.z, al)
    }

    /** [ang]: degrees (Rotate: about [b]; Mapping: [a] scaled by [s], turned, moved by [b]). */
    fun NB.vmath(which: Int, a: V, b: V, cv: V, s: Int, ang: Int): Pair<V, Int> = with(ir) {
        val zero = c(0f)
        fun vv(v: V) = v to len(v)
        when (which) {
            0 -> vv(vadd(a, b))
            1 -> vv(vsub(a, b))
            2 -> vv(vmul(a, b))
            3 -> vv(vzip(a, b) { x, y -> div(x, y) })
            4 -> vv(vadd(vmul(a, b), cv))
            5 -> vv(vec(sub(mul(a.y, b.z), mul(a.z, b.y)), sub(mul(a.z, b.x), mul(a.x, b.z)), sub(mul(a.x, b.y), mul(a.y, b.x))))
            6 -> vv(vscale(b, div(dot(a, b), dot(b, b))))
            7 -> { val l = len(b); val n = vmap(b) { div(it, l) }; vv(vsub(a, vscale(n, mul(c(2f), dot(n, a))))) }
            8 -> { val d = dot(a, b); V.all(d) to d }
            9 -> { val d = len(vsub(a, b)); V.all(d) to d }
            10 -> { val d = len(a); V.all(d) to d }
            11 -> vv(vscale(a, s))
            12 -> { val l = len(a); vv(vmap(a) { div(it, l) }) }
            13 -> vv(vmap(a) { abs(it) })
            14 -> vv(vzip(a, b) { x, y -> min(x, y) })
            15 -> vv(vzip(a, b) { x, y -> max(x, y) })
            16 -> vv(vmap(a) { floor(it) })
            17 -> vv(vmap(a) { op(Op.CEIL, it) })
            18 -> vv(vmap(a) { fract(it) })
            19 -> vv(vzip(a, b) { x, y -> op(Op.FMOD, x, y) })
            20 -> vv(V(math(26, a.x, b.x, cv.x), math(26, a.y, b.y, cv.y), math(26, a.z, b.z, cv.z), a.w))
            21 -> vv(vzip(a, b) { x, y -> mul(floor(div(x, y)), y) })
            22 -> vv(vmap(a) { sin(it) })
            23 -> vv(vmap(a) { cos(it) })
            24 -> vv(vmap(a) { op(Op.TAN, it) })
            25 -> { val (x, y) = rot(sub(a.x, b.x), sub(a.y, b.y), deg(ang)); vv(V(add(x, b.x), add(y, b.y), a.z, a.w)) }
            26 -> { val (x, y) = rot(mul(a.x, s), mul(a.y, s), deg(ang)); vv(V(add(x, b.x), add(y, b.y), add(mul(a.z, s), b.z), a.w)) }
            27 -> {
                // a through a surface with normal b, the index of refraction ratio s (Snell); total reflection: 0
                val nl = len(b); val n = vmap(b) { div(it, nl) }
                val al = len(a); val i = vmap(a) { div(it, al) }
                val d = dot(n, i)
                val k = sub(c(1f), mul(mul(s, s), sub(c(1f), mul(d, d))))
                val t = vsub(vscale(i, s), vscale(n, add(mul(s, d), sqrt(max(k, zero)))))
                val ok = gt(k, zero)
                vv(vmap(t) { sel(ok, it, zero) })
            }
            28 -> { val keep = lt(dot(cv, b), zero); vv(vzip(a, vscale(a, c(-1f))) { x, y -> sel(keep, x, y) }) }
            else -> V.all(zero) to zero
        }.let { (v, l) -> V(v.x, v.y, v.z, c(1f)) to l }
    }

    /** Operations done value by value: W as X, Y and Z. */
    private val VMATH_EACH = setOf(0, 1, 2, 3, 4, 11, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24)

    /**
     * [vmath] with vectors of 4 values ([a4], [b4], [c4]: which have a W). Value by value, dot,
     * distance, length and normalize count W too when every vector they read has one; else, and for
     * what only makes sense in space (cross, rotate …), W stays as it came in.
     */
    fun NB.vmath4(which: Int, a: V, b: V, cv: V, s: Int, ang: Int, a4: Boolean, b4: Boolean, c4: Boolean): Pair<V, Int> {
        val reads = MathStack.extra(MathStack.VTYPE, which)
        val rb = "b" in reads; val rc = "c" in reads
        val plain = vmath(which, a, b, cv, s, ang)
        if (!a4 && !(rb && b4) && !(rc && c4)) return plain
        fun len4(v: V) = ir.sqrt(ir.add(dot(v, v), ir.mul(v.w, v.w)))
        fun same(d: Int) = V.all(d) to d
        val all = a4 && (!rb || b4) && (!rc || c4)
        if (all) when (which) {
            8 -> return same(ir.add(dot(a, b), ir.mul(a.w, b.w)))
            9 -> return same(len4(vsub(a, b).let { V(it.x, it.y, it.z, ir.sub(a.w, b.w)) }))
            10 -> return same(len4(a))
            12 -> { val l = len4(a); return V(ir.div(a.x, l), ir.div(a.y, l), ir.div(a.z, l), ir.div(a.w, l)).let { it to len4(it) } }
            in VMATH_EACH -> return V(plain.first.x, plain.first.y, plain.first.z, vmath(which, V.all(a.w), V.all(b.w), V.all(cv.w), s, ang).first.x).let { it to len4(it) }
        }
        val w = if (a4) a.w else if (rb && b4) b.w else cv.w
        return plain.first.let { V(it.x, it.y, it.z, w) } to plain.second
    }

    /** Taps (offsets in layer px, weight) of the 3 × 3 filters. */
    private val KERNELS = listOf(
        floatArrayOf(), // sobel: special
        floatArrayOf(-1f, -1f, -1f, -1f, 8f, -1f, -1f, -1f, -1f), // laplace
        floatArrayOf(-1f, -1f, -1f, -1f, 9f, -1f, -1f, -1f, -1f), // sharpen
        floatArrayOf(2f, 1f, 0f, 1f, 1f, -1f, 0f, -1f, -2f), // emboss
        floatArrayOf(1f / 16, 2f / 16, 1f / 16, 2f / 16, 4f / 16, 2f / 16, 1f / 16, 2f / 16, 1f / 16), // soften
    )

    val defs: List<NodeDef> = with(NodeDsl) {
        listOf(
            // ---- color ----------------------------------------------------------------------------
            NodeDef(
                "mix_color", "Mix color", NodeCat.COLOR, "Blends B onto A with a blend mode, by Factor (Alpha: B's alpha too).",
                listOf(fIn("fac", "Factor", 0.5f, 0f, 1f), cIn("a", "A", 0xFF808080, Implicit.ELEMENT_COLOR), cIn("b", "B", 0xFFFF5C8A)),
                listOf(cOut("color", "Result")),
                listOf(choice("blend", "Blend", 0, *BLENDS.toTypedArray()), toggle("alpha", "Alpha", true), toggle("clamp", "Clamp", true)),
            ) {
                out("color") { blend(prop("blend"), col("a"), col("b"), f("fac"), prop("alpha") == 1, prop("clamp") == 1) }
            },
            NodeDef(
                "alpha_over", "Alpha over", NodeCat.COLOR, "The foreground over the background, by its alpha (Factor scales it).",
                listOf(fIn("fac", "Factor", 1f, 0f, 1f), cIn("bg", "Background", 0xFF202020, Implicit.ELEMENT_COLOR), cIn("fg", "Foreground", 0xFFFFFFFF)),
                listOf(cOut("color", "Color")),
            ) {
                out("color") {
                    val bg = col("bg"); val fg = col("fg")
                    val fa = ir.mul(fg.w, ir.clamp01(f("fac")))
                    val ba = ir.mul(bg.w, ir.sub(c(1f), fa))
                    val oa = ir.add(fa, ba)
                    fun ch(x: Int, y: Int) = ir.div(ir.add(ir.mul(x, fa), ir.mul(y, ba)), oa)
                    V(ch(fg.x, bg.x), ch(fg.y, bg.y), ch(fg.z, bg.z), oa)
                }
            },
            NodeDef(
                "set_alpha", "Set alpha", NodeCat.COLOR, "The color with this alpha (Multiply: its own alpha times this one).",
                listOf(cIn("color", "Color", 0xFFFFFFFF, Implicit.ELEMENT_COLOR), fIn("alpha", "Alpha", 1f, 0f, 1f)),
                listOf(cOut("color", "Color")),
                listOf(choice("mode", "Mode", 0, "Replace", "Multiply")),
            ) {
                out("color") { val cc = col("color"); V(cc.x, cc.y, cc.z, if (prop("mode") == 1) ir.mul(cc.w, f("alpha")) else f("alpha")) }
            },
            NodeDef(
                com.subspace.stickerlab.data.Masks.NODE, "Mask", NodeCat.COLOR,
                "Shows the color only where the mask is: by the mask's shape (alpha), brightness or one of its channels. Keep: inside it or outside. Cut at a level: a clear edge there, Softness wide.",
                listOf(cIn("color", "Color", 0xFFFFFFFF, Implicit.ELEMENT_COLOR), cIn("mask", "Mask", 0xFFFFFFFF), fIn("amount", "Strength", 1f, 0f, 1f), fIn("level", "Level", 0.5f, 0f, 1f), fIn("soft", "Softness", 0.05f, 0f, 1f), cIn("under", "Under", 0x00000000),
                    fIn("size", "Size", 0.9f, 0.05f, 2f), fIn("turn", "Turn", 0f, -180f, 180f)),
                listOf(cOut("color", "Color"), fOut("value", "Mask")),
                listOf(Prop("by", "Use its", 0, com.subspace.stickerlab.data.Masks.BY), choice("keep", "Keep", 0, "Inside", "Outside"), toggle("hard", "Cut at a level", false), toggle("over", "Fade from Under", false),
                    choice("from", "Mask from", 0, "Input", "Particle shape", "Trail"), count("shape", "Shape", 6, 0, 9999), count("trail", "Trail", 0, 0, 9999)),
                shown = { p -> setOf("color", "amount") + (if (p("from") == 0) setOf("mask") else setOf("size", "turn")) + (if (p("hard") == 1) setOf("level", "soft") else emptySet()) + if (p("over") == 1) setOf("under") else emptySet() },
            ) {
                val value by lazy {
                    // the mask: what is linked, or a particle shape / trail texture in the middle of the element
                    val from = prop("from")
                    val k = if (from == 0) col("mask") else {
                        val trail = from == 2
                        val im = ir.image(ImgSrc.Picture(if (trail) NodeData.TRAIL_PIC + prop("trail") else NodeData.SHAPE_PIC + prop("shape")))
                        val o = obj()
                        val t = ir.mul(f("turn"), c(0.017453292f))
                        val cs = ir.cos(t); val sn = ir.sin(t)
                        val x = ir.add(ir.mul(o.x, cs), ir.mul(o.y, sn))
                        val y = ir.sub(ir.mul(o.y, cs), ir.mul(o.x, sn))
                        val w = ir.max(f("size"), c(0.01f))
                        val h = if (trail) ir.mul(w, c(0.25f)) else w
                        val (ix, iy) = uvToImg(im, ir.add(ir.div(x, w), c(0.5f)), ir.add(ir.div(y, h), c(0.5f)))
                        sample(im, ix, iy)
                    }
                    val a = ir.clamp01(k.w)
                    var x = when (prop("by")) { 0 -> a; 1 -> ir.mul(ir.lum(k), a); 2 -> ir.mul(k.x, a); 3 -> ir.mul(k.y, a); else -> ir.mul(k.z, a) }
                    if (prop("hard") == 1) x = ir.add(ir.div(ir.sub(x, f("level")), ir.max(f("soft"), c(0.01f))), c(0.5f))
                    x = ir.clamp01(x)
                    if (prop("keep") == 1) x = ir.sub(c(1f), x)
                    ir.mix(c(1f), x, ir.clamp01(f("amount")))
                }
                out("color") {
                    val cc = col("color")
                    if (prop("over") != 1) V(cc.x, cc.y, cc.z, ir.mul(cc.w, value))
                    else {
                        // from Under to the color by the mask, alpha and all
                        val u = col("under")
                        val al = ir.mix(u.w, cc.w, value)
                        fun ch(a: Int, b: Int) = ir.div(ir.mix(ir.mul(a, u.w), ir.mul(b, cc.w), value), ir.max(al, c(0.0001f)))
                        V(ch(u.x, cc.x), ch(u.y, cc.y), ch(u.z, cc.z), al)
                    }
                }
                outF("value") { value }
            },
            NodeDef(
                "hsv", "Hue / saturation / value", NodeCat.COLOR, "Turns the hue (0.5 = as is), scales saturation and value.",
                listOf(fIn("hue", "Hue", 0.5f, 0f, 1f), fIn("sat", "Saturation", 1f, 0f, 2f), fIn("val", "Value", 1f, 0f, 2f), fIn("fac", "Factor", 1f, 0f, 1f), cIn("color", "Color", implicit = Implicit.ELEMENT_COLOR)),
                listOf(cOut("color", "Color")),
            ) {
                out("color") {
                    val cc = col("color"); val h = rgb2hsv(cc)
                    val o = hsv2rgb(ir.fract(ir.add(ir.add(h.x, f("hue")), c(0.5f))), ir.clamp01(ir.mul(h.y, f("sat"))), ir.mul(h.z, f("val")), cc.w)
                    val fac = f("fac")
                    V(ir.mix(cc.x, o.x, fac), ir.mix(cc.y, o.y, fac), ir.mix(cc.z, o.z, fac), cc.w)
                }
            },
            NodeDef(
                "bright_contrast", "Bright / contrast", NodeCat.COLOR, "Brighter or darker, more or less contrast.",
                listOf(cIn("color", "Color", implicit = Implicit.ELEMENT_COLOR), fIn("bright", "Bright", 0f, -1f, 1f), fIn("contrast", "Contrast", 0f, -1f, 1f)),
                listOf(cOut("color", "Color")),
            ) {
                out("color") {
                    val cc = col("color"); val ct = f("contrast")
                    val a = ir.add(c(1f), ct); val bb = ir.sub(f("bright"), ir.mul(ct, c(0.5f)))
                    ir.vmap(cc) { ir.max(ir.add(ir.mul(a, it), bb), c(0f)) }.let { V(it.x, it.y, it.z, cc.w) }
                }
            },
            NodeDef(
                "gamma", "Gamma", NodeCat.COLOR, "Brightens (below 1) or darkens (above 1) the middle tones.",
                listOf(cIn("color", "Color", implicit = Implicit.ELEMENT_COLOR), fIn("gamma", "Gamma", 1f, 0.001f, 10f)),
                listOf(cOut("color", "Color")),
            ) {
                out("color") { val cc = col("color"); val g = f("gamma"); V(ir.pow(ir.max(cc.x, c(0f)), g), ir.pow(ir.max(cc.y, c(0f)), g), ir.pow(ir.max(cc.z, c(0f)), g), cc.w) }
            },
            NodeDef(
                "invert", "Invert", NodeCat.COLOR, "The negative of the color.",
                listOf(fIn("fac", "Factor", 1f, 0f, 1f), cIn("color", "Color", implicit = Implicit.ELEMENT_COLOR)),
                listOf(cOut("color", "Color")),
            ) {
                out("color") { val cc = col("color"); val fac = f("fac"); V(ir.mix(cc.x, ir.sub(c(1f), cc.x), fac), ir.mix(cc.y, ir.sub(c(1f), cc.y), fac), ir.mix(cc.z, ir.sub(c(1f), cc.z), fac), cc.w) }
            },
            NodeDef(
                "rgb_to_bw", "RGB to BW", NodeCat.COLOR, "How bright the color is.",
                listOf(cIn("color", "Color", implicit = Implicit.ELEMENT_COLOR)), listOf(fOut("value", "Value")),
            ) {
                outF("value") { ir.lum(col("color")) }
            },
            NodeDef(
                "posterize", "Posterize", NodeCat.COLOR, "Few levels per channel.",
                listOf(cIn("color", "Color", implicit = Implicit.ELEMENT_COLOR), fIn("steps", "Steps", 8f, 2f, 1024f, 1f)),
                listOf(cOut("color", "Color")),
            ) {
                out("color") {
                    val cc = col("color"); val s = ir.max(ir.floor(f("steps")), c(2f))
                    V(ir.div(ir.floor(ir.mul(cc.x, s)), s), ir.div(ir.floor(ir.mul(cc.y, s)), s), ir.div(ir.floor(ir.mul(cc.z, s)), s), cc.w)
                }
            },
            NodeDef(
                NodeLib.COLOR_RAMP, "Color ramp", NodeCat.COLOR, "The color at Factor along a gradient of stops (tap the bar to edit).",
                listOf(fIn("fac", "Factor", 0.5f, 0f, 1f)) +
                    (0 until 8).map { fIn("s$it", "Stop ${it + 1}", if (it == 0) 0f else 1f, 0f, 1f, hidden = true) } +
                    (0 until 8).map { cIn("c$it", "Color ${it + 1}", if (it == 0) 0xFF000000 else 0xFFFFFFFF, hidden = true) },
                listOf(cOut("color", "Color"), fOut("alpha", "Alpha")),
                listOf(choice("interp", "Interpolation", 0, "Linear", "Constant", "Ease"), count("n", "Stops", 2, 2, 8)),
            ) {
                val x = f("fac")
                val n = prop("n").coerceIn(2, 8)
                // the stops are kept by index (the gradient editor's order): sorted by position here
                // (a sorting network; with fixed stops it runs once a frame in the uniform pass)
                val st = (0 until n).map { f("s$it") to col("c$it") }.toMutableList()
                fun vsel(k: Int, a: V, b: V) = V(ir.sel(k, a.x, b.x), ir.sel(k, a.y, b.y), ir.sel(k, a.z, b.z), ir.sel(k, a.w, b.w))
                for (i in 0 until n) for (j in 0 until n - 1 - i) {
                    val (sa, ca) = st[j]; val (sb, cb) = st[j + 1]
                    val sw = ir.lt(sb, sa)
                    st[j] = ir.sel(sw, sb, sa) to vsel(sw, cb, ca)
                    st[j + 1] = ir.sel(sw, sa, sb) to vsel(sw, ca, cb)
                }
                var cc = st[0].second
                for (i in 1 until n) {
                    val s0 = st[i - 1].first; val s1 = st[i].first
                    val t = when (prop("interp")) {
                        1 -> ir.sel(ir.lt(x, s1), c(0f), c(1f))
                        2 -> ir.smooth(s0, s1, x)
                        else -> ir.clamp01(ir.div(ir.sub(x, s0), ir.sub(s1, s0)))
                    }
                    // a stop on top of the last one: a hard step there
                    val tt = ir.sel(ir.gt(ir.sub(s1, s0), c(0f)), t, ir.sel(ir.lt(x, s1), c(0f), c(1f)))
                    cc = lerpC(cc, st[i].second, tt)
                }
                out("color") { cc }
                outF("alpha") { cc.w }
            },

            // ---- converter ------------------------------------------------------------------------
            NodeDef(
                "math", "Math", NodeCat.CONVERTER, "A math operation on numbers.",
                listOf(fIn("a", "Value", 0.5f), fIn("b", "Value", 0.5f), fIn("c", "Value", 0f)),
                listOf(fOut("value", "Value")),
                listOf(choice("op", "Operation", 0, *MATH.toTypedArray()), toggle("clamp", "Clamp", false)),
                shown = { p -> val o = p("op"); when { o in MATH_UNARY -> setOf("a"); o in MATH_C -> setOf("a", "b", "c"); else -> setOf("a", "b") } },
            ) {
                outF("value") { math(prop("op"), f("a"), f("b"), f("c")).let { if (prop("clamp") == 1) ir.clamp01(it) else it } }
            },
            NodeDef(
                "vector_math", "Vector math", NodeCat.CONVERTER, "A math operation on vectors.",
                listOf(vIn("a", "Vector"), vIn("b", "Vector"), vIn("c", "Vector"), fIn("scale", "Scale", 1f), fIn("angle", "Angle °", 0f)),
                listOf(vOut("vector", "Vector"), fOut("value", "Value")),
                listOf(choice("op", "Operation", 0, *VMATH.toTypedArray())),
                shown = { p -> setOf("a") + MathStack.extra(MathStack.VTYPE, p("op")) },
            ) {
                val r by lazy { vmath4(prop("op"), v("a"), v("b"), v("c"), f("scale"), f("angle"), width("a") == 4, width("b") == 4, width("c") == 4) }
                out("vector") { r.first }
                outF("value") { r.second }
            },
            NodeDef(
                "map_range", "Map range", NodeCat.CONVERTER, "Maps a value from one range to another.",
                listOf(fIn("value", "Value", 1f), fIn("fmin", "From min", 0f), fIn("fmax", "From max", 1f), fIn("tmin", "To min", 0f), fIn("tmax", "To max", 1f), fIn("steps", "Steps", 4f, 0f, 1000f, 1f)),
                listOf(fOut("result", "Result")),
                listOf(choice("interp", "Interpolation", 0, "Linear", "Stepped", "Smooth step", "Smoother step"), toggle("clamp", "Clamp", true)),
                shown = { p -> if (p("interp") == 1) setOf("value", "fmin", "fmax", "tmin", "tmax", "steps") else setOf("value", "fmin", "fmax", "tmin", "tmax") },
            ) {
                outF("result") {
                    var t = ir.div(ir.sub(f("value"), f("fmin")), ir.sub(f("fmax"), f("fmin")))
                    when (prop("interp")) {
                        1 -> { val s = f("steps"); t = ir.sel(ir.gt(s, c(0f)), ir.div(ir.floor(ir.mul(t, ir.add(s, c(1f)))), s), t) }
                        2 -> { t = ir.clamp01(t); t = ir.mul(ir.mul(t, t), ir.sub(c(3f), ir.mul(c(2f), t))) }
                        3 -> { t = ir.clamp01(t); t = ir.mul(ir.mul(ir.mul(t, t), t), ir.add(ir.mul(t, ir.sub(ir.mul(t, c(6f)), c(15f))), c(10f))) }
                    }
                    val tmin = f("tmin"); val tmax = f("tmax")
                    val r = ir.add(tmin, ir.mul(t, ir.sub(tmax, tmin)))
                    if (prop("clamp") == 1) ir.clamp(r, ir.min(tmin, tmax), ir.max(tmin, tmax)) else r
                }
            },
            NodeDef(
                NodeRanges.TYPE, "Normalize", NodeCat.CONVERTER,
                "Makes any value fill 0 to 1 (or To min to To max): after every change its lowest and highest value over the whole loop are sampled and used as its range. " +
                    "Turn Sample off to keep the range as it is, or to set it yourself.",
                listOf(fIn("value", "Value", 0.5f), fIn(NodeRanges.LO, "Sampled min", 0f), fIn(NodeRanges.HI, "Sampled max", 1f), fIn("tmin", "To min", 0f), fIn("tmax", "To max", 1f)),
                listOf(fOut("result", "Result"), fOut("min", "Min"), fOut("max", "Max")),
                listOf(
                    toggle(NodeRanges.AUTO, "Sample", true), choice(NodeRanges.WHERE, "Over", 0, "Element", "Everywhere"),
                    choice(NodeRanges.AROUND, "Range", 0, "Min to max", "Around 0"), count(NodeRanges.TRIM, "Leave out extremes %", 0, 0, 20), toggle("clamp", "Clamp", true),
                ),
            ) {
                outF("result") { normalize(f("value"), f(NodeRanges.LO), f(NodeRanges.HI), f("tmin"), f("tmax"), prop("clamp") == 1) }
                outF("min") { f(NodeRanges.LO) }
                outF("max") { f(NodeRanges.HI) }
            },
            NodeDef(
                NodeRanges.VTYPE, "Normalize range (vector)", NodeCat.VECTOR,
                "Makes the x, y and z of any vector fill 0 to 1 (or To min to To max): after every change their lowest and highest values over the whole loop are sampled and used as the range. " +
                    "For a vector of length 1 use Vector math, Normalize.",
                listOf(vIn("vector", "Vector"), vIn(NodeRanges.LO, "Sampled min"), vIn(NodeRanges.HI, "Sampled max", 1f, 1f, 1f), fIn("tmin", "To min", 0f), fIn("tmax", "To max", 1f)),
                listOf(vOut("vector", "Vector"), vOut("min", "Min"), vOut("max", "Max")),
                listOf(
                    toggle(NodeRanges.AUTO, "Sample", true), choice(NodeRanges.WHERE, "Over", 0, "Element", "Everywhere"),
                    choice(NodeRanges.AROUND, "Range", 0, "Min to max", "Around 0"), choice(NodeRanges.SAME, "Axes", 0, "Each its own", "All the same"),
                    count(NodeRanges.TRIM, "Leave out extremes %", 0, 0, 20), toggle("clamp", "Clamp", true),
                ),
            ) {
                out("vector") {
                    val x = v("vector"); val lo = v(NodeRanges.LO); val hi = v(NodeRanges.HI)
                    fun n(a: Int, l: Int, h: Int) = normalize(a, l, h, f("tmin"), f("tmax"), prop("clamp") == 1)
                    ir.vec(n(x.x, lo.x, hi.x), n(x.y, lo.y, hi.y), n(x.z, lo.z, hi.z))
                }
                out("min") { v(NodeRanges.LO) }
                out("max") { v(NodeRanges.HI) }
            },
            NodeDef(
                "clamp", "Clamp", NodeCat.CONVERTER, "Keeps a value between Min and Max.",
                listOf(fIn("value", "Value", 1f), fIn("min", "Min", 0f), fIn("max", "Max", 1f)),
                listOf(fOut("result", "Result")),
                listOf(choice("type", "Type", 0, "Min max", "Range")),
            ) {
                outF("result") {
                    val lo = f("min"); val hi = f("max")
                    if (prop("type") == 1) ir.clamp(f("value"), ir.min(lo, hi), ir.max(lo, hi)) else ir.min(ir.max(f("value"), lo), hi)
                }
            },
            NodeDef(
                "mix_value", "Mix value", NodeCat.CONVERTER, "Between A and B by Factor.",
                listOf(fIn("fac", "Factor", 0.5f, 0f, 1f), fIn("a", "A", 0f), fIn("b", "B", 1f)),
                listOf(fOut("result", "Result")),
                listOf(toggle("clamp", "Clamp factor", true)),
            ) {
                outF("result") { ir.mix(f("a"), f("b"), if (prop("clamp") == 1) ir.clamp01(f("fac")) else f("fac")) }
            },
            NodeDef(
                "mix_vector", "Mix vector", NodeCat.CONVERTER, "Between vectors A and B by Factor.",
                listOf(fIn("fac", "Factor", 0.5f, 0f, 1f), vIn("a", "A"), vIn("b", "B")),
                listOf(vOut("result", "Result")),
            ) {
                out("result") { val fac = ir.clamp01(f("fac")); val a = v("a"); val bb = v("b"); 
                    val a4 = width("a") == 4; val b4 = width("b") == 4
                    V(ir.mix(a.x, bb.x, fac), ir.mix(a.y, bb.y, fac), ir.mix(a.z, bb.z, fac), if (a4 && b4) ir.mix(a.w, bb.w, fac) else if (a4) a.w else if (b4) bb.w else c(1f))
                }
            },
            NodeDef(
                "separate_color", "Separate color", NodeCat.CONVERTER, "A color's channels (RGB or HSV) and alpha.",
                listOf(cIn("color", "Color", implicit = Implicit.ELEMENT_COLOR)),
                listOf(fOut("r", "Red"), fOut("g", "Green"), fOut("b", "Blue"), fOut("a", "Alpha")),
                listOf(choice("mode", "Mode", 0, "RGB", "HSV")),
                outLabel = { k, p -> if (p("mode") == 1) mapOf("r" to "Hue", "g" to "Saturation", "b" to "Value")[k] else null },
            ) {
                val cc by lazy { col("color").let { if (prop("mode") == 1) rgb2hsv(it) else it } }
                outF("r") { cc.x }; outF("g") { cc.y }; outF("b") { cc.z }; outF("a") { cc.w }
            },
            NodeDef(
                "combine_color", "Combine color", NodeCat.CONVERTER, "A color from its channels (RGB or HSV) and alpha.",
                listOf(fIn("r", "Red", 0f, 0f, 1f), fIn("g", "Green", 0f, 0f, 1f), fIn("b", "Blue", 0f, 0f, 1f), fIn("a", "Alpha", 1f, 0f, 1f)),
                listOf(cOut("color", "Color")),
                listOf(choice("mode", "Mode", 0, "RGB", "HSV")),
            ) {
                out("color") { if (prop("mode") == 1) hsv2rgb(f("r"), f("g"), f("b"), f("a")) else rgba(f("r"), f("g"), f("b"), f("a")) }
            },
            NodeDef(
                "separate_xyz", "Separate XYZ", NodeCat.CONVERTER, "A vector's parts (W: of a vector with 4 values or a color, else 1).",
                listOf(vIn("vector", "Vector", w = 1f)), listOf(fOut("x", "X"), fOut("y", "Y"), fOut("z", "Z"), fOut("w", "W")),
            ) {
                outF("x") { v("vector").x }; outF("y") { v("vector").y }; outF("z") { v("vector").z }; outF("w") { v("vector").w }
            },
            NodeDef(
                "combine_xyz", "Combine XYZ", NodeCat.CONVERTER, "A vector from its parts.",
                listOf(fIn("x", "X"), fIn("y", "Y"), fIn("z", "Z"), fIn("w", "W", 1f)), listOf(vOut("vector", "Vector")),
                listOf(choice("size", "Values", 1, "Vec 2", "Vec 3", "Vec 4")),
                shown = { p -> setOf("x", "y", "z", "w").take(p("size") + 2).toSet() },
            ) {
                out("vector") { V(f("x"), f("y"), if (prop("size") > 0) f("z") else c(0f), if (prop("size") == 2) f("w") else c(1f)) }
            },

            // ---- vector ---------------------------------------------------------------------------
            NodeDef(
                "mapping", "Mapping", NodeCat.VECTOR, "Moves, turns (degrees) and scales a vector (Texture: the inverse, so the texture moves that way).",
                listOf(vIn("vector", "Vector", implicit = Implicit.OBJECT), vIn("loc", "Location"), fIn("rot", "Rotation", 0f, -360f, 360f, 1f), vIn("scale", "Scale", 1f, 1f, 1f)),
                listOf(vOut("vector", "Vector")),
                listOf(choice("type", "Type", 0, "Point", "Texture", "Vector")),
            ) {
                out("vector") {
                    val p = v("vector"); val l = v("loc"); val s = v("scale"); val r = deg(f("rot"))
                    when (prop("type")) {
                        1 -> { val (x, y) = rot(ir.sub(p.x, l.x), ir.sub(p.y, l.y), ir.neg(r)); ir.vec(ir.div(x, s.x), ir.div(y, s.y), ir.div(ir.sub(p.z, l.z), s.z)) }
                        2 -> { val (x, y) = rot(ir.mul(p.x, s.x), ir.mul(p.y, s.y), r); ir.vec(x, y, ir.mul(p.z, s.z)) }
                        else -> { val (x, y) = rot(ir.mul(p.x, s.x), ir.mul(p.y, s.y), r); ir.vec(ir.add(x, l.x), ir.add(y, l.y), ir.add(ir.mul(p.z, s.z), l.z)) }
                    }
                }
            },
            NodeDef(
                "vector_rotate", "Vector rotate", NodeCat.VECTOR, "Turns a vector about a center (degrees).",
                listOf(vIn("vector", "Vector", implicit = Implicit.OBJECT), vIn("center", "Center"), fIn("angle", "Angle", 45f, -3600f, 3600f, 1f)),
                listOf(vOut("vector", "Vector")),
                listOf(toggle("invert", "Invert", false)),
            ) {
                out("vector") {
                    val p = v("vector"); val ce = v("center")
                    val a = deg(f("angle")).let { if (prop("invert") == 1) ir.neg(it) else it }
                    val (x, y) = rot(ir.sub(p.x, ce.x), ir.sub(p.y, ce.y), a)
                    ir.vec(ir.add(x, ce.x), ir.add(y, ce.y), p.z)
                }
            },
            NodeDef(
                "polar", "Polar", NodeCat.VECTOR, "To polar: x = angle (0..1 around), y = distance from the center. From polar: back.",
                listOf(vIn("vector", "Vector", implicit = Implicit.OBJECT), vIn("center", "Center")),
                listOf(vOut("vector", "Vector")),
                listOf(choice("mode", "Mode", 0, "To polar", "From polar")),
            ) {
                out("vector") {
                    val p = v("vector"); val ce = v("center")
                    if (prop("mode") == 1) {
                        val a = ir.mul(p.x, c(TAU))
                        ir.vec(ir.add(ce.x, ir.mul(p.y, ir.cos(a))), ir.add(ce.y, ir.mul(p.y, ir.sin(a))), p.z)
                    } else {
                        val dx = ir.sub(p.x, ce.x); val dy = ir.sub(p.y, ce.y)
                        ir.vec(ir.fract(ir.div(ir.op(Op.ATAN2, dy, dx), c(TAU))), ir.len2(dx, dy), p.z)
                    }
                }
            },
            NodeDef(
                "kaleidoscope", "Kaleidoscope", NodeCat.VECTOR, "Folds the plane into mirrored slices around the center.",
                listOf(vIn("vector", "Vector", implicit = Implicit.OBJECT), vIn("center", "Center"), fIn("rot", "Rotation", 0f, -360f, 360f, 1f)),
                listOf(vOut("vector", "Vector")),
                listOf(count("segments", "Segments", 6, 2, 24)),
            ) {
                out("vector") {
                    val p = v("vector"); val ce = v("center")
                    val dx = ir.sub(p.x, ce.x); val dy = ir.sub(p.y, ce.y)
                    val r = ir.len2(dx, dy); val rt = deg(f("rot"))
                    val seg = c(TAU / prop("segments").coerceAtLeast(2))
                    var a = ir.mod(ir.sub(ir.op(Op.ATAN2, dy, dx), rt), seg)
                    a = ir.sel(ir.gt(a, ir.mul(seg, c(0.5f))), ir.sub(seg, a), a)
                    a = ir.add(a, rt)
                    ir.vec(ir.add(ce.x, ir.mul(r, ir.cos(a))), ir.add(ce.y, ir.mul(r, ir.sin(a))), p.z)
                }
            },
            NodeDef(
                "tile", "Tile", NodeCat.VECTOR, "Repeats the vector's 0..1 square Count times (Mirror: every other one flipped). Cell: which tile.",
                listOf(vIn("vector", "Vector", implicit = Implicit.UV), fIn("cx", "Count X", 3f, 0f, 1000f, 1f), fIn("cy", "Count Y", 3f, 0f, 1000f, 1f)),
                listOf(vOut("vector", "Vector"), vOut("cell", "Cell")),
                listOf(toggle("mirror", "Mirror", false)),
            ) {
                val p = v("vector")
                val qx = ir.mul(p.x, f("cx")); val qy = ir.mul(p.y, f("cy"))
                fun t(q: Int) = if (prop("mirror") == 1) ir.sub(c(1f), ir.abs(ir.sub(ir.mul(ir.fract(ir.mul(q, c(0.5f))), c(2f)), c(1f)))) else ir.fract(q)
                out("vector") { ir.vec(t(qx), t(qy), p.z) }
                out("cell") { ir.vec(ir.floor(qx), ir.floor(qy)) }
            },
            NodeDef(
                "twirl", "Twirl", NodeCat.VECTOR, "Twists the vector around the center, most in the middle, not at all past Radius.",
                listOf(vIn("vector", "Vector", implicit = Implicit.OBJECT), vIn("center", "Center"), fIn("angle", "Angle", 180f, -3600f, 3600f, 1f), fIn("radius", "Radius", 0.5f, 0f, 100f)),
                listOf(vOut("vector", "Vector")),
            ) {
                out("vector") {
                    val p = v("vector"); val ce = v("center")
                    val dx = ir.sub(p.x, ce.x); val dy = ir.sub(p.y, ce.y)
                    val k = ir.clamp01(ir.sub(c(1f), ir.div(ir.len2(dx, dy), f("radius"))))
                    val (x, y) = rot(dx, dy, ir.mul(deg(f("angle")), ir.mul(k, k)))
                    ir.vec(ir.add(x, ce.x), ir.add(y, ce.y), p.z)
                }
            },

            // ---- filter ---------------------------------------------------------------------------
            NodeDef(
                "blur", "Blur", NodeCat.FILTER, "Blurs an image (Size: 1 = the element's size; X / Y: per direction).",
                listOf(iIn(), fIn("size", "Size", 0.04f, 0f, 1f, 0.002f, uniform = true), fIn("x", "X", 1f, 0f, 1f, uniform = true), fIn("y", "Y", 1f, 0f, 1f, uniform = true)),
                listOf(iOut()),
            ) {
                outImg("image") {
                    val r = ir.mul(uni("size"), unit)
                    blur(img("image"), ir.mul(r, uni("x")), ir.mul(r, uni("y")))
                }
            },
            NodeDef(
                NodeLib.EFFECTS, "Effect stack", NodeCat.SPECIAL, "Runs effects on an image, in order, as an element's effects run on it (Glow, Outline, Pixelate…). Each has its own settings; with none the image passes as it is. With a Repeat node it is drawn several times: link the Repeat's Index or Fraction (through a Math node) to Zoom, Offset or Time offset and each copy has its own size, place or time.",
                listOf(
                    iIn(), fIn("zoom", "Zoom", 1f, 0.05f, 10f, uniform = true),
                    fIn("offx", "Offset X", 0f, -5f, 5f, uniform = true), fIn("offy", "Offset Y", 0f, -5f, 5f, uniform = true),
                    fIn("time", "Time offset", 0f, -1f, 1f, 0.01f, uniform = true),
                ),
                listOf(iOut()),
            ) {
                outImg("image") { stack(img("image")) }
            },
            NodeDef(
                "bake", "Bake", NodeCat.FILTER, "Turns a color into an image, so it can be read anywhere (Sample image, Filter, Blur…). Links do this on their own where needed.",
                listOf(cIn("color", "Color", implicit = Implicit.ELEMENT_COLOR)), listOf(iOut()),
            ) {
                outImg("image") { bake(col("color")) }
            },
            NodeDef(
                NodeLib.DISPLACE, "Displace", NodeCat.FILTER,
                "Pushes the image around by another one (Map; Strength in element units). Color: red moves it right, green down, 50% gray not at all. " +
                    "Slope: along the map's brightness slopes, for glass, water and shockwaves (Detail: how wide a slope is looked at).",
                listOf(
                    iIn(), iIn("map", "Map"), fIn("x", "Strength X", 0.1f, -2f, 2f, 0.005f), fIn("y", "Strength Y", 0.1f, -2f, 2f, 0.005f),
                    fIn("detail", "Detail", 0.02f, 0.002f, 0.3f, 0.002f, uniform = true),
                ),
                listOf(iOut(), cOut("color", "Color"), fOut("alpha", "Alpha")),
                listOf(choice("kind", "Map as", 0, "Color", "Slope")),
            ) {
                val pushed by lazy {
                    val map = img("map")
                    fun at(dx: Int, dy: Int): V { val (x, y) = layerToImg(map, ir.add(px, dx), ir.add(py, dy)); return sample(map, x, y) }
                    val ox: Int
                    val oy: Int
                    if (prop("kind") == 1) {
                        val d = ir.max(ir.mul(uni("detail"), unit), c(1f))
                        fun height(dx: Int, dy: Int): Int { val s = at(dx, dy); return ir.mul(ir.add(ir.add(ir.mul(s.x, c(0.299f)), ir.mul(s.y, c(0.587f))), ir.mul(s.z, c(0.114f))), s.w) }
                        val zero = c(0f); val back = ir.sub(zero, d)
                        ox = ir.sub(height(d, zero), height(back, zero))
                        oy = ir.sub(height(zero, d), height(zero, back))
                    } else {
                        val s = at(c(0f), c(0f))
                        ox = ir.mul(ir.sub(ir.mul(s.x, c(2f)), c(1f)), s.w)
                        oy = ir.mul(ir.sub(ir.mul(s.y, c(2f)), c(1f)), s.w)
                    }
                    // the color comes from the other side, so that the image moves along the offset
                    val im = img("image")
                    val (x, y) = layerToImg(im, ir.sub(px, ir.mul(ir.mul(ox, f("x")), unit)), ir.sub(py, ir.mul(ir.mul(oy, f("y")), unit)))
                    sample(im, x, y)
                }
                outImg("image") { bake(pushed) }
                out("color") { pushed }
                outF("alpha") { pushed.w }
            },
            NodeDef(
                "filter", "Filter", NodeCat.FILTER, "3 × 3 filters: edges (Sobel, Laplace), sharpen, emboss, soften. Distance: how far apart the taps are.",
                listOf(iIn(), fIn("dist", "Distance", 0.006f, 0f, 0.2f, 0.001f, uniform = true), fIn("fac", "Factor", 1f, 0f, 1f)),
                listOf(cOut("color", "Color")),
                listOf(choice("kind", "Type", 0, "Sobel", "Laplace", "Sharpen", "Emboss", "Soften")),
            ) {
                out("color") {
                    val im = img("image")
                    val d = ir.max(ir.mul(uni("dist"), unit), c(1f))
                    val taps = (0 until 9).map { i ->
                        val ox = ir.mul(c((i % 3 - 1).toFloat()), d); val oy = ir.mul(c((i / 3 - 1).toFloat()), d)
                        val (x, y) = layerToImg(im, ir.add(px, ox), ir.add(py, oy))
                        val s = sample(im, x, y, 1)
                        V(ir.mul(s.x, s.w), ir.mul(s.y, s.w), ir.mul(s.z, s.w), s.w) // premultiplied
                    }
                    val center = taps[4]
                    val kind = prop("kind")
                    val res: V = if (kind == 0 || kind == 1) {
                        // edges: per channel, on the element's own alpha
                        fun ch(sel: (V) -> Int): Int = if (kind == 0) {
                            val gx = listOf(2 to 1f, 5 to 2f, 8 to 1f, 0 to -1f, 3 to -2f, 6 to -1f).fold(c(0f)) { acc, (i, w) -> ir.add(acc, ir.mul(sel(taps[i]), c(w))) }
                            val gy = listOf(6 to 1f, 7 to 2f, 8 to 1f, 0 to -1f, 1 to -2f, 2 to -1f).fold(c(0f)) { acc, (i, w) -> ir.add(acc, ir.mul(sel(taps[i]), c(w))) }
                            ir.len2(gx, gy)
                        } else ir.abs(KERNELS[1].withIndex().fold(c(0f)) { acc, (i, w) -> ir.add(acc, ir.mul(sel(taps[i]), c(w))) })
                        V(ch { it.x }, ch { it.y }, ch { it.z }, center.w)
                    } else {
                        val k = KERNELS[kind]
                        fun ch(sel: (V) -> Int) = k.withIndex().fold(c(0f)) { acc, (i, w) -> ir.add(acc, ir.mul(sel(taps[i]), c(w))) }
                        val a = ir.clamp01(ch { it.w })
                        V(ir.div(ch { it.x }, a), ir.div(ch { it.y }, a), ir.div(ch { it.z }, a), a)
                    }
                    // the center back to straight color for the mix
                    val cs = V(ir.div(center.x, center.w), ir.div(center.y, center.w), ir.div(center.z, center.w), center.w)
                    lerpC(cs, res, ir.clamp01(f("fac")))
                }
            },
            NodeDef(
                "pixelate", "Pixelate", NodeCat.FILTER, "An image in square blocks (Size: 1 = the element's size).",
                listOf(iIn(), fIn("size", "Size", 0.05f, 0f, 1f, 0.002f, uniform = true)),
                listOf(cOut("color", "Color")),
            ) {
                out("color") {
                    val im = img("image")
                    val bs = ir.max(ir.mul(uni("size"), unit), c(1f))
                    val bl = b(NodeBuiltin.BL); val bt = b(NodeBuiltin.BT)
                    val cx = ir.add(bl, ir.mul(ir.add(ir.floor(ir.div(ir.sub(px, bl), bs)), c(0.5f)), bs))
                    val cy = ir.add(bt, ir.mul(ir.add(ir.floor(ir.div(ir.sub(py, bt), bs)), c(0.5f)), bs))
                    val (x, y) = layerToImg(im, cx, cy)
                    sample(im, x, y)
                }
            },
            NodeDef(
                "dilate", "Dilate / erode", NodeCat.FILTER, "Grows (dilate) or shrinks (erode) the image's shape by Distance (1 = the element's size).",
                listOf(iIn(), fIn("dist", "Distance", 0.03f, 0f, 0.5f, 0.002f, uniform = true)),
                listOf(fOut("alpha", "Alpha"), cOut("color", "Color")),
                listOf(choice("mode", "Mode", 0, "Dilate", "Erode")),
            ) {
                val im = img("image")
                val r = ir.mul(uni("dist"), unit)
                val erode = prop("mode") == 1
                var best = here(im)
                for (ring in 1..2) for (k in 0 until 8) {
                    val a = TAU * (k + 0.5f * (ring - 1)) / 8f
                    val rr = ir.mul(r, c(ring / 2f))
                    val (x, y) = layerToImg(im, ir.add(px, ir.mul(rr, c(kotlin.math.cos(a)))), ir.add(py, ir.mul(rr, c(kotlin.math.sin(a)))))
                    val s = sample(im, x, y, 0)
                    val take = if (erode) ir.lt(s.w, best.w) else ir.gt(s.w, best.w)
                    best = V(ir.sel(take, s.x, best.x), ir.sel(take, s.y, best.y), ir.sel(take, s.z, best.z), ir.sel(take, s.w, best.w))
                }
                outF("alpha") { best.w }
                out("color") { best }
            },

            // ---- output / layout ------------------------------------------------------------------
            NodeDef(
                NodeLib.OUTPUT, "Output", NodeCat.OUTPUT, "The effect's result: the color (with its alpha) drawn where the element is; Alpha, if linked, replaces the alpha. Depth shift moves the whole element nearer (−) or further (+) in the camera's field of view, added to its own depth (needs the camera's depth turned on). With a Repeat node each copy can have its own: link its Index or Fraction here for parallax layers. Linked to something that differs across the picture (a gradient, a noise, a brightness), the element is cut into Layers by it, each at its own depth: more look smoother and take longer. Fill gaps lets what is nearer also fill what comes into view behind it; Between others puts the layers in front of and behind other elements by their depth.",
                listOf(cIn("color", "Color", implicit = Implicit.ELEMENT_COLOR), fIn("alpha", "Alpha", 1f, 0f, 1f), fIn("depth", "Depth shift", 0f, -2f, 2f)),
                emptyList(),
                // the effect's own blend mode ([VisualMod.blend], the chip in the Effects tab): the card reads and writes that, not a node value
                listOf(choice("blend", "Blend", 1, *com.subspace.stickerlab.data.ModBlend.entries.filter { it.general }.map { it.label }.toTypedArray()),
                    // (only for a Depth shift that differs per pixel: [DepthSlices])
                    count("layers", "Layers", 16, 2, DepthSlices.MAX), toggle("fill", "Fill gaps", true), toggle("among", "Between others", false)),
            ) {},
            NodeDef(
                NodeLib.VIEWER, "Preview", NodeCat.OUTPUT,
                "Shows what is linked into it alone, as the effect's result (tap any output's socket to make one there). Its eye switches the preview on and off.",
                listOf(Sock("in", "Value", ST.ANY)), emptyList(),
            ) {},
            NodeDef(
                NodeGraph.JUMP_IN, "Jump in", NodeCat.LAYOUT, "Sends what is linked to it, without a wire, to every Jump out of the same name.",
                listOf(Sock("in", "", ST.ANY)), emptyList(),
            ) {},
            NodeDef(
                NodeGraph.JUMP_OUT, "Jump out", NodeCat.LAYOUT, "Gives what the Jump in of the same name gets (a link without a long wire).",
                emptyList(), listOf(Sock("out", "", ST.ANY)),
            ) {},
            NodeDef(NodeLib.REROUTE, "Joint", NodeCat.LAYOUT, "A dot a wire runs through, to tidy or branch it (Reroute, Junction).", listOf(Sock("in", "", ST.ANY)), listOf(Sock("out", "", ST.ANY))) {},
        )
    }
}

/** [v] from [lo]..[hi] to [tmin]..[tmax] (a range of nothing: [tmin]). */
private fun NB.normalize(v: Int, lo: Int, hi: Int, tmin: Int, tmax: Int, clamp: Boolean): Int {
    val t = ir.div(ir.sub(v, lo), ir.sub(hi, lo)).let { if (clamp) ir.clamp01(it) else it }
    return ir.add(tmin, ir.mul(t, ir.sub(tmax, tmin)))
}
