package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Shader
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

fun Effects.holoFoil(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val u = ctx.unit
    val period = u * (0.2f + m.p("width") * 1.1f)
    paint.reset(); paint.isAntiAlias = true
    // two rainbow layers at slightly different angles: an oily, shifting sheen
    paint.shader = Patterns.stripes(RAINBOW, null, period, m.p("angle"), m.i("speed") * ctx.t * period, u, ctx.frame.left, ctx.frame.top)
    paint.alpha = (m.p("amount") * 200).roundToInt().coerceIn(0, 255)
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    paint.shader = Patterns.stripes(RAINBOW, null, period * 1.7f, m.p("angle") + 35f, -m.i("speed") * ctx.t * period * 1.7f, u, ctx.frame.left, ctx.frame.top)
    paint.alpha = (m.p("amount") * 110).roundToInt().coerceIn(0, 255)
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    paint.shader = null
    val sp = m.p("sparkle")
    val shape = m.i("glint")
    if (sp > 0f) {
        val path = Path()
        val rng = Rng(77 + ctx.seed)
        val b = ctx.bounds
        paint.color = Color.WHITE
        for (i in 0 until (6 + sp * 30).toInt()) {
            val x = rng.range(b.left, b.right); val y = rng.range(b.top, b.bottom); val ph = rng.next()
            val v = sin(PIF * frac(ctx.t * max(1, kotlin.math.abs(m.i("speed"))) * 2 + ph)).let { it * it * it }
            if (v < 0.05f) continue
            paint.alpha = (255 * v * sp).roundToInt()
            val r = 0.012f * u * (0.5f + v)
            when (shape) {
                1 -> { path.reset(); path.addCircle(x, y, r * 0.55f, Path.Direction.CW) }
                2 -> { path.reset(); path.moveTo(x, y - r); path.lineTo(x + r * 0.6f, y); path.lineTo(x, y + r); path.lineTo(x - r * 0.6f, y); path.close() }
                3 -> { path.reset(); path.moveTo(x, y + r * 0.8f); path.cubicTo(x - r * 1.3f, y - r * 0.1f, x - r * 0.5f, y - r, x, y - r * 0.3f); path.cubicTo(x + r * 0.5f, y - r, x + r * 1.3f, y - r * 0.1f, x, y + r * 0.8f); path.close() }
                else -> starPath(path, x, y, r)
            }
            c.drawPath(path, paint)
        }
    }
    return Effects.Out.DRAWN
}

fun Effects.glitter(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val g = max(1f, 1f + m.p("size") * 0.012f * ctx.unit)
    val density = m.p("density")
    val sp = m.i("speed")
    val col = m.c("color")
    val amt = m.p("amount")
    val seed = m.i("seed")
    val mixed = m.p("variety")
    val round = m.i("grains") == 1
    // above the usual 0.4 the grains also get purer colors
    val purity = if (mixed <= 0.4f) 0.35f else 0.35f + (mixed - 0.4f) / 0.6f * 0.65f
    if (this is GpuEffects && mixed == 0.4f && !round) GpuPixelOps.glitter(g, density, sp, ctx.t, col, amt, seed, w, h)?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val al = Px.a(src[i])
            if (al == 0) continue
            val gx = (x / g).toInt(); val gy = (y / g).toInt()
            if (hash01(gx, gy, seed) > density) continue
            if (round && g > 1.5f) {
                val dx = x + 0.5f - (gx + 0.5f) * g; val dy = y + 0.5f - (gy + 0.5f) * g
                if (dx * dx + dy * dy > g * g * 0.25f) continue
            }
            val ph = hash01(gx, gy, seed + 17)
            val tw = if (sp == 0) ph else (0.5f + 0.5f * cos(TAU * (sp * ctx.t + ph))).let { it * it * it * it }
            // each grain a slightly different hue
            val hueCol = Px.lerp(col, Color.HSVToColor(floatArrayOf(ph * 360f, purity, 1f)), mixed)
            dst[i] = Px.withAlpha(hueCol, (al * tw * amt).roundToInt())
        }
    }
}

