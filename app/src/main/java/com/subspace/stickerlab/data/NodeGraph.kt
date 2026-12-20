package com.subspace.stickerlab.data

import kotlinx.serialization.Serializable

/**
 * The graph of a Node effect ([ModType.NODE_FX], see docs/node-effects.md): nodes and the links
 * between their sockets. Only the structure lives here; every value of a node (its unlinked
 * inputs and its settings) is kept in the effect's own values ([VisualMod.params] /
 * [VisualMod.colors]) under "<node id>.<key>" ([key]), so links, keyframes, drivers, input fields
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
) {
    fun node(id: String?): GNode? = nodes.firstOrNull { it.id == id }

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

    /** Whether [to] is reached going downstream from [from] (a link from [to] to [from] would close a loop). */
    fun reaches(from: String, to: String): Boolean {
        val seen = HashSet<String>()
        val todo = ArrayDeque(listOf(from))
        while (todo.isNotEmpty()) {
            val n = todo.removeFirst()
            if (n == to) return true
            if (!seen.add(n)) continue
            links.filter { it.from == n }.forEach { todo += it.to }
        }
        return false
    }

    fun without(nodeId: String): NodeGraph = copy(
        nodes = nodes.filterNot { it.id == nodeId },
        links = links.filterNot { it.from == nodeId || it.to == nodeId },
        view = view?.takeIf { it != nodeId },
        exposed = exposed.filterNot { it.startsWith("$nodeId.") },
    )

    /** With node [nodeId]'s effect stack set to [mods] (an Effect stack node). */
    fun withNodeMods(nodeId: String, mods: List<VisualMod>): NodeGraph =
        copy(nodes = nodes.map { if (it.id == nodeId) it.copy(mods = mods) else it })

    /** The effects inside this graph's Effect stack nodes (not muted), in node order. */
    fun innerMods(): List<VisualMod> = nodes.filter { !it.muted }.flatMap { it.mods }

    /** With value [key] shown in the Effects tab ([on]) or not. */
    fun withExposed(key: String, on: Boolean): NodeGraph =
        copy(exposed = if (on) (if (key in exposed) exposed else exposed + key) else exposed - key)

    companion object {
        /** The key of value [socket] of node [node] in the effect's values. */
        fun key(node: String, socket: String) = "$node.$socket"

        /** [m] without the values of node [node] (after it was deleted). */
        fun dropValues(m: VisualMod, node: String): VisualMod {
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
     * Effect stack node: its effects, run in order on the image coming in (as an element's
     * effects run on its layer). Each keeps its own values; empty = the image passes as it is.
     */
    val mods: List<VisualMod> = emptyList(),
)

/** Output [out] of node [from] into input [input] of node [to]. */
@Serializable
data class GLink(val from: String, val out: String, val to: String, val input: String)

/** The graph and values a new Node effect starts with (a slowly swirling color shimmer), and its spec. */
object NodeDefaults {
    val graph = NodeGraph(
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

    val params: Map<String, Float> = mapOf(
        "n2.scale" to 2.5f, "n2.detail" to 3f, "n2.loops" to 1f,
        "n3.n" to 3f, "n3.s0" to 0f, "n3.s1" to 0.5f, "n3.s2" to 1f,
        "n4.blend" to 8f, "n4.fac" to 0.75f,
    )

    val colors: Map<String, Int> = mapOf("n3.c0" to 0xFF5B2CFF.toInt(), "n3.c1" to 0xFFFF4FA3.toInt(), "n3.c2" to 0xFFFFD25A.toInt())

    /** [m] (a new Node effect) with the starting graph and values. */
    fun apply(m: VisualMod): VisualMod = m.copy(graph = graph, params = params + m.params, colors = colors + m.colors)

    /** A ready-made graph (the built-in Node effect prefabs, [Prefabs.BUILT_IN]). */
    class Preset(val name: String, val description: String, val graph: NodeGraph, val params: Map<String, Float>, val colors: Map<String, Int> = emptyMap()) {
        fun mod(): VisualMod = VisualMod.create(ModType.NODE_FX).copy(graph = graph, params = params, colors = colors)
    }

    val presets: List<Preset> by lazy {
        listOf(
            Preset("Color shimmer", "A slowly swirling noise in three colors, laid over the element.", graph, params, colors),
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

    val spec = ModSpec(
        ModType.NODE_FX, "Node effect", ModGroup.STYLIZE, emptyList(), emptyList(), null, ModBlend.REPLACE, false, null,
        "Your own effect, built from nodes like Blender's: textures, colors, math, blurs and other pictures, wired together (Edit nodes).",
    )
}
