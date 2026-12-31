package com.subspace.stickerlab.data

import com.subspace.stickerlab.anim.CutShapes
import com.subspace.stickerlab.anim.NodeLib

/**
 * The Mask effect ([EffectType.MASK]): cuts what its element shows so far to the shape (or the
 * brightness) of another picture: the layer behind it, its children, all layers below, a layer of
 * choice, a grab write or a buffer. It runs as the Node effect [nodes]; the layers are read like
 * grab writes, under names of their own ([BEHIND], [CHILDREN], [BELOW], [PICKED]) that stand for
 * whole layers with all their effects ([layers]).
 */
object Masks {
    /** Names a Grab read can read besides those of grab writes. Saved in projects: never rename. */
    const val BEHIND = "\u0001behind"
    const val CHILDREN = "\u0001children"
    const val BELOW = "\u0001below"
    const val PICKED = "\u0001layer:"

    const val SOURCE = "source"
    const val HIDE = "hide"
    /** What it cuts: all the element shows so far, or only the effect drawn right after it. */
    const val CUTS = "cuts"
    const val CUTS_EFFECT = 1
    const val CUTS_AFTER = 2
    const val FROM_BEHIND = 0
    const val FROM_CHILDREN = 1
    const val FROM_BELOW = 2
    const val FROM_PICKED = 3
    const val FROM_GRAB = 4
    const val FROM_BUFFER = 5
    const val FROM_SHAPE = 6
    const val FROM_TRAIL = 7
    /** One effect of the scene, by reference ([Effect.text] = [Props.mod]): what it draws is the mask. */
    const val FROM_EFFECT = 8

    /** The picture it is put onto, as it is so far. Only of an effect's own mask ([EffectMask]). */
    const val FROM_SELF = 9

    /** The node that does it, for graphs too. */
    const val NODE = "mask"

    val BY = listOf("Shape", "Brightness", "Red", "Green", "Blue")

    val spec = EffectSpec(
        EffectType.MASK, "Mask", EffectGroup.STYLIZE,
        listOf(
            ParamSpec(CUTS, "Cuts", 0f, 2f, 0f, ParamKind.CHOICE, listOf("Layer", "Effect target", "All after")),
            ParamSpec(SOURCE, "Mask from", 0f, 8f, 0f, ParamKind.CHOICE, listOf("Layer behind", "Children", "All below", "Pick a layer", "Grab write", "Buffer", "Particle shape", "Trail", "An effect"), menu = true),
            ParamSpec("shape", "Shape", 0f, 9999f, 6f, ParamKind.INT, visible = { false }),
            ParamSpec("trail", "Trail", 0f, 9999f, 0f, ParamKind.INT, visible = { false }),
            ParamSpec("size", "Size", 0.05f, 2f, 0.9f, visible = { k -> k(SOURCE) in 5.5f..7.5f }),
            ParamSpec("turn", "Turn", -180f, 180f, 0f, format = "%.0f°", visible = { k -> k(SOURCE) in 5.5f..7.5f }),
            ParamSpec(HIDE, "Hide the mask source", 0f, 1f, 1f, ParamKind.BOOL, visible = { k -> k(SOURCE).let { it < 1.5f || it in 2.5f..3.5f || it > 7.5f } }),
            ParamSpec("by", "Use its", 0f, 4f, 0f, ParamKind.CHOICE, BY),
            ParamSpec("keep", "Keep", 0f, 1f, 0f, ParamKind.CHOICE, listOf("Inside", "Outside")),
            ParamSpec("amount", "Strength", 0f, 1f, 1f),
            ParamSpec("feather", "Feather", 0f, 0.3f, 0f, visible = { k -> k(SOURCE) < 5.5f || k(SOURCE) > 7.5f }),
            ParamSpec("hard", "Cut at a level", 0f, 1f, 0f, ParamKind.BOOL),
            ParamSpec("level", "Level", 0f, 1f, 0.5f, visible = { k -> k("hard") > 0.5f }),
            ParamSpec("soft", "Softness", 0f, 1f, 0.05f, visible = { k -> k("hard") > 0.5f }),
            ParamSpec("place", "Place", 0f, 2f, 0f, ParamKind.CHOICE, Grabs.PLACES, visible = { k -> k(SOURCE) < 4.5f }),
        ),
        blend = ModBlend.REPLACE,
        description = "Shows the element only where another picture is: the layer behind it, its children, a grab write or a buffer, with all their effects. " +
            "Brightness: for pictures that fill the frame, like backgrounds. Layer: everything drawn before it is cut. Effect target: only the effect drawn right after it. All after: every effect drawn after it. " +
            "An effect as the mask: what it draws is the shape; with Hide on it is not drawn on its own.",
    )

