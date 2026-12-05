package com.subspace.stickerlab.anim

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.subspace.stickerlab.data.Gradients
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.TextAlign
import com.subspace.stickerlab.data.TextFont
import com.subspace.stickerlab.data.TextSettings
import com.subspace.stickerlab.data.VisualMod
import java.io.File
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/**
 * Fonts of Text elements: the built-in families ([TextFont]), font files of the device
 * ("sys:<path>") and font files imported into the app ("app:<name>", in [dir], shared by all
 * projects). See [TextSettings.fontFile].
 */
object Fonts {
    @Volatile private var dir: File? = null

    /** Call once at start (where imported fonts live). */
    fun init(context: Context) {
        if (dir == null) dir = File(context.applicationContext.filesDir, "fonts").apply { mkdirs() }
    }

    private val faces = HashMap<String, Typeface>()

    /** The typeface of [t]: its font file if set and present, else its built-in font. */
    @Synchronized
    fun typeface(t: TextSettings): Typeface {
        val file = t.fontFile.takeIf { it.isNotEmpty() }?.let(::file)
        val key = file?.path ?: "${t.font.name}"
        return faces.getOrPut(key) {
            if (file != null) runCatching { Typeface.createFromFile(file) }.getOrNull() ?: builtIn(t.font)
            else builtIn(t.font)
        }
    }

    private fun builtIn(f: TextFont): Typeface {
        val style = when {
            f.bold && f.italic -> Typeface.BOLD_ITALIC
            f.bold -> Typeface.BOLD
            f.italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        return runCatching { Typeface.create(f.family, style) }.getOrDefault(Typeface.DEFAULT_BOLD)
    }

    /** The file of a font reference, if it exists here. */
    fun file(ref: String): File? = when {
        ref.startsWith("sys:") -> File(ref.removePrefix("sys:"))
        ref.startsWith("app:") -> dir?.let { File(it, ref.removePrefix("app:")) }
        else -> null
    }?.takeIf { it.isFile }

    /** A readable name of a font reference ("DancingScript-Bold.ttf" → "Dancing Script Bold"). */
    fun label(ref: String): String {
        val n = ref.substringAfterLast('/').substringAfter(':').substringBeforeLast('.')
        return n.replace('-', ' ').replace('_', ' ').replace(Regex("(?<=[a-z])(?=[A-Z])"), " ").trim()
    }

    /** Fonts imported into the app ("app:" references), by name. */
    fun imported(): List<String> =
        dir?.listFiles { f -> f.isFile && f.extension.lowercase() in EXT }?.map { "app:" + it.name }?.sortedBy { label(it).lowercase() }.orEmpty()

    /**
     * Font files of the device worth offering (Latin text fonts; the many script fonts for other
     * languages and the default ones are left out), as "sys:" references.
     */
    val system: List<String> by lazy {
        runCatching {
            android.graphics.fonts.SystemFonts.getAvailableFonts().mapNotNull { it.file }
                .filter { f -> f.extension.lowercase() in EXT && SKIP.none { f.name.startsWith(it) } }
                .distinctBy { it.name }
                .map { "sys:" + it.path }
                .sortedBy { label(it).lowercase() }
        }.getOrDefault(emptyList())
    }

    /** Copies the font file at [uri] into the app's fonts; its "app:" reference (null = not a font). */
    fun import(context: Context, uri: Uri, name: String?): String? {
        init(context)
        val d = dir ?: return null
        val base = (name ?: "font.ttf").replace(Regex("[^A-Za-z0-9._ -]"), "_").let { if (it.substringAfterLast('.', "").lowercase() in EXT) it else "$it.ttf" }
        val out = File(d, base)
        context.contentResolver.openInputStream(uri)?.use { i -> out.outputStream().use { o -> i.copyTo(o) } } ?: return null
        // not a font (or a broken one): not kept
        if (runCatching { Typeface.createFromFile(out) }.getOrNull() == null) { out.delete(); return null }
        synchronized(this) { faces.remove(out.path) }
        return "app:" + out.name
    }

    fun delete(ref: String) {
        if (!ref.startsWith("app:")) return
        file(ref)?.delete()
    }

    private val EXT = setOf("ttf", "otf")
    private val SKIP = listOf("Noto", "Roboto", "Android", "DroidSansFallback", "NanumGothic", "MTLmr", "SysSans", "GoogleSans", "Clock", "Emoji")
}

/**
 * The pictures of Text elements: the text drawn into a bitmap whose long edge is [edge] pixels,
 * then used like a sticker's picture (placed by the transform, effects on top). Kept per text,
 * look and size (a few dozen), shared by every renderer. With text effects ([TextFx]) the letters
 * are drawn one by one into the frame instead, along the same [layout].
 */
object TextPictures {
    private const val MAX = 48
    /** Reference text size the layout is measured at (then scaled to the edge). */
    private const val REF = 100f

