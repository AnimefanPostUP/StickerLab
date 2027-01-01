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
    /** Pivot / center of the effect (default = the effect's own point, e.g. bottom center for wobble). */
    val anchor: AnchorRef = AnchorRef(),
    /** Motions: the speed curve (timing within each cycle or the loop). */
    val timing: TimeCurve = TimeCurve(),
    /** Motions: shifted later in the loop by this share of it (0..1; the loop stays seamless). */
    val offset: Float = 0f,
    /** How much of the motion's movement (its center moving) is applied (1 = all, 0 = none, 2 = double). */
    val wMove: Float = 1f,
    /** How much of its turning is applied. */
    val wRotate: Float = 1f,
    /** How much of its scaling (and squash / lean) is applied. */
    val wScale: Float = 1f,
    /**
     * Constrain: the target's point when the offset was set (element space, frame units), so the
     * element keeps its distance from it; [refSet] = an offset was set.
     */
    val refX: Float = 0f,
    val refY: Float = 0f,
    val refSet: Boolean = false,
    /**
     * More values by key: the settings of newer motions and the options added to older ones
     * (time window, stop-motion, axis, …). A missing key = the spec's default (see [MotionSpecs]).
     */
    val p: Map<String, Float> = emptyMap(),
) {
    /** All of the motion applied as it is. */
    val fullWeights get() = wMove == 1f && wRotate == 1f && wScale == 1f

    /** The value [key] of [p], or [def] when it was never set. */
    fun v(key: String, def: Float = 0f): Float = p[key] ?: def

    fun withP(key: String, value: Float): Fx = copy(p = p + (key to value))
}

/** Who a motion moves. */
@Serializable
enum class MotionTarget(val label: String) {
    /** Only this element; its children stay hooked onto its placement. */
    SELF("Self"),
    /** This element and everything inside it (like animating a parent's transform in Unity). The default. */
    WITH_CHILDREN("Self + Children"),
    /** Another element ([MotionSettings.targetId]) instead of this one. */
    OTHER("Target"),
}

/** How a motion combines with the motions above it (see [MotionSettings.components]). */
@Serializable
enum class MotionBlend(val label: String) {
    /** On top of the motions above it. */
    ADD("Additive"),
    /** Replaces the motions above it (they are ignored). */
    OVERWRITE("Overwrite"),
}

/** Which parts of a motion (move / rotate / scale) are passed on or taken over. */
@Serializable
data class MotionParts(val move: Boolean = true, val rotate: Boolean = true, val scale: Boolean = true) {
    val all get() = move && rotate && scale
    val none get() = !move && !rotate && !scale
    infix fun and(o: MotionParts) = MotionParts(move && o.move, rotate && o.rotate, scale && o.scale)
}

/** How a path or a recording plays within one cycle. */
@Serializable
enum class Playback(val label: String) {
    /** Back to the start at the end (a path closes to its first point, a recording blends back). */
    LOOP("Loop"),
    /** Forward, then backward. */
    PING_PONG("Ping-pong"),
    /** Forward, then jumps back to the start. */
    REPEAT("Repeat"),
}

/**
 * A point of a linear path: offset from the element's place in its parent's space (units of
 * [Transform.x] / [Transform.y]), with its rotation (degrees) and scale. [easeIn] / [easeOut] =
 * falloff of the movement into / out of the point (0 = linear, 1 = slow); [time] = weight of the
 * way from this point to the next one.
 */
@Serializable
data class PathPoint(
    val x: Float = 0f,
    val y: Float = 0f,
    val rotation: Float = 0f,
    val scale: Float = 1f,
    val easeIn: Float = 0.5f,
    val easeOut: Float = 0.5f,
    val time: Float = 1f,
    /**
     * Curved paths: the handle leaving this point (offset from it, parent units); the handle
     * reaching it is the mirror. 0 / 0 = automatic (a smooth curve through the neighbors).
     */
    val hx: Float = 0f,
    val hy: Float = 0f,
)

/** Linear Path: moves through [points], [repeats] cycles per loop. */
@Serializable
data class PathMotion(
    val on: Boolean = false,
    val points: List<PathPoint> = emptyList(),
    val playback: Playback = Playback.LOOP,
    val repeats: Int = 1,
    /** Speed curve of every cycle (or the loop). */
    val timing: TimeCurve = TimeCurve(),
    /** Shifted later in the loop by this share of it (0..1). */
    val offset: Float = 0f,
    /** Moves along smooth Bézier curves between the points (else straight lines). */
    val curved: Boolean = false,
) {
    val active get() = on && points.size >= 2
}

/** Recorded movement: offsets from the start (x, y pairs, parent units) evenly spread over one cycle. */
@Serializable
data class RecordedMotion(
    val on: Boolean = false,
    val xy: List<Float> = emptyList(),
    val playback: Playback = Playback.LOOP,
    val repeats: Int = 1,
    /** Speed curve of every cycle (or the loop). */
    val timing: TimeCurve = TimeCurve(),
    /** Shifted later in the loop by this share of it (0..1). */
    val offset: Float = 0f,
) {
    val active get() = on && xy.size >= 4
}

