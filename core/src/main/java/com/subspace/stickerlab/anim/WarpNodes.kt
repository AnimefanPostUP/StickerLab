package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectSpec
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ColorSpec
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec

/**
 * What the bones and the Grid physics do to the element's picture, place by place ([WarpMap]), as a node ([DATA]) and as
 * effects of their own ([WarpFx], each drawn by the hidden node [FX]).
 */
object WarpNodes {
    /** Saved in projects: never rename. */
    const val DATA = "warp_data"
    const val FX = "warp_fx"
    val TYPES = setOf(DATA, FX)

    /** The setting for the element's own motion on top of what its bones do. */
    const val OWN = "own"
    /** Set when the scene is drawn, never saved ([SceneNodes]): how the picture there is ([WarpMap.BENT]…). */
    const val POSED = "posed"
    internal val WINDOWS = arrayOf("1/48 loop", "1/24 loop", "1/12 loop", "1/6 loop")
    internal val REACTS = listOf("Speed", "Stretch", "Squeeze", "Stretch & squeeze", "All of it")
    /** The most a picture is moved along the movement (element units). */
    const val MOST = 0.5f

    /** What is at this pixel. */
    private class At(val x: Int, val y: Int, val speed: Int, val stretch: Int, val squeeze: Int)

    private fun NB.warpAt(): At {
        fun d(i: Int) = ir.input(InSrc.Data(node.id, i))
        fun pic(prefix: String): V {
            val im = ir.image(ImgSrc.Picture(prefix + node.id))
            val at = uv(); val room = c(WarpMap.ROOM); val all = c(1f + 2f * WarpMap.ROOM)
            val (x, y) = uvToImg(im, ir.div(ir.add(at.x, room), all), ir.div(ir.add(at.y, room), all))
            return sample(im, x, y, 1)
        }
        val m = pic(NodeData.MOVE_PIC); val s = pic(NodeData.STRAIN_PIC)
        // (the middle of the byte is none; without a picture nothing is scaled by 0)
        fun both(v: Int, most: Int) = ir.mul(ir.div(ir.sub(ir.mul(v, c(255f)), c(128f)), c(127f)), most)
        val rx = ir.div(ir.sub(px, ir.add(b(NodeBuiltin.BL), ir.mul(b(NodeBuiltin.BW), c(0.5f)))), unit)
        val ry = ir.div(ir.sub(py, ir.add(b(NodeBuiltin.BT), ir.mul(b(NodeBuiltin.BH), c(0.5f)))), unit)
        val x = ir.add(both(m.x, d(0)), ir.add(d(3), ir.sub(ir.mul(rx, d(6)), ir.mul(ry, d(5)))))
        val y = ir.add(both(m.y, d(0)), ir.add(d(4), ir.add(ir.mul(ry, d(6)), ir.mul(rx, d(5)))))
        return At(x, y, ir.len2(x, y), ir.mul(s.x, d(1)), ir.mul(s.y, d(2)))
    }

    val defs: List<NodeDef> = with(NodeDsl) {
        listOf(
            NodeDef(
                DATA, "Stretch & speed", NodeCat.INPUT,
                "What this element's bones and their Grid physics do to its picture at every pixel. Move / Speed: how far that place moved over the Window (element units). Stretch: 0 as it is, 1 = pulled to twice its length. " +
                    "Squeeze: 0 as it is, 1 = pressed flat. Top …: the most there is anywhere on the element now, one number for the whole picture. " +
                    "Element's motion too: the element's own way, turn and growth count as movement. It fits the picture before or after the Bones effect, wherever its effect stands.",
                emptyList(),
                listOf(
                    vOut("move", "Move"), fOut("speed", "Speed"), fOut("stretch", "Stretch"), fOut("squeeze", "Squeeze"),
                    fOut("topspeed", "Top speed"), fOut("topstretch", "Top stretch"), fOut("topsqueeze", "Top squeeze"),
                ),
                listOf(choice("window", "Window", 1, *WINDOWS), toggle(OWN, "Element's motion too", false)),
            ) {
                val at by lazy { warpAt() }
                out("move") { ir.vec(at.x, at.y) }
                outF("speed") { at.speed }
                outF("stretch") { at.stretch }
                outF("squeeze") { at.squeeze }
                listOf("topspeed", "topstretch", "topsqueeze").forEachIndexed { i, k -> outF(k) { ir.input(InSrc.Data(node.id, 7 + i)) } }
            },
            NodeDef(
                FX, "Moved & stretched", NodeCat.FILTER, "The effects of Moved & stretched.",
                listOf(iIn(), fIn("sens", "Sensitivity", 1f), fIn("amount", "Strength", 1f), fIn("size", "Size", 0.5f), fIn("extra", "Extra", 0.5f), cIn("c1", "Color", 0xFFFFFFFF), cIn("c2", "Second color", 0xFFFFFFFF)),
                listOf(cOut("color", "Color")),
                listOf(choice("kind", "Kind", 0, *WarpFx.TYPES.map { it.name }.toTypedArray()), choice("react", "Reacts to", 0, *REACTS.toTypedArray()), toggle("flag", "Flag", false),
                    choice("window", "Window", 1, *WINDOWS), toggle(OWN, "Element's motion too", true)),
                old = true,
            ) { out("color") { with(EffectNodes) { draw(WarpFx.TYPES[prop("kind")]) } } },
        )
    }

