package com.subspace.stickerlab.data

/**
 * Property paths: every value the editor shows has an address, used by links, the clipboard
 * and the property panel.
 *
 * - `e/<el>/t/<x|y|scale|rotation|size|opacity>` transform
 * - `e/<el>/m/<fx>/<amount|speed|extra>` motion value, `e/<el>/m/<fx>` one motion, `e/<el>/m` all motion,
 *   `e/<el>/m/<fx>/anchor` its anchor
 * - `e/<el>/x/<mod>/<param>` effect value (`@opacity` = the effect's opacity), `e/<el>/x/<mod>` whole effect,
 *   `e/<el>/xc/<mod>/<color>` effect color, `e/<el>/xt/<mod>` effect text, `e/<el>/x/<mod>/anchor` its anchor
 * - `e/<el>/p/<key>` particle value, `e/<el>/p` all particle settings, `e/<el>/pc/<color>` particle color
 * - `e/<el>/k/<tolerance|softness>` key (legacy), `e/<el>/kc` key color (legacy)
 * - `e/<el>/c/<brightness|contrast|saturation|hue>` color adjustments
 * - `e/<el>/img` an image's picture
 * - `e/<el>/tx` a Text element's text, `e/<el>/txc/<fill|outline>` its colors, `e/<el>/tn/<outline|spacing|lines>` its numbers
 * - `e/<el>/g/<speed|scale|angle|opacity>` a Background's pattern, `e/<el>/gc/<a|b>` its colors
 * - `e/<el>/sh/<key>` a Shape's value ([ShapeSpecs]), `e/<el>/shc/<fill|stroke>` its colors
 * - `e/<el>/ln/<key>` the Camera's lens value ([LensSpecs]); `e/<el>/t/depth` an element's depth for it
 * - `a/<anchor>/<x|y>` anchor position
 * - `b/<speed|scale|angle|opacity>` backdrop, `bc/<a|b>` backdrop colors
 * - `vc/<variable>/<i>` the color of stop i of a Gradient variable
 */
object Props {
    enum class Type { NUMBER, COLOR, TEXT, EFFECT, MOTION, PARTICLES, ANCHOR, IMAGE, OTHER }

    /** Kinds of values that can be global values. */
    val INPUT_TYPES = setOf(Type.NUMBER, Type.COLOR, Type.TEXT, Type.IMAGE)

    fun transform(el: String, field: String) = "e/$el/t/$field"
    fun motion(el: String, fx: String, which: String) = "e/$el/m/$fx/$which"
    fun motionFx(el: String, fx: String) = "e/$el/m/$fx"
    fun motionAll(el: String) = "e/$el/m"
    /** All of an element's effects (copy / paste / link them as one). */
    fun effectsAll(el: String) = "e/$el/x"
    fun motionAnchor(el: String, fx: String) = "e/$el/m/$fx/anchor"
    fun mod(el: String, mod: String) = "e/$el/x/$mod"
    fun modParam(el: String, mod: String, key: String) = "e/$el/x/$mod/$key"
    fun modColor(el: String, mod: String, key: String) = "e/$el/xc/$mod/$key"
    fun modText(el: String, mod: String) = "e/$el/xt/$mod"
    fun modAnchor(el: String, mod: String) = "e/$el/x/$mod/anchor"
    fun particle(el: String, key: String) = "e/$el/p/$key"
    fun particlesAll(el: String) = "e/$el/p"
    fun particleColor(el: String, key: String) = "e/$el/pc/$key"
    fun key(el: String, field: String) = "e/$el/k/$field"
    fun adjust(el: String, field: String) = "e/$el/c/$field"
    fun image(el: String) = "e/$el/img"
    fun bg(el: String, field: String) = "e/$el/g/$field"
    fun bgColor(el: String, which: String) = "e/$el/gc/$which"
    fun textOf(el: String) = "e/$el/tx"
    fun textColor(el: String, which: String) = "e/$el/txc/$which"
    fun textNumber(el: String, key: String) = "e/$el/tn/$key"
    fun shape(el: String, key: String) = "e/$el/sh/$key"
    fun shapeColor(el: String, key: String) = "e/$el/shc/$key"
    fun lens(el: String, key: String) = "e/$el/ln/$key"
    /** A Fake motion container's setting ("panX", "panY"). */
    fun fake(el: String, key: String) = "e/$el/fk/$key"
    /** A force field's number ("strength", "radius", "x", "y", "angle") of field [field] on [el]. */
    fun forceField(el: String, field: String, key: String) = "e/$el/ff/$field/$key"
    /** A Collider's number ([ColliderSettings.SPECS]). */
    fun collider(el: String, key: String) = "e/$el/co/$key"
    private val FIELD_SPECS = listOf(
        ParamSpec("strength", "Strength", -1f, 1f, 0.5f, track = TrackHint.PLAIN, format = "%+.2f"),
        ParamSpec("radius", "Reach", 0.05f, 1.5f, 0.4f, track = TrackHint.WIDTH),
        ParamSpec("x", "X", -0.75f, 0.75f, 0f, track = TrackHint.WIDTH, format = "%+.2f"),
        ParamSpec("y", "Y", -0.75f, 0.75f, 0f, track = TrackHint.HEIGHT, format = "%+.2f"),
        ParamSpec("angle", "Direction", -180f, 180f, 0f, track = TrackHint.ANGLE, format = "%.0f°"),
    )
    private fun fieldValue(f: ForceField, key: String): Float? = when (key) { "strength" -> f.strength; "radius" -> f.radius; "x" -> f.x; "y" -> f.y; "angle" -> f.angle; else -> null }
    private fun fieldSet(f: ForceField, key: String, v: Float): ForceField = when (key) {
        "strength" -> f.copy(strength = v); "radius" -> f.copy(radius = v); "x" -> f.copy(x = v); "y" -> f.copy(y = v); "angle" -> f.copy(angle = v); else -> f
    }

