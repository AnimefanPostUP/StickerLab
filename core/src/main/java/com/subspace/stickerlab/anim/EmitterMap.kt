package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ParticleSpecs
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The picture of a system's "Picture" emitter: [bitmap], and [on] = from its pixels to the system's space when the particles are born on it where it is in the scene. */
class EmitterPicture(val bitmap: Bitmap, val on: Matrix? = null)

/**
 * Where particles are born on a shape or a picture: every place of it (a pixel of a small copy) with how many are born there,
 * which way its outer skin faces there (that of the nearest edge) and its color.
 */
class EmitterMap private constructor(private val base: Base, private val at: IntArray, private val upTo: FloatArray, /** Born on the edge line itself, not in the pixels along it. */ private val line: Boolean) {
    /** The shape itself: the same for all settings of who is born where. */
    internal class Base(val w: Int, val h: Int, val alpha: FloatArray, val rgb: IntArray, /** Outer edge pixels. */ val edge: IntArray, /** Of each pixel inside: the nearest of [edge], and how far that is (px). */ val near: IntArray, val far: FloatArray, /** Which way each of [edge] faces. */ val nx: FloatArray, val ny: FloatArray, /** How far from the middle of each of [edge] its outline runs, the way it faces (px). */ val off: FloatArray)

    /** Nothing of it lets particles out. */
    val empty: Boolean get() = at.isEmpty()
    /** Width to height. */
    val aspect: Float get() = base.w / base.h.toFloat()

    /** Place [u] (0..1, all of them one after another), put anywhere in its pixel by [ju] / [jv] (0..1), into [out]: x, y (0..1 of the picture), and the way it faces. */
    fun place(u: Float, ju: Float, jv: Float, out: FloatArray): Int {
        var lo = 0; var hi = at.size - 1
        val x = u * upTo[hi]
        while (lo < hi) { val m = (lo + hi) / 2; if (upTo[m] > x) hi = m else lo = m + 1 }
        val i = at[lo]
        out[0] = (i % base.w + ju) / base.w; out[1] = (i / base.w + jv) / base.h
        val e = base.near[i]
        if (line) {
            // along the outline where it passes this pixel: no steps of the pixels
            val nx = base.nx[e]; val ny = base.ny[e]; val l = (ju - 0.5f) * along(nx, ny)
            out[0] = (i % base.w + 0.5f + nx * base.off[e] - ny * l) / base.w; out[1] = (i / base.w + 0.5f + ny * base.off[e] + nx * l) / base.h
        }
        out[2] = base.nx[e]; out[3] = base.ny[e]
        return base.rgb[i]
    }

    /** The outer edge where particles are let out (0..1 of the picture), at most [most] places of it. */
    fun skin(el: Element, most: Int): List<Pair<Float, Float>> {
        val l = base.edge.indices.filter { faces(el, base, it) }
        val step = (l.size / most.toFloat()).coerceAtLeast(1f)
        return List(min(l.size, most)) { k -> base.edge[l[(k * step).toInt().coerceAtMost(l.lastIndex)]].let { i ->
            val e = base.near[i]; (i % base.w + 0.5f + base.nx[e] * base.off[e]) / base.w to (i / base.w + 0.5f + base.ny[e] * base.off[e]) / base.h
        } }
    }

    companion object {
        /** The long side of the copy the places are taken from. */
        private const val EDGE = 112
        private val bases = WeakHashMap<Bitmap, Base>()
        private class Key(val base: Base, val set: List<Float>) {
            override fun equals(other: Any?) = other is Key && other.base === base && other.set == set
            override fun hashCode() = System.identityHashCode(base) * 31 + set.hashCode()
        }
        private val made = object : LinkedHashMap<Key, EmitterMap>(16, 0.75f, true) { override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, EmitterMap>?) = size > 24 }
        private val shapes = HashMap<Int, Bitmap>()

