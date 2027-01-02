package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.Buffers
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.EffectMask
import com.subspace.stickerlab.data.Grabs
import com.subspace.stickerlab.data.Masks
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParamPick
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.Effect

/** The Mask effect's settings: where the mask comes from, and which one of those there are. */
@Composable
internal fun MaskSettings(m: Effect, elId: String, doc: AnimDoc, vm: EditorViewModel, set: (Effect, Boolean) -> Unit) {
    // what is cut and by how much are the target's; everything about the mask itself the source's
    val target = setOf(Masks.CUTS, "amount")
    @Composable
    fun section(title: String, params: List<ParamSpec>) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
        HorizontalDivider(Modifier.padding(vertical = 2.dp))
        params.forEach { p ->
            if (p.visible?.invoke { k -> m.p(k) } == false) return@forEach
            val onChange = { v: Float -> set(if (p.key == Masks.SOURCE) maskFrom(m, Math.round(v), doc) else m.copy(params = m.params + (p.key to v)), true) }
            val path = Props.modParam(elId, m.id, p.key)
            // (what it is to the right of where it is from)
            if (p.key == Masks.SOURCE) {
                val note = sourceNote(m, elId, doc)
                ModeRow(p, m.p(p.key), path, { onChange(it); vm.commit() }, if (note != null) null else ({ SourcePick(m, elId, doc, set, vm::commit) }))
                note?.let { Hint(it) }
            }
            else ParamControl(p, m.p(p.key), onChange, vm::commit, path)
            if (p.key == Masks.CUTS) Hint(cutsNote(m, elId, doc))
        }
    }
    section("Mask source", m.spec.params.filter { it.key !in target })
    section("Mask target", m.spec.params.filter { it.key in target })
}

/** The mask an effect has of its own ([EffectMask]): the same settings, and the element itself as what it is cut to. */
@Composable
internal fun EffectMaskSettings(m: Effect, elId: String, doc: AnimDoc, vm: EditorViewModel, set: (Effect, Boolean) -> Unit) {
    val mask = remember(m) { EffectMask.asMask(m) }
    EffectMask.params.forEach { p ->
        if (p.visible?.invoke { k -> m.p(k) } == false) return@forEach
        val path = Props.modParam(elId, m.id, p.key)
        if (p.key != EffectMask.SOURCE) { ParamControl(p, m.p(p.key), { v -> set(m.copy(params = m.params + (p.key to v)), true) }, vm::commit, path); return@forEach }
        val note = sourceNote(mask, elId, doc)
        val pick = { v: Float -> set(maskFrom(m, EffectMask.toMasks(Math.round(v)), doc), true); vm.commit() }
        ModeRow(p, m.p(p.key), path, pick, if (note != null) null else ({ SourcePick(mask, elId, doc, { n, live -> set(EffectMask.withMask(m, n), live) }, vm::commit) }))
        note?.let { Hint(it) }
    }
}

/** [m], a Mask effect or an effect with a mask of its own, with that from source [v] of [Masks]. */
private fun maskFrom(m: Effect, v: Int, doc: AnimDoc): Effect {
    val eff = m.type == EffectType.MASK
    val was = if (eff) m.i(Masks.SOURCE) else EffectMask.toMasks(m.i(EffectMask.SOURCE))
    val n = m.copy(params = m.params + if (eff) Masks.SOURCE to v.toFloat() else EffectMask.SOURCE to EffectMask.fromMasks(v).toFloat())
    if (v == was) return n
    // a name of the other kind means nothing here
    val name = names(doc, if (eff) m else EffectMask.asMask(m), v).singleOrNull()?.first ?: ""
    return if (!eff) n.copy(maskText = name)
    // an effect as the mask cuts what comes after the Mask
    else n.copy(text = name, params = if (v == Masks.FROM_EFFECT && n.i(Masks.CUTS) == 0) n.params + (Masks.CUTS to Masks.CUTS_AFTER.toFloat()) else n.params)
}

/** The effects of element [elId] before and after effect [m], each nearest first. */
private fun around(m: Effect, elId: String, doc: AnimDoc): Pair<List<Effect>, List<Effect>> {
    val l = (if (elId == doc.camera.id) doc.camera else doc.element(elId))?.mods.orEmpty(); val at = l.indexOfFirst { it.id == m.id }
    return if (at < 0) emptyList<Effect>() to emptyList() else l.take(at).reversed() to l.drop(at + 1)
}

