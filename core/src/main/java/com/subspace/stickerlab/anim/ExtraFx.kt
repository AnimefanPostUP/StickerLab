package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import com.subspace.stickerlab.data.ExtraSpecs
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Draws an effect with one of the settings of [ExtraSpecs] set; null = none of them is, the effect draws as it always did.
 * All of it is drawing on a canvas, blurs, and the patterns of [ExtraKernels]: the same code for the CPU and the GPU.
 */
internal fun Effects.drawExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out? {
    if (!ExtraSpecs.used(m)) return null
    val o = when (m.type) {
        EffectType.OUTLINE -> outlineExtra(m, ctx, c)
        EffectType.GLOW -> glowExtra(m, ctx, c)
        EffectType.SHADOW -> shadowExtra(m, ctx, c)
        EffectType.SHINE -> shineExtra(m, ctx, c)
        EffectType.LIGHTNING -> lightningExtra(m, ctx, c)
        EffectType.FLAME_OUTLINE -> flameExtra(m, ctx, c)
        EffectType.TRAIL -> trailExtra(m, ctx, c)
        EffectType.TILE -> tileExtra(m, ctx, c)
        EffectType.FEEDBACK -> feedbackExtra(m, ctx, c)
        EffectType.MIRROR -> mirrorExtra(m, ctx, c)
        EffectType.SCREEN_SHAKE -> shakeExtra(m, ctx, c)
        EffectType.DISPLACE -> displaceExtra(m, ctx, c)
        EffectType.WAVE -> waveExtra(m, ctx, c)
        EffectType.GLITCH -> glitchExtra(m, ctx, c)
        EffectType.PIXELATE -> pixelExtra(m, ctx, c)
        EffectType.KALEIDOSCOPE -> kaleidoExtra(m, ctx, c)
        EffectType.WIPE -> wipeExtra(m, ctx, c)
        EffectType.SHATTER -> shatterExtra(m, ctx, c)
        EffectType.DISSOLVE -> dissolveExtra(m, ctx, c)
        EffectType.SPARKLES -> sparklesExtra(m, ctx, c)
        EffectType.WEATHER -> weatherExtra(m, ctx, c)
        EffectType.SPEED_LINES -> linesExtra(m, ctx, c)
        EffectType.SYMBOL_POP -> symbolExtra(m, ctx, c)
        EffectType.CAPTION -> captionExtra(m, ctx, c)
        EffectType.PHOTO_FRAME -> frameExtra(m, ctx, c)
        EffectType.EXTRUDE -> extrudeExtra(m, ctx, c)
        EffectType.HALFTONE -> halftoneExtra(m, ctx, c)
        EffectType.TOON -> toonExtra(m, ctx, c)
        EffectType.HOLO_FOIL -> holoExtra(m, ctx, c)
        // (a new finish alone is in [chrome] itself)
        EffectType.CHROME -> if (ExtraSpecs.set(m)) chromeExtra(m, ctx, c) else null
        else -> null
    }
    // (what is drawn may lie anywhere: the plain drawing inside it told only of its own part)
    if (o != null) drewFar()
    return o
}

/** How [m] is put onto the picture: as set, but a line or glow inside the shape cannot go behind it. */
internal fun blendFor(m: Effect): ModBlend = if (m.blend != ModBlend.BEHIND || m.params.isEmpty()) m.blend else when (m.type) {
    EffectType.OUTLINE -> if (m.i("place") != 0) ModBlend.OVER else m.blend
    EffectType.GLOW -> if (m.p("lights") > 0f) ModBlend.SCREEN else if (m.i("side") != 0) ModBlend.OVER else m.blend
    EffectType.FEEDBACK -> if (m.p("front") > 0.5f) ModBlend.OVER else m.blend
    else -> m.blend
}

// ---- tools ---------------------------------------------------------------------------------------------

internal fun Effect.with(vararg kv: Pair<String, Number>) = copy(params = params + kv.associate { it.first to it.second.toFloat() })
internal fun Effect.dyed(vararg kv: Pair<String, Int>) = copy(colors = colors + kv)

/** What effect [m] alone draws on [layer], as a layer (by a renderer one level deeper: some effects can only draw into the result they are for). */
internal fun Effects.only(m: Effect, ctx: EffectContext, layer: Layer = ctx.layer): Layer {
    val copy = made { layer.draw(it, 0f, 0f, null) }
    return applyNested(listOf(m.copy(on = true, opacity = 1f, blend = ModBlend.REPLACE, clip = false)), ctx.withLayer(copy)) ?: copy
}

internal fun Effects.softened(layer: Layer, r: Float): Layer = if (r < 0.5f) layer else made { blurred(layer, r, true, true).draw(it, 0f, 0f, blurPaint) }

internal fun paintOf(mode: BlendMode? = null, a: Float = 1f) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).also { it.blendMode = mode; it.alpha = (a.coerceIn(0f, 1f) * 255f).roundToInt() }
internal fun colored(color: Int, a: Float = 1f, stroke: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).also {
    it.color = color; it.alpha = (Color.alpha(color) * a.coerceIn(0f, 1f)).roundToInt()
    if (stroke > 0f) { it.style = Paint.Style.STROKE; it.strokeWidth = stroke; it.strokeCap = Paint.Cap.ROUND; it.strokeJoin = Paint.Join.ROUND }
}

/** Keeps [c]'s drawing only where [mask] is (or only where it is not). */
internal fun Effects.cutTo(c: Canvas, mask: Layer, out: Boolean = false) = mask.draw(c, 0f, 0f, paintOf(if (out) BlendMode.DST_OUT else BlendMode.DST_IN))

private fun only(channel: Int) = ColorMatrix(FloatArray(20).also { it[channel * 6] = 1f; it[18] = 1f })

/** [draw] three times, once per color channel (-1, 0, 1), put together again. */
internal inline fun Effects.apart(c: Canvas, draw: (Canvas, Float) -> Unit) {
    val all = made { cc ->
        for (k in 0..2) made { draw(it, k - 1f) }.draw(cc, 0f, 0f, channel(k))
    }
    all.draw(c, 0f, 0f, null)
}
@PublishedApi internal fun channel(k: Int) = paintOf(BlendMode.SCREEN).also { it.colorFilter = ColorMatrixColorFilter(only(k)) }

/** The alpha of a layer made harder: [k] times as steep around [at] (0..1). */
private fun harder(k: Float, at: Float) = Paint(Paint.FILTER_BITMAP_FLAG).also {
    it.colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, k, -at * k * 255f + 127f)))
}

/** The line around [layer]'s shape: from [from] px outside the edge (below 0: inside), [wd] wide. */
private fun Effects.ring(layer: Layer, ctx: EffectContext, from: Float, wd: Float): Layer =
    fieldLayer(layer, ExtraKernels.Field.RING, floatArrayOf(from, wd, 0f, 1f, 0f, 0f, 10f, 0f, 0f, 0f, 0f, 0f, ctx.center.x, ctx.center.y, ctx.radius), abs(from) + wd + 3f)

