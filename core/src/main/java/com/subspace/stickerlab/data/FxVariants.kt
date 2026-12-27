package com.subspace.stickerlab.data

import com.subspace.stickerlab.data.variants.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * A ready-made setting of an effect: its [type] with [params] / [colors] over that type's defaults.
 * A variant of another type than the family's head is how two similar effects are one menu entry
 * ([FxVariants]): that type still exists and draws as before, it is only not listed on its own.
 */
data class FxVariant(
    val name: String,
    val type: ModType,
    val params: Map<String, Float> = emptyMap(),
    val colors: Map<String, Int> = emptyMap(),
    /** Saved by the user: the whole effect as it was. */
    val saved: SavedFx? = null,
    /** Its own words; null = the type's. */
    val text: String? = null,
)

/** The variants of the effect [head] listed in the add menu. */
class FxFamily(val head: ModType, val variants: List<FxVariant>)

/** [FxFamily] of [head]; each entry "name" to (type, params, colors) by [v]. */
fun family(head: ModType, vararg variants: FxVariant) = FxFamily(head, variants.toList())

fun v(name: String, type: ModType, vararg params: Pair<String, Number>, colors: Map<String, Long> = emptyMap(), text: String? = null) =
    FxVariant(name, type, params.associate { it.first to it.second.toFloat() }, colors.mapValues { it.value.toInt() }, text = text)

/** A user's own variant: an effect saved under a name. */
@Serializable
data class SavedFx(val id: String, val name: String, val mod: VisualMod)

object FxVariants {
    /** Every family; each list is in its own file under data/variants. */
    val families: List<FxFamily> by lazy {
        val own = borderVariants + outlineVariants + colorVariants + styleVariants + distortVariants +
            lightVariants + particleVariants + screenVariants + decalVariants + transitionVariants + textVariants + gagVariants
        val later = extendedVariants.groupBy { v -> own.firstOrNull { f -> f.head == v.type || f.variants.any { it.type == v.type } }?.head ?: v.type }
        own.map { f -> later[f.head]?.let { FxFamily(f.head, f.variants + it) } ?: f } +
            later.filterKeys { h -> own.none { it.head == h } }.map { (h, l) -> FxFamily(h, l) }
    }
    private val byType: Map<ModType, FxFamily> by lazy {
        HashMap<ModType, FxFamily>().apply {
            for (f in families) { put(f.head, f); f.variants.forEach { put(it.type, f) } }
        }
    }
    /** Types that are variants of another entry: not listed in the add menu on their own. */
    val merged: Set<ModType> by lazy { families.flatMap { f -> f.variants.map { it.type }.filter { it != f.head } }.toSet() }

    fun familyOf(t: ModType): FxFamily? = byType[t]

    /** The names a search finds the entry [t] by. */
    fun namesOf(t: ModType): List<String> = familyOf(t)?.takeIf { it.head == t }?.variants?.flatMap { listOf(it.name, ModSpecs.spec(it.type).label) }.orEmpty()

    /** What [t]'s description says, with those of its variants (they are found through it). */
    fun about(t: ModType): String = familyOf(t)?.takeIf { it.head == t }
        ?.let { f -> (listOf(t) + f.variants.map { it.type }).distinct().joinToString(" ") { ModSpecs.spec(it).description } } ?: ModSpecs.spec(t).description

    /** What the strip offers for an effect of type [t]: the plain one, its family's and the user's own. */
    fun of(t: ModType, saved: List<SavedFx>): List<FxVariant> {
        val f = familyOf(t)
        val head = f?.head ?: t
        val types = setOf(head, t) + f?.variants?.map { it.type }.orEmpty()
        return listOf(FxVariant("Default", head)) + f?.variants.orEmpty() +
            saved.filter { it.mod.type in types && it.mod.type != ModType.NODE_FX }.map { FxVariant(it.name, it.mod.type, saved = it) }
    }

    /** What the strip offers for effect [m]: as for its type, a Background's by its style ([BgVariants]). */
    fun of(m: VisualMod, saved: List<SavedFx>): List<FxVariant> {
        if (m.type != ModType.BACKGROUND) return of(m.type, saved)
        val style = m.i("style")
        return listOf(FxVariant("Default", m.type, mapOf("style" to style.toFloat()))) + BgVariants.of(style) +
            saved.filter { it.mod.type == m.type }.map { FxVariant(it.name, it.mod.type, saved = it) }
    }

    /** How many variants an effect of type [t] has, besides its default. */
    fun count(t: ModType, saved: List<SavedFx>): Int = of(t, saved).size - 1

    /** [current] turned into variant [to]: it stays where and as it is (place, opacity, timing), the settings are the variant's. */
    fun apply(current: VisualMod, to: FxVariant): VisualMod {
        to.saved?.let { return it.mod.copy(id = current.id, on = current.on, anchor = current.anchor, space = current.space) }
        val was = ModSpecs.spec(current.type)
        val spec = ModSpecs.spec(to.type)
        return VisualMod.create(to.type).copy(
            id = current.id, on = current.on, opacity = current.opacity, anchor = current.anchor, space = current.space,
            timing = current.timing, offset = current.offset, screen = current.screen, label = current.label,
            blend = if (current.blend == was.blend) spec.blend else current.blend,
            clip = if (current.clip == was.clip) spec.clip else current.clip,
            // (a background laid over the picture stays see-through)
            params = if (to.type == ModType.BACKGROUND && current.type == to.type && "clear" in current.params) to.params + ("clear" to current.p("clear")) else to.params,
            colors = to.colors,
            // words the user typed stay (a bubble, a sign); the old entry's own words give way to the new one's
            text = if (spec.text != null && current.text.isNotEmpty() && current.text != was.text.orEmpty() && familyOf(current.type)?.variants?.any { it.text == current.text } != true) current.text else to.text ?: spec.text.orEmpty(),
        )
    }

    /** Whether [m] is as variant [to] sets it (the lit one in the strip). */
    fun isAt(m: VisualMod, to: FxVariant): Boolean {
        val s = to.saved?.mod
        if (s != null) return m.type == s.type && m.params == s.params && m.colors == s.colors
        if (m.type == ModType.BACKGROUND && to.type == m.type) {
            // set one by one in the menu, some of its settings are there as their defaults; no colors: the style's
            val st = com.subspace.stickerlab.anim.BgStyles.get(m.i("style")); val made = m.copy(params = to.params, colors = to.colors)
            return m.spec.params.all { it.key == "clear" || m.p(it.key) == made.p(it.key) } && listOf("c1", "c2", "c3").withIndex().all { (k, c) -> (m.colors[c] ?: st.colors[k]) == (to.colors[c] ?: st.colors[k]) }
        }
        return m.type == to.type && m.params == to.params && m.colors == to.colors
    }
}

/** The user's saved variants, in [file]. */
class FxPresetStore(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val _saved = MutableStateFlow(
        runCatching { json.decodeFromString(ListSerializer(SavedFx.serializer()), file.readText()) }.getOrDefault(emptyList()),
    )
    val saved: StateFlow<List<SavedFx>> = _saved

    fun add(name: String, mod: VisualMod) = set(_saved.value.filterNot { it.name == name && it.mod.type == mod.type } + SavedFx(Ids.new("fxp"), name, mod))
    fun remove(id: String) = set(_saved.value.filterNot { it.id == id })

    private fun set(list: List<SavedFx>) {
        _saved.value = list
        runCatching { SafeFile.write(file, json.encodeToString(ListSerializer(SavedFx.serializer()), list)) }
    }
}
