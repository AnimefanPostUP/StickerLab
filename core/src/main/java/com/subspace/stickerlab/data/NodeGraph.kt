package com.subspace.stickerlab.data

import kotlinx.serialization.Serializable

/**
 * The graph of a Node effect ([EffectType.NODE_FX], see docs/node-effects.md): nodes and the links
 * between their sockets. Only the structure lives here; every value of a node (its unlinked
 * inputs and its settings) is kept in the effect's own values ([Effect.params] /
 * [Effect.colors]) under "<node id>.<key>" ([key]), so links, drivers, global values
 * and copy / paste work on them like on any other effect setting.
 */
@Serializable
data class NodeGraph(
    val nodes: List<GNode> = emptyList(),
    val links: List<GLink> = emptyList(),
    /** The node whose first output is shown instead of the Output node (the editor's Preview); null = the Output. */
    val view: String? = null,
    /**
     * Values shown in the Effects tab too (the effect's own settings, like a Blender group's
     * inputs): value keys ([key]) of unlinked inputs, a vector's parts as "<key>.x" / "<key>.y".
     */
    val exposed: List<String> = emptyList(),
    /** Packed nodes ([GNode.group]): each group a card of its own with ports (see [GGroup]); only a view, the links stay as they are. */
    val groups: List<GGroup> = emptyList(),
    /** How the editor draws wires: [WIRE_ROUNDED] (orthogonal, rounded corners), [WIRE_CURVED], [WIRE_STRAIGHT] or [WIRE_DIAGONAL]. */
    val lineStyle: Int = WIRE_ROUNDED,
    /** Orthogonal wires: their upright part slants by this many degrees off upright where there is room (0 = always upright). */
    val wireSlope: Float = 20f,
    /** Wires in one neutral color instead of their type's. */
    val plainWires: Boolean = false,
) {
    /** What the compiled plans need of this graph, worked out once ([com.subspace.stickerlab.anim.NodePlans]); not part of the graph. */
    @kotlinx.serialization.Transient
    @Volatile
    internal var planMemo: Any? = null

    fun node(id: String?): GNode? = nodes.firstOrNull { it.id == id }

    fun group(id: String?): GGroup? = groups.firstOrNull { it.id == id }

    /** Whether node [id] is packed into group [g], at any depth. */
    fun inGroup(id: String, g: String): Boolean {
        var cur = node(id)?.group
        var d = 0
        while (cur != null && d++ < 32) { if (cur == g) return true; cur = group(cur)?.parent }
        return false
    }

    /** Whether group [child] lies in group [g] (or is it), at any depth. */
    fun groupIn(child: String, g: String): Boolean {
        var cur: String? = child
        var d = 0
        while (cur != null && d++ < 32) { if (cur == g) return true; cur = group(cur)?.parent }
        return false
    }

    /**
     * What stands for node [id] when the editor shows [scope] (null = the top): the node itself,
     * the group card it is packed in, or null when it is not inside [scope] at all.
     */
    fun shownAs(id: String, scope: String?): String? {
        var item = id
        var cur = node(id)?.group
        var d = 0
        while (d++ < 32) {
            if (cur == scope) return item
            if (cur == null) return null
            item = cur
            cur = group(cur)?.parent
        }
        return null
    }

    /** A group id not used yet. */
    fun newGroupId(): String {
        var i = groups.size + 1
        while (groups.any { it.id == "g$i" }) i++
        return "g$i"
    }

    /** The link into [node]'s input [input], if any. */
    fun linkInto(node: String, input: String): GLink? = links.lastOrNull { it.to == node && it.input == input }

    /** A node id not used yet. */
    fun newId(): String {
        var i = nodes.size + 1
        while (nodes.any { it.id == "n$i" }) i++
        return "n$i"
    }

    /** With [l] (the input's old link replaced); unchanged when it would make a loop. */
    fun withLink(l: GLink): NodeGraph {
        if (l.from == l.to || reaches(l.to, l.from)) return this
        return copy(links = links.filterNot { it.to == l.to && it.input == l.input } + l)
    }

    /**
     * Whether [to] is reached going downstream from [from] (a link from [to] to [from] would close
     * a loop). A Jump In leads on to the Jump Outs of its name.
     */
    fun reaches(from: String, to: String): Boolean {
        val seen = HashSet<String>()
        val todo = ArrayDeque(listOf(from))
        while (todo.isNotEmpty()) {
            val n = todo.removeFirst()
            if (n == to) return true
            if (!seen.add(n)) continue
            links.filter { it.from == n }.forEach { todo += it.to }
            node(n)?.takeIf { it.type == JUMP_IN }?.let { j -> nodes.filter { it.type == JUMP_OUT && it.ref == j.ref }.forEach { todo += it.id } }
        }
        return false
    }

    fun without(nodeId: String): NodeGraph = copy(
        nodes = nodes.filterNot { it.id == nodeId },
        links = links.filterNot { it.from == nodeId || it.to == nodeId },
        view = view?.takeIf { it != nodeId },
        exposed = exposed.filterNot { it.startsWith("$nodeId.") },
    ).tidyGroups()

    /** Without group [id], its nodes and the groups inside it. */
    fun withoutGroup(id: String): NodeGraph {
        val gone = nodes.filter { inGroup(it.id, id) }.map { it.id }.toSet()
        return copy(
            nodes = nodes.filterNot { it.id in gone },
            links = links.filterNot { it.from in gone || it.to in gone },
            view = view?.takeIf { it !in gone },
            exposed = exposed.filterNot { it.substringBefore('.') in gone },
            groups = groups.filterNot { groupIn(it.id, id) },
        ).tidyGroups()
    }

    /** The nodes packed into group [g], at any depth. */
    fun members(g: String): Set<String> = nodes.filter { inGroup(it.id, g) }.map { it.id }.toSet()

    /**
     * Nodes [nodeIds] and groups [groupIds] (all shown in [scope]) packed into a new group [id]
     * named [name] at [x], [y]: links coming in become its inputs (one per output they come from),
     * links going out its outputs. Nothing about what the graph draws changes.
     */
    fun pack(id: String, name: String, nodeIds: Set<String>, groupIds: Set<String>, scope: String?, x: Float, y: Float, inAt: Pair<Float, Float>, outAt: Pair<Float, Float>): NodeGraph {
        val g0 = copy(
            nodes = nodes.map { if (it.id in nodeIds) it.copy(group = id) else it },
            groups = groups.map { if (it.id in groupIds) it.copy(parent = id) else it } + GGroup(id, name, x, y, parent = scope, inX = inAt.first, inY = inAt.second, outX = outAt.first, outY = outAt.second),
        )
        // the ports the groups packed had keep their order first
        val inner = groupIds.mapNotNull { group(it) }
        val ins = inner.flatMap { it.ins }.map { it.copy(key = "") }
        val outs = inner.flatMap { it.outs }.map { it.copy(key = "") }
        return g0.copy(groups = g0.groups.map { if (it.id == id) it.copy(ins = ins.distinctBy { p -> p.targets }, outs = outs.distinctBy { p -> p.targets }) else it }).tidyGroups()
    }

    /** Group [id] taken apart: its nodes and groups back into the group (or top) it was in. */
    fun unpack(id: String): NodeGraph {
        val gr = group(id) ?: return this
        return copy(
            nodes = nodes.map { if (it.group == id) it.copy(group = gr.parent) else it },
            groups = groups.filterNot { it.id == id }.map { if (it.parent == id) it.copy(parent = gr.parent) else it },
        ).tidyGroups()
    }

    /**
     * Every group's ports made to fit its links: an input for each output outside feeding nodes
     * inside (their inputs as its targets), an output for each output inside read outside; ports
     * that point at nodes no longer inside go, the user's other ports stay (inputs with their own
     * values), keys given to new ports.
     */
    fun tidyGroups(): NodeGraph {
        if (groups.isEmpty()) return if (nodes.any { it.group != null }) copy(nodes = nodes.map { it.copy(group = null) }) else this
        val ids = groups.map { it.id }.toSet()
        var ns = nodes
        if (ns.any { it.group != null && it.group !in ids }) ns = ns.map { if (it.group != null && it.group !in ids) it.copy(group = null) else it }
        val gs0 = groups.map { if (it.parent != null && it.parent !in ids) it.copy(parent = null) else it }
        val base = copy(nodes = ns, groups = gs0)
        val gs = gs0.map { gr ->
            val inside = base.members(gr.id)
            var ins = gr.ins.map { p -> p.copy(targets = p.targets.filter { it.node in inside }) }.filter { it.targets.isNotEmpty() }
            var outs = gr.outs.filter { p -> p.targets.all { it.node in inside } && p.targets.isNotEmpty() }
            for (l in base.links) {
                if (l.to in inside && l.from !in inside) {
                    val t = GRef(l.to, l.input)
                    if (ins.none { t in it.targets }) {
                        // with the other inputs fed by the same output
                        val same = ins.indexOfFirst { p -> p.targets.any { r -> base.links.any { it.to == r.node && it.input == r.key && it.from == l.from && it.out == l.out } } }
                        ins = if (same >= 0) ins.mapIndexed { i, p -> if (i == same) p.copy(targets = p.targets + t) else p } else ins + GPort("", "", listOf(t))
                    }
                }
                if (l.from in inside && l.to !in inside) {
                    val r = GRef(l.from, l.out)
                    if (outs.none { r in it.targets }) outs = outs + GPort("", "", listOf(r))
                }
            }
            fun keyed(ps: List<GPort>, pre: String): List<GPort> {
                val used = ps.map { it.key }.filter { it.isNotEmpty() }.toMutableSet()
                var i = 1
                return ps.map { p ->
                    if (p.key.isNotEmpty()) p else {
                        while ("$pre$i" in used) i++
                        used += "$pre$i"
                        p.copy(key = "$pre$i")
                    }
                }
            }
            gr.copy(ins = keyed(ins, "i"), outs = keyed(outs, "o"))
        }
        return if (gs == groups && ns === nodes) this else copy(nodes = ns, groups = gs)
    }

    /** With node [nodeId]'s effect stack set to [mods] (an Effects node). */
    fun withNodeMods(nodeId: String, mods: List<Effect>): NodeGraph =
        copy(nodes = nodes.map { if (it.id == nodeId) it.copy(mods = mods) else it })

    /** The effects inside this graph's Effects nodes (not muted), in node order. */
    fun innerMods(): List<Effect> = nodes.filter { !it.muted }.flatMap { it.mods }

    /** With value [key] shown in the Effects tab ([on]) or not. */
    fun withExposed(key: String, on: Boolean): NodeGraph =
        copy(exposed = if (on) (if (key in exposed) exposed else exposed + key) else exposed - key)

    /** The shape link [l] is drawn in: its own, else the graph's. */
    fun styleOf(l: GLink): Int = if (l.style in WIRE_ROUNDED..WIRE_DIAGONAL) l.style else lineStyle

    companion object {
        const val WIRE_ROUNDED = 0
        const val WIRE_CURVED = 1
        const val WIRE_STRAIGHT = 2
        /** Straight from socket to socket where that is short, not too steep and free of cards; else a curve, around the cards in its way. */
        const val WIRE_DIAGONAL = 3
        /** The shapes' names, by their number. */
        val WIRE_NAMES = listOf("Rounded", "Curved", "Straight", "Diagonal")
        /** In [GNode.ints]: this prefix + a vector input's key = the input is set as one number (x = y = z). */
        const val SINGLE = "one:"
        /** In [GNode.ints]: these prefixes + a vector input's key = it has 3 or 4 values; neither: 2 ([com.subspace.stickerlab.anim.NodeWidths]). */
        const val VEC3 = "v3:"
        const val VEC4 = "v4:"

        /** Node types the graph itself knows (wireless links: a Jump Out gives what its Jump In of the same [GNode.ref] gets). */
        const val JUMP_IN = "jump_in"
        const val JUMP_OUT = "jump_out"

        /** The key of value [socket] of node [node] in the effect's values. */
        fun key(node: String, socket: String) = "$node.$socket"

        /** [m] without the values of node [node] (after it was deleted). */
        fun dropValues(m: Effect, node: String): Effect {
            val pre = "$node."
            return m.copy(params = m.params.filterKeys { !it.startsWith(pre) }, colors = m.colors.filterKeys { !it.startsWith(pre) })
        }
    }
}

