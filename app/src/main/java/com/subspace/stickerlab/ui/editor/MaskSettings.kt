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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.Buffers
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Grabs
import com.subspace.stickerlab.data.Masks
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.VisualMod

/** The Mask effect's settings: where the mask comes from, and which one of those there are. */
@Composable
internal fun MaskSettings(m: VisualMod, elId: String, doc: AnimDoc, vm: EditorViewModel, set: (VisualMod, Boolean) -> Unit) {
    m.spec.params.forEach { p ->
        if (p.visible?.invoke { k -> m.p(k) } == false) return@forEach
        ParamControl(
            p, m.p(p.key),
            { v ->
                val n = m.copy(params = m.params + (p.key to v))
                // a name of the other kind means nothing here
                set(if (p.key == Masks.SOURCE && n.i(p.key) != m.i(p.key)) n.copy(text = names(doc, m, n.i(p.key)).singleOrNull()?.first ?: "") else n, true)
            },
            vm::commit, Props.modParam(elId, m.id, p.key),
        )
        if (p.key == Masks.SOURCE) SourceRow(m, elId, doc) { set(it, false) }
        if (p.key == Masks.CUTS && m.i(Masks.CUTS) == Masks.CUTS_EFFECT) {
            val next = doc.element(elId)?.mods.orEmpty().let { l -> l.drop(l.indexOfFirst { it.id == m.id } + 1) }.firstOrNull { it.on && it.opacity > 0f }
            Hint(if (next == null) "There is no effect after this Mask: nothing is cut" else "Cuts ${next.title}, the effect drawn right after this Mask")
        }
    }
}

/** The grab passes or buffers there are: name and whose. */
private fun names(doc: AnimDoc, m: VisualMod, source: Int): List<Pair<String, String>> = when (source) {
    Masks.FROM_GRAB -> Grabs.sources(doc).filter { it.mod.id != m.id }.distinctBy { it.node.ref }.map { it.node.ref to it.el.name.ifBlank { it.el.kind.label } }
    Masks.FROM_BUFFER -> Buffers.names(doc).map { (n, e) -> n to e.name.ifBlank { e.kind.label } }
    else -> emptyList()
}

/** Which layer it is now, or the pick of a layer, a grab pass or a buffer. */
@Composable
private fun SourceRow(m: VisualMod, elId: String, doc: AnimDoc, set: (VisualMod) -> Unit) {
    val source = m.i(Masks.SOURCE)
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
        else names(doc, m, source).map { Triple(it.first, it.first, it.second) }
    }
    val now = if (source == Masks.FROM_PICKED) m.cutElement.orEmpty() else m.text
    val found = all.firstOrNull { it.first == now }
    val what = when (source) { Masks.FROM_PICKED -> "a layer"; Masks.FROM_GRAB -> "a grab pass"; else -> "a buffer" }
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
                        onClick = { set(if (source == Masks.FROM_PICKED) m.copy(cutElement = key) else m.copy(text = key)); open = false },
                    )
                }
            }
        }
    }
}
