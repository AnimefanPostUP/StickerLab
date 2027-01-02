package com.subspace.stickerlab.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

/** Short unique ids for elements, anchors, effects and links. */
object Ids {
    fun new(prefix: String): String = prefix + "_" + UUID.randomUUID().toString().replace("-", "").take(8)
}

@Serializable
enum class ElementKind(val label: String) {
    /** A picture of the project ([Element.image]). (Stored as STICKER, the name projects keep.) */
    @kotlinx.serialization.SerialName("STICKER") IMAGE("Image"),
    PARTICLES("Particles"),
    /**
     * Empty placeholder ("null object"): no picture, but a position, rotation, scale and motion.
     * Its children sit in its coordinate system and move with it. (Stored as GROUP for old projects.)
     */
    GROUP("Empty"),
    /**
     * Folder: only organizes. No position of its own; its children keep the coordinate system of
     * the folder's parent. Hiding / fading a folder hides / fades everything in it.
     */
    FOLDER("Folder"),
    /**
     * FX Bundle: carries motion and visual effects (no picture) and applies them to its parent,
     * its children or the siblings below it (see [BundleSettings]). A container like an Empty:
     * duplicate it, save it as a prefab, drop it onto anything.
     */
    FX_BUNDLE("FX Bundle"),
    /**
     * Panel (shown as "Panel"; stored as BACKGROUND, the name projects keep): an animated pattern
     * filling the whole frame ([Element.pattern]), drawn where it sits in the drawing order (usually
     * at the bottom). Takes effects like any element. With the camera's field of view it sits at the
     * back plus its own depth ([Transform.depth]): panels at different depths make parallax layers.
     */
    BACKGROUND("Panel"),
    /**
     * The Camera: one per project, fixed ([AnimDoc.camera], not in the element list). Its motion
     * moves the whole scene (every top-level element except backgrounds), its effects work on the
     * finished picture.
     */
    CAMERA("Camera"),
    /** Text: lines of text in a font with fill and outline ([Element.text]), drawn like an image's picture. */
    TEXT("Text"),
    /** Shape: a rectangle, circle, star, heart… with fill and outline ([Element.shape], see [ShapeSpecs]), drawn like an image's picture. */
    SHAPE("Shape"),
    /** Texture: a drawing of its own made in the Texture Editor ([Element.art]), drawn like an image's picture. (Before it was a kind, a [SHAPE] with a drawing: [Migration.drawingsToTextures].) */
    TEXTURE("Texture"),
    /**
     * Fake motion: a container like an Empty whose motion its content only *feels*. Everything
     * inside stays where it is placed, but physics (Jiggle, floppy bones), motion blur, trails and
     * particles left behind react as if the container moved it. Triggers motion effects without
     * moving anything or camera tricks.
     */
    FAKE_MOTION("Fake motion"),
    /**
     * Fake time: a container like a Folder (no space of its own) whose content runs on its own
     * clock: drawn at the loop time its time curve ([Element.fakeTime]) turns the frame's time into
     * (motion, effects, particles, curves). With "Whole scene" it turns the time of every element
     * and the camera instead (a global time curve).
     */
    FAKE_TIME("Fake time"),

    /**
     * Force field: an invisible element whose [Element.forceFields] act on the particle systems of
     * the whole scene (or only of its parent, [Element.fieldLocal]). Placed, turned, scaled and
     * moved like an Empty; how much a system feels it is the system's setting ("fieldPull").
     */
    FORCE_FIELD("Force field"),

    /**
     * Collider: an invisible shape ([Element.collider]) the scene's particles bounce off and its
     * bones bend around ([Element.affects] says which; [Element.fieldLocal]: only its parent's).
     */
    COLLIDER("Collider"),
    ;

    /** Only groups elements (no space of its own: its content keeps its parent's coordinate system). */
    val folderLike get() = this == FOLDER || this == FAKE_TIME

    /** Has a picture of its own. */
    val draws get() = this == IMAGE || this == PARTICLES || this == BACKGROUND || this == TEXT || this == SHAPE || this == TEXTURE
    /** Its picture is a bitmap placed by its transform: an image's image, the rendered text or shape. */
    val pictured get() = this == IMAGE || this == TEXT || this == SHAPE || this == TEXTURE
    /** Has a coordinate system for its children (position, rotation, scale). */
    val hasSpace get() = !folderLike
    /** Holds other elements without a picture of its own (new ones go into it). */
    val isContainer get() = !draws && this != CAMERA && !acts
    /** Invisible, and acts on the particles and bones of the scene. */
    val acts get() = this == FORCE_FIELD || this == COLLIDER
}

