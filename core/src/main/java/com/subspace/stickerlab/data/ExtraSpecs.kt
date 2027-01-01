package com.subspace.stickerlab.data

import com.subspace.stickerlab.data.EffectType.*

private typealias On = (key: (String) -> Float) -> Boolean

/**
 * The third round of settings, for the effects with the most uses (docs/effect-ideas/09-extend.md). As with [AddedSpecs]
 * every default leaves the effect as it was; [com.subspace.stickerlab.anim.drawExtra] draws an effect once one of them is
 * set ([used]). Options added to choices that were there are in [more], always behind the old ones: projects store numbers.
 */
object ExtraSpecs {
    private fun f(key: String, label: String, min: Float, max: Float, def: Float, track: TrackHint = TrackHint.PLAIN, format: String? = null, on: On? = null) =
        ParamSpec(key, label, min, max, def, ParamKind.FLOAT, track = track, format = format, visible = on)
    private fun s(key: String, label: String, track: TrackHint = TrackHint.PLAIN, on: On? = null) = f(key, label, 0f, 1f, 0f, track, on = on)
    private fun pm(key: String, label: String, track: TrackHint = TrackHint.PLAIN, on: On? = null) = f(key, label, -1f, 1f, 0f, track, on = on)
    private fun ang(key: String, label: String, def: Float = 0f, on: On? = null) = f(key, label, -180f, 180f, def, TrackHint.ANGLE, "%.0f°", on)
    private fun n(key: String, label: String, min: Int, max: Int, def: Int, on: On? = null) =
        ParamSpec(key, label, min.toFloat(), max.toFloat(), def.toFloat(), ParamKind.INT, format = "%.0f", visible = on)
    private fun ch(key: String, label: String, vararg o: String, on: On? = null) =
        ParamSpec(key, label, 0f, o.size - 1f, 0f, ParamKind.CHOICE, o.toList(), visible = on, menu = o.size > 4)
    private fun b(key: String, label: String, on: On? = null) = ParamSpec(key, label, 0f, 1f, 0f, ParamKind.BOOL, visible = on)
    /** Any particle shape; option 0 = [none]. */
    private fun shape(key: String, label: String, none: String, on: On? = null) = ParamSpec(key, label, 0f, 0f, 0f, ParamKind.CHOICE, listOf(none), visible = on, pick = ParamPick.SHAPE, wide = true)
    private fun col(key: String, label: String, v: Long) = ColorSpec(key, label, v.toInt())
    private fun over(key: String, v: Float = 0f): On = { k -> k(key) > v }
    private fun isOne(key: String, vararg of: Int): On = { k -> Math.round(k(key)) in of }

    private val FONTS = arrayOf("Its own") + TextFont.entries.map { it.label }