    private data class Key(val t: TextSettings, val edge: Int)

    private val cache = object : LinkedHashMap<Key, PreparedSticker>(MAX, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, PreparedSticker>?) = size > MAX
    }
    private val layouts = object : LinkedHashMap<Key, TextLayout>(MAX, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, TextLayout>?) = size > MAX
    }

    /** The picture of [t] with a long edge of [edge] pixels; null = nothing to show (no text). */
    fun get(t: TextSettings, edge: Int): PreparedSticker? {
        if (t.text.isBlank()) return null
        val e = edge.coerceIn(16, 4096)
        val k = Key(t, e)
        synchronized(cache) { cache[k]?.let { return it } }
        val p = PreparedSticker(render(t, e), null, e)
        synchronized(cache) { cache[k] = p }
        return p
    }

    /** One letter (a grapheme: emoji and accents stay whole) of a [TextLayout], in reference units. */
    class Glyph(val text: String, val x: Float, val baseline: Float, val width: Float, val index: Int)

    /**
     * Where every letter of [t] goes in its picture: reference units ([REF] text size) scaled by
     * [scale] into the picture ([w] × [h] pixels). [paint] is set up for the text (fill).
     */
    class TextLayout(
        val w: Int, val h: Int, val scale: Float, val glyphs: List<Glyph>, val lines: List<Triple<String, Float, Float>>,
        val glyphH: Float, val ascent: Float, val stroke: Float, private val t: TextSettings,
    ) {
        fun paint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = Fonts.typeface(t)
            textSize = REF
            letterSpacing = t.letterSpacing
        }
        val settings get() = t
    }

    fun layout(t: TextSettings, edge: Int): TextLayout {
        val k = Key(t, edge)
        synchronized(layouts) { layouts[k]?.let { return it } }
        val l = buildLayout(t, edge)
        synchronized(layouts) { layouts[k] = l }
        return l
    }

    private fun buildLayout(t: TextSettings, edge: Int): TextLayout {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = Fonts.typeface(t)
            textSize = REF
            letterSpacing = t.letterSpacing
        }
        val lines = t.text.split('\n')
        val fm = paint.fontMetrics
        val glyphH = fm.descent - fm.ascent
        val lineH = glyphH * t.lineSpacing.coerceAtLeast(0.1f)
        val widths = lines.map { paint.measureText(it) }
        val textW = max(1f, widths.max())
        // the outline is drawn centered on the letters' edges: half of it sticks out
        val stroke = t.outline.coerceAtLeast(0f) * 0.3f * REF
        val pad = stroke / 2 + REF * 0.06f
        val w = textW + 2 * pad
        val h = glyphH + lineH * (lines.size - 1) + 2 * pad
        val scale = edge / max(w, h)
        val placed = ArrayList<Triple<String, Float, Float>>()
        val glyphs = ArrayList<Glyph>()
        var index = 0
        lines.forEachIndexed { i, line ->
            val x = pad + when (t.align) {
                TextAlign.LEFT -> 0f
                TextAlign.CENTER -> (textW - widths[i]) / 2
                TextAlign.RIGHT -> textW - widths[i]
            }
            val y = pad - fm.ascent + i * lineH
            placed += Triple(line, x, y)
            val it = java.text.BreakIterator.getCharacterInstance()
            it.setText(line)
            var start = it.first()
            var end = it.next()
            while (end != java.text.BreakIterator.DONE) {
                val g = line.substring(start, end)
                val gx = x + paint.measureText(line, 0, start)
                if (g.isNotBlank()) glyphs += Glyph(g, gx, y, paint.measureText(g), index++)
                start = end
                end = it.next()
            }
        }
        return TextLayout(max(1, ceil(w * scale).toInt()), max(1, ceil(h * scale).toInt()), scale, glyphs, placed, glyphH, -fm.ascent, stroke, t)
    }

    fun render(t: TextSettings, edge: Int): Bitmap {
        val l = layout(t, edge)
        val bmp = Bitmap.createBitmap(l.w, l.h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(l.scale, l.scale)
        val paint = l.paint()
        for ((line, x, y) in l.lines) {
            if (l.stroke > 0f && Color.alpha(t.outlineArgb) > 0) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = l.stroke
                paint.strokeJoin = Paint.Join.ROUND
                paint.color = t.outlineArgb
                c.drawText(line, x, y, paint)
            }
            paint.style = Paint.Style.FILL
            paint.color = t.colorArgb
            c.drawText(line, x, y, paint)
        }
        return bmp
    }
}