/** A copy's look: as it is, only its outline, in one color, in pixels. */
private fun Effects.ghost(layer: Layer, kind: Int, color: Int, ctx: EffectContext): Layer = when (kind) {
    1 -> ring(layer, ctx, -max(1.5f, 0.012f * ctx.unit), max(1.5f, 0.012f * ctx.unit)).let { r -> made { c -> if (Color.alpha(color) > 0) stain(c, r, color or 0xFF000000.toInt()) else { layer.draw(c, 0f, 0f, null); cutTo(c, r) } } }
    2 -> made { stain(it, layer, if (Color.alpha(color) == 0) -1 else color or 0xFF000000.toInt()) }
    3 -> made { blocks(layer, it, max(2f, 0.03f * ctx.unit)) }
    else -> layer
}

private fun unitDir(deg: Float): PointF { val a = Math.toRadians(deg.toDouble()); return PointF(cos(a).toFloat(), sin(a).toFloat()) }

// ---- edges and light -------------------------------------------------------------------------------------

private fun Effects.outlineExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val u = ctx.unit
    val breath = 1f - m.p("pulse") * (0.5f + 0.5f * cos(TAU * m.i("pulses").coerceAtLeast(1) * ctx.t))
    val wd = m.p("width") * 0.04f * u * breath
    val second = m.p("second") * 0.04f * u
    if (wd < 0.3f && second < 0.3f) return Effects.Out.NONE
    val style = m.i("style"); val sp = m.i("speed")
    val corner = m.i("corner")
    val lines = m.i("lines").coerceIn(1, 4); val place = m.i("place")
    var cuts = m.i("cuts"); var cutGap = m.p("cutGap")
    // the dashes and the sketchy line it had go on as cuts and a wobble
    if (style == 1 && cuts == 0) { cuts = (24f / m.p("dash").coerceAtLeast(0.3f)).roundToInt().coerceIn(4, 80); cutGap = 0.5f }
    val wobble = max(m.p("wobble"), if (style == 3) 0.5f else 0f) * (0.02f * u + wd * 0.5f)
    val turned = if (cuts > 0) 0f else 360f * sp * ctx.t
    val col = hueShift(m.c("color"), if (style == 2) 0f else turned); val col2 = m.c("color2")
    if (corner != 0 && place == 0 && lines == 1 && cuts == 0 && wobble == 0f && m.p("uneven") == 0f && m.p("space") == 0f) {
        // copies all along a square (or a diamond) instead of a circle: its corners are the outline's
        val al = alphaMask(ctx.layer, 0f)
        fun around(r: Float, cc: Int) {
            val rings = max(1, (r / 3f).roundToInt()).coerceAtMost(4)
            for (ring in 1..rings) {
                val rr = r * ring / rings
                for (k in 0 until 40) {
                    val a = TAU * k / 40f; val x = cos(a); val y = sin(a)
                    val s = rr / if (corner == 1) max(abs(x), abs(y)) else abs(x) + abs(y)
                    drawTinted(c, al, x * s, y * s, cc, Color.alpha(cc))
                }
            }
        }
        if (second > 0f) around(wd + second, col2)
        around(wd, col)
        return Effects.Out.DRAWN_NO_CLIP
    }
    val gap = m.p("space") * 0.05f * u
    val step = wd + m.p("between") * 0.05f * u
    val nib = unitDir(m.p("nib"))
    val seed = if (wobble > 0f && sp != 0) floor(ctx.t * abs(sp) * 6f) else 1f
    fun line(from: Float, wide: Float, cc: Int) {
        val q = floatArrayOf(from, wide, m.p("uneven"), nib.x, nib.y, wobble, max(4f, 0.05f * u), seed, cuts.toFloat(), cutGap, m.p("slant"), -sp * ctx.t * 2f, ctx.center.x, ctx.center.y, ctx.radius)
        stain(c, fieldLayer(ctx.layer, ExtraKernels.Field.RING, q, abs(from) + wide * 1.3f + wobble + 4f), cc)
    }
    for (i in lines - 1 downTo 0) {
        val from = when (place) { 0 -> gap + i * step; 1 -> gap - wd / 2f + i * step; else -> -gap - wd - i * step }
        if (second > 0.3f && i == lines - 1) line(if (place == 2) from - second else from + wd, second, col2)
        if (wd >= 0.3f) line(from, wd, if (i % 2 == 1) col2 else col)
    }
    if (style == 2) c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paintOf(BlendMode.SRC_ATOP).also {
        it.shader = SweepGradient(ctx.center.x, ctx.center.y, RAINBOW, null).apply { setLocalMatrix(Matrix().apply { setRotate(360f * sp * ctx.t, ctx.center.x, ctx.center.y) }) }
    })
    return Effects.Out.DRAWN_NO_CLIP
}

private fun Effects.glowExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val u = ctx.unit; val t = ctx.t; val sp = m.i("speed")
    var strength = m.p("strength") * (if (sp == 0) 1f else 0.55f + 0.45f * cos(TAU * sp * t))
    if (m.p("flicker") > 0f) strength *= 1f - m.p("flicker") * hash01(floor(t * 24f).toInt(), 5, 17)
    if (strength <= 0.01f) return Effects.Out.NONE
    val lights = m.p("lights"); val own = m.p("own") > 0.5f; val side = m.i("side"); val fall = m.p("fall"); val rays = m.i("rays")
    val shaped = side != 0 || fall != 0f || m.p("smoke") > 0f || rays > 0 || m.p("lop") > 0f
    // only what is bright shines
    val from = if (lights <= 0f) ctx.layer else made { cc ->
        ctx.layer.draw(cc, 0f, 0f, null)
        cutTo(cc, fieldLayer(ctx.layer, ExtraKernels.Field.BRIGHT, floatArrayOf(0.9f - 0.8f * lights, 0.12f, 0f, 1f)))
    }
    val lop = unitDir(m.p("lopAt"))
    fun glow(radius: Float, col0: Int) {
        val r = 1f + radius * 0.08f * u
        val col = if (m.p("rainbow") > 0.5f) hueShift(if (Color.red(col0) == Color.blue(col0)) 0xFFFF4040.toInt() else col0, 360f * t) else col0
        val lit = if (own || lights > 0f) softened(from, r) else null
        val shape = if (!shaped) null else {
            val far = r * 2.2f
            val turn = TAU * t * if (sp == 0) 1 else sp
            fieldLayer(from, ExtraKernels.Field.HALO, floatArrayOf(
                far, 2.2f * 2f.pow(-fall * 1.6f), side.toFloat(), m.p("smoke"), cos(turn) * 0.7f, sin(turn) * 0.7f, max(4f, 0.07f * u), rays.toFloat(), m.p("rayLen"), m.i("raySpin") * t,
                m.p("lop"), lop.x, lop.y, ctx.center.x, ctx.center.y,
            ), far + 2f)
        }
        val one = made { cc ->
            when {
                lit != null && own -> lit.draw(cc, 0f, 0f, null)
                lit != null -> stain(cc, lit, col)
                shape != null -> stain(cc, shape, col)
                else -> { val al = alphaMask(from, r); drawTinted(cc, al, 0f, 0f, col, Color.alpha(col)) }
            }
            if (lit != null && shape != null) cutTo(cc, shape)
        }
        var s = strength
        while (s > 0f) { one.draw(c, 0f, 0f, paintOf(null, min(1f, s))); s -= 1f }
    }
    val off = m.p("offset") * 0.1f * u; val d = unitDir(m.p("angle"))
    c.save(); c.translate(d.x * off, d.y * off)
    if (Color.alpha(m.c("color2")) > 0) glow(m.p("radius") * 2.2f + 0.3f, m.c("color2"))
    glow(m.p("radius"), m.c("color"))
    c.restore()
    return Effects.Out.DRAWN_NO_CLIP
}