/** A node: its kind ([type], a [com.subspace.stickerlab.anim.NodeLib] id, kept forever), place on the canvas (dp) and flags. */
@Serializable
data class GNode(
    val id: String,
    val type: String,
    val x: Float = 0f,
    val y: Float = 0f,
    /** Shown with its header only. */
    val collapsed: Boolean = false,
    /** Passes its first input through (Blender's mute). */
    val muted: Boolean = false,
    /** A reference the node needs (Picture: the element whose picture it reads). */
    val ref: String = "",
    /**
     * Effects node: its effects, run in order on the image coming in (as an element's
     * effects run on its layer). Each keeps its own values; empty = the image passes as it is.
     */
    val mods: List<Effect> = emptyList(),
    /** The group it is packed in ([GGroup]); null = not packed. */
    val group: String? = null,
    /**
     * Extra sockets: every input also on the card's top edge, every output on its bottom edge
     * (beside the side ones). Off again: wires on them stay saved and show at the side sockets.
     */
    val ports: Boolean = false,
    /** Number inputs switched to whole numbers (true) or to fractions (false) (a switch in the card's settings panel, "Whole numbers"); missing: by the input's own step. */
    val ints: Map<String, Boolean> = emptyMap(),
    /**
     * Math node: its operations, by id, run first to last on the value coming in ("" = the node's
     * own first one, with the plain keys op, clamp, b, c; another's keys end in "~id"). Empty: just
     * the first one.
     */
    val steps: List<String> = emptyList(),
    /**
     * What the card's top, left and bottom edges hold ([NodeSides]): 'i' inputs, 'o' outputs,
     * '-' nothing (the right edge: always the outputs). Empty: from [ports].
     */
    val sides: String = "",
    /** Motions node: its motions (as an element's Motion tab), read each frame; null = none yet. */
    val motion: MotionSettings? = null,
    /**
     * Effects node: values of its effects driven from the graph, as "<effect id>~<value key>".
     * Each is an input socket (0 = the effect's own value, 1 = its "to" value), per pixel when a
     * field is linked (com.subspace.stickerlab.anim.EffectDrives).
     */
    val drive: List<String> = emptyList(),
    /** Shader node: its GLSL / HLSL source (docs/shader-import.md); its uniforms are the node's inputs. */
    val shader: ShaderDef? = null,
    /** The name the user gave it, shown instead of its kind's name ("" = the kind's own). */
    val name: String = "",
) {
    /** What the card is called: [name], or [kind] (its kind's name) when none was given. */
    fun title(kind: String): String = name.ifBlank { kind }
}

