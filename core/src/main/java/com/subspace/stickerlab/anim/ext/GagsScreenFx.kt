package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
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
 * The last meme ideas of docs/effect-ideas: pop-ups of apps and games, crashed screens, stonks
 * and meme formats (an element shown in panels), each one effect with a choice of kinds. The
 * words are the effect's text; empty = the kind's own. Parts of the text are split at "|".
 */

private const val INK = 0xFF1B1622.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()
private const val GRAY = 0xFF7A8290.toInt()

/** The words of the effect in parts, the missing ones the kind's own [def]. */
private fun Gx.words(def: String): List<String> {
    val d = def.split('|'); if (m.text.isBlank()) return d
    val own = m.text.split('|'); return List(max(d.size, own.size)) { own.getOrNull(it)?.trim() ?: d[it] }
}

/** Text at most [w] wide with its left edge at [x]; returns its width. */
private fun Gx.left(c: Canvas, p: Paint, s: String, x: Float, y: Float, w: Float, size: Float, color: Int): Float {
    val ts = dcFit(p, s, w, size); val tw = min(w, dcTextW(p, s, ts)); text(c, p, s, x + tw / 2, y, ts, color); return tw
}
private fun Gx.mid(c: Canvas, p: Paint, s: String, x: Float, y: Float, w: Float, size: Float, color: Int, edge: Int = 0) { if (s.isNotEmpty()) text(c, p, s, x, y, dcFit(p, s, w, size), color, edge) }

/** In with a bounce, stays, out again. */
private fun Gx.shown(q: Float, a: Float = 0.12f, b: Float = 0.86f) = (if (q < a) easeOutBack(q / a) else 1f) * (1f - sm(b, min(1f, b + 0.1f), q))

private fun Gx.check(c: Canvas, p: Paint, x: Float, y: Float, s: Float, color: Int, k: Float = 1f) {
    stroke(p, color, s * 0.3f); val a = min(1f, k * 2.5f); val b = max(0f, (k - 0.4f) / 0.6f)
    if (a > 0f) c.drawLine(x - s * 0.5f, y, x - s * 0.5f + s * 0.35f * a, y + s * 0.38f * a, p)
    if (b > 0f) c.drawLine(x - s * 0.15f, y + s * 0.38f, x - s * 0.15f + s * 0.7f * b, y + s * 0.38f - s * 0.8f * b, p)
}

internal val POPUPS = arrayOf(
    "Achievement", "Loading tip", "Pinned comment", "Cookie banner", "Group chat ping", "Follow & bell", "Unread count", "Ratio",
    "Battery panic", "Terms scroll", "Robot check", "Paperclip helper", "Autocorrect", "Seen at 3 AM", "Boss intro", "Victory", "Reply",
)
internal val CRASHES = arrayOf("404", "Blue screen", "Error windows", "Offline runner", "Loading forever", "Dial-up")
internal val FORMATS = arrayOf(
    "Nope / yep panels", "Growing brain", "Plan boards", "Two buttons", "Look back", "Change my mind", "Always has been", "Is this a…?", "This is fine", "Swole vs. small", "Tier list", "Loud dinner",
)

