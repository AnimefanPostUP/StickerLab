package com.subspace.stickerlab.data

/** An effect of an element. */
data class EffectRef(val element: String, val effect: String)

/** How effects of one kind on several elements are matched. */
data class SharedRule(
    /** The first is the bottom one (applied first), else the top one. */
    val fromBottom: Boolean = false,
    /** Elements with another number of effects of that kind than most have are left out. */
    val sameCount: Boolean = false,
    /** Only kinds of which no element has more than one can be edited together. */
    val single: Boolean = false,
)

/**
 * The [nth] (from 0) effect of one [kind] on each of several elements, edited as one. [members] = the effects themselves,
 * [followers] = effects that follow one of them by a link (they count, and change with it). [most] = how many of the kind an
 * element has at most; [locked] = it cannot be edited so ([SharedRule.single]).
 */
class SharedEffect(val kind: String, val nth: Int, val title: String, val members: List<EffectRef>, val followers: List<EffectRef>, val most: Int, val locked: Boolean) {
    /** On how many elements it is. */
    val count: Int = (members + followers).map { it.element }.distinct().size
}

object SharedEffects {
    /** What counts as the same: the type; a node or shader effect also by its name. */
    fun kindOf(m: Effect): String = m.type.name + if (m.graph != null || m.shader != null) ":" + m.title else ""

    /** The elements of [ids] that can have effects, front first. */
    fun able(doc: AnimDoc, ids: Set<String>): List<Element> =
        doc.drawOrder().asReversed().filter { it.id in ids && (it.kind.draws || it.kind == ElementKind.FX_BUNDLE) }

    /** The effect that [ref] follows by a link (of the effect, of all effects, or of the whole element), to the end of the chain; null = it is its own. */
    fun source(doc: AnimDoc, ref: EffectRef): EffectRef? {
        var at = ref
        repeat(16) {
            val l = Links.into(doc, Props.mod(at.element, at.effect))?.takeIf { it.enabled } ?: return at.takeIf { it != ref }
            val p = l.source.split('/')
            val next = EffectRef(p.getOrNull(1) ?: return at.takeIf { it != ref }, p.getOrNull(3) ?: at.effect)
            if (next == at || doc.element(next.element)?.mod(next.effect) == null) return at.takeIf { it != ref }
            at = next
        }
        return at
    }

    /** The effects of the elements [ids] that can be edited together: those on most elements first. Bones are not among them (they have their own tab). */
    fun of(doc: AnimDoc, ids: Set<String>, rule: SharedRule = SharedRule()): List<SharedEffect> {
        val els = able(doc, ids)
        // kind → element → its effects of that kind, in counting order
        val kinds = LinkedHashMap<String, LinkedHashMap<String, List<Effect>>>()
        for (e in els) for ((k, l) in e.mods.asReversed().filter { it.type != EffectType.BEND }.groupBy(::kindOf)) kinds.getOrPut(k) { LinkedHashMap() }[e.id] = if (rule.fromBottom) l.asReversed() else l
        val out = ArrayList<SharedEffect>()
        for ((kind, on) in kinds) {
            val most = on.values.maxOf { it.size }
            val usual = on.values.groupingBy { it.size }.eachCount().entries.maxWith(compareBy({ it.value }, { it.key })).key
            val part = if (rule.sameCount) on.filterValues { it.size == usual } else on
            val own = Array(most) { ArrayList<EffectRef>() }
            val follow = ArrayList<Pair<EffectRef, EffectRef>>()
            for ((e, l) in part) l.forEachIndexed { n, m -> EffectRef(e, m.id).let { r -> source(doc, r)?.let { follow += r to it } ?: own[n].add(r) } }
            for (n in 0 until most) if (own[n].isNotEmpty()) {
                val title = part.values.firstNotNullOf { it.getOrNull(n) }.title
                out += SharedEffect(kind, n, title, own[n], follow.filter { it.second in own[n] }.map { it.first }, most, rule.single && most > 1)
            }
        }
        return out.sortedByDescending { it.count }
    }

