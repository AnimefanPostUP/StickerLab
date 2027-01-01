package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.subspace.stickerlab.anim.FrameStrip
import com.subspace.stickerlab.data.Favorites
import com.subspace.stickerlab.data.ParticlePresets
import com.subspace.stickerlab.ui.common.HoverPanel
import com.subspace.stickerlab.ui.common.MenuBar

/**
 * The menu of new particle systems, or of what to turn the selected one into ([EditorViewModel.particleInto]) (as the add-effect and add-motion menus): each with a live preview, on pages with sections. A tap
 * tries one in the scene (orange), a second tap or ✓ keeps it, ✕ takes it out again.
 */
@Composable
internal fun ParticleAddPanel(
    vm: EditorViewModel, open: Boolean, columns: Int, onColumns: (Int) -> Unit,
    modifier: Modifier, height: Dp?, onHeight: ((Dp) -> Unit)?, edge: Modifier?,
) {
    val pages = ParticlePresets.pages
    val nav = remember { PickerNav() }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var all by rememberSaveable { mutableStateOf(true) }
    var query by rememberSaveable { mutableStateOf("") }
    var search by remember { mutableStateOf(false) }
    val into = remember(open) { vm.particleInto != null }
    val trying by vm.trying.collectAsStateWithLifecycle()
    val tried = trying?.let { vm.triedParticles() }
    LaunchedEffect(open) {
        if (open) vm.requestParticleThumbs()
        // (closed for a while: the pictures are let go, and come back from the disk cache)
        else { search = false; kotlinx.coroutines.delay(20_000); vm.releaseParticleThumbs() }
    }
    HoverPanel(
        visible = open,
        onClose = { vm.closeParticleMenu(keep = true) },
        onCancel = { vm.closeParticleMenu(keep = false) },
        modifier = modifier, height = height, onHeight = onHeight, edge = edge,
        header = {
            AddMenuGrip(if (into) "Ready-made particles" else "Add particles", vm.appPrefs, Modifier.weight(1f))
            val searching = search || query.isNotEmpty()
            MenuSearchButton(searching) { search = !searching; query = "" }
        },
        scroll = nav.scroll,
        side = { PickerStrip(nav) },
        pageAt = if (query.isNotBlank()) null else if (all) 0 else page + 1,
        onSwipe = { dir -> if (query.isBlank()) swipePage(pages.indices.toList(), page, all, dir).let { (a, p) -> all = a; page = p } },
        bars = true,
        subHeader = {
            if (search || query.isNotEmpty()) MenuBar {
                MenuSearchField(query, { query = it }, "Search particles", Modifier.weight(1f), focus = search) { if (query.isBlank()) { query = ""; search = false } }
            }
        },
        contentHeader = {
            PickerListHeader(
                query.isNotBlank(), columns, onColumns, favorite = tried?.let { Favorites.particles(it) },
                onFavorite = vm::toggleFavorite, onFavoritesFirst = vm::toggleFavoritesFirst, tabs = {},
            ) { MenuPageBar(pages.map { it.first }, page, all, { all = true }) { all = false; page = it } }
        },
    ) {
        val previews by vm.particleThumbs.collectAsStateWithLifecycle()
        LaunchedEffect(page, all, query.isBlank()) { nav.scroll.scrollTo(0) }
        ParticlePresetGrid(previews, columns, nav, tried, if (all) null else page, query) { n -> if (n == tried) vm.closeParticleMenu(keep = true) else vm.tryParticles(n) }
        Hint(if (into) "Tap one to try it on this system (orange): it replaces its particle settings. Tap it again or ✓ to keep it, ✕ to go back to what you had."
            else "Tap one to try it in the scene (orange); tap it again or ✓ to keep it, ✕ to drop it. Shape, colors and movement can all be changed in its settings.")
    }
}

/** The ready-made systems of [page] in its sections (null = of all pages) or that match [query]; [tried] is marked. */
@Composable
private fun ParticlePresetGrid(previews: Map<String, FrameStrip>, columns: Int, nav: PickerNav, tried: String?, page: Int?, query: String, onTap: (String) -> Unit) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(90); tick++ } }
    val marks = LocalFavorites.current
    val q = query.trim().lowercase()
    val cats = ParticlePresets.categories
    val found = when {
        q.isNotEmpty() -> remember(q) { MenuIndex.particles.find(q).let { rank -> com.subspace.stickerlab.data.SearchWords.sort(cats) { c, n -> rank(c to n) }.first } }
        page != null -> ParticlePresets.pages[page].second
        else -> cats
    }
    val favs = if (!marks.first) emptyList() else found.flatMap { it.second }.filter { Favorites.particles(it) in marks }
    val groups = (if (favs.isEmpty()) emptyList() else listOf(FAVORITES_TITLE to favs)) + Favorites.without(found, favs)
    SideEffect { nav.groups = groups.map { it.first to categoryIcon(it.first) } }
    if (groups.isEmpty()) Hint("Nothing called \"${query.trim()}\".")
    CompositionLocalProvider(com.subspace.stickerlab.ui.common.LocalHoldMarks provides null) {
        groups.forEachIndexed { i, (title, names) ->
            PickerSection(i, title, nav) { ColumnGrid(names, columns) { n ->
                PickerTile(
                    n, favorite = Favorites.particles(n) in marks, preview = n == tried, dim = false, picture = Color(0xFF2E2E38),
                    onClick = { onTap(n) }, onHold = null,
                ) {
                    val frames = previews[n]
                    if (frames == null) Icon(Icons.Filled.Grain, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.5f))
                    else Image(frames[tick % 12 * frames.size / 12], n, Modifier.fillMaxSize())
                }
            } }
        }
    }
}

private fun categoryIcon(name: String): ImageVector = when (name) {
    FAVORITES_TITLE -> Icons.Filled.Star
    "Rain & snow", "Sky & wind" -> Icons.Filled.Cloud
    "Leaves & flowers" -> Icons.Filled.LocalFlorist
    "Animals & water" -> Icons.Filled.Pets
    "Fire", "Smoke & steam" -> Icons.Filled.LocalFireDepartment
    "Magic" -> Icons.Filled.AutoFixHigh
    "Light & sparks", "Stars & space" -> Icons.Filled.AutoAwesome
    "Party" -> Icons.Filled.Celebration
    "Love" -> Icons.Filled.Favorite
    "Money & sweets" -> Icons.Filled.Cake
    "Comic & memes", "Spooky" -> Icons.Filled.EmojiEmotions
    else -> Icons.Filled.Grain
}
