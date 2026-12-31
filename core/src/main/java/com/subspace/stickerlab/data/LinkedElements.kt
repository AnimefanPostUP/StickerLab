package com.subspace.stickerlab.data

/**
 * Linked elements: an element with [Element.linkedTo] takes everything from its source live
 * (picture, effects, motion, particles, text, shape …) except its own place: transform, pivot,
 * hierarchy, z, name and visibility. Single settings can be kept its own ([Element.unlinked],
 * paths relative to the element): they are left as they are when the rest follows the source.
 */
object LinkedElements {
    /** Relative paths that never follow the source (the element's own place). */
    private val OWN = setOf("t")

    /** [path] relative to its element ("x/<fx>/amount"), or null when it is not an element path. */
    fun rel(path: String): String? {
        val p = path.split('/')
        return if (p.size >= 3 && p[0] == "e") p.drop(2).joinToString("/") else null
    }

    /** Effect colors / texts (`xc/<fx>/…`, `xt/<fx>`) count as part of their effect (`x/<fx>`). */
    private fun norm(rel: String): String = when {
        rel.startsWith("xc/") -> "x/" + rel.removePrefix("xc/")
        rel.startsWith("xt/") -> "x/" + rel.removePrefix("xt/") + "/@text"
        rel.startsWith("pc/") -> "p/" + rel.removePrefix("pc/")
        else -> rel
    }

    /** True when [rel] (or a group it belongs to) is kept [el]'s own. */
    fun isUnlinked(el: Element, rel: String): Boolean {
        val n = norm(rel)
        return el.unlinked.any { k -> val nk = norm(k); n == nk || n.startsWith("$nk/") }
    }

    /** The source element whose value [path] follows (null = its own value). */
    fun sourceOf(doc: AnimDoc, path: String): Element? {
        val el = doc.element(Props.elementOf(path)) ?: return null
        val src = doc.element(el.linkedTo)?.takeIf { it.id != el.id } ?: return null
        val r = rel(path) ?: return null
        if (r.substringBefore('/') in OWN || isUnlinked(el, r)) return null
        return src
    }

    /** [path] as it is on the element's source. */
    fun sourcePath(path: String, src: Element): String {
        val p = path.split('/').toMutableList()
        p[1] = src.id
        return p.joinToString("/")
    }

    /**
     * Effects and motions newly added to a linked element (in [next], not in [prev], not on the
     * source) are its own: marked unlinked so the source's list doesn't take them away again.
     */
    fun adopt(prev: AnimDoc, next: AnimDoc): AnimDoc {
        if (next.elements.none { it.linkedTo != null }) return next
        var d = next
        for (e in next.elements) {
            val src = next.element(e.linkedTo) ?: continue
            val old = prev.element(e.id) ?: continue
            val fx = e.mods.filter { m -> old.mod(m.id) == null && src.mod(m.id) == null }.map { "x/${it.id}" }
            val mo = e.motion.components().filter { n -> !old.motion.has(n) && !src.motion.has(n) }.map { "m/$it" }
            if (fx.isNotEmpty() || mo.isNotEmpty()) d = d.updateElement(e.id) { it.copy(unlinked = it.unlinked + fx + mo) }
        }
        return d
    }

    /** Brings every linked element up to date with its source (sources first, for chains). */
    fun sync(doc: AnimDoc): AnimDoc {
        val linked = doc.elements.filter { it.linkedTo != null }
        if (linked.isEmpty()) return doc
        // chain depth: an element linked to a linked one is synced after it
        fun depth(e: Element, seen: Set<String> = emptySet()): Int {
            val s = doc.element(e.linkedTo) ?: return 0
            if (s.id in seen || s.id == e.id) return 0
            return 1 + if (s.linkedTo != null) depth(s, seen + e.id) else 0
        }
        var d = doc
        for (e in linked.sortedBy { depth(it) }) d = syncOne(d, e.id)
        return d
    }

    private fun syncOne(d: AnimDoc, id: String): AnimDoc {
        val own = d.element(id) ?: return d
        val src = d.element(own.linkedTo)?.takeIf { it.id != own.id && it.kind == own.kind } ?: return d
        val next = src.copy(
            id = own.id, name = own.name, visible = own.visible, parentId = own.parentId, transform = own.transform,
            collapsed = own.collapsed, zOffset = own.zOffset, behindParent = own.behindParent, parentBone = own.parentBone,
            pivot = own.pivot, placeholder = own.placeholder, linkedTo = own.linkedTo, unlinked = own.unlinked,
        )
        if (next == own) return d
        val before = d
        var out = d.updateElement(id) { next }
        for (k in own.unlinked) out = keep(out, before, own, k)
        return if (out.element(id) == own) d else out
    }

    /** Puts [own]'s value of relative path [k] back after the source's was copied over it. */
    private fun keep(d: AnimDoc, before: AnimDoc, own: Element, k: String): AnimDoc {
        val p = k.split('/')
        val path = "e/${own.id}/$k"
        return when {
            k == "x" -> d.updateElement(own.id) { it.copy(mods = own.mods) }
            k == "m" -> d.updateElement(own.id) { it.copy(motion = own.motion, motionSpace = own.motionSpace) }
            k == "p" -> d.updateElement(own.id) {
                it.copy(particles = own.particles, particleColors = own.particleColors, particleSprite = own.particleSprite, particleEmitter = own.particleEmitter, particleLayers = own.particleLayers, particleDist = own.particleDist)
            }
            p[0] == "x" && p.size == 2 -> {
                val m = own.mod(p[1]) ?: return d
                d.updateElement(own.id) { e ->
                    if (e.mod(m.id) != null) e.updateMod(m.id) { m } else e.copy(mods = e.mods + m)
                }
            }
            p[0] == "m" && p.size == 2 -> d.updateElement(own.id) { e ->
                val mo = when (p[1]) {
                    "path" -> e.motion.copy(path = own.motion.path)
                    "recorded" -> e.motion.copy(recorded = own.motion.recorded)
                    else -> e.motion.withFx(p[1], own.motion.fx(p[1]))
                }
                // the source's order; the own motion added at the end when the source has none of it
                val order = if (p[1] in mo.order || p[1] !in own.motion.order) mo.order else mo.order + p[1]
                val blends = own.motion.blends[p[1]]?.let { mo.blends + (p[1] to it) } ?: (mo.blends - p[1])
                e.copy(motion = mo.copy(order = order, blends = blends))
            }
            else -> when (Props.type(path)) {
                Props.Type.NUMBER -> Props.number(before, path)?.let { Props.setNumber(d, path, it) } ?: d
                Props.Type.COLOR -> Props.color(before, path)?.let { Props.setColor(d, path, it) } ?: d
                Props.Type.TEXT -> Props.text(before, path)?.let { Props.setText(d, path, it) } ?: d
                Props.Type.ANCHOR -> Props.anchorRef(before, path)?.let { Props.setAnchorRef(d, path, it) } ?: d
                Props.Type.IMAGE -> Props.image(before, path)?.let { Props.setImage(d, path, it) } ?: d
                else -> d
            }
        }
    }
}
