package com.subspace.stickerlab.data

import com.subspace.stickerlab.anim.TAU
import com.subspace.stickerlab.anim.hash01
import java.util.EnumMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/**
 * Settings all effects of a kind have besides their own: the camera moves, the lights and the warps. How it plays, where it
 * wanders, turned, mirrored, in cells, blurred by its own movement, its colors apart; for lights how they burn, their colors
 * over the loop, the look of beams and pools. They are ordinary settings of the effect (keys starting with [MARK]); at
 * their defaults nothing changes. What they do is drawn around the effect's own drawing ([com.subspace.stickerlab.anim.drawGrouped]).
 */
object GroupFx {
    const val MARK = "grp"
    const val PLAY = "grpPlay"; const val STEPS = "grpSteps"; const val REST = "grpRest"; const val SURGE = "grpSurge"
    const val WANDER = "grpWander"; const val FAR = "grpFar"; const val LAPS = "grpLaps"
    const val TURN = "grpTurn"; const val FLIP = "grpFlip"; const val CELLS = "grpCells"
    const val BLUR = "grpBlur"; const val APART = "grpApart"; const val BEHIND = "grpBehind"
    const val BURN = "grpBurn"; const val BURNS = "grpBurns"; const val DEEP = "grpDeep"
    const val HUE = "grpHue"; const val HUES = "grpHues"; const val COLOR = "grpColor"
    const val BEAM = "grpBeam"; const val STRIPES = "grpStripes"; const val POOL = "grpPool"

    /** Lights with a Turned of their own meaning: they already have an angle, a side or a point it goes round. */
    private val ANGLES = setOf("turn", "angle", "rot", "freeAngle")
    private val ROAMS = setOf("route", "path", "wander", "grpWander")
    /** Bones are no warp to wrap; a melting drip and the like keep their gravity. */
    private val NOT = setOf(EffectType.BEND, EffectType.SIM_WATER, EffectType.MORPH_SHAPE)

    private enum class Kind { CAMERA, WARP, LIGHT, SPOT }

    private fun kind(s: EffectSpec): Kind? = if (s.type in NOT) null else when (FxCategories.of(s.type, s.group)) {
        FxCat.CAMERA -> Kind.CAMERA
        FxCat.WARP, FxCat.WARP_SQUISH -> Kind.WARP
        FxCat.SPOTLIGHTS -> Kind.SPOT
        FxCat.LIGHT, FxCat.SCREEN_LIGHT, FxCat.SCREEN_LAMP, FxCat.SCREEN_OUTSIDE -> Kind.LIGHT
        else -> null
    }

    private fun f(key: String, label: String, min: Float, max: Float, def: Float, track: TrackHint = TrackHint.PLAIN, format: String? = null, on: (((String) -> Float) -> Boolean)? = null) =
        ParamSpec(key, label, min, max, def, ParamKind.FLOAT, track = track, format = format, visible = on)
    private fun n(key: String, label: String, min: Int, max: Int, def: Int, on: (((String) -> Float) -> Boolean)? = null) =
        ParamSpec(key, label, min.toFloat(), max.toFloat(), def.toFloat(), ParamKind.INT, track = TrackHint.SPEED, format = "%.0f", visible = on)
    private fun ch(key: String, label: String, vararg o: String) = ParamSpec(key, label, 0f, o.size - 1f, 0f, ParamKind.CHOICE, o.toList())
    private fun at(key: String, vararg of: Int): ((String) -> Float) -> Boolean = { k -> Math.round(k(key)) in of }
    private fun set(key: String): ((String) -> Float) -> Boolean = { k -> k(key) >= 0.5f }

