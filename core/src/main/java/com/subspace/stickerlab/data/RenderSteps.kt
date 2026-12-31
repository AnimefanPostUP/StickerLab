package com.subspace.stickerlab.data

import kotlinx.serialization.Serializable

/**
 * A step in which an element with children is drawn, and so what an effect at it works on: its own picture,
 * what its children make together, or the picture of both. (Without children: always its own picture.)
 */
@Serializable
enum class RenderStep(val label: String) { OWN("Own picture"), CHILDREN("Children"), TOGETHER("Together") }

/** The [RenderStep]s of the effects of an element: each effect's own ([Effect.renderStep]), else the element's ([Element.renderStep]). */
object RenderSteps {
    /** Kinds without a picture whose children can be drawn as one picture. */
    private val CONTAINERS = setOf(ElementKind.GROUP, ElementKind.FOLDER, ElementKind.FAKE_MOTION, ElementKind.FAKE_TIME)

    /** Has steps to choose from: it can hold children. */
    fun has(kind: ElementKind) = kind.draws || kind in CONTAINERS

    /** The step of [m] on [el]. Text effects, Bones, those of single particles and a Panel's own look belong to the picture. */
    fun of(el: Element, m: Effect): RenderStep = when {
        !has(el.kind) || bound(el, m) -> RenderStep.OWN
        else -> m.renderStep ?: el.renderStep
    }

    /** [m] can only be drawn with [el]'s own picture. */
    fun bound(el: Element, m: Effect) = m.type.isText || m.type == EffectType.BEND ||
        (el.kind == ElementKind.PARTICLES && m.space == EffectSpace.PER_PARTICLE) ||
        (el.kind == ElementKind.BACKGROUND && m.spec.group == EffectGroup.BACKGROUND)

    /** Some effect of [el] that is on works on more than its own picture. */
    fun used(el: Element) = el.mods.any { it.on && of(el, it) != RenderStep.OWN }

    fun used(doc: AnimDoc) = doc.elements.any(::used)

    /** [el] with only its effects at [step], as the effects of its picture. */
    fun only(el: Element, vararg step: RenderStep): Element =
        el.copy(mods = el.mods.filter { of(el, it) in step }.map { if (it.renderStep == null) it else it.copy(renderStep = null) }, renderStep = RenderStep.OWN)
}
