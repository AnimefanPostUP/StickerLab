package com.subspace.stickerlab.anim

import android.graphics.Color
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * How far (frame pixels) an element's effects can carry what is drawn at one place to another:
 * a blur or glow spreads the picture by its radius, a shadow moves it by its distance, and so on.
 * Picture that sticks out of the frame up to that far is brought into the frame by them, so it
 * must be drawn too (room around the layer), else they show a hard cut at the frame edge.
 *
 * The sizes follow the effects' own drawing (same factors of the unit, the frame size). Effects
 * not listed carry nothing far (colors, filters, overlays drawn in place): 0.
 */
object EffectReach {
    /** How far (shares of the frame) the effects that push the picture about push it at most; null = [m] is none of them. */
    fun push(m: Effect): Float? = when (m.type) {
        EffectType.WAVE -> m.p("amount") * 0.06f * (1f + 0.6f * m.p("second"))
        // waves, noise and cells push along both axes at once, the others along one; the fine detail comes on top
        EffectType.DISPLACE -> m.p("amount") * 0.05f * ((if (m.i("pattern") in intArrayOf(0, 1, 5)) 1.42f else 1f) + 1.42f * m.p("detail")) * (1f + 0.7f * m.p("split"))
        EffectType.SIM_WATER -> m.p("amount") * 0.07f * 1.42f * (1f + 0.5f * m.p("fringe"))
        EffectType.HEAT_HAZE -> m.p("amount") * 0.015f
        // (the further from the element's middle, the more: at most about across the frame)
        EffectType.ROLLING_SHUTTER -> m.p("amount") * 0.12f * ((if (m.i("speed") == 0) 0f else 0.75f) + if (m.p("jello") > 0.5f) 0.25f else 0f)
        EffectType.GLITCH -> m.p("amount") * 0.15f + m.p("split") * 0.06f
        else -> null
    }

    /** The reach of effect [m] on a frame of [s] pixels; [half] = half the element's box. */
    fun of(m: Effect, s: Float, half: Float = s / 2): Float {
        if (!m.on || m.opacity <= 0f) return 0f
        return extra(m, s, half) + when (m.type) {
            // a Gaussian reaches about twice its radius before it fades out (sigma ≈ 0.58 r)
            EffectType.BLUR -> if (m.i("kind") == 0) 2f * m.p("radius") * 0.06f * s else 0.12f * s
            EffectType.GLOW -> m.p("offset") * 0.1f * s + 2f * (1f + (if (Color.alpha(m.c("color2")) > 0) m.p("radius") * 2.2f + 0.3f else m.p("radius")) * 0.08f * s)
            EffectType.OUTLINE -> (m.p("width") * (if (m.i("style") != 0) 1.5f else 1f) + m.p("second")) * 0.04f * s
            EffectType.SHADOW ->
                (if (m.i("style") == 1) 0.12f * s
                else m.p("distance") * 0.1f * s + 2f * m.p("blur") * 0.05f * s) * max(1f, m.p("size")) + max(0f, m.p("size") - 1f) * 2f * half
            // jitter grows the split up to 1.2×
            EffectType.RGB_SPLIT -> m.p("amount") * 0.04f * s * (if (m.i("speed") > 0) 1.2f else 1f)
            // scaled up to 1 + amount / 4 around its center: the far side of the frame moves most
            EffectType.ZOOM_BLUR -> m.p("amount") * 0.25f * s + abs(m.p("twist")) * 0.75f * half
            // tilted: its far side narrows and flattens toward the middle
            EffectType.PERSPECTIVE -> m.p("amount").let(::abs) * max(0.6f * m.p("taper"), 0.5f * m.p("flat")) * half
            EffectType.EXTRUDE -> m.p("depth") * 0.1f * s
            EffectType.LONG_SHADOW -> m.p("length") * 0.6f * s
            EffectType.FLAME_OUTLINE -> m.p("height") * 0.12f * s
            EffectType.AFTERIMAGE -> {
                val n = m.i("count")
                // turned copies: the corners swing out (at most across the whole element)
                val swing = if (m.p("spin") == 0f) 0f else min(2f, abs(m.p("spin")) * n * 0.01746f) * 1.42f * half
                m.p("drift") * 0.12f * s * n + abs(m.p("grow")) * 0.08f * n * half + swing
            }
            EffectType.TRAIL -> {
                val n = m.i("count")
                m.p("drift") * 0.12f * s * n + max(0f, m.p("grow")) * 0.08f * n * half
            }
            // its Effects nodes: the farthest one (each spreads its own image)
            // its Effects nodes (the farthest one), and how far the graph itself moves the picture
            // (offsets, Repeat copies… see NodeReach)
            EffectType.NODE_FX -> max(
                m.graph?.nodes.orEmpty().filter { !it.muted && it.mods.isNotEmpty() }.maxOfOrNull { of(it.mods, s, half) + SampleReach.of(it.mods, { SampleReach.Area.frame(0) }) * s } ?: 0f,
                NodeReach.of(m, s, half),
            )
            EffectType.GRAB_PASS, EffectType.MASK -> of(com.subspace.stickerlab.data.Grabs.nodes(m), s, half)
            else -> WarpFx.reach(m, half)
        }
    }

    /** What the later settings add ([com.subspace.stickerlab.data.ExtraSpecs]). */
    private fun extra(m: Effect, s: Float, half: Float): Float {
        if (!com.subspace.stickerlab.data.ExtraSpecs.used(m)) return 0f
        return when (m.type) {
            EffectType.OUTLINE -> (m.p("space") * 0.05f + (m.i("lines") - 1) * (m.p("width") * 0.04f + m.p("between") * 0.05f) + (m.p("wobble") + m.p("uneven")) * 0.02f) * s
            EffectType.SHADOW -> (m.p("soften") * 0.12f + m.p("jump") * 0.3f) * s
            EffectType.FLAME_OUTLINE -> ((if (m.i("sparks") > 0 || m.p("fumes") > 0f) 0.15f + m.p("height") * 0.2f else 0f) + m.p("gust") * 0.1f) * s
            EffectType.TRAIL -> (m.p("blurEach") * 0.1f + m.p("jit") * 0.1f + m.p("wave") * 0.07f) * s + min(2f, abs(m.p("spinEach")) * m.i("count") * 0.01746f) * 1.42f * half
            else -> 0f
        }
    }

    /** [mods] and the effects inside them (a Node effect's Effects nodes, all levels), for checks by type. */
    fun deep(mods: List<Effect>, depth: Int = 0): List<Effect> = if (depth >= 4) mods else mods.flatMap { m ->
        if (m.on && m.type == EffectType.NODE_FX) listOf(m) + deep(m.graph?.innerMods().orEmpty(), depth + 1) else listOf(m)
    }

    /** The reach of the effects [mods] drawn one after the other: each spreads what the ones before it spread. */
    fun of(mods: List<Effect>, s: Float, half: Float = s / 2): Float = mods.sumOf { of(it, s, half).toDouble() }.toFloat()
}
