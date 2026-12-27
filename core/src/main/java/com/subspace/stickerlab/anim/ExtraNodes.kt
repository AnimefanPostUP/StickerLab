package com.subspace.stickerlab.anim

/*
 * Nodes added to fill gaps against Blender's set: a vector constant, a random value, switching,
 * comparing and boolean logic, exposure and a blackbody color. All are built from the IR's plain
 * operations, so they run the same on the CPU and the GPU.
 */
object ExtraNodes {
    /** The Swizzle node: a vector of any values of a color or vector. */
    const val SWIZZLE = "swizzle"
    /** The node Swizzle took the place of (x and y only): still there for graphs that have it. */
    const val COLOR_TO_VECTOR = "color_to_vector"
    /** The Repeat node: the whole graph drawn Count times ([com.subspace.stickerlab.anim.drawNodeFx]). */
    const val REPEAT = "repeat"
    private val CHANNELS = arrayOf("Red", "Green", "Blue", "Alpha", "Hue", "Saturation", "Value", "Luminance", "Zero", "One")

    private val PARTS = arrayOf("X / Red", "Y / Green", "Z / Blue", "W / Alpha", "Hue", "Saturation", "Value", "Luminance", "Zero", "One")

    /** Value [i] of [CHANNELS] / [PARTS] of [col]. */
    private fun NB.channel(i: Int, col: V, hsv: Lazy<V>, centered: Boolean): Int {
        val v = when (i) {
            1 -> col.y; 2 -> col.z; 3 -> col.w
            4 -> hsv.value.x; 5 -> hsv.value.y; 6 -> hsv.value.z
            7 -> ir.lum(col)
            8 -> return c(0f)
            9 -> return c(1f)
            else -> col.x
        }
        return if (centered) ir.sub(ir.mul(v, c(2f)), c(1f)) else v
    }

