package com.subspace.stickerlab.data

import com.subspace.stickerlab.anim.ScreenDefault

/**
 * The mask every effect has ([Effect.clip], "Mask"): it shows only where the mask is. At its defaults that is the shape
 * of what the element shows so far; its other settings, kept with the effect's own under keys starting with "@mask",
 * make it any mask the Mask effect knows ([Masks]). It runs as one: [spread] puts a Mask that cuts the effect in front of it.
 */
object EffectMask {
    const val SOURCE = "@masksource"
    /** What the element shows so far: its picture with the effects before this one. */
    const val SO_FAR = 0
    /** The element's picture without any effect. */
    const val ELEMENT = 1
    /** What the effect before this one draws. */
    const val EFFECT_BEFORE = 2
    /** From here on: the first sources of [Masks] (up to an effect), in their order. */
    const val FIRST = 3
    /** What the effect after this one draws. */
    const val EFFECT_AFTER = 14

    /** The [Masks] source behind each of these. */
    private val SOURCES = listOf(Masks.FROM_SELF, Masks.FROM_ALONE, Masks.FROM_EFFECT_BEFORE) + (0..Masks.FROM_EFFECT) + listOf(Masks.FROM_FRONT, Masks.FROM_ABOVE, Masks.FROM_EFFECT_AFTER)
    /** Source [own] of an effect's mask as one of [Masks], and back. */
    fun toMasks(own: Int): Int = SOURCES[own.coerceIn(0, SOURCES.size - 1)]
    fun fromMasks(source: Int): Int = SOURCES.indexOf(source).coerceAtLeast(0)

    private const val PRE = "@mask"
    /** The Mask effect's setting behind [key]. */
    private fun of(key: String) = PRE + key
    fun key(key: String) = of(key)
    /** [key] is one of the mask's settings (not whether it is on). */
    fun isSetting(key: String) = key.startsWith(PRE) && key != ON

    /** The grab write that keeps the element without effects ([ELEMENT]); never saved. */
    private const val OWN = "\u0002own"
    /** After an effect's id: the id of its mask. */
    const val MARK = "~mask"

    /**
     * Set with the mask switched on ([with]) for what fills the frame whatever [Effect.clip] says ([WHOLE]): projects have that
     * on there from the start, without anything being cut.
     */
    private const val ON = "@maskon"
    private val WHOLE = setOf(EffectType.BACKGROUND, EffectType.SHAPE_PATTERN, EffectType.LINE_PATTERN)
    private fun fills(m: Effect) = m.type in WHOLE && m.i("area") != 1

    /** The mask of [m] is on: what its switch shows. */
    fun on(m: Effect): Boolean = m.clip && (!fills(m) || used(m))

    /** [m] with its mask switched [on] or off. */
    fun with(m: Effect, on: Boolean): Effect = m.copy(clip = on, params = if (on && fills(m)) m.params + (ON to 1f) else m.params - ON)

    val params: List<ParamSpec> by lazy {
        fun shown(key: String): ((String) -> Float) -> Boolean {
            val was = Masks.spec.param(key)!!.visible
            return { k -> was == null || was { s -> if (s == Masks.SOURCE) toMasks(Math.round(k(SOURCE))).toFloat() else k(of(s)) } }
        }
        listOf(ParamSpec(SOURCE, "Mask from", 0f, SOURCES.size - 1f, 0f, ParamKind.CHOICE, SOURCES.map { Masks.spec.param(Masks.SOURCE)!!.options[it] }, menu = true)) +
            Masks.spec.params.filter { it.key != Masks.SOURCE && it.key != Masks.CUTS }.map { p ->
                p.copy(
                    key = of(p.key), default = if (p.key == Masks.HIDE) 0f else p.default,
                    visible = when (p.key) {
                        // (the effect before is always drawn, too)
                        Masks.HIDE -> { k -> Math.round(k(SOURCE)) != EFFECT_BEFORE && shown(p.key)(k) }
                        else -> shown(p.key)
                    },
                )
            }
    }
    private val byKey by lazy { params.associateBy { it.key } }
    fun param(key: String): ParamSpec? = if (key.startsWith(PRE)) byKey[key] else null

    /** [m] can have another mask than its element's shape: not letters, bones, masks and grabs, nor what is drawn in place of what is below it. */
    fun offered(m: Effect): Boolean = !m.type.isText && m.type != EffectType.MASK && m.type != EffectType.GRAB_PASS && m.type != EffectType.BEND && !Grabs.bends(m)

    /** [m] has a mask that is more than the shape. Cheap: asked for every effect of every frame. */
    fun used(m: Effect): Boolean = m.clip && m.params.isNotEmpty() && m.params.any { (k, v) -> k.startsWith(PRE) && v != byKey[k]?.default } && offered(m)

