package com.subspace.stickerlab.data

/** What a choice of an effect can also be picked from besides its own options: a value from [ParamPick.BASE] on is number (value - BASE) there. */
enum class ParamPick {
    /** The particles' shapes ([ParticleSpecs.SHAPES]). */
    SHAPE,
    /** The particles' trail textures ([com.subspace.stickerlab.anim.TrailTextures]). */
    TRAIL,
    /** The particles' built-in spritesheets ([com.subspace.stickerlab.anim.AnimSheets]); no effect's choice has these. */
    SHEET;

    companion object {
        const val BASE = 100

        /** From this number on a picked shape is not a particle shape but the outline of trail texture (number - [TRAILS]). */
        const val TRAILS = 10_000
        /** As a shape: the outline of another element ([Effect.cutElement]). */
        const val ELEMENT = 900_000
        /** The value of a choice at [ELEMENT]. */
        const val ELEMENT_VALUE = (BASE + ELEMENT).toFloat()

        /** Whether one of [m]'s shapes is another element's outline. */
        fun byElement(m: Effect) = m.params.any { it.value == ELEMENT_VALUE }

        /** The number picked with value [v] of a choice; null = one of its own options. */
        fun of(v: Float): Int? = Math.round(v).takeIf { it >= BASE }?.let { it - BASE }
    }
}

/** The effects whose drawn shapes can be any particle shape, and those whose trails can have a trail texture. */
object ShapePicks {
    /** Key of the added "Trail look" of [TRAILS]; option 0 = as the effect draws it. */
    const val TRAIL_KEY = "trailTex"
    /** Key of the added shape choice of effects that only have one shape. */
    const val SHAPE_KEY = "ownShape"

    /**
     * How an effect draws a picked shape: as its option [via] of the choice [key], with the [mark] ("heart" or "star") that
     * option draws replaced by the picked shape ([com.subspace.stickerlab.anim.OwnShape]). [mark] "" = the effect knows picked values itself.
     */
    class Pick(val key: String, val mark: String, val via: Int)

    private val HEARTS = listOf(
        "shape" to "CONFETTI BOKEH_LIGHTS GLITTER_RAIN BALLOONS FIREWORKS PULSE_RINGS SPARKLES STARFIELD GLINTS FRECKLES CLOWN_NOSE FAIRY_DUST STAR_RATING FACE_GEMS " +
            "HOOP_EARRINGS CHOKER BALLOON_STRING HEART_GARLAND SHAPED_BOKEH HEART_EYES LIKE_POPS MORPH_SHAPE DISCO_DOTS GOBO_LIGHT",
        "head" to "SHOOTING_STARS KEY_PICKUP", "symbol" to "HEARTS HEART_BUBBLE POWER_ORB", "kind" to "WEATHER DIZZY", "tip" to "ANTENNAE CUPID_ARROW",
        "marks" to "CHALK_STARS", "emblem" to "MEDAL SHIELD_BADGE", "icon" to "LIKE_COUNTER STREAM_ALERT", "flakes" to "SNOW_GLOBE", "face" to "SPINNING_COINS",
        "bulb" to "FAIRY_STRING", "food" to "PAC_CHASE", "ball" to "PONG_RALLY", "mark" to "PLATFORM_COINS",
    )
    private val STARS = listOf("shape" to "NEON_DUST GLITTER_BOMB CONFETTI_CANNONS CONFETTI_BURST SAKURA_PETALS MIRROR_BALL")
    private const val ONLY_HEARTS = "HEART_ORBIT DOODLE_HEARTS HEART_STICKER LOVE_LETTERS KISS_CAM HEART_GLASSES"
    private const val ONLY_STARS = "WISH_STARS"

    /** Effects with a trail that can be drawn with a trail texture. */
    val TRAILS: Set<EffectType> = types(
        "SHOOTING_STARS PAPER_PLANES SPARK_SHOWER WISH_STARS SOUL_WISPS PIXIE_TRAILS PLANES_FLYBY LASER_TRACER SPARKLER_LOOPS COMET_ORBIT COMET_PAIR " +
            "COMET_FLYBY METEOR_SHOWER METEOR_STRIKE FIREWORKS PLANE_SQUADRON LENS_DROPS",
    )

    /** Key of the added "Line look" of patterns made of lines, and of how wide the picked texture is. */
    const val LINE_KEY = "lineLook"
    const val LINE_WIDE = "lineWide"

