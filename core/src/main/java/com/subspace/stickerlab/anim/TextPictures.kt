package com.subspace.stickerlab.anim

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.subspace.stickerlab.data.Gradients
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TextAlign
import com.subspace.stickerlab.data.TextFont
import com.subspace.stickerlab.data.TextSettings
import com.subspace.stickerlab.data.Effect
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

    /**
     * Adds the font file [src] (bundled in a project file) to the app's fonts as [name]; its "app:"
     * reference. The same font already there is reused; another one of that name is kept, so this
     * one gets a new name. Null = not a font this device can read.
     */
    fun install(context: Context, src: File, name: String): String? {
        init(context)
        val d = dir ?: return null
        val clean = name.replace(Regex("[^A-Za-z0-9._ -]"), "_").let { if (it.substringAfterLast('.', "").lowercase() in EXT) it else "$it.ttf" }
        val base = clean.substringBeforeLast('.')
        val ext = clean.substringAfterLast('.')
        var out = File(d, clean)
        var n = 2
        while (out.exists()) {
            if (out.length() == src.length() && out.readBytes().contentEquals(src.readBytes())) return "app:" + out.name
            out = File(d, "${base}_$n.$ext")
            n++
        }
        src.copyTo(out)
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
 * then used like an image's picture (placed by the transform, effects on top). Kept per text,
 * look and size (a few dozen), shared by every renderer. With text effects ([TextFx]) the letters
 * are drawn one by one into the frame instead, along the same [layout].
 */
object TextPictures {
    private const val MAX = 48
    /** Reference text size the layout is measured at (then scaled to the edge). */
    private const val REF = 100f

    private data class Key(val t: TextSettings, val edge: Int)

    private val cache = object : LinkedHashMap<Key, PreparedImage>(MAX, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, PreparedImage>?) = size > MAX
    }
    private val layouts = object : LinkedHashMap<Key, TextLayout>(MAX, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, TextLayout>?) = size > MAX
    }

    /** The picture of [t] with a long edge of [edge] pixels; null = nothing to show (no text). */
    fun get(t: TextSettings, edge: Int): PreparedImage? {
        if (t.text.isBlank()) return null
        val e = edge.coerceIn(16, 4096)
        val k = Key(t, e)
        synchronized(cache) { cache[k]?.let { return it } }
        val p = PreparedImage(render(t, e), null, e)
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
 * Text effects ([EffectType.isText]): the letters of a Text element drawn one by one, each moved,
 * turned, scaled, colored or hidden by the effects together, in the picture's pixels (the caller
 * places them in the frame). Several text effects add up (a wave and rainbow letters, …).
 */
object TextFx {