    private val TEXT_SPECS = listOf(
        ParamSpec("outline", "Outline", 0f, 1f, 0.35f, track = TrackHint.WIDTH),
        ParamSpec("spacing", "Letter spacing", -0.2f, 1f, 0f, track = TrackHint.WIDTH),
        ParamSpec("lines", "Line spacing", 0.5f, 2.5f, 1f, track = TrackHint.HEIGHT),
    )
    val textSpecs get() = TEXT_SPECS

    private fun textNumberOf(t: TextSettings, key: String): Float? =
        when (key) { "outline" -> t.outline; "spacing" -> t.letterSpacing; "lines" -> t.lineSpacing; else -> null }

    private fun textNumberSet(t: TextSettings, key: String, v: Float): TextSettings =
        when (key) { "outline" -> t.copy(outline = v); "spacing" -> t.copy(letterSpacing = v); "lines" -> t.copy(lineSpacing = v); else -> t }

    private fun patternNumber(b: BackdropSettings, key: String): Float? =
        when (key) { "speed" -> b.speed.toFloat(); "scale" -> b.scale; "angle" -> b.angle; "opacity" -> b.opacity; else -> null }

    private fun patternSet(b: BackdropSettings, key: String, v: Float): BackdropSettings = when (key) {
        "speed" -> b.copy(speed = Math.round(v)); "scale" -> b.copy(scale = v)
        "angle" -> b.copy(angle = v); "opacity" -> b.copy(opacity = v); else -> b
    }
    fun keyColor(el: String) = "e/$el/kc"
    fun anchor(id: String, field: String) = "a/$id/$field"
    fun backdrop(field: String) = "b/$field"
    fun backdropColor(which: String) = "bc/$which"
    fun varStopColor(variable: String, i: Int) = "vc/$variable/$i"

    private fun parts(path: String) = path.split('/')

    fun type(path: String): Type {
        val p = parts(path)
        return when {
            p.size >= 2 && p[0] == "bc" -> Type.COLOR
            p.size >= 3 && p[0] == "vc" -> Type.COLOR
            p.size >= 2 && p[0] == "b" -> Type.NUMBER
            p.size >= 3 && p[0] == "a" -> Type.NUMBER
            p.size < 3 || p[0] != "e" -> Type.OTHER
            p[2] == "t" || p[2] == "k" || p[2] == "c" -> if (p.size >= 4) Type.NUMBER else Type.OTHER
            p[2] == "img" -> Type.IMAGE
            p[2] == "tx" -> Type.TEXT
            p[2] == "txc" -> Type.COLOR
            p[2] == "tn" -> if (p.size >= 4) Type.NUMBER else Type.OTHER
            p[2] == "g" -> if (p.size >= 4) Type.NUMBER else Type.OTHER
            p[2] == "gc" -> Type.COLOR
            p[2] == "sh" || p[2] == "ln" || p[2] == "fk" || p[2] == "co" -> if (p.size >= 4) Type.NUMBER else Type.OTHER
            p[2] == "ff" -> if (p.size >= 5) Type.NUMBER else Type.OTHER
            p[2] == "shc" -> Type.COLOR
            p[2] == "kc" || p[2] == "xc" || p[2] == "pc" -> Type.COLOR
            p[2] == "xt" -> Type.TEXT
            p[2] == "m" -> when (p.size) {
                3 -> Type.MOTION
                4 -> Type.MOTION
                else -> if (p[4] == "anchor") Type.ANCHOR else Type.NUMBER
            }
            p[2] == "x" -> when (p.size) {
                3, 4 -> Type.EFFECT
                else -> if (p[4] == "anchor") Type.ANCHOR else Type.NUMBER
            }
            p[2] == "p" -> if (p.size == 3) Type.PARTICLES else Type.NUMBER
            else -> Type.OTHER
        }
    }