/**
 * Text effects ([ModType.isText]): the letters of a Text element drawn one by one, each moved,
 * turned, scaled, colored or hidden by the effects together, in the picture's pixels (the caller
 * places them in the frame). Several text effects add up (a wave and rainbow letters, …).
 */
object TextFx {
    private class Look(var dx: Float = 0f, var dy: Float = 0f, var rot: Float = 0f, var sx: Float = 1f, var sy: Float = 1f, var color: Int? = null, var shown: Boolean = true, var alpha: Float = 1f)

    /** 0..1 from three numbers (the same every time). */
    private fun hash(a: Int, b: Int, c: Int): Float {
        var h = a * 374761393 + b * 668265263 + c * 1274126177
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFFFF) / 16777215f
    }

    private fun smooth(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * (3 - 2 * k) }

    /** When letter [i] of [n] starts (0..1-[dur]) for a wave of letters one after another. */
    private fun startOf(i: Int, n: Int, dur: Float) = if (n <= 1) 0f else i / (n - 1f) * (1f - dur)

    /**
     * A loop in three parts: coming in, holding, going out ([out] = false: no going out, it stays).
     * Returns the phase (0 = in, 1 = hold, 2 = out) and the progress in it.
     */
    private fun inHoldOut(u: Float, hold: Float, out: Boolean): Pair<Int, Float> {
        val h = hold.coerceIn(0f, 0.9f)
        val travel = if (out) (1f - h) / 2f else 1f - h
        return when {
            u < travel -> 0 to u / travel
            !out || u < travel + h -> 1 to 0f
            else -> 2 to (u - travel - h) / travel
        }
    }

    /** Draws [l]'s letters at loop time [t] with the text effects [mods] into [c] (picture pixels). */
    fun draw(c: Canvas, l: TextPictures.TextLayout, mods: List<VisualMod>, t: Float) {
        val n = l.glyphs.size
        if (n == 0) return
        val looks = Array(n) { Look() }
        var cursorAfter = -2
        val h = l.glyphH
        for (m in mods) {
            if (!m.on || m.opacity <= 0f) continue
            val speed = m.i("speed")
            val tt = if (!m.timing.isLinear || m.offset != 0f) m.timing.warp(shifted(t, m.offset), kotlin.math.abs(speed).coerceAtLeast(1)) else t
            when (m.type) {
                ModType.TEXT_WAVE -> {
                    val perWave = 2f + m.p("length") * 14f
                    for (g in l.glyphs) looks[g.index].dy -= m.p("amount") * 0.35f * h * sin(TAU * speed * tt - TAU * g.index / perWave)
                }
                ModType.TEXT_JUMP, ModType.TEXT_POP -> {
                    val u = frac(tt * speed.coerceAtLeast(1))
                    val dur = 0.15f + 0.5f * (1f - m.p("spread"))
                    for (g in l.glyphs) {
                        val start = if (n <= 1) 0f else g.index / (n - 1f) * (1f - dur)
                        val x = (u - start) / dur
                        if (x !in 0f..1f) continue
                        val k = sin(PIF * x)
                        val lk = looks[g.index]
                        if (m.type == ModType.TEXT_JUMP) {
                            lk.dy -= m.p("amount") * 0.6f * h * k
                            val sq = m.p("squash") * 0.25f * k
                            lk.sy *= 1f + sq; lk.sx *= 1f - sq * 0.6f
                        } else {
                            val s = 1f + m.p("amount") * 0.7f * k
                            lk.sx *= s; lk.sy *= s
                        }
                    }
                }
                ModType.TEXT_TYPE -> {
                    val u = frac(tt * speed.coerceAtLeast(1))
                    val hold = m.p("hold").coerceIn(0f, 0.9f)
                    val erase = m.p("erase") > 0.5f
                    val typing = if (erase) (1f - hold) / 2f else 1f - hold
                    val shownCount = when {
                        u < typing -> floor(u / typing * (n + 1)).toInt()
                        !erase || u < typing + hold -> n
                        else -> n - floor((u - typing - hold) / typing * (n + 1)).toInt()
                    }.coerceIn(0, n)
                    for (g in l.glyphs) if (g.index >= shownCount) looks[g.index].shown = false
                    if (m.p("cursor") > 0.5f) {
                        // blinks while it waits, steady while typing
                        val busy = u < typing || (erase && u >= typing + hold)
                        if (busy || frac(u * 6f) < 0.5f) cursorAfter = shownCount - 1
                    }
                }
                ModType.TEXT_SHAKE -> {
                    val amp = m.p("amount") * 0.12f * h
                    val nn = speed.coerceAtLeast(1)
                    for (g in l.glyphs) {
                        val lk = looks[g.index]
                        val sd = g.index * 1.7f + 0.3f
                        lk.dx += amp * jitter(tt, nn, sd)
                        lk.dy += amp * jitter(tt, nn, sd + 3.1f)
                        lk.rot += m.p("twist") * 18f * jitter(tt, nn, sd + 6.7f)
                    }
                }
                ModType.TEXT_RAINBOW -> {
                    val sat = m.p("saturation")
                    for (g in l.glyphs) {
                        val hue = ((speed * tt + g.index * m.p("spread") * 0.25f) * 360f).let { ((it % 360f) + 360f) % 360f }
                        val a = Color.alpha(l.settings.colorArgb)
                        looks[g.index].color = Color.HSVToColor(a, floatArrayOf(hue, sat, 1f))
                    }
                }
                ModType.TEXT_FADE -> {
                    val (phase, p) = inHoldOut(frac(tt * speed.coerceAtLeast(1)), m.p("hold"), m.p("out") > 0.5f)
                    val dur = 0.15f + 0.85f * (1f - m.p("spread"))
                    for (g in l.glyphs) {
                        val a = smooth((p - startOf(g.index, n, dur)) / dur)
                        looks[g.index].alpha *= when (phase) { 0 -> a; 1 -> 1f; else -> 1f - a }
                    }
                }
                ModType.TEXT_SPIN -> if (speed != 0) {
                    val u = frac(tt * kotlin.math.abs(speed))
                    val dur = 0.3f + 0.7f * (1f - m.p("spread"))
                    val flip = m.p("flip") > 0.5f
                    for (g in l.glyphs) {
                        val deg = kotlin.math.sign(speed.toFloat()) * 360f * smooth((u - startOf(g.index, n, dur)) / dur)
                        val lk = looks[g.index]
                        if (flip) lk.sx *= kotlin.math.cos(Math.toRadians(deg.toDouble())).toFloat() else lk.rot += deg
                    }
                }
                ModType.TEXT_SWING -> {
                    // turned about the top of the letter: about its middle, then moved
                    val r = l.ascent * 0.6f
                    for (g in l.glyphs) {
                        val deg = m.p("amount") * 35f * sin(TAU * (speed * tt - g.index * m.p("spread") * 0.15f))
                        val th = Math.toRadians(deg.toDouble())
                        val lk = looks[g.index]
                        lk.rot += deg
                        lk.dx += (-r * kotlin.math.sin(th)).toFloat()
                        lk.dy += (r * (kotlin.math.cos(th) - 1)).toFloat()
                    }
                }
                ModType.TEXT_SCATTER -> {
                    val (phase, p) = inHoldOut(frac(tt * speed.coerceAtLeast(1)), m.p("hold"), true)
                    // how far out: 1 = scattered, 0 = in line
                    val away = when (phase) { 0 -> 1f - smooth(p); 1 -> 0f; else -> smooth(p) }
                    if (away > 0f) {
                        val seed = m.i("seed")
                        for (g in l.glyphs) {
                            val ang = TAU * hash(g.index, seed, 1)
                            val dist = m.p("amount") * h * (1.5f + 2.5f * hash(g.index, seed, 2)) * away
                            val lk = looks[g.index]
                            lk.dx += dist * kotlin.math.cos(ang); lk.dy += dist * sin(ang)
                            lk.rot += m.p("twist") * 360f * (hash(g.index, seed, 3) - 0.5f) * 2f * away
                            lk.alpha *= 1f - 0.8f * away
                        }
                    }
                }
                ModType.TEXT_FLICKER -> {
                    val steps = speed.coerceAtLeast(1) * 4
                    val step = (frac(tt) * steps).toInt() % steps
                    val seed = m.i("seed")
                    val dim = m.p("dim")
                    for (g in l.glyphs) {
                        if (hash(g.index, step, seed) < m.p("amount") * 0.5f) {
                            looks[g.index].alpha *= dim + (1f - dim) * 0.5f * hash(g.index, step, seed + 7)
                        }
                    }
                }
                ModType.TEXT_GRADIENT -> {
                    val from = m.c("from"); val to = m.c("to")
                    val mirror = m.p("mirror") > 0.5f
                    for (g in l.glyphs) {
                        val pos = (if (n <= 1) 0f else g.index / (n - 1f)) * m.p("spread")
                        val x = pos + speed * tt
                        val v = when {
                            mirror -> (frac(x * 0.5f) * 2f).let { if (it > 1f) 2f - it else it }
                            speed == 0 -> pos
                            else -> frac(x)
                        }
                        val c0 = Gradients.lerpArgb(from, to, v.coerceIn(0f, 1f))
                        // the transparency of the text itself stays
                        val a = Color.alpha(c0) * Color.alpha(l.settings.colorArgb) / 255
                        looks[g.index].color = Color.argb(a, Color.red(c0), Color.green(c0), Color.blue(c0))
                    }
                }
                ModType.TEXT_DROP -> {
                    val (phase, p) = inHoldOut(frac(tt * speed.coerceAtLeast(1)), m.p("hold"), true)
                    val dur = 0.35f + 0.65f * (1f - m.p("spread"))
                    val height = m.p("amount") * 3f * h
                    val bounce = m.p("bounce")
                    for (g in l.glyphs) {
                        if (phase == 1) continue
                        val x = ((p - startOf(g.index, n, dur)) / dur).coerceIn(0f, 1f)
                        val lk = looks[g.index]
                        if (phase == 0) {
                            // falls in (faster and faster), lands, bounces up a little and settles
                            val y = if (x < 0.6f) 1f - (x / 0.6f).let { it * it } else bounce * 0.25f * sin(PIF * (x - 0.6f) / 0.4f)
                            lk.dy -= height * y
                            lk.alpha *= (x * 5f).coerceAtMost(1f)
                        } else {
                            // falls away below
                            lk.dy += height * x * x
                            lk.alpha *= 1f - x
                        }
                    }
                }
                else -> {}
            }
        }
        c.save()
        c.scale(l.scale, l.scale)
        val paint = l.paint()
        val t0 = l.settings
        fun letter(g: TextPictures.Glyph, lk: Look) {
            c.save()
            val cx = g.x + g.width / 2; val cy = g.baseline - l.ascent * 0.35f
            c.translate(lk.dx, lk.dy)
            if (lk.rot != 0f || lk.sx != 1f || lk.sy != 1f) {
                c.rotate(lk.rot, cx, cy)
                c.scale(lk.sx, lk.sy, cx, cy)
            }
            val keep = paint.alpha
            if (lk.alpha < 1f) paint.alpha = (keep * lk.alpha.coerceIn(0f, 1f)).toInt()
            c.drawText(g.text, g.x, g.baseline, paint)
            paint.alpha = keep
            c.restore()
        }
        // the outlines of all letters first, then their fills (as the whole text is drawn)
        if (l.stroke > 0f && Color.alpha(t0.outlineArgb) > 0) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = l.stroke
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = t0.outlineArgb
            for (g in l.glyphs) if (looks[g.index].shown && looks[g.index].alpha > 0f) letter(g, looks[g.index])
        }
        paint.style = Paint.Style.FILL
        for (g in l.glyphs) {
            val lk = looks[g.index]
            if (!lk.shown || lk.alpha <= 0f) continue
            paint.color = lk.color ?: t0.colorArgb
            letter(g, lk)
        }
        if (cursorAfter >= -1) {
            val g = l.glyphs.getOrNull(cursorAfter)
            val first = l.glyphs.first()
            val x = if (g != null) g.x + g.width + l.glyphH * 0.04f else first.x
            val base = g?.baseline ?: first.baseline
            paint.color = t0.colorArgb
            c.drawRect(x, base - l.ascent * 0.85f, x + l.glyphH * 0.06f, base + l.glyphH * 0.08f, paint)
        }
        c.restore()
    }
}
