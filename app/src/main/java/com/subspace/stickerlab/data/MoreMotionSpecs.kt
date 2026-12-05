package com.subspace.stickerlab.data

/**
 * The motions added after the first set ([MotionSettings.more]) and the options added to every
 * motion and to some of the older ones. Their values that are not amount / speed / extra live in
 * [Fx.p] by key; a key never set = the default given here.
 */
object MoreMotionSpecs {
    private fun amount(label: String, track: TrackHint = TrackHint.PLAIN, def: Float = 0.5f) = ParamSpec("amount", label, 0f, 1f, def, track = track)
    private fun speed(label: String, min: Int, max: Int, def: Int = 1) =
        ParamSpec("speed", label, min.toFloat(), max.toFloat(), def.toFloat(), ParamKind.INT, track = TrackHint.SPEED, format = "%.0f×")
    private fun extra(label: String, track: TrackHint = TrackHint.PLAIN, def: Float = 0f) = ParamSpec("extra", label, 0f, 1f, def, track = track)
    private fun pf(key: String, label: String, min: Float, max: Float, def: Float, track: TrackHint = TrackHint.PLAIN, format: String? = null) =
        ParamSpec(key, label, min, max, def, ParamKind.FLOAT, track = track, format = format)
    private fun pi(key: String, label: String, min: Int, max: Int, def: Int) =
        ParamSpec(key, label, min.toFloat(), max.toFloat(), def.toFloat(), ParamKind.INT, track = TrackHint.SPEED, format = "%.0f")
    private fun pc(key: String, label: String, def: Int, vararg options: String) =
        ParamSpec(key, label, 0f, (options.size - 1).toFloat(), def.toFloat(), ParamKind.CHOICE, options.toList())
    private fun pb(key: String, label: String, def: Boolean = false) = ParamSpec(key, label, 0f, 1f, if (def) 1f else 0f, ParamKind.BOOL)
    private fun angle(key: String = "angle", label: String = "Direction", def: Float = 0f) =
        pf(key, label, -180f, 180f, def, TrackHint.ANGLE, "%.0f°")

    private class Def(val spec: MotionSpec, val fx: Fx)

    private fun def(name: String, label: String, main: ParamSpec, subs: List<ParamSpec>, pivot: String, a: Float = 0.5f, s: Int = 1, e: Float = 0f) =
        Def(MotionSpec(name, label, main, subs, pivot), Fx(amount = a, speed = s, extra = e))

