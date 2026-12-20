package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.VisualMod

/**
 * Values of an Effect stack node's effects driven from the graph ([GNode.drive], docs/node-system.md
 * "Driven effect values"). A driven value is an input socket on the node, a factor 0..1: 0 = the
 * effect's own value, 1 = its "to" value (a hidden input of the node, [Drive.to]).
 *
 * A factor that is the same everywhere just sets the value. A per-pixel one (a texture, a field) is
 * done by running the stack at a few levels of that value (the node's Levels setting) and blending
 * the results per pixel between the two levels around the factor there. Every effect works this way
 * without changes of its own; the cost is one stack run per level (per combination of levels when
 * more values vary, at most [MAX_RUNS]).
 */
internal object EffectDrives {
    /** Most stack runs per frame for the per-pixel values of one node. */
    const val MAX_RUNS = 16
    /** Most values of one node that vary per pixel (the others: an error, their own value). */
    const val MAX_VARYING = 4
    const val LEVELS = "levels"

    /** Value [key] of effect [mod]: its factor socket [sock] and its "to" value [to] (node input keys). */
    class Drive(val mod: String, val key: String) {
        val id get() = id(mod, key)
        val sock get() = "d~$mod~$key"
        val to get() = "t~$mod~$key"
    }

    /** A drive found on its node: the effect and the value's spec. */
    class Found(val d: Drive, val fx: VisualMod, val spec: ParamSpec)

    fun id(mod: String, key: String) = "$mod~$key"

    fun parse(s: String): Drive? {
        val i = s.lastIndexOf('~')
        if (i <= 0 || i == s.length - 1) return null
        return Drive(s.substring(0, i), s.substring(i + 1))
    }

    /** Values that can be driven: numbers (not choices or switches). */
    fun drivable(p: ParamSpec) = p.kind == ParamKind.FLOAT || p.kind == ParamKind.INT

    /** [n]'s drives whose effect and value still exist, in [GNode.drive] order. */
    fun of(n: GNode): List<Found> = n.drive.mapNotNull { s ->
        val d = parse(s) ?: return@mapNotNull null
        val fx = n.mods.firstOrNull { it.id == d.mod } ?: return@mapNotNull null
        val p = fx.spec.param(d.key)?.takeIf(::drivable) ?: return@mapNotNull null
        Found(d, fx, p)
    }

    /** The "to" value a drive starts with: a good step away from the effect's value [from]. */
    fun startTo(p: ParamSpec, from: Float): Float {
        val step = p.span * 0.35f
        val v = if (from + step <= p.max) from + step else from - step
        return p.clamp(v)
    }

    private val cache = HashMap<List<Any>, NodeDef>()

    /** The Effect stack definition for [n] with its driven values' sockets (null: none driven). */
    fun def(n: GNode): NodeDef? {
        val fs = of(n)
        if (fs.isEmpty()) return null
        val sig: List<Any> = fs.flatMap { listOf(it.d.id, it.fx.title, it.spec.label, it.spec.min, it.spec.max) }
        return synchronized(cache) {
            if (cache.size > 64) cache.clear()
            cache.getOrPut(sig) { make(fs) }
        }
    }

    private fun make(fs: List<Found>): NodeDef = with(NodeDsl) {
        val base = NodeLib.def(NodeLib.EFFECTS)!!
        val socks = fs.map { f -> fIn(f.d.sock, "${f.fx.title} · ${f.spec.label}", 0f, 0f, 1f, 0.01f) }
        val tos = fs.map { f -> fIn(f.d.to, "${f.fx.title} · ${f.spec.label} to", f.spec.max, f.spec.min, f.spec.max, hidden = true) }
        NodeDef(
            base.id, base.label, base.cat, base.desc, base.ins + socks + tos, base.outs,
            listOf(count(LEVELS, "Levels", 3, 2, 8)), build = base.build,
        )
    }

    /** Value [key] of effect [mod] set from its own value toward node input [to] by IR value [t] (0..1). */
    class Override(val mod: String, val key: String, val to: String, val t: Int)

    /**
     * [mods] (of Effect stack node [node] in Node effect [m]) with the values of [ov] set for this
     * frame ([vals]: the plan's values).
     */
    fun apply(m: VisualMod, node: String, mods: List<VisualMod>, ov: List<Override>, vals: FloatArray): List<VisualMod> {
        if (ov.isEmpty()) return mods
        return mods.map { fx ->
            val mine = ov.filter { it.mod == fx.id }
            if (mine.isEmpty()) fx else fx.copy(params = fx.params + mine.mapNotNull { o ->
                val p = fx.spec.param(o.key) ?: return@mapNotNull null
                val from = fx.p(o.key)
                val to = m.params[NodeGraph.key(node, o.to)] ?: p.max
                val t = vals.getOrElse(o.t) { 0f }.coerceIn(0f, 1f)
                val v = from + (to - from) * t
                o.key to if (p.kind == ParamKind.INT) Math.round(v).toFloat() else v
            })
        }
    }
}