/**
 * Output [out] of node [from] into input [input] of node [to]. [lane]: where the editor runs the
 * wire's upright part (canvas dp; null = halfway).
 */
@Serializable
data class GLink(
    val from: String, val out: String, val to: String, val input: String, val lane: Float? = null,
    /** It leaves from the output's socket on the card's bottom edge ([GNode.ports]). */
    val outBottom: Boolean = false,
    /** It goes into the input's socket on the card's top edge ([GNode.ports]). */
    val inTop: Boolean = false,
    /** This wire's own shape ([NodeGraph.WIRE_ROUNDED] …); -1: the graph's ([NodeGraph.lineStyle]). */
    val style: Int = -1,
) {
    /** The same link, whatever its lane. */
    fun same(o: GLink) = from == o.from && out == o.out && to == o.to && input == o.input
}

/** A socket of a node: input or output [key] of node [node]. */
@Serializable
data class GRef(val node: String, val key: String)

/**
 * A socket of a group card. An input passes what is linked to it on to every input [targets]
 * inside (unlinked: they keep their own values, shown on the card); an output shows output
 * [targets] (one) inside. [label]: shown instead of the socket's own name when set.
 */
@Serializable
data class GPort(val key: String, val label: String = "", val targets: List<GRef> = emptyList())

/**
 * A group: nodes packed into one card ([GNode.group]), at [x], [y] in the scope it is in
 * ([parent], null = the top). Inside it, its inputs and outputs are the Group input and Group
 * output cards at [inX], [inY] / [outX], [outY].
 */
