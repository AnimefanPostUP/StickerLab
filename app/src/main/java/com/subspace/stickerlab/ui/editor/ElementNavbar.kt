package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.RenderStep
import com.subspace.stickerlab.data.RenderSteps
import com.subspace.stickerlab.ui.common.Folds
import com.subspace.stickerlab.ui.common.NavLook
import com.subspace.stickerlab.ui.common.SubNavbar

/** One tab of the Element tab's bar: a [render] part, a [particles] part (or what the element itself is), or the anchor. */
internal class ElementView(val label: String, val look: NavLook, val page: Int, val render: RenderPage = RenderPage.TRANSFORM, val particles: ParticlePage? = null)

/** The camera sees how far away things are ([Element] depth does something). */
internal fun seesDepth(doc: AnimDoc) = doc.camera.visible && doc.camera.lensValue("fov") > 0f

/** [el] has a Z offset or a depth to set. */
internal fun hasPlaceInDepth(el: Element, doc: AnimDoc) = doc.element(el.parentId) != null || seesDepth(doc) && !el.kind.folderLike

/** [el] holds something it can be drawn before or after (or is still set to). */
internal fun ordersChildren(el: Element, doc: AnimDoc) = RenderSteps.has(el.kind) &&
    (el.drawsAfter || el.renderStep != RenderStep.OWN || doc.elements.any { it.id != el.id && doc.isInside(it.id, el.id) })

internal object ElementViews {
    private val ANCHOR = NavLook(Icons.Filled.Anchor, Color(0xFFB57BEE))
    private val OWN = Color(0xFFF2A33A)

    /** The tabs of [el], those with nothing to set left out. */
    fun of(el: Element, doc: AnimDoc): List<ElementView> = buildList {
        val placed = el.kind != ElementKind.BACKGROUND && !el.kind.folderLike
        for (r in RenderPage.entries) {
            val has = when (r) {
                // (a panel inside something still follows it)
                RenderPage.TRANSFORM -> placed || !el.kind.folderLike && doc.element(el.parentId) != null && doc.spaceParent(el) != null
                RenderPage.ORDER -> hasPlaceInDepth(el, doc) || ordersChildren(el, doc)
                RenderPage.BLENDING -> el.kind != ElementKind.COLLIDER
            }
            if (has) add(ElementView(r.label, r.look, ELEMENT_RENDERING, r))
        }
        if (el.kind == ElementKind.PARTICLES) ParticlePage.entries.forEach { add(ElementView(it.label, NavLook(it.icon, it.color), ELEMENT_OWN, particles = it)) }
        else add(ElementView(el.kind.label, NavLook(kindIcon(el.kind), OWN), ELEMENT_OWN))
        if (placed) add(ElementView("Anchor", ANCHOR, ELEMENT_ANCHOR))
    }

    /** The one of [views] shown for the Element tab's [page] and [particles] part: the nearest there is when this element has it not. */
    fun shown(views: List<ElementView>, page: Int, particles: Int): ElementView =
        views.firstOrNull { it.page == page && if (page == ELEMENT_RENDERING) it.render.ordinal == RenderPage.shown else it.particles == null || it.particles.ordinal == particles }
            ?: views.firstOrNull { page == ELEMENT_RENDERING && it.page == page } ?: views.first { it.page == ELEMENT_OWN }
}

/** The bar on top of the Element tab: Transform, Order, Blending, what the element itself is, its Anchor; under it the groups of a particle part. */
@Composable
internal fun ElementNavbar(views: List<ElementView>, shown: ElementView, onShow: (ElementView) -> Unit) {
    Folds.Init()
    SubNavbar(views.map { it.label }, views.indexOf(shown), looks = views.map { it.look }) { i -> if (views[i].page == ELEMENT_RENDERING) RenderPage.shown = views[i].render.ordinal; onShow(views[i]) }
    Spacer(Modifier.height(4.dp))
    shown.particles?.let { ParticleGroupBar(it) }
}
