package com.subspace.stickerlab.anim

import android.graphics.PointF
import android.graphics.RectF
import android.graphics.RuntimeShader
import com.subspace.stickerlab.data.AnchorRef
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * What the reveals of Trans1Fx.kt and Trans2Fx.kt share: the same wipe turned, stretched, coming from
 * another side, or inside out. A wipe never knows: it is asked at the turned place, with bounds and
 * center turned the same way. The AGSL ports (GpuMasksExt1 / GpuMasksExt2) do the same with `wm`, `wo`.
 */

/** Which side a wipe starts from; the one its kernel draws comes first. */
internal fun GenReg.fromTop(label: String = "Comes from") = ch("fromTop", label, 0, "Top", "Bottom", "Left", "Right")
internal fun GenReg.fromBottom(label: String = "Comes from") = ch("fromBottom", label, 0, "Bottom", "Top", "Left", "Right")
internal fun GenReg.fromLeft(label: String = "Comes from") = ch("fromLeft", label, 0, "Left", "Right", "Top", "Bottom")
internal fun GenReg.fromCorner() = ch("corner", "Starts at", 0, "Bottom left", "Bottom right", "Top left", "Top right")

/** Whether a wipe leaves back to where it came from or goes on the same way. */
internal fun GenReg.goesOut() = ch("out", "Leaves", 0, "The way it came", "Onward")

/** The same for wipes around a middle and for patterns of shapes, which can also run inside out. */
internal fun GenReg.wayAround() = ch("way", "Motion", 0, "From the inside", "From the outside", "In and out from the inside")
internal fun GenReg.wayShapes() = ch("way", "Motion", 0, "Shapes open", "Gaps close", "Shapes open, then gaps open")

