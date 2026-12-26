package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.*
import kotlin.math.abs

/**
 * Whether an effect's loop closes: the jump from its last played frame to its first is no bigger than
 * the steps inside the loop. (Drawing the frame after the last one and wanting the first one back is
 * too strict: that frame is never played, and what changes in steps may land on another one there.)
 */
object LoopSeam {
    private const val N = 40
    private const val SIZE = 96

    fun closes(m: VisualMod, size: Float = 0.5f): Boolean {
        val shots = (0 until N).map { px(m, it, size) }
        val seam = dist(shots[N - 1], shots[0])
        return seam <= 0.25f || seam <= 1.4f * (0 until N - 1).maxOf { dist(shots[it], shots[it + 1]) }
    }

    private fun px(m: VisualMod, frame: Int, size: Float): IntArray {
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = N), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = size), mods = listOf(m)),
        ))
        val b = FrameRenderer(SIZE, allowGpu = false).render(StickerSource { null }, d, frame, N)
        return IntArray(SIZE * SIZE).also { b.getPixels(it, 0, SIZE, 0, 0, SIZE, SIZE) }
    }

    private fun dist(a: IntArray, b: IntArray): Float {
        var s = 0L
        for (i in a.indices) {
            val aa = a[i] ushr 24; val ba = b[i] ushr 24
            s += abs(aa - ba)
            // colors count as much as they show
            for (k in 0..16 step 8) s += abs((a[i] ushr k and 255) * aa - (b[i] ushr k and 255) * ba) / 255
        }
        return s / a.size.toFloat()
    }
}
