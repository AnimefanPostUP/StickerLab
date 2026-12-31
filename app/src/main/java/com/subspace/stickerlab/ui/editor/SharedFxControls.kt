package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.CutShapes
import com.subspace.stickerlab.anim.Moments
import com.subspace.stickerlab.data.Grabs
import com.subspace.stickerlab.data.Masks
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.ColorSpec
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.SharedFx
import com.subspace.stickerlab.data.Effect

/** One row of a shared setting ([SharedFx]): a control, or ([wide]) a picker that needs the whole width. */
/** How many bubbles' room [rows] need: the picker, the values and the colors beside each other; 0 with one over the whole width. */
internal fun rowUnits(rows: List<SharedRow>): Float =
    if (rows.any { it.wide && it.key != SharedFx.WHERE && it.key != SharedFx.BEAT }) 0f
    else rows.sumOf { r -> (when { r.wide -> PICK_UNITS; SharedFx.color(r.key) != null -> 1.75f; else -> 1f }).toDouble() }.toFloat()

internal class SharedRow(val key: String, val wide: Boolean = false, val body: @Composable () -> Unit)

/** The shared settings [m] shows, as rows: [gradient] = those of its gradient, else where and when it applies. */
internal fun sharedRows(
    m: Effect, gradient: Boolean,
    set: (Effect) -> Unit, commit: () -> Unit,
    path: (key: String) -> String?, color: @Composable (ColorSpec) -> Unit,
): List<SharedRow> {
    fun mine(k: String) = k.startsWith("@g") == gradient
    val out = ArrayList<SharedRow>()
    val params: List<ParamSpec> = SharedFx.params(m).filter { mine(it.key) }
    val pick = { nm: Effect -> set(nm); commit() }
    // (switched beside the names of the two pickers)
    val once = !gradient && m.i(SharedFx.BEAT) == 1 && com.subspace.stickerlab.ui.common.SliderLook.bubbles
    for (p in params.filterNot { it.isStep() || it.key == "@flip" || it.key == "@pick" || once && it.key == "@length" }) {
        // (when it starts and how long it is on: two handles of one slider)
        if (once && p.key == "@from") { out += SharedRow("@window", true) { OnceWindow(m, path, set, commit) }; continue }
        if (p.key == "@turn") out += SharedRow("@arrows", true) { SideArrows(m, pick) }
        if (p.key == SharedFx.WHERE) out += SharedRow(p.key, true) { WhereRow(p, m, path(p.key), pick) }
        else if (p.key == SharedFx.BEAT) out += SharedRow(p.key, true) { WhenRow(p, m, path(p.key), pick) }
        else
        out += SharedRow(p.key) { ParamControl(p, m.p(p.key), { v -> set(m.copy(params = m.params + (p.key to v))) }, commit, path(p.key)) }
        // what a choice needs right after it
        if (p.key == SharedFx.WHERE || p.key == SharedFx.GRAD) SharedFx.colors(m).filter { it.key.startsWith("@g") == gradient }.forEach { cs -> out += SharedRow(cs.key) { color(cs) } }
    }
    val steps = params.filter { it.isStep() }
    if (steps.isNotEmpty()) out += SharedRow("@steps", true) { StepsRow(steps, m) { nm -> set(nm); commit() } }
    return out
}

private fun ParamSpec.isStep() = key.length == 3 && key[1] == 's' && key[2].isDigit()

/** Which other element [m] uses, and for what ([ExtraSpecs.link]). */
@Composable
internal fun LinkedElementRow(label: String, m: Effect, elId: String, doc: AnimDoc, set: (Effect) -> Unit) =
    Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.sp, modifier = Modifier.padding(end = 8.dp))
        Box(Modifier.weight(1f)) { LinkedElementPick(m, elId, doc, set) }
    }

/** The pick of that element alone, for beside its mode ([ModeRow]). */
@Composable
internal fun LinkedElementPick(m: Effect, elId: String, doc: AnimDoc, set: (Effect) -> Unit) {
    var open by remember(m.id) { mutableStateOf(false) }
    // front to back, as in Layers
    val all = run {
        // whose picture is bent or watched: Panels too; the others need a shape or a movement
        val whole = Grabs.bendsChosen(m) || Moments.watches(m)
        remember(doc, elId, whole) { (if (whole) Masks.choices(doc, elId) else CutShapes.choices(doc, elId)).asReversed() }
    }
    val now = all.firstOrNull { it.id == m.cutElement }
    fun name(e: Element) = e.name.ifBlank { e.kind.label }
    Box {
        PickBox(now?.let(::name) ?: if (m.cutElement != null) "Missing: pick another" else "No other element", now == null && m.cutElement != null) { open = true }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem(text = { Text("No other element", fontSize = 13.sp) }, onClick = { set(m.copy(cutElement = null)); open = false })
            if (all.isEmpty()) Text("There is no other layer yet", fontSize = 12.sp, modifier = Modifier.padding(12.dp))
            all.forEach { e -> DropdownMenuItem(text = { Text(name(e) + if (e.id == m.cutElement) " ✓" else "", fontSize = 13.sp) }, onClick = { set(m.copy(cutElement = e.id)); open = false }) }
        }
    }
}

/** The steps of the loop, lit where the effect is on. */
@Composable
private fun StepsRow(steps: List<ParamSpec>, m: Effect, set: (Effect) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        steps.forEachIndexed { i, p ->
            val on = m.p(p.key) > 0.5f
            val scheme = MaterialTheme.colorScheme
            Box(
                Modifier.weight(1f).height(30.dp).clip(RoundedCornerShape(6.dp))
                    .background(if (on) scheme.primary else scheme.surfaceVariant)
                    .border(1.dp, scheme.outlineVariant, RoundedCornerShape(6.dp))
                    .clickable { set(m.copy(params = m.params + (p.key to if (on) 0f else 1f))) }
                    .semantics { contentDescription = p.label + if (on) ", on" else ", off" },
                contentAlignment = Alignment.Center,
            ) { Text("${i + 1}", fontSize = 11.sp, color = if (on) scheme.onPrimary else scheme.onSurfaceVariant) }
        }
    }
}
