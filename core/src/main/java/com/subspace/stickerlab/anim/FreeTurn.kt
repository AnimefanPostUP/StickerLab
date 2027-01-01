package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.RectF
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TimeCurve
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/** Those that replace the picture but go on past the element's box, or light the frame around it. */
private val BEYOND = setOf(
    EffectType.COMET_TAIL, EffectType.PARADE, EffectType.CONGA_LINE, EffectType.FLOATING_COPIES, EffectType.TUMBLE_COPIES, EffectType.RUBBER_SNAP_IN, EffectType.WHIP_CUT_LEFT,
    EffectType.FRIDGE_LIGHT, EffectType.AQUARIUM_GLOW, EffectType.COPIER_SCAN, EffectType.WELDING,
)

/**
 * [m] drawn turned by [deg] ([com.subspace.stickerlab.data.FreeDirection]): the picture is turned back, the effect drawn on
 * it, and the result turned forth. What fills the frame is drawn that much smaller first that its corners still cover the
 * frame turned, with the size of its parts as it was. [flip]: mirrored too.
 */
internal fun Effects.drawFree(m: Effect, deg: Float, ctx: EffectContext, c: Canvas, flip: Boolean = false): Effects.Out {
    if (abs(deg) < 0.05f && !flip) return drawEffect(m, ctx, c)
    val fx = if (flip) -1f else 1f
    val a = Math.toRadians(deg.toDouble()); val ca = abs(cos(a)).toFloat(); val sa = abs(sin(a)).toFloat()
    val wide = m.blend != ModBlend.REPLACE || m.spec.blend != ModBlend.REPLACE || m.type in BEYOND
    val go = Matrix()
    val by: Float
    // (all a camera sees at once, not tile by tile)
    var area = ctx.frame
    if (wide) {
        val f = RectF(ctx.frame); ctx.view?.let(f::union)
        val fw = max(1f, f.width()); val fh = max(1f, f.height())
        by = 1f / max((ca * fw + sa * fh) / fw, (sa * fw + ca * fh) / fh)
        go.postTranslate(-f.centerX(), -f.centerY()); go.postRotate(-deg); go.postScale(by * fx, by); go.postTranslate(f.centerX(), f.centerY())
        area = f
        if (abs(deg) < 0.05f) go.setScale(-1f, 1f, f.centerX(), f.centerY())
    } else if (abs(deg) < 0.05f) {
        // only mirrored: where it is
        by = 1f
        go.setScale(-1f, 1f, ctx.bounds.centerX(), ctx.bounds.centerY())
        area = RectF(area).also(go::mapRect)
    } else {
        // the element's box in the middle of the layer, whole
        val b = ctx.bounds; val room = 0.12f * ctx.unit
        by = 1f / max(1f, max((ca * b.width() + sa * b.height() + room) / w, (sa * b.width() + ca * b.height() + room) / h))
        go.postTranslate(-b.centerX(), -b.centerY()); go.postRotate(-deg); go.postScale(by * fx, by); go.postTranslate(w / 2f, h / 2f)
    }
    val back = Matrix(); if (!go.invert(back)) return drawEffect(m, ctx, c)
    val turned = made { ctx.layer.draw(it, go, paintOf()) }
    val box = RectF(ctx.bounds).also(go::mapRect)
    // things drawn as large as the element keep their size at a slant (the box around a turned box is larger)
    if (wide) {
        val hw = ctx.bounds.width() / 2f; val hh = ctx.bounds.height() / 2f
        val x = hypot(ca * hw, sa * hh) * by; val y = hypot(sa * hw, ca * hh) * by
        box.set(box.centerX() - x, box.centerY() - y, box.centerX() + x, box.centerY() + y)
    }
    // (its time is already its own, its strength and blend come after)
    val plain = m.copy(on = true, opacity = 1f, blend = ModBlend.REPLACE, offset = 0f, timing = TimeCurve(), params = m.params.filterKeys { !it.startsWith("@") })
    val drawn = applyNested(listOf(plain), ctx.moved(go, by, turned, box, area)) ?: return drawEffect(m, ctx, c)
    if (drewNothing || drawn === turned && this is GpuEffects) return Effects.Out.NONE
    drawn.draw(c, back, paintOf())
    drewFar()
    return Effects.Out.DRAWN_NO_CLIP
}