/** How far (px) the element is above its lowest place of the loop. */
private fun lifted(ctx: EffectContext): Float {
    val move = ctx.moveTo ?: return 0f
    val p = FloatArray(2); var low = 0f
    for (k in 0 until 16) { val mm = move(k / 16f) ?: return 0f; p[0] = ctx.center.x; p[1] = ctx.center.y; mm.mapPoints(p); low = max(low, p[1] - ctx.center.y) }
    return low
}

private fun Effects.shadowExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val u = ctx.unit; val b = ctx.bounds
    val base = ExtraSpecs.plain(m).with("size" to 1f)
    val ground = m.i("style") == 1
    val soften = m.p("soften"); val last = m.c("last")
    val stack = m.i("stack").coerceIn(1, 6)
    val n = if (stack == 1 && soften > 0f && !ground) 4 else stack
    val angle = m.p("angle") + if (ground) 360f * frac(m.i("speed") * ctx.t) else 0f
    val up = if (m.p("jump") > 0f) lifted(ctx) else 0f
    val small = 1f - m.p("jump") * (up / (0.4f * u)).coerceIn(0f, 0.85f)
    fun one(k: Float, a: Float) {
        val d = m.p("distance") * k
        val part = base.with("distance" to d, "angle" to angle, "speed" to if (ground) 0f else m.p("speed"), "blur" to m.p("blur") * (if (n > 1) 1f - soften + 2f * soften * k else 1f), "strength" to m.p("strength") * a * (0.35f + 0.65f * small))
            .dyed("color" to if (Color.alpha(last) == 0 || n == 1) m.c("color") else lerpColor(m.c("color"), last or 0xFF000000.toInt(), if (n <= 1) 0f else (k * n - 1f) / (n - 1f)))
        val l = only(part, ctx)
        c.save()
        if (up > 0f) c.translate(0f, up * m.p("jump"))
        val s = m.p("size") * small
        if (s != 1f) c.scale(s, s, ctx.center.x, if (ground) b.bottom else ctx.center.y)
        if (ground && m.p("wall") > 0f) wall(l, part, ctx, c, angle) else if (ground && soften > 0f && n == 1) {
            // sharp at the feet, softer the further it falls
            val far = only(part.with("blur" to m.p("blur") + soften * 1.2f), ctx)
            val len = max(2f, b.height() * (0.2f + d * 0.8f) * 0.5f)
            val fade = made { it.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().also { p -> p.shader = LinearGradient(0f, b.bottom, 0f, b.bottom - len * 0.8f, -1, 0x00FFFFFF, Shader.TileMode.CLAMP) }) }
            made { cc -> l.draw(cc, 0f, 0f, null); cutTo(cc, fade) }.draw(c, 0f, 0f, null)
            made { cc -> far.draw(cc, 0f, 0f, null); cutTo(cc, fade, out = true) }.draw(c, 0f, 0f, paintOf(BlendMode.PLUS))
        } else l.draw(c, 0f, 0f, null)
        c.restore()
    }
    // the furthest first; a soft one is made of a few that share its strength
    for (i in n downTo 1) one(if (n == 1) 1f else i / n.toFloat(), if (stack == 1 && n > 1) 0.45f else 1f)
    val fill = m.i("fill")
    if (fill > 0) cutTo(c, fieldLayer(ctx.layer, ExtraKernels.Field.HATCH, floatArrayOf(max(3f, (0.012f + m.p("fillSize") * 0.06f) * u), if (fill == 3) 0.62f else 0.55f, 0.7071f, 0.7071f, when (fill) { 1 -> 2f; 3 -> 1f; else -> 0f })))
    return Effects.Out.DRAWN_NO_CLIP
}

/** A shadow on the floor whose upper part stands up against a wall. */
private fun Effects.wall(floor: Layer, m: Effect, ctx: EffectContext, c: Canvas, angle: Float) {
    val b = ctx.bounds
    val len = 0.2f + m.p("distance") * 0.8f
    val lean = cos(Math.toRadians(angle.toDouble())).toFloat() * len
    // the height of the element that still falls on the floor
    val on = (1f - m.p("wall")) * b.height()
    val y = b.bottom - on * len * 0.5f
    c.save(); c.clipRect(-w.toFloat(), y, 2f * w, 2f * h); floor.draw(c, 0f, 0f, null); c.restore()
    val r = m.p("blur") * 0.05f * ctx.unit
    val up = softened(made { stain(it, ctx.layer, m.c("color"), m.p("strength")) }, r)
    c.save(); c.clipRect(-w.toFloat(), -h.toFloat(), 2f * w, y)
    up.draw(c, lean * on * len * 0.5f, on - on * len * 0.5f, null)
    c.restore()
}