internal fun GenReg.turned(label: String = "Pattern angle") = ang("turn", label, 0f)
internal fun GenReg.wide(label: String = "Width") = f("wide", label, 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f")
internal fun GenReg.order(first: String = "Random"): ParamSpec = ch("order", "Order", 0, first, "Left to right", "From the center", "Top to bottom")

/** Which moment (0 first .. 1 last) the place (x, y) has in an [order]; 0 for its first option. */
internal fun Gx.startAt(order: Int, x: Float, y: Float): Float = when (order) {
    1 -> cl((x - bounds.left) / bounds.width())
    2 -> cl(sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / rad)
    3 -> cl((y - bounds.top) / bounds.height())
    else -> 0f
}

/** [g] = what the wipe sees, [at] = its place of a pixel: x' = at[0] x + at[1] y + at[2], y' = at[3] x + at[4] y + at[5] (null = the pixel's own). */
internal class WipeView(val g: Gx, val at: FloatArray?, val inverse: Boolean)

private val TOP = intArrayOf(0, 1, 2, 3)
private val BOTTOM = intArrayOf(0, 1, 3, 2)
private val LEFT = intArrayOf(0, 4, 2, 5)
private val CORNER = intArrayOf(0, 4, 1, 6)

internal fun Gx.wipeView(): WipeView {
    val way = i("way")
    val inverse = way == 1 || ((way == 2 || i("out") == 1) && !rev.second)
    val side = max(max(TOP[i("fromTop").coerceIn(0, 3)], BOTTOM[i("fromBottom").coerceIn(0, 3)]), max(LEFT[i("fromLeft").coerceIn(0, 3)], CORNER[i("corner").coerceIn(0, 3)]))
    var g = this
    var at: FloatArray? = null
    if (side != 0) {
        val h2 = bounds.left + bounds.right; val v2 = bounds.top + bounds.bottom
        val q = when (side) {
            1 -> floatArrayOf(1f, 0f, 0f, 0f, -1f, v2)
            2 -> floatArrayOf(0f, 1f, 0f, 1f, 0f, 0f)
            3 -> floatArrayOf(0f, 1f, 0f, -1f, 0f, h2)
            4 -> floatArrayOf(-1f, 0f, h2, 0f, 1f, 0f)
            5 -> floatArrayOf(0f, -1f, v2, 1f, 0f, 0f)
            else -> floatArrayOf(-1f, 0f, h2, 0f, -1f, v2)
        }
        at = q
        val b = if (side == 2 || side == 3 || side == 5) RectF(bounds.top, bounds.left, bounds.bottom, bounds.right) else bounds
        val c = EffectContext(ctx.w, ctx.h, ctx.t, ctx.unit, ctx.layer, PointF(q[0] * cx + q[1] * cy + q[2], q[3] * cx + q[4] * cy + q[5]), ctx.radius, b, seed = ctx.seed, frame = ctx.frame)
        g = Gx(fx, m.copy(anchor = AnchorRef()), c, orgX, orgY)
    } else {
        val turn = p("turn"); val wide = if (m.spec.param("wide") == null) 1f else p("wide").coerceAtLeast(0.05f)
        if (turn != 0f || wide != 1f) {
            val a = Math.toRadians(turn.toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            // only ever larger, so that what grows still gets everywhere
            val sx = min(1f, 1f / wide); val sy = min(1f, wide)
            at = floatArrayOf(ca * sx, sa * sx, cx - (ca * cx + sa * cy) * sx, -sa * sy, ca * sy, cy - (ca * cy - sa * cx) * sy)
        }
    }
    if (inverse) {
        if (g === this) g = Gx(fx, m, ctx, orgX, orgY)
        g.revAs = 1f - rev.first to rev.second
    }
    return WipeView(g, at, inverse)
}

/** Reveal wipe: [make] gets the reveal (0 hidden .. 1 shown) and the soft edge width in px. */
internal fun GenReg.viewWipe(make: Gx.(f: Float, s: Float) -> MaskFn) = mask {
    val v = wipeView(); val g = v.g
    val f = g.rev.first
    val fn = when {
        f <= 0.001f -> MaskFn { _, _ -> 0f }
        f >= 0.999f -> MaskFn { _, _ -> 1f }
        else -> g.make(f, 0.5f + p("soft") * 0.04f * u)
    }
    val q = v.at; val inverse = v.inverse
    when {
        q == null && !inverse -> fn
        q == null -> MaskFn { x, y -> 1f - fn.at(x, y) }
        else -> MaskFn { x, y ->
            val k = fn.at(q[0] * x + q[1] * y + q[2], q[3] * x + q[4] * y + q[5])
            if (inverse) 1f - k else k
        }
    }
}

internal object WipeViewAgsl {
    /** The declarations of a port whose wipe is [body] (it sees f, s, x, y). */
    fun decl(body: String) = """
uniform float4 wm;
uniform float4 wo;
float startAt(float o, float x, float y) {
    if (o < 0.5) return 0.0;
    if (o < 1.5) return clamp((x - bnd.x) / (bnd.z - bnd.x), 0.0, 1.0);
    if (o < 2.5) return clamp(length(float2(x, y) - ctr) / rad, 0.0, 1.0);
    return clamp((y - bnd.y) / (bnd.w - bnd.y), 0.0, 1.0);
}
float wipeAt(float x, float y) {
    float f = A.x; float s = A.y;
    if (f <= 0.001) return 0.0;
    if (f >= 0.999) return 1.0;
$body
}
"""

    const val BODY = """
    float k = wipeAt(wm.x * x + wm.y * y + wo.x, wm.z * x + wm.w * y + wo.y);
    return wo.z > 0.5 ? 1.0 - k : k;"""

    /** Sets what [decl] and the common uniforms need; returns what the port's own settings are read from. */
    fun set(sh: RuntimeShader, g0: Gx): Gx {
        val v = g0.wipeView(); val g = v.g; val q = v.at
        if (q == null) sh.setFloatUniform("wm", 1f, 0f, 0f, 1f) else sh.setFloatUniform("wm", q[0], q[1], q[3], q[4])
        sh.setFloatUniform("wo", q?.get(2) ?: 0f, q?.get(5) ?: 0f, if (v.inverse) 1f else 0f, 0f)
        sh.setFloatUniform("ctr", g.cx, g.cy)
        sh.setFloatUniform("bnd", g.bounds.left, g.bounds.top, g.bounds.right, g.bounds.bottom)
        sh.setFloatUniform("A", g.rev.first, 0.5f + g.p("soft") * 0.04f * g.u, 0f, 0f)
        return g
    }
}