    /** The line settings of a pattern whose lines can have a trail texture; [where] = when it has lines. */
    fun lines(where: (key: (String) -> Float) -> Boolean = { true }) = listOf(
        ParamSpec(LINE_KEY, "Line look", 0f, 0f, 0f, ParamKind.CHOICE, listOf("Its own"), visible = where, pick = ParamPick.TRAIL),
        ParamSpec(LINE_WIDE, "Line width", 0.3f, 4f, 1f, track = TrackHint.WIDTH, format = "×%.2f", visible = { k -> where(k) && ParamPick.of(k(LINE_KEY)) != null }),
    )

    /** The shape setting of a pattern whose dots can be a particle shape; [where] = when it has dots. */
    fun dots(where: (key: (String) -> Float) -> Boolean) =
        listOf(ParamSpec("dotShape", "Shape", 0f, 0f, 0f, ParamKind.CHOICE, listOf("Its own"), visible = where, pick = ParamPick.SHAPE, wide = true))

    /** Keys of how far apart the cells of a pattern are, across and down, and of how big the shapes in them are: each on its own. */
    const val GRID_X = "gridX"
    const val GRID_Y = "gridY"
    const val SHAPE_SIZE = "shapeSize"

    /** The settings of a pattern's grid, up to [most] times as wide or as narrow as it is; the shapes in it stay as they are. */
    fun grid(most: Float = 3f, where: ((key: (String) -> Float) -> Boolean)? = null) = listOf(
        ParamSpec(GRID_X, "Grid width", 1f / most, most, 1f, track = TrackHint.WIDTH, format = "×%.2f", visible = where),
        ParamSpec(GRID_Y, "Grid height", 1f / most, most, 1f, track = TrackHint.HEIGHT, format = "×%.2f", visible = where),
    )

    fun size(where: ((key: (String) -> Float) -> Boolean)? = null) =
        ParamSpec(SHAPE_SIZE, "Shape size", 0.1f, 2.5f, 1f, track = TrackHint.WIDTH, format = "×%.2f", visible = where)

    /** Shapes that are not drawn where another element is at hand (text), or that already use one for something else. */
    private val NO_ELEMENT = types("TEXT_SPARKLE WEATHER")

    private fun types(s: String) = s.split(' ').map { EffectType.valueOf(it) }.toSet()

    private val asked: Map<EffectType, Pair<String, String>> = buildMap {
        for ((k, l) in HEARTS) for (t in types(l)) put(t, k to "heart")
        for ((k, l) in STARS) for (t in types(l)) put(t, k to "star")
        for (t in types(ONLY_HEARTS)) put(t, SHAPE_KEY to "heart")
        for (t in types(ONLY_STARS)) put(t, SHAPE_KEY to "star")
        put(EffectType.TEXT_SPARKLE, "shape" to "")
        // dot screens and boards ([com.subspace.stickerlab.anim.CellShapes.sdOf])
        put(EffectType.HALFTONE, "kind" to ""); put(EffectType.LED, "look" to ""); put(EffectType.DOT_MATRIX, "shape" to "")
        for (t in types("BORDER_TEX_STIPPLE BORDER_TEX_HALFTONE")) put(t, "shape" to "")
        put(EffectType.BORDER_PAT_POLKA, "shape" to "heart")
    }

    private val picks = java.util.concurrent.ConcurrentHashMap<EffectType, Pick>()

    /** How [type] takes a picked shape; null = it cannot. */
    fun of(type: EffectType): Pick? {
        EffectSpecs.spec(type)
        return picks[type]
    }

    /** [s] with its shape choice open to the particle shapes and its trail to the trail textures. */
    fun extend(s: EffectSpec): EffectSpec {
        var ps = s.params
        val direct = BorderSets.isBorder(s.type) && ps.any { it.key == "shape" && it.options.firstOrNull() in listOf("Own", "Circle") && it.options.size >= 5 }
        val (key, mark) = asked[s.type] ?: if (direct) "shape" to "" else (null to "")
        if (key != null) {
            if (ps.none { it.key == key }) {
                require(key == SHAPE_KEY) { "${s.type} has no $key" }
                ps = ps + ParamSpec(SHAPE_KEY, "Shape", 0f, 0f, 0f, ParamKind.CHOICE, listOf(if (mark == "star") "Star" else "Heart"))
            }
            ps = ps.map { if (it.key == key) it.copy(pick = ParamPick.SHAPE, wide = s.type !in NO_ELEMENT) else it }
            val via = ps.first { it.key == key }.options.indexOfFirst { it.contains(mark, ignoreCase = true) }
            require(via >= 0) { "${s.type} has no $mark" }
            picks[s.type] = Pick(key, mark, via)
        }
        if (s.type in TRAILS) ps = ps + ParamSpec(TRAIL_KEY, "Trail look", 0f, 0f, 0f, ParamKind.CHOICE, listOf("Its own"), pick = ParamPick.TRAIL)
        return if (ps === s.params) s else s.copy(params = ps)
    }
}