    /** What Mask effect [m] reads as a Grab read; "" = nothing is picked (or it reads a buffer). */
    fun ref(m: Effect): String = when (m.i(SOURCE)) {
        FROM_BEHIND -> BEHIND
        FROM_CHILDREN -> CHILDREN
        FROM_BELOW -> BELOW
        FROM_PICKED -> m.cutElement?.let { PICKED + it } ?: ""
        FROM_GRAB -> m.text
        else -> ""
    }

    /**
     * [doc] with every Mask that takes an effect as its mask holding that effect (in its graph),
     * ready for [paired].
     */
    fun resolve(doc0: AnimDoc): AnimDoc {
        val doc = EffectMask.spread(doc0)
        fun uses(e: Element) = e.mods.any { it.type == EffectType.MASK && it.i(SOURCE) == FROM_EFFECT }
        if (doc.elements.none(::uses) && !uses(doc.camera)) return doc
        val all = (doc.elements + doc.camera).flatMap { e -> e.mods.map { Props.mod(e.id, it.id) to it } }.toMap()
        fun held(e: Element) = if (!uses(e)) e else e.copy(mods = e.mods.map { m ->
            val src = if (m.type == EffectType.MASK && m.i(SOURCE) == FROM_EFFECT) all[m.text]?.takeIf { it.id != m.id && it.type != EffectType.MASK } else null
            if (src == null) m else m.copy(graph = NodeGraph(listOf(GNode(HELD, NodeLib.EFFECTS, mods = listOf(src.copy(on = true)))), emptyList()))
        })
        return doc.copy(elements = doc.elements.map(::held), camera = held(doc.camera))
    }

    private const val HELD = "src"

    private val Effect.held get() = if (type == EffectType.MASK && i(SOURCE) == FROM_EFFECT) graph?.node(HELD)?.mods?.firstOrNull() else null

    private val Effect.works get() = type == EffectType.MASK && on && opacity > 0f

    /**
     * [mods] as they are drawn: an effect a Mask takes as its mask is left out, and every Mask that
     * cuts what comes after it is made, with those effects, into one Node effect: them, shown only
     * where the mask is, the picture as it was elsewhere.
     */
    fun paired(mods: List<Effect>): List<Effect> {
        if (mods.none { it.works && (it.i(CUTS) != 0 || it.held != null) }) return mods
        val used = mods.mapNotNullTo(HashSet()) { if (it.works && it.p(HIDE) >= 0.5f) it.held?.id else null }
        return pair(mods.filter { it.id !in used && (used.isEmpty() || it.id.removeSuffix(EffectMask.MARK) !in used) })
    }

    private fun pair(mods: List<Effect>): List<Effect> {
        val at = mods.indexOfFirst { it.works && it.i(CUTS) != 0 }
        if (at < 0) return mods
        val k = mods[at]
        val before = mods.subList(0, at)
        val after = mods.subList(at + 1, mods.size)
        if (k.i(CUTS) == CUTS_AFTER) {
            val targets = pair(after).filter { it.on && it.opacity > 0f }
            return if (targets.isEmpty()) before else before + nodes(k, targets)
        }
        // only the next effect that shows; a Mask with none after it has nothing to cut
        // (that may be one with a mask of its own)
        val rest = pair(after)
        val next = rest.indexOfFirst { it.on && it.opacity > 0f }
        if (next < 0) return before + rest
        return before + rest.subList(0, next) + nodes(k, listOf(rest[next])) + rest.subList(next + 1, rest.size)
    }