    // ---- numbers -------------------------------------------------------------------------------

    private val TRANSFORM_SPECS = listOf(
        ParamSpec("x", "X", -0.25f, 1.25f, 0.5f, track = TrackHint.WIDTH),
        ParamSpec("y", "Y", -0.25f, 1.25f, 0.5f, track = TrackHint.HEIGHT),
        ParamSpec("scale", "Scale", 0.1f, 4f, 1f, track = TrackHint.WIDTH),
        ParamSpec("scaleX", "Scale X", 0.1f, 4f, 1f, track = TrackHint.WIDTH),
        ParamSpec("scaleY", "Scale Y", 0.1f, 4f, 1f, track = TrackHint.HEIGHT),
        ParamSpec("rotation", "Rotation", -180f, 180f, 0f, track = TrackHint.ANGLE, format = "%.0f°"),
        ParamSpec("size", "Size", 0.05f, 1.5f, 0.72f, track = TrackHint.WIDTH),
        ParamSpec("opacity", "Opacity", 0f, 1f, 1f, track = TrackHint.OPACITY),
    )
    fun transformSpec(field: String) = TRANSFORM_SPECS.first { it.key == field }
    val transformSpecs get() = TRANSFORM_SPECS

    private val KEY_SPECS = listOf(
        ParamSpec("tolerance", "Tolerance", 0f, 1f, 0.25f, track = TrackHint.SOFTNESS),
        ParamSpec("softness", "Softness", 0f, 1f, 0.3f, track = TrackHint.SOFTNESS),
    )
    private val ADJUST_SPECS = listOf(
        ParamSpec("brightness", "Brightness", -1f, 1f, 0f, track = TrackHint.EXPOSURE),
        ParamSpec("contrast", "Contrast", -1f, 1f, 0f, track = TrackHint.CONTRAST),
        ParamSpec("saturation", "Saturation", -1f, 1f, 0f, track = TrackHint.SATURATION),
        ParamSpec("hue", "Hue", -180f, 180f, 0f, track = TrackHint.HUE, format = "%.0f°"),
    )
    val adjustSpecs get() = ADJUST_SPECS

    private val BACKDROP_SPECS = listOf(
        ParamSpec("speed", "Speed", -4f, 4f, 1f, ParamKind.INT, track = TrackHint.SPEED, format = "%.0f×"),
        ParamSpec("scale", "Size", 0f, 1f, 0.5f, track = TrackHint.WIDTH),
        ParamSpec("angle", "Angle", 0f, 180f, 30f, track = TrackHint.ANGLE, format = "%.0f°"),
        ParamSpec("opacity", "Opacity", 0f, 1f, 1f, track = TrackHint.OPACITY),
    )
    private val FAKE_SPECS = listOf(
        ParamSpec("panX", "Panning X", -3f, 3f, 0f, track = TrackHint.WIDTH, format = "%+.2f"),
        ParamSpec("panY", "Panning Y", -3f, 3f, 0f, track = TrackHint.HEIGHT, format = "%+.2f"),
    )
    fun fakeSpec(key: String) = FAKE_SPECS.first { it.key == key }
    val OPACITY_SPEC = ParamSpec("@opacity", "Opacity", 0f, 1f, 1f, track = TrackHint.OPACITY)
    /** Time offset of a motion / timed effect: share of the loop it runs later. */
    val OFFSET_SPEC = ParamSpec("offset", "Time offset", 0f, 1f, 0f, track = TrackHint.PLAIN, format = "%.2f loop")
    val EFFECT_OFFSET_SPEC = OFFSET_SPEC.copy(key = "@offset")
    private val ANCHOR_X = ParamSpec("x", "Anchor X", -1f, 1f, 0f, track = TrackHint.WIDTH)
    private val ANCHOR_Y = ParamSpec("y", "Anchor Y", -1f, 1f, 0f, track = TrackHint.HEIGHT)

