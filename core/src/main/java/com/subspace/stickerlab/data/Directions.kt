package com.subspace.stickerlab.data

/** What one option of a direction setting means, for the arrow that stands for it. */
sealed interface DirSign {
    /** An arrow; [deg] clockwise from up. */
    data class Arrow(val deg: Float) : DirSign
    /** A line with an arrow at both ends; [deg] of one of them. */
    data class Both(val deg: Float) : DirSign
    data object All : DirSign
    data object Corners : DirSign
    data object Middle : DirSign
    data object Random : DirSign
    data object None : DirSign
    /** Any angle, set by a slider of its own. */
    data object Free : DirSign
}

/** Reads the settings whose options are directions or sides ("Up", "From the left", "Left → right"…), by their names. */
object Directions {
    const val FREE = "Free"

    /** Where the angle [key] of an effect points at 0: 0° = right, as most do; -90° = up, for the free ways of what rises and flies ([FreeDirection], [FLAME_DIR]). */
    fun zeroOf(key: String, effect: EffectType?): Float =
        if (key == FreeDirection.ANGLE || key == "rot" && effect != null && EffectSpecs.spec(effect).direction == FLAME_DIR) -90f else 0f

    private val SIDES = mapOf(
        "up" to 0f, "upward" to 0f, "top" to 0f, "above" to 0f, "rising" to 0f,
        "right" to 90f, "down" to 180f, "downward" to 180f, "bottom" to 180f, "below" to 180f, "falling" to 180f, "left" to 270f,
        "top right" to 45f, "bottom right" to 135f, "bottom left" to 225f, "top left" to 315f,
        "up right" to 45f, "down right" to 135f, "down left" to 225f, "up left" to 315f,
    )
    private val OTHER: Map<String, DirSign> = buildMap {
        for (s in listOf("sideways", "horizontal", "horizontally", "side to side", "left and right", "left + right", "left / right", "across")) put(s, DirSign.Both(90f))
        for (s in listOf("up and down", "up / down", "vertical", "vertically", "top and bottom", "top + bottom", "top / bottom", "above and below")) put(s, DirSign.Both(0f))
        for (s in listOf("all", "all around", "all round", "all ways", "every way", "all over", "all edges", "all sides", "all four", "all four sides", "everywhere", "all at once", "all together")) put(s, DirSign.All)
        for (s in listOf("diagonal", "diagonally", "slanted")) put(s, DirSign.Both(45f))
        put("other diagonal", DirSign.Both(135f)); put("sides", DirSign.Both(90f))
        for (s in listOf("corners", "corners only")) put(s, DirSign.Corners)
        for (s in listOf("middle", "center", "center out", "middle out", "out from middle", "from middle", "from center")) put(s, DirSign.Middle)
        for (s in listOf("random", "at random")) put(s, DirSign.Random)
        for (s in listOf("none", "nowhere")) put(s, DirSign.None)
        for (s in listOf("free", "my own angle")) put(s, DirSign.Free)
    }
    private val BOTH = setOf("both", "both ways", "both sides", "both corners", "on both sides")
    private val RUN = Regex("(left|right|top|bottom) (?:to|→) (left|right|top|bottom)")

    /** The sign of the option [name], null = no direction. */
    fun sign(name: String): DirSign? {
        val s = name.lowercase().replace(Regex("\\bthe |\\s*\\(.*?\\)"), "").trim()
        RUN.matchEntire(s)?.let { m ->
            val to = SIDES.getValue(m.groupValues[2]); val from = SIDES.getValue(m.groupValues[1])
            return if (to != from && (to - from) % 180f == 0f) DirSign.Arrow(to) else null
        }
        OTHER[s]?.let { return it }
        // "from the bottom" (the order things happen in) runs up; "to the left", "on the left", "at the left": there
        if (s.startsWith("from ")) return SIDES[s.removePrefix("from ")]?.let { DirSign.Arrow((it + 180f) % 360f) }
        return SIDES[s.replace(Regex("^(to|on|at|in) "), "").replace(" and ", " ")]?.let { DirSign.Arrow(it) }
    }

    private val known = java.util.concurrent.ConcurrentHashMap<List<String>, List<DirSign>>()

    /** The signs of [p]'s options when it is a direction setting (all have one, no two the same), else empty. */
    fun signs(p: ParamSpec): List<DirSign> {
        if (p.kind != ParamKind.CHOICE || p.pick != null || p.options.size < 2) return emptyList()
        return known.getOrPut(p.options) {
            // "Both" is both of the sides there are, or every way when those are two-way themselves
            val sides = p.options.mapNotNull { (sign(it) as? DirSign.Arrow)?.deg }
            val both = when { sides.isEmpty() -> DirSign.All; sides.all { it % 180f == 90f } -> DirSign.Both(90f); sides.all { it % 180f == 0f } -> DirSign.Both(0f); else -> DirSign.All }
            val l = p.options.mapNotNull { o -> if (o.lowercase() in BOTH) both else sign(o) }
            if (l.size != p.options.size || l.toSet().size != l.size || l.none { it is DirSign.Arrow || it is DirSign.Both }) emptyList() else l
        }
    }
}
