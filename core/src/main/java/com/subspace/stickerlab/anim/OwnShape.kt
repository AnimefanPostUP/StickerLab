package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.subspace.stickerlab.data.ParamPick
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.ShapePicks
import com.subspace.stickerlab.data.Effect
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Particle shapes in effects ([ShapePicks]): an effect whose shape setting holds a picked particle shape is drawn as with
 * its hearts (or stars), and while it draws, the outline functions they come from ([Shapes.heart], [Gx.heart], …) give the
 * outline of the picked shape instead. So fills, lines, gradients and masks of the effect all work with it.
 */
object OwnShape {
    private const val ID = "own.shape"
    private class Now(val id: Int, val mark: String)
    private val now = ThreadLocal<Now?>()

    /** [mods] with every picked shape turned into what the effects can draw. */
    fun ready(mods: List<Effect>): List<Effect> = if (mods.none { picked(it) != null || CopyDepth.hides(it) }) mods else mods.map { ready(CopyDepth.alone(it)) }

    private fun picked(m: Effect): Int? {
        // (cheap for the many effects without: nothing is looked up unless a value is that large)
        if (m.params.none { it.value >= ParamPick.BASE }) return null
        val k = ShapePicks.of(m.type) ?: return null
        return if (k.mark.isEmpty()) null else ParamPick.of(m.p(k.key))
    }

    private fun ready(m: Effect): Effect {
        val id = picked(m) ?: return m
        val k = ShapePicks.of(m.type)!!
        return m.copy(params = m.params + (k.key to k.via.toFloat()) + (ID to id.toFloat()))
    }

    /** [draw] with the shape of [m] (of [ready]) in place of its hearts or stars. */
    internal inline fun <T> during(m: Effect, draw: () -> T): T {
        val id = m.params[ID] ?: return draw()
        val was = swap(id, m)
        try { return draw() } finally { put(was) }
    }

    @PublishedApi internal fun swap(id: Float, m: Effect): Any? { val was = now.get(); now.set(Now(Math.round(id), ShapePicks.of(m.type)?.mark ?: "heart")); return was }
    @PublishedApi internal fun put(was: Any?) { now.set(was as Now?) }

    /** Puts the picked shape into [path] in place of a [mark] of radius [r]; false = none is picked: draw the mark. */
    fun instead(mark: String, path: Path, x: Float, y: Float, r: Float, turn: Float = 0f): Boolean {
        val n = now.get() ?: return false
        if (n.mark != mark) return false
        path(path, n.id, x, y, r, turn)
        return true
    }

    /** [path] becomes the outline of particle shape [id] with radius [r] around ([x], [y]), turned by [turn] (radians). */
    fun path(path: Path, id: Int, x: Float, y: Float, r: Float, turn: Float = 0f) {
        path.reset()
        val m = Matrix().apply { setScale(r, r); if (turn != 0f) postRotate(Math.toDegrees(turn.toDouble()).toFloat()); postTranslate(x, y) }
        path.addPath(outline(id), m)
    }

    private val outlines = ConcurrentHashMap<Int, Path>()

    /** The outline of particle shape [id] at radius 1 around 0,0 (holes run the other way round). */
    fun outline(id: Int): Path = outlines.getOrPut(id) {
        // (another element's is put here by [ofElement]; one that is gone, or none, is a dot)
        if (id >= ParamPick.TRAILS && id - ParamPick.TRAILS in TrailTextures.defs.indices) return@getOrPut trail(id - ParamPick.TRAILS)
        val i = if (id in ParticleSpecs.SHAPES.indices && id != ParticleSpecs.SHAPE_IMAGE) id else 0
        val was = now.get()
        // (the particles' own heart is drawn with the functions this replaces)
        now.set(null)
        try { traced(i) } finally { now.set(was) }
    }

    private const val SIZE = 256