/** Fonts of a Text element (system fonts, available everywhere; [TextSettings.fontFile] picks any other). */
@Serializable
enum class TextFont(val label: String, val family: String, val bold: Boolean, val italic: Boolean = false) {
    HEAVY("Heavy", "sans-serif-black", false),
    BOLD("Bold", "sans-serif", true),
    REGULAR("Regular", "sans-serif", false),
    CONDENSED("Condensed", "sans-serif-condensed", true),
    SERIF("Serif", "serif", true),
    MONO("Mono", "monospace", true),
    HANDWRITTEN("Handwritten", "cursive", false),
    MEDIUM("Medium", "sans-serif-medium", false),
    LIGHT("Light", "sans-serif-light", false),
    THIN("Thin", "sans-serif-thin", false),
    ITALIC("Italic", "sans-serif", true, italic = true),
    HEAVY_ITALIC("Heavy italic", "sans-serif-black", false, italic = true),
    SERIF_LIGHT("Serif light", "serif", false),
    SERIF_ITALIC("Serif italic", "serif", false, italic = true),
    TYPEWRITER("Typewriter", "serif-monospace", false),
    CASUAL("Casual", "casual", false),
    SMALL_CAPS("Small caps", "sans-serif-smallcaps", false),
    CONDENSED_LIGHT("Narrow", "sans-serif-condensed-light", false),
}

@Serializable
enum class TextAlign(val label: String) { LEFT("Left"), CENTER("Center"), RIGHT("Right") }

/**
 * A Text element's text (lines split at new lines) and look. [outline] = outline width (0..1,
 * relative to the letter height), [letterSpacing] in ems, [lineSpacing] = line height factor.
 * The text is drawn into a picture whose long edge is the element's size, like an image.
 */
@Serializable
data class TextSettings(
    val text: String = "Text",
    val font: TextFont = TextFont.HEAVY,
    val align: TextAlign = TextAlign.CENTER,
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val outlineArgb: Int = 0xFF000000.toInt(),
    val outline: Float = 0.35f,
    val letterSpacing: Float = 0f,
    val lineSpacing: Float = 1f,
    /**
     * Another font than [font]: "sys:<path>" = a font file of the device (Fonts › More), "app:<name>"
     * = a font file imported into the app (shared by all projects); empty = [font]. A font that is
     * missing (another device) falls back to [font].
     */
    val fontFile: String = "",
)

/** What an FX Bundle applies its effects / motion to. */
@Serializable
enum class BundleTarget(val label: String) {
    /** Its parent (a folder / empty parent: everything in it; no parent: the whole scene). */
    PARENT("Parent"),
    /** The elements inside the bundle. */
    CHILDREN("Content"),
    /** Its siblings drawn below it, with their content (like an adjustment layer). */
    BELOW("Siblings below"),
}

/** Which elements of the target an FX Bundle affects. */
@Serializable
enum class BundleFilter(val label: String) { ALL("All"), @kotlinx.serialization.SerialName("STICKERS") IMAGES("Images"), PARTICLES("Particles") }

/**
 * Settings of a Fake time container ([ElementKind.FAKE_TIME]): its content (or, [global], the whole
 * scene) is drawn at loop time [curve]`.warp(t, repeats)` instead of t. The curve keeps its ends
 * (0 → 0, 1 → 1), so the loop stays seamless; joints shape how time runs (steeper = faster,
 * falling = backwards).
 */
@Serializable
data class FakeTimeSettings(
    val curve: TimeCurve = TimeCurve(perCycle = true),
    /** How many times per loop the curve runs. */
    val repeats: Int = 1,
    /** Turns the time of the whole scene (every element, the camera), not only its content. */
    val global: Boolean = false,
) {
    /** Loop time [t] as its content sees it. */
    fun warp(t: Float): Float = curve.warp(t, repeats.coerceAtLeast(1))
}

/** Settings of a Fake motion container ([ElementKind.FAKE_MOTION]). */
@Serializable
data class FakeMotionSettings(
    /**
     * A steady drift its content feels (on top of its motion): frame widths ([panX], + = right)
     * and heights ([panY], + = down) per loop. Motion blur, trails and particles left behind
     * stream out behind it, floppy bones bend back as in the wind; the element stays where it is.
     */
    val panX: Float = 0f,
    val panY: Float = 0f,
)

/** Settings of an FX Bundle. */
@Serializable
data class BundleSettings(
    val target: BundleTarget = BundleTarget.PARENT,
    /** Effects reach everything below the target (not only the target itself / direct children). */
    val deep: Boolean = false,
    val effects: Boolean = true,
    val motion: Boolean = true,
    /** CHILDREN: the bundle moves as one (content follows); off = every child moves on its own. */
    val motionAsGroup: Boolean = true,
    /** Effects before the element's own effects (else after). */
    val effectsFirst: Boolean = false,
    val only: BundleFilter = BundleFilter.ALL,
)

