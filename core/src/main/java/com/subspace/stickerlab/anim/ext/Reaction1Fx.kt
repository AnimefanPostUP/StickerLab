package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Camera moves and body-language reactions, set 1 (all warps).
 *
 * Every effect has one per-frame function `Gx.rx1Xxx(): FloatArray` that computes its 12 settings
 * (A.xyzw, B.xyzw, C.xyzw in this order). The CPU kernel here and the GPU port in GpuWarpsExt6
 * both read that same array, so the two stay in step. Most of them are a pose: the inverse of
 * an affine move (see [rx1Pose]) in A and B.xy: source = (A.x·x + A.y·y + B.x, A.z·x + A.w·y + B.y).
 */

/** Keeps a scale away from 0 (same sign) so that its inverse stays finite. */
private fun rx1Nz(s: Float, m: Float = 0.05f) = if (abs(s) >= m) s else if (s < 0f) -m else m

/**
 * Fills v[0..5] with the inverse of the pose "scale ([sx], [sy]) about ([px], [py]), lean
 * (the top moves right by [lean] × its height above the pivot), turn by [rot] (clockwise on the
 * screen), then move by ([dx], [dy])": source = (v0·x + v1·y + v4, v2·x + v3·y + v5).
 */
fun rx1Pose(
    v: FloatArray, px: Float, py: Float, sx: Float, sy: Float,
    rot: Float = 0f, lean: Float = 0f, dx: Float = 0f, dy: Float = 0f,
): FloatArray {
    val c = cos(rot); val s = sin(rot)
    val isx = 1f / rx1Nz(sx); val isy = 1f / rx1Nz(sy)
    // inverse = scale⁻¹ · shear⁻¹ · turn⁻¹ (shear: x += −lean·y, y up from the pivot is negative)
    val a = (c - lean * s) * isx; val b = (s + lean * c) * isx
    val cc = -s * isy; val d = c * isy
    val qx = px + dx; val qy = py + dy
    v[0] = a; v[1] = b; v[2] = cc; v[3] = d
    v[4] = px - (a * qx + b * qy); v[5] = py - (cc * qx + d * qy)
    return v
}

/** The pose of [rx1Pose] read back per pixel. */
private class Rx1M(v: FloatArray) {
    val a = v[0]; val b = v[1]; val c = v[2]; val d = v[3]; val e = v[4]; val f = v[5]
    fun x(x: Float, y: Float) = a * x + b * y + e
    fun y(x: Float, y: Float) = c * x + d * y + f
}

/** Pure pose kernels: the pose plus a light (v[6]) on every pixel. */
private fun rx1PoseFn(v: FloatArray): WarpFn {
    val m = Rx1M(v); val l = v[6]
    return WarpFn { x, y, o -> o[0] = m.x(x, y); o[1] = m.y(x, y); o[3] = l }
}

private fun rx1Rad(deg: Float) = Math.toRadians(deg.toDouble()).toFloat()
fun Gx.rx1Bw() = bounds.width().coerceAtLeast(1f)
fun Gx.rx1Bh() = bounds.height().coerceAtLeast(1f)
/** The reactions' default pivot: the bottom middle of the element (or the anchor). */
fun Gx.rx1Foot() = anchorAt(0.5f, 1f)
/** A smooth bump: 1 at [c], 0 from [wd] away. */
fun rx1Bump(q: Float, c: Float, wd: Float): Float {
    val k = 1f - abs(q - c) / wd
    return if (k <= 0f) 0f else k * k * (3f - 2f * k)
}
private fun rx1Smoother(v: Float): Float { val k = v.coerceIn(0f, 1f); return k * k * k * (k * (6f * k - 15f) + 10f) }

// ---- per-frame settings (shared with GpuWarpsExt6) ---------------------------------------------------

fun Gx.rx1Falling(): FloatArray {
    val v = FloatArray(12)
    val q = fr(n * t + 0.05f); val f = cl((q - 0.1f) / 0.9f); val e = f * f
    val s = max(0.08f, 1f - 0.3f * amt * e * p("shrink"))
    val an = rx1Rad(p("angle")); val ca = cos(an); val sa = sin(an)
    val wx = amt * 0.25f * rad * e * sin(PIF * 3f * f) * p("sway"); val wy = -amt * 1.4f * rad * e
    rx1Pose(v, cx, cy, s, s, TAU * p("spin") * e, 0f, wx * ca - wy * sa, wx * sa + wy * ca)
    v[6] = amt * 0.12f * u * e * p("smear"); v[8] = -sa; v[9] = ca
    v[7] = sm(0f, 0.04f, q) * (1f - sm(0.85f, 1f, q))
    return v
}

fun Gx.rx1Pinhole(): FloatArray {
    val v = FloatArray(12); val s0 = hash(7, 1)
    val z = 1f + 0.8f * p("zoom")
    rx1Pose(v, cx, cy, z, z, amt * 0.025f * tnoise(n, s0 + 0.37f), 0f, amt * 0.03f * u * tnoise(n, s0), amt * 0.03f * u * tnoise(n, s0 + 0.61f))
    v[6] = cx + rad * 0.3f * (hash(4, 1) * 2f - 1f); v[7] = cy + rad * 0.3f * (hash(4, 2) * 2f - 1f)
    val r = rad * 1.05f * p("size")
    v[8] = 1f / (r * r); v[9] = p("vignette") * 0.9f
    return v
}