    /** [m] as a Node effect with the same id; [targets]: the effects it cuts (none = the layer). */
    fun nodes(m: Effect, targets: List<Effect> = emptyList()): Effect {
        val buffer = m.i(SOURCE) == FROM_BUFFER
        val source = m.held
        val effect = m.i(SOURCE) == FROM_EFFECT
        val self = m.i(SOURCE) == FROM_SELF
        val texture = m.i(SOURCE) == FROM_SHAPE || m.i(SOURCE) == FROM_TRAIL
        val soft = m.p("feather") > 0f && !texture && !effect
        val read = if (texture || effect || self) null else if (buffer) GNode("r", NodeLib.BUFFER_READ, ref = m.text) else GNode("r", Grabs.READ, ref = ref(m))
        val vals = HashMap<String, Float>()
        fun put(node: String, key: String, from: String = key) { vals[NodeGraph.key(node, key)] = m.p(from) }
        for (k in listOf("by", "keep", "amount", "hard", "level", "soft")) put("m", k)
        if (texture) {
            vals[NodeGraph.key("m", "from")] = (m.i(SOURCE) - FROM_SHAPE + 1).toFloat()
            for (k in listOf("shape", "trail", "size", "turn")) put("m", k)
        } else if (!buffer && !effect && !self) put("r", "place")
        if (soft) put("b", "size", "feather")
        if (targets.isNotEmpty()) vals[NodeGraph.key("m", "over")] = 1f
        val fx = ArrayList<GNode>()
        val fxLinks = ArrayList<GLink>()
        var colors = m.colors
        if (targets.isNotEmpty() || source != null || self) fx += GNode("e", "element")
        if (targets.isNotEmpty()) {
            fx += GNode("s", NodeLib.EFFECTS, mods = targets)
            fxLinks += listOf(GLink("e", "image", "s", "image"), GLink("s", "image", "m", "color"), GLink("e", "color", "m", "under"))
        }
        if (source != null) {
            // an effect that draws of its own (a background, an overlay) on a clear picture; one that
            // changes the picture (a glow, a distortion) on the element
            val alone = source.type == EffectType.BACKGROUND || source.spec.group == EffectGroup.OVERLAY
            fx += GNode("x", NodeLib.EFFECTS, mods = listOf(if (source.type == EffectType.BACKGROUND) source.copy(blend = ModBlend.OVER) else source))
            if (alone) {
                fx += GNode("clear", "rgb")
                colors = colors + (NodeGraph.key("clear", "color") to 0)
                fxLinks += GLink("clear", "color", "x", "image")
            } else fxLinks += GLink("e", "image", "x", "image")
            fxLinks += GLink("x", "image", "m", "mask")
        }
        return m.copy(
            type = EffectType.NODE_FX, params = vals, colors = colors, text = "", cutElement = null,
            graph = NodeGraph(
                fx + listOfNotNull(read, if (soft) GNode("b", "blur") else null, GNode("m", NODE), GNode("o", NodeLib.OUTPUT)),
                (if (soft) listOf(GLink(if (self) "e" else "r", "image", "b", "image"), GLink("b", "image", "m", "mask")) else if (read != null) listOf(GLink("r", "color", "m", "mask")) else if (self) listOf(GLink("e", "color", "m", "mask")) else emptyList()) + fxLinks + GLink("m", "color", "o", "color"),
            ),
        )
    }

    /** [name] stands for whole layers, not for a grab write. */
    fun isLayers(name: String) = name.startsWith("\u0001")

    /**
     * The whole layers name [name] stands for when [reader] reads it, back to front; null = it is
     * the name of a grab write. The layer behind may be hidden (it is still a mask); of all below
     * only those that show count.
     */
    fun layers(doc: AnimDoc, name: String, reader: String): List<Element>? {
        if (!isLayers(name)) return null
        val order = doc.drawOrder()
        val at = order.indexOfFirst { it.id == reader }.let { if (it < 0) order.size else it }
        val before = order.subList(0, at).filter { it.kind.draws && !(it.id != reader && doc.isInside(it.id, reader)) }
        return when {
            name == BEHIND -> listOfNotNull(before.lastOrNull())
            name == Grabs.BEFORE && reader == doc.camera.id -> emptyList()
            name == BELOW || name == Grabs.BEFORE -> before.filter { doc.shown(it) }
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
            // (one that is only there to be seen bent, too)
            val bent = m.on && m.opacity > 0f && Grabs.bendsChosen(m) && m.p(Grabs.BENT_HIDE) >= 0.5f && m.cutElement != null
            if (!bent && (m.type != EffectType.MASK || !m.on || m.opacity <= 0f || m.p(HIDE) < 0.5f)) continue
            if (!bent && m.i(SOURCE) !in listOf(FROM_BEHIND, FROM_CHILDREN, FROM_PICKED)) continue
            if (el.id != doc.camera.id && (!doc.shown(el) || doc.solo?.contains(el.id) == false)) continue
            out = (out ?: HashSet()).also { s -> layers(doc, if (bent) Grabs.bent(m) else ref(m), el.id)?.forEach { s += it.id } }
        }
        return out ?: emptySet()
    }
}