/** The six reflection colors of each chrome finish. */
private val CHROME_FINISHES: List<IntArray> = listOf(
    longArrayOf(0xFF1C2230, 0xFF5A6A88, 0xFFE8F0FF, 0xFF303030, 0xFF8A7058, 0xFFF4E8D8),
    longArrayOf(0xFF2A1A00, 0xFF9A6A10, 0xFFFFF0B0, 0xFF4A3000, 0xFFC89020, 0xFFFFE080),
    longArrayOf(0xFF101010, 0xFF404248, 0xFFFFFFFF, 0xFF18181C, 0xFF6A6C72, 0xFFD8DAE0),
    longArrayOf(0xFF3A0CA3, 0xFF00B4D8, 0xFFCAFFBF, 0xFFFF006E, 0xFFFFBE0B, 0xFFE0C3FC),
    longArrayOf(0xFF2B0F06, 0xFF8A3E1C, 0xFFFFD2B0, 0xFF4A1C0C, 0xFFC0673A, 0xFFFFB58A),
    longArrayOf(0xFF3A1820, 0xFFB06A72, 0xFFFFF0EC, 0xFF5E2A34, 0xFFD99A96, 0xFFFFDAD2),
    longArrayOf(0xFF1B0B3A, 0xFF7A2C8F, 0xFFFFD27A, 0xFF2A0F3C, 0xFFE8506A, 0xFFFFB04A),
    longArrayOf(0xFF061428, 0xFF1E4E86, 0xFFE2F3FF, 0xFF0A1C34, 0xFF3F7FB8, 0xFFB4DCF8),
).map { a -> IntArray(a.size) { a[it].toInt() } }

fun Effects.chrome(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val bands = m.i("bands").coerceAtLeast(1)
    val shift = m.i("speed") * ctx.t
    val tint = m.c("tint")
    val amt = m.p("amount")
    // sky above, dark horizon, warm ground: a classic chrome reflection
    val lut = if (m.i("finish") >= CHROME_FINISHES.size) {
        // from the first color to the second and back, over a dark horizon
        val a = m.c("own1") or 0xFF000000.toInt(); val b = m.c("own2") or 0xFF000000.toInt()
        intArrayOf(a, Px.lerp(a, b, 0.5f), b, Px.lerp(a, 0xFF000000.toInt(), 0.6f), Px.lerp(a, b, 0.6f), Px.lerp(b, -1, 0.3f))
    } else CHROME_FINISHES[m.i("finish").coerceIn(0, CHROME_FINISHES.size - 1)]
    if (this is GpuEffects) GpuPixelOps.chrome(bands, shift, tint, amt, lut, w, h)?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        val d = Px.distance(src, w, h, cap = 12f)
        for (i in src.indices) {
            val s = src[i]; val al = Px.a(s)
            if (al == 0) continue
            val v = frac(Px.lum(s) * bands * 0.7f + d[i] / 24f + shift)
            val f = v * (lut.size - 1)
            val k = floor(f).toInt().coerceIn(0, lut.size - 2)
            var mc = Px.lerp(lut[k], lut[k + 1], f - k)
            mc = Px.argb(255, Px.r(mc) * Px.r(tint) / 255, Px.g(mc) * Px.g(tint) / 255, Px.b(mc) * Px.b(tint) / 255)
            dst[i] = Px.withAlpha(Px.lerp(s, mc, amt), al)
        }
    }
}

fun Effects.glass(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val refr = m.p("amount") * 0.05f * ctx.unit
    val frost = m.p("frost") * 0.012f * ctx.unit
    val clear = m.p("clear")
    val tint = m.c("tint")
    val sp = m.i("speed")
    val bw = max(2f, 0.05f * ctx.unit) * m.p("bevel")
    val wave = 0.15f * ctx.unit * m.p("ripple")
    return pixelOp(ctx, c) { src, dst ->
        val d = Px.distance(src, w, h, cap = bw)
        fun hgt(x: Int, y: Int): Float {
            val k = (d[y.coerceIn(0, h - 1) * w + x.coerceIn(0, w - 1)] / bw).coerceIn(0f, 1f)
            return sqrt(1f - (1f - k) * (1f - k))
        }
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val al = Px.a(src[i])
            if (al == 0) continue
            var gx = hgt(x + 1, y) - hgt(x - 1, y); var gy = hgt(x, y + 1) - hgt(x, y - 1)
            if (sp > 0) { gx += 0.15f * sin(TAU * (y / wave + sp * ctx.t)); gy += 0.15f * cos(TAU * (x / wave + sp * ctx.t)) }
            val jx = if (frost > 0f) (hash01(x, y, 3) - 0.5f) * 2f * frost else 0f
            val jy = if (frost > 0f) (hash01(x, y, 5) - 0.5f) * 2f * frost else 0f
            val v = Px.sample(src, w, h, x + 0.5f - gx * refr + jx, y + 0.5f - gy * refr + jy)
            val base = if (Px.a(v) == 0) src[i] else v
            val tinted = Px.lerp(base, Px.withAlpha(tint, 255), Color.alpha(tint) / 255f)
            // a bright spec where the bevel faces up-left
            val spec = (-(gx + gy) * 0.8f).coerceIn(0f, 1f)
            val lit = Px.lerp(tinted, 0xFFFFFFFF.toInt(), spec * 0.6f)
            dst[i] = Px.withAlpha(lit, (al * (1f - clear * 0.65f) + spec * 80).roundToInt().coerceAtMost(255))
        }
    }
}

