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
    /** From here on: the sources of [Masks], in their order. */
    const val FIRST = 3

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
            return { k -> was == null || was { s -> if (s == Masks.SOURCE) (k(SOURCE) - FIRST).let { if (it < 0f) Masks.FROM_EFFECT.toFloat() else it } else k(of(s)) } }
        }
        listOf(ParamSpec(SOURCE, "Mask from", 0f, FIRST + 8f, 0f, ParamKind.CHOICE, listOf("Element so far", "Element alone", "Effect before it") + Masks.spec.param(Masks.SOURCE)!!.options, menu = true)) +
            Masks.spec.params.filter { it.key != Masks.SOURCE && it.key != Masks.CUTS }.map { p ->
                p.copy(
                    key = of(p.key), default = if (p.key == Masks.HIDE) 0f else p.default,
                    visible = when (p.key) {
                        Masks.HIDE -> { k -> k(SOURCE) >= FIRST && shown(p.key)(k) }
                        "place" -> { k -> k(SOURCE) >= FIRST && shown(p.key)(k) }
                        // (what an effect draws is not blurred, [Masks.nodes])
                        "feather" -> { k -> Math.round(k(SOURCE)).let { it != EFFECT_BEFORE && it - FIRST !in listOf(Masks.FROM_EFFECT, Masks.FROM_SHAPE, Masks.FROM_TRAIL) } }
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
            params = Masks.spec.params.associate { p -> p.key to if (p.key == Masks.SOURCE) (if (at < FIRST) Masks.FROM_EFFECT else at - FIRST).toFloat() else if (p.key == Masks.CUTS) 0f else m.p(of(p.key)) },
        )
    }

    /** [m] with the mask [mask] ([asMask], changed). */
    fun withMask(m: Effect, mask: Effect): Effect = m.copy(
        maskText = mask.text, maskElement = mask.cutElement,
        params = m.params + mask.params.filterKeys { it != Masks.CUTS && it != Masks.SOURCE && it in Masks.spec.params.map { p -> p.key } }.mapKeys { of(it.key) },
    )

    /** [doc] with the mask of every effect that has one as a Mask effect of its own in front of it. */
    fun spread(doc: AnimDoc): AnimDoc {
        if (doc.elements.none { e -> e.mods.any(::used) } && doc.camera.mods.none(::used)) return doc
        return doc.copy(elements = doc.elements.map(::spread), camera = spread(doc.camera))
    }

    private fun spread(e: Element): Element {
        if (e.mods.none(::used)) return e
        val out = ArrayList<Effect>()
        var alone = false
        for ((k, m) in e.mods.withIndex()) {
            if (!used(m)) { out += m; continue }
            // (both at the place and step the effect would have had)
            val screen = ScreenDefault.on(m, e); val step = RenderSteps.of(e, m)
            var mask = asMask(m).copy(id = m.id + MARK, screen = screen, renderStep = step).let { it.copy(params = it.params + (Masks.CUTS to Masks.CUTS_EFFECT.toFloat())) }
            when (m.i(SOURCE)) {
                SO_FAR -> mask = mask.copy(params = mask.params + (Masks.SOURCE to Masks.FROM_SELF.toFloat()))
                ELEMENT -> { alone = true; mask = mask.copy(text = OWN, params = mask.params + (Masks.SOURCE to Masks.FROM_GRAB.toFloat())) }
                EFFECT_BEFORE -> mask = mask.copy(text = e.mods.subList(0, k).lastOrNull { it.on && it.opacity > 0f && offered(it) }?.let { Props.mod(e.id, it.id) } ?: "", params = mask.params + (Masks.SOURCE to Masks.FROM_EFFECT.toFloat()) + (Masks.HIDE to 0f))
            }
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
