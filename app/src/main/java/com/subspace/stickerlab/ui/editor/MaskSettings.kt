package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.Buffers
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Grabs
import com.subspace.stickerlab.data.Masks
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.ParamPick
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.VisualMod

/** The Mask effect's settings: where the mask comes from, and which one of those there are. */
@Composable
internal fun MaskSettings(m: VisualMod, elId: String, doc: AnimDoc, vm: EditorViewModel, set: (VisualMod, Boolean) -> Unit) {
    // what is cut and by how much are the target's; everything about the mask itself the source's
    val target = setOf(Masks.CUTS, "amount")
    @Composable
    fun section(title: String, params: List<ParamSpec>) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
        HorizontalDivider(Modifier.padding(vertical = 2.dp))
        params.forEach { p ->
            if (p.visible?.invoke { k -> m.p(k) } == false) return@forEach
            ParamControl(
                p, m.p(p.key),
                { v ->
                    val n = m.copy(params = m.params + (p.key to v))
                    // a name of the other kind means nothing here
                    set(if (p.key != Masks.SOURCE || n.i(p.key) == m.i(p.key)) n else n.copy(
                        text = names(doc, m, n.i(p.key)).singleOrNull()?.first ?: "",
                        // an effect as the mask cuts what comes after the Mask
                        params = if (n.i(p.key) == Masks.FROM_EFFECT && n.i(Masks.CUTS) == 0) n.params + (Masks.CUTS to Masks.CUTS_AFTER.toFloat()) else n.params,
                    ), true)
                },
                vm::commit, Props.modParam(elId, m.id, p.key),
            )
            if (p.key == Masks.SOURCE) SourceRow(m, elId, doc, set, vm::commit)
            if (p.key == Masks.CUTS && m.i(Masks.CUTS) == Masks.CUTS_EFFECT) {
                val next = doc.element(elId)?.mods.orEmpty().let { l -> l.drop(l.indexOfFirst { it.id == m.id } + 1) }.firstOrNull { it.on && it.opacity > 0f }
                Hint(if (next == null) "There is no effect after this Mask: nothing is cut" else "Cuts ${next.title}, the effect drawn right after this Mask")
            }
            if (p.key == Masks.CUTS && m.i(Masks.CUTS) == Masks.CUTS_AFTER) Hint("Cuts every effect drawn after this Mask")
        }
    }
    section("Mask source", m.spec.params.filter { it.key !in target })
    section("Mask target", m.spec.params.filter { it.key in target })
}

/** The grab passes or buffers there are: name and whose. */
private fun names(doc: AnimDoc, m: VisualMod, source: Int): List<Pair<String, String>> = when (source) {
    Masks.FROM_GRAB -> Grabs.sources(doc).filter { it.mod.id != m.id }.distinctBy { it.node.ref }.map { it.node.ref to it.el.name.ifBlank { it.el.kind.label } }
    Masks.FROM_BUFFER -> Buffers.names(doc).map { (n, e) -> n to e.name.ifBlank { e.kind.label } }
    // (reference, whose): this element's effects first
    Masks.FROM_EFFECT -> (doc.elements + doc.camera).sortedByDescending { e -> e.mods.any { it.id == m.id } }
        .flatMap { e -> e.mods.filter { it.type != ModType.MASK }.map { Props.mod(e.id, it.id) to "${it.title} · ${e.name.ifBlank { e.kind.label }}" } }
    else -> emptyList()
}

/** Which layer it is now, or the pick of a layer, a grab pass or a buffer. */
@Composable
private fun SourceRow(m: VisualMod, elId: String, doc: AnimDoc, set: (VisualMod, Boolean) -> Unit, commit: () -> Unit) {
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
    if (source <= Masks.FROM_BELOW) {
        val on = remember(doc, source, elId) { Masks.layers(doc, Masks.ref(m), elId).orEmpty() }
        Text(
            if (on.isEmpty()) (if (source == Masks.FROM_CHILDREN) "It has no children yet: nothing is cut" else "There is no layer behind it: nothing is cut")
            else on.reversed().take(4).joinToString { it.name.ifBlank { it.kind.label } } + if (on.size > 4) " and ${on.size - 4} more" else "",
            fontSize = 11.sp, color = if (on.isEmpty()) Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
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
    val what = when (source) { Masks.FROM_PICKED -> "a layer"; Masks.FROM_GRAB -> "a grab pass"; Masks.FROM_EFFECT -> "an effect"; else -> "a buffer" }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Text(
                (found?.second ?: if (now.isEmpty()) "Pick $what" else "Missing: pick $what") + " ▾", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (found == null) Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable { open = true }.padding(horizontal = 10.dp, vertical = 8.dp),
            )
            DropdownMenu(open, { open = false }) {
                if (all.isEmpty()) Text(
                    when (source) {
                        Masks.FROM_PICKED -> "There is no other layer yet"
                        Masks.FROM_EFFECT -> "Add an effect to use as the mask"
                        Masks.FROM_GRAB -> "Nothing is stored yet: add a Grab pass effect (Set) or a Grab pass node"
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
}