    /** [to] with what changed from [a] to [b]. */
    fun change(a: Effect, b: Effect, to: Effect): Effect {
        fun <K, V> map(x: Map<K, V>, y: Map<K, V>, z: Map<K, V>): Map<K, V> = if (x == y) z else z - (x.keys - y.keys) + y.filter { (k, v) -> x[k] != v }
        return to.copy(
            on = if (a.on != b.on) b.on else to.on, blend = if (a.blend != b.blend) b.blend else to.blend,
            opacity = if (a.opacity != b.opacity) b.opacity else to.opacity, clip = if (a.clip != b.clip) b.clip else to.clip,
            params = map(a.params, b.params, to.params), colors = map(a.colors, b.colors, to.colors),
            text = if (a.text != b.text) b.text else to.text, anchor = if (a.anchor != b.anchor) b.anchor else to.anchor,
            space = if (a.space != b.space) b.space else to.space, timing = if (a.timing != b.timing) b.timing else to.timing,
            offset = if (a.offset != b.offset) b.offset else to.offset, gradientVar = if (a.gradientVar != b.gradientVar) b.gradientVar else to.gradientVar,
            cutElement = if (a.cutElement != b.cutElement) b.cutElement else to.cutElement, screen = if (a.screen != b.screen) b.screen else to.screen,
            maskElement = if (a.maskElement != b.maskElement) b.maskElement else to.maskElement, maskText = if (a.maskText != b.maskText) b.maskText else to.maskText,
            repeat = if (a.repeat != b.repeat) b.repeat else to.repeat,
            // (the nodes and the code only where they were the same)
            graph = if (a.graph != b.graph && to.graph == a.graph) b.graph else to.graph, shader = if (a.shader != b.shader && to.shader == a.shader) b.shader else to.shader,
        )
    }

    /** An edit from [before] to [after] that changed one effect of the elements [ids]: the ones that belong to it are changed the same way. */
    fun spread(before: AnimDoc, after: AnimDoc, ids: Set<String>, rule: SharedRule): AnimDoc {
        if (ids.none { before.element(it)?.mods !== after.element(it)?.mods }) return after
        var d = after
        for (g in of(before, ids, rule)) {
            if (g.locked || g.members.size < 2) continue
            val was = g.members.map { r -> before.element(r.element)?.mod(r.effect) }; val now = g.members.map { r -> after.element(r.element)?.mod(r.effect) }
            val at = g.members.indices.singleOrNull { was[it] != now[it] } ?: continue
            val a = was[at] ?: continue; val b = now[at] ?: continue
            g.members.forEachIndexed { i, r -> if (i != at) d = d.updateElement(r.element) { e -> e.updateMod(r.effect) { change(a, b, it) } } }
        }
        return d
    }

    /** Of the elements [ids], those to move so that all of them move: what is in a folder for the folder, and not what hangs on another one of them. */
    fun movable(doc: AnimDoc, ids: Set<String>): List<Element> {
        val out = LinkedHashSet<String>()
        fun add(id: String, depth: Int) { doc.element(id)?.let { e -> if (e.kind.folderLike) { if (depth < 32) doc.siblings(id).forEach { add(it.id, depth + 1) } } else if (e.kind != ElementKind.BACKGROUND && id != AnimDoc.CAMERA_ID) out += id } }
        ids.forEach { add(it, 0) }
        return out.mapNotNull { doc.element(it) }.filter { e -> generateSequence(doc.spaceParent(e)) { doc.spaceParent(it) }.take(64).none { it.id in out } }
    }

    /** An edit from [before] to [after] that moved the element [lead]: the others of [ids] are moved, turned and scaled as much, each about itself. */
    fun spreadMove(before: AnimDoc, after: AnimDoc, ids: Set<String>, lead: String): AnimDoc {
        val a = before.element(lead) ?: return after; val b = after.element(lead) ?: return after
        if (a.transform == b.transform || a.parentId != b.parentId) return after
        val all = movable(before, ids)
        if (all.none { it.id == lead } || all.any { it.id != lead && after.element(it.id)?.transform != it.transform }) return after
        val p = a.transform; val q = b.transform
        fun ratio(x: Float, y: Float) = if (kotlin.math.abs(x) < 1e-4f) 1f else y / x
        var d = after
        for (e in all) if (e.id != lead) d = d.updateElement(e.id) { it.copy(transform = it.transform.let { t -> t.copy(
            x = t.x + q.x - p.x, y = t.y + q.y - p.y, rotation = t.rotation + q.rotation - p.rotation, scale = t.scale * ratio(p.scale, q.scale),
            scaleX = t.scaleX * ratio(p.scaleX, q.scaleX), scaleY = t.scaleY * ratio(p.scaleY, q.scaleY), opacity = if (p.opacity == q.opacity) t.opacity else q.opacity,
        ) }) }
        return d
    }
}