private fun Effects.shineExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val n = m.i("speed").coerceAtLeast(1)
    val f = frac(ctx.t * n); val active = 1f - m.p("pause").coerceIn(0f, 0.95f)
    if (f > active) return Effects.Out.NONE
    val pos = f / active
    val b = ctx.bounds; val u = ctx.unit
    val diag = hypot(b.width(), b.height()).coerceAtLeast(4f)
    val d = unitDir(m.p("angle"))
    val wide = diag * (0.05f + m.p("width") * 0.35f)
    val bands = m.i("bands").coerceIn(1, 8); val gap = wide * 1.2f
    val way = if (m.p("reverse") > 0.5f) 1f - pos else pos
    val form = m.i("form"); val prism = m.p("prism")
    val col2 = m.c("color2")
    fun strip(cc: Canvas, shift: Float, tint: Int?) {
        fun on(v: Int) = colorArgb(if (tint == null) v else (tint and v) or (v and 0xFF000000.toInt()), m.p("amount"))
        val a = on(m.c("color")); val z = on(col2); val two = Color.alpha(col2) > 0
        for (k in 0 until bands) {
            val travel = diag + wide * 2 + gap * (bands - 1)
            val at = way * travel - travel / 2 + gap * ((bands - 1) / 2f - k) + shift * wide * 0.45f * prism
            val p = paintOf()
            fun round(cx: Float, cy: Float, r: Float) {
                val out = max(1f, r + wide / 2f); val i = ((r - wide / 2f) / out).coerceIn(0f, 0.98f)
                p.shader = RadialGradient(cx, cy, out, if (two) intArrayOf(0, 0, a, z, 0) else intArrayOf(0, 0, a, 0), if (two) floatArrayOf(0f, i, i + (1f - i) * 0.35f, i + (1f - i) * 0.65f, 1f) else floatArrayOf(0f, i, (i + 1f) / 2f, 1f), Shader.TileMode.CLAMP)
            }
            val cx = b.centerX() + d.x * at; val cy = b.centerY() + d.y * at
            when (form) {
                1 -> { val o = anchorOr(ctx, m, ctx.center); round(o.x, o.y, (at + travel / 2) / travel * (diag / 2 + wide)) }
                2 -> { val r = diag * (0.55f + 2.5f * (1f - m.p("bend"))); round(cx - d.x * r, cy - d.y * r, r) }
                3 -> {
                    val r = diag * (0.12f + m.p("width") * 0.4f) * (0.6f + 0.4f * sin(PIF * pos))
                    val path = Path(); starPath(path, cx, cy, r)
                    path.transform(Matrix().apply { setRotate(90f * pos, cx, cy) })
                    p.color = a; cc.drawPath(path, p)
                    p.shader = RadialGradient(cx, cy, r * 0.7f, colorArgb(a, 0.6f), 0, Shader.TileMode.CLAMP); p.color = -1
                    cc.drawCircle(cx, cy, r * 0.7f, p)
                    continue
                }
                else -> p.shader = LinearGradient(cx - d.x * wide / 2, cy - d.y * wide / 2, cx + d.x * wide / 2, cy + d.y * wide / 2, if (two) intArrayOf(0, a, z, 0) else intArrayOf(0, a, 0), null, Shader.TileMode.CLAMP)
            }
            cc.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        }
    }
    val s = made { cc ->
        if (form == 4) {
            // once around, coming up and going out where it starts
            val a = m.p("amount") * min(1f, min(pos, 1f - pos) * 8f)
            fun run(shift: Float) = fieldLayer(ctx.layer, ExtraKernels.Field.EDGERUN, floatArrayOf(max(1f, (0.006f + m.p("width") * 0.05f) * u), way + m.p("angle") / 360f + shift, 0.35f, bands.toFloat(), 0f, ctx.center.x, ctx.center.y).also { q -> q[5] = ctx.center.x; q[6] = ctx.center.y }, 0.09f * u + 3f)
            if (prism > 0f) for (k in 0..2) stain(cc, run((k - 1) * prism * 0.06f), intArrayOf(0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt())[k], a, BlendMode.PLUS)
            else stain(cc, run(0f), m.c("color"), a)
        } else if (prism > 0f) {
            for (k in 0..2) made { strip(it, k - 1f, intArrayOf(0xFF0000, 0x00FF00, 0x0000FF)[k]) }.draw(cc, 0f, 0f, paintOf(BlendMode.PLUS))
        } else strip(cc, 0f, null)
        if (m.p("lit") > 0f) cutTo(cc, fieldLayer(ctx.layer, ExtraKernels.Field.BRIGHT, floatArrayOf(0.25f + 0.55f * m.p("lit"), 0.15f, 0f, 1f)))
    }
    s.draw(c, 0f, 0f, null)
    val glint = m.p("glint")
    if (glint > 0f && pos > 0.65f) {
        val k = sin(PIF * (pos - 0.65f) / 0.35f)
        val reach = min(b.width() / 2f / max(0.01f, abs(d.x)), b.height() / 2f / max(0.01f, abs(d.y))) * 0.72f * if (m.p("reverse") > 0.5f) -1f else 1f
        val x = b.centerX() + d.x * reach; val y = b.centerY() + d.y * reach; val r = (0.04f + 0.14f * glint) * u * k
        if (r > 0.5f) { val path = Path(); starPath(path, x, y, r); c.drawPath(path, colored(-1)); c.drawCircle(x, y, r * 0.4f, colored(-1, 0.5f)) }
    }
    return Effects.Out.DRAWN
}

private fun Effects.lightningExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val b = ctx.bounds; val u = ctx.unit
    val sp = m.i("speed").coerceAtLeast(1)
    val step = floor(ctx.t * sp).toInt().mod(sp); val within = frac(ctx.t * sp)
    val wd = max(1f, (0.002f + m.p("width") * 0.012f) * u)
    val glow = m.p("glow"); val col = m.c("color"); val core = m.c("core"); val run = m.i("path"); val jag = m.p("jag"); val thin = m.p("thin")
    if (run == 4) {
        fun edge(k: Int, a: Float) {
            fun f(q: Float) = fieldLayer(ctx.layer, ExtraKernels.Field.CRACKLE, floatArrayOf(q, (0.004f + jag * 0.05f + m.p("reach") * 0.03f) * u, (m.i("seed") * 13 + k * 7 + 1).toFloat(), (0.03f + 0.05f * (1f - jag)) * u, 1.2f + m.i("arcs") * 0.5f, ctx.center.x, ctx.center.y, 0.62f - m.i("arcs") * 0.022f), 0.2f * u)
            val line = f(wd * 1.5f)
            if (glow > 0f) stain(c, softened(made { stain(it, line, col) }, wd * 4f * glow), col, a)
            stain(c, line, col, a); stain(c, f(wd * 0.7f), core, a)
        }
        if (m.p("after") > 0f) edge((step - 1).mod(sp), m.p("after") * (1f - within))
        edge(step, 1f)
        return Effects.Out.DRAWN_NO_CLIP
    }
    val reach = m.p("reach")
    val rx = b.width() / 2 * (1f + reach * 0.4f); val ry = b.height() / 2 * (1f + reach * 0.4f)
    fun bolt(pts: List<PointF>, a: Float, scale: Float) {
        val path = Path()
        pts.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
        if (glow > 0f) c.drawPath(path, colored(col, 0.43f * a, wd * 5 * glow * scale).also { it.maskFilter = android.graphics.BlurMaskFilter(max(0.5f, wd * 3 * glow), android.graphics.BlurMaskFilter.Blur.NORMAL) })
        for ((cc, k) in listOf(col to 1.8f, core to 0.7f)) {
            if (thin <= 0f) c.drawPath(path, colored(cc, a, wd * k * scale))
            else for (i in 1 until pts.size) c.drawLine(pts[i - 1].x, pts[i - 1].y, pts[i].x, pts[i].y, colored(cc, a, wd * k * scale * (1f - thin * 0.92f * i / pts.size)))
        }
    }
    val aim = m.cutElement?.let { ctx.otherBox?.invoke(it) }?.let { PointF(it.centerX(), it.centerY()) }
    fun strike(k0: Int, a: Float) {
        for (k in 0 until m.i("arcs")) {
            val rng = Rng(m.i("seed") * 7919 + k0 * 131 + k)
            val a0 = rng.range(0f, TAU); val span = rng.range(0.4f, 1.4f)
            val n = 12
            val start: PointF; val end: PointF
            if (run == 5) { start = anchorOr(ctx, m, ctx.center); end = aim ?: PointF(ctx.center.x + m.p("toX") * b.width(), ctx.center.y + m.p("toY") * b.height()) }
            else { start = ctx.center; end = PointF(ctx.center.x + cos(a0) * rx, ctx.center.y + sin(a0) * ry) }
            val far = hypot(end.x - start.x, end.y - start.y).coerceAtLeast(1f)
            val nx = -(end.y - start.y) / far; val ny = (end.x - start.x) / far
            val pts = List(n + 1) { i ->
                val f = i / n.toFloat(); val out = 1f + (rng.next() - 0.3f) * jag * 0.35f; val kink = (out - 1f) * min(rx, ry)
                when (run) {
                    1 -> PointF(ctx.center.x + cos(a0) * rx * f - sin(a0) * kink * (if (i == 0) 0f else 1.5f), ctx.center.y + sin(a0) * ry * f + cos(a0) * kink * (if (i == 0) 0f else 1.5f))
                    2 -> PointF(ctx.center.x + (a0 / TAU * 2f - 1f) * rx + kink * 1.5f, ctx.center.y + (f * 2f - 1f) * ry)
                    3 -> PointF(ctx.center.x + (f * 2f - 1f) * rx, ctx.center.y + (a0 / TAU * 2f - 1f) * ry + kink * 1.5f)
                    5 -> { val s = (kink - 0.07f * jag * min(rx, ry)) * 2.2f * sin(PIF * f); PointF(start.x + (end.x - start.x) * f + nx * s, start.y + (end.y - start.y) * f + ny * s) }
                    else -> { val aa = a0 + span * f; PointF(ctx.center.x + cos(aa) * rx * out, ctx.center.y + sin(aa) * ry * out) }
                }
            }
            bolt(pts, a, 1f)
            for (j in 0 until m.i("branches")) {
                val at = 2 + (rng.next() * (n - 4)).toInt(); val p = pts[at]; val q = pts[at + 1]
                var dir = kotlin.math.atan2(q.y - p.y, q.x - p.x) + (if (rng.next() < 0.5f) -1f else 1f) * rng.range(0.4f, 1.1f)
                val len = rng.range(0.08f, 0.2f) * min(rx, ry)
                val side = ArrayList<PointF>().apply { add(p) }
                repeat(3) { dir += (rng.next() - 0.5f) * 1.6f * jag; val l = side.last(); side += PointF(l.x + cos(dir) * len, l.y + sin(dir) * len) }
                bolt(side, a, 0.55f)
            }
            val hit = m.p("hit")
            if (hit > 0f) {
                val e = pts.last()
                for (j in 0 until 7) {
                    val dir = rng.range(0f, TAU); val r0 = 0.01f * u; val r1 = r0 + hit * 0.09f * u * rng.range(0.4f, 1f)
                    c.drawLine(e.x + cos(dir) * r0, e.y + sin(dir) * r0, e.x + cos(dir) * r1, e.y + sin(dir) * r1, colored(core, a * (1f - within * 0.6f), wd * 0.8f))
                }
                val r = hit * 0.07f * u
                c.drawCircle(e.x, e.y, r, paintOf(null, a).also { it.shader = RadialGradient(e.x, e.y, max(1f, r), col, col and 0xFFFFFF, Shader.TileMode.CLAMP) })
            }
        }
    }
    if (m.p("after") > 0f) strike((step - 1).mod(sp), m.p("after") * (1f - within) * 0.8f)
    strike(step, 1f)
    return Effects.Out.DRAWN_NO_CLIP
}

