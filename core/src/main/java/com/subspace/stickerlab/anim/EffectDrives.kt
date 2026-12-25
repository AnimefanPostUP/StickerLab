package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ColorSpec
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.VisualMod

/**
 * Values of an Effect stack node's effects driven from the graph (docs/node-system.md "Driven
 * effect values"). Every number value has an input socket on the node, a factor 0..1: 0 = the
 * effect's own value, 1 = its "to" value (a hidden input of the node, [Drive.to]); it only does
 * something once a wire is in the socket ([active]).
 *
 * A factor that is the same everywhere just sets the value. A per-pixel one (a texture, a field) is
 * done by running the stack at a few levels of that value (the node's Levels setting) and blending
 * the results per pixel between the two levels around the factor there. Every effect works this way
 * without changes of its own; the cost is one stack run per level (per combination of levels when
 * more values vary, at most [MAX_RUNS]).
 */
object EffectDrives {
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

    /** Values that can be driven: numbers and switches (on while the input is over half); not choices. */
    fun drivable(p: ParamSpec) = p.kind != ParamKind.CHOICE

    /** Every number value of every effect of [n]: each has its input socket at all times. */
    fun of(n: GNode): List<Found> = n.mods.flatMap { fx ->
        (fx.spec.params.filter(::drivable) + OPACITY + listOfNotNull(OFFSET.takeIf { fx.spec.timed }) + switches(fx)).map { Found(Drive(fx.id, it.key), fx, it) }
    }

    /** Every effect's opacity, as a value that can be driven too. */
    val OPACITY = ParamSpec("@opacity", "Opacity", 0f, 1f, 1f, track = com.subspace.stickerlab.data.TrackHint.OPACITY)

    /** A timed effect's time offset (part of a loop). */
    val OFFSET = ParamSpec("@offset", "Time offset", 0f, 1f, 0f)

    private fun switch(key: String, label: String) = ParamSpec(key, label, 0f, 1f, 0f, kind = ParamKind.BOOL)
    val ON = switch("@on", "Effect on")
    val CLIP = switch("@clip", "Shape only")
    val REPEAT = switch("@repeat", "Repeat elements")

    /** The switches every effect has, besides those among its values. */
    fun switches(fx: VisualMod): List<ParamSpec> = listOfNotNull(ON, CLIP, REPEAT.takeIf { SceneReach.hasElements(fx.type) })

    /** [fx]'s value [key] (its opacity for [OPACITY]'s key, 1 / 0 for a switch). */
    fun value(fx: VisualMod, key: String): Float = when (key) {
        OPACITY.key -> fx.opacity
        OFFSET.key -> fx.offset
        ON.key -> if (fx.on) 1f else 0f
        CLIP.key -> if (fx.clip) 1f else 0f
        REPEAT.key -> if (fx.repeat) 1f else 0f
        else -> fx.p(key)
    }

    /**
     * The ones that do something in [g]: a wire is in their socket (or [GNode.drive] of an older
     * file lists them: those kept their factor slider).
     */
    fun active(n: GNode, g: NodeGraph): List<Found> = of(n).filter { g.linkInto(n.id, it.d.sock) != null || it.d.id in n.drive }

    /** The "to" value a drive starts with: a good step away from the effect's value [from]. */
    fun startTo(p: ParamSpec, from: Float): Float {
        val step = p.span * 0.35f
        val v = if (from + step <= p.max) from + step else from - step
        return p.clamp(v)
    }

    /** A color of an effect: its socket takes the color itself (no factor; the same everywhere). */
    class FoundColor(val d: Drive, val fx: VisualMod, val spec: ColorSpec)

    /** Color [key] as a [Drive.key]. */
    fun colorKey(key: String) = "#$key"

    /** Every color of every effect of [n]: each has an input socket. */
    fun colorsOf(n: GNode): List<FoundColor> = n.mods.flatMap { fx -> fx.spec.colors.filter { !it.hidden }.map { FoundColor(Drive(fx.id, colorKey(it.key)), fx, it) } }

    /** Those with a wire in [g]. */
    fun activeColors(n: GNode, g: NodeGraph): List<FoundColor> = colorsOf(n).filter { g.linkInto(n.id, it.d.sock) != null }

    private val cache = HashMap<List<Any>, NodeDef>()