    /** The outline of trail texture [i], as long as a shape is wide and in its own proportions. */
    private fun trail(i: Int): Path {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val r = SIZE / 2f - 4f; val tall = r * TrailTextures.H / TrailTextures.W
        Canvas(bmp).drawBitmap(TrailTextures.bitmap(i), null, RectF(SIZE / 2f - r, SIZE / 2f - tall, SIZE / 2f + r, SIZE / 2f + tall), Paint(Paint.FILTER_BITMAP_FLAG))
        return traced(bmp, r)
    }

    /** Elements' outlines from here on; the ones of other moments make room for new ones after [KEPT]. */
    private const val FROM = 1_000_000
    private const val KEPT = 256
    private val elements = LinkedHashMap<Int, Int>()
    private var count = 0

    /**
     * [mods] with every shape that is another element's outline ([ParamPick.ELEMENT]) turned into the number of that outline as the
     * element looks now; the effect's own shape where there is none.
     */
    internal fun Effects.withElements(mods: List<Effect>, ctx: EffectContext): List<Effect> {
        if (mods.none { ParamPick.byElement(it) }) return mods
        return mods.map { m ->
            if (!ParamPick.byElement(m)) return@map m
            val id = if (!m.on) null else ofElement(m, ctx)
            m.copy(params = m.params.mapValues { (k, v) -> if (v != ParamPick.ELEMENT_VALUE) v else if (id != null) (ParamPick.BASE + id).toFloat() else m.spec.param(k)?.default ?: 0f })
        }
    }

