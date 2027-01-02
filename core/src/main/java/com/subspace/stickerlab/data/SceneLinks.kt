package com.subspace.stickerlab.data

/**
 * Everything in a scene that takes something from another part of it, as the frame debugger lists it: links of values,
 * linked elements, anchors, globals, grab writes and masks, elements used as a shape or as particles, FX Bundles.
 */
object SceneLinks {
    /** An end of a link: an element, one of its effects ([modId]), or something of the scene without an element (a global, a fixed anchor). */
    data class End(val elementId: String?, val modId: String?, val label: String)

    /** [target] takes its [what] from [source]. */
    data class Link(val kind: String, val source: End, val target: End, val what: String = "", val on: Boolean = true)

    private fun name(e: Element) = e.name.ifBlank { e.kind.label }

    private fun at(e: Element, m: Effect? = null) = End(e.id, m?.id, if (m == null) name(e) else "${name(e)} › ${m.title}")

    /** The end property path [path] is at. */
    fun end(doc: AnimDoc, path: String): End {
        val p = path.split('/')
        val el = if (p[0] == "e") p.getOrNull(1) else if (p[0] == "a") doc.anchor(p.getOrNull(1))?.elementId else null
        return End(el, if (p[0] == "e" && p.getOrNull(2)?.startsWith("x") == true) p.getOrNull(3) else null, Props.label(doc, path))
    }

    fun of(doc: AnimDoc): List<Link> {
        val out = ArrayList<Link>()
        for (l in doc.links) out += Link("Link", end(doc, l.source), end(doc, l.target), l.kind.label, l.enabled)
        for (v in doc.variables) for (u in Variables.usages(doc, v.id)) out += Link("Global", End(null, null, "🌐 ${v.name}"), end(doc, u), v.type.label)
        val all = doc.elements + doc.camera
        fun anchored(r: AnchorRef, to: End) {
            if (r.mode != AnchorMode.NAMED) return
            val a = doc.anchor(r.anchorId) ?: return
            out += Link("Anchor", End(a.elementId, null, "Anchor ${a.name}" + (doc.element(a.elementId)?.let { " on ${name(it)}" } ?: "")), to, a.name)
        }
        for (e in all) {
            doc.element(e.linkedTo)?.let { out += Link("Linked element", at(it), at(e)) }
            doc.element(e.particleSprite.ifBlank { null })?.let { out += Link("Particle picture", at(it), at(e)) }
            if (e.particle("emitter").toInt() == ParticleSpecs.EMITTER_PICTURE) doc.element(e.particleEmitter.ifBlank { null })?.let { out += Link("Emitter picture", at(it), at(e)) }
            if (e.kind == ElementKind.FX_BUNDLE && e.bundle.target == BundleTarget.PARENT) doc.element(e.parentId)?.let { out += Link("FX Bundle", at(e), at(it), "${e.mods.count { m -> m.on }} effects") }
            for (n in MotionSettings.FX_NAMES) e.motion.fx(n).let { fx -> if (fx.on) anchored(fx.anchor, End(e.id, null, "${name(e)} › Motion › ${MotionSpecs.spec(n)?.label ?: n}")) }
            for (m0 in e.mods) for (m in if (EffectMask.used(m0)) listOf(m0, EffectMask.asMask(m0)) else listOf(m0)) {
                val me = at(e, m0)
                if (m === m0) anchored(m.anchor, me)
                for (n in m.graph?.nodes.orEmpty()) {
                    if (n.type == com.subspace.stickerlab.anim.SourceNodes.SETTING) Props.elementOf(n.ref)?.let { doc.element(it) }?.let { e0 -> out += Link("Setting value", at(e0, n.ref.split('/').getOrNull(3)?.let { x -> e0.mod(x) }), me, Props.label(doc, n.ref), m.on) }
                    if (n.type == com.subspace.stickerlab.anim.SourceNodes.SOURCE) com.subspace.stickerlab.anim.SourceNodes.asMask(m, n).let { k -> if (k.i(Masks.SOURCE) == Masks.FROM_EFFECT && k.text.isNotEmpty()) out += Link("Source", end(doc, k.text), me, "", m.on) }
                }
                val names = Grabs.read(listOf(m.copy(on = true)))
                for (n in names) for (s in Grabs.finds(doc, n, e.id)) {
                    val whole = s.mod === Grabs.WHOLE
                    out += Link(if (whole) "Layer read" else "Grab", if (whole) at(s.el) else at(s.el, s.el.mod(s.mod.id)), me, if (whole) Masks.label(n, doc) else n, m.on)
                }
                if (m.type == EffectType.MASK && m.i(Masks.SOURCE) == Masks.FROM_EFFECT && (m === m0 || m0.i(EffectMask.SOURCE) >= EffectMask.FIRST) && m.text.isNotEmpty()) out += Link("Mask", end(doc, m.text), me, "", m.on)
                m.cutElement?.takeIf { id -> names.none { it == Masks.PICKED + id } }?.let { id -> doc.element(id)?.let { out += Link("Shape used", at(it), me, "", m.on) } }
            }
        }
        return out
    }
}
