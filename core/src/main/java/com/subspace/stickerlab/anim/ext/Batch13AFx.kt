package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Game and HUD overlays. Each one is a single thing (a court, a row, a map), so they use Replace:
 * they draw the layer themselves and are then drawn once, never tiled across a zoomed out view.
 */

/** Where a small game is played: the element's box grown a little, kept inside the frame where they overlap. */
private fun Gx.bKCourt(gx: Float, gy: Float): RectF {
    val r = RectF(bounds)
    r.inset(-bounds.width() * gx, -bounds.height() * gy)
    val f = RectF(frame); f.inset(frame.width() * 0.03f, frame.height() * 0.03f)
    val o = RectF(r)
    return if (o.intersect(f) && o.width() > r.width() * 0.5f && o.height() > r.height() * 0.5f) o else r
}

/** A triangle wave 0..1..0 over one turn. */
private fun Gx.bKTri(v: Float): Float = 1f - abs(1f - 2f * fr(v))

/** Offsets (x, y with y up) of the four cells of two pieces filling a 4 × 2 slab, per variant, and each piece's color. */
private val bKSlabs = arrayOf(
    arrayOf(intArrayOf(0, 0, 1, 0, 2, 0, 3, 0), intArrayOf(0, 1, 1, 1, 2, 1, 3, 1)),
    arrayOf(intArrayOf(0, 0, 1, 0, 0, 1, 1, 1), intArrayOf(2, 0, 3, 0, 2, 1, 3, 1)),
    arrayOf(intArrayOf(0, 0, 1, 0, 2, 0, 0, 1), intArrayOf(3, 0, 1, 1, 2, 1, 3, 1)),
    arrayOf(intArrayOf(1, 0, 2, 0, 3, 0, 3, 1), intArrayOf(0, 0, 0, 1, 1, 1, 2, 1)),
)

/** 7 × 6 pixel heart, one string per row. */
private val bKHeart = arrayOf(".XX.XX.", "XXXXXXX", "XXXXXXX", ".XXXXX.", "..XXX..", "...X...")

