package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PointF
import android.graphics.RectF
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.Effect

/** A small picture of what a texture node makes with its own values, for the add menu. Kept once drawn. */
object NodeSwatches {
    private const val SIZE = 160

    private val made = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()

    /** Whether [d] has a picture of its own: a texture that needs nothing coming in. */
    fun has(d: NodeDef) = d.cat == NodeCat.TEXTURE && d.ins.none { it.type == ST.IMAGE } && d.outs.isNotEmpty()

    fun cached(d: NodeDef): Bitmap? = made[d.id]

    /** [d]'s picture (slow the first time: off the main thread), or null. */
    fun of(d: NodeDef): Bitmap? {
        if (!has(d)) return null
        made[d.id]?.let { return it }
        val out = d.outs.firstOrNull { it.type == ST.COLOR } ?: d.outs.first()
        val m = Effect("swatch", EffectType.NODE_FX, graph = NodeGraph(listOf(GNode("n", d.id), GNode("o", NodeLib.OUTPUT)), listOf(GLink("n", out.key, "o", "color"))))
        return runCatching {
            val s = SIZE.toFloat()
            val src = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888).apply { eraseColor(-1) }
            val ctx = EffectContext(SIZE, SIZE, 0.2f, s, BitmapLayer(src), PointF(s / 2, s / 2), s / 2, RectF(0f, 0f, s, s))
            val b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            EffectRenderer(SIZE, SIZE).apply(listOf(m), ctx).draw(Canvas(b), 0f, 0f, null)
            b
        }.getOrNull()?.also { made[d.id] = it }
    }
}