@Serializable
data class GGroup(
    val id: String,
    val name: String,
    val x: Float = 0f,
    val y: Float = 0f,
    val collapsed: Boolean = false,
    val parent: String? = null,
    val ins: List<GPort> = emptyList(),
    val outs: List<GPort> = emptyList(),
    val inX: Float = 0f,
    val inY: Float = 0f,
    val outX: Float = 0f,
    val outY: Float = 0f,
)

/** The graph a new Node effect starts with (just the element into the Output), and its spec. */
object NodeDefaults {
    val graph = NodeGraph(
        lineStyle = NodeGraph.WIRE_DIAGONAL,
        nodes = listOf(
            GNode("n1", "element", 20f, 40f),
            GNode("n2", "output", 260f, 40f),
        ),
        links = listOf(GLink("n1", "color", "n2", "color")),
    )

    val params: Map<String, Float> = emptyMap()

    val colors: Map<String, Int> = emptyMap()

    val shimmerGraph = NodeGraph(
        lineStyle = NodeGraph.WIRE_DIAGONAL,
        nodes = listOf(
            GNode("n1", "element", 20f, 30f),
            GNode("n2", "noise", 20f, 170f),
            GNode("n3", "color_ramp", 220f, 170f),
            GNode("n4", "mix_color", 420f, 40f),
            GNode("n5", "output", 620f, 60f),
        ),
        links = listOf(
            GLink("n2", "fac", "n3", "fac"),
            GLink("n1", "color", "n4", "a"),
            GLink("n3", "color", "n4", "b"),
            GLink("n4", "color", "n5", "color"),
        ),
    )