    /** The mask of [m] as a Mask effect (without what it cuts); its [Effect.text] and [Effect.cutElement] are [Effect.maskText] and [Effect.maskElement]. */
    fun asMask(m: Effect): Effect {
        val at = m.i(SOURCE)
        return m.copy(
            type = EffectType.MASK, colors = emptyMap(), text = m.maskText, cutElement = m.maskElement, opacity = 1f, blend = ModBlend.REPLACE, clip = false,
            timing = TimeCurve(), offset = 0f, gradientVar = null, graph = null, shader = null, anchor = AnchorRef(),
            params = Masks.spec.params.associate { p -> p.key to if (p.key == Masks.SOURCE) toMasks(at).toFloat() else if (p.key == Masks.CUTS) 0f else m.p(of(p.key)) },
        )
    }

    /** [m] with the mask [mask] ([asMask], changed). */
    fun withMask(m: Effect, mask: Effect): Effect = m.copy(
        maskText = mask.text, maskElement = mask.cutElement,
        params = m.params + mask.params.filterKeys { it != Masks.CUTS && it != Masks.SOURCE && it in Masks.spec.params.map { p -> p.key } }.mapKeys { of(it.key) },
    )

    /** What [m] draws can be the mask of the effect beside it. */
    fun canBe(m: Effect) = m.on && m.opacity > 0f && offered(m)

    /** A Mask effect whose source goes by where it stands on its element. */
    private fun placed(m: Effect) = m.type == EffectType.MASK && m.i(Masks.SOURCE).let { it == Masks.FROM_EFFECT_BEFORE || it == Masks.FROM_EFFECT_AFTER || it == Masks.FROM_ALONE }

    /** [m] is another effect, or several, as it is drawn ([spread]). */
    fun works(m: Effect) = used(m) || placed(m)

    /** [doc] with the mask of every effect that has one as a Mask effect of its own in front of it. */
    fun spread(doc: AnimDoc): AnimDoc {
        if (doc.elements.none { e -> e.mods.any(::works) } && doc.camera.mods.none(::works)) return doc
        return doc.copy(elements = doc.elements.map(::spread), camera = spread(doc.camera))
    }

    private fun spread(e: Element): Element {
        if (e.mods.none(::works)) return e
        fun beside(k: Int, after: Boolean) = (if (after) e.mods.drop(k + 1).firstOrNull(::canBe) else e.mods.take(k).lastOrNull(::canBe))?.let { Props.mod(e.id, it.id) } ?: ""
        /** [mask], at place [k], with what stands beside it or the element alone as its source. */
        fun sourced(mask: Effect, k: Int): Effect {
            fun from(source: Int, text: String) = mask.copy(text = text, params = mask.params + (Masks.SOURCE to source.toFloat()))
            return when (mask.i(Masks.SOURCE)) {
                Masks.FROM_EFFECT_BEFORE -> from(Masks.FROM_EFFECT, beside(k, false))
                Masks.FROM_EFFECT_AFTER -> from(Masks.FROM_EFFECT, beside(k, true))
                Masks.FROM_ALONE -> from(Masks.FROM_GRAB, OWN)
                else -> mask
            }
        }
        val out = ArrayList<Effect>()
        var alone = false
        for ((k, m) in e.mods.withIndex()) {
            if (placed(m)) { if (m.i(Masks.SOURCE) == Masks.FROM_ALONE) alone = true; out += sourced(m, k); continue }
            if (!used(m)) { out += m; continue }
            // (both at the place and step the effect would have had)
            val screen = ScreenDefault.on(m, e); val step = RenderSteps.of(e, m)
            var mask = asMask(m).copy(id = m.id + MARK, screen = screen, renderStep = step).let { it.copy(params = it.params + (Masks.CUTS to Masks.CUTS_EFFECT.toFloat())) }
            if (m.i(SOURCE) == ELEMENT) alone = true
            if (m.i(SOURCE) == EFFECT_BEFORE) mask = mask.copy(params = mask.params + (Masks.HIDE to 0f))
            mask = sourced(mask, k)
            out += mask; out += m.copy(clip = false, screen = screen, renderStep = step)
        }
        if (alone) {
            // before the first effect (a Panel's picture are its first Backgrounds)
            val at = if (e.kind == ElementKind.BACKGROUND) out.indexOfFirst { it.type != EffectType.BACKGROUND }.coerceAtLeast(0) else 0
            out.add(at, Effect.create(EffectType.GRAB_PASS).copy(id = OWN, text = OWN, screen = false, renderStep = RenderStep.OWN))
        }
        return e.copy(mods = out)
    }
}
