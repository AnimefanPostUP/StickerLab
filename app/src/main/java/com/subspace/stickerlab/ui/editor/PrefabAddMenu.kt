package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.subspace.stickerlab.data.Favorites
import com.subspace.stickerlab.data.Prefab
import com.subspace.stickerlab.data.PrefabKind
import com.subspace.stickerlab.data.SearchIndex
import com.subspace.stickerlab.data.SearchWords
import com.subspace.stickerlab.ui.common.HoverPanel
import com.subspace.stickerlab.ui.common.MenuBar
import com.subspace.stickerlab.ui.common.SelectAllField

private const val YOURS = "Yours"
private const val READY = "Ready-made"

/** The pages of a prefab menu: what they are called and what is in each; the first two (yours, ready-made) hold everything once, the tags come after. */
internal fun prefabPages(all: List<Prefab>): List<Pair<String, List<Prefab>>> {
    val (ready, own) = all.partition { it.builtIn }
    val tags = all.flatMap { it.tags }.distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
    return (listOf(YOURS to own, READY to ready) + tags.map { t -> "#$t" to all.filter { p -> p.tags.any { it.equals(t, true) } } }).filter { it.second.isNotEmpty() }
}

/**
 * The Selector HoverPanel of the prefabs of one [kind] (null = closed), as the add-effect menu: a tap tries one in the
 * scene (orange), a second tap or ✓ keeps it, ✕ puts everything back. Hold one for its name, description and tags.
 */
@Composable
internal fun PrefabAddPanel(
    vm: EditorViewModel, kind: PrefabKind?, columns: Int, onColumns: (Int) -> Unit,
    modifier: Modifier, height: Dp?, onHeight: ((Dp) -> Unit)?, edge: Modifier?,
) {
    // (what it showed last, while it slides out)
    var last by remember { mutableStateOf(kind ?: PrefabKind.FX_BUNDLE) }
    if (kind != null) SideEffect { last = kind }
    val shown = kind ?: last
    val every by vm.prefabRepo.prefabs.collectAsStateWithLifecycle()
    val mine = remember(every, shown) { every.filter { it.kind == shown } }
    val pages = remember(mine) { prefabPages(mine) }
    val index = remember(mine) { SearchIndex(mine, { listOf(it.name) + it.tags }, { it.description }) }
    val nav = remember { PickerNav() }
    var page by remember(shown) { mutableIntStateOf(0) }
    var all by remember(shown) { mutableStateOf(true) }
    var query by remember(shown) { mutableStateOf("") }
    var search by remember(shown) { mutableStateOf(false) }
    var details by remember { mutableStateOf<Prefab?>(null) }
    val at = page.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val trying by vm.trying.collectAsStateWithLifecycle()
    val tried = trying?.let { vm.triedPrefab() }
    LaunchedEffect(kind, mine) {
        if (kind != null) vm.requestThumbs(mine)
        else { search = false; kotlinx.coroutines.delay(20_000); vm.releasePrefabThumbs() }
    }
    HoverPanel(
        visible = kind != null,
        onClose = { vm.closePrefabMenu(keep = true) },
        onCancel = { vm.closePrefabMenu(keep = false) },
        modifier = modifier, height = height, onHeight = onHeight, edge = edge,
        header = {
            AddMenuGrip("Add: ${shown.label}", vm.appPrefs, Modifier.weight(1f))
            val searching = search || query.isNotEmpty()
            MenuSearchButton(searching) { search = !searching; query = "" }
        },
        scroll = nav.scroll,
        side = { PickerStrip(nav) },
        pageAt = if (query.isNotBlank()) null else if (all) 0 else at + 1,
        onSwipe = { dir -> if (query.isBlank()) swipePage(pages.indices.toList(), at, all, dir).let { (a, p) -> all = a; page = p } },
        bars = true,
        subHeader = {
            if (search || query.isNotEmpty()) MenuBar {
                MenuSearchField(query, { query = it }, "Search names, tags, descriptions", Modifier.weight(1f), focus = search) { if (query.isBlank()) { query = ""; search = false } }
            }
        },
        contentHeader = {
            PickerListHeader(
                query.isNotBlank(), columns, onColumns, favorite = tried?.let { Favorites.prefab(it) },
                onFavorite = vm::toggleFavorite, onFavoritesFirst = vm::toggleFavoritesFirst,
                extra = {
                    IconButton(onClick = { tried?.let { details = it } ?: vm.showMessage("Tap one to try it first, or hold one for its name, description and tags") }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Filled.Edit, "Name, description and tags", Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (tried != null) 1f else 0.5f))
                    }
                },
                tabs = {},
            ) { MenuPageBar(pages.map { it.first }, at, all, { all = true }) { all = false; page = it } }
        },
    ) {
        val thumbs by vm.thumbs.collectAsStateWithLifecycle()
        var tick by remember { mutableIntStateOf(0) }
        LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(90); tick++ } }
        LaunchedEffect(page, all, query.isBlank()) { nav.scroll.scrollTo(0) }
        val marks = LocalFavorites.current
        val once = pages.filter { !it.first.startsWith("#") }
        val found = when {
            query.isNotBlank() -> { val rank = index.find(query.trim()); SearchWords.sort(once) { _, p -> rank(p) }.first }
            all || pages.isEmpty() -> once
            else -> listOf(pages[at])
        }
        val favs = if (!marks.first) emptyList() else found.flatMap { it.second }.filter { Favorites.prefab(it) in marks }
        val groups = (if (favs.isEmpty()) emptyList() else listOf(FAVORITES_TITLE to favs)) + Favorites.without(found, favs)
        SideEffect { nav.groups = groups.map { (t, _) -> t to when (t) { FAVORITES_TITLE -> Icons.Filled.Star; YOURS -> Icons.Filled.Person; else -> Icons.Filled.Inventory2 } } }
        if (groups.isEmpty()) Hint(
            if (query.isNotBlank()) "Nothing called \"${query.trim()}\"."
            else if (shown == PrefabKind.NODES) "Nothing here yet. Save a Node effect from the node editor (its Save button)."
            else "Nothing here yet. Save an element (with its content) or the whole scene in Library › Prefabs.",
        )
        tried?.let { PrefabAbout(it) }
        groups.forEachIndexed { i, (title, items) ->
            PickerSection(i, title, nav) {
                ColumnGrid(items, columns) { p ->
                    PickerTile(
                        p.name, favorite = Favorites.prefab(p) in marks, preview = p.id == tried?.id, dim = false, picture = Color(0xFF2E2E38),
                        onClick = { if (p.id == tried?.id) vm.closePrefabMenu(keep = true) else vm.tryPrefab(p) }, onHold = { details = p },
                    ) {
                        val frames = thumbs[p.id]
                        if (frames == null) Icon(prefabIcon(p.kind), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.5f))
                        else Image(frames.get(tick, FilterQuality.Medium), p.name, Modifier.fillMaxSize())
                        if (p.placeholders > 0) Text(
                            "${p.placeholders}×▢", fontSize = 9.sp, color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp).clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)).padding(horizontal = 3.dp),
                        )
                    }
                }
            }
        }
        Hint(shown.hint + " Tap one to try it in the scene (orange); tap it again or ✓ to keep it, ✕ to go back to what you had. Hold one for its name, description and tags.")
    }
    details?.let { p -> PrefabDetailsDialog(p, mine, vm) { details = null } }
}

