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
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.Apps
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.subspace.stickerlab.anim.ParticleShapes
import com.subspace.stickerlab.anim.TrailTextures
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.ui.common.HoverPanel
import com.subspace.stickerlab.ui.common.navTab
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
    /** As the other menus at the bottom: as tall as the panel under it, sized by the handle at its top. */
    height: androidx.compose.ui.unit.Dp? = null, onHeight: ((androidx.compose.ui.unit.Dp) -> Unit)? = null, edge: Modifier? = null,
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
        subHeader = {
            androidx.compose.foundation.layout.Column {
                com.subspace.stickerlab.ui.common.SubNavbar(listOf("Shapes", "Trails", "Sheets"), tab, height = 32.dp, onSelect = onTab)
                LookSearch(page)
                LookCategories(page)
            }
        }, onSwipe = { page.next(it) }, pageAt = page.at,
        onClose = { finish(true) },
        onCancel = { finish(false) },
        modifier = modifier, height = height, onHeight = onHeight, edge = edge,
        header = {
            AddMenuGrip("Particle look", vm.appPrefs, Modifier.weight(1f))
            LookSearchButton(page)
            ColumnsButton(columns, onChange = onColumns)
        },
    ) {
        if (el == null) return@HoverPanel
        if (tab == 0) {
            val anim = layer?.anim ?: el.particle("anim").roundToInt()
            // (a spritesheet stands in for the shape: then no shape is the current one)
            val cur = if (anim > 0) -1 else layer?.shape ?: el.particle("shape").roundToInt()
            val was = if (layer != null) wasLayer?.takeIf { it.anim == 0 }?.shape else if ((orig?.second?.get("anim") ?: 0f) > 0.5f) null else orig?.second?.get("shape")?.roundToInt()
            ParticleShapeGrid(page, cur, was, columns, image = layer == null) { id ->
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

/** The categories of the particles' shapes ([image]: with the one that shows an image) or trails, with their numbers. */
internal fun lookGroups(pick: ParamPick, image: Boolean = true): List<Pair<String, List<Int>>> =
    if (pick == ParamPick.TRAIL) TrailTextures.categories
    else if (pick == ParamPick.SHEET) com.subspace.stickerlab.anim.AnimSheets.categories
    else listOf("Basic" to (0 until ParticleShapes.FIRST).filter { image || it != ParticleSpecs.SHAPE_IMAGE }) + ParticleShapes.categories

/** Which category a shape or trail browser shows. */
internal class LookPage(val pick: ParamPick, start: Int) {
    val names = lookGroups(pick).map { it.first }
    /** Its place in [names]; [ALL] = all of them, one after the other. */
    var at by mutableIntStateOf(start)
        private set
    val scroll = ScrollState(0)

    /** Set while searching: what of all categories has it in its name (nothing typed yet: the category). */
    var query by mutableStateOf("")
    var searching by mutableStateOf(false)
        private set

    fun search(on: Boolean) { searching = on; query = "" }
    fun show(i: Int) { search(false); at = i.coerceIn(ALL, names.size - 1); last[pick] = at }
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
        val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
        val firsts = remember(page.pick) { lookGroups(page.pick).map { it.second.first() } }
        LazyRow(state = row, modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
            items(page.names.size + 1) { k ->
                val i = k - 1; val on = i == page.at && !page.searching
                val ink = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                Row(
                    Modifier.navTab(on, k == 0, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.colorScheme.primary)
                        .clickable(onClickLabel = if (i < 0) "All" else page.names[i]) { page.show(i) }.height(32.dp).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (i < 0) Icon(Icons.Filled.Apps, if (on) null else "All", Modifier.size(19.dp), tint = ink) else LookIcon(page.pick, firsts[i], if (on) null else page.names[i], ink, light)
                    // the one shown says its name
                    if (on) Text(if (i < 0) "All" else page.names[i], fontSize = 12.sp, maxLines = 1, color = ink, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                }
            }
        }
    }
}

/** A category's sign: its first shape, trail or spritesheet ([id]). */
@Composable
private fun LookIcon(pick: ParamPick, id: Int, name: String?, ink: Color, light: Boolean) {
    val said = if (name == null) Modifier else Modifier.semantics { contentDescription = name }
    when (pick) {
        ParamPick.TRAIL -> Image(remember(id) { TrailTextures.bitmap(id).asImageBitmap() }, null, said.size(34.dp, 11.dp), contentScale = ContentScale.FillBounds, colorFilter = ColorFilter.tint(ink))
        ParamPick.SHEET -> {
            val made by androidx.compose.runtime.produceState<ImageBitmap?>(null, id) {
                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { AnimSheets.bitmap(id) }.asImageBitmap()
            }
            // a frame from its middle, on the tiles' dark
            Canvas(said.size(22.dp).clip(RoundedCornerShape(5.dp)).then(if (light) Modifier.background(Color(0xFF2E2E38)) else Modifier)) {
                val img = made ?: return@Canvas
                val cell = img.width / AnimSheets.COLS; val f = AnimSheets.FRAMES / 2
                drawImage(img, srcOffset = IntOffset(f % AnimSheets.COLS * cell, f / AnimSheets.COLS * cell), srcSize = IntSize(cell, cell), dstSize = IntSize(size.width.toInt(), size.height.toInt()))
            }
        }
        else -> Image(shapeImage(id), null, said.size(19.dp), contentScale = ContentScale.Fit, colorFilter = ColorFilter.tint(ink))
    }
}

/** The search over all categories of [page], under a selector's title while [LookPage.searching]. */
@Composable
internal fun LookSearch(page: LookPage) {
    if (page.searching) com.subspace.stickerlab.ui.common.MenuBar {
        MenuSearchField(page.query, { page.query = it }, when (page.pick) { ParamPick.TRAIL -> "Search trails"; ParamPick.SHEET -> "Search sheets"; else -> "Search shapes" }, Modifier.weight(1f), focus = page.query.isEmpty()) {
            if (page.query.isBlank()) page.search(false)
        }
    }
}

/** The magnifier of a selector's title. */
@Composable
internal fun LookSearchButton(page: LookPage) = MenuSearchButton(page.searching) { page.search(!page.searching) }

/** What [page] shows of all [groups], each under its name when there are several. */
@Composable
private fun LookGrid(page: LookPage, groups: List<Pair<String, List<Int>>>, columns: Int, name: (Int) -> String, tile: @Composable (Int) -> Unit) {
    if (page.query.isNotBlank()) {
        // (a category's name finds all of it)
        val found = groups.flatMap { (title, ids) -> ids.filter { id -> page.query.trim().split(' ').all { w -> name(id).contains(w, true) || title.contains(w, true) } } }
        if (found.isEmpty()) Hint("Nothing found.") else ColumnGrid(found, columns) { tile(it) }
        return
    }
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
    LookGrid(page, TrailTextures.categories, columns, { TrailTextures.defs[it].name }) { id ->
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
    LookGrid(page, AnimSheets.categories, columns, { AnimSheets.defs[it].name }) { id ->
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

/** The particle shapes of [page]'s category: [cur] is marked, as tried when it is not [was]. [image]: also the one that shows an image. */
@Composable
internal fun ParticleShapeGrid(page: LookPage, cur: Int, was: Int?, columns: Int, image: Boolean, onPick: (Int) -> Unit) {
    val groups = remember(image) { lookGroups(ParamPick.SHAPE, image) }
    LookGrid(page, groups, columns, { ParticleSpecs.SHAPES.getOrElse(it) { "?" } }) { id ->
        PickerTile(
            ParticleSpecs.SHAPES.getOrElse(id) { "?" } + if (id == cur && id == was) " ✓" else "", preview = id == cur && id != was, dim = false, picture = Color(0xFF2E2E38),
            onClick = { onPick(id) }, onHold = null,
        ) {
            if (id == ParticleSpecs.SHAPE_IMAGE) Icon(Icons.Filled.Image, null, Modifier.size(26.dp), tint = Color.White.copy(alpha = 0.8f))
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
