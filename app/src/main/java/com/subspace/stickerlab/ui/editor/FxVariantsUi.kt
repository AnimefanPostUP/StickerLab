package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.FxVariant
import com.subspace.stickerlab.data.FxVariants
import com.subspace.stickerlab.data.VisualMod

private val VARIANT_STRIP_WIDTH = 84.dp

/**
 * The variants of effect [mod] (being tried on [elId]) in a column of small pictures, opened and
 * folded away with the arrow at its top. Holding a saved one asks to delete it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VariantStrip(vm: EditorViewModel, elId: String, mod: VisualMod, onPick: (FxVariant) -> Unit) {
    val saved by vm.savedFx.collectAsState()
    val variants = remember(mod.type, saved) { FxVariants.of(mod.type, saved) }
    var open by rememberSaveable { mutableStateOf(true) }
    var deleting by remember { mutableStateOf<FxVariant?>(null) }
    val back = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)
    Column(Modifier.padding(start = 4.dp).width(if (open) VARIANT_STRIP_WIDTH else 30.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.clip(RoundedCornerShape(10.dp)).background(back).clickable { open = !open }.padding(horizontal = if (open) 6.dp else 2.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (open) Icons.Filled.ChevronRight else Icons.Filled.ChevronLeft, if (open) "Hide the variants" else "Show the variants", Modifier.size(16.dp))
            Text("${variants.size}", fontSize = 11.sp)
        }
        if (!open) return@Column
        LazyColumn(
            Modifier.padding(top = 4.dp).width(VARIANT_STRIP_WIDTH).clip(RoundedCornerShape(10.dp)).background(back),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(variants, key = { it.saved?.id ?: it.name }) { v ->
                val on = FxVariants.isAt(mod, v)
                // drawn again when the scene's effect changes in what the variant keeps
                val pic by produceState<ImageBitmap?>(null, v, elId, mod.id, mod.opacity, mod.blend) { value = vm.variantThumb(elId, mod, v) }
                Column(
                    Modifier.fillMaxWidth().padding(3.dp).clip(RoundedCornerShape(8.dp))
                        .border(if (on) 2.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .combinedClickable(onLongClick = { if (v.saved != null) deleting = v }) { onPick(v) }
                        .padding(2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(70.dp), contentAlignment = Alignment.Center) {
                        val p = pic
                        if (p != null) Image(p, null, Modifier.size(70.dp)) else Text("…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        v.name, fontSize = 9.5.sp, lineHeight = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        color = if (v.saved != null) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
    deleting?.let { v ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete “${v.name}”?") },
            confirmButton = { TextButton({ v.saved?.let { vm.removeVariant(it.id) }; deleting = null }) { Text("Delete") } },
            dismissButton = { TextButton({ deleting = null }) { Text("Cancel") } },
        )
    }
}

/** An effect's settings window: its variant (a list to pick another) and a button saving it as one. */
@Composable
internal fun VariantRow(vm: EditorViewModel, m: VisualMod, onPick: (FxVariant) -> Unit) {
    val saved by vm.savedFx.collectAsState()
    val variants = remember(m.type, saved) { FxVariants.of(m.type, saved) }
    var open by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Row(
                Modifier.fillMaxWidth().height(30.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable(enabled = variants.size > 1) { open = true }.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val at = variants.lastOrNull { FxVariants.isAt(m, it) }?.name ?: "Own settings"
                Text("Variant: $at", Modifier.weight(1f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (variants.size > 1) Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp))
            }
            DropdownMenu(open, { open = false }) {
                variants.forEach { v ->
                    DropdownMenuItem(text = { Text(v.name, fontSize = 13.sp) }, onClick = { open = false; onPick(v) })
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        Row(
            Modifier.height(30.dp).clip(RoundedCornerShape(6.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                .clickable { naming = true }.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.BookmarkAdd, null, Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Save", fontSize = 12.sp)
        }
    }
    if (naming) RenameDialog("", "Save as a variant", "Shown among this effect's variants") { name ->
        naming = false
        name?.trim()?.takeIf { it.isNotEmpty() }?.let { vm.saveVariant(it, m) }
    }
}