internal fun GenReg.batch13AFx() {
    val O = ModGroup.OVERLAY
    val R = ModBlend.REPLACE
    fx(
        ModType.BLOCK_STACK_FALL, "Falling blocks stack", O,
        "Colored tetromino shapes falling into rows.",
        listOf(size("Stack width", 0.5f), speed("Games / loop", 1, 4, 1), seed()),
        draw { c, p ->
            ctx.layer.draw(c, 0f, 0f, null)
            val court = bKCourt(0.12f, 0.12f)
            val width = court.width() * (0.6f + 0.8f * this.p("size"))
            val cell = max(3f, width / 8f)
            val x0 = court.centerX() - cell * 4f
            val floorY = court.bottom
            val f = fr(n * t + 0.001f)
            val colors = intArrayOf(col("c1"), col("c2"), col("c3"), col("c4"))
            val flash = if (f in 0.82f..0.9f) sm(0.82f, 0.85f, f) * (1f - sm(0.86f, 0.9f, f)) else 0f
            val gone = sm(0.9f, 0.99f, f)
            fun block(x: Float, y: Float, color: Int) {
                val s = cell * (1f - gone)
                if (s < 1f) return
                val l = x + (cell - s) / 2f; val tp = y + (cell - s) / 2f
                fill(p, mixRgb(color, -1, flash)); c.drawRect(l, tp, l + s, tp + s, p)
                fill(p, 0x70FFFFFF); c.drawRect(l, tp, l + s, tp + s * 0.18f, p); c.drawRect(l, tp, l + s * 0.18f, tp + s, p)
                fill(p, 0x60000000); c.drawRect(l, tp + s * 0.82f, l + s, tp + s, p)
                stroke(p, 0xC0101020.toInt(), max(1f, cell * 0.07f)); p.strokeCap = Paint.Cap.BUTT; c.drawRect(l, tp, l + s, tp + s, p)
            }
            for (slab in 0 until 4) {
                val level = slab / 2; val side = slab % 2
                val v = (hash(slab, 3) * 4).toInt().coerceAtMost(3)
                for (piece in 0 until 2) {
                    val order = level * 4 + (if (side == (hash(level, 5) * 2).toInt()) 0 else 2) + piece
                    val start = order * 0.085f
                    val fall = (f - start + 0.02f) / 0.12f
                    if (fall <= 0f) continue
                    val cells = bKSlabs[v][piece]
                    // falls in whole cell steps, as the old games do
                    val up = floor((1f - cl(fall)) * 9f)
                    val color = colors[(v + piece * 2 + slab) % 4]
                    for (q in 0 until 4) {
                        val gx = cells[q * 2] + side * 4; val gy = cells[q * 2 + 1] + level * 2
                        block(x0 + gx * cell, floorY - (gy + 1 + up) * cell, color)
                    }
                }
            }
            true
        },
        colors = listOf(col("c1", "Block 1", 0xFF2FD6E8), col("c2", "Block 2", 0xFFFFC928), col("c3", "Block 3", 0xFFFF4F6D), col("c4", "Block 4", 0xFF8B5CF6)),
        blend = R, clip = false,
    )
    fx(
        ModType.PONG_RALLY, "Pong ball rally", O,
        "Two paddles and a bouncing square ball.",
        listOf(speed("Rallies / loop", 1, 6, 2), size("Paddle size", 0.4f), amount("Net", 0.5f)),
        draw { c, p ->
            ctx.layer.draw(c, 0f, 0f, null)
            val court = bKCourt(0.16f, 0.06f)
            val pw = max(3f, court.width() * 0.045f)
            val ph = court.height() * (0.14f + 0.28f * this.p("size"))
            val bs = max(3f, court.width() * 0.065f)
            val lx = court.left + pw; val rx = court.right - pw
            val k = n
            fun ballY(time: Float) = court.top + bs / 2f + bKTri((k + 1) * time + 0.17f) * (court.height() - bs)
            fun ballX(time: Float) = lx + pw / 2f + bs / 2f + bKTri(k * time) * (rx - lx - pw - bs)
            val color = col("color")
            if (amt > 0f) {
                fill(p, fade(color, amt))
                val dash = court.height() / 15f
                for (j in 0 until 8) c.drawRect(court.centerX() - pw * 0.2f, court.top + j * 2 * dash, court.centerX() + pw * 0.2f, court.top + j * 2 * dash + dash, p)
            }
            for (side in 0 until 2) {
                // a paddle glides from where it last met the ball to where it meets it next
                val u0 = k * t - side * 0.5f
                val i0 = floor(u0)
                val y0 = ballY((i0 + side * 0.5f) / k); val y1 = ballY((i0 + 1f + side * 0.5f) / k)
                val y = lerp(y0, y1, sm(0.25f, 1f, u0 - i0)).coerceIn(court.top + ph / 2f, court.bottom - ph / 2f)
                val x = if (side == 0) lx else rx
                fill(p, 0x90000000.toInt()); c.drawRect(x - pw / 2f + pw * 0.4f, y - ph / 2f + pw * 0.4f, x + pw / 2f + pw * 0.4f, y + ph / 2f + pw * 0.4f, p)
                fill(p, color); c.drawRect(x - pw / 2f, y - ph / 2f, x + pw / 2f, y + ph / 2f, p)
            }
            for (j in 5 downTo 0) {
                val time = t - j * 0.012f / k
                val x = ballX(time); val y = ballY(time); val s = bs * (1f - j * 0.1f) / 2f
                fill(p, fade(color, 1f - j / 6f))
                c.drawRect(x - s, y - s, x + s, y + s, p)
            }
            true
        },
        colors = listOf(col("color", "Color", 0xFFF4FFF4)), blend = R, clip = false,
    )
    fx(
        ModType.SNAKE_GRID, "Snake trail grid", O,
        "A growing snake of squares crawling around the edge.",
        listOf(size("Square size", 0.4f), speed("Laps / loop", 1, 4, 1), amount("Length", 0.6f)),
        draw { c, p ->
            ctx.layer.draw(c, 0f, 0f, null)
            val court = bKCourt(0.12f, 0.12f)
            val want = max(4f, min(court.width(), court.height()) * (0.05f + 0.07f * this.p("size")))
            val nx = max(5, (court.width() / want).roundToInt()); val ny = max(5, (court.height() / want).roundToInt())
            val cw = court.width() / nx; val ch = court.height() / ny
            val total = 2 * (nx - 1) + 2 * (ny - 1)
            fun cellX(k: Int): Int = when {
                k < nx - 1 -> k
                k < nx + ny - 2 -> nx - 1
                k < 2 * nx + ny - 3 -> nx - 1 - (k - (nx + ny - 2))
                else -> 0
            }
            fun cellY(k: Int): Int = when {
                k < nx - 1 -> 0
                k < nx + ny - 2 -> k - (nx - 1)
                k < 2 * nx + ny - 3 -> ny - 1
                else -> ny - 1 - (k - (2 * nx + ny - 3))
            }
            val f = fr(n * t)
            val head = (f * total).toInt() % total
            val base = max(3, total / 10)
            val grow = total * 0.22f * amt
            val eaten = floor(f * 4f).coerceAtMost(3f)
            val len = (base + grow * eaten * (1f - sm(0.8f, 1f, f))).roundToInt().coerceIn(3, total - 2)
            fun sq(k: Int, color: Int, shrink: Float) {
                val x = court.left + cellX(k) * cw; val y = court.top + cellY(k) * ch
                val ix = cw * shrink; val iy = ch * shrink
                fill(p, 0xD0102010.toInt()); c.drawRect(x + ix * 0.3f, y + iy * 0.3f, x + cw - ix * 0.3f, y + ch - iy * 0.3f, p)
                fill(p, color); c.drawRect(x + ix, y + iy, x + cw - ix, y + ch - iy, p)
            }
            // the next snack, a quarter lap ahead
            val apple = ((eaten.toInt() + 1) * total / 4) % total
            sq(apple, col("food"), 0.14f + 0.1f * (0.5f + 0.5f * osc(8)))
            val body = col("color")
            for (j in len - 1 downTo 0) {
                val k = Math.floorMod(head - j, total)
                sq(k, mixRgb(body, 0xFF000000.toInt(), (if (j % 2 == 0) 0f else 0.25f) + 0.3f * j / len), 0.1f)
            }
            val hx = court.left + (cellX(head) + 0.5f) * cw; val hy = court.top + (cellY(head) + 0.5f) * ch
            fill(p, -1)
            val e = min(cw, ch) * 0.16f
            c.drawCircle(hx - e * 1.3f, hy - e, e, p); c.drawCircle(hx + e * 1.3f, hy - e, e, p)
            fill(p, 0xFF000000.toInt()); c.drawCircle(hx - e * 1.3f, hy - e, e * 0.55f, p); c.drawCircle(hx + e * 1.3f, hy - e, e * 0.55f, p)
            true
        },
        colors = listOf(col("color", "Snake", 0xFF5CF26A), col("food", "Snack", 0xFFFF3B52)), blend = R, clip = false,
    )
    fx(
        ModType.PLATFORM_COINS, "Platformer coins row", O,
        "Spinning coins hovering in a row.",
        listOf(n("count", "Coins", 2, 9, 5), size("Coin size", 0.5f), speed("Spins / loop", 1, 6, 2)),
        draw { c, p ->
            ctx.layer.draw(c, 0f, 0f, null)
            val count = i("count")
            val row = max(40f, bounds.width() * 1.15f)
            val step = row / count
            val r = max(3f, step * (0.25f + 0.2f * this.p("size")))
            val baseY = max(bounds.top - r * 0.6f, min(frame.top + r * 1.6f, bounds.top + r))
            val gold = col("color")
            val oval = RectF()
            for (k in 0 until count) {
                val x = bounds.centerX() - row / 2f + (k + 0.5f) * step
                val y = baseY + r * 0.35f * osc(1, k / count.toFloat())
                val turn = cos(TAU * (n * t + k * 0.11f))
                val hw = max(r * 0.12f, r * abs(turn))
                oval.set(x - hw, y - r, x + hw, y + r)
                oval.offset(r * 0.18f, 0f); fill(p, mixRgb(gold, 0xFF4A2400.toInt(), 0.65f)); c.drawOval(oval, p)
                oval.offset(-r * 0.18f, 0f); fill(p, gold); c.drawOval(oval, p)
                stroke(p, mixRgb(gold, 0xFF5A3000.toInt(), 0.5f), max(1f, r * 0.14f)); c.drawOval(oval, p)
                fill(p, mixRgb(gold, -1, 0.65f)); c.drawRect(x - hw * 0.18f, y - r * 0.5f, x + hw * 0.18f, y + r * 0.5f, p)
                // a glint as each coin turns to face us
                val g = sm(0.9f, 1f, turn)
                if (g > 0f) {
                    fill(p, -1); val path = Path()
                    star(path, x - hw * 0.45f, y - r * 0.55f, r * 0.55f * g, 4, 0.18f); c.drawPath(path, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Coin", 0xFFFFC61A)), blend = R, clip = false,
    )
    fx(
        ModType.HEARTS_ROW, "Health hearts row", O,
        "Row of hearts that empty and refill.",
        listOf(n("count", "Hearts", 3, 10, 5), size("Heart size", 0.5f), speed("Refills / loop", 1, 4, 1)),
        draw { c, p ->
            ctx.layer.draw(c, 0f, 0f, null)
            val count = i("count")
            val row = max(48f, bounds.width() * (0.7f + 0.8f * this.p("size")))
            val step = row / count
            val px = max(1f, step * 0.9f / 7f)
            val topY = max(bounds.top - px * 8f, min(frame.top + px, bounds.top))
            // half hearts left: drained one by one, then filled again
            val halves = (count * 2 * (1f - 0.95f * bKTri(n * t))).roundToInt()
            val low = halves <= count * 2 / 3
            val red = col("color")
            for (k in 0 until count) {
                val x = bounds.centerX() - row / 2f + k * step + (step - px * 7f) / 2f
                val jit = if (low) px * (hash(k, step(40), 9) - 0.5f) * 1.6f else 0f
                val y = topY + jit
                fill(p, 0xFF1A0A12.toInt()); p.isAntiAlias = false
                for (j in bKHeart.indices) for (q in 0 until 7) if (bKHeart[j][q] == 'X')
                    c.drawRect(x + (q - 0.6f) * px, y + (j - 0.6f) * px, x + (q + 1.6f) * px, y + (j + 1.6f) * px, p)
                for (j in bKHeart.indices) for (q in 0 until 7) if (bKHeart[j][q] == 'X') {
                    val have = halves - k * 2
                    val full = have >= 2 || (have == 1 && q < 4)
                    p.color = when {
                        !full -> 0xFF4B3A45.toInt()
                        j == 1 && q == 1 -> -1
                        else -> red
                    }
                    c.drawRect(x + q * px, y + j * px, x + (q + 1) * px, y + (j + 1) * px, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Heart", 0xFFF2263F)), blend = R, clip = false,
    )
    fx(
        ModType.XP_ORBS, "Xp orbs", O,
        "Green orbs flying into the element.",
        listOf(n("count", "Orbs", 4, 60, 22), size("Orb size", 0.45f), speed("Flights / loop", 1, 5, 2), seed()),
        draw { c, p ->
            ctx.layer.draw(c, 0f, 0f, null)
            val r0 = max(bounds.width(), bounds.height()) / 2f
            val color = col("color")
            val glow = RadialGradient(0f, 0f, 1f, intArrayOf(-1, color, withA(color, 0)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            val mat = Matrix()
            fun orb(x: Float, y: Float, r: Float, a: Float) {
                mat.setScale(r, r); mat.postTranslate(x, y); glow.setLocalMatrix(mat)
                p.reset(); p.isAntiAlias = true; p.shader = glow; p.alpha = (cl(a) * 255).toInt()
                c.drawCircle(x, y, r, p); p.shader = null
            }
            val base = max(2.5f, r0 * (0.05f + 0.13f * this.p("size")))
            for (k in 0 until i("count")) {
                val q = fr(n * t + hash(k, 1))
                val a0 = TAU * hash(k, 2)
                val far = r0 * (1.25f + 0.9f * hash(k, 3))
                for (j in 3 downTo 0) {
                    val qq = q - j * 0.035f
                    if (qq <= 0f) continue
                    val in_ = 1f - qq * qq
                    val a = a0 + (hash(k, 4) - 0.5f) * 2.4f * qq
                    val d = r0 * 0.15f + far * in_
                    val s = base * (0.7f + 0.6f * hash(k, 5)) * (1f - j * 0.18f) * (0.85f + 0.15f * osc(6, hash(k, 6)))
                    orb(cx + cos(a) * d, cy + sin(a) * d, s, sm(0f, 0.15f, qq) * (1f - sm(0.88f, 1f, qq)) * (1f - j * 0.26f))
                }
            }
            true
        },
        colors = listOf(col("color", "Orb", 0xFF6CFF2E)), blend = R, clip = false, anchor = "Absorb point",
    )
    fx(
        ModType.LOOT_BEAM, "Loot beam", O,
        "A colored light pillar over the element with sparkles.",
        listOf(amount(), size("Beam width", 0.45f), speed("Pulses / loop", 1, 5, 2), seed()),
        draw { c, p ->
            val color = col("color")
            val foot = bounds.bottom - bounds.height() * 0.08f
            val x = bounds.centerX()
            val hw = max(4f, bounds.width() * (0.12f + 0.4f * this.p("size"))) * (1f + 0.08f * osc(sp))
            val top = bounds.top - bounds.height() * 1.6f
            fun beam(half: Float, col0: Int, a: Float) {
                p.reset(); p.isAntiAlias = true
                p.shader = LinearGradient(x - half, 0f, x + half, 0f, intArrayOf(withA(col0, 0), withA(col0, (255 * cl(a)).toInt()), withA(col0, 0)), null, Shader.TileMode.CLAMP)
                // fades to nothing upward in bands, so there is no hard top
                val bands = 14
                val bh = (foot - top) / bands
                for (j in 0 until bands) {
                    p.alpha = (255 * (1f - j / bands.toFloat()) * (1f - j / (bands * 2f))).toInt()
                    c.drawRect(x - half, foot - (j + 1) * bh, x + half, foot - j * bh, p)
                }
                p.shader = null
            }
            p.reset()
            fill(p, withA(color, (160 * amt).toInt()))
            val oval = RectF()
            for (j in 0 until 3) {
                val s = 1.7f - j * 0.4f
                oval.set(x - hw * s, foot - hw * s * 0.28f, x + hw * s, foot + hw * s * 0.28f)
                c.drawOval(oval, p)
            }
            beam(hw * 1.5f, color, 1.35f * amt)
            ctx.layer.draw(c, 0f, 0f, null)
            beam(hw * 0.35f, mixRgb(color, -1, 0.6f), 0.75f * amt)
            val path = Path()
            for (k in 0 until 18) {
                val q = fr(n * t + hash(k, 1))
                val sx = x + (hash(k, 2) - 0.5f) * hw * 3f + hw * 0.2f * osc(2, hash(k, 3))
                val sy = foot - q * (foot - top) * 0.8f
                val a = sm(0f, 0.12f, q) * (1f - sm(0.6f, 1f, q))
                val r = max(2f, bounds.width() * 0.035f) * (0.5f + hash(k, 4))
                fill(p, withA(mixRgb(color, -1, 0.55f * hash(k, 5)), (255 * a).toInt()))
                star(path, sx, sy, r, 4, 0.22f); c.drawPath(path, p)
            }
            true
        },
        colors = listOf(col("color", "Rarity color", 0xFFFF9A1F)), blend = R, clip = false,
    )
    fx(
        ModType.MINIMAP_CORNER, "Minimap corner", O,
        "A small radar map with blips in a corner.",
        listOf(ch("corner", "Corner", 1, "Top left", "Top right", "Bottom left", "Bottom right"), size("Map size", 0.5f), speed("Moves / loop", 1, 4, 1), seed()),
        draw { c, p ->
            ctx.layer.draw(c, 0f, 0f, null)
            val f = frame
            val r = max(10f, min(f.width(), f.height()) * (0.1f + 0.16f * this.p("size")))
            val pad = r + max(2f, r * 0.14f)
            val corner = i("corner")
            val x = if (corner % 2 == 0) f.left + pad else f.right - pad
            val y = if (corner < 2) f.top + pad else f.bottom - pad
            val disk = Path().apply { addCircle(x, y, r, Path.Direction.CW) }
            val land = col("land")
            c.save(); c.clipPath(disk)
            fill(p, withA(land, 225)); c.drawRect(x - r, y - r, x + r, y + r, p)
            // the ground slides by: two tiles of it per travel
            val tile = r * 1.6f
            val off = fr(n * t) * tile
            for (j in -1..1) for (q in -1..1) {
                val ox = x + q * tile; val oy = y + j * tile + off
                fill(p, mixRgb(withA(land, 235), 0xFF000000.toInt(), 0.35f))
                for (b in 0 until 3) c.drawCircle(ox + (hash(b, 1) - 0.5f) * tile, oy + (hash(b, 2) - 0.5f) * tile * 0.5f, r * (0.12f + 0.14f * hash(b, 3)), p)
                stroke(p, 0xC0D8D0B0.toInt(), max(1f, r * 0.07f))
                c.drawLine(ox - tile / 2f, oy + tile * 0.3f, ox + tile / 2f, oy + tile * 0.3f, p)
                c.drawLine(ox + tile * 0.22f, oy - tile / 2f, ox + tile * 0.22f, oy + tile / 2f, p)
            }
            val ping = fr(2 * n * t)
            stroke(p, withA(-1, (160 * (1f - ping)).toInt()), max(1f, r * 0.04f)); c.drawCircle(x, y, r * ping, p)
            for (k in 0 until 5) {
                val a = TAU * (hash(k, 4) + (if (k % 2 == 0) n else -n) * t)
                val bx = x + (hash(k, 5) - 0.5f) * r * 1.1f + cos(a) * r * 0.22f
                val by = y + (hash(k, 6) - 0.5f) * r * 1.1f + sin(a) * r * 0.22f
                fill(p, if (k == 0) 0xFFFFD21F.toInt() else col("enemy"))
                c.drawCircle(bx, by, max(1.5f, r * (0.07f + 0.02f * osc(6, hash(k, 7)))), p)
            }
            c.restore()
            val arrow = Path().apply {
                moveTo(x, y - r * 0.2f); lineTo(x + r * 0.14f, y + r * 0.15f); lineTo(x, y + r * 0.07f); lineTo(x - r * 0.14f, y + r * 0.15f); close()
            }
            c.save(); c.rotate(18f * osc(n), x, y)
            fill(p, -1); c.drawPath(arrow, p); stroke(p, 0xFF000000.toInt(), max(1f, r * 0.025f)); c.drawPath(arrow, p)
            c.restore()
            stroke(p, 0xFF15121C.toInt(), max(2f, r * 0.13f)); c.drawCircle(x, y, r, p)
            stroke(p, 0xFFE8E0C8.toInt(), max(1f, r * 0.045f)); c.drawCircle(x, y, r, p)
            fill(p, 0xFF15121C.toInt()); c.drawCircle(x, y - r, r * 0.17f, p)
            text(c, p, "N", x, y - r, r * 0.24f, -1)
            true
        },
        colors = listOf(col("land", "Ground", 0xFF2F6B45), col("enemy", "Blips", 0xFFFF3B3B)), blend = R, clip = false,
    )
    fx(
        ModType.RADAR_SWEEP_SCREEN, "Radar sweep screen", O,
        "A rotating green sweep with fading echoes.",
        listOf(amount(), speed("Turns / loop", 1, 5, 2), size("Radar size", 0.8f), seed()),
        draw { c, p ->
            ctx.layer.draw(c, 0f, 0f, null)
            val f = frame
            val x = f.centerX(); val y = f.centerY()
            val r = min(f.width(), f.height()) * (0.25f + 0.28f * this.p("size"))
            val color = col("color")
            val a = amt
            val turn = fr(n * t)
            fill(p, withA(mixRgb(color, 0xFF000000.toInt(), 0.82f), (130 * a).toInt())); c.drawCircle(x, y, r, p)
            p.reset(); p.isAntiAlias = true
            p.shader = SweepGradient(x, y, intArrayOf(withA(color, 0), withA(color, 0), withA(color, (200 * a).toInt())), floatArrayOf(0f, 0.6f, 1f))
            c.save(); c.rotate(turn * 360f, x, y); c.drawCircle(x, y, r, p); c.restore()
            p.shader = null
            stroke(p, withA(color, (170 * a).toInt()), max(1f, r * 0.008f))
            for (j in 1..3) c.drawCircle(x, y, r * j / 3f, p)
            c.drawLine(x - r, y, x + r, y, p); c.drawLine(x, y - r, x, y + r, p)
            for (j in 0 until 36) {
                val an = TAU * j / 36f
                val l = if (j % 3 == 0) 0.93f else 0.96f
                c.drawLine(x + cos(an) * r * l, y + sin(an) * r * l, x + cos(an) * r, y + sin(an) * r, p)
            }
            stroke(p, withA(mixRgb(color, -1, 0.5f), (255 * a).toInt()), max(1.5f, r * 0.014f))
            c.drawLine(x, y, x + cos(TAU * turn) * r, y + sin(TAU * turn) * r, p)
            // echoes light up as the sweep passes and fade until it comes back
            for (k in 0 until 9) {
                val pos = hash(k, 1)
                val d = r * (0.2f + 0.72f * sqrt(hash(k, 2)))
                val age = fr(turn - pos)
                val glow = (1f - age) * (1f - age)
                val ex = x + cos(TAU * pos) * d; val ey = y + sin(TAU * pos) * d
                val s = max(2f, r * (0.02f + 0.025f * hash(k, 3)))
                fill(p, withA(color, (90 * glow * a).toInt())); c.drawCircle(ex, ey, s * 2.4f, p)
                fill(p, withA(mixRgb(color, -1, 0.6f), (255 * glow * a).toInt())); c.drawCircle(ex, ey, s, p)
                stroke(p, withA(color, (180 * (1f - age * 3f).coerceAtLeast(0f) * a).toInt()), max(1f, r * 0.006f))
                c.drawCircle(ex, ey, s * (1f + age * 9f), p)
            }
            true
        },
        colors = listOf(col("color", "Radar color", 0xFF35FF6A)), blend = R, clip = false,
    )
    fx(
        ModType.QUEST_BANNER, "Quest complete banner", O,
        "A banner swooping in with sparkles.",
        listOf(size("Banner size", 0.5f), f("height", "Height", 0f, 1f, 0.16f), speed("Times / loop", 1, 3, 1), seed()),
        draw { c, p ->
            ctx.layer.draw(c, 0f, 0f, null)
            val f = frame
            val q = fr(n * t)
            val come = cl(q / 0.14f); val leave = sm(0.86f, 0.98f, q)
            val a = sm(0f, 0.08f, q) * (1f - leave)
            if (a <= 0f) return@draw true
            val bw = f.width() * (0.55f + 0.35f * this.p("size"))
            val bh = bw * 0.2f
            val y = f.top + bh * 0.75f + (f.height() - bh * 1.5f) * this.p("height")
            val x = f.centerX() - f.width() * 0.35f * (1f - easeOutBack(come)) + f.width() * 0.25f * leave
            val tilt = -9f * (1f - easeOutBack(come)) + 6f * leave
            c.save(); c.rotate(tilt, x, y)
            val red = col("color"); val gold = col("trim")
            val path = Path()
            for (side in intArrayOf(-1, 1)) {
                path.reset()
                path.moveTo(x + side * bw * 0.36f, y - bh * 0.22f)
                path.lineTo(x + side * bw * 0.58f, y - bh * 0.22f)
                path.lineTo(x + side * bw * 0.51f, y + bh * 0.2f + bh * 0.06f * osc(3, side * 0.2f))
                path.lineTo(x + side * bw * 0.58f, y + bh * 0.66f)
                path.lineTo(x + side * bw * 0.36f, y + bh * 0.66f)
                path.close()
                fill(p, fade(mixRgb(red, 0xFF000000.toInt(), 0.45f), a)); c.drawPath(path, p)
            }
            val body = RectF(x - bw * 0.43f, y - bh / 2f, x + bw * 0.43f, y + bh / 2f)
            fill(p, fade(red, a)); c.drawRoundRect(body, bh * 0.12f, bh * 0.12f, p)
            stroke(p, fade(gold, a), max(1.5f, bh * 0.07f)); c.drawRoundRect(body, bh * 0.12f, bh * 0.12f, p)
            body.inset(bh * 0.12f, bh * 0.12f)
            stroke(p, fade(gold, a * 0.5f), max(1f, bh * 0.025f)); c.drawRect(body, p)
            // a shine running over the cloth
            val sh = fr(2 * n * t)
            c.save(); c.clipRect(body)
            fill(p, withA(-1, (70 * a).toInt()))
            val sx = body.left - bh + (body.width() + 2f * bh) * sh
            path.reset(); path.moveTo(sx, body.bottom); path.lineTo(sx + bh * 0.5f, body.top); path.lineTo(sx + bh * 0.8f, body.top); path.lineTo(sx + bh * 0.3f, body.bottom); path.close()
            c.drawPath(path, p); c.restore()
            text(c, p, "QUEST COMPLETE", x, y, bw * 0.074f, fade(-1, a), fade(0xFF3A1200.toInt(), a))
            fill(p, fade(gold, a))
            star(path, x, y - bh * 0.55f, bh * 0.3f * (1f + 0.1f * osc(4)), 5, 0.45f); c.drawPath(path, p)
            c.restore()
            for (k in 0 until 16) {
                val tw = fr(3 * n * t + hash(k, 1))
                val s = sin(PIF * tw)
                val sx2 = x + (hash(k, 2) - 0.5f) * bw * 1.25f
                val sy = y + (hash(k, 3) - 0.5f) * bh * 2.4f
                fill(p, fade(mixRgb(gold, -1, hash(k, 4)), a * s))
                star(path, sx2, sy, max(2f, bh * 0.2f) * s, 4, 0.2f); c.drawPath(path, p)
            }
            true
        },
        colors = listOf(col("color", "Banner", 0xFFB02A48), col("trim", "Trim", 0xFFFFD24A)), blend = R, clip = false,
    )
    fx(
        ModType.CAPTURE_CORNERS, "Capture frame corners", O,
        "Corner brackets snapping around the element.",
        listOf(speed("Captures / loop", 1, 4, 2), size("Bracket length", 0.4f), amount("Flash", 0.6f), lineW()),
        draw { c, p ->
            ctx.layer.draw(c, 0f, 0f, null)
            val q = fr(n * t)
            val target = bKCourt(0.07f, 0.07f)
            val snap = easeOutBack(cl(q / 0.22f))
            val grow = 0.45f * (1f - snap) + 0.2f * sm(0.85f, 1f, q)
            val r = RectF(target); r.inset(-target.width() * grow / 2f, -target.height() * grow / 2f)
            val a = min(sm(0f, 0.08f, q), 1f - sm(0.9f, 1f, q)) * 0.75f + 0.25f
            val locked = q in 0.22f..0.85f
            val color = if (locked) col("locked") else col("color")
            val side = min(r.width(), r.height())
            val len = side * (0.12f + 0.22f * this.p("size"))
            val th = max(2f, side * 0.032f)
            val flash = if (q >= 0.3f) 1f - sm(0.3f, 0.45f, q) else 0f
            if (flash > 0f && amt > 0f) { fill(p, withA(-1, (200 * flash * amt).toInt())); c.drawRect(target, p) }
            val path = Path()
            for (k in 0 until 4) {
                val sx = if (k % 2 == 0) 1f else -1f
                val sy = if (k < 2) 1f else -1f
                val x = if (sx > 0) r.left else r.right
                val y = if (sy > 0) r.top else r.bottom
                path.reset(); path.moveTo(x, y + sy * len); path.lineTo(x, y); path.lineTo(x + sx * len, y)
                stroke(p, fade(0xC0000000.toInt(), a), th * 1.9f); p.strokeCap = Paint.Cap.SQUARE; c.drawPath(path, p)
                stroke(p, fade(color, a), th); p.strokeCap = Paint.Cap.SQUARE; c.drawPath(path, p)
                path.reset(); path.moveTo(x + sx * th * 2.2f, y + sy * len * 0.6f); path.lineTo(x + sx * th * 2.2f, y + sy * th * 2.2f); path.lineTo(x + sx * len * 0.6f, y + sy * th * 2.2f)
                stroke(p, fade(color, a * 0.6f), th * 0.4f); c.drawPath(path, p)
            }
            if (locked) {
                fill(p, fade(color, a))
                c.drawCircle(r.centerX(), r.top, th * (1.2f + 0.4f * osc(8)), p)
                stroke(p, fade(color, a), th * 0.6f)
                for (k in 0 until 4) {
                    val an = PIF / 2f * k
                    val x0 = r.centerX() + cos(an) * r.width() / 2f; val y0 = r.centerY() + sin(an) * r.height() / 2f
                    c.drawLine(x0, y0, x0 - cos(an) * th * 2.5f, y0 - sin(an) * th * 2.5f, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Searching", 0xFFFFFFFF), col("locked", "Captured", 0xFFFFD21F)), blend = R, clip = false,
    )
    fx(
        ModType.FACE_SCAN_MESH, "Face scan mesh", O,
        "A triangle mesh with dots that traces the element.",
        listOf(n("cells", "Triangles across", 3, 16, 7), amount(), speed("Scans / loop", 1, 5, 2), seed(), lineW()),
        draw { c, p ->
            ctx.layer.draw(c, 0f, 0f, null)
            val cols = i("cells")
            val sx = max(5f, bounds.width() / cols)
            val sy = sx * 0.87f
            val nx = (bounds.width() / sx).toInt() + 3; val ny = (bounds.height() / sy).toInt() + 3
            val xs = FloatArray(nx * ny); val ys = FloatArray(nx * ny)
            for (j in 0 until ny) for (q in 0 until nx) {
                val k = j * nx + q
                xs[k] = bounds.left + (q - 1 + if (j % 2 == 1) 0.5f else 0f) * sx + (hash(q, j, 1) - 0.5f) * sx * 0.45f + sx * 0.08f * osc(n, hash(q, j, 3))
                ys[k] = bounds.top + (j - 0.5f) * sy + (hash(q, j, 2) - 0.5f) * sy * 0.45f + sy * 0.08f * osc(n, hash(q, j, 4))
            }
            val color = col("color")
            val scan = bounds.top - bounds.height() * 0.2f + bounds.height() * 1.4f * bKTri(n * t)
            val lines = Path()
            for (j in 0 until ny) for (q in 0 until nx) {
                val k = j * nx + q
                if (q + 1 < nx) { lines.moveTo(xs[k], ys[k]); lines.lineTo(xs[k + 1], ys[k + 1]) }
                if (j + 1 < ny) {
                    lines.moveTo(xs[k], ys[k]); lines.lineTo(xs[k + nx], ys[k + nx])
                    val other = q + if (j % 2 == 1) 1 else -1
                    if (other in 0 until nx) { lines.moveTo(xs[k], ys[k]); lines.lineTo(xs[k + nx + other - q], ys[k + nx + other - q]) }
                }
            }
            val save = c.saveLayer(null, null)
            fill(p, withA(mixRgb(color, 0xFF000000.toInt(), 0.75f), (110 * amt).toInt())); c.drawRect(bounds, p)
            stroke(p, withA(color, (190 * amt).toInt()), max(0.8f, sx * 0.045f)); c.drawPath(lines, p)
            val band = bounds.height() * 0.16f
            for (j in 0..3) {
                fill(p, withA(color, (40 * amt).toInt()))
                c.drawRect(bounds.left, scan - band * (j + 1) / 4f, bounds.right, scan + band * (j + 1) / 4f, p)
            }
            for (k in xs.indices) {
                val near = cl(1f - abs(ys[k] - scan) / band)
                fill(p, withA(mixRgb(color, -1, near), (255 * max(amt, near)).toInt()))
                c.drawCircle(xs[k], ys[k], max(1f, sx * (0.07f + 0.1f * near)), p)
            }
            // cut to the element's own shape
            val cut = Paint().apply { blendMode = BlendMode.DST_IN }
            ctx.layer.draw(c, 0f, 0f, cut)
            c.restoreToCount(save)
            stroke(p, withA(-1, (230 * amt).toInt()), max(1f, sx * 0.07f))
            c.drawLine(bounds.left - sx * 0.6f, scan, bounds.right + sx * 0.6f, scan, p)
            true
        },
        colors = listOf(col("color", "Mesh", 0xFF4FF3FF)), blend = R, clip = false,
    )
    fx(
        ModType.DATA_TAGS, "Data tags float", O,
        "Small labels with lines pointing at spots.",
        listOf(n("count", "Tags", 1, 6, 4), size("Label size", 0.5f), speed("Updates / loop", 1, 5, 2), seed()),
        draw { c, p ->
            ctx.layer.draw(c, 0f, 0f, null)
            val count = i("count")
            val color = col("color")
            val th = max(7f, max(bounds.width(), u * 0.3f) * (0.065f + 0.07f * this.p("size")))
            val names = arrayOf("ID", "TEMP", "MOOD", "SYNC", "LVL", "MASS", "SPD", "CUTE")
            val sides = intArrayOf(-1, 1, 1, -1, -1, 1)
            val rows = floatArrayOf(0.12f, 0.24f, 0.78f, 0.9f, 0.5f, 0.52f)
            for (k in 0 until count) {
                val side = sides[k]
                val spotX = bounds.centerX() + side * bounds.width() * (0.08f + 0.2f * hash(k, 1))
                val spotY = bounds.top + bounds.height() * (0.25f + 0.5f * rows[k] + 0.08f * (hash(k, 2) - 0.5f))
                val lw = th * 3.6f
                var x = bounds.centerX() + side * (bounds.width() * 0.45f + lw * 0.35f)
                // a large element: keep the labels on the frame
                if (bounds.width() > frame.width() * 0.6f) x = x.coerceIn(frame.left + lw / 2f + 1f, max(frame.left + lw / 2f + 1f, frame.right - lw / 2f - 1f))
                val y = bounds.top + bounds.height() * rows[k] + th * 0.22f * osc(1, hash(k, 3))
                val q = fr(n * t + k / count.toFloat() * 0.5f)
                val a = 0.35f + 0.65f * min(sm(0f, 0.12f, q), 1f - sm(0.92f, 1f, q))
                val ex = x - side * lw / 2f
                val elbow = ex - side * th * 0.7f
                stroke(p, fade(0xA0000000.toInt(), a), max(2f, th * 0.18f)); c.drawLine(spotX, spotY, elbow, y, p); c.drawLine(elbow, y, ex, y, p)
                stroke(p, fade(color, a), max(1f, th * 0.08f)); c.drawLine(spotX, spotY, elbow, y, p); c.drawLine(elbow, y, ex, y, p)
                val ping = fr(2 * n * t + hash(k, 4))
                stroke(p, fade(color, 1f - ping), max(1f, th * 0.07f)); c.drawCircle(spotX, spotY, th * (0.2f + 0.5f * ping), p)
                fill(p, color); c.drawCircle(spotX, spotY, max(1.5f, th * 0.16f), p)
                val box = RectF(x - lw / 2f, y - th * 0.72f, x + lw / 2f, y + th * 0.72f)
                fill(p, fade(0xD8081420.toInt(), a)); c.drawRect(box, p)
                stroke(p, fade(color, a), max(1f, th * 0.07f)); c.drawRect(box, p)
                fill(p, fade(color, a)); c.drawRect(box.left, box.top, box.left + th * 0.2f, box.bottom, p)
                val value = (hash(k, step(8 * n), 7) * 100).toInt()
                val name = names[(hash(k, 5) * names.size).toInt().coerceAtMost(names.size - 1)]
                text(c, p, "$name $value", x + th * 0.1f, y - th * 0.12f, th * 0.72f, fade(-1, a), mono = true)
                fill(p, fade(color, a))
                c.drawRect(box.left + th * 0.45f, y + th * 0.36f, box.left + th * 0.45f + (lw - th * 0.9f) * (0.15f + 0.85f * value / 100f), y + th * 0.54f, p)
            }
            true
        },
        colors = listOf(col("color", "Lines", 0xFF53E0FF)), blend = R, clip = false,
    )
}
