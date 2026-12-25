package com.subspace.stickerlab.data.variants

import com.subspace.stickerlab.data.FxFamily
import com.subspace.stickerlab.data.ModType.*
import com.subspace.stickerlab.data.family
import com.subspace.stickerlab.data.v

/** Letter animations and letter looks: only Text elements have them, so text types only go with text types. */
internal val textVariants: List<FxFamily> = listOf(
    family(
        TEXT_FADE,
        v("Random order", TEXT_FADE, "order" to 3),
        v("Blur in", TEXT_BLUR_IN),
        v("Grow in", TEXT_GROW_IN),
        v("Popcorn", TEXT_POPCORN),
        v("Fly in", TEXT_FLY_IN),
        v("Float away", TEXT_FLOAT_AWAY),
    ),
    family(
        TEXT_SLIDE_IN,
        v("From below", TEXT_SLIDE_IN, "angle" to 90),
        v("Roll in", TEXT_ROLL_IN),
        v("Elastic in", TEXT_ELASTIC_IN),
        v("Spiral in", TEXT_SPIRAL_IN),
        v("Swing in", TEXT_SWING_IN),
        v("Flip in", TEXT_FLIP_IN),
        v("Orbit & land", TEXT_ORBIT),
    ),
    family(
        TEXT_DROP,
        v("Bounce in", TEXT_BOUNCE_IN),
        v("Stomp in", TEXT_STOMP_IN),
        v("Letter rain", TEXT_RAIN),
        v("Fall apart", TEXT_FALL_APART),
    ),
    family(TEXT_SCATTER, v("Explode & return", TEXT_EXPLODE)),
    family(
        TEXT_SCRAMBLE,
        v("Binary", TEXT_SCRAMBLE, "chars" to 2),
        v("Katakana", TEXT_SCRAMBLE, "chars" to 3),
        v("Matrix", TEXT_MATRIX),
        v("Split-flap board", TEXT_FLAP),
        v("Slot machine", TEXT_SLOT),
    ),
    family(
        TEXT_TYPE,
        v("Word by word", TEXT_TYPE, "words" to 1),
        v("Block cursor", TEXT_TYPE, "cursorStyle" to 2),
        v("Words pop in", TEXT_WORDS),
        v("Popping keys", TEXT_TYPE, "pop" to 1),
    ),
    family(TEXT_KARAOKE, v("Marker highlight", TEXT_HIGHLIGHT), v("Chase lights", TEXT_CHASE)),
    family(
        TEXT_WAVE,
        v("Tilt wave", TEXT_TILT_WAVE),
        v("Bouncing row", TEXT_BOUNCE_ROW),
        v("Worm", TEXT_WORM),
        v("Seaweed sway", TEXT_SWAY),
    ),
    family(TEXT_POP, v("Size wave", TEXT_SIZE_WAVE), v("Dock magnify", TEXT_DOCK)),
    family(TEXT_JUMP, v("Dancing", TEXT_DANCE), v("Tumbling jump", TEXT_JUMP, "tilt" to 1)),
    family(TEXT_SHAKE, v("Hand-drawn boil", TEXT_BOIL)),
    family(TEXT_SWING, v("Hanging garland", TEXT_HANG)),
    family(TEXT_CIRCLE, v("Dizzy", TEXT_DIZZY)),
    family(TEXT_SPIN, v("Flipping cards", TEXT_FLIPPING)),
    family(
        TEXT_RAINBOW,
        v("Rainbow wave", TEXT_RAINBOW_WAVE),
        v("Disco", TEXT_DISCO),
    ),
    family(TEXT_TILES, v("Color blocks", TEXT_BLOCKS)),
    family(TEXT_NEON, v("Rainbow neon", TEXT_NEON_RAINBOW), v("Broken sign", TEXT_FLICKER)),
    family(TEXT_GLITCH, v("Scan bar", TEXT_SCANLINE)),
)