    /** The Effect stack definition for [n] with a socket for every number value of its effects (null: no effects). */
    fun def(n: GNode): NodeDef? {
        if (n.mods.isEmpty()) return null
        val sig: List<Any> = n.mods.flatMap { listOf(it.id, it.type, it.title) }
        return synchronized(cache) {
            if (cache.size > 64) cache.clear()
            cache.getOrPut(sig) { make(n.mods, of(n), colorsOf(n)) }
        }
    }

    private fun make(mods: List<VisualMod>, fs: List<Found>, cs: List<FoundColor>): NodeDef = with(NodeDsl) {
        val base = NodeLib.def(NodeLib.EFFECTS)!!
        val socks = fs.map { f -> fIn(f.d.sock, "${f.fx.title} · ${f.spec.label}", 0f, 0f, 1f, 0.01f) }
        val tos = fs.map { f -> fIn(f.d.to, "${f.fx.title} · ${f.spec.label} to", f.spec.max, f.spec.min, f.spec.max, hidden = true) }
        val cols = cs.map { f -> cIn(f.d.sock, "${f.fx.title} · ${f.spec.label}", f.spec.default.toLong()) }
        NodeDef(
            base.id, base.label, base.cat, base.desc, base.ins + socks + cols + tos,
            // the picture after each effect
            base.outs + mods.map { Sock(NodeLib.itemOut(it.id), "After ${it.title}", ST.IMAGE) },
            listOf(count(LEVELS, "Levels", 3, 2, 8)),
        ) {
            base.build(this)
            for (fx in mods) outImg(NodeLib.itemOut(fx.id)) { stack(img("image"), fx.id) }
        }
    }

    /** Value [key] of effect [mod] set from its own value toward node input [to] by IR value [t] (0..1); a color ([colorKey]): [t] and [gba] are its red, green, blue and alpha. */
    class Override(val mod: String, val key: String, val to: String, val t: Int, val gba: IntArray? = null) {
        /** Every IR value it reads. */
        val reads: IntArray get() = if (gba == null) intArrayOf(t) else intArrayOf(t) + gba
    }

    /**
     * [mods] (of Effect stack node [node] in Node effect [m]) with the values of [ov] set for this
     * frame ([vals]: the plan's values).
     */
    fun apply(m: VisualMod, node: String, mods: List<VisualMod>, ov: List<Override>, vals: FloatArray): List<VisualMod> {
        if (ov.isEmpty()) return mods.filter { it.on }
        return mods.map { fx ->
            val mine = ov.filter { it.mod == fx.id }
            if (mine.isEmpty()) return@map fx
            fun driven(o: Override, p: ParamSpec, from: Float): Float {
                val to = m.params[NodeGraph.key(node, o.to)] ?: startTo(p, from)
                val t = vals.getOrElse(o.t) { 0f }.coerceIn(0f, 1f)
                if (p.kind == ParamKind.BOOL) return if (t > 0.5f) 1f else 0f
                val v = from + (to - from) * t
                return if (p.kind == ParamKind.INT) Math.round(v).toFloat() else v
            }
            val op = mine.firstOrNull { it.key == OPACITY.key }
            val off = mine.firstOrNull { it.key == OFFSET.key }
            fun flag(p: ParamSpec, from: Boolean) = mine.firstOrNull { it.key == p.key }?.let { driven(it, p, 0f) > 0.5f } ?: from
            fx.copy(
                on = flag(ON, fx.on), clip = flag(CLIP, fx.clip), repeat = flag(REPEAT, fx.repeat),
                params = fx.params + mine.filter { !it.key.startsWith("@") }.mapNotNull { o ->
                    val p = fx.spec.param(o.key) ?: return@mapNotNull null
                    o.key to driven(o, p, fx.p(o.key))
                },
                colors = fx.colors + mine.filter { it.gba != null }.map { o ->
                    fun ch(i: Int) = Math.round(vals.getOrElse(i) { 0f }.let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f } * 255f)
                    o.key.removePrefix("#") to ((ch(o.gba!![2]) shl 24) or (ch(o.t) shl 16) or (ch(o.gba[0]) shl 8) or ch(o.gba[1]))
                },
                opacity = op?.let { driven(it, OPACITY, fx.opacity).coerceIn(0f, 1f) } ?: fx.opacity,
                offset = off?.let { driven(it, OFFSET, fx.offset) } ?: fx.offset,
            )
        }.filter { it.on }
    }
}
