package com.subspace.stickerlab.anim

import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.subspace.stickerlab.data.ColorSpec
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ParamPick
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Outlines that run along the element's real edge, however it is bent ([Contours]): what is on them keeps its size and
 * its distance everywhere, also around holes and in every corner. All sizes are shares of the element's own size
 * ([size4]). Moving ones go by whole units ([Beads]) or whole rounds, so the loop has no seam.
 */

/** Settings every one of them has: how far out it lies ([away] at first), how rounded off, whether around holes, before or behind the element. */
private fun GenReg.edgeTail(away: Float, soft: Float, behind: Boolean) = listOf(
    f("away", "Distance", -1f, 1f, away, TrackHint.WIDTH), f("smooth", "Rounded off", 0f, 1f, soft, TrackHint.SOFTNESS),
    b("holes", "Around holes too", true), ch("layer", "Drawn", if (behind) 1 else 0, "In front", "Behind the element"),
)

private fun GenReg.edge(
    type: EffectType, label: String, about: String, params: List<ParamSpec>, colors: List<ColorSpec>, away: Float = 0.1f, soft: Float = 0.12f, behind: Boolean = false, text: String? = null,
    /** How far out (px) the middle of what is drawn lies when Distance is 0. */
    lies: Gx.() -> Float = { 0f }, f: Gx.(c: Canvas, p: Paint, l: Contour, index: Int) -> Unit,
) = fx(
    type, label, EffectGroup.LIGHT, about, params + edgeTail(away, soft, behind),
    draw { c, p ->
        val e = size4; val all = contours(lies() + p("away") * 0.2f * e, p("smooth") * 0.12f * e, i("holes") == 1)
        all.forEachIndexed { i, l -> f(c, p, l, i) }
        val under = i("layer") == 1
        if (under && all.isNotEmpty()) ctx.layer.draw(c, 0f, 0f, null)
        all.isNotEmpty()
    },
    colors = colors, blend = ModBlend.OVER, clip = false, text = text,
)

private fun deg(o: FloatArray) = (atan2(o[3], o[2]) * 180f / PI.toFloat())

/** What is drawn by [f] at unit [q] of [b], around 0,0: +x runs along the edge, −y points away from the element. */
private inline fun at(c: Canvas, l: Contour, d: Float, o: FloatArray, turned: Boolean = true, f: () -> Unit) {
    l.at(d, o)
    val n = c.save(); c.translate(o[0], o[1]); if (turned) c.rotate(deg(o))
    f(); c.restoreToCount(n)
}

