package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HorizontalSplit
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.MotionSpecs
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.ui.common.HueRow
import com.subspace.stickerlab.ui.common.BubbleGroups
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.SettingPart
import com.subspace.stickerlab.ui.common.Tracks

/**
 * The Test split of the add-effect / add-motion menus: the settings of what is being tried
 * ([trying], the view model's "fx:" / "mo:" key) in the upper part of the screen, so it can be
 * tested on the preview before it is kept. Changes are live only (no undo step): ✓ keeps the
 * effect / motion with them as one step, ✕ drops it.
 */
@Composable
internal fun TriedSettings(
    ui: EditorUi, vm: EditorViewModel, trying: Pair<String, String>?, modifier: Modifier = Modifier,
    /** Beside the preview (one column) instead of under it (two columns); [onLayout] switches. */
    side: Boolean = false,
    /** In the add menu, right of its list. */
    inMenu: Boolean = false,
    /** The drag on its edge toward the preview (the left one beside it, else the top with the title): its size. */
    grip: Modifier = Modifier,
    onLayout: () -> Unit = {},
    /** Opens the color picker for one of its colors (live only, as the sliders: keeping it makes the undo step). */
    onColor: (com.subspace.stickerlab.ui.common.ColorRequest) -> Unit = {},
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f),
        shadowElevation = 6.dp,
    ) {
        val pill = MaterialTheme.colorScheme.outline
        // (a Surface makes its parts as large as itself: the grip in a box of its own)
        Box(Modifier.fillMaxSize()) {
        if (side) Box(grip.fillMaxHeight().width(18.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(4.dp, 36.dp).background(pill, RoundedCornerShape(2.dp))) }
        Column(Modifier.fillMaxSize().padding(start = if (side) 18.dp else 10.dp, end = 10.dp, top = if (side) 6.dp else 0.dp, bottom = 6.dp)) {
            val (elId, what) = trying ?: (null to "")
            val el = elId?.let { ui.doc.element(it) }
            val mod = if (el != null && what.startsWith("fx:")) el.mods.firstOrNull { it.id == what.removePrefix("fx:") } else null
            // one tried in an Effects node: it lives in the node
            val stackFx = if (el != null && what.startsWith("st:")) vm.triedStackFx() else null
            val motion = if (el != null && what.startsWith("mo:")) what.removePrefix("mo:") else null
            val title = when {
                mod != null -> mod.title
                stackFx != null -> stackFx.title + " · in the stack"
                motion != null -> motionTitle(motion)
                else -> "Test"
            }
            Column(if (side) Modifier else grip) {
            if (!side) Box(Modifier.fillMaxWidth().height(14.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(36.dp, 4.dp).background(pill, RoundedCornerShape(2.dp))) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Tune, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (!side && (mod != null || motion != null || stackFx != null)) Text("✓ keeps it with these settings", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                if (el != null && mod != null) VariantMenuButton(vm, mod) { v -> vm.applyVariant(el.id, mod.id, v) }
                TestPlaceButton(if (inMenu) 2 else if (side) 1 else 0, onLayout)
            }
            }
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) { androidx.compose.runtime.CompositionLocalProvider(LocalThumbs provides vm) {
                when {
                    el == null || what.isEmpty() -> Hint("Tap an effect or a motion in the menu to try it: its settings show here to test it out on the preview.")
                    mod != null -> {
                    TriedEffectSettings(
                        mod, if (side) 1 else 2, onColor,
                        now = { vm.ui.value.doc.element(el.id)?.mod(mod.id) },
                        // (from the picker: on it as it is then, only while it is there)
                        setColor = { key, c -> vm.update { d -> d.updateElement(el.id) { e -> e.updateMod(mod.id) { it.copy(colors = it.colors + (key to c)) } } } },
                    ) { nm -> vm.update { d -> d.updateElement(el.id) { e -> e.updateMod(mod.id) { nm } } } }
                    }
                    stackFx != null -> TriedEffectSettings(
                        stackFx, if (side) 1 else 2, onColor,
                        now = { vm.triedStackFx()?.takeIf { it.id == stackFx.id } },
                        setColor = { key, c -> vm.triedStackFx()?.takeIf { it.id == stackFx.id }?.let { vm.setTriedStackFx(it.copy(colors = it.colors + (key to c))) } },
                    ) { nm -> vm.setTriedStackFx(nm) }
                    motion != null -> {
                        val spec = MotionSpecs.spec(motion)
                        if (spec == null) Hint("This motion is set up in the Motion tab once it is kept.")
                        else FxSettings(spec, el, ui.doc, vm, onPlace = {}, onTiming = {}, trial = true, columns = if (side) 1 else 2)
                    }
                    what.startsWith("st:") -> Hint("Tap an effect in the menu to try it in the stack: its settings show here.")
                    else -> Hint("Tap an effect or a motion in the menu to try it.")
                }
            } }
        }
        }
    }
}