private fun Effects.flameExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val u = ctx.unit; val b = ctx.bounds; val t = ctx.t; val sp = m.i("speed").coerceAtLeast(1)
    // (a turned one comes here turned already)
    val base = ExtraSpecs.plain(m).with("dir" to 0)
    val high = m.p("height") * 0.12f * u
    val inner = m.c("inner"); val outer = m.c("outer"); val mid = m.c("mid").let { if (Color.alpha(it) == 0) lerpColor(inner, outer, 0.5f) else it }
    fun flames(k: Float, cc: Int?): Layer = made { o -> Effects.Out.NONE.also { drawEffect(base.with("height" to m.p("height") * k).let { if (cc == null) it else it.dyed("inner" to cc, "outer" to cc, "mid" to 0) }, ctx, o) } }
    val fumes = m.p("fumes")
    if (fumes > 0f) {
        val s = softened(flames(1.9f, 0xFF5A5560.toInt()), 0.03f * u)
        s.draw(c, 0.02f * u * sin(TAU * t), -high * 0.9f, paintOf(null, fumes * 0.8f))
    }
    val fire = made { cc ->
        val gust = m.p("gust")
        if (gust > 0f) { val k = gust * 0.3f * (sin(TAU * t) + 0.5f * sin(TAU * 2f * t + 1.3f)); cc.translate(-k * -b.centerY(), 0f); cc.skew(-k, 0f) }
        when (m.i("look")) {
            1 -> { flames(1f, outer).draw(cc, 0f, 0f, harder(14f, 0.3f)); flames(0.62f, mid).draw(cc, 0f, 0f, harder(14f, 0.3f)); flames(0.32f, inner).draw(cc, 0f, 0f, harder(14f, 0.3f)) }
            2 -> made { blocks(flames(1.1f, null), it, max(3f, 0.022f * u)) }.draw(cc, 0f, 0f, harder(6f, 0.4f).also { it.isFilterBitmap = false })
            else -> flames(1f, null).draw(cc, 0f, 0f, null)
        }
    }
    val part = m.i("part")
    val shown = if (part == 0) fire else made { cc ->
        fire.draw(cc, 0f, 0f, null)
        val (x0, y0, x1, y1) = when (part) { 1 -> listOf(0f, b.bottom, 0f, b.top + b.height() * 0.45f); 2 -> listOf(0f, b.top, 0f, b.bottom - b.height() * 0.45f); 3 -> listOf(b.left, 0f, b.right - b.width() * 0.45f, 0f); else -> listOf(b.right, 0f, b.left + b.width() * 0.45f, 0f) }
        cc.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paintOf(BlendMode.DST_IN).also { it.shader = LinearGradient(x0, y0, x1, y1, -1, 0x00FFFFFF, Shader.TileMode.CLAMP) })
    }
    shown.draw(c, 0f, 0f, null)
    val rng = Rng(977 + ctx.seed)
    for (i in 0 until m.i("sparks")) {
        val x = rng.next(); val y = rng.next(); val ph = rng.next(); val s = rng.range(0.5f, 1.4f); val lean = rng.range(-1f, 1f)
        val f = frac(t * max(1, sp / 3) + ph)
        val px = b.left + b.width() * (0.1f + 0.8f * x) + lean * 0.06f * u * f + 0.015f * u * sin(TAU * (f * 2f + ph))
        val py = b.bottom - b.height() * (0.15f + 0.85f * y) - f * (high * 2.5f + 0.12f * u)
        c.drawCircle(px, py, 0.006f * u * s * (1f - 0.6f * f), colored(lerpColor(inner, outer, f), 1f - f * f))
    }
    return Effects.Out.DRAWN_NO_CLIP
}

// ---- copies and movement ---------------------------------------------------------------------------------

private fun mine(m: Effect, k: Int) = m.params[NodeCopies.PASS]?.let { it.toInt() == k } ?: true

