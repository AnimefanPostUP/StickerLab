package com.subspace.stickerlab.anim

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * More texture generators: noises ([noises]) and patterns ([patterns]), built from the IR's plain
 * operations (the same on the CPU and the GPU). Besides a value and a color each gives what other
 * nodes can go on with: vectors (flows, slopes, a place inside each tile) and numbers per tile.
 * All repeat exactly after a loop: what moves goes in circles or whole steps.
 */
object TextureNodes {
    private const val TAU = 6.2831855f

    // ---- building blocks ----------------------------------------------------------------------------

    /** This node's random seed: the element's, changed by the Seed input and ([steps] > 0) that many times per loop. */
    private fun NB.seedAt(steps: Int = 0, ahead: Int = 0): Int {
        val s = ir.add(seed, ir.mul(f("seed"), c(13f)))
        if (steps < 1) return s
        val k = ir.mod(ir.add(ir.floor(ir.mul(time, c(steps.toFloat()))), c(ahead.toFloat())), c(steps.toFloat()))
        return ir.add(s, ir.mul(k, c(17f)))
    }

    private fun NB.turn(loops: Int) = ir.mul(c(TAU * loops), time)

    /** 1 where [d] is below [at], 0 above, [soft] wide in between. */
    private fun NB.below(d: Int, at: Int, soft: Int): Int {
        val s = ir.max(soft, c(1e-3f))
        return ir.sub(c(1f), ir.smooth(ir.sub(at, s), ir.add(at, s), d))
    }

    /** Values 0..1 as -1..1. */
    private fun NB.around(v: Int) = ir.sub(ir.mul(v, c(2f)), c(1f))
    private fun NB.half(v: Int) = ir.add(c(0.5f), ir.mul(c(0.5f), v))

    /** Gradient (Perlin) noise, about -1..1, 0 at the grid's points; [turn] = its gradients turned (a whole turn = the same noise). */
    private fun NB.gnoise(x: Int, y: Int, s: Int, turn: Int): Int {
        val x0 = ir.floor(x); val y0 = ir.floor(y)
        val fx = ir.sub(x, x0); val fy = ir.sub(y, y0)
        fun corner(i: Float, j: Float): Int {
            val a = ir.add(ir.mul(ir.hash(ir.add(x0, c(i)), ir.add(y0, c(j)), s), c(TAU)), turn)
            return ir.add(ir.mul(ir.cos(a), ir.sub(fx, c(i))), ir.mul(ir.sin(a), ir.sub(fy, c(j))))
        }
        fun ease(t: Int) = ir.mul(ir.mul(ir.mul(t, t), t), ir.add(ir.mul(t, ir.sub(ir.mul(t, c(6f)), c(15f))), c(10f)))
        val ux = ease(fx); val uy = ease(fy)
        return ir.mul(ir.mix(ir.mix(corner(0f, 0f), corner(1f, 0f), ux), ir.mix(corner(0f, 1f), corner(1f, 1f), ux), uy), c(1.5f))
    }

    /** [one] of every octave, weighted by [rough]ness and brought back to the range of one. */
    private fun NB.octaves(x: Int, y: Int, n: Int, rough: Int, lac: Int, one: (x: Int, y: Int, k: Int) -> Int): Int {
        var sum = c(0f); var amp = c(1f); var fq = c(1f); var norm = c(0f)
        for (i in 0 until n) {
            sum = ir.add(sum, ir.mul(amp, one(ir.mul(x, fq), ir.mul(y, fq), i))); norm = ir.add(norm, amp)
            amp = ir.mul(amp, rough); fq = ir.mul(fq, lac)
        }
        return ir.div(sum, norm)
    }

    /** A place in the grid of tiles as an output: which tile, a random number of its own, and the place inside (0..1). */
    private fun NB.tiles(tx: Int, ty: Int, ux: Int, uy: Int, s: Int) {
        outF("random") { ir.hash(tx, ty, s) }
        out("tile_uv") { ir.vec(ux, uy) }
        out("tile") { ir.vec(tx, ty) }
    }

    private fun NB.len(x: Int, y: Int) = ir.len2(x, y)

    private val vector = NodeDsl.vIn("vector", "Vector", implicit = Implicit.OBJECT)
    private val seedIn = NodeDsl.fIn("seed", "Seed", 0f, 0f, 1000f, 1f)
    private fun scale(def: Float, label: String = "Scale") = NodeDsl.fIn("scale", label, def, 0f, 1000f, 0.1f)
    private fun soft(def: Float) = NodeDsl.fIn("soft", "Softness", def, 0f, 1f)
    private fun colors(a: Long, b: Long) = arrayOf(NodeDsl.cIn("color1", "Color 1", a), NodeDsl.cIn("color2", "Color 2", b))
    private val steps = NodeDsl.count("steps", "Changes per loop", 0, 0, 30)
    private val tileOuts = with(NodeDsl) { arrayOf(fOut("random", "Random"), vOut("tile_uv", "Tile UV"), vOut("tile", "Tile")) }

    // ---- noises -------------------------------------------------------------------------------------

