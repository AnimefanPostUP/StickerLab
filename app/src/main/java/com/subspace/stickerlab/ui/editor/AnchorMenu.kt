package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import com.subspace.stickerlab.ui.common.typeAboveKeyboard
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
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
import com.subspace.stickerlab.data.Anchor
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.ClipEntry
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.MotionSpecs
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.TrackHint
import com.subspace.stickerlab.ui.common.CompactToggle

/** Effects (motion and visual) that use anchor [id], as readable names. */
private fun usersOf(doc: AnimDoc, id: String): List<String> = doc.elements.flatMap { el ->
    MotionSettings.FX_NAMES.filter { n -> el.motion.fx(n).anchor.let { it.mode == AnchorMode.NAMED && it.anchorId == id } }
        .map { "${el.name} › ${MotionSpecs.spec(it)?.label ?: it}" } +
        el.mods.filter { it.anchor.mode == AnchorMode.NAMED && it.anchor.anchorId == id }.map { "${el.name} › ${it.title}" }
}

/**
 * Anchors: named points to sell / reuse later. Attached to an element (they follow its
 * animation as the switches say) or fixed in the frame. Place them by tapping the preview while
 * "Place" is on; pick them in any effect's anchor menu, or set one as the pivot of every motion
 * of chosen elements here.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnchorMenu(ui: EditorUi, vm: EditorViewModel, anchorSlot: List<ClipEntry>, onPlace: (Placing?) -> Unit) {
    val doc = ui.doc
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(onClick = { vm.addAnchor("", scene = false) }, enabled = ui.selected != null, modifier = Modifier.height(34.dp)) {
            Icon(Icons.Filled.AddLocationAlt, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("On ${ui.selected?.name ?: "element"}", fontSize = 12.sp, maxLines = 1)
        }
        FilledTonalButton(onClick = { vm.addAnchor("", scene = true) }, modifier = Modifier.height(34.dp)) {
            Icon(Icons.Filled.PushPin, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("In frame", fontSize = 12.sp)
        }
        anchorSlot.firstOrNull()?.anchor?.let { a ->
            FilledTonalButton(
                onClick = { vm.edit { d -> d.copy(anchors = d.anchors + a.copy(id = com.subspace.stickerlab.data.Ids.new("an"), elementId = a.elementId?.takeIf { d.element(it) != null })) } },
                modifier = Modifier.height(34.dp),
            ) { Text("Paste ${a.name}", fontSize = 12.sp, maxLines = 1) }
        }
        Spacer(Modifier.weight(1f))
        com.subspace.stickerlab.ui.common.InfoButton(
            "Add an anchor, then tap the preview to place it, or drag to move it from where it is (fine placing, like bone joints). " +
                "Name them: in every effect you can pick them from a list.",
        )
    }
    CompactToggle("Show anchors on the preview", ui.showAnchors || ui.placing != null) { vm.setShowAnchors(it) }
    val prefs by vm.appPrefs.settings.collectAsState()
    CompactToggle("Show anchors in the hierarchy (under their element)", prefs.anchorsInHierarchy) { v -> vm.appPrefs.update { it.copy(anchorsInHierarchy = v) } }
    if (doc.anchors.isEmpty()) {
        Hint("No anchors yet.")
    }
    doc.anchors.forEach { a -> AnchorItem(a, ui, vm, onPlace) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnchorItem(a: Anchor, ui: EditorUi, vm: EditorViewModel, onPlace: (Placing?) -> Unit) {
    val doc = ui.doc
    val sel = ui.selectedAnchorId == a.id
    val placing = ui.placing?.let { it.kind == Placing.Kind.ANCHOR && it.id == a.id } == true
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (sel) 0.7f else 0.35f))
            .border(if (sel) 2.dp else 1.dp, if (sel) Color(a.colorArgb) else MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().height(38.dp).clickable { vm.selectAnchor(if (sel) null else a.id) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(14.dp).clip(CircleShape).background(Color(a.colorArgb)))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(a.name, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "on " + (doc.element(a.elementId)?.name ?: "the frame") + usersOf(doc, a.id).size.let { if (it > 0) " · used by $it" else "" },
                    fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                )
            }
            MiniButton(Icons.Filled.MyLocation, if (placing) "Stop placing" else "Place on the preview", tint = if (placing) MaterialTheme.colorScheme.primary else Color.Unspecified) {
                vm.selectAnchor(a.id)
                onPlace(if (placing) null else Placing(Placing.Kind.ANCHOR, a.id, a.name))
            }
            MiniButton(Icons.Filled.ContentCopy, "Copy anchor") { vm.copyAnchor(a.id) }
            MiniButton(Icons.Filled.Delete, "Delete anchor") { vm.deleteAnchor(a.id) }
        }
        if (!sel) return@Column
        var name by remember(a.id) { mutableStateOf(a.name) }
        val rename: (String) -> Unit = { name = it; vm.update { d -> d.updateAnchor(a.id) { an -> an.copy(name = it) } } }
        OutlinedTextField(
            name, rename,
            singleLine = true, keyboardOptions = com.subspace.stickerlab.ui.common.submitOptions(), keyboardActions = com.subspace.stickerlab.ui.common.submitActions(vm::commit), label = { Text("Name") }, textStyle = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth().typeAboveKeyboard("Anchor name", name, rename, onDone = vm::commit),
        )
        Text("Attached to", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(a.elementId == null, { vm.attachAnchor(a.id, null) }, label = { Text("Frame", fontSize = 11.sp) }, modifier = Modifier.height(26.dp).toggleMark(a.elementId == null))
            doc.elements.reversed().forEach { e ->
                FilterChip(a.elementId == e.id, { vm.attachAnchor(a.id, e.id) }, label = { Text(e.name.ifBlank { e.kind.label }, fontSize = 11.sp) }, modifier = Modifier.height(26.dp).toggleMark(a.elementId == e.id))
            }
        }
        if (a.elementId != null) {
            FollowRow(a.followMove, a.followScale, a.followRotate, "Follows its") { m, s, r ->
                vm.edit { d -> d.updateAnchor(a.id) { it.copy(followMove = m, followScale = s, followRotate = r) } }
            }
            val owner = doc.element(a.elementId)
            // which of its effects move pixels (and so the anchor with them)
            val warps = owner?.mods.orEmpty().filter {
                it.on && it.type in setOf(
                    com.subspace.stickerlab.data.EffectType.BEND, com.subspace.stickerlab.data.EffectType.FISHEYE,
                    com.subspace.stickerlab.data.EffectType.TWIRL, com.subspace.stickerlab.data.EffectType.RIPPLE,
                    com.subspace.stickerlab.data.EffectType.WAVE,
                )
            }.map { it.spec.label }.distinct()
            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Stick to the picture", fontSize = 12.sp)
                    Text(
                        if (warps.isNotEmpty()) "Moves with the pixels under it through ${warps.joinToString(", ")}: hook elements onto it and they follow."
                        else "Moves with the pixels under it as its effects bend and warp them (Bones, Fisheye, Twirl, Ripple, Wave).",
                        fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                androidx.compose.material3.Switch(a.onBone, { on -> vm.setAnchorStuck(a.id, on, a.catchBone) })
            }
            if (owner?.boneSystem?.bones?.isNotEmpty() == true || a.catchBone) {
                androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Catch onto the closest bone", fontSize = 12.sp)
                        Text(
                            if (owner?.mods?.any { it.on && it.type == com.subspace.stickerlab.data.EffectType.BEND } == true)
                                "Swings fully with the bone nearest to it (the picture blends the bones near a point; this does not)."
                            else "Needs the element's Bones on.",
                            fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    androidx.compose.material3.Switch(a.catchBone, { on -> vm.setAnchorStuck(a.id, a.onBone, on) })
                }
            }
        }
        val range = if (a.elementId == null) 0f..1f else -1f..1f
        listOf("x" to a.x, "y" to a.y).forEach { (k, v) ->
            val path = Props.anchor(a.id, k)
            ParamControl(
                ParamSpec(k, k.uppercase(), range.start, range.endInclusive, if (a.elementId == null) 0.5f else 0f, track = if (k == "x") TrackHint.WIDTH else TrackHint.HEIGHT),
                v, { nv -> vm.update { Props.setNumber(it, path, nv) } }, vm::commit, path,
            )
        }
        Text("Pivot of all motion of", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            doc.elements.reversed().forEach { e ->
                val on = MotionSettings.FX_NAMES.all { n -> e.motion.fx(n).anchor.let { it.mode == AnchorMode.NAMED && it.anchorId == a.id } }
                FilterChip(on, { vm.useAnchorForMotion(a.id, e.id, !on) }, label = { Text(e.name.ifBlank { e.kind.label }, fontSize = 11.sp) }, modifier = Modifier.height(26.dp).toggleMark(on))
            }
        }
        val users = usersOf(doc, a.id)
        if (users.isNotEmpty()) Hint("Used by: " + users.joinToString(", "))
    }
}