/** The sliders, choices and colors of tried effect [m], changed by [set] (live only). */
@Composable
private fun TriedEffectSettings(
    m: Effect, columns: Int, onColor: (com.subspace.stickerlab.ui.common.ColorRequest) -> Unit,
    /** The effect as it is when asked (the color picker stays open while its colors change); null = gone. */
    now: () -> Effect?,
    setColor: (key: String, argb: Int) -> Unit, set: (Effect) -> Unit,
) {
    val spec = m.spec
    val shown = spec.params.filter { p -> p.visible?.invoke { k -> m.p(k) } != false }
    if (com.subspace.stickerlab.ui.common.SliderLook.bubbles) { TriedBoxes(m, shown, onColor, now, setColor, set); return }
    if (shown.isEmpty() && spec.colors.none { !it.hidden }) Hint("This effect has no settings to change.")
    // no property paths: the effect is only on the element for a look until it is kept
    val items = shown.map<com.subspace.stickerlab.data.ParamSpec, @Composable () -> Unit> { p -> { ParamControl(p, m.p(p.key), { v -> set(m.copy(params = m.params + (p.key to v))) }, {}, null) } } +
        listOf<@Composable () -> Unit>({ CompactSlider("Opacity", m.opacity, 0f..1f, 1f, { v -> set(m.copy(opacity = v)) }, {}, icon = Icons.Filled.Opacity, track = Tracks.Overlay) })
    InColumns(columns, items)
    for (gradient in listOf(false, true)) {
        val rows = sharedRows(m, gradient, set, {}, { null }) { cs -> HueRow(cs.label, m.c(cs.key), { v -> setColor(cs.key, v) }, {}, onCustom = { onColor(triedColor(m, cs.key, now, onColor, setColor)) }) }
        InColumns(columns, rows.map { it.body })
    }
    if (com.subspace.stickerlab.data.Gradients.has(m.type)) { TriedGradient(m, now, onColor, setColor, set); return }
    // the colors' sliders need the width: one per row
    spec.colors.filter { !it.hidden && com.subspace.stickerlab.data.GroupFx.shows(m, it) }.forEach { cs ->
        HueRow(
            cs.label, m.c(cs.key), { v -> setColor(cs.key, v) }, {},
            onCustom = { onColor(triedColor(m, cs.key, now, onColor, setColor)) },
        )
    }
}

/** The settings of tried effect [m] as boxes ([com.subspace.stickerlab.ui.common.BubbleSlider]), in the same groups as on its card. */
@Composable
private fun TriedBoxes(
    m: Effect, shown: List<com.subspace.stickerlab.data.ParamSpec>, onColor: (com.subspace.stickerlab.ui.common.ColorRequest) -> Unit,
    now: () -> Effect?, setColor: (key: String, argb: Int) -> Unit, set: (Effect) -> Unit,
) {
    val spec = m.spec
    @Composable
    fun color(key: String, label: String) = HueRow(label, m.c(key), { v -> setColor(key, v) }, {}, onCustom = { onColor(triedColor(m, key, now, onColor, setColor)) })
    @Composable
    fun params(list: List<com.subspace.stickerlab.data.ParamSpec>) {
        val vm = LocalThumbs.current
        // (their own place each: an open menu stays while what it sets shows or hides others)
        for (p in bubbleOrder(list)) androidx.compose.runtime.key(p.key) {
            val change = { v: Float -> set(m.copy(params = m.params + (p.key to v))) }
            if (vm != null && ModePictures.pops(m.type, spec.group, p)) ModePop(p, m, vm, null, change) else ParamControl(p, m.p(p.key), change, {}, null)
        }
    }
    val by = shown.groupBy { fxSection(it.key, it.label) }
    val stops = com.subspace.stickerlab.data.Gradients.has(m.type)
    val colors = if (stops) emptyList() else spec.colors.filter { !it.hidden && com.subspace.stickerlab.data.GroupFx.shows(m, it) }
    fun shared(gradient: Boolean) = sharedRows(m, gradient, set, {}, { null }) { cs -> color(cs.key, cs.label) }
    val whereRows = shared(false); val whenAt = whereRows.indexOfFirst { it.key == com.subspace.stickerlab.data.SharedFx.BEAT }.let { if (it < 0) whereRows.size else it }
    val gradRows = shared(true)
    fun part(title: String, list: List<com.subspace.stickerlab.data.ParamSpec>, tint: androidx.compose.ui.graphics.Color? = null) =
        if (list.isEmpty()) null else SettingPart("tried/$title", title, tint = tint) { params(list) }
    fun rows(title: String, list: List<SharedRow>, tint: androidx.compose.ui.graphics.Color) = if (list.isEmpty()) null else SettingPart("tried/$title", title, tint = tint) { list.forEach { it.body() } }
    EffectBoxes(m) {
        BubbleGroups(listOfNotNull(
            by[FxSection.LOOK].orEmpty().let { list ->
                val numbers = list.filter { it.kind == ParamKind.FLOAT || it.kind == ParamKind.INT }
                SettingPart("tried/Look", "Look") {
                    params(numbers)
                    CompactSlider("Opacity", m.opacity, 0f..1f, 1f, { v -> set(m.copy(opacity = v)) }, {}, icon = Icons.Filled.Opacity, track = Tracks.Overlay)
                    params(list - numbers.toSet())
                }
            },
            if (!stops) null else SettingPart("tried/Stops", "Gradient", bars = true) { TriedGradient(m, now, onColor, setColor, set) },
            by[FxSection.COLOR].orEmpty().let { list -> if (list.isEmpty() && colors.isEmpty()) null else SettingPart("tried/Colors", "Colors", tint = GROUP_LOOKS) { params(list); colors.forEach { color(it.key, it.label) } } },
            if (gradRows.isEmpty()) null else SettingPart("tried/Gradient", "Gradient", tint = GROUP_LOOKS) { gradRows.forEach { it.body() } },
            part("Place", by[FxSection.PLACE].orEmpty(), GROUP_PLACE),
            part("Motion", by[FxSection.MOTION].orEmpty(), GROUP_MOTION),
            part("Variation", by[FxSection.VARIATION].orEmpty()),
            rows("Where", whereRows.take(whenAt), GROUP_PLACE), rows("When", whereRows.drop(whenAt), GROUP_MOTION),
        ))
    }
}

