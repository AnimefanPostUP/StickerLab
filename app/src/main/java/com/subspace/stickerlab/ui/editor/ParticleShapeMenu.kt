package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.ParamPick
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollState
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
import com.subspace.stickerlab.anim.AnimSheets
import com.subspace.stickerlab.anim.ParticleDrawer
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.filled.Movie
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.subspace.stickerlab.anim.ParticleShapes
import com.subspace.stickerlab.anim.TrailTextures
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.ui.common.HoverPanel
import kotlin.math.roundToInt

/** The values the particle shape menu changes: kept on opening so ✕ can put them back. */
private val MENU_KEYS = listOf("shape", "trail", "trailTex", "anim", "sheetMode")

/**
 * The particle shape and trail texture menu (like the add-motion / add-effect menus): a tap tries a shape or texture on
 * the system at once (orange), ✓ or closing keeps what is tried, ✕ puts back what was there when the menu opened.
 * [tab] 0 = shapes, 1 = trail textures, 2 = animated spritesheets.
 */
@Composable
fun ParticleShapePanel(
    vm: EditorViewModel, el: Element?, open: Boolean, tab: Int, onTab: (Int) -> Unit,
    columns: Int, onColumns: (Int) -> Unit, modifier: Modifier = Modifier,
) {
    // what was there when the menu opened
    var orig by remember { mutableStateOf<Pair<String, Map<String, Float?>>?>(null) }
    var origLayers by remember { mutableStateOf(el?.particleLayers.orEmpty()) }
    // one of several shapes of the particle: picked for that one
    val layer = el?.particleLayers?.firstOrNull { it.id.isNotEmpty() && it.id == vm.shapeLayer }
    val wasLayer = origLayers.firstOrNull { it.id == layer?.id }
    fun setLayer(f: (com.subspace.stickerlab.data.ParticleLayer) -> com.subspace.stickerlab.data.ParticleLayer) {
        layer?.let { l -> vm.editSel(live = true) { com.subspace.stickerlab.data.ParticleStack.update(it, l.id, f) } }
    }
    if (open && el != null && orig?.first != el.id) { orig = el.id to MENU_KEYS.associateWith { el.particles[it] }; origLayers = el.particleLayers }
    if (!open && orig != null) orig = null
    fun finish(keep: Boolean) {
        val o = orig
        if (!keep && o != null && o.first == el?.id) {
            vm.editSel(live = true) { e -> e.copy(particles = e.particles.filterKeys { it !in MENU_KEYS } + o.second.mapNotNull { (k, v) -> v?.let { k to it } }, particleLayers = origLayers) }
        } else vm.commit()
        vm.closeShapeMenu()
    }
    val pick = when (tab) { 0 -> ParamPick.SHAPE; 1 -> ParamPick.TRAIL; else -> ParamPick.SHEET }
    val page = rememberLookPage(pick, open to el?.id, (if (layer != null && tab != 1) (if (tab == 0) layer.shape else layer.anim) else el?.particle(when (tab) { 0 -> "shape"; 1 -> "trailTex"; else -> "anim" })?.roundToInt())?.let { if (tab == 2) it - 1 else it })
    HoverPanel(
        visible = open && el != null, scroll = page.scroll,
        subHeader = { LookCategories(page) }, onSwipe = { page.next(it) }, pageAt = page.at,
        onClose = { finish(true) },
        onCancel = { finish(false) },
        modifier = modifier,
        header = {
            Text("Particle look", fontSize = 16.sp, maxLines = 1, modifier = Modifier.weight(1f))
            FilterChip(tab == 0, { onTab(0) }, label = { Text("Shapes", fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Filled.AutoAwesome, null, Modifier.size(14.dp)) })
            Spacer(Modifier.width(4.dp))
            FilterChip(tab == 1, { onTab(1) }, label = { Text("Trails", fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Filled.Timeline, null, Modifier.size(14.dp)) })
            Spacer(Modifier.width(4.dp))
            FilterChip(tab == 2, { onTab(2) }, label = { Text("Sheets", fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Filled.Movie, null, Modifier.size(14.dp)) })
            Spacer(Modifier.width(6.dp))
            ColumnsButton(columns, onChange = onColumns)
        },
    ) {
        if (el == null) return@HoverPanel
        if (tab == 0) {
            val anim = layer?.anim ?: el.particle("anim").roundToInt()
            // (a spritesheet stands in for the shape: then no shape is the current one)
            val cur = if (anim > 0) -1 else layer?.shape ?: el.particle("shape").roundToInt()
            val was = if (layer != null) wasLayer?.takeIf { it.anim == 0 }?.shape else if ((orig?.second?.get("anim") ?: 0f) > 0.5f) null else orig?.second?.get("shape")?.roundToInt()
            ParticleShapeGrid(page, cur, was, columns, sticker = layer == null) { id ->
                if (id == cur) finish(true) else if (layer != null) setLayer { it.copy(shape = id, anim = 0) } else vm.editSel(live = true) { it.copy(particles = it.particles - "anim" + ("shape" to id.toFloat())) }
            }
            Hint("Tap a shape to try it on the particles (orange); tap it again or ✓ to keep it, ✕ to go back to the one you had.")
        } else if (tab == 2) {
            val cur = (layer?.anim ?: el.particle("anim").roundToInt()) - 1
            val was = (if (layer != null) wasLayer?.anim ?: 0 else orig?.second?.get("anim")?.roundToInt() ?: 0) - 1
            AnimSheetGrid(page, cur, was, columns) { id ->
                if (id == cur) finish(true) else if (layer != null) setLayer { it.copy(anim = id + 1) } else vm.editSel(live = true) {
                    // each particle plays it from its own start, unless the frames were set otherwise
                    val mode = it.particles["sheetMode"] ?: com.subspace.stickerlab.anim.SpriteSheets.MODE_LOOP.toFloat()
                    it.copy(particles = it.particles + ("anim" to (id + 1).toFloat()) + ("sheetMode" to mode))
                }
            }
            Hint("Animations each particle plays, in their own colors. How the frames are picked: \"Sheet frames\" in the Shape settings. Picking a shape takes the animation off.")
        } else {
            val cur = el.particle("trailTex").roundToInt()
            val on = el.particle("trail") > 0.5f
            val was = orig?.second?.get("trailTex")?.roundToInt() ?: 0
            val wasOn = (orig?.second?.get("trail") ?: 0f) > 0.5f
            TrailTextureGrid(page, if (on) cur else -1, if (wasOn) was else null, columns) { id ->
                if (id == cur && on) finish(true) else vm.editSel(live = true) { it.copy(particles = it.particles + ("trailTex" to id.toFloat()) + ("trail" to 1f)) }
            }
            Hint("Textures laid along the trail of every particle (the trail turns on when you try one). Length, width and fade are in the Trail settings.")
        }
    }
}