    private val params: Map<EffectType, List<ParamSpec>> = mapOf(
        // ---- edges and light
        OUTLINE to listOf(
            s("pulse", "Breathes", TrackHint.HEIGHT), n("pulses", "Breaths / loop", 1, 8, 2, over("pulse")), ch("place", "Line lies", "Outside", "On the edge", "Inside"), f("space", "Gap to the shape", 0f, 1f, 0f, TrackHint.WIDTH),
            ch("corner", "Corners", "Round", "Square", "Cut"), n("lines", "Lines", 1, 4, 1), f("between", "Space between lines", 0f, 1f, 0.3f, TrackHint.WIDTH, on = over("lines", 1f)),
            s("uneven", "Thick to thin (brush)", TrackHint.WIDTH), ang("nib", "Brush angle", 45f, over("uneven")), s("wobble", "Wobbly line", TrackHint.NOISE),
            n("cuts", "Cut into pieces", 0, 60, 0), f("cutGap", "Gap between pieces", 0.05f, 0.9f, 0.4f, TrackHint.WIDTH, on = over("cuts")), f("slant", "Slanted cuts (rope)", -2f, 2f, 0f, TrackHint.ANGLE, on = over("cuts")),
        ),
        GLOW to listOf(
            ch("side", "Glows", "Outside", "Inside", "Both ways"), pm("fall", "Tight ↔ wide falloff", TrackHint.SOFTNESS), s("smoke", "Smoky", TrackHint.NOISE),
            n("rays", "Rays", 0, 40, 0), f("rayLen", "Ray length", 0f, 1f, 0.7f, TrackHint.HEIGHT, on = over("rays")), n("raySpin", "Rays move / loop", -8, 8, 0, over("rays")),
            s("lop", "Stronger on one side"), ang("lopAt", "That side", -90f, over("lop")), b("own", "In the picture's own colors"), s("lights", "Only from bright parts (bloom)", TrackHint.EXPOSURE),
        ),
        SHADOW to listOf(
            n("stack", "Shadows", 1, 6, 1), s("soften", "Softer further away", TrackHint.SOFTNESS), ch("fill", "Filled with", "Color", "Dots", "Lines", "Crossed lines"),
            f("fillSize", "Pattern size", 0f, 1f, 0.3f, TrackHint.WIDTH, on = over("fill")), s("wall", "Bends up a wall", TrackHint.HEIGHT, isOne("style", 1)), s("jump", "Shrinks while the element is up", TrackHint.HEIGHT),
        ),
        SHINE to listOf(
            ch("form", "Shape", "Straight band", "Ring", "Curved band", "Star", "Runs along the edge"), s("bend", "How curved", TrackHint.ANGLE, isOne("form", 2)), s("prism", "Rainbow split", TrackHint.RAINBOW),
            s("lit", "Only on bright parts", TrackHint.EXPOSURE), s("glint", "Sparkle at the end", TrackHint.WIDTH),
        ),
        LIGHTNING to listOf(
            n("branches", "Branches", 0, 5, 0), s("after", "Afterglow", TrackHint.SOFTNESS), s("thin", "Thinner toward the end", TrackHint.WIDTH), s("hit", "Sparks where it ends"),
            pm("toX", "Ends at (sideways)", TrackHint.WIDTH, isOne("path", 5)).copy(default = 0.6f), pm("toY", "Ends at (up / down)", TrackHint.HEIGHT, isOne("path", 5)).copy(default = -0.6f),
        ),
        FLAME_OUTLINE to listOf(
            ch("look", "Flames", "Soft", "Cartoon", "Pixels"), n("sparks", "Sparks", 0, 40, 0), s("fumes", "Smoke above"), ch("part", "Burns", "All round", "At the bottom", "At the top", "On the left", "On the right"),
            s("gust", "Gusts of wind"),
        ),
        // ---- copies and movement
        TRAIL to listOf(
            f("spinEach", "Turn per ghost", -45f, 45f, 0f, TrackHint.ANGLE, "%.0f°"), s("blurEach", "Blur per ghost", TrackHint.SOFTNESS), ch("ghost", "Ghosts look", "As it is", "Outline only", "One color", "Pixels"),
            s("jit", "Scattered", TrackHint.NOISE), s("wave", "Wave behind it", TrackHint.HEIGHT), s("fast", "Only while it moves fast"), b("ribbon", "Smooth ribbon"),
        ),
        TILE to listOf(
            s("vary", "Uneven size"), f("varyTurn", "Uneven turn", 0f, 1f, 0f, TrackHint.ANGLE), s("hueEach", "Other color per copy", TrackHint.RAINBOW), s("later", "Each one later in the loop"),
            s("grow", "Bigger from the middle out", TrackHint.WIDTH), n("skip", "Leave out every", 0, 6, 0).copy(format = "%.0f."), n("whirl", "Turns / loop (ring, spiral)", -4, 4, 0, { k -> Math.round(k("layout")) >= 4 }),
        ),
        FEEDBACK to listOf(
            s("blurEach", "Blur per copy", TrackHint.SOFTNESS), b("flip", "Mirror every other"), ch("way", "Copies go", "Straight", "In an arc", "In a wave"), s("bend", "How bent", TrackHint.ANGLE, over("way")).copy(default = 0.5f),
            ch("ghost", "Copies look", "As it is", "Outline only", "One color"), b("front", "In front of it"),
        ),
        MIRROR to listOf(
            n("lines", "Mirror lines", 1, 8, 1), s("slide", "Line moves", TrackHint.WIDTH), n("slides", "Moves / loop", 1, 4, 1, over("slide")), s("seam", "Soft line", TrackHint.SOFTNESS),
            s("ripple", "Rippling reflection", TrackHint.NOISE), s("away", "Reflection fades out", TrackHint.OPACITY),
        ),
        SCREEN_SHAKE to listOf(
            n("hits", "Hits", 0, 8, 0), f("decay", "Each hit dies down", 0f, 1f, 0.6f, on = over("hits")), s("punch", "Zoom punch", TrackHint.WIDTH), ang("dirTurn", "Shake angle", 0f, isOne("axis", 3)),
            s("split", "Colors come apart", TrackHint.RAINBOW), s("smear", "Motion blur", TrackHint.SOFTNESS), s("sway", "Slow hand-held sway"),
        ),
        // ---- distortion
        DISPLACE to listOf(
            ch("push", "Pushes", "In one direction", "Around the middle", "Outward"), s("detail", "Fine detail", TrackHint.NOISE), pm("light", "Light on the bumps", TrackHint.EXPOSURE), s("split", "Colors come apart", TrackHint.RAINBOW),
            s("band", "Only in a band", TrackHint.HEIGHT), pm("bandAt", "Band at", TrackHint.HEIGHT, over("band")),
        ),
        WAVE to listOf(s("second", "Second wave on top"), pm("grow", "Stronger to the left ↔ right", TrackHint.WIDTH), s("folds", "Light and shadow on the folds", TrackHint.EXPOSURE)),
        GLITCH to listOf(
            s("split", "Colors come apart", TrackHint.RAINBOW), s("mix", "Slices differ in height", TrackHint.HEIGHT), n("blocks", "Wrong-colored blocks", 0, 20, 0), n("stuck", "Shifted blocks", 0, 20, 0),
            s("coarse", "Pixelated slices"), s("lines", "Noise lines", TrackHint.NOISE), s("band", "Only in a moving band", TrackHint.HEIGHT),
        ),
        PIXELATE to listOf(
            s("bevel", "Raised cells", TrackHint.EXPOSURE, isOne("shape", 0, 2, 3, 5)), n("colors", "Color steps (0 = all)", 0, 12, 0), n("stairs", "Size changes in steps", 0, 8, 0, { k -> k("speed") != 0f }),
        ),
        KALEIDOSCOPE to listOf(
            ch("tiles", "Pattern", "Wedges", "Squares", "Triangles"), f("tile", "Tile size", 0.1f, 1f, 0.35f, TrackHint.WIDTH, on = over("tiles")), pm("twist", "Twist in the middle", TrackHint.ANGLE),
            n("rings", "Rings turning against each other", 1, 6, 1, isOne("tiles", 0)), s("hueEach", "Other color per segment", TrackHint.RAINBOW, isOne("tiles", 0)), s("breathe", "Zoom breathes", TrackHint.WIDTH), s("wander", "Picture wanders", TrackHint.WIDTH),
        ),
        // ---- in and out
        WIPE to listOf(
            shape("open", "Opening", "As above"), n("many", "Openings side by side", 1, 8, 1), ch("rim", "Edge", "Straight", "Waves", "Zigzag", "Torn", "Brush", "Pixels"),
            f("rimSize", "Edge size", 0f, 1f, 0.35f, TrackHint.WIDTH, on = over("rim")), s("line", "Line along the edge", TrackHint.WIDTH),
        ),
        SHATTER to listOf(
            ch("leave", "Pieces leave", "Together", "From the point outward", "Left to right", "One by one"), s("flip", "Pieces turn over in 3D", TrackHint.ANGLE), s("thick", "Thickness", TrackHint.WIDTH),
            s("cracks", "Cracks first"), s("hang", "Hangs in the air"), n("tail", "Pieces leave a trail", 0, 6, 0),
        ),
        DISSOLVE to listOf(
            ch("look", "Grain look", "Noise", "Dots", "Squares", "Cells", "Streaks"), s("lead", "Follows a direction"), ang("angle", "Direction", 0f, over("lead")), n("sparks", "Sparks", 0, 40, 0), s("char", "Charred rim"), s("fumes", "Smoke"),
        ),
        // ---- things drawn on top
        SPARKLES to listOf(s("vary", "Uneven size"), s("soft", "Soft glow", TrackHint.SOFTNESS), s("tail", "Short trail"), s("same", "All at the same time")),
        WEATHER to listOf(
            s("gust", "Gusts"), s("depth", "Near and far"), s("pile", "Piles up on the ground", TrackHint.HEIGHT), s("splash", "Splashes on the ground"),
            ch("kind2", "Mixed with", "Nothing else", "Snow", "Leaves", "Petals", "Bubbles", "Confetti", "Hearts", "Stars", "Snowflakes", "Rain", "Ash"),
        ),
        SPEED_LINES to listOf(
            pm("curve", "Bent", TrackHint.ANGLE), s("wavy", "Wavy", TrackHint.HEIGHT), s("bundle", "In bundles"), s("uneven", "Unevenly thick", TrackHint.WIDTH),
            ch("ends", "Line ends", "Blunt", "Pointed behind", "Pointed both ends", on = { k -> Math.round(k("mode")) != 0 }), b("follow", "Goes the way the element moves", { k -> Math.round(k("mode")) == 3 }),
        ),
        SYMBOL_POP to listOf(
            shape("drawn", "Or a shape", "The symbol / text"), ch("badge", "Behind it", "Nothing", "Circle", "Speech bubble", "Thought cloud", "Burst"), ch("path", "Moves", "Up", "In an arc", "Bursts apart", "Circles"),
            ch("enter", "Comes in", "Pops", "Drops", "Spins", "Slams"), ch("second", "Takes turns with", "Nothing", "!", "?", "…", "Zzz", "♪", "!?", "♥", "★", "!!!", "??", "$", "♫", "✓", "✗", on = { k -> k("count") * k("speed") > 1.5f }), ch("font", "Font", *FONTS), b("lines", "Lines around it"),
        ),
        CAPTION to listOf(
            ch("font", "Font", *FONTS), f("wide", "Line width", 0.2f, 1f, 0.94f, TrackHint.WIDTH), ch("align", "Lines", "Centered", "Left", "Right"), f("track", "Letter spacing", -0.1f, 0.6f, 0f, TrackHint.WIDTH),
            f("lead", "Line spacing", 0.6f, 2f, 1f, TrackHint.HEIGHT, "×%.2f"), ch("box", "Box", "As set above", "Rounded", "Speech bubble", "Tape", "Marker per line"), s("drop", "Shadow", TrackHint.SOFTNESS), s("aura", "Glow", TrackHint.SOFTNESS),
            b("turns", "Paragraphs take turns (empty line between)"),
        ),
        PHOTO_FRAME to listOf(
            f("round", "Round corners", 0f, 1f, 0f, TrackHint.WIDTH, on = isOne("kind", 0, 4, 5, 6)), s("inner", "Inner line", TrackHint.WIDTH, isOne("kind", 0, 4, 5, 6)), s("foot", "Wider at the bottom", TrackHint.HEIGHT, isOne("kind", 0, 4, 6)), ch("look", "Material", "Plain", "Wood", "Metal", "Paper", on = isOne("kind", 0, 4, 5, 6)),
            ch("hold", "Held by", "Nothing", "Tape", "Pin", "Corners"), n("behind", "Frames behind", 0, 4, 0), f("zoom", "Picture size", 0.5f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), pm("shiftY", "Picture up / down", TrackHint.HEIGHT),
            s("out", "Sticks out of the frame", TrackHint.HEIGHT, isOne("kind", 0, 4, 5, 6)),
        ),
        // ---- looks
        EXTRUDE to listOf(
            s("bevel", "Bright edge", TrackHint.EXPOSURE), n("stripes", "Striped sides", 0, 12, 0), pm("bend", "Bends", TrackHint.ANGLE), s("bounce", "Depth bounces", TrackHint.HEIGHT), n("bounces", "Bounces / loop", 1, 8, 1, over("bounce")),
        ),
        HALFTONE to listOf(
            pm("punch", "Contrast", TrackHint.CONTRAST), s("off", "Second ink out of place", TrackHint.WIDTH), ang("offAt", "Which way", 45f, over("off")), s("fadeTo", "Dots fade to one side", TrackHint.OPACITY), ang("fadeAt", "Which side", 90f, over("fadeTo")),
            s("pulse", "Wave of bigger dots"), n("pulses", "Waves / loop", 1, 6, 1, over("pulse")), s("grit", "Paper grain", TrackHint.NOISE),
        ),
        TOON to listOf(
            s("soft", "Soft bands", TrackHint.SOFTNESS), s("sun", "Light from one side", TrackHint.EXPOSURE), ang("sunAt", "Light comes from", -45f, over("sun")), s("spot", "Highlight", TrackHint.EXPOSURE),
            s("outer", "Outer line", TrackHint.WIDTH), s("hatch", "Hatched shadows", TrackHint.NOISE), s("boil", "Lines boil", TrackHint.NOISE), n("boils", "Redraws / loop", 2, 16, 6, over("boil")),
        ),
        HOLO_FOIL to listOf(
            ch("foil", "Foil", "Stripes", "Rings", "Scales", "Cracked ice", "Rays"), ch("tones", "Colors", "Rainbow", "Pastel", "Gold", "My two colors"), ch("parts", "On", "Everything", "Bright parts", "Dark parts"), s("tilt", "Shifts when the element turns", TrackHint.ANGLE),
        ),
        CHROME to listOf(
            s("brushed", "Brushed metal", TrackHint.NOISE), ang("brushAt", "Brush direction", 0f, over("brushed")), s("blurry", "Blurred reflection", TrackHint.SOFTNESS), pm("warp", "Bent like liquid", TrackHint.NOISE), s("glint", "Glint travels over it", TrackHint.EXPOSURE),
        ),
    )