/**
 * Where an element sits. Without a parent: [x], [y] = center in the frame (0..1). With a parent:
 * offset from the parent's origin (0.5 / 0.5 = on it), in the parent's coordinate system, so the
 * element moves, turns and scales with its parent (folders are skipped: see [AnimDoc.spaceParent]).
 * [opacity] multiplies with the opacity of all parents.
 * [size] = long edge of the image (or the emitter) relative to the frame.
 * The follow flags say which parts of the parent's animation the element takes over.
 */
@Serializable
data class Transform(
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val size: Float = 0.72f,
    /** Stretch along the element's own X / Y (on top of [scale]; 1 = as is). */
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val opacity: Float = 1f,
    val followMove: Boolean = true,
    val followScale: Boolean = true,
    val followRotate: Boolean = true,
    /** The picture mirrored left / right and / or upside down (only the picture: children and motion are not). */
    val flipX: Boolean = false,
    val flipY: Boolean = false,
    /** Depth for the camera's field of view ([LensSpecs]): + = further away, − = nearer; added to its parent's. */
    val depth: Float = 0f,
) {
    /** The largest scale along any axis (for how big its picture is prepared). */
    val maxScale: Float get() = scale * kotlin.math.max(scaleX, scaleY)
}

/**
 * The element's own anchor (pivot), in its local space like [Anchor] (frame units, 0 / 0 = its
 * center). When [on], its rotation and scale turn about it and every effect whose point is
 * "Default" uses it instead of the effect's own point.
 */
@Serializable
data class ElementPivot(val on: Boolean = false, val x: Float = 0f, val y: Float = 0f)

/** How an element's picture (with its effects) is combined with what is drawn below it. */
@Serializable
enum class ElementBlend(val label: String) {
    NORMAL("Normal"),
    MULTIPLY("Multiply"),
    SCREEN("Screen"),
    OVERLAY("Overlay"),
    ADD("Add"),
    /** ([com.subspace.stickerlab.anim.MultiplyAdd]) */
    MULTIPLY_ADD("Multiply add"),
    SOFT_LIGHT("Soft light"),
    DARKEN("Darken"),
    LIGHTEN("Lighten"),
    DIFFERENCE("Difference"),
    COLOR("Color"),
    HUE("Hue"),
    LUMINOSITY("Luminosity"),
}

/** The element's basic color adjustments (Effects tab › Color), applied before its effects. */
@Serializable
data class ColorAdjust(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    /** Degrees. */
    val hue: Float = 0f,
) {
    val isDefault get() = brightness == 0f && contrast == 0f && saturation == 0f && hue == 0f
}

/**
 * A picture that holds animation frames in a grid ([cols] × [rows], read row by row): the
 * element shows one frame at a time. [frames] = how many cells are used (0 = all). Timing:
 * [fps] > 0 = that many frames a second (from the loop's length in seconds); else the frames play
 * [plays] whole times per loop, so the loop stays seamless. [pingPong] plays forward then back;
 * [offset] (0..1) starts that far into the frames. Particles that use the image as their sprite
 * can pick their own frame ([com.subspace.stickerlab.anim.SpriteSheets.particleFrame]).
 */
@Serializable
data class SpriteSheet(
    val on: Boolean = false,
    val cols: Int = 1,
    val rows: Int = 1,
    val frames: Int = 0,
    val plays: Int = 1,
    val fps: Float = 0f,
    val pingPong: Boolean = false,
    val offset: Float = 0f,
) {
    /** The cells used (at least 1). */
    val count: Int get() = (if (frames > 0) frames.coerceAtMost(cells) else cells).coerceAtLeast(1)
    val cells: Int get() = cols.coerceAtLeast(1) * rows.coerceAtLeast(1)
    /** On and more than one cell: frames are cut out of the picture. */
    val active: Boolean get() = on && cells > 1
}

