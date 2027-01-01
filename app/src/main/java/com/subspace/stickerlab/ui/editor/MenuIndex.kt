package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.BgStyles
import com.subspace.stickerlab.data.FxCat
import com.subspace.stickerlab.data.FxTab
import com.subspace.stickerlab.data.FxVariants
import com.subspace.stickerlab.data.EffectSpec
import com.subspace.stickerlab.data.MotionCat
import com.subspace.stickerlab.data.MotionCategories
import com.subspace.stickerlab.data.ParticlePresets
import com.subspace.stickerlab.data.ScreenStyles
import com.subspace.stickerlab.data.SearchIndex

/** What the add menus' searches look through ([SearchIndex]), made once: when a menu opens ([warmFx]), else at the first letter. */
internal object MenuIndex {
    private val TAB_NAMES = mapOf(
        FxTab.EFFECTS to "Effects", FxTab.BACKGROUNDS to "Backgrounds", FxTab.TEXT to "Text", FxTab.DECALS to "Decals",
        FxTab.SCREEN to "Screen space", FxTab.BORDERS to "Borders",
    )

    /** Every effect in each of its categories. */
    val effects: SearchIndex<Pair<FxCat, EffectSpec>> by lazy {
        SearchIndex(
            menuCats(null).flatMap { (c, l) -> l.map { c to it } },
            { (c, s) -> listOf(s.label, c.label, c.page.label, TAB_NAMES[c.tab].orEmpty()) + FxVariants.namesOf(s.type) },
            { (_, s) -> FxVariants.about(s.type) },
        )
    }

    /** The background styles (their index). */
    val backgrounds: SearchIndex<Int> by lazy {
        SearchIndex(BgStyles.styles.indices.toList(), { i -> BgStyles.styles[i].let { listOf(it.name, BgStyles.CATEGORIES[it.cat]) } })
    }

    /** Those over the picture, with their group. */
    val over: SearchIndex<Pair<String, Int>> by lazy {
        SearchIndex(overGroups().flatMap { (t, l) -> l.map { t to it } }, { (t, i) -> listOf(BgStyles.styles[ScreenStyles.style(i)].name, t, "screen space") })
    }

    val motions: SearchIndex<Pair<String, String>> by lazy {
        SearchIndex(MotionCategories.all.flatMap { c -> c.names.map { motionKey(c, it) } }, { (c, n) -> listOf(motionLabel(n), n) + c.split(" › ") })
    }
    fun motionKey(c: MotionCat, name: String) = "${c.page.label} › ${c.label}" to name

    val particles: SearchIndex<Pair<String, String>> by lazy {
        run {
            val pageOf = ParticlePresets.pages.flatMap { (p, ss) -> ss.map { it.first to p } }.toMap()
            SearchIndex(ParticlePresets.categories.flatMap { (c, l) -> l.map { c to it } }, { (c, n) -> listOf(n, c, pageOf[c].orEmpty()) })
        }
    }

    val nodes: SearchIndex<com.subspace.stickerlab.anim.NodeDef> by lazy {
        SearchIndex(com.subspace.stickerlab.anim.NodeLib.all.filter { it.id != com.subspace.stickerlab.anim.NodeLib.OUTPUT }, { listOf(it.label, catChip(it.cat).second) }, { it.desc })
    }

    fun warmFx() { effects; backgrounds; over }
}
