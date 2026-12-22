package com.subspace.stickerlab.ui.editor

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
import androidx.compose.material.icons.filled.Opacity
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.MotionSpecs
import com.subspace.stickerlab.data.VisualMod
import com.subspace.stickerlab.ui.common.ColorRow
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.Tracks

/**
 * The Test split of the add-effect / add-motion menus: the settings of what is being tried
 * ([trying], the view model's "fx:" / "mo:" key) in the upper part of the screen, so it can be
 * tested on the preview before it is kept. Changes are live only (no undo step): ✓ keeps the
 * effect / motion with them as one step, ✕ drops it.
 */
@Composable
internal fun TriedSettings(ui: EditorUi, vm: EditorViewModel, trying: Pair<String, String>?, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f),
        shadowElevation = 6.dp,
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp)) {
            val (elId, what) = trying ?: (null to "")
            val el = elId?.let { ui.doc.element(it) }
            val mod = if (el != null && what.startsWith("fx:")) el.mods.firstOrNull { it.id == what.removePrefix("fx:") } else null
            val motion = if (el != null && what.startsWith("mo:")) what.removePrefix("mo:") else null
            val title = when {
                mod != null -> mod.title
                motion != null -> motionTitle(motion)
                else -> "Test"
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Tune, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (mod != null || motion != null) Text("✓ keeps it with these settings", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                when {
                    el == null || what.isEmpty() -> Hint("Tap an effect or a motion below to try it: its settings show here to test it out on the preview.")
                    mod != null -> TriedEffectSettings(mod, el.id, vm)
                    motion != null -> {
                        val spec = MotionSpecs.spec(motion)
                        if (spec == null) Hint("This motion is set up in the Motion tab once it is kept.")
                        else FxSettings(spec, el, ui.doc, vm, onPlace = {}, onTiming = {}, trial = true)
                    }
                    what.startsWith("st:") -> Hint("An effect tried in an Effect stack is set on its node.")
                    else -> Hint("Tap an effect or a motion below to try it.")
                }
            }
        }
    }
}

/** The sliders, choices and colors of tried effect [m] on element [elId]: live changes only. */
@Composable
private fun TriedEffectSettings(m: VisualMod, elId: String, vm: EditorViewModel) {
    val spec = m.spec
    val set: (VisualMod) -> Unit = { nm -> vm.update { d -> d.updateElement(elId) { e -> e.updateMod(m.id) { nm } } } }
    val shown = spec.params.filter { p -> p.visible?.invoke { k -> m.p(k) } != false }
    if (shown.isEmpty() && spec.colors.none { !it.hidden }) Hint("This effect has no settings to change.")
    // no property paths: the effect is only on the element for a look until it is kept
    shown.forEach { p -> ParamControl(p, m.p(p.key), { v -> set(m.copy(params = m.params + (p.key to v))) }, {}, null) }
    spec.colors.filter { !it.hidden }.forEach { cs ->
        ColorRow(cs.label, m.c(cs.key), PATTERN_COLORS, onPick = { v -> set(m.copy(colors = m.colors + (cs.key to v))) }, onCustom = {})
    }
    CompactSlider("Opacity", m.opacity, 0f..1f, 1f, { v -> set(m.copy(opacity = v)) }, {}, icon = Icons.Filled.Opacity, track = Tracks.Overlay)
}
