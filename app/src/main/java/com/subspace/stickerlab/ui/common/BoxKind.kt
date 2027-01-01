package com.subspace.stickerlab.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** What a setting changes, by a color that is the same everywhere: its box and the group around it. Its pictures are white, with one
 * light tone of it ([mark]) for what stands beside the thing itself. */
internal enum class BoxKind(val color: Color, val mark: Color) {
    /** Size, place, turn and form. */
    TRANSFORM(Color(0xFF45BFD9), Color(0xFF9BE2EF)),
    /** Colors, light, softness and texture. */
    COLOR(Color(0xFFDD7FB2), Color(0xFFF0B4D3)),
    /** Speed, repeats, parts of the loop. */
    TIME(Color(0xFFD6A650), Color(0xFFEBCB91)),
    /** How many or how much, and what is none of the others. */
    AMOUNT(Color(0xFF9BA4B8), Color(0xFFBFC8DA));

    companion object {
        /** What stands on a ground in one of these colors. */
        val INK = Color(0xFF14161C)

        /** As [of], for a slider called [label]: some words say more than the picture. */
        fun of(pic: BubblePic, label: String): BoxKind = if (pic == BubblePic.SHAKE && ROUGH in label.lowercase() || label == WATER_LEVEL) TRANSFORM else if (label == "Stop-motion") TIME else of(pic)

        fun of(pic: BubblePic): BoxKind = when (pic) {
            BubblePic.SIZE, BubblePic.SHRINKS, BubblePic.DISTANCE, BubblePic.ANGLE, BubblePic.MOVE_X, BubblePic.MOVE_Y, BubblePic.SQUISH, BubblePic.POINTS, BubblePic.DEPTH, BubblePic.HEIGHT, BubblePic.WIDTH,
            BubblePic.TURBULENCE, BubblePic.EDDY, BubblePic.WATERFALL, BubblePic.FALL_WIDE, BubblePic.POOL, BubblePic.SPLASH, BubblePic.SPRAY, BubblePic.FOAM, BubblePic.HONEY, BubblePic.BUBBLE_SIZE, BubblePic.BUBBLE_MIX,
            BubblePic.BUBBLE_WOBBLE, BubblePic.WAVE_HIGH, BubblePic.WAVE_MANY, BubblePic.WAVE_SECOND, BubblePic.TILT, BubblePic.TWIST, BubblePic.CORNERS, BubblePic.SPACING, BubblePic.SPREAD, BubblePic.BEND, BubblePic.WAVE, BubblePic.LINE, BubblePic.LINE_LONG, BubblePic.OUTLINE, BubblePic.LAYERS, BubblePic.MIRROR,
            BubblePic.PERSPECTIVE, BubblePic.FOLD, BubblePic.GROW, BubblePic.MARGIN, BubblePic.OPEN, BubblePic.CUT, BubblePic.BUMPS, BubblePic.REACH, BubblePic.AT_HEIGHT, BubblePic.HORIZON, BubblePic.FOOT, BubblePic.NARROWS, BubblePic.PER_SIZE, BubblePic.PER_SMALLER, BubblePic.PER_TURN, BubblePic.PER_STEP, BubblePic.PER_DEPTH -> TRANSFORM
            BubblePic.TURNS, BubblePic.SPEED, BubblePic.TRAIL, BubblePic.TIME, BubblePic.BOUNCE, BubblePic.FALL, BubblePic.CYCLES, BubblePic.SPAN, BubblePic.REST, BubblePic.SHAKE, BubblePic.DAMP -> TIME
            BubblePic.PLAIN, BubblePic.BUBBLES, BubblePic.COPIES, BubblePic.DENSITY, BubblePic.SEED, BubblePic.STEPS, BubblePic.CELLS, BubblePic.DASHES, BubblePic.BRANCH,
            BubblePic.BANDS, BubblePic.ARMS, BubblePic.RAYS, BubblePic.PETALS, BubblePic.RINGS, BubblePic.SIDES -> AMOUNT
            else -> COLOR
        }
    }
}

/** How high it stands, not how wet it is. */
private const val WATER_LEVEL = "Water level"

private val ROUGH = Regex("jag|rough|uneven|crook")

/** The picture of a slider; whole numbers that go below 0 ([signed]) and are called waves are how often they run, and which way. */
internal fun boxPic(label: String, format: String, whole: Boolean, signed: Boolean): BubblePic = if (label == WATER_LEVEL) BubblePic.FILL else bubblePicOf(label, format, whole).let { if (it == BubblePic.WAVE && whole && signed) BubblePic.CYCLES else it }

private val COLOR_NAME = Regex("colou?r|rainbow|gradient|blend|light|shad|glow|textur|fill")
private val TIME_NAME = Regex("loop|cycle|time|moment|moves?\\b|sweep|play|\\bruns?\\b|flicker|back and forth")
private val FORM_NAME = Regex("shape|corner|side|direction|axis|place|line lies|mirror|flip|position|follow|align|where")

/** What a switch or a choice called [label] changes: its words, else what a slider of that name would. */
internal fun kindOf(label: String): BoxKind {
    val l = label.lowercase()
    return when { TIME_NAME in l -> BoxKind.TIME; COLOR_NAME in l -> BoxKind.COLOR; FORM_NAME in l -> BoxKind.TRANSFORM; else -> BoxKind.of(bubblePicOf(label, "", false)) }
}

/** So large that the longest word of [text] fits in a cell of the grid. */
internal fun wordSize(text: String): TextUnit = text.split(' ', '-').maxOf { it.length }.let { if (it > 9) 7.5.sp else if (it > 7) 8.5.sp else 9.5.sp }
