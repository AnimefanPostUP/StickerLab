package com.subspace.stickerlab.data

import com.subspace.stickerlab.anim.CutShapes
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.ScreenDefault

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
    const val FRONT = "\u0001front"
    const val ABOVE = "\u0001above"
    const val PICKED = "\u0001layer:"

    const val SOURCE = "source"
    const val HIDE = "hide"
    /** What it cuts: all the element shows so far, or only the effect drawn right after it. */
    const val CUTS = "cuts"
    const val CUTS_EFFECT = 1
    const val CUTS_AFTER = 2
    const val CUTS_EFFECT_BEFORE = 3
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

    /** The picture it is put onto, as it is so far. */
    const val FROM_SELF = 9
    const val FROM_FRONT = 10
    const val FROM_ABOVE = 11
    /** What the effect before it draws, and the one after it. */
    const val FROM_EFFECT_BEFORE = 12
    const val FROM_EFFECT_AFTER = 13
    /** The element's picture without any effect. */
    const val FROM_ALONE = 14

    /** One effect's drawing is the mask: a picked one, or one beside it. */
    fun byEffect(source: Int) = source == FROM_EFFECT || source == FROM_EFFECT_BEFORE || source == FROM_EFFECT_AFTER

    /** Set while the preview shows the mask itself ([AnimDoc.maskView]): white where it keeps, black where it cuts. Never saved. */
    private const val VIEW = "@view"

    /** The node that does it, for graphs too. */
    const val NODE = "mask"

    val BY = listOf("Shape", "Brightness", "Red", "Green", "Blue")

    val spec = EffectSpec(
        EffectType.MASK, "Mask", EffectGroup.STYLIZE,
        listOf(
            ParamSpec(CUTS, "Cuts", 0f, 3f, 0f, ParamKind.CHOICE, listOf("All before", "Effect after", "All after", "Effect before")),
            ParamSpec(SOURCE, "Mask from", 0f, 14f, 0f, ParamKind.CHOICE,
                listOf("Layer behind", "Children", "All below", "Pick a layer", "Grab write", "Buffer", "Particle shape", "Trail", "An effect", "Element so far", "Layer in front", "All above", "Effect before it", "Effect after it", "Element alone"), menu = true),
            ParamSpec("shape", "Shape", 0f, 9999f, 6f, ParamKind.INT, visible = { false }),
            ParamSpec("trail", "Trail", 0f, 9999f, 0f, ParamKind.INT, visible = { false }),
            ParamSpec("size", "Size", 0.05f, 2f, 0.9f, visible = { k -> k(SOURCE) in 5.5f..7.5f }),
            ParamSpec("turn", "Turn", -180f, 180f, 0f, format = "%.0f°", visible = { k -> k(SOURCE) in 5.5f..7.5f }),
            ParamSpec(HIDE, "Hide the mask source", 0f, 1f, 1f, ParamKind.BOOL, visible = { k -> Math.round(k(SOURCE)).let { it in HIDES || byEffect(it) } }),
            ParamSpec("by", "Use its", 0f, 4f, 0f, ParamKind.CHOICE, BY),
            ParamSpec("keep", "Keep", 0f, 1f, 0f, ParamKind.CHOICE, listOf("Inside", "Outside")),
            ParamSpec("amount", "Strength", 0f, 1f, 1f),
            ParamSpec("feather", "Feather", 0f, 0.3f, 0f, visible = { k -> Math.round(k(SOURCE)).let { it != FROM_SHAPE && it != FROM_TRAIL && !byEffect(it) } }),
            ParamSpec("hard", "Cut at a level", 0f, 1f, 0f, ParamKind.BOOL),
            ParamSpec("level", "Level", 0f, 1f, 0.5f, visible = { k -> k("hard") > 0.5f }),
            ParamSpec("soft", "Softness", 0f, 1f, 0.05f, visible = { k -> k("hard") > 0.5f }),
            ParamSpec("place", "Place", 0f, 2f, 0f, ParamKind.CHOICE, Grabs.PLACES, visible = { k -> Math.round(k(SOURCE)).let { it <= FROM_GRAB || it == FROM_FRONT || it == FROM_ABOVE } }),
        ),
        blend = ModBlend.REPLACE,
        description = "Shows the element only where another picture is: the layer behind or in front of it, its children, an effect before or after it, a grab write or a buffer, with all their effects. " +
            "Brightness: for pictures that fill the frame, like backgrounds. All before: everything drawn before it is cut, the element too. Effect before / after: only the effect drawn right before or after it. All after: every effect drawn after it. " +
            "An effect as the mask: what it draws is the shape; with Hide on it is not drawn on its own.",
    )

    /** Layers that can be hidden while they are a mask. */
    private val HIDES get() = listOf(FROM_BEHIND, FROM_CHILDREN, FROM_PICKED, FROM_FRONT)

    /** What Mask effect [m] reads as a Grab read; "" = nothing is picked (or it reads a buffer). */
    fun ref(m: Effect): String = when (m.i(SOURCE)) {
        FROM_BEHIND -> BEHIND
        FROM_CHILDREN -> CHILDREN
        FROM_BELOW -> BELOW
        FROM_FRONT -> FRONT
        FROM_ABOVE -> ABOVE
        FROM_PICKED -> m.cutElement?.let { PICKED + it } ?: ""
        FROM_GRAB -> m.text
        else -> ""
    }

    /**
     * [doc] with every Mask that takes an effect as its mask holding that effect (in its graph),
     * ready for [paired].
     */
    fun resolve(doc0: AnimDoc): AnimDoc {
        val doc = EffectMask.spread(doc0.maskView?.let { (e, m) -> viewed(doc0, e, m) } ?: doc0)
        fun uses(e: Element) = e.mods.any { it.type == EffectType.MASK && it.i(SOURCE) == FROM_EFFECT }
        if (doc.elements.none(::uses) && !uses(doc.camera)) return beside(doc)
        val all = (doc.elements + doc.camera).flatMap { e -> e.mods.map { Props.mod(e.id, it.id) to it } }.toMap()
        fun held(e: Element) = if (!uses(e)) e else e.copy(mods = e.mods.map { m ->
            val src = if (m.type == EffectType.MASK && m.i(SOURCE) == FROM_EFFECT) all[m.text]?.takeIf { it.id != m.id && it.type != EffectType.MASK } else null
            if (src == null) m else m.copy(graph = NodeGraph(listOf(GNode(HELD, NodeLib.EFFECTS, mods = listOf(src.copy(on = true)))), emptyList()))
        })
        // an effect that is only there as a mask is not drawn itself, at whichever step the Mask runs
        fun hiding(e: Element): Element {
            val used = e.mods.mapNotNullTo(HashSet()) { m -> if (m.works && m.p(HIDE) >= 0.5f) m.held?.id?.takeIf { Props.mod(e.id, it) == m.text } else null }
            return if (used.isEmpty()) e else e.copy(mods = e.mods.map { if (it.id.removeSuffix(EffectMask.MARK) in used) it.copy(on = false) else it })
        }
        return beside(doc.copy(elements = doc.elements.map { hiding(held(it)) }, camera = hiding(held(doc.camera))))
    }

    /**
     * [doc] with only the mask of effect [id] on element [elId] to be seen there, a Mask effect or an effect's own mask: white where it
     * keeps, black where it cuts. What the mask is made of stays (the effects before it, the one it is).
     */
    private fun viewed(doc: AnimDoc, elId: String, id: String): AnimDoc {
        fun of(e: Element): Element {
            val at = e.mods.indexOfFirst { it.id == id }
            if (at < 0) return e
            val m = e.mods[at]; val screen = ScreenDefault.on(m, e); val step = RenderSteps.of(e, m)
            val mask = (if (m.type == EffectType.MASK) m else EffectMask.asMask(m)).let { k ->
                k.copy(on = true, opacity = 1f, screen = screen, renderStep = step, params = k.params + (CUTS to 0f) + (VIEW to 1f) + if (byEffect(k.i(SOURCE))) mapOf(HIDE to 1f) else emptyMap())
            }
            // (what is drawn at a later step would lie over it)
            val before = e.mods.take(at).filter { RenderSteps.of(e, it) <= step && (screen || !ScreenDefault.on(it, e)) }
            val rest = e.mods.drop(at + 1)
            val source = when (mask.i(SOURCE)) {
                FROM_EFFECT_AFTER -> rest.firstOrNull(EffectMask::canBe)
                FROM_EFFECT -> rest.firstOrNull { Props.mod(e.id, it.id) == mask.text }
                else -> null
            }
            return e.copy(mods = before + mask + listOfNotNull(source) + rest.filter { it.type == EffectType.BEND }, transform = e.transform.copy(opacity = 1f), blend = ElementBlend.NORMAL)
        }
        return if (elId == doc.camera.id) doc.copy(camera = of(doc.camera))
        else doc.copy(elements = doc.elements.map { if (it.id == elId) of(it) else it }, camera = doc.camera.copy(mods = emptyList()))
    }

    /** Which of [mods] is the effect before the one at [at] that shows (Masks and grabs are none); -1 = there is none. */
    private fun targetBefore(mods: List<Effect>, at: Int) = mods.subList(0, at).indexOfLast { it.on && it.opacity > 0f && it.type != EffectType.MASK && it.type != EffectType.GRAB_PASS }

    /** [doc] with every Mask that cuts the effect before it run where that one does: on the screen or not, at the same step. */
    private fun beside(doc: AnimDoc): AnimDoc {
        fun cuts(m: Effect) = m.works && m.i(CUTS) == CUTS_EFFECT_BEFORE
        if (doc.elements.none { it.mods.any(::cuts) }) return doc
        return doc.copy(elements = doc.elements.map { e ->
            if (e.mods.none(::cuts)) e else e.copy(mods = e.mods.mapIndexed { k, m ->
                val i = if (cuts(m)) targetBefore(e.mods, k) else -1
                if (i < 0) m else m.copy(screen = ScreenDefault.on(e.mods[i], e), renderStep = RenderSteps.of(e, e.mods[i]))
            })
        })
    }

    /** The camera's effects are other ones once [doc] is [resolve]d. */
    fun onCamera(doc: AnimDoc) = doc.maskView != null || doc.camera.mods.any { EffectMask.works(it) || it.type == EffectType.MASK && it.i(SOURCE) == FROM_EFFECT }

    /** [m], shown by itself, as a mask that keeps everything; null = it is not. */
    fun whole(m: Effect): Effect? = if (m.p(VIEW) < 0.5f) null else m.copy(params = m.params + mapOf(SOURCE to FROM_SELF.toFloat(), "amount" to 0f))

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
        if (k.i(CUTS) == CUTS_EFFECT_BEFORE) {
            // (the last one before it that shows; the Masks and grabs between are none)
            val i = targetBefore(before, before.size)
            return pair(if (i < 0) before + after else before.subList(0, i) + nodes(k, listOf(before[i])) + before.subList(i + 1, before.size) + after)
        }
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
        val effect = byEffect(m.i(SOURCE))
        val view = m.p(VIEW) > 0.5f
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
        if (targets.isNotEmpty() || view) vals[NodeGraph.key("m", "over")] = 1f
        val fx = ArrayList<GNode>()
        val fxLinks = ArrayList<GLink>()
        var colors = m.colors
        if (targets.isNotEmpty() || source != null || self) fx += GNode("e", "element")
        if (targets.isNotEmpty()) {
            fx += GNode("s", NodeLib.EFFECTS, mods = targets)
            fxLinks += listOf(GLink("e", "image", "s", "image"), GLink("s", "image", "m", "color"), GLink("e", "color", "m", "under"))
        }
        if (view) {
            fx += GNode("lit", "rgb"); fx += GNode("dark", "rgb")
            colors = colors + (NodeGraph.key("lit", "color") to -1) + (NodeGraph.key("dark", "color") to 0xFF000000.toInt())
            fxLinks += listOf(GLink("lit", "color", "m", "color"), GLink("dark", "color", "m", "under"))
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
            // (what is cut is the element, not that effect's drawing)
            if (targets.isEmpty() && !view) fxLinks += GLink("e", "color", "m", "color")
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
        val after = if (name != FRONT && name != ABOVE) emptyList() else order.drop(at + 1).filter { it.kind.draws && !doc.isInside(it.id, reader) && !doc.isInside(reader, it.id) }
        val before = order.subList(0, at).filter { it.kind.draws && !(it.id != reader && doc.isInside(it.id, reader)) }
        return when {
            name == BEHIND -> listOfNotNull(before.lastOrNull())
            name == Grabs.BEFORE && reader == doc.camera.id -> emptyList()
            name == BELOW || name == Grabs.BEFORE -> before.filter { doc.shown(it) }
            name == FRONT -> listOfNotNull(after.firstOrNull())
            name == ABOVE -> after.filter { doc.shown(it) }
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
        ref == FRONT -> "Layer in front"
        ref == ABOVE -> "All above"
        ref.startsWith(PICKED) -> doc?.element(ref.removePrefix(PICKED))?.let { it.name.ifBlank { it.kind.label } } ?: "Layer"
        else -> ref
    }

    /** The layers that are only masks: not drawn themselves, as long as an effect that shows uses them so ([HIDE]). */
    fun hidden(doc: AnimDoc): Set<String> {
        var out: HashSet<String>? = null
        fun there(el: Element) = el.id == doc.camera.id || doc.shown(el) && doc.solo?.contains(el.id) != false
        for (el in doc.elements + doc.camera) for (m in el.mods) {
            // (what a Source node is from, if that is set there)
            if (m.on && m.opacity > 0f) for (n in com.subspace.stickerlab.anim.SourceNodes.sources(m)) {
                val k = com.subspace.stickerlab.anim.SourceNodes.asMask(m, n)
                if (k.p(HIDE) >= 0.5f && k.i(SOURCE) in HIDES && there(el)) out = (out ?: HashSet()).also { s -> layers(doc, ref(k), el.id)?.forEach { s += it.id } }
            }
            // (one that is only there to be seen bent, too)
            val bent = m.on && m.opacity > 0f && Grabs.bendsChosen(m) && m.p(Grabs.BENT_HIDE) >= 0.5f && m.cutElement != null
            if (!bent && (m.type != EffectType.MASK || !m.on || m.opacity <= 0f || m.p(HIDE) < 0.5f)) continue
            if (!bent && m.i(SOURCE) !in HIDES) continue
            if (el.id != doc.camera.id && (!doc.shown(el) || doc.solo?.contains(el.id) == false)) continue
            out = (out ?: HashSet()).also { s -> layers(doc, if (bent) Grabs.bent(m) else ref(m), el.id)?.forEach { s += it.id } }
        }
        return out ?: emptySet()
    }
}