    /** New options of choices that were there. */
    private val more: Map<EffectType, Pair<String, List<String>>> = mapOf(
        LIGHTNING to ("path" to listOf("Crackling along the edge", "From the point to another place")),
        TILE to ("layout" to listOf("Honeycomb", "Ring", "Spiral", "Sunflower")),
        SCREEN_SHAKE to ("axis" to listOf("My own angle")),
        WAVE to ("shape" to listOf("Steps", "Sawtooth", "Heartbeat")),
        PIXELATE to ("shape" to listOf("Triangles", "Bricks")),
        WIPE to ("shape" to listOf("Spiral", "Box")),
        SHATTER to ("shape" to listOf("Glass shards", "Hexagons", "Puzzle pieces")),
        SPARKLES to ("layout" to listOf("Around its box", "Falling", "Running wave")),
        CAPTION to ("anim" to listOf("Word by word", "Karaoke")),
        PHOTO_FRAME to ("kind" to listOf("Plain", "Film strip", "Game card")),
        CHROME to ("finish" to listOf("Copper", "Rose gold", "Sunset", "Blue steel", "My two colors")),
    )

    private val colors: Map<EffectType, List<ColorSpec>> = mapOf(
        SHADOW to listOf(col("last", "Last shadow's color (see-through = same)", 0x00FF80C0)),
        TILE to emptyList(),
        FEEDBACK to listOf(col("to", "Copies turn to (see-through = none)", 0x00FF6A3D)),
        MIRROR to listOf(col("tint", "Reflection tint (see-through = none)", 0x002A6FDB)),
        LIGHTNING to emptyList(),
        WIPE to listOf(col("lineColor", "Edge line", 0xFFFFE066)),
        SHATTER to listOf(col("side", "Side of the pieces", 0xFF3A3F55)),
        DISSOLVE to listOf(col("color2", "Edge color, outside (see-through = same)", 0x00FF2A00)),
        SPARKLES to listOf(col("color3", "Third color (see-through = none)", 0x00FF8AD8)),
        WEATHER to listOf(col("color2", "Second color (see-through = none)", 0x00A8D8FF)),
        SYMBOL_POP to listOf(col("badgeColor", "Behind it", 0xFFFFD54A)),
        CAPTION to listOf(col("dropColor", "Shadow / glow", 0xFF101018), col("sung", "Karaoke", 0xFFFFE14D)),
        PHOTO_FRAME to listOf(col("lineColor", "Inner line", 0xFFC9A227)),
        EXTRUDE to listOf(col("stripe", "Stripes", 0xFFFFFFFF)),
        HALFTONE to listOf(col("ink2", "Second ink", 0xFFE83E6B)),
        TOON to listOf(col("outerColor", "Outer line", 0xFF14121C)),
        HOLO_FOIL to listOf(col("a", "My color 1", 0xFFFF5EC8), col("b", "My color 2", 0xFF4DE1FF)),
        CHROME to listOf(col("own1", "My color 1", 0xFF123C69), col("own2", "My color 2", 0xFFEAF6FF)),
    )