fun Gx.rx1Stop(): FloatArray {
    val v = FloatArray(12); val k = step(sp.coerceAtLeast(2))
    val s = 1f + (hash(k, 4) - 0.5f) * amt * 0.05f
    rx1Pose(v, cx, cy, s, s, (hash(k, 3) - 0.5f) * 2f * amt * 0.05f * p("turn"), 0f, (hash(k, 1) - 0.5f) * 2f * amt * 0.025f * u, (hash(k, 2) - 0.5f) * 2f * amt * 0.025f * u)
    v[6] = (hash(k, 5) - 0.5f) * amt * 0.1f * p("flicker")
    return v
}

fun Gx.rx1Bullet(): FloatArray {
    val v = FloatArray(12)
    val q = fr(n * t)
    // slow at the ends, fast in the middle of each orbit
    val ph = q - 0.85f * sin(TAU * q) / TAU
    val th = TAU * ph * (if (sp < 0) -1f else 1f)
    val c = cos(th); val s = sin(th)
    v[0] = rx1Nz(c, 0.06f); v[1] = amt * 0.35f * s / rad; v[2] = -0.3f * amt * (1f - abs(c)) * p("shade")
    v[3] = if (i("axis") == 1) 1f else 0f
    return v
}

fun Gx.rx1Vertigo(): FloatArray {
    val v = FloatArray(12); val k = pulse(n)
    v[0] = 1f + amt * 0.8f * k; if (i("way") == 1) v[0] = 1f / v[0]
    val reach = p("reach")
    v[1] = (if (sp < 0) -1f else 1f) * amt * 2.2f * k
    v[2] = 1f / (rad * rad) / (reach * reach); v[3] = 0.15f * amt * k
    return v
}

fun Gx.rx1Breath(): FloatArray {
    val v = FloatArray(12); val q = fr(n * t)
    val tk = p("time"); val f = sm(0f, tk, q) - sm(0.5f, 0.5f + tk, q)
    val dir = if (i("way") == 1) -1f else 1f
    v[0] = 1f + amt * 0.07f * f * dir; v[1] = amt * 0.05f * f * dir * p("bend"); v[2] = 1f / (rad * rad); v[3] = amt * 0.03f * f * p("light")
    return v
}

fun Gx.rx1Pause(): FloatArray {
    val v = FloatArray(12); val q = fr(n * t); val k = step(64)
    v[0] = if (q < p("hold")) 1f else 0f
    v[1] = (hash(k, 2) - 0.5f) * amt * 0.012f * u; v[2] = (hash(k, 1) - 0.5f) * amt * 0.03f * u; v[3] = k.toFloat()
    val bh = rx1Bh(); val band = bh * p("band")
    // (from the top the band's slope is negative: it grows upward)
    if (i("edge") == 1) { v[4] = bounds.top + band; v[5] = -1f / band } else { v[4] = bounds.bottom - band; v[5] = 1f / band }
    v[6] = amt * 0.12f * u; v[7] = max(1f, 0.012f * u)
    v[8] = 0.3f * amt
    return v
}

fun Gx.rx1Rewind(): FloatArray {
    val v = FloatArray(12); val k = step(8 * n)
    v[0] = (hash(k, 1) - 0.5f) * 2f * amt * 0.05f * u; v[1] = (hash(k, 2) - 0.5f) * amt * 0.02f * u
    v[2] = k.toFloat(); v[3] = i("lines").coerceIn(1, 4).toFloat()
    v[4] = fr((if (i("way") == 1) -2 else 2) * n * t); v[5] = 0.035f * p("band"); v[6] = amt * 0.18f * u; v[7] = max(1f, 0.012f * u)
    v[8] = amt * 0.015f * u; v[9] = max(1f, 0.25f * u); v[10] = fr(3 * n * t); v[11] = 0.4f * amt
    return v
}

fun Gx.rx1Forward(): FloatArray {
    val v = FloatArray(12); val k = step(12 * n)
    v[0] = hash(k, 1) * amt * 0.04f * u; v[1] = (hash(k, 2) - 0.5f) * amt * 0.03f * u
    v[2] = k.toFloat(); v[3] = if (i("arrow") == 1 && step(8) % 2 == 0) 1f else 0f
    val s = 0.12f * min(rx1Bw(), rx1Bh()) * p("size"); val at = i("place")
    v[4] = bounds.left + rx1Bw() * (if (at == 4) 0.5f else if (at % 2 == 0) 0.78f else 0.22f)
    v[5] = bounds.top + rx1Bh() * (if (at == 4) 0.5f else if (at < 2) 0.2f else 0.8f); v[6] = s; v[7] = 0.7f
    v[8] = fr(2 * n * t); v[9] = amt * 0.15f * u; v[10] = max(1f, 0.012f * u); v[11] = 0.04f
    return v
}

fun Gx.rx1JumpCut(): FloatArray {
    val v = FloatArray(12); val j = step(n); val off = p("off")
    if (fr(n * t) >= 1f - p("share") - 1e-4f) {
        val z = 1f + 0.3f * p("close") * amt * (0.6f + 0.4f * hash(j, 3)); val s = if (i("way") == 1) 1f / z else z
        rx1Pose(v, cx, cy, s, s, rx1Rad(p("tilt")) * (if (j % 2 == 0) 1f else -1f), 0f, (hash(j, 1) * 2f - 1f) * amt * 0.12f * rad * off, (hash(j, 2) * 2f - 1f) * amt * 0.1f * rad * off)
    } else rx1Pose(v, cx, cy, 1f, 1f)
    return v
}

