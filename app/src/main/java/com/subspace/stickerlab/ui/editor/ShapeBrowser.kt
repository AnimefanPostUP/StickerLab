package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.TrailTextures
import com.subspace.stickerlab.data.ParamPick
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.ui.common.HoverPanel

/** One setting that is being picked from the particles' shapes or trails: [set] tries number n (null = back to what was there), [commit] keeps it. */
internal class ShapeAsk(val title: String, val pick: ParamPick, val was: Int?, val set: (Int?) -> Unit, val commit: () -> Unit)

/** The editor's particle shape browser, for any setting to open. */
internal class ShapeBrowser {
    var ask by mutableStateOf<ShapeAsk?>(null)
        private set

    fun open(a: ShapeAsk) { finish(true); ask = a }

    fun finish(keep: Boolean) {
        val a = ask ?: return
        ask = null
        if (!keep) a.set(null)
        a.commit()
    }
}

/** null = none here (a dialog instead). */
internal val LocalShapeBrowser = staticCompositionLocalOf<ShapeBrowser?> { null }

private fun nameOf(pick: ParamPick, id: Int) = (if (pick == ParamPick.SHAPE) ParticleSpecs.SHAPES else TrailTextures.names).getOrElse(id) { "?" }

@Composable
private fun PickGrid(page: LookPage, pick: ParamPick, cur: Int, was: Int?, columns: Int, onPick: (Int) -> Unit) =
    if (pick == ParamPick.SHAPE) ParticleShapeGrid(page, cur, was, columns, image = false, onPick) else TrailTextureGrid(page, cur, was, columns, onPick)