/** One thing in the scene: an image, a particle system or a group. */
@Serializable
data class Element(
    val id: String,
    val name: String = "",
    val kind: ElementKind = ElementKind.IMAGE,
    val visible: Boolean = true,
    /** Hierarchy: the element this one is attached to (moves with it). */
    val parentId: String? = null,
    /** IMAGE: the picture in the project folder (sticker.png, sticker_2.png, …). */
    val image: String = "",
    /** IMAGE: the picture is a grid of animation frames (a spritesheet, e.g. an imported GIF). */
    val sheet: SpriteSheet = SpriteSheet(),
    val transform: Transform = Transform(),
    val motion: MotionSettings = MotionSettings(),
    /** PARTICLES: GLOBAL / SYSTEM = the motion moves the whole system, PER_PARTICLE = every particle on its own. */
    val motionSpace: EffectSpace = EffectSpace.SYSTEM,
    /** Legacy (before the Color key effect): read through [effectiveKey] only. */
    val key: KeySettings = KeySettings(),
    /** Basic color adjustments, applied before [mods]. */
    val adjust: ColorAdjust = ColorAdjust(),
    /** How the finished element is drawn over what is below it. */
    val blend: ElementBlend = ElementBlend.NORMAL,
    /** Visual effects, applied in this order. */
    val mods: List<Effect> = emptyList(),
    /**
     * Master switch of [mods] (the Effects tab's on / off): off = none of them is drawn, while each keeps
     * its own on / off for when it is switched on again ([FxSwitch]). The Bones have their own switch.
     */
    val fxOn: Boolean = true,
    /** PARTICLES: values by key (see [ParticleSpecs]); missing = default. */
    val particles: Map<String, Float> = emptyMap(),
    val particleColors: Map<String, Int> = emptyMap(),
    /** PARTICLES: an image element whose picture is used as the particle (empty = the shape). */
    val particleSprite: String = "",
    /** PARTICLES: the element whose picture the "Picture" emitter is (empty = none). */
    val particleEmitter: String = "",
    /** PARTICLES: the shapes a particle is put together from ([ParticleStack]); empty = just the system's own. */
    val particleLayers: List<ParticleLayer> = emptyList(),
    /** PARTICLES: the anchor that direction / gravity in "Anchor" space point away from / toward (empty = the emitter's center). */
    val particleAnchor: String = "",
    /** PARTICLES: the anchor that carries the particles in "Anchor" space ([com.subspace.stickerlab.anim.ParticleSpace]); empty = none. */
    val particleSpaceAnchor: String = "",
    /** PARTICLES: the GRADIENT [GlobalVariable] of the gradient color modes (empty = none: color 1 → 2). */
    val particleGradient: String = "",
    /** PARTICLES: the same for the trails' own gradient. */
    val trailGradient: String = "",
    /**
     * PARTICLES: the distribution curve of each randomizer ([ParticleSpecs.RANDOMIZERS] key → points,
     * x = a uniform random 0..1, y = where in the range it lands); missing = even.
     */
    val particleDist: Map<String, List<CurvePoint>> = emptyMap(),
    /** Force fields that pull / push / swirl this element's particles and bones (see [ForceFields]). */
    val forceFields: List<ForceField> = emptyList(),
    /** PARTICLES, bones: of the hierarchy's force fields only this one, or those inside this element, act on it (empty, or it is gone: all). */
    val fieldsFrom: String = "",
    /** FORCE_FIELD, COLLIDER: what it acts on ([Affects]). */
    val affects: Int = Affects.PARTICLES,
    /** COLLIDER: its shape, and what happens at it. */
    val collider: ColliderSettings = ColliderSettings(),
    /** FORCE_FIELD, COLLIDER: it only acts on what is inside its own parent (off, or without a parent: the whole scene). */
    val fieldLocal: Boolean = false,
    /** Hierarchy list: children folded. */
    val collapsed: Boolean = false,
    /**
     * Z level relative to the parent: children with a negative offset are drawn behind their
     * parent, positive in front; larger = further out. Never 0 (see [z]).
     */
    val zOffset: Int = 1,
    /** Legacy (before [zOffset]): drawn behind the parent. Read through [z] only. */
    val behindParent: Boolean = false,
    /** Drawn after its children, so on top of all of them, whatever their [zOffset]. */
    val drawsAfter: Boolean = false,
    /** What its effects work on, unless they say so themselves ([Effect.renderStep], see [RenderSteps]). */
    val renderStep: RenderStep = RenderStep.OWN,
    /** Joints and bones for the Bones (floppiness) effect. */
    @SerialName("rig") val boneSystem: BoneSystem = BoneSystem(),
    /** Hangs on this bone of its parent's bone system: turns, moves and stretches with it as it swings (null = on the parent itself). */
    val parentBone: String? = null,
    /** Its own anchor (pivot), the default point of its effects. */
    val pivot: ElementPivot = ElementPivot(),
    /** BACKGROUND: its pattern, colors and movement. */
    val pattern: BackdropSettings = BackdropSettings(),
    /** FX_BUNDLE: what it applies to. */
    val bundle: BundleSettings = BundleSettings(),
    /** FAKE_MOTION: the drift its content feels. */
    val fake: FakeMotionSettings = FakeMotionSettings(),
    /** FAKE_TIME: the clock its content (or the whole scene) runs on. */
    val fakeTime: FakeTimeSettings = FakeTimeSettings(),
    /** IMAGE in a prefab: filled with your image when the prefab is used. */
    val placeholder: Boolean = false,
    /** TEXT: what it says and how it looks. */
    val text: TextSettings = TextSettings(),
    /** SHAPE: its values by key (see [ShapeSpecs]); missing = default. */
    val shape: Map<String, Float> = emptyMap(),
    val shapeColors: Map<String, Int> = emptyMap(),
    /** TEXTURE: its drawing, made in the Texture Editor (null = none). */
    val art: com.subspace.stickerlab.art.ArtDoc? = null,
    /** CAMERA: its lens values by key (see [LensSpecs]); missing = default. */
    val lens: Map<String, Float> = emptyMap(),
    /** Camera: the element whose depth counts as zero (null = the fixed "focus" value of [lens]). */
    val zeroAt: String? = null,
    /**
     * Linked element: everything but its own place (transform, hierarchy, name, visibility) is
     * taken from this element live ([LinkedElements]); null = not linked.
     */
    val linkedTo: String? = null,
    /** Linked element: the settings it keeps its own (paths relative to it, e.g. "x/<fx>/amount", "m", "img"). */
    val unlinked: Set<String> = emptySet(),
) {
    /** CAMERA: lens value [key] (or its default). */
    fun lensValue(key: String): Float = if (key == "fov" && LensSpecs.off(lens)) 0f else LensSpecs.value(lens, key)
    /** SHAPE: value [key] (or its default). */
    fun shapeValue(key: String): Float = shape[key] ?: ShapeSpecs.param(key)?.default ?: 0f
    fun shapeColor(key: String): Int = shapeColors[key] ?: ShapeSpecs.color(key)?.default ?: -1
    val isImage get() = kind == ElementKind.IMAGE
    /** Who this element's motion moves (see [MotionSettings.target]). */
    val motionTarget: MotionTarget
        get() = motion.target ?: MotionTarget.WITH_CHILDREN
    /**
     * Its motion moves its children too, like in Unity: [MotionTarget.WITH_CHILDREN] (the default),
     * and FX Bundles. With [MotionTarget.SELF] children are hooked onto its placement only.
     */
    val passesMotion: Boolean get() = kind == ElementKind.FX_BUNDLE || motionTarget == MotionTarget.WITH_CHILDREN
    /** Z offset from the parent, never 0 (old "behind parent" = -1). */
    val z: Int get() = (if (behindParent) -kotlin.math.abs(zOffset) else zOffset).let { if (it == 0) 1 else it }
    fun withZ(v: Int) = copy(zOffset = if (v == 0) 1 else v, behindParent = false)

    /**
     * This element with the anchor [p] and its position shifted so it stays where it is on screen:
     * the anchor's offset under rotation and scale ([p] - R·S·[p]) moves into the position.
     */
    fun withPivot(p: ElementPivot): Element {
        val tr = transform
        fun shift(pv: ElementPivot): Pair<Float, Float> {
            if (!pv.on) return 0f to 0f
            val r = Math.toRadians(tr.rotation.toDouble())
            val sx = tr.scale * tr.scaleX * pv.x; val sy = tr.scale * tr.scaleY * pv.y
            val rx = (sx * kotlin.math.cos(r) - sy * kotlin.math.sin(r)).toFloat()
            val ry = (sx * kotlin.math.sin(r) + sy * kotlin.math.cos(r)).toFloat()
            return pv.x - rx to pv.y - ry
        }
        val (ox, oy) = shift(pivot); val (nx, ny) = shift(p)
        return copy(pivot = p, transform = tr.copy(x = tr.x + ox - nx, y = tr.y + oy - ny))
    }
    /**
     * The color key the picture is prepared with: the first enabled Color key effect (keying
     * works on the source picture, so it is always applied first), else the legacy [key].
     */
    val effectiveKey: KeySettings
        get() {
            val m = mods.firstOrNull { it.on && it.type == EffectType.COLOR_KEY } ?: return if (key.on) key else NO_KEY
            return KeySettings(
                on = true, colorArgb = m.c("color"), tolerance = m.p("tolerance"), softness = m.p("softness"),
                contiguous = m.p("contiguous") >= 0.5f, invert = m.p("invert") >= 0.5f,
            )
        }

    /** [adjust] as an Adjust effect for the renderer (null = nothing to adjust). */
    fun adjustMod(): Effect? = if (adjust.isDefault) null else Effect(
        id = "adjust", type = EffectType.ADJUST,
        params = mapOf("brightness" to adjust.brightness, "contrast" to adjust.contrast, "saturation" to adjust.saturation, "hue" to adjust.hue),
    )

    /** The effect [id]: one of [mods], or one inside a Node effect's Effects node ([Effect.inner]). */
    fun mod(id: String): Effect? = mods.firstOrNull { it.id == id } ?: mods.firstNotNullOfOrNull { it.inner(id) }
    fun updateMod(id: String, f: (Effect) -> Effect) =
        if (mods.any { it.id == id }) copy(mods = mods.map { if (it.id == id) f(it) else it })
        else copy(mods = mods.map { it.updateInner(id, f) })
    fun particle(key: String): Float = particles[key] ?: ParticleSpecs.param(key)?.default ?: 0f
    fun particleColor(key: String): Int = particleColors[key] ?: ParticleSpecs.color(key)?.default ?: -1
}