/** Light direction (unit vector pointing from the light toward the element) from an angle or the anchor. */
private fun Effects.lightDir(m: VisualMod, ctx: ModContext, deg: Float): PointF {
    if (m.anchor.mode != AnchorMode.DEFAULT) ctx.anchor(m.anchor)?.let { l ->
        val dx = ctx.center.x - l.x; val dy = ctx.center.y - l.y
        val d = hypot(dx, dy)
        if (d > 0.5f) return PointF(dx / d, dy / d)
    }
    val r = Math.toRadians(deg.toDouble())
    return PointF(-cos(r).toFloat(), -sin(r).toFloat())
}

fun Effects.innerGlow(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val r = max(1f, m.p("radius") * 0.08f * ctx.unit)
    val shadow = m.i("kind") == 1
    val col = m.c("color")
    val sp = m.i("speed")
    val amt = m.p("amount") * (if (sp == 0) 1f else 0.55f + 0.45f * cos(TAU * sp * ctx.t))
    val L = lightDir(m, ctx, m.p("angle"))
    val inner = m.c("color2")
    val blend = m.p("gradient") > 0.5f
    return pixelOp(ctx, c) { src, dst ->
        if (!shadow) {
            val d = Px.distance(src, w, h, cap = r)
            for (i in src.indices) {
                val al = Px.a(src[i]); if (al == 0) continue
                val k = (1f - d[i] / r).coerceIn(0f, 1f)
                // from the second color deep inside to the first at the edge
                val cc = if (blend) Px.lerp(inner, col, k) else col
                dst[i] = Px.withAlpha(cc, (al * k * k * amt * Color.alpha(col) / 255f).roundToInt())
            }
        } else {
            // the outside, moved along the light, blurred: shadow falling in from the lit edge
            val off = r * 0.6f
            val ox = (L.x * off).roundToInt(); val oy = (L.y * off).roundToInt()
            val out = FloatArray(src.size) { i ->
                val x = i % w; val y = i / w
                1f - Px.a(Px.at(src, w, h, x - ox, y - oy)) / 255f
            }
            val bl = Px.blur(out, w, h, max(1, (r / 3).roundToInt()))
            for (i in src.indices) {
                val al = Px.a(src[i]); if (al == 0) continue
                dst[i] = Px.withAlpha(col, (al * bl[i].coerceIn(0f, 1f) * amt * Color.alpha(col) / 255f).roundToInt())
            }
        }
    }
}

fun Effects.rimLight(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val width = max(1f, m.p("width") * 0.05f * ctx.unit)
    val col = m.c("color")
    val L = lightDir(m, ctx, m.p("angle") + 360f * m.i("speed") * ctx.t)
    val amt = m.p("amount")
    val back = m.p("back")
    val col2 = m.c("color2")
    return pixelOp(ctx, c) { src, dst ->
        val d = Px.distance(src, w, h, cap = width * 3)
        val sm = Px.blur(d, w, h, 1)
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            val al = Px.a(src[i]); if (al == 0 || d[i] > width) continue
            // the outward normal points down the distance's slope
            val nx = sm[i - 1] - sm[i + 1]; val ny = sm[i - w] - sm[i + w]
            val nl = hypot(nx, ny)
            if (nl < 1e-4f) continue
            val lit = -(nx * L.x + ny * L.y) / nl
            val facing = lit.coerceIn(0f, 1f)
            val rim = (1f - d[i] / width).coerceIn(0f, 1f)
            // the sides turned away from the light get the second one
            val behind = if (back > 0f) (-lit).coerceIn(0f, 1f) * back else 0f
            dst[i] = if (behind > 0f) Px.withAlpha(col2, (al * behind * rim * amt).roundToInt()) else Px.withAlpha(col, (al * facing * rim * amt).roundToInt())
        }
    }
}

