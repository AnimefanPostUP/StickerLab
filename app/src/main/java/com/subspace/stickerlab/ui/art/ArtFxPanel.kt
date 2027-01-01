package com.subspace.stickerlab.ui.art

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.FrameStrip
import com.subspace.stickerlab.data.Gradients
import com.subspace.stickerlab.art.ArtFx
import com.subspace.stickerlab.art.ArtTree
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.FxPage
import com.subspace.stickerlab.data.Ids
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.ui.common.BlendButton
import com.subspace.stickerlab.ui.common.BlendMenu
import com.subspace.stickerlab.ui.common.HueRow
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.SectionBox
import com.subspace.stickerlab.ui.editor.AddEffectGrid
import com.subspace.stickerlab.ui.editor.CurvesEditor
import com.subspace.stickerlab.ui.editor.FX_TAB_EFFECTS
import com.subspace.stickerlab.ui.editor.FxPageBar
import com.subspace.stickerlab.ui.editor.FxTabIcons
import com.subspace.stickerlab.ui.editor.GradientStopsEditor
import com.subspace.stickerlab.ui.editor.Hint
import com.subspace.stickerlab.ui.editor.MenuSearchField
import com.subspace.stickerlab.ui.editor.MiniButton
import com.subspace.stickerlab.ui.editor.PATTERN_COLORS
import com.subspace.stickerlab.ui.editor.ParamControl
import com.subspace.stickerlab.ui.editor.shownFxPage

/* The Effects tab: the app's effects on one part or group. The only panel that knows them. */

/** What the effect menu needs from the editor: moving previews and how a background variation becomes an effect. */
class ArtFxSource(
    val previews: Map<EffectType, FrameStrip>,
    val backgrounds: Map<Int, FrameStrip>,
    val want: () -> Unit,
    val wantBackgrounds: () -> Unit,
    val background: (Int) -> Effect,
)

/** These work on the whole scene or need an element of its own. */
private val NOT_ON_PARTS = setOf(EffectType.NODE_FX, EffectType.BEND, EffectType.GRAB_PASS, EffectType.MASK)

@Composable
internal fun ColumnScope.ArtFxPanel(ui: ArtUi, studio: ArtStudio, ask: AskColor, onAdd: () -> Unit) {
    val n = ArtTree.find(ui.doc, ui.selected) ?: return Hint("Pick a part or a group first.")
    fun list(live: Boolean, f: (List<Effect>) -> List<Effect>) = studio.editNode(n.id, live) { it.copy(fx = f(it.fx)) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("On ${n.title}", fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f))
        if (n.fx.isNotEmpty()) Switch(n.fxOn, { v -> studio.editNode(n.id) { it.copy(fxOn = v) } }, Modifier.scale(0.65f))
        ActionPill("Add effect", Icons.Filled.Add, onClick = onAdd)
    }
    if (n.fx.isEmpty()) return Hint("Effects work on this part alone, with everything in it if it is a group. Parts whose effects move are kept apart from the still ones, which are drawn only once.")
    // the last one is applied last: on top, as in the Effects tab
    n.fx.asReversed().forEach { fx ->
        val at = n.fx.indexOfFirst { it.id == fx.id }
        fun set(m: Effect, live: Boolean) = list(live) { l -> l.map { if (it.id == m.id) m else it } }
        fun move(by: Int) = list(false) { l -> l.toMutableList().apply { add((at + by).coerceIn(0, l.size - 1), removeAt(at)) } }
        androidx.compose.runtime.key(fx.id) {
            SectionBox("art/fx/${fx.id}", fx.title + if (fx.on) "" else " (off)", defaultOpen = true) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Switch(fx.on, { set(fx.copy(on = it), false) }, Modifier.scale(0.6f))
                    var blend by remember { mutableStateOf(false) }
                    Box(Modifier.weight(1f)) {
                        val modes = ModBlend.choices(fx.type).filter { it != ModBlend.MASK }
                        BlendButton(fx.blend.label, MaterialTheme.colorScheme.primary) { blend = true }
                        BlendMenu(blend, { blend = false }, modes.map { it.label }, modes.indexOf(fx.blend), "Blend") { i -> blend = false; set(fx.copy(blend = modes[i]), false) }
                    }
                    MiniButton(Icons.Filled.ArrowUpward, "Applied later", at < n.fx.size - 1) { move(1) }
                    MiniButton(Icons.Filled.ArrowDownward, "Applied earlier", at > 0) { move(-1) }
                    MiniButton(Icons.Filled.ContentCopy, "Duplicate") { list(false) { l -> l.toMutableList().apply { add(at + 1, fx.copy(id = Ids.new("fx"))) } } }
                    MiniButton(Icons.Filled.Delete, "Delete") { list(false) { l -> l.filter { it.id != fx.id } } }
                }
                CompactSlider("Opacity", fx.opacity, 0f..1f, 1f, { v -> set(fx.copy(opacity = v), true) }, studio::commit, valueText = ::percent)
                FxSettings(fx, ::set, studio, ask)
            }
        }
    }
    if (!ArtFx.still(n.activeFx)) {
        Hint("Its effects move, so this part is drawn anew for every frame. Paint them in to keep the look they have now.")
        PillRow { ActionPill("Paint the effects in", Icons.Filled.GridOn) { studio.toPixels(withFx = true) } }
    }
}