/** A closed strip along [l], [half] px to each side of [off] (−1 … 1 across), with [tex] laid along it: [times] of it, moved by [move] of them. */
private fun strip(c: Canvas, l: Contour, tex: android.graphics.Bitmap, half: Float, times: Float, move: Float, color: (Float) -> Int, taper: (Float) -> Float = { 1f }) {
    val n = ceil(l.len / max(2f, half * 0.35f)).toInt().coerceIn(24, 1200); val o = FloatArray(4)
    val v = FloatArray((n + 1) * 4); val uv = FloatArray((n + 1) * 4); val cs = IntArray((n + 1) * 2); val ix = ShortArray(n * 6)
    for (i in 0..n) {
        val f = i / n.toFloat(); l.at(f * l.len, o); val h = half * taper(f); val k = i * 4
        v[k] = o[0] + o[3] * h; v[k + 1] = o[1] - o[2] * h; v[k + 2] = o[0] - o[3] * h; v[k + 3] = o[1] + o[2] * h
        val u = (f * times - move) * tex.width
        uv[k] = u; uv[k + 1] = 0.5f; uv[k + 2] = u; uv[k + 3] = tex.height - 0.5f
        cs[i * 2] = color(f); cs[i * 2 + 1] = cs[i * 2]
    }
    for (i in 0 until n) {
        val b = i * 2; val k = i * 6
        ix[k] = b.toShort(); ix[k + 1] = (b + 1).toShort(); ix[k + 2] = (b + 2).toShort(); ix[k + 3] = (b + 1).toShort(); ix[k + 4] = (b + 3).toShort(); ix[k + 5] = (b + 2).toShort()
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    paint.shader = BitmapShader(tex, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP)
    c.drawVertices(Canvas.VertexMode.TRIANGLES, v.size, v, 0, uv, 0, cs, 0, ix, 0, ix.size, paint)
}

/** A tail along [l] from [d] on for [long] px, [half] px to each side at its head: thinner and fainter toward its end, solid up to [core] of its width. */
private fun tail(c: Canvas, l: Contour, d: Float, long: Float, half: Float, color: Int, core: Float) {
    val n = ceil(abs(long) / 3f).toInt().coerceIn(12, 500); val o = FloatArray(4); val v = FloatArray((n + 1) * 8); val cs = IntArray((n + 1) * 4); val ix = ShortArray(n * 18)
    for (i in 0..n) {
        val f = 1f - i / n.toFloat(); l.at(d + long * i / n, o); val h = half * (0.15f + 0.85f * f); val a = f * f
        val solid = ((color ushr 24) * a).toInt().coerceIn(0, 255) shl 24 or (color and 0xFFFFFF)
        for (q in 0..3) {
            val z = h * (when (q) { 0 -> -1f; 1 -> -core; 2 -> core; else -> 1f }); v[i * 8 + q * 2] = o[0] + o[3] * z; v[i * 8 + q * 2 + 1] = o[1] - o[2] * z
            cs[i * 4 + q] = if (q == 1 || q == 2) solid else color and 0xFFFFFF
        }
        if (i < n) for (q in 0..2) { val b = i * 4 + q; val k = i * 18 + q * 6; ix[k] = b.toShort(); ix[k + 1] = (b + 1).toShort(); ix[k + 2] = (b + 4).toShort(); ix[k + 3] = (b + 1).toShort(); ix[k + 4] = (b + 5).toShort(); ix[k + 5] = (b + 4).toShort() }
    }
    c.drawVertices(Canvas.VertexMode.TRIANGLES, v.size, v, 0, null, 0, cs, 0, ix, 0, ix.size, Paint(Paint.ANTI_ALIAS_FLAG))
}

/** The colors of units: one, two in turn, a run from the first to the second and back, or the rainbow. */
private val COLORED = arrayOf("One color", "Two in turn", "First to second", "Rainbow")
private fun Gx.tone(kind: Int, q: Int, f: Float): Int = when (kind) {
    1 -> if (q % 2 == 0) col("color") else col("color2")
    2 -> mix(col("color"), col("color2"), 0.5f - 0.5f * cos(TAU * f))
    3 -> fromHsv(f, 0.75f, 1f, A(col("color")))
    else -> col("color")
}

internal fun GenReg.edgeLineFx() {
    val two = arrayOf(col("color", "Color", 0xFFFFFFFF), col("color2", "Second color", 0xFFFF5C8A))
    edge(
        EffectType.EDGE_SHAPES, "Shapes along the edge", "Hearts, stars or any particle shape in a row along the element's real outline, turning, bobbing or running around it.",
        listOf(
            ch("shape", "Shape", 1, "Dot", "Heart", "Star", "Diamond", "Square", "Triangle"), size("Shape size", 0.35f), f("spacing", "Spacing", 0f, 3f, 0.4f, TrackHint.WIDTH),
            speed("Runs round", -8, 8, 1), ch("face", "They stand", 0, "Along the edge", "Upright", "Any way"), ang("turn", "Turned", 0f), n("spin", "Spin / loop", -4, 4, 0),
            f("bob", "Bobbing", 0f, 2f, 0f, TrackHint.HEIGHT), f("pulse", "Pulsing", 0f, 1f, 0f, TrackHint.HEIGHT), f("mixed", "Big and small", 0f, 1f, 0f, TrackHint.WIDTH),
            n("rows", "Rows", 1, 4, 1, TrackHint.PLAIN), ch("colors", "Colors", 0, *COLORED), f("line", "Dark edge", 0f, 1f, 0f, TrackHint.WIDTH), seed(),
        ).map { if (it.key == "shape") it.copy(pick = ParamPick.SHAPE, wide = true) else it },
        listOf(two[1].copy(key = "color", label = "Color"), col("color2", "Second color", 0xFFFFFFFF), col("edge", "Edge color", 0xFF2B1B2B)),
        lies = { (0.01f + p("size") * 0.07f) * size4 },
    ) { c, p, l, _ ->
        val r = (0.01f + p("size") * 0.07f) * size4; val k = i("shape"); val own = ParamPick.of(p("shape")); val path = Path(); val o = FloatArray(4); val face = i("face"); val kind = i("colors")
        if (own != null) OwnShape.path(path, own, 0f, 0f, r * 1.1f) else when (k) {
            1 -> heart(path, 0f, 0f, r); 2 -> star(path, 0f, 0f, r * 1.1f)
            3 -> { path.moveTo(0f, -r); path.lineTo(r * 0.75f, 0f); path.lineTo(0f, r); path.lineTo(-r * 0.75f, 0f); path.close() }
            4 -> path.addRect(-r * 0.8f, -r * 0.8f, r * 0.8f, r * 0.8f, Path.Direction.CW)
            5 -> { path.moveTo(0f, -r); path.lineTo(r * 0.95f, r * 0.7f); path.lineTo(-r * 0.95f, r * 0.7f); path.close() }
            else -> path.addCircle(0f, 0f, r * 0.8f, Path.Direction.CW)
        }
        for (row in 0 until i("rows")) {
            val b = Beads(l.len, 2f * r * (1f + p("spacing")), if (row % 2 == 0) sp else -sp, t)
            for (q in 0 until b.n) at(c, l, b.at(q) + row * b.gap * 0.5f, o, false) {
                val id = b.id(q) + row * 50; val h = hash(id, 1)
                val s = (1f - p("mixed") * 0.7f * (if (q % 2 == 0) 0f else 0.4f + 0.6f * h)) * (1f - p("pulse") * 0.6f * (0.5f + 0.5f * sin(TAU * (2 * t + h))))
                val up = row * r * 2.1f + p("bob") * r * (0.5f + 0.5f * sin(TAU * (2 * t + b.id(q) / b.m.toFloat())))
                c.translate(o[3] * up, -o[2] * up)
                c.rotate((when (face) { 0 -> deg(o); 2 -> h * 360f; else -> 0f }) + p("turn") + 360f * i("spin") * t)
                c.scale(s, s)
                val cc = tone(kind, q, b.at(q) / l.len)
                if (p("line") > 0f) { stroke(p, col("edge"), r * p("line") * 0.7f); c.drawPath(path, p) }
                fill(p, cc); c.drawPath(path, p)
            }
        }
    }
    edge(
        EffectType.EDGE_TRAIL, "Line along the edge", "Any of the particles' lines and trails laid along the element's outline: ropes, smoke, chains, brush strokes, flowing round it.",
        listOf(
            ch("look", "Line look", 1, "Glow", "Dashes", "Waves").copy(pick = ParamPick.TRAIL), size("Width", 0.4f), n("times", "Repeats", 1, 40, 16, TrackHint.PLAIN),
            speed("Runs round", -12, 12, 2), f("taper", "Thin and thick", 0f, 1f, 0f, TrackHint.WIDTH), n("waves", "Swellings", 1, 8, 2, TrackHint.PLAIN).shownWhen { it("taper") > 0f },
            ch("colors", "Colors", 0, COLORED[0], COLORED[2], COLORED[3]), n("hue", "Colors run round", -4, 4, 0).shownWhen { it("colors") > 0.5f }, f("glow", "Glow", 0f, 1f, 0f, TrackHint.OPACITY),
        ),
        listOf(col("color", "Color", 0xFF35E0FF), col("color2", "Second color", 0xFFB45CFF)), away = 0.12f,
    ) { c, p, l, _ ->
        val half = (0.008f + p("size") * 0.09f) * size4; val own = ParamPick.of(p("look")); val times = i("times").toFloat() * max(0.15f, l.len / (size4 * 3f)); val n = max(1, times.roundToInt())
        val colors = i("colors"); val hue = i("hue") * t; val tp = p("taper"); val w = i("waves")
        val tone = { f: Float -> val g = fr(f - hue); if (colors == 0) col("color") else tone(colors + 1, 0, g) }
        val thick = { f: Float -> 1f - tp * 0.85f * (0.5f + 0.5f * cos(TAU * w * f)) }
        if (p("glow") > 0f) {
            stroke(p, fade(col("color"), 0.7f * p("glow")), half); p.maskFilter = BlurMaskFilter(max(1f, half * 1.4f), BlurMaskFilter.Blur.NORMAL)
            val all = Path(); l.addTo(all); c.drawPath(all, p); p.maskFilter = null
        }
        strip(c, l, if (own != null) TrailTextures.bitmap(own) else ownLine(i("look")), half, n.toFloat(), fr(sp * t), tone, thick)
    }
    edge(
        EffectType.EDGE_TEXT, "Text along the edge", "Your words written around the element along its outline, once or over and over, running round it.",
        listOf(
            size("Letter size", 0.35f), ch("fit", "Repeats", 0, "As often as it fits", "Once", "Once, spread out"), f("gap", "Space between", 0f, 4f, 1f, TrackHint.WIDTH), f("tight", "Letter spacing", -0.1f, 0.6f, 0.03f, TrackHint.WIDTH),
            speed("Rounds / loop", -3, 3, 0), n("shift", "Moves by one / loop", -8, 8, 1), b("inward", "Read from inside", false), b("bold", "Bold", true),
            f("line", "Outline", 0f, 1f, 0.5f, TrackHint.WIDTH), f("wave", "Waving", 0f, 1f, 0f, TrackHint.HEIGHT),
        ),
        listOf(col("color", "Letters", 0xFFFFFFFF), col("edge", "Outline", 0xFF14141C)), away = 0.12f, soft = 0.3f, text = "STICKER ★",
    ) { c, p, l, _ ->
        val s = (0.03f + p("size") * 0.16f) * size4; val words = m.text.replace('\n', ' ').ifBlank { return@edge }; val o = FloatArray(4)
        fill(p, col("color")); p.textSize = s; p.typeface = if (i("bold") == 1) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
        val list = ArrayList<String>(); var at0 = 0
        // (letters with their marks together: emoji, accents)
        val br = java.text.BreakIterator.getCharacterInstance().also { it.setText(words) }
        while (br.next() != java.text.BreakIterator.DONE) { list += words.substring(at0, br.current()); at0 = br.current() }
        val ws = FloatArray(list.size) { p.measureText(list[it]) + p("tight") * s }; val whole = ws.sum(); val once = whole + p("gap") * s * 0.5f
        val fit = i("fit"); val n = if (fit == 0) max(1, (l.len / once).roundToInt()) else 1; val room = l.len / n
        // squeezed or spread so that it closes; one alone keeps its spacing unless it is too long
        val k = if (fit == 0) room / once else if (fit == 2) room / once else min(1f, room / once)
        val dirs = if (i("inward") == 1) -1f else 1f; val run = sp * t * l.len + (if (fit == 0) i("shift") * t * room else 0f); val mid = -(p.ascent() + p.descent()) / 2f
        for (r in 0 until n) {
            var d = if (fit == 0) 0f else -once * k / 2f
            for (j in list.indices) {
                val here = r * room + run + dirs * (d + ws[j] * k / 2f); d += ws[j] * k
                if (list[j].isBlank()) continue
                at(c, l, here, o) {
                    if (dirs < 0f) c.rotate(180f)
                    c.translate(-(ws[j] - p("tight") * s) / 2f, mid + p("wave") * s * 0.35f * sin(TAU * (2 * t + j / list.size.toFloat())))
                    if (p("line") > 0f) { p.style = Paint.Style.STROKE; p.strokeJoin = Paint.Join.ROUND; p.strokeWidth = s * 0.3f * p("line"); p.color = col("edge"); c.drawText(list[j], 0f, 0f, p) }
                    p.style = Paint.Style.FILL; p.color = col("color"); c.drawText(list[j], 0f, 0f, p)
                }
            }
        }
    }
    edge(
        EffectType.EDGE_ROPE, "Twisted rope edge", "A thick twisted rope laid around the element, its strands shaded and running along.",
        listOf(size("Thickness", 0.4f), f("twist", "Twist length", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("slant", "Slant", 0f, 2f, 1f, TrackHint.ANGLE, "×%.2f"), speed("Turns", -8, 8, 0), b("two", "Two strands' colors", false), f("shade", "Shading", 0f, 1f, 0.6f, TrackHint.OPACITY), f("fray", "Loose threads", 0f, 1f, 0.25f, TrackHint.NOISE), seed()),
        listOf(col("color", "Rope", 0xFFD9A860), col("color2", "Second strand", 0xFFF3E3C2), col("edge", "Between strands", 0xFF5A3A1C)), away = 0.08f, soft = 0.2f,
    ) { c, p, l, _ ->
        val r = (0.012f + p("size") * 0.05f) * size4; val b = Beads(l.len, r * 1.5f * p("twist"), sp, t); val o = FloatArray(4); val path = Path(); val sl = p("slant") * r * 1.1f; val g = b.gap
        val all = Path(); l.addTo(all); stroke(p, col("edge"), r * 2.15f); c.drawPath(all, p)
        for (q in 0 until b.n) at(c, l, b.at(q), o) {
            val base = if (i("two") == 1 && q % 2 == 1) col("color2") else col("color")
            path.reset(); path.moveTo(-g * 0.55f - sl * 0.5f, r); path.cubicTo(-g * 0.2f - sl * 0.6f, r * 0.2f, -g * 0.7f + sl * 0.5f, -r * 0.4f, -g * 0.35f + sl * 0.5f, -r)
            path.lineTo(g * 0.45f + sl * 0.5f, -r); path.cubicTo(g * 0.2f + sl * 0.6f, -r * 0.2f, g * 0.7f - sl * 0.5f, r * 0.4f, g * 0.35f - sl * 0.5f, r); path.close()
            p.reset(); p.isAntiAlias = true
            val sh = p("shade"); p.shader = android.graphics.LinearGradient(0f, -r, 0f, r, intArrayOf(mix(base, -1, 0.35f * sh), base, mix(base, 0xFF000000.toInt(), 0.55f * sh)), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
            c.drawPath(path, p); p.shader = null
            stroke(p, fade(col("edge"), 0.8f), max(0.7f, r * 0.12f)); c.drawPath(path, p)
            if (hash(b.id(q), 5) < p("fray") * 0.6f) { val s = if (hash(b.id(q), 6) < 0.5f) -1f else 1f; stroke(p, base, max(0.7f, r * 0.1f)); path.reset(); path.moveTo(0f, s * r * 0.9f); path.quadTo(g * 0.4f, s * r * 1.5f, g * (0.5f + hash(b.id(q), 7)), s * r * 1.6f); c.drawPath(path, p) }
        }
    }
    edge(
        EffectType.EDGE_VINE, "Vine edge", "A green vine winds along the outline with leaves and little flowers, swaying or growing around the element.",
        listOf(size("Leaf size", 0.45f), f("dense", "Density", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("wind", "Winding", 0f, 1f, 0.5f, TrackHint.HEIGHT), f("flowers", "Flowers", 0f, 1f, 0.35f, TrackHint.OPACITY), speed("Sways / loop", 0, 6, 1), ch("grow", "Grows", 0, "All there", "Grows round and wilts", "Grows round and stays"), f("fall", "Leaf droop", -1f, 1f, 0f, TrackHint.ANGLE), seed()),
        listOf(col("color", "Leaves", 0xFF4FAE4B), col("color2", "Leaf shade", 0xFF2F7A3A), col("flower", "Flowers", 0xFFFF9CC2), col("heart", "Flower middle", 0xFFFFD34D)), away = 0.05f, soft = 0.2f,
    ) { c, p, l, index ->
        val r = (0.018f + p("size") * 0.07f) * size4; val b = Beads(l.len, r * 1.5f / p("dense"), 0, 0f); val o = FloatArray(4); val path = Path(); val g = i("grow")
        val grown = when (g) { 1 -> 0.5f - 0.5f * cos(TAU * t); 2 -> cl(fr(t) * 1.35f); else -> 1f } * 1.08f
        val waves = b.n / 2; val amp = r * 0.55f * p("wind"); val end = l.len * min(1f, grown)
        // the stem
        val steps = max(8, (end / max(2f, r * 0.2f)).toInt())
        for (k in 0..steps) { val d = end * k / steps; l.at(d, o); val off = amp * sin(TAU * waves * d / l.len); val x = o[0] + o[3] * off; val y = o[1] - o[2] * off; if (k == 0) path.moveTo(x, y) else path.lineTo(x, y) }
        stroke(p, col("color2"), max(1f, r * 0.16f)); c.drawPath(path, p)
        for (q in 0 until b.n) {
            val d = b.at(q); val s0 = sm(d / l.len, d / l.len + 0.08f, grown); if (s0 <= 0.02f) continue
            at(c, l, d, o) {
                val h = hash(q, 2, index); val side = if (q % 2 == 0) -1f else 1f
                c.translate(0f, -amp * sin(TAU * waves * d / l.len)); c.scale(s0, s0)
                val sway = 9f * osc(sp, h)
                if (hash(q, 3, index) < p("flowers") * 0.55f) {
                    c.translate(0f, side * r * 0.25f); c.rotate(sway * 2f + h * 72f); fill(p, col("flower"))
                    for (k in 0 until 5) { val a = TAU * k / 5f; c.drawCircle(cos(a) * r * 0.36f, sin(a) * r * 0.36f, r * 0.28f, p) }
                    fill(p, col("heart")); c.drawCircle(0f, 0f, r * 0.2f, p)
                } else {
                    c.rotate(side * (52f + 18f * h) + sway); if (p("fall") != 0f) c.rotate(p("fall") * 50f * side)
                    val z = r * (0.8f + 0.45f * h); path.reset(); path.moveTo(0f, 0f); path.cubicTo(z * 0.3f, -z * 0.55f, z * 0.9f, -z * 0.4f, z * 1.25f, 0f); path.cubicTo(z * 0.9f, z * 0.4f, z * 0.3f, z * 0.55f, 0f, 0f)
                    fill(p, mix(col("color"), col("color2"), h * 0.6f)); c.drawPath(path, p); stroke(p, fade(col("color2"), 0.8f), max(0.6f, z * 0.06f)); c.drawLine(z * 0.1f, 0f, z * 0.95f, 0f, p)
                }
            }
        }
    }
    edge(
        EffectType.EDGE_ARCS, "Crackling edge", "Jagged electric arcs jump along the element's outline and flicker.",
        listOf(amount("Jaggedness", 0.5f), size("Thickness", 0.35f), n("arcs", "Arcs", 1, 24, 7, TrackHint.PLAIN), f("long", "Arc length", 0.05f, 1f, 0.45f, TrackHint.WIDTH), speed("Changes / loop", 1, 24, 10), f("fork", "Side sparks", 0f, 1f, 0.5f, TrackHint.NOISE), f("glow", "Glow", 0f, 1f, 0.7f, TrackHint.OPACITY), b("base", "A line all around", false), seed()),
        listOf(col("color", "Core", 0xFFFFFFFF), col("color2", "Glow", 0xFF4FB4FF)), away = 0.05f, soft = 0.15f,
    ) { c, p, l, index ->
        val e = size4; val st = step(n) % n; val w = max(0.8f, (0.003f + p("size") * 0.012f) * e); val jag = p("amount") * 0.09f * e; val o = FloatArray(4); val path = Path(); val side = Path()
        val na = max(1, (i("arcs") * l.len / (e * 3f)).roundToInt())
        if (i("base") == 1) l.addTo(path)
        for (a in 0 until na) {
            val d0 = (a + hash(st, a, index * 7 + 1)) / na * l.len; val long = l.len / na * (0.4f + 1.2f * hash(st, a, 2)) * p("long") * 1.6f; val k = max(3, (long / (e * 0.03f)).toInt())
            for (q in 0..k) {
                l.at(d0 + long * q / k, o); val env = sin(PIF * q / k); val off = jag * env * (hash(st * 31 + a, q, 3) * 1.6f - 0.35f)
                val x = o[0] + o[3] * off; val y = o[1] - o[2] * off
                if (q == 0) path.moveTo(x, y) else path.lineTo(x, y)
                if (q in 1 until k && hash(st * 31 + a, q, 4) < p("fork") * 0.35f) { side.moveTo(x, y); val z = jag * (0.6f + hash(st, q, 5)); val u = (hash(st, q, 6) - 0.5f) * z; side.lineTo(x + o[3] * z * 0.5f + o[2] * u, y - o[2] * z * 0.5f + o[3] * u); side.lineTo(x + o[3] * z + o[2] * u * 0.4f, y - o[2] * z + o[3] * u * 0.4f) }
            }
        }
        if (p("glow") > 0f) { stroke(p, fade(col("color2"), p("glow")), w * 4f); p.maskFilter = BlurMaskFilter(max(1f, w * 3f), BlurMaskFilter.Blur.NORMAL); c.drawPath(path, p); c.drawPath(side, p) }
        stroke(p, col("color2"), w * 2f); c.drawPath(path, p); stroke(p, col("color2"), w); c.drawPath(side, p)
        stroke(p, col("color"), w); c.drawPath(path, p)
    }
    edge(
        EffectType.EDGE_FUR, "Fur edge", "Hair or grass grows out of the outline all around and moves in the wind.",
        listOf(size("Length", 0.45f), f("dense", "Density", 0.3f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), f("thick", "Thickness", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), speed("Wind / loop", 0, 6, 1), f("wind", "Wind strength", 0f, 1f, 0.4f, TrackHint.HEIGHT), f("comb", "Combed", -1f, 1f, 0.25f, TrackHint.ANGLE), f("mess", "Messy", 0f, 1f, 0.4f, TrackHint.NOISE), f("fall", "Hangs down", 0f, 1f, 0f, TrackHint.WIDTH), n("rows", "Layers", 1, 4, 2, TrackHint.PLAIN), seed()),
        listOf(col("color", "Tips", 0xFFFFC98A), col("color2", "Roots", 0xFF9A5B2E)), away = 0f, soft = 0.05f, behind = true,
    ) { c, p, l, index ->
        val e = size4; val long = (0.02f + p("size") * 0.14f) * e; val th = max(0.8f, 0.006f * e * p("thick")); val o = FloatArray(4); val path = Path(); val rows = i("rows")
        val nh = (l.len / (0.011f * e / p("dense"))).toInt().coerceIn(8, 900); val fall = p("fall") * 0.9f
        for (row in rows - 1 downTo 0) for (k in 0 until nh) {
            val h = hash(k, row, index); val h2 = hash(k, row + 9, index); l.at((k + 0.5f + (h - 0.5f) * 0.9f) / nh * l.len, o)
            val len = long * (1f - 0.35f * row / rows) * (1f - p("mess") * 0.6f * h2)
            val lean = p("comb") + (h - 0.5f) * p("mess") * 1.2f + p("wind") * 0.55f * sin(TAU * (sp * t + 3f * k / nh + h * 0.2f)) * (if (sp == 0) 0f else 1f)
            var dx = o[3] + o[2] * lean; var dy = -o[2] + o[3] * lean; dy += fall * 1.6f
            val m0 = hyp4(dx, dy).coerceAtLeast(0.01f); dx /= m0; dy /= m0
            val tx = o[0] + dx * len; val ty = o[1] + dy * len; val mx = o[0] + (o[3] * 0.6f + dx * 0.4f) * len * 0.5f; val my = o[1] + (-o[2] * 0.6f + dy * 0.4f) * len * 0.5f
            path.reset(); path.moveTo(o[0] - o[2] * th - o[3] * th, o[1] - o[3] * th + o[2] * th); path.quadTo(mx - o[2] * th * 0.6f, my - o[3] * th * 0.6f, tx, ty); path.quadTo(mx + o[2] * th * 0.6f, my + o[3] * th * 0.6f, o[0] + o[2] * th - o[3] * th, o[1] + o[3] * th + o[2] * th); path.close()
            fill(p, mix(col("color2"), col("color"), if (rows == 1) 0.3f + 0.7f * h2 else (1f - row / (rows - 1f)) * 0.75f + 0.25f * h2)); c.drawPath(path, p)
        }
    }
    edge(
        EffectType.EDGE_BURST, "Comic burst edge", "Pointed comic spikes in a flat color stand out behind the element, with a dark line, jumping like a shout.",
        listOf(size("Spike length", 0.45f), f("wide", "Spike width", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("mess", "Uneven", 0f, 1f, 0.5f, TrackHint.NOISE), speed("Jumps / loop", 0, 16, 4), ch("form", "Spikes", 0, "Pointed", "Round", "Bent like flames"), f("line", "Dark line", 0f, 1f, 0.35f, TrackHint.WIDTH), f("inner", "Second layer", 0f, 0.95f, 0.55f, TrackHint.WIDTH), seed()),
        listOf(col("color", "Outside", 0xFFFFD21F), col("color2", "Inside", 0xFFFFF6C2), col("edge", "Line", 0xFF14141C)), away = 0.12f, soft = 0.35f, behind = true,
    ) { c, p, l, index ->
        val e = size4; val long = (0.03f + p("size") * 0.2f) * e; val k = max(5, (l.len / (0.09f * e * p("wide"))).roundToInt()); val st = if (sp == 0) 0 else step(n) % n; val o = FloatArray(4); val form = i("form")
        fun spikes(f: Float): Path { val path = Path()
            for (q in 0 until k) {
                val h = 1f - p("mess") * 0.75f * hash(q, st, index); val g = l.len / k
                l.at(q * g, o); val ax = o[0]; val ay = o[1]; if (q == 0) path.moveTo(ax, ay)
                l.at((q + 0.5f + (hash(q, st, 3) - 0.5f) * 0.4f * p("mess")) * g, o); val z = long * h * f; val x = o[0] + o[3] * z; val y = o[1] - o[2] * z; val tx = o[2]; val ty = o[3]
                l.at((q + 1) * g, o)
                when (form) {
                    1 -> path.cubicTo(ax + (x - ax) * 1f - tx * g * 0.35f, ay + (y - ay) * 1f - ty * g * 0.35f, o[0] + (x - o[0]) + tx * g * 0.35f, o[1] + (y - o[1]) + ty * g * 0.35f, o[0], o[1])
                    2 -> { val bx = x + tx * g * 0.45f; val by = y + ty * g * 0.45f; path.quadTo(ax + (x - ax) * 0.35f, ay + (y - ay) * 0.75f, bx, by); path.quadTo((bx + o[0]) / 2f - tx * g * 0.1f, (by + o[1]) / 2f - ty * g * 0.1f, o[0], o[1]) }
                    else -> { path.lineTo(x, y); path.lineTo(o[0], o[1]) }
                }
            }
            path.close(); return path }
        val outer = spikes(1f)
        if (p("line") > 0f) { stroke(p, col("edge"), p("line") * 0.05f * e); p.strokeJoin = Paint.Join.MITER; p.strokeMiter = 6f; c.drawPath(outer, p) }
        fill(p, col("color")); c.drawPath(outer, p)
        if (p("inner") > 0f) { fill(p, col("color2")); c.drawPath(spikes(p("inner") * 0.8f), p) }
    }
    edge(
        EffectType.EDGE_COMETS, "Comets around the edge", "Bright points race along the outline and pull long fading tails behind them.",
        listOf(size("Thickness", 0.4f), n("count", "Comets", 1, 12, 2, TrackHint.PLAIN), f("tail", "Tail length", 0.05f, 1f, 0.6f, TrackHint.WIDTH), speed("Rounds / loop", -4, 4, 1), f("glow", "Glow", 0f, 1f, 0.6f, TrackHint.OPACITY), f("sparks", "Sparks", 0f, 1f, 0.4f, TrackHint.NOISE), ch("colors", "Colors", 0, *COLORED), b("track", "Faint line all around", false), seed()),
        listOf(col("color", "Color", 0xFF5CE1FF), col("color2", "Second color", 0xFFFF5CD0), col("head", "Head", 0xFFFFFFFF)), away = 0.05f, soft = 0.15f,
    ) { c, p, l, _ ->
        val e = size4; val r = (0.004f + p("size") * 0.025f) * e; val k = i("count"); val o = FloatArray(4); val path = Path(); val way = if (sp < 0) -1f else 1f; val long = l.len / k * p("tail")
        if (i("track") == 1) { l.addTo(path); stroke(p, fade(col("color"), 0.22f), max(0.8f, r * 0.5f)); c.drawPath(path, p) }
        for (q in 0 until k) {
            val head = (q / k.toFloat() + sp * t) * l.len; val cc = tone(i("colors"), q, q / k.toFloat())
            if (p("glow") > 0f) tail(c, l, head, -way * long, r * 5f, fade(cc, 0.4f * p("glow")), 0f)
            tail(c, l, head, -way * long, r * 1.1f, cc, 0.75f)
            for (j in 0 until (p("sparks") * 14f).toInt()) { val f = hash(q, j, 1); l.at(head - way * long * f, o); val z = (hash(q, j, 2) - 0.3f) * r * 8f * f; fill(p, fade(mix(cc, col("head"), 0.5f), (1f - f) * (0.5f + 0.5f * osc(5 + j % 4, hash(q, j, 3))))); c.drawCircle(o[0] + o[3] * z, o[1] - o[2] * z, r * (0.25f + 0.35f * hash(q, j, 4)), p) }
            l.at(head, o); fill(p, col("head")); c.drawCircle(o[0], o[1], r * 1.15f, p)
        }
    }
    edge(
        EffectType.EDGE_PULSE, "Heartbeat edge", "A line around the element with heartbeats running along it, like on a monitor.",
        listOf(amount("Beat height", 0.55f), size("Line width", 0.3f), n("beats", "Beats around", 1, 16, 4, TrackHint.PLAIN), speed("Runs round", -8, 8, 1), ch("wave", "Wave", 0, "Heartbeat", "Sound wave", "Steps", "Spring"), f("trail", "Fades behind", 0f, 1f, 0f, TrackHint.OPACITY), n("sweep", "Rounds of the light", 1, 6, 1).shownWhen { it("trail") > 0f }, f("glow", "Glow", 0f, 1f, 0.6f, TrackHint.OPACITY)),
        listOf(col("color", "Line", 0xFF3DFF8F)), away = 0.12f, soft = 0.2f,
    ) { c, p, l, _ ->
        val e = size4; val w = max(1f, (0.003f + p("size") * 0.02f) * e); val amp = p("amount") * 0.16f * e; val k = i("beats"); val wave = i("wave"); val o = FloatArray(4); val steps = (k * 60).coerceAtLeast((l.len / 2.5f).toInt()).coerceAtMost(3000)
        fun beat(v: Float): Float = when (wave) {
            1 -> sin(TAU * 9f * v) * sin(PIF * v) * sin(PIF * v)
            2 -> if (v < 0.25f) 1f else if (v < 0.5f) 0f else if (v < 0.75f) -0.6f else 0f
            3 -> sin(TAU * 4f * v)
            else -> { val b = { at: Float, wd: Float, h: Float -> h * max(0f, 1f - abs(v - at) / wd) }; b(0.36f, 0.05f, 0.16f) + b(0.46f, 0.02f, -0.18f) + b(0.5f, 0.03f, 1f) + b(0.545f, 0.025f, -0.4f) + b(0.66f, 0.07f, 0.24f) }
        }
        val fadeBy = p("trail"); val pieces = if (fadeBy > 0f) 60 else 1; val x = FloatArray(steps + 1); val y = FloatArray(steps + 1)
        for (i in 0..steps) { val f = i / steps.toFloat(); l.at(f * l.len, o); val z = amp * beat(fr(f * k - sp * t)); x[i] = o[0] + o[3] * z; y[i] = o[1] - o[2] * z }
        for (s in 0 until pieces) {
            val path = Path(); val a = steps * s / pieces; val b = steps * (s + 1) / pieces
            for (i in a..b) if (i == a) path.moveTo(x[i], y[i]) else path.lineTo(x[i], y[i])
            if (pieces == 1) path.close()
            val al = 1f - fadeBy * (1f - fr((s + 0.5f) / pieces - i("sweep") * t).let { it * it })
            if (p("glow") > 0f) { stroke(p, fade(col("color"), 0.55f * p("glow") * al), w * 3f); if (pieces == 1) p.maskFilter = BlurMaskFilter(max(1f, w * 2f), BlurMaskFilter.Blur.NORMAL) else { p.strokeCap = Paint.Cap.BUTT; p.color = fade(col("color"), 0.22f * p("glow") * al) }; c.drawPath(path, p) }
            stroke(p, fade(col("color"), al), w); if (pieces > 1) p.strokeCap = Paint.Cap.BUTT; c.drawPath(path, p)
        }
    }
    edge(
        EffectType.EDGE_ZIPPER, "Zipper edge", "Metal zipper teeth around the element, with a slider that runs along and closes them.",
        listOf(size("Teeth", 0.4f), f("open", "Opens by", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Slider runs", -3, 3, 1), b("band", "Cloth band", true), b("slider", "Slider", true)),
        listOf(col("color", "Metal", 0xFFD5DAE2), col("color2", "Cloth", 0xFF2C3350), col("pull", "Slider", 0xFFFFC94A)), away = 0.1f, soft = 0.2f,
    ) { c, p, l, _ ->
        val r = (0.012f + p("size") * 0.045f) * size4; val b = Beads(l.len, r * 0.95f, 0, 0f); val o = FloatArray(4); val at = fr(sp * t); val gapMost = r * 1.5f * p("open")
        // open behind the slider, closed in front of it
        fun apart(f: Float): Float { val v = fr((f - at) * (if (sp < 0) -1f else 1f)); return gapMost * sm(0.5f, 0.6f, v) * sm(1f, 0.94f, v) }
        if (i("band") == 1) for (s in intArrayOf(-1, 1)) { val path = Path(); val k = (l.len / 3f).toInt().coerceIn(40, 900)
            for (q in 0..k) { val f = q / k.toFloat(); l.at(f * l.len, o); val z = s * (apart(f) + r * 0.75f); val x = o[0] + o[3] * z; val y = o[1] - o[2] * z; if (q == 0) path.moveTo(x, y) else path.lineTo(x, y) }
            stroke(p, col("color2"), r * 1.1f); c.drawPath(path, p); stroke(p, mix(col("color2"), -1, 0.3f), max(0.7f, r * 0.08f)); p.pathEffect = android.graphics.DashPathEffect(floatArrayOf(r * 0.35f, r * 0.3f), 0f); c.drawPath(path, p); p.pathEffect = null }
        for (q in 0 until b.n) at(c, l, b.at(q), o) {
            val s = if (q % 2 == 0) -1f else 1f; c.translate(0f, s * apart(b.at(q) / l.len)); val g = b.gap
            fill(p, mix(col("color"), 0xFF000000.toInt(), 0.45f)); c.drawRoundRect(-g * 0.52f, -r * 0.5f + s * r * 0.12f, g * 0.52f, r * 0.62f + s * r * 0.12f, g * 0.2f, g * 0.2f, p)
            fill(p, col("color")); c.drawRoundRect(-g * 0.45f, -r * 0.55f + s * r * 0.12f, g * 0.45f, r * 0.45f + s * r * 0.12f, g * 0.2f, g * 0.2f, p)
        }
        if (i("slider") == 1) at(c, l, at * l.len, o) {
            c.scale(if (sp < 0) -1f else 1f, 1f)
            fill(p, mix(col("pull"), 0xFF000000.toInt(), 0.5f)); c.drawRoundRect(-r * 1.35f, -r * 1.25f, r * 1.25f, r * 1.35f, r * 0.55f, r * 0.55f, p)
            fill(p, col("pull")); c.drawRoundRect(-r * 1.25f, -r * 1.25f, r * 1.15f, r * 1.15f, r * 0.5f, r * 0.5f, p)
            c.rotate(20f * osc(3)); fill(p, mix(col("pull"), 0xFF000000.toInt(), 0.35f)); c.drawRoundRect(-r * 3.3f, -r * 0.45f, -r * 0.1f, r * 0.45f, r * 0.4f, r * 0.4f, p)
            fill(p, mix(col("pull"), -1, 0.35f)); c.drawCircle(-r * 2.75f, 0f, r * 0.24f, p)
        }
    }
    edge(
        EffectType.EDGE_RIBBON, "Waving ribbon edge", "A silk ribbon twists around the element, its two sides in two colors.",
        listOf(size("Width", 0.45f), n("twists", "Twists around", 1, 24, 7, TrackHint.PLAIN), speed("Runs round", -6, 6, 1), f("wave", "Waving", 0f, 1f, 0.35f, TrackHint.HEIGHT), f("shine", "Shine", 0f, 1f, 0.6f, TrackHint.OPACITY), f("flat", "Never quite thin", 0f, 0.8f, 0.1f, TrackHint.WIDTH)),
        listOf(col("color", "Front", 0xFFFF4D7D), col("color2", "Back", 0xFFB01E4F)), away = 0.16f, soft = 0.35f,
    ) { c, p, l, _ ->
        val e = size4; val half = (0.012f + p("size") * 0.06f) * e; val k = i("twists"); val o = FloatArray(4); val steps = (k * 24).coerceAtLeast((l.len / 5f).toInt()).coerceAtMost(1400); val x = FloatArray(steps * 4 + 4); val cols = IntArray(steps + 1)
        for (i in 0..steps) {
            val f = i / steps.toFloat(); l.at(f * l.len, o); val a = TAU * (k * f - sp * t); val turn = cos(a); val z = half * (if (turn < 0f) min(turn, -p("flat")) else max(turn, p("flat"))); val off = p("wave") * half * 0.9f * sin(TAU * (k * f - sp * t) + 0.8f)
            x[i * 4] = o[0] + o[3] * (off + z); x[i * 4 + 1] = o[1] - o[2] * (off + z); x[i * 4 + 2] = o[0] + o[3] * (off - z); x[i * 4 + 3] = o[1] - o[2] * (off - z)
            val base = if (turn >= 0f) col("color") else col("color2"); val lit = p("shine") * exp(-((abs(turn) - 0.72f) / 0.13f).let { it * it }); cols[i] = mix(mix(base, 0xFF000000.toInt(), 0.35f * (1f - abs(turn))), -1, 0.6f * lit)
        }
        val path = Path()
        for (i in 0 until steps) { val a = i * 4; val b = a + 4; path.reset(); path.moveTo(x[a], x[a + 1]); path.lineTo(x[b], x[b + 1]); path.lineTo(x[b + 2], x[b + 3]); path.lineTo(x[a + 2], x[a + 3]); path.close(); fill(p, cols[i]); p.style = Paint.Style.FILL_AND_STROKE; p.strokeWidth = 0.8f; c.drawPath(path, p) }
    }
    edge(
        EffectType.EDGE_HANDLES, "Vector points", "The outline as in a drawing program: a thin line with square points and round handles.",
        listOf(size("Point size", 0.35f), n("points", "Points", 4, 48, 14, TrackHint.PLAIN), f("arms", "Handle length", 0f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), speed("Moves round", -4, 4, 0), n("picked", "Picked point runs", 0, 6, 1), f("wiggle", "Handles move", 0f, 1f, 0.4f, TrackHint.HEIGHT), f("weight", "Line width", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), b("dashed", "Dashed line", false)),
        listOf(col("color", "Line", 0xFF1E90FF), col("color2", "Points", 0xFFFFFFFF)), away = 0f, soft = 0f,
    ) { c, p, l, _ ->
        val e = size4; val r = (0.006f + p("size") * 0.025f) * e; val w = max(0.8f, 0.006f * e * p("weight")); val o = FloatArray(4); val path = Path(); l.addTo(path); stroke(p, col("color"), w); if (i("dashed") == 1) p.pathEffect = android.graphics.DashPathEffect(floatArrayOf(w * 4f, w * 3.2f), 0f); c.drawPath(path, p); p.pathEffect = null
        val k = max(3, (i("points") * min(1f, l.len / (e * 1.6f))).roundToInt()); val gone = fr(sp * t)
        // (told by the place, not by the number: the loop closes however many it moved on)
        val on = if (i("picked") == 0) -1 else Math.floorMod(floor(fr(i("picked") * t) * k - gone + 0.5f).toInt(), k)
        for (q in 0 until k) at(c, l, (q + gone) / k * l.len, o) {
            if (p("arms") > 0f) { val a = r * 4.5f * p("arms"); c.save(); c.rotate(p("wiggle") * 16f * osc(1, 3f * (q + gone) / k)); stroke(p, col("color"), w * 0.7f); c.drawLine(-a, 0f, a, 0f, p); fill(p, col("color")); c.drawCircle(-a, 0f, r * 0.62f, p); c.drawCircle(a, 0f, r * 0.62f, p); c.restore() }
            fill(p, if (q == on) col("color") else col("color2")); c.drawRect(-r, -r, r, r, p); stroke(p, if (q == on) col("color2") else col("color"), w); c.drawRect(-r, -r, r, r, p)
        }
    }
    edge(
        EffectType.EDGE_NUMBERS, "Dot to dot", "Numbered dots along the outline, joined one after the other like in a puzzle book.",
        listOf(size("Dot size", 0.35f), n("points", "Dots", 6, 60, 22, TrackHint.PLAIN), speed("Times / loop", 0, 4, 1), f("hold", "Stays finished", 0f, 0.8f, 0.3f, TrackHint.WIDTH), b("numbers", "Numbers", true), f("digits", "Number size", 0.5f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("weight", "Line width", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), b("straight", "Straight lines", true)),
        listOf(col("color", "Dots", 0xFF22242C), col("line", "Line", 0xFFFF4D4D), col("edge", "Around the numbers", 0xFFFFFFFF)), away = 0.06f, soft = 0.05f,
    ) { c, p, l, index ->
        val e = size4; val r = (0.005f + p("size") * 0.018f) * e; val k = max(3, (i("points") * min(1f, l.len / (e * 2f))).roundToInt()); val o = FloatArray(4); val path = Path()
        val f = if (sp == 0) 1f else cl(fr(sp * t) / (1f - p("hold")).coerceAtLeast(0.05f)); val done = f * k; val x = FloatArray(k + 1); val y = FloatArray(k + 1)
        for (q in 0..k) { l.at(q / k.toFloat() * l.len, o); x[q] = o[0]; y[q] = o[1] }
        if (i("straight") == 1) { path.moveTo(x[0], y[0]); for (q in 1..k) { if (done >= q) path.lineTo(x[q], y[q]) else { val g = done - (q - 1); path.lineTo(x[q - 1] + (x[q] - x[q - 1]) * g, y[q - 1] + (y[q] - y[q - 1]) * g); break } } } else l.part(path, 0f, l.len * f)
        stroke(p, col("line"), max(1f, 0.011f * e * p("weight"))); c.drawPath(path, p)
        for (q in 0 until k) {
            fill(p, col("edge")); c.drawCircle(x[q], y[q], r * 1.4f, p); fill(p, col("color")); c.drawCircle(x[q], y[q], r, p)
            if (i("numbers") == 1 && index == 0) { l.at(q / k.toFloat() * l.len, o); val s = r * 3.4f * p("digits"); text(c, p, "${q + 1}", x[q] + o[3] * s * 0.95f, y[q] - o[2] * s * 0.95f, s, col("color"), col("edge")) }
        }
    }
    edge(
        EffectType.EDGE_TICKS, "Surprise lines", "Short strokes stand off the outline all around, as drawn around something startling, jumping or spreading.",
        listOf(size("Length", 0.4f), f("spacing", "Spacing", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("thick", "Thickness", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), speed("Jumps / loop", 0, 16, 4), ch("move", "Motion", 0, "Jump", "Spread outward", "Pulse"), f("mess", "Uneven", 0f, 1f, 0.5f, TrackHint.NOISE), ch("form", "Strokes", 0, "Pointed out", "Pointed in", "Even", "Drops"), f("slant", "Slanted", -1f, 1f, 0f, TrackHint.ANGLE), seed()),
        listOf(col("color", "Strokes", 0xFFFFE14D)), away = 0.25f, soft = 0.45f,
    ) { c, p, l, index ->
        val e = size4; val long = (0.02f + p("size") * 0.14f) * e; val th = 0.012f * e * p("thick"); val k = max(4, (l.len / (0.075f * e * p("spacing"))).roundToInt()); val mv = i("move"); val st = if (sp == 0 || mv != 0) 0 else step(n) % n; val o = FloatArray(4); val path = Path(); val form = i("form")
        for (q in 0 until k) {
            val h = hash(q, st, index); val ph = if (mv == 1 && sp != 0) fr(sp * t + 0.3f * hash(q, 8, index) * p("mess")) else 0f
            at(c, l, (q + (hash(q, st, 2) - 0.5f) * 0.5f * p("mess")) / k * l.len, o) {
                val s = long * (1f - 0.7f * p("mess") * h) * (if (mv == 2 && sp != 0) 0.45f + 0.55f * pulse(sp) else 1f); c.rotate(p("slant") * 60f + (h - 0.5f) * 20f * p("mess")); c.translate(0f, -ph * long * 1.1f)
                val a = if (mv == 1 && sp != 0) sin(PIF * ph) else 1f; path.reset()
                when (form) { 0 -> { path.moveTo(-th, 0f); path.lineTo(th, 0f); path.lineTo(0f, -s) }; 1 -> { path.moveTo(-th, -s); path.lineTo(th, -s); path.lineTo(0f, 0f) }; 2 -> path.addRoundRect(-th * 0.7f, -s, th * 0.7f, 0f, th * 0.7f, th * 0.7f, Path.Direction.CW); else -> { path.moveTo(0f, 0f); path.cubicTo(-th * 0.6f, -s * 0.4f, -th * 1.8f, -s * 0.6f, 0f, -s); path.cubicTo(th * 1.8f, -s * 0.6f, th * 0.6f, -s * 0.4f, 0f, 0f) } }
                path.close(); fill(p, fade(col("color"), a)); c.drawPath(path, p)
            }
        }
    }
    edge(
        EffectType.EDGE_FOAM, "Foam edge", "Soap foam sits along the outline: bubbles of all sizes swell, wobble and pop.",
        listOf(size("Bubble size", 0.45f), f("dense", "Density", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), n("rows", "Thickness", 1, 4, 2, TrackHint.PLAIN), speed("Pops / loop", 0, 6, 1), f("shine", "Shine", 0f, 1f, 0.7f, TrackHint.OPACITY), f("clear", "See-through", 0f, 1f, 0.35f, TrackHint.OPACITY), f("low", "Only below", 0f, 1f, 0f, TrackHint.WIDTH), seed()),
        listOf(col("color", "Foam", 0xFFFFFFFF), col("color2", "Rim", 0xFFA6D8F5)), away = 0.03f, soft = 0.1f,
    ) { c, p, l, index ->
        val r = (0.012f + p("size") * 0.05f) * size4; val rows = i("rows"); val k = (l.len / (r * 1.25f / p("dense"))).toInt().coerceIn(4, 260); val o = FloatArray(4)
        for (row in rows - 1 downTo 0) for (q in 0 until k) {
            val h = hash(q, row, index); val h2 = hash(q, row + 20, index); l.at((q + h * 0.8f + row * 0.5f) / k * l.len, o)
            // (1 where the edge faces down)
            val down = 0.5f - 0.5f * -o[2]; if (p("low") > 0f && 1f - down < p("low") - 0.15f * h) continue
            val ph = if (sp == 0) 0.5f else fr(sp * t + h2); val s = r * (0.35f + 0.75f * h * h) * (1f - row * 0.12f) * (if (sp == 0) 1f else sm(0f, 0.35f, ph)); val a = if (sp == 0) 1f else sm(1f, 0.93f, ph)
            if (s < 0.4f) continue
            val z = row * r * 0.85f + (h2 - 0.5f) * r * 0.5f; val x = o[0] + o[3] * z; val y = o[1] - o[2] * z; val pop = if (a < 1f) 1f + 0.35f * (1f - a) else 1f
            fill(p, fade(col("color"), a * (1f - 0.85f * p("clear")))); c.drawCircle(x, y, s * pop, p); stroke(p, fade(col("color2"), a), max(0.7f, s * 0.13f)); c.drawCircle(x, y, s * pop * 0.94f, p)
            if (p("shine") > 0f) { fill(p, fade(-1, a * p("shine"))); c.drawCircle(x - s * 0.35f, y - s * 0.38f, s * 0.22f, p) }
        }
    }
    edge(
        EffectType.EDGE_GEAR, "Gear edge", "Teeth like those of a cogwheel around the element, turning along its outline.",
        listOf(size("Tooth height", 0.4f), f("wide", "Tooth width", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), speed("Turns", -8, 8, 1), f("slope", "Sloped", 0f, 1f, 0.35f, TrackHint.WIDTH), f("ring", "Ring width", 0f, 1f, 0.4f, TrackHint.WIDTH), f("line", "Dark line", 0f, 1f, 0.3f, TrackHint.WIDTH), b("bolts", "Bolts", true)),
        listOf(col("color", "Metal", 0xFFB9C0CB), col("color2", "Light", 0xFFF2F5FA), col("edge", "Line", 0xFF333A46)), away = 0.05f, soft = 0.3f, behind = true,
    ) { c, p, l, _ ->
        val e = size4; val hgt = (0.015f + p("size") * 0.08f) * e; val b = Beads(l.len, hgt * 1.7f * p("wide"), sp, t); val o = FloatArray(4); val path = Path(); val g = b.gap; val sl = p("slope") * 0.2f; val ring = p("ring") * 0.1f * e
        fun go(d: Float, z: Float, first: Boolean = false) { l.at(d, o); val x = o[0] + o[3] * z; val y = o[1] - o[2] * z; if (first) path.moveTo(x, y) else path.lineTo(x, y) }
        for (q in 0 until b.n) { val d = b.at(q); go(d - g * 0.5f, ring, q == 0); go(d - g * 0.27f, ring); go(d - g * (0.27f - sl), ring + hgt); go(d + g * (0.27f - sl), ring + hgt); go(d + g * 0.27f, ring) }
        path.close()
        if (p("line") > 0f) { stroke(p, col("edge"), 0.05f * e * p("line") * 2f); c.drawPath(path, p) }
        fill(p, col("color")); c.drawPath(path, p)
        val inner = Path(); l.addTo(inner); stroke(p, col("color2"), max(1f, 0.012f * e)); c.drawPath(inner, p)
        if (i("bolts") == 1) for (q in 0 until b.n step 2) { go(b.at(q), ring * 0.55f + hgt * 0.1f, true); fill(p, col("edge")); c.drawCircle(o[0] + o[3] * (ring * 0.55f + hgt * 0.1f), o[1] - o[2] * (ring * 0.55f + hgt * 0.1f), hgt * 0.16f, p) }
    }
    edge(
        EffectType.EDGE_STARS, "Constellation edge", "Stars along the outline joined by thin lines, twinkling as a constellation in the sky.",
        listOf(size("Star size", 0.4f), n("points", "Stars", 4, 60, 18, TrackHint.PLAIN), f("mess", "Scattered", 0f, 1f, 0.35f, TrackHint.NOISE), speed("Twinkles / loop", 0, 8, 2), f("line", "Lines", 0f, 1f, 0.5f, TrackHint.OPACITY), f("dust", "Small stars", 0f, 1f, 0.5f, TrackHint.OPACITY), b("cross", "Links across", true), seed()),
        listOf(col("color", "Stars", 0xFFFFFFFF), col("color2", "Lines and glow", 0xFF7FB2FF)), away = 0.12f, soft = 0.2f,
    ) { c, p, l, index ->
        val e = size4; val r = (0.008f + p("size") * 0.035f) * e; val k = max(3, (i("points") * min(1f, l.len / (e * 2f))).roundToInt()); val o = FloatArray(4); val path = Path(); val x = FloatArray(k); val y = FloatArray(k); val mess = p("mess") * 0.12f * e
        for (q in 0 until k) { l.at((q + 0.4f * p("mess") * (hash(q, 1, index) - 0.5f)) / k * l.len, o); val z = (hash(q, 2, index) - 0.3f) * mess; x[q] = o[0] + o[3] * z; y[q] = o[1] - o[2] * z }
        if (p("line") > 0f) { stroke(p, fade(col("color2"), p("line")), max(0.8f, 0.004f * e)); for (q in 0 until k) { c.drawLine(x[q], y[q], x[(q + 1) % k], y[(q + 1) % k], p); if (i("cross") == 1 && k > 5 && hash(q, 3, index) < 0.3f) c.drawLine(x[q], y[q], x[(q + 2) % k], y[(q + 2) % k], p) } }
        for (j in 0 until (p("dust") * 70f * l.len / (e * 3f)).toInt()) { l.at(hash(j, 4, index) * l.len, o); val z = (hash(j, 5, index) - 0.25f) * 0.16f * e; fill(p, fade(col("color"), 0.35f + 0.5f * (0.5f + 0.5f * osc(sp, hash(j, 6, index))))); c.drawCircle(o[0] + o[3] * z, o[1] - o[2] * z, max(0.5f, r * (0.1f + 0.16f * hash(j, 7, index))), p) }
        for (q in 0 until k) { val v = if (sp == 0) 0.8f else 0.55f + 0.45f * osc(sp, hash(q, 8, index)); val s = r * (0.6f + 0.7f * hash(q, 9, index)) * (0.7f + 0.4f * v); fill(p, fade(col("color2"), 0.28f * v)); c.drawCircle(x[q], y[q], s * 1.1f, p); star(path, x[q], y[q], s * 1.7f, 4, 0.16f); fill(p, fade(col("color"), 0.55f + 0.45f * v)); c.drawPath(path, p); c.drawCircle(x[q], y[q], s * 0.35f, p) }
    }
    edge(
        EffectType.EDGE_LACE, "Lace edge", "A white lace trim of scallops with little holes around the element, as on a doily.",
        listOf(size("Scallop size", 0.45f), n("rows", "Holes in each", 0, 3, 2, TrackHint.PLAIN), f("band", "Band", 0f, 1f, 0.35f, TrackHint.WIDTH), speed("Runs round", -6, 6, 0), b("picot", "Little loops", true), f("shadow", "Shadow", 0f, 1f, 0.25f, TrackHint.OPACITY)),
        listOf(col("color", "Lace", 0xFFFFFFFF), col("color2", "Holes", 0xFFE79AB5)), away = 0f, soft = 0.25f, behind = true,
    ) { c, p, l, _ ->
        val e = size4; val r = (0.02f + p("size") * 0.08f) * e; val b = Beads(l.len, r * 1.7f, sp, t); val o = FloatArray(4); val band = p("band") * 0.09f * e; val rows = i("rows")
        for (pass in 0..2) {
            if (pass == 0 && p("shadow") <= 0f) continue
            c.save(); if (pass == 0) c.translate(r * 0.08f, r * 0.14f)
            val cc = if (pass == 0) fade(0xFF000000.toInt(), 0.5f * p("shadow")) else if (pass == 1) col("color") else col("color2")
            if (pass < 2 && band > 0f) { val path = Path(); l.addTo(path); stroke(p, cc, band * 2f); c.drawPath(path, p) }
            for (q in 0 until b.n) at(c, l, b.at(q), o) {
                c.translate(0f, -band); fill(p, cc)
                if (pass < 2) { c.drawCircle(0f, 0f, r, p); if (i("picot") == 1) for (k in -2..2) { val a = -PIF / 2f + k * 0.55f; c.drawCircle(cos(a) * r * 1.04f, sin(a) * r * 1.04f, r * 0.16f, p) } }
                else {
                    if (rows >= 1) for (k in -2..2) { val a = -PIF / 2f + k * 0.5f; c.drawCircle(cos(a) * r * 0.72f, sin(a) * r * 0.72f, r * 0.1f, p) }
                    if (rows >= 2) for (k in -1..1) { val a = -PIF / 2f + k * 0.62f; c.save(); c.translate(cos(a) * r * 0.38f, sin(a) * r * 0.38f); c.rotate(k * 35f); c.drawOval(-r * 0.09f, -r * 0.17f, r * 0.09f, r * 0.17f, p); c.restore() }
                    if (rows >= 3) for (k in intArrayOf(-1, 1)) c.drawCircle(k * r * 0.85f, -r * 0.02f, r * 0.1f, p)
                }
            }
            c.restore()
        }
    }
    edge(
        EffectType.EDGE_WARNING, "Warning tape edge", "A black and yellow striped tape around the element, its stripes running along.",
        listOf(size("Width", 0.4f), f("long", "Stripe length", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("slant", "Slant", -1.5f, 1.5f, 0.8f, TrackHint.ANGLE), speed("Runs round", -8, 8, 1), f("share", "Dark share", 0.15f, 0.85f, 0.5f, TrackHint.WIDTH), f("line", "Edge lines", 0f, 1f, 0f, TrackHint.WIDTH), f("shade", "Shading", 0f, 1f, 0.3f, TrackHint.OPACITY)),
        listOf(col("color", "Light stripes", 0xFFFFD21F), col("color2", "Dark stripes", 0xFF17181D)), away = 0.12f, soft = 0.25f,
    ) { c, p, l, _ ->
        val half = (0.008f + p("size") * 0.05f) * size4; val b = Beads(l.len, half * 2.2f * p("long"), sp, t); val path = Path(); val o = FloatArray(4); val all = Path(); l.addTo(all)
        stroke(p, col("color"), half * 2f); c.drawPath(all, p); fill(p, col("color2")); val g = b.gap * p("share"); val sl = p("slant") * half
        for (q in 0 until b.n) { path.reset(); val d = b.at(q); val k = 6; for (j in 0..k) { val z = -half + 2f * half * j / k; l.at(d - g / 2f + sl * z / half, o); val x = o[0] + o[3] * z; val y = o[1] - o[2] * z; if (j == 0) path.moveTo(x, y) else path.lineTo(x, y) }; for (j in k downTo 0) { val z = -half + 2f * half * j / k; l.at(d + g / 2f + sl * z / half, o); path.lineTo(o[0] + o[3] * z, o[1] - o[2] * z) }; path.close(); c.drawPath(path, p) }
        if (p("shade") > 0f) for (s in intArrayOf(-1, 1)) { val q = Path(); l.part(q, 0f, l.len, s * half * 0.72f); stroke(p, if (s > 0) fade(-1, 0.45f * p("shade")) else fade(0xFF000000.toInt(), 0.5f * p("shade")), half * 0.5f); c.drawPath(q, p) }
        if (p("line") > 0f) for (s in intArrayOf(-1, 1)) { val q = Path(); l.part(q, 0f, l.len, s * half); stroke(p, col("color2"), max(0.8f, half * 0.5f * p("line"))); c.drawPath(q, p) }
    }
    edge(
        EffectType.EDGE_ANTS, "Parade of ants", "Real little ants walk around the element in a row along its outline, some carrying a crumb.",
        listOf(size("Ant size", 0.4f), f("spacing", "Spacing", 0f, 4f, 0.8f, TrackHint.WIDTH), speed("Walk round", -6, 6, 1), f("carry", "Carry something", 0f, 1f, 0.35f, TrackHint.OPACITY), n("steps", "Steps / loop", 1, 16, 8), f("mess", "Out of line", 0f, 1f, 0.2f, TrackHint.NOISE), seed()),
        listOf(col("color", "Ants", 0xFF2A1A14), col("color2", "Crumbs", 0xFF7BC96F)), away = 0.1f, soft = 0.2f,
    ) { c, p, l, index ->
        val r = (0.014f + p("size") * 0.05f) * size4; val b = Beads(l.len, r * 2.6f * (1f + p("spacing")), sp, t); val o = FloatArray(4); val way = if (sp < 0) -1f else 1f; val st = i("steps")
        for (q in 0 until b.n) at(c, l, b.at(q), o) {
            val h = hash(b.id(q), 1, index); c.translate(0f, (h - 0.5f) * r * 1.4f * p("mess")); c.scale(way, 1f); val w = osc(st, h)
            stroke(p, col("color"), max(0.7f, r * 0.11f))
            for (k in -1..1) for (s in intArrayOf(-1, 1)) { val sw = w * (if ((k + 1) % 2 == 0) s else -s) * r * 0.22f; val x = k * r * 0.26f + r * 0.1f; c.drawLine(x, 0f, x + k * r * 0.18f + sw * 0.5f, s * r * 0.42f, p); c.drawLine(x + k * r * 0.18f + sw * 0.5f, s * r * 0.42f, x + k * r * 0.4f + sw, s * r * 0.72f, p) }
            for (s in intArrayOf(-1, 1)) c.drawLine(r * 0.95f, s * r * 0.1f, r * 1.35f, s * r * 0.36f + w * r * 0.06f, p)
            fill(p, col("color")); c.drawOval(-r * 1.15f, -r * 0.36f, -r * 0.2f, r * 0.36f, p); c.drawOval(-r * 0.3f, -r * 0.22f, r * 0.45f, r * 0.22f, p); c.drawOval(r * 0.4f, -r * 0.29f, r * 1.05f, r * 0.29f, p)
            if (hash(b.id(q), 2, index) < p("carry")) { c.save(); c.translate(r * 1.55f, 0f); c.rotate(360f * h); fill(p, col("color2")); val z = r * (0.4f + 0.25f * h); c.drawRoundRect(-z, -z * 0.7f, z, z * 0.7f, z * 0.45f, z * 0.45f, p); c.restore() }
        }
    }
    edge(
        EffectType.EDGE_PETALS, "Petal edge", "Overlapping petals, feathers or scales stand around the element like a flower's.",
        listOf(size("Length", 0.45f), f("wide", "Width", 0.4f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), n("rows", "Rows", 1, 4, 2, TrackHint.PLAIN), ch("form", "Petals", 0, "Petals", "Pointed", "Feathers", "Hearts"), speed("Runs round", -4, 4, 0), n("sway", "Breathes / loop", 0, 6, 1), f("power", "Opens by", 0f, 1f, 0.3f, TrackHint.HEIGHT), f("shade", "Shading", 0f, 1f, 0.5f, TrackHint.OPACITY), f("line", "Line", 0f, 1f, 0.25f, TrackHint.WIDTH)),
        listOf(col("color", "Tips", 0xFFFFD34D), col("color2", "Roots", 0xFFFF8A1F), col("edge", "Line", 0xFF9A4A12)), away = -0.02f, soft = 0.3f, behind = true,
    ) { c, p, l, index ->
        val e = size4; val long = (0.04f + p("size") * 0.2f) * e; val wd = long * 0.34f * p("wide"); val o = FloatArray(4); val path = Path(); val rows = i("rows"); val form = i("form")
        when (form) {
            1 -> { path.moveTo(-wd * 0.5f, 0f); path.quadTo(-wd * 1.1f, -long * 0.45f, 0f, -long); path.quadTo(wd * 1.1f, -long * 0.45f, wd * 0.5f, 0f) }
            2 -> { path.moveTo(-wd * 0.2f, 0f); path.cubicTo(-wd * 0.9f, -long * 0.3f, -wd * 0.8f, -long * 0.8f, wd * 0.1f, -long); path.lineTo(wd * 0.35f, -long * 0.78f); path.lineTo(wd * 0.6f, -long * 0.8f); path.lineTo(wd * 0.62f, -long * 0.55f); path.cubicTo(wd * 0.9f, -long * 0.4f, wd * 0.6f, -long * 0.2f, wd * 0.2f, 0f) }
            3 -> { path.moveTo(0f, 0f); path.cubicTo(-wd * 1.6f, -long * 0.6f, -wd * 0.9f, -long * 1.12f, 0f, -long * 0.82f); path.cubicTo(wd * 0.9f, -long * 1.12f, wd * 1.6f, -long * 0.6f, 0f, 0f) }
            else -> { path.moveTo(-wd * 0.35f, 0f); path.cubicTo(-wd * 1.1f, -long * 0.5f, -wd * 0.9f, -long, 0f, -long); path.cubicTo(wd * 0.9f, -long, wd * 1.1f, -long * 0.5f, wd * 0.35f, 0f) }
        }
        path.close()
        for (row in rows - 1 downTo 0) {
            val b = Beads(l.len, wd * 1.25f, sp, t); val k = max(0.35f, 1f - 0.28f * (rows - 1 - row))
            for (q in 0 until b.n) at(c, l, b.at(q) + row * b.gap * 0.5f, o) {
                val v = i("sway").let { if (it == 0) 0f else p("power") * osc(it, b.id(q) / b.m.toFloat() + row * 0.2f) }
                c.scale((1f + 0.08f * v) * (0.6f + 0.4f * k), k * (1f + 0.22f * v)); c.rotate(7f * v)
                val sh = p("shade"); p.reset(); p.isAntiAlias = true
                p.shader = android.graphics.LinearGradient(0f, 0f, 0f, -long, mix(col("color"), col("color2"), 0.3f + 0.7f * sh), mix(col("color"), 0xFF000000.toInt(), 0.13f * row * sh), Shader.TileMode.CLAMP); c.drawPath(path, p); p.shader = null
                if (p("line") > 0f) { stroke(p, col("edge"), max(0.7f, long * 0.09f * p("line"))); c.drawPath(path, p); if (form == 2) c.drawLine(0f, 0f, wd * 0.1f, -long * 0.85f, p) }
            }
        }
    }
    edge(
        EffectType.EDGE_HATCH, "Hatched edge", "Pen strokes along the inside of the outline shade the element like in an old engraving.",
        listOf(size("Stroke length", 0.45f), f("dense", "Density", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("thick", "Thickness", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), ch("way", "Strokes", 0, "Inward", "Slanted", "All one way", "Crossed"), ang("angle", "Angle", 45f).shownWhen { it("way") > 1.5f }, f("side", "Only on the shaded side", 0f, 1f, 0.5f, TrackHint.WIDTH), ang("light", "Light from", -120f).shownWhen { it("side") > 0f }, speed("Redrawn / loop", 0, 12, 0), f("mess", "Uneven", 0f, 1f, 0.4f, TrackHint.NOISE), seed()),
        listOf(col("color", "Ink", 0xFF16161C)), away = 0f, soft = 0.05f,
    ) { c, p, l, index ->
        val e = size4; val long = (0.03f + p("size") * 0.22f) * e; val k = (l.len / (0.018f * e / p("dense"))).toInt().coerceIn(6, 900); val st = if (sp == 0) 0 else step(n) % n; val o = FloatArray(4); val way = i("way"); val th = max(0.7f, 0.006f * e * p("thick")); val path = Path()
        val la = rad4(p("light")); val lx = cos(la); val ly = sin(la); val aa = rad4(p("angle"))
        for (q in 0 until k) for (x2 in 0..(if (way == 3) 1 else 0)) {
            val h = hash(q, st + x2 * 50, index); l.at((q + (h - 0.5f) * p("mess")) / k * l.len, o)
            // (its outward side, against the light)
            val dark = 0.5f - 0.5f * (o[3] * lx - o[2] * ly); val s = long * lerp(1f, cl(dark * 1.5f - 0.35f), p("side")) * (1f - 0.6f * p("mess") * hash(q, st, 2)); if (s < th) continue
            var dx = -o[3]; var dy = o[2]
            when (way) { 1 -> { dx += o[2] * 0.9f; dy += o[3] * 0.9f }; 2, 3 -> { val a = aa + x2 * PIF / 2f; val cx0 = cos(a); val sy = sin(a); val g = if (cx0 * dx + sy * dy < 0f) -1f else 1f; val into = abs(cx0 * dx + sy * dy); if (into < 0.25f) continue; dx = cx0 * g; dy = sy * g } }
            val m0 = hyp4(dx, dy).coerceAtLeast(0.01f); dx /= m0; dy /= m0; val nx = -dy * th; val ny = dx * th
            path.reset(); path.moveTo(o[0] + nx, o[1] + ny); path.quadTo(o[0] + dx * s * 0.6f + nx * 0.7f, o[1] + dy * s * 0.6f + ny * 0.7f, o[0] + dx * s, o[1] + dy * s); path.quadTo(o[0] + dx * s * 0.6f - nx * 0.7f, o[1] + dy * s * 0.6f - ny * 0.7f, o[0] - nx, o[1] - ny); path.close(); fill(p, col("color")); c.drawPath(path, p)
        }
    }
    edge(
        EffectType.EDGE_CHAIN, "Metal chain edge", "Shiny chain links hang around the element, one through the other.",
        listOf(size("Link size", 0.4f), f("thick", "Thickness", 0.4f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("long", "Link length", 0.6f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), speed("Runs round", -8, 8, 1), f("shine", "Shine", 0f, 1f, 0.7f, TrackHint.OPACITY), n("glint", "Glints / loop", 0, 6, 1), f("shadow", "Shadow", 0f, 1f, 0.35f, TrackHint.OPACITY), b("two", "Two metals in turn", false)),
        listOf(col("color", "Metal", 0xFFF2C14E), col("color2", "Second metal", 0xFFD5DAE2)), away = 0.1f, soft = 0.25f,
    ) { c, p, l, _ ->
        val r = (0.014f + p("size") * 0.05f) * size4; val lg = r * 1.35f * p("long"); val b = Beads(l.len, lg * 1.42f, sp, t); val o = FloatArray(4); val w = r * 0.36f * p("thick")
        fun link(q: Int, sh: Boolean) = at(c, l, b.at(q), o) {
            if (sh) { val g = deg(o) * PIF / 180f; c.translate(cos(-g) * r * 0.1f - sin(-g) * r * 0.2f, sin(-g) * r * 0.1f + cos(-g) * r * 0.2f) }
            val base = if (i("two") == 1 && q % 4 >= 2) col("color2") else col("color"); val flat = q % 2 == 1; val hh = if (flat) w * 0.3f else r * 0.72f; val dark = mix(base, 0xFF000000.toInt(), 0.5f)
            if (sh) { stroke(p, fade(0xFF000000.toInt(), 0.5f * p("shadow")), w * 1.2f); c.drawRoundRect(-lg, -hh, lg, hh, hh, hh, p); return@at }
            stroke(p, dark, w * 1.3f); c.drawRoundRect(-lg, -hh, lg, hh, hh, hh, p); stroke(p, base, w * 0.85f); c.drawRoundRect(-lg, -hh, lg, hh, hh, hh, p)
            if (p("shine") > 0f) { val gl = if (i("glint") == 0) 0.6f else 0.35f + 0.65f * exp(-((fr(q / b.n.toFloat() * 2f - i("glint") * t) - 0.5f) / 0.12f).let { it * it }); stroke(p, fade(mix(base, -1, 0.85f), p("shine") * gl), w * 0.3f); c.drawLine(-lg * 0.55f, -hh - w * 0.1f, lg * 0.45f, -hh - w * 0.1f, p) }
        }
        if (p("shadow") > 0f) for (q in 0 until b.n) link(q, true)
        for (q in 0 until b.n step 2) link(q, false); for (q in 1 until b.n step 2) link(q, false)
    }
    edge(
        EffectType.EDGE_SCISSORS, "Cut-out line", "A dashed line around the element with a pair of scissors snipping along it.",
        listOf(size("Scissors size", 0.45f), f("dash", "Dash length", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("weight", "Line width", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), speed("Rounds / loop", -3, 3, 1), n("snips", "Snips / loop", 1, 24, 10), b("cut", "Line is gone where it cut", false), b("shears", "Scissors", true)),
        listOf(col("color", "Line", 0xFFFFFFFF), col("color2", "Handles", 0xFFE5484D), col("blade", "Blades", 0xFFC9D0DA)), away = 0.15f, soft = 0.25f,
    ) { c, p, l, index ->
        val e = size4; val b = Beads(l.len, 0.045f * e * p("dash"), 0, 0f); val o = FloatArray(4); val path = Path(); val at = fr(sp * t); val w = max(1f, 0.01f * e * p("weight"))
        for (q in 0 until b.n) { val f = b.at(q) / l.len; if (i("cut") == 1 && sp != 0 && index == 0 && (if (sp > 0) f < at else f > at)) continue; path.reset(); l.part(path, b.at(q) - b.gap * 0.3f, b.at(q) + b.gap * 0.3f); stroke(p, col("color"), w); c.drawPath(path, p) }
        if (i("shears") == 1 && index == 0) at(c, l, at * l.len, o) {
            val r = (0.05f + p("size") * 0.12f) * e; c.scale(if (sp < 0) -1f else 1f, 1f); val open = 16f * (0.5f + 0.5f * osc(i("snips"))) + 4f
            for (s in intArrayOf(-1, 1)) {
                c.save(); c.rotate(s * open); path.reset(); path.moveTo(-r * 0.15f, s * -r * 0.12f); path.lineTo(r * 1.5f, 0f); path.lineTo(-r * 0.15f, s * r * 0.14f); path.close(); fill(p, col("blade")); c.drawPath(path, p); stroke(p, mix(col("blade"), 0xFF000000.toInt(), 0.45f), max(0.7f, r * 0.05f)); c.drawPath(path, p)
                stroke(p, col("color2"), r * 0.2f); c.drawLine(0f, 0f, -r * 0.6f, s * -r * 0.08f, p); c.drawOval(-r * 1.4f, -r * 0.3f - s * r * 0.12f, -r * 0.6f, r * 0.3f - s * r * 0.12f, p); c.restore()
            }
            fill(p, mix(col("blade"), 0xFF000000.toInt(), 0.5f)); c.drawCircle(0f, 0f, r * 0.1f, p)
        }
    }
}

/** The lines [EffectType.EDGE_TRAIL] has of its own: a glow, dashes, waves (as [TrailTextures]: white, one repeat). */
private val ownLines = java.util.concurrent.ConcurrentHashMap<Int, android.graphics.Bitmap>()
private fun ownLine(k: Int): android.graphics.Bitmap = ownLines.getOrPut(k) {
    val w = TrailTextures.W; val h = TrailTextures.H; val b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
    b.setPixels(IntArray(w * h) {
        val x = (it % w + 0.5f) / w; val y = (it / w + 0.5f) / h * 2f - 1f
        val a = when (k) {
            1 -> min((0.38f - abs(x - 0.5f)) * 14f + 0.5f, (0.55f - abs(y)) * 8f)
            2 -> (0.3f - abs(y - 0.55f * sin(TAU * x))) * 7f
            else -> { val g = exp(-(y / 0.42f) * (y / 0.42f)); g * (1f - floor(abs(y))) * min(1f, (1f - abs(y)) * 4f) + max(0f, 1f - abs(y) / 0.16f) }
        }
        ((a.coerceIn(0f, 1f) * 255f).toInt() shl 24) or 0xFFFFFF
    }, 0, w, 0, 0, w, h); b
}
