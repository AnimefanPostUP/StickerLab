package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectSpec
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Effects that draw copies of the element, with a depth of its own for each: the camera's field of
 * view then shows them as layers ([NodeCopies]: the element is drawn once per layer, with only that
 * layer's copies, [Gx.own]). Layer 0 is the element itself and everything that is not a copy.
 */
object CopyDepth {
    /** What a layer's [Kind] unit is multiplied with (more = further away), and how far each is off by chance. */
    const val KEY = "copyDepth"
    const val RANDOM = "copyDepthRnd"
    /** Copies scattered all over are put together in this many layers. */
    const val BINS = 8

    /**
     * [units]: how far back layer 1, 2, … is at loop time t (of the effect's own time), in steps or -1..1
     * around the element ([steps] = false). [random]: the layers stay the same copies all loop long.
     */
    private class Kind(val label: String, val steps: Boolean, val random: Boolean, val units: (m: Effect, t: Float) -> FloatArray)

    private fun fr(v: Float) = v - floor(v)
    private fun Effect.turned(t: Float) = i("speed") * t
    /** The whole steps per loop as the effects count them: at least one, 0 = standing still. */
    private fun Effect.flow(t: Float) = if (i("speed") == 0) 0f else fr(max(1, abs(i("speed"))) * t)

    /** Copy 1, 2, … each a step further. */
    private fun steps(count: String, max: Int = 64) = Kind("Depth per copy", true, true) { m, _ -> FloatArray(m.i(count).coerceIn(1, max)) { it + 1f } }
    private fun rows(count: String) = Kind("Depth per row", true, true) { m, _ -> FloatArray(m.i(count).coerceAtLeast(1)) { it + 1f } }
    /** Copies that move on through the steps: [z] = how many steps back copy k (from 0) is. */
    private fun moving(label: String = "Depth per copy", n: (Effect) -> Int, z: (Effect, Float, Int) -> Float) =
        Kind(label, true, false) { m, t -> FloatArray(n(m)) { max(0f, z(m, t, it)) } }
    /** All copies at one depth, apart from what [RANDOM] adds ([n] layers). */
    private fun flat(n: ((Effect) -> Int)? = null) = Kind("Depth of the copies", false, n != null) { m, _ -> FloatArray(n?.invoke(m) ?: 1) { 1f } }
    /** Copies in front of and behind the element: [z] = -1 (nearest) .. 1. */
    private fun around(n: (Effect) -> Int, z: (Effect, Float, Int) -> Float) = Kind("Depth of the copies", false, false) { m, t -> FloatArray(n(m)) { z(m, t, it) } }
    private fun back(layers: Int) = Kind("Depth of the copies", false, true) { _, _ -> FloatArray(layers) { (it + 0.5f) / layers } }

    private fun count(m: Effect) = m.i("count").coerceAtLeast(1)
    /** As [Gx.hash]. */
    private fun hash(m: Effect, k: Int, a: Int) = hash01(k, a, m.i("seed") * 7919 + 17)

    private val kinds: Map<EffectType, Kind> = buildMap {
        for (t in listOf(
            EffectType.TRAIL, EffectType.AFTERIMAGE, EffectType.ONION_SKIN, EffectType.SPIRAL_CLONES, EffectType.NESTED_COPIES, EffectType.CARD_FAN, EffectType.ECHO_LADDER,
            EffectType.SNAKE_CHAIN, EffectType.SHADOW_CLONES, EffectType.CHORUS_LINE, EffectType.CONGA_LINE, EffectType.TOTEM_STACK, EffectType.SIZE_LINEUP,
            EffectType.INFINITE_MIRRORS, EffectType.STARBURST_COPIES, EffectType.DOMINO_ROW,
        )) put(t, steps("count"))
        put(EffectType.STROBE_PHOTO, steps("copies", 8))
        for (t in listOf(EffectType.PYRAMID_STACK, EffectType.ARMY_RANKS, EffectType.STADIUM_WAVE, EffectType.WAVE_GRID)) put(t, rows("rows"))
        put(EffectType.FLOCK_COPIES, Kind("Depth per row", true, true) { m, _ -> FloatArray(count(m) / 2 + 1) { it + 1f } })
        // (they flow outward, forward, up…: a copy's depth goes along, so the loop stays seamless)
        put(EffectType.FEEDBACK, moving(n = { it.i("copies").coerceIn(1, 12) }) { m, t, k -> k + 1f - fr(t * abs(m.i("speed"))) * Integer.signum(m.i("speed")) })
        put(EffectType.INFINITE_ZOOM, moving("Depth per level", { it.i("copies").coerceAtLeast(1) + 2 }) { m, t, k ->
            val sp = m.i("speed")
            k - 1f - (if (sp == 0) 0f else if (sp > 0) fr(t * sp) else 1f - fr(t * -sp))
        })
        put(EffectType.REVERSE_ECHO, moving(n = { 4 }) { m, t, k -> echo(m, t)[3 - k] * 4f })
        put(EffectType.DEPTH_QUEUE, moving(n = ::count) { m, t, k -> k + 1f - m.flow(t) })
        put(EffectType.STAIRWAY_COPIES, moving(n = ::count) { m, t, k -> k + 1f - (if (m.i("speed") == 0) 0f else fr(max(1, abs(m.i("speed"))) * (if (m.i("up") == 1) -t else t))) })
        put(EffectType.TUNNEL_COPIES, moving(n = { count(it) + 1 }) { m, t, k -> k + 1f - fr(m.turned(t)) })
        put(EffectType.COPY_FLOOR, moving("Depth per row", { 15 }) { m, t, k -> k + 1f - fr(m.turned(t)) })
        put(EffectType.COPY_WALL, moving("Depth per row", { 17 }) { m, t, k -> k + 1f - fr(m.turned(t)) })
        // rings and what floats around the element: the near side comes forward
        put(EffectType.ORBIT_COPIES, around(::count) { m, t, k -> -sin(TAU * (m.turned(t) + k.toFloat() / count(m))) })
        put(EffectType.CAROUSEL_COPIES, around(::count) { m, t, k -> -sin(TAU * (m.turned(t) / count(m) * 2f + k.toFloat() / count(m))) })
        put(EffectType.CIRCLE_DANCE, around(::count) { m, t, k -> -sin(TAU * fr(k.toFloat() / count(m) + m.turned(t))) })
        put(EffectType.TIME_RING, around(::count) { m, t, k -> -sin(TAU * (k.toFloat() / count(m) + m.turned(t)) - TAU / 4f) })
        put(EffectType.HELIX_COPIES, around({ count(it) * it.i("strands").coerceAtLeast(1) }) { m, t, k ->
            sin(TAU * (m.turned(t) + (k % count(m) + 0.5f) / count(m) * m.p("coil")) + (k / count(m)) * (TAU / m.i("strands").coerceAtLeast(1)))
        })
        put(EffectType.DEPTH_SCATTER, around(::count) { m, t, k ->
            val near = fr(max(1, abs(m.i("speed"))) * t + hash(m, k, 1))
            (4f * (if (m.i("dir") == 0) 1f - near else near) - 1f) / 3f
        })
        put(EffectType.HYPER_FLYBY, around(::count) { m, t, k ->
            val life = fr(max(1, abs(m.i("speed"))) * t + hash(m, k, 1)); val q = if (m.i("dir") == 0) life else 1f - life
            1f - 2f * q * q
        })
        for (t in listOf(EffectType.CROWD_SEA, EffectType.FLOATING_COPIES, EffectType.BOUNCE_HOUSE, EffectType.GALAXY_COPIES)) put(t, back(BINS))
        for (t in listOf(EffectType.COPY_RAIN, EffectType.TUMBLE_COPIES)) put(t, back(3))
        for (t in listOf(EffectType.RAINBOW_COPIES, EffectType.CLONE_BURST, EffectType.FERRIS_WHEEL, EffectType.FORMATION_MORPH, EffectType.STICKER_BOMB, EffectType.COPY_FORMATION)) put(t, flat { min(count(it), BINS) })
        for (t in listOf(EffectType.MANDALA_COPIES, EffectType.HEX_COPIES, EffectType.CHECKER_COPIES, EffectType.PARADE)) put(t, flat())
    }

    /** Where Reverse echo's four ghosts are on their way in (1 = far out), the farthest first. */
    fun echo(m: Effect, t: Float): FloatArray {
        val sp = m.i("speed")
        return FloatArray(4) { fr(it / 4f - (if (m.i("way") == 1) -sp else sp) * t + 0.06f) }.also { it.sortDescending() }
    }

    /** 1 = only the copies are drawn, not the element they are made of. */
    const val HIDE = "hideOwn"
    /** Those that never draw the element where it is, or ask for it in a setting of their own. */
    private val WITHOUT = setOf(
        EffectType.CROWD_SEA, EffectType.WAVE_GRID, EffectType.STADIUM_WAVE, EffectType.BOUNCE_HOUSE, EffectType.SNAKE_CHAIN, EffectType.INFINITE_ZOOM,
    )
    private val hiding: Set<EffectType> by lazy { kinds.keys - WITHOUT + setOf(EffectType.CLONE_RING, EffectType.STACK_COPIES, EffectType.ESCALATOR) }
    /** The effects with that switch. */
    val hideable: Set<EffectType> get() = hiding

    fun hides(m: Effect) = (m.params[HIDE] ?: 0f) > 0.5f && m.type in hiding
    /** [m] as it is drawn: hiding the element, its copies take the element's place instead of going behind it, over it… */
    fun alone(m: Effect) = if (hides(m)) m.copy(blend = com.subspace.stickerlab.data.ModBlend.REPLACE) else m

    val types: Set<EffectType> get() = kinds.keys

    /** [s] with the depth settings of its copies. */
    fun extend(s: EffectSpec): EffectSpec {
        val hide = if (s.type in hiding) listOf(ParamSpec(HIDE, "Hide the original", 0f, 1f, 0f, com.subspace.stickerlab.data.ParamKind.BOOL)) else emptyList()
        val k = kinds[s.type] ?: return if (hide.isEmpty()) s else s.copy(params = s.params + hide)
        val r = if (k.steps) 0.5f else 2f
        return s.copy(params = s.params + hide + listOfNotNull(
            ParamSpec(KEY, k.label, -r, r, 0f, format = "%+.2f"),
            if (k.random) ParamSpec(RANDOM, "Random depth", 0f, 1f, 0f, format = "%.2f") else null,
        ))
    }

    /** How much further away each layer of copies of [m] is than the element at loop time [t] (the first = layer 1); null = as far as it. */
    fun of(m: Effect, t: Float): FloatArray? {
        val k = kinds[m.type] ?: return null
        val d = m.p(KEY); val r = if (k.random) m.p(RANDOM) else 0f
        if (d == 0f && r == 0f) return null
        val own = if (m.spec.timed && (!m.timing.isLinear || m.offset != 0f)) m.timing.warp(shifted(t, m.offset), abs(m.i("speed")).coerceAtLeast(1)) else t
        val u = k.units(m, own)
        return FloatArray(u.size) { u[it] * d + if (r == 0f) 0f else r * (2f * hash01(it + 1, 71, 5) - 1f) }
    }
}
