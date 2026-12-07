package com.subspace.stickerlab.anim

import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.ceil
import kotlin.math.min

/**
 * The Background effect: one of [BgStyles]' variations ("style") over the frame (behind the
 * element by default), on the element's shape or in the keyed-out area ("area"). Computed at up
 * to [BgStyles.MAX_RES] pixels and scaled to the frame.
 */
internal fun Effects.backgroundFx(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val st = BgStyles.get(m.i("style"))
    val fr = ctx.frame
    val unit = min(fr.width(), fr.height()).coerceAtLeast(1f)
    val res = min(unit, BgStyles.MAX_RES.toFloat())
    val k = res / unit
    // the whole layer, also the room around the frame (a Background's layer has some, so effects
    // that move or warp it do not pull its edges into view); sized by the frame
    val all = RectF(0f, 0f, w.toFloat(), h.toFloat())
    val rw = ceil(all.width() * k).toInt().coerceAtLeast(1)
    val rh = ceil(all.height() * k).toInt().coerceAtLeast(1)
    val ctr = anchorOr(ctx, m, PointF(fr.centerX(), fr.centerY()))
    // ported to the GPU: computed there for every pixel at full size, no picture made on the CPU
    val gpu = if (this is GpuEffects) GpuBgStyles.shader(
        m.i("style").coerceIn(0, BgStyles.size - 1), ctr.x, ctr.y, unit, ctx.t, m.i("speed"),
        m.p("scale"), m.p("angle"), m.p("detail"), m.p("soft"), m.i("seed"), m.c("c1"), m.c("c2"), m.c("c3"),
    ) else null
    // exact distortions: the pattern itself is the result, computed wherever later effects look
    if (gpu != null && m.i("area") == 0 && (this as GpuEffects).startChain(ctx.layer, gpu, c)) return Effects.Out.DRAWN_NO_CLIP
    if (gpu != null) {
        paint.reset(); paint.isAntiAlias = true; paint.shader = gpu
        c.drawRect(all, paint)
        paint.shader = null
    } else {
        val bmp = BgStyles.render(
            st, rw, rh, ctr.x * k, ctr.y * k, res, ctx.t, m.i("speed"),
            m.p("scale"), m.p("angle"), m.p("detail"), m.p("soft"), m.i("seed"), m.c("c1"), m.c("c2"), m.c("c3"),
        )
        paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
        c.drawBitmap(bmp, null, all, paint)
    }
    return when (m.i("area")) {
        1 -> Effects.Out.DRAWN
        2 -> {
            val km = ctx.keyMask ?: return Effects.Out.NONE
            val sh = BitmapShader(km, Shader.TileMode.DECAL, Shader.TileMode.DECAL)
            sh.setLocalMatrix(ctx.keyMatrix ?: Matrix())
            p2.reset(); p2.isFilterBitmap = true; p2.shader = sh; p2.blendMode = BlendMode.DST_IN
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p2)
            p2.shader = null
            Effects.Out.DRAWN_NO_CLIP
        }
        else -> Effects.Out.DRAWN_NO_CLIP
    }
}
