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
    ) + listOf(
        // ---- third set (MoreMotions2) ----
        def("pendulum", "Pendulum", amount("Swing", TrackHint.ANGLE), listOf(speed("Swings", 1, 8), extra("String length", TrackHint.HEIGHT)), "Top (where it hangs)", 0.5f, 1, 0.3f),
        def("heartbeat", "Heartbeat", amount("Beat", TrackHint.WIDTH), listOf(speed("Beats", 1, 8), extra("Flatter", TrackHint.HEIGHT)), "Center", 0.5f, 2, 0f),
        def("jackhammer", "Jackhammer", amount("Hits", TrackHint.HEIGHT), listOf(speed("Hits / loop", 4, 32, 12), extra("Rattle", TrackHint.NOISE)), "Bottom center", 0.5f, 12, 0.4f),
        def("coinToss", "Coin toss", amount("Height", TrackHint.HEIGHT), listOf(speed("Tosses", 1, 4), extra("Flips", TrackHint.ANGLE)), "Center", 0.5f, 1, 0.3f),
        def("earthquake", "Earthquake", amount("Quake", TrackHint.NOISE), listOf(speed("Quakes", 1, 4), extra("Tilt", TrackHint.ANGLE)), "Center", 0.5f, 1, 0.4f),
        def("drunk", "Tipsy", amount("Sway", TrackHint.ANGLE), listOf(speed("Detail", 1, 4), extra("Stagger", TrackHint.HEIGHT)), "Bottom center", 0.5f, 1, 0.4f),
        def("rocker", "Rocking chair", amount("Rock", TrackHint.ANGLE), listOf(speed("Rocks", 1, 8), extra("Roll along", TrackHint.WIDTH)), "Bottom center", 0.5f, 1, 0.4f),
        def("pogo", "Pogo stick", amount("Height", TrackHint.HEIGHT), listOf(speed("Bounces", 1, 8), extra("Squash", TrackHint.WIDTH)), "Bottom center", 0.5f, 2, 0.5f),
        def("puff", "Puff up", amount("Puff", TrackHint.WIDTH), listOf(speed("Puffs", 1, 4), extra("Wobble", TrackHint.SOFTNESS)), "Center", 0.5f, 1, 0.4f),
        def("springHop", "Spring hop", amount("Height", TrackHint.HEIGHT), listOf(speed("Hops", 1, 6), extra("Squash & stretch", TrackHint.WIDTH)), "Bottom center", 0.5f, 1, 0.5f),
        def("twitch", "Twitch", amount("Twitch", TrackHint.ANGLE), listOf(speed("Twitches", 1, 8), extra("Jerk aside", TrackHint.WIDTH), pi("seed", "Seed", 0, 99, 1)), "Center", 0.5f, 2, 0.3f),
        def("tick", "Clock tick", amount("Overshoot", TrackHint.SOFTNESS, 0.4f), listOf(speed("Turns (±)", -4, 4), pi("steps", "Ticks per turn", 2, 60, 12)), "Center", 0.4f, 1),
        def("metronome", "Metronome", amount("Swing", TrackHint.ANGLE), listOf(speed("Ticks", 1, 8, 2), extra("Hop at the ends", TrackHint.HEIGHT)), "Bottom center", 0.5f, 2, 0f),
        def("flutter", "Flutter (wings)", amount("Flap", TrackHint.WIDTH), listOf(speed("Flaps", 2, 24, 8), extra("Float", TrackHint.HEIGHT)), "Center", 0.5f, 8, 0.4f),
        def("flagWave", "Flag wave", amount("Wave", TrackHint.ANGLE), listOf(speed("Waves", 1, 8), extra("Flap in", TrackHint.WIDTH)), "Left edge (the pole)", 0.4f, 2, 0.3f),
        def("hula", "Hula", amount("Hips", TrackHint.WIDTH), listOf(speed("Swings", 1, 8), extra("Bob", TrackHint.HEIGHT)), "Bottom center", 0.5f, 2, 0.3f),
        def("skate", "Skate glide", amount("Glide", TrackHint.WIDTH), listOf(speed("Glides", 1, 4), extra("Lean", TrackHint.ANGLE)), "Bottom center", 0.5f, 1, 0.5f),
        def("pingPong", "Ping-pong", amount("Width", TrackHint.WIDTH), listOf(speed("Rallies", 1, 4), extra("Bounce", TrackHint.HEIGHT)), "–", 0.5f, 1, 0.4f),
        def("bobble", "Bobblehead", amount("Bobble", TrackHint.ANGLE), listOf(speed("Knocks", 1, 4), extra("Squash", TrackHint.HEIGHT)), "Bottom center (the neck)", 0.5f, 1, 0.3f),
        def("recoil", "Recoil", amount("Kick", TrackHint.WIDTH), listOf(speed("Shots", 1, 6), extra("Tilt", TrackHint.ANGLE), angle("angle", "Kicked toward", 180f)), "Bottom center", 0.5f, 2, 0.4f),
        def("shrug", "Shrug", amount("Shrug", TrackHint.HEIGHT), listOf(speed("Shrugs", 1, 4), extra("Tilt", TrackHint.ANGLE)), "Bottom center", 0.6f, 1, 0.3f),
        def("doubleTake", "Double take", amount("Take", TrackHint.WIDTH), listOf(speed("Takes", 1, 4), extra("Shake", TrackHint.NOISE)), "Center", 0.5f, 1, 0.4f),
        def("excited", "Excited", amount("Hop", TrackHint.HEIGHT), listOf(speed("Hops", 2, 16, 6), extra("Jitter", TrackHint.NOISE)), "Bottom center", 0.5f, 6, 0.4f),
        def("sleepy", "Dozing off", amount("Droop", TrackHint.ANGLE), listOf(speed("Dozes", 1, 3), extra("Wake-up jolt", TrackHint.NOISE)), "Bottom center", 0.5f, 1, 0.5f),
        def("laugh", "Laugh", amount("Laugh", TrackHint.HEIGHT), listOf(speed("Laughs", 1, 4), extra("Squash", TrackHint.WIDTH)), "Bottom center", 0.6f, 1, 0.5f),
        def("woozy", "Woozy", amount("Circle", TrackHint.WIDTH), listOf(speed("Circles", 1, 6), extra("Lean", TrackHint.ANGLE)), "Center", 0.5f, 1, 0.4f),
        def("greet", "Hello wave", amount("Wave", TrackHint.ANGLE), listOf(speed("Greetings", 1, 4), extra("Lift", TrackHint.HEIGHT)), "Bottom center", 0.5f, 1, 0.3f),
        def("hoverboard", "Hoverboard", amount("Hover", TrackHint.HEIGHT), listOf(speed("Bobs", 1, 8, 3), extra("Drift & lean", TrackHint.WIDTH)), "Center", 0.4f, 3, 0.5f),
        def("twister", "Twister", amount("Shrink", TrackHint.WIDTH), listOf(speed("Twists (±)", -4, 4), extra("Lift", TrackHint.HEIGHT)), "Center", 0.4f, 1, 0.3f),
        def("boomerang", "Boomerang", amount("Throw", TrackHint.WIDTH), listOf(speed("Throws", 1, 3), extra("Extra spins", TrackHint.ANGLE)), "Center", 0.5f, 1, 0.5f),
        def("yoyo", "Yo-yo", amount("Drop", TrackHint.HEIGHT), listOf(speed("Drops", 1, 4), extra("Extra spins", TrackHint.ANGLE)), "Center", 0.5f, 1, 0.3f),
        def("kite", "Kite", amount("Drift", TrackHint.WIDTH), listOf(speed("Swoops", 1, 4), extra("Climb", TrackHint.HEIGHT)), "Center", 0.5f, 1, 0.3f),
        def("leaf", "Falling leaf", amount("Sway", TrackHint.WIDTH), listOf(speed("Sways", 1, 4), extra("Sink", TrackHint.HEIGHT)), "Center", 0.5f, 1, 0.3f),
        def("swim", "Swim (fish)", amount("Swim", TrackHint.ANGLE), listOf(speed("Strokes", 1, 6), extra("Bend", TrackHint.WIDTH)), "Center", 0.5f, 1, 0.5f),
        def("bunnyHop", "Bunny hops", amount("Height", TrackHint.HEIGHT), listOf(speed("Hops (× 4)", 1, 4), extra("Wander", TrackHint.WIDTH)), "Bottom center", 0.5f, 1, 0.4f),
        def("jackInBox", "Jack-in-the-box", amount("Squash", TrackHint.HEIGHT, 0.7f), listOf(speed("Pops", 1, 4), extra("Bulge", TrackHint.WIDTH)), "Bottom center", 0.7f, 1, 0.4f),
        def("glitchJump", "Glitch jumps", amount("Jump", TrackHint.NOISE), listOf(speed("Steps / loop", 3, 32, 12), extra("Size glitch", TrackHint.WIDTH), pi("seed", "Seed", 0, 99, 1)), "Center", 0.5f, 12, 0.3f),
        def("magnet", "Magnet pull", amount("Pull", TrackHint.WIDTH), listOf(speed("Pulls", 1, 6), extra("Wobble", TrackHint.SOFTNESS), angle("angle", "Toward", 0f)), "–", 0.5f, 1, 0.5f),
        def("elastic", "Elastic pop", amount("Pop", TrackHint.WIDTH), listOf(speed("Pops", 1, 6), extra("Squash ↔ even", TrackHint.HEIGHT)), "Center", 0.5f, 1, 0.5f),
        def("jiggle", "Jiggle", amount("Jiggle", TrackHint.NOISE), listOf(speed("Detail", 1, 6, 2), extra("Tilt", TrackHint.ANGLE)), "Bottom center", 0.5f, 2, 0.3f),
        def("shakeNo", "Shake head (no)", amount("Shake", TrackHint.WIDTH), listOf(speed("No-nos", 1, 4), extra("Turn", TrackHint.ANGLE)), "Center", 0.5f, 1, 0.5f),
        def("sideStep", "Side steps", amount("Step", TrackHint.WIDTH), listOf(speed("Step sets", 1, 4), extra("Bounce & lean", TrackHint.HEIGHT)), "Bottom center", 0.5f, 1, 0.5f),
        def("spinTop", "Spinning top", amount("Wobble", TrackHint.ANGLE), listOf(speed("Wobbles", 1, 8, 2), extra("Spin shimmer", TrackHint.WIDTH)), "Bottom center (the tip)", 0.4f, 2, 0.4f),
        def("victoryFlip", "Victory flip", amount("Height", TrackHint.HEIGHT), listOf(speed("Flips", 1, 4), extra("Backflip")), "Center", 0.5f, 1, 0f),
        def("dodge", "Dodge", amount("Dodge", TrackHint.WIDTH), listOf(speed("Dodges", 1, 6, 2), extra("Lean", TrackHint.ANGLE)), "Bottom center", 0.5f, 2, 0.4f),
        def("trampoline", "Trampoline", amount("Height", TrackHint.HEIGHT), listOf(speed("Jump pairs", 1, 3), extra("Squash", TrackHint.WIDTH)), "Bottom center", 0.5f, 1, 0.5f),
        def("popcorn", "Popcorn", amount("Height", TrackHint.HEIGHT), listOf(speed("Pops (× 3)", 1, 4), extra("Tumble", TrackHint.ANGLE), pi("seed", "Seed", 0, 99, 1)), "Center", 0.5f, 1, 0.4f),
        def("ghost", "Ghost float", amount("Float", TrackHint.HEIGHT), listOf(speed("Floats", 1, 4), extra("Wobble", TrackHint.WIDTH)), "Center", 0.5f, 1, 0.4f),
        def("sneeze", "Sneeze", amount("Sneeze", TrackHint.ANGLE), listOf(speed("Sneezes", 1, 3), extra("Shake after", TrackHint.NOISE)), "Bottom center", 0.6f, 1, 0.4f),
        def("hammer", "Hammer strike", amount("Strike", TrackHint.ANGLE), listOf(speed("Strikes", 1, 6), extra("Impact shake", TrackHint.NOISE)), "Bottom center (the handle)", 0.5f, 2, 0.4f),
    ) + listOf(
        // fourth set (MoreMotions3)
        def("seesaw", "Seesaw", amount("Tilt", TrackHint.ANGLE), listOf(speed("Tips", 1, 8), extra("Lift at the ends", TrackHint.HEIGHT)), "Bottom center", 0.5f, 1, 0.3f),
        def("gallop", "Gallop", amount("Hop", TrackHint.HEIGHT), listOf(speed("Strides", 1, 8, 2), extra("Squash", TrackHint.WIDTH)), "Bottom center", 0.5f, 2, 0.4f),
        def("moonwalk", "Moonwalk", amount("Glide", TrackHint.WIDTH), listOf(speed("Glides", 1, 4), extra("Lean", TrackHint.ANGLE)), "Bottom center", 0.5f, 1, 0.5f),
        def("robot", "Robot moves", amount("Turn", TrackHint.ANGLE), listOf(speed("Move sets", 1, 6), extra("Clunk", TrackHint.HEIGHT)), "Bottom center", 0.5f, 1, 0.4f),
        def("tiptoe", "Tiptoe", amount("Stretch", TrackHint.HEIGHT), listOf(speed("Step sets", 1, 4), extra("Lean", TrackHint.ANGLE)), "Bottom center", 0.5f, 1, 0.4f),
        def("march", "March", amount("Step", TrackHint.HEIGHT), listOf(speed("Step pairs", 1, 8, 2), extra("Swing", TrackHint.WIDTH)), "Bottom center", 0.5f, 2, 0.3f),
        def("zoomies", "Zoomies", amount("Range", TrackHint.WIDTH), listOf(speed("Laps", 1, 8, 2), extra("Lean", TrackHint.ANGLE)), "Bottom center", 0.5f, 2, 0.5f),
        def("peekaboo", "Peekaboo", amount("Duck", TrackHint.HEIGHT, 0.8f), listOf(speed("Peekaboos", 1, 4), extra("Pop", TrackHint.WIDTH)), "Bottom center", 0.8f, 1, 0.5f),
        def("bellySlide", "Belly slide", amount("Slide", TrackHint.WIDTH), listOf(speed("Slides", 1, 3)), "Bottom center", 0.5f, 1),
        def("wiggle", "Happy wiggle", amount("Wiggle", TrackHint.ANGLE), listOf(speed("Wiggles", 1, 8, 2), extra("Bounce", TrackHint.HEIGHT)), "Bottom center", 0.5f, 2, 0.4f),
        def("fume", "Fuming", amount("Shake", TrackHint.NOISE), listOf(speed("Fits", 1, 4), extra("Puff up", TrackHint.WIDTH)), "Bottom center", 0.5f, 1, 0.5f),
        def("bow", "Bow", amount("Bow", TrackHint.ANGLE), listOf(speed("Bows", 1, 4), extra("Nod after", TrackHint.ANGLE)), "Bottom center", 0.5f, 1, 0.3f),
        def("curtsy", "Curtsy", amount("Dip", TrackHint.HEIGHT), listOf(speed("Curtsies", 1, 4), extra("Wider", TrackHint.WIDTH)), "Bottom center", 0.5f, 1, 0.4f),
        def("swingSeat", "Swing seat", amount("Swing", TrackHint.ANGLE), listOf(speed("Swings", 1, 6), extra("Rope length", TrackHint.HEIGHT)), "Above (the rope)", 0.5f, 1, 0.5f),
        def("tumbleDry", "Tumble dryer", amount("Drum size", TrackHint.WIDTH), listOf(speed("Turns (±)", -4, 4)), "Center", 0.4f, 1),
        def("bubblegum", "Bubblegum stretch", amount("Stretch", TrackHint.HEIGHT), listOf(speed("Stretches", 1, 4), extra("Lean", TrackHint.ANGLE)), "Bottom center", 0.5f, 1, 0.3f),
        def("accordion", "Accordion", amount("Squeeze", TrackHint.WIDTH), listOf(speed("Squeezes", 1, 8, 2), extra("Tilt", TrackHint.ANGLE)), "Center", 0.5f, 2, 0.4f),
        def("inchworm", "Inchworm", amount("Stretch", TrackHint.WIDTH), listOf(speed("Trips", 1, 2), extra("Arch", TrackHint.HEIGHT)), "Bottom center", 0.5f, 1, 0.4f),
        def("flop", "Flop over", amount("Angle", TrackHint.ANGLE, 1f), listOf(speed("Flops", 1, 4), extra("Bounce", TrackHint.HEIGHT)), "Bottom corner", 1f, 1, 0.4f),
        def("gulp", "Gulp", amount("Gulp", TrackHint.HEIGHT), listOf(speed("Gulps", 1, 4), extra("Nervous", TrackHint.NOISE)), "Bottom center", 0.5f, 1, 0.4f),
        def("headspin", "Headspin", amount("Spin", TrackHint.WIDTH), listOf(speed("Spins (±)", -8, 8, 2), extra("Upside down", TrackHint.ANGLE, 1f)), "Center", 0.8f, 2, 1f),
        def("stadiumWave", "Stadium wave", amount("Rise", TrackHint.HEIGHT), listOf(speed("Waves", 1, 4), extra("Lean", TrackHint.ANGLE)), "Bottom center", 0.5f, 1, 0.3f),
        def("balloonTether", "Balloon on a string", amount("Bob", TrackHint.HEIGHT), listOf(speed("Bobs", 1, 6), extra("Tug", TrackHint.ANGLE)), "Bottom center (the string)", 0.5f, 1, 0.5f),
        def("swat", "Swatted", amount("Squash", TrackHint.HEIGHT, 0.8f), listOf(speed("Swats", 1, 4), extra("Wobble back", TrackHint.SOFTNESS)), "Bottom center", 0.8f, 1, 0.5f),
        def("slip", "Banana slip", amount("Fall", TrackHint.ANGLE), listOf(speed("Slips", 1, 3)), "Bottom center", 0.7f, 1),
        def("faint", "Faint", amount("Fall", TrackHint.ANGLE, 0.8f), listOf(speed("Faints", 1, 3), extra("Woozy first", TrackHint.NOISE)), "Bottom center", 0.8f, 1, 0.5f),
        def("bellRing", "Bell ring", amount("Ring", TrackHint.ANGLE), listOf(speed("Rings", 1, 6), extra("Buzz", TrackHint.NOISE)), "Top center", 0.5f, 1, 0.3f),
        def("tada", "Ta-da!", amount("Jump", TrackHint.HEIGHT), listOf(speed("Ta-das", 1, 4), extra("Lean back", TrackHint.ANGLE)), "Bottom center", 0.5f, 1, 0.4f),
        def("rowing", "Rowing", amount("Pitch", TrackHint.ANGLE), listOf(speed("Strokes", 1, 8, 2), extra("Surge", TrackHint.WIDTH)), "Bottom center", 0.5f, 2, 0.5f),
        def("bumpy", "Bumpy ride", amount("Bumps", TrackHint.HEIGHT), listOf(speed("Bumps (× 6)", 1, 4), extra("Tilt", TrackHint.ANGLE), pi("seed", "Seed", 0, 99, 1)), "Bottom center", 0.5f, 1, 0.4f),
        def("helicopter", "Helicopter", amount("Lift", TrackHint.HEIGHT), listOf(speed("Flights", 1, 4), extra("Tilt", TrackHint.ANGLE)), "Center", 0.5f, 1, 0.3f),
        def("parachute", "Parachute", amount("Drop", TrackHint.HEIGHT), listOf(speed("Drops", 1, 3), extra("Sway", TrackHint.WIDTH)), "Top center (the chute)", 0.5f, 1, 0.5f),
        def("elevator", "Elevator", amount("Height", TrackHint.HEIGHT), listOf(speed("Rides", 1, 4), extra("Ding", TrackHint.WIDTH)), "Center", 0.5f, 1, 0.4f),
        def("lasso", "Lasso", amount("Circle", TrackHint.WIDTH), listOf(speed("Circles", 1, 8, 2), extra("Tilt", TrackHint.ANGLE)), "Center", 0.4f, 2, 0.4f),
        def("pinball", "Pinball", amount("Range", TrackHint.WIDTH), listOf(speed("Hits (× 6)", 1, 4), extra("Squash", TrackHint.HEIGHT), pi("seed", "Seed", 0, 99, 1)), "–", 0.5f, 1, 0.4f),
        def("chaseTail", "Chase tail", amount("Circle", TrackHint.WIDTH), listOf(speed("Laps (±)", -6, 6, 2), extra("Hop", TrackHint.HEIGHT)), "Center", 0.4f, 2, 0.3f),
        def("skid", "Skid stop", amount("Distance", TrackHint.WIDTH), listOf(speed("Runs", 1, 3), extra("Shake", TrackHint.NOISE)), "Bottom center", 0.5f, 1, 0.5f),
        def("jumpRope", "Jump rope", amount("Height", TrackHint.HEIGHT), listOf(speed("Hop pairs", 1, 8, 3), extra("Squash", TrackHint.WIDTH)), "Bottom center", 0.4f, 3, 0.4f),
        def("lunge", "Lunge", amount("Lunge", TrackHint.WIDTH), listOf(speed("Lunges", 1, 6), extra("Stretch", TrackHint.WIDTH), angle("angle", "Toward", 0f)), "Bottom center", 0.5f, 1, 0.4f),
        def("karate", "Karate chop", amount("Chop", TrackHint.ANGLE), listOf(speed("Chops", 1, 6), extra("Impact shake", TrackHint.NOISE)), "Bottom center", 0.5f, 1, 0.5f),
        def("beg", "Puppy beg", amount("Rise", TrackHint.HEIGHT), listOf(speed("Begs", 1, 4), extra("Paw bob", TrackHint.HEIGHT)), "Bottom center", 0.5f, 1, 0.5f),
        def("sniff", "Sniff around", amount("Sniff", TrackHint.ANGLE), listOf(speed("Sniff sets", 1, 4), extra("Look around", TrackHint.ANGLE)), "Bottom center", 0.5f, 1, 0.5f),
        def("scoot", "Scoot", amount("Hop", TrackHint.WIDTH), listOf(speed("Trips", 1, 3), extra("Squash", TrackHint.HEIGHT)), "Bottom center", 0.5f, 1, 0.4f),
        def("ship", "Ship at sea", amount("Pitch", TrackHint.ANGLE), listOf(speed("Waves", 1, 4), extra("Heave", TrackHint.HEIGHT)), "Center", 0.5f, 1, 0.5f),
        def("crowdSurf", "Crowd surf", amount("Carry", TrackHint.WIDTH), listOf(speed("Passes", 1, 4), extra("Lie down", TrackHint.ANGLE, 0.7f)), "Center", 0.5f, 1, 0.7f),
        def("zap", "Zapped", amount("Jolt", TrackHint.NOISE), listOf(speed("Zaps", 1, 6), extra("Flicker size", TrackHint.WIDTH), pi("seed", "Seed", 0, 99, 1)), "Center", 0.5f, 1, 0.4f),
        def("cartwheel", "Cartwheel", amount("Distance", TrackHint.WIDTH), listOf(speed("Cartwheels", 1, 4), extra("Lift", TrackHint.HEIGHT)), "Center", 0.5f, 1, 0.3f),
        def("levitate", "Levitate", amount("Height", TrackHint.HEIGHT), listOf(speed("Rises", 1, 4), extra("Hum", TrackHint.NOISE)), "Center", 0.5f, 1, 0.3f),
        def("suspicious", "Suspicious lean", amount("Lean", TrackHint.ANGLE), listOf(speed("Looks", 1, 4), extra("Slide", TrackHint.WIDTH)), "Bottom center", 0.5f, 1, 0.5f),
        def("shuffle", "Shuffle dance", amount("Shuffle", TrackHint.WIDTH), listOf(speed("Bars", 1, 8, 2), extra("Kick", TrackHint.ANGLE)), "Bottom center", 0.5f, 2, 0.4f),
    ) + listOf(
        // fifth set (MoreMotions4)
        def("shimmy", "Shimmy", amount("Shimmy", TrackHint.ANGLE), listOf(speed("Shimmies", 1, 8, 2), extra("Dip", TrackHint.HEIGHT)), "Bottom center", 0.5f, 2, 0.3f),
        def("duck", "Duck & cover", amount("Crouch", TrackHint.HEIGHT), listOf(speed("Ducks", 1, 4), extra("Wider", TrackHint.WIDTH)), "Bottom center", 0.5f, 1, 0.4f),
        def("limbo", "Limbo", amount("Lean back", TrackHint.ANGLE), listOf(speed("Tries", 1, 3), extra("Slide", TrackHint.WIDTH)), "Bottom center", 0.6f, 1, 0.4f),
        def("reachUp", "Reach up", amount("Stretch", TrackHint.HEIGHT), listOf(speed("Reaches", 1, 4), extra("Lift", TrackHint.HEIGHT)), "Bottom center", 0.5f, 1, 0.3f),
        def("bouncyWalk", "Bouncy walk", amount("Distance", TrackHint.WIDTH), listOf(speed("Walks", 1, 4), extra("Bounce", TrackHint.HEIGHT)), "Bottom center", 0.5f, 1, 0.5f),
        def("hopscotch", "Hopscotch", amount("Hop", TrackHint.HEIGHT), listOf(speed("Rounds", 1, 4), extra("Sideways", TrackHint.WIDTH)), "Bottom center", 0.5f, 1, 0.5f),
        def("tornado", "Tornado spin", amount("Rise", TrackHint.HEIGHT), listOf(speed("Spins", 1, 4), extra("Shrink", TrackHint.WIDTH)), "Center", 0.5f, 1, 0.4f),
        def("skip", "Skipping", amount("Height", TrackHint.HEIGHT), listOf(speed("Skips", 1, 8, 2), extra("Tilt", TrackHint.ANGLE)), "Bottom center", 0.5f, 2, 0.4f),
        def("sulk", "Sulk", amount("Droop", TrackHint.HEIGHT), listOf(speed("Sulks", 1, 3), extra("Turn away", TrackHint.ANGLE)), "Bottom center", 0.5f, 1, 0.5f),
        def("nervous", "Nervous jitter", amount("Jitter", TrackHint.NOISE), listOf(speed("Glances", 1, 4), extra("Glance", TrackHint.ANGLE)), "Bottom center", 0.4f, 1, 0.5f),
        def("proud", "Proud chest", amount("Puff", TrackHint.WIDTH), listOf(speed("Poses", 1, 4), extra("Lean back", TrackHint.ANGLE)), "Bottom center", 0.5f, 1, 0.5f),
        def("shy", "Shy", amount("Shrink", TrackHint.WIDTH), listOf(speed("Times", 1, 4), extra("Twist", TrackHint.ANGLE)), "Bottom center", 0.5f, 1, 0.5f),
        def("fistPump", "Fist pump", amount("Jump", TrackHint.HEIGHT), listOf(speed("Rounds", 1, 4), extra("Tilt", TrackHint.ANGLE)), "Bottom center", 0.5f, 1, 0.4f),
        def("facepalm", "Facepalm", amount("Bow", TrackHint.ANGLE), listOf(speed("Facepalms", 1, 3), extra("Head shake", TrackHint.NOISE)), "Bottom center", 0.6f, 1, 0.4f),
        def("headTilt", "Curious tilt", amount("Tilt", TrackHint.ANGLE), listOf(speed("Tilts", 1, 4), extra("Lean in", TrackHint.HEIGHT)), "Bottom center", 0.5f, 1, 0.3f),
        def("lookAround", "Look around", amount("Turn", TrackHint.WIDTH, 1f), listOf(speed("Looks", 1, 4), extra("Lean", TrackHint.ANGLE)), "Center", 1f, 1, 0.3f),
        def("tremble", "Scared tremble", amount("Tremble", TrackHint.NOISE), listOf(speed("Waves of fear", 1, 4), extra("Shrink", TrackHint.WIDTH)), "Bottom center", 0.5f, 1, 0.4f),
        def("rage", "Rage", amount("Swell", TrackHint.WIDTH), listOf(speed("Fits", 1, 4), extra("Shake", TrackHint.NOISE)), "Bottom center", 0.5f, 1, 0.6f),
        def("spinOut", "Spin out", amount("Turns", TrackHint.ANGLE), listOf(speed("Spin-outs", 1, 3), extra("Wobble after", TrackHint.SOFTNESS)), "Center", 0.5f, 1, 0.5f),
        def("springStretch", "Spring stretch", amount("Stretch", TrackHint.HEIGHT), listOf(speed("Boings", 1, 4), extra("Lift", TrackHint.HEIGHT)), "Bottom center", 0.6f, 1, 0.3f),
        def("squishPop", "Squish & pop", amount("Squish", TrackHint.HEIGHT), listOf(speed("Pops", 1, 4), extra("Jump", TrackHint.HEIGHT)), "Bottom center", 0.6f, 1, 0.4f),
        def("tightrope", "Tightrope", amount("Balance", TrackHint.ANGLE), listOf(speed("Wobbles", 1, 4), extra("Drift", TrackHint.WIDTH)), "Bottom center", 0.5f, 1, 0.4f),
        def("surf", "Surfing", amount("Wave", TrackHint.HEIGHT), listOf(speed("Waves", 1, 6), extra("Carve", TrackHint.WIDTH)), "Bottom center", 0.5f, 2, 0.4f),
        def("rollerCoaster", "Roller coaster", amount("Height", TrackHint.HEIGHT), listOf(speed("Rides", 1, 3), extra("Travel", TrackHint.WIDTH)), "Center", 0.5f, 1, 0.4f),
        def("drill", "Drill", amount("Rumble", TrackHint.NOISE), listOf(speed("Turns (±)", -8, 8, 3), extra("Dig in", TrackHint.HEIGHT)), "Center", 0.4f, 3, 0.3f),
        def("boxing", "Boxing weave", amount("Weave", TrackHint.WIDTH), listOf(speed("Weaves", 1, 8, 2), extra("Duck", TrackHint.HEIGHT)), "Bottom center", 0.5f, 2, 0.5f),
        def("punchBag", "Punching bag", amount("Swing", TrackHint.ANGLE), listOf(speed("Hits", 1, 4), extra("Dent", TrackHint.WIDTH)), "Top center (where it hangs)", 0.6f, 1, 0.4f),
        def("yoga", "Yoga stretch", amount("Bend", TrackHint.ANGLE), listOf(speed("Stretches", 1, 3), extra("Reach", TrackHint.HEIGHT)), "Bottom center", 0.5f, 1, 0.4f),
        def("plane", "Paper plane", amount("Glide", TrackHint.WIDTH), listOf(speed("Loops", 1, 4), extra("Bank", TrackHint.ANGLE)), "Center", 0.5f, 1, 0.5f),
        def("bee", "Busy bee", amount("Range", TrackHint.WIDTH), listOf(speed("Rounds", 1, 4), extra("Buzz", TrackHint.NOISE)), "Center", 0.4f, 1, 0.4f),
        def("butterfly", "Butterfly", amount("Flap", TrackHint.WIDTH), listOf(speed("Flaps", 1, 16, 6), extra("Flutter up", TrackHint.HEIGHT)), "Center", 0.5f, 6, 0.4f),
        def("fishFlop", "Fish flop", amount("Flop", TrackHint.ANGLE), listOf(speed("Flops", 1, 8, 2), extra("Hop", TrackHint.HEIGHT)), "Bottom center", 0.5f, 2, 0.4f),
        def("snake", "Slither", amount("Slither", TrackHint.WIDTH), listOf(speed("Slithers", 1, 8, 2), extra("Travel", TrackHint.WIDTH)), "Bottom center", 0.5f, 2, 0.4f),
        def("frogLeap", "Frog leap", amount("Height", TrackHint.HEIGHT), listOf(speed("Leap pairs", 1, 4), extra("Distance", TrackHint.WIDTH)), "Bottom center", 0.5f, 1, 0.5f),
        def("kangaroo", "Kangaroo hops", amount("Height", TrackHint.HEIGHT), listOf(speed("Rounds", 1, 4), extra("Lean", TrackHint.ANGLE)), "Bottom center", 0.5f, 1, 0.4f),
        def("wreckingBall", "Wrecking ball", amount("Swing", TrackHint.ANGLE), listOf(speed("Swings", 1, 4), extra("Impact", TrackHint.NOISE)), "Far above (the chain)", 0.5f, 1, 0.4f),
        def("windUp", "Wind-up toy", amount("Walk", TrackHint.WIDTH), listOf(speed("Walks", 1, 4), extra("Clatter", TrackHint.NOISE)), "Bottom center", 0.5f, 1, 0.5f),
        def("ufo", "UFO", amount("Wobble", TrackHint.ANGLE), listOf(speed("Hovers", 1, 4), extra("Beam up", TrackHint.HEIGHT)), "Center", 0.5f, 1, 0.4f),
        def("rockingHorse", "Rocking horse", amount("Rock", TrackHint.ANGLE), listOf(speed("Rocks", 1, 8, 2), extra("Travel", TrackHint.WIDTH)), "Below (the rockers)", 0.5f, 2, 0.3f),
        def("carousel", "Carousel", amount("Circle", TrackHint.WIDTH), listOf(speed("Rounds", 1, 4), extra("Depth", TrackHint.WIDTH)), "Center", 0.5f, 1, 0.5f),
        def("ferris", "Ferris wheel", amount("Wheel size", TrackHint.WIDTH), listOf(speed("Turns (±)", -4, 4, 1), extra("Gondola swing", TrackHint.ANGLE)), "Center", 0.5f, 1, 0.3f),
        def("seasick", "Seasick", amount("Roll", TrackHint.ANGLE), listOf(speed("Rolls", 1, 4), extra("Queasy", TrackHint.WIDTH)), "Bottom center", 0.5f, 1, 0.5f),
        def("micDrop", "Mic drop", amount("Lift", TrackHint.HEIGHT), listOf(speed("Drops", 1, 4), extra("Thud", TrackHint.HEIGHT)), "Bottom center", 0.5f, 1, 0.5f),
        def("slamDunk", "Slam dunk", amount("Jump", TrackHint.HEIGHT), listOf(speed("Dunks", 1, 3), extra("Slam", TrackHint.HEIGHT)), "Bottom center", 0.6f, 1, 0.5f),
        def("drift", "Car drift", amount("Slide", TrackHint.WIDTH), listOf(speed("Drifts", 1, 4), extra("Angle", TrackHint.ANGLE)), "Bottom center", 0.5f, 1, 0.5f),
        def("sprint", "Sprint", amount("Bob", TrackHint.HEIGHT), listOf(speed("Strides (× 2)", 1, 8, 3), extra("Lean", TrackHint.ANGLE)), "Bottom center", 0.5f, 3, 0.5f),
        def("jumpingJacks", "Jumping jacks", amount("Jump", TrackHint.HEIGHT), listOf(speed("Jacks", 1, 8, 2), extra("Spread", TrackHint.WIDTH)), "Bottom center", 0.5f, 2, 0.5f),
        def("squats", "Squats", amount("Depth", TrackHint.HEIGHT), listOf(speed("Squats", 1, 8, 2), extra("Widen", TrackHint.WIDTH)), "Bottom center", 0.5f, 2, 0.4f),
        def("dribble", "Dribble", amount("Height", TrackHint.HEIGHT), listOf(speed("Rounds", 1, 4), extra("Squash", TrackHint.WIDTH)), "Bottom center", 0.5f, 1, 0.4f),
        def("spaceDrift", "Zero gravity", amount("Drift", TrackHint.WIDTH), listOf(speed("Turns (±)", -3, 3, 1), extra("Breathe", TrackHint.WIDTH)), "Center", 0.5f, 1, 0.3f),
    ) + listOf(
        // sixth set: special motions that react to a target anchor (anim/TargetMotions.kt)
        def(
            "eyeFollow", "Eyes follow", amount("Range", TrackHint.WIDTH),
            listOf(extra("Sensitivity", TrackHint.PLAIN, 0.5f), pc("axis", "Moves", 0, "Any way", "Sideways only", "Up / down only")),
            "nothing: pick the target to follow", 0.5f, 1, 0.5f,
        ),
        def("leanTo", "Lean toward", amount("Lean", TrackHint.ANGLE, 0.6f), listOf(extra("Bend instead of turn", TrackHint.SOFTNESS, 0.5f)), "nothing: pick the target to lean toward", 0.6f, 1, 0.5f),
        def("stretchTo", "Stretch to target", amount("Reach", TrackHint.WIDTH), listOf(extra("Thin out", TrackHint.WIDTH, 0.5f)), "nothing: pick the target to reach for", 0.5f, 1, 0.5f),
        def("leash", "Leash", amount("Leash length", TrackHint.WIDTH, 0.3f), listOf(extra("Lean when pulled", TrackHint.ANGLE, 0.3f)), "nothing: pick the target it is tied to", 0.3f, 1, 0.3f),
        def(
            "avoid", "Shy away", amount("Push", TrackHint.WIDTH), listOf(extra("Range", TrackHint.WIDTH, 0.4f), pf("lean", "Lean away", 0f, 1f, 0.3f)),
            "nothing: pick the target to keep away from", 0.5f, 1, 0.4f,
        ),
        def(
            "attract", "Drawn to target", amount("Pull", TrackHint.WIDTH, 0.6f), listOf(extra("Range", TrackHint.WIDTH, 0.4f), pf("stretch", "Stretch toward", 0f, 1f, 0.3f, TrackHint.WIDTH)),
            "nothing: pick the target that pulls", 0.6f, 1, 0.4f,
        ),
        def("proximity", "Grow when near", amount("Grow", TrackHint.WIDTH), listOf(extra("Range", TrackHint.WIDTH, 0.5f), pb("shrink", "Shrink instead")), "nothing: pick the target to react to", 0.5f, 1, 0.5f),
        def(
            "orbitTarget", "Circle target", amount("Radius", TrackHint.WIDTH),
            listOf(speed("Turns", -4, 4), extra("Flatten (ellipse)", TrackHint.HEIGHT), pc("face", "Faces", 0, "Upright", "The target", "Away", "Along the path")),
            "nothing: pick the target to circle", 0.5f, 1, 0f,
        ),
        def("hangFrom", "Hang from target", amount("Swing", TrackHint.ANGLE, 0.4f), listOf(speed("Swings", 1, 8), extra("String length", TrackHint.HEIGHT, 0.2f)), "nothing: pick the target to hang from", 0.4f, 1, 0.2f),
    ) + listOf(
        // seventh set: motions in depth, seen through the camera's field of view (anim/DepthMotions.kt)
        def("depthFloat", "Depth float", amount("How deep", TrackHint.WIDTH), listOf(speed("Floats", 1, 8), extra("Drift sideways", TrackHint.WIDTH)), "–", 0.5f, 1, 0.2f),
        def("depthBounce", "Depth bounce", amount("Jump toward you", TrackHint.HEIGHT), listOf(speed("Jumps", 1, 8), extra("Squash on landing", TrackHint.WIDTH)), "Bottom center (squash)", 0.5f, 2, 0.5f),
        def("depthShake", "Depth shake", amount("Strength", TrackHint.NOISE), listOf(speed("Rate", 2, 16), extra("Comes and goes")), "–", 0.4f, 6, 0.3f),
        def(
            "depthFly", "Fly in / out", amount("Distance", TrackHint.WIDTH),
            listOf(speed("Flights", 1, 4), extra("Time shown", TrackHint.WIDTH), pc("way", "Way", 0, "Far → past you", "Far → far", "From you → far", "From you → you")),
            "–", 0.6f, 1, 0.4f,
        ),
        def(
            "depthOrbit", "Orbit in depth", amount("Radius", TrackHint.WIDTH),
            listOf(
                speed("Turns", -4, 4), extra("Seen from above", TrackHint.HEIGHT), pf("deep", "How deep", 0f, 1.5f, 0.6f, TrackHint.WIDTH),
                pb("pass", "Passes behind and in front", true),
            ),
            "its own place: pick an anchor (e.g. on another element) to circle", 0.5f, 1, 0.25f,
        ),
        def(
            "depthTunnel", "Tunnel", amount("Length", TrackHint.WIDTH), listOf(speed("Passes", 1, 8), extra("Swerve", TrackHint.WIDTH), pi("twist", "Turns on the way", -3, 3, 0)),
            "–", 0.6f, 1, 0f,
        ),
        // the camera's: the whole scene in depth
        def("layerWave", "Layer wave", amount("Wave", TrackHint.HEIGHT), listOf(speed("Waves (±)", -6, 6), extra("Layers apart", TrackHint.WIDTH)), "–", 0.5f, 1, 0.4f),
        def("layerUnfold", "Unfold layers", amount("Spread apart", TrackHint.WIDTH), listOf(speed("Times", 1, 4), extra("Time open", TrackHint.WIDTH)), "–", 0.6f, 1, 0.3f),
        def("parallaxSway", "Parallax sway", amount("Swing", TrackHint.WIDTH), listOf(speed("Swings (±)", -4, 4), extra("Up and down too", TrackHint.HEIGHT)), "–", 0.4f, 1, 0.3f),
    )

    /** The motions that move an element in depth (anim/DepthMotions.kt). */
    val DEPTH_NAMES: Set<String> = setOf("depthFloat", "depthBounce", "depthShake", "depthFly", "depthOrbit", "depthTunnel")

    /** The camera's depth motions: they move the whole scene and do nothing on an element. */
    val SCENE_NAMES: Set<String> = setOf("layerWave", "layerUnfold", "parallaxSway")

    /** The elements' depth motions that the camera can have too: it goes in and out. */
    val CAMERA_DEPTH: Set<String> = setOf("depthFloat", "depthBounce", "depthShake")

    /** The motions the add menu leaves out for the camera ([camera]) or for an element: they would do nothing. */
    fun useless(camera: Boolean): Set<String> = if (camera) DEPTH_NAMES - CAMERA_DEPTH else SCENE_NAMES

    /** The special motions that react to a target (an anchor) and do nothing without one (anim/TargetMotions.kt). */
    val TARGET_NAMES: Set<String> = setOf("eyeFollow", "leanTo", "stretchTo", "leash", "avoid", "attract", "proximity", "orbitTarget", "hangFrom")

    /** Every motion that needs a target: the editor says "Target" instead of "Pivot" for them. */
    val TARGETED: Set<String> = setOf("lookAt", "constrain") + TARGET_NAMES

    /** Targeted motions without cycles: they follow the target only, so no speed curve or time window. */
    val UNTIMED: Set<String> = TARGETED - setOf("orbitTarget", "hangFrom")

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
