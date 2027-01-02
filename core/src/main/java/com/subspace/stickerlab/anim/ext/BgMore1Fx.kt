package com.subspace.stickerlab.anim

import android.graphics.Path
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * 25 Geometric, Grid, Optical & Retro Background Effects (ext/BgMore1Fx.kt).
 * All seamlessly loop over t in 0..1 and scale with frame dimensions.
 */

internal fun GenReg.bgMore1Fx() {
    val B = EffectGroup.BACKGROUND
    /** The names of the colors of the ones made of lines ([linesBg]). */
    val LINES = listOf("Color 1", "Color 2", "Accent")

    fun bgField(
        type: EffectType, label: String, about: String,
        c1: Long, c2: Long, c3: Long = 0xFF000000,
        fn: Gx.(Float, Float) -> Int,
    ) = fx(
        type, label, B, about,
        listOf(amount("Strength", 1f), size(), speed("Speed / loop", -4, 4, 1)),
        field(160) { if (amt <= 0f) null else FieldFn { x, y -> fade(fn(x, y), amt) } },
        colors = listOf(col("c1", "Color 1", c1), col("c2", "Color 2", c2), col("c3", "Accent", c3)),
        blend = ModBlend.OVER, clip = false,
    )

    linesBg(EffectType.BG_CYBER_GRID, "Cyber perspective grid", "A glowing neon perspective grid scrolling into the horizon.", 0xFF0D0824, 0xFF00F5D4, 0xFFFF2E93, LINES) { x, y, lp ->
        val ny = (y - h * 0.35f) / max(1f, h * 0.65f)
        if (ny <= 0.02f) mix(col("c1"), col("c3"), cl(1f + ny * 2f) * 0.45f) else {
            val z = 1f / ny; val gx = (x - w * 0.5f) / max(1f, w * 0.5f) * z * (1f + p("size") * 2f)
            val gz = z * (1.5f + p("size") * 2f) - sp * t * 2f
            val line = max(lp.cover(gx, gz, 0.06f, 0.01f), lp.cover(gz, gx, 0.06f, 0.01f)) * cl(ny * 1.6f)
            mix(col("c1"), col("c2"), line)
        }
    }

    linesBg(EffectType.BG_SUNBURST_RETRO, "Retro sunburst", "Rotating vintage sunburst rays radiating from the center.", 0xFFFFD166, 0xFFEF476F, 0xFF073B4C, LINES, patterns = false) { x, y, lp ->
        val rays = (6 + (p("size") * 18f).toInt())
        // (on by whole rays, so that it closes)
        val q = atan2(y - cy, x - cx) / TAU * rays + sp * t * (rays / 2)
        val at = 1f - cl(0.5f * lp.w)
        val s = sm(at - 0.02f, at + 0.02f, abs(fr(q) - 0.5f) * 2f)
        mix(col("c1"), col("c2"), s)
    }

    bgField(EffectType.BG_ISOMETRIC_CUBES, "Isometric cubes", "A tiling field of shaded 3D isometric cubes pulsing in color.", 0xFF2B2D42, 0xFF8D99AE, 0xFFEDF2F4) { x, y ->
        val sc = max(12f, (0.06f + p("size") * 0.14f) * min(w, h))
        val u = x / sc; val v = y / (sc * 0.866f)
        val row = floor(v).toInt()
        val fu = fr(u + (if (row % 2 == 0) 0f else 0.5f)); val fv = fr(v)
        val pulse = 0.5f + 0.5f * sin(TAU * (sp * t + row * 0.15f))
        when {
            fv < 0.35f -> mix(col("c3"), col("c2"), 0.2f * pulse)
            fu < 0.5f -> col("c2")
            else -> col("c1")
        }
    }

    linesBg(EffectType.BG_HEX_HONEYCOMB, "Hexagon honeycomb", "Glowing honeycomb cells rippling with golden light.", 0xFF1A1408, 0xFFFFB703, 0xFFFB8500, LINES, patterns = false) { x, y, lp ->
        val sc = max(10f, (0.05f + p("size") * 0.12f) * min(w, h))
        val gx = x / sc; val gy = y / (sc * 0.866f)
        val r = floor(gy).toInt(); val fx = fr(gx + if (r % 2 == 0) 0f else 0.5f) - 0.5f; val fy = fr(gy) - 0.5f
        val d = max(abs(fx), abs(fy) * 0.866f + abs(fx) * 0.5f)
        val wv = 0.5f + 0.5f * sin(TAU * (sp * t - (gx + gy) * 0.12f))
        mix(col("c1"), mix(col("c2"), col("c3"), wv), sm(0.5f - 0.04f * lp.w, 0.5f - 0.12f * lp.w, d))
    }

    bgField(EffectType.BG_CHECKER_WARP, "Warped checkerboard", "A classic checkerboard waving and rippling smoothly.", 0xFF14141C, 0xFFF8F9FA) { x, y ->
        val sc = max(10f, (0.05f + p("size") * 0.14f) * min(w, h))
        val wx = x + sin(TAU * (y / (sc * 3f) + sp * t)) * sc * 0.45f
        val wy = y + cos(TAU * (x / (sc * 3f) - sp * t)) * sc * 0.45f
        val on = (floor(wx / sc).toInt() + floor(wy / sc).toInt()) and 1
        if (on == 0) col("c1") else col("c2")
    }

    bgField(EffectType.BG_TUNNEL_RINGS, "Hypnotic tunnel rings", "Concentric rings zooming endlessly toward the viewer.", 0xFF10002B, 0xFF7B2CBF, 0xFFE0AAFF) { x, y ->
        val r = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / max(1f, min(w, h) * 0.5f)
        val sc = 3f + p("size") * 6f
        val q = fr(r * sc - sp * t)
        mix(col("c1"), mix(col("c2"), col("c3"), q), sm(0.2f, 0.5f, q) * sm(0.8f, 0.5f, q))
    }

    bgField(EffectType.BG_POLKA_BOUNCE, "Bouncing polka dots", "Playful polka dots growing and shrinking in a staggered grid.", 0xFFFFE5EC, 0xFFFF4D6D, 0xFFFFB3C1) { x, y ->
        val sc = max(10f, (0.06f + p("size") * 0.14f) * min(w, h))
        val ix = floor(x / sc).toInt(); val iy = floor(y / sc).toInt()
        val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc) - 0.5f
        val r = 0.22f + 0.18f * sin(TAU * (sp * t + (ix + iy) * 0.2f))
        mix(col("c1"), if ((ix + iy) % 2 == 0) col("c2") else col("c3"), sm(r + 0.05f, r - 0.05f, sqrt(fx * fx + fy * fy)))
    }

    linesBg(EffectType.BG_DIAGONAL_BARBER, "Diagonal barber stripes", "Crisp diagonal candy stripes scrolling continuously.", 0xFFFFFFFF, 0xFFE63946, 0xFF1D3557, LINES) { x, y, lp ->
        val sc = max(10f, (0.05f + p("size") * 0.15f) * min(w, h))
        val k = lp.stripes(fr((x + y) / sc - sp * t), (x - y) / sc, 0.33f, 0.66f)
        mix(col("c1"), if (k >= 0f) col("c2") else col("c3"), abs(k))
    }

    linesBg(EffectType.BG_ZIGZAG_CHEVRON, "Chevron zigzags", "Bold chevron zigzag bands scrolling vertically.", 0xFF264653, 0xFF2A9D8F, 0xFFE9C46A, LINES) { x, y, lp ->
        val sc = max(10f, (0.06f + p("size") * 0.14f) * min(w, h))
        val zig = abs(fr(x / (sc * 2f)) - 0.5f) * 2f * sc
        val q = fr((y + zig) / sc - sp * t)
        mix(col("c1"), mix(col("c2"), col("c3"), sm(0.5f, 1f, q)), abs(lp.stripes(q, x / (sc * 2f), 0.5f, 1f)))
    }

    linesBg(EffectType.BG_BRICK_MASONRY, "Masonry brick wall", "Staggered brick wall with subtle mortar lines and color variation.", 0xFF9B2226, 0xFFAE2012, 0xFFE9D8A6, LINES, patterns = false) { x, y, lp ->
        val bh = max(8f, (0.04f + p("size") * 0.1f) * min(w, h)); val bw = bh * 2f
        val row = floor(y / bh).toInt()
        val fx = fr(x / bw + if (row % 2 == 0) 0f else 0.5f); val fy = fr(y / bh)
        val mortar = fx < 0.06f * lp.w || fy < 0.12f * lp.w
        if (mortar) col("c3") else mix(col("c1"), col("c2"), hash(floor(x / bw).toInt(), row))
    }

    linesBg(EffectType.BG_DIAMOND_ARGYLE, "Argyle diamonds", "Classic argyle diamond pattern with crossed stitch lines.", 0xFF1D3557, 0xFF457B9D, 0xFFF1FAEE, LINES, patterns = false) { x, y, lp ->
        val sc = max(14f, (0.07f + p("size") * 0.15f) * min(w, h))
        val u = fr((x + y) / sc - sp * t) - 0.5f; val v = fr((x - y) / sc) - 0.5f
        val stitch = abs(abs(u) - abs(v)) < 0.05f * lp.w
        if (stitch) col("c3") else if (u * v > 0f) col("c1") else col("c2")
    }

    bgField(EffectType.BG_PLASMA_WAVES, "Liquid plasma waves", "Smooth retro demoscene sine-wave plasma.", 0xFF3A0CA3, 0xFFF72585, 0xFF4CC9F0) { x, y ->
        val nx = x / max(1f, w.toFloat()) * (3f + p("size") * 5f); val ny = y / max(1f, h.toFloat()) * (3f + p("size") * 5f)
        val v = (sin(nx + TAU * sp * t) + sin(ny - TAU * sp * t) + sin((nx + ny) * 0.7f + TAU * sp * t)) / 3f * 0.5f + 0.5f
        if (v < 0.5f) mix(col("c1"), col("c2"), v * 2f) else mix(col("c2"), col("c3"), (v - 0.5f) * 2f)
    }

    linesBg(EffectType.BG_VORONOI_CELLS, "Voronoi stained cells", "Glowing cellular Voronoi mosaic shifting smoothly.", 0xFF03045E, 0xFF0077B6, 0xFF90E0EF, LINES, patterns = false) { x, y, lp ->
        val sc = max(14f, (0.07f + p("size") * 0.14f) * min(w, h))
        val (f1, f2) = vor(x / sc, y / sc, 1f)
        val edge = lp.edge(0.08f, 0.01f, f2 - f1)
        mix(mix(col("c1"), col("c2"), cl(f1)), col("c3"), edge)
    }

    linesBg(EffectType.BG_SPIRAL_HYPNOSIS, "Hypnotic spiral", "A spinning logarithmic spiral pulling inward.", 0xFF000000, 0xFFFFFFFF, 0xFFFF006E, LINES) { x, y, lp ->
        val dx = x - cx; val dy = y - cy
        val r = sqrt(dx * dx + dy * dy) / max(1f, min(w, h) * 0.2f)
        val a = atan2(dy, dx) / TAU
        val q = fr(a * 4f + r * (1f + p("size") * 2f) - sp * t)
        mix(col("c1"), mix(col("c2"), col("c3"), sm(0.5f, 1f, q)), abs(lp.stripes(q, r, 0.5f, 1f)))
    }

    linesBg(EffectType.BG_CRT_SCAN_GRID, "CRT phosphor grid", "Retro RGB CRT subpixel phosphor mask with rolling scanline.", 0xFF0A0C10, 0xFF00FF9F, 0xFF00B8FF, LINES, patterns = false) { x, y, lp ->
        val roll = exp(-((fr(y / max(1f, h.toFloat()) - sp * t) - 0.5f) / 0.12f).let { it * it })
        val scan = if (((y / lp.w).toInt() % 3) == 0) 0.4f else 1f
        mix(col("c1"), mix(col("c2"), col("c3"), roll), scan * (0.25f + 0.75f * roll))
    }

    bgField(EffectType.BG_MATRIX_GLYPHS, "Digital rain columns", "Glowing green digital code columns falling down the screen.", 0xFF020B04, 0xFF00FF41, 0xFFADFF2F) { x, y ->
        val cw = max(6f, (0.025f + p("size") * 0.04f) * min(w, h))
        val colIdx = floor(x / cw).toInt()
        val spd = 1 + (colIdx % 3)
        val ph = fr(y / max(1f, h.toFloat()) - sp * spd * t + hash(colIdx, 1))
        val head = exp(-((ph - 0.9f) / 0.08f).let { it * it })
        val tail = ph * ph * (if (fr(x / cw) > 0.25f) 1f else 0.2f)
        mix(col("c1"), mix(col("c2"), col("c3"), head), cl(tail * 0.8f + head))
    }

    bgField(EffectType.BG_CIRCUIT_TRACES, "PCB circuit traces", "Glowing electronic circuit board traces pulsing with data.", 0xFF071E12, 0xFF1B4332, 0xFF52B788) { x, y ->
        val sc = max(12f, (0.06f + p("size") * 0.12f) * min(w, h))
        val fx = fr(x / sc); val fy = fr(y / sc)
        val trace = sm(0.08f, 0.02f, min(abs(fx - 0.5f), abs(fy - 0.5f)))
        val pulse = 0.5f + 0.5f * sin(TAU * (sp * t - (x + y) / (sc * 4f)))
        mix(col("c1"), mix(col("c2"), col("c3"), pulse), trace)
    }

    bgField(EffectType.BG_MEMPHIS_POP, "90s Memphis pop", "Playful 90s geometric confetti dots and squiggles.", 0xFFFFF3B0, 0xFF335C67, 0xFFE09F3E) { x, y ->
        val sc = max(16f, (0.08f + p("size") * 0.14f) * min(w, h))
        val ix = floor(x / sc).toInt(); val iy = floor(y / sc).toInt()
        val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc) - 0.5f
        val h0 = hash(ix, iy)
        val d = if ((ix + iy) % 2 == 0) sqrt(fx * fx + fy * fy) else max(abs(fx), abs(fy))
        val r = 0.22f + 0.08f * sin(TAU * (sp * t + h0))
        mix(col("c1"), if (h0 > 0.5f) col("c2") else col("c3"), sm(r + 0.05f, r - 0.05f, d))
    }

    bgField(EffectType.BG_TERRAZZO_CHIPS, "Terrazzo stone chips", "Speckled architectural terrazzo tile with colorful stone chips.", 0xFFF4F1DE, 0xFFE07A5F, 0xFF3D405B) { x, y ->
        val sc = max(10f, (0.05f + p("size") * 0.1f) * min(w, h))
        val (f1, _) = vor(x / sc, y / sc, 1f)
        val h0 = hash(floor(x / sc).toInt(), floor(y / sc).toInt())
        if (f1 < 0.28f) (if (h0 > 0.5f) col("c2") else col("c3")) else col("c1")
    }

    linesBg(EffectType.BG_STAINED_SHARDS, "Stained glass shards", "Richly colored stained-glass shards with dark lead seams.", 0xFF141418, 0xFFFF006E, 0xFF3A86FF, LINES, patterns = false) { x, y, lp ->
        val sc = max(16f, (0.08f + p("size") * 0.16f) * min(w, h))
        val (f1, f2) = vor(x / sc, y / sc, 1f)
        val lead = lp.edge(0.07f, 0.02f, f2 - f1)
        val hue = fr(f1 * 0.6f + sp * t)
        mix(fromHsv(hue, 0.75f, 0.9f, 255), col("c1"), lead)
    }

    bgField(EffectType.BG_WAVE_RIBBONS, "Flowing wave ribbons", "Smooth layered sine-wave ribbons undulating across the frame.", 0xFF1A1B2E, 0xFF4EA8DE, 0xFF80FFDB) { x, y ->
        val ny = y / max(1f, h.toFloat())
        val w1 = 0.5f + 0.22f * sin(TAU * (x / max(1f, w.toFloat()) * (1f + p("size") * 2f) - sp * t))
        val w2 = 0.5f + 0.22f * cos(TAU * (x / max(1f, w.toFloat()) * (1.5f + p("size") * 2f) + sp * t))
        when {
            ny > w1 -> col("c2")
            ny > w2 -> col("c3")
            else -> col("c1")
        }
    }

    linesBg(EffectType.BG_CONCENTRIC_SQUARES, "Concentric squares", "Nested neon squares pulsing outward from the center.", 0xFF0B090A, 0xFFE5383B, 0xFFF5F3F4, LINES) { x, y, lp ->
        val d = max(abs(x - cx), abs(y - cy)) / max(1f, min(w, h) * 0.5f)
        val n = 3f + p("size") * 6f
        val u = d * n - sp * t; val q = fr(u)
        // (along a side, from its middle on)
        val v = (if (abs(x - cx) > abs(y - cy)) y - cy else x - cx) / max(1f, min(w, h) * 0.5f) * n
        mix(col("c1"), mix(col("c2"), col("c3"), q), lp.cover(u, v, 0.35f, 0.1f))
    }

    bgField(EffectType.BG_KALEIDO_PETALS, "Kaleidoscope petals", "Symmetric blooming mandala petals rotating smoothly.", 0xFF240046, 0xFFFF9E00, 0xFFFF006E) { x, y ->
        val dx = x - cx; val dy = y - cy
        val r = sqrt(dx * dx + dy * dy) / max(1f, min(w, h) * 0.5f)
        val a = atan2(dy, dx) / TAU + sp * t * 0.25f
        val pet = 0.5f + 0.5f * cos(TAU * a * 8f) * sin(r * kotlin.math.PI.toFloat() * (2f + p("size") * 4f))
        mix(col("c1"), mix(col("c2"), col("c3"), r), cl(pet))
    }

    bgField(EffectType.BG_DOT_MATRIX_WAVE, "Dot matrix wave", "A clean dot-matrix grid with a diagonal brightness wave.", 0xFF11131A, 0xFF3DE0FF, 0xFFFFFFFF) { x, y ->
        val sc = max(8f, (0.04f + p("size") * 0.08f) * min(w, h))
        val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc) - 0.5f
        val wv = 0.5f + 0.5f * sin(TAU * (sp * t - (x + y) / max(1f, w.toFloat())))
        val r = 0.14f + 0.28f * wv
        mix(col("c1"), mix(col("c2"), col("c3"), wv), sm(r + 0.06f, r - 0.06f, sqrt(fx * fx + fy * fy)))
    }

    linesBg(EffectType.BG_NEON_LASER_GRID, "Neon laser lattice", "Crisp intersecting diagonal laser beams pulsing in sync.", 0xFF090814, 0xFF00F5D4, 0xFF9B5DE5, LINES) { x, y, lp ->
        val sc = max(14f, (0.07f + p("size") * 0.14f) * min(w, h))
        val u = (x + y) / sc - sp * t; val v = (x - y) / sc + sp * t
        val l1 = lp.cover(u, v, 0.08f, 0.01f)
        val l2 = lp.cover(v, u, 0.08f, 0.01f)
        mix(col("c1"), mix(col("c2"), col("c3"), l2), max(l1, l2))
    }
}

internal fun vnoise(x: Float, y: Float): Float { val v = kotlin.math.sin(x * 12.9898f + y * 78.233f) * 43758.5453f; return v - kotlin.math.floor(v) }
internal fun vnoise(x: Float, y: Float, z: Int): Float = vnoise(x + z * 13.7f, y - z * 7.3f)
