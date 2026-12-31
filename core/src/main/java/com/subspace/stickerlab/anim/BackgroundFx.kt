package com.subspace.stickerlab.anim

import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.EffectSpecs
import com.subspace.stickerlab.data.ParamPick
import com.subspace.stickerlab.data.ShapePicks
import com.subspace.stickerlab.data.Effect
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The Background effect: one of [BgStyles]' variations ("style") over the frame (behind the
 * element by default), on the element's shape or in the keyed-out area ("area"). Computed at up
 * to [BgStyles.MAX_RES] pixels and scaled to the frame.
 */
fun Effects.backgroundFx(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val st = BgStyles.get(m.i("style"))
    // its dots as a particle shape, its lines as a trail texture (only where the style has them)
    val style = m.i("style")
    val shape = if (BgPicks.hasDots(style)) ParamPick.of(m.p("dotShape")) else null
    val trail = if (BgPicks.hasLines(style)) ParamPick.of(m.p("lineLook")) else null
    val wide = m.p("lineWide")
    val sparks = if (BgPicks.hasSparkles(style)) floatArrayOf(m.p("sparkAmount"), m.p("sparkShape")) else null
    val grid = BgStyles.Grid(
        m.p(ShapePicks.GRID_X).coerceAtLeast(0.05f), m.p(ShapePicks.GRID_Y).coerceAtLeast(0.05f),
        if (BgPicks.hasDots(style)) m.p(ShapePicks.SHAPE_SIZE).coerceAtLeast(0.05f) else 1f, m.p("shapeFit") > 0.5f,
    )
    // see-through where color 1 would be: color 2 fading out, so its edges get no other color
    val c1 = if (m.i("clear") == 1) m.c("c2") and 0xFFFFFF else m.c("c1")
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
        m.p("scale"), m.p("angle"), m.p("detail"), m.p("soft"), m.i("seed"), c1, m.c("c2"), m.c("c3"), shape, trail, wide, sparks, grid,
    ) else null
    val cutout = m.i("cutout")
    // exact distortions: the pattern itself is the result, computed wherever later effects look
    if (gpu != null && cutout == 0 && m.i("area") == 0 && (this as GpuEffects).startChain(ctx.layer, gpu, c)) return Effects.Out.DRAWN_NO_CLIP
    if (gpu != null) {
        paint.reset(); paint.isAntiAlias = true; paint.shader = gpu
        c.drawRect(all, paint)
        paint.shader = null
    } else {
        val bmp = BgStyles.render(
            st, rw, rh, ctr.x * k, ctr.y * k, res, ctx.t, m.i("speed"),
            m.p("scale"), m.p("angle"), m.p("detail"), m.p("soft"), m.i("seed"), c1, m.c("c2"), m.c("c3"), shape, trail, wide, sparks, grid,
        )
        paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
        c.drawBitmap(bmp, null, all, paint)
    }
    if (cutout != 0) {
        // everything outside the shape (around the center, sized by the frame) goes
        val r = unit * 0.5f * m.p("cutSize")
        if (cutout == EffectSpecs.CUT_TRAIL) {
            // the trail as a band across the middle, twice as wide as the size says is left of it
            p2.reset(); p2.isAntiAlias = true; p2.isFilterBitmap = true; p2.blendMode = BlendMode.DST_IN
            val before = c.saveLayer(null, p2)
            p2.blendMode = null
            c.translate(ctr.x, ctr.y); c.rotate(m.p("cutTurn"))
            c.drawBitmap(TrailTextures.bitmap(m.i("cutTrail")), null, RectF(-r, -r / 4f, r, r / 4f), p2)
            c.restoreToCount(before)
        } else if (cutout == EffectSpecs.CUT_PARTICLE || cutout == EffectSpecs.CUT_ELEMENT) {
            val other = ctx.drawOther
            val id = m.cutElement
            // (no element picked, or it is gone: not cut)
            if (cutout == EffectSpecs.CUT_PARTICLE || (other != null && id != null)) {
                p2.reset(); p2.blendMode = BlendMode.DST_IN
                val before = c.saveLayer(null, p2)
                p2.blendMode = null
                var there = true
                if (cutout == EffectSpecs.CUT_ELEMENT) there = other!!(id!!, c)
                else {
                    c.translate(ctr.x, ctr.y); c.rotate(m.p("cutTurn"))
                    cutDrawer.get()!!.body(c, m.i("cutShape"), r)
                }
                if (!there) c.drawColor(-1)
                c.restoreToCount(before)
            }
        } else {
            val path = cutoutPath(cutout, ctr.x, ctr.y, r)
            val turn = m.p("cutTurn")
            if (turn != 0f) path.transform(Matrix().apply { setRotate(turn, ctr.x, ctr.y) })
            path.fillType = Path.FillType.INVERSE_WINDING
            p2.reset(); p2.isAntiAlias = true; p2.blendMode = BlendMode.CLEAR
            c.drawPath(path, p2)
            p2.blendMode = null
        }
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

/** Draws the particle shapes a Background is cut to. */
private val cutDrawer = ThreadLocal.withInitial { ParticleDrawer(1f) }

/** The Background's cut-out shapes, [r] from the middle: 1 circle, 2 rounded square, 3 star, 4 heart, 5 hexagon. */
private fun cutoutPath(shape: Int, x: Float, y: Float, r: Float) = Path().apply {
    fun polygon(points: Int, turn: Float, radius: (Int) -> Float) {
        for (k in 0 until points) {
            val a = turn + TAU * k / points
            val px = x + radius(k) * cos(a); val py = y + radius(k) * sin(a)
            if (k == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }
    when (shape) {
        2 -> addRoundRect(x - r, y - r, x + r, y + r, r * 0.3f, r * 0.3f, Path.Direction.CW)
        3 -> polygon(10, -PIF / 2f) { if (it % 2 == 0) r else r * 0.55f }
        4 -> {
            moveTo(x, y + r * 0.95f)
            cubicTo(x - r * 1.55f, y - r * 0.05f, x - r * 0.65f, y - r * 1.15f, x, y - r * 0.4f)
            cubicTo(x + r * 0.65f, y - r * 1.15f, x + r * 1.55f, y - r * 0.05f, x, y + r * 0.95f)
            close()
        }
        5 -> polygon(6, -PIF / 2f) { r }
        else -> addCircle(x, y, r, Path.Direction.CW)
    }
}