/** Movement of the image. [on] switches the whole group (tap the open Motion tab). */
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
    /** "Vine boom" zoom punch: amount = zoom, speed = punches, extra = shake after the hit. */
    val punch: Fx = Fx(amount = 0.5f, speed = 1, extra = 0.4f),
    /** Speed dash: rushes across the frame (wraps), amount = stretch, speed = dashes (± direction), extra = pause in the middle. */
    val dash: Fx = Fx(amount = 0.5f, speed = 1, extra = 0.5f),
    /** Orbit: circles around its anchor (or the rest position), amount = radius, speed = turns (±), extra = keep upright. */
    val orbit: Fx = Fx(amount = 0.4f, speed = 1, extra = 1f),
    /** Look at: turns to face its target (the anchor), amount = how much (0..1), extra = turn offset (degrees). */
    val lookAt: Fx = Fx(amount = 1f, speed = 1, extra = 0f),
    /** Swing: hangs from its top and swings like a pendulum, amount = angle, speed = swings, extra = snappy. */
    val swing: Fx = Fx(amount = 0.5f, speed = 1, extra = 0f),
    /** Jelly: wobbles by leaning (skew) over its base, amount = lean, speed = wobbles, extra = squash. */
    val jelly: Fx = Fx(amount = 0.4f, speed = 2, extra = 0.3f),
    /** Figure 8: loops along a figure eight, amount = size, speed = loops (±), extra = leans into the turns. */
    val figure8: Fx = Fx(amount = 0.4f, speed = 1, extra = 0.3f),
    /** Pop: pops in (overshooting), stays, shrinks away; amount = overshoot, speed = pops, extra = time shown. */
    val pop: Fx = Fx(amount = 0.5f, speed = 1, extra = 0.6f),
    /** Teleport: jumps to random places, amount = distance, speed = jumps, extra = glitch stretch on each jump. */
    val teleport: Fx = Fx(amount = 0.4f, speed = 4, extra = 0.5f),
    /**
     * Constrain: follows a target point (the anchor) and keeps the distance it had when the offset
     * was set ([Fx.refX] / [Fx.refY]); amount = influence, extra = how strongly it also leans along.
     */
    val constrain: Fx = Fx(amount = 1f, speed = 1, extra = 0f),
    /** Who this motion moves; null = [MotionTarget.WITH_CHILDREN]. */
    val target: MotionTarget? = null,
    /** [MotionTarget.OTHER]: the element moved instead. */
    val targetId: String = "",
    /** Special motion: a path through points. */
    val path: PathMotion = PathMotion(),
    /** Special motion: a recorded movement. */
    val recorded: RecordedMotion = RecordedMotion(),
    /**
     * The motions added as components, in the order they are applied ("bounce", …, "path",
     * "recorded"). Motions that are on but missing here follow in [DEFAULT_ORDER] (older files).
     */
    val order: List<String> = emptyList(),
    /** How each motion combines with the ones above it (missing = [MotionBlend.ADD]). */
    val blends: Map<String, MotionBlend> = emptyMap(),
    /** What children get of this element's motion (with Target "Self + Children"). */
    val passToChildren: MotionParts = MotionParts(),
    /** What this element takes over of its parent's motion. */
    val fromParent: MotionParts = MotionParts(),
    /** The motions added later ([MoreMotionSpecs]) by name; missing = their default (switched off). */
    val more: Map<String, Fx> = emptyMap(),
) {
    /** True when motion [name] (a standard motion, "path" or "recorded") is switched on. */
    fun isOn(name: String): Boolean = when (name) {
        "path" -> path.active
        "recorded" -> recorded.active
        else -> fx(name).on
    }

    /** True when [name] is a component: added (listed in [order]) or switched on. */
    fun has(name: String): Boolean = name in order || when (name) {
        "path" -> path.on
        "recorded" -> recorded.on
        else -> fx(name).on
    }

    /** The components in the order they are applied. */
    fun components(): List<String> = order.filter { it in ALL_NAMES }.distinct() + DEFAULT_ORDER.filter { it !in order && has(it) }

    fun blendOf(name: String): MotionBlend = blends[name] ?: MotionBlend.ADD

    /** The time offset of motion [name] (share of the loop). */
    fun offsetOf(name: String): Float = when (name) {
        "path" -> path.offset
        "recorded" -> recorded.offset
        else -> fx(name).offset
    }

    fun withOffset(name: String, v: Float): MotionSettings = when (name) {
        "path" -> copy(path = path.copy(offset = v))
        "recorded" -> copy(recorded = recorded.copy(offset = v))
        else -> withFx(name, fx(name).copy(offset = v))
    }

    /** Adds [name] as the last component (switched on). */
    fun added(name: String): MotionSettings = switched(name, true).copy(order = components().filter { it != name } + name)

    /** Motion [name] moving, turning and scaling as [p] says: a part switched off gets weight 0, one switched on counts again (paths have no parts). */
    fun withParts(name: String, p: MotionParts): MotionSettings {
        if (name == "path" || name == "recorded") return this
        fun w(on: Boolean, was: Float) = if (!on) 0f else if (was == 0f) 1f else was
        return fx(name).let { withFx(name, it.copy(wMove = w(p.move, it.wMove), wRotate = w(p.rotate, it.wRotate), wScale = w(p.scale, it.wScale))) }
    }

    /** Removes the component [name] (switched off). */
    fun removed(name: String): MotionSettings = switched(name, false).copy(order = components().filter { it != name }, blends = blends - name)

    /** With motion [name] as [other] has it, last in the order. */
    fun taking(name: String, other: MotionSettings): MotionSettings = when (name) {
        "path" -> copy(path = other.path)
        "recorded" -> copy(recorded = other.recorded)
        else -> withFx(name, other.fx(name))
    }.copy(order = components().filter { it != name } + name, blends = other.blends[name]?.let { blends + (name to it) } ?: (blends - name))

    /** Moves component [name] one step ([up] = earlier). */
    fun moved(name: String, up: Boolean): MotionSettings {
        val list = components().toMutableList()
        val i = list.indexOf(name)
        val j = if (up) i - 1 else i + 1
        if (i < 0 || j !in list.indices) return this
        list[i] = list[j]; list[j] = name
        return copy(order = list)
    }

    /** [name] to the start ([up]) or the end of the order. */
    fun movedToEnd(name: String, up: Boolean): MotionSettings {
        val list = components().toMutableList()
        if (!list.remove(name)) return this
        if (up) list.add(0, name) else list.add(name)
        return copy(order = list)
    }

    fun switched(name: String, on: Boolean): MotionSettings = when (name) {
        "path" -> copy(path = path.copy(on = on))
        "recorded" -> copy(recorded = recorded.copy(on = on))
        else -> withFx(name, fx(name).copy(on = on))
    }

    /** Every effect with its name (stable keys used by links, clipboard and the editor). */
    fun all(): List<Pair<String, Fx>> = FX_NAMES.map { it to fx(it) }

    fun fx(name: String): Fx = when (name) {
        "spin" -> spin; "roll" -> roll; "wobble" -> wobble; "bounce" -> bounce; "squeeze" -> squeeze
        "pulse" -> pulse; "shake" -> shake; "hover" -> hover; "flip" -> flip; "punch" -> punch
        "dash" -> dash; "orbit" -> orbit; "lookAt" -> lookAt
        "swing" -> swing; "jelly" -> jelly; "figure8" -> figure8; "pop" -> pop; "teleport" -> teleport
        "constrain" -> constrain
        else -> more[name] ?: MoreMotionSpecs.defaultOf(name) ?: Fx()
    }

    fun withFx(name: String, f: Fx): MotionSettings = when (name) {
        "spin" -> copy(spin = f); "roll" -> copy(roll = f); "wobble" -> copy(wobble = f); "bounce" -> copy(bounce = f)
        "squeeze" -> copy(squeeze = f); "pulse" -> copy(pulse = f); "shake" -> copy(shake = f); "hover" -> copy(hover = f)
        "flip" -> copy(flip = f); "punch" -> copy(punch = f); "dash" -> copy(dash = f); "orbit" -> copy(orbit = f)
        "lookAt" -> copy(lookAt = f)
        "swing" -> copy(swing = f); "jelly" -> copy(jelly = f); "figure8" -> copy(figure8 = f); "pop" -> copy(pop = f); "teleport" -> copy(teleport = f)
        "constrain" -> copy(constrain = f)
        else -> if (MoreMotionSpecs.defaultOf(name) != null) copy(more = more + (name to f)) else this
    }

    /** True when any effect moves the image. */
    val anyOn: Boolean get() = on && (FX_NAMES.any { fx(it).on } || path.active || recorded.active)

    companion object {
        val FX_NAMES = listOf(
            "bounce", "squeeze", "wobble", "spin", "roll", "pulse", "shake", "hover", "flip", "punch", "dash", "orbit", "lookAt",
            "swing", "jelly", "figure8", "pop", "teleport", "constrain",
        ) + MoreMotionSpecs.NAMES
        /** The order motions were applied in before they became components (scale, then turns, then moves). */
        val DEFAULT_ORDER = listOf(
            "bounce", "squeeze", "pulse", "flip", "wobble", "spin", "shake", "roll", "hover", "punch", "dash", "orbit", "lookAt",
            "pop", "jelly", "swing", "figure8", "teleport", "path", "recorded", "constrain",
        ) + MoreMotionSpecs.NAMES
        val ALL_NAMES = DEFAULT_ORDER.toSet()
    }
}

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
    INSIDE("Inside the image"),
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

