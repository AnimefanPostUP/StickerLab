package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.ui.common.slim
import com.subspace.stickerlab.anim.Moments
import com.subspace.stickerlab.anim.Movers
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Grabs
import com.subspace.stickerlab.data.ParamSpec

/** What is picked, as a box that opens a menu; red while something is [missing]. */
@Composable
internal fun PickBox(text: String, missing: Boolean = false, says: String? = null, modifier: Modifier = Modifier, onClick: () -> Unit) = Row(
    modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
        .clickable(onClickLabel = says, onClick = onClick).padding(start = 10.dp, end = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(text, Modifier.weight(1f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (missing) Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurface)
    Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp))
}

/**
 * A choice that says what kind of thing is used, as a list to open, and to its [right] which one of them (null = nothing to pick:
 * the list takes the whole width). Its name on top opens the property panel of [path].
 */
@Composable
internal fun ModeRow(spec: ParamSpec, value: Float, path: String?, onPick: (Float) -> Unit, right: (@Composable () -> Unit)?) {
    val host = com.subspace.stickerlab.ui.common.LocalPropHost.current
    var open by remember { mutableStateOf(false) }
    val at = Math.round(value)
    Column(Modifier.slim(if (right == null) 120 else 230, 56).fillMaxWidth().padding(vertical = 3.dp)) {
        Text(
            spec.label, fontSize = 12.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                .then(if (host != null && path != null) Modifier.clip(RoundedCornerShape(6.dp)).clickable { host.open(path) } else Modifier),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                PickBox(spec.options.getOrElse(at) { "" }, says = spec.label) { open = true }
                DropdownMenu(open, { open = false }) {
                    spec.options.forEachIndexed { i, o ->
                        DropdownMenuItem(text = { Text(o + if (i == at) " ✓" else "", fontSize = 13.sp) }, onClick = { open = false; onPick(i.toFloat()) })
                    }
                }
            }
            if (right != null) Box(Modifier.weight(1f)) { right() }
        }
    }
}

/** The settings of effects that say whose picture or movement they use; one of the options is an element picked beside it ([Effect.cutElement]). */
internal object LinkModes {
    /** [key] of [m] is such a setting. */
    fun has(m: Effect, key: String): Boolean = when (key) {
        Movers.REACT -> m.spec.param(key)?.options?.size == Movers.CHOSEN + 1
        Moments.OF -> Moments.watches(m)
        Grabs.BENT -> Grabs.bends(m)
        "path" -> m.type == EffectType.LIGHTNING
        else -> false
    }

    /** It is at the option that needs an element. */
    fun picks(m: Effect, key: String): Boolean = has(m, key) && m.i(key) == when (key) {
        Movers.REACT -> Movers.CHOSEN
        Moments.OF -> Moments.CHOSEN
        Grabs.BENT -> 1
        else -> 5
    }
}
