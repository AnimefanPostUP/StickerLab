package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.TrailTextures
import com.subspace.stickerlab.data.ModSpecs
import com.subspace.stickerlab.data.ParamPick
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.VisualMod

/**
 * A Background's "Cut to a shape": a switch between particle shapes and trails, what it is cut to
 * now (✕ = not cut) and the button that opens that library. Older cuts (a circle, an element…)
 * are named and stay until changed.
 */
@Composable
internal fun CutShapeRow(m: VisualMod, set: (VisualMod) -> Unit, commit: () -> Unit) {
    val kind = m.i("cutout")
    var wantsTrail by remember(m.id) { mutableStateOf(kind == ModSpecs.CUT_TRAIL) }
    val trail = if (kind == ModSpecs.CUT_PARTICLE) false else if (kind == ModSpecs.CUT_TRAIL) true else wantsTrail
    val mine = if (trail) ModSpecs.CUT_TRAIL else ModSpecs.CUT_PARTICLE
    val key = if (trail) "cutTrail" else "cutShape"
    val now by rememberUpdatedState(m)
    // what ✕ in the browser goes back to
    val was = remember { arrayOf(m) }
    fun cut(to: VisualMod, cutout: Int, id: Int? = null) =
        to.copy(params = to.params + ("cutout" to cutout.toFloat()) + if (id == null) emptyMap() else mapOf(key to id.toFloat()))
    val name = when {
        kind == mine -> (if (trail) TrailTextures.names else ParticleSpecs.SHAPES).getOrElse(m.i(key)) { "?" }
        kind == 0 || kind == ModSpecs.CUT_PARTICLE || kind == ModSpecs.CUT_TRAIL -> "Not cut"
        else -> m.spec.param("cutout")?.options?.getOrNull(kind) ?: "?"
    }
    PickRow(
        if (trail) "Cut to a trail shape" else "Cut to a particle shape", if (trail) ParamPick.TRAIL else ParamPick.SHAPE, if (kind == mine) m.i(key) else null,
        onOpen = { was[0] = now },
        onSet = { id -> set(if (id == null) was[0].let { now.copy(params = now.params + ("cutout" to it.p("cutout")) + (key to it.p(key))) } else cut(now, mine, id)) },
        onCommit = commit,
    ) { open ->
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Cut", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, end = 6.dp))
            Switch(
                trail, {
                    wantsTrail = it
                    if (kind == ModSpecs.CUT_PARTICLE || kind == ModSpecs.CUT_TRAIL) { set(cut(m, if (it) ModSpecs.CUT_TRAIL else ModSpecs.CUT_PARTICLE)); commit() }
                },
                Modifier.scale(0.75f).semantics { contentDescription = "Particle shapes or trails" },
            )
            Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                Text(if (trail) "Trail" else "Particle", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(name, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (kind != 0) Text(
                "✕", fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { set(cut(m, 0)); commit() }.padding(horizontal = 10.dp, vertical = 6.dp)
                    .semantics { contentDescription = "Do not cut" },
            )
            FilledTonalButton(open) { Text("Browse", fontSize = 13.sp) }
        }
    }
}