    /** Range and kind of a number path (for links and the popup). */
    fun spec(doc: AnimDoc, path: String): ParamSpec? {
        val p = parts(path)
        if (p[0] == "b" && p.size >= 2) return BACKDROP_SPECS.firstOrNull { it.key == p[1] }
        if (p[0] == "a" && p.size >= 3) return if (p[2] == "x") ANCHOR_X else ANCHOR_Y
        if (p[0] != "e" || p.size < 4) return null
        val el = doc.element(p[1])
        return when (p[2]) {
            "t" -> TRANSFORM_SPECS.firstOrNull { it.key == p[3] } ?: LensSpecs.DEPTH.takeIf { p[3] == "depth" }
            "ln" -> LensSpecs.param(p[3])
            "fk" -> FAKE_SPECS.firstOrNull { it.key == p[3] }
            "co" -> ColliderSettings.SPECS.firstOrNull { it.key == p[3] }
            "ff" -> FIELD_SPECS.firstOrNull { it.key == p.getOrNull(4) }
            "k" -> KEY_SPECS.firstOrNull { it.key == p[3] }
            "c" -> ADJUST_SPECS.firstOrNull { it.key == p[3] }
            "g" -> BACKDROP_SPECS.firstOrNull { it.key == p[3] }
            "tn" -> TEXT_SPECS.firstOrNull { it.key == p[3] }
            "sh" -> ShapeSpecs.param(p[3])
            "m" -> if (p.size >= 5) { if (p[4] == "offset") OFFSET_SPEC else MotionSpecs.spec(p[3])?.param(p[4]) ?: MotionSpecs.WEIGHTS.firstOrNull { it.key == p[4] } ?: MoreMotionSpecs.param(p[3], p[4]) } else null
            "x" -> if (p.size >= 5) {
                if (p[4] == "@opacity") OPACITY_SPEC else if (p[4] == "@offset") EFFECT_OFFSET_SPEC
                else el?.mod(p[3])?.let { m -> m.spec.param(p[4]) ?: if (m.type == EffectType.NODE_FX) com.subspace.stickerlab.anim.NodeValues.spec(m, p[4]) else null }
            } else null
            "p" -> ParticleSpecs.param(p[3])
            else -> null
        }
    }

    fun number(doc: AnimDoc, path: String): Float? {
        val p = parts(path)
        if (p[0] == "b" && p.size >= 2) {
            val b = doc.backdrop
            return when (p[1]) { "speed" -> b.speed.toFloat(); "scale" -> b.scale; "angle" -> b.angle; "opacity" -> b.opacity; else -> null }
        }
        if (p[0] == "a" && p.size >= 3) {
            val a = doc.anchor(p[1]) ?: return null
            return if (p[2] == "x") a.x else a.y
        }
        if (p[0] != "e" || p.size < 4) return null
        val el = doc.element(p[1]) ?: return null
        return when (p[2]) {
            "t" -> with(el.transform) {
                when (p[3]) { "x" -> x; "y" -> y; "scale" -> scale; "scaleX" -> scaleX; "scaleY" -> scaleY; "rotation" -> rotation; "size" -> size; "opacity" -> opacity; "depth" -> depth; else -> null }
            }
            "k" -> when (p[3]) { "tolerance" -> el.key.tolerance; "softness" -> el.key.softness; else -> null }
            "c" -> with(el.adjust) { when (p[3]) { "brightness" -> brightness; "contrast" -> contrast; "saturation" -> saturation; "hue" -> hue; else -> null } }
            "g" -> patternNumber(el.pattern, p[3])
            "tn" -> textNumberOf(el.text, p[3])
            "sh" -> el.shapeValue(p[3])
            "ln" -> if (LensSpecs.param(p[3]) != null) LensSpecs.value(el.lens, p[3]) else null
            "fk" -> when (p[3]) { "panX" -> el.fake.panX; "panY" -> el.fake.panY; else -> null }
            "co" -> el.collider.value(p[3])
            "ff" -> el.forceFields.firstOrNull { it.id == p[3] }?.let { f -> p.getOrNull(4)?.let { fieldValue(f, it) } }
            "m" -> if (p.size >= 5) {
                val fx = el.motion.fx(p[3])
                when (p[4]) {
                    "amount" -> fx.amount; "speed" -> fx.speed.toFloat(); "extra" -> fx.extra; "offset" -> el.motion.offsetOf(p[3])
                    "wMove" -> fx.wMove; "wRotate" -> fx.wRotate; "wScale" -> fx.wScale
                    else -> MoreMotionSpecs.param(p[3], p[4])?.let { sp -> fx.v(p[4], sp.default) }
                }
            } else null
            "x" -> if (p.size >= 5) {
                val m = el.mod(p[3]) ?: return null
                if (p[4] == "@opacity") m.opacity else if (p[4] == "@offset") m.offset else m.p(p[4])
            } else null
            "p" -> el.particle(p[3])
            else -> null
        }
    }

