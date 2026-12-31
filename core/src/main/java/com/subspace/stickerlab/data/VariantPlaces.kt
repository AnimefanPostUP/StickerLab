package com.subspace.stickerlab.data

/** Variant [v] of the add menu's entry [head], as a tile of its own. */
class PlacedVariant(val head: EffectType, val v: FxVariant)

/** Where the add-effect menu lists all variants among the effects: each in the category what it is belongs in. */
object VariantPlaces {
    /**
     * The variants by category, in the order of the menu, the [saved] ones among them. An effect that is only a variant of
     * another one has a category of its own; a variant that is only other settings is with its [PlacedVariant.head].
     */
    fun byCat(saved: List<SavedFx>): Map<FxCat, List<PlacedVariant>> {
        val out = LinkedHashMap<FxCat, MutableList<PlacedVariant>>()
        for ((_, specs) in FxCategories.byCat) for (s in specs) {
            if (s.type in FxVariants.merged || s.type == EffectType.BACKGROUND || s.type == EffectType.BEND) continue
            for (v in FxVariants.of(s.type, saved).drop(1)) out.getOrPut(FxCategories.of(v.type)) { ArrayList() }.add(PlacedVariant(s.type, v))
        }
        return out
    }

    /** The variants of Background style [style], the [saved] ones of it among them. */
    fun ofStyle(style: Int, saved: List<SavedFx>): List<FxVariant> =
        FxVariants.backgroundsOwn(style) + saved.filter { it.mod.type == EffectType.BACKGROUND && it.mod.i("style") == style }.map { FxVariant(it.name, it.mod.type, saved = it) }

    /** Whether [m] is one of its entry's variants, not the plain effect. */
    fun isVariant(m: Effect, saved: List<SavedFx>): Boolean =
        (if (m.type == EffectType.BACKGROUND) ofStyle(m.i("style"), saved) else FxVariants.of(m.type, saved).drop(1)).any { FxVariants.isAt(m, it) }
}