    val noises: List<NodeDef> = with(NodeDsl) {
        listOf(
            NodeDef(
                "perlin", "Perlin noise", NodeCat.TEXTURE,
                "Gradient noise: soft hills, turbulence (creases) or sharp ridges. Loops: it flows in place, seamlessly. Slope: the way uphill, as a vector (for bumps and displacement).",
                listOf(vector, scale(5f), fIn("rough", "Roughness", 0.5f, 0f, 1f), fIn("lac", "Lacunarity", 2f, 0f, 1000f), seedIn),
                listOf(fOut("fac", "Fac"), cOut("color", "Color"), vOut("vector", "Vector"), vOut("slope", "Slope")),
                listOf(choice("type", "Type", 0, "Soft", "Turbulence", "Ridges"), count("detail", "Detail", 2, 0, 6), count("loops", "Loops", 0, 0, 8)),
            ) {
                val p = vscale(v("vector"), f("scale"))
                val turn = turn(prop("loops")); val type = prop("type")
                fun at(x: Int, y: Int, s: Int) = octaves(x, y, prop("detail") + 1, f("rough"), f("lac")) { ox, oy, k ->
                    val n = gnoise(ox, oy, ir.add(s, c(k * 13f)), turn)
                    when (type) {
                        1 -> ir.abs(n)
                        2 -> ir.sub(c(1f), ir.abs(n)).let { ir.mul(it, it) }
                        else -> half(n)
                    }
                }
                val s = seedAt()
                fun ch(k: Float) = at(p.x, p.y, ir.add(s, c(k)))
                outF("fac") { ch(0f) }
                out("color") { rgba(ch(0f), ch(101f), ch(211f), c(1f)) }
                out("vector") { ir.vec(around(ch(0f)), around(ch(101f)), around(ch(211f))) }
                out("slope") {
                    val h = c(0.05f)
                    ir.vec(
                        ir.div(ir.sub(at(ir.add(p.x, h), p.y, s), at(ir.sub(p.x, h), p.y, s)), c(0.1f)),
                        ir.div(ir.sub(at(p.x, ir.add(p.y, h), s), at(p.x, ir.sub(p.y, h), s)), c(0.1f)),
                    )
                }
            },
            NodeDef(
                "curl_noise", "Curl noise", NodeCat.TEXTURE,
                "A swirling current that never piles up, like smoke or water. Flow: which way it runs here. Moved vector: the vector carried along by Strength: put it into another texture or Sample image.",
                listOf(vector, scale(3f), fIn("strength", "Strength", 0.1f, -10f, 10f), fIn("rough", "Roughness", 0.5f, 0f, 1f), seedIn),
                listOf(vOut("flow", "Flow"), vOut("moved", "Moved vector"), fOut("speed", "Speed"), fOut("angle", "Angle"), fOut("fac", "Fac")),
                listOf(count("detail", "Detail", 1, 0, 4), count("loops", "Loops", 0, 0, 8)),
            ) {
                val p = vscale(v("vector"), f("scale"))
                val s = seedAt(); val turn = turn(prop("loops"))
                fun pot(x: Int, y: Int) = octaves(x, y, prop("detail") + 1, f("rough"), c(2f)) { ox, oy, k -> gnoise(ox, oy, ir.add(s, c(k * 13f)), turn) }
                val h = c(0.05f)
                val fx by lazy { ir.div(ir.sub(pot(p.x, ir.add(p.y, h)), pot(p.x, ir.sub(p.y, h))), c(0.1f)) }
                val fy by lazy { ir.div(ir.sub(pot(ir.sub(p.x, h), p.y), pot(ir.add(p.x, h), p.y)), c(0.1f)) }
                out("flow") { ir.vec(fx, fy) }
                out("moved") { ir.vec(ir.add(v("vector").x, ir.mul(fx, f("strength"))), ir.add(v("vector").y, ir.mul(fy, f("strength")))) }
                outF("speed") { len(fx, fy) }
                outF("angle") { half(ir.div(ir.op(Op.ATAN2, fy, fx), c(PI.toFloat()))) }
                outF("fac") { half(pot(p.x, p.y)) }
            },
            NodeDef(
                "cell_noise", "Cell noise", NodeCat.TEXTURE,
                "Layers of cells: bubbles, cracks, crystals or a mosaic. To center: from here to the middle of the cell, as a vector (add it to the vector to give each cell one spot).",
                listOf(vector, scale(5f), fIn("random", "Randomness", 1f, 0f, 1f), fIn("width", "Crack width", 0.12f, 0f, 1f), fIn("rough", "Roughness", 0.5f, 0f, 1f), seedIn),
                listOf(fOut("fac", "Fac"), cOut("color", "Color"), vOut("to_center", "To center"), fOut("cell", "Cell")),
                listOf(choice("type", "Type", 0, "Bubbles", "Cracks", "Crystals", "Mosaic"), count("detail", "Detail", 0, 0, 4)),
                shown = { p -> setOfNotNull("vector", "scale", "random", "rough", "seed", "width".takeIf { p("type") == 1 }) },
            ) {
                val p = vscale(v("vector"), f("scale"))
                val s = seedAt()
                val fac by lazy {
                    octaves(p.x, p.y, prop("detail") + 1, f("rough"), c(2f)) { x, y, k ->
                        val t = ir.op(Op.VORONOI, x, y, f("random"), ir.add(s, c(k * 13f)))
                        val f1 = ir.proj(t, 0); val f2 = ir.proj(t, 1)
                        when (prop("type")) {
                            1 -> ir.sub(c(1f), ir.smooth(c(0f), ir.max(f("width"), c(1e-3f)), ir.sub(f2, f1)))
                            2 -> ir.clamp01(ir.sub(f2, f1))
                            3 -> ir.proj(t, 2)
                            else -> ir.clamp01(ir.sub(c(1f), f1))
                        }
                    }
                }
                val near by lazy { ir.op(Op.VORPOS, p.x, p.y, f("random"), s) }
                outF("fac") { fac }
                outF("cell") { ir.proj(near, 2) }
                out("to_center") { ir.vec(ir.div(ir.sub(ir.proj(near, 0), p.x), f("scale")), ir.div(ir.sub(ir.proj(near, 1), p.y), f("scale"))) }
                out("color") { val c0 = hsv2rgb(ir.proj(near, 2), c(0.65f), c(1f), c(1f)); V(ir.mul(c0.x, fac), ir.mul(c0.y, fac), ir.mul(c0.z, fac), c(1f)) }
            },
            NodeDef(
                "marble", "Marble texture", NodeCat.TEXTURE,
                "Noise folded by noise: marble veins, billowing clouds or silk. Warp vector: how it is folded here (-1..1), to fold something else the same way.",
                listOf(vector, scale(2f), fIn("warp", "Warp", 1f, 0f, 10f), fIn("veins", "Veins", 3f, 0f, 100f, 0.1f), *colors(0xFFF4F1EA, 0xFF2B2F3A), seedIn),
                listOf(cOut("color", "Color"), fOut("fac", "Fac"), vOut("warp_vector", "Warp vector")),
                listOf(choice("type", "Type", 0, "Marble", "Clouds", "Silk"), count("detail", "Detail", 3, 0, 6), count("loops", "Loops", 0, 0, 8)),
                shown = { p -> setOfNotNull("vector", "scale", "warp", "color1", "color2", "seed", "veins".takeIf { p("type") != 1 }) },
            ) {
                val p = vscale(v("vector"), f("scale"))
                val s = seedAt(); val oct = prop("detail") + 1
                val a = turn(prop("loops"))
                val still = prop("loops") == 0
                val cx = if (still) p.x else ir.add(p.x, ir.mul(c(0.4f), ir.cos(a)))
                val cy = if (still) p.y else ir.add(p.y, ir.mul(c(0.4f), ir.sin(a)))
                fun n(x: Int, y: Int, k: Float) = around(fbm(x, y, oct, c(0.5f), c(2f), ir.add(s, c(k))))
                val qx by lazy { n(cx, cy, 0f) }
                val qy by lazy { n(ir.add(cx, c(5.2f)), ir.add(cy, c(1.3f)), 71f) }
                val fac by lazy {
                    val w = ir.mul(f("warp"), c(2f))
                    val r = n(ir.add(p.x, ir.mul(qx, w)), ir.add(p.y, ir.mul(qy, w)), 137f)
                    when (prop("type")) {
                        1 -> half(ir.clamp(ir.mul(r, c(1.6f)), c(-1f), c(1f)))
                        2 -> half(ir.sin(ir.mul(ir.mul(r, f("veins")), c(PI.toFloat()))))
                        else -> ir.sqrt(ir.abs(ir.sin(ir.add(ir.mul(ir.add(p.x, p.y), f("veins")), ir.mul(ir.mul(r, f("warp")), c(5f))))))
                    }
                }
                outF("fac") { fac }
                out("color") { lerpC(col("color2"), col("color1"), fac) }
                out("warp_vector") { ir.vec(qx, qy) }
            },
            NodeDef(
                "block_noise", "Block noise", NodeCat.TEXTURE,
                "A random value per block. Changes per loop: new values that often; Fade: the blocks fade over instead of jumping. Vector: a random direction per block.",
                listOf(vector, scale(8f), fIn("stretch", "Block width", 1f, 0.05f, 50f), fIn("fade", "Fade", 0f, 0f, 1f), seedIn),
                listOf(fOut("value", "Value"), cOut("color", "Color"), vOut("vector", "Vector"), vOut("tile_uv", "Block UV"), vOut("tile", "Block")),
                listOf(steps), shown = { p -> setOfNotNull("vector", "scale", "stretch", "seed", "fade".takeIf { p("steps") > 0 }) },
            ) {
                val p = vscale(v("vector"), f("scale"))
                val x = ir.div(p.x, f("stretch"))
                val tx = ir.floor(x); val ty = ir.floor(p.y)
                val n = prop("steps")
                fun value(k: Float): Int {
                    val now = ir.hash(tx, ty, ir.add(seedAt(n), c(k)))
                    if (n < 2) return now
                    val t = ir.smooth(ir.sub(c(1f), ir.max(f("fade"), c(1e-3f))), c(1f), ir.fract(ir.mul(time, c(n.toFloat()))))
                    return ir.mix(now, ir.hash(tx, ty, ir.add(seedAt(n, 1), c(k))), t)
                }
                outF("value") { value(0f) }
                out("color") { rgba(value(0f), value(1f), value(2f), c(1f)) }
                out("vector") { ir.vec(around(value(0f)), around(value(1f)), around(value(2f))) }
                out("tile_uv") { ir.vec(ir.fract(x), ir.fract(p.y)) }
                out("tile") { ir.vec(tx, ty) }
            },
            NodeDef(
                "glitch_lines", "Glitch lines", NodeCat.TEXTURE,
                "Bars of random height, some of them on. Shift: a random push sideways for each bar; Moved vector: the vector with it, for Sample image (a glitch in one wire).",
                listOf(vector, scale(20f, "Lines"), fIn("density", "Density", 0.4f, 0f, 1f), fIn("shift", "Shift", 0.15f, -10f, 10f), seedIn),
                listOf(fOut("fac", "Fac"), fOut("random", "Random"), vOut("shift_vector", "Shift"), vOut("moved", "Moved vector")),
                listOf(choice("dir", "Direction", 0, "Across", "Down"), steps),
            ) {
                val v = v("vector"); val down = prop("dir") == 1
                val y = ir.mul(if (down) v.x else v.y, f("scale"))
                val s = seedAt(prop("steps"))
                // groups of four lines, cut into bars 1 to 4 lines high
                val group = ir.floor(ir.div(y, c(4f)))
                val h = ir.add(c(1f), ir.floor(ir.mul(c(3.99f), ir.hash(group, c(3f), s))))
                val bar = ir.floor(ir.div(ir.sub(y, ir.mul(group, c(4f))), h))
                val id = ir.add(ir.mul(group, c(4f)), bar)
                val on = ir.lt(ir.hash(id, c(7f), s), f("density"))
                val r = ir.hash(id, c(11f), s)
                val push = ir.mul(ir.mul(around(r), f("shift")), on)
                outF("fac") { on }
                outF("random") { ir.mul(r, on) }
                out("shift_vector") { if (down) ir.vec(c(0f), push) else ir.vec(push, c(0f)) }
                out("moved") { if (down) ir.vec(v.x, ir.add(v.y, push)) else ir.vec(ir.add(v.x, push), v.y) }
            },
            NodeDef(
                "scatter", "Scatter", NodeCat.TEXTURE,
                "Shapes strewn at random places. Shape UV: 0..1 across each one (into Sample image: a picture on every spot). Twinkles: how often each fades in and out per loop.",
                listOf(
                    vector, scale(8f), fIn("size", "Size", 0.3f, 0f, 1f), fIn("vary", "Size random", 0.6f, 0f, 1f), fIn("random", "Randomness", 1f, 0f, 1f),
                    fIn("density", "Density", 1f, 0f, 1f), soft(0.03f), seedIn,
                ),
                listOf(fOut("fac", "Fac"), cOut("color", "Color"), fOut("random_out", "Random"), vOut("shape_uv", "Shape UV"), vOut("position", "Position")),
                listOf(choice("shape", "Shape", 0, "Dot", "Ring", "Sparkle", "Glow"), count("twinkles", "Twinkles", 0, 0, 8)),
            ) {
                val p = vscale(v("vector"), f("scale"))
                val s = seedAt()
                val t = ir.op(Op.VORPOS, p.x, p.y, f("random"), s)
                val dx = ir.sub(p.x, ir.proj(t, 0)); val dy = ir.sub(p.y, ir.proj(t, 1))
                val id = ir.proj(t, 2); val d = ir.proj(t, 3)
                fun r(k: Float) = ir.hash(ir.mul(id, c(97f)), c(k), s)
                val size = ir.max(ir.mul(f("size"), ir.sub(c(1f), ir.mul(f("vary"), r(3f)))), c(1e-3f))
                val fac by lazy {
                    val shape = when (prop("shape")) {
                        1 -> below(ir.abs(ir.sub(d, ir.mul(size, c(0.8f)))), ir.mul(size, c(0.18f)), f("soft"))
                        2 -> { val q = ir.add(ir.sqrt(ir.abs(dx)), ir.sqrt(ir.abs(dy))); below(ir.mul(q, q), size, f("soft")) }
                        3 -> ir.clamp01(ir.sub(c(1f), ir.div(d, size))).let { ir.mul(it, it) }
                        else -> below(d, size, f("soft"))
                    }
                    val there = ir.mul(shape, ir.op(Op.LT, r(5f), ir.add(f("density"), c(1e-6f))))
                    if (prop("twinkles") == 0) there else ir.mul(there, half(ir.sin(ir.add(turn(prop("twinkles")), ir.mul(id, c(TAU))))))
                }
                outF("fac") { fac }
                outF("random_out") { id }
                out("color") { val h = hsv2rgb(r(9f), c(0.6f), c(1f), c(1f)); V(ir.mul(h.x, fac), ir.mul(h.y, fac), ir.mul(h.z, fac), c(1f)) }
                out("shape_uv") { ir.vec(half(ir.div(dx, size)), half(ir.div(dy, size))) }
                out("position") { ir.vec(ir.div(ir.proj(t, 0), f("scale")), ir.div(ir.proj(t, 1), f("scale"))) }
            },
            NodeDef(
                "wood", "Wood texture", NodeCat.TEXTURE, "Year rings or long boards, with fine grain. Ring: which one, counted from the middle.",
                listOf(vector, scale(6f, "Rings"), fIn("distort", "Distortion", 0.5f, 0f, 10f), fIn("grain", "Grain", 0.4f, 0f, 1f), *colors(0xFFD09A5B, 0xFF7A4A22), seedIn),
                listOf(cOut("color", "Color"), fOut("fac", "Fac"), fOut("grain_out", "Grain"), fOut("ring", "Ring")),
                listOf(choice("type", "Type", 0, "Boards", "Rings")),
            ) {
                val p = v("vector"); val s = seedAt()
                val r by lazy {
                    val bend = if (prop("type") == 1) around(fbm(ir.mul(p.x, c(3f)), ir.mul(p.y, c(3f)), 2, c(0.5f), c(2f), s))
                    else around(fbm(ir.mul(p.x, c(4f)), ir.mul(p.y, c(0.8f)), 2, c(0.5f), c(2f), s))
                    ir.add(ir.mul(if (prop("type") == 1) len(p.x, p.y) else p.x, ir.mul(f("scale"), c(2f))), ir.mul(ir.mul(bend, f("distort")), c(4f)))
                }
                val grain by lazy {
                    if (prop("type") == 1) fbm(ir.mul(p.x, c(60f)), ir.mul(p.y, c(60f)), 2, c(0.5f), c(2f), ir.add(s, c(31f)))
                    else fbm(ir.mul(p.x, c(90f)), ir.mul(p.y, c(4f)), 2, c(0.5f), c(2f), ir.add(s, c(31f)))
                }
                val fac by lazy {
                    // light wood growing darker, then a quick edge back to light
                    val q = ir.fract(r)
                    val ring = ir.mul(ir.mul(q, q), ir.sub(c(1f), ir.smooth(c(0.88f), c(1f), q)))
                    ir.clamp01(ir.add(ring, ir.mul(ir.sub(grain, c(0.5f)), f("grain"))))
                }
                outF("fac") { fac }
                outF("grain_out") { grain }
                outF("ring") { ir.floor(r) }
                out("color") { lerpC(col("color1"), col("color2"), fac) }
            },
            NodeDef(
                "caustics", "Caustics", NodeCat.TEXTURE, "The net of light on the bottom of a pool, moving seamlessly over the loop. Ripple: how the water bends the view (-1..1).",
                listOf(vector, scale(2f), fIn("sharp", "Sharpness", 1f, 0.05f, 5f), cIn("color1", "Light", 0xFFFFFFFF), cIn("color2", "Water", 0xFF0A6E9C), seedIn),
                listOf(cOut("color", "Color"), fOut("fac", "Fac"), vOut("ripple", "Ripple")),
                listOf(count("detail", "Detail", 4, 2, 6), count("loops", "Loops", 1, 0, 8)),
            ) {
                val p0 = vscale(v("vector"), f("scale"))
                val shift = ir.mul(f("seed"), c(0.37f))
                val px = ir.sub(ir.mod(ir.mul(ir.add(p0.x, shift), c(TAU)), c(TAU)), c(250f)); val py = ir.sub(ir.mod(ir.mul(p0.y, c(TAU)), c(TAU)), c(250f))
                var x = px; var y = py; var sum = c(1f)
                val n = prop("detail")
                for (k in 0 until n) {
                    // whole turns of its own for every layer, one way and the other
                    val t = ir.add(turn(if (k % 2 == 0) -prop("loops") else prop("loops")), c(k * 1.7f + 0.6f))
                    val nx = ir.add(px, ir.add(ir.cos(ir.sub(t, x)), ir.sin(ir.add(t, y))))
                    val ny = ir.add(py, ir.add(ir.sin(ir.sub(t, y)), ir.cos(ir.add(t, x))))
                    x = nx; y = ny
                    val ax = ir.div(ir.mul(px, c(0.005f)), ir.sin(ir.add(x, t))); val ay = ir.div(ir.mul(py, c(0.005f)), ir.cos(ir.add(y, t)))
                    sum = ir.add(sum, ir.div(c(1f), len(ax, ay)))
                }
                val fac by lazy {
                    val q = ir.sub(c(1.17f), ir.pow(ir.div(sum, c(n.toFloat())), c(1.4f)))
                    ir.clamp01(ir.pow(ir.abs(q), ir.mul(f("sharp"), c(8f))))
                }
                outF("fac") { fac }
                out("color") { lerpC(col("color2"), col("color1"), fac) }
                out("ripple") { ir.vec(ir.sin(x), ir.cos(y)) }
            },
            NodeDef(
                "ripples", "Ripples", NodeCat.TEXTURE,
                "Waves from several points running through each other. Slope: which way the surface leans here (to push a vector: refraction).",
                listOf(vector, scale(8f, "Waves"), fIn("spread", "Spread", 0.4f, 0f, 10f), fIn("fade", "Fade out", 0.5f, 0f, 20f), seedIn),
                listOf(fOut("fac", "Fac"), fOut("height", "Height"), vOut("slope", "Slope"), cOut("color", "Color")),
                listOf(count("sources", "Sources", 3, 1, 6), count("loops", "Loops", 2, -8, 8)),
            ) {
                val p = v("vector"); val s = seedAt(); val n = prop("sources")
                // one source: in the middle
                val from = (0 until n).map { k ->
                    fun at(j: Float) = if (n == 1) c(0f) else ir.mul(around(ir.hash(c(k * 3f + 1f), c(j), s)), f("spread"))
                    val dx = ir.sub(p.x, at(1f)); val dy = ir.sub(p.y, at(2f))
                    val d = len(dx, dy)
                    val ph = ir.sub(ir.mul(ir.mul(d, f("scale")), c(TAU)), turn(prop("loops")))
                    Triple(ph, ir.op(Op.EXP, ir.neg(ir.mul(d, f("fade")))), ir.vec(ir.div(dx, d), ir.div(dy, d)))
                }
                fun sum(g: (Triple<Int, Int, V>) -> Int) = ir.div(from.map(g).reduce { a, b -> ir.add(a, b) }, c(n.toFloat()))
                val h by lazy { sum { (ph, a, _) -> ir.mul(ir.sin(ph), a) } }
                outF("height") { h }
                outF("fac") { half(h) }
                out("color") { gray(half(h)) }
                out("slope") { ir.vec(sum { (ph, a, u) -> ir.mul(ir.mul(ir.cos(ph), a), u.x) }, sum { (ph, a, u) -> ir.mul(ir.mul(ir.cos(ph), a), u.y) }) }
            },
        )
    }