/** What the source of [mask] is, for one with nothing to pick; null = [SourcePick] says and picks it. */
private fun sourceNote(mask: Effect, elId: String, doc: AnimDoc): String? {
    val (before, after) = around(mask, elId, doc)
    return when (mask.i(Masks.SOURCE)) {
        Masks.FROM_SELF -> "The element with the effects before this one. Use its: the shape, or how bright or red… it is"
        Masks.FROM_ALONE -> "The element without any effect"
        Masks.FROM_EFFECT_BEFORE -> before.firstOrNull(EffectMask::canBe).let { if (it == null) "There is no effect before this one: nothing is cut" else "What ${it.title} draws, the effect before this one" }
        Masks.FROM_EFFECT_AFTER -> after.firstOrNull(EffectMask::canBe).let { if (it == null) "There is no effect after this one: nothing is cut" else "What ${it.title} draws, the effect after this one" }
        else -> null
    }
}

/** What Mask effect [m] cuts. */
private fun cutsNote(m: Effect, elId: String, doc: AnimDoc): String {
    val (before, after) = around(m, elId, doc)
    // (an effect that is only there as the mask is none to cut)
    val used = if (m.p(Masks.HIDE) < 0.5f) null else when (m.i(Masks.SOURCE)) {
        Masks.FROM_EFFECT -> (before + after).firstOrNull { Props.mod(elId, it.id) == m.text }
        Masks.FROM_EFFECT_BEFORE -> before.firstOrNull(EffectMask::canBe)
        Masks.FROM_EFFECT_AFTER -> after.firstOrNull(EffectMask::canBe)
        else -> null
    }
    fun shows(e: Effect) = e.on && e.opacity > 0f && e.id != used?.id
    return when (m.i(Masks.CUTS)) {
        Masks.CUTS_EFFECT -> after.firstOrNull(::shows).let { if (it == null) "There is no effect after this Mask: nothing is cut" else "Cuts ${it.title}, the effect drawn right after this Mask" }
        Masks.CUTS_EFFECT_BEFORE -> before.firstOrNull { shows(it) && it.type != EffectType.MASK && it.type != EffectType.GRAB_PASS }
            .let { if (it == null) "There is no effect before this Mask: nothing is cut" else "Cuts ${it.title}, the effect drawn right before this Mask" }
        Masks.CUTS_AFTER -> "Cuts every effect drawn after this Mask"
        else -> "Cuts the element with every effect drawn before this Mask"
    }
}

/** Where a mask is from, as boxes ([m]: a Mask effect or one with a mask of its own): every source as a picture, below it which one of those there are. */
@Composable
internal fun MaskFromTiles(m: Effect, elId: String, doc: AnimDoc, commit: () -> Unit, none: String = "nothing is cut", set: (Effect, Boolean) -> Unit) {
    val eff = m.type == EffectType.MASK
    val mask = remember(m) { if (eff) m else EffectMask.asMask(m) }
    val at = EffectMask.fromMasks(mask.i(Masks.SOURCE))
    val options = EffectMask.param(EffectMask.SOURCE)!!.options
    val path = Props.modParam(elId, m.id, if (eff) Masks.SOURCE else EffectMask.SOURCE)
    // two rows: what kind of thing it is from (in its color), and below it which one of those
    val kind = MASK_KINDS.firstOrNull { k -> MASK_TILES.filterIndexed { i, _ -> i in k.tiles }.any { it.source == at } } ?: MASK_KINDS[0]
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
            MASK_KINDS.forEach { k ->
                val on = k == kind
                Box(
                    Modifier.weight(1f).height(28.dp).clip(RoundedCornerShape(14.dp)).background(if (on) k.color else k.color.copy(alpha = 0.16f))
                        .clickable { if (!on) MASK_TILES[k.tiles.first()].let { t -> set(maskFrom(m, EffectMask.toMasks(t.source), doc), true); commit() } },
                    contentAlignment = Alignment.Center,
                ) { Text(k.label, fontSize = 11.sp, maxLines = 1, fontWeight = FontWeight.Medium, color = if (on) (if (k.color.luminance() > 0.45f) Color.Black else Color.White) else MaterialTheme.colorScheme.onSurface) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
            kind.tiles.forEach { i -> MASK_TILES[i].let { t -> MaskTile(t, "Mask from: ${options[t.source]}", t.source == at, Modifier.weight(1f), path, kind.color) { set(maskFrom(m, EffectMask.toMasks(t.source), doc), true); commit() } } }
        }
        val note = sourceNote(mask, elId, doc)
        if (note != null) Hint((if (none == "nothing is cut") note else note.substringBefore(". Use its:")).replace("nothing is cut", none)) else SourcePick(mask, elId, doc, { n, live -> set(if (eff) n else EffectMask.withMask(m, n), live) }, commit, none)
    }
}