/**
 * A named point. Attached to an element ([elementId]) it lives in that element's coordinate
 * system ([x], [y] relative to the frame size, 0 / 0 = the element's center) and follows its
 * animation as the flags say; without an element it is a fixed point in the frame (0..1).
 */
@Serializable
data class Anchor(
    val id: String,
    val name: String,
    val elementId: String? = null,
    val x: Float = 0f,
    val y: Float = 0f,
    val followMove: Boolean = true,
    val followScale: Boolean = true,
    val followRotate: Boolean = true,
    val colorArgb: Int = 0xFFFF4081.toInt(),
    /**
     * Sticks to the picture: carried through its element's effects like the pixel under it (bent
     * by the bone system's Bend / Jiggle, bulged, twirled, rippled, waved). The name stays for saved projects.
     */
    val onBone: Boolean = false,
    /**
     * Rides on the closest bone of its element's bone system: turns with that one bone, fully, as the
     * Bend / Jiggle swings it (the picture blends the bones near a point: this does not).
     */
    val catchBone: Boolean = false,
) {
    /** Carried through its element's effects at all ([onBone] or [catchBone]). */
    val stuck: Boolean get() = onBone || catchBone
}

@Serializable
enum class AnchorMode(val label: String) {
    /** The effect's own point (e.g. the bottom for wobble, the center for spin). */
    DEFAULT("Default"),
    /** A named anchor from the list. */
    NAMED("Anchor"),
    /** The effect's own point at [AnchorRef.x] / [AnchorRef.y] (element coordinates). */
    CUSTOM("Own point"),
}

