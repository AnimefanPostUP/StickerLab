package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The last reaction ideas of docs/effect-ideas that are drawn around the element, merged into a
 * few effects with a choice of kinds (their variants). A color whose alpha is 0 stands for the
 * kind's own.
 */

private const val INK = 0xFF1B1622.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()
internal fun Gx.ownCol(key: String, def: Long): Int = col(key).let { if (A(it) == 0) def.toInt() else it }
internal fun Gx.gagR() = max(rx1Bw(), rx1Bh()) / 2f
/** A filled shape with a dark line around it. */
internal fun Gx.inked(c: Canvas, p: Paint, path: Path, color: Int, w: Float, ink: Int = INK) { fill(p, color); c.drawPath(path, p); stroke(p, ink, w); c.drawPath(path, p) }
internal inline fun Canvas.at(x: Float, y: Float, deg: Float = 0f, sx: Float = 1f, sy: Float = sx, f: () -> Unit) { save(); translate(x, y); rotate(deg); scale(sx, sy); f(); restore() }
private fun lifeOf(q: Float) = min(1f, q * 7f) * min(1f, (1f - q) * 4f)

/** A cartoon hand of size [s] around 0, 0: fingers up; [pose] 0 = open, 1 = pointing, 2 = fist up. */
internal fun Gx.hand(c: Canvas, p: Paint, s: Float, pose: Int, skin: Int, arm: Float = 0f) {
    val w = max(1f, s * 0.07f)
    fun part(l: Float, t: Float, r: Float, b: Float, rr: Float) = Path().apply { addRoundRect(RectF(l, t, r, b), rr, rr, Path.Direction.CW) }
    val all = Path()
    if (arm > 0f) all.op(part(-s * 0.26f, s * 0.35f, s * 0.26f, s * (0.5f + arm), s * 0.1f), Path.Op.UNION)
    all.op(part(-s * 0.42f, -s * 0.12f, s * 0.42f, s * 0.55f, s * 0.24f), Path.Op.UNION)
    for (k in 0..3) {
        val x = -s * 0.42f + k * s * 0.215f; val up = when (pose) { 0 -> s * (0.82f - 0.12f * abs(k - 1.4f)); 1 -> if (k == 0) s * 0.95f else s * 0.24f; else -> s * 0.24f }
        all.op(part(x, -up, x + s * 0.195f, s * 0.2f, s * 0.1f), Path.Op.UNION)
    }
    val th = Path(); th.addRoundRect(RectF(-s * 0.1f, -s * 0.42f, s * 0.12f, s * 0.22f), s * 0.11f, s * 0.11f, Path.Direction.CW)
    th.transform(android.graphics.Matrix().apply { setRotate(if (pose == 0) 48f else 20f); postTranslate(s * 0.45f, s * 0.12f) }); all.op(th, Path.Op.UNION)
    inked(c, p, all, skin, w)
    stroke(p, INK, w * 0.7f)
    for (k in 1..3) { val x = -s * 0.42f + k * s * 0.215f - s * 0.01f; c.drawLine(x, -s * (if (pose == 0) 0.08f else 0.05f), x, s * 0.12f, p) }
}

internal val HAND_GAGS = arrayOf("Facepalm", "Slow clap", "Waving hello", "Hiding behind hands", "Cheering crowd", "Tapping the temple")
internal val STREAMS = arrayOf("Rainbow", "Fire breath", "Ice breath", "River of tears", "Sigh", "Whistling", "Blown kiss", "Sneeze spray")
internal val AURAS = arrayOf("Buff", "Debuff", "Healing", "Aww", "Likes", "Mourning")
internal val PROPS = arrayOf("Rage quit controller", "Mic drop", "Share arrow", "Thrown phone")

