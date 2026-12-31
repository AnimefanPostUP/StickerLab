package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.Style
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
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
import com.subspace.stickerlab.data.Effect

/** A Background's style (its variants go by it); 0 for other effects. */
private fun bgStyle(m: Effect) = if (m.type == com.subspace.stickerlab.data.EffectType.BACKGROUND) m.i("style") else 0

/**
 * The variants of effect [mod] (being tried on [elId]) in a column of small pictures
 * ([VariantsButton] shows and hides it). Holding a saved one asks to delete it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VariantStrip(vm: EditorViewModel, elId: String, mod: Effect, width: Dp, columns: Int, onPick: (FxVariant) -> Unit) {
    val saved by vm.savedFx.collectAsState()
    val variants = remember(mod.type, bgStyle(mod), saved) { FxVariants.of(mod, saved) }
    var deleting by remember { mutableStateOf<FxVariant?>(null) }
    AsTiles(columns) {
        LazyColumn(Modifier.padding(start = 4.dp).width(width).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(tileGap(columns))) {
            items(variants, key = { it.saved?.id ?: it.name }) { v ->
                VariantTile(vm, elId, mod, v, FxVariants.isAt(mod, v), onDelete = { deleting = v }) { onPick(v) }
            }
        }
    }
    deleting?.let { v -> DeleteVariantDialog(vm, v) { deleting = null } }
}

/** Variant [v] of effect [mod] as a tile; a saved one is marked with a dot and held to delete it. */
@Composable
private fun VariantTile(vm: EditorViewModel, elId: String, mod: Effect, v: FxVariant, lit: Boolean, named: Boolean = true, onDelete: () -> Unit, onPick: () -> Unit) {
    // drawn again when the scene's effect changes in what the variant keeps
    val pic by produceState<ImageBitmap?>(null, v, elId, mod.id, mod.opacity, mod.blend) { value = vm.variantThumb(elId, mod, v) }
    PickerTile(
        if (v.saved != null) "• ${v.name}" else v.name, preview = lit, dim = false, picture = Color.Transparent,
        named = named || pic == null,
        onClick = onPick, onHold = if (v.saved != null) onDelete else null,
    ) {
        Box(Modifier.fillMaxSize().background(CheckerBrush), contentAlignment = Alignment.Center) {
            val p = pic
            if (p != null) Image(p, null, Modifier.fillMaxSize()) else Text("…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DeleteVariantDialog(vm: EditorViewModel, v: FxVariant, onDone: () -> Unit) = AlertDialog(
    onDismissRequest = onDone,
    title = { Text("Delete “${v.name}”?") },
    confirmButton = { TextButton({ v.saved?.let { vm.removeVariant(it.id) }; onDone() }) { Text("Delete") } },
    dismissButton = { TextButton(onDone) { Text("Cancel") } },
)

/** What a page of variants is called: the effect's name, a Background's by its style. */
internal fun variantsTitle(base: Effect) =
    if (base.type == com.subspace.stickerlab.data.EffectType.BACKGROUND) com.subspace.stickerlab.anim.BgStyles.get(bgStyle(base)).name else com.subspace.stickerlab.data.EffectSpecs.spec(base.type).label

/**
 * The add-effect menu showing all variants of [base] in place of its effects (a tile held there), [columns] per row.
 * Tap = try it ([onTry]), tap the one tried ([tried]) = keep it ([onKeep]).
 */
@Composable
internal fun VariantsPage(vm: EditorViewModel, elId: String, base: Effect, tried: Effect?, columns: Int, nav: PickerNav, onTry: (FxVariant) -> Unit, onKeep: () -> Unit) {
    val saved by vm.savedFx.collectAsState()
    val variants = remember(base.type, bgStyle(base), saved) { FxVariants.of(base, saved) }
    // the user's own ones first: they are what is looked for most
    val groups = remember(variants) { listOf("Saved by you" to variants.filter { it.saved != null }, "Variants" to variants.filter { it.saved == null }).filter { it.second.isNotEmpty() } }
    var deleting by remember { mutableStateOf<FxVariant?>(null) }
    androidx.compose.runtime.SideEffect { nav.groups = groups.map { (n, _) -> n to Icons.Filled.Style } }
    groups.forEachIndexed { i, (name, list) ->
        PickerSection(i, name, nav) {
            ColumnGrid(list, columns) { v ->
                val lit = tried != null && FxVariants.isAt(tried, v)
                VariantTile(vm, elId, base, v, lit, onDelete = { deleting = v }) { if (lit) onKeep() else onTry(v) }
            }
        }
    }
    Hint("Tap a variant to try it; tap it again or ✓ to keep it.")
    deleting?.let { v -> DeleteVariantDialog(vm, v) { deleting = null } }
}

/** What the add-effect menu lists the variants among the effects with: the effect being [tried], and the [tile] of a variant of an effect. */
class VariantTiles(val tried: Effect?, val tile: @Composable (Effect, FxVariant) -> Unit)

/** The [VariantTiles] of the add-effect menu; [onTry]: try variant of base effect, [onKeep]: keep the one tried. */
@Composable
internal fun variantTiles(vm: EditorViewModel, elId: String, tried: Effect?, onTry: (Effect, FxVariant) -> Unit, onKeep: () -> Unit): VariantTiles {
    var deleting by remember { mutableStateOf<FxVariant?>(null) }
    deleting?.let { v -> DeleteVariantDialog(vm, v) { deleting = null } }
    val names = LocalFxTileLook.current.names
    return VariantTiles(tried) { base, v ->
        val lit = tried != null && FxVariants.isAt(tried, v)
        VariantTile(vm, elId, base, v, lit, named = names, onDelete = { deleting = v }) { if (lit) onKeep() else onTry(base, v) }
    }
}

/** Lists all variants among the effects of the add menu, or only the effects; lit while on. */
@Composable
internal fun AllVariantsButton(on: Boolean, onToggle: () -> Unit) {
    Box(
        Modifier.size(30.dp).clip(CircleShape)
            .background(if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (on) Icons.Filled.UnfoldLess else Icons.Filled.UnfoldMore, if (on) "List only the effects" else "List all variants among the effects", Modifier.size(17.dp),
            tint = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The add-effect menu's row over its list while it shows the variants of [base]: back to the effects, whose they are. */
@Composable
internal fun VariantsBar(vm: EditorViewModel, base: Effect, onBack: () -> Unit) {
    val saved by vm.savedFx.collectAsState()
    val n = remember(base.type, bgStyle(base), saved) { FxVariants.of(base, saved).size - 1 } // (as the number on its tile: without the default)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.height(28.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.primaryContainer)
                .clickable(onClickLabel = "Back to the effects", onClick = onBack).padding(start = 6.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to the effects", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.width(4.dp))
            Text("Back", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, softWrap = false)
        }
        Spacer(Modifier.width(8.dp))
        Text("${variantsTitle(base)} ($n)", fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Shows or hides the column of variants ([VariantStrip]); lit while it is open. */
@Composable
internal fun VariantsButton(open: Boolean, onToggle: () -> Unit) {
    Box(
        Modifier.size(30.dp).clip(CircleShape)
            .background(if (open) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Style, if (open) "Hide the variants" else "Show the variants", Modifier.size(17.dp),
            tint = if (open) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The settings of an effect being tried: a ⋯ menu with its variants and saving it as one. */
@Composable
internal fun VariantMenuButton(vm: EditorViewModel, m: Effect, onPick: (FxVariant) -> Unit) {
    val saved by vm.savedFx.collectAsState()
    val variants = remember(m.type, bgStyle(m), saved) { FxVariants.of(m, saved) }
    var open by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    Box {
        androidx.compose.material3.IconButton({ open = true }, Modifier.size(32.dp)) {
            Icon(Icons.Filled.MoreHoriz, "Variants", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem(
                text = { Text("Save as a variant", fontSize = 13.sp) }, onClick = { open = false; naming = true },
                leadingIcon = { Icon(Icons.Filled.BookmarkAdd, null, Modifier.size(16.dp)) },
            )
            if (variants.size > 1) {
                androidx.compose.material3.HorizontalDivider()
                val at = variants.lastOrNull { FxVariants.isAt(m, it) }
                variants.forEach { v ->
                    DropdownMenuItem(text = { Text(v.name + if (v === at) " ✓" else "", fontSize = 13.sp) }, onClick = { open = false; onPick(v) })
                }
            }
        }
    }
    if (naming) SaveVariantDialog(vm, m) { naming = false }
}

@Composable
private fun SaveVariantDialog(vm: EditorViewModel, m: Effect, onDone: () -> Unit) =
    RenameDialog("", "Save as a variant", "Shown among this effect's variants") { name ->
        onDone()
        name?.trim()?.takeIf { it.isNotEmpty() }?.let { vm.saveVariant(it, m) }
    }

/** An effect's ⋯ menu ([PropertyPanelContent]): its variant (a list to pick another) and a button saving it as one. */
@Composable
internal fun VariantRow(vm: EditorViewModel, m: Effect, onPick: (FxVariant) -> Unit) {
    val saved by vm.savedFx.collectAsState()
    val variants = remember(m.type, bgStyle(m), saved) { FxVariants.of(m, saved) }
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
    if (naming) SaveVariantDialog(vm, m) { naming = false }
}
