package com.subspace.stickerlab.data

/** Upgrades version 1 documents (one sticker, fixed color effects) to the scene format. */
object Migration {
    const val VERSION = 2
    const val FIRST_ELEMENT = "sticker1"

    fun upgrade(doc: AnimDoc, image: String = LabStore.STICKER): AnimDoc {
        if (doc.version >= VERSION) return backdropToElement(keysToEffects(doc))
        return backdropToElement(keysToEffects(upgradeV1(doc, image)))
    }

    /**
     * The old scene backdrop (behind everything) becomes a Background element at the bottom; links
     * and input fields of its values move along.
     */
    fun backdropToElement(doc: AnimDoc): AnimDoc {
        val bd = doc.backdrop
        if (!bd.on || bd.place != PatternPlace.BEHIND) return doc
        val id = if (doc.element("background") == null) "background" else Ids.new("bg")
        val el = Element(id = id, name = "Background", kind = ElementKind.BACKGROUND, pattern = bd.copy(on = true))
        fun mv(p: String) = when {
            p.startsWith("b/") -> "e/$id/g/" + p.removePrefix("b/")
            p.startsWith("bc/") -> "e/$id/gc/" + p.removePrefix("bc/")
            else -> p
        }
        return doc.copy(
            elements = listOf(el) + doc.elements,
            backdrop = BackdropSettings(),
            links = doc.links.map { it.copy(source = mv(it.source), target = mv(it.target)) },
            inputs = doc.inputs.map { it.copy(path = mv(it.path)) },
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

    fun keyMod(k: KeySettings) = VisualMod(
        id = Ids.new("fx"), type = ModType.COLOR_KEY,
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
            name = "Sticker",
            kind = ElementKind.STICKER,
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
    fun colorMods(c: ColorSettings): List<VisualMod> {
        val out = ArrayList<VisualMod>()
        fun add(type: ModType, on: Boolean, params: Map<String, Float>, colors: Map<String, Int> = emptyMap()) {
            out += VisualMod(id = Ids.new("fx"), type = type, on = on && c.on, params = params, colors = colors)
        }
        if (c.saturation != 0f || c.contrast != 0f || c.brightness != 0f) {
            add(ModType.ADJUST, true, mapOf("brightness" to c.brightness, "contrast" to c.contrast, "saturation" to c.saturation))
        }
        if (c.hueCycle.on) add(ModType.HUE_CYCLE, true, mapOf("amount" to c.hueCycle.amount, "speed" to c.hueCycle.speed.toFloat()))
        if (c.strobe.on) add(ModType.STROBE, true, mapOf("amount" to c.strobe.amount, "speed" to c.strobe.speed.toFloat()))
        if (c.invert.on) add(ModType.INVERT_FLASH, true, mapOf("amount" to c.invert.amount, "speed" to c.invert.speed.toFloat()))
        if (c.rainbow.on) {
            add(ModType.RAINBOW, true, mapOf("amount" to c.rainbow.amount, "speed" to c.rainbow.speed.toFloat(), "width" to c.rainbow.extra, "angle" to c.rainbowAngle))
        }
        if (c.tint.on) add(ModType.TINT_PULSE, true, mapOf("amount" to c.tint.amount, "speed" to c.tint.speed.toFloat()), mapOf("color" to c.tintArgb))
        return out
    }

    fun patternMod(bd: BackdropSettings, keyed: Boolean): VisualMod {
        val blend = when (bd.blend) {
            PatternBlend.NORMAL -> ModBlend.OVER
            PatternBlend.COLOR -> ModBlend.COLOR
            PatternBlend.MULTIPLY -> ModBlend.MULTIPLY
            PatternBlend.SCREEN -> ModBlend.SCREEN
            PatternBlend.OVERLAY -> ModBlend.OVERLAY
        }
        return VisualMod(
            id = Ids.new("fx"), type = ModType.PATTERN,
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