    fun setNumber(doc: AnimDoc, path: String, value: Float): AnimDoc {
        val p = parts(path)
        val v = spec(doc, path)?.let { if (it.kind == ParamKind.FLOAT) value else Math.round(value).toFloat() } ?: value
        if (p[0] == "b" && p.size >= 2) {
            val b = doc.backdrop
            return doc.copy(
                backdrop = when (p[1]) {
                    "speed" -> b.copy(speed = Math.round(v)); "scale" -> b.copy(scale = v)
                    "angle" -> b.copy(angle = v); "opacity" -> b.copy(opacity = v); else -> b
                },
            )
        }
        if (p[0] == "a" && p.size >= 3) return doc.updateAnchor(p[1]) { if (p[2] == "x") it.copy(x = v) else it.copy(y = v) }
        if (p[0] != "e" || p.size < 4) return doc
        return doc.updateElement(p[1]) { el ->
            when (p[2]) {
                "t" -> el.copy(
                    transform = with(el.transform) {
                        when (p[3]) {
                            "x" -> copy(x = v); "y" -> copy(y = v); "scale" -> copy(scale = v); "scaleX" -> copy(scaleX = v); "scaleY" -> copy(scaleY = v); "rotation" -> copy(rotation = v)
                            "size" -> copy(size = v); "opacity" -> copy(opacity = v); "depth" -> copy(depth = v); else -> this
                        }
                    },
                )
                "k" -> el.copy(key = when (p[3]) { "tolerance" -> el.key.copy(tolerance = v); "softness" -> el.key.copy(softness = v); else -> el.key })
                "g" -> el.copy(pattern = patternSet(el.pattern, p[3], v))
                "tn" -> el.copy(text = textNumberSet(el.text, p[3], v))
                "sh" -> el.copy(shape = el.shape + (p[3] to v))
                "ln" -> if (LensSpecs.param(p[3]) != null) el.copy(lens = LensSpecs.with(el.lens, p[3], v)) else el
                "fk" -> when (p[3]) { "panX" -> el.copy(fake = el.fake.copy(panX = v)); "panY" -> el.copy(fake = el.fake.copy(panY = v)); else -> el }
                "co" -> el.copy(collider = el.collider.with(p[3], v))
                "ff" -> p.getOrNull(4)?.let { k -> el.copy(forceFields = el.forceFields.map { if (it.id == p[3]) fieldSet(it, k, v) else it }) } ?: el
                "c" -> el.copy(
                    adjust = with(el.adjust) {
                        when (p[3]) { "brightness" -> copy(brightness = v); "contrast" -> copy(contrast = v); "saturation" -> copy(saturation = v); "hue" -> copy(hue = v); else -> this }
                    },
                )
                "m" -> if (p.size >= 5) {
                    if (p[4] == "offset") el.copy(motion = el.motion.withOffset(p[3], v)) else {
                        val fx = el.motion.fx(p[3])
                        val nf = when (p[4]) {
                            "amount" -> fx.copy(amount = v); "speed" -> fx.copy(speed = Math.round(v)); "extra" -> fx.copy(extra = v)
                            "wMove" -> fx.copy(wMove = v); "wRotate" -> fx.copy(wRotate = v); "wScale" -> fx.copy(wScale = v)
                            else -> if (MoreMotionSpecs.param(p[3], p[4]) != null) fx.withP(p[4], v) else fx
                        }
                        el.copy(motion = el.motion.withFx(p[3], nf))
                    }
                } else el
                "x" -> if (p.size >= 5) {
                    el.updateMod(p[3]) { m ->
                        when (p[4]) { "@opacity" -> m.copy(opacity = v); "@offset" -> m.copy(offset = v); else -> m.copy(params = m.params + (p[4] to v)) }
                    }
                } else el
                "p" -> el.copy(particles = el.particles + (p[3] to v))
                else -> el
            }
        }
    }

    // ---- colors and text ----------------------------------------------------------------------