internal fun GenReg.gagsDrawFx() {
    fx(
        EffectType.HAND_GAG, "Hand gag", EffectGroup.REACTION, "Cartoon hands: a facepalm, a slow clap, waving, hiding the face, a cheering crowd.",
        listOf(ch("kind", "Hands", 0, *HAND_GAGS), size("Hand size", 0.4f), speed("Times / loop", 1, 8, 2), amount(def = 0.6f), n("count", "Hands", 3, 16, 7, TrackHint.PLAIN).forKinds(4), b("reverse", "Other side", false).forKinds(0, 2, 5)),
        draw { c, p ->
            val r = gagR(); val s = r * (0.3f + 0.7f * this.p("size")); val skin = ownCol("color", 0xFFFFC98F); val q = fr(n * t); val way = if (this.p("reverse") > 0.5f) -1f else 1f
            val mx = bounds.centerX(); val bot = bounds.bottom
            fun star(x: Float, y: Float, a: Float) { val path = Path(); star(path, x, y, s * 0.9f * a, 9, 0.6f); inked(c, p, path, ownCol("color2", 0xFFFFE14D), s * 0.05f) }
            when (i("kind")) {
                0 -> {
                    val e = anchorAt(0.5f, 0.3f); val down = sm(0.12f, 0.24f, q) * (1f - sm(0.82f, 0.96f, q)); val hit = rx1Bump(q, 0.28f, 0.08f)
                    if (hit > 0f) star(e.x, e.y, 0.8f + 0.5f * hit * amt)
                    c.at(e.x + way * (1f - down) * r * 0.9f, e.y + s * 0.15f + (1f - down) * r * 1.1f, way * (-70f + 40f * (1f - down)), 1f + 0.12f * hit) { if (down > 0.01f) hand(c, p, s, 0, skin, 1.4f) }
                }
                1 -> {
                    val a = anchorAt(0.5f, 0.95f); val near = 1f - abs(sin(PIF * n * t)); val k = near * near
                    if (k > 0.6f) for (j in 0 until 7) { val an = -PIF * (0.1f + 0.8f * j / 6f); val d0 = s * (0.95f + 0.2f * k); stroke(p, INK, s * 0.07f); c.drawLine(a.x + cos(an) * d0, a.y + sin(an) * d0, a.x + cos(an) * (d0 + s * 0.35f * amt), a.y + sin(an) * (d0 + s * 0.35f * amt), p) }
                    for (side in intArrayOf(-1, 1)) c.at(a.x + side * s * (0.14f + 0.75f * (1f - k)), a.y, side * (8f + 25f * (1f - k)), side.toFloat(), 1f) { hand(c, p, s, 0, skin, 0.7f) }
                }
                2 -> {
                    val a = anchorAt(if (way > 0f) 1f else 0f, 0.35f); val sw = sin(TAU * 2 * n * t) * 28f * (0.3f + amt)
                    c.save(); c.rotate(sw + way * 8f, a.x, a.y + s * 1.1f); c.at(a.x, a.y, 0f, way, 1f) { hand(c, p, s, 0, skin, 0.8f) }; c.restore()
                    for (j in 0..1) for (side in intArrayOf(-1, 1)) { stroke(p, INK, s * 0.05f); val d = s * (0.95f + 0.22f * j); c.drawArc(a.x - d, a.y - d - s * 0.2f, a.x + d, a.y + d - s * 0.2f, if (side < 0) 190f else 325f, 25f, false, p) }
                }
                3 -> {
                    val e = anchorAt(0.5f, 0.35f); val peek = sm(0.45f, 0.55f, q) * (1f - sm(0.8f, 0.9f, q)); val z = max(s, r * 0.55f)
                    for (side in intArrayOf(-1, 1)) c.at(e.x + side * z * (0.42f + 0.5f * peek), e.y + z * (0.05f + 0.25f * peek * amt), side * (-6f + 18f * peek), side.toFloat(), 1f) { hand(c, p, z, 0, skin, 0.9f) }
                }
                4 -> {
                    val cnt = i("count"); val wd = bounds.width() * 1.5f
                    for (k in 0 until cnt) {
                        val z = s * 0.6f * (0.8f + 0.5f * hash(k, 1)); val x = mx - wd / 2 + wd * (k + 0.5f) / cnt; val hop = abs(sin(PIF * (n * t + 0.35f * hash(k, 2)) )) * z * 0.7f * amt
                        c.at(x, bot + z * 0.25f - hop, 14f * sin(TAU * (n * t + hash(k, 3))), if (k % 2 == 0) 1f else -1f, 1f) { hand(c, p, z, (hash(k, 4) * 3f).toInt().coerceAtMost(2), ownCol("color", 0xFF2B2140), 1.2f) }
                    }
                }
                else -> {
                    val e = anchorAt(0.5f + way * 0.42f, 0.15f); val tap = max(0f, sin(TAU * 2 * n * t))
                    c.at(e.x + way * s * (0.75f - 0.3f * tap), e.y + s * 0.4f, -way * 52f, way, 1f) { hand(c, p, s, 1, skin, 0.9f) }
                    // the bright idea
                    val by = bounds.top - s * 0.55f; val lit = 0.6f + 0.4f * pulse(n); val br = s * 0.34f
                    fill(p, withA(0xFFFFE14D.toInt(), (110 * lit * amt).toInt())); c.drawCircle(mx, by, br * (1.5f + 0.3f * lit), p)
                    fill(p, 0xFFFFE97A.toInt()); c.drawCircle(mx, by, br, p); stroke(p, INK, s * 0.05f); c.drawCircle(mx, by, br, p)
                    val base = Path().apply { addRoundRect(RectF(mx - br * 0.45f, by + br * 0.85f, mx + br * 0.45f, by + br * 1.45f), br * 0.12f, br * 0.12f, Path.Direction.CW) }; inked(c, p, base, 0xFFB9C2CC.toInt(), s * 0.05f)
                }
            }
            true
        },
        colors = listOf(col("color", "Hands (alpha 0 = its own)", 0x00FFC98F), col("color2", "Impact (alpha 0 = its own)", 0x00FFE14D)), blend = ModBlend.OVER, clip = false, anchor = "Where",
    )
    fx(
        EffectType.BREATH_STREAM, "Breath & streams", EffectGroup.REACTION, "Something comes out: a rainbow, fire, icy breath, rivers of tears, a sigh, a whistle, a kiss.",
        listOf(ch("kind", "What", 0, *STREAMS), amount("Length", 0.6f), speed("Times / loop", 1, 8, 2), size("Width", 0.4f), ang(label = "Direction", def = 20f), seed()),
        draw { c, p ->
            val r = gagR(); val kind = i("kind"); val a = if (kind == 3) anchorAt(0.5f, 0.38f) else anchorAt(0.5f, 0.6f); val len = r * (0.6f + 1.6f * amt); val wd = r * (0.12f + 0.45f * this.p("size"))
            val an = Math.toRadians(this.p("angle").toDouble()).toFloat(); val dx = cos(an); val dy = sin(an); val path = Path()
            when (kind) {
                0 -> {
                    // an arc falling away, its bands flowing
                    val cols = intArrayOf(0xFFFF4B4B.toInt(), 0xFFFF9F2E.toInt(), 0xFFFFE14D.toInt(), 0xFF4CD964.toInt(), 0xFF3D9BFF.toInt(), 0xFF9B5CFF.toInt())
                    for (k in cols.indices) {
                        path.rewind(); val off = (k - 2.5f) / 6f
                        for (j in 0..24) { val f = j / 24f; val sp0 = wd * (0.25f + 0.9f * f); val x = a.x + dx * len * f - dy * off * sp0; val y = a.y + dy * len * f + f * f * len * 0.8f + dx * off * sp0 + sin(TAU * (f * 1.5f - n * t)) * wd * 0.12f * f; if (j == 0) path.moveTo(x, y) else path.lineTo(x, y) }
                        stroke(p, cols[k], wd * 0.17f); c.drawPath(path, p)
                    }
                    for (k in 0 until 9) { val f = fr(n * t + hash(k, 1)); fill(p, withA(WHITE, (230 * lifeOf(f)).toInt())); star(path, a.x + dx * len * f + (hash(k, 2) - 0.5f) * wd, a.y + dy * len * f + f * f * len * 0.8f + (hash(k, 3) - 0.5f) * wd, wd * 0.13f, 4, 0.3f); c.drawPath(path, p) }
                }
                1, 2, 4, 7 -> {
                    val puffs = if (kind == 4) 6 else 34; val on = when (kind) { 4, 7 -> 1f; else -> 0.75f + 0.25f * cos(TAU * n * t) }
                    for (k in 0 until puffs) {
                        val life = if (kind == 7 || kind == 4) fr(n * t - 0.25f * hash(k, 1)) * 1.25f else fr(n * t * 2 + hash(k, 1)); if (life > 1f) continue
                        val f = 1f - (1f - life) * (1f - life); val sd = (hash(k, 2) - 0.5f) * wd * (0.25f + 1.5f * f); val d = len * f * on * (0.75f + 0.25f * hash(k, 4))
                        val x = a.x + dx * d - dy * sd; val y = a.y + dy * d + dx * sd + (if (kind == 7) f * f * r * 0.35f else if (kind == 1) -f * f * r * 0.15f else 0f); val o = lifeOf(life)
                        when (kind) {
                            1 -> { val z = wd * (0.16f + 0.42f * f); fill(p, withA(mix(mix(0xFFFFF6B0.toInt(), ownCol("color", 0xFFFF8A1A), min(1f, f * 2f)), 0xFFB01A10.toInt(), max(0f, f * 2f - 1f)), (190 * o).toInt())); c.drawCircle(x, y, z, p) }
                            2 -> { val z = wd * (0.14f + 0.45f * f); fill(p, withA(mix(WHITE, ownCol("color", 0xFF8FD8FF), f), (95 * o).toInt())); c.drawCircle(x, y, z, p)
                                if (k % 3 == 0) { stroke(p, withA(WHITE, (255 * o).toInt()), max(1f, wd * 0.035f)); for (j in 0..2) { val b = PIF * j / 3f + life * 2f; c.drawLine(x - cos(b) * wd * 0.15f, y - sin(b) * wd * 0.15f, x + cos(b) * wd * 0.15f, y + sin(b) * wd * 0.15f, p) } } }
                            4 -> { fill(p, withA(ownCol("color", 0xFFE9EEF5), (210 * o).toInt())); cloud(c, p, x, y, wd * (0.6f + 1.1f * f)) }
                            else -> { val z = wd * (0.04f + 0.09f * hash(k, 5)); fill(p, withA(ownCol("color", 0xFF9FDCF5), (240 * o).toInt())); c.drawCircle(x, y, z, p) }
                        }
                    }
                }
                3 -> {
                    val g = bounds.width() * 0.17f; val blue = ownCol("color", 0xFF63BDF5); val ground = bounds.bottom + r * 0.05f
                    val pool = wd * (1.6f + 1.2f * amt); fill(p, withA(blue, 215)); c.drawOval(a.x - pool - g, ground - r * 0.1f, a.x + pool + g, ground + r * 0.12f, p)
                    for (side in intArrayOf(-1, 1)) {
                        val x0 = a.x + side * g; val w0 = wd * 0.22f
                        path.rewind(); path.moveTo(x0 - w0, a.y)
                        for (j in 0..16) { val f = j / 16f; path.lineTo(x0 + side * f * f * wd * 0.7f - w0 * (1f + 0.5f * f) + sin(TAU * (f * 2f - n * t)) * w0 * 0.25f, a.y + (ground - a.y) * f) }
                        for (j in 16 downTo 0) { val f = j / 16f; path.lineTo(x0 + side * f * f * wd * 0.7f + w0 * (1f + 0.5f * f) + sin(TAU * (f * 2f - n * t)) * w0 * 0.25f, a.y + (ground - a.y) * f) }
                        path.close(); fill(p, withA(blue, 235)); c.drawPath(path, p)
                        for (j in 0 until 5) { val f = fr(n * t + j / 5f); stroke(p, withA(WHITE, (200 * lifeOf(f)).toInt()), w0 * 0.22f); val x = x0 + side * f * f * wd * 0.7f + (hash(j, 7) - 0.5f) * w0; c.drawLine(x, a.y + (ground - a.y) * f, x, a.y + (ground - a.y) * min(1f, f + 0.12f), p) }
                    }
                    for (j in 0..2) { val f = fr(n * t + j / 3f); stroke(p, withA(WHITE, (170 * (1f - f)).toInt()), r * 0.015f); c.drawOval(a.x - (pool + g) * f * 0.9f, ground - r * 0.09f * f, a.x + (pool + g) * f * 0.9f, ground + r * 0.1f * f, p) }
                }
                5 -> for (k in 0 until 4) {
                    val f = fr(n * t + k / 4f); val o = lifeOf(f); val x = a.x + dx * len * f - dy * sin(TAU * f) * wd * 0.6f; val y = a.y + dy * len * f + dx * sin(TAU * f) * wd * 0.6f - f * f * r * 0.4f; val z = wd * (0.18f + 0.16f * f)
                    val cc = withA(ownCol("color", 0xFF2B2140), (255 * o).toInt()); fill(p, cc); c.at(x, y, 12f * sin(TAU * (f + k))) {
                        c.drawOval(-z, z * 0.3f, z * 0.15f, z * 1.15f, p); stroke(p, cc, z * 0.2f); c.drawLine(z * 0.05f, z * 0.7f, z * 0.05f, -z * 1.3f, p); if (k % 2 == 0) { path.rewind(); path.moveTo(z * 0.05f, -z * 1.3f); path.quadTo(z * 0.9f, -z * 0.9f, z * 0.6f, -z * 0.1f); c.drawPath(path, p) } else { c.drawLine(z * 0.05f, -z * 1.3f, z * 1.2f, -z * 1.5f, p); c.drawLine(z * 1.2f, -z * 1.5f, z * 1.2f, z * 0.5f, p); fill(p, cc); c.drawOval(z * 0.2f, z * 0.1f, z * 1.3f, z * 0.95f, p) }
                    }
                }
                else -> {
                    val f = fr(n * t); val o = lifeOf(f); val e = 1f - (1f - f) * (1f - f); val x = a.x + dx * len * e; val y = a.y + dy * len * e - sin(PIF * f) * r * 0.3f; val z = wd * (0.35f + 0.55f * f)
                    val red = ownCol("color", 0xFFFF3D6E)
                    for (k in 1..7) { val g = max(0f, f - k * 0.05f); val b = 1f - (1f - g) * (1f - g); fill(p, withA(if (k % 2 == 0) WHITE else red, (200 * o * (1f - k / 8f)).toInt())); star(path, a.x + dx * len * b + (hash(k, 3) - 0.5f) * wd * 0.6f, a.y + dy * len * b - sin(PIF * g) * r * 0.3f + (hash(k, 4) - 0.5f) * wd * 0.6f, wd * 0.14f, 4, 0.3f); c.drawPath(path, p) }
                    c.at(x, y, -14f + 10f * sin(TAU * 2 * f)) { heart(path, 0f, 0f, z); inked(c, p, path, withA(red, (255 * o).toInt()), z * 0.09f, withA(INK, (255 * o).toInt())); fill(p, withA(WHITE, (170 * o).toInt())); c.drawOval(-z * 0.62f, -z * 0.55f, -z * 0.28f, -z * 0.22f, p) }
                }
            }
            true
        },
        colors = listOf(col("color", "Color (alpha 0 = its own)", 0x00FF8A1A)), blend = ModBlend.OVER, clip = false, anchor = "Mouth",
    )
    fx(
        EffectType.STATUS_AURA, "Status aura", EffectGroup.REACTION, "Signs rising (or sinking) in a colored glow: power up, power down, healing, aww, likes.",
        listOf(ch("kind", "Status", 0, *AURAS), amount("Glow", 0.6f), n("count", "Signs", 1, 24, 9, TrackHint.PLAIN), size("Sign size", 0.4f), speed("Rises / loop", 1, 6, 1), seed()),
        draw { c, p ->
            val r = gagR(); val kind = i("kind"); val z = r * (0.08f + 0.2f * this.p("size")); val path = Path(); val mx = bounds.centerX(); val down = kind == 1
            val main = ownCol("color", longArrayOf(0xFFFFC83D, 0xFF8E3CC9, 0xFF3DDC6E, 0xFFFF9EC4, 0xFF2E7DFF, 0xFF9AA3B5)[kind]); val hi = ownCol("color2", longArrayOf(0xFFFFF3B0, 0xFFD39CF5, 0xFFD8FFE2, 0xFFFFE3EE, 0xFFFF4B6E, 0xFFFFD27A)[kind])
            // the glow from the ground (or from above)
            val gl = 0.75f + 0.25f * cos(TAU * 2 * n * t); val gy = if (down) bounds.top else bounds.bottom; val gr = r * 1.35f
            p.reset(); p.isAntiAlias = true; p.shader = RadialGradient(0f, 0f, gr, intArrayOf(withA(main, (150 * amt * gl).toInt()), withA(main, (60 * amt * gl).toInt()), withA(main, 0)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            c.save(); c.translate(mx, gy); c.scale(1f, 1.05f); c.drawCircle(0f, 0f, gr, p); c.restore(); p.shader = null
            for (k in 0 until i("count")) {
                val f = fr(n * t + (k + hash(k, 1) * 0.6f) / i("count")); val o = lifeOf(f); val x = mx + (hash(k, 2) - 0.5f) * bounds.width() * 1.35f + sin(TAU * (f + hash(k, 3))) * z * 0.4f
                val tall = bounds.height() * 1.25f; val y = if (down) bounds.top - z + tall * f else bounds.bottom + z * 0.3f - tall * f; val s = z * (0.7f + 0.5f * hash(k, 4)); val cc = withA(if (k % 3 == 2) hi else main, (255 * o).toInt()); val ink = withA(mix(main, 0xFF000000.toInt(), 0.6f), (255 * o).toInt())
                path.rewind()
                when (kind) {
                    0, 1 -> { val d = if (down) -1f else 1f; path.moveTo(x, y - s * d); path.lineTo(x + s * 0.8f, y); path.lineTo(x + s * 0.35f, y); path.lineTo(x + s * 0.35f, y + s * 0.9f * d); path.lineTo(x - s * 0.35f, y + s * 0.9f * d); path.lineTo(x - s * 0.35f, y); path.lineTo(x - s * 0.8f, y); path.close(); inked(c, p, path, cc, s * 0.12f, ink) }
                    2 -> { val w = s * 0.28f; path.addRect(x - w, y - s * 0.8f, x + w, y + s * 0.8f, Path.Direction.CW); path.op(Path().apply { addRect(x - s * 0.8f, y - w, x + s * 0.8f, y + w, Path.Direction.CW) }, Path.Op.UNION); inked(c, p, path, cc, s * 0.12f, ink) }
                    3 -> { heart(path, x, y, s * 0.75f); inked(c, p, path, cc, s * 0.09f, withA(WHITE, (255 * o).toInt())) }
                    4 -> if (k % 2 == 0) { heart(path, x, y, s * 0.6f); fill(p, withA(hi, (255 * o).toInt())); c.drawCircle(x, y, s, p); fill(p, withA(WHITE, (255 * o).toInt())); c.drawPath(path, p) } else {
                        // thumb up on a round button
                        fill(p, withA(main, (255 * o).toInt())); c.drawCircle(x, y, s, p); fill(p, withA(WHITE, (255 * o).toInt())); c.drawRoundRect(x - s * 0.18f, y - s * 0.12f, x + s * 0.52f, y + s * 0.5f, s * 0.12f, s * 0.12f, p); c.drawRect(x - s * 0.5f, y - s * 0.08f, x - s * 0.26f, y + s * 0.5f, p)
                        path.moveTo(x - s * 0.18f, y - s * 0.02f); path.lineTo(x + s * 0.02f, y - s * 0.62f); path.lineTo(x + s * 0.24f, y - s * 0.5f); path.lineTo(x + s * 0.16f, y - s * 0.05f); path.close(); c.drawPath(path, p)
                    }
                    else -> { fill(p, withA(if (k % 2 == 0) hi else main, (200 * o).toInt())); c.drawCircle(x, y, s * 0.22f, p) }
                }
            }
            if (kind == 5) {
                // pay respects: the key to press, two candles
                val s = r * 0.34f; val by = bounds.bottom; val pr = rx1Bump(fr(n * t), 0.5f, 0.1f)
                val key = Path().apply { addRoundRect(RectF(mx - s * 0.6f, by - s * 0.6f, mx + s * 0.6f, by + s * 0.6f), s * 0.18f, s * 0.18f, Path.Direction.CW) }
                fill(p, 0xFF20242C.toInt()); c.drawRoundRect(mx - s * 0.6f, by - s * 0.45f, mx + s * 0.6f, by + s * 0.78f, s * 0.18f, s * 0.18f, p); c.at(0f, s * 0.13f * pr) { inked(c, p, key, 0xFFE9EDF3.toInt(), s * 0.05f); text(c, p, "F", mx, by, s * 0.95f, INK) }
                for (side in intArrayOf(-1, 1)) { val x = mx + side * s * 1.25f; fill(p, 0xFFF5EFDD.toInt()); c.drawRect(x - s * 0.16f, by - s * 0.35f, x + s * 0.16f, by + s * 0.7f, p); val fl = 1f + 0.15f * sin(TAU * (4 * n * t + side * 0.2f)); fill(p, withA(0xFFFFB02E.toInt(), 90)); c.drawCircle(x, by - s * 0.65f, s * 0.42f * fl, p); fill(p, 0xFFFFC23D.toInt()); c.drawOval(x - s * 0.1f, by - s * (0.55f + 0.38f * fl), x + s * 0.1f, by - s * 0.38f, p) }
            }
            true
        },
        colors = listOf(col("color", "Main color (alpha 0 = its own)", 0x00FFC83D), col("color2", "Second color (alpha 0 = its own)", 0x00FFF3B0)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.FLYING_PROP, "Thrown prop", EffectGroup.REACTION, "Something is dropped or thrown: a controller in a rage, the microphone, a share arrow, a phone.",
        listOf(ch("kind", "Prop", 0, *PROPS), size("Size", 0.4f), speed("Throws / loop", 1, 4, 1), amount("Power", 0.6f), b("reverse", "Other side", false), b("flash", "Flash at the impact", true)),
        draw { c, p ->
            val r = gagR(); val s = r * (0.25f + 0.55f * this.p("size")); val q = fr(n * t); val way = if (this.p("reverse") > 0.5f) -1f else 1f; val a = anchorAt(0.5f + way * 0.35f, 0.5f); val path = Path(); val kind = i("kind")
            val main = ownCol("color", longArrayOf(0xFF39404E, 0xFF2B2B33, 0xFF2E7DFF, 0xFF22262E)[kind]); val ground = bounds.bottom
            if (kind == 1) {
                // held out, let go, bounces once; dust and a ring where it lands
                val f = cl((q - 0.15f) / 0.25f); val b = cl((q - 0.4f) / 0.22f); val y = if (q < 0.4f) lerp(a.y, ground - s * 0.3f, f * f) else ground - s * 0.3f - sin(PIF * b) * s * 0.5f * amt; val fade = 1f - sm(0.88f, 0.98f, q)
                val d = cl((q - 0.4f) / 0.4f); if (d > 0f && d < 1f) { stroke(p, withA(ownCol("color2", 0xFFCFC6B8), (220 * (1f - d)).toInt()), s * 0.09f); c.drawOval(a.x - s * (0.5f + 1.6f * d), ground - s * (0.1f + 0.3f * d), a.x + s * (0.5f + 1.6f * d), ground + s * (0.1f + 0.3f * d), p); for (k in 0..5) { val an = -PIF * (0.05f + 0.9f * k / 5f); fill(p, withA(ownCol("color2", 0xFFCFC6B8), (200 * (1f - d)).toInt())); c.drawCircle(a.x + cos(an) * s * (0.5f + 1.3f * d), ground + sin(an) * s * 0.7f * d, s * (0.12f + 0.12f * d), p) } }
                c.at(a.x + way * s * 0.5f * b, y, way * (if (q < 0.4f) 150f * f else 150f + 120f * b) - 20f * way * (1f - f), s) {
                    p.reset(); val al = (255 * min(1f, q * 12f) * fade).toInt()
                    path.moveTo(-0.13f, 0f); path.lineTo(0.13f, 0f); path.lineTo(0.08f, 0.85f); path.lineTo(-0.08f, 0.85f); path.close(); inked(c, p, path, withA(main, al), 0.05f, withA(INK, al)); fill(p, withA(0xFFB9C2CC.toInt(), al)); c.drawCircle(0f, -0.16f, 0.25f, p); stroke(p, withA(INK, al), 0.05f); c.drawCircle(0f, -0.16f, 0.25f, p); stroke(p, withA(0xFF77808C.toInt(), al), 0.025f); for (k in -1..1) { c.drawLine(k * 0.1f, -0.36f, k * 0.1f, 0.03f, p); c.drawLine(-0.2f, -0.16f + k * 0.1f, 0.2f, -0.16f + k * 0.1f, p) }
                }
                return@draw true
            }
            // thrown in an arc, spinning, out to the side
            val f = cl((q - 0.12f) / 0.6f); val far = r * (1f + 1.6f * amt); val x = a.x + way * far * f; val y = if (kind == 2) a.y - far * 0.75f * f else a.y - sin(PIF * min(1f, f * 0.85f)) * r * 0.9f + f * f * r * 0.4f
            val o = min(1f, q * 12f) * (1f - sm(0.85f, 1f, f))
            if (kind != 2 && this.p("flash") > 0.5f) { val red = rx1Bump(q, 0.14f, 0.12f) + 0.6f * rx1Bump(q, 0.36f, 0.08f); fill(p, withA(ownCol("color2", 0xFFFF2A2A), (110 * red).toInt())); if (red > 0f) c.drawRoundRect(bounds.left - s * 0.2f, bounds.top - s * 0.2f, bounds.right + s * 0.2f, bounds.bottom + s * 0.2f, s * 0.3f, s * 0.3f, p) }
            for (k in 1..4) { val g = max(0f, f - k * 0.07f); if (f <= 0f || o <= 0f) break; val x1 = a.x + way * far * g; val y1 = if (kind == 2) a.y - far * 0.75f * g else a.y - sin(PIF * min(1f, g * 0.85f)) * r * 0.9f + g * g * r * 0.4f; fill(p, withA(if (kind == 2) main else ownCol("color2", 0xFFFFFFFF), (130 * o * (1f - k / 5f)).toInt())); c.drawCircle(x1, y1, s * 0.16f * (1f - k / 6f), p) }
            val al = (255 * o).toInt(); val ink = withA(INK, al)
            c.at(x, y, if (kind == 2) (if (way > 0f) -37f else 217f) else way * 620f * f, s) {
                when (kind) {
                    0 -> { path.moveTo(-0.45f, -0.25f); path.cubicTo(-0.2f, -0.32f, 0.2f, -0.32f, 0.45f, -0.25f); path.cubicTo(0.72f, -0.1f, 0.72f, 0.5f, 0.5f, 0.42f); path.cubicTo(0.35f, 0.36f, 0.32f, 0.12f, 0.15f, 0.12f); path.lineTo(-0.15f, 0.12f); path.cubicTo(-0.32f, 0.12f, -0.35f, 0.36f, -0.5f, 0.42f); path.cubicTo(-0.72f, 0.5f, -0.72f, -0.1f, -0.45f, -0.25f); path.close(); inked(c, p, path, withA(main, al), 0.05f, ink)
                        fill(p, withA(WHITE, al)); c.drawRect(-0.43f, -0.08f, -0.23f, -0.01f, p); c.drawRect(-0.365f, -0.145f, -0.295f, 0.055f, p); for (k in 0..3) { fill(p, withA(intArrayOf(0xFFFF4B4B.toInt(), 0xFFFFE14D.toInt(), 0xFF4CD964.toInt(), 0xFF3D9BFF.toInt())[k], al)); c.drawCircle(0.33f + 0.09f * cos(PIF / 2 * k), -0.045f + 0.09f * sin(PIF / 2 * k), 0.045f, p) } }
                    2 -> { path.moveTo(0.6f, 0f); path.lineTo(0f, -0.42f); path.lineTo(0f, -0.18f); path.cubicTo(-0.35f, -0.18f, -0.6f, 0f, -0.68f, 0.38f); path.cubicTo(-0.45f, 0.15f, -0.25f, 0.15f, 0f, 0.17f); path.lineTo(0f, 0.42f); path.close(); inked(c, p, path, withA(main, al), 0.06f, withA(WHITE, al)) }
                    else -> { path.addRoundRect(RectF(-0.27f, -0.5f, 0.27f, 0.5f), 0.08f, 0.08f, Path.Direction.CW); inked(c, p, path, withA(main, al), 0.05f, ink); fill(p, withA(0xFF9AD4FF.toInt(), al)); c.drawRect(-0.21f, -0.4f, 0.21f, 0.4f, p); stroke(p, ink, 0.02f); c.drawLine(-0.21f, -0.2f, 0.05f, 0.02f, p); c.drawLine(0.05f, 0.02f, -0.05f, 0.4f, p); c.drawLine(0.05f, 0.02f, 0.21f, -0.12f, p) }
                }
            }
            true
        },
        colors = listOf(col("color", "Prop (alpha 0 = its own)", 0x0039404E), col("color2", "Flash & dust (alpha 0 = its own)", 0x00FF2A2A)), blend = ModBlend.OVER, clip = false, anchor = "Thrown from",
    )
    fx(
        EffectType.GAG_RAIN, "Gag overload", EffectGroup.MEME, "Too much of it: eyes all over the element, frying emoji raining down, a rainbow beam with a spinning record.",
        listOf(ch("kind", "What", 0, "Eyes everywhere", "Fried emoji rain", "Rainbow beam & record"), n("count", "How many", 3, 40, 14, TrackHint.PLAIN).forKinds(0, 1), size("Size", 0.4f), speed("Times / loop", 1, 6, 1), amount(def = 0.7f), seed()),
        draw { c, p ->
            val r = gagR(); val mx = bounds.centerX(); val my = bounds.centerY(); val path = Path(); val z = r * (0.08f + 0.25f * this.p("size"))
            when (i("kind")) {
                0 -> for (k in 0 until i("count")) {
                    // sunflower order: spread evenly over it; each opens, looks about and blinks
                    val d = kotlin.math.sqrt((k + 0.5f) / i("count")) * 0.82f; val an = k * 2.39996f + seed % 7; val x = mx + cos(an) * d * bounds.width() / 2; val y = my + sin(an) * d * bounds.height() / 2; val s = z * (0.6f + 0.7f * hash(k, 1))
                    val q = fr(n * t + hash(k, 2)); val open = (sm(0f, 0.08f, q) * (1f - sm(0.9f, 0.98f, q)) * (1f - 0.95f * rx1Bump(q, 0.5f, 0.05f))).coerceAtLeast(0f); if (open < 0.03f) continue
                    c.at(x, y, (hash(k, 3) - 0.5f) * 60f, s) {
                        path.rewind(); path.moveTo(-1f, 0f); path.quadTo(0f, -1.15f * open, 1f, 0f); path.quadTo(0f, 1.15f * open, -1f, 0f); path.close(); fill(p, WHITE); c.drawPath(path, p)
                        c.save(); c.clipPath(path); val lx = 0.3f * amt * sin(TAU * (n * t + hash(k, 4))); fill(p, ownCol("color", longArrayOf(0xFF4C8DFF, 0xFF3DB46E, 0xFF9B5A2E, 0xFFE0303A)[k % 4])); c.drawCircle(lx, 0f, 0.42f, p); fill(p, 0xFF000000.toInt()); c.drawCircle(lx, 0f, 0.2f, p); fill(p, WHITE); c.drawCircle(lx - 0.12f, -0.13f, 0.08f, p); c.restore()
                        stroke(p, INK, 0.1f); c.drawPath(path, p)
                    }
                }
                1 -> {
                    val glow = 0.7f + 0.3f * cos(TAU * 3 * n * t); p.reset(); p.shader = RadialGradient(mx, my, r * 1.5f, withA(0xFFFF3B00.toInt(), (120 * amt * glow).toInt()), withA(0xFFFF3B00.toInt(), 0), Shader.TileMode.CLAMP); c.drawCircle(mx, my, r * 1.5f, p); p.shader = null
                    for (k in 0 until i("count")) {
                        val f = fr(n * t + hash(k, 1)); val x = mx + (hash(k, 2) - 0.5f) * r * 2.6f; val y = my - r * 1.4f + 2.8f * r * f; val s = z * (0.7f + 0.6f * hash(k, 3)); val o = lifeOf(f); val al = (255 * o).toInt()
                        c.at(x, y, 40f * sin(TAU * (f + hash(k, 4))), s) {
                            fill(p, withA(0xFFFF2A00.toInt(), (90 * o * amt).toInt())); c.drawCircle(0f, 0f, 1.35f, p); p.reset(); p.isAntiAlias = true; p.shader = RadialGradient(-0.3f, -0.35f, 1.4f, intArrayOf(withA(0xFFFFFFC0.toInt(), al), withA(0xFFFFC800.toInt(), al), withA(0xFFD83000.toInt(), al)), null, Shader.TileMode.CLAMP); c.drawCircle(0f, 0f, 1f, p); p.shader = null
                            stroke(p, withA(0xFF4A0E00.toInt(), al), 0.13f)
                            when (k % 3) { 0 -> { c.drawLine(-0.55f, -0.35f, -0.15f, -0.2f, p); c.drawLine(-0.55f, -0.05f, -0.15f, -0.2f, p); c.drawLine(0.55f, -0.35f, 0.15f, -0.2f, p); c.drawLine(0.55f, -0.05f, 0.15f, -0.2f, p); fill(p, withA(0xFF4A0E00.toInt(), al)); c.drawArc(-0.55f, -0.25f, 0.55f, 0.75f, 0f, 180f, true, p) }
                                1 -> { c.drawPoint(-0.35f, -0.2f, p); c.drawPoint(0.35f, -0.2f, p); c.drawCircle(0f, 0.4f, 0.22f, p) }
                                else -> { fill(p, withA(0xFFB00020.toInt(), al)); for (sd in intArrayOf(-1, 1)) { heart(path, sd * 0.4f, -0.2f, 0.28f); c.drawPath(path, p) }; stroke(p, withA(0xFF4A0E00.toInt(), al), 0.13f); c.drawArc(-0.5f, -0.3f, 0.5f, 0.6f, 25f, 130f, false, p) } }
                        }
                    }
                }
                else -> {
                    val rr = r * (0.9f + 0.5f * this.p("size")); val q = fr(n * t); val sweep = -38f + 76f * (0.5f - 0.5f * cos(TAU * q))
                    c.save(); c.rotate(sweep, mx, my); val bw = rr * 0.42f
                    for (k in 0..6) { p.reset(); val cc = fromHsv(k / 7f, 0.75f, 1f); p.shader = LinearGradient(mx, my - rr * 2f, mx, my + rr * 2f, intArrayOf(withA(cc, 0), withA(cc, (200 * amt).toInt()), withA(cc, 0)), null, Shader.TileMode.CLAMP); val x = mx - bw / 2 + bw * k / 7f; c.drawRect(x, my - rr * 2f, x + bw / 7f + 0.5f, my + rr * 2f, p) }
                    p.shader = null; c.restore()
                    // the record's rim around the element, its shine turning
                    stroke(p, 0xFF16161C.toInt(), rr * 0.26f); c.drawCircle(mx, my, rr * 1.08f, p); for (k in 0..4) { stroke(p, 0x66FFFFFF and 0x40FFFFFF, max(1f, rr * 0.006f)); c.drawCircle(mx, my, rr * (0.99f + 0.045f * k), p) }
                    for (k in 0..1) { stroke(p, 0x55FFFFFF, rr * 0.22f); p.strokeCap = Paint.Cap.BUTT; c.drawArc(mx - rr * 1.08f, my - rr * 1.08f, mx + rr * 1.08f, my + rr * 1.08f, 360f * q + 180f * k, 26f, false, p) }
                }
            }
            true
        },
        colors = listOf(col("color", "Eyes (alpha 0 = mixed)", 0x004C8DFF)), blend = ModBlend.OVER, clip = false,
    )
}