/** An animated pattern behind the image, inside it, or in the keyed-out area (mask). */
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
    /** Image size relative to the frame (leaves room for the motion). */
    val stickerScale: Float = 0.72f,
    /** Frame delay in 1/100 s (GIF unit): 5 = 20 fps. */
    val delayCs: Int = 5,
    val frames: Int = 30,
    val transparent: Boolean = true,
    /** Background (not transparent) or edge blending color (transparent: GIF has no soft alpha). */
    val matteArgb: Int = 0xFFFFFFFF.toInt(),
    val dither: Boolean = false,
    val colors: Int = 256,
    /** The one lock of projects from before there could be two ([locks]). */
    val lock: TimingLock = TimingLock.RATE,
    /** Which of frames, frame rate and length stay when another one is changed: up to two, the last one locked last (null = as [lock] says: [held]). */
    val locks: List<TimingLock>? = null,
    /** The length kept while it is [lock]ed (1/100 s; 0 = [frames] × [delayCs]). */
    val lengthCs: Int = 0,
    /** Animated WebP quality: 0..99 lossy, 100 lossless. */
    val webpQuality: Int = 85,
    /**
     * Alpha clip per export format (transparent exports only): pixels below [clipAt] alpha become
     * fully transparent, the others opaque ([clipHardness] 1 = hard; less = a soft ramp around it).
     * GIF: off = its own fixed cut at 50 %.
     */
    val clipGif: Boolean = true,
    /** GIF: half transparent parts become a pattern of solid and empty pixels (instead of the alpha clip). */
    val gifSoft: Boolean = false,
    val gifDots: com.subspace.stickerlab.gif.DotPattern = com.subspace.stickerlab.gif.DotPattern.FINE,
    /** Pixels per dot of [gifDots] (1..4). */
    val gifDotSize: Int = 1,
    val clipWebp: Boolean = false,
    val clipPng: Boolean = false,
    /** Alpha where the clip cuts (0..1). */
    val clipAt: Float = 0.5f,
    /** 1 = hard (each pixel on or off); 0 = the softest ramp around [clipAt]. */
    val clipHardness: Float = 1f,
    /**
     * Frame rate unlocked from GIF's 1/100 s delays: [freeFps] (up to [MAX_FREE_FPS]) is used by the
     * preview, WebP and video; GIF keeps [delayCs], the nearest delay it can do. Also allows up to
     * [MAX_FREE_FRAMES] frames.
     */
    val fpsUnlocked: Boolean = false,
    /** Frames per second while [fpsUnlocked]. */
    val freeFps: Int = 60,
    /**
     * Frames added to (or taken from) the count that was set, so that spritesheets and [frameStep] come out even
     * ([FrameFit]): [frames] is with them, [ownFrames] what was set. The loop keeps the length of [ownFrames].
     */
    val fitAdd: Int = 0,
    /** Whether spritesheets fit the frame count to them. */
    val fitSheets: Boolean = true,
    /** The frame count is a multiple of this (1 = any). */
    val frameStep: Int = 1,
) {
    /** The frames as set, without [fitAdd]. */
    val ownFrames: Int get() = (frames - fitAdd).coerceAtLeast(1)
    /** The settings without [fitAdd]: what a change of the timing starts from. */
    fun unfitted(): OutputSettings = if (fitAdd == 0) this else copy(frames = ownFrames, fitAdd = 0)
    private val ownFps: Float get() = if (fpsUnlocked) freeFps.coerceIn(MIN_FREE_FPS, MAX_FREE_FPS).toFloat() else 100f / delayCs

    /**
     * Applies the alpha clip to [px] (unpremultiplied ARGB) in place: below [clipAt] transparent,
     * above it opaque, with a ramp as wide as [clipHardness] leaves.
     */
    fun alphaClip(px: IntArray) {
        val map = alphaClipMap()
        for (k in px.indices) {
            val c = px[k]
            val na = map[c ushr 24]
            px[k] = if (na == 0) 0 else (na shl 24) or (c and 0xFFFFFF)
        }
    }

    /** The new alpha per alpha value (0..255) of [alphaClip]. */
    fun alphaClipMap(): IntArray {
        val t = clipAt.coerceIn(0.002f, 1f) * 255f
        val half = (1f - clipHardness.coerceIn(0f, 1f)) * 0.5f * 255f / 2f
        val lo = t - half; val hi = t + half
        return IntArray(256) { ai ->
            val a = ai.toFloat()
            when {
                hi - lo < 1f -> if (a >= t) 255 else 0
                a <= lo -> 0
                a >= hi -> 255
                else -> { val f = (a - lo) / (hi - lo); (f * f * (3f - 2f * f) * 255f + 0.5f).toInt() }
            }
        }
    }

    /** Frames a second as they are shown ([fitAdd] changes it a little: the length stays). */
    val fps: Float get() = if (fitAdd == 0) ownFps else ownFps * frames / ownFrames
    /** The most frames allowed: more while the frame rate is unlocked. */
    val maxFrames: Int get() = if (fpsUnlocked) MAX_FREE_FRAMES else MAX_FRAMES
    /** How long one frame is shown (ms). */
    val frameMs: Float get() = 1000f / fps
    val seconds: Float get() = frames / fps
    /** The actual length (1/100 s). */
    val actualCs: Int get() = if (fpsUnlocked) Math.round(seconds * 100f) else ownFrames * delayCs
    /** The locked ones. The frame rate alone was only what it began with: there the length is locked too, as by default. */
    val held: List<TimingLock> get() = locks ?: if (lock == TimingLock.RATE) listOf(TimingLock.LENGTH, TimingLock.RATE) else listOf(lock)
    /** [l] is what the other two, both locked, make of it: it cannot be set. */
    fun follows(l: TimingLock): Boolean = held.size > 1 && l !in held
    /** The length aimed at (1/100 s): the locked one, else the actual one. */
    val targetCs: Int get() = if (TimingLock.LENGTH in held && lengthCs > 0) lengthCs else actualCs

    /** The delay of frame [i] in whole ms, spread so the loop keeps its exact length (WebP). */
    fun frameMsAt(i: Int): Int = (Math.round((i + 1) * frameMs) - Math.round(i * frameMs)).coerceAtLeast(1)

    /** The delay of frame [i] in 1/100 s for a GIF: [delayCs], or spread so the loop keeps its length ([fitAdd]). */
    fun frameCsAt(i: Int): Int =
        if (fitAdd == 0) delayCs else (Math.round((i + 1) * actualCs / frames.toFloat()) - Math.round(i * actualCs / frames.toFloat())).coerceAtLeast(MIN_DELAY_CS)

    /**
     * Twice the frames in the same time, for an export: as many as the format takes, up to [MAX_FREE_FPS] a second or what a
     * GIF's delays allow ([gif]). The length stays ([fitAdd]). The same settings when there is no room for more.
     */
    fun doubled(gif: Boolean): OutputSettings {
        // (a GIF plays at its own delays, whatever the unlocked rate)
        val o = if (gif && fpsUnlocked && fitAdd == 0) copy(fpsUnlocked = false) else this
        val most = if (gif) o.actualCs / MIN_DELAY_CS else (MAX_FREE_FPS * o.seconds + 0.01f).toInt()
        val n = minOf(o.frames * 2, most)
        return if (n <= o.frames) this else o.copy(frames = n, fitAdd = n - o.ownFrames)
    }

    /** Frames a second in an export: a GIF's follow its delays ([gif]). */
    fun exportFps(gif: Boolean): Float = if (gif && fpsUnlocked && fitAdd == 0) 100f / delayCs else fps

    /** With frames, frame rate and length as [o] has them. */
    fun timedAs(o: OutputSettings) = copy(frames = o.frames, delayCs = o.delayCs, freeFps = o.freeFps, lengthCs = o.lengthCs)

    /** Only [l] locked (the length as it is now, when it is the length). */
    fun locked(vararg l: TimingLock) = copy(lock = l.lastOrNull() ?: lock, locks = l.toList(), lengthCs = if (TimingLock.LENGTH in l) targetCs else 0)

    /** [l] locked too, or no more. Of three the one locked first goes. */
    fun toggled(l: TimingLock) = locked(*(if (l in held) held - l else (held + l).takeLast(2)).toTypedArray())

    /** The frame rate unlocked ([on]) or back on GIF delays, keeping it as close as each allows. */
    fun withUnlocked(on: Boolean): OutputSettings {
        if (on == fpsUnlocked) return this
        if (fitAdd != 0) return unfitted().withUnlocked(on)
        val keep = targetCs
        val next = if (on) copy(fpsUnlocked = true, freeFps = Math.round(100f / delayCs).coerceIn(MIN_FREE_FPS, MAX_FREE_FPS))
        else copy(fpsUnlocked = false, delayCs = delayForFps(fps), frames = frames.coerceAtMost(MAX_FRAMES))
        return when {
            TimingLock.LENGTH !in held -> next
            TimingLock.FRAMES in held -> next.rateFor(keep)
            else -> next.framesOver(keep)
        }
    }

    /** The frames and the frame rate that make [cs], with the one (as it is) or the other changed. */
    private fun framesOver(cs: Int) = copy(frames = if (fpsUnlocked) framesForFps(cs, freeFps) else framesFor(cs, delayCs)).aim(cs)
    private fun rateFor(cs: Int) = (if (fpsUnlocked) rate(fpsFor(cs, frames)) else copy(delayCs = delayFor(cs, frames))).aim(cs)
    private fun aim(cs: Int) = copy(lengthCs = if (TimingLock.LENGTH in held) cs.coerceAtLeast(1) else 0)
    private fun rate(fps: Int) = fps.coerceIn(MIN_FREE_FPS, MAX_FREE_FPS).let { copy(freeFps = it, delayCs = delayForFps(it.toFloat())) }
    private fun count(n: Float) = copy(frames = Math.round(n).coerceIn(MIN_FRAMES, maxFrames))
    /** [k] times the frame rate, as near as it gets. */
    private fun faster(k: Float) = if (fpsUnlocked) rate(Math.round(freeFps * k)) else copy(delayCs = Math.round(delayCs / k).coerceIn(MIN_DELAY_CS, MAX_DELAY_CS))

    /*
     * One of the three is set ([withFps] / [withDelay], [withFrames], [withLength]). Of the other two the locked one stays and the
     * other follows; with none of them locked both change by the same share (√ of what the first one did); with both locked it
     * cannot be set ([follows]).
     */

    /** [p] frames per second (unlocked rate). */
    fun withFps(p: Int): OutputSettings {
        if (fitAdd != 0) return unfitted().withFps(p)
        return paced(rate(p), p.coerceIn(MIN_FREE_FPS, MAX_FREE_FPS) / freeFps.toFloat())
    }

    /** A delay of [d] (1/100 s). */
    fun withDelay(d: Int): OutputSettings {
        if (fitAdd != 0) return unfitted().withDelay(d)
        val dc = d.coerceIn(MIN_DELAY_CS, MAX_DELAY_CS)
        return paced(copy(delayCs = dc), delayCs / dc.toFloat())
    }

    /** [next] = this at another frame rate, [k] times as fast: what becomes of the frames and the length. */
    private fun paced(next: OutputSettings, k: Float): OutputSettings {
        val length = TimingLock.LENGTH in held; val count = TimingLock.FRAMES in held
        return when {
            length && count -> this
            length -> next.framesOver(targetCs)
            count -> next
            else -> next.count(frames * kotlin.math.sqrt(k))
        }
    }

    /** [n] frames (the frame rate only as close as whole 1/100 s delays get). */
    fun withFrames(n: Int): OutputSettings {
        if (fitAdd != 0) return unfitted().withFrames(n)
        val length = TimingLock.LENGTH in held; val pace = TimingLock.RATE in held
        val next = count(n.toFloat())
        return when {
            length && pace -> this
            length -> next.rateFor(targetCs)
            pace -> next
            else -> next.faster(kotlin.math.sqrt(next.frames / frames.toFloat()))
        }
    }

    /** A length of [cs] (1/100 s). */
    fun withLength(cs: Int): OutputSettings {
        if (fitAdd != 0) return unfitted().withLength(cs)
        val count = TimingLock.FRAMES in held; val pace = TimingLock.RATE in held
        if (count && pace) return this
        if (pace) return framesOver(cs)
        if (count) return rateFor(cs)
        // (a longer one: more frames, and each shown longer)
        val next = faster(1f / kotlin.math.sqrt(cs.coerceAtLeast(1) / targetCs.coerceAtLeast(1).toFloat())).framesOver(cs)
        // as many frames as there can be: the rest is the frame rate's
        return if (next.frames == MIN_FRAMES || next.frames == next.maxFrames) next.rateFor(cs) else next
    }

    companion object {
        const val MIN_FRAMES = 6
        const val MAX_FRAMES = 128
        /** Shortest delay GIF players show reliably (1 cs is often clamped to 10). */
        const val MIN_DELAY_CS = 2
        const val MAX_DELAY_CS = 20
        /** Unlocked frame rate range (fps): WebP and video only. */
        const val MIN_FREE_FPS = 5
        const val MAX_FREE_FPS = 120
        /** Most frames while the frame rate is unlocked. */
        const val MAX_FREE_FRAMES = 1200

        /** The GIF delay nearest to [fps] frames per second. */
        fun delayForFps(fps: Float): Int = Math.round(100f / fps.coerceAtLeast(1f)).coerceIn(MIN_DELAY_CS, MAX_DELAY_CS)

        fun fpsFor(lengthCs: Int, frames: Int): Int =
            Math.round(frames * 100f / lengthCs.coerceAtLeast(1)).coerceIn(MIN_FREE_FPS, MAX_FREE_FPS)

        fun framesForFps(lengthCs: Int, fps: Int): Int =
            Math.round(lengthCs * fps / 100f).coerceIn(MIN_FRAMES, MAX_FREE_FRAMES)

        fun delayFor(lengthCs: Int, frames: Int): Int =
            Math.round(lengthCs / frames.coerceAtLeast(1).toFloat()).coerceIn(MIN_DELAY_CS, MAX_DELAY_CS)

        fun framesFor(lengthCs: Int, delayCs: Int): Int =
            Math.round(lengthCs / delayCs.coerceAtLeast(1).toFloat()).coerceIn(MIN_FRAMES, MAX_FRAMES)
    }
}