    val shimmerParams: Map<String, Float> = mapOf(
        "n2.scale" to 2.5f, "n2.detail" to 3f, "n2.loops" to 1f,
        "n3.n" to 3f, "n3.s0" to 0f, "n3.s1" to 0.5f, "n3.s2" to 1f,
        "n4.blend" to 8f, "n4.fac" to 0.75f,
    )

    val shimmerColors: Map<String, Int> = mapOf("n3.c0" to 0xFF5B2CFF.toInt(), "n3.c1" to 0xFFFF4FA3.toInt(), "n3.c2" to 0xFFFFD25A.toInt())

    /** [m] (a new Node effect) with the starting graph and values. */
    fun apply(m: Effect): Effect = m.copy(graph = graph, params = params + m.params, colors = colors + m.colors)

    /** A ready-made graph (the built-in Node effect prefabs, [Prefabs.BUILT_IN]). */
    class Preset(val name: String, val description: String, val graph: NodeGraph, val params: Map<String, Float>, val colors: Map<String, Int> = emptyMap()) {
        fun mod(): Effect = Effect.create(EffectType.NODE_FX).copy(graph = graph, params = params, colors = colors)
    }

    val presets: List<Preset> by lazy {
        listOf(
            Preset("Color shimmer", "A slowly swirling noise in three colors, laid over the element.", shimmerGraph, shimmerParams, shimmerColors),
            Preset(
                "Rainbow sweep", "Rainbow bands sweep across the element once per loop (Wave → Color ramp → Mix: Color).",
                NodeGraph(
                    nodes = listOf(
                        GNode("n1", "element", 20f, 30f),
                        GNode("n2", "wave", 20f, 170f),
                        GNode("n3", "color_ramp", 220f, 170f),
                        GNode("n4", "mix_color", 420f, 40f),
                        GNode("n5", "output", 620f, 60f),
                    ),
                    links = listOf(
                        GLink("n2", "fac", "n3", "fac"),
                        GLink("n1", "color", "n4", "a"),
                        GLink("n3", "color", "n4", "b"),
                        GLink("n4", "color", "n5", "color"),
                    ),
                    exposed = listOf("n4.fac", "n2.scale"),
                ),
                mapOf(
                    "n2.dir" to 2f, "n2.profile" to 1f, "n2.loops" to 1f, "n2.scale" to 0.6f,
                    "n3.n" to 7f, "n4.blend" to 17f, "n4.fac" to 0.7f,
                ) + (0 until 7).associate { "n3.s$it" to it / 6f },
                listOf(0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000)
                    .mapIndexed { i, c -> "n3.c$i" to c.toInt() }.toMap(),
            ),
            Preset(
                "Hue pixels", "The element in big pixels, its hues turning once around per loop (Pixelate → Hue / saturation / value, Hue from Time).",
                NodeGraph(
                    nodes = listOf(
                        GNode("n1", "pixelate", 20f, 30f),
                        GNode("n2", "time", 20f, 200f),
                        GNode("n3", "hsv", 230f, 40f),
                        GNode("n4", "output", 440f, 60f),
                    ),
                    links = listOf(
                        GLink("n1", "color", "n3", "color"),
                        GLink("n2", "time", "n3", "hue"),
                        GLink("n3", "color", "n4", "color"),
                    ),
                    exposed = listOf("n1.size", "n3.sat"),
                ),
                mapOf("n1.size" to 0.06f, "n3.sat" to 1.3f),
            ),
        )
    }

