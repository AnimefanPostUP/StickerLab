package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.CutShapes
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.ModSpecs
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.VisualMod

/** Under a Background's "Cut to a shape": which particle shape, or which element, it is cut to (nothing for the other choices). */
@Composable
internal fun CutShapeRow(m: VisualMod, elId: String, doc: AnimDoc, columns: Int, set: (VisualMod) -> Unit) {
    val kind = m.i("cutout")
    if (kind != ModSpecs.CUT_PARTICLE && kind != ModSpecs.CUT_ELEMENT) return
    var open by remember(m.id, kind) { mutableStateOf(false) }
    val shape = m.i("cutShape")
    val target = m.cutElement?.let { id -> CutShapes.choices(doc, elId).firstOrNull { it.id == id } }
    val missing = kind == ModSpecs.CUT_ELEMENT && target == null
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (kind == ModSpecs.CUT_PARTICLE) "Shape" else "Element", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, end = 8.dp))
        Box(Modifier.weight(1f)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable { open = true }.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (kind == ModSpecs.CUT_PARTICLE) Image(
                    shapeImage(shape), null, Modifier.padding(end = 8.dp).size(20.dp), colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
                )
                Text(
                    when {
                        kind == ModSpecs.CUT_PARTICLE -> ParticleSpecs.SHAPES.getOrElse(shape) { "?" }
                        target != null -> target.name.ifBlank { target.kind.label }
                        m.cutElement == null -> "Pick an element"
                        else -> "Missing: pick an element"
                    } + " ▾",
                    fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (missing) Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurface,
                )
            }
            if (kind == ModSpecs.CUT_ELEMENT) DropdownMenu(open, { open = false }) {
                val all = CutShapes.choices(doc, elId)
                if (all.isEmpty()) Text("There is no other element with a picture yet", fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                // front to back, as in Layers
                all.asReversed().forEach { e ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(e.name.ifBlank { e.kind.label } + if (e.id == m.cutElement) " ✓" else "", fontSize = 13.sp)
                                Text(e.kind.label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                        onClick = { set(m.copy(cutElement = e.id)); open = false },
                    )
                }
            }
        }
    }
    if (kind == ModSpecs.CUT_ELEMENT) Hint("Follows the element's picture as it moves, without its effects. Hide the element in Layers to see only the background in its shape.")
    if (open && kind == ModSpecs.CUT_PARTICLE) AlertDialog(
        onDismissRequest = { open = false },
        confirmButton = { TextButton({ open = false }) { Text("Close") } },
        title = { Text("Cut to a particle shape", fontSize = 16.sp) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                ParticleShapeGrid(shape, shape, columns, sticker = false) { id ->
                    set(m.copy(params = m.params + ("cutShape" to id.toFloat()))); open = false
                }
            }
        },
    )
}