private fun Effects.trailExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val base = ctx.drawBase ?: return Effects.Out.NONE
    val n = m.i("count"); val u = ctx.unit
    val dt = 0.01f + m.p("spacing") * 0.06f
    val col = m.c("color"); val oldest = m.c("color2"); val hue = m.p("hue")
    val d = unitDir(m.p("angle")); val drift = m.p("drift") * 0.12f * u; val grow = m.p("grow") * 0.08f
    val look = m.i("ghost"); val fast = m.p("fast"); val blur = m.p("blurEach"); val jit = m.p("jit"); val wave = m.p("wave")
    val sub = if (m.p("ribbon") > 0.5f) (36 / n).coerceIn(3, 9) else 1
    val move = ctx.moveTo
    val as0 = if (move != null) ghost(ctx.layer, look, col, ctx) else null
    val soft = HashMap<Int, Layer>()
    val ctr = ctx.center
    for (i in n * sub downTo 1) {
        val k = i / sub.toFloat()
        if (!mine(m, kotlin.math.ceil(k).toInt())) continue
        val tt = frac(ctx.t - k * dt)
        val mm = move?.invoke(tt)
        var a = (1f - m.p("fade") * k / (n + 0.5f)).coerceIn(0.05f, 1f) * 0.8f
        val at = floatArrayOf(ctr.x, ctr.y); mm?.mapPoints(at)
        if (fast > 0f && mm != null) {
            // px per loop, in frames: slow ones fade away
            val v = hypot(at[0] - ctr.x, at[1] - ctr.y) / (k * dt) / u
            a *= ((v - fast * 2f) / (0.4f + fast)).coerceIn(0f, 1f)
        }
        if (a <= 0.01f) continue
        if (sub > 1) a = 1f - (1f - a).pow(1.6f / sub)
        val s = (1f + grow * k).coerceAtLeast(0.05f)
        val mat = Matrix(mm ?: Matrix())
        mat.postRotate(m.p("spinEach") * k, at[0], at[1])
        mat.postScale(s, s, ctr.x, ctr.y)
        val across = wave * 0.07f * u * (k / n) * sin(TAU * (k / n * 1.3f - 2f * ctx.t))
        // aside of the way it went (up and down when it stands still)
        var wx = at[0] - ctr.x; var wy = at[1] - ctr.y; val wl = hypot(wx, wy)
        if (wl > 1f) { wx /= wl; wy /= wl } else { wx = d.x; wy = d.y }
        val r = if (sub > 1) 0 else i
        mat.postTranslate(d.x * drift * k - wy * across + (hash01(r, 3, 41) - 0.5f) * jit * 0.2f * u, d.y * drift * k + wx * across + (hash01(r, 9, 47) - 0.5f) * jit * 0.2f * u)
        val p = paintOf(null, a)
        val tint = if (Color.alpha(oldest) == 0) col else lerpColor(if (Color.alpha(col) == 0) oldest and 0xFFFFFF else col, oldest, if (n <= 1) 1f else ((k - 1f) / (n - 1f)).coerceIn(0f, 1f))
        if (look != 2 && (hue != 0f || Color.alpha(tint) > 0)) p.colorFilter = ColorMatrixColorFilter(ColorMatrices.hueRotation(hue * k / n).apply { if (Color.alpha(tint) > 0) postConcat(ColorMatrices.toward(tint, Color.alpha(tint) / 255f)) })
        else if (look == 2 && (hue != 0f || Color.alpha(oldest) > 0)) p.colorFilter = ColorMatrixColorFilter(ColorMatrices.toward(tint, 1f).apply { if (hue != 0f) postConcat(ColorMatrices.hueRotation(hue * k / n)) })
        var l = as0 ?: ghost(made { base(tt, it, Paint(Paint.FILTER_BITMAP_FLAG)) }, look, col, ctx)
        if (blur > 0f) {
            // in four steps, each made once
            val q = kotlin.math.ceil(k / n * 4f).toInt().coerceIn(1, 4); val from = l
            l = if (as0 != null) soft.getOrPut(q) { softened(from, blur * 0.05f * u * q / 4f) } else softened(from, blur * 0.05f * u * q / 4f)
        }
        l.draw(c, mat, p)
    }
    return Effects.Out.DRAWN_NO_CLIP
}

/** The picture of the element picked for [m] ([ExtraSpecs.link]) as large as this one and in its place; null = none picked, or it is gone. */
internal fun Effects.otherHere(m: Effect, ctx: EffectContext): Layer? {
    val id = m.cutElement ?: return null; val draw = ctx.drawOther ?: return null; val box = ctx.otherBox?.invoke(id) ?: return null
    if (box.width() < 1f || box.height() < 1f) return null
    val k = min(ctx.bounds.width() / box.width(), ctx.bounds.height() / box.height())
    return made { it.translate(ctx.center.x, ctx.center.y); it.scale(k, k); it.translate(-box.centerX(), -box.centerY()); draw(id, it) }
}