    private val byKey: Map<EffectType, Map<String, ParamSpec>> = params.mapValues { (_, l) -> l.associateBy { it.key } }
    /** First new option of the choices in [more] (filled as the specs are put together). */
    private val first = java.util.EnumMap<EffectType, Int>(EffectType::class.java)

    /** What another element ([Effect.cutElement]) is for the effects that can use one. */
    private val links: Map<EffectType, String> = mapOf(
        LIGHTNING to "Strikes over to", TILE to "Every other tile is", WEATHER to "What falls is",
    )

    /** The label of the pick of another element for [m]; null = it has no use for one now. */
    fun link(m: Effect): String? = links[m.type]?.takeIf { m.type != LIGHTNING || m.i("path") == 5 } ?: (if (ParamPick.byElement(m)) "The shape is" else null) ?: simulated(m)

    /** As [link], for the effects worked out from one moment to the next (ext/SimFx.kt). */
    private fun simulated(m: Effect): String? {
        val moved = m.i(com.subspace.stickerlab.anim.Movers.REACT) == com.subspace.stickerlab.anim.Movers.CHOSEN && com.subspace.stickerlab.anim.Movers.used(m.copy(on = true))
        return when {
            Grabs.bendsChosen(m) -> if (moved) "Bends and is moved by" else "Bends"
            com.subspace.stickerlab.anim.Moments.watches(m) -> if (m.i(com.subspace.stickerlab.anim.Moments.OF) == com.subspace.stickerlab.anim.Moments.CHOSEN) "Watches" else null
            moved -> "Moved by"
            else -> null
        }
    }