    private fun ofElement(m: Effect, ctx: EffectContext): Int? {
        val of = m.cutElement ?: return null; val draw = ctx.drawOther ?: return null; val box = ctx.otherBox?.invoke(of) ?: return null
        if (box.width() < 1f || box.height() < 1f) return null
        val r = SIZE / 2f - 4f; val k = 2f * r / maxOf(box.width(), box.height())
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.translate(SIZE / 2f, SIZE / 2f); c.scale(k, k); c.translate(-box.centerX(), -box.centerY())
        if (!draw(of, c)) { bmp.recycle(); return null }
        // the same outline (it stands still, or the loop plays on) keeps its number, and with it all that was made of it
        val px = IntArray(SIZE * SIZE); bmp.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE)
        var key = 7; for (p in px) key = key * 31 + (p ushr 26)
        synchronized(elements) {
            elements.remove(key)?.let { elements[key] = it; bmp.recycle(); return it }
            val id = FROM + count++ % (FROM * 9)
            outlines[id] = traced(bmp, r)
            elements[key] = id
            if (elements.size > KEPT) elements.entries.first().let { (old, gone) -> elements.remove(old); outlines.remove(gone); ShapeField.forget(gone) }
            return id
        }
    }

    private fun traced(id: Int): Path {
        val (ex, ey) = if (id >= ParticleShapes.FIRST) ParticleShapes.extents(id) else 2f to 2f
        val r = (SIZE / 2f - 4f) / maxOf(ex, ey, 1f)
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.translate(SIZE / 2f, SIZE / 2f)
        ParticleDrawer(1f).body(c, id, r)
        return traced(bmp, r)
    }

    /** The outline of what is drawn in [bmp] (a radius is [r] pixels there); [bmp] is gone afterwards. */
    private fun traced(bmp: Bitmap, r: Float): Path {
        val px = IntArray(SIZE * SIZE)
        bmp.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE)
        bmp.recycle()
        val a = FloatArray(px.size) { val x = it % SIZE; val y = it / SIZE; if (x == 0 || y == 0 || x == SIZE - 1 || y == SIZE - 1) 0f else (px[it] ushr 24) / 255f }
        // soft shapes (smoke, glows) end where they are about a third as strong as at their strongest
        val level = (a.max() * 0.35f).coerceAtLeast(0.02f)
        return trace(a, SIZE, SIZE, level) { v -> (v + 0.5f - SIZE / 2f) / r }
    }

    /** The edge of where [a] ([w] × [h]) is at least [level] as a path; [at] = a place in the picture → in the path. */
    private fun trace(a: FloatArray, w: Int, h: Int, level: Float, at: (Float) -> Float): Path {
        val out = Path()
        edges(a, w, h, level) { xs, ys ->
            val keep = simpler(xs, ys)
            out.moveTo(at(xs[keep[0]]), at(ys[keep[0]]))
            for (k in 1 until keep.size) out.lineTo(at(xs[keep[k]]), at(ys[keep[k]]))
            out.close()
        }
        return out
    }

    /** The edge of where [a] ([w] × [h]) is at least [level], as closed lines with the inside on their left, each given to [line]. */
    internal fun edges(a: FloatArray, w: Int, h: Int, level: Float, line: (List<Float>, List<Float>) -> Unit) {
        // a point lies on the side between two neighbors: (x, y)–(x + 1, y) = 2i, (x, y)–(x, y + 1) = 2i + 1
        val next = IntArray(w * h * 2) { -1 }
        for (y in 0 until h - 1) for (x in 0 until w - 1) {
            val i = y * w + x
            val k = (if (a[i] >= level) 1 else 0) or (if (a[i + 1] >= level) 2 else 0) or (if (a[i + w + 1] >= level) 4 else 0) or (if (a[i + w] >= level) 8 else 0)
            if (k == 0 || k == 15) continue
            val t = 2 * i; val l = 2 * i + 1; val rt = 2 * (i + 1) + 1; val b = 2 * (i + w)
            when (k) {
                1 -> next[l] = t; 2 -> next[t] = rt; 4 -> next[rt] = b; 8 -> next[b] = l
                3 -> next[l] = rt; 6 -> next[t] = b; 12 -> next[rt] = l; 9 -> next[b] = t
                14 -> next[t] = l; 13 -> next[rt] = t; 11 -> next[b] = rt; 7 -> next[l] = b
                5 -> { next[l] = t; next[rt] = b }
                10 -> { next[t] = rt; next[b] = l }
            }
        }
        for (s in next.indices) {
            if (next[s] < 0) continue
            val xs = ArrayList<Float>(); val ys = ArrayList<Float>()
            var e = s
            while (e >= 0 && next[e] >= 0) {
                val i = e / 2; val j = if (e % 2 == 0) i + 1 else i + w
                val f = ((level - a[i]) / (a[j] - a[i]).let { if (abs(it) < 1e-6f) 1e-6f else it }).coerceIn(0f, 1f)
                xs += (i % w) + if (e % 2 == 0) f else 0f; ys += (i / w) + if (e % 2 == 0) 0f else f
                val n = next[e]; next[e] = -1; e = n
            }
            // (specks of a pixel or two: not worth a line)
            if (xs.size >= 8) line(xs, ys)
        }
    }

    /** Which points of a closed line are enough for it to stay within a fifth of a pixel. */
    private fun simpler(xs: List<Float>, ys: List<Float>): List<Int> {
        val n = xs.size
        val on = BooleanArray(n + 1)
        fun go(a: Int, b: Int) {
            if (b - a < 2) return
            val ax = xs[a]; val ay = ys[a]; val bx = xs[b % n]; val by = ys[b % n]
            val dx = bx - ax; val dy = by - ay; val l = hypot(dx, dy)
            var far = 0.2f; var at = -1
            for (i in a + 1 until b) {
                val d = if (l < 1e-3f) hypot(xs[i] - ax, ys[i] - ay) else abs((xs[i] - ax) * dy - (ys[i] - ay) * dx) / l
                if (d > far) { far = d; at = i }
            }
            if (at < 0) return
            on[at] = true
            go(a, at); go(at, b)
        }
        on[0] = true; on[n / 2] = true
        go(0, n / 2); go(n / 2, n)
        return (0 until n).filter { on[it] }
    }
}
