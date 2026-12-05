package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element

/** Opens the picture picker; the picked picture is imported into Media, then passed on (null = only import). */
typealias MediaImporter = (then: ((String) -> Unit)?) -> Unit

/** Pictures the scene shows: stickers' pictures (particle sprites are stickers too). */
fun usedImages(doc: AnimDoc): Set<String> = doc.elements.filter { it.isSticker && it.image.isNotEmpty() }.map { it.image }.toSet()

/**
 * Media tab: every picture imported into the project, which stickers show it, and the unused
 * ones marked (they can be removed). New pictures can be imported here and added as stickers.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaPanel(
    ui: EditorUi,
    vm: EditorViewModel,
    imageThumbs: Map<String, ImageBitmap>,
    onImport: MediaImporter,
) {
    val doc = ui.doc
    val users: Map<String, List<Element>> = doc.elements.filter { it.isSticker && it.image.isNotEmpty() }.groupBy { it.image }
    val unused = imageThumbs.keys.filter { it !in users }
    var confirm by remember { mutableStateOf<List<String>?>(null) }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FilledTonalButton(onClick = { onImport(null) }, enabled = !ui.importing, modifier = Modifier.height(34.dp)) {
            Icon(Icons.Filled.AddPhotoAlternate, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Import picture", fontSize = 12.sp)
        }
        if (unused.isNotEmpty()) {
            FilledTonalButton(onClick = { confirm = unused }, colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(containerColor = DANGER.copy(alpha = 0.16f), contentColor = DANGER), modifier = Modifier.height(34.dp)) {
                Icon(Icons.Filled.DeleteSweep, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Remove unused (${unused.size})", fontSize = 12.sp)
            }
        }
    }
    Text(
        "${imageThumbs.size} picture" + (if (imageThumbs.size == 1) "" else "s") + if (unused.isEmpty()) "" else " · ${unused.size} unused",
        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 2.dp),
    )
    if (imageThumbs.isEmpty()) Hint("No pictures yet: import one, or add a sticker in Layers › New.")
    imageThumbs.forEach { (name, img) ->
        val by = users[name].orEmpty()
        val isUnused = by.isEmpty()
        Row(
            Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, if (isUnused) MaterialTheme.colorScheme.error.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                .clickable(enabled = !isUnused) { vm.select(by.first().id) }
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                Image(img, name, Modifier.size(52.dp), contentScale = ContentScale.Fit)
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (isUnused) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "UNUSED", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.error).padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
                vm.imageSize(name)?.let { (w, h) -> Text("$w × $h px", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text(
                    if (isUnused) "Not shown by any sticker" else "Used by " + by.joinToString { it.name.ifBlank { it.kind.label } },
                    fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    color = if (isUnused) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MiniButton(Icons.Filled.LibraryAdd, "Add as sticker") { vm.addStickerFromMedia(name) }
            if (isUnused) MiniButton(Icons.Filled.Delete, "Remove", tint = MaterialTheme.colorScheme.error) { confirm = listOf(name) }
        }
    }
    Hint("Tap a picture to select the sticker that shows it. Only unused pictures can be removed; pick another picture for a sticker in Element › Sticker.")

    confirm?.let { names ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (names.size == 1) "Remove picture?" else "Remove ${names.size} pictures?") },
            text = { Text("Deletes them from this project. This cannot be undone.") },
            confirmButton = { TextButton(onClick = { vm.removeMedia(names); confirm = null }, colors = DangerText()) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}
