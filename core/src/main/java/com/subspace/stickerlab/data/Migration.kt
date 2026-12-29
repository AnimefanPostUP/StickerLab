package com.subspace.stickerlab.data

/** Upgrades version 1 documents (one image, fixed color effects) to the scene format. */
object Migration {
    const val VERSION = 2
    const val FIRST_ELEMENT = "sticker1"

    fun upgrade(doc: AnimDoc, image: String = LabStore.STICKER): AnimDoc {
        if (doc.version >= VERSION) return drawingsToTextures(patternsToEffects(backdropToElement(keysToEffects(doc))))
        return drawingsToTextures(patternsToEffects(backdropToElement(keysToEffects(upgradeV1(doc, image)))))
    }

    /** Shapes with a drawing of their own (before the drawing was a kind of its own) become Textures. */
    fun drawingsToTextures(doc: AnimDoc): AnimDoc =
        if (doc.elements.none(::isOldTexture)) doc else doc.copy(elements = doc.elements.map(::drawingToTexture))

    fun drawingToTexture(e: Element): Element = if (isOldTexture(e)) e.copy(kind = ElementKind.TEXTURE) else e

    private fun isOldTexture(e: Element) = e.kind == ElementKind.SHAPE && e.art != null

    /**
     * Background elements with a pattern of their own (before backgrounds were effects): it
     * becomes their first effect, a Background effect of the matching basic variation (same id
     * every time, as this also runs on every frame drawn). Links and global values of its values move along.
     */
    fun patternsToEffects(doc: AnimDoc): AnimDoc {
        if (doc.elements.none { it.kind == ElementKind.BACKGROUND && it.pattern.on }) return doc
        val paths = HashMap<String, String>()
        val elements = doc.elements.map { e ->
            if (e.kind != ElementKind.BACKGROUND || !e.pattern.on) e else {
                val m = backgroundMod(e.pattern, "fx_${e.id}_bg")
                for ((old, new) in listOf("speed" to "speed", "scale" to "scale", "angle" to "angle", "opacity" to "@opacity")) {
                    paths[Props.bg(e.id, old)] = Props.modParam(e.id, m.id, new)
                }
                paths[Props.bgColor(e.id, "a")] = Props.modColor(e.id, m.id, "c1")
                paths[Props.bgColor(e.id, "b")] = Props.modColor(e.id, m.id, "c2")
                e.copy(mods = listOf(m) + e.mods, pattern = BackdropSettings())
            }
        }
        fun mv(p: String) = paths[p] ?: p
        return doc.copy(
            elements = elements,
            links = doc.links.map { it.copy(source = mv(it.source), target = mv(it.target)) },
            globals = doc.globals.map { it.copy(path = mv(it.path)) },
        )
    }

    /** Pattern [b] as a Background effect (its basic variation, colors, speed, size, angle, opacity). */
    fun backgroundMod(b: BackdropSettings, id: String = Ids.new("fx")) = Effect(
        id = id, type = EffectType.BACKGROUND, label = b.pattern.label, opacity = b.opacity,
        params = mapOf(
            "style" to (com.subspace.stickerlab.anim.BgStyles.BASICS + b.pattern.ordinal).toFloat(),
            "speed" to b.speed.toFloat(), "scale" to b.scale, "angle" to b.angle,
        ),
        colors = mapOf("c1" to b.colorA, "c2" to b.colorB, "c3" to 0xFFFFFFFF.toInt()),
    )

    /** Background [e] restyled to pattern [b]: its first Background effect replaced (else one added first). */
    fun withPattern(e: Element, b: BackdropSettings): Element {
        val i = e.mods.indexOfFirst { it.type == EffectType.BACKGROUND }
        if (i < 0) return e.copy(mods = listOf(backgroundMod(b)) + e.mods, pattern = BackdropSettings())
        val m = backgroundMod(b, e.mods[i].id)
        return e.copy(mods = e.mods.toMutableList().also { it[i] = m }, pattern = BackdropSettings())
    }

    /**
     * The old scene backdrop (behind everything) becomes a Background element at the bottom; links
     * and global values of its values move along.
     */
    fun backdropToElement(doc: AnimDoc): AnimDoc {
        val bd = doc.backdrop
        if (!bd.on || bd.place != PatternPlace.BEHIND) return doc
        val id = if (doc.element("background") == null) "background" else Ids.new("bg")
        val el = Element(id = id, name = "Panel", kind = ElementKind.BACKGROUND, pattern = bd.copy(on = true))
        fun mv(p: String) = when {
            p.startsWith("b/") -> "e/$id/g/" + p.removePrefix("b/")
            p.startsWith("bc/") -> "e/$id/gc/" + p.removePrefix("bc/")
            else -> p
        }
        return doc.copy(
            elements = listOf(el) + doc.elements,
            backdrop = BackdropSettings(),
            links = doc.links.map { it.copy(source = mv(it.source), target = mv(it.target)) },
            globals = doc.globals.map { it.copy(path = mv(it.path)) },
        )
    }

