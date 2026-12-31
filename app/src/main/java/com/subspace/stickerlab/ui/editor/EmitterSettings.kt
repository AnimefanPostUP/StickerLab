package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ParticleSpecs
import kotlin.math.roundToInt

/** [el] with emitter [i]; a picture's with an element to take it from: its parent, else the first there is. */
internal fun withEmitter(doc: AnimDoc, el: Element, i: Int): Element {
    val n = el.copy(particles = el.particles + ("emitter" to i.toFloat()))
    if (i != ParticleSpecs.EMITTER_PICTURE || doc.element(el.particleEmitter)?.kind?.pictured == true) return n
    val from = el.parentId?.let { doc.element(it) }?.takeIf { it.kind.pictured } ?: doc.elements.firstOrNull { it.kind.pictured }
    return n.copy(particleEmitter = from?.id ?: "")
}

/** What a shape or picture as the emitter has on top of its size: which one, and from which part of it the particles come. [params] draws settings by their keys. */
@Composable
internal fun ShapeEmitterSettings(el: Element, doc: AnimDoc, vm: EditorViewModel, imageThumbs: Map<String, ImageBitmap>, params: @Composable (List<String>) -> Unit) {
    val kind = el.particle("emitter").roundToInt()
    val picture = kind == ParticleSpecs.EMITTER_PICTURE
    if (picture) {
        PictureChoice(el, doc, vm, imageThumbs)
        params(listOf("emitOn"))
    } else if (kind == ParticleSpecs.EMITTER_SHAPE) {
        val spec = ParticleSpecs.param("emitShape") ?: return
        val set = { v: Float -> vm.editSel(live = true) { it.copy(particles = it.particles + ("emitShape" to v)) } }
        PickRow("Shape they are born on", com.subspace.stickerlab.data.ParamPick.SHAPE, ParticleSpecs.emitterShape(el), onSet = { set(if (it == null) spec.default else (com.subspace.stickerlab.data.ParamPick.BASE + it).toFloat()) }, onCommit = vm::commit)
    } else return
    params(listOf("emitFrom") + (if (el.particle("emitFrom") > 0.5f) listOf("emitDepth") else emptyList()) + if (picture) listOf("emitBy", "emitColor") else emptyList())
    // which way the skin has to face where they are born
    val mid = el.particle("skinAngle"); val wide = el.particle("skinWidth")
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        AngleDial(
            "Where the skin faces", Modifier.size(104.dp), mid, from = mid - wide / 2f, to = mid + wide / 2f, onDone = vm::commit,
            onRange = { a, b ->
                vm.editSel(live = true) { it.copy(particles = it.particles + ("skinAngle" to wrapAngle((a + b) / 2f, -180f, 180f)) + ("skinWidth" to (b - a).coerceIn(0f, 360f))) }
            },
        )
        Column(Modifier.weight(1f)) { params(listOf("skinAngle", "skinWidth")) }
    }
    Hint(if (wide >= 359.5f) "Every side of it lets particles out. Make the facing range smaller for one side only, as the top." else "Only where its outer skin faces this way (the wedge). Measured on the shape itself: it turns with it.")
    if (el.particle("dirSpace").roundToInt() != ParticleSpecs.SPACE_SKIN) Hint("To let them fly straight off it: Direction › Direction space › Skin.")
}

/** Whose picture the particles are born on. */
@Composable
private fun PictureChoice(el: Element, doc: AnimDoc, vm: EditorViewModel, imageThumbs: Map<String, ImageBitmap>) {
    val all = doc.elements.filter { it.kind.pictured }
    if (all.isEmpty()) { Hint("Add an image, text, shape or texture to the scene: the particles are born on its picture."); return }
    if (all.none { it.id == el.particleEmitter }) Hint("Pick whose picture they are born on:")
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        all.asReversed().forEach { s ->
            val on = s.id == el.particleEmitter
            Column(Modifier.width(60.dp).clickable { vm.editSel { it.copy(particleEmitter = s.id) } }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(scheme.surfaceContainerHighest).border(if (on) 2.dp else 1.dp, if (on) scheme.primary else scheme.outlineVariant, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    val img = imageThumbs[s.image]
                    if (img != null) Image(img, null, Modifier.fillMaxSize().padding(3.dp), contentScale = ContentScale.Fit) else Text(s.kind.label, fontSize = 10.sp, maxLines = 1)
                }
                Text(s.name.ifBlank { s.kind.label }, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (on) scheme.primary else scheme.onSurface)
            }
        }
    }
    doc.element(el.particleEmitter)?.takeIf { it.visible }?.let { Hint("Hide “${it.name.ifBlank { it.kind.label }}” (eye in Layers) if only the particles should show.") }
}