/** Which point an effect uses. */
@Serializable
data class AnchorRef(
    val mode: AnchorMode = AnchorMode.DEFAULT,
    val anchorId: String = "",
    val x: Float = 0f,
    val y: Float = 0f,
    val followMove: Boolean = true,
    val followScale: Boolean = true,
    val followRotate: Boolean = true,
)

/** How an effect's result is combined with what is already there. */
@Serializable
enum class ModBlend(val label: String) {
    /** Crossfade to the result by the opacity (filters). */
    REPLACE("Replace"),
    OVER("Over"),
    BEHIND("Behind"),
    MULTIPLY("Multiply"),
    SCREEN("Screen"),
    OVERLAY("Overlay"),
    ADD("Add"),
    /** Light in the colors of what it falls on ([com.subspace.stickerlab.anim.MultiplyAdd]). */
    MULTIPLY_ADD("Multiply add"),
    SOFT_LIGHT("Soft light"),
    DIFFERENCE("Difference"),
    COLOR("Color"),
    HUE("Hue"),
    LUMINOSITY("Luminosity"),
    /**
     * Borders only ([choices]): drawn over like [OVER], and the result's alpha (with the effects
     * above it) masks the layers below the element: outside the border they are erased.
     */
    MASK("Mask");

    /** False for modes only borders offer ([MASK]). */
    val general: Boolean get() = this != MASK

    companion object {
        /** The modes offered for an effect of [type] (borders also get [MASK]; mostly outside the picture, there is nothing for them to multiply with). */
        fun choices(type: EffectType): List<ModBlend> =
            if (BorderSets.isBorder(type)) entries.filter { it != MULTIPLY_ADD } else entries.filter { it.general }
    }
}

/** Particle systems: where an effect works. */
@Serializable
enum class EffectSpace(val label: String) {
    /** On the whole frame (anchors in frame coordinates). */
    GLOBAL("Global"),
    /** On the whole system (anchors relative to the emitter). */
    SYSTEM("System"),
    /** On every particle, in its own coordinate system. */
    PER_PARTICLE("Per particle"),
}

