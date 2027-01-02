package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

private fun GenReg.lensWarp2(
    type: EffectType,
    label: String,
    about: String,
    fn: Gx.(
        x: Float,
        y: Float,
        o: FloatArray,
        k: Float,
        sc: Float,
        ph: Float,
    ) -> Unit,
) {
    fx(
        type, label, EffectGroup.CAMERA, about,
        listOf(
            amount("Strength", 0.6f),
            size("Scale", 0.45f),
            speed("Speed / loop", -4, 4, 1),
            ang("angle", "Angle", 0f),
            f("glow", "Glass sheen", 0f, 1f, 0.25f, com.subspace.stickerlab.data.TrackHint.OPACITY),
        ),
        warp {
            if (amt <= 0f) return@warp null
            val k = amt
            val sc = 0.25f + p("size") * 1.5f
            val ph = sp * t * TAU
            WarpFn { x, y, o ->
                fn(x, y, o, k, sc, ph)
            }
        },
        clip = false,
    )
}

internal fun GenReg.lensMore2Fx() {
    lensWarp2(EffectType.LENS2_JEWEL_FACETS, "Jewel Facets", "Faceted gemstone refraction") { x, y, o, k, sc, ph ->
        val cell = max(rad * 0.28f * sc, 6f)
        val qx = round((x - cx) / cell) * cell + cx
        val qy = round((y - cy) / cell) * cell + cy
        val a = atan2(qy - cy, qx - cx) + ph * 0.2f
        val shift = k * cell * 0.4f
        o[0] = x + cos(a) * shift
        o[1] = y + sin(a) * shift
        o[2] = 1f
        o[3] = k * 0.08f * abs(sin(a * 3f))
    }

    lensWarp2(EffectType.LENS2_DIAMOND_CUT_LENS, "Diamond Cut Lens", "Brilliant-cut radial facets") { x, y, o, k, sc, ph ->
        val dx = x - cx
        val dy = y - cy
        val r = hypot(dx, dy)
        val a = atan2(dy, dx)
        val seg = TAU / 12f
        val fa = round(a / seg) * seg + ph * 0.1f
        val shift = k * rad * 0.12f * sc * (r / max(rad, 1f))
        o[0] = x + cos(fa) * shift
        o[1] = y + sin(fa) * shift
        o[2] = 1f
        o[3] = k * 0.1f * abs(cos(a * 6f))
    }

    lensWarp2(EffectType.LENS2_CRYSTAL_BALL_LENS, "Crystal Ball Lens", "Inverted crystal ball refraction") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad * 0.85f * sc, 1e-4f)
        val dy = (y - cy) / max(rad * 0.85f * sc, 1e-4f)
        val r2 = dx * dx + dy * dy
        if (r2 < 1f) {
            val f = -0.7f * (1f - 0.3f * r2) * (0.9f + 0.1f * sin(ph))
            val tx = cx + dx * f * rad * 0.85f * sc
            val ty = cy + dy * f * rad * 0.85f * sc
            o[0] = x + (tx - x) * k
            o[1] = y + (ty - y) * k
            o[2] = 1f
            o[3] = k * 0.2f * (1f - r2)
        } else {
            o[0] = x
            o[1] = y
            o[2] = 1f
            o[3] = 0f
        }
    }

    lensWarp2(EffectType.LENS2_ICE_BLOCK_LENS, "Ice Block Lens", "Thick irregular ice block") { x, y, o, k, sc, ph ->
        val u = (x - cx) / max(rad * 0.3f * sc, 6f)
        val v = (y - cy) / max(rad * 0.3f * sc, 6f)
        val sx = sin(u * 2.3f + v * 1.7f + ph * 0.3f)
        val sy = cos(v * 2.1f - u * 1.5f + ph * 0.3f)
        o[0] = x + k * rad * 0.08f * sx
        o[1] = y + k * rad * 0.08f * sy
        o[2] = 1f
        o[3] = k * 0.08f * max(sx * sy, 0f)
    }

    lensWarp2(EffectType.LENS2_QUARTZ_LENS, "Quartz Lens", "Birefringent quartz crystal") { x, y, o, k, sc, ph ->
        val d = ((x - cx) * 0.6f + (y - cy) * 0.8f) / max(rad * 0.25f * sc, 5f)
        val s = sin(d * TAU + ph * 0.4f)
        o[0] = x + k * rad * 0.06f * s
        o[1] = y - k * rad * 0.06f * s
        o[2] = 1f
        o[3] = k * 0.06f * abs(s)
    }

    lensWarp2(EffectType.LENS2_TWIRL_CENTER, "Twirl Center", "Smooth central twirl") { x, y, o, k, sc, ph ->
        val dx = x - cx
        val dy = y - cy
        val r = hypot(dx, dy)
        val ang = k * 2.5f * exp(-r / max(rad * 0.6f * sc, 1f)) * (0.85f + 0.15f * sin(ph))
        val c = cos(ang)
        val s = sin(ang)
        o[0] = cx + dx * c - dy * s
        o[1] = cy + dx * s + dy * c
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_TWIRL_PULSE, "Twirl Pulse", "Oscillating back-and-forth twirl") { x, y, o, k, sc, ph ->
        val dx = x - cx
        val dy = y - cy
        val r = hypot(dx, dy)
        val ang = k * 2.2f * sin(ph) * exp(-r / max(rad * 0.7f * sc, 1f))
        val c = cos(ang)
        val s = sin(ang)
        o[0] = cx + dx * c - dy * s
        o[1] = cy + dx * s + dy * c
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_SWIRL_VORTEX, "Swirl Vortex", "Wide swirling vortex lens") { x, y, o, k, sc, ph ->
        val dx = x - cx
        val dy = y - cy
        val r = hypot(dx, dy) / max(rad, 1e-4f)
        val ang = k * (1.8f / (r + 0.35f * sc)) * (0.85f + 0.15f * cos(ph))
        val c = cos(ang)
        val s = sin(ang)
        o[0] = cx + dx * c - dy * s
        o[1] = cy + dx * s + dy * c
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_WHIRLPOOL_LENS, "Whirlpool Lens", "Spinning whirlpool funnel") { x, y, o, k, sc, ph ->
        val dx = x - cx
        val dy = y - cy
        val r = hypot(dx, dy) / max(rad, 1e-4f)
        val ang = k * 3f * exp(-r * 1.5f / sc) + k * 0.3f * sin(ph)
        val c = cos(ang)
        val s = sin(ang)
        val pull = 1f - k * 0.25f * exp(-r * 2f)
        o[0] = cx + (dx * c - dy * s) * pull
        o[1] = cy + (dx * s + dy * c) * pull
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_SPIRAL_GLASS, "Spiral Glass", "Spiral-etched glass disc") { x, y, o, k, sc, ph ->
        val dx = x - cx
        val dy = y - cy
        val r = hypot(dx, dy) / max(rad, 1e-4f)
        val a = atan2(dy, dx)
        val wv = sin(r * 12f / sc + a * 3f - ph)
        val f = 1f + k * 0.12f * wv
        o[0] = cx + dx * f
        o[1] = cy + dy * f
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_WAVE_SIN_H, "Wave Sin H", "Horizontal sine wave lens") { x, y, o, k, sc, ph ->
        val amp = k * rad * 0.1f * sc
        o[0] = x
        o[1] = y + amp * sin((x - cx) / max(rad * 0.25f * sc, 5f) + ph)
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_WAVE_SIN_V, "Wave Sin V", "Vertical sine wave lens") { x, y, o, k, sc, ph ->
        val amp = k * rad * 0.1f * sc
        o[0] = x + amp * sin((y - cy) / max(rad * 0.25f * sc, 5f) + ph)
        o[1] = y
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_WAVE_CROSS, "Wave Cross", "Intersecting sine wave grid") { x, y, o, k, sc, ph ->
        val amp = k * rad * 0.08f * sc
        val freq = 1f / max(rad * 0.25f * sc, 5f)
        o[0] = x + amp * sin((y - cy) * freq + ph)
        o[1] = y + amp * cos((x - cx) * freq - ph)
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_HEAT_SHIMMER_LENS, "Heat Shimmer Lens", "Rising hot-air shimmer") { x, y, o, k, sc, ph ->
        val freq = 1f / max(rad * 0.12f * sc, 4f)
        val s = sin((y - cy) * freq + ph * 2f) * cos((x - cx) * freq * 0.7f)
        o[0] = x + k * rad * 0.05f * s
        o[1] = y + k * rad * 0.02f * s
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_MIRAGE_LENS, "Mirage Lens", "Desert horizon mirage") { x, y, o, k, sc, ph ->
        val dy = (y - cy) / max(rad, 1e-4f)
        val s = sin(dy * 16f / sc + ph) * max(0f, dy + 0.3f)
        o[0] = x + k * rad * 0.08f * s
        o[1] = y + k * rad * 0.04f * abs(s)
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_WATER_SURFACE_LENS, "Water Surface Lens", "Gentle pond surface refraction") { x, y, o, k, sc, ph ->
        val f1 = 1f / max(rad * 0.22f * sc, 5f)
        val dx = sin((x - cx) * f1 + (y - cy) * f1 * 0.6f + ph)
        val dy = cos((y - cy) * f1 - (x - cx) * f1 * 0.5f + ph)
        o[0] = x + k * rad * 0.07f * dx
        o[1] = y + k * rad * 0.07f * dy
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_POOL_CAUSTIC_LENS, "Pool Caustic Lens", "Swimming pool caustic warp") { x, y, o, k, sc, ph ->
        val f1 = 1f / max(rad * 0.18f * sc, 4f)
        val w = sin((x - cx) * f1 + ph) + cos((y - cy) * f1 - ph)
        o[0] = x + k * rad * 0.06f * w
        o[1] = y + k * rad * 0.06f * w
        o[2] = 1f
        o[3] = k * 0.08f * max(w * 0.5f, 0f)
    }

    lensWarp2(EffectType.LENS2_UNDERWATER_BEND, "Underwater Bend", "Deep underwater current warp") { x, y, o, k, sc, ph ->
        val f = 1f / max(rad * 0.35f * sc, 6f)
        o[0] = x + k * rad * 0.1f * sin((y - cy) * f + ph)
        o[1] = y + k * rad * 0.06f * sin((x - cx) * f * 1.3f - ph)
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_JELLY_LENS, "Jelly Lens", "Bouncy gelatinous wobble") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val s = sin(ph)
        o[0] = cx + dx * (1f + k * 0.25f * sc * s * (1f - dy * dy)) * rad
        o[1] = cy + dy * (1f - k * 0.25f * sc * s * (1f - dx * dx)) * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_WOBBLE_GLASS, "Wobble Glass", "Hand-blown wavy window glass") { x, y, o, k, sc, ph ->
        val f = 1f / max(rad * 0.3f * sc, 6f)
        val sx = sin((x - cx) * f + ph) * cos((y - cy) * f * 0.8f)
        val sy = cos((y - cy) * f - ph) * sin((x - cx) * f * 0.8f)
        o[0] = x + k * rad * 0.09f * sx
        o[1] = y + k * rad * 0.09f * sy
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_FUNHOUSE_TALL, "Funhouse Tall", "Tall skinny funhouse mirror") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val s = 0.9f + 0.1f * sin(ph)
        o[0] = cx + dx * (1f + k * 0.55f * sc * s) * rad
        o[1] = cy + dy * (1f - k * 0.25f * sc * s) * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_FUNHOUSE_WIDE, "Funhouse Wide", "Short wide funhouse mirror") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val s = 0.9f + 0.1f * cos(ph)
        o[0] = cx + dx * (1f - k * 0.25f * sc * s) * rad
        o[1] = cy + dy * (1f + k * 0.55f * sc * s) * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_FUNHOUSE_WAVE, "Funhouse Wave", "Wavy vertical funhouse mirror") { x, y, o, k, sc, ph ->
        val dy = (y - cy) / max(rad, 1e-4f)
        val w = 1f + k * 0.4f * sc * sin(dy * 5f + ph)
        o[0] = cx + (x - cx) * w
        o[1] = y
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_FUNHOUSE_PINCH, "Funhouse Pinch", "Strong central pinch") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = hypot(dx, dy)
        val f = 1f + k * 0.7f * sc * exp(-r * 2f) * (0.9f + 0.1f * sin(ph))
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_FUNHOUSE_BULGE, "Funhouse Bulge", "Strong central bulge") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = hypot(dx, dy)
        val f = 1f - k * 0.55f * sc * exp(-r * 2f) * (0.9f + 0.1f * cos(ph))
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_TILT_TOP, "Tilt Top", "Top-tilted perspective lens") { x, y, o, k, sc, ph ->
        val dy = (y - cy) / max(rad, 1e-4f)
        val f = max(1f + k * 0.4f * sc * dy * (0.9f + 0.1f * sin(ph)), 0.3f)
        o[0] = cx + (x - cx) / f
        o[1] = y
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_TILT_BOT, "Tilt Bottom", "Bottom-tilted perspective lens") { x, y, o, k, sc, ph ->
        val dy = (y - cy) / max(rad, 1e-4f)
        val f = max(1f - k * 0.4f * sc * dy * (0.9f + 0.1f * cos(ph)), 0.3f)
        o[0] = cx + (x - cx) / f
        o[1] = y
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_TILT_LEFT, "Tilt Left", "Left-tilted perspective lens") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val f = max(1f + k * 0.4f * sc * dx * (0.9f + 0.1f * sin(ph)), 0.3f)
        o[0] = x
        o[1] = cy + (y - cy) / f
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_TILT_RIGHT, "Tilt Right", "Right-tilted perspective lens") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val f = max(1f - k * 0.4f * sc * dx * (0.9f + 0.1f * cos(ph)), 0.3f)
        o[0] = x
        o[1] = cy + (y - cy) / f
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_DUTCH_LENS, "Dutch Lens", "Tilted horizon lens roll") { x, y, o, k, sc, ph ->
        val dx = x - cx
        val dy = y - cy
        val ang = k * 0.45f * sc * (0.85f + 0.15f * sin(ph))
        val c = cos(ang)
        val s = sin(ang)
        o[0] = cx + dx * c - dy * s
        o[1] = cy + dx * s + dy * c
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_KEYSTONE_H, "Keystone H", "Horizontal keystone correction") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val f = max(1f + k * 0.45f * sc * dx * (0.9f + 0.1f * sin(ph)), 0.3f)
        o[0] = cx + dx * f * rad
        o[1] = cy + (y - cy) / f
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_KEYSTONE_V, "Keystone V", "Vertical keystone correction") { x, y, o, k, sc, ph ->
        val dy = (y - cy) / max(rad, 1e-4f)
        val f = max(1f + k * 0.45f * sc * dy * (0.9f + 0.1f * cos(ph)), 0.3f)
        o[0] = cx + (x - cx) / f
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_TRAPEZOID_LENS, "Trapezoid Lens", "Trapezoidal perspective warp") { x, y, o, k, sc, ph ->
        val dy = (y - cy) / max(rad, 1e-4f)
        val f = max(1f - k * 0.5f * sc * dy * (0.9f + 0.1f * sin(ph)), 0.25f)
        o[0] = cx + (x - cx) * f
        o[1] = y
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_PERSPECTIVE_FLOOR, "Perspective Floor", "Receding floor plane") { x, y, o, k, sc, ph ->
        val dy = (y - cy) / max(rad, 1e-4f)
        val z = max(1f + k * 0.7f * sc * (0.5f - dy) * (0.9f + 0.1f * sin(ph)), 0.25f)
        o[0] = cx + (x - cx) * z
        o[1] = cy + (y - cy) * z
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_PERSPECTIVE_CEIL, "Perspective Ceiling", "Receding ceiling plane") { x, y, o, k, sc, ph ->
        val dy = (y - cy) / max(rad, 1e-4f)
        val z = max(1f + k * 0.7f * sc * (0.5f + dy) * (0.9f + 0.1f * cos(ph)), 0.25f)
        o[0] = cx + (x - cx) * z
        o[1] = cy + (y - cy) * z
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_FLY_EYE_HEX, "Fly Eye Hex", "Hexagonal insect compound eye") { x, y, o, k, sc, ph ->
        val cell = max(rad * 0.24f * sc, 6f)
        val row = round((y - cy) / cell)
        val shift = if ((row.toInt() and 1) == 1) 0.5f else 0f
        val gx = (x - cx) / cell + shift
        val gy = (y - cy) / cell
        val fx = gx - round(gx)
        val fy = gy - round(gy)
        o[0] = x - k * fx * cell * 0.6f * (0.9f + 0.1f * sin(ph))
        o[1] = y - k * fy * cell * 0.6f
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_FLY_EYE_GRID, "Fly Eye Grid", "Square grid compound eye") { x, y, o, k, sc, ph ->
        val cell = max(rad * 0.24f * sc, 6f)
        val fx = (x - cx) / cell - round((x - cx) / cell)
        val fy = (y - cy) / cell - round((y - cy) / cell)
        o[0] = x - k * fx * cell * 0.65f * (0.9f + 0.1f * cos(ph))
        o[1] = y - k * fy * cell * 0.65f
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_COMPOUND_LENS, "Compound Lens", "Multi-lens array") { x, y, o, k, sc, ph ->
        val cell = max(rad * 0.35f * sc, 8f)
        val fx = (x - cx) / cell - round((x - cx) / cell)
        val fy = (y - cy) / cell - round((y - cy) / cell)
        val r2 = fx * fx + fy * fy
        o[0] = x - k * fx * cell * (0.5f + 0.3f * r2) * (0.9f + 0.1f * sin(ph))
        o[1] = y - k * fy * cell * (0.5f + 0.3f * r2)
        o[2] = 1f
        o[3] = k * 0.08f * max(0f, 1f - r2 * 4f)
    }

    lensWarp2(EffectType.LENS2_MOSAIC_LENS, "Mosaic Lens", "Refractive mosaic tiles") { x, y, o, k, sc, ph ->
        val cell = max(rad * 0.2f * sc, 5f)
        val ix = floor((x - cx) / cell)
        val iy = floor((y - cy) / cell)
        val h = sin(ix * 12.9898f + iy * 78.233f + ph * 0.2f)
        o[0] = x + k * cell * 0.4f * h
        o[1] = y + k * cell * 0.4f * cos(ix * 39.346f + iy * 11.135f)
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_GLASS_BLOCKS_LENS, "Glass Blocks Lens", "Architectural glass block wall") { x, y, o, k, sc, ph ->
        val cell = max(rad * 0.3f * sc, 8f)
        val fx = ((x - cx) / cell - round((x - cx) / cell)) * 2f
        val fy = ((y - cy) / cell - round((y - cy) / cell)) * 2f
        val edge = max(abs(fx), abs(fy))
        val f = 1f - k * 0.55f * (1f - edge * edge) * (0.9f + 0.1f * sin(ph))
        o[0] = x + fx * (f - 1f) * cell * 0.4f
        o[1] = y + fy * (f - 1f) * cell * 0.4f
        o[2] = 1f
        o[3] = k * 0.1f * max(0f, edge - 0.7f) * 3f
    }

    lensWarp2(EffectType.LENS2_PEBBLE_GLASS, "Pebble Glass", "Bumpy pebble privacy glass") { x, y, o, k, sc, ph ->
        val f = 1f / max(rad * 0.12f * sc, 4f)
        val dx = sin((x - cx) * f) * cos((y - cy) * f + ph * 0.3f)
        val dy = cos((x - cx) * f) * sin((y - cy) * f - ph * 0.3f)
        o[0] = x + k * rad * 0.06f * dx
        o[1] = y + k * rad * 0.06f * dy
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_HAMMERED_GLASS, "Hammered Glass", "Dimpled hammered glass") { x, y, o, k, sc, ph ->
        val f = 1f / max(rad * 0.15f * sc, 4f)
        val d1 = sin((x - cx) * f + (y - cy) * f * 0.5f + ph * 0.2f)
        val d2 = sin((x - cx) * f * 0.5f - (y - cy) * f - ph * 0.2f)
        o[0] = x + k * rad * 0.05f * d1
        o[1] = y + k * rad * 0.05f * d2
        o[2] = 1f
        o[3] = k * 0.06f * max(d1 * d2, 0f)
    }

    lensWarp2(EffectType.LENS2_FROSTED_REFRACT, "Frosted Refract", "Fine frosted glass scatter") { x, y, o, k, sc, ph ->
        val h1 = sin(x * 1.7f + y * 2.3f + ph * 0.1f)
        val h2 = cos(x * 2.9f - y * 1.3f - ph * 0.1f)
        val r = k * rad * 0.03f * sc
        o[0] = x + r * h1
        o[1] = y + r * h2
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_CRACKED_LENS, "Cracked Lens", "Radial cracked glass") { x, y, o, k, sc, ph ->
        val dx = x - cx
        val dy = y - cy
        val a = atan2(dy, dx)
        val seg = floor(a * 4f / PI.toFloat())
        val shift = k * rad * 0.07f * sc * sin(seg * 17.3f + ph * 0.1f)
        o[0] = x + cos(seg) * shift
        o[1] = y + sin(seg) * shift
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_SHATTER_GLASS, "Shatter Glass", "Shattered glass shards") { x, y, o, k, sc, ph ->
        val cell = max(rad * 0.25f * sc, 6f)
        val ix = floor((x - cx) / cell)
        val iy = floor((y - cy) / cell)
        val ang = sin(ix * 23.1f + iy * 41.7f) * TAU + ph * 0.15f
        val d = k * cell * 0.35f
        o[0] = x + cos(ang) * d
        o[1] = y + sin(ang) * d
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_DOUBLE_VISION_LENS, "Double Vision Lens", "Offset double-image lens") { x, y, o, k, sc, ph ->
        val s = if (((x + y).toInt() and 1) == 0) 1f else -1f
        val d = k * rad * 0.08f * sc * (0.85f + 0.15f * sin(ph))
        o[0] = x + s * d
        o[1] = y + s * d * 0.4f
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_GHOST_GLASS, "Ghost Glass", "Drifting double-pane reflection") { x, y, o, k, sc, ph ->
        val d = k * rad * 0.1f * sc * sin(ph)
        o[0] = x + d
        o[1] = y + k * rad * 0.04f * cos(ph)
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_ECHO_LENS, "Echo Lens", "Concentric radial echo") { x, y, o, k, sc, ph ->
        val dx = x - cx
        val dy = y - cy
        val r = hypot(dx, dy)
        val ring = sin(r / max(rad * 0.15f * sc, 4f) - ph)
        o[0] = cx + dx * (1f + k * 0.1f * ring)
        o[1] = cy + dy * (1f + k * 0.1f * ring)
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_ZOETROPE_LENS, "Zoetrope Lens", "Spinning slit-shutter lens") { x, y, o, k, sc, ph ->
        val dx = x - cx
        val dy = y - cy
        val a = atan2(dy, dx)
        val slit = sin(a * round(8f * sc) - ph * 2f)
        val f = 1f + k * 0.15f * slit
        o[0] = cx + dx * f
        o[1] = cy + dy * f
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp2(EffectType.LENS2_CRT_BULGE_LENS, "CRT Bulge Lens", "Retro curved CRT glass") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r2 = dx * dx + dy * dy
        val f = 1f + k * 0.3f * sc * r2 * (0.95f + 0.05f * sin(ph))
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = k * 0.06f * max(0f, 1f - r2)
    }
}