/** The categories of the particles' shapes ([sticker]: with the one that shows a sticker) or trails, with their numbers. */
internal fun lookGroups(pick: ParamPick, sticker: Boolean = true): List<Pair<String, List<Int>>> =
    if (pick == ParamPick.TRAIL) TrailTextures.categories
    else if (pick == ParamPick.SHEET) com.subspace.stickerlab.anim.AnimSheets.categories
    else listOf("Basic" to (0 until ParticleShapes.FIRST).filter { sticker || it != ParticleSpecs.SHAPE_STICKER }) + ParticleShapes.categories

/** Which category a shape or trail browser shows. */
internal class LookPage(val pick: ParamPick, start: Int) {
    val names = lookGroups(pick).map { it.first }
    /** Its place in [names]; [ALL] = all of them, one after the other. */
    var at by mutableIntStateOf(start)
        private set
    val scroll = ScrollState(0)

    fun show(i: Int) { at = i.coerceIn(ALL, names.size - 1); last[pick] = at }
    fun next(by: Int) = show(at + by)

    companion object {
        const val ALL = -1
        /** The one looked at last, for when nothing is picked. */
        private val last = HashMap<ParamPick, Int>()

        /** Opened with [cur] picked: at its category. */
        fun of(pick: ParamPick, cur: Int?) = LookPage(pick, lookGroups(pick).indexOfFirst { cur in it.second }.takeIf { it >= 0 } ?: last[pick] ?: 0)
    }
}

/** The page of a browser, made anew each time it opens ([key]). */
@Composable
internal fun rememberLookPage(pick: ParamPick, key: Any?, cur: Int?): LookPage {
    val page = remember(pick, key) { LookPage.of(pick, cur) }
    // another category starts at its top
    LaunchedEffect(page.at) { page.scroll.scrollTo(0) }
    return page
}