internal fun GenReg.gagsScreenFx() {
    fx(
        EffectType.UI_POPUP, "App pop-up", EffectGroup.MEME, "A message from an app or game: an achievement, a cookie banner, unread messages, a robot check, a boss intro and more.",
        listOf(ch("kind", "Pop-up", 0, *POPUPS), size("Size", 0.5f), speed("Times / loop", 1, 4, 1), f("y", "Height", 0f, 1f, 0.12f, TrackHint.HEIGHT).down(), b("dark", "Dark mode", false)),
        draw { c, p ->
            val fr0 = frame; val w = fr0.width() * (0.45f + 0.5f * this.p("size")); val s = w * 0.2f; val q = fr(n * t); val kind = i("kind")
            val dark = this.p("dark") > 0.5f; val card = if (dark) 0xFF20232B.toInt() else WHITE; val ink = if (dark) 0xFFF1F3F7.toInt() else INK; val acc = ownCol("color", longArrayOf(0xFF3BB54A, 0xFFE8A93A, 0xFF2E7DFF, 0xFFC98A4B, 0xFF34C759, 0xFFE62117, 0xFFFF3B30, 0xFF2E7DFF, 0xFFFF3B30, 0xFF2E7DFF, 0xFF2BA24C, 0xFF9AA3B5, 0xFFFF3B30, 0xFF2E7DFF, 0xFFC8102E, 0xFFFFC83D, 0xFF2E7DFF)[kind])
            val a = if (m.anchor.mode == com.subspace.stickerlab.data.AnchorMode.DEFAULT) android.graphics.PointF(fr0.centerX(), fr0.top + s * 0.6f + (fr0.height() - s * 1.2f) * this.p("y")) else anchorAt(0.5f, 0.5f)
            val path = Path(); val x0 = -w / 2; val lw = max(1f, s * 0.03f)
            /** A rounded card around 0, 0 with a soft shadow. */
            fun card(cw: Float, ch0: Float, color: Int, rr: Float = s * 0.18f) { fill(p, 0x33000000); c.drawRoundRect(-cw / 2, -ch0 / 2 + s * 0.06f, cw / 2, ch0 / 2 + s * 0.08f, rr, rr, p); fill(p, color); c.drawRoundRect(-cw / 2, -ch0 / 2, cw / 2, ch0 / 2, rr, rr, p) }
            fun button(x: Float, y: Float, bw: Float, bh: Float, color: Int, word: String, tc: Int, press: Float = 0f) { c.at(x, y, 0f, 1f - 0.1f * press) { fill(p, mix(color, 0xFF000000.toInt(), 0.25f * press)); c.drawRoundRect(-bw / 2, -bh / 2, bw / 2, bh / 2, bh * 0.3f, bh * 0.3f, p); mid(c, p, word, 0f, 0f, bw * 0.86f, bh * 0.52f, tc) } }
            fun face(x: Float, y: Float, r0: Float, color: Int) { fill(p, color); c.drawCircle(x, y, r0, p); fill(p, WHITE); c.drawCircle(x, y - r0 * 0.2f, r0 * 0.34f, p); c.save(); path.rewind(); path.addCircle(x, y, r0, Path.Direction.CW); c.clipPath(path); c.drawCircle(x, y + r0 * 0.85f, r0 * 0.62f, p); c.restore() }
            fun pointer(x: Float, y: Float, z: Float) { path.rewind(); path.moveTo(x, y); path.lineTo(x, y + z); path.lineTo(x + z * 0.26f, y + z * 0.76f); path.lineTo(x + z * 0.44f, y + z * 1.14f); path.lineTo(x + z * 0.6f, y + z * 1.06f); path.lineTo(x + z * 0.43f, y + z * 0.7f); path.lineTo(x + z * 0.75f, y + z * 0.7f); path.close(); inked(c, p, path, WHITE, max(1f, z * 0.07f)) }
            val k = shown(q)
            when (kind) {
                0 -> {
                    // the round badge first, then the bar unrolls from it
                    val txt = words("Achievement unlocked|Did the thing"); val open = sm(0.1f, 0.24f, q) * (1f - sm(0.8f, 0.9f, q)); val pop = shown(q, 0.1f, 0.88f); val h0 = s * 0.95f
                    if (pop > 0.01f) c.at(a.x, a.y, 0f, pop) {
                        val hw = lerp(h0 / 2, w / 2, open); fill(p, 0xEE24272E.toInt()); c.drawRoundRect(-hw, -h0 / 2, hw, h0 / 2, h0 / 2, h0 / 2, p); val bx = -hw + h0 / 2; fill(p, acc); c.drawCircle(bx, 0f, h0 * 0.42f, p)
                        fill(p, 0xFFFFE27A.toInt()); star(path, bx, 0f, h0 * 0.27f, turn = 0.35f * sin(TAU * 2 * q)); c.drawPath(path, p)
                        c.save(); c.clipRect(bx, -h0 / 2, hw - h0 * 0.2f, h0 / 2); left(c, p, txt[0], x0 + h0 * 1.15f, -h0 * 0.19f, w - h0 * 1.6f, h0 * 0.3f, WHITE); left(c, p, txt.getOrElse(1) { "" }, x0 + h0 * 1.15f, h0 * 0.18f, w - h0 * 1.6f, h0 * 0.26f, 0xFFB9C2CC.toInt()); c.restore()
                    }
                }
                1 -> c.at(a.x, a.y) {
                    val txt = words("TIP: Have you tried pressing the other button?"); val o = sm(0f, 0.1f, q) * (1f - sm(0.92f, 1f, q)); fill(p, withA(0xFF0E1016.toInt(), 215)); c.drawRect(x0, -s * 0.4f, -x0, s * 0.4f, p); fill(p, acc); c.drawRect(x0, -s * 0.4f, -x0, -s * 0.37f, p); c.drawRect(x0, s * 0.37f, x0 + w * sm(0f, 0.95f, q), s * 0.4f, p)
                    for (j in 0 until 8) { val an = TAU * j / 8f; val lit = fr(j / 8f - 2 * n * t); fill(p, withA(acc, (60 + 195 * lit).toInt())); c.drawCircle(x0 + s * 0.45f + cos(an) * s * 0.17f, sin(an) * s * 0.17f, s * 0.045f, p) }
                    left(c, p, txt[0], x0 + s * 0.85f, 0f, w - s * 1.1f, s * 0.26f, withA(WHITE, (255 * o).toInt()))
                }
                2 -> if (k > 0.01f) c.at(a.x, a.y, 0f, k) {
                    val txt = words("Pinned by the creator|real ones know|4.2K"); val h0 = s * 1.15f; card(w, h0, card); face(x0 + s * 0.45f, 0f, s * 0.27f, acc); val tx = x0 + s * 0.9f
                    stroke(p, GRAY, s * 0.035f); c.drawLine(tx + s * 0.05f, -s * 0.3f, tx + s * 0.05f, -s * 0.22f, p); fill(p, GRAY); c.drawCircle(tx + s * 0.05f, -s * 0.36f, s * 0.055f, p)
                    left(c, p, txt[0], tx + s * 0.16f, -s * 0.32f, w - s * 1.5f, s * 0.19f, GRAY); left(c, p, txt.getOrElse(1) { "" }, tx, 0f, w - s * 1.3f, s * 0.27f, ink)
                    val lk = sm(0.4f, 0.44f, q); heart(path, tx + s * 0.09f, s * 0.35f, s * (0.09f + 0.05f * rx1Bump(q, 0.45f, 0.06f))); fill(p, if (lk > 0.5f) 0xFFFF2D55.toInt() else GRAY); c.drawPath(path, p); left(c, p, txt.getOrElse(2) { "" }, tx + s * 0.27f, s * 0.35f, s * 1.5f, s * 0.19f, GRAY)
                }
                3 -> if (k > 0.01f) c.at(a.x, a.y + (1f - k) * s * (if (a.y > fr0.centerY()) 2f else -2f)) {
                    // the cookie gets bitten when it is accepted
                    val txt = words("We value your cookies|Accept all|Never"); val h0 = s * 1.3f; card(w, h0, card); val press = rx1Bump(q, 0.56f, 0.05f); val cx0 = x0 + s * 0.6f
                    val ck = Path().apply { addCircle(cx0, 0f, s * 0.38f, Path.Direction.CW) }; if (q > 0.58f) { ck.op(Path().apply { addCircle(cx0 + s * 0.33f, -s * 0.22f, s * 0.17f, Path.Direction.CW); addCircle(cx0 + s * 0.4f, s * 0.02f, s * 0.13f, Path.Direction.CW) }, Path.Op.DIFFERENCE) }
                    inked(c, p, ck, acc, lw * 1.5f, mix(acc, 0xFF000000.toInt(), 0.5f)); fill(p, 0xFF4A2C17.toInt()); for (j in 0..5) c.drawCircle(cx0 + cos(j * 2.4f) * s * 0.07f * (j % 3 + 1) - s * 0.06f, sin(j * 2.4f) * s * 0.07f * (j % 3 + 1), s * 0.05f, p)
                    left(c, p, txt[0], x0 + s * 1.2f, -s * 0.3f, w - s * 1.5f, s * 0.29f, ink); val bw = (w - s * 1.6f) / 2
                    button(x0 + s * 1.2f + bw / 2, s * 0.27f, bw, s * 0.44f, 0xFF2BA24C.toInt(), txt.getOrElse(1) { "" }, WHITE, press); button(x0 + s * 1.35f + bw * 1.5f, s * 0.27f, bw, s * 0.44f, if (dark) 0xFF3A3F4B.toInt() else 0xFFE4E7EC.toInt(), txt.getOrElse(2) { "" }, ink)
                    val mv = sm(0.3f, 0.52f, q); pointer(lerp(w * 0.35f, x0 + s * 1.2f + bw * 0.6f, mv), lerp(s * 1.1f, s * 0.27f, mv), s * 0.32f)
                }
                4 -> {
                    // messages stack up faster than anyone can read
                    val txt = words("you up?|HELLO???|@everyone|look at this|lol|answer me"); val rows = 5; val shiftAll = q * 6f; val h0 = s * 0.62f; val gone = 1f - sm(0.9f, 1f, q)
                    for (j in 0 until 6) { val since = shiftAll - j; if (since < 0f) continue; val slot = max(0f, min(5f, shiftAll) - 1f - j) + sm(0f, 0.3f, since) - 1f + 0f; val down = sm(0f, 0.25f, since); val y = a.y + (min(5f, shiftAll - j - 1f).coerceAtLeast(0f)).let { floorEase(it) } * h0 * 1.1f; if (slot > rows) continue
                        c.at(a.x + s * 0.06f * sin(TAU * 12 * q) * (1f - sm(0.2f, 0.6f, since)), y, 0f, easeOutBack(down) * gone) { card(w, h0, card, h0 * 0.35f); face(x0 + h0 * 0.55f, 0f, h0 * 0.33f, fromHsv(fr(j * 0.37f + 0.3f), 0.6f, 0.85f)); left(c, p, txt[j % txt.size], x0 + h0 * 1.15f, 0f, w - h0 * 1.6f, h0 * 0.42f, ink); fill(p, acc); c.drawCircle(-x0 - h0 * 0.35f, 0f, h0 * 0.12f, p) } }
                }
                5 -> if (k > 0.01f) c.at(a.x, a.y, 0f, k) {
                    val txt = words("Follow|Following"); val on = q > 0.42f; val press = rx1Bump(q, 0.42f, 0.05f); val h0 = s * 0.8f; button(-h0 * 0.35f, 0f, w * 0.62f, h0, if (on) (if (dark) 0xFF3A3F4B.toInt() else 0xFFDADDE3.toInt()) else acc, if (on) txt.getOrElse(1) { txt[0] } else txt[0], if (on) ink else WHITE, press)
                    // the bell rings after it
                    val ring = if (on) sin(TAU * 10 * (q - 0.42f)) * 28f * (1f - sm(0.5f, 0.8f, q)) else 0f; val bx = w * 0.31f + h0 * 0.35f; fill(p, card); c.drawCircle(bx, 0f, h0 * 0.5f, p)
                    c.at(bx, -h0 * 0.2f, ring, h0 * 0.32f) { path.rewind(); path.moveTo(-0.75f, 1.05f); path.cubicTo(-0.4f, 0.7f, -0.62f, -0.35f, 0f, -0.35f); path.cubicTo(0.62f, -0.35f, 0.4f, 0.7f, 0.75f, 1.05f); path.close(); fill(p, if (on) 0xFFFFB020.toInt() else GRAY); c.drawPath(path, p); c.drawCircle(0f, 1.2f, 0.2f, p) }
                    if (on) { val b = easeOutBack(cl((q - 0.55f) / 0.08f)); fill(p, 0xFFFF3B30.toInt()); c.drawCircle(bx + h0 * 0.3f, -h0 * 0.3f, h0 * 0.2f * b, p); if (b > 0.5f) text(c, p, "1", bx + h0 * 0.3f, -h0 * 0.3f, h0 * 0.27f, WHITE) }
                }
                6 -> {
                    // the red badge on the element's corner, growing with its number
                    val e = if (m.anchor.mode == com.subspace.stickerlab.data.AnchorMode.DEFAULT) android.graphics.PointF(bounds.right, bounds.top) else a; val v = q * 1.06f; val steps = intArrayOf(1, 2, 5, 12, 37, 99, 240, 999, 4096, 9999); val j = min(9, (v * 10).toInt()); val since = v * 10 - j; val z = s * (0.5f + 0.045f * j) * (1f + 0.3f * (1f - sm(0f, 0.5f, since))) * max(0.02f, sm(0f, 0.04f, q) * (1f - sm(0.95f, 1f, q)))
                    val word = if (m.text.isNotBlank()) m.text else if (j == 9) "9999+" else steps[j].toString(); val hw = max(z, z * (0.35f + 0.28f * word.length)); val sh = if (j >= 7) s * 0.05f * sin(TAU * 24 * q) else 0f
                    c.at(e.x + sh, e.y) { fill(p, WHITE); c.drawRoundRect(-hw - z * 0.12f, -z * 1.12f, hw + z * 0.12f, z * 1.12f, z * 1.12f, z * 1.12f, p); fill(p, acc); c.drawRoundRect(-hw, -z, hw, z, z, z, p); text(c, p, word, 0f, 0f, dcFit(p, word, hw * 1.6f, z * 1.15f), WHITE) }
                }
                7 -> c.at(a.x, a.y + s * 0.5f) {
                    // the reply passes the post
                    val txt = words("ratio|post|reply"); val g = sm(0.1f, 0.75f, q); val lose = (120 + 900 * g).toInt(); val win = (3 + 9800 * g * g).toInt(); val o = sm(0f, 0.08f, q) * (1f - sm(0.92f, 1f, q)); card(w * o.coerceAtLeast(0.01f), s * 1.9f * o, card)
                    if (o > 0.6f) for (r0 in 0..1) { val y = -s * 0.5f + r0 * s * 0.62f; val num = if (r0 == 0) lose else win; val hot = r0 == 1 && win > lose; val z = if (hot) 1f + 0.1f * pulse(4 * n) else 1f; face(x0 + s * 0.4f, y, s * 0.2f, if (r0 == 0) GRAY else acc); left(c, p, txt.getOrElse(1 + r0) { "" }, x0 + s * 0.75f, y, w * 0.38f, s * 0.26f, ink); heart(path, w * 0.17f, y, s * 0.13f * z); fill(p, if (hot) 0xFFFF2D55.toInt() else GRAY); c.drawPath(path, p); left(c, p, if (num > 999) "%.1fK".format(java.util.Locale.US, num / 1000f) else "$num", w * 0.23f, y, w * 0.25f, s * 0.27f * z, ink) }
                    if (win > lose && o > 0.6f) { val z = easeOutBack(cl((q - 0.45f) / 0.1f)); if (z > 0f) c.at(0f, s * 0.68f, -5f, z) { mid(c, p, txt[0].uppercase(), 0f, 0f, w * 0.8f, s * 0.52f, 0xFFFF2D55.toInt(), WHITE) } }
                }
                8 -> {
                    // 5, 4, 3… and the lights go out
                    val lv = (5 - (q * 7f).toInt()).coerceAtLeast(0); val off = sm(0.78f, 0.82f, q) * (1f - sm(0.94f, 1f, q)); val txt = words("Battery low|remaining"); val red = pulse(5 * n)
                    stroke(p, withA(acc, (170 * red).toInt()), s * 0.18f); c.drawRect(fr0.left, fr0.top, fr0.right, fr0.bottom, p)
                    c.at(a.x + s * 0.05f * sin(TAU * 18 * q), a.y + s * 0.3f) { card(w * 0.8f, s * 1.2f, card); val bx = -w * 0.27f; stroke(p, ink, s * 0.05f); c.drawRoundRect(bx - s * 0.33f, -s * 0.18f, bx + s * 0.33f, s * 0.18f, s * 0.06f, s * 0.06f, p); fill(p, ink); c.drawRect(bx + s * 0.35f, -s * 0.07f, bx + s * 0.41f, s * 0.07f, p); fill(p, acc); c.drawRect(bx - s * 0.28f, -s * 0.13f, bx - s * 0.28f + s * 0.11f * lv, s * 0.13f, p); left(c, p, txt[0], bx + s * 0.6f, -s * 0.24f, w * 0.42f, s * 0.29f, ink); left(c, p, "$lv% " + txt.getOrElse(1) { "" }, bx + s * 0.6f, s * 0.2f, w * 0.42f, s * 0.27f, acc) }
                    if (off > 0f) { fill(p, withA(0xFF000000.toInt(), (245 * off).toInt())); c.drawRect(fr0, p) }
                }
                9 -> c.at(a.x, fr0.centerY()) {
                    val txt = words("Terms & conditions|I agree"); val h0 = min(fr0.height() * 0.86f, w * 1.15f); val o = shown(q, 0.08f, 0.9f); if (o < 0.01f) return@at; c.scale(o, o); card(w * 0.86f, h0, card); val iw = w * 0.74f; mid(c, p, txt[0], 0f, -h0 / 2 + s * 0.36f, iw, s * 0.32f, ink)
                    // years of small print fly by
                    c.save(); c.clipRect(-iw / 2, -h0 / 2 + s * 0.62f, iw / 2, h0 / 2 - s * 0.95f); val sc = sm(0.08f, 0.66f, q) * 40f; val lh = s * 0.17f; for (j in 0..((h0 / lh).toInt() + 1)) { val row = j + sc.toInt(); val y = -h0 / 2 + s * 0.75f + (j - fr(sc)) * lh; if (row % 7 == 6) continue; fill(p, withA(ink, 90)); val l = iw * (if (row % 7 == 5) 0.55f else 0.82f + 0.18f * hash(row, 1)); c.drawRoundRect(-iw / 2, y, -iw / 2 + l * 0.93f, y + lh * 0.45f, lh * 0.2f, lh * 0.2f, p) }; c.restore()
                    fill(p, GRAY); val th = (h0 - s * 1.7f); c.drawRoundRect(iw / 2 + s * 0.05f, -h0 / 2 + s * 0.62f + th * 0.86f * sc / 40f, iw / 2 + s * 0.11f, -h0 / 2 + s * 0.62f + th * (0.86f * sc / 40f + 0.14f), s * 0.03f, s * 0.03f, p); button(0f, h0 / 2 - s * 0.45f, iw * 0.7f, s * 0.55f, if (q > 0.66f) acc else 0xFFB9C2CC.toInt(), txt.getOrElse(1) { "" }, WHITE, rx1Bump(q, 0.76f, 0.05f))
                }
                10 -> if (k > 0.01f) c.at(a.x, a.y, 0f, k) {
                    // spins, thinks… not a robot. or?
                    val txt = words("I'm not a robot|Are you sure?"); val h0 = s * 1.1f; card(w, h0, card, s * 0.06f); val bx = x0 + s * 0.6f; val z = s * 0.24f; stroke(p, GRAY, s * 0.04f)
                    if (q < 0.3f || q > 0.72f) c.drawRoundRect(bx - z, -z, bx + z, z, s * 0.05f, s * 0.05f, p) else if (q < 0.52f) { stroke(p, 0xFF2E7DFF.toInt(), s * 0.06f); c.drawArc(bx - z, -z, bx + z, z, 360f * 4 * q, 250f, false, p) } else check(c, p, bx, 0f, s * 0.42f, acc, sm(0.52f, 0.6f, q))
                    if (q > 0.72f) { stroke(p, 0xFFE0303A.toInt(), s * 0.07f); c.drawLine(bx - z * 0.6f, -z * 0.6f, bx + z * 0.6f, z * 0.6f, p); c.drawLine(bx + z * 0.6f, -z * 0.6f, bx - z * 0.6f, z * 0.6f, p) }
                    left(c, p, if (q > 0.72f) txt.getOrElse(1) { "" } else txt[0], x0 + s * 1.1f, 0f, w - s * 2f, s * 0.32f, if (q > 0.72f) 0xFFE0303A.toInt() else ink); stroke(p, 0xFF2E7DFF.toInt(), s * 0.07f); for (j in 0..1) c.drawArc(-x0 - s * 0.75f, -s * 0.24f, -x0 - s * 0.27f, s * 0.24f, 20f + 180f * j, 130f, false, p)
                    if (q in 0.15f..0.5f) { val mv = sm(0.15f, 0.27f, q); pointer(lerp(w * 0.3f, bx, mv), lerp(s, 0f, mv), s * 0.32f) }
                }
                11 -> {
                    // a helper made of bent wire, with eyebrows
                    val txt = words("It looks like you're making a sticker. Need help?"); val z = s * 1.1f; val cx0 = a.x + w * 0.3f; val cy0 = a.y + s * 1.6f; val up = shown(q, 0.12f, 0.88f)
                    if (up > 0.01f) c.at(cx0, cy0, 5f * sin(TAU * 2 * n * t), z * up) {
                        path.rewind(); path.moveTo(0.28f, -0.35f); path.lineTo(0.28f, 0.55f); path.cubicTo(0.28f, 0.95f, -0.32f, 0.95f, -0.32f, 0.55f); path.lineTo(-0.32f, -0.6f); path.cubicTo(-0.32f, -0.95f, 0.14f, -0.95f, 0.14f, -0.6f); path.lineTo(0.14f, 0.45f); path.cubicTo(0.14f, 0.65f, -0.14f, 0.65f, -0.14f, 0.45f); path.lineTo(-0.14f, -0.3f)
                        stroke(p, 0xFF59616E.toInt(), 0.17f); c.drawPath(path, p); stroke(p, acc, 0.1f); c.drawPath(path, p); val bl = 1f - 0.9f * rx1Bump(q, 0.5f, 0.03f); val lk = 0.05f * sin(TAU * n * t)
                        for (sd in intArrayOf(-1, 1)) { fill(p, WHITE); c.drawOval(sd * 0.2f - 0.15f, -0.3f - 0.15f * bl, sd * 0.2f + 0.15f, -0.3f + 0.15f * bl, p); stroke(p, INK, 0.03f); c.drawOval(sd * 0.2f - 0.15f, -0.3f - 0.15f * bl, sd * 0.2f + 0.15f, -0.3f + 0.15f * bl, p); fill(p, INK); c.drawCircle(sd * 0.2f + lk, -0.3f, 0.06f * bl, p); stroke(p, INK, 0.06f); val br = 0.07f * rx1Bump(fr(2 * q), 0.4f, 0.2f); c.drawLine(sd * 0.2f - 0.13f, -0.56f - br + sd * 0.03f, sd * 0.2f + 0.13f, -0.56f - br - sd * 0.03f, p) }
                    }
                    val b = shown(fr(q), 0.24f, 0.84f) * sm(0.12f, 0.2f, q); if (b > 0.01f) c.at(cx0 - s * 0.4f, cy0 - s * 0.9f, 0f, b) { val bw = w * 0.8f; val lines = wrapWords(txt[0], 24).take(3); val bh = s * (0.35f + 0.3f * lines.size); val l = -bw * 0.8f; val body = Path().apply { addRoundRect(RectF(l, -bh, l + bw, 0f), s * 0.12f, s * 0.12f, Path.Direction.CW) }; body.op(Path().apply { moveTo(s * 0.05f, -s * 0.05f); lineTo(s * 0.45f, s * 0.28f); lineTo(-s * 0.3f, -s * 0.05f); close() }, Path.Op.UNION); inked(c, p, body, 0xFFFFFBD0.toInt(), lw * 1.3f); for ((j, l0) in lines.withIndex()) mid(c, p, l0, l + bw / 2, -bh + s * (0.32f + 0.3f * j), bw * 0.9f, s * 0.25f, INK) }
                }
                12 -> c.at(a.x, a.y) {
                    // typed, "corrected", regretted
                    val txt = words("on my way|on my whale"); val a0 = txt[0]; val b0 = txt.getOrElse(1) { "" }; val typed = (cl(q / 0.4f) * (a0.length + 0.99f)).toInt().coerceAtMost(a0.length); val done = q > 0.55f; val o = sm(0f, 0.07f, q) * (1f - sm(0.93f, 1f, q)); if (o < 0.02f) return@at; c.scale(o, o); card(w, s * 0.8f, card, s * 0.4f); val sh = if (done) s * 0.06f * sin(TAU * 20 * q) * (1f - sm(0.55f, 0.75f, q)) else 0f
                    val word = if (done) b0 else a0.take(typed); val tw = if (word.isEmpty()) 0f else left(c, p, word, x0 + s * 0.35f + sh, 0f, w - s * 0.7f, s * 0.34f, if (done) acc else ink); if (!done && (q * 16).toInt() % 2 == 0) { stroke(p, 0xFF2E7DFF.toInt(), s * 0.04f); c.drawLine(x0 + s * 0.42f + tw, -s * 0.2f, x0 + s * 0.42f + tw, s * 0.2f, p) }
                    val pop = shown(q, 0.46f, 0.55f) * sm(0.38f, 0.46f, q); if (pop > 0.01f) c.at(x0 + w * 0.32f, -s * 0.75f, 0f, pop) { val bw = w * 0.55f; fill(p, 0xFF2E7DFF.toInt()); c.drawRoundRect(-bw / 2, -s * 0.25f, bw / 2, s * 0.25f, s * 0.12f, s * 0.12f, p); mid(c, p, "$b0  ×", 0f, 0f, bw * 0.9f, s * 0.28f, WHITE) }
                }
                13 -> c.at(a.x, a.y + s * 0.3f) {
                    // sent. seen. dots… and nothing
                    val txt = words("hey, you awake?|Seen 3:07 AM"); val o = 1f - sm(0.94f, 1f, q); if (o < 0.02f) return@at; c.scale(o, o); val b = easeOutBack(cl(q / 0.1f)); val bw = w * 0.72f
                    if (b > 0.01f) c.at(w * 0.14f, -s * 0.3f, 0f, b) { fill(p, acc); c.drawRoundRect(-bw / 2, -s * 0.36f, bw / 2, s * 0.36f, s * 0.34f, s * 0.34f, p); mid(c, p, txt[0], 0f, 0f, bw * 0.86f, s * 0.32f, WHITE) }
                    val seen = sm(0.25f, 0.3f, q); if (seen > 0f) { val sw = dcTextW(p, txt.getOrElse(1) { "" }, s * 0.22f); text(c, p, txt.getOrElse(1) { "" }, w / 2 - sw / 2, s * 0.27f, s * 0.22f, withA(if (dark) 0xFFB9C2CC.toInt() else 0xFF4A5160.toInt(), (255 * seen).toInt()), withA(card, (200 * seen).toInt())) }
                    val dots = sm(0.45f, 0.48f, q) * (1f - sm(0.7f, 0.73f, q)); if (dots > 0f) c.at(x0 + s * 0.55f, s * 0.6f, 0f, dots) { fill(p, if (dark) 0xFF3A3F4B.toInt() else 0xFFE4E7EC.toInt()); c.drawRoundRect(-s * 0.5f, -s * 0.26f, s * 0.5f, s * 0.26f, s * 0.26f, s * 0.26f, p); for (j in -1..1) { fill(p, GRAY); c.drawCircle(j * s * 0.22f, -s * 0.07f * max(0f, sin(TAU * (8 * q - j * 0.15f))), s * 0.07f, p) } }
                }
                14 -> {
                    // black bars, the name, the bar filling
                    val txt = words("THE FINAL BOSS|Keeper of the last snack"); val o = sm(0f, 0.12f, q) * (1f - sm(0.88f, 1f, q)); val bh = fr0.height() * 0.1f * o; fill(p, 0xFF000000.toInt()); c.drawRect(fr0.left, fr0.top, fr0.right, fr0.top + bh, p); c.drawRect(fr0.left, fr0.bottom - bh, fr0.right, fr0.bottom, p); val y = fr0.bottom - fr0.height() * 0.1f - s * 0.75f; val sl = (1f - sm(0.08f, 0.22f, q)) * w; val hw = w * 0.5f
                    c.save(); c.translate(fr0.centerX() - sl, y); mid(c, p, txt[0], 0f, -s * 0.25f, w, s * 0.5f, withA(WHITE, (255 * o).toInt()), withA(0xFF000000.toInt(), (220 * o).toInt())); mid(c, p, txt.getOrElse(1) { "" }, 0f, s * 0.13f, w * 0.8f, s * 0.22f, withA(0xFFE9DCC0.toInt(), (255 * o).toInt()), withA(0xFF000000.toInt(), (200 * o).toInt())); c.restore()
                    fill(p, withA(0xFF14100F.toInt(), (225 * o).toInt())); c.drawRect(fr0.centerX() - hw, y + s * 0.36f, fr0.centerX() + hw, y + s * 0.55f, p); fill(p, withA(acc, (255 * o).toInt())); c.drawRect(fr0.centerX() - hw + lw, y + s * 0.38f, fr0.centerX() - hw + lw + (2 * hw - 2 * lw) * sm(0.2f, 0.5f, q), y + s * 0.53f, p); stroke(p, withA(0xFFD9B36A.toInt(), (255 * o).toInt()), lw); c.drawRect(fr0.centerX() - hw, y + s * 0.36f, fr0.centerX() + hw, y + s * 0.55f, p)
                }
                16 -> if (k > 0.01f) c.at(a.x, a.y, 0f, k) {
                    // the quoted words, the arrow that hooks down from them, the answer
                    val txt = words("nobody asked|well, actually…"); val d = sm(0.15f, 0.35f, q); fill(p, withA(card, 225)); c.drawRoundRect(x0, -s * 0.75f, -x0 - s * 0.6f, -s * 0.15f, s * 0.16f, s * 0.16f, p); fill(p, acc); c.drawRect(x0 + s * 0.12f, -s * 0.65f, x0 + s * 0.19f, -s * 0.25f, p); left(c, p, txt[0], x0 + s * 0.35f, -s * 0.45f, w - s * 1.2f, s * 0.28f, GRAY)
                    path.rewind(); path.moveTo(x0 + s * 0.35f, -s * 0.05f); path.quadTo(x0 + s * 0.35f, s * 0.42f, x0 + s * (0.35f + 0.45f * d), s * 0.42f); stroke(p, acc, s * 0.09f); if (d > 0f) c.drawPath(path, p); if (d > 0.9f) { path.rewind(); path.moveTo(x0 + s * 1.1f, s * 0.42f); path.lineTo(x0 + s * 0.8f, s * 0.24f); path.lineTo(x0 + s * 0.8f, s * 0.6f); path.close(); fill(p, acc); c.drawPath(path, p) }
                    val b = easeOutBack(cl((q - 0.35f) / 0.12f)); if (b > 0.01f) c.at(s * 0.65f, s * 0.42f, 0f, b) { val bw = w - s * 1.4f; fill(p, acc); c.drawRoundRect(-bw / 2, -s * 0.36f, bw / 2, s * 0.36f, s * 0.34f, s * 0.34f, p); mid(c, p, txt.getOrElse(1) { "" }, 0f, 0f, bw * 0.86f, s * 0.32f, WHITE) }
                }
                else -> {
                    val txt = words("VICTORY!"); val b = shown(q, 0.16f, 0.88f); val y = a.y + s * 0.3f
                    c.save(); c.translate(a.x, y); for (j in 0 until 14) { val an = TAU * (j / 14f + n * t / 14f); path.rewind(); path.moveTo(0f, 0f); path.lineTo(cos(an - 0.1f) * w * 0.75f, sin(an - 0.1f) * w * 0.75f); path.lineTo(cos(an + 0.1f) * w * 0.75f, sin(an + 0.1f) * w * 0.75f); path.close(); fill(p, withA(acc, (60 * b).toInt().coerceIn(0, 255))); c.drawPath(path, p) }; c.restore()
                    if (b > 0.01f) c.at(a.x, y, 0f, b) { val h0 = s * 0.85f; val deep = mix(ownCol("color2", 0xFFC8102E), 0xFF000000.toInt(), 0.3f); for (sd in intArrayOf(-1, 1)) { path.rewind(); path.moveTo(sd * w * 0.38f, -h0 * 0.25f); path.lineTo(sd * w * 0.56f, -h0 * 0.25f); path.lineTo(sd * w * 0.5f, h0 * 0.25f); path.lineTo(sd * w * 0.56f, h0 * 0.75f); path.lineTo(sd * w * 0.38f, h0 * 0.75f); path.close(); inked(c, p, path, deep, lw * 1.5f) }
                        path.rewind(); path.addRect(-w * 0.44f, -h0 / 2, w * 0.44f, h0 / 2, Path.Direction.CW); inked(c, p, path, ownCol("color2", 0xFFC8102E), lw * 1.5f); fill(p, acc); c.drawRect(-w * 0.44f, -h0 * 0.42f, w * 0.44f, -h0 * 0.36f, p); c.drawRect(-w * 0.44f, h0 * 0.36f, w * 0.44f, h0 * 0.42f, p); mid(c, p, txt[0], 0f, 0f, w * 0.8f, h0 * 0.6f, acc, 0xFF5A0010.toInt()); for (j in -1..1) { star(path, j * w * 0.17f, -h0 * (0.85f - 0.12f * abs(j)), h0 * (0.3f - 0.07f * abs(j)) * easeOutBack(cl((q - 0.16f - 0.05f * (j + 1)) / 0.12f))); inked(c, p, path, acc, lw) } }
                    for (j in 0 until 22) { val f = fr(n * t + hash(j, 1)); fill(p, withA(fromHsv(hash(j, 2), 0.7f, 1f), (255 * b.coerceIn(0f, 1f)).toInt())); c.at(a.x + (hash(j, 3) - 0.5f) * w * 1.2f, y - s * 1.2f + f * s * 3.4f, 360f * f + 360f * hash(j, 4), s * 0.07f, s * 0.045f * cos(TAU * (2 * f + hash(j, 5)))) { c.drawRect(-1f, -1f, 1f, 1f, p) } }
                }
            }
            true
        },
        colors = listOf(col("color", "Accent (alpha 0 = its own)", 0x003BB54A), col("color2", "Banner (alpha 0 = its own)", 0x00C8102E)), text = "", blend = ModBlend.OVER, clip = false, anchor = "Where",
    )
    fx(
        EffectType.CRASH_SCREEN, "Crashed screen", EffectGroup.MEME, "The element's screen gives up: not found, a blue screen, error windows, offline, loading forever, a dial-up picture.",
        listOf(ch("kind", "Screen", 0, *CRASHES), size("Size", 1f), speed("Times / loop", 1, 4, 1), amount("Covers", 1f), b("whole", "Fills the frame", false), seed()),
        draw { c, p ->
            val whole = this.p("whole") > 0.5f; val b0 = if (whole) frame else bounds; val z = 0.35f + 0.65f * this.p("size"); val kind = i("kind"); val q = fr(n * t)
            val b = RectF(b0.centerX() - b0.width() / 2 * z, b0.centerY() - b0.height() / 2 * z, b0.centerX() + b0.width() / 2 * z, b0.centerY() + b0.height() / 2 * z); val w = b.width(); val h0 = b.height(); val s = min(w, h0) / 10f; val o = (255 * amt).toInt(); val mx = b.centerX(); val path = Path()
            c.save(); if (kind != 2) c.clipRect(b)
            val back = ownCol("color", longArrayOf(0xFFF4F5F8, 0xFF0A4FD0, 0xFFECE9D8, 0xFFF7F7F7, 0xFF101218, 0xFF8C949E)[kind])
            when (kind) {
                0 -> {
                    val txt = words("404|page not found"); fill(p, withA(back, o)); c.drawRect(b, p); val gl = if (hash(step(12 * n), 1) > 0.7f) 1f else 0f
                    for (k in 0..2) { val dx = if (k == 2) 0f else (k * 2 - 1) * s * (0.12f + 0.35f * gl); mid(c, p, txt[0], mx + dx, b.top + h0 * 0.36f, w * 0.8f, s * 3.6f, withA(intArrayOf(0xFFFF2A5B.toInt(), 0xFF22D3EE.toInt(), ownCol("color2", 0xFF2A2F3A))[k], if (k == 2) 255 else 200)) }
                    mid(c, p, txt.getOrElse(1) { "" }, mx, b.top + h0 * 0.6f, w * 0.8f, s * 0.95f, ownCol("color2", 0xFF2A2F3A))
                    // a sad page looking left and right
                    val y = b.top + h0 * 0.8f; val r0 = s * 0.9f; path.addRoundRect(RectF(mx - r0, y - r0, mx + r0, y + r0), r0 * 0.25f, r0 * 0.25f, Path.Direction.CW); inked(c, p, path, WHITE, s * 0.12f); val lk = r0 * 0.15f * sin(TAU * n * t); fill(p, INK); c.drawCircle(mx - r0 * 0.35f + lk, y - r0 * 0.2f, r0 * 0.12f, p); c.drawCircle(mx + r0 * 0.35f + lk, y - r0 * 0.2f, r0 * 0.12f, p); stroke(p, INK, s * 0.12f); c.drawArc(mx - r0 * 0.4f + lk, y + r0 * 0.2f, mx + r0 * 0.4f + lk, y + r0 * 0.8f, 200f, 140f, false, p)
                }
                1 -> {
                    val txt = words(":(|Your sticker ran into a problem|and needs to restart.|% complete"); fill(p, withA(back, o)); c.drawRect(b, p); val x = b.left + w * 0.09f; val iw = w * 0.82f; val fg = ownCol("color2", 0xFFFFFFFF)
                    left(c, p, txt[0], x, b.top + h0 * 0.2f, iw * 0.4f, s * 2.6f, fg); left(c, p, txt.getOrElse(1) { "" }, x, b.top + h0 * 0.42f, iw, s * 0.8f, fg); left(c, p, txt.getOrElse(2) { "" }, x, b.top + h0 * 0.52f, iw, s * 0.8f, fg)
                    val pc = intArrayOf(0, 4, 7, 20, 21, 48, 73, 99, 99, 99, 100)[(q * 10.99f).toInt()]; left(c, p, "$pc" + txt.getOrElse(3) { "" }, x, b.top + h0 * 0.65f, iw * 0.7f, s * 0.8f, fg)
                    val cell = s * 0.26f; fill(p, fg); val y0 = b.top + h0 * 0.73f; for (j in 0 until 9) for (k in 0 until 9) { val corner = (j < 3 && k < 3) || (j > 5 && k < 3) || (j < 3 && k > 5); val on = if (corner) !((j % 6 == 1) && (k % 6 == 1)) else hash(j * 9 + k, 5) > 0.5f; if (on) c.drawRect(x + k * cell, y0 + j * cell * 0.98f, x + (k + 1.03f) * cell, y0 + (j + 1.03f) * cell * 0.98f, p) }
                }
                2 -> {
                    // each window lands a bit further down the trail, then they close
                    val txt = words("Error|Task failed successfully|OK"); val all = 7; val ww = w * 0.62f; val hh = ww * 0.52f
                    for (j in 0 until all) { val pop = cl((q * 1.35f - j * 0.12f) / 0.06f); if (pop <= 0f || q > 0.93f + 0.01f * j) continue; val x = b.left + (w - ww) * (j / (all - 1f)); val y = b.top + (h0 - hh) * (j / (all - 1f)); c.at(x + ww / 2, y + hh / 2, 0f, easeOutBack(pop)) {
                        fill(p, 0x44000000); c.drawRect(-ww / 2 + s * 0.12f, -hh / 2 + s * 0.12f, ww / 2 + s * 0.12f, hh / 2 + s * 0.12f, p); fill(p, back); c.drawRoundRect(-ww / 2, -hh / 2, ww / 2, hh / 2, s * 0.15f, s * 0.15f, p); val th = hh * 0.2f; fill(p, ownCol("color2", 0xFF1E5BD8)); c.drawRoundRect(-ww / 2, -hh / 2, ww / 2, -hh / 2 + th, s * 0.15f, s * 0.15f, p); left(c, p, txt[0], -ww / 2 + th * 0.4f, -hh / 2 + th / 2, ww * 0.6f, th * 0.62f, WHITE)
                        fill(p, 0xFFE0432A.toInt()); c.drawRoundRect(ww / 2 - th * 0.9f, -hh / 2 + th * 0.12f, ww / 2 - th * 0.12f, -hh / 2 + th * 0.88f, th * 0.12f, th * 0.12f, p); stroke(p, WHITE, th * 0.1f); c.drawLine(ww / 2 - th * 0.68f, -hh / 2 + th * 0.33f, ww / 2 - th * 0.34f, -hh / 2 + th * 0.67f, p); c.drawLine(ww / 2 - th * 0.34f, -hh / 2 + th * 0.33f, ww / 2 - th * 0.68f, -hh / 2 + th * 0.67f, p)
                        val r0 = hh * 0.14f; fill(p, 0xFFE0303A.toInt()); c.drawCircle(-ww / 2 + r0 * 1.8f, 0f, r0, p); stroke(p, WHITE, r0 * 0.25f); c.drawLine(-ww / 2 + r0 * 1.42f, -r0 * 0.38f, -ww / 2 + r0 * 2.18f, r0 * 0.38f, p); c.drawLine(-ww / 2 + r0 * 2.18f, -r0 * 0.38f, -ww / 2 + r0 * 1.42f, r0 * 0.38f, p); left(c, p, txt.getOrElse(1) { "" }, -ww / 2 + r0 * 3.3f, 0f, ww - r0 * 3.9f, hh * 0.13f, INK)
                        path.rewind(); path.addRect(-ww * 0.13f, hh * 0.24f, ww * 0.13f, hh * 0.42f, Path.Direction.CW); inked(c, p, path, 0xFFF7F6EF.toInt(), max(1f, s * 0.05f), 0xFF6E7883.toInt()); mid(c, p, txt.getOrElse(2) { "" }, 0f, hh * 0.33f, ww * 0.2f, hh * 0.12f, INK) } }
                }
                3 -> {
                    // a small blocky lizard jumping cacti
                    val txt = words("No internet"); fill(p, withA(back, o)); c.drawRect(b, p); val fg = ownCol("color2", 0xFF535353); val gy = b.top + h0 * 0.66f; stroke(p, fg, max(1f, s * 0.07f)); c.drawLine(b.left, gy, b.right, gy, p); fill(p, fg)
                    for (k in 0 until 14) { val x = b.left + w * fr(hash(k, 1) - 2 * n * t); c.drawRect(x, gy + s * (0.25f + 0.7f * hash(k, 2)), x + s * (0.15f + 0.35f * hash(k, 3)), gy + s * (0.32f + 0.7f * hash(k, 2)), p) }
                    val px = s * 0.17f; val f2 = fr(2 * n * t); val x0 = b.left + w * 0.18f; val cactus = b.left + w * (1.15f - 1.3f * f2)
                    val near = (cactus - (x0 + 5 * px)) / w; val jump = max(0f, 1f - (near / 0.2f) * (near / 0.2f)) * s * 2.6f
                    val dino = arrayOf("......#####", "......#.###", "......#####", "......####.", "#....####..", "##..######.", "#########..", ".########..", "..######...", "...##.##...")
                    for ((j, row) in dino.withIndex()) for ((k, ch0) in row.withIndex()) if (ch0 == '#') { if (j == 9 && jump == 0f && ((q * 24).toInt() % 2 == 0) == (k < 5)) continue; c.drawRect(x0 + k * px, gy - (10 - j) * px - jump, x0 + (k + 1.04f) * px, gy - (9 - j) * px - jump + px * 0.04f, p) }
                    val cu = s * 0.22f; c.drawRect(cactus - cu, gy - cu * 8, cactus + cu, gy, p); c.drawRect(cactus - cu * 3, gy - cu * 5.5f, cactus - cu * 2, gy - cu * 3, p); c.drawRect(cactus - cu * 3, gy - cu * 3.6f, cactus, gy - cu * 2.6f, p); c.drawRect(cactus + cu * 2, gy - cu * 6.5f, cactus + cu * 3, gy - cu * 4, p); c.drawRect(cactus, gy - cu * 4.8f, cactus + cu * 3, gy - cu * 3.8f, p)
                    mid(c, p, txt[0], mx, b.top + h0 * 0.84f, w * 0.8f, s * 0.95f, fg)
                }
                4 -> {
                    val txt = words("Loading…|Almost there|Any second now|Still loading"); fill(p, withA(back, o)); c.drawRect(b, p); val fg = ownCol("color2", 0xFF4DD2FF); val cy0 = b.top + h0 * 0.4f; val r0 = s * 1.7f; stroke(p, withA(fg, 60), s * 0.32f); c.drawCircle(mx, cy0, r0, p); stroke(p, fg, s * 0.32f); c.drawArc(mx - r0, cy0 - r0, mx + r0, cy0 + r0, 360f * 2 * n * t - 90f, 60f + 200f * pulse(n), false, p)
                    // 99 % … and back a little
                    val pc = (99f * (1f - (1f - q) * (1f - q) * (1f - q)) - 12f * rx1Bump(q, 0.7f, 0.15f)).toInt(); mid(c, p, "$pc%", mx, cy0, r0 * 1.3f, s * 0.95f, WHITE); mid(c, p, txt[(q * txt.size).toInt().coerceAtMost(txt.size - 1)], mx, b.top + h0 * 0.72f, w * 0.8f, s * 0.85f, WHITE); val bw = w * 0.35f; fill(p, 0x44FFFFFF); c.drawRoundRect(mx - bw, b.top + h0 * 0.82f, mx + bw, b.top + h0 * 0.82f + s * 0.35f, s * 0.17f, s * 0.17f, p); fill(p, fg); c.drawRoundRect(mx - bw, b.top + h0 * 0.82f, mx - bw + 2 * bw * pc / 100f, b.top + h0 * 0.82f + s * 0.35f, s * 0.17f, s * 0.17f, p)
                }
                else -> {
                    // the picture arrives in coarse strips from the top
                    val rows = 12; val got = q * (rows + 2.5f); val rh = h0 / rows; for (j in 0 until rows) { val k = got - j; if (k >= 1f) continue; val y = b.top + j * rh; val x = b.left + w * cl(k); fill(p, withA(mix(back, 0xFF000000.toInt(), 0.12f * (j % 2)), (o * sm(0f, 0.06f, q)).toInt())); c.drawRect(if (k > 0f) x else b.left, y, b.right, y + rh + 0.5f, p); if (k > 0f) { fill(p, ownCol("color2", 0xFF00FF66)); c.drawRect(x - s * 0.15f, y, x + s * 0.1f, y + rh, p) } }
                    val txt = words("56k connecting…"); val a = sm(0f, 0.06f, q) * (1f - sm(0.85f, 0.93f, q)); if (a > 0.02f) mid(c, p, txt[0], mx, b.bottom - rh * 1.2f, w * 0.7f, s * 0.8f, withA(ownCol("color2", 0xFF00FF66), (255 * a).toInt()), withA(0xFF000000.toInt(), (200 * a).toInt()))
                }
            }
            c.restore(); true
        },
        colors = listOf(col("color", "Screen (alpha 0 = its own)", 0x000A4FD0), col("color2", "Second color (alpha 0 = its own)", 0x00FFFFFF)), text = "", blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.STONKS, "Stonks", EffectGroup.MEME, "A chart line shoots up (or crashes) behind a big arrow, numbers flying by.",
        listOf(ch("kind", "Market", 0, "Stonks", "Not stonks", "Trending"), size("Size", 1f), speed("Times / loop", 1, 4, 1), amount("Bumps", 0.5f), b("grid", "Grid", true), b("back", "Behind the element", true), seed()),
        draw { c, p ->
            val b = bounds; val z = 0.4f + 0.75f * this.p("size"); val w = b.width() * z; val h0 = b.height() * z; val x0 = b.centerX() - w / 2; val y0 = b.centerY() - h0 / 2; val s = min(w, h0); val kind = i("kind"); val q = fr(n * t); val down = kind == 1; val txt = words(arrayOf("STONKS", "NOT STONKS", "TRENDING")[kind]); val path = Path()
            if (this.p("back") < 0.5f) { p.reset(); ctx.layer.draw(c, 0f, 0f, p) }
            val main = ownCol("color", longArrayOf(0xFF2BD46A, 0xFFFF3B30, 0xFFFF7A1A)[kind]); val g = sm(0.05f, 0.6f, q); val o = sm(0f, 0.06f, q) * (1f - sm(0.92f, 1f, q))
            // the chart itself goes behind: drawn first, the element again over it
            if (this.p("grid") > 0.5f) { stroke(p, withA(ownCol("color2", 0xFF6FA8FF), (110 * o).toInt()), max(1f, s * 0.006f)); for (k in 0..6) { c.drawLine(x0 + w * k / 6f, y0, x0 + w * k / 6f, y0 + h0, p); c.drawLine(x0, y0 + h0 * k / 6f, x0 + w, y0 + h0 * k / 6f, p) } }
            for (k in 0 until 10) { val f = fr(n * t + hash(k, 1)); val nr = (hash(k, 2) * 900).toInt() + 99; text(c, p, (if (down) "-" else "+") + nr, x0 + w * hash(k, 3), y0 + h0 * (if (down) f else 1f - f), s * 0.055f, withA(main, (150 * o * min(1f, 4f * f * (1f - f))).toInt())) }
            val pts = 9; fun py(k: Int): Float { val f = k / (pts - 1f); val base = if (k == 0) 0.12f else if (k == pts - 1) 0.92f else 0.12f + 0.8f * f * f + (hash(k, 7) - 0.5f) * 0.36f * amt * (1f - f * 0.5f); return if (down) y0 + h0 * base else y0 + h0 * (1f - base) }
            val at = g * (pts - 1); path.moveTo(x0, py(0)); var ex = x0; var ey = py(0); var an = 0f; for (k in 1 until pts) { val f = cl(at - (k - 1)); if (f <= 0f) break; val ax = x0 + w * (k - 1) / (pts - 1f); val bx = x0 + w * k / (pts - 1f); val ay = py(k - 1); val by = py(k); ex = lerp(ax, bx, f); ey = lerp(ay, by, f); an = Math.toDegrees(kotlin.math.atan2(by - ay, bx - ax).toDouble()).toFloat(); path.lineTo(ex, ey) }
            for (k in 0..1) { p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeJoin = Paint.Join.ROUND; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = s * (if (k == 0) 0.075f else 0.05f); p.color = withA(if (k == 0) WHITE else main, (255 * o).toInt()); c.drawPath(path, p) }
            c.at(ex, ey, an, s * 0.13f * (1f + 0.15f * pulse(4 * n))) { val h = Path().apply { moveTo(1.35f, 0f); lineTo(-0.7f, -0.8f); lineTo(-0.3f, 0f); lineTo(-0.7f, 0.8f); close() }; inked(c, p, h, withA(main, (255 * o).toInt()), 0.2f, withA(WHITE, (255 * o).toInt())) }
            if (this.p("back") > 0.5f) { p.reset(); p.isFilterBitmap = true; ctx.layer.draw(c, 0f, 0f, p) }
            if (kind == 2) for (sd in 0..2) {
                val fx0 = b.centerX() + (sd - 1) * b.width() * 0.3f; val r0 = s * (0.1f - 0.02f * abs(sd - 1)); c.at(fx0, b.bottom, 0f, r0) { for (l in 0..2) { val hh = (2.6f - 0.75f * l) * (1f + 0.12f * sin(TAU * (3 * n * t + sd * 0.3f + l * 0.2f))); val ww = 1f - 0.27f * l; val sw = 0.25f * sin(TAU * (2 * n * t + sd * 0.4f)); path.rewind(); path.moveTo(0f, 0.35f); path.cubicTo(-ww * 1.4f, 0.35f, -ww * 1.2f, -hh * 0.4f, sw, -hh); path.cubicTo(ww * 0.6f + sw, -hh * 0.55f, ww * 1.6f, 0.35f, 0f, 0.35f); path.close(); fill(p, intArrayOf(main, 0xFFFFB02E.toInt(), 0xFFFFF0A0.toInt())[l]); c.drawPath(path, p) } }
            }
            val word = shown(q, 0.66f, 0.9f) * sm(0.55f, 0.66f, q); if (word > 0.01f) c.at(b.centerX(), y0 + h0 * (if (kind == 2) 0.1f else 0.93f), -4f, word) { mid(c, p, txt[0], 0f, 0f, w * 0.95f, s * 0.17f, main, WHITE) }
            true
        },
        colors = listOf(col("color", "Line (alpha 0 = its own)", 0x002BD46A), col("color2", "Grid (alpha 0 = its own)", 0x006FA8FF)), text = "", blend = ModBlend.REPLACE, clip = false,
    )
    fx(
        EffectType.MEME_FORMAT, "Meme format", EffectGroup.MEME, "The element in a meme: nope and yep panels, a growing brain, two buttons, change my mind, always has been and more. Write your own words, the parts split by |.",
        listOf(ch("kind", "Format", 0, *FORMATS), size("Size", 0.9f), speed("Times / loop", 1, 4, 1), amount("Motion", 0.6f), b("paper", "Panel backgrounds", true)),
        draw { c, p ->
            val z = 0.45f + 0.55f * this.p("size"); val f0 = frame; val b = RectF(f0.centerX() - f0.width() / 2 * z, f0.centerY() - f0.height() / 2 * z, f0.centerX() + f0.width() / 2 * z, f0.centerY() + f0.height() / 2 * z); val w = b.width(); val h0 = b.height(); val s = min(w, h0) / 10f; val q = fr(n * t); val kind = i("kind"); val path = Path(); val lw = s * 0.12f
            val paper = this.p("paper") > 0.5f; val acc = ownCol("color", longArrayOf(0xFFFFB347, 0xFF7FDBFF, 0xFFF2F2EE, 0xFFE0303A, 0xFFFF5A5A, 0xFFF7F3E8, 0xFF0B1026, 0xFFFFD54A, 0xFFFF7A1A, 0xFFFFE8B0, 0xFFFF7F7F, 0xFFF3EFE6)[kind]); val bg = ownCol("color2", 0xFFFFFFFF)
            fun panel(r: RectF, color: Int) { if (paper) { fill(p, color); c.drawRect(r, p) }; stroke(p, INK, lw * 0.6f); c.drawRect(r, p) }
            /** The element fit into [r], [grow] times, turned and mirrored; anything past [r] is cut off if [cut]. */
            fun me(r: RectF, grow: Float = 0.9f, deg: Float = 0f, flip: Boolean = false, dx: Float = 0f, dy: Float = 0f, squash: Float = 1f, cut: Boolean = true) {
                val k = min(r.width() / bounds.width(), r.height() / bounds.height()) * grow; if (k <= 0f) return
                c.save(); if (cut) c.clipRect(r); c.translate(r.centerX() + dx, r.centerY() + dy); c.rotate(deg); c.scale(if (flip) -k else k, k * squash); c.translate(-bounds.centerX(), -bounds.centerY()); p.reset(); p.isAntiAlias = true; p.isFilterBitmap = true; ctx.layer.draw(c, 0f, 0f, p); c.restore()
            }
            fun wordsIn(r: RectF, s0: String, color: Int = INK, big: Float = s * 0.95f, per: Int = 11, edge: Int = 0) { val ls = wrapWords(s0, per); val lh = min(big * 1.15f, r.height() / ls.size); for ((j, l) in ls.withIndex()) mid(c, p, l, r.centerX(), r.centerY() + (j - (ls.size - 1) / 2f) * lh, r.width() * 0.9f, lh * 0.85f, color, edge) }
            when (kind) {
                0 -> {
                    val txt = words("doing it properly|adding one more effect"); val half = b.centerY()
                    for (j in 0..1) { val r = RectF(b.left, if (j == 0) b.top else half, b.centerX(), if (j == 0) half else b.bottom); val r2 = RectF(b.centerX(), r.top, b.right, r.bottom); val on = if ((q < 0.5f) == (j == 0)) 1f else 0f; val beat = sin(TAU * 4 * n * t) * amt * on; panel(r, acc); panel(r2, bg)
                        if (j == 0) { me(r, 0.85f, -12f - 6f * beat, true, -s * 0.3f - s * 0.2f * beat); c.at(r.centerX() + r.width() * 0.2f + s * 0.25f * beat, r.centerY(), 8f + 8f * beat, 1f) { hand(c, p, s * 1.5f, 0, 0xFFFFC98F.toInt(), 0.8f) } } else { me(r, 0.9f, 4f * beat, false, 0f, -s * 0.2f * abs(beat)); c.at(r.centerX() + r.width() * 0.32f, r.centerY() - s * 0.2f, -30f + 10f * beat) { hand(c, p, s * 1.2f, 1, 0xFFFFC98F.toInt(), 0.8f) } }
                        wordsIn(r2, txt.getOrElse(j) { "" }) }
                }
                1 -> {
                    val txt = words("one sticker|two stickers|animated|all effects at once"); val rows = 4; val rh = h0 / rows
                    for (j in 0 until rows) { val r = RectF(b.left, b.top + j * rh, b.centerX(), b.top + (j + 1) * rh); val r2 = RectF(r.right, r.top, b.right, r.bottom); val on = q * 4.4f - j; panel(r, bg); panel(r2, mix(0xFF0B1026.toInt(), 0xFF3B1E6E.toInt(), j / 3f)); val o = 1f - sm(0.93f, 1f, q); if (on > 0f) wordsIn(r, txt.getOrElse(j) { "" }, withA(INK, (255 * o * min(1f, on * 5f)).toInt()), s * 0.75f, 13)
                        c.save(); c.clipRect(r2); val pw = min(1f, max(0f, on) * 3f) * (0.25f + 0.25f * j) * o; val br = pulse(3 * n) * amt; for (k in 0 until 6 * j) { val an = TAU * (k / (6f * j) + n * t / (6f * j)); val l = rh * (0.7f + 0.3f * hash(k, 1)) * (0.8f + 0.2f * br); stroke(p, withA(if (k % 2 == 0) acc else 0xFFFF6AD5.toInt(), (230 * pw).toInt()), s * 0.07f); c.drawLine(r2.centerX(), r2.centerY(), r2.centerX() + cos(an) * l * 1.6f, r2.centerY() + sin(an) * l, p) }
                        fill(p, withA(acc, (170 * pw).toInt())); c.drawCircle(r2.centerX(), r2.centerY(), rh * (0.2f + 0.09f * j) * (1f + 0.12f * br), p); c.restore(); me(r2, 0.8f + 0.05f * j * br) }
                }
                2 -> {
                    val txt = words("get a sticker|make it cry|send it|send it to mom"); val j = min(3, (q * 4).toInt()); val f = fr(q * 4); val lean = rx1Bump(f, 0.15f, 0.15f) * amt; val r = RectF(b.left, b.top, b.right, b.bottom); panel(r, 0xFFB9C9A8.toInt()); val board = RectF(b.left + w * 0.45f, b.top + h0 * 0.12f, b.right - w * 0.05f, b.bottom - h0 * 0.25f)
                    stroke(p, 0xFF6B4A2B.toInt(), s * 0.25f); c.drawLine(board.left + s, board.bottom, board.left, b.bottom, p); c.drawLine(board.right - s, board.bottom, board.right, b.bottom, p); path.addRect(board, Path.Direction.CW); inked(c, p, path, acc, lw); c.save(); c.clipRect(board); val sl = 1f - sm(0f, 0.12f, f); c.translate(0f, -board.height() * sl); wordsIn(board, txt.getOrElse(j) { "" }, if (j == 3) 0xFFE0303A.toInt() else INK, s * 1.05f, 10); c.restore()
                    // proud three times; the last page is a surprise
                    val me0 = RectF(b.left, b.top + h0 * 0.18f, b.left + w * 0.45f, b.bottom); if (j == 3) { me(me0, 0.95f, 0f, true, s * 0.08f * sin(TAU * 6 * f) * amt, 0f, 1f + 0.08f * amt); mid(c, p, "?!", me0.centerX(), b.top + h0 * 0.1f, s * 2, s * 1.5f, 0xFFE0303A.toInt(), WHITE) } else me(me0, 0.95f, 8f * lean, false, s * 0.5f * lean)
                }
                3 -> {
                    val txt = words("sleep|one more edit"); val top = RectF(b.left, b.top, b.right, b.top + h0 * 0.46f); val bot = RectF(b.left, top.bottom, b.right, b.bottom); panel(top, 0xFFC7D3DF.toInt()); panel(bot, 0xFF9CC4E8.toInt()); val pick = sin(TAU * n * t) + 0.4f * sin(TAU * 3 * n * t)
                    for (j in 0..1) { val x = b.left + w * (0.28f + 0.44f * j); val y = top.top + top.height() * 0.66f; fill(p, 0xFF59616E.toInt()); c.drawRoundRect(x - w * 0.16f, y - s * 0.1f, x + w * 0.16f, y + s * 0.9f, s * 0.2f, s * 0.2f, p); fill(p, mix(acc, 0xFF000000.toInt(), 0.35f)); c.drawOval(x - w * 0.12f, y - s * 0.55f, x + w * 0.12f, y + s * 0.6f, p); fill(p, acc); c.drawOval(x - w * 0.12f, y - s * 0.95f, x + w * 0.12f, y + s * 0.2f, p); wordsIn(RectF(x - w * 0.21f, top.top + s * 0.1f, x + w * 0.21f, y - s * 0.95f), txt.getOrElse(j) { "" }, INK, s * 0.75f, 9) }
                    c.at(b.centerX() + pick * w * 0.15f, top.bottom - s * 0.4f, pick * 8f) { hand(c, p, s * 1.1f, 1, 0xFFFFC98F.toInt(), 1.2f) }
                    c.save(); c.clipRect(bot); me(bot, 1.05f, 2f * sin(TAU * 8 * n * t) * amt, false, 0f, bot.height() * 0.1f); for (k in 0 until 7) { val f = fr(2 * n * t + hash(k, 1)); val sd = if (k % 2 == 0) -1 else 1; val x = b.centerX() + sd * (w * 0.14f + s * (0.6f + 1.6f * hash(k, 2))); val y = bot.top + bot.height() * (0.1f + 0.85f * f); path.rewind(); path.moveTo(x, y - s * 0.5f); path.cubicTo(x + s * 0.5f, y + s * 0.3f, x - s * 0.5f, y + s * 0.3f, x, y - s * 0.5f); path.close(); fill(p, withA(0xFF5FC3FF.toInt(), (255 * min(1f, 5f * (1f - f))).toInt())); c.drawPath(path, p) }; c.restore()
                }
                4 -> {
                    val txt = words("new effect|me|old project"); panel(b, 0xFFBFD3E3.toInt()); val turn = sm(0.25f, 0.4f, q) * (1f - sm(0.85f, 0.95f, q)); val pass = fr(q + 0.6f); val rw = w * 0.36f; val bob = s * 0.12f * sin(TAU * 4 * n * t) * amt; val tint = Paint().apply { isFilterBitmap = true }
                    val spots = arrayOf(RectF(b.left - rw * 0.1f + w * 0.02f, b.top + h0 * 0.3f, b.left + rw, b.bottom), RectF(b.centerX() - rw / 2, b.top + h0 * 0.12f, b.centerX() + rw / 2, b.bottom), RectF(b.right - rw, b.top + h0 * 0.22f, b.right - rw * 0.02f, b.bottom)); val hue = intArrayOf(0x66FF5A5A, 0, 0x663D9BFF)
                    for (j in intArrayOf(2, 1, 0)) { val r = spots[j]; val lay = hue[j] != 0; c.save(); c.clipRect(b); if (lay) c.saveLayer(r.left - rw, r.top - rw, r.right + rw, r.bottom, null); me(r, 0.95f, if (j == 1) -7f * turn else 0f, (j == 1 && turn > 0.5f) || j == 2, if (j == 0) -s * 0.3f * pass else 0f, if (j == 0) bob else 0f, if (j == 2 && turn > 0.5f) 1f + 0.05f * amt else 1f, false); if (lay) { tint.color = hue[j]; tint.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_ATOP); c.drawRect(r.left - rw, r.top - rw, r.right + rw, r.bottom, tint); c.restore() }; c.restore(); if (j == 1 || (j == 0) || turn > 0.3f) mid(c, p, txt.getOrElse(j) { "" }, r.centerX(), b.bottom - s * (0.7f + 0.9f * (j % 2)), rw * 1.05f, s * 0.85f, WHITE, INK) }
                }
                5 -> {
                    // a table, a sign, a steaming mug
                    val txt = words("Stickers beat emoji|CHANGE MY MIND"); if (paper) { fill(p, 0xFFCFE3C8.toInt()); c.drawRect(b, p); fill(p, 0xFF9DBB8E.toInt()); c.drawRect(b.left, b.top + h0 * 0.72f, b.right, b.bottom, p) }; me(RectF(b.left + w * 0.28f, b.top + h0 * 0.04f, b.right, b.top + h0 * 0.68f), 0.95f, 2.5f * sin(TAU * n * t) * amt, cut = false); val ty = b.top + h0 * 0.62f; val tb = Path().apply { addRect(b.left + w * 0.04f, ty, b.right - w * 0.04f, ty + s * 0.6f, Path.Direction.CW) }; stroke(p, 0xFF59616E.toInt(), s * 0.25f); c.drawLine(b.left + w * 0.12f, ty, b.left + w * 0.12f, b.bottom, p); c.drawLine(b.right - w * 0.12f, ty, b.right - w * 0.12f, b.bottom, p); inked(c, p, tb, 0xFFB98A56.toInt(), lw)
                    val sg = RectF(b.left + w * 0.14f, ty + s * 0.35f, b.right - w * 0.14f, b.bottom - s * 0.3f); path.rewind(); path.addRect(sg, Path.Direction.CW); inked(c, p, path, acc, lw); wordsIn(RectF(sg.left, sg.top, sg.right, sg.centerY() + s * 0.1f), txt[0], INK, s * 0.85f, 20); wordsIn(RectF(sg.left, sg.centerY() + s * 0.05f, sg.right, sg.bottom), txt.getOrElse(1) { "" }, 0xFFC8102E.toInt(), s * 0.95f, 24)
                    val gx = b.left + w * 0.16f; path.rewind(); path.addRoundRect(RectF(gx - s * 0.5f, ty - s * 1f, gx + s * 0.5f, ty), s * 0.12f, s * 0.12f, Path.Direction.CW); stroke(p, INK, lw * 1.6f); c.drawCircle(gx + s * 0.6f, ty - s * 0.5f, s * 0.25f, p); inked(c, p, path, WHITE, lw); for (k in 0..1) { path.rewind(); for (j in 0..10) { val f = j / 10f; val x = gx + (k - 0.5f) * s * 0.4f + s * 0.15f * sin(TAU * (f - 2 * n * t + k * 0.4f)); val y = ty - s * (1.2f + 1.3f * f); if (j == 0) path.moveTo(x, y) else path.lineTo(x, y) }; stroke(p, 0x99FFFFFF.toInt(), s * 0.12f); c.drawPath(path, p) }
                }
                6 -> {
                    val txt = words("Wait, it's all stickers?|Always has been"); if (paper) { fill(p, acc); c.drawRect(b, p); for (k in 0 until 40) { fill(p, withA(WHITE, (80 + 175 * (0.5f + 0.5f * sin(TAU * (n * t * (1 + k % 3) + hash(k, 3))))).toInt())); c.drawCircle(b.left + w * hash(k, 1), b.top + h0 * hash(k, 2), s * (0.04f + 0.05f * hash(k, 4)), p) } }
                    c.save(); c.clipRect(b); val er = w * 0.42f; val ex = b.left + w * 0.1f; val ey = b.top + h0 * 0.42f; fill(p, 0x553D9BFF); c.drawCircle(ex, ey, er * 1.06f, p); fill(p, 0xFF2E7DD8.toInt()); c.drawCircle(ex, ey, er, p); path.addCircle(ex, ey, er, Path.Direction.CW); c.clipPath(path); fill(p, 0xFF56B36B.toInt()); for (k in 0..4) { val x = ex - er + 2 * er * fr(hash(k, 5) + n * t) * 1.3f - er * 0.3f; c.drawOval(x - er * 0.3f, ey + er * (hash(k, 6) * 1.6f - 0.8f) - er * 0.17f, x + er * 0.3f, ey + er * (hash(k, 6) * 1.6f - 0.8f) + er * 0.2f, p) }; c.restore()
                    // two of them float: one looks at the planet, one behind it
                    val fl = s * 0.25f * amt; val r1 = RectF(b.left + w * 0.3f, b.top + h0 * 0.42f, b.left + w * 0.62f, b.top + h0 * 0.86f); val r2 = RectF(b.left + w * 0.6f, b.top + h0 * 0.28f, b.right - w * 0.02f, b.top + h0 * 0.82f)
                    for ((j, r) in arrayOf(r1, r2).withIndex()) { val dy = fl * sin(TAU * (n * t + j * 0.4f)); me(r, 0.8f, 6f * amt * sin(TAU * (n * t + j * 0.3f)), j == 0, 0f, dy, 1f, false); val hr = min(r.width(), r.height()) * 0.52f; fill(p, 0x33CFE8FF); c.drawCircle(r.centerX(), r.centerY() + dy, hr, p); stroke(p, 0xCCFFFFFF.toInt(), s * 0.12f); c.drawCircle(r.centerX(), r.centerY() + dy, hr, p); stroke(p, 0xAAFFFFFF.toInt(), s * 0.14f); c.drawArc(r.centerX() - hr * 0.75f, r.centerY() + dy - hr * 0.75f, r.centerX() + hr * 0.75f, r.centerY() + dy + hr * 0.75f, 200f, 45f, false, p) }
                    val o1 = sm(0.08f, 0.15f, q) * (1f - sm(0.93f, 1f, q)); val o2 = sm(0.45f, 0.52f, q) * (1f - sm(0.93f, 1f, q)); if (o1 > 0.02f) mid(c, p, txt[0], b.centerX(), b.top + s * 0.8f, w * 0.94f, s * 0.8f, withA(WHITE, (255 * o1).toInt()), withA(INK, (255 * o1).toInt())); if (o2 > 0.02f) mid(c, p, txt.getOrElse(1) { "" }, b.centerX(), b.bottom - s * 0.7f, w * 0.94f, s * 0.85f, withA(WHITE, (255 * o2).toInt()), withA(INK, (255 * o2).toInt()))
                }
                7 -> {
                    val txt = words("me|a red flag|Is this love?"); if (paper) { fill(p, 0xFFBFE0C8.toInt()); c.drawRect(b, p) }; me(RectF(b.left, b.top + h0 * 0.16f, b.left + w * 0.62f, b.bottom - h0 * 0.12f), 0.98f, 3f * sin(TAU * n * t) * amt, cut = false); val fx0 = b.left + w * (0.77f + 0.05f * amt * sin(TAU * n * t)); val fy = b.top + h0 * (0.3f + 0.05f * amt * sin(TAU * 2 * n * t)); val fl = 0.35f + 0.65f * abs(cos(TAU * 6 * n * t))
                    c.at(b.left + w * 0.68f, b.top + h0 * 0.62f, 35f) { hand(c, p, s * 1.3f, 0, 0xFFFFC98F.toInt(), 0.7f) }
                    for (sd in intArrayOf(-1, 1)) c.at(fx0, fy, 12f, sd * fl, 1f) { for (j in 0..1) { val wg = Path().apply { if (j == 0) { moveTo(0f, 0f); cubicTo(s * 0.3f, -s * 1.7f, s * 1.9f, -s * 1.5f, s * 1.4f, -s * 0.2f); cubicTo(s, s * 0.2f, s * 0.3f, s * 0.2f, 0f, 0f) } else { moveTo(0f, 0f); cubicTo(s * 0.5f, 0f, s * 1.5f, s * 0.2f, s * 0.9f, s); cubicTo(s * 0.5f, s * 1.3f, s * 0.1f, s * 0.6f, 0f, 0f) }; close() }; inked(c, p, wg, acc, lw) } }; fill(p, INK); c.at(fx0, fy, 12f) { c.drawOval(-s * 0.12f, -s * 0.6f, s * 0.12f, s * 0.75f, p) }
                    mid(c, p, txt[0], b.left + w * 0.3f, b.top + s * 0.75f, w * 0.5f, s * 0.85f, WHITE, INK); mid(c, p, txt.getOrElse(1) { "" }, b.left + w * 0.77f, b.top + s * 0.75f, w * 0.42f, s * 0.75f, WHITE, INK); mid(c, p, txt.getOrElse(2) { "" }, b.centerX(), b.bottom - s * 0.75f, w * 0.94f, s, 0xFFFFE94D.toInt(), INK)
                }
                8 -> {
                    val txt = words("This is fine."); if (paper) { fill(p, 0xFFE8C07A.toInt()); c.drawRect(b, p) }; c.save(); c.clipRect(b); fun flames(back: Boolean) { for (k in 0 until 9) { val x = b.left + w * (k + 0.5f + (if (back) 0.4f else 0f)) / 9f; val r0 = s * (if (back) 1.1f else 0.8f); val hh = r0 * (if (back) 5f else 2.2f) * (0.8f + 0.4f * hash(k, 3)) * (1f + 0.15f * amt * sin(TAU * (3 * n * t + hash(k, 4)))); val sw = r0 * 0.5f * amt * sin(TAU * (2 * n * t + hash(k, 5))); for (l in 0..2) { val g = 1f - 0.3f * l; path.rewind(); path.moveTo(x, b.bottom + s * 0.2f); path.cubicTo(x - r0 * 1.5f * g, b.bottom, x - r0 * g, b.bottom - hh * g * 0.5f, x + sw, b.bottom - hh * g); path.cubicTo(x + r0 * 0.6f * g + sw, b.bottom - hh * g * 0.5f, x + r0 * 1.5f * g, b.bottom, x, b.bottom + s * 0.2f); path.close(); fill(p, intArrayOf(acc, 0xFFFFB02E.toInt(), 0xFFFFEE9A.toInt())[l]); c.drawPath(path, p) } } }
                    flames(true); fill(p, 0x885A5A5A.toInt()); for (k in 0 until 7) { val f = fr(n * t + k / 7f); cloud(c, p, b.left + w * f * 1.4f - w * 0.2f, b.top + s * (0.5f + 0.5f * hash(k, 6)), s * 3.6f) }; me(RectF(b.left + w * 0.15f, b.top + h0 * 0.22f, b.right - w * 0.15f, b.bottom - h0 * 0.02f), 0.95f, 1.5f * sin(TAU * n * t) * amt, cut = false); flames(false); c.restore()
                    val k = shown(q, 0.3f, 0.86f) * sm(0.18f, 0.3f, q); if (k > 0.01f) c.at(b.left + w * 0.66f, b.top + h0 * 0.17f, 0f, k) { path.rewind(); path.addOval(RectF(-w * 0.3f, -s * 1.05f, w * 0.3f, s * 0.85f), Path.Direction.CW); path.op(Path().apply { moveTo(-s * 1.2f, s * 0.4f); lineTo(-s * 1.6f, s * 1.8f); lineTo(-s * 0.2f, s * 0.6f); close() }, Path.Op.UNION); inked(c, p, path, WHITE, lw); mid(c, p, txt[0], 0f, -s * 0.1f, w * 0.5f, s * 0.8f, INK) }
                }
                9 -> {
                    val txt = words("me in 2014|me now"); if (paper) panel(b, acc); val fl = 1f + 0.05f * pulse(2 * n) * amt; val sh = s * 0.1f * sin(TAU * 7 * n * t) * amt; me(RectF(b.left, b.top + h0 * 0.1f, b.left + w * 0.62f, b.bottom - h0 * 0.12f), 1.12f * fl, -3f, false, 0f, 0f, 1f, false); me(RectF(b.left + w * 0.66f, b.top + h0 * 0.5f, b.right, b.bottom - h0 * 0.12f), 0.85f, 4f, true, sh, 0f, 0.92f, false)
                    for (k in 0..1) { val x = b.left + w * (0.68f + 0.06f * k); val f = fr(2 * n * t + k * 0.5f); fill(p, withA(0xFF5FC3FF.toInt(), (255 * (1f - f)).toInt())); c.drawCircle(x, b.top + h0 * (0.55f + 0.2f * f), s * 0.18f, p) }; for (k in 0..4) { stroke(p, INK, s * 0.12f); val an = -PIF * (0.2f + 0.6f * k / 4f); val d = w * 0.33f * fl; c.drawLine(b.left + w * 0.31f + cos(an) * d, b.top + h0 * 0.42f + sin(an) * d, b.left + w * 0.31f + cos(an) * (d + s * 0.5f), b.top + h0 * 0.42f + sin(an) * (d + s * 0.5f), p) }
                    mid(c, p, txt[0], b.left + w * 0.3f, b.bottom - s * 0.7f, w * 0.52f, s * 0.8f, WHITE, INK); mid(c, p, txt.getOrElse(1) { "" }, b.left + w * 0.81f, b.bottom - s * 0.7f, w * 0.34f, s * 0.7f, WHITE, INK)
                }
                11 -> {
                    // everyone around the table is louder than the one in the middle
                    val txt = words("BUT|WHAT|IF|WE|JUST|ADD MORE"); if (paper) { fill(p, 0xFF7A3B2E.toInt()); c.drawRect(b, p) }; val ry = h0 * 0.36f; val rx = w * 0.42f; val cy0 = b.centerY() + h0 * 0.06f; fill(p, acc); c.drawOval(b.centerX() - rx, cy0 - ry, b.centerX() + rx, cy0 + ry, p); stroke(p, INK, lw); c.drawOval(b.centerX() - rx, cy0 - ry, b.centerX() + rx, cy0 + ry, p); me(RectF(b.centerX() - w * 0.22f, cy0 - h0 * 0.22f, b.centerX() + w * 0.22f, cy0 + h0 * 0.22f), 0.95f, 0f, false, 0f, 0f, 1f - 0.04f * pulse(2 * n) * amt, false)
                    for (j in 0 until 6) { val an = TAU * (j + 0.5f) / 6f; val x = b.centerX() + cos(an) * rx * 0.78f; val y = cy0 + sin(an) * ry * 0.76f; fill(p, 0xFFFFFFFF.toInt()); c.drawOval(x - s * 0.95f, y - s * 0.6f, x + s * 0.95f, y + s * 0.6f, p); stroke(p, INK, lw * 0.6f); c.drawOval(x - s * 0.95f, y - s * 0.6f, x + s * 0.95f, y + s * 0.6f, p); fill(p, intArrayOf(0xFFE0533A.toInt(), 0xFF6BB04A.toInt(), 0xFFF2B84B.toInt())[j % 3]); c.drawOval(x - s * 0.5f, y - s * 0.32f, x + s * 0.5f, y + s * 0.28f, p) }
                    for (j in 0 until 6) { val an = TAU * (j + 0.5f) / 6f; val f = fr(q * 2 + j / 6f); val k = sm(0f, 0.12f, f) * (1f - sm(0.7f, 0.9f, f)); if (k > 0.02f) c.at(b.centerX() + cos(an) * rx * 0.85f + s * 0.1f * amt * sin(TAU * 12 * q), cy0 + sin(an) * ry * 1.05f - s * 1.1f * f, 8f * cos(an), k) { mid(c, p, txt[j % txt.size], 0f, 0f, w * 0.34f, s * 1.1f, 0xFFFFE94D.toInt(), INK) } }
                }
                else -> {
                    val txt = words("S|A|B|C|D"); val rows = 5; val rh = h0 / rows; val cols = intArrayOf(0xFFFF7F7F.toInt(), 0xFFFFBF7F.toInt(), 0xFFFFDF7F.toInt(), 0xFFBFFF7F.toInt(), 0xFF7FD4FF.toInt()); for (j in 0 until rows) { val r = RectF(b.left, b.top + j * rh, b.right, b.top + (j + 1) * rh); panel(r, 0xFF25272E.toInt()); val l = RectF(r.left, r.top, r.left + rh, r.bottom); fill(p, if (j == 0) acc else cols[j]); c.drawRect(l, p); stroke(p, INK, lw * 0.6f); c.drawRect(l, p); mid(c, p, txt.getOrElse(j) { "" }, l.centerX(), l.centerY(), rh * 0.85f, rh * 0.55f, INK) }
                    // tries its row: D, B… S, of course, and drops with a thud
                    val stops = intArrayOf(4, 2, 3, 0, 0, 0); val k = q * 5f; val j = k.toInt().coerceAtMost(4); val f = sm(0f, 0.45f, k - j); val row = lerp((if (j == 0) 4 else stops[j]).toFloat(), stops[j + 1].toFloat(), f) + (if (j == 0) 0f else 0f); val o = 1f - sm(0.94f, 1f, q); val r = RectF(b.left + rh * 1.2f, b.top + row * rh, b.left + rh * 2.2f, b.top + (row + 1) * rh); me(r, (0.92f + 0.35f * sin(PIF * f) * amt) * max(0.02f, o) * sm(0f, 0.05f, q).coerceAtLeast(0.02f), 14f * sin(PIF * f) * amt, cut = false)
                }
            }
            true
        },
        colors = listOf(col("color", "Accent (alpha 0 = its own)", 0x00FFB347), col("color2", "Text panels (alpha 0 = white)", 0x00FFFFFF)), text = "", blend = ModBlend.REPLACE, clip = false,
    )
}

/** Moves on by whole steps, quickly at the start of each. */
private fun Gx.floorEase(x: Float): Float { val k = kotlin.math.floor(x); return k + sm(0f, 0.3f, x - k) }

/** The words in lines of about [per] letters. */
private fun wrapWords(s: String, per: Int): List<String> {
    val out = ArrayList<String>(); var line = ""
    for (w in s.split(' ')) { if (line.isNotEmpty() && line.length + 1 + w.length > per) { out += line; line = w } else line = if (line.isEmpty()) w else "$line $w" }
    if (line.isNotEmpty() || out.isEmpty()) out += line
    return out
}