private fun Effects.tileExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val n = m.i("count").coerceIn(2, 16); val fr = ctx.frame; val b = ctx.bounds; val t = ctx.t
    val cell = max(fr.width(), fr.height()) / n
    val own = max(1f, max(b.width(), b.height()))
    val mirror = m.p("mirror") > 0.5f; val layout = m.i("layout"); val tilt = m.p("tilt")
    val skip = m.i("skip"); val vary = m.p("vary"); val hueEach = m.p("hueEach"); val grow = m.p("grow"); val later = m.p("later")
    // the element at other times of the loop, eight of them
    val times = 8
    val then = arrayOfNulls<Layer>(times)
    fun at(slot: Int): Layer = then[slot] ?: (ctx.drawBase?.takeIf { slot != 0 }?.let { base -> made { base(frac(t - later * slot / times), it, Paint(Paint.FILTER_BITMAP_FLAG)) } } ?: ctx.layer).also { then[slot] = it }
    val other = otherHere(m, ctx)
    val mat = Matrix()
    fun copy(x: Float, y: Float, k0: Float, turn: Float, i: Int, j: Int, order: Int, away: Float) {
        if (skip > 1 && order.mod(skip) == skip - 1) return
        val r1 = hash01(i, j, 11); val r2 = hash01(i, j, 23)
        val k = k0 * (1f - vary * 0.65f * r1) * (1f - grow * 0.8f * (1f - away.coerceIn(0f, 1f)))
        mat.reset(); mat.postTranslate(-ctx.center.x, -ctx.center.y)
        mat.postScale(if (mirror && (i + j).mod(2) != 0) -k else k, k)
        mat.postRotate(tilt + turn + m.p("varyTurn") * 180f * (r2 - 0.5f) * 2f)
        mat.postTranslate(x, y)
        val p = paintOf()
        if (hueEach > 0f) p.colorFilter = ColorMatrixColorFilter(ColorMatrices.hueRotation(360f * hueEach * hash01(i, j, 37)))
        if (other != null && (i + j).mod(2) != 0) other.draw(c, mat, p)
        else at(if (later > 0f) (away * (times - 1)).roundToInt().coerceIn(0, times - 1) else 0).draw(c, mat, p)
    }
    if (layout >= 4) {
        val turn = 360f * m.i("whirl") * t; val cx = fr.centerX(); val cy = fr.centerY(); val half = min(fr.width(), fr.height()) / 2f
        val fill = 1f - m.p("gap") * 0.6f
        when (layout) {
            4 -> for (i in 0 until n) {
                val size = min(half * 0.62f, TAU * half * 0.66f / n); val a = Math.toRadians(turn + 360.0 * i / n - 90.0)
                copy(cx + (cos(a) * (half - size / 2)).toFloat(), cy + (sin(a) * (half - size / 2)).toFloat(), size / own * fill, 0f, i, 0, i, i / n.toFloat())
            }
            5 -> { val all = n * 4; for (i in all - 1 downTo 0) {
                val f = (i + 0.5f) / all; val a = turn / 57.29578f + TAU * f * 2.5f; val r = half * 0.9f * f
                copy(cx + cos(a) * r, cy + sin(a) * r, half * (0.12f + 0.34f * f) / own * fill, 0f, i, 0, i, f)
            } }
            else -> { val all = n * n; for (i in 0 until all) {
                val f = sqrtF((i + 0.5f) / all); val a = turn / 57.29578f + i * 2.39996f; val r = half * 0.93f * f
                copy(cx + cos(a) * r, cy + sin(a) * r, half * 1.7f / n / own * fill, 0f, i, 0, i, f)
            } }
        }
        return Effects.Out.DRAWN_NO_CLIP
    }
    val high = if (layout == 3) cell * 0.8660254f else cell
    val ang = Math.toRadians(m.p("angle").toDouble()); val sp = m.i("speed")
    fun step(v: Double) = if (v > 0.38) 1 else if (v < -0.38) -1 else 0
    var sx = step(cos(ang)) * (if (layout == 2) 2 else 1); var sy = step(sin(ang)) * (if (layout == 1 || layout == 3) 2 else 1)
    if (mirror && (sx + sy) % 2 != 0) { sx *= 2; sy *= 2 }
    if (skip > 1) { sx *= skip; sy *= skip }
    if (other != null && (sx + sy) % 2 != 0) { sx *= 2; sy *= 2 }
    val f = frac(t * abs(sp)) * Integer.signum(sp); val whole = floor(t * abs(sp)).toInt() * Integer.signum(sp)
    val mx = sx * f * cell; val my = sy * f * high
    // which copy this is: the same one while it moves on, and the same again when the loop starts over
    val px = abs(sx * sp).let { if (it == 0) 1 shl 20 else it }; val py = abs(sy * sp).let { if (it == 0) 1 shl 20 else it }
    val extra = max(0, max(abs(sx), abs(sy)) - 1) + 1
    val rows = kotlin.math.ceil(n * cell / high).toInt()
    val far = hypot(fr.width(), fr.height()) / 2f
    for (j in -1 - extra..rows + extra) for (i in -1 - extra..n + extra) {
        val ox = if ((layout == 1 || layout == 3) && j and 1 != 0) 0.5f else 0f; val oy = if (layout == 2 && i and 1 != 0) 0.5f else 0f
        val x = fr.left + (i + 0.5f + ox) * cell + mx; val y = fr.top + (j + 0.5f + oy) * high + my
        copy(x, y, cell / own * (1f - m.p("gap") * 0.6f), 0f, (i - sx * whole).mod(px), (j - sy * whole).mod(py), i + j * 2, hypot(x - fr.centerX(), y - fr.centerY()) / far)
    }
    return Effects.Out.DRAWN_NO_CLIP
}
private fun sqrtF(v: Float) = kotlin.math.sqrt(v)

private fun Effects.feedbackExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val n = m.i("copies").coerceIn(1, 12); val u = ctx.unit
    val sp = m.i("speed"); val flip = m.p("flip") > 0.5f
    // every other one mirrored: the flow only repeats after two steps
    val flow = frac(ctx.t * abs(sp)) * Integer.signum(sp) * if (flip) 2f else 1f
    val ctr = anchorOr(ctx, m, ctx.center); val d = unitDir(m.p("angle"))
    val drift = m.p("drift") * 0.08f * u; val way = m.i("way"); val bend = m.p("bend"); val to = m.c("to")
    val src = ghost(ctx.layer, m.i("ghost"), if (m.i("ghost") == 2) to else 0, ctx)
    val soft = HashMap<Int, Layer>(); val blur = m.p("blurEach")
    val mat = Matrix()
    val more = if (flow > 1f) 1 else 0
    for (i in n + more downTo (if (flow < 0f) -1 else 1)) {
        val k = i - flow
        if (k <= 0f || k > n || !mine(m, i)) continue
        val s = 1f + m.p("zoom") * 0.3f * k
        val a = (1f - m.p("fade") * k / (n + 1f)).coerceIn(0f, 1f) * (if (k > n - 1) (n - k).coerceIn(0f, 1f) else 1f) * k.coerceAtMost(1f)
        if (a <= 0.004f) continue
        val p = paintOf(null, a)
        val hue = m.p("hue") * 60f * k; val full = if (m.i("ghost") == 2) 0f else Color.alpha(to) / 255f * k / n
        if (hue != 0f || full > 0f) p.colorFilter = ColorMatrixColorFilter(ColorMatrices.hueRotation(hue).apply { if (full > 0f) postConcat(ColorMatrices.toward(to, full)) })
        mat.reset()
        if (flip && i.mod(2) == 1) mat.postScale(-1f, 1f, ctr.x, ctr.y)
        mat.postScale(s, s, ctr.x, ctr.y); mat.postRotate(m.p("turn") * 25f * k, ctr.x, ctr.y)
        val step = if (drift > 0f) drift else if (way > 0) 0.03f * u else 0f
        when (way) {
            // on a circle that starts out the way they go
            1 -> { val w0 = bend * 0.5f; val r = step / w0.coerceAtLeast(0.01f); val e = w0 * k; val fx = r * sin(e); val fy = r * (1f - cos(e)); mat.postTranslate(d.x * fx - d.y * fy, d.y * fx + d.x * fy) }
            2 -> { val e = bend * 0.12f * u * sin(k * 0.9f - TAU * ctx.t) * min(1f, k); mat.postTranslate(d.x * drift * k - d.y * e, d.y * drift * k + d.x * e) }
            else -> mat.postTranslate(d.x * drift * k, d.y * drift * k)
        }
        val l = if (blur <= 0f) src else { val q = kotlin.math.ceil(k / n * 5f).toInt().coerceIn(1, 5); soft.getOrPut(q) { softened(src, blur * 0.06f * u * q / 5f) } }
        l.draw(c, mat, p)
    }
    return Effects.Out.DRAWN_NO_CLIP
}