        /** That of [el]'s emitter; null = it is not born on a shape or picture (or the picture is gone). [picture] = that of the "Picture" emitter. */
        @Synchronized
        fun of(el: Element, picture: Bitmap?): EmitterMap? {
            val bmp = when (el.particle("emitter").roundToInt()) {
                ParticleSpecs.EMITTER_SHAPE -> ParticleSpecs.emitterShape(el).let { s -> shapes.getOrPut(s) { ParticleDrawer(1f).thumb(s) } }
                ParticleSpecs.EMITTER_PICTURE -> picture ?: return null
                else -> return null
            }
            val base = bases.getOrPut(bmp) { read(bmp) }
            val key = Key(base, listOf("emitFrom", "emitDepth", "emitBy", "skinAngle", "skinWidth").map(el::particle))
            return made.getOrPut(key) { weigh(el, base) }
        }

        /** How much of an outline facing this way is in each of its pixels: more of a slanted one. */
        private fun along(nx: Float, ny: Float) = 1f / max(abs(nx), abs(ny)).coerceAtLeast(0.5f)

        private fun faces(el: Element, b: Base, e: Int): Boolean {
            val wide = el.particle("skinWidth"); if (wide >= 359.5f) return true
            val a = Math.toDegrees(atan2(b.ny[e], b.nx[e]).toDouble()).toFloat()
            return abs(((a - el.particle("skinAngle")) % 360f + 540f) % 360f - 180f) <= wide / 2f
        }

        private fun weigh(el: Element, b: Base): EmitterMap {
            val skin = el.particle("emitFrom") > 0.5f
            val deep = el.particle("emitDepth") * min(b.w, b.h)
            val line = skin && deep < 1f
            val by = el.particle("emitBy").roundToInt()
            val ok = BooleanArray(b.edge.size) { faces(el, b, it) }
            val at = ArrayList<Int>(); val sum = ArrayList<Float>(); var s = 0f
            for (i in b.alpha.indices) {
                val e = b.near[i]
                if (e < 0 || !ok[e] || (line && b.far[i] > 0f) || (skin && b.far[i] > deep)) continue
                val light = b.rgb[i].let { (0.299f * Color.red(it) + 0.587f * Color.green(it) + 0.114f * Color.blue(it)) / 255f }
                val k = (if (line) along(b.nx[e], b.ny[e]) else b.alpha[i]) * when (by) { 1 -> light * light; 2 -> (1f - light) * (1f - light); else -> 1f }
                if (k < 0.004f) continue
                s += k; at += i; sum += s
            }
            return EmitterMap(b, at.toIntArray(), sum.toFloatArray(), line)
        }