/** The categories in a row to pick one from; the button before them opens them all as a list. */
@Composable
internal fun LookCategories(page: LookPage, modifier: Modifier = Modifier) {
    val row = rememberLazyListState()
    LaunchedEffect(page.at) { row.animateScrollToItem((page.at).coerceAtLeast(0)) }
    var menu by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            Icon(
                Icons.AutoMirrored.Filled.List, "All categories",
                Modifier.clip(RoundedCornerShape(8.dp)).clickable { menu = true }.padding(6.dp).size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DropdownMenu(menu, { menu = false }) {
                val counts = remember { lookGroups(page.pick).map { it.second.size } }
                for (i in LookPage.ALL until page.names.size) DropdownMenuItem(
                    text = { Text(if (i < 0) "All (${counts.sum()})" else "${page.names[i]} (${counts[i]})", fontSize = 13.sp, color = if (i == page.at) MaterialTheme.colorScheme.primary else Color.Unspecified) },
                    onClick = { page.show(i); menu = false },
                )
            }
        }
        LazyRow(state = row, modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            items(page.names.size + 1) { k ->
                val i = k - 1; val on = i == page.at
                Text(
                    if (i < 0) "All" else page.names[i], fontSize = 12.sp, maxLines = 1,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable { page.show(i) }.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** What [page] shows of all [groups], each under its name when there are several. */
@Composable
private fun LookGrid(page: LookPage, groups: List<Pair<String, List<Int>>>, columns: Int, tile: @Composable (Int) -> Unit) {
    groups.forEachIndexed { i, (title, ids) ->
        if (page.at != LookPage.ALL && page.at != i) return@forEachIndexed
        if (page.at == LookPage.ALL) PickerGroupTitle(title)
        ColumnGrid(ids, columns) { tile(it) }
    }
}

/** The trail textures of [page]'s category: [cur] is marked, as tried when it is not [was]. */
@Composable
internal fun TrailTextureGrid(page: LookPage, cur: Int, was: Int?, columns: Int, onPick: (Int) -> Unit) {
    val images = remember { HashMap<Int, ImageBitmap>() }
    LookGrid(page, TrailTextures.categories, columns) { id ->
        PickerTile(
            TrailTextures.defs[id].name + if (id == cur && id == was) " ✓" else "", preview = id == cur && id != was, dim = false, picture = Color(0xFF2E2E38),
            onClick = { onPick(id) }, onHold = null,
        ) {
            val img = images.getOrPut(id) { TrailTextures.bitmap(id).asImageBitmap() }
            Image(img, null, Modifier.fillMaxSize().padding(horizontal = 3.dp, vertical = 14.dp), contentScale = ContentScale.FillWidth)
        }
    }
}

/** The built-in spritesheets of [page]'s category, playing: [cur] is marked, as tried when it is not [was]. */
@Composable
internal fun AnimSheetGrid(page: LookPage, cur: Int, was: Int, columns: Int, onPick: (Int) -> Unit) {
    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(80); frame = (frame + 1) % AnimSheets.FRAMES } }
    LookGrid(page, AnimSheets.categories, columns) { id ->
        PickerTile(
            AnimSheets.defs[id].name + if (id == cur && id == was) " ✓" else "", preview = id == cur && id != was, dim = false, picture = Color(0xFF2E2E38),
            onClick = { onPick(id) }, onHold = null,
        ) {
            // (made off the main thread: the noisy ones take a moment the first time)
            val made by androidx.compose.runtime.produceState<ImageBitmap?>(null, id) {
                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { AnimSheets.bitmap(id) }.asImageBitmap()
            }
            Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                val img = made ?: return@Canvas
                val cell = img.width / AnimSheets.COLS
                val edge = minOf(size.width, size.height).toInt()
                drawImage(
                    img, srcOffset = IntOffset(frame % AnimSheets.COLS * cell, frame / AnimSheets.COLS * cell), srcSize = IntSize(cell, cell),
                    dstOffset = IntOffset((size.width.toInt() - edge) / 2, (size.height.toInt() - edge) / 2), dstSize = IntSize(edge, edge),
                )
            }
        }
    }
}

/** The particle shapes of [page]'s category: [cur] is marked, as tried when it is not [was]. [sticker]: also the one that shows a sticker. */
@Composable
internal fun ParticleShapeGrid(page: LookPage, cur: Int, was: Int?, columns: Int, sticker: Boolean, onPick: (Int) -> Unit) {
    val groups = remember(sticker) { lookGroups(ParamPick.SHAPE, sticker) }
    LookGrid(page, groups, columns) { id ->
        PickerTile(
            ParticleSpecs.SHAPES.getOrElse(id) { "?" } + if (id == cur && id == was) " ✓" else "", preview = id == cur && id != was, dim = false, picture = Color(0xFF2E2E38),
            onClick = { onPick(id) }, onHold = null,
        ) {
            if (id == ParticleSpecs.SHAPE_STICKER) Icon(Icons.Filled.Image, null, Modifier.size(26.dp), tint = Color.White.copy(alpha = 0.8f))
            else Image(shapeImage(id), null, Modifier.fillMaxSize().padding(6.dp), contentScale = ContentScale.Fit)
        }
    }
}

/** Particle shape [id] alone in white. */
@Composable
internal fun shapeImage(id: Int): ImageBitmap = remember(id) {
    shapeImages.getOrPut(id) { (if (id >= ParticleShapes.FIRST) ParticleShapes.thumb(id, 96) else ParticleDrawer(1f).thumb(id)).asImageBitmap() }
}

private val shapeImages = HashMap<Int, ImageBitmap>()
