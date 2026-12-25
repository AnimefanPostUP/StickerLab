package com.subspace.stickerlab.data

import com.subspace.stickerlab.anim.CutShapes
import com.subspace.stickerlab.anim.NodeLib

/**
 * The Mask effect ([ModType.MASK]): cuts what its element shows so far to the shape (or the
 * brightness) of another picture: the layer behind it, its children, all layers below, a layer of
 * choice, a grab pass or a buffer. It runs as the Node effect [nodes]; the layers are read like
 * grab passes, under names of their own ([BEHIND], [CHILDREN], [BELOW], [PICKED]) that stand for
 * whole layers with all their effects ([layers]).
 */
object Masks {
    /** Names a Grab texture can read besides those of grab passes. Saved in projects: never rename. */
    const val BEHIND = "\u0001behind"
    const val CHILDREN = "\u0001children"
    const val BELOW = "\u0001below"
    const val PICKED = "\u0001layer:"

    const val SOURCE = "source"
    const val HIDE = "hide"
    const val FROM_BEHIND = 0
    const val FROM_CHILDREN = 1
    const val FROM_BELOW = 2
    const val FROM_PICKED = 3
    const val FROM_GRAB = 4
    const val FROM_BUFFER = 5

    /** The node that does it, for graphs too. */
    const val NODE = "mask"

    val BY = listOf("Shape", "Brightness", "Red", "Green", "Blue")

    val spec = ModSpec(
        ModType.MASK, "Mask", ModGroup.STYLIZE,
        listOf(
            ParamSpec(SOURCE, "Mask from", 0f, 5f, 0f, ParamKind.CHOICE, listOf("Layer behind", "Children", "All below", "Pick a layer", "Grab pass", "Buffer"), menu = true),
            ParamSpec(HIDE, "Hide the mask layer", 0f, 1f, 1f, ParamKind.BOOL, visible = { k -> k(SOURCE).let { it < 1.5f || it in 2.5f..3.5f } }),
            ParamSpec("by", "Use its", 0f, 4f, 0f, ParamKind.CHOICE, BY),
            ParamSpec("keep", "Keep", 0f, 1f, 0f, ParamKind.CHOICE, listOf("Inside", "Outside")),
            ParamSpec("amount", "Strength", 0f, 1f, 1f),
            ParamSpec("feather", "Feather", 0f, 0.3f, 0f),
            ParamSpec("hard", "Cut at a level", 0f, 1f, 0f, ParamKind.BOOL),
            ParamSpec("level", "Level", 0f, 1f, 0.5f, visible = { k -> k("hard") > 0.5f }),
            ParamSpec("soft", "Softness", 0f, 1f, 0.05f, visible = { k -> k("hard") > 0.5f }),
            ParamSpec("place", "Place", 0f, 2f, 0f, ParamKind.CHOICE, Grabs.PLACES, visible = { k -> k(SOURCE) < 4.5f }),
        ),
        blend = ModBlend.REPLACE,
        description = "Shows the element only where another picture is: the layer behind it, its children, a grab pass or a buffer, with all their effects. " +
            "Brightness: for pictures that fill the frame, like backgrounds. Effects above it in the list are cut, later ones are not.",
    )

    /** What Mask effect [m] reads as a Grab texture; "" = nothing is picked (or it reads a buffer). */
    fun ref(m: VisualMod): String = when (m.i(SOURCE)) {
        FROM_BEHIND -> BEHIND
        FROM_CHILDREN -> CHILDREN
        FROM_BELOW -> BELOW
        FROM_PICKED -> m.cutElement?.let { PICKED + it } ?: ""
        FROM_GRAB -> m.text
        else -> ""
    }

    /** [m] as a Node effect with the same id. */
    fun nodes(m: VisualMod): VisualMod {
        val buffer = m.i(SOURCE) == FROM_BUFFER
        val soft = m.p("feather") > 0f
        val read = if (buffer) GNode("r", NodeLib.BUFFER_READ, ref = m.text) else GNode("r", Grabs.READ, ref = ref(m))
        val vals = HashMap<String, Float>()
        fun put(node: String, key: String, from: String = key) { vals[NodeGraph.key(node, key)] = m.p(from) }
        for (k in listOf("by", "keep", "amount", "hard", "level", "soft")) put("m", k)
        if (!buffer) put("r", "place")
        if (soft) put("b", "size", "feather")
        return m.copy(
            type = ModType.NODE_FX, params = vals, text = "", cutElement = null,
            graph = NodeGraph(
                listOfNotNull(read, if (soft) GNode("b", "blur") else null, GNode("m", NODE), GNode("o", NodeLib.OUTPUT)),
                (if (soft) listOf(GLink("r", "image", "b", "image"), GLink("b", "image", "m", "mask")) else listOf(GLink("r", "color", "m", "mask"))) + GLink("m", "color", "o", "color"),
            ),
        )
    }

    /** [name] stands for whole layers, not for a grab pass. */
    fun isLayers(name: String) = name.startsWith("\u0001")

    /**
     * The whole layers name [name] stands for when [reader] reads it, back to front; null = it is
     * the name of a grab pass. The layer behind may be hidden (it is still a mask); of all below
     * only those that show count.
     */
    fun layers(doc: AnimDoc, name: String, reader: String): List<Element>? {
        if (!isLayers(name)) return null
        val order = doc.drawOrder()
        val at = order.indexOfFirst { it.id == reader }.let { if (it < 0) order.size else it }
        val before = order.subList(0, at).filter { it.kind.draws && !(it.id != reader && doc.isInside(it.id, reader)) }
        return when {
            name == BEHIND -> listOfNotNull(before.lastOrNull())
            name == BELOW -> before.filter { doc.shown(it) }
            name == CHILDREN -> order.filter { it.id != reader && it.kind.draws && doc.isInside(it.id, reader) }
            name.startsWith(PICKED) -> name.removePrefix(PICKED).let { id -> order.filter { it.id != reader && it.kind.draws && (it.id == id || doc.isInside(it.id, id)) } }
            else -> emptyList()
        }
    }

    /** What can be picked as a layer for an effect on [reader]: all that draws, and groups with any. */
    fun choices(doc: AnimDoc, reader: String): List<Element> =
        doc.elements.filter { it.id != reader && layers(doc, PICKED + it.id, reader)!!.isNotEmpty() }

    /** Name [ref] as a menu shows it. */
    fun label(ref: String, doc: AnimDoc? = null): String = when {
        ref == BEHIND -> "Layer behind"
        ref == CHILDREN -> "Children"
        ref == BELOW -> "All below"
        ref.startsWith(PICKED) -> doc?.element(ref.removePrefix(PICKED))?.let { it.name.ifBlank { it.kind.label } } ?: "Layer"
        else -> ref
    }

    /** The layers that are only masks: not drawn themselves, as long as an effect that shows uses them so ([HIDE]). */
    fun hidden(doc: AnimDoc): Set<String> {
        var out: HashSet<String>? = null
        for (el in doc.elements + doc.camera) for (m in el.mods) {
            if (m.type != ModType.MASK || !m.on || m.opacity <= 0f || m.p(HIDE) < 0.5f) continue
            if (m.i(SOURCE) !in listOf(FROM_BEHIND, FROM_CHILDREN, FROM_PICKED)) continue
            if (el.id != doc.camera.id && (!doc.shown(el) || doc.solo?.contains(el.id) == false)) continue
            out = (out ?: HashSet()).also { s -> layers(doc, ref(m), el.id)?.forEach { s += it.id } }
        }
        return out ?: emptySet()
    }
}
