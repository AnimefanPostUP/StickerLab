package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.Directions
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec

/** The modes of effects that build the picture out of cells (LED panel, Screen, Halftone…): what each looks like. */
internal object ModePictures {
    private val KEYS = setOf("look", "kind", "shape", "dots", "pattern", "grains", "studs", "dither", "cells", "tiles", "style")
    /** How large the cells are: larger in the pictures, so that their shape can be seen. */
    private val SIZES = listOf("cell", "size", "block")

    /** [p] of effects of [type] is picked by pictures. */
    fun shows(type: EffectType, group: EffectGroup, p: ParamSpec): Boolean =
        p.kind == ParamKind.CHOICE && !p.menu && p.options.size >= 3 && p.key in KEYS &&
            (group == EffectGroup.FILTER || group == EffectGroup.STYLIZE || type == EffectType.PIXELATE) && Directions.signs(p).isEmpty()

    /** [m] in its own colors with mode [i] of [key], everything else as it comes: the pictures stay while the sliders move. */
    fun sample(m: Effect, key: String, i: Int): Effect = Effect.create(m.type).let { e ->
        val large = (SIZES + if (m.type == EffectType.PIXELATE) listOf("amount") else emptyList()).firstNotNullOfOrNull { k -> m.spec.param(k)?.takeIf { it.kind == ParamKind.FLOAT } }
        e.copy(
            params = e.params + (key to i.toFloat()) + if (large == null) emptyMap() else mapOf(large.key to maxOf(large.default, large.min + large.span * 0.6f)),
            colors = e.colors + m.colors,
        )
    }
}

/** A choice by [ModePictures]: four beside each other, the name under each. */
@Composable
internal fun ModeTiles(p: ParamSpec, m: Effect, vm: EditorViewModel, path: String, onChange: (Float) -> Unit, onCommit: () -> Unit) {
    val host = com.subspace.stickerlab.ui.common.LocalPropHost.current
    val scheme = MaterialTheme.colorScheme
    val at = Math.round(m.p(p.key))
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(p.label, Modifier.padding(start = 4.dp).then(if (host != null) Modifier.clip(RoundedCornerShape(6.dp)).clickable { host.open(path) } else Modifier), fontSize = 12.sp)
        p.options.indices.chunked(COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in row) {
                    val on = i == at
                    val pic by produceState<ImageBitmap?>(null, m.type, p.key, i, m.colors) { value = vm.modeThumb(ModePictures.sample(m, p.key, i)) }
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(7.dp)).background(if (on) scheme.primary else scheme.surfaceContainerHighest)
                            .clickable { if (!on) { onChange(i.toFloat()); onCommit() } }.semantics { selected = on }.padding(3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1.25f).clip(RoundedCornerShape(5.dp)).background(BEHIND)) {
                            pic?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        }
                        Text(
                            p.options[i], Modifier.padding(top = 2.dp), fontSize = 10.sp, lineHeight = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) scheme.onPrimary else scheme.onSurface,
                        )
                    }
                }
                repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        PickRow(p, m.p(p.key), onChange, onCommit)
    }
}

private const val COLUMNS = 4
