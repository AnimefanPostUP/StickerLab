package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.ParticleDrawer
import com.subspace.stickerlab.anim.ParticleShapes
import com.subspace.stickerlab.anim.TrailTextures
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.ui.common.HoverPanel
import kotlin.math.roundToInt

/** The values the particle shape menu changes: kept on opening so ✕ can put them back. */
private val MENU_KEYS = listOf("shape", "trail", "trailTex")

/**
 * The particle shape and trail texture menu (like the add-motion / add-effect menus): a tap tries a shape or texture on
 * the system at once (orange), ✓ or closing keeps what is tried, ✕ puts back what was there when the menu opened.
 * [tab] 0 = shapes, 1 = trail textures.
 */
@Composable
fun ParticleShapePanel(
    vm: EditorViewModel, el: Element?, open: Boolean, tab: Int, onTab: (Int) -> Unit,
    columns: Int, onColumns: (Int) -> Unit, modifier: Modifier = Modifier,
) {
    // what was there when the menu opened
    var orig by remember { mutableStateOf<Pair<String, Map<String, Float?>>?>(null) }
    if (open && el != null && orig?.first != el.id) orig = el.id to MENU_KEYS.associateWith { el.particles[it] }
    if (!open && orig != null) orig = null
    fun finish(keep: Boolean) {
        val o = orig
        if (!keep && o != null && o.first == el?.id) {
            vm.editSel(live = true) { e -> e.copy(particles = e.particles.filterKeys { it !in MENU_KEYS } + o.second.mapNotNull { (k, v) -> v?.let { k to it } }) }
        } else vm.commit()
        vm.closeShapeMenu()
    }
    HoverPanel(
        visible = open && el != null,
        onClose = { finish(true) },
        onCancel = { finish(false) },
        modifier = modifier,
        header = {
            Text("Particle look", fontSize = 16.sp, maxLines = 1, modifier = Modifier.weight(1f))
            FilterChip(tab == 0, { onTab(0) }, label = { Text("Shapes", fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Filled.AutoAwesome, null, Modifier.size(14.dp)) })
            Spacer(Modifier.width(4.dp))
            FilterChip(tab == 1, { onTab(1) }, label = { Text("Trails", fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Filled.Timeline, null, Modifier.size(14.dp)) })
            Spacer(Modifier.width(6.dp))
            ColumnsButton(columns, onChange = onColumns)
        },
    ) {
        if (el == null) return@HoverPanel
        if (tab == 0) {
            val cur = el.particle("shape").roundToInt()
            val was = orig?.second?.get("shape")?.roundToInt()
            ParticleShapeGrid(cur, was, columns, sticker = true) { id ->
                if (id == cur) finish(true) else vm.editSel(live = true) { it.copy(particles = it.particles + ("shape" to id.toFloat())) }
            }
            Hint("Tap a shape to try it on the particles (orange); tap it again or ✓ to keep it, ✕ to go back to the one you had.")
        } else {
            val cur = el.particle("trailTex").roundToInt()
            val on = el.particle("trail") > 0.5f
            val was = orig?.second?.get("trailTex")?.roundToInt() ?: 0
            val wasOn = (orig?.second?.get("trail") ?: 0f) > 0.5f
            TrailTextureGrid(if (on) cur else -1, if (wasOn) was else null, columns) { id ->
                if (id == cur && on) finish(true) else vm.editSel(live = true) { it.copy(particles = it.particles + ("trailTex" to id.toFloat()) + ("trail" to 1f)) }
            }
            Hint("Textures laid along the trail of every particle (the trail turns on when you try one). Length, width and fade are in the Trail settings.")
        }
    }
}

/** All trail textures by category: [cur] is marked, as tried when it is not [was]. */
@Composable
internal fun TrailTextureGrid(cur: Int, was: Int?, columns: Int, onPick: (Int) -> Unit) {
    val images = remember { HashMap<Int, ImageBitmap>() }
    TrailTextures.categories.forEach { (title, ids) ->
        PickerGroupTitle(title)
        ColumnGrid(ids, columns) { id ->
            PickerTile(
                TrailTextures.defs[id].name + if (id == cur && id == was) " ✓" else "", preview = id == cur && id != was, dim = false, picture = Color(0xFF2E2E38),
                onClick = { onPick(id) }, onHold = null,
            ) {
                val img = images.getOrPut(id) { TrailTextures.bitmap(id).asImageBitmap() }
                Image(img, null, Modifier.fillMaxSize().padding(horizontal = 3.dp, vertical = 14.dp), contentScale = ContentScale.FillWidth)
            }
        }
    }
}

/** All particle shapes by category: [cur] is marked, as tried when it is not [was]. [sticker]: also the one that shows a sticker. */
@Composable
internal fun ParticleShapeGrid(cur: Int, was: Int?, columns: Int, sticker: Boolean, onPick: (Int) -> Unit) {
    val groups = remember(sticker) {
        listOf("Basic" to (0 until ParticleShapes.FIRST).filter { sticker || it != ParticleSpecs.SHAPE_STICKER }) + ParticleShapes.categories
    }
    groups.forEach { (title, ids) ->
        PickerGroupTitle(title)
        ColumnGrid(ids, columns) { id ->
            PickerTile(
                ParticleSpecs.SHAPES.getOrElse(id) { "?" } + if (id == cur && id == was) " ✓" else "", preview = id == cur && id != was, dim = false, picture = Color(0xFF2E2E38),
                onClick = { onPick(id) }, onHold = null,
            ) {
                if (id == ParticleSpecs.SHAPE_STICKER) Icon(Icons.Filled.Image, null, Modifier.size(26.dp), tint = Color.White.copy(alpha = 0.8f))
                else Image(shapeImage(id), null, Modifier.fillMaxSize().padding(6.dp), contentScale = ContentScale.Fit)
            }
        }
    }
}

/** Particle shape [id] alone in white. */
@Composable
internal fun shapeImage(id: Int): ImageBitmap = remember(id) {
    shapeImages.getOrPut(id) { (if (id >= ParticleShapes.FIRST) ParticleShapes.thumb(id, 96) else ParticleDrawer(1f).thumb(id)).asImageBitmap() }
}

private val shapeImages = HashMap<Int, ImageBitmap>()
