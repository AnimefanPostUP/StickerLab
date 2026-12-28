package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeDefaults
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import com.subspace.stickerlab.data.VisualMod

/**
 * The values of a Node effect's nodes as ordinary effect values ("<node id>.<key>", a vector's
 * parts "<key>.x" / ".y" / ".z" / ".w"): their defaults, names, ranges and slider looks, so property
 * paths of them (global values, links, curves, the property panel) work as for any other effect
 * setting.
 */
object NodeValues {
    /** A value of node [node]: input [sock] ([part] of a vector, -1 = all of it) or setting [prop]. */
    class Found(val node: GNode, val def: NodeDef, val sock: Sock?, val part: Int, val prop: Prop?)

    fun graph(m: VisualMod): NodeGraph = m.graph ?: NodeDefaults.graph

    fun find(m: VisualMod, key: String): Found? {
        val g = graph(m)
        val n = g.node(key.substringBefore('.')) ?: return null
        val def = NodeLib.of(n) ?: return null
        val rest = key.substringAfter('.', "")
        if (rest.isEmpty()) return null
        def.input(rest)?.let { return Found(n, def, it, -1, null) }
        def.prop(rest)?.let { return Found(n, def, null, -1, it) }
        val part = when (rest.substringAfterLast('.')) { "x" -> 0; "y" -> 1; "z" -> 2; "w" -> 3; else -> return null }
        val s = def.input(rest.substringBeforeLast('.'))?.takeIf { it.type == ST.VECTOR } ?: return null
        return Found(n, def, s, part, null)
    }

    /** The value [key] has while the effect does not store it. */
    fun default(m: VisualMod, key: String): Float? {
        val f = find(m, key) ?: return null
        f.prop?.let { return it.def.toFloat() }
        val s = f.sock ?: return null
        return if (s.type == ST.COLOR) null else s.def.getOrElse(f.part.coerceAtLeast(0)) { 0f }
    }

    fun defaultColor(m: VisualMod, key: String): Int? = find(m, key)?.sock?.takeIf { it.type == ST.COLOR }?.defColor

    /** "Noise texture: Scale" (a vector's part: "Mapping: Location X"). */
    fun label(m: VisualMod, key: String): String? {
        val f = find(m, key) ?: return null
        val own = f.prop?.label ?: (f.sock!!.label + when (f.part) { 0 -> " X"; 1 -> " Y"; 2 -> " Z"; 3 -> " W"; else -> "" })
        return "${f.def.label}: $own"
    }

    /**
     * The slider of [key]: the input's own range, or (an open one) a range around [value];
     * settings as choices, whole numbers or switches. [label] = the name shown (default: [NodeValues.label]).
     */
    fun spec(m: VisualMod, key: String, value: Float? = null, label: String? = null): ParamSpec? {
        val f = find(m, key) ?: return null
        val name = label ?: label(m, key) ?: key
        f.prop?.let { p ->
            return when {
                p.toggle -> ParamSpec(key, name, 0f, 1f, p.def.toFloat(), ParamKind.BOOL)
                p.options.isNotEmpty() -> ParamSpec(key, name, 0f, (p.options.size - 1).toFloat(), p.def.toFloat(), ParamKind.CHOICE, p.options)
                else -> ParamSpec(key, name, p.min.toFloat(), p.max.toFloat(), p.def.toFloat(), ParamKind.INT, format = "%.0f")
            }
        }
        val s = f.sock ?: return null
        if (s.type != ST.FLOAT && s.type != ST.VECTOR) return null
        val def = s.def.getOrElse(f.part.coerceAtLeast(0)) { 0f }
        val v = value ?: m.params[key] ?: def
        val r = maxOf(1f, kotlin.math.abs(def) * 4f, kotlin.math.abs(v) * 2f)
        val lo = if (s.type == ST.FLOAT && s.min > -1000f) s.min else -r
        val hi = if (s.type == ST.FLOAT && s.max < 1000f) s.max else r
        val fmt = when {
            s.step >= 1f -> "%.0f"
            s.step >= 0.1f -> "%.1f"
            s.step >= 0.01f -> "%.2f"
            else -> "%.3f"
        }
        val track = if (f.part >= 0) TrackHint.PLAIN else trackHint(s.key, s.label)
        return ParamSpec(key, name, lo, hi, def, if (s.step >= 1f) ParamKind.INT else ParamKind.FLOAT, track = track, format = fmt)
    }

    /** The track of an input named [label] (socket [key]), as the Effects tab would draw it. */
    fun trackHint(key: String, label: String): TrackHint {
        val l = label.lowercase()
        fun has(vararg w: String) = w.any { it in l }
        return when {
            has("hue") -> TrackHint.HUE
            has("saturation") -> TrackHint.SATURATION
            has("contrast") -> TrackHint.CONTRAST
            has("bright", "gamma") || key == "val" -> TrackHint.EXPOSURE
            has("alpha", "factor") -> TrackHint.OPACITY
            has("angle", "rotation") -> TrackHint.ANGLE
            has("rough", "distortion", "random", "seed") -> TrackHint.NOISE
            has("cycles", "loops", "phase", "speed") -> TrackHint.SPEED
            has("scale", "size", "radius", "distance", "width", "height") -> TrackHint.WIDTH
            else -> TrackHint.PLAIN
        }
    }
}