fun Gx.rx1MatchSpin(): FloatArray {
    val v = FloatArray(12); val q = fr(n * t); val hd = p("hold").coerceIn(0f, 0.9f)
    val e = if (q < hd) 0f else rx1Smoother((q - hd) / (1f - hd))
    val bump = sin(PIF * e); val z = 1f + amt * 0.6f * bump; val s = if (i("way") == 1) 1f / z else z
    rx1Pose(v, cx, cy, s, s, (if (sp < 0) -1f else 1f) * TAU * e * i("turns").coerceAtLeast(1))
    v[6] = 0.25f * amt * bump * bump * bump * bump
    return v
}

fun Gx.rx1Selfie(): FloatArray {
    val v = FloatArray(12); val a = TAU * n * t
    val s = 1f + 0.35f * p("zoom")
    rx1Pose(v, cx, cy, s, s, amt * 0.06f * sin(a + PIF * 0.5f) * p("roll"), 0f, cos(a) * amt * 0.07f * rad, sin(a) * amt * 0.07f * rad + amt * 0.015f * rad * sin(3f * a) * p("bob"))
    return v
}

fun Gx.rx1Bodycam(): FloatArray {
    val v = FloatArray(12); val st = i("steps").coerceAtLeast(0)
    var bump = 0f; var side = 1f
    if (st > 0) { val kk = fr(st * t); bump = exp(-kk * 10f) * (1f - kk) * p("kick"); side = if (step(st) % 2 == 0) 1f else -1f }
    rx1Pose(v, cx, cy, 1f, 1f, amt * 0.015f * bump * side, 0f, p("sway") * 0.15f * rad * sin(TAU * n * t), amt * 0.03f * rad * sin(TAU * n * t) + amt * 0.04f * rad * bump)
    val lens = p("lens")
    v[6] = lens * 0.35f; v[7] = 1f / (rad * rad); v[8] = 0.2f * lens
    return v
}

fun Gx.rx1Cringe(): FloatArray {
    val v = FloatArray(12); val q = fr(n * t)
    val e = sm(0f, 0.06f, q) * (1f - sm(0.55f, 0.85f, q))
    val jit = (hash(step(14 * n), 1) - 0.5f) * 2f
    val ds = if (i("dir") == 0) -1f else 1f
    val ft = rx1Foot()
    rx1Pose(v, ft.x, ft.y, 1f - 0.1f * amt * e, 1f - 0.14f * amt * e, 0f, ds * 0.18f * amt * e, ds * amt * 0.06f * rad * e + jit * amt * 0.02f * rad * e * p("shake"))
    v[6] = amt * e * 0.012f * u * p("shiver"); v[7] = 1f / max(1f, 0.07f * u); v[8] = fr(6 * n * t)
    return v
}

fun Gx.rx1Shrug(): FloatArray {
    val v = FloatArray(12); val q = fr(n * t)
    val e = sm(0f, 0.18f, q) * (1f - sm(0.5f, 0.6f, q))
    val b = sin(PIF * cl((q - 0.55f) / 0.2f))
    val ft = rx1Foot(); val bh = rx1Bh()
    rx1Pose(v, ft.x, ft.y, 1f + 0.04f * amt * b, 1f - 0.06f * amt * b)
    v[6] = amt * 0.12f * bh * e; v[7] = amt * 0.03f * bh * e * p("head")
    v[8] = 1f / rx1Bw(); v[9] = 1f / bh; v[10] = i("side").toFloat()
    return v
}

fun Gx.rx1Nod(): FloatArray {
    val v = FloatArray(12); val k = fr(sp.coerceAtLeast(1) * t)
    val b = if (k < 0.2f) sm(0f, 0.2f, k) else 1f - sm(0.2f, 0.7f, k)
    val ft = rx1Foot(); val bh = rx1Bh()
    rx1Pose(v, ft.x, ft.y, 1f, 1f - 0.1f * amt * b, rx1Rad(p("tilt")) * b, 0f, 0f, amt * 0.025f * rad * b)
    v[6] = amt * 0.06f * bh * b; v[7] = 0.12f * amt * b * p("shade"); v[8] = 1f / bh
    return v
}

fun Gx.rx1ShakeNo(): FloatArray {
    val v = FloatArray(12); val hn = 4 * n
    val j = step(hn); val from = if (j % 2 == 0) -1f else 1f
    val e = easeOutBack(cl(fr(hn * t) / 0.35f))
    val pos = from - 2f * from * e
    val ft = rx1Foot()
    rx1Pose(v, ft.x, ft.y, 1f - 0.06f * amt * abs(pos) * p("turn"), 1f, pos * amt * 0.05f * p("tilt"), 0f, pos * amt * 0.07f * rad)
    return v
}

fun Gx.rx1Bow(): FloatArray {
    val v = FloatArray(12); val q = fr(n * t)
    val e = sm(0f, 0.3f, q) - sm(0.6f, 0.9f, q)
    val ft = rx1Foot(); val st = i("style")
    if (st == 0) {
        rx1Pose(v, ft.x, ft.y, 1f, 1f - 0.35f * amt * e)
        v[6] = 0.12f * amt * e * p("persp"); v[7] = 0.18f * amt * e * p("shade")
    } else {
        rx1Pose(v, ft.x, ft.y, 1f, 1f - 0.08f * amt * e, (if (st == 1) -1f else 1f) * 0.7f * amt * e)
        v[6] = 0f; v[7] = 0.08f * amt * e * p("shade")
    }
    v[8] = 1f / rx1Bh(); v[9] = ft.x
    return v
}

