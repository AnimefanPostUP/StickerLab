package com.subspace.stickerlab.data

/**
 * The settings of a mask by themselves, to put onto another effect: from one with a mask of its own ([EffectMask]) or from
 * the Mask effect ([Masks]), onto either.
 */
data class MaskSetup(
    /** By the keys of [EffectMask]; what is not in it is at its default. */
    val values: Map<String, Float> = emptyMap(),
    /** [Effect.maskText], [Effect.maskElement]. */
    val text: String = "", val element: String? = null,
) {
    val source: Int get() = Math.round(values[EffectMask.SOURCE] ?: 0f)

    /** Effect [m] of element [elId] with these; what only its own effect has (what a Mask cuts) stays. */
    fun on(m: Effect, elId: String): Effect {
        // (an effect cannot be cut to itself)
        val name = if (text == Props.mod(elId, m.id)) "" else text
        if (m.type != EffectType.MASK) return m.copy(clip = true, maskText = name, maskElement = element, params = m.params.filterKeys { !EffectMask.isSetting(it) } + values)
        val own = Masks.spec.params.filter { it.key != Masks.CUTS }.associate { p ->
            p.key to if (p.key == Masks.SOURCE) EffectMask.toMasks(source).toFloat() else values[EffectMask.key(p.key)] ?: EffectMask.param(EffectMask.key(p.key))?.default ?: p.default
        }
        return m.copy(text = name, cutElement = element, params = m.params + own)
    }

    companion object {
        fun of(m: Effect): MaskSetup =
            if (m.type != EffectType.MASK) MaskSetup(m.params.filter { (k, v) -> EffectMask.isSetting(k) && v != EffectMask.param(k)?.default }, m.maskText, m.maskElement)
            else MaskSetup(
                Masks.spec.params.filter { it.key != Masks.CUTS }.mapNotNull { p ->
                    val k = EffectMask.key(p.key); val v = if (p.key == Masks.SOURCE) EffectMask.fromMasks(m.i(p.key)).toFloat() else m.p(p.key)
                    if (v == EffectMask.param(k)?.default) null else k to v
                }.toMap(), m.text, m.cutElement,
            )

        private fun preset(source: Int, vararg v: Pair<String, Number>) = MaskSetup(v.associate { (k, n) -> EffectMask.key(k) to n.toFloat() } + if (source == 0) emptyMap() else mapOf(EffectMask.SOURCE to source.toFloat()))

        /** Masks that are often wanted, by name. */
        val PRESETS: List<Pair<String, MaskSetup>> by lazy {
            val shape = EffectMask.FIRST + Masks.FROM_SHAPE
            fun like(name: String) = ParticleSpecs.SHAPES.indexOf(name).coerceAtLeast(0)
            listOf(
                "Inside" to preset(EffectMask.SO_FAR),
                "Soft edge" to preset(EffectMask.SO_FAR, "feather" to 0.06f),
                "Around it" to preset(EffectMask.SO_FAR, "keep" to 1),
                "Half strong" to preset(EffectMask.SO_FAR, "amount" to 0.5f),
                "Bright parts" to preset(EffectMask.SO_FAR, "by" to 1, "hard" to 1, "level" to 0.6f, "soft" to 0.3f),
                "Dark parts" to preset(EffectMask.SO_FAR, "by" to 1, "keep" to 1, "hard" to 1, "level" to 0.4f, "soft" to 0.3f),
                "Last effect" to preset(EffectMask.EFFECT_BEFORE),
                "Around last" to preset(EffectMask.EFFECT_BEFORE, "keep" to 1),
                "Next effect" to preset(EffectMask.EFFECT_AFTER, Masks.HIDE to 1),
                "Layer behind" to preset(EffectMask.FIRST + Masks.FROM_BEHIND),
                "All below" to preset(EffectMask.FIRST + Masks.FROM_BELOW),
                "In front" to preset(EffectMask.fromMasks(Masks.FROM_FRONT)),
                "All above" to preset(EffectMask.fromMasks(Masks.FROM_ABOVE)),
                "Children" to preset(EffectMask.FIRST + Masks.FROM_CHILDREN),
                "Circle" to preset(shape, "shape" to like("Circle"), "size" to 0.8f),
                "Hole" to preset(shape, "shape" to like("Circle"), "size" to 0.6f, "keep" to 1),
                "Heart" to preset(shape, "shape" to like("Heart"), "size" to 0.8f),
            )
        }
    }
}