    /** One of the effects at this pixel. */
    private fun NB.draw(kind: EffectType): V = with(EffectNodes) {
        val im = img("image"); val at = warpAt(); val sens = f("sens"); val amount = f("amount"); val size = f("size"); val extra = f("extra")
        fun level(v: Int, k: Float) = ir.clamp01(ir.mul(ir.mul(v, sens), c(k)))
        val fast by lazy { level(at.speed, 4f) }; val long by lazy { level(at.stretch, 3f) }; val flat by lazy { level(at.squeeze, 3f) }
        val much by lazy { when (prop("react")) { 0 -> fast; 1 -> long; 2 -> flat; 3 -> ir.max(long, flat); else -> ir.max(fast, ir.max(long, flat)) } }
        // the way this place came, [k] times as long, never further than MOST
        fun way(k: Int): Pair<Int, Int> {
            val s = ir.mul(ir.mul(k, sens), ir.min(c(1f), ir.div(c(MOST), ir.max(ir.mul(ir.mul(at.speed, k), sens), c(1e-5f)))))
            return ir.mul(ir.mul(at.x, s), unit) to ir.mul(ir.mul(at.y, s), unit)
        }
        fun from(x: Int, y: Int, t: Int) = at(im, ir.sub(px, ir.mul(x, t)), ir.sub(py, ir.mul(y, t)))
        fun mixed(a: V, b: V, t: Int) = V(ir.mix(a.x, b.x, t), ir.mix(a.y, b.y, t), ir.mix(a.z, b.z, t), ir.mix(a.w, b.w, t))
        val o by lazy { obj() }
        val p = at(im, px, py)
        when (kind) {
            EffectType.MOVE_BLUR -> {
                val (wx, wy) = way(ir.mul(amount, c(1.5f))); val n = 13
                straight(times4(sum((0 until n).map { from(wx, wy, c(it / (n - 1f) - if (prop("flag") == 1) 0f else 0.5f)) }), c(1f / n)))
            }
            EffectType.MOVE_STREAKS -> {
                val (wx, wy) = way(ir.mul(amount, c(4f)))
                // streaks beside each other, each of its own length
                val l = ir.max(at.speed, c(1e-5f))
                val across = ir.div(ir.sub(ir.mul(o.x, at.y), ir.mul(o.y, at.x)), l)
                val own = ir.vnoise(ir.div(across, ir.mul(ir.max(size, c(0.02f)), c(0.06f))), c(3f), seed)
                var best = times4(p, c(1f)); val n = 12
                for (i in 1..n) {
                    val t = i / n.toFloat()
                    val w = ir.mul(ir.clamp01(ir.mul(ir.sub(own, c(t)), c(6f))), ir.sub(c(1f), ir.mul(extra, c(t))))
                    val q = times4(from(wx, wy, c(t)), w)
                    // (under what is there already)
                    best = vadd4(best, times4(q, ir.sub(c(1f), ir.clamp01(best.w))))
                }
                straight(best)
            }
            EffectType.MOVE_SPLIT -> {
                val (wx, wy) = way(amount)
                val a = from(wx, wy, c(0.5f)); val z = from(wx, wy, c(-0.5f))
                straight(V(a.x, p.y, z.z, ir.max(p.w, ir.max(a.w, z.w))))
            }
            EffectType.MOVE_GLOW -> {
                val s = straight(p); val lo = v("c1"); val hi = v("c2")
                val edge = ir.mul(much, much); val k = ir.mul(much, amount)
                // Extra: how white-hot the quickest are
                fun ch(v: Int, a: Int, b: Int) = ir.add(v, ir.mul(k, ir.add(ir.mix(a, b, edge), ir.mul(edge, extra))))
                V(ir.clamp01(ch(s.x, lo.x, hi.x)), ir.clamp01(ch(s.y, lo.y, hi.y)), ir.clamp01(ch(s.z, lo.z, hi.z)), s.w)
            }
            EffectType.MOVE_FADE -> {
                val s = straight(p)
                // in grains (Extra) or evenly
                val g = ir.vnoise(ir.mul(o.x, ir.div(c(6f), ir.max(size, c(0.02f)))), ir.mul(o.y, ir.div(c(6f), ir.max(size, c(0.02f)))), seed)
                val k = ir.mul(much, amount)
                val grain = ir.clamp01(ir.mul(ir.sub(ir.add(g, c(0.02f)), ir.sub(ir.mul(k, c(1.1f)), c(0.05f))), c(12f)))
                V(s.x, s.y, s.z, ir.mul(s.w, ir.mix(ir.sub(c(1f), k), grain, extra)))
            }
            EffectType.STRAIN_COLORS -> {
                val s = straight(p); val a = v("c1"); val z = v("c2")
                val t = if (prop("flag") == 1) ir.add(c(0.35f), ir.mul(lum(s), c(0.9f))) else c(1f)
                fun ch(v: Int, l: Int, q: Int) = ir.clamp01(ir.mix(ir.mix(v, ir.mul(l, t), ir.mul(long, amount)), ir.mul(q, t), ir.mul(flat, amount)))
                V(ch(s.x, a.x, z.x), ch(s.y, a.y, z.y), ch(s.z, a.z, z.z), s.w)
            }
            EffectType.STRAIN_WRINKLES -> {
                val s = straight(p)
                val q = ir.div(c(5f), ir.max(size, c(0.02f)))
                // folds: where a slow noise goes through its middle; pulled long ones are smooth and shine
                val n = ir.vnoise(ir.add(ir.mul(o.x, q), ir.mul(ir.vnoise(ir.mul(o.y, q), ir.mul(o.x, q), c(7f)), c(2f))), ir.mul(o.y, ir.mul(q, c(2.2f))), c(11f))
                val fold = ir.sub(c(1f), ir.clamp01(ir.mul(ir.abs(ir.sub(n, c(0.5f))), c(6f))))
                val lit = ir.clamp01(ir.mul(ir.sub(n, c(0.56f)), c(4f)))
                val dark = ir.mul(ir.mul(fold, flat), amount)
                val shine = ir.add(ir.mul(ir.mul(lit, flat), ir.mul(amount, c(0.35f))), ir.mul(ir.mul(long, extra), c(0.5f)))
                fun ch(v: Int) = ir.clamp01(ir.add(ir.mul(v, ir.sub(c(1f), ir.mul(dark, c(0.8f)))), shine))
                V(ch(s.x), ch(s.y), ch(s.z), s.w)
            }
            else -> {
                val s = straight(p); val e = v("c1")
                val q = ir.div(c(5f), ir.max(size, c(0.02f)))
                val n = ir.add(ir.mul(ir.vnoise(ir.mul(o.x, q), ir.mul(o.y, q), seed), c(0.7f)), ir.mul(ir.vnoise(ir.mul(o.x, ir.mul(q, c(2.7f))), ir.mul(o.y, ir.mul(q, c(2.7f))), c(5f)), c(0.3f)))
                // open where there is more pull than the noise holds, its rim in a color of its own
                val k = ir.sub(ir.mul(ir.mul(much, amount), c(1.05f)), n)
                val hole = ir.clamp01(ir.add(ir.mul(k, c(25f)), c(0.5f)))
                val rim = ir.mul(ir.clamp01(ir.div(ir.add(k, ir.mul(extra, c(0.2f))), ir.max(ir.mul(extra, c(0.2f)), c(1e-3f)))), ir.gt(extra, c(0.001f)))
                val some = ir.mul(rim, ir.mul(e.w, ir.gt(much, c(0.02f))))
                V(ir.mix(s.x, e.x, some), ir.mix(s.y, e.y, some), ir.mix(s.z, e.z, some), ir.mul(s.w, ir.sub(c(1f), hole)))
            }
        }
    }