/** An effect's own settings: its numbers, text, gradient or curves, then its colors. */
@Composable
private fun FxSettings(fx: Effect, set: (Effect, Boolean) -> Unit, studio: ArtStudio, ask: AskColor) {
    val spec = fx.spec
    /** The effect as it is when a color has been picked, not when the picker was opened. */
    fun now() = ArtTree.all(studio.doc.nodes).flatMap { it.fx }.firstOrNull { it.id == fx.id } ?: fx
    if (spec.text != null) {
        var text by remember(fx.id) { mutableStateOf(fx.text) }
        OutlinedTextField(text, { text = it; set(fx.copy(text = it), true) }, label = { Text("Text") }, singleLine = true, keyboardOptions = com.subspace.stickerlab.ui.common.submitOptions(), keyboardActions = com.subspace.stickerlab.ui.common.submitActions(), modifier = Modifier.fillMaxWidth())
        LaunchedEffect(text) { kotlinx.coroutines.delay(800); studio.commit() }
    }
    spec.params.filter { p -> p.visible?.invoke { k -> fx.p(k) } != false }.forEach { p ->
        ParamControl(p, fx.p(p.key), { v -> set(fx.copy(params = fx.params + (p.key to v)), true) }, studio::commit, null)
    }
    if (Gradients.has(fx.type)) GradientStopsEditor(
        fx.id, Gradients.stops(fx), { st, live -> set(Gradients.withStops(fx, st), live) }, studio::commit,
        colorPath = { Gradients.colorKey(fx, it) }, title = { "Color ${it + 1}" },
        onColor = { title, key, _ -> ask(title, now().c(key)) { c, done -> now().let { m -> set(m.copy(colors = m.colors + (key to c)), !done) } } },
    )
    if (fx.type == EffectType.CURVES) CurvesEditor(fx, set, studio::commit)
    if (!Gradients.has(fx.type)) spec.colors.filter { !it.hidden && com.subspace.stickerlab.data.GroupFx.shows(fx, it) }.forEach { cs ->
        HueRow(
            cs.label, fx.c(cs.key), { v -> set(fx.copy(colors = fx.colors + (cs.key to v)), true) }, studio::commit,
            onCustom = { ask("${fx.title}: ${cs.label}", fx.c(cs.key)) { c, done -> now().let { m -> set(m.copy(colors = m.colors + (cs.key to c)), !done) } } },
        )
    }
    if (spec.timed) CompactSlider("Later in the loop", fx.offset, 0f..1f, 0f, { v -> set(fx.copy(offset = v), true) }, studio::commit, valueText = ::percent)
    if (fx.clip != spec.clip || spec.clip) CompactToggle("Only inside the part", fx.clip) { v -> set(fx.copy(clip = v), false) }
}

/** The app's effect menu over the panels: tabs, search, moving tiles. A tap adds the effect to the picked part. */
@Composable
internal fun ArtFxMenu(studio: ArtStudio, source: ArtFxSource, columns: Int, onClose: () -> Unit, modifier: Modifier = Modifier) {
    var tab by rememberSaveable { mutableIntStateOf(FX_TAB_EFFECTS) }
    val pages = remember { mutableStateMapOf<Int, FxPage>() }
    var all by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { source.want() }
    fun add(m: Effect) {
        if (m.type in NOT_ON_PARTS) return studio.say("${m.title} only works on a whole element: add it in the editor's Effects tab")
        studio.editNode { it.copy(fx = it.fx + m) }
        onClose()
    }
    // (a stand-in for the part: a part is treated as a shape)
    val kind = ElementKind.SHAPE
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MenuSearchField(query, { query = it }, "Search effects", Modifier.weight(1f))
                MiniButton(Icons.Filled.Close, "Close", onClick = onClose)
            }
            if (query.isBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                FxTabIcons(kind, tab) { tab = it }
                Box(Modifier.weight(1f)) { FxPageBar(tab, shownFxPage(tab, pages[tab]), all, { all = true }) { all = false; pages[tab] = it } }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                AddEffectGrid(
                    source.previews, kind, columns, bgPreviews = source.backgrounds, onPickBg = { add(source.background(it)) }, onBackgrounds = source.wantBackgrounds,
                    tab = tab, page = pages[tab], allPages = all, query = query,
                ) { add(Effect.create(it)) }
            }
        }
    }
}