/** The timing values that can stay put ([OutputSettings.locks]). */
@Serializable
enum class TimingLock { FRAMES, RATE, LENGTH }

/**
 * The animation: a scene of [elements] (images, particle systems, groups) with named
 * [anchors], property [links], the scene [backdrop] (behind everything) and the [output].
 *
 * Version 1 documents (one image; [motion], [color], [key] and an inside / keyed [backdrop]
 * at the top level) are upgraded by [Migration.upgrade]; those fields stay only to read old
 * projects and the built-in presets.
 */
/**
 * A bone system's pose set from outside (the Bone Editor's live physics): per tree bone of
 * [elementId]'s bone system its turn (degrees) and its stretch (0 = its length), and the net over it ([grid]). Compared by identity.
 */
class LivePose(val elementId: String, val angles: FloatArray, val stretch: FloatArray, val grid: com.subspace.stickerlab.anim.GridNow? = null)

/**
 * A marker: a named moment of the loop ([time] 0..1) marking an important time range while animating.
 * The timeline colors the range from it to the next marker (round the loop) in [color]; the curve
 * editors draw it as a line with its name and the curve's value there, unless [on] is off.
 * (Not an animation keyframe: those belong to bones, see [BoneKey].)
 */
@Serializable
data class TimeMarker(
    val id: String = Ids.new("key"),
    val name: String = "Marker",
    val time: Float = 0f,
    val color: Int = KEY_COLORS[0],
    val on: Boolean = true,
) {
    companion object {
        /** The colors new markers take in turn. */
        val KEY_COLORS = listOf(0xFFFFB300.toInt(), 0xFF26C6DA.toInt(), 0xFFAB47BC.toInt(), 0xFF66BB6A.toInt(), 0xFFEF5350.toInt(), 0xFF5C6BC0.toInt())

        /**
         * The marker whose range [t] is in: the last one at or before it, else (before the first) the
         * last one of the loop, whose range runs round into the start. Null = no markers.
         */
        fun rangeAt(keys: List<TimeMarker>, t: Float): TimeMarker? {
            if (keys.isEmpty()) return null
            val sorted = keys.sortedBy { it.time }
            return sorted.lastOrNull { it.time <= t + 1e-6f } ?: sorted.last()
        }
    }
}