/** The Gradient Editor of tried effect [m]. */
@Composable
private fun TriedGradient(
    m: Effect, now: () -> Effect?, onColor: (com.subspace.stickerlab.ui.common.ColorRequest) -> Unit, setColor: (key: String, argb: Int) -> Unit, set: (Effect) -> Unit,
) = GradientStopsEditor(
    m.id, com.subspace.stickerlab.data.Gradients.stops(m), { st, _ -> set(com.subspace.stickerlab.data.Gradients.withStops(m, st)) }, {},
    colorPath = { com.subspace.stickerlab.data.Gradients.colorKey(m, it) }, title = { "${m.title}: stop ${it + 1}" }, onColor = { _, key, _ -> onColor(triedColor(m, key, now, onColor, setColor)) },
)

/** The picker's request for color [key] of tried effect [m]: with the effect's other colors to switch to, as for an added one. */
internal fun triedColor(
    m: Effect, key: String, now: () -> Effect?,
    onColor: (com.subspace.stickerlab.ui.common.ColorRequest) -> Unit, setColor: (key: String, argb: Int) -> Unit,
): com.subspace.stickerlab.ui.common.ColorRequest {
    val colors = m.spec.colors.filter { !it.hidden && com.subspace.stickerlab.data.GroupFx.shows(m, it) }
    val marks = com.subspace.stickerlab.data.Props.colorMarks(colors.map { it.label })
    return com.subspace.stickerlab.ui.common.ColorRequest(
        m.title + " › " + m.spec.color(key)?.label.orEmpty(), m.c(key), PATTERN_COLORS.map { it.toArgb() },
        siblings = {
            val cur = now()
            if (cur == null || colors.size < 2) emptyList() else colors.mapIndexed { i, c ->
                com.subspace.stickerlab.ui.common.ColorSibling(marks[i], c.label, cur.c(c.key), c.key == key) {
                    onColor(triedColor(now() ?: cur, c.key, now, onColor, setColor))
                }
            }
        },
    ) { c, _ -> setColor(key, c) }
}

/** [items] laid out in [columns] columns, row by row. */
@Composable
internal fun InColumns(columns: Int, items: List<@Composable () -> Unit>) {
    if (columns <= 1 || com.subspace.stickerlab.ui.common.LocalBubbles.current) { items.forEach { it() }; return }
    items.chunked(columns).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            row.forEach { item -> Box(Modifier.weight(1f)) { item() } }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** Where the add menus' test settings are ([place]: 0 under the preview, 1 beside it, 2 in the menu): a tap goes on to the next. */
@Composable
private fun TestPlaceButton(place: Int, onClick: () -> Unit) = androidx.compose.material3.IconButton(onClick = onClick, modifier = Modifier.size(32.dp)) {
    Icon(
        when (place) { 0 -> Icons.Filled.HorizontalSplit; 1 -> Icons.Filled.VerticalSplit; else -> com.subspace.stickerlab.ui.common.AppIcons.SideSettings },
        when (place) { 0 -> "Settings under the preview (tap: beside it)"; 1 -> "Settings beside the preview (tap: in the menu)"; else -> "Settings in the menu (tap: under the preview)" },
        Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Switches a split between side by side ([stacked] false) and one above the other. */
@Composable
internal fun SplitLayoutButton(stacked: Boolean, onClick: () -> Unit, tint: androidx.compose.ui.graphics.Color) {
    androidx.compose.material3.IconButton(onClick = onClick, modifier = Modifier.size(32.dp)) {
        Icon(
            if (stacked) Icons.Filled.HorizontalSplit else Icons.Filled.VerticalSplit,
            if (stacked) "Split: one above the other (tap: side by side)" else "Split: side by side (tap: one above the other)",
            Modifier.size(16.dp), tint = tint,
        )
    }
}