/** One visual effect of an element (a modifier: several of a kind, any order). */
@Serializable
data class Effect(
    val id: String,
    val type: EffectType,
    val on: Boolean = true,
    val blend: ModBlend = EffectSpecs.spec(type).blend,
    val opacity: Float = 1f,
    /** Keep the result inside the element's shape. */
    val clip: Boolean = EffectSpecs.spec(type).clip,
    val params: Map<String, Float> = emptyMap(),
    val colors: Map<String, Int> = emptyMap(),
    val text: String = EffectSpecs.spec(type).text ?: "",
    val anchor: AnchorRef = AnchorRef(),
    val space: EffectSpace = EffectSpace.SYSTEM,
    /** Shown in the list instead of the type name. */
    val label: String = "",
    /** Speed curve of the animation (effects that repeat "speed" times per loop, see [EffectSpec.timed]). */
    val timing: TimeCurve = TimeCurve(),
    /** Timed effects: shifted later in the loop by this share of it (0..1). */
    val offset: Float = 0f,
    /** Gradient effect: a global GRADIENT [GlobalVariable] whose stops it uses (null = its own stops). */
    val gradientVar: String? = null,
    /** Background effect cut to an element's shape ([EffectSpecs.CUT_ELEMENT]): that element (a group: all in it); null = none picked. */
    val cutElement: String? = null,
    /** Of its mask ([EffectMask]): the element it is cut to, and the grab write, buffer or effect. */
    val maskElement: String? = null,
    val maskText: String = "",
    /** On the screen: drawn after the camera, not moved or zoomed by it ([ScreenSpace]); null = as its type is by default. */
    val screen: Boolean? = null,
    /** Its render anchor: the step of the element's drawing it works at ([RenderSteps]); null = the element's. */
    val renderStep: RenderStep? = null,
    /** What it draws is in the scene's depth picture (at its element's depth); off: that shows the element as if it were not there. */
    val writesDepth: Boolean = true,
    /** Its things (stars, rocks, balloons) repeat over all the camera sees ([com.subspace.stickerlab.anim.SceneReach.hasElements]). */
    val repeat: Boolean = false,
    /** Node effect ([EffectType.NODE_FX]): its graph (null = [NodeDefaults.graph]); its values are in [params] / [colors]. */
    val graph: NodeGraph? = null,
    /** Imported shader effect ([EffectType.SHADER_FX]): the Shadertoy-style GLSL it runs and which constants it exposes; its settings are in [params] / [colors]. */
    val shader: ShaderDef? = null,
) {
    val spec get() = if (shader != null) com.subspace.stickerlab.anim.ShaderImport.compiled(shader).spec else EffectSpecs.spec(type)
    fun p(key: String): Float = params[key] ?: spec.param(key)?.default ?: nodeDefault(key) ?: 0f
    fun i(key: String): Int = Math.round(p(key))
    fun c(key: String): Int = colors[key] ?: spec.color(key)?.default ?: (if (type == EffectType.NODE_FX) com.subspace.stickerlab.anim.NodeValues.defaultColor(this, key) else null) ?: -1

    /** A Node effect's node value ([com.subspace.stickerlab.anim.NodeValues]): its socket's own default. */
    private fun nodeDefault(key: String): Float? = if (type == EffectType.NODE_FX) com.subspace.stickerlab.anim.NodeValues.default(this, key) else null
    val title get() = label.ifBlank { spec.label }

    /** Node effect: the effect [id] inside one of its Effects nodes (at any depth). */
    fun inner(id: String): Effect? {
        val g = graph ?: return null
        for (n in g.nodes) for (fx in n.mods) { if (fx.id == id) return fx; fx.inner(id)?.let { return it } }
        return null
    }

    /** With the effect [id] inside one of its Effects nodes changed by [f] (this when it has none). */
    fun updateInner(id: String, f: (Effect) -> Effect): Effect {
        val g = graph ?: return this
        if (g.nodes.none { n -> n.mods.any { it.id == id || it.inner(id) != null } }) return this
        return copy(graph = g.copy(nodes = g.nodes.map { n ->
            if (n.mods.isEmpty()) n else n.copy(mods = n.mods.map { fx -> if (fx.id == id) f(fx) else fx.updateInner(id, f) })
        }))
    }

    companion object {
        fun create(type: EffectType) = Effect(id = Ids.new("fx"), type = type).let { if (type == EffectType.NODE_FX) NodeDefaults.apply(it) else it }
    }
}

private val NO_KEY = KeySettings()

/**
 * A value marked as a global value: listed in the Inputs tab, so a scene can be reused by changing
 * only these (an image's picture, a caption, a color…). [path] = property path (see [Props]).
 */