    /** 0..1 from three numbers (the same every time). */
    private fun hash(a: Int, b: Int, c: Int): Float {
        var h = a * 374761393 + b * 668265263 + c * 1274126177
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFFFF) / 16777215f
    }

    private fun smooth(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * (3 - 2 * k) }

    /** When letter [i] of [n] starts (0..1-[dur]) for a wave of letters one after another. */
    private fun startOf(i: Float, n: Int, dur: Float) = if (n <= 1) 0f else i / (n - 1f) * (1f - dur)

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

    /** [s] as a paint over its box (its edges go on outside). */
    private fun sheetShader(s: TextSheet) = android.graphics.BitmapShader(s.bmp, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP).apply {
        setLocalMatrix(android.graphics.Matrix().apply { setRectToRect(android.graphics.RectF(0f, 0f, s.bmp.width.toFloat(), s.bmp.height.toFloat()), s.box, android.graphics.Matrix.ScaleToFit.FILL) })
    }

    /** Draws [l]'s letters at loop time [t] with the text effects [mods] into [c] (picture pixels). */
    fun draw(c: Canvas, l: TextPictures.TextLayout, mods: List<Effect>, t: Float) {
        val n = l.glyphs.size
        if (n == 0) return
        val looks = Array(n) { TextLook() }
        val deco = TextDeco()
        var cursorAfter = -2
        var cursorStyle = 0
        var cursorColor = 0
        val h = l.glyphH
        for (m0 in mods) {
            if (!m0.on || m0.opacity <= 0f) continue
            // a free direction: one of its own, and the way each letter is moved by it turned from there
            val free = com.subspace.stickerlab.data.FreeDirection.parts(m0)
            val m = free?.first ?: m0
            val was = if (free != null) FloatArray(n * 2) { i -> if (i % 2 == 0) looks[i / 2].dx else looks[i / 2].dy } else null
            val speed = m.i("speed")
            val tt = if (!m.timing.isLinear || m.offset != 0f) m.timing.warp(shifted(t, m.offset), kotlin.math.abs(speed).coerceAtLeast(1)) else t
            when (m.type) {
                EffectType.TEXT_WAVE -> {
                    val perWave = 2f + m.p("length") * 14f
                    val a = Math.toRadians(m.p("angle").toDouble())
                    val ax = kotlin.math.sin(a).toFloat(); val ay = kotlin.math.cos(a).toFloat()
                    for (g in l.glyphs) {
                        val ph = TAU * speed * tt - TAU * g.index / perWave
                        val v = m.p("amount") * 0.35f * h * sin(ph)
                        looks[g.index].dy -= v * ay
                        looks[g.index].dx += v * ax
                        looks[g.index].rot -= m.p("tilt") * 25f * kotlin.math.cos(ph)
                    }
                }
                EffectType.TEXT_JUMP, EffectType.TEXT_POP -> {
                    val u = frac(tt * speed.coerceAtLeast(1))
                    val dur = 0.15f + 0.5f * (1f - m.p("spread"))
                    for (g in l.glyphs) {
                        val start = startOf(TextFxMore.ordered(m, g.index, n), n, dur)
                        val x = (u - start) / dur
                        if (x !in 0f..1f) continue
                        val k = sin(PIF * x)
                        val lk = looks[g.index]
                        if (m.type == EffectType.TEXT_JUMP) {
                            lk.dy -= m.p("amount") * 0.6f * h * k
                            val sq = m.p("squash") * 0.25f * k
                            lk.rot += m.p("tilt") * 30f * k
                            lk.sy *= 1f + sq; lk.sx *= 1f - sq * 0.6f
                        } else {
                            val s = 1f + m.p("amount") * 0.7f * k
                            lk.sx *= s; lk.sy *= s
                            lk.rot += m.p("tilt") * 30f * k
                        }
                    }
                }
                EffectType.TEXT_TYPE -> {
                    val u = frac(tt * speed.coerceAtLeast(1))
                    val hold = m.p("hold").coerceIn(0f, 0.9f)
                    val erase = m.p("erase") > 0.5f
                    val typing = if (erase) (1f - hold) / 2f else 1f - hold
                    val shownCount = when {
                        u < typing -> floor(u / typing * (n + 1)).toInt()
                        !erase || u < typing + hold -> n
                        else -> n - floor((u - typing - hold) / typing * (n + 1)).toInt()
                    }.coerceIn(0, n).let { if (m.p("words") > 0.5f) TextFxMore.wordStart(l, it) else it }
                    for (g in l.glyphs) if (g.index >= shownCount) looks[g.index].shown = false
                    val pop = m.p("pop")
                    if (pop > 0f && u < typing) {
                        // the letter just typed swells and settles
                        val since = u / typing * (n + 1) - shownCount
                        l.glyphs.getOrNull(shownCount - 1)?.let { g ->
                            val s = 1f + pop * 0.6f * (1f - since.coerceIn(0f, 1f))
                            looks[g.index].sx *= s; looks[g.index].sy *= s
                        }
                    }
                    cursorColor = m.c("cursorColor")
                    cursorStyle = m.i("cursorStyle")
                    if (m.p("cursor") > 0.5f) {
                        // blinks while it waits, steady while typing
                        val busy = u < typing || (erase && u >= typing + hold)
                        if (busy || frac(u * m.i("blink")) < 0.5f) cursorAfter = shownCount - 1
                    }
                }
                EffectType.TEXT_SHAKE -> {
                    val amp = m.p("amount") * 0.12f * h
                    val nn = speed.coerceAtLeast(1)
                    for (g in l.glyphs) {
                        val lk = looks[g.index]
                        val sd = g.index * 1.7f + 0.3f
                        if (m.i("axis") != 2) lk.dx += amp * jitter(tt, nn, sd)
                        if (m.i("axis") != 1) lk.dy += amp * jitter(tt, nn, sd + 3.1f)
                        lk.rot += m.p("twist") * 18f * jitter(tt, nn, sd + 6.7f)
                    }
                }
                EffectType.TEXT_RAINBOW -> {
                    val sat = m.p("saturation")
                    for (g in l.glyphs) {
                        val hue = ((speed * tt + g.index * m.p("spread") * 0.25f) * 360f).let { ((it % 360f) + 360f) % 360f }
                        val a = Color.alpha(l.settings.colorArgb)
                        looks[g.index].color = Color.HSVToColor(a, floatArrayOf(hue, sat, m.p("bright")))
                    }
                }
                EffectType.TEXT_FADE -> {
                    val (phase, p) = inHoldOut(frac(tt * speed.coerceAtLeast(1)), m.p("hold"), m.p("out") > 0.5f)
                    val dur = 0.15f + 0.85f * (1f - m.p("spread"))
                    for (g in l.glyphs) {
                        val a = smooth((p - startOf(TextFxMore.ordered(m, g.index, n), n, dur)) / dur)
                        val lk = looks[g.index]
                        val on = when (phase) { 0 -> a; 1 -> 1f; else -> 1f - a }
                        lk.alpha *= on
                        lk.dy += m.p("rise") * 0.6f * h * (1f - on)
                        val s = 1f - m.p("grow") * 0.8f * (1f - on)
                        lk.sx *= s; lk.sy *= s
                        if (m.p("soft") > 0f) lk.blur = kotlin.math.max(lk.blur, m.p("soft") * 0.15f * h * (1f - on))
                    }
                }
                EffectType.TEXT_SPIN -> if (speed != 0) {
                    val u = frac(tt * kotlin.math.abs(speed))
                    val dur = 0.3f + 0.7f * (1f - m.p("spread"))
                    val flip = m.p("flip") > 0.5f
                    for (g in l.glyphs) {
                        val deg = kotlin.math.sign(speed.toFloat()) * 360f * smooth((u - startOf(TextFxMore.ordered(m, g.index, n), n, dur)) / dur)
                        val lk = looks[g.index]
                        if (!flip) lk.rot += deg
                        else kotlin.math.cos(Math.toRadians(deg.toDouble())).toFloat().let { if (m.i("axis") == 1) lk.sy *= it else lk.sx *= it }
                    }
                }
                EffectType.TEXT_SWING -> {
                    // turned about the top of the letter: about its middle, then moved
                    val r = l.ascent * when (m.i("pivot")) { 1 -> -0.35f; 2 -> 0f; else -> 0.6f }
                    for (g in l.glyphs) {
                        val deg = m.p("amount") * 35f * sin(TAU * (speed * tt - g.index * m.p("spread") * 0.15f))
                        val th = Math.toRadians(deg.toDouble())
                        val lk = looks[g.index]
                        lk.rot += deg
                        lk.dx += (-r * kotlin.math.sin(th)).toFloat()
                        lk.dy += (r * (kotlin.math.cos(th) - 1)).toFloat()
                    }
                }
                EffectType.TEXT_SCATTER -> {
                    val (phase, p) = inHoldOut(frac(tt * speed.coerceAtLeast(1)), m.p("hold"), true)
                    // how far out: 1 = scattered, 0 = in line
                    val away = when (phase) { 0 -> 1f - smooth(p); 1 -> 0f; else -> smooth(p) }
                    if (away > 0f) {
                        val seed = m.i("seed")
                        val from = m.i("from")
                        val mid = l.glyphs.sumOf { (it.x + it.width / 2).toDouble() }.toFloat() / n
                        val midBase = l.glyphs.sumOf { it.baseline.toDouble() }.toFloat() / n
                        for (g in l.glyphs) {
                            // all around, or within a fan from one side
                            val r1 = hash(g.index, seed, 1)
                            val ang = when (from) {
                                1 -> TAU * (-0.25f + (r1 - 0.5f) * 0.2f)
                                2 -> TAU * (0.25f + (r1 - 0.5f) * 0.2f)
                                3 -> TAU * (0.5f + (r1 - 0.5f) * 0.2f)
                                4 -> TAU * (r1 - 0.5f) * 0.2f
                                else -> TAU * r1
                            }
                            val dist = m.p("amount") * h * (1.5f + 2.5f * hash(g.index, seed, 2)) * away
                            val lk = looks[g.index]
                            if (from == 5) {
                                // all gathered in the middle of the text
                                lk.dx += (mid - g.x - g.width / 2) * away
                                lk.dy += (midBase - g.baseline) * away
                                lk.sx *= 1f - 0.7f * away; lk.sy *= 1f - 0.7f * away
                            } else {
                                lk.dx += dist * kotlin.math.cos(ang); lk.dy += dist * sin(ang)
                            }
                            lk.rot += m.p("twist") * 360f * (hash(g.index, seed, 3) - 0.5f) * 2f * away
                            lk.alpha *= 1f - 0.8f * away
                        }
                    }
                }
                EffectType.TEXT_FLICKER -> {
                    val steps = speed.coerceAtLeast(1) * 4
                    val step = (frac(tt) * steps).toInt() % steps
                    val seed = m.i("seed")
                    val dim = m.p("dim")
                    for (g in l.glyphs) {
                        if (hash(g.index, step, seed) < m.p("amount") * 0.5f) {
                            looks[g.index].alpha *= dim + (1f - dim) * 0.5f * hash(g.index, step, seed + 7)
                            if (Color.alpha(m.c("color")) > 0) looks[g.index].color = m.c("color")
                        }
                    }
                }
                EffectType.TEXT_GRADIENT -> {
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
                        val mid = m.c("mid")
                        val k = v.coerceIn(0f, 1f)
                        val c0 = if (Color.alpha(mid) == 0) Gradients.lerpArgb(from, to, k)
                        else if (k < 0.5f) Gradients.lerpArgb(from, mid, k * 2f) else Gradients.lerpArgb(mid, to, k * 2f - 1f)
                        // the transparency of the text itself stays
                        val a = Color.alpha(c0) * Color.alpha(l.settings.colorArgb) / 255
                        looks[g.index].color = Color.argb(a, Color.red(c0), Color.green(c0), Color.blue(c0))
                    }
                }
                EffectType.TEXT_DROP -> {
                    val (phase, p) = inHoldOut(frac(tt * speed.coerceAtLeast(1)), m.p("hold"), true)
                    val dur = 0.35f + 0.65f * (1f - m.p("spread"))
                    val height = m.p("amount") * 3f * h
                    val bounce = m.p("bounce")
                    // the side they come from; they leave by the opposite one
                    val from = m.i("from")
                    val sx = when (from) { 2 -> -1f; 3 -> 1f; else -> 0f }
                    val sy = when (from) { 0 -> -1f; 1 -> 1f; else -> 0f }
                    for (g in l.glyphs) {
                        if (phase == 1) continue
                        val x = ((p - startOf(TextFxMore.ordered(m, g.index, n), n, dur)) / dur).coerceIn(0f, 1f)
                        val lk = looks[g.index]
                        if (phase == 0) {
                            // falls in (faster and faster), lands, bounces up a little and settles
                            val y = if (x < 0.6f) 1f - (x / 0.6f).let { it * it } else bounce * 0.25f * sin(PIF * (x - 0.6f) / 0.4f)
                            lk.dx += sx * height * y; lk.dy += sy * height * y
                            lk.alpha *= (x * 5f).coerceAtMost(1f)
                        } else {
                            // falls away below
                            lk.dx -= sx * height * x * x; lk.dy -= sy * height * x * x
                            lk.alpha *= 1f - x
                        }
                    }
                }
                else -> TextFxMore.apply(m, tt, l, looks, deco)
            }
            if (free != null && was != null) {
                val a = Math.toRadians(free.second.toDouble()); val ca = kotlin.math.cos(a).toFloat(); val sa = kotlin.math.sin(a).toFloat()
                for (i in 0 until n) {
                    val dx = looks[i].dx - was[i * 2]; val dy = looks[i].dy - was[i * 2 + 1]
                    looks[i].dx = was[i * 2] + dx * ca - dy * sa; looks[i].dy = was[i * 2 + 1] + dx * sa + dy * ca
                }
            }
        }
        c.save()
        c.scale(l.scale, l.scale)
        if (deco.clipBox) c.clipRect(0f, 0f, l.w / l.scale, l.h / l.scale)
        val paint = l.paint()
        val baseFace = paint.typeface
        val t0 = l.settings
        val path = android.graphics.Path()
        val seg = android.graphics.Path()
        fun place(g: TextPictures.Glyph, lk: TextLook, ox: Float = 0f, oy: Float = 0f) {
            val cx = g.x + g.width / 2; val cy = g.baseline - l.ascent * 0.35f
            c.translate(lk.dx + ox, lk.dy + oy)
            if (lk.rot != 0f || lk.sx != 1f || lk.sy != 1f) {
                c.rotate(lk.rot, cx, cy)
                c.scale(lk.sx, lk.sy, cx, cy)
            }
        }
        fun glyphText(g: TextPictures.Glyph, lk: TextLook): Pair<String, Float> {
            val s = lk.text ?: return g.text to g.x
            return s to g.x + (g.width - paint.measureText(s)) / 2
        }
        fun face(lk: TextLook) {
            paint.typeface = when (lk.face) {
                1 -> android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
                2 -> android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
                3 -> android.graphics.Typeface.create(baseFace, android.graphics.Typeface.BOLD_ITALIC)
                else -> baseFace
            }
        }
        fun letter(g: TextPictures.Glyph, lk: TextLook, ox: Float = 0f, oy: Float = 0f) {
            c.save()
            place(g, lk, ox, oy)
            val keep = paint.alpha
            if (lk.alpha < 1f) paint.alpha = (keep * lk.alpha.coerceIn(0f, 1f)).toInt()
            val blur = lk.blur
            if (blur > 0.5f) paint.maskFilter = android.graphics.BlurMaskFilter(blur, android.graphics.BlurMaskFilter.Blur.NORMAL)
            val (txt, x) = glyphText(g, lk)
            val shards = lk.shards
            if (shards != null) {
                for (s in shards) {
                    c.save(); c.translate(s.dx, s.dy); c.rotate(s.rot, s.cx, s.cy); c.clipPath(s.cut)
                    c.drawText(txt, x, g.baseline, paint); c.restore()
                }
            } else if (lk.slice != 0f) {
                // the top half moved aside, the bottom half in place
                val cut = g.baseline - l.ascent * 0.45f
                c.save(); c.clipRect(x - l.glyphH, cut - l.glyphH * 2, x + g.width + l.glyphH, cut)
                c.drawText(txt, x + lk.slice, g.baseline, paint); c.restore()
                c.save(); c.clipRect(x - l.glyphH, cut, x + g.width + l.glyphH, cut + l.glyphH * 2)
                c.drawText(txt, x, g.baseline, paint); c.restore()
            } else c.drawText(txt, x, g.baseline, paint)
            paint.maskFilter = null
            paint.alpha = keep
            c.restore()
        }
        fun visible(lk: TextLook) = lk.shown && lk.alpha > 0f
        // what is added behind the letters, and copies of the whole text
        paint.style = Paint.Style.FILL
        val placeAt = { g: TextPictures.Glyph -> place(g, looks[g.index]) }
        for (d in deco.under) d.draw(c, paint, placeAt)
        for (cp in deco.copies) {
            c.save(); c.concat(cp.m); paint.style = Paint.Style.FILL
            for (g in l.glyphs) {
                val lk = looks[g.index]
                if (!visible(lk)) continue
                face(lk); paint.color = if (cp.color != 0) cp.color else lk.color ?: t0.colorArgb
                val keep = lk.alpha; lk.alpha *= cp.alpha; letter(g, lk); lk.alpha = keep
            }
            c.restore()
        }
        val sheeted = deco.mask != null || deco.tint != null
        if (sheeted) c.saveLayer(null, null)
        // paper scraps behind (ransom note)
        paint.style = Paint.Style.FILL
        for (g in l.glyphs) {
            val lk = looks[g.index]
            val back = lk.back ?: continue
            if (!visible(lk)) continue
            c.save(); place(g, lk)
            paint.color = back
            paint.alpha = (Color.alpha(back) * lk.alpha.coerceIn(0f, 1f)).toInt()
            val pad = l.glyphH * 0.06f
            var top = g.baseline - l.ascent - pad * 0.5f
            var bottom = g.baseline + l.glyphH * 0.12f + pad
            when (deco.backStyle) {
                1 -> { top = g.baseline + l.glyphH * 0.04f; bottom = top + l.glyphH * 0.09f }
                2 -> { top = g.baseline - l.ascent * 0.38f; bottom = top + l.glyphH * 0.09f }
                3 -> top = (top + bottom) / 2
            }
            val x0 = g.x - pad; val x1 = g.x + g.width + pad
            if (deco.backRound <= 0f) c.drawRect(x0, top, x1, bottom, paint)
            else {
                val r = deco.backRound * kotlin.math.min(x1 - x0, bottom - top) / 2
                c.drawRoundRect(x0, top, x1, bottom, r, r, paint)
            }
            c.restore()
        }
        // the solid 3D side: copies stepping away behind the letters
        if (deco.extDepth > 0f) {
            val steps = (deco.extDepth / (l.glyphH * 0.012f)).toInt().coerceIn(2, 48)
            paint.style = Paint.Style.FILL
            for (k in steps downTo 1) {
                val d = deco.extDepth * k / steps
                val shade = if (Color.alpha(deco.extFar) > 0) Gradients.lerpArgb(deco.extColor, deco.extFar, (k - 1f) / (steps - 1f))
                else Gradients.lerpArgb(deco.extColor, Color.argb(Color.alpha(deco.extColor), 0, 0, 0), 0.35f * k / steps)
                for (g in l.glyphs) {
                    val lk = looks[g.index]
                    if (!visible(lk)) continue
                    paint.color = shade
                    face(lk)
                    letter(g, lk, deco.extDx * d, deco.extDy * d)
                }
            }
        }
        // neon / chase glow
        for (g in l.glyphs) {
            val lk = looks[g.index]
            if (lk.glow <= 0f || !visible(lk)) continue
            face(lk)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = l.glyphH * 0.08f
            paint.color = lk.glowColor
            paint.alpha = (255 * lk.glow.coerceIn(0f, 1f) * lk.alpha.coerceIn(0f, 1f)).toInt()
            val keepA = lk.alpha; lk.alpha = 1f
            lk.blur = max(lk.blur, l.glyphH * 0.18f)
            letter(g, lk)
            lk.blur = 0f; lk.alpha = keepA
        }
        // the outlines of all letters first, then their fills (as the whole text is drawn)
        if (l.stroke > 0f && Color.alpha(t0.outlineArgb) > 0) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = l.stroke
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = t0.outlineArgb
            for (g in l.glyphs) {
                val lk = looks[g.index]
                if (visible(lk) && lk.write < 0f && !lk.tube) { face(lk); letter(g, lk) }
            }
        }
        paint.style = Paint.Style.FILL
        for (g in l.glyphs) {
            val lk = looks[g.index]
            if (!visible(lk)) continue
            face(lk)
            val col = lk.color ?: t0.colorArgb
            if (lk.split > 0f) {
                // two colored copies to the sides (red and cyan)
                val a = deco.splitA; val b = deco.splitB
                paint.color = Color.argb(Color.alpha(col) * 3 / 4 * Color.alpha(a) / 255, Color.red(a), Color.green(a), Color.blue(a))
                letter(g, lk, -lk.split, 0f)
                paint.color = Color.argb(Color.alpha(col) * 3 / 4 * Color.alpha(b) / 255, Color.red(b), Color.green(b), Color.blue(b))
                letter(g, lk, lk.split, 0f)
            }
            if (lk.write >= 0f) {
                // handwriting: the letter's outline drawn up to [write] along its strokes, then filled
                val (txt, x) = glyphText(g, lk)
                path.reset(); paint.getTextPath(txt, 0, txt.length, x, g.baseline, path)
                val pm = android.graphics.PathMeasure(path, false)
                var total = 0f
                do { total += pm.length } while (pm.nextContour())
                var left = total * lk.write
                seg.reset()
                val pm2 = android.graphics.PathMeasure(path, false)
                do {
                    val len = pm2.length
                    if (left <= 0f) break
                    pm2.getSegment(0f, kotlin.math.min(len, left), seg, true)
                    left -= len
                } while (pm2.nextContour())
                c.save(); place(g, lk)
                if (lk.writeFill > 0f) {
                    paint.style = Paint.Style.FILL; paint.color = col
                    paint.alpha = (Color.alpha(col) * lk.writeFill * lk.alpha.coerceIn(0f, 1f)).toInt()
                    c.drawPath(path, paint)
                }
                paint.style = Paint.Style.STROKE; paint.strokeWidth = l.glyphH * 0.035f * deco.penWeight
                paint.strokeCap = Paint.Cap.ROUND; paint.strokeJoin = Paint.Join.ROUND
                paint.color = lk.pen; paint.alpha = (Color.alpha(lk.pen) * lk.alpha.coerceIn(0f, 1f)).toInt()
                c.drawPath(seg, paint)
                paint.style = Paint.Style.FILL
                c.restore()
                continue
            }
            if (lk.tube) {
                // hollow neon tube with a bright core
                paint.style = Paint.Style.STROKE; paint.strokeJoin = Paint.Join.ROUND
                paint.strokeWidth = l.glyphH * 0.05f; paint.color = col
                letter(g, lk)
                paint.strokeWidth = l.glyphH * 0.015f
                paint.color = Gradients.lerpArgb(col, Color.WHITE, 0.7f)
                letter(g, lk)
                paint.style = Paint.Style.FILL
                continue
            }
            paint.color = col
            deco.fill?.let { paint.shader = sheetShader(it) }
            letter(g, lk)
            paint.shader = null
            if (lk.fillFrac > 0f) {
                // karaoke: the sung part in its color
                c.save()
                val (_, x) = glyphText(g, lk)
                c.clipRect(x + lk.dx - l.glyphH, g.baseline + lk.dy - l.glyphH * 2, x + lk.dx + g.width * lk.fillFrac, g.baseline + lk.dy + l.glyphH)
                paint.color = lk.fillColor
                letter(g, lk)
                c.restore()
            }
        }
        paint.typeface = baseFace
        if (sheeted) {
            for ((sh, mode) in listOf(deco.tint to android.graphics.PorterDuff.Mode.SRC_ATOP, deco.mask to android.graphics.PorterDuff.Mode.DST_IN)) {
                sh ?: continue
                c.drawPaint(Paint(Paint.FILTER_BITMAP_FLAG).apply { shader = sheetShader(sh); xfermode = android.graphics.PorterDuffXfermode(mode) })
            }
            c.restore()
        }
        paint.style = Paint.Style.FILL
        for (d in deco.over) { d.draw(c, paint, placeAt); paint.style = Paint.Style.FILL }
        // drips under melting letters
        for ((k, d) in deco.drips.withIndex()) {
            paint.style = Paint.Style.FILL; paint.color = deco.dripColors[k]
            c.drawRoundRect(d[0] - d[2] / 2, d[1], d[0] + d[2] / 2, d[1] + d[3], d[2] / 2, d[2] / 2, paint)
            c.drawCircle(d[0], d[1] + d[3], d[2] * 0.85f, paint)
        }
        // glints
        for ((k, sp) in deco.sparkles.withIndex()) {
            val x = sp[0]; val y = sp[1]; val r = sp[2]
            path.reset()
            val own = com.subspace.stickerlab.data.ParamPick.of(deco.sparkleShape.toFloat())
            if (own != null) OwnShape.path(path, own, x, y, r) else when (deco.sparkleShape) {
                1 -> MarkShapes.path(path, MarkShapes.STAR, x, y, r)
                2 -> path.addCircle(x, y, r * 0.55f, android.graphics.Path.Direction.CW)
                3 -> MarkShapes.path(path, MarkShapes.HEART, x, y, r)
                4 -> MarkShapes.path(path, MarkShapes.DIAMOND, x, y, r)
                5 -> MarkShapes.path(path, MarkShapes.RING, x, y, r)
                else -> {
                    path.moveTo(x, y - r); path.quadTo(x, y, x + r, y); path.quadTo(x, y, x, y + r)
                    path.quadTo(x, y, x - r, y); path.quadTo(x, y, x, y - r)
                }
            }
            paint.style = Paint.Style.FILL
            paint.color = if (deco.sparkleRainbow) Color.HSVToColor(Color.alpha(deco.sparkleColor), floatArrayOf((k * 137f) % 360f, 0.7f, 1f)) else deco.sparkleColor
            paint.alpha = (Color.alpha(deco.sparkleColor) * sp[3].coerceIn(0f, 1f)).toInt()
            c.drawPath(path, paint)
        }
        if (cursorAfter >= -1) {
            val g = l.glyphs.getOrNull(cursorAfter)
            val first = l.glyphs.first()
            val x = if (g != null) g.x + g.width + l.glyphH * 0.04f else first.x
            val base = g?.baseline ?: first.baseline
            paint.color = if (Color.alpha(cursorColor) > 0) cursorColor else t0.colorArgb
            when (cursorStyle) {
                1 -> c.drawRect(x, base + l.glyphH * 0.02f, x + l.ascent * 0.5f, base + l.glyphH * 0.08f, paint)
                2 -> { paint.alpha = paint.alpha * 2 / 3; c.drawRect(x, base - l.ascent * 0.85f, x + l.ascent * 0.5f, base + l.glyphH * 0.08f, paint) }
                else -> c.drawRect(x, base - l.ascent * 0.85f, x + l.glyphH * 0.06f, base + l.glyphH * 0.08f, paint)
            }
        }
        c.restore()
    }
}
