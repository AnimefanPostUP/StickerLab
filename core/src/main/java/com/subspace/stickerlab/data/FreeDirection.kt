package com.subspace.stickerlab.data

import com.subspace.stickerlab.data.EffectType.*
import java.util.EnumMap
import kotlin.math.abs

/**
 * A "Free" option with an angle of its own at the end of a direction setting, for effects that blow, run, pour, shine or
 * open from a side. The effect is drawn in one of its own directions and turned from there to the angle
 * ([com.subspace.stickerlab.anim.drawFree]; letters: only their way is turned). Not for things drawn to be seen upright (signs, bubbles, trains):
 * they would lie on their side.
 */
object FreeDirection {
    const val ANGLE = "freeAngle"

    private val of: Map<EffectType, String> = buildMap {
        fun all(key: String, vararg t: EffectType) = t.forEach { put(it, key) }
        // things that fly, fall or blow across the frame
        all("dir", CONFETTI, GLITTER_RAIN, PAPER_PLANES, CODE_RAIN, SANDSTORM, DANDELION_SEEDS, BIRDS_FLYING, FISH_SCHOOL, EMBER_STORM, FLYING_DEBRIS, PAPER_STORM, ASTEROID_BELT, COMET_FLYBY, METEOR_SHOWER, EXHAUST_PUFFS, BAT_COLONY, MURMURATION)
        all("way", FOG_ROLLING, AUTUMN_DRIFT, POLLEN_HAZE, DIGITAL_RAIN_HEAVY, STINK_LINES, BACKLIT_SMOKE, SUN_GLADE, GLYPH_HALO, ZODIACAL_LIGHT, MELTED_EDGE, DRIP_LIGHT)
        all("side", WIND_SWIRLS)
        all("edge", SOLAR_FLARE_ARC)
        // light from a side
        all("from", FIRELIGHT, UNDERLIGHT, TV_GLOW, SEARCHLIGHTS, LASER_FAN, LASER_SHEET, LASER_SCISSORS, LASER_STROBE, PETRIFY, CARAMEL_DRIP)
        all("side", WELDING, FRIDGE_LIGHT, AQUARIUM_GLOW, CATHEDRAL_SHAFT)
        all("dir", LIMINAL_FLUORESCENT, COPIER_SCAN, LASER_BODY_SCAN, LASER_BLAST, COMET_TAIL)
        // what runs over the picture, bends or tears it
        all("dir", DRIP, WET_GLOSS, RAIN_WASH, SCAN_GLITCH, COLOR_DRIP_DOWN, BLEED_UP, GREEN_PHOSPHOR, VECTOR_DISPLAY, MELT_AWAY, PIXEL_SORT, BLOCK_GLITCH, SCREEN_TEAR, V_ROLL)
        all("axis", HEAT_HAZE, LIQUID_WOBBLE)
        all("fixed", JELLO, WIND_BLOW)
        all("pole", WAVING_FLAG); all("pin", CORNER_FLUTTER); all("lay", SCALES); all("side", WATER_REFLECT_RIPPLE)
        // copies on the move
        all("dir", PARADE, FLOATING_COPIES, TUMBLE_COPIES); all("side", CONGA_LINE)
        // in and out
        all("from", UNFOLD, RUBBER_SNAP_IN, WIRE_TO_SOLID)
        all("fromBottom", BRICK_WIPE, SUNRISE_WIPE, WATER_FILL_REVEAL, SAND_POUR_REVEAL, TETRIS_DROP)
        all("fromTop", WET_PAINT_REVEAL, ZIPPER_OPEN, DATA_STREAM_IN, SCANLINE_FILL, PIXEL_RAIN_REVEAL, INTERLACED_LOAD, TELEPORT_BEAM, LENS_WIPE_SMEAR)
        all("fromLeft", LEAF_FALL_REVEAL, DOMINO_CASCADE)
        all("dir", WHIP_CUT_LEFT, SLOT_SPIN, PIXEL_SORT_RESOLVE); all("to", BLINDS_PULL, GARAGE_DOOR, CYL_UNROLL); all("spine", PAGE_TURN_BOOK)
        // letters
        all("from", TEXT_DROP, TEXT_SCATTER, TEXT_ROLL_IN, TEXT_ELASTIC_IN, TEXT_BOUNCE_IN)
    }
    val types: Set<EffectType> get() = of.keys

    private class Dir(val key: String, val free: Int, val signs: List<DirSign>)
    private val dirs = EnumMap<EffectType, Dir>(EffectType::class.java)

    fun extend(s: EffectSpec): EffectSpec {
        val key = of[s.type] ?: return s
        val p = s.params.first { it.key == key }
        val signs = Directions.signs(p)
        check(signs.isNotEmpty() && DirSign.Free !in signs) { "${s.type}.$key is no direction: ${p.options}" }
        val free = p.options.size
        dirs[s.type] = Dir(key, free, signs)
        val angle = ParamSpec(ANGLE, "Angle", -180f, 180f, 45f, ParamKind.FLOAT, track = TrackHint.ANGLE, format = "%.0f°", visible = { k -> Math.round(k(key)) == free })
        return s.copy(params = s.params.flatMap { if (it.key == key) listOf(it.copy(options = it.options + Directions.FREE, max = free.toFloat()), angle) else listOf(it) })
    }

    /** Whether [m] goes a free way. Cheap: asked for every effect of every frame. */
    fun on(m: Effect): Boolean {
        if (m.params.isEmpty()) return false
        val d = dirs[m.type] ?: return false
        return Math.round(m.params[d.key] ?: return false) == d.free
    }

    /** [m] in one of its own directions, and how far that is to be turned (degrees, clockwise); null = its direction is not free. */
    fun parts(m: Effect): Pair<Effect, Float>? {
        if (!on(m)) return null
        val d = dirs.getValue(m.type)
        // clockwise from up, like the arrows
        val to = m.p(ANGLE)
        fun turn(from: Float) = ((to - from) % 360f + 540f) % 360f - 180f
        val arrows = d.signs.withIndex().filter { it.value is DirSign.Arrow }
        // with one way and its opposite the nearer one (birds turned half round would fly on their backs), else always
        // the same one: the picture turns evenly while the angle moves
        val best = when {
            arrows.isEmpty() -> d.signs.withIndex().first { it.value is DirSign.Both }
            arrows.size == 2 && opposite(arrows[0].value, arrows[1].value) -> arrows.minBy { abs(turn((it.value as DirSign.Arrow).deg)) }
            else -> arrows.first()
        }
        val deg = when (val s = best.value) { is DirSign.Arrow -> s.deg; is DirSign.Both -> s.deg; else -> 0f }
        return m.copy(params = m.params + (d.key to best.index.toFloat())) to turn(deg)
    }

    private fun opposite(a: DirSign, b: DirSign) = a is DirSign.Arrow && b is DirSign.Arrow && abs(abs(a.deg - b.deg) - 180f) < 1f
}
