package com.subspace.stickerlab.data

import kotlin.math.cos
import kotlin.math.floor

/**
 * Settings every effect has besides its own: **where** on the picture it applies, **when** in the loop it is on (its
 * rhythm) and a **gradient** in place of its colors (for effects that draw something of their own onto the picture).
 * They are kept with the effect's own settings under keys starting with "@"; at their defaults nothing changes. What they
 * do is in [com.subspace.stickerlab.anim.SharedDraw], around the effect's own drawing.
 */
object SharedFx {
    const val WHERE = "@where"
    const val BEAT = "@beat"
    const val GRAD = "@grad"

    /** Choices of [WHERE]. */
    const val EDGE = 1; const val MIDDLE = 2; const val SIDE = 3; const val BRIGHT = 4; const val DARK = 5; const val COLOR = 6; const val AROUND = 7

    private fun f(key: String, label: String, min: Float, max: Float, def: Float, track: TrackHint = TrackHint.PLAIN, format: String? = null, on: ((String) -> Float) -> Boolean) =
        ParamSpec(key, label, min, max, def, ParamKind.FLOAT, track = track, format = format, visible = on)
    private fun n(key: String, label: String, min: Int, max: Int, def: Int, on: ((String) -> Float) -> Boolean) =
        ParamSpec(key, label, min.toFloat(), max.toFloat(), def.toFloat(), ParamKind.INT, track = TrackHint.SPEED, format = "%.0f", visible = on)
    private fun ch(key: String, label: String, vararg o: String) = ParamSpec(key, label, 0f, o.size - 1f, 0f, ParamKind.CHOICE, o.toList(), menu = true)
    private fun kind(key: String, vararg of: Int): ((String) -> Float) -> Boolean = { k -> Math.round(k(key)) in of }