/** The kinds of source of a mask, with the [MASK_TILES] (by index) of each and the color of the group. */
private class MaskKind(val label: String, val color: Color, val tiles: List<Int>)
private val MASK_KINDS = listOf(
    MaskKind("Element", Color(0xFFFFB300), listOf(0, 1)),
    MaskKind("Effect", Color(0xFFEC6BB0), listOf(2, 3, 4)),
    MaskKind("Layer", Color(0xFF29B6F6), listOf(5, 6, 7, 8, 9, 10)),
    MaskKind("Other", Color(0xFF66BB6A), listOf(11, 12, 13, 14)),
)

/** What a Mask effect cuts, as pictures. */
@Composable
internal fun MaskCutsTiles(m: Effect, elId: String, doc: AnimDoc, vm: EditorViewModel, set: (Effect, Boolean) -> Unit) {
    val options = Masks.spec.param(Masks.CUTS)!!.options
    val path = Props.modParam(elId, m.id, Masks.CUTS)
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
            CUTS_TILES.forEach { t -> MaskTile(t, "Cuts: ${options[t.source]}", t.source == m.i(Masks.CUTS), Modifier.weight(1f), path, Color(0xFFFFB300)) { set(m.copy(params = m.params + (Masks.CUTS to t.source.toFloat())), true); vm.commit() } }
        }
        Hint(cutsNote(m, elId, doc))
    }
}

/** How the mask of [MaskFromTiles] cuts, as boxes. */
@Composable
internal fun MaskCutBoxes(m: Effect, elId: String, vm: EditorViewModel, set: (Effect, Boolean) -> Unit) {
    val all = if (m.type == EffectType.MASK) Masks.spec.params.filter { it.key != Masks.SOURCE && it.key != Masks.CUTS } else EffectMask.params.filter { it.key != EffectMask.SOURCE }
    val shown = all.filter { p -> p.visible?.invoke { k -> m.p(k) } != false }
    bubbleOrder(shown).forEach { p ->
        androidx.compose.runtime.key(p.key) {
            // Keep inside / outside as one Invert switch
            if (p.key == "keep") { InvertToggle(m.p(p.key) > 0.5f, Props.modParam(elId, m.id, p.key)) { v -> set(m.copy(params = m.params + (p.key to if (v) 1f else 0f)), true); vm.commit() } }
            // (no return@key: the class it compiles to cannot be loaded)
            else ParamControl(p, m.p(p.key), { v -> set(m.copy(params = m.params + (p.key to v)), true) }, vm::commit, Props.modParam(elId, m.id, p.key))
        }
    }
}

/** The grab writes or buffers there are: name and whose. */
private fun names(doc: AnimDoc, m: Effect, source: Int): List<Pair<String, String>> = when (source) {
    Masks.FROM_GRAB -> Grabs.sources(doc).filter { it.mod.id != m.id }.distinctBy { it.node.ref }.map { it.node.ref to it.el.name.ifBlank { it.el.kind.label } }
    Masks.FROM_BUFFER -> Buffers.names(doc).map { (n, e) -> n to e.name.ifBlank { e.kind.label } }
    // (reference, whose): this element's effects first
    Masks.FROM_EFFECT -> (doc.elements + doc.camera).sortedByDescending { e -> e.mods.any { it.id == m.id } }
        .flatMap { e -> e.mods.filter { it.type != EffectType.MASK && it.id != m.id }.map { Props.mod(e.id, it.id) to "${it.title} · ${e.name.ifBlank { e.kind.label }}" } }
    else -> emptyList()
}