fun Effects.extrude(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val depth = m.p("depth") * 0.1f * ctx.unit
    if (depth < 1f) return Effects.Out.NONE
    val ang = Math.toRadians((m.p("angle") + 360f * m.i("speed") * ctx.t).toDouble())
    val dx = cos(ang).toFloat(); val dy = sin(ang).toFloat()
    val n = depth.roundToInt().coerceIn(2, 80)
    val side = m.c("color")
    val shade = m.p("shade")
    val far = m.c("end")
    val farA = Color.alpha(far) / 255f
    val twist = m.p("twist") * 30f
    val taper = m.p("taper")
    val mat = Matrix()
    for (i in n downTo 1) {
        val k = i / n.toFloat()
        val dk = 1f - shade * 0.7f * k
        var sa = Color.alpha(side) / 255f
        var sideC = side
        if (farA > 0f) {
            // the side goes over into the back color (which may be all the color there is)
            val q = k * farA
            sideC = if (sa <= 0f) far else Px.lerp(side, far, q)
            sa = if (sa <= 0f) q else sa + (1f - sa) * q
        }
        val cm = ColorMatrix(floatArrayOf(
            dk * (1 - sa), 0f, 0f, 0f, Color.red(sideC) * sa * dk,
            0f, dk * (1 - sa), 0f, 0f, Color.green(sideC) * sa * dk,
            0f, 0f, dk * (1 - sa), 0f, Color.blue(sideC) * sa * dk,
            0f, 0f, 0f, 1f, 0f,
        ))
        paint.reset(); paint.isFilterBitmap = true
        paint.colorFilter = ColorMatrixColorFilter(cm)
        mat.reset()
        if (taper > 0f) { val s = 1f - taper * 0.6f * k; mat.postScale(s, s, ctx.center.x, ctx.center.y) }
        if (twist != 0f) mat.postRotate(twist * k, ctx.center.x, ctx.center.y)
        mat.postTranslate(dx * depth * k, dy * depth * k)
        ctx.layer.draw(c, mat, paint)
    }
    paint.colorFilter = null
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.longShadow(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val len = m.p("length") * 0.6f * ctx.unit
    if (len < 1f) return Effects.Out.NONE
    val ang = Math.toRadians(m.p("angle").toDouble())
    val dx = cos(ang).toFloat(); val dy = sin(ang).toFloat()
    val mask = alphaMask(ctx.layer, 0f)
    val col = m.c("color")
    val n = (len / 1.5f).roundToInt().coerceIn(2, 160)
    val fade = m.p("fade") > 0.5f
    val far = m.c("end")
    val farA = Color.alpha(far) / 255f
    for (i in n downTo 1) {
        val k = i / n.toFloat()
        val a = m.p("amount") * (if (fade) 1f - k else 1f)
        // each step on its own: the sum would darken where steps overlap, so steps are drawn opaque…
        val cc = if (farA > 0f) Px.lerp(col, Px.withAlpha(far, Color.alpha(col)), k * farA) else col
        drawTinted(c, mask, dx * len * k, dy * len * k, cc, (255 * a.coerceIn(0f, 1f)).roundToInt())
    }
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.paperSticker(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val u = ctx.unit
    val border = m.p("border") * 0.03f * u
    val col = m.c("color")
    val sp = m.i("speed")
    val flutter = if (sp == 0) 0f else sin(TAU * sp * ctx.t)
    c.save()
    if (sp != 0) c.skew(0.03f * flutter, 0f)
    // the lift shadow, then the white border (rings of the outline), then the picture
    val lift = m.p("lift")
    if (lift > 0f) {
        val sm = alphaMask(ctx.layer, (0.01f + 0.03f * lift) * u + border)
        val off = (0.008f + 0.02f * lift) * u * (1f + 0.3f * flutter)
        val from = m.p("shadowAngle")
        val sa = Math.toRadians(from.toDouble())
        val sdx = if (from == 90f) 0f else off * cos(sa).toFloat()
        val sdy = if (from == 90f) off else off * sin(sa).toFloat()
        drawTinted(c, sm, sdx, sdy, m.c("shadow"), (120 * lift).roundToInt())
    }
    if (border >= 0.5f) {
        val al = alphaMask(ctx.layer, 0f)
        val rings = if (border > 6f) 3 else if (border > 2.5f) 2 else 1
        for (ring in 1..rings) {
            val rr = border * ring / rings
            val steps = (8 + rr * 2).toInt().coerceIn(8, 32)
            for (k in 0 until steps) {
                val a = TAU * k / steps
                drawTinted(c, al, rr * cos(a), rr * sin(a), col, Color.alpha(col))
            }
        }
        drawTinted(c, al, 0f, 0f, col, Color.alpha(col))
    }
    ctx.layer.draw(c, 0f, 0f, null)
    // paper grain over everything drawn so far (kept inside its shape)
    val grain = m.p("grain")
    if (grain > 0f) {
        val tile = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val px = IntArray(64 * 64) { i -> val v = (hash01(i, 0, 23) * 255).roundToInt(); Color.argb((grain * 70).roundToInt(), v, v, v) }
        tile.setPixels(px, 0, 64, 0, 0, 64, 64)
        paint.reset()
        paint.shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        paint.blendMode = BlendMode.SRC_ATOP
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null; paint.blendMode = null
    }
    c.restore()
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.peelCorner(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val b = ctx.bounds
    val sp = m.i("speed")
    val k = m.p("amount") * (if (sp == 0) 1f else 0.5f - 0.5f * cos(TAU * sp * ctx.t))
    if (k < 0.01f) { ctx.layer.draw(c, 0f, 0f, null); return Effects.Out.DRAWN }
    val corner = m.i("corner")
    val cx = if (corner % 2 == 0) b.left else b.right
    val cy = if (corner < 2) b.top else b.bottom
    // the fold line: perpendicular to the corner's diagonal, at distance d from the corner
    val ox = if (corner % 2 == 0) 1f else -1f; val oy = if (corner < 2) 1f else -1f
    val d = k * min(b.width(), b.height()) * 0.9f
    val p1 = PointF(cx + ox * d * 2, cy); val p2 = PointF(cx, cy + oy * d * 2)
    val tri = Path().apply { moveTo(cx, cy); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); close() }
    // everything but the peeled triangle
    c.save()
    val rest = Path().apply { addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW); op(tri, Path.Op.DIFFERENCE) }
    c.clipPath(rest)
    ctx.layer.draw(c, 0f, 0f, null)
    c.restore()
    // the flap: the triangle mirrored over the fold line, in the back color with a soft shade
    val fx = p2.x - p1.x; val fy = p2.y - p1.y
    val len = hypot(fx, fy)
    val ux = fx / len; val uy = fy / len
    val refl = Matrix().apply {
        // reflection across the line through p1 with direction u
        setValues(floatArrayOf(ux * ux - uy * uy, 2 * ux * uy, 0f, 2 * ux * uy, uy * uy - ux * ux, 0f, 0f, 0f, 1f))
        preTranslate(-p1.x, -p1.y); postTranslate(p1.x, p1.y)
    }
    c.save()
    c.concat(refl)
    c.clipPath(tri)
    val mask = alphaMask(ctx.layer, 0f)
    drawTinted(c, mask, 0f, 0f, m.c("back"), 255)
    c.restore()
    // shade along the fold
    val mid = PointF((p1.x + p2.x) / 2, (p1.y + p2.y) / 2)
    val nx = -ox * 0.7071f; val ny = -oy * 0.7071f
    val flap = Path(tri).apply { transform(refl) }
    paint.reset(); paint.isAntiAlias = true
    val dark = (0x55 * m.p("shade")).roundToInt().coerceIn(0, 255) shl 24
    paint.shader = LinearGradient(mid.x, mid.y, mid.x + nx * d * 1.4f, mid.y + ny * d * 1.4f, dark, 0x00000000, Shader.TileMode.CLAMP)
    c.save(); c.clipPath(flap)
    paint.blendMode = BlendMode.SRC_ATOP
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    c.restore()
    paint.shader = null; paint.blendMode = null
    return Effects.Out.DRAWN_NO_CLIP
}