private fun Effects.mirrorExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val lines = m.i("lines"); val u = ctx.unit; val t = ctx.t
    val side = m.i("side")
    val ang = m.p("angle") + 360f * m.i("speed") * t
    val turn = when (side) { 0, 4 -> ang; 1 -> ang + 180f; 2 -> ang + 90f; else -> ang - 90f }
    val slide = m.p("slide") * 0.8f * ctx.radius * sin(TAU * m.i("slides") * t)
    val ctr0 = anchorOr(ctx, m, ctx.center)
    val tint = m.c("tint"); val ripple = m.p("ripple"); val away = m.p("away"); val seam = m.p("seam") * 0.12f * u
    if (lines > 1) {
        // several lines through one point: a kaleidoscope standing still
        val d = unitDir(turn)
        val k = Effect(m.id, EffectType.KALEIDOSCOPE, params = mapOf("segments" to lines * 2f, "angle" to turn + 180f - 90f / lines, "speed" to 0f, "mirror" to 1f), anchor = m.anchor)
        c.save(); c.translate(d.x * slide, d.y * slide)
        val l = only(k, ctx, made { ctx.layer.draw(it, -d.x * slide, -d.y * slide, null) })
        if (ripple > 0f) warped(l, ExtraKernels.Warp.RIPPLE, floatArrayOf(ripple * 0.02f * u, 0.12f * u, 2f * t, d.x, d.y, ctr0.x, ctr0.y, 0.5f * u, 0f), c) else l.draw(c, 0f, 0f, null)
        c.restore()
        return Effects.Out.DRAWN_NO_CLIP
    }
    val gap = m.p("gap") * 0.25f * u; val long = m.p("squash")
    val big = 2f * (w + h)
    fun half(from: Layer, dir: Float): Layer {
        val d = unitDir(dir); val ctr = PointF(ctr0.x + d.x * slide, ctr0.y + d.y * slide)
        val turned = Matrix().apply { postTranslate(-ctr.x, -ctr.y); postRotate(-dir); postScale(-long, 1f); postTranslate(gap, 0f); postRotate(dir); postTranslate(ctr.x, ctr.y) }
        var back = made { from.draw(it, turned, paintOf()) }
        if (ripple > 0f) { val b0 = back; back = made { warped(b0, ExtraKernels.Warp.RIPPLE, floatArrayOf(ripple * 0.025f * u, 0.1f * u, 2f * t, d.x, d.y, ctr.x + d.x * gap, ctr.y + d.y * gap, 0.6f * u, ripple * 0.35f), it) } }
        return made { cc ->
            val refl = made { o ->
                back.draw(o, 0f, 0f, paintOf(null, m.p("fade")))
                if (Color.alpha(tint) > 0) o.drawColor(tint, BlendMode.SRC_ATOP)
                if (away > 0f) { val r = 1.3f * ctx.radius; o.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paintOf(BlendMode.DST_IN).also { p ->
                    p.shader = LinearGradient(ctr.x + d.x * gap, ctr.y + d.y * gap, ctr.x + d.x * (gap + r), ctr.y + d.y * (gap + r), -1, colorArgb(-1, 1f - away), Shader.TileMode.CLAMP) }) }
            }
            cc.save(); cc.translate(ctr.x, ctr.y); cc.rotate(dir); cc.clipRect(gap - seam - 0.5f, -big, big, big); cc.rotate(-dir); cc.translate(-ctr.x, -ctr.y)
            refl.draw(cc, 0f, 0f, null); cc.restore()
            // the kept part over it, fading out across the line when it is soft
            val kept = made { o ->
                o.save(); o.translate(ctr.x, ctr.y); o.rotate(dir); o.translate(-gap, 0f); o.clipRect(-big, -big, seam + 0.5f, big); o.rotate(-dir); o.translate(-ctr.x, -ctr.y)
                from.draw(o, 0f, 0f, null); o.restore()
                if (seam > 0.5f) o.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paintOf(BlendMode.DST_IN).also { p ->
                    val x = ctr.x - d.x * gap; val y = ctr.y - d.y * gap
                    p.shader = LinearGradient(x - d.x * seam, y - d.y * seam, x + d.x * seam, y + d.y * seam, -1, 0x00FFFFFF, Shader.TileMode.CLAMP) })
            }
            kept.draw(cc, 0f, 0f, null)
        }
    }
    val one = half(ctx.layer, turn)
    (if (side == 4) half(one, turn + 90f) else one).draw(c, 0f, 0f, null)
    return Effects.Out.DRAWN_NO_CLIP
}

private fun Effects.shakeExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val n = m.i("speed").coerceAtLeast(1); val u = ctx.unit; val fr = ctx.frame
    val cx = fr.centerX(); val cy = fr.centerY()
    val hits = m.i("hits"); val sway = m.p("sway"); val axis = m.i("axis"); val punch = m.p("punch")
    val own = unitDir(m.p("dirTurn"))
    fun env(t: Float): Float {
        val bursts = m.p("bursts")
        val e = if (bursts <= 0f) 1f else 1f - bursts * (1f - max(0f, cos(TAU * t * max(1, n / 4))).let { it * it })
        return e * if (hits == 0) 1f else exp(-frac(t * hits) * m.p("decay") * 9f)
    }
    val most = m.p("amount") * 0.05f * u + sway * 0.03f * u
    val turnMost = Math.toRadians(m.p("twist") * 6.0 + sway * 1.5)
    val cover = (cos(turnMost) + abs(sin(turnMost))).toFloat() * (1f + 2f * most / min(fr.width(), fr.height()).coerceAtLeast(1f))
    val border = m.p("border")
    fun place(t: Float, more: Float): Matrix {
        val e = env(t); val amp = m.p("amount") * 0.05f * u * e * more
        var x = jitter(t, n, 0.7f); var y = jitter(t, n, 2.9f)
        when (axis) { 1 -> y = 0f; 2 -> x = 0f; 3 -> { val k = x; x = own.x * k; y = own.y * k } }
        val mat = Matrix()
        if (border <= 0f) mat.postScale(cover, cover, cx, cy)
        if (punch > 0f) { val z = 1f + punch * 0.35f * if (hits > 0) e else abs(jitter(t, n, 4.4f)); mat.postScale(z, z, cx, cy) }
        mat.postRotate(m.p("twist") * 6f * e * jitter(t, n, 5.3f) + sway * 1.5f * jitter(t, 1, 1.1f), cx, cy)
        mat.postTranslate(amp * x + sway * 0.03f * u * jitter(t, 1, 0.3f), amp * y + sway * 0.03f * u * jitter(t, 1, 2.2f))
        return mat
    }
    if (border > 0f) EdgeClamp.around(w, h, true) { softened(ctx.layer, (0.01f + border * 0.08f) * u) }.draw(c, Matrix().apply { postScale(cover, cover, cx, cy) }, paintOf())
    val smear = m.p("smear"); val split = m.p("split")
    fun shot(cc: Canvas, more: Float) {
        if (smear <= 0f) { ctx.layer.draw(cc, place(ctx.t, more), paintOf()); return }
        // where it was a moment ago, evened out
        for (k in 0 until 7) ctx.layer.draw(cc, place(frac(ctx.t - k * smear * 0.004f * 8f / n.coerceAtLeast(4)), more), paintOf(null, 1f / (k + 1)))
    }
    if (split > 0f) apart(c) { cc, k -> shot(cc, 1f + k * split * 0.9f) } else shot(c, 1f)
    return Effects.Out.DRAWN_NO_CLIP
}