        private fun read(src: Bitmap): Base {
            val k = EDGE / max(src.width, src.height).toFloat()
            // (a clear pixel all around, so that it has an edge everywhere)
            val iw = max(1, (src.width * k).roundToInt()); val ih = max(1, (src.height * k).roundToInt())
            val soft = if (src.config == Bitmap.Config.HARDWARE) src.copy(Bitmap.Config.ARGB_8888, false) else src
            var small = soft
            // (halved on the way down: no thin lines lost)
            while (small.width > iw * 2 && small.height > ih * 2) small = Bitmap.createScaledBitmap(small, small.width / 2, small.height / 2, true)
            small = Bitmap.createScaledBitmap(small, iw, ih, true)
            val n = iw * ih
            val rgb = IntArray(n); small.getPixels(rgb, 0, iw, 0, 0, iw, ih)
            val alpha = FloatArray(n) { Color.alpha(rgb[it]) / 255f }
            val solid = (alpha.maxOrNull() ?: 0f) * 0.4f
            fun inside(x: Int, y: Int) = x in 0 until iw && y in 0 until ih && alpha[y * iw + x] > max(solid, 0.02f)
            // what is outside: reached from around the picture (a hole in it has no outer skin)
            val pw = iw + 2; val ph = ih + 2
            val out = BooleanArray(pw * ph); val todo = IntArray(pw * ph); var top = 0
            out[0] = true; todo[top++] = 0
            while (top > 0) {
                val p = todo[--top]; val x = p % pw; val y = p / pw
                for ((dx, dy) in SIDES) {
                    val xx = x + dx; val yy = y + dy
                    if (xx !in 0 until pw || yy !in 0 until ph || out[yy * pw + xx] || inside(xx - 1, yy - 1)) continue
                    out[yy * pw + xx] = true; todo[top++] = yy * pw + xx
                }
            }
            fun outside(x: Int, y: Int) = x + 1 !in 0 until pw || y + 1 !in 0 until ph || out[(y + 1) * pw + x + 1]
            val edge = ArrayList<Int>()
            for (y in 0 until ih) for (x in 0 until iw) if (!outside(x, y) && SIDES.any { (dx, dy) -> outside(x + dx, y + dy) }) edge += y * iw + x
            // it faces to where most of what is around it is outside
            val nx = FloatArray(edge.size); val ny = FloatArray(edge.size)
            val r = 4
            for ((e, i) in edge.withIndex()) {
                val x = i % iw; val y = i / iw; var sx = 0f; var sy = 0f
                for (dy in -r..r) for (dx in -r..r) if (dx * dx + dy * dy <= r * r && outside(x + dx, y + dy)) { sx += dx; sy += dy }
                val l = sqrt(sx * sx + sy * sy)
                if (l > 0.01f) { nx[e] = sx / l; ny[e] = sy / l } else ny[e] = -1f
            }
            // the outline between the pixels: where it gets as clear as what counts as outside
            val level = max(solid, 0.02f)
            fun soft(x: Float, y: Float): Float {
                val x0 = kotlin.math.floor(x).toInt(); val y0 = kotlin.math.floor(y).toInt(); val a = x - x0; val b = y - y0
                fun at(xx: Int, yy: Int) = if (xx in 0 until iw && yy in 0 until ih) alpha[yy * iw + xx] else 0f
                return (at(x0, y0) * (1 - a) + at(x0 + 1, y0) * a) * (1 - b) + (at(x0, y0 + 1) * (1 - a) + at(x0 + 1, y0 + 1) * a) * b
            }
            val off = FloatArray(edge.size) { e ->
                val x = (edge[e] % iw).toFloat(); val y = (edge[e] / iw).toFloat()
                var was = soft(x, y); var o = 0f
                while (o < 1.5f) { val now = soft(x + nx[e] * (o + 0.25f), y + ny[e] * (o + 0.25f)); if (now <= level) { o += 0.25f * ((was - level) / (was - now).coerceAtLeast(1e-4f)).coerceIn(0f, 1f); break }; was = now; o += 0.25f }
                o
            }
            val near = IntArray(n) { -1 }; val far = FloatArray(n)
            for (i in 0 until n) if (alpha[i] > 0.02f && edge.isNotEmpty()) {
                val x = i % iw; val y = i / iw; var best = Int.MAX_VALUE
                for (e in edge.indices) { val dx = edge[e] % iw - x; val dy = edge[e] / iw - y; val d = dx * dx + dy * dy; if (d < best) { best = d; near[i] = e } }
                far[i] = sqrt(best.toFloat())
            }
            return Base(iw, ih, alpha, rgb, edge.toIntArray(), near, far, nx, ny, off)
        }

        private val SIDES = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    }
}

/** Which picture a system's particles are born on, and where it is for them. */
object EmitterPictures {
    fun of(ev: SceneEval, st: ElementState): EmitterPicture? {
        val el = st.el
        if (el.particleEmitter.isEmpty() || el.particle("emitter").roundToInt() != ParticleSpecs.EMITTER_PICTURE) return null
        val src = ev.doc.element(el.particleEmitter)?.takeIf { it.kind.pictured } ?: return null
        val at = ev.state(src.id) ?: return null
        val shown = at.picture ?: return null
        // (of a spritesheet always the first frame: the places would change under the particles)
        val p = shown.sheetOf?.let { all -> shown.sheet?.let { SpriteSheets.frame(all, it, 0) } } ?: shown
        val on = at.content?.takeIf { el.particle("emitOn") > 0.5f }?.let { c -> Matrix(c).apply { postConcat(MatrixMath.inverse(st.world)) } }
        return EmitterPicture(p.bitmap, on)
    }
}
