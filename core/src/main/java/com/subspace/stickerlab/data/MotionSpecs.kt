package com.subspace.stickerlab.data

/**
 * The motion effects for the editor, links and the clipboard: which value of an [Fx]
 * ("amount", "speed", "extra") means what. [main] is the big slider (tap its name: on / off).
 */
data class MotionSpec(
    val name: String,
    val label: String,
    val main: ParamSpec,
    val subs: List<ParamSpec>,
    /** What the default pivot is. */
    val pivot: String,
) {
    fun param(which: String): ParamSpec? = (listOf(main) + subs).firstOrNull { it.key == which }
}

object MotionSpecs {
    /** How much of a motion's move / turn / scale is applied ([Fx.wMove] …). */
    val WEIGHTS: List<ParamSpec> = listOf(
        ParamSpec("wMove", "Position applied", 0f, 2f, 1f, track = TrackHint.WIDTH, format = "%.2f×"),
        ParamSpec("wRotate", "Rotation applied", 0f, 2f, 1f, track = TrackHint.ANGLE, format = "%.2f×"),
        ParamSpec("wScale", "Scale applied", 0f, 2f, 1f, track = TrackHint.WIDTH, format = "%.2f×"),
    )

    private fun amount(label: String, track: TrackHint = TrackHint.PLAIN) = ParamSpec("amount", label, 0f, 1f, 0.5f, track = track)
    private fun speed(label: String, min: Int, max: Int) =
        ParamSpec("speed", label, min.toFloat(), max.toFloat(), 1f, ParamKind.INT, track = TrackHint.SPEED, format = "%.0f×")
    private fun extra(label: String, track: TrackHint = TrackHint.PLAIN) = ParamSpec("extra", label, 0f, 1f, 0f, track = track)

    val all: List<MotionSpec> = listOf(
        MotionSpec("bounce", "Bounce", amount("Bounce", TrackHint.HEIGHT), listOf(speed("Bounces", 1, 8), extra("Squash", TrackHint.WIDTH)), "Bottom center (squash)"),
        MotionSpec("squeeze", "Squeeze", amount("Squeeze", TrackHint.WIDTH), listOf(speed("Squeezes", 1, 8), extra("Jelly", TrackHint.SOFTNESS)), "Bottom center"),
        MotionSpec("wobble", "Wobble", amount("Wobble", TrackHint.ANGLE), listOf(speed("Swings", 1, 8)), "Bottom center"),
        MotionSpec("spin", "Spin", speed("Spin", -4, 4), listOf(amount("Ease")), "Center"),
        MotionSpec("roll", "Roll", speed("Roll", -3, 3), listOf(amount("Hop")), "Center"),
        MotionSpec("pulse", "Pulse", amount("Pulse", TrackHint.WIDTH), listOf(speed("Beats", 1, 8), extra("Heartbeat")), "Center"),
        MotionSpec("shake", "Shake", amount("Shake", TrackHint.NOISE), listOf(speed("Rate", 1, 16), extra("Twist", TrackHint.ANGLE)), "Center (twist)"),
        MotionSpec("hover", "Hover", amount("Hover", TrackHint.HEIGHT), listOf(speed("Cycles", 1, 4), extra("Drift")), "–"),
        MotionSpec("flip", "Flip", speed("Flip", -3, 3), listOf(amount("Ease")), "Center (axis)"),
        MotionSpec("punch", "Zoom punch", amount("Zoom", TrackHint.WIDTH), listOf(speed("Punches", 1, 8), extra("Shake after", TrackHint.NOISE)), "Center"),
        MotionSpec("dash", "Speed dash", amount("Stretch", TrackHint.WIDTH), listOf(speed("Dashes", -3, 3), extra("Pause in middle")), "–"),
        MotionSpec("orbit", "Orbit", amount("Radius", TrackHint.WIDTH), listOf(speed("Turns", -4, 4), extra("Keep upright (≥ 0.5)")), "Circle around the rest position (set an anchor to orbit around it)"),
        MotionSpec(
            "lookAt", "Look at", amount("Strength", TrackHint.ANGLE).copy(default = 1f),
            listOf(ParamSpec("extra", "Turn offset", -180f, 180f, 0f, track = TrackHint.ANGLE, format = "%.0f°")),
            "nothing: pick an anchor to look at",
        ),
        MotionSpec("swing", "Swing", amount("Swing", TrackHint.ANGLE), listOf(speed("Swings", 1, 8), extra("Snappy")), "Top center (where it hangs)"),
        MotionSpec("jelly", "Jelly", amount("Lean", TrackHint.ANGLE), listOf(speed("Wobbles", 1, 8), extra("Squash", TrackHint.WIDTH)), "Bottom center"),
        MotionSpec("figure8", "Figure 8", amount("Size", TrackHint.WIDTH), listOf(speed("Loops", -4, 4), extra("Lean into turns", TrackHint.ANGLE)), "–"),
        MotionSpec("pop", "Pop in / out", amount("Overshoot", TrackHint.WIDTH), listOf(speed("Pops", 1, 4), extra("Time shown")), "Center"),
        MotionSpec(
            "constrain", "Constrain", amount("Influence", TrackHint.OPACITY).copy(default = 1f), listOf(extra("Lean when pulled", TrackHint.ANGLE)),
            "nothing: pick the target point (an anchor)",
        ),
        MotionSpec("teleport", "Teleport", amount("Distance", TrackHint.WIDTH), listOf(speed("Jumps", 1, 16), extra("Glitch stretch", TrackHint.NOISE)), "–"),
    ) + MoreMotionSpecs.specs

    fun spec(name: String): MotionSpec? = all.firstOrNull { it.name == name }
}