fun Gx.rx1Dab(): FloatArray {
    val v = FloatArray(12); val q = fr(n * t)
    val e = easeOutBack(cl((q - 0.15f) / 0.06f)) * (1f - sm(0.65f, 0.85f, q))
    val ds = if (i("dir") == 0) -1f else 1f
    val ft = rx1Foot()
    rx1Pose(v, ft.x, ft.y, 1f, 1f + 0.05f * amt * e, ds * 0.4f * amt * e, 0f, ds * amt * 0.08f * rad * e * p("slide") + p("tremble") * 0.05f * rad * e * sin(TAU * 13 * n * t))
    v[6] = if (q >= 0.15f) 0.8f * p("flash") * exp(-(q - 0.15f) * 14f) else 0f
    return v
}

fun Gx.rx1Jump(): FloatArray {
    val v = FloatArray(12); val k = fr(n * t)
    var sx = 1f; var sy = 1f; var hgt = 0f; var air = 0f
    if (k < 0.65f) {
        val a = k / 0.65f; air = sin(PIF * a)
        hgt = 4f * a * (1f - a); sx = 1f - 0.06f * amt * air; sy = 1f + 0.12f * amt * air
    } else {
        val l = (k - 0.65f) / 0.35f; val s = sin(PIF * l) * exp(-l * 1.5f)
        sx = 1f + 0.28f * amt * s; sy = 1f - 0.38f * amt * s
    }
    val ft = rx1Foot()
    val flips = i("flips"); var rot = 0f; var ox = 0f; var oy = 0f
    if (flips != 0 && k < 0.65f) {
        // around its middle, not its feet
        rot = TAU * flips * sm(0.05f, 0.95f, k / 0.65f)
        val hf = rx1Bh() * 0.5f
        ox = -sin(rot) * hf; oy = cos(rot) * hf - hf
    }
    rx1Pose(v, ft.x, ft.y, sx, sy, rot, 0f, ox, -hgt * amt * 0.6f * rad + oy)
    v[6] = if (i("stars") == 1) air else 0f; v[7] = max(2f, 0.3f * rad * p("size"))
    return v
}

fun Gx.rx1Slump(): FloatArray {
    val v = FloatArray(12); val q = fr(n * t)
    val e = sm(0f, 0.5f, q) * (1f - sm(0.8f, 0.97f, q))
    val ft = rx1Foot()
    rx1Pose(v, ft.x, ft.y, 1f, 1f - 0.3f * amt * e, 0f, 0.12f * amt * e * (if (i("dir") == 1) -1f else 1f), 0f, amt * 0.18f * rad * e)
    v[6] = 0.18f * amt * e * p("bulge"); v[7] = -0.12f * amt * e; v[8] = 1f / rx1Bh(); v[9] = ft.x
    return v
}

fun Gx.rx1Peek(): FloatArray {
    val v = FloatArray(12); val q = fr(n * t)
    val pop = cl((q - 0.3f) / 0.12f)
    val out = lerp(sm(0f, 1f, pop), easeOutBack(pop), amt)
    val vis = if (q < 0.3f) p("tease") * rx1Bump(q, 0.17f, 0.08f) else out * (1f - sm(0.78f, 0.92f, q))
    val side = i("side"); val ft = rx1Foot()
    val stretch = 1f + 0.12f * amt * sin(PIF * cl((q - 0.3f) / 0.2f))
    if (side == 0) {
        rx1Pose(v, ft.x, ft.y, 1f, stretch, 0f, 0f, 0f, (1f - vis) * rx1Bh() * 1.02f)
        v[7] = bounds.bottom
    } else if (side == 3) {
        rx1Pose(v, ft.x, bounds.top, 1f, stretch, 0f, 0f, 0f, -(1f - vis) * rx1Bh() * 1.02f)
        v[7] = bounds.top
    } else {
        val ds = if (side == 1) -1f else 1f
        rx1Pose(v, ft.x, ft.y, stretch, 1f, 0f, 0f, ds * (1f - vis) * rx1Bw() * 1.02f, 0f)
        v[7] = if (side == 1) bounds.left else bounds.right
    }
    v[6] = side.toFloat()
    return v
}

fun Gx.rx1Confused(): FloatArray {
    val v = FloatArray(12)
    val ph = TAU * n * t + 0.4f * amt * sin(TAU * 3 * n * t)
    rx1Pose(v, cx, cy, cos(ph), 1f, amt * 0.15f * sin(TAU * 2 * n * t) * p("tilt"))
    v[6] = amt * 0.01f * u * p("swim"); v[7] = 1f / max(1f, 0.2f * u); v[8] = fr(2 * n * t); v[9] = -0.2f * (1f - abs(cos(ph)))
    return v
}

fun Gx.rx1Chill(): FloatArray {
    val v = FloatArray(12); val a = TAU * n * t
    val ft = rx1Foot()
    rx1Pose(v, ft.x, ft.y, 1f, 1f, amt * 0.04f * sin(a - 0.15f * TAU), amt * 0.18f * sin(a) * p("lean"), amt * 0.03f * rad * sin(a), -amt * 0.02f * rad * (0.5f - 0.5f * cos(2f * a)) * p("bob"))
    return v
}

fun Gx.rx1Gulp(): FloatArray {
    val v = FloatArray(12); val q = fr(n * t)
    val k = cl((q - 0.15f) / 0.6f); val env = sin(PIF * k)
    val bh = rx1Bh(); val ft = rx1Foot()
    val lift = sin(PIF * cl(q / 0.2f))
    rx1Pose(v, ft.x, ft.y, 1f, 1f + 0.03f * amt * lift, 0f, 0f, 0f, -amt * 0.02f * rad * lift)
    v[6] = amt * 0.3f * env; val at = 0.2f + 0.75f * sm(0f, 1f, k); v[7] = bounds.top + bh * (if (i("way") == 1) 1.15f - at else at)
    v[8] = 1f / (bh * (0.06f + 0.15f * p("size"))); v[9] = bounds.centerX(); v[10] = 0.1f * amt * env * p("shine")
    return v
}