/** What is known of the prefab being tried: its description and its tags. */
@Composable
private fun PrefabAbout(p: Prefab) {
    val text = listOf(p.description, p.tags.joinToString(" ") { "#$it" }).filter { it.isNotBlank() }.joinToString("\n")
    if (text.isNotEmpty()) Text(
        text, fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

/** Name, description and tags of prefab [p]; a ready-made one can only be read, and copied to change it. [among]: the others of its kind. */
@Composable
private fun PrefabDetailsDialog(p: Prefab, among: List<Prefab>, vm: EditorViewModel, onClose: () -> Unit) {
    var name by remember(p.id) { mutableStateOf(p.name) }
    var about by remember(p.id) { mutableStateOf(p.description) }
    var tags by remember(p.id) { mutableStateOf(p.tags.joinToString(", ")) }
    var delete by remember(p.id) { mutableStateOf(false) }
    val taken = among.any { !it.builtIn && it.id != p.id && it.name == name.trim() }
    fun save() { if (name.isNotBlank() && !taken) { vm.describePrefab(p.id, name.trim(), about.trim(), Prefab.tagsOf(tags)); onClose() } }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (delete) "Delete prefab \"${p.name}\"?" else p.kind.label) },
        text = {
            if (!delete) Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (p.builtIn) {
                    Text(p.name, fontSize = 16.sp)
                    PrefabAbout(p)
                    Text("A ready-made one stays as it is. Make a copy to give it a name, a description and tags of your own.", fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    SelectAllField(name, { name = it }, label = { Text("Name") }, isError = taken, supportingText = if (taken) ({ Text("Another one has this name") }) else null)
                    PrefabNotes(about, { about = it }, tags, { tags = it }, among, ::save)
                }
            }
        },
        confirmButton = {
            when {
                delete -> TextButton(onClick = { if (vm.triedPrefab()?.id == p.id) vm.discardTry(); vm.deletePrefab(p); onClose() }, colors = DangerText()) { Text("Delete") }
                p.builtIn -> TextButton(onClick = { vm.copyPrefab(p); onClose() }) { Text("Make a copy") }
                else -> TextButton(enabled = name.isNotBlank() && !taken, onClick = ::save) { Text("Save") }
            }
        },
        dismissButton = {
            Row {
                if (!p.builtIn && !delete) TextButton(onClick = { delete = true }, colors = DangerText()) { Text("Delete") }
                TextButton(onClick = { if (delete) delete = false else onClose() }) { Text("Cancel") }
            }
        },
    )
}

/** The fields for a prefab's description and its tags; those used in [among] can be tapped. */
@Composable
internal fun PrefabNotes(about: String, onAbout: (String) -> Unit, tags: String, onTags: (String) -> Unit, among: List<Prefab>, onSubmit: () -> Unit) {
    SelectAllField(about, onAbout, label = { Text("Description") })
    SelectAllField(tags, onTags, label = { Text("Tags (with commas between)") }, onSubmit = onSubmit)
    val have = Prefab.tagsOf(tags)
    val known = among.flatMap { it.tags }.distinctBy { it.lowercase() }.sorted()
    if (known.isNotEmpty()) PrefabTagChips(known, have) { t ->
        onTags((if (have.any { it.equals(t, true) }) have.filter { !it.equals(t, true) } else have + t).joinToString(", "))
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PrefabTagChips(known: List<String>, have: List<String>, onTap: (String) -> Unit) =
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        known.forEach { t -> androidx.compose.material3.FilterChip(have.any { it.equals(t, true) }, { onTap(t) }, label = { Text(t, fontSize = 12.sp) }) }
    }