    /** Elements with the old color key get it as a Color key effect (first in their stack). */
    fun keysToEffects(doc: AnimDoc): AnimDoc {
        if (doc.elements.none { it.key.on }) return doc
        return doc.copy(
            elements = doc.elements.map { e ->
                if (!e.key.on) e else e.copy(mods = listOf(keyMod(e.key)) + e.mods, key = KeySettings())
            },
        )
    }

    fun keyMod(k: KeySettings) = Effect(
        id = Ids.new("fx"), type = EffectType.COLOR_KEY,
        params = mapOf(
            "tolerance" to k.tolerance, "softness" to k.softness,
            "contiguous" to if (k.contiguous) 1f else 0f, "invert" to if (k.invert) 1f else 0f,
        ),
        colors = mapOf("color" to k.colorArgb),
    )

    private fun upgradeV1(doc: AnimDoc, image: String): AnimDoc {
        val bd = doc.backdrop
        val mods = colorMods(doc.color).toMutableList()
        var sceneBackdrop = bd
        if (bd.on && bd.place != PatternPlace.BEHIND) {
            mods += patternMod(bd, keyed = bd.place == PatternPlace.KEYED)
            sceneBackdrop = bd.copy(on = false, place = PatternPlace.BEHIND)
        }
        val el = Element(
            id = FIRST_ELEMENT,
            name = "Image",
            kind = ElementKind.IMAGE,
            image = image,
            transform = Transform(size = doc.output.stickerScale),
            motion = doc.motion,
            key = doc.key,
            mods = mods,
        )
        return doc.copy(
            version = VERSION,
            elements = if (doc.elements.isEmpty()) listOf(el) else doc.elements,
            backdrop = sceneBackdrop,
            // the old fields are no longer read
            motion = MotionSettings(),
            color = ColorSettings(),
            key = KeySettings(),
        )
    }

    /** The fixed color effects of version 1 as a stack of effects (same order as the old renderer). */
    fun colorMods(c: ColorSettings): List<Effect> {
        val out = ArrayList<Effect>()
        fun add(type: EffectType, on: Boolean, params: Map<String, Float>, colors: Map<String, Int> = emptyMap()) {
            out += Effect(id = Ids.new("fx"), type = type, on = on && c.on, params = params, colors = colors)
        }
        if (c.saturation != 0f || c.contrast != 0f || c.brightness != 0f) {
            add(EffectType.ADJUST, true, mapOf("brightness" to c.brightness, "contrast" to c.contrast, "saturation" to c.saturation))
        }
        if (c.hueCycle.on) add(EffectType.HUE_CYCLE, true, mapOf("amount" to c.hueCycle.amount, "speed" to c.hueCycle.speed.toFloat()))
        if (c.strobe.on) add(EffectType.STROBE, true, mapOf("amount" to c.strobe.amount, "speed" to c.strobe.speed.toFloat()))
        if (c.invert.on) add(EffectType.INVERT_FLASH, true, mapOf("amount" to c.invert.amount, "speed" to c.invert.speed.toFloat()))
        if (c.rainbow.on) {
            add(EffectType.RAINBOW, true, mapOf("amount" to c.rainbow.amount, "speed" to c.rainbow.speed.toFloat(), "width" to c.rainbow.extra, "angle" to c.rainbowAngle))
        }
        if (c.tint.on) add(EffectType.TINT_PULSE, true, mapOf("amount" to c.tint.amount, "speed" to c.tint.speed.toFloat()), mapOf("color" to c.tintArgb))
        return out
    }

    fun patternMod(bd: BackdropSettings, keyed: Boolean): Effect {
        val blend = when (bd.blend) {
            PatternBlend.NORMAL -> ModBlend.OVER
            PatternBlend.COLOR -> ModBlend.COLOR
            PatternBlend.MULTIPLY -> ModBlend.MULTIPLY
            PatternBlend.SCREEN -> ModBlend.SCREEN
            PatternBlend.OVERLAY -> ModBlend.OVERLAY
        }
        return Effect(
            id = Ids.new("fx"), type = EffectType.PATTERN,
            blend = if (keyed) ModBlend.BEHIND else blend,
            opacity = bd.opacity, clip = !keyed,
            params = mapOf(
                "pattern" to bd.pattern.ordinal.toFloat(), "area" to if (keyed) 1f else 0f,
                "speed" to bd.speed.toFloat(), "scale" to bd.scale, "angle" to bd.angle,
            ),
            colors = mapOf("a" to bd.colorA, "b" to bd.colorB),
        )
    }
}