    private fun NB.lum(a: V) = ir.lum(a)
}

/** The effects that go by how the picture is moved, stretched and squeezed ([WarpNodes]). */
object WarpFx {
    /** In the order of the node's "kind". */
    val TYPES = listOf(
        EffectType.MOVE_BLUR, EffectType.MOVE_STREAKS, EffectType.MOVE_SPLIT, EffectType.MOVE_GLOW, EffectType.MOVE_FADE,
        EffectType.STRAIN_COLORS, EffectType.STRAIN_WRINKLES, EffectType.STRAIN_TEAR,
    )
    /** Those that move the picture ([WarpNodes.MOST]). */
    private val MOVES = TYPES.take(3).toSet()

    fun has(type: EffectType) = type in KNOWN
    private val KNOWN = java.util.EnumSet.copyOf(TYPES)
    fun reach(m: Effect, half: Float) = if (m.type in MOVES) WarpNodes.MOST * 2f * half else 0f

    private fun f(key: String, label: String, def: Float, max: Float = 1f) = ParamSpec(key, label, 0f, max, def)
    private fun sens() = ParamSpec("sens", "Sensitivity", 0.1f, 4f, 1f, format = "%.1f×")
    private fun react(def: Int) = ParamSpec("react", "Reacts to", 0f, WarpNodes.REACTS.size - 1f, def.toFloat(), ParamKind.CHOICE, WarpNodes.REACTS)
    private val moved = listOf(
        ParamSpec("window", "Movement over", 0f, 3f, 1f, ParamKind.CHOICE, WarpNodes.WINDOWS.toList()),
        ParamSpec(WarpNodes.OWN, "Element's motion too", 0f, 1f, 1f, ParamKind.BOOL),
    )
    private fun c(key: String, label: String, v: Long) = ColorSpec(key, label, v.toInt())
    private const val BY = " Goes by the element's bones and Grid physics, place by place."