/** The browser as a panel, like the one of the particles: a tap tries, ✓ or closing keeps, ✕ puts back what was there. */
@Composable
internal fun ShapeBrowserPanel(
    browser: ShapeBrowser, columns: Int, onColumns: (Int) -> Unit, modifier: Modifier = Modifier,
    /** As the other menus at the bottom: as tall as the panel under it, sized by the handle at its top. */
    height: Dp? = null, onHeight: ((Dp) -> Unit)? = null, edge: Modifier? = null,
    appPrefs: com.subspace.stickerlab.data.AppPrefs? = null,
) {
    val ask = browser.ask
    // (its content stays while it slides away)
    var last by remember { mutableStateOf<ShapeAsk?>(null) }
    if (ask != null) last = ask
    val page = rememberLookPage(last?.pick ?: ParamPick.SHAPE, last, last?.was)
    HoverPanel(
        visible = ask != null, onClose = { browser.finish(true) }, onCancel = { browser.finish(false) }, modifier = modifier,
        height = height, onHeight = onHeight, edge = edge,
        subHeader = { androidx.compose.foundation.layout.Column { LookSearch(page); LookCategories(page) } }, onSwipe = { page.next(it) }, pageAt = page.at, scroll = page.scroll,
        header = {
            if (appPrefs != null) AddMenuGrip(last?.title.orEmpty(), appPrefs, Modifier.weight(1f))
            else Text(last?.title.orEmpty(), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            LookSearchButton(page)
            ColumnsButton(columns, onChange = onColumns)
        },
    ) {
        val a = last ?: return@HoverPanel
        var cur by remember(a) { mutableIntStateOf(a.was ?: -1) }
        PickGrid(page, a.pick, cur, a.was, columns) { id -> if (id == cur) browser.finish(true) else { cur = id; a.set(id) } }
        Hint("Tap to try it on the effect (orange); tap it again or ✓ to keep it, ✕ to go back to what you had.")
    }
}

/** A button that shows what is picked ([cur]; null = nothing) and opens the browser. */
@Composable
internal fun PickRow(
    title: String, pick: ParamPick, cur: Int?, onOpen: () -> Unit = {}, onSet: (Int?) -> Unit, onCommit: () -> Unit,
    /** Set = drawn in place of the row's own button; calling its argument opens the browser. */
    button: (@Composable (() -> Unit) -> Unit)? = null,
) {
    val browser = LocalShapeBrowser.current
    // the setting as it is by then: other values of the effect may change while the browser is open
    val set by rememberUpdatedState(onSet); val commit by rememberUpdatedState(onCommit)
    var mine by remember { mutableStateOf<ShapeAsk?>(null) }
    var dialog by remember { mutableStateOf(false) }
    DisposableEffect(browser) { onDispose { if (mine != null && browser?.ask === mine) browser?.finish(true) } }
    val on = cur != null
    val ink = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val open = {
        onOpen()
        if (browser == null) dialog = true
        else ShapeAsk(title, pick, cur, { set(it) }, { commit() }).let { mine = it; browser.open(it) }
    }
    if (button != null) button(open) else Row(
        Modifier.fillMaxWidth().padding(top = 3.dp).clip(RoundedCornerShape(8.dp))
            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable { open() }.padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (cur != null && pick == ParamPick.SHAPE) Image(shapeImage(cur), null, Modifier.padding(end = 8.dp).size(18.dp), colorFilter = ColorFilter.tint(ink))
        Text(if (cur != null) nameOf(pick, cur) + " ▾" else if (pick == ParamPick.SHAPE) "Particle shapes…" else "Particle trails…", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = ink)
    }
    if (dialog) AlertDialog(
        onDismissRequest = { dialog = false }, confirmButton = { TextButton({ dialog = false }) { Text("Close") } }, title = { Text(title, fontSize = 16.sp) },
        text = { val page = rememberLookPage(pick, Unit, cur); Column { Row(verticalAlignment = Alignment.CenterVertically) { LookCategories(page, Modifier.weight(1f)); LookSearchButton(page) }; LookSearch(page); Column(Modifier.heightIn(max = 420.dp).verticalScroll(page.scroll)) { PickGrid(page, pick, cur ?: -1, cur, 4) { set(it); commit(); dialog = false } } } },
    )
}

/** Under a choice that also takes particle shapes or trails ([ParamSpec.pick]); with [ParamSpec.wide] both, and another element's outline. */
@Composable
internal fun PickRow(spec: ParamSpec, value: Float, onChange: (Float) -> Unit, onCommit: () -> Unit) {
    val pick = spec.pick ?: return
    // (before the first try: what ✕ goes back to)
    val from = remember { floatArrayOf(value) }
    val at = ParamPick.of(value)
    if (!spec.wide) {
        PickRow(
            spec.label, pick, at, onOpen = { from[0] = value },
            onSet = { id -> onChange(if (id == null) from[0] else (ParamPick.BASE + id).toFloat()) }, onCommit = onCommit,
        )
        return
    }
    val element = at == ParamPick.ELEMENT
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for ((kind, first) in listOf(ParamPick.SHAPE to 0, ParamPick.TRAIL to ParamPick.TRAILS)) Box(Modifier.weight(1f)) {
            PickRow(
                spec.label, kind, at?.takeIf { !element && (it >= ParamPick.TRAILS) == (kind == ParamPick.TRAIL) }?.let { it - first }, onOpen = { from[0] = value },
                onSet = { id -> onChange(if (id == null) from[0] else (ParamPick.BASE + first + id).toFloat()) }, onCommit = onCommit,
            )
        }
        val scheme = MaterialTheme.colorScheme
        Text(
            "Element", fontSize = 12.sp, maxLines = 1, color = if (element) scheme.onPrimary else scheme.onSurface,
            modifier = Modifier.padding(top = 3.dp).clip(RoundedCornerShape(8.dp)).background(if (element) scheme.primary else scheme.surfaceContainerHighest)
                .clickable { onChange(if (element) spec.default else ParamPick.ELEMENT_VALUE); onCommit() }.padding(horizontal = 10.dp, vertical = 6.dp)
                .semantics { selected = element; contentDescription = "Another element's shape" },
        )
    }
    if (element) Hint("Which element: under Other element. Its outline as it looks at each moment.")
}