    private val play = listOf(
        ch(PLAY, "Plays", "Straight on", "Backward", "Back and forth", "In steps", "Rests at the end", "In surges"),
        n(STEPS, "Steps per loop", 2, 32, 8, at(PLAY, 3)),
        f(REST, "Rests for", 0.05f, 0.9f, 0.4f, TrackHint.WIDTH, on = at(PLAY, 4)),
        n(SURGE, "Surges per loop", 1, 12, 3, at(PLAY, 5)),
    )
    private val wander = listOf(
        ch(WANDER, "Wanders", "Stays in place", "In a circle", "Side to side", "Up and down", "Figure eight", "Jumps about"),
        f(FAR, "Wanders how far", 0f, 1f, 0.4f, TrackHint.WIDTH, on = set(WANDER)),
        n(LAPS, "Rounds per loop", -4, 4, 1, set(WANDER)),
    )
    private val turn = f(TURN, "All of it turned", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°")
    private val flip = ParamSpec(FLIP, "Mirrored", 0f, 1f, 0f, ParamKind.BOOL)
    private val moved = listOf(
        f(BLUR, "Blurred by its movement", 0f, 1f, 0f, TrackHint.SOFTNESS),
        f(APART, "Red and blue lag apart", 0f, 1f, 0f),
    )
    private val burn = listOf(
        ch(BURN, "Burns", "Steady", "Flickers", "Pulses", "Blinks", "Strobes", "Fails now and then"),
        n(BURNS, "Times per loop", 1, 24, 4, set(BURN)),
        f(DEEP, "How dark in between", 0f, 1f, 0.8f, TrackHint.OPACITY, on = set(BURN)),
    )
    private val hues = listOf(
        ch(HUE, "Colors change", "As they are", "Through the rainbow", "To a second color", "In color steps"),
        n(HUES, "Changes per loop", 1, 8, 1, set(HUE)),
    )
    private val spot = listOf(
        ch(BEAM, "Beams", "As they are", "Soft beam", "Hard beam", "Striped beam", "Shimmering beam"),
        n(STRIPES, "Stripes", 2, 16, 6, at(BEAM, 3, 4)),
        ch(POOL, "Pool of light", "Round", "Ring", "Window", "Stripes", "Dots").copy(pick = ParamPick.SHAPE),
    )
    private val second = ColorSpec(COLOR, "Second color", 0xFF35A0FF.toInt())

    private val byKey: Map<String, ParamSpec> = (play + wander + turn + flip + n(CELLS, "In cells", 1, 4, 1) + moved + ch(BEHIND, "Behind it", "Nothing", "Blurred copy", "Dark copy", "The still picture") + burn + hues + spot).associateBy { it.key }
    private val types = EnumMap<EffectType, Kind>(EffectType::class.java)

    /** The effects that have some of them. */
    fun offered(type: EffectType) = type in types

    fun extend(s: EffectSpec): EffectSpec {
        val k = kind(s) ?: return s
        if (s.params.isEmpty()) return s
        types[s.type] = k
        val keys = s.params.map { it.key }.toSet()
        val timed = "speed" in keys
        // (one that turns or roams itself does not need it twice; a sweep moved aside would start in the picture)
        val turns = if (keys.any { it in ANGLES }) emptyList() else listOf(turn)
        val roams = if (keys.any { it in ROAMS } || s.type == EffectType.SHINE) emptyList() else wander
        val more = when (k) {
            Kind.CAMERA -> (if (timed) play else emptyList()) + turns + flip + (if (timed) moved else emptyList()) + byKey.getValue(BEHIND)
            Kind.WARP -> (if (timed) play else emptyList()) + roams + turns + flip + byKey.getValue(CELLS) + moved
            Kind.LIGHT, Kind.SPOT -> (if (timed) play else emptyList()) + (if (FxCategories.of(s.type, s.group) in setOf(FxCat.LIGHT, FxCat.SPOTLIGHTS)) roams else emptyList()) + flip + burn +
                (if (s.colors.isNotEmpty()) hues else emptyList()) + if (k == Kind.SPOT && s.type != EffectType.SPOT_IRIS) spot else emptyList()
        }
        return s.copy(params = s.params + more, colors = if (more.any { it.key == HUE }) s.colors + second else s.colors)
    }

    /** Whether [m] offers its color [c] now: the second color only where the colors change to it, a gradient's only as many as it has. */
    fun shows(m: Effect, c: ColorSpec) = if (c.key == COLOR) Math.round(m.p(HUE)) == 2 else Gradients.shows(m, c.key)

    /** Whether any of them is set. Cheap: asked for every effect of every frame. */
    fun used(m: Effect): Boolean {
        if (m.params.isEmpty() || m.type !in types) return false
        return m.params.any { (k, v) -> k.startsWith(MARK) && byKey[k]?.let { it.default != v } == true }
    }

    /** One that changes more than the time it plays at. */
    fun drawn(m: Effect): Boolean = used(m) && m.params.any { (k, v) -> k.startsWith(MARK) && k != PLAY && k != STEPS && k != REST && k != SURGE && byKey[k]?.let { it.default != v } == true }

    /** [m] without them: the effect as it is on its own. */
    fun plain(m: Effect) = m.copy(params = m.params.filterKeys { !it.startsWith(MARK) }, colors = m.colors - COLOR)

    /** The time [m] is at when the loop is at [t]: whole loops stay where they were. */
    fun time(m: Effect, t: Float): Float {
        val how = Math.round(m.params[PLAY] ?: return t)
        if (how == 0 || m.type !in types) return t
        val k = floor(t); val q = t - k
        return k + when (how) {
            1 -> if (q == 0f) 0f else 1f - q
            2 -> 1f - abs(1f - 2f * q)
            3 -> { val n = m.i(STEPS).coerceAtLeast(1); floor(q * n + 1e-4f) / n }
            4 -> { val on = 1f - m.p(REST).coerceIn(0f, 0.95f); if (q >= on) 0f else q / on }
            5 -> { val n = m.i(SURGE).coerceAtLeast(1); q - 0.9f * sin(TAU * n * q) / (TAU * n) }
            else -> q
        }
    }

    /** How far it has wandered at loop time [t], in shares of the frame (x, y); null = it stays. */
    fun wandered(m: Effect, t: Float): Pair<Float, Float>? {
        val how = Math.round(m.params[WANDER] ?: return null)
        val far = m.p(FAR) * 0.4f
        if (how == 0 || far <= 0f) return null
        val laps = m.i(LAPS); val a = TAU * laps * t
        return when (how) {
            1 -> far * sin(a + PI.toFloat() / 2f) to far * sin(a)
            2 -> far * sin(a) to 0f
            3 -> 0f to far * sin(a)
            4 -> far * sin(a) to far * 0.6f * sin(2f * a)
            else -> {
                val stops = 5 * abs(laps).coerceAtLeast(1); val v = (t - floor(t)) * stops; val i = floor(v).toInt().coerceIn(0, stops - 1)
                fun x(k: Int) = far * (2f * hash01(Math.floorMod(k, stops), 5, 811) - 1f)
                fun y(k: Int) = far * (2f * hash01(Math.floorMod(k, stops), 9, 812) - 1f)
                // a quick slide, then it stands
                val s = ((v - i) / 0.25f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
                (x(i) + (x(i + 1) - x(i)) * s) to (y(i) + (y(i + 1) - y(i)) * s)
            }
        }
    }

    /** How strong its light is at loop time [t], 0..1. */
    fun burning(m: Effect, t: Float): Float {
        val how = Math.round(m.params[BURN] ?: return 1f)
        if (how == 0) return 1f
        val n = m.i(BURNS).coerceAtLeast(1); val v = (t - floor(t)) * n; val i = floor(v).toInt().coerceIn(0, n - 1); val q = v - i
        val off = when (how) {
            1 -> { val s = Math.floorMod(floor((t - floor(t)) * n * 6f).toInt(), n * 6); hash01(s, 3, 821).let { it * it } }
            2 -> 0.5f + 0.5f * kotlin.math.cos(TAU * q)
            3 -> if (q < 0.5f) 0f else 1f
            4 -> if (q < 0.18f) 0f else 1f
            // mostly on; about every third time it stutters out
            else -> if (n > 1 && hash01(i, 7, 822) > 0.45f) 0f else if (q in 0.3f..0.36f || q in 0.42f..0.62f) 1f else 0f
        }
        return 1f - off * m.p(DEEP)
    }

    /** Its colors at loop time [t]; null = as they are. */
    fun colors(m: Effect, t: Float): Map<String, Int>? {
        val how = Math.round(m.params[HUE] ?: return null)
        if (how == 0) return null
        val n = m.i(HUES).coerceAtLeast(1); val q = t * n
        return m.spec.colors.filter { it.key != COLOR }.associate { cs ->
            val c = m.c(cs.key)
            cs.key to when (how) {
                2 -> { val k = 0.5f - 0.5f * kotlin.math.cos(TAU * q); (c and 0xFF000000.toInt()) or (com.subspace.stickerlab.anim.Px.lerp(c, m.c(COLOR), k) and 0xFFFFFF) }
                else -> {
                    val hsv = FloatArray(3); android.graphics.Color.colorToHSV(c, hsv)
                    val by = q - floor(q)
                    hsv[0] = (hsv[0] + 360f * if (how == 3) floor(by * 6f + 1e-4f) / 6f else by) % 360f
                    // (white light has no color to turn: it gets one)
                    if (hsv[2] > 0.15f) hsv[1] = maxOf(hsv[1], 0.6f)
                    android.graphics.Color.HSVToColor(c ushr 24, hsv)
                }
            }
        }
    }
}