    val specs: List<EffectSpec> = listOf(
        EffectSpec(EffectType.MOVE_BLUR, "Blur what moves", EffectGroup.DISTORT, listOf(f("amount", "Length", 0.6f, 2f), sens(), ParamSpec("flag", "Only behind", 0f, 1f, 0f, ParamKind.BOOL)) + moved,
            blend = ModBlend.REPLACE, description = "Every place is blurred along its own way: a waving arm smears, the body stays sharp.$BY"),
        EffectSpec(EffectType.MOVE_STREAKS, "Streaks behind", EffectGroup.DISTORT, listOf(f("amount", "Length", 0.6f, 2f), sens(), ParamSpec("size", "Streak width", 0.05f, 1f, 0.4f), f("extra", "Fade", 0.7f)) + moved,
            blend = ModBlend.REPLACE, description = "What moves fast pulls streaks of its own colors behind it.$BY"),
        EffectSpec(EffectType.MOVE_SPLIT, "Colors split by speed", EffectGroup.DISTORT, listOf(f("amount", "Split", 0.7f, 2f), sens()) + moved,
            blend = ModBlend.REPLACE, description = "Red and blue come apart along the way of each place, more the faster it is.$BY"),
        EffectSpec(EffectType.MOVE_GLOW, "Glow by movement", EffectGroup.LIGHT, listOf(react(0), f("amount", "Strength", 0.8f, 2f), sens(), f("extra", "White-hot", 0.3f)) + moved,
            listOf(c("c1", "A little", 0xFF2A6BFF), c("c2", "A lot", 0xFF62F3FF)), blend = ModBlend.REPLACE, description = "Lights up where the picture moves, stretches or is squeezed.$BY"),
        EffectSpec(EffectType.MOVE_FADE, "Fade by movement", EffectGroup.DISTORT, listOf(react(0), f("amount", "Strength", 0.8f), sens(), f("extra", "In grains", 0f), ParamSpec("size", "Grain size", 0.05f, 1f, 0.2f, visible = { k -> k("extra") > 0f })) + moved,
            blend = ModBlend.REPLACE, description = "Gets see-through where it moves, stretches or is squeezed, evenly or in grains.$BY"),
        EffectSpec(EffectType.STRAIN_COLORS, "Stretch & squeeze colors", EffectGroup.COLOR, listOf(f("amount", "Strength", 0.8f), sens(), ParamSpec("flag", "Keep light and dark", 0f, 1f, 1f, ParamKind.BOOL)),
            listOf(c("c1", "Stretched", 0xFFFF5A3C), c("c2", "Squeezed", 0xFF3D7BFF)), blend = ModBlend.REPLACE, description = "One color where the picture is pulled long, another where it is pressed together.$BY"),
        EffectSpec(EffectType.STRAIN_WRINKLES, "Wrinkles & shine", EffectGroup.STYLIZE, listOf(f("amount", "Wrinkles", 0.7f), sens(), ParamSpec("size", "Fold size", 0.05f, 1f, 0.3f), f("extra", "Shine where pulled", 0.5f)),
            blend = ModBlend.REPLACE, description = "Folds where the picture is squeezed, smooth and shiny where it is pulled: cloth, skin, rubber.$BY"),
        EffectSpec(EffectType.STRAIN_TEAR, "Tears open", EffectGroup.STYLIZE, listOf(react(1), f("amount", "Strength", 0.8f), sens(), ParamSpec("size", "Hole size", 0.05f, 1f, 0.35f), f("extra", "Rim", 0.4f)) + moved,
            listOf(c("c1", "Rim", 0xFF3A1E14)), blend = ModBlend.REPLACE, description = "Holes open where it is stretched too far and close again when it lets go.$BY"),
    )