    /**
     * The colors that belong together with the one at [path] (the same effect, particle system,
     * text, shape or background), with their names, [path] among them; empty = it stands alone.
     */
    fun colorGroup(doc: AnimDoc, path: String): List<Pair<String, String>> {
        val p = parts(path)
        fun twoColors(pt: Pattern) = pt != Pattern.SOLID && pt != Pattern.RAINBOW
        if (p[0] == "bc") {
            return if (twoColors(doc.backdrop.pattern)) listOf(backdropColor("a") to "Color 1", backdropColor("b") to "Color 2") else emptyList()
        }
        if (p[0] != "e" || p.size < 3) return emptyList()
        val el = doc.element(p[1]) ?: return emptyList()
        val id = el.id
        return when (p[2]) {
            "gc" -> if (twoColors(el.pattern.pattern)) listOf(bgColor(id, "a") to "Color 1", bgColor(id, "b") to "Color 2") else emptyList()
            "txc" -> listOf(textColor(id, "fill") to "Fill", textColor(id, "outline") to "Outline")
            "shc" -> ShapeSpecs.colors.map { shapeColor(id, it.key) to it.label }
            "pc" -> (ParticleSpecs.colors + ParticleSpecs.trailColors).map { particleColor(id, it.key) to it.label }
            "xc" -> {
                val m = el.mod(p.getOrNull(3).orEmpty()) ?: return emptyList()
                val spec = m.spec ?: return emptyList()
                // gradient stops go with stops, the effect's named colors with each other
                val hidden = spec.color(p.getOrNull(4).orEmpty())?.hidden ?: false
                spec.colors.filter { it.hidden == hidden && GroupFx.shows(m, it) }.map { modColor(id, m.id, it.key) to it.label }
            }
            else -> emptyList()
        }.takeIf { it.size > 1 } ?: emptyList()
    }

