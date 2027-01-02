package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.ui.common.navInk
import com.subspace.stickerlab.ui.common.navTabLit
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
        // (no tab of its own: its parts are in the bar, [ParticleNavbar])
        if (el.kind == ElementKind.PARTICLES) add(ElementView(PARTICLES, NavLook(ParticlePage.EMISSION.icon, ParticlePage.EMISSION.color), ELEMENT_OWN))
        else add(ElementView(el.kind.label, NavLook(kindIcon(el.kind), OWN), ELEMENT_OWN))
        if (placed) add(ElementView("Anchor", ANCHOR, ELEMENT_ANCHOR))
    }

    /** The one of [views] shown for the Element tab's [page] and [particles] part: the nearest there is when this element has it not. */
    fun shown(views: List<ElementView>, page: Int, particles: Int): ElementView =
        views.firstOrNull { it.page == page && if (page == ELEMENT_RENDERING) it.render.ordinal == RenderPage.shown else it.particles == null || it.particles.ordinal == particles }
            ?: views.firstOrNull { page == ELEMENT_RENDERING && it.page == page } ?: views.first { it.page == ELEMENT_OWN }
}

/** The bar on top of the Element tab: Transform, Order, Blending, what the element itself is, its Anchor; for particles two rows of them ([ParticleNavbar]). */
@Composable
internal fun ElementNavbar(views: List<ElementView>, shown: ElementView, particlePage: Int = 0, onParticle: (Int) -> Unit = {}, onShow: (ElementView) -> Unit) {
    Folds.Init()
    fun show(v: ElementView) { if (v.page == ELEMENT_RENDERING) RenderPage.shown = v.render.ordinal; onShow(v) }
    val own = views.firstOrNull { it.label == PARTICLES }
    if (own == null) SubNavbar(views.map { it.label }, views.indexOf(shown), looks = views.map { it.look }) { i -> show(views[i]) }
    else ParticleNavbar(views - own, shown, particlePage, ::show) { page -> show(own); onParticle(page) }
    Spacer(Modifier.height(4.dp))
}

/** What the "own" view of a particle system is called; it has no tab, its parts are tabs themselves. */
private const val PARTICLES = "Particles"

private class NavItem(val name: String, val look: NavLook, val on: Boolean, /** The first of its part: a little room before it. */ val first: Boolean, val onClick: () -> Unit)

/**
 * The tabs of a particle system in two rows that are always there and never scroll: on top the element's own ones, General and where
 * the particles come from; below how they look, how they move and their trail. Each is as wide as its name needs.
 */
@Composable
private fun ParticleNavbar(views: List<ElementView>, shown: ElementView, particlePage: Int, onView: (ElementView) -> Unit, onParticle: (Int) -> Unit) {
    fun items(page: ParticlePage) = page.groups.ifEmpty { listOf(page.label) }.mapIndexed { gi, name ->
        NavItem(
            name, page.looks.getOrNull(gi) ?: NavLook(page.icon, page.color),
            shown.page == ELEMENT_OWN && page.ordinal == particlePage && (page.groups.isEmpty() || gi == page.group), gi == 0 && page != ParticlePage.EMISSION,
        ) { if (page.groups.isNotEmpty()) page.group = gi; onParticle(page.ordinal) }
    }
    val own = views.mapIndexed { i, v -> NavItem(v.label, v.look, v === shown, i == 0) { onView(v) } }
    NavRow(own + items(ParticlePage.GENERAL) + items(ParticlePage.EMISSION))
    Spacer(Modifier.height(3.dp))
    NavRow(items(ParticlePage.VISUAL) + items(ParticlePage.MOVEMENT) + items(ParticlePage.TRAIL))
}

/** [items] over the whole width, icon over name; where the names don't fit they get smaller, and where not even that helps only the picked one has its name. */
@Composable
private fun NavRow(items: List<NavItem>) {
    val c = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer(); val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gaps = 5.dp * items.drop(1).count { it.first }
        fun widths(size: Float) = items.map { with(density) { measurer.measure(it.name, TextStyle(fontSize = size.sp, fontWeight = FontWeight.SemiBold), softWrap = false).size.width.toDp() } + 3.dp }
        val room = maxWidth - gaps
        val size = listOf(9.5f, 9f, 8.5f, 8f, 7.5f).firstOrNull { widths(it).fold(0.dp) { a, b -> a + b } <= room }
        // (what is left over goes to all of them alike)
        val wide = if (size != null) widths(size) else widths(8f).mapIndexed { i, w -> if (items[i].on) w else 18.dp }
        val more = ((room - wide.fold(0.dp) { a, b -> a + b }) / items.size).coerceAtLeast(0.dp)
        Row(Modifier.fillMaxWidth()) {
            items.forEachIndexed { i, item ->
                if (i > 0 && item.first) Spacer(Modifier.width(5.dp))
                val named = size != null || item.on
                Column(
                    Modifier.width(wide[i] + more).height(36.dp).navTabLit(item.on, i == 0 || item.first, c.outlineVariant, item.look.color).clickable(onClick = item.onClick),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Icon(item.look.icon, if (named) null else item.name, Modifier.size(16.dp), tint = item.look.color)
                    if (named) Text(
                        item.name, fontSize = (size ?: 8f).sp, lineHeight = 12.sp, letterSpacing = 0.sp, maxLines = 1, softWrap = false,
                        fontWeight = if (item.on) FontWeight.SemiBold else FontWeight.Normal, color = navInk(item.on, item.look.color),
                    )
                }
            }
        }
    }
}