    val defs: List<NodeDef> = with(NodeDsl) {
        listOf(
            NodeDef(
                REPEAT, "Repeat", NodeCat.SPECIAL,
                "Draws the whole node effect Count times, each pass over the ones before. Index: which pass (0, 1, 2 …); Fraction: 0 on the first, 1 on the last; Color: from First color to Last color (wire it into an effect's color). Use them to move, turn, fade or recolor each copy, or link one to the Output's Depth shift: then the copies are parallax layers, each at its own depth for the camera. Copies blend, Auto: copies of a background pattern in an Effect stack go onto the image one after another with the pattern's own blend mode and opacity; others go over each other, or as the Output's blend mode says (Add, Screen …). Over: each copy whole, covering the ones below.",
                listOf(fIn("count", "Count", 3f, 1f, 64f, 1f), cIn("first", "First color", 0xFFFF5C8A), cIn("last", "Last color", 0xFF5C8AFF)),
                listOf(fOut("index", "Index"), fOut("fraction", "Fraction"), fOut("total", "Count"), cOut("color", "Color")),
                listOf(choice("order", "On top", 0, "Last pass", "First pass"), choice("mix", "Copies blend", 0, "Auto", "Over", "Add", "Screen", "Lighten", "Multiply"), choice("colors", "Colors", 0, "Mix", "Through the hues")),
            ) {
                val i = b(NodeBuiltin.ITER); val n = b(NodeBuiltin.ITERS)
                outF("index") { i }
                val at by lazy { ir.div(i, ir.max(ir.sub(n, c(1f)), c(1f))) }
                outF("fraction") { at }
                out("color") {
                    val a = col("first"); val z = col("last")
                    if (prop("colors") == 1) {
                        val h = rgb2hsv(a); val k = rgb2hsv(z)
                        // the short way around the hues
                        val turn = ir.sub(ir.fract(ir.add(ir.sub(k.x, h.x), c(0.5f))), c(0.5f))
                        hsv2rgb(ir.fract(ir.add(h.x, ir.mul(turn, at))), ir.mix(h.y, k.y, at), ir.mix(h.z, k.z, at), ir.mix(a.w, z.w, at))
                    } else V(ir.mix(a.x, z.x, at), ir.mix(a.y, z.y, at), ir.mix(a.z, z.z, at), ir.mix(a.w, z.w, at))
                }
                outF("total") { n }
            },
            NodeDef(
                COLOR_TO_VECTOR, "Color to vector", NodeCat.CONVERTER,
                "A vector from a color's channels: pick one for X and one for Y (Centered: 0..1 becomes -1..1). Put in by itself when a color is wired into a vector.",
                listOf(cIn("color", "Color", implicit = Implicit.ELEMENT_COLOR)),
                listOf(vOut("vector", "Vector")),
                listOf(choice("x", "X", 0, *CHANNELS), choice("y", "Y", 1, *CHANNELS), toggle("centered", "Centered", false)),
                old = true,
            ) {
                val col by lazy { col("color") }
                val hsv = lazy { rgb2hsv(col) }
                out("vector") { ir.vec(channel(prop("x"), col, hsv, prop("centered") == 1), channel(prop("y"), col, hsv, prop("centered") == 1)) }
            },
            NodeDef(
                SWIZZLE, "Swizzle", NodeCat.CONVERTER,
                "A vector made of the values of a color or vector in any order: pick what goes into X, Y, Z and W, also one value several times, the hue, saturation, value or brightness, 0 or 1. Values: Auto gives 2, or as many as the vector going in has (a color: 4). Centered: 0..1 becomes -1..1.",
                listOf(cIn("in", "In", implicit = Implicit.ELEMENT_COLOR)),
                listOf(vOut("vector", "Vector")),
                listOf(choice("size", "Values", 0, "Auto", "Vec 2", "Vec 3", "Vec 4")) +
                    listOf("X", "Y", "Z", "W").mapIndexed { i, s -> choice(s.lowercase(), s, i, *PARTS) } + toggle("centered", "Centered", false),
            ) {
                val col by lazy { col("in") }
                val hsv = lazy { rgb2hsv(col) }
                fun ch(key: String) = channel(prop(key), col, hsv, prop("centered") == 1)
                out("vector") {
                    val n = swizzleWidth()
                    V(ch("x"), ch("y"), if (n > 2) ch("z") else c(0f), if (n > 3) ch("w") else c(1f))
                }
            },
            NodeDef("vector", "Vector", NodeCat.INPUT, "A vector of 2, 3 or 4 values (card menu › Numbers and vectors › Values).", listOf(vIn("vector", "Vector", w = 1f)), listOf(vOut("vector", "Vector"))) {
                out("vector") { v("vector") }
            },
            NodeDef(
                "random_value", "Random value", NodeCat.INPUT,
                "A random number between Min and Max: the same all over, new for each Seed (and each element).",
                listOf(fIn("min", "Min", 0f), fIn("max", "Max", 1f), fIn("seed", "Seed", 0f, step = 1f)),
                listOf(fOut("value", "Value")),
                listOf(toggle("whole", "Whole numbers", false)),
            ) {
                outF("value") {
                    val r = ir.op(Op.HASH, f("seed"), seed, c(7.31f))
                    val lo = f("min"); val hi = f("max")
                    if (prop("whole") == 1) ir.floor(ir.add(lo, ir.mul(r, ir.add(ir.sub(hi, lo), c(1f))))).let { ir.min(it, hi) }
                    else ir.add(lo, ir.mul(r, ir.sub(hi, lo)))
                }
            },
            NodeDef(
                "switch", "Switch", NodeCat.CONVERTER, "B where Switch is on (over 0.5), else A.",
                listOf(fIn("switch", "Switch", 0f, 0f, 1f), cIn("a", "A", 0xFF000000), cIn("b", "B", 0xFFFFFFFF)),
                listOf(cOut("color", "Color"), fOut("value", "Value")),
            ) {
                val on by lazy { ir.gt(f("switch"), c(0.5f)) }
                val r by lazy { val a = col("a"); val b = col("b"); V(ir.sel(on, b.x, a.x), ir.sel(on, b.y, a.y), ir.sel(on, b.z, a.z), ir.sel(on, b.w, a.w)) }
                out("color") { r }
                outF("value") { r.x }
            },
            NodeDef(
                "compare", "Compare", NodeCat.CONVERTER, "1 where A and B compare so, else 0 (Equal: within Epsilon).",
                listOf(fIn("a", "A", 0.5f), fIn("b", "B", 0.5f), fIn("eps", "Epsilon", 0.001f, 0f, 1f)),
                listOf(fOut("result", "Result")),
                listOf(choice("mode", "Mode", 0, "A < B", "A ≤ B", "A > B", "A ≥ B", "Equal", "Not equal")),
                shown = { p -> if (p("mode") >= 4) setOf("a", "b", "eps") else setOf("a", "b") },
            ) {
                outF("result") {
                    val a = f("a"); val b = f("b")
                    val one = c(1f)
                    val eq = ir.op(Op.LT, ir.abs(ir.sub(a, b)), ir.add(f("eps"), c(1e-9f)))
                    when (prop("mode")) {
                        1 -> ir.sub(one, ir.gt(a, b))
                        2 -> ir.gt(a, b)
                        3 -> ir.sub(one, ir.lt(a, b))
                        4 -> eq
                        5 -> ir.sub(one, eq)
                        else -> ir.lt(a, b)
                    }
                }
            },
            NodeDef(
                "boolean_math", "Boolean math", NodeCat.CONVERTER, "Logic on values read as on (over 0.5) or off: 1 or 0.",
                listOf(fIn("a", "A", 0f, 0f, 1f), fIn("b", "B", 0f, 0f, 1f)),
                listOf(fOut("result", "Result")),
                listOf(choice("op", "Operation", 0, "And", "Or", "Not", "Nand", "Nor", "Xor", "Xnor", "Imply")),
                shown = { p -> if (p("op") == 2) setOf("a") else setOf("a", "b") },
            ) {
                outF("result") {
                    val one = c(1f)
                    val a = ir.gt(f("a"), c(0.5f)); val b = ir.gt(f("b"), c(0.5f))
                    val and = ir.mul(a, b); val or = ir.max(a, b); val xor = ir.abs(ir.sub(a, b))
                    when (prop("op")) {
                        1 -> or
                        2 -> ir.sub(one, a)
                        3 -> ir.sub(one, and)
                        4 -> ir.sub(one, or)
                        5 -> xor
                        6 -> ir.sub(one, xor)
                        7 -> ir.max(ir.sub(one, a), b)
                        else -> and
                    }
                }
            },
            NodeDef(
                "exposure", "Exposure", NodeCat.COLOR, "Brighter or darker by stops (each doubles or halves the light).",
                listOf(cIn("color", "Color", 0xFFFFFFFF, implicit = Implicit.ELEMENT_COLOR), fIn("ev", "Exposure", 0f, -10f, 10f)),
                listOf(cOut("color", "Color")),
            ) {
                out("color") {
                    val cc = col("color")
                    val k = ir.pow(c(2f), f("ev"))
                    V(ir.mul(cc.x, k), ir.mul(cc.y, k), ir.mul(cc.z, k), cc.w)
                }
            },
            NodeDef(
                "blackbody", "Blackbody", NodeCat.COLOR, "The color of light glowing at a temperature (kelvin): candle ~1900, daylight ~6500.",
                listOf(fIn("temp", "Temperature K", 1500f, 800f, 12000f, step = 10f)),
                listOf(cOut("color", "Color")),
            ) {
                out("color") {
                    // an approximation of the Planckian locus (by temperature / 100)
                    val t = ir.div(ir.max(f("temp"), c(100f)), c(100f))
                    val warm = ir.lt(t, c(66f))
                    val hot = ir.max(ir.sub(t, c(60f)), c(1f))
                    val r = ir.sel(warm, c(1f), ir.clamp01(ir.mul(c(329.69873f / 255f), ir.pow(hot, c(-0.13320476f)))))
                    val g = ir.sel(
                        warm, ir.clamp01(ir.div(ir.sub(ir.mul(c(99.4708f), ir.op(Op.LOG, t)), c(161.11957f)), c(255f))),
                        ir.clamp01(ir.mul(c(288.12217f / 255f), ir.pow(hot, c(-0.07551485f)))),
                    )
                    val b = ir.sel(
                        ir.lt(t, c(19f)), c(0f),
                        ir.sel(warm, ir.clamp01(ir.div(ir.sub(ir.mul(c(138.51773f), ir.op(Op.LOG, ir.max(ir.sub(t, c(10f)), c(1f)))), c(305.04479f)), c(255f))), c(1f)),
                    )
                    V(r, g, b, c(1f))
                }
            },
        )
    }
}