// ---- the effects -----------------------------------------------------------------------------------

fun GenReg.reaction1Fx() {
    val K = EffectGroup.CAMERA
    val R = EffectGroup.REACTION
    /** How much of something an effect has (×1 = as made). */
    fun of(key: String, label: String, max: Float = 4f, min: Float = 0f) = f(key, label, min, max, 1f, TrackHint.PLAIN, "×%.2f")

    // ---- camera ----
    fx(
        EffectType.FALLING_CAM, "Falling cam", K, "The camera drops: the view tumbles away faster and faster, smearing as it goes, then starts over.",
        listOf(amount(def = 0.6f), speed("Falls / loop", 1, 4, 1), f("spin", "Tumble (turns)", 0f, 2f, 0.5f), ang("angle", "Direction", 0f), of("smear", "Smear"), f("shrink", "Gets smaller (− = bigger)", -3f, 3f, 1f, TrackHint.PLAIN, "×%.2f"), of("sway", "Sways", 4f)),
        warp {
            val v = rx1Falling(); val m = Rx1M(v); val bl = v[6]; val al = v[7]; val bx = v[8]; val by = v[9]
            WarpFn { x, y, o ->
                val b = (hash(floor(x).toInt(), floor(y).toInt(), 3) - 0.5f) * 2f * bl
                o[0] = m.x(x, y) + b * bx
                o[1] = m.y(x, y) + b * by
                o[2] = al
            }
        },
        anchor = "Turn center", clip = false,
    )
    fx(
        EffectType.PINHOLE_WIGGLE, "Pinhole wiggle", K, "A small, off-center camera shake seen through a dark pinhole vignette.",
        listOf(amount(def = 0.5f), speed("Wiggles", 1, 8, 3), f("vignette", "Vignette", 0f, 1f, 0.6f), of("size", "Hole size", 3f, 0.3f), f("zoom", "Zoom in", 0f, 1f, 0f), seed()),
        warp {
            val v = rx1Pinhole(); val m = Rx1M(v); val vx = v[6]; val vy = v[7]; val ir = v[8]; val vg = v[9]
            WarpFn { x, y, o ->
                o[0] = m.x(x, y); o[1] = m.y(x, y)
                val dx = x - vx; val dy = y - vy
                o[3] = -vg * sm(0.2f, 1.6f, (dx * dx + dy * dy) * ir)
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.STOPMOTION_JITTER, "Stop-motion jitter", K, "The frame moves in choppy steps, each pose a little off in place, turn, size and exposure.",
        listOf(amount(def = 0.5f), n("speed", "Poses / loop", 2, 24, 12), of("turn", "Turn", 8f), of("flicker", "Exposure flicker", 8f), seed()),
        warp { rx1PoseFn(rx1Stop()) },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.BULLET_TIME, "Time slice bullet", K, "The camera whips around the frozen element: slow, then a fast orbit, then slow again.",
        listOf(amount("Perspective", 0.6f), speed("Orbits (±)", -4, 4, 1), ch("axis", "Goes around", 0, "Side to side", "Over and under"), of("shade", "Shade")),
        warp {
            if (sp == 0) return@warp null
            val v = rx1Bullet(); val sx = v[0]; val pk = v[1]; val l = v[2]
            if (v[3] > 0.5f) return@warp WarpFn { x, y, o ->
                o[1] = cy + (y - cy) / sx
                val pp = max(0.3f, 1f + pk * (y - cy))
                o[0] = cx + (x - cx) / pp
                o[3] = l
            }
            WarpFn { x, y, o ->
                o[0] = cx + (x - cx) / sx
                val pp = max(0.3f, 1f + pk * (x - cx))
                o[1] = cy + (y - cy) / pp
                o[3] = l
            }
        },
        anchor = "Orbit center", clip = false,
    )
    fx(
        EffectType.VERTIGO_SPIRAL, "Vertigo spiral", K, "Zooms in while the middle twists into a spiral, then unwinds back out.",
        listOf(amount(def = 0.6f), speed("Spirals (±)", -4, 4, 1), ch("way", "Zoom goes", 0, "In", "Out"), of("reach", "Spiral size", 3f, 0.2f)),
        warp {
            if (sp == 0) return@warp null
            val v = rx1Vertigo(); val z = v[0]; val tw = v[1]; val ir = v[2]; val dk = v[3]
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy
                val r2 = (dx * dx + dy * dy) * ir
                val th = tw * (0.35f + 0.65f * exp(-r2))
                val ca = cos(th); val sa = -sin(th)
                val qx = dx / z; val qy = dy / z
                o[0] = cx + qx * ca - qy * sa; o[1] = cy + qx * sa + qy * ca
                o[3] = -dk * cl(r2)
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.LENS_BREATHING, "Lens breathing", K, "As the focus is pulled the picture grows a little and bends at the edges, holds, and settles back.",
        listOf(amount(def = 0.5f), speed("Focus pulls", 1, 4, 1), ch("way", "Picture", 0, "Grows", "Shrinks"), of("bend", "Edge bend", 6f), f("time", "Pull takes", 0.04f, 0.5f, 0.3f, TrackHint.WIDTH), f("light", "Brighter with it", -6f, 6f, 1f, TrackHint.EXPOSURE, "×%.1f")),
        warp {
            val v = rx1Breath(); val s = v[0]; val br = v[1]; val ir = v[2]; val l = v[3]
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy
                val k = s * (1f + br * min((dx * dx + dy * dy) * ir, 4f))
                o[0] = cx + dx / k; o[1] = cy + dy / k; o[3] = l
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.PAUSE_FREEZE, "Record pause freeze", K, "Like a paused tape: the picture holds and shakes, a torn band runs along the bottom, then it plays on.",
        listOf(amount(def = 0.6f), speed("Pauses", 1, 4, 1), f("hold", "Pause length", 0.1f, 0.9f, 0.45f, TrackHint.WIDTH),
            ch("edge", "Torn band", 0, "Bottom", "Top"), f("band", "Band height", 0.05f, 1f, 0.14f, TrackHint.WIDTH), seed()),
        warp {
            val v = rx1Pause(); val pz = v[0] > 0.5f; val jx = v[1]; val jy = v[2]; val k = v[3].toInt()
            val y0 = v[4]; val ib = v[5]; val sh = v[6]; val rh = v[7]; val la = v[8]
            WarpFn { x, y, o ->
                if (!pz) return@WarpFn
                o[0] = x - jx; o[1] = y - jy
                val into = (y - y0) * ib
                if (into > 0f) {
                    val f = cl(into)
                    val hv = hash(floor(y / rh).toInt(), k, 7)
                    o[0] += sh * f * (hv - 0.5f) * 2f
                    o[3] = la * f * hv
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.REWIND_SCRUB, "Rewind scrub", K, "Running back on tape: the picture jerks and wobbles while tracking lines crawl up through it.",
        listOf(amount(def = 0.6f), speed("Rewinds", 1, 4, 1), n("lines", "Tracking lines", 1, 4, 2, TrackHint.PLAIN),
            of("band", "Line height", 6f, 0.3f), ch("way", "Lines crawl", 0, "Up", "Down"), seed()),
        warp {
            val v = rx1Rewind(); val k = v[2].toInt(); val nl = v[3].toInt()
            val bh = max(bounds.bottom - bounds.top, 1f); val top = bounds.top
            WarpFn { x, y, o ->
                o[0] = x + v[0] + v[8] * sin(TAU * (y / v[9] + v[10]))
                o[1] = y + v[1]
                for (li in 0 until nl) {
                    val yc = top + bh * fr(li.toFloat() / nl - v[4])
                    val f = 1f - abs(y - yc) / (bh * v[5])
                    if (f > 0f) {
                        val row = floor(y / v[7]).toInt()
                        o[0] += v[6] * f * (hash(row, k, li) - 0.5f) * 2f
                        o[3] += v[11] * f * hash(floor(x / (v[7] * 3f)).toInt(), row, k + li)
                    }
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.FASTFORWARD_SKIM, "Fast forward skim", K, "Skipping ahead: the picture jumps forward in hops, a tracking band runs down and a ▶▶ blinks on it.",
        listOf(amount(def = 0.6f), speed("Skims", 1, 4, 2), b("arrow", "Arrow", true),
            ch("place", "Arrow at", 0, "Top right", "Top left", "Bottom right", "Bottom left", "Middle").copy(visible = { k -> k("arrow") > 0.5f }),
            of("size", "Arrow size", 5f, 0.3f).copy(visible = { k -> k("arrow") > 0.5f }), seed()),
        warp {
            val v = rx1Forward(); val k = v[2].toInt(); val arrow = v[3] > 0.5f
            val bh = max(bounds.bottom - bounds.top, 1f); val yc = bounds.top + bh * v[8]
            val ax = v[4]; val ay = v[5]; val s = v[6]
            WarpFn { x, y, o ->
                o[0] = x - v[0]; o[1] = y + v[1]
                val f = 1f - abs(y - yc) / (bh * v[11])
                if (f > 0f) {
                    o[0] += v[9] * f * (hash(floor(y / v[10]).toInt(), k, 5) - 0.5f) * 2f
                    o[3] = 0.3f * amt * f
                }
                if (arrow) for (ai in 0 until 2) {
                    val lx = (x - (ax - s + ai * s)) / s
                    if (lx in 0f..1f && abs(y - ay) < (1f - lx) * s * 0.5f) o[3] = v[7]
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.JUMP_CUT_PAIR, "Jump cut pair", K, "Cuts back and forth between two framings: the normal one and a closer one a little off to the side.",
        listOf(amount(def = 0.5f), speed("Cut pairs", 1, 6, 2), ch("way", "Cuts to", 0, "Closer", "Wider"), f("tilt", "Tilt", 0f, 45f, 0f, TrackHint.ANGLE, "%.0f°"), seed(), of("close", "How close", 4f), of("off", "Off to the side", 5f), f("share", "Second one lasts", 0.1f, 0.9f, 0.5f, TrackHint.WIDTH)),
        warp { rx1PoseFn(rx1JumpCut()) },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.MATCH_CUT_SPIN, "Match cut spin", K, "Holds, then spins a full turn with a zoom bump and lands exactly where it started.",
        listOf(amount("Zoom", 0.5f), speed("Spins (±)", -4, 4, 1), hold(0.4f), n("turns", "Turns per spin", 1, 4, 1), ch("way", "Zoom goes", 0, "In", "Out")),
        warp { if (sp == 0) null else rx1PoseFn(rx1MatchSpin()) },
        anchor = "Turn center", clip = false,
    )
    fx(
        EffectType.SELFIE_STICK_SWAY, "Selfie stick sway", K, "A close-up held at arm's length, circling and bobbing a little.",
        listOf(amount(def = 0.5f), speed("Circles", 1, 6, 1), f("zoom", "Close-up", 0f, 1f, 0.5f), of("roll", "Roll", 6f), of("bob", "Bob", 8f)),
        warp { rx1PoseFn(rx1Selfie()) },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.BODYCAM_PULSE, "Body cam pulse", K, "A chest camera: a breathing bob, a bump on every step and a wide, bent lens.",
        listOf(amount(def = 0.5f), speed("Breaths", 1, 4, 1), n("steps", "Bumps / loop", 0, 16, 6), f("lens", "Wide lens", 0f, 1f, 0.5f),
            of("kick", "Bump size", 5f).copy(visible = { k -> k("steps") > 0f }), f("sway", "Side sway", 0f, 1f, 0f)),
        warp {
            val v = rx1Bodycam(); val m = Rx1M(v); val kb = v[6]; val ir = v[7]; val dk = v[8]
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy
                val rn2 = min((dx * dx + dy * dy) * ir, 6f)
                val f = 1f + kb * (rn2 - 0.5f)
                val qx = cx + dx * f; val qy = cy + dy * f
                o[0] = m.x(qx, qy); o[1] = m.y(qx, qy)
                o[3] = -dk * cl(rn2 * 0.5f)
            }
        },
        anchor = "Center", clip = false,
    )

    // ---- reactions ----
    fx(
        EffectType.CRINGE_WINCE, "Cringe wince", R, "Recoils away in little jerks, shrinking and leaning back, its outline shivering.",
        listOf(amount(def = 0.6f), speed("Winces", 1, 4, 1), ch("dir", "Recoil", 0, "Left", "Right"), of("shake", "Jerks", 5f), of("shiver", "Shiver", 5f)),
        warp {
            val v = rx1Cringe(); val m = Rx1M(v); val sa = v[6]; val il = v[7]; val ph = v[8]
            WarpFn { x, y, o ->
                o[0] = m.x(x, y) + sa * sin(TAU * (y * il + ph)); o[1] = m.y(x, y)
            }
        },
        anchor = "Pivot", clip = false,
    )
    fx(
        EffectType.SHRUG_BOUNCE, "Shrug bounce", R, "The shoulders lift up around the head, hold, and drop with a little bounce.",
        listOf(amount(def = 0.6f), speed("Shrugs", 1, 4, 1), ch("side", "Shoulders", 0, "Both", "Left", "Right"), of("head", "Head sinks", 5f)),
        warp {
            val v = rx1Shrug(); val m = Rx1M(v); val lift = v[6]; val sink = v[7]; val ibw = v[8]; val ibh = v[9]
            val l = bounds.left; val tp = bounds.top; val one = v[10].toInt()
            WarpFn { x, y, o ->
                val xn = (x - l) * ibw; val yn = (y - tp) * ibh
                val side = sm(0.12f, 0.35f, abs(xn - 0.5f))
                val band = 1f - sm(0f, 0.3f, abs(yn - 0.42f))
                val hd = (1f - side) * (1f - sm(0.2f, 0.5f, yn))
                val up = if (one == 1 && xn > 0.5f || one == 2 && xn < 0.5f) 0f else side
                o[0] = m.x(x, y); o[1] = m.y(x, y) + lift * up * band - sink * hd
            }
        },
        anchor = "Pivot", clip = false,
    )
    fx(
        EffectType.NOD_YES_BEAT, "Nod yes beat", R, "A quick nod down on every beat, the top dipping and shading as it tips.",
        listOf(amount(def = 0.6f), speed("Nods", 1, 8, 4), f("tilt", "Tilt", -30f, 30f, 0f, TrackHint.ANGLE, "%.0f°"), of("shade", "Shade", 5f)),
        warp {
            val v = rx1Nod(); val m = Rx1M(v); val dr = v[6]; val dk = v[7]; val ibh = v[8]; val tp = bounds.top
            WarpFn { x, y, o ->
                val k = 1f - cl((y - tp) * ibh)
                o[0] = m.x(x, y); o[1] = m.y(x, y) - dr * k * k
                o[3] = -dk * k
            }
        },
        anchor = "Pivot", clip = false,
    )
    fx(
        EffectType.SHAKE_NO, "Shake no", R, "Shakes its head side to side, snapping to a stop at each side.",
        listOf(amount(def = 0.6f), speed("Shakes", 1, 6, 2), of("turn", "Turns away", 8f), of("tilt", "Tilt", 6f)),
        warp { rx1PoseFn(rx1ShakeNo()) },
        anchor = "Pivot", clip = false,
    )
    fx(
        EffectType.BOW_DOWN, "Bow down", R, "Bends forward in a bow (toward you or to a side), holds it and straightens up.",
        listOf(amount(def = 0.6f), speed("Bows", 1, 4, 1), ch("style", "Bow", 0, "Toward you", "Lean left", "Lean right"),
            of("persp", "Perspective", 5f).copy(visible = { k -> Math.round(k("style")) == 0 }), of("shade", "Shade", 5f)),
        warp {
            val v = rx1Bow(); val m = Rx1M(v); val wd = v[6]; val dk = v[7]; val ibh = v[8]; val px = v[9]; val tp = bounds.top
            WarpFn { x, y, o ->
                val k = 1f - cl((y - tp) * ibh)
                val qx = px + (x - px) / (1f + wd * k)
                o[0] = m.x(qx, y); o[1] = m.y(qx, y)
                o[3] = -dk * k
            }
        },
        anchor = "Pivot", clip = false,
    )
    fx(
        EffectType.DAB_SNAP, "Dab pose snap", R, "Snaps into a sudden lean with a flash, holds the pose, and comes back.",
        listOf(amount(def = 0.6f), speed("Dabs", 1, 4, 1), ch("dir", "Lean", 0, "Left", "Right"), f("flash", "Flash", 0f, 1f, 0.6f),
            of("slide", "Slide", 6f), f("tremble", "Tremble", 0f, 1f, 0f)),
        warp { rx1PoseFn(rx1Dab()) },
        anchor = "Pivot", clip = false,
    )
    fx(
        EffectType.JUMP_JOY, "Jump for joy", R, "Hops up stretching, sparkles twinkling on it in the air, and lands in a big squash.",
        listOf(amount(def = 0.6f), speed("Hops", 1, 6, 2), b("stars", "Sparkles", true), of("size", "Sparkle size", 3f, 0.3f).copy(visible = { k -> k("stars") > 0.5f }),
            n("flips", "Flips in the air", -3, 3, 0, TrackHint.PLAIN), seed()),
        warp {
            val v = rx1Jump(); val m = Rx1M(v); val st = v[6]; val cell = v[7]
            WarpFn { x, y, o ->
                val sx = m.x(x, y); val sy = m.y(x, y)
                o[0] = sx; o[1] = sy
                if (st > 0f) {
                    val ix = floor(sx / cell); val iy = floor(sy / cell)
                    val hi = ix.toInt(); val hj = iy.toInt()
                    if (hash(hi, hj, 11) > 0.6f) {
                        val ss = cell * 0.4f * (0.5f + 0.5f * hash(hi, hj, 12))
                        val ax = abs(sx - (ix + 0.5f) * cell); val ay = abs(sy - (iy + 0.5f) * cell)
                        val f = 1f - max(ax, ay) / ss
                        if (f > 0f && min(ax, ay) < 0.18f * ss * f) o[3] = 0.9f * st * f
                    }
                }
            }
        },
        anchor = "Pivot", clip = false,
    )
    fx(
        EffectType.COLLAPSE_SLUMP, "Collapse slump", R, "Sags, leans and slides down in a heap, its middle bulging, then pulls itself back up.",
        listOf(amount(def = 0.6f), speed("Slumps", 1, 4, 1), ch("dir", "Leans", 0, "Right", "Left"), of("bulge", "Bulge", 5f)),
        warp {
            val v = rx1Slump(); val m = Rx1M(v); val bg = v[6]; val l = v[7]; val ibh = v[8]; val px = v[9]; val tp = bounds.top
            WarpFn { x, y, o ->
                val yn = (y - tp) * ibh
                val qx = px + (x - px) / (1f + bg * rx1Bump(yn, 0.72f, 0.35f))
                o[0] = m.x(qx, y); o[1] = m.y(qx, y); o[3] = l
            }
        },
        anchor = "Pivot", clip = false,
    )
    fx(
        EffectType.PEEKABOO_REACT, "Peek-a-boo", R, "Hides behind the edge of its box, peeks once, pops out with a bounce and ducks away again.",
        listOf(amount("Pop", 0.6f), speed("Peeks", 1, 4, 1), ch("side", "Hide behind", 0, "Bottom", "Left", "Right", "Top"), f("tease", "First peek", 0f, 1f, 0.3f)),
        warp {
            val v = rx1Peek(); val m = Rx1M(v); val side = v[6].toInt(); val cut = v[7]
            WarpFn { x, y, o ->
                o[0] = m.x(x, y); o[1] = m.y(x, y)
                if (if (side == 0) y > cut else if (side == 1) x < cut else if (side == 3) y < cut else x > cut) o[2] = 0f
            }
        },
        anchor = "Pivot", clip = false,
    )
    fx(
        EffectType.CONFUSED_SPIN, "Spin of confusion", R, "Turns all the way around, hesitating and wobbling, its head tilting and swimming.",
        listOf(amount(def = 0.6f), speed("Turns", 1, 4, 1), of("tilt", "Head tilt", 5f), of("swim", "Swimming", 6f)),
        warp {
            val v = rx1Confused(); val m = Rx1M(v); val wa = v[6]; val il = v[7]; val ph = v[8]; val l = v[9]
            WarpFn { x, y, o ->
                o[0] = m.x(x, y) + wa * sin(TAU * (y * il + ph)); o[1] = m.y(x, y); o[3] = l
            }
        },
        anchor = "Turn center", clip = false,
    )
    fx(
        EffectType.CHILL_SWAY, "Chill sway", R, "A relaxed lean from side to side with a soft bob, like vibing to music.",
        listOf(amount(def = 0.5f), speed("Sways", 1, 4, 1), of("lean", "Lean", 4f), of("bob", "Bob", 10f)),
        warp { rx1PoseFn(rx1Chill()) },
        anchor = "Pivot", clip = false,
    )
    fx(
        EffectType.GULP_BEAT, "Gulp beat", R, "A nervous gulp: it lifts a little, then a swallow bulge travels down through it.",
        listOf(amount(def = 0.6f), speed("Gulps", 1, 4, 2), size("Bulge size", 0.4f), ch("way", "Travels", 0, "Down", "Up"), of("shine", "Shine", 5f)),
        warp {
            val v = rx1Gulp(); val m = Rx1M(v); val amp = v[6]; val yb = v[7]; val iw = v[8]; val px = v[9]; val la = v[10]
            WarpFn { x, y, o ->
                val e = (y - yb) * iw; val g = exp(-e * e)
                val qx = px + (x - px) / (1f + amp * g)
                o[0] = m.x(qx, y); o[1] = m.y(qx, y); o[3] = la * g
            }
        },
        anchor = "Pivot", clip = false,
    )
}
