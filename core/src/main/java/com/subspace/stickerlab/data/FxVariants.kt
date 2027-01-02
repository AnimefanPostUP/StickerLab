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
    val type: EffectType,
    val params: Map<String, Float> = emptyMap(),
    val colors: Map<String, Int> = emptyMap(),
    /** Saved by the user: the whole effect as it was. */
    val saved: SavedFx? = null,
    /** Its own words; null = the type's. */
    val text: String? = null,
)

/** The variants of the effect [head] listed in the add menu. */
class FxFamily(val head: EffectType, val variants: List<FxVariant>)

/** [FxFamily] of [head]; each entry "name" to (type, params, colors) by [v]. */
fun family(head: EffectType, vararg variants: FxVariant) = FxFamily(head, variants.toList())

fun v(name: String, type: EffectType, vararg params: Pair<String, Number>, colors: Map<String, Long> = emptyMap(), text: String? = null) =
    FxVariant(name, type, params.associate { it.first to it.second.toFloat() }, colors.mapValues { it.value.toInt() }, text = text)

/** A user's own variant: an effect saved under a name. */
@Serializable
data class SavedFx(val id: String, val name: String, val mod: Effect)

object FxVariants {
    /** Every family; each list is in its own file under data/variants. */
    val families: List<FxFamily> by lazy {
        val own = regrouped(borderVariants + simVariants + movedVariants + fallVariants + flowBubbleVariants + waveGradientVariants + blackWhiteVariants + outlineVariants + colorVariants + styleVariants + distortVariants + copyVariants + patternVariants +
            lightVariants + particleVariants + screenVariants + decalVariants + transitionVariants + textVariants + gagVariants + laserVariants + branchMoreVariants)
        val later = (extendedVariants + groupVariants).groupBy { v -> own.firstOrNull { f -> f.head == v.type || f.variants.any { it.type == v.type } }?.head ?: v.type }
        own.map { f -> later[f.head]?.let { FxFamily(f.head, f.variants + it) } ?: f } +
            later.filterKeys { h -> own.none { it.head == h } }.map { (h, l) -> FxFamily(h, l) }
    }
    private val byType: Map<EffectType, FxFamily> by lazy {
        HashMap<EffectType, FxFamily>().apply {
            for (f in families) { put(f.head, f); f.variants.forEach { put(it.type, f) } }
        }
    }
    /** Types that are variants of another entry: not listed in the add menu on their own. */
    val merged: Set<EffectType> by lazy { families.flatMap { f -> f.variants.map { it.type }.filter { it != f.head } }.toSet() }

    fun familyOf(t: EffectType): FxFamily? = byType[t]

    /** The names a search finds the entry [t] by. */
    fun namesOf(t: EffectType): List<String> = familyOf(t)?.takeIf { it.head == t }?.variants?.flatMap { listOf(it.name, EffectSpecs.spec(it.type).label) }.orEmpty()

    /** What [t]'s description says, with those of its variants (they are found through it). */
    fun about(t: EffectType): String = familyOf(t)?.takeIf { it.head == t }
        ?.let { f -> (listOf(t) + f.variants.map { it.type }).distinct().joinToString(" ") { EffectSpecs.spec(it).description } } ?: EffectSpecs.spec(t).description

    /** What the strip offers for an effect of type [t]: the plain one, its family's and the user's own. */
    fun of(t: EffectType, saved: List<SavedFx>): List<FxVariant> {
        val f = familyOf(t)
        val head = f?.head ?: t
        val types = setOf(head, t) + f?.variants?.map { it.type }.orEmpty()
        return listOf(FxVariant("Default", head)) + f?.variants.orEmpty() +
            saved.filter { it.mod.type in types && it.mod.type != EffectType.NODE_FX }.map { FxVariant(it.name, it.mod.type, saved = it) }
    }

    /** What the strip offers for effect [m]: as for its type, a Background's by its style ([BgVariants]). */
    fun of(m: Effect, saved: List<SavedFx>): List<FxVariant> {
        if (m.type != EffectType.BACKGROUND) return of(m.type, saved)
        val style = m.i("style")
        return listOf(FxVariant("Default", m.type, mapOf("style" to style.toFloat()))) + BgVariants.of(style) +
            saved.filter { it.mod.type == m.type }.map { FxVariant(it.name, it.mod.type, saved = it) } + main(style)
    }

    /** The ready-made variants of Background [style] itself. */
    internal fun backgroundsOwn(style: Int): List<FxVariant> = BgVariants.of(style)

    /** For a Background's [style] that is only shapes on a grid: Shape pattern and its variants, to go on from there. */
    private fun main(style: Int): List<FxVariant> {
        if (!PatternStyles.isSimple(style)) return emptyList()
        val head = EffectType.SHAPE_PATTERN
        val own = BgVariants.of(style).map { it.name }.toSet() + "Default"
        return (listOf(FxVariant(EffectSpecs.spec(head).label, head)) + familyOf(head)?.variants.orEmpty()).filter { it.name !in own }
    }

    /** How many variants an effect of type [t] has, besides its default. */
    fun count(t: EffectType, saved: List<SavedFx>): Int = of(t, saved).size - 1

    /** [current] turned into variant [to]: it stays where and as it is (place, opacity, timing), the settings are the variant's. */
    fun apply(current: Effect, to: FxVariant): Effect {
        to.saved?.let { return it.mod.copy(id = current.id, on = current.on, anchor = current.anchor, space = current.space) }
        val was = EffectSpecs.spec(current.type)
        val spec = EffectSpecs.spec(to.type)
        return Effect.create(to.type).copy(
            id = current.id, on = current.on, opacity = current.opacity, anchor = current.anchor, space = current.space,
            timing = current.timing, offset = current.offset, screen = current.screen, label = current.label,
            blend = if (current.blend == was.blend) spec.blend else current.blend,
            clip = if (current.clip == was.clip) spec.clip else current.clip,
            // (a background laid over the picture stays see-through)
            params = (if (to.type == EffectType.BACKGROUND && current.type == to.type && "clear" in current.params) to.params + ("clear" to current.p("clear")) else to.params) + current.params.filterKeys { it.startsWith("@mask") },
            colors = to.colors,
            maskElement = current.maskElement, maskText = current.maskText,
            // words the user typed stay (a bubble, a sign); the old entry's own words give way to the new one's
            text = if (spec.text != null && current.text.isNotEmpty() && current.text != was.text.orEmpty() && familyOf(current.type)?.variants?.any { it.text == current.text } != true) current.text else to.text ?: spec.text.orEmpty(),
        )
    }

    /** Whether [m] is as variant [to] sets it (the lit one in the strip). */
    fun isAt(m: Effect, to: FxVariant): Boolean {
        val s = to.saved?.mod
        if (s != null) return m.type == s.type && m.params == s.params && m.colors == s.colors
        if (m.type == EffectType.BACKGROUND && to.type == m.type) {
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
        SafeFile.read(file) { json.decodeFromString(ListSerializer(SavedFx.serializer()), it) } ?: emptyList(),
    )
    val saved: StateFlow<List<SavedFx>> = _saved

    fun add(name: String, mod: Effect) = set(_saved.value.filterNot { it.name == name && it.mod.type == mod.type } + SavedFx(Ids.new("fxp"), name, mod))
    fun remove(id: String) = set(_saved.value.filterNot { it.id == id })

    private fun set(list: List<SavedFx>) {
        _saved.value = list
        runCatching { SafeFile.store(file, json.encodeToString(ListSerializer(SavedFx.serializer()), list)) }
    }
}