    private val defs: List<Def> = listOf(
        def("waddle", "Waddle", amount("Tilt", TrackHint.ANGLE), listOf(speed("Steps", 1, 8), extra("Hop", TrackHint.HEIGHT)), "Bottom center", 0.5f, 2, 0.4f),
        def("nod", "Nod", amount("Nod", TrackHint.HEIGHT), listOf(speed("Nods", 1, 8), extra("Lean", TrackHint.ANGLE)), "Bottom center", 0.5f, 2, 0.4f),
        def("headbang", "Headbang", amount("Strength", TrackHint.ANGLE), listOf(speed("Bangs", 1, 8), extra("Squash", TrackHint.WIDTH)), "Bottom center", 0.6f, 4, 0.4f),
        def("breathe", "Breathe", amount("Breath", TrackHint.WIDTH), listOf(speed("Breaths", 1, 4), extra("Rise", TrackHint.HEIGHT)), "Bottom center", 0.4f, 1, 0.3f),
        def("shiver", "Shiver", amount("Shiver", TrackHint.NOISE), listOf(speed("Rate", 2, 16), extra("Comes and goes")), "Center", 0.4f, 8, 0.5f),
        def("buzz", "Phone buzz", amount("Buzz", TrackHint.NOISE), listOf(speed("Bursts", 1, 6), extra("Burst length", TrackHint.WIDTH)), "Center", 0.5f, 2, 0.4f),
        def(
            "peek", "Peek", amount("Hide", TrackHint.HEIGHT), listOf(speed("Peeks", 1, 4), extra("Time shown", TrackHint.WIDTH),
                pc("side", "From", 0, "Bottom", "Left", "Right", "Top")),
            "–", 0.7f, 1, 0.4f,
        ),
        def(
            "slideInOut", "Slide in / out", amount("Distance", TrackHint.WIDTH), listOf(speed("Passes", 1, 4), extra("Time shown", TrackHint.WIDTH), angle("angle", "Comes from")),
            "–", 1f, 1, 0.4f,
        ),
        def("dropIn", "Drop in", amount("Height", TrackHint.HEIGHT), listOf(speed("Drops", 1, 4), extra("Squash", TrackHint.WIDTH)), "Bottom center (squash)", 0.8f, 1, 0.5f),
        def("rocket", "Rocket launch", amount("Shake", TrackHint.NOISE), listOf(speed("Launches", 1, 3), extra("Stretch", TrackHint.HEIGHT)), "Bottom center", 0.5f, 1, 0.5f),
        def("settle", "Settle (spring)", amount("Push", TrackHint.ANGLE), listOf(speed("Pushes", 1, 8), extra("Springiness", TrackHint.SOFTNESS)), "Bottom center", 0.5f, 1, 0.5f),
        def("boing", "Boing", amount("Stretch", TrackHint.HEIGHT), listOf(speed("Boings", 1, 8), extra("Jump", TrackHint.HEIGHT)), "Bottom center", 0.5f, 2, 0.4f),
        def("zigzag", "Zigzag", amount("Width", TrackHint.WIDTH), listOf(speed("Zigs", 1, 8), extra("Height", TrackHint.HEIGHT)), "–", 0.4f, 2, 0.3f),
        def("sway", "Sway", amount("Sway", TrackHint.WIDTH), listOf(speed("Sways", 1, 8), extra("Lean", TrackHint.ANGLE)), "Bottom center", 0.4f, 1, 0.5f),
        def("danceBeat", "Dance beat", amount("Bounce", TrackHint.HEIGHT), listOf(speed("Bars (4 beats)", 1, 8), extra("Lean", TrackHint.ANGLE)), "Bottom center", 0.5f, 2, 0.5f),
        def("hopTurn", "Hop-turn", amount("Hop", TrackHint.HEIGHT), listOf(speed("Hop pairs", 1, 4)), "Center", 0.5f, 1),
        def("tumbleToss", "Tumble toss", amount("Height", TrackHint.HEIGHT), listOf(speed("Tosses", 1, 4), extra("Extra turns", TrackHint.ANGLE)), "Center", 0.5f, 1, 0f),
        def(
            "throwArc", "Throw (arc)", amount("Arc height", TrackHint.HEIGHT), listOf(speed("Throws", 1, 4), extra("Spin")),
            "nothing: pick an anchor to throw to (else: to the right)", 0.5f, 1, 0f,
        ),
        def("rubberBand", "Rubber band", amount("Stretch", TrackHint.WIDTH), listOf(speed("Snaps", 1, 4), angle("angle", "Direction")), "Center", 0.5f, 1),
        def("windSway", "Wind sway", amount("Lean", TrackHint.ANGLE), listOf(speed("Gusts", 1, 6), extra("Flutter", TrackHint.NOISE)), "Bottom center", 0.5f, 2, 0.4f),
        def("floatWater", "Float on water", amount("Bob", TrackHint.HEIGHT), listOf(speed("Waves", 1, 6), extra("Rock", TrackHint.ANGLE)), "Center", 0.5f, 1, 0.5f),
        def("melt", "Melt & recover", amount("Melt", TrackHint.HEIGHT), listOf(speed("Melts", 1, 4), extra("Pop back", TrackHint.WIDTH)), "Bottom center", 0.7f, 1, 0.5f),
        def("jumpScare", "Jump scare", amount("Zoom", TrackHint.WIDTH), listOf(speed("Scares", 1, 4), extra("Shake", TrackHint.NOISE)), "Center", 0.6f, 1, 0.5f),
        def("slingshot", "Slingshot", amount("Launch", TrackHint.WIDTH), listOf(speed("Shots", 1, 4), angle("angle", "Direction")), "Center", 0.5f, 1),
        def("tailWag", "Tail wag", amount("Wag", TrackHint.ANGLE), listOf(speed("Bursts", 1, 4), extra("Burst length", TrackHint.WIDTH)), "Bottom center", 0.5f, 2, 0.5f),
        def("wander", "Wander", amount("Range", TrackHint.WIDTH), listOf(speed("Detail", 1, 4), pi("seed", "Seed", 0, 99, 1)), "–", 0.4f, 1),
        def("spiral", "Spiral", amount("Size", TrackHint.WIDTH), listOf(speed("Spirals", 1, 4), pi("turns", "Turns per spiral", 1, 6, 3)), "–", 0.4f, 1),
        def(
            "lissajous", "Lissajous", amount("Size", TrackHint.WIDTH),
            listOf(speed("Loops", 1, 4), pi("fx", "Across waves", 1, 5, 3), pi("fy", "Up / down waves", 1, 5, 2), extra("Phase")), "–", 0.4f, 1, 0.25f,
        ),
        def("screensaver", "Screensaver bounce", amount("Range", TrackHint.WIDTH, 1f), listOf(speed("Bounces", 1, 4)), "–", 1f, 1),
        def("cardTilt", "Card tilt", amount("Tilt", TrackHint.ANGLE), listOf(speed("Tilts", 1, 4), extra("Up / down too")), "Center", 0.5f, 1, 0.3f),
        def("groove", "Groove (shear)", amount("Shear", TrackHint.ANGLE), listOf(speed("Grooves", 1, 8), extra("Step", TrackHint.WIDTH)), "Bottom center", 0.4f, 2, 0.3f),
        def("stomp", "Stomp", amount("Lift", TrackHint.HEIGHT), listOf(speed("Stomps", 1, 4), extra("Impact shake", TrackHint.NOISE)), "Bottom center", 0.5f, 1, 0.6f),
        def("hiccup", "Hiccup", amount("Jump", TrackHint.HEIGHT), listOf(speed("Hiccups", 1, 6), pi("seed", "Seed", 0, 99, 1)), "Bottom center", 0.5f, 2),
        def("sneak", "Sneak", amount("Distance", TrackHint.WIDTH), listOf(speed("Steps (each way)", 2, 8, 4), extra("Lean", TrackHint.ANGLE)), "Bottom center", 0.5f, 4, 0.5f),
        def("yawn", "Yawn / stretch", amount("Stretch", TrackHint.HEIGHT), listOf(speed("Yawns", 1, 3), extra("Shiver at the top", TrackHint.NOISE)), "Bottom center", 0.5f, 1, 0.3f),
        def("loopLoop", "Loop-de-loop", amount("Loop size", TrackHint.WIDTH), listOf(speed("Crossings", 1, 3)), "Center", 0.5f, 1),
        def("bubbleRise", "Bubble rise", amount("Wobble", TrackHint.WIDTH), listOf(speed("Rises", 1, 4), extra("Size wobble", TrackHint.WIDTH)), "Center", 0.5f, 1, 0.3f),
        def("fallFloor", "Fall with floor", amount("Height", TrackHint.HEIGHT), listOf(speed("Falls", 1, 4), extra("Bounciness", TrackHint.SOFTNESS)), "Bottom center (squash)", 0.7f, 1, 0.5f),
        def("conveyor", "Conveyor", amount("Bob", TrackHint.HEIGHT, 0.2f), listOf(speed("Crossings (±)", -4, 4), pi("bobs", "Bobs per crossing", 0, 12, 4)), "–", 0.2f, 1),
    )

