package com.subspace.stickerlab.anim

import android.graphics.Matrix
import android.graphics.PointF
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ParticleSpecs

/**
 * What the noise does to one particle, in frame pixels: its way from birth to end without it ([calm]) and with it
 * ([real]), and where it is now on both ([calmNow], [realNow]).
 */
class NoiseTrack(val calm: List<PointF>, val real: List<PointF>, val calmNow: PointF, val realNow: PointF)

/** The noise of a particle system made visible, for the preview's overlay. */
object NoiseView {
    /** Points per way. */
    private const val POINTS = 28

    /**
     * Up to [most] of the particles system [id] shows in [ev]. [at]: the scene at another loop time, for a system that
     * leaves its particles behind (they fly from where it was at their birth).
     */
    fun of(ev: SceneEval, id: String, at: (Float) -> SceneEval, most: Int = 12): List<NoiseTrack> {
        val el = ev.doc.element(id)?.takeIf { it.kind == ElementKind.PARTICLES } ?: return emptyList()
        if (el.particle("noise") == 0f && ParticleSpecs.randomField(el, "noise") == null) return emptyList()
        val st = ev.state(id) ?: return emptyList()
        val behind = ParticleSpace.leaves(el)
        val born = HashMap<Int, Matrix>()
        fun sys(tb: Float) = if (!behind) st.felt else (tb * BIRTHS).toInt().mod(BIRTHS).let { k -> born.getOrPut(k) { at(k / BIRTHS.toFloat()).let { ParticleSpace.carried(ev, it, st) ?: it.state(id)?.felt ?: st.felt } } }
        val shown = if (st.felt !== st.world) MatrixMath.inverse(st.felt).apply { postConcat(st.world) } else null
        val anchor = el.particleAnchor.takeIf { it.isNotEmpty() }?.let { ev.anchorWorld(it) }?.let { MatrixMath.map(MatrixMath.inverse(st.world), it.x, it.y) }
        val fields = SceneFields.of(ev, el)
        val step = kotlin.math.ceil(el.particle("count") / most).toInt().coerceAtLeast(1)
        val out = ArrayList<NoiseTrack>()
        ParticleSystem(ev.s).simulate(
            el, ev.t, { MatrixMath.rotation(sys(it)) }, anchor, null, fields?.let { f -> { tb: Float -> f(sys(tb).let { m -> if (shown == null) m else Matrix(m).apply { postConcat(shown) } }) } },
            SceneFields.walls(ev, st, if (!behind) null else { tb -> sys(tb).let { m -> if (shown == null) m else Matrix(m).apply { postConcat(shown) } } }, at), EmitterPictures.of(ev, st),
        ) { i, a, tb, pos ->
            if (i % step != 0) return@simulate
            val m = Matrix(sys(tb)).apply { shown?.let { postConcat(it) } }
            fun put(aa: Float, calm: Boolean) = pos(aa, calm).let { MatrixMath.map(m, it.x, it.y) }
            fun way(calm: Boolean) = (0 until POINTS).map { put(it / (POINTS - 1f), calm) }
            out += NoiseTrack(way(true), way(false), put(a, true), put(a, false))
        }
        return out
    }

    /** The system's places at birth are taken at this many times of the loop. */
    private const val BIRTHS = 24
}