    private val GRAPH = NodeGraph(listOf(GNode("w", WarpNodes.FX), GNode("o", NodeLib.OUTPUT)), listOf(GLink("w", "color", "o", "color")))

    /** [m], one of [TYPES], as the Node effect that draws it. */
    fun nodes(m: Effect): Effect = m.copy(
        type = EffectType.NODE_FX, text = "", graph = GRAPH,
        params = m.spec.params.associate { NodeGraph.key("w", it.key) to m.p(it.key) } + (NodeGraph.key("w", "kind") to TYPES.indexOf(m.type).toFloat()) +
            (m.params[WarpNodes.POSED]?.let { mapOf(NodeGraph.key("w", WarpNodes.POSED) to it) } ?: emptyMap()),
        colors = m.spec.colors.associate { NodeGraph.key("w", it.key) to m.c(it.key) },
    )

    private fun reads(m: Effect): Boolean = has(m.type) || m.graph?.nodes.orEmpty().any { n -> n.type == WarpNodes.DATA || n.mods.any(::reads) }

    /** [e] with what its effects that read the bones have to know about the Bones effect: none is on, or they come before or after it. */
    internal fun posed(e: Element): Element {
        if (e.mods.none { it.on && reads(it) }) return e
        val at = e.mods.indexOfFirst { it.type == EffectType.BEND && it.on && it.opacity > 0f }
        fun told(m: Effect, v: Float): Effect = when {
            has(m.type) -> m.copy(params = m.params + (WarpNodes.POSED to v))
            m.graph == null || !reads(m) -> m
            else -> m.copy(
                params = m.params + m.graph.nodes.filter { it.type == WarpNodes.DATA }.associate { NodeGraph.key(it.id, WarpNodes.POSED) to v },
                graph = if (m.graph.nodes.none { it.mods.any(::reads) }) m.graph else m.graph.copy(nodes = m.graph.nodes.map { n -> if (n.mods.isEmpty()) n else n.copy(mods = n.mods.map { told(it, v) }) }),
            )
        }
        return e.copy(mods = e.mods.mapIndexed { k, m -> told(m, (if (at < 0) WarpMap.NOT else if (k > at) WarpMap.BENT else WarpMap.REST).toFloat()) })
    }

    internal fun used(doc: AnimDoc) = doc.elements.any { e -> e.mods.any(::reads) }
}