    /**
     * Short marks for color [names] (for the picker's bubbles): a trailing number when they are
     * numbered ("Color 2" → 2), else their first letter (Fill / Outline → F / O, Primary /
     * Secondary → P / S), else 1, 2, 3…
     */
    fun colorMarks(names: List<String>): List<String> {
        val nums = names.map { Regex("(\\d+)\\s*$").find(it)?.groupValues?.get(1) }
        if (nums.all { it != null } && nums.toSet().size == names.size) return nums.map { it!! }
        val letters = names.map { it.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?" }
        if (letters.toSet().size == names.size) return letters
        return names.indices.map { (it + 1).toString() }
    }

    fun color(doc: AnimDoc, path: String): Int? {
        val p = parts(path)
        if (p[0] == "bc" && p.size >= 2) return if (p[1] == "a") doc.backdrop.colorA else doc.backdrop.colorB
        if (p[0] == "vc" && p.size >= 3) return Variables.of(doc, p[1])?.stops?.getOrNull(p[2].toIntOrNull() ?: -1)?.color
        if (p[0] != "e" || p.size < 3) return null
        val el = doc.element(p[1]) ?: return null
        return when (p[2]) {
            "kc" -> el.key.colorArgb
            "gc" -> if (p.getOrNull(3) == "b") el.pattern.colorB else el.pattern.colorA
            "xc" -> if (p.size >= 5) el.mod(p[3])?.c(p[4]) else null
            "pc" -> if (p.size >= 4) el.particleColor(p[3]) else null
            "txc" -> if (p.getOrNull(3) == "outline") el.text.outlineArgb else el.text.colorArgb
            "shc" -> if (p.size >= 4) el.shapeColor(p[3]) else null
            else -> null
        }
    }

    fun setColor(doc: AnimDoc, path: String, c: Int): AnimDoc {
        val p = parts(path)
        if (p[0] == "bc" && p.size >= 2) {
            return doc.copy(backdrop = if (p[1] == "a") doc.backdrop.copy(colorA = c) else doc.backdrop.copy(colorB = c))
        }
        if (p[0] == "vc" && p.size >= 3) {
            val i = p[2].toIntOrNull() ?: return doc
            return doc.copy(variables = doc.variables.map { v ->
                if (v.id != p[1] || i !in v.stops.indices) v else v.copy(stops = v.stops.mapIndexed { k, s -> if (k == i) s.copy(color = c) else s })
            })
        }
        if (p[0] != "e" || p.size < 3) return doc
        return doc.updateElement(p[1]) { el ->
            when (p[2]) {
                "kc" -> el.copy(key = el.key.copy(colorArgb = c))
                "gc" -> el.copy(pattern = if (p.getOrNull(3) == "b") el.pattern.copy(colorB = c) else el.pattern.copy(colorA = c))
                "xc" -> if (p.size >= 5) el.updateMod(p[3]) { it.copy(colors = it.colors + (p[4] to c)) } else el
                "pc" -> if (p.size >= 4) el.copy(particleColors = el.particleColors + (p[3] to c)) else el
                "txc" -> el.copy(text = if (p.getOrNull(3) == "outline") el.text.copy(outlineArgb = c) else el.text.copy(colorArgb = c))
                "shc" -> if (p.size >= 4) el.copy(shapeColors = el.shapeColors + (p[3] to c)) else el
                else -> el
            }
        }
    }

    fun text(doc: AnimDoc, path: String): String? {
        val p = parts(path)
        if (p[0] == "e" && p.size == 3 && p[2] == "tx") return doc.element(p[1])?.takeIf { it.kind == ElementKind.TEXT }?.text?.text
        if (p[0] != "e" || p.size < 4 || p[2] != "xt") return null
        return doc.element(p[1])?.mod(p[3])?.text
    }

    fun setText(doc: AnimDoc, path: String, t: String): AnimDoc {
        val p = parts(path)
        if (p[0] == "e" && p.size == 3 && p[2] == "tx") return doc.updateElement(p[1]) { el -> el.copy(text = el.text.copy(text = t)) }
        if (p[0] != "e" || p.size < 4 || p[2] != "xt") return doc
        return doc.updateElement(p[1]) { el -> el.updateMod(p[3]) { it.copy(text = t) } }
    }

    // ---- pictures -------------------------------------------------------------------------------

    /** An image's picture (file name in the project). */
    fun image(doc: AnimDoc, path: String): String? {
        val p = parts(path)
        if (p[0] != "e" || p.size < 3 || p[2] != "img") return null
        return doc.element(p[1])?.takeIf { it.isImage }?.image
    }

    fun setImage(doc: AnimDoc, path: String, image: String): AnimDoc {
        val p = parts(path)
        if (p[0] != "e" || p.size < 3 || p[2] != "img") return doc
        return doc.updateElement(p[1]) { if (it.isImage) it.copy(image = image, placeholder = false) else it }
    }

    // ---- whole groups ---------------------------------------------------------------------------

    fun anchorRef(doc: AnimDoc, path: String): AnchorRef? {
        val p = parts(path)
        if (p[0] != "e" || p.size < 5 || p[4] != "anchor") return null
        val el = doc.element(p[1]) ?: return null
        return when (p[2]) {
            "m" -> el.motion.fx(p[3]).anchor
            "x" -> el.mod(p[3])?.anchor
            else -> null
        }
    }

    fun setAnchorRef(doc: AnimDoc, path: String, a: AnchorRef): AnimDoc {
        val p = parts(path)
        if (p[0] != "e" || p.size < 5 || p[4] != "anchor") return doc
        return doc.updateElement(p[1]) { el ->
            when (p[2]) {
                "m" -> el.copy(motion = el.motion.withFx(p[3], el.motion.fx(p[3]).copy(anchor = a)))
                "x" -> el.updateMod(p[3]) { it.copy(anchor = a) }
                else -> el
            }
        }
    }

    // ---- labels ---------------------------------------------------------------------------------

    /** Readable name of a path, e.g. "Image 2 › Glow › Radius". */
    fun label(doc: AnimDoc, path: String): String {
        val p = parts(path)
        if (p[0] == "b") return "Backdrop › " + (BACKDROP_SPECS.firstOrNull { it.key == p.getOrNull(1) }?.label ?: p.getOrNull(1).orEmpty())
        if (p[0] == "bc") return "Backdrop › Color " + if (p.getOrNull(1) == "a") "1" else "2"
        if (p[0] == "vc") return "🌐 " + (Variables.of(doc, p.getOrNull(1))?.name ?: "?") + " › Stop " + ((p.getOrNull(2)?.toIntOrNull() ?: 0) + 1)
        if (p[0] == "a") return "Anchor " + (doc.anchor(p.getOrNull(1))?.name ?: "?") + " › " + p.getOrNull(2).orEmpty().uppercase()
        if (p[0] != "e" || p.size < 2) return path
        val el = doc.element(p[1])
        val elName = el?.name?.ifBlank { el.kind.label } ?: "(deleted)"
        if (p.size < 3) return elName
        val rest = when (p[2]) {
            "t" -> "Transform › " + (TRANSFORM_SPECS.firstOrNull { it.key == p.getOrNull(3) }?.label ?: LensSpecs.DEPTH.label.takeIf { p.getOrNull(3) == "depth" } ?: "")
            "ln" -> "Lens › " + (LensSpecs.param(p.getOrNull(3).orEmpty())?.label ?: p.getOrNull(3).orEmpty())
            "k" -> "Key › " + (KEY_SPECS.firstOrNull { it.key == p.getOrNull(3) }?.label ?: "")
            "kc" -> "Key color"
            "c" -> "Color › " + (ADJUST_SPECS.firstOrNull { it.key == p.getOrNull(3) }?.label ?: "")
            "img" -> "Picture"
            "tx" -> "Text"
            "txc" -> "Text › " + if (p.getOrNull(3) == "outline") "Outline color" else "Color"
            "tn" -> "Text › " + (TEXT_SPECS.firstOrNull { it.key == p.getOrNull(3) }?.label ?: "")
            "g" -> "Panel › " + (BACKDROP_SPECS.firstOrNull { it.key == p.getOrNull(3) }?.label ?: "")
            "gc" -> "Panel › Color " + if (p.getOrNull(3) == "b") "2" else "1"
            "sh" -> "Shape › " + (ShapeSpecs.param(p.getOrNull(3).orEmpty())?.label ?: p.getOrNull(3).orEmpty())
            "shc" -> "Shape › " + (ShapeSpecs.color(p.getOrNull(3).orEmpty())?.label ?: "Color")
            "ff" -> "Force field ${el?.forceFields?.indexOfFirst { it.id == p.getOrNull(3) }?.takeIf { it >= 0 }?.let { it + 1 } ?: "(deleted)"} › " + (FIELD_SPECS.firstOrNull { it.key == p.getOrNull(4) }?.label ?: p.getOrNull(4).orEmpty())
            "co" -> "Collider › " + (ColliderSettings.SPECS.firstOrNull { it.key == p.getOrNull(3) }?.label ?: p.getOrNull(3).orEmpty())
            "fk" -> "Fake motion › " + (FAKE_SPECS.firstOrNull { it.key == p.getOrNull(3) }?.label ?: p.getOrNull(3).orEmpty())
            "m" -> {
                val ms = p.getOrNull(3)?.let { MotionSpecs.spec(it) }
                when {
                    p.size == 3 -> "Motion (all)"
                    p.size == 4 -> "Motion › ${ms?.label ?: p[3]}"
                    p[4] == "anchor" -> "Motion › ${ms?.label ?: p[3]} › Anchor"
                    p[4] == "offset" -> "Motion › ${ms?.label ?: p[3]} › Time offset"
                    else -> "Motion › ${ms?.label ?: p[3]} › ${ms?.param(p[4])?.label ?: p[4]}"
                }
            }
            "x", "xc", "xt" -> {
                val m = p.getOrNull(3)?.let { el?.mod(it) }
                val mn = m?.title ?: "(deleted effect)"
                when {
                    p[2] == "xt" -> "$mn › Text"
                    p[2] == "xc" -> "$mn › " + (m?.spec?.color(p.getOrNull(4).orEmpty())?.label ?: m?.let { nodeLabel(it, p.getOrNull(4).orEmpty()) } ?: "Color")
                    p.size == 3 -> "Effects (all)"
                    p.size == 4 -> mn
                    p[4] == "anchor" -> "$mn › Anchor"
                    p[4] == "@opacity" -> "$mn › Opacity"
                    p[4] == "@offset" -> "$mn › Time offset"
                    else -> "$mn › " + (m?.spec?.param(p[4])?.label ?: m?.let { nodeLabel(it, p[4]) } ?: p[4])
                }
            }
            "p" -> if (p.size == 3) "Particles (all)" else "Particles › " + (ParticleSpecs.param(p[3])?.label ?: p[3])
            "pc" -> "Particles › " + (ParticleSpecs.color(p.getOrNull(3).orEmpty())?.label ?: "Color")
            else -> p.drop(2).joinToString(" › ")
        }
        return "$elName › $rest"
    }

    /** The name of a Node effect's node value ("Noise texture: Scale"), null for other effects. */
    private fun nodeLabel(m: Effect, key: String): String? =
        if (m.type == EffectType.NODE_FX) com.subspace.stickerlab.anim.NodeValues.label(m, key) else null

    /** False when the element / effect / anchor of [path] no longer exists. */
    fun exists(doc: AnimDoc, path: String): Boolean {
        val p = parts(path)
        return when (p[0]) {
            "b", "bc" -> true
            "a" -> doc.anchor(p.getOrNull(1)) != null
            "vc" -> Variables.of(doc, p.getOrNull(1))?.stops?.indices?.contains(p.getOrNull(2)?.toIntOrNull() ?: -1) == true
            "e" -> {
                val el = doc.element(p.getOrNull(1)) ?: return false
                if (p.getOrNull(2) in listOf("x", "xc", "xt") && p.size >= 4) el.mod(p[3]) != null
                else if (p.getOrNull(2) == "ff" && p.size >= 4) el.forceFields.any { it.id == p[3] } else true
            }
            else -> false
        }
    }

    /** The element a path belongs to (null = scene). */
    fun elementOf(path: String): String? = parts(path).let { if (it[0] == "e" && it.size >= 2) it[1] else null }
}
