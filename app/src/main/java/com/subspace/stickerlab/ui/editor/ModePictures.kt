package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import androidx.compose.foundation.combinedClickable
import com.subspace.stickerlab.ui.common.propTap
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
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
import com.subspace.stickerlab.ui.common.side

/** The modes of effects that build the picture out of cells (LED panel, Screen, Halftone…): what each looks like. */
internal object ModePictures {
    private val KEYS = setOf("look", "kind", "shape", "dots", "pattern", "grains", "studs", "dither", "cells", "tiles", "style")
    /** How large the cells are: larger in the pictures, so that their shape can be seen. */
    private val SIZES = listOf("cell", "size", "block")

    /** [p] of effects of [type] is picked by pictures. */
    fun shows(type: EffectType, group: EffectGroup, p: ParamSpec): Boolean =
        p.kind == ParamKind.CHOICE && !p.menu && p.options.size >= 3 && p.key in KEYS &&
            (group == EffectGroup.FILTER || group == EffectGroup.STYLIZE || type == EffectType.PIXELATE) && Directions.signs(p).isEmpty()

    private val POP_KEYS = KEYS + setOf("frame", "hold", "form", "bars", "design", "skin", "face", "type", "mesh")
    private val POP_GROUPS = setOf(EffectGroup.MEME, EffectGroup.OVERLAY, EffectGroup.MATERIAL, EffectGroup.LIGHT, EffectGroup.BACKGROUND, EffectGroup.COLOR)

    /** [p] is what kind of frame, material, sign… the effect puts there, and has no icons: picked in a menu of pictures ([ModePop]). */
    fun pops(type: EffectType, group: EffectGroup, p: ParamSpec): Boolean =
        p.kind == ParamKind.CHOICE && p.options.size >= 3 && p.pick == null && (p.key in POP_KEYS || com.subspace.stickerlab.data.BorderSets.isBorder(type)) && group in POP_GROUPS && !type.isText &&
            !shows(type, group, p) && Directions.signs(p).isEmpty() && ChoiceIcons.of(p) == null

    /** [m] with option [i] of [key] and its other choices as they are, the numbers as they come ([ModePop]). */
    fun whole(m: Effect, key: String, i: Int): Effect = Effect.create(m.type).let { e ->
        e.copy(params = e.params + m.spec.params.filter { it.kind == ParamKind.CHOICE }.associate { it.key to m.p(it.key) } + (key to i.toFloat()), colors = e.colors + m.colors, text = m.text)
    }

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
        Text(p.label, Modifier.padding(start = 4.dp).clip(RoundedCornerShape(6.dp)).propTap(path), fontSize = 12.sp)
        p.options.indices.chunked(COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in row) {
                    val on = i == at
                    val pic by produceState<ImageBitmap?>(null, m.type, p.key, i, m.colors) { value = vm.modeThumb(ModePictures.sample(m, p.key, i)) }
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(7.dp)).background(if (on) scheme.primary else scheme.surfaceContainerHighest).toggleMark(on)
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

/** Draws the effects of pictures in menus ([EditorViewModel.modeThumb]); null = there are none here. */
internal val LocalThumbs = androidx.compose.runtime.staticCompositionLocalOf<EditorViewModel?> { null }

/** What an effect puts there ([ModePictures.pops]) as a tile among the boxes: what is picked, as it looks; a tap opens all of them as pictures, which stay open while trying. */
@Composable
internal fun ModePop(p: ParamSpec, m: Effect, vm: EditorViewModel, path: String?, onPick: (Float) -> Unit) {
    val host = com.subspace.stickerlab.ui.common.LocalPropHost.current
    val c = MaterialTheme.colorScheme
    val at = Math.round(m.p(p.key)); val kind = com.subspace.stickerlab.ui.common.kindOf(p.label).color
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val others = m.spec.params.filter { it.kind == ParamKind.CHOICE && it.key != p.key }.map { m.i(it.key) }
    val shown = p.options.indices.filter { it < p.offered || it == at }
    val pics = androidx.compose.runtime.remember(m.type, p.key, others, m.colors) { androidx.compose.runtime.mutableStateMapOf<Int, ImageBitmap>() }
    androidx.compose.runtime.LaunchedEffect(pics, at, open) {
        for (i in listOf(at) + if (open) shown else emptyList()) if (i !in pics) vm.modeThumb(ModePictures.whole(m, p.key, i), whole = true)?.let { pics[i] = it }
    }
    Column(Modifier.side(84), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(com.subspace.stickerlab.ui.common.boxGround(kind)).combinedClickable(onClickLabel = "Choose ${p.label}", onLongClickLabel = "Property panel", onLongClick = { if (path != null) host?.open(path) }) { open = true }
                .semantics(mergeDescendants = true) { contentDescription = "${p.label}: ${p.options.getOrElse(at) { "" }}" },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(0.95f).background(BEHIND)) { pics[at]?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) } }
            val name = p.options.getOrElse(at) { "" }
            Text("$name ▾", Modifier.padding(horizontal = 1.dp, vertical = 2.dp), fontSize = com.subspace.stickerlab.ui.common.wordSize(name), lineHeight = 10.sp, letterSpacing = 0.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium, color = c.onSurface)
        }
        Text(
            p.label, Modifier.clip(RoundedCornerShape(5.dp)).propTap(path).padding(top = 1.dp, bottom = 1.dp),
            fontSize = com.subspace.stickerlab.ui.common.wordSize(p.label), lineHeight = 10.sp, letterSpacing = 0.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, color = c.onSurfaceVariant,
        )
        com.subspace.stickerlab.ui.common.PictureMenu(
            open, { open = false }, shown.map { p.options[it] }, shown.indexOf(at).coerceAtLeast(0), "${p.label}: ${p.options.getOrElse(at) { "" }}", columns = 3, closeButton = true, high = 92.dp,
            draw = { n -> pics[shown[n]]?.let { b ->
                val k = minOf(size.width / b.width, size.height / b.height); val w = (b.width * k).toInt(); val h = (b.height * k).toInt()
                drawImage(b, dstOffset = androidx.compose.ui.unit.IntOffset(((size.width - w) / 2).toInt(), ((size.height - h) / 2).toInt()), dstSize = androidx.compose.ui.unit.IntSize(w, h))
            } },
        ) { n -> onPick(shown[n].toFloat()) }
    }
}

private const val COLUMNS = 4