    val whereParams = listOf(
        ch(WHERE, "Where", "Everywhere", "Near the edge", "In the middle", "From one side", "Bright parts", "Dark parts", "One color", "Around the point"),
        f("@size", "Reach", 0f, 1f, 0.5f, TrackHint.WIDTH, on = kind(WHERE, 1, 2, 3, 4, 5, 6, 7)),
        f("@soft", "Soft border", 0f, 1f, 0.4f, TrackHint.SOFTNESS, on = kind(WHERE, 1, 2, 3, 4, 5, 6, 7)),
        f("@turn", "From", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°", kind(WHERE, 3)),
        ParamSpec("@flip", "Everywhere but there", 0f, 1f, 0f, ParamKind.BOOL, visible = kind(WHERE, 1, 2, 3, 4, 5, 6, 7)),
    )

    val beatParams = listOf(
        ch(BEAT, "When", "All the time", "Once", "Bursts", "Double beat", "Random moments", "8 steps"),
        n("@times", "Times per loop", 1, 16, 4, kind(BEAT, 2, 3, 4)),
        f("@length", "On for", 0.05f, 1f, 0.4f, TrackHint.WIDTH, on = kind(BEAT, 1, 2, 3, 4)),
        f("@from", "Starts at", 0f, 1f, 0f, TrackHint.STROBE, on = kind(BEAT, 1)),
        f("@fade", "Fades in and out", 0f, 1f, 0.3f, TrackHint.SOFTNESS, on = kind(BEAT, 1, 2, 3, 4, 5)),
        n("@pick", "Another random", 0, 99, 1, kind(BEAT, 4)),
    ) + (1..8).map { ParamSpec("@s$it", "Step $it", 0f, 1f, if (it % 2 == 1) 1f else 0f, ParamKind.BOOL, visible = kind(BEAT, 5)) }

    val gradParams = listOf(
        ch(GRAD, "Gradient", "Its own colors", "Across", "From the middle", "Around", "Rainbow across", "Rainbow around"),
        f("@gturn", "Gradient angle", -180f, 180f, 90f, TrackHint.ANGLE, "%.0f°", kind(GRAD, 1, 4)),
        n("@grep", "Gradient repeats", 1, 6, 1, kind(GRAD, 1, 2, 3, 4, 5)),
        n("@gflow", "Gradient moves / loop", -4, 4, 0, kind(GRAD, 1, 2, 3, 4, 5)),
        f("@gmix", "Gradient strength", 0f, 1f, 1f, TrackHint.OPACITY, on = kind(GRAD, 1, 2, 3, 4, 5)),
    )
    val whereColors = listOf(ColorSpec("@wcolor", "Only this color", 0xFFFF3040.toInt()))
    val gradColors = listOf(
        ColorSpec("@g1", "Gradient from", 0xFFFF4FD8.toInt()), ColorSpec("@g2", "Gradient middle (see-through = none)", 0x00FFFFFF), ColorSpec("@g3", "Gradient to", 0xFF35D0FF.toInt()),
    )

    private val byKey = (whereParams + beatParams + gradParams).associateBy { it.key }
    private val colorByKey = (whereColors + gradColors).associateBy { it.key }
    fun param(key: String): ParamSpec? = if (key.startsWith("@")) byKey[key] ?: EffectMask.param(key) else null
    fun color(key: String): ColorSpec? = if (key.startsWith("@")) colorByKey[key] else null

    /** Whether [type] has them: not the ones that are no picture of their own (letters, masks, grabs, the color key). */
    fun offered(type: EffectType): Boolean = !type.isText && type != EffectType.MASK && type != EffectType.GRAB_PASS && type != EffectType.COLOR_KEY

    /** The gradient colors what an effect adds; one that replaces the picture has nothing of its own to color. */
    fun gradientFor(s: EffectSpec): Boolean = offered(s.type) && s.blend != ModBlend.REPLACE && !BorderSets.isBorder(s.type) && s.type != EffectType.BACKGROUND

    /** What of it [m] shows: its settings, and the colors its choices use. */
    fun params(m: Effect): List<ParamSpec> = if (!offered(m.type)) emptyList() else
        (whereParams + beatParams + if (gradientFor(m.spec)) gradParams else emptyList()).filter { it.visible?.invoke { k -> m.p(k) } != false }
    fun colors(m: Effect): List<ColorSpec> = if (!offered(m.type)) emptyList() else
        (if (m.i(WHERE) == COLOR) whereColors else emptyList()) + if (gradientFor(m.spec) && m.i(GRAD) in 1..3) gradColors else emptyList()

    /** Any of them set. Cheap: asked for every effect of every frame. */
    fun used(m: Effect): Boolean = m.params.isNotEmpty() && (set(m, WHERE) || set(m, BEAT) || set(m, GRAD)) && offered(m.type)
    fun where(m: Effect) = if (set(m, WHERE)) m.i(WHERE) else 0
    fun gradient(m: Effect) = if (set(m, GRAD) && gradientFor(m.spec)) m.i(GRAD) else 0
    private fun set(m: Effect, k: String) = (m.params[k] ?: 0f) >= 0.5f

    /** How strong [m] is at loop time [t] by its rhythm, 0..1. */
    fun strength(m: Effect, t: Float): Float {
        if (!set(m, BEAT)) return 1f
        val soft = m.p("@fade")
        // up and down again within 0..1 of the time it is on
        fun hump(x: Float): Float {
            if (x < 0f || x >= 1f) return 0f
            if (soft <= 0f) return 1f
            val k = (minOf(x, 1f - x) / (soft * 0.5f)).coerceIn(0f, 1f)
            return k * k * (3f - 2f * k)
        }
        fun part(v: Float) = v - floor(v)
        val len = m.p("@length").coerceIn(0.01f, 1f); val n = m.i("@times").coerceAtLeast(1)
        return when (m.i(BEAT)) {
            1 -> hump(part(t - m.p("@from")) / len)
            2 -> hump(part(t * n) / len)
            // two hits close together, then a rest
            3 -> { val u = part(t * n); maxOf(hump(u / (len * 0.45f)), 0.8f * hump((u - 0.3f) / (len * 0.45f))) }
            4 -> {
                val slots = n * 2; val u = part(t) * slots; val i = floor(u).toInt().coerceIn(0, slots - 1)
                // about half of the moments, at least one
                val on = (0 until slots).filter { com.subspace.stickerlab.anim.hash01(it, m.i("@pick"), 733) < 0.5f }.ifEmpty { listOf(m.i("@pick") % slots) }
                if (i in on) hump((u - i) / len) else 0f
            }
            5 -> { val u = part(t) * 8f; val i = floor(u).toInt().coerceIn(0, 7); if (m.p("@s${i + 1}") > 0.5f) (if (soft <= 0f) 1f else 1f - soft * (0.5f - 0.5f * cos(6.2831855f * (u - i + 0.5f)))) else 0f }
            else -> 1f
        }
    }
}
