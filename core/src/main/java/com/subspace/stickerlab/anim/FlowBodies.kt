package com.subspace.stickerlab.anim

import android.graphics.Matrix
import com.subspace.stickerlab.data.ColliderSettings
import kotlin.math.abs
import kotlin.math.sqrt

/** Something that what flows ([FallRun], [BubbleRun]) has to go around. Places are shares of the frame around its middle. */
internal interface FlowBody {
    /** It is there now. */
    val on: Boolean
    val x: Float; val y: Float
    /** How fast it moves. */
    val mx: Float; val my: Float
    /** Nothing of it is farther from its middle than this. */
    val far: Float
    /** Of a Collider of the hierarchy: what happens at it; null = an element. */
    val rule: ColliderSettings? get() = null

    /** To loop time [u]; its speed is what it went since [since] before, per [dt]. */
    fun set(u: Float, since: Float, dt: Float)
    /** About how far (px, py) is outside of its outline; below 0 = inside. */
    fun far(px: Float, py: Float): Float
}

/** One of [Movers]. null = a circle in the middle that stands still. */
internal class MoverBody(private val m: Mover?, private val round: Float = 0.25f) : FlowBody {
    private val at = FloatArray(6); private val was = FloatArray(6)
    override var on = m == null; private set
    override var x = 0f; private set
    override var y = 0f; private set
    override var mx = 0f; private set
    override var my = 0f; private set
    override var far = round + 0.02f; private set
    private var det = 1f; private var size = round

    override fun set(u: Float, since: Float, dt: Float) {
        if (m == null) return
        on = m.at(u, 1f, 0f, at) and m.at(u - since, 1f, 0f, was)
        det = at[0] * at[4] - at[1] * at[3]
        size = m.radius(at)
        // (what fills the frame would hold everything back)
        if (abs(det) < 1e-6f || size < 0.004f || size > 0.52f) { on = false; return }
        x = m.x(at); y = m.y(at); mx = (x - m.x(was)) / dt; my = (y - m.y(was)) / dt; far = m.reach(at) + 0.02f
    }

    override fun far(px: Float, py: Float): Float {
        val dx = px - x; val dy = py - y; val d = sqrt(dx * dx + dy * dy)
        if (m == null) return d - round
        val rho = m.outline((dx * at[4] - dy * at[1]) / det, (dy * at[0] - dx * at[3]) / det)
        return if (rho < 1e-3f) -size else (rho - 1f) * d / rho
    }
}

/** The Colliders of the hierarchy that an effect which flows meets; [key] tells two of them apart, whatever size the scene is drawn at. */
class FlowWalls internal constructor(internal val list: List<Wall>, val key: String) {
    /** [poses]: where it is over the loop (a b c / d e f), in shares of the frame. */
    internal class Wall(val shape: ColliderSettings, val poses: Array<FloatArray>)

    internal fun bodies(): List<FlowBody> = list.map { WallBody(it) }

    companion object {
        /** The setting that turns them on. */
        const val USE = "colliders"

        private class Kept(val base: java.lang.ref.WeakReference<Any>, val id: String, val walls: FlowWalls?)
        private val kept = ArrayDeque<Kept>()

        /** Worked out once per document, for all threads that draw it. */
        internal fun cached(base: Any, id: String, make: () -> FlowWalls?): FlowWalls? = synchronized(kept) {
            kept.firstOrNull { it.base.get() === base && it.id == id }?.let { return it.walls }
            make().also { kept.addFirst(Kept(java.lang.ref.WeakReference(base), id, it)); while (kept.size > 8) kept.removeLast() }
        }

        /** [s] = the size of the frame the [places] are for. */
        internal fun of(all: List<Pair<ColliderSettings, List<Matrix>>>, s: Float): FlowWalls? {
            if (all.isEmpty()) return null
            val list = all.map { (c, places) -> Wall(c, places.map { m -> FloatArray(9).also(m::getValues).copyOf(6).also { it[2] /= s; it[5] /= s } }.toTypedArray()) }
            return FlowWalls(list, ElementKeys.hash(list.joinToString("|") { w -> w.shape.toString() + w.poses.joinToString(",") { p -> p.joinToString(" ") { Math.round(it * 1000).toString() } } }))
        }
    }
}

private class WallBody(private val w: FlowWalls.Wall) : FlowBody {
    private val at = FloatArray(6); private val was = FloatArray(6)
    override var on = false; private set
    override var x = 0f; private set
    override var y = 0f; private set
    override var mx = 0f; private set
    override var my = 0f; private set
    override var far = 9f; private set
    override val rule get() = w.shape
    private var det = 1f; private var size = 1f

    private fun at(t: Float, o: FloatArray) {
        val f = (t - kotlin.math.floor(t)) * w.poses.size
        val i = f.toInt().coerceAtMost(w.poses.size - 1); val k = f - i
        val a = w.poses[i]; val b = w.poses[(i + 1) % w.poses.size]
        val jumps = abs(a[2] - b[2]) > 0.3f || abs(a[5] - b[5]) > 0.3f
        for (q in 0 until 6) o[q] = if (jumps) (if (k < 0.5f) a[q] else b[q]) else a[q] + (b[q] - a[q]) * k
    }

    override fun set(u: Float, since: Float, dt: Float) {
        at(u, at); at(u - since, was)
        det = at[0] * at[4] - at[1] * at[3]; size = sqrt(abs(det))
        on = size > 1e-4f; if (!on) return
        x = at[2] - 0.5f; y = at[5] - 0.5f
        val still = abs(at[2] - was[2]) > 0.2f || abs(at[5] - was[5]) > 0.2f
        mx = if (still) 0f else (at[2] - was[2]) / dt; my = if (still) 0f else (at[5] - was[5]) / dt
        val c = w.shape
        far = if (c.hollow || c.shape == ColliderSettings.GROUND) 9f
        else (if (c.shape == ColliderSettings.BOX) sqrt(c.width * c.width + c.height * c.height) / 2 else c.width / 2) * kotlin.math.max(sqrt(at[0] * at[0] + at[3] * at[3]), sqrt(at[1] * at[1] + at[4] * at[4])) + 0.02f
    }

    override fun far(px: Float, py: Float): Float {
        val dx = px - x; val dy = py - y
        // (asked for by several threads: its own way out is not kept)
        return w.shape.distance((dx * at[4] - dy * at[1]) / det, (dy * at[0] - dx * at[3]) / det, WAY.get()!!) * size
    }

    private companion object { val WAY: ThreadLocal<FloatArray> = ThreadLocal.withInitial { FloatArray(2) } }
}