@Serializable
data class GlobalField(
    val id: String = Ids.new("in"),
    val path: String,
    /** Shown instead of the value's own name. */
    val label: String = "",
    /** The global [GlobalVariable] this value follows (and sets, when it is changed); null = its own value. */
    val variable: String? = null,
    /** Numbers: the slider's range in the Inputs tab instead of the value's usual one (null = usual). */
    val min: Float? = null,
    val max: Float? = null,
)

/**
 * A slider's own range instead of its value's usual one (property panel › Range), wherever the
 * value is shown as a slider. The value itself is not clamped to it. [curve]: a curve that is the value ([DriveMode.INPUT]) runs over
 * it too (off in projects from before that: they stay as they were until the range is set again).
 */
@Serializable
data class FieldRange(val path: String, val min: Float, val max: Float, val curve: Boolean = false)

/** The slider of the value at [path] goes in multiples of [step] (property panel › Snap); a number typed in stays as it is. */
@Serializable
data class FieldStep(val path: String, val step: Float)

/** The steps the slider of the value at [path] goes in: its own, whole ones for a value held to whole numbers; null = none. */
fun AnimDoc.stepOf(path: String): Float? {
    val own = steps.lastOrNull { it.path == path }?.step
    return if (path in wholes) maxOf(1f, Math.round(own ?: 1f).toFloat()) else own
}

/** [x] as the value at [path] takes it from a curve or a link: whole if it is held to that. */
fun AnimDoc.wholeAt(path: String, x: Float): Float = if (path in wholes) Math.round(x).toFloat() else x

/** Numbers in steps. */
object Steps {
    /** [x] (whole with [int]) as the next multiple of [step]; for an [x] in [lo]..[hi] the last one inside it. */
    fun fit(x: Float, step: Float, int: Boolean, lo: Float, hi: Float): Float {
        val st = if (int) Math.round(step).toFloat() else step
        if (st <= 0f) return if (int) Math.round(x).toFloat() else x
        // in decimals: 3 × 0.1 is 0.3
        val d = java.math.BigDecimal(st.toString())
        fun at(k: Long) = d.multiply(java.math.BigDecimal(k)).toFloat()
        val k = Math.round(x.toDouble() / d.toDouble())
        val v = at(k)
        if (x !in lo..hi || v in lo..hi) return v
        return at(if (v > hi) k - 1 else k + 1).let { if (it in lo..hi) it else v }
    }
}

// ---- property links ----------------------------------------------------------------------------

@Serializable
enum class LinkKind(val label: String) {
    /** One number (slider) follows another, through curve, factor and offset. */
    VALUE("Value"),
    COLOR("Color"),
    TEXT("Text"),
    /** All settings of an effect follow another effect. */
    EFFECT("Effect"),
    /** The whole motion of an element follows another element. */
    MOTION("Motion"),
    /** All particle settings follow another particle system. */
    PARTICLES("Particles"),
    /** An effect's anchor follows another anchor setting. */
    ANCHOR("Anchor"),
    /** An image shows the same picture as another one. */
    IMAGE("Picture"),
}

@Serializable
enum class LinkCurve(val label: String) {
    LINEAR("Linear"),
    INVERT("Invert"),
    EASE_IN("Ease in"),
    EASE_OUT("Ease out"),
    SMOOTH("Smooth"),
    SINE("Up & down"),
    STEPS("Steps"),
    SQUARE("Square"),
    ROOT("Root");

    /** [n] 0..1 → 0..1. */
    fun map(n: Float): Float {
        val x = n.coerceIn(0f, 1f)
        return when (this) {
            LINEAR -> x
            INVERT -> 1f - x
            EASE_IN -> x * x
            EASE_OUT -> 1f - (1f - x) * (1f - x)
            SMOOTH -> x * x * (3f - 2f * x)
            SINE -> kotlin.math.sin(Math.PI.toFloat() * x)
            STEPS -> kotlin.math.floor(x * 4f).coerceAtMost(3f) / 3f
            SQUARE -> if (x < 0.5f) 0f else 1f
            ROOT -> kotlin.math.sqrt(x)
        }
    }
}

/**
 * A live link: [target] takes the value of [source] (property paths, see [Props]).
 * VALUE links: the source is normalized in its range, shaped by [curve], mapped into the
 * target's range ([remap]) or the source's, then × [factor] + [offset].
 */
@Serializable
data class PropLink(
    val id: String = Ids.new("ln"),
    val kind: LinkKind = LinkKind.VALUE,
    val source: String,
    val target: String,
    val enabled: Boolean = true,
    val factor: Float = 1f,
    val offset: Float = 0f,
    val curve: LinkCurve = LinkCurve.LINEAR,
    val remap: Boolean = false,
    /** EFFECT links: also take over blend mode, opacity and the anchor. */
    val withBlend: Boolean = false,
)
