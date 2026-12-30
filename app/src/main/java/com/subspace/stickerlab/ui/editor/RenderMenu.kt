package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.RenderStep
import com.subspace.stickerlab.data.RenderSteps
import com.subspace.stickerlab.ui.common.Folds
import com.subspace.stickerlab.ui.common.SegmentedBar
import com.subspace.stickerlab.ui.common.SubNavbar

/** The parts of the Element tab's Rendering view: where it is, in which order it is drawn, how it is mixed in. */
internal enum class RenderPage(val label: String) {
    TRANSFORM("Transform"), ORDER("Order"), BLENDING("Blending");

    companion object {
        private const val KEY = "el/nav/rendering"
        /** The one shown (kept like the foldouts). */
        var shown: Int
            get() = Folds.openIndex(KEY).coerceIn(entries.indices)
            set(i) = Folds.setIndex(KEY, i)
    }
}

/** The bar of the Rendering view's parts, under the Element tab's own: both stay while the settings scroll. */
@Composable
internal fun RenderPageBar() {
    Folds.Init()
    SubNavbar(RenderPage.entries.map { it.label }, RenderPage.shown, Modifier.padding(bottom = 4.dp)) { RenderPage.shown = it }
}

/** Rendering › Order and Blending of [el] (its Transform: [TransformMenu]). */
@Composable
internal fun RenderMenu(el: Element, doc: AnimDoc, vm: EditorViewModel, page: RenderPage) {
    if (page == RenderPage.BLENDING) return BlendingMenu(el, doc, vm)
    val children = doc.elements.any { it.id != el.id && doc.isInside(it.id, el.id) }
    val parent = doc.element(el.parentId)
    Foldout("render/order", "Order and depth", Icons.Filled.Layers) {
        if (parent != null) {
            ZOffsetRow(el.z, parent.name.ifBlank { parent.kind.label }) { vm.setZ(el.id, it) }
            if (parent.drawsAfter) Hint("\"${parent.name.ifBlank { parent.kind.label }}\" draws after its children: it is in front of all of them. Their Z offset only sorts them among each other.")
        } else Hint("Its place among the others is its place in Layers. Inside another element it also has a Z offset from that one.")
        val fov = doc.camera.visible && doc.camera.lensValue("fov") > 0f
        if (fov) ElementDepthControl(el, doc, vm)
        if (el.kind == ElementKind.BACKGROUND) Hint("With the camera's field of view on (Layers › Depth), panels sit at the back. Far ones look smaller and move less with the camera, so panels at different depths make parallax layers.")
        else if (!fov && !el.kind.folderLike) Hint("Depth: switch the camera's field of view on (Layers › Depth) to put elements nearer or further away.")
    }
    if (!RenderSteps.has(el.kind)) return
    Foldout("render/children", "Parent and children", Icons.Filled.AccountTree) {
        if (!children) {
            Hint("Nothing is inside it yet. With children, you pick here whether it draws before or after them, and whether its effects go over them.")
            if (!el.drawsAfter && el.renderStep == RenderStep.OWN) return@Foldout
        }
        if (el.kind.draws) {
            Label("Draws")
            SegmentedBar(listOf("Before its children", "After its children"), if (el.drawsAfter) 1 else 0) { i -> vm.editSel { it.copy(drawsAfter = i == 1) } }
            Hint(if (el.drawsAfter) "It is on top of all its children." else "Its children are on top of it, except those with a Z offset behind it.")
        }
        Label("Its effects work on")
        // (a container has no picture of its own)
        val steps = if (el.kind.draws) RenderStep.entries else listOf(RenderStep.OWN, RenderStep.CHILDREN)
        SegmentedBar(steps.map { if (it == RenderStep.OWN && !el.kind.draws) "Nothing" else it.label }, steps.indexOf(el.renderStep).let { if (it < 0) 1 else it }) { i -> vm.editSel { it.copy(renderStep = steps[i]) } }
        Hint(
            when (el.renderStep) {
                RenderStep.OWN -> if (el.kind.draws) "Each effect is on its own picture only; the children keep theirs." else "Its children are drawn one by one."
                RenderStep.CHILDREN -> "Its children are drawn into one picture first, then the effects go over that" + (if (el.kind.draws) "; its own picture stays plain." else ".") + " Children behind and in front of it are two pictures."
                RenderStep.TOGETHER -> "It and its children are drawn into one picture first, then the effects go over all of it."
            } + if (el.kind.draws) " An effect can have its own Render anchor (Effects › Mix · Color)." else "",
        )
    }
}

/** Rendering › Blending: how much of it is seen, and how it goes onto what is below. */
@Composable
private fun BlendingMenu(el: Element, doc: AnimDoc, vm: EditorViewModel) {
    if (el.kind == ElementKind.COLLIDER) return Hint("A Collider is not drawn: there is nothing to blend.")
    Foldout("render/opacity", "Opacity", Icons.Filled.Opacity) {
        Props.transformSpecs.firstOrNull { it.key == "opacity" }?.let { spec ->
            val path = Props.transform(el.id, spec.key)
            ParamControl(spec, Props.number(doc, path) ?: spec.default, { v -> vm.update { Props.setNumber(it, path, v) } }, vm::commit, path)
        }
        if (el.kind == ElementKind.FORCE_FIELD) Hint("Opacity fades the field's strength (and everything inside).")
        else if (!el.kind.draws) Hint("Opacity multiplies into everything inside.")
    }
    if (el.kind.draws) Foldout("blend", "Blend mode: ${el.blend.label}", Icons.Filled.Layers) {
        BlendTiles(el.blend) { b -> vm.editSel { it.copy(blend = b) } }
    }
}

/** An effect's Render anchor: at which step of [el] it is drawn. Nothing where there is only one. */
@Composable
internal fun RenderAnchorRow(el: Element, doc: AnimDoc, m: Effect, onPick: (RenderStep?) -> Unit) {
    if (!el.kind.draws || RenderSteps.bound(el, m) || el.mods.none { it.id == m.id }) return
    if (m.renderStep == null && doc.elements.none { it.id != el.id && doc.isInside(it.id, el.id) }) return
    Label("Render anchor")
    SegmentedBar(listOf("Auto") + RenderStep.entries.map { if (it == RenderStep.OWN) "Own" else it.label }, m.renderStep?.let { it.ordinal + 1 } ?: 0) { i -> onPick(if (i == 0) null else RenderStep.entries[i - 1]) }
    Hint(
        when (RenderSteps.of(el, m)) {
            RenderStep.OWN -> "Draws on the element's own picture, before its children come on top."
            RenderStep.CHILDREN -> "Draws on the picture its children make together."
            RenderStep.TOGETHER -> "Draws last, over the element and its children in one picture."
        } + if (m.renderStep == null) " (Auto: as set in Element › Rendering › Order.)" else "",
    )
}

@Composable
private fun Label(text: String) = Text(text, Modifier.padding(start = 4.dp, top = 6.dp, bottom = 3.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
