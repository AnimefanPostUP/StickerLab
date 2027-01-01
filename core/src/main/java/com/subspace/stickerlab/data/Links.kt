package com.subspace.stickerlab.data

/** Evaluates property links: targets take the (shaped) values of their sources. */
object Links {
    /**
     * Writes every enabled link's source into its target, in list order (so chains work).
     * Links whose source or target no longer exists are skipped (and can be cleaned up with [prune]).
     */
    fun apply(doc: AnimDoc): AnimDoc {
        // linked elements first: links may read from or write into them
        val synced = LinkedElements.sync(doc)
        if (synced.links.isEmpty()) return synced
        var d = synced
        for (l in doc.links) {
            if (!l.enabled || l.source == l.target) continue
            if (!Props.exists(d, l.source) || !Props.exists(d, l.target)) continue
            d = applyOne(d, l)
        }
        return d
    }

    private fun applyOne(d: AnimDoc, l: PropLink): AnimDoc = when (l.kind) {
        LinkKind.VALUE -> {
            val src = Props.number(d, l.source)
            if (src == null) d else Props.setNumber(d, l.target, d.wholeAt(l.target, mapValue(d, l, src)))
        }
        LinkKind.COLOR -> Props.color(d, l.source)?.let { Props.setColor(d, l.target, it) } ?: d
        LinkKind.TEXT -> Props.text(d, l.source)?.let { Props.setText(d, l.target, it) } ?: d
        LinkKind.ANCHOR -> Props.anchorRef(d, l.source)?.let { Props.setAnchorRef(d, l.target, it) } ?: d
        LinkKind.IMAGE -> Props.image(d, l.source)?.let { Props.setImage(d, l.target, it) } ?: d
        LinkKind.EFFECT -> if (l.source.split('/').size == 3) {
            // all effects (`e/x/x`): the target gets the source's list (its own Bones stay)
            val s = d.element(Props.elementOf(l.source)); val te = Props.elementOf(l.target)
            if (s == null || te == null) d
            else d.updateElement(te) { el ->
                el.copy(mods = el.mods.filter { it.type == EffectType.BEND } + s.mods.filter { it.type != EffectType.BEND })
            }
        } else {
            val se = Props.elementOf(l.source); val te = Props.elementOf(l.target)
            val sm = d.element(se)?.mod(l.source.substringAfterLast('/'))
            if (sm == null || te == null) d
            else d.updateElement(te) { el ->
                el.updateMod(l.target.substringAfterLast('/')) { tm ->
                    val base = tm.copy(type = sm.type, params = sm.params, colors = sm.colors, text = sm.text, on = sm.on)
                    if (l.withBlend) base.copy(blend = sm.blend, opacity = sm.opacity, clip = sm.clip, maskElement = sm.maskElement, maskText = sm.maskText, anchor = sm.anchor, space = sm.space) else base
                }
            }
        }
        LinkKind.MOTION -> {
            val s = d.element(Props.elementOf(l.source)); val te = Props.elementOf(l.target)
            if (s == null || te == null) d
            else {
                // whole motion (`e/x/m`) or one effect (`e/x/m/fx`)
                val sp = l.source.split('/'); val tp = l.target.split('/')
                if (sp.size >= 4 && tp.size >= 4) {
                    val fx = s.motion.fx(sp[3])
                    d.updateElement(te) { el ->
                        val keep = el.motion.fx(tp[3]).anchor
                        el.copy(motion = el.motion.withFx(tp[3], if (l.withBlend) fx else fx.copy(anchor = keep)))
                    }
                } else d.updateElement(te) { el -> el.copy(motion = s.motion) }
            }
        }
        LinkKind.PARTICLES -> {
            val s = d.element(Props.elementOf(l.source)); val te = Props.elementOf(l.target)
            if (s == null || te == null) d
            else d.updateElement(te) { it.copy(particles = s.particles, particleColors = s.particleColors, particleSprite = s.particleSprite, particleEmitter = s.particleEmitter, particleLayers = s.particleLayers) }
        }
    }

    /** VALUE link: normalize in the source range → curve → target (or source) range → × factor + offset. */
    fun mapValue(d: AnimDoc, l: PropLink, src: Float): Float {
        val ss = Props.spec(d, l.source)
        val ts = Props.spec(d, l.target)
        var v = src
        if (ss != null && (l.curve != LinkCurve.LINEAR || l.remap)) {
            val n = (src - ss.min) / ss.span
            val c = l.curve.map(n)
            val r = if (l.remap && ts != null) ts else ss
            v = r.min + c * r.span
        }
        // not cut to the target's usual range: values past it are allowed
        return v * l.factor + l.offset
    }

    /** The link driving [path] (null = not linked). */
    fun into(doc: AnimDoc, path: String): PropLink? = doc.links.lastOrNull { it.target == path || covers(it, path) }
        ?: LinkedElements.sourceOf(doc, path)?.let { src ->
            // a linked element's setting: shown as a link from the source (id "le:" = not in the list, unlinked instead of removed)
            PropLink(id = ELEMENT_LINK + path, kind = kindFor(path), source = LinkedElements.sourcePath(path, src), target = path)
        }

    /** Id prefix of the links [into] reports for linked elements' settings. */
    const val ELEMENT_LINK = "le:"

    /** True when [l] (a whole-group link) writes [path]. */
    private fun covers(l: PropLink, path: String): Boolean = when (l.kind) {
        LinkKind.EFFECT -> path.startsWith(l.target + "/") || path == l.target ||
            path.startsWith(l.target.replace("/x/", "/xc/") + "/") || path == l.target.replace("/x/", "/xt/")
        LinkKind.MOTION -> path.startsWith(l.target + "/")
        LinkKind.PARTICLES -> path.startsWith(l.target + "/") || path.startsWith(l.target.replace("/p", "/pc") + "/")
        else -> false
    }

    /** Links that read from [path]. */
    fun from(doc: AnimDoc, path: String): List<PropLink> = doc.links.filter { it.source == path }

    /** Removes links (and global values) whose ends were deleted. */
    fun prune(doc: AnimDoc): AnimDoc {
        val keep = doc.links.filter { Props.exists(doc, it.source) && Props.exists(doc, it.target) }
        val globals = doc.globals.filter { Props.exists(doc, it.path) }
        if (keep.size == doc.links.size && globals.size == doc.globals.size) return doc
        return doc.copy(links = keep, globals = globals)
    }

    /** Kind of link that fits a path. */
    fun kindFor(path: String): LinkKind = when (Props.type(path)) {
        Props.Type.COLOR -> LinkKind.COLOR
        Props.Type.TEXT -> LinkKind.TEXT
        Props.Type.EFFECT -> LinkKind.EFFECT
        Props.Type.MOTION -> LinkKind.MOTION
        Props.Type.PARTICLES -> LinkKind.PARTICLES
        Props.Type.ANCHOR -> LinkKind.ANCHOR
        Props.Type.IMAGE -> LinkKind.IMAGE
        else -> LinkKind.VALUE
    }

    /** True when a link of [kind] may go from [source] to [target] (same kind of value, no self link). */
    fun compatible(source: String, target: String): Boolean {
        if (source == target) return false
        val a = Props.type(source); val b = Props.type(target)
        if (a != b) return false
        // one motion effect / effect ↔ one, all ↔ all
        if (a == Props.Type.MOTION || a == Props.Type.EFFECT) return source.split('/').size == target.split('/').size
        return true
    }
}