/** Which layer it is now, or the pick of a layer, a grab write or a buffer. */
@Composable
private fun SourcePick(m: Effect, elId: String, doc: AnimDoc, set: (Effect, Boolean) -> Unit, commit: () -> Unit, none: String = "nothing is cut") {
    val source = m.i(Masks.SOURCE)
    if (source == Masks.FROM_SHAPE || source == Masks.FROM_TRAIL) {
        val trail = source == Masks.FROM_TRAIL
        val key = if (trail) "trail" else "shape"
        val was = remember(source) { intArrayOf(m.i(key)) }
        PickRow(
            if (trail) "Mask by a trail" else "Mask by a particle shape", if (trail) ParamPick.TRAIL else ParamPick.SHAPE, m.i(key),
            onOpen = { was[0] = m.i(key) },
            onSet = { set(m.copy(params = m.params + (key to (it ?: was[0]).toFloat())), true) }, onCommit = commit,
        )
        return
    }
    val front = source == Masks.FROM_FRONT || source == Masks.FROM_ABOVE
    if (source <= Masks.FROM_BELOW || front) {
        val on = remember(doc, source, elId) { Masks.layers(doc, Masks.ref(m), elId).orEmpty() }
        Text(
            if (on.isEmpty()) (if (source == Masks.FROM_CHILDREN) "It has no children yet: $none" else "There is no layer ${if (front) "in front of" else "behind"} it: $none")
            else on.reversed().take(4).joinToString { it.name.ifBlank { it.kind.label } } + if (on.size > 4) " and ${on.size - 4} more" else "",
            fontSize = 11.sp, color = if (on.isEmpty()) Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp),
        )
        return
    }
    var open by remember(m.id, source) { mutableStateOf(false) }
    // (key, name, what it is), front to back as in Layers
    val all = remember(doc, source, m.id) {
        if (source == Masks.FROM_PICKED) Masks.choices(doc, elId).asReversed().map { Triple(it.id, it.name.ifBlank { it.kind.label }, it.kind.label) }
        else if (source == Masks.FROM_EFFECT) names(doc, m, source).map { Triple(it.first, it.second.substringBefore(" · "), it.second.substringAfter(" · ")) }
        else names(doc, m, source).map { Triple(it.first, it.first, it.second) }
    }
    val now = if (source == Masks.FROM_PICKED) m.cutElement.orEmpty() else m.text
    val found = all.firstOrNull { it.first == now }
    val what = when (source) { Masks.FROM_PICKED -> "a layer"; Masks.FROM_GRAB -> "a grab write"; Masks.FROM_EFFECT -> "an effect"; else -> "a buffer" }
    Box {
        PickBox(found?.second ?: if (now.isEmpty()) "Pick $what" else "Missing: pick $what", found == null) { open = true }
        DropdownMenu(open, { open = false }) {
            if (all.isEmpty()) Text(
                when (source) {
                    Masks.FROM_PICKED -> "There is no other layer yet"
                    Masks.FROM_EFFECT -> "There is no other effect yet"
                    Masks.FROM_GRAB -> "Nothing is stored yet: add a Grab write effect (Set) or a Grab write node"
                    else -> "No Buffer write node in the scene yet"
                }, fontSize = 12.sp, modifier = Modifier.padding(12.dp),
            )
            all.forEach { (key, name, kind) ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(name + if (key == now) " ✓" else "", fontSize = 13.sp)
                            Text(kind, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    onClick = { set(if (source == Masks.FROM_PICKED) m.copy(cutElement = key) else m.copy(text = key), false); open = false },
                )
            }
        }
    }
}

/**
 * Invert as two lines, one black and one white: side by side when off, crossed in the middle (like a DNA strand) when on.
 * Held, the property panel of [path].
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun InvertToggle(on: Boolean, path: String, onChange: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    val cross by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, androidx.compose.animation.core.tween(350), label = "invert")
    val host = com.subspace.stickerlab.ui.common.LocalPropHost.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier.fillMaxWidth().height(44.dp).clip(shape).background(if (on) c.primary.copy(alpha = 0.16f) else c.surfaceContainerHighest).toggleMark(on)
            .border(1.dp, if (on) c.primary else c.outlineVariant, shape)
            .combinedClickable(onLongClick = host?.let { { it.open(path) } }) { onChange(!on) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.Canvas(Modifier.padding(horizontal = 12.dp).size(width = 34.dp, height = 34.dp)) {
            val w = size.width; val h = size.height
            // each line runs from top to bottom; with [cross] they swap sides through the middle
            fun strand(x0: Float, x1: Float, color: Color) {
                val path = Path().apply {
                    moveTo(x0 * w, 0f)
                    cubicTo(x0 * w, h * 0.5f * (0.3f + 0.7f * cross), x1 * w, h * 0.5f * (1.7f - 0.7f * cross), x1 * w, h)
                }
                drawPath(path, Color.Black.copy(alpha = 0.35f), style = Stroke(6.5.dp.toPx(), cap = StrokeCap.Round))
                drawPath(path, color, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
            }
            val a = 0.3f; val b = 0.7f
            strand(a, a + (b - a) * cross, Color.Black.copy(alpha = 0.9f))
            strand(b, b - (b - a) * cross, Color.White)
            drawCircle(Color.Black, 3.dp.toPx(), Offset(a * w, 0f)); drawCircle(Color.White, 3.dp.toPx(), Offset(b * w, 0f))
            drawCircle(Color.Black, 3.dp.toPx(), Offset(a * w + (b - a) * w * cross, h)); drawCircle(Color.White, 3.dp.toPx(), Offset(b * w - (b - a) * w * cross, h))
        }
        Text("Invert", fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Text(if (on) "Outside is kept" else "Inside is kept", fontSize = 10.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(end = 12.dp))
    }
}
