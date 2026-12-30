package com.subspace.stickerlab.data

import com.subspace.stickerlab.anim.BgStyles

/**
 * The effects, backgrounds and motions marked as favorites ([AppSettings.favorites]): by keys that
 * stay the same when the menus' order changes.
 */
object Favorites {
    fun fx(type: EffectType): String = "fx:${type.name}"

    /** Background variation [i] ([BgStyles.styles]). */
    fun bg(i: Int): String = "bg:${BgStyles.get(i).name}"

    fun motion(name: String): String = "mo:$name"

    /** Ready-made particle system [name] ([ParticlePresets]). */
    fun particles(name: String): String = "px:$name"

    /** A prefab: a ready-made one by its name (its id is new with each start), your own by its id (it can be renamed). */
    fun prefab(p: Prefab): String = if (p.builtIn) "pf:${p.kind.name}/${p.name}" else "pf:${p.id}"

    /** The key of an effect on an element: a Background's is its variation, the Bones' the motion menu's. */
    fun of(mod: Effect): String = when (mod.type) {
        EffectType.BACKGROUND -> bg(mod.i("style"))
        EffectType.BEND -> motion("bones")
        else -> fx(mod.type)
    }

    /** [groups] without the items that are [lifted] (listed on their own above); groups left empty go. */
    fun <C, T> without(groups: List<Pair<C, List<T>>>, lifted: Collection<T>): List<Pair<C, List<T>>> =
        if (lifted.isEmpty()) groups else groups.map { (c, l) -> c to l.filter { it !in lifted } }.filter { it.second.isNotEmpty() }
}