    /** The names of the newer motions, in the order they are offered. */
    val NAMES: List<String> = defs.map { it.spec.name }

    val specs: List<MotionSpec> = defs.map { it.spec }

    private val defaults: Map<String, Fx> = defs.associate { it.spec.name to it.fx }

    /** A newer motion's default settings (switched off), or null for any other name. */
    fun defaultOf(name: String): Fx? = defaults[name]

    /**
     * Options of every motion (with cycles): a time window inside the loop, stop-motion and a weight
     * that fades in and out over the loop.
     */
    val GENERIC: List<ParamSpec> = listOf(
        pf("win0", "Starts at", 0f, 1f, 0f, TrackHint.WIDTH, "%.2f"),
        pf("win1", "Ends at", 0f, 1f, 1f, TrackHint.WIDTH, "%.2f"),
        pi("poses", "Stop-motion poses / loop (0 = smooth)", 0, 48, 0),
        pf("fade", "Fade in and out over the loop", 0f, 1f, 0f, TrackHint.OPACITY),
    )

    /** Options added to the first motions (shown after their own sliders). */
    val ADDED: Map<String, List<ParamSpec>> = mapOf(
        "bounce" to listOf(pf("decay", "Each bounce lower", 0f, 1f, 0f, TrackHint.HEIGHT)),
        "squeeze" to listOf(angle("axis", "Axis", 0f)),
        "pulse" to listOf(pf("aspect", "Wider ↔ taller", -1f, 1f, 0f, TrackHint.WIDTH)),
        "wobble" to listOf(pf("damp", "Strike & settle", 0f, 1f, 0f, TrackHint.SOFTNESS)),
        "swing" to listOf(pf("damp", "Strike & settle", 0f, 1f, 0f, TrackHint.SOFTNESS)),
        "spin" to listOf(pb("yAxis", "Turn around the upright (3D)")),
        "shake" to listOf(
            pc("noise", "Kind", 0, "Random", "Smooth", "Steps"),
            pc("axis", "Axis", 0, "Both", "Sideways", "Up / down"),
            pf("bursts", "In bursts", 0f, 1f, 0f, TrackHint.STROBE),
        ),
        "orbit" to listOf(pf("ellipse", "Flatten (ellipse)", 0f, 0.95f, 0f, TrackHint.HEIGHT), pf("depth", "Depth (smaller at the back)", 0f, 1f, 0f, TrackHint.WIDTH)),
        "dash" to listOf(angle("angle", "Direction", 0f)),
        "teleport" to listOf(pc("style", "Jump", 0, "Cut", "Blink", "Squash to a line")),
        "lookAt" to listOf(pf("limit", "Max turn (0 = any)", 0f, 180f, 0f, TrackHint.ANGLE, "%.0f°"), pb("mirror", "Mirror instead of turning")),
        "constrain" to listOf(pf("maxDist", "Max distance (0 = any)", 0f, 1f, 0f, TrackHint.WIDTH)),
        "pop" to listOf(pc("style", "Comes in", 0, "Scale", "Drop", "Spin", "Unfold")),
        "figure8" to listOf(pc("ratio", "Shape", 0, "8 (1:2)", "Pretzel (1:3)", "Knot (2:3)"), angle("tilt", "Tilt", 0f)),
        "punch" to listOf(pb("out", "Zoom out instead")),
        "jelly" to listOf(angle("axis", "Lean direction", 0f)),
    )

    /** Any option of motion [name] by [key] (its own, an added one or a generic one). */
    fun param(name: String, key: String): ParamSpec? =
        ADDED[name]?.firstOrNull { it.key == key } ?: GENERIC.firstOrNull { it.key == key } ?: specs.firstOrNull { it.name == name }?.param(key)

    /** Quick settings of a motion: a name and what they do to its amount and speed. */
    val PRESETS: List<Pair<String, (Fx) -> Fx>> = listOf(
        "Subtle" to { f -> f.copy(amount = f.amount * 0.5f) },
        "Cartoony" to { f -> f.copy(amount = (f.amount * 1.6f).coerceAtMost(1f)) },
        "Lazy" to { f -> f.copy(speed = if (f.speed < 0) (f.speed / 2).coerceAtMost(-1) else (f.speed / 2).coerceAtLeast(1)) },
        "Snappy" to { f -> f.copy(speed = (f.speed * 2).coerceIn(-8, 16)) },
    )
}