@Serializable
data class AnimDoc(
    val motion: MotionSettings = MotionSettings(),
    val color: ColorSettings = ColorSettings(),
    val key: KeySettings = KeySettings(),
    val backdrop: BackdropSettings = BackdropSettings(),
    val output: OutputSettings = OutputSettings(),
    val version: Int = 1,
    /** Square render edge for the editor preview (independent of [output]'s export size). */
    val editorSize: Int = 400,
    /** Drawing order: first = bottom. */
    val elements: List<Element> = emptyList(),
    val anchors: List<Anchor> = emptyList(),
    val links: List<PropLink> = emptyList(),
    /** Values marked as global values (the Inputs tab), in their order. */
    @kotlinx.serialization.SerialName("inputs") val globals: List<GlobalField> = emptyList(),
    /** The fixed Camera: its motion moves the whole scene, its effects work on the finished picture. */
    val camera: Element = Element(id = CAMERA_ID, name = "Camera", kind = ElementKind.CAMERA),
    /** Values driven over the loop by a curve (property paths, see [Drivers]). */
    val drivers: List<ValueDriver> = emptyList(),
    /** Global input variables (Inputs tab): values bound to one follow it ([Variables]). */
    val variables: List<GlobalVariable> = emptyList(),
    /** Sliders with their own range instead of the value's usual one (by property path). */
    val ranges: List<FieldRange> = emptyList(),
    /** Values (property paths) whose sliders slide freely: a drag changes them by a share of what they were at its start. */
    val freeSlides: List<String> = emptyList(),
    /** Values whose sliders go in steps. */
    val steps: List<FieldStep> = emptyList(),
    /** Decimal values (property paths) held to whole numbers: their sliders, and what curves, random values and links make of them. */
    val wholes: List<String> = emptyList(),
    /** By property path: which parts of a value's settings the menus show with its slider ([MenuParts]). */
    val menuParts: Map<String, List<String>> = emptyMap(),
    /** Markers on moments of the loop (Timeline, curve editors), in no particular order. (Saved as "keyframes": older projects.) */
    @kotlinx.serialization.SerialName("keyframes") val markers: List<TimeMarker> = emptyList(),
    /**
     * Preview only (never saved): only these elements are drawn (the others still place their
     * children); null = all. See the editor's "show alone" and the Bone Editor.
     */
    @kotlinx.serialization.Transient val solo: Set<String>? = null,
    /** Preview only (never saved): a bone system's pose from the live physics, instead of the solved one. */
    @kotlinx.serialization.Transient val livePose: LivePose? = null,
    /** Preview only (never saved): the mask of this effect (element, effect) is shown in place of its element ([Masks.resolve]). */
    @kotlinx.serialization.Transient val maskView: Pair<String, String>? = null,
) {
    /*
     * Lookups built once per document (on first use; a document never changes, an edit makes a
     * new one): the renderer asks them for every element of every frame. Not part of the saved
     * document, nor of equals / copy (body properties).
     */
    /** Elements by id (the first one, as a search through the list would find). */
    private val byId: Map<String, Element> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        HashMap<String, Element>(elements.size * 2).also { m -> for (e in elements) m.putIfAbsent(e.id, e) }
    }
    private val anchorsById: Map<String, Anchor> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        HashMap<String, Anchor>(anchors.size * 2).also { m -> for (a in anchors) m.putIfAbsent(a.id, a) }
    }
    /** Direct children by parent id (null = top level), in list order ([siblings]). */
    private val childrenOf: Map<String?, List<Element>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val m = HashMap<String?, MutableList<Element>>()
        for (e in elements) m.getOrPut(validParent(e)?.id) { ArrayList() } += e
        m
    }
    private val order: List<Element> by lazy(LazyThreadSafetyMode.PUBLICATION) { buildDrawOrder() }

    fun element(id: String?): Element? = when (id) {
        null -> null
        CAMERA_ID -> camera
        else -> byId[id]
    }
    fun anchor(id: String?): Anchor? = if (id == null) null else anchorsById[id]

    fun updateElement(id: String, f: (Element) -> Element): AnimDoc =
        if (id == CAMERA_ID) copy(camera = f(camera).copy(id = CAMERA_ID, kind = ElementKind.CAMERA, parentId = null))
        else copy(elements = elements.map { if (it.id == id) f(it) else it })

    fun updateAnchor(id: String, f: (Anchor) -> Anchor): AnimDoc =
        copy(anchors = anchors.map { if (it.id == id) f(it) else it })

    /** Children of [id] (direct). */
    fun children(id: String): List<Element> = elements.filter { it.parentId == id }

    /** True when [id] is [ancestor] or lies below it. */
    fun isInside(id: String, ancestor: String): Boolean {
        var cur: String? = id
        var guard = 0
        while (cur != null && guard++ < 64) {
            if (cur == ancestor) return true
            cur = element(cur)?.parentId
        }
        return false
    }

    /** The parent whose coordinate system [el] lives in: its parent, skipping folders (null = the frame). */
    fun spaceParent(el: Element): Element? {
        var cur = element(el.parentId)
        var guard = 0
        while (cur != null && guard++ < 64) {
            if (cur.id == el.id) return null
            if (cur.kind.hasSpace) return cur
            cur = element(cur.parentId)
        }
        return null
    }

    /** Parent of [el] if it exists and is no cycle. */
    internal fun validParent(el: Element): Element? =
        element(el.parentId)?.takeIf { it.id != el.id && !isInside(it.id, el.id) }

    /** Opacity of [el] times that of all its parents. */
    fun opacityOf(el: Element): Float {
        var o = el.transform.opacity.coerceIn(0f, 1f)
        var cur = validParent(el)
        var guard = 0
        while (cur != null && guard++ < 64) {
            o *= cur.transform.opacity.coerceIn(0f, 1f)
            cur = validParent(cur)
        }
        return o
    }

    /** False when [el] or one of its parents is hidden. */
    fun shown(el: Element): Boolean {
        var cur: Element? = el
        var guard = 0
        while (cur != null && guard++ < 64) {
            if (!cur.visible) return false
            cur = validParent(cur)
        }
        return true
    }

    /** Direct children of [parentId] (null = top level) in list order. */
    fun siblings(parentId: String?): List<Element> = childrenOf[parentId].orEmpty()

    /** Direct children of [parentId] back to front as drawn (by z, then list order; the top level has no z). */
    fun layerOrder(parentId: String?): List<Element> = siblings(parentId).let { s -> if (parentId == null) s else s.sortedBy { it.z } }

    /**
     * Drawing order, back to front, following the hierarchy: siblings in list order, every
     * element together with its children, ordered by their [Element.z] (negative = behind it,
     * positive = in front; the same z keeps list order), or before it ([Element.drawsAfter]).
     */
    fun drawOrder(): List<Element> = order

    private fun buildDrawOrder(): List<Element> {
        val out = ArrayList<Element>(elements.size)
        val seen = HashSet<String>()
        fun add(e: Element, depth: Int) {
            if (!seen.add(e.id)) return
            val kids = if (depth < 32) siblings(e.id).sortedBy { it.z } else emptyList()
            if (e.drawsAfter) { kids.forEach { add(it, depth + 1) }; out += e; return }
            kids.filter { it.z < 0 }.forEach { add(it, depth + 1) }
            out += e
            kids.filter { it.z > 0 }.forEach { add(it, depth + 1) }
        }
        siblings(null).forEach { add(it, 0) }
        elements.forEach { add(it, 0) }
        return out
    }

    /** The look of this document (what a preset carries): motion, key and effects of its first image, and the backdrop. */
    fun look(): AnimDoc {
        val up = Migration.upgrade(this)
        val first = up.elements.firstOrNull { it.kind == ElementKind.IMAGE } ?: up.elements.firstOrNull()
        return AnimDoc(
            version = 2,
            backdrop = up.backgroundPattern(),
            elements = listOfNotNull(first?.let { Element(id = "look", name = "Look", motion = it.motion, key = it.key, mods = it.mods) }),
        )
    }

    /**
     * Applies the look of [preset] to the image [targetId] (null = every image): motion and
     * effects; the key only if the preset uses one; and the scene backdrop.
     */
    fun withLook(preset: AnimDoc, targetId: String? = null): AnimDoc {
        val up = Migration.upgrade(this)
        val look = Migration.upgrade(preset).elements.firstOrNull { it.kind == ElementKind.IMAGE } ?: return up
        val pb = Migration.upgrade(preset).backgroundPattern()
        return Migration.upgrade(up.copy(
            backdrop = pb,
            elements = up.elements.map { e ->
                if (e.kind != ElementKind.IMAGE || (targetId != null && e.id != targetId)) e
                else e.copy(
                    motion = look.motion,
                    key = if (look.key.on) look.key else e.key,
                    mods = look.mods.map { it.copy(id = Ids.new("fx")) },
                )
            },
        ))
    }

    /** The pattern of the first Background element if it still has one of its own (else the legacy scene backdrop). */
    fun backgroundPattern(): BackdropSettings =
        elements.firstOrNull { it.kind == ElementKind.BACKGROUND }?.pattern?.takeIf { it.on } ?: backdrop

    companion object {
        /** Id of the fixed [camera]. */
        const val CAMERA_ID = "camera"

        /** A new project: the image as it is, no motion yet (added in the Motion tab). */
        val NEW = AnimDoc()
    }
}

/** Frame delays GIF players handle reliably (1/100 s); 1 cs is often clamped to 10. */
val GIF_DELAYS = listOf(2, 3, 4, 5, 6, 8, 10, 12, 15, 20)
/** Output edges; the large ones are for video (and drawn on the GPU). */
val OUTPUT_SIZES = listOf(128, 256, 320, 384, 512, 640, 768, 1024, 1280, 1536, 2048)
val EDITOR_SIZES = listOf(128, 256, 320, 400, 512, 640, 768, 1024, 1280, 1536, 2048)