    val spec = EffectSpec(
        EffectType.NODE_FX, "Node effect", EffectGroup.STYLIZE, emptyList(), emptyList(), null, ModBlend.REPLACE, false, null,
        "Your own effect, built from nodes like Blender's: textures, colors, math, blurs and other pictures, wired together (Edit nodes).",
    )
}

/**
 * Where a card's sockets sit ([GNode.sides]): inputs on up to two edges (the first, in the order
 * left, top, bottom, is where they are; the second their extra sockets), outputs on the right and
 * on at most one more edge. Links on the extra sockets: [GLink.inTop] / [GLink.outBottom].
 */
object NodeSides {
    const val RIGHT = 0
    const val BOTTOM = 1
    const val TOP = 2
    const val LEFT = 3

    /** Index of the [GNode.sides] characters: top, left, bottom. */
    const val I_TOP = 0
    const val I_LEFT = 1
    const val I_BOTTOM = 2

    /** [n]'s edges: top, left, bottom. */
    fun of(n: GNode): String = n.sides.takeIf { it.length == 3 } ?: if (n.ports) "iio" else "-i-"

    /** The edges with inputs: where they are, then (if any) their extra sockets' edge. */
    fun inSides(s: String): List<Int> = buildList {
        if (s[I_LEFT] == 'i') add(LEFT)
        if (s[I_TOP] == 'i') add(TOP)
        if (s[I_BOTTOM] == 'i') add(BOTTOM)
    }.ifEmpty { listOf(LEFT) }

    /** The outputs' extra edge, if any. */
    fun outAlt(s: String): Int? = when {
        s[I_BOTTOM] == 'o' -> BOTTOM
        s[I_TOP] == 'o' -> TOP
        s[I_LEFT] == 'o' -> LEFT
        else -> null
    }

    /**
     * [s] with edge [i] set to [v]: one more output edge at most (another one goes off), inputs on
     * two edges at most, and always on one (else nothing changes).
     */
    fun set(s: String, i: Int, v: Char): String {
        val c = s.toCharArray()
        c[i] = v
        if (v == 'o') for (j in 0..2) if (j != i && c[j] == 'o') c[j] = '-'
        if (v == 'i' && c.count { it == 'i' } > 2) {
            val j = (0..2).firstOrNull { it != i && it != I_LEFT && c[it] == 'i' } ?: (0..2).first { it != i && c[it] == 'i' }
            c[j] = '-'
        }
        if (c.none { it == 'i' }) return s
        return String(c)
    }
}
