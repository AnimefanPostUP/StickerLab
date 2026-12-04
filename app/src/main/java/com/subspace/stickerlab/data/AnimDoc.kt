package com.subspace.stickerlab.data

import kotlinx.serialization.Serializable

/**
 * One animated effect. Every effect repeats a whole number of times per loop ([speed]), so the
 * GIF always loops seamlessly. [amount] and [extra] mean something per effect (see the editor
 * labels); [speed] can be negative where a direction makes sense (spin, roll, rainbow).
 */
@Serializable
data class Fx(
    val on: Boolean = false,
    val amount: Float = 0.5f,
    val speed: Int = 1,
    val extra: Float = 0f,
)

/** Movement of the sticker. [on] switches the whole group (tap the open Motion tab). */
@Serializable
data class MotionSettings(
    val on: Boolean = true,
    /** amount = ease (0 = constant speed, 1 = pause between turns), speed = turns (±). */
    val spin: Fx = Fx(amount = 0f, speed = 1),
    /** speed = crossings of the frame (±, sign = direction), amount = hop. */
    val roll: Fx = Fx(amount = 0f, speed = 1),
    /** amount = angle (0..1 → 0..45°), speed = swings. */
    val wobble: Fx = Fx(amount = 0.35f, speed = 2),
    /** amount = height, speed = bounces, extra = squash on landing. */
    val bounce: Fx = Fx(amount = 0.45f, speed = 2, extra = 0.5f),
    /** amount = squeeze depth, speed = squeezes, extra = jelly (horizontal lag). */
    val squeeze: Fx = Fx(amount = 0.25f, speed = 2, extra = 0f),
    /** amount = size change, speed = beats, extra = heartbeat (0 = smooth, 1 = double beat). */
    val pulse: Fx = Fx(amount = 0.2f, speed = 2, extra = 0f),
    /** amount = strength, speed = jitter rate, extra = rotation shake. */
    val shake: Fx = Fx(amount = 0.3f, speed = 6, extra = 0.3f),
    /** amount = float height, speed = cycles, extra = sideways drift. */
    val hover: Fx = Fx(amount = 0.4f, speed = 1, extra = 0f),
    /** amount = ease, speed = flips (± axis direction). */
    val flip: Fx = Fx(amount = 0f, speed = 1),
)

/** Color filters, animated and static. */
@Serializable
data class ColorSettings(
    val on: Boolean = true,
    /** amount = strength, speed = full hue turns (±). */
    val hueCycle: Fx = Fx(amount = 1f, speed = 1),
    /** amount = strength, speed = passes (±), extra = band width (0 = narrow, 1 = wide). */
    val rainbow: Fx = Fx(amount = 0.7f, speed = 1, extra = 0.4f),
    val rainbowAngle: Float = 45f,
    /** amount = brightness of the flash, speed = flashes. */
    val strobe: Fx = Fx(amount = 0.6f, speed = 4),
    /** amount = strength, speed = pulses, color = [tintArgb]. */
    val tint: Fx = Fx(amount = 0.7f, speed = 2),
    val tintArgb: Int = 0xFFFF3B6B.toInt(),
    /** amount = strength, speed = flashes (whole color negative). */
    val invert: Fx = Fx(amount = 1f, speed = 2),
    /** Static adjustments (-1..1, 0 = unchanged). */
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
)

/**
 * Color key: pixels near [colorArgb] become transparent (e.g. StickerCreator's white border).
 * [contiguous] = only those connected to the outside, so white eyes etc. survive.
 */
@Serializable
data class KeySettings(
    val on: Boolean = false,
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val tolerance: Float = 0.25f,
    val softness: Float = 0.3f,
    val contiguous: Boolean = true,
    /** Keep only the key color instead (everything else is removed). */
    val invert: Boolean = false,
)

@Serializable
enum class Pattern(val label: String) {
    SOLID("Solid"),
    RAINBOW("Rainbow"),
    STRIPES("Stripes"),
    RAYS("Rays"),
    CHECKER("Checker"),
    DOTS("Dots"),
    FLASH("Flash"),
}

/** Where the backdrop pattern is shown. */
@Serializable
enum class PatternPlace(val label: String) {
    BEHIND("Behind"),
    INSIDE("Inside sticker"),
    KEYED("Keyed area"),
}

@Serializable
enum class PatternBlend(val label: String) {
    NORMAL("Normal"),
    COLOR("Color"),
    MULTIPLY("Multiply"),
    SCREEN("Screen"),
    OVERLAY("Overlay"),
}

/** An animated pattern behind the sticker, inside it, or in the keyed-out area (mask). */
@Serializable
data class BackdropSettings(
    val on: Boolean = false,
    val pattern: Pattern = Pattern.RAINBOW,
    val place: PatternPlace = PatternPlace.BEHIND,
    val blend: PatternBlend = PatternBlend.NORMAL,
    val colorA: Int = 0xFFFFD43B.toInt(),
    val colorB: Int = 0xFFFF4D8D.toInt(),
    /** Movements per loop (±). */
    val speed: Int = 1,
    /** 0 = small / many repeats, 1 = large. */
    val scale: Float = 0.5f,
    val angle: Float = 30f,
    val opacity: Float = 1f,
)

/** The GIF: size, timing and how transparency is written. */
@Serializable
data class OutputSettings(
    /** Square output edge in pixels. */
    val size: Int = 512,
    /** Sticker size relative to the frame (leaves room for the motion). */
    val stickerScale: Float = 0.72f,
    /** Frame delay in 1/100 s (GIF unit): 5 = 20 fps. */
    val delayCs: Int = 5,
    val frames: Int = 30,
    val transparent: Boolean = true,
    /** Background (not transparent) or edge blending color (transparent: GIF has no soft alpha). */
    val matteArgb: Int = 0xFFFFFFFF.toInt(),
    val dither: Boolean = false,
    val colors: Int = 256,
) {
    val fps: Float get() = 100f / delayCs
    val seconds: Float get() = frames * delayCs / 100f
}

@Serializable
data class AnimDoc(
    val motion: MotionSettings = MotionSettings(),
    val color: ColorSettings = ColorSettings(),
    val key: KeySettings = KeySettings(),
    val backdrop: BackdropSettings = BackdropSettings(),
    val output: OutputSettings = OutputSettings(),
) {
    /** The look without the output settings (what a preset carries). */
    fun look() = copy(output = OutputSettings())

    /** Applies the look of [preset]; output (size, timing) stays; the key only if the preset uses one. */
    fun withLook(preset: AnimDoc) = copy(
        motion = preset.motion,
        color = preset.color,
        backdrop = preset.backdrop,
        key = if (preset.key.on) preset.key else key,
    )

    companion object {
        /** A new project: a gentle bounce, so the first preview moves. */
        val NEW = AnimDoc(motion = MotionSettings(bounce = MotionSettings().bounce.copy(on = true)))
    }
}

/** Frame delays GIF players handle reliably (1/100 s); 1 cs is often clamped to 10. */
val GIF_DELAYS = listOf(2, 3, 4, 5, 6, 8, 10, 12, 15, 20)
val OUTPUT_SIZES = listOf(128, 256, 320, 384, 512, 640, 768, 1024)