    // ---- patterns -----------------------------------------------------------------------------------

    private const val R3 = 1.7320508f

    val patterns: List<NodeDef> = with(NodeDsl) {
        listOf(
            NodeDef(
                "hexagons", "Hexagons", NodeCat.TEXTURE, "A honeycomb. Edge: the distance to the tile's edge. Tile UV: 0..1 inside each tile; Tile: which one.",
                listOf(vector, scale(6f), fIn("gap", "Gap", 0.05f, 0f, 1f), soft(0.02f), *colors(0xFFFFC94D, 0xFFE5812E), cIn("back", "Gap color", 0xFF3A2414), seedIn),
                listOf(cOut("color", "Color"), fOut("fac", "Fac"), fOut("edge", "Edge"), *tileOuts),
            ) {
                val p = vscale(v("vector"), f("scale"))
                fun near(ox: Float, oy: Float): Pair<Int, Int> =
                    ir.sub(ir.mod(ir.sub(p.x, c(ox)), c(1f)), c(0.5f)) to ir.sub(ir.mod(ir.sub(p.y, c(oy)), c(R3)), c(R3 / 2f))
                val (ax, ay) = near(0f, 0f); val (bx, by) = near(0.5f, R3 / 2f)
                val first = ir.lt(ir.add(ir.mul(ax, ax), ir.mul(ay, ay)), ir.add(ir.mul(bx, bx), ir.mul(by, by)))
                val gx = ir.sel(first, ax, bx); val gy = ir.sel(first, ay, by)
                val qx = ir.abs(gx); val qy = ir.abs(gy)
                val edge = ir.sub(c(0.5f), ir.max(ir.add(ir.mul(qx, c(0.5f)), ir.mul(qy, c(R3 / 2f))), qx))
                // (centers sit at halves: whole numbers for the tile)
                val tx = ir.floor(ir.add(ir.mul(ir.sub(p.x, gx), c(2f)), c(0.5f))); val ty = ir.floor(ir.add(ir.div(ir.sub(p.y, gy), c(R3 / 2f)), c(0.5f)))
                val s = seedAt()
                val fac = ir.sub(c(1f), below(edge, ir.mul(f("gap"), c(0.5f)), f("soft")))
                outF("fac") { fac }
                outF("edge") { edge }
                tiles(tx, ty, ir.add(gx, c(0.5f)), ir.add(gy, c(0.5f)), s)
                out("color") { lerpC(col("back"), lerpC(col("color1"), col("color2"), ir.hash(tx, ty, s)), fac) }
            },
            NodeDef(
                "triangles", "Triangles", NodeCat.TEXTURE, "Triangles side by side, pointing up and down by turns. Edge: the distance to the tile's edge. Center: the middle of the tile, as a vector.",
                listOf(vector, scale(5f), fIn("gap", "Gap", 0.03f, 0f, 1f), soft(0.015f), *colors(0xFF6EE0C8, 0xFF5B5FD6), cIn("back", "Gap color", 0xFF15182B), seedIn),
                listOf(cOut("color", "Color"), fOut("fac", "Fac"), fOut("edge", "Edge"), *tileOuts, vOut("center", "Center")),
            ) {
                val p = vscale(v("vector"), f("scale"))
                val qy = ir.mul(p.y, c(2f / R3)); val qx = ir.sub(p.x, ir.mul(p.y, c(1f / R3)))
                val ix = ir.floor(qx); val iy = ir.floor(qy); val fx = ir.fract(qx); val fy = ir.fract(qy)
                val up = ir.gt(ir.add(fx, fy), c(1f))
                val a = ir.sel(up, ir.sub(c(1f), fx), fx); val b = ir.sel(up, ir.sub(c(1f), fy), fy)
                val edge = ir.mul(ir.min(ir.min(a, b), ir.sub(ir.sub(c(1f), a), b)), c(R3 / 2f))
                val third = ir.sel(up, c(2f / 3f), c(1f / 3f))
                val ly = ir.add(iy, third)
                val cx = ir.add(ir.add(ix, third), ir.mul(ly, c(0.5f))); val cy = ir.mul(ly, c(R3 / 2f))
                val tx = ir.add(ir.mul(ix, c(2f)), up); val s = seedAt()
                val fac = ir.sub(c(1f), below(edge, ir.mul(f("gap"), c(0.5f)), f("soft")))
                outF("fac") { fac }
                outF("edge") { edge }
                tiles(tx, iy, ir.add(ir.sub(p.x, cx), c(0.5f)), ir.add(ir.sub(p.y, cy), c(0.5f)), s)
                out("center") { ir.vec(ir.div(cx, f("scale")), ir.div(cy, f("scale"))) }
                out("color") { lerpC(col("back"), lerpC(col("color1"), col("color2"), ir.hash(tx, iy, s)), fac) }
            },
            NodeDef(
                "truchet", "Truchet tiles", NodeCat.TEXTURE,
                "Randomly turned tiles that join into endless curves, a maze or blobs. Distance: to the line. Changes per loop: the tiles turn anew that often.",
                listOf(vector, scale(6f), fIn("width", "Line width", 0.2f, 0f, 1f), soft(0.03f), *colors(0xFFFFFFFF, 0xFF26304F), seedIn),
                listOf(cOut("color", "Color"), fOut("fac", "Fac"), fOut("distance", "Distance"), *tileOuts),
                listOf(choice("type", "Type", 0, "Curves", "Maze", "Blobs"), steps),
                shown = { p -> setOfNotNull("vector", "scale", "soft", "color1", "color2", "seed", "width".takeIf { p("type") != 2 }) },
            ) {
                val p = vscale(v("vector"), f("scale")); val s = seedAt(prop("steps"))
                val tx = ir.floor(p.x); val ty = ir.floor(p.y)
                val flip = ir.lt(ir.hash(tx, ty, s), c(0.5f))
                val x0 = ir.fract(p.x); val y = ir.fract(p.y)
                val x = ir.sel(flip, ir.sub(c(1f), x0), x0)
                val r1 = len(x, y); val r2 = len(ir.sub(c(1f), x), ir.sub(c(1f), y))
                val d = when (prop("type")) {
                    1 -> ir.mul(ir.abs(ir.sub(x, y)), c(0.70710677f))
                    2 -> ir.sub(ir.min(r1, r2), c(0.5f))
                    else -> ir.min(ir.abs(ir.sub(r1, c(0.5f))), ir.abs(ir.sub(r2, c(0.5f))))
                }
                val fac by lazy {
                    if (prop("type") != 2) below(d, ir.mul(f("width"), c(0.5f)), f("soft")) else {
                        // inside and outside swap from tile to tile, so the blobs join across the edges
                        val odd = ir.op(Op.LT, c(0.5f), ir.abs(ir.sub(ir.mod(ir.add(tx, ty), c(2f)), flip)))
                        val i = below(d, c(0f), f("soft"))
                        ir.sel(odd, i, ir.sub(c(1f), i))
                    }
                }
                outF("fac") { fac }
                outF("distance") { d }
                tiles(tx, ty, x, y, s)
                out("color") { lerpC(col("color2"), col("color1"), fac) }
            },
            NodeDef(
                "weave", "Weave", NodeCat.TEXTURE, "Woven bands over and under each other. Height: how high the band lies; Strand UV: along and across the band; Across: 1 on the bands running sideways.",
                listOf(vector, scale(8f), fIn("width", "Band width", 0.85f, 0f, 1f), fIn("shade", "Shading", 0.6f, 0f, 1f), *colors(0xFFE07A5F, 0xFF3D5A80), cIn("back", "Gap color", 0xFF14141C)),
                listOf(cOut("color", "Color"), fOut("height", "Height"), fOut("across", "Across"), fOut("fac", "Fac"), vOut("strand_uv", "Strand UV")),
                listOf(choice("type", "Type", 0, "Plain", "Twill", "Basket")),
            ) {
                val p = vscale(v("vector"), f("scale"))
                val tx = ir.floor(p.x); val ty = ir.floor(p.y)
                val x = ir.sub(ir.fract(p.x), c(0.5f)); val y = ir.sub(ir.fract(p.y), c(0.5f))
                val over = when (prop("type")) {
                    1 -> ir.lt(ir.mod(ir.add(tx, ty), c(4f)), c(1.5f))
                    2 -> ir.mod(ir.add(ir.floor(ir.div(tx, c(2f))), ir.floor(ir.div(ty, c(2f)))), c(2f))
                    else -> ir.mod(ir.add(tx, ty), c(2f))
                }
                val w = ir.mul(f("width"), c(0.5f))
                val side = ir.lt(ir.abs(y), w); val down = ir.lt(ir.abs(x), w)
                // the sideways band is seen where it lies on top, or where no other band covers it
                val across = ir.mul(side, ir.max(over, ir.sub(c(1f), down)))
                val fac = ir.max(side, down)
                fun arch(along: Int, across: Int, top: Int): Int {
                    val bow = ir.mul(ir.cos(ir.mul(along, c(PI.toFloat()))), c(0.35f))
                    val round = ir.sub(c(1f), ir.mul(ir.mul(across, across), c(1.6f)))
                    return ir.mul(ir.add(c(0.6f), ir.sel(top, bow, ir.neg(bow))), round)
                }
                val height by lazy { ir.mul(ir.clamp01(ir.sel(across, arch(x, y, over), arch(y, x, ir.sub(c(1f), over)))), fac) }
                outF("height") { height }
                outF("across") { across }
                outF("fac") { fac }
                out("strand_uv") { ir.vec(ir.sel(across, p.x, p.y), ir.add(ir.div(ir.sel(across, y, x), ir.max(f("width"), c(1e-3f))), c(0.5f))) }
                out("color") {
                    val b = lerpC(col("color2"), col("color1"), across)
                    val k = ir.mix(c(1f), height, f("shade"))
                    lerpC(col("back"), V(ir.mul(b.x, k), ir.mul(b.y, k), ir.mul(b.z, k), b.w), fac)
                }
            },
            NodeDef(
                "dot_grid", "Dot grid", NodeCat.TEXTURE,
                "Shapes in rows. Wire a gray value into Size for a halftone. Distance: to the shape's edge (negative inside); Tile UV: 0..1 around each one.",
                listOf(vector, scale(10f), fIn("size", "Size", 0.35f, 0f, 1f), fIn("offset", "Row offset", 0.5f, 0f, 1f), soft(0.03f), *colors(0xFFFFFFFF, 0xFFE0457B), seedIn),
                listOf(cOut("color", "Color"), fOut("fac", "Fac"), fOut("distance", "Distance"), *tileOuts),
                listOf(choice("shape", "Shape", 0, "Circle", "Square", "Diamond", "Plus", "Ring")),
            ) {
                val p = vscale(v("vector"), f("scale"))
                val ty = ir.floor(p.y)
                val sx = ir.add(p.x, ir.mul(f("offset"), ir.mod(ty, c(2f))))
                val tx = ir.floor(sx)
                val x = ir.sub(ir.fract(sx), c(0.5f)); val y = ir.sub(ir.fract(p.y), c(0.5f))
                val qx = ir.abs(x); val qy = ir.abs(y); val size = f("size")
                val d = when (prop("shape")) {
                    1 -> ir.sub(ir.max(qx, qy), size)
                    2 -> ir.sub(ir.mul(ir.add(qx, qy), c(0.70710677f)), ir.mul(size, c(0.85f)))
                    3 -> { val t = ir.mul(size, c(0.35f)); ir.min(ir.max(ir.sub(qx, size), ir.sub(qy, t)), ir.max(ir.sub(qx, t), ir.sub(qy, size))) }
                    4 -> ir.sub(ir.abs(ir.sub(len(x, y), ir.mul(size, c(0.8f)))), ir.mul(size, c(0.2f)))
                    else -> ir.sub(len(x, y), size)
                }
                // (size 0: nothing, not a soft speck)
                val fac = ir.mul(below(d, c(0f), f("soft")), ir.gt(size, c(0f)))
                outF("fac") { fac }
                outF("distance") { d }
                tiles(tx, ty, ir.add(x, c(0.5f)), ir.add(y, c(0.5f)), seedAt())
                out("color") { lerpC(col("color2"), col("color1"), fac) }
            },
            NodeDef(
                "stripes", "Stripes", NodeCat.TEXTURE,
                "Straight, zigzag, wavy or stepped stripes at any angle. Loops: how many stripes move past. Stripe UV: along and across each stripe.",
                listOf(vector, scale(8f), fIn("width", "Width", 0.5f, 0f, 1f), fIn("angle", "Angle", 0f, -360f, 360f, 1f), fIn("bend", "Bend", 0.5f, -10f, 10f), soft(0.03f), *colors(0xFFFFFFFF, 0xFF3478F6)),
                listOf(cOut("color", "Color"), fOut("fac", "Fac"), fOut("across", "Across"), vOut("stripe_uv", "Stripe UV")),
                listOf(choice("shape", "Shape", 0, "Straight", "Zigzag", "Waves", "Steps"), count("loops", "Loops", 0, -16, 16)),
                shown = { p -> setOfNotNull("vector", "scale", "width", "angle", "soft", "color1", "color2", "bend".takeIf { p("shape") != 0 }) },
            ) {
                val q = vscale(v("vector"), f("scale"))
                val (x, y) = rot(q.x, q.y, ir.neg(deg(f("angle"))))
                val along = ir.mul(x, c(0.5f))
                val bend = when (prop("shape")) {
                    1 -> ir.sub(ir.mul(ir.abs(ir.sub(ir.fract(along), c(0.5f))), c(4f)), c(1f))
                    2 -> ir.sin(ir.mul(along, c(TAU)))
                    3 -> ir.lt(ir.fract(along), c(0.5f))
                    else -> c(0f)
                }
                var ph = ir.add(y, ir.mul(bend, f("bend")))
                if (prop("loops") != 0) ph = ir.sub(ph, ir.mul(c(prop("loops").toFloat()), time))
                val across = ir.fract(ph)
                val fac = below(ir.abs(ir.sub(across, c(0.5f))), ir.mul(f("width"), c(0.5f)), f("soft"))
                outF("fac") { fac }
                outF("across") { across }
                out("stripe_uv") { ir.vec(x, across) }
                out("color") { lerpC(col("color2"), col("color1"), fac) }
            },
            NodeDef(
                "spiral", "Spiral", NodeCat.TEXTURE,
                "Arms winding out from the middle. Loops: how many arms turn past. Spiral UV: across the arm and out from the middle; Angle: 0..1 around.",
                listOf(vector, fIn("turns", "Turns", 4f, -100f, 100f, 0.1f), fIn("width", "Width", 0.5f, 0f, 1f), soft(0.05f), *colors(0xFFFFFFFF, 0xFF8A3FFC)),
                listOf(cOut("color", "Color"), fOut("fac", "Fac"), fOut("across", "Across"), fOut("angle", "Angle"), vOut("spiral_uv", "Spiral UV")),
                listOf(count("arms", "Arms", 2, 1, 16), choice("type", "Type", 0, "Even", "Tighter inside"), count("loops", "Loops", 0, -16, 16)),
            ) {
                val p = v("vector")
                val r = len(p.x, p.y)
                val a = half(ir.div(ir.op(Op.ATAN2, p.y, p.x), c(PI.toFloat())))
                val out = if (prop("type") == 1) ir.mul(ir.op(Op.LOG, ir.max(r, c(1e-3f))), c(0.5f)) else ir.mul(r, c(2f))
                var ph = ir.add(ir.mul(a, c(prop("arms").toFloat())), ir.mul(out, f("turns")))
                if (prop("loops") != 0) ph = ir.sub(ph, ir.mul(c(prop("loops").toFloat()), time))
                val across = ir.fract(ph)
                val fac = below(ir.abs(ir.sub(across, c(0.5f))), ir.mul(f("width"), c(0.5f)), f("soft"))
                outF("fac") { fac }
                outF("across") { across }
                outF("angle") { a }
                out("spiral_uv") { ir.vec(across, r) }
                out("color") { lerpC(col("color2"), col("color1"), fac) }
            },
            NodeDef(
                "rays", "Rays", NodeCat.TEXTURE,
                "Rays from the middle. Mirrored vector: the vector folded into one ray: into another texture or Sample image it makes a kaleidoscope. Loops: how many rays turn past.",
                listOf(vector, fIn("width", "Width", 0.5f, 0f, 1f), fIn("twist", "Twist", 0f, -100f, 100f, 0.1f), soft(0.03f), *colors(0xFFFFE27A, 0xFFF2994A)),
                listOf(cOut("color", "Color"), fOut("fac", "Fac"), fOut("across", "Across"), fOut("distance", "Distance"), vOut("mirrored", "Mirrored vector")),
                listOf(count("rays", "Rays", 12, 1, 64), count("loops", "Loops", 0, -16, 16)),
            ) {
                val p = v("vector")
                val r = len(p.x, p.y); val n = prop("rays").toFloat()
                var ph = ir.add(ir.mul(half(ir.div(ir.op(Op.ATAN2, p.y, p.x), c(PI.toFloat()))), c(n)), ir.mul(r, f("twist")))
                if (prop("loops") != 0) ph = ir.sub(ph, ir.mul(c(prop("loops").toFloat()), time))
                val across = ir.fract(ph)
                val from = ir.abs(ir.sub(across, c(0.5f)))
                val fac = below(from, ir.mul(f("width"), c(0.5f)), f("soft"))
                outF("fac") { fac }
                outF("across") { across }
                outF("distance") { r }
                out("mirrored") { val a = ir.mul(from, c(TAU / n)); ir.vec(ir.mul(r, ir.cos(a)), ir.mul(r, ir.sin(a))) }
                out("color") { lerpC(col("color2"), col("color1"), fac) }
            },
            NodeDef(
                "fish_scales", "Fish scales", NodeCat.TEXTURE, "Overlapping round scales. Line: the outline between them; Fac: from the top (0) to the tip (1) of each scale.",
                listOf(vector, scale(6f), fIn("width", "Line width", 0.06f, 0f, 1f), soft(0.02f), *colors(0xFF43C6AC, 0xFF1D6A8C), cIn("back", "Line color", 0xFF0B2A3C), seedIn),
                listOf(cOut("color", "Color"), fOut("fac", "Fac"), fOut("line", "Line"), *tileOuts),
            ) {
                val p = vscale(v("vector"), f("scale"))
                val row = ir.floor(ir.mul(p.y, c(2f)))
                fun place(j: Int): Triple<Int, Int, Int> {
                    val sx = ir.add(p.x, ir.mul(ir.mod(j, c(2f)), c(0.5f)))
                    return Triple(ir.floor(sx), ir.sub(ir.fract(sx), c(0.5f)), ir.sub(p.y, ir.mul(j, c(0.5f))))
                }
                // the scale hanging from this row, else the one of the next row that shows beneath it
                val (ax, dx, dy) = place(row); val low = ir.add(row, c(1f)); val (bx, ex, ey) = place(low)
                val d = len(dx, dy)
                val top = ir.lt(d, c(0.5f))
                val tx = ir.sel(top, ax, bx); val ty = ir.sel(top, row, low)
                val u = ir.add(ir.sel(top, dx, ex), c(0.5f)); val v = ir.add(ir.sel(top, dy, ey), c(0.5f))
                val s = seedAt()
                val line = below(ir.abs(ir.sub(d, c(0.5f))), ir.mul(f("width"), c(0.5f)), f("soft"))
                outF("fac") { v }
                outF("line") { line }
                tiles(tx, ty, u, v, s)
                out("color") {
                    val b = lerpC(col("color1"), col("color2"), ir.hash(tx, ty, s))
                    val k = ir.add(c(0.55f), ir.mul(v, c(0.45f)))
                    lerpC(V(ir.mul(b.x, k), ir.mul(b.y, k), ir.mul(b.z, k), b.w), col("back"), line)
                }
            },
            NodeDef(
                "shape_field", "Shape", NodeCat.TEXTURE,
                "One shape and how far everything is from it. Distance: to its edge (negative inside), for outlines, glows and rings; Direction: the way out, as a vector.",
                listOf(
                    vector, fIn("size", "Size", 0.35f, 0f, 100f), fIn("inner", "Inner size", 0.45f, 0.01f, 1f), fIn("round", "Roundness", 0f, 0f, 10f),
                    fIn("width", "Line width", 0.04f, 0f, 10f), soft(0.005f), *colors(0xFFFFFFFF, 0xFF20242E),
                ),
                listOf(fOut("fac", "Fac"), cOut("color", "Color"), fOut("distance", "Distance"), vOut("direction", "Direction"), vOut("shape_uv", "Shape UV")),
                listOf(choice("shape", "Shape", 2, "Circle", "Polygon", "Star", "Heart", "Cross"), count("sides", "Corners", 5, 3, 16), choice("fill", "Fill", 0, "Filled", "Outline")),
                shown = { p ->
                    setOfNotNull(
                        "vector", "size", "soft", "color1", "color2", "round", "inner".takeIf { p("shape") == 2 || p("shape") == 4 }, "width".takeIf { p("fill") == 1 },
                    )
                },
            ) {
                val p = v("vector"); val size = f("size"); val n = prop("sides")
                fun sdf(x: Int, y: Int): Int {
                    val body = when (prop("shape")) {
                        1, 2 -> {
                            // folded into half a corner (the first corner on top)
                            val seg = TAU / n
                            val a = ir.abs(ir.sub(ir.mod(ir.add(ir.op(Op.ATAN2, x, ir.neg(y)), c(seg / 2f)), c(seg)), c(seg / 2f)))
                            val r = len(x, y)
                            val qx = ir.mul(r, ir.cos(a)); val qy = ir.mul(r, ir.sin(a))
                            // from the corner to the middle of the side (a polygon), or to a star's inner corner
                            val half = seg / 2f
                            val k = if (prop("shape") == 1) c(cos(half)) else f("inner")
                            val vx = ir.mul(ir.sub(ir.mul(k, c(cos(half))), c(1f)), size); val vy = ir.mul(ir.mul(k, c(sin(half))), size)
                            ir.div(ir.sub(ir.mul(ir.sub(qx, size), vy), ir.mul(qy, vx)), len(vx, vy))
                        }
                        3 -> {
                            val u = ir.max(ir.mul(size, c(1.7f)), c(1e-4f))
                            val hx = ir.abs(ir.div(x, u)); val hy = ir.sub(c(0.56f), ir.div(y, u))
                            fun sq(a: Int, b: Int) = ir.add(ir.mul(a, a), ir.mul(b, b))
                            val lobe = ir.sub(ir.sqrt(sq(ir.sub(hx, c(0.25f)), ir.sub(hy, c(0.75f)))), c(sqrt(2f) / 4f))
                            val m = ir.mul(ir.max(ir.add(hx, hy), c(0f)), c(0.5f))
                            val tip = ir.mul(ir.sqrt(ir.min(sq(hx, ir.sub(hy, c(1f))), sq(ir.sub(hx, m), ir.sub(hy, m)))), ir.sub(ir.mul(ir.gt(hx, hy), c(2f)), c(1f)))
                            ir.mul(ir.sel(ir.gt(ir.add(hx, hy), c(1f)), lobe, tip), u)
                        }
                        4 -> {
                            val qx = ir.abs(x); val qy = ir.abs(y); val t = ir.mul(ir.mul(size, f("inner")), c(0.7f))
                            ir.min(ir.max(ir.sub(qx, size), ir.sub(qy, t)), ir.max(ir.sub(qx, t), ir.sub(qy, size)))
                        }
                        else -> ir.sub(len(x, y), size)
                    }
                    return ir.sub(body, f("round"))
                }
                val d by lazy { sdf(p.x, p.y) }
                val fac by lazy {
                    if (prop("fill") == 1) below(ir.abs(d), ir.mul(f("width"), c(0.5f)), f("soft")) else below(d, c(0f), f("soft"))
                }
                outF("fac") { fac }
                outF("distance") { d }
                out("direction") {
                    val h = c(0.004f)
                    val gx = ir.sub(sdf(ir.add(p.x, h), p.y), sdf(ir.sub(p.x, h), p.y)); val gy = ir.sub(sdf(p.x, ir.add(p.y, h)), sdf(p.x, ir.sub(p.y, h)))
                    val l = len(gx, gy)
                    ir.vec(ir.div(gx, l), ir.div(gy, l))
                }
                out("shape_uv") { ir.vec(half(ir.div(p.x, size)), half(ir.div(p.y, size))) }
                out("color") { lerpC(col("color2"), col("color1"), fac) }
            },
        )
    }

    val defs: List<NodeDef> = noises + patterns
}