    val types: Set<EffectType> get() = params.keys

    /** Whether [m] has one of them set, or picked a new option. */
    fun used(m: Effect): Boolean {
        if (m.cutElement != null && m.type in links) return true
        if (m.params.isEmpty()) return false
        if (set(m) || FreeDirection.on(m) || GroupFx.used(m)) return true
        val (key, _) = more[m.type] ?: return false
        return Math.round(m.params[key] ?: return false).let { it >= (first[m.type] ?: Int.MAX_VALUE) && it < ParamPick.BASE }
    }

    /** Whether one of the new settings is away from its default (a new option of an old choice aside). */
    fun set(m: Effect): Boolean {
        val own = byKey[m.type] ?: return false
        return m.params.any { (k, v) -> own[k]?.let { it.default != v } == true }
    }

    /** [m] with none of them set (nor any of [SharedFx]): the effect as it was before ([keep] = keys left as they are). */
    fun plain(m: Effect, vararg keep: String): Effect {
        val own = byKey[m.type] ?: return m
        return m.copy(cutElement = if (m.type in links) null else m.cutElement, params = m.params.filterKeys { (it !in own && !it.startsWith("@")) || it in keep })
    }

    fun extend(s: EffectSpec): EffectSpec {
        val p = params[s.type]
        val add = more[s.type]
        if (p == null && add == null) return s
        var ps = s.params
        if (add != null) ps = ps.map { q ->
            if (q.key != add.first) q else { first[s.type] = q.options.size; q.copy(options = q.options + add.second, max = q.options.size + add.second.size - 1f) }
        }
        val text = if (s.type == SYMBOL_POP) "" else s.text
        return s.copy(params = ps + p.orEmpty(), colors = s.colors + colors[s.type].orEmpty(), text = text)
    }
}
