package com.subspace.stickerlab.anim

/*
 * Nodes that read the scene instead of the picture: how far a pixel is from the element's edge, what a
 * bone of the element's rig does (its place, bend, movement, the skin weight and distance per pixel), and
 * what a particle system or one of its particles does. Edge distance is plain IR (the same on the CPU and
 * the GPU). The others hand per-frame numbers to the plan ([InSrc.Data], worked out in [NodeData]) and
 * build the per-pixel parts from them with IR operations.
 */
internal object DataNodes {
    const val EDGE = "edge_distance"
    const val BONE = "bone_data"
    const val PSYS = "particle_system"
    const val PART = "particle_data"

    /** Nodes whose [com.subspace.stickerlab.data.GNode.ref] is picked in the card (a bone, a particle system). */
    val REF_TYPES = setOf(BONE, PSYS, PART)

    /** The most particles the Particle system node's per-pixel outputs look at. */
    const val MAX_NEAR = 48

    val defs: List<NodeDef> = with(NodeDsl) {
        listOf(
            NodeDef(
                EDGE, "Edge distance", NodeCat.FILTER,
                "How far each pixel is from the edge of a picture's shape (where its alpha crosses Threshold), found by looking outward in Directions rays of Steps samples each, up to Range (element units). " +
                    "Distance: signed per Side. Ramp: 0 at the edge → 1 at Range. Glow: 1 at the edge → 0 at Range. More directions and steps are smoother but slower.",
                listOf(iIn(), fIn("range", "Range", 0.2f, 0.001f, 4f), fIn("thr", "Threshold", 0.5f, 0f, 1f)),
                listOf(fOut("distance", "Distance"), fOut("ramp", "Ramp"), fOut("glow", "Glow")),
                listOf(choice("side", "Side", 0, "Inside", "Outside", "Both (signed)"), count("dirs", "Directions", 8, 4, 16), count("steps", "Steps", 6, 2, 16)),
            ) {
                val im = img("image")
                val thr by lazy { f("thr") }
                val rng by lazy { f("range") }
                /** Alpha of the image at the pixel moved by [dx], [dy] (element units). */
                fun alphaAt(dx: Int, dy: Int): Int {
                    val (ix, iy) = layerToImg(im, ir.add(px, ir.mul(dx, unit)), ir.add(py, ir.mul(dy, unit)))
                    return sample(im, ix, iy).w
                }
                val a0 by lazy { here(im).w }
                val inside by lazy { ir.gt(a0, thr) }
                val dist by lazy {
                    val dirs = prop("dirs"); val steps = prop("steps")
                    // positive where the pixel's own side continues, negative once across the edge
                    fun s(a: Int) = ir.sel(inside, ir.sub(a, thr), ir.sub(thr, a))
                    val eps = c(1e-4f)
                    var best = rng
                    for (d in 0 until dirs) {
                        val ang = d * 6.2831855f / dirs + 0.1f
                        val cx = c(kotlin.math.cos(ang)); val cy = c(kotlin.math.sin(ang))
                        var prev = s(a0); var rPrev = c(0f)
                        for (k in 1..steps) {
                            val r = ir.mul(rng, c(k / steps.toFloat()))
                            val cur = s(alphaAt(ir.mul(cx, r), ir.mul(cy, r)))
                            val crossed = ir.mul(ir.sub(c(1f), ir.lt(prev, c(0f))), ir.lt(cur, c(0f)))
                            val frac = ir.clamp01(ir.div(prev, ir.max(ir.sub(prev, cur), eps)))
                            val hit = ir.add(rPrev, ir.mul(ir.sub(r, rPrev), frac))
                            best = ir.min(best, ir.sel(crossed, hit, rng))
                            prev = cur; rPrev = r
                        }
                    }
                    best
                }
                val signed by lazy {
                    when (prop("side")) {
                        1 -> ir.mul(ir.sub(c(1f), inside), dist)
                        2 -> ir.sel(inside, dist, ir.neg(dist))
                        else -> ir.mul(inside, dist)
                    }
                }
                outF("distance") { signed }
                // a pixel on the side that is not asked for is "far": Ramp 1, Glow 0
                val ramp by lazy {
                    val r = ir.clamp01(ir.div(ir.abs(signed), rng))
                    when (prop("side")) { 0 -> ir.sel(inside, r, c(1f)); 1 -> ir.sel(inside, c(1f), r); else -> r }
                }
                outF("ramp") { ramp }
                outF("glow") { ir.sub(c(1f), ramp) }
            },
            NodeDef(
                BONE, "Bone data", NodeCat.INPUT,
                "A bone of this element's rig (Edit bones) as it is now, following the element's Bones effect. Start / End: its ends (element units from the anchor). Angle: where it points, in degrees (0 = right, 90 = down). " +
                    "Bend: how far it is turned from its rest pose. Stretch: its length against rest, −1.. . Move / Speed / Spin: how its tip and angle changed over the Window. " +
                    "Weight: the skin weight of the bone at this pixel (painted weights when on). Distance / Along / Reach: from this pixel to the bone, where along it (0 root … 1 tip), and 1 on it → 0 at Reach.",
                listOf(fIn("reach", "Reach", 0.15f, 0.001f, 4f)),
                listOf(
                    vOut("start", "Start"), vOut("end", "End"), fOut("angle", "Angle"), fOut("bend", "Bend"), fOut("stretch", "Stretch"),
                    vOut("move", "Move"), fOut("speed", "Speed"), fOut("spin", "Spin"),
                    fOut("weight", "Weight"), fOut("distance", "Distance"), fOut("along", "Along"), fOut("reach", "Reach"),
                ),
                listOf(choice("window", "Window", 1, "1/48 loop", "1/24 loop", "1/12 loop", "1/6 loop")),
            ) {
                fun d(i: Int) = ir.input(InSrc.Data(node.id, i))
                val found by lazy { d(0) }
                out("start") { ir.vec(d(1), d(2)) }
                out("end") { ir.vec(d(3), d(4)) }
                outF("angle") { d(5) }
                outF("bend") { d(6) }
                outF("stretch") { d(7) }
                out("move") { ir.vec(d(8), d(9)) }
                outF("speed") { d(10) }
                outF("spin") { d(11) }
                val wimg by lazy { ir.image(ImgSrc.Picture(NodeData.BONE_PIC + node.ref)) }
                outF("weight") { here(wimg).w }
                // the pixel against the bone's segment
                val t by lazy {
                    val abx = ir.sub(d(3), d(1)); val aby = ir.sub(d(4), d(2))
                    val o = obj()
                    val apx = ir.sub(o.x, d(1)); val apy = ir.sub(o.y, d(2))
                    val u = ir.clamp01(ir.div(ir.add(ir.mul(apx, abx), ir.mul(apy, aby)), ir.max(ir.add(ir.mul(abx, abx), ir.mul(aby, aby)), c(1e-6f))))
                    u to ir.sel(found, ir.len2(ir.sub(apx, ir.mul(abx, u)), ir.sub(apy, ir.mul(aby, u))), c(1000f))
                }
                outF("distance") { t.second }
                outF("along") { ir.mul(found, t.first) }
                outF("reach") { ir.sub(c(1f), ir.smooth(c(0f), f("reach"), t.second)) }
            },
            NodeDef(
                PSYS, "Particle system", NodeCat.INPUT,
                "A particle system of the scene (pick it on the card). Alive / Total: particles showing now / the system's Count. Position, Rotation, Scale: the system's origin. " +
                    "Per pixel, over up to Nearest of its particles (spread over the live ones): Distance to the nearest particle's center, Edge (that minus its size: below 0 inside it), " +
                    "Glow (soft 0..1 field around all of them, reaching Glow radius × their size), and the nearest one's Color and Size.",
                listOf(fIn("radius", "Glow radius", 2f, 0.1f, 20f)),
                listOf(
                    fOut("alive", "Alive"), fOut("total", "Total"), vOut("position", "Position"), fOut("rotation", "Rotation"), fOut("scale", "Scale"),
                    fOut("distance", "Distance"), fOut("edge", "Edge"), fOut("glow", "Glow"), cOut("color", "Color"), fOut("size", "Size"),
                ),
                listOf(count("near", "Nearest of", 12, 1, MAX_NEAR)),
            ) {
                if (node.ref.isEmpty()) error("Pick a particle system")
                fun d(i: Int) = ir.input(InSrc.Data(node.id, i))
                outF("alive") { d(0) }
                outF("total") { d(1) }
                out("position") { ir.vec(d(2), d(3)) }
                outF("rotation") { d(4) }
                outF("scale") { d(5) }
                val n = prop("near")
                val o by lazy { obj() }
                fun dist(i: Int): Int {
                    val b = NodeData.NEAR + i * NodeData.STRIDE
                    return ir.sel(d(b), ir.len2(ir.sub(o.x, d(b + 1)), ir.sub(o.y, d(b + 2))), c(1000f))
                }
                // the nearest particle so far: distance, size, color
                val best by lazy {
                    var bd = c(1000f); var bs = c(0f); var r = c(0f); var g = c(0f); var bl = c(0f); var al = c(0f)
                    for (i in 0 until n) {
                        val b = NodeData.NEAR + i * NodeData.STRIDE
                        val di = dist(i)
                        val w = ir.lt(di, bd)
                        bd = ir.sel(w, di, bd); bs = ir.sel(w, d(b + 3), bs)
                        r = ir.sel(w, d(b + 4), r); g = ir.sel(w, d(b + 5), g); bl = ir.sel(w, d(b + 6), bl); al = ir.sel(w, d(b + 7), al)
                    }
                    listOf(bd, bs, r, g, bl, al)
                }
                outF("distance") { best[0] }
                outF("edge") { ir.sel(ir.gt(best[0], c(999f)), c(1000f), ir.sub(best[0], best[1])) }
                outF("size") { best[1] }
                out("color") { V(best[2], best[3], best[4], best[5]) }
                outF("glow") {
                    var miss = c(1f)
                    for (i in 0 until n) {
                        val b = NodeData.NEAR + i * NodeData.STRIDE
                        val reach = ir.max(ir.mul(f("radius"), d(b + 3)), c(1e-4f))
                        val gi = ir.mul(d(b), ir.sub(c(1f), ir.smooth(c(0f), c(1f), ir.clamp01(ir.div(dist(i), reach)))))
                        miss = ir.mul(miss, ir.sub(c(1f), gi))
                    }
                    ir.sub(c(1f), miss)
                }
            },
            NodeDef(
                PART, "Particle data", NodeCat.INPUT,
                "One particle of a particle system (pick it on the card), the same for the whole image. Index from Repeat pass: draw the graph once per particle with a Repeat node and every pass gets the next one " +
                    "(Number is added to the pass). Alive only: count the particles showing now (else the particle's slot number). Valid: 0 when there is no such particle. " +
                    "Velocity: how far it moved over the Window (a particle that was just born has none).",
                emptyList(),
                listOf(
                    fOut("valid", "Valid"), vOut("position", "Position"), vOut("velocity", "Velocity"), fOut("speed", "Speed"), fOut("size", "Size"),
                    fOut("rotation", "Rotation"), fOut("age", "Age"), fOut("alpha", "Alpha"), cOut("color", "Color"), fOut("born", "Born"), fOut("index", "Index"),
                ),
                listOf(
                    choice("source", "Index from", 0, "Number", "Repeat pass"), count("number", "Number", 0, 0, 999), toggle("alive", "Alive only", true),
                    choice("window", "Window", 1, "1/48 loop", "1/24 loop", "1/12 loop", "1/6 loop"),
                ),
            ) {
                if (node.ref.isEmpty()) error("Pick a particle system")
                fun d(i: Int) = ir.input(InSrc.Data(node.id, i))
                outF("valid") { d(0) }
                out("position") { ir.vec(d(1), d(2)) }
                out("velocity") { ir.vec(d(3), d(4)) }
                outF("speed") { ir.len2(d(3), d(4)) }
                outF("size") { d(5) }
                outF("rotation") { d(6) }
                outF("age") { d(7) }
                outF("alpha") { d(8) }
                out("color") { V(d(9), d(10), d(11), d(8)) }
                outF("born") { d(12) }
                outF("index") { d(13) }
            },
        )
    }
}
