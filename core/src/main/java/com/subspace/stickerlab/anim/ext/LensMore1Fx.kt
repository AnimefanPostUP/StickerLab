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
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

private fun GenReg.lensWarp(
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

internal fun GenReg.lensMore1Fx() {
    lensWarp(EffectType.LENS2_FISHEYE_ULTRA, "Fisheye Ultra", "Extreme wide-angle fisheye dome") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = hypot(dx, dy)
        val pwr = 1f + k * (1.2f + 0.2f * sin(ph)) * sc
        val rn = r.pow(pwr)
        val f = if (r > 1e-4f) rn / r else 1f
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_FISHEYE_SOFT, "Fisheye Soft", "Gentle spherical fisheye curve") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r2 = dx * dx + dy * dy
        val f = 1f + k * 0.45f * sc * r2 * (1f + 0.15f * sin(ph))
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_FISHEYE_PULSE, "Fisheye Pulse", "Breathing fisheye magnification") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = hypot(dx, dy)
        val s = 0.5f + 0.5f * sin(ph)
        val f = if (r > 1e-4f) (r.pow(1f + k * sc * s) / r) else 1f
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_BARREL_WIDE, "Barrel Wide", "Outward barrel lens distortion") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r2 = dx * dx + dy * dy
        val f = 1f - k * 0.35f * sc * r2 * (0.85f + 0.15f * cos(ph))
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_PINCUSHION_TIGHT, "Pincushion Tight", "Inward pincushion lens pull") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r2 = dx * dx + dy * dy
        val f = 1f + k * 0.55f * sc * r2 * (0.85f + 0.15f * sin(ph))
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_MUSTACHE_WARP, "Mustache Warp", "Combined barrel center and pincushion edges") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r2 = dx * dx + dy * dy
        val f = 1f + k * sc * (-0.4f * r2 + 0.35f * r2 * r2) * (0.9f + 0.1f * sin(ph))
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_ANAMORPHIC_H, "Anamorphic H", "Horizontal cinema squeeze") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val sx = 1f + k * 0.5f * sc * (0.8f + 0.2f * sin(ph))
        o[0] = cx + dx * sx * rad
        o[1] = cy + dy * (1f + 0.15f * k * dy * dy) * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_ANAMORPHIC_V, "Anamorphic V", "Vertical cinema squeeze") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val sy = 1f + k * 0.5f * sc * (0.8f + 0.2f * cos(ph))
        o[0] = cx + dx * (1f + 0.15f * k * dx * dx) * rad
        o[1] = cy + dy * sy * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_PANINI_PROJ, "Panini Projection", "Architectural wide-angle projection") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val d = 1f + k * sc * (0.7f + 0.2f * sin(ph))
        val denom = max(1f + d * 0.25f * dx * dx, 0.2f)
        o[0] = cx + (dx / denom) * rad
        o[1] = cy + (dy / sqrt(denom)) * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_MERCATOR_CURVE, "Mercator Curve", "Cylindrical map-like vertical stretch") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val f = 1f + k * 0.4f * sc * (dx * dx) * (0.9f + 0.1f * sin(ph))
        o[0] = cx + dx * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_SPHERE_BUBBLE, "Sphere Bubble", "Floating glass sphere refraction") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad * sc, 1e-4f)
        val dy = (y - cy) / max(rad * sc, 1e-4f)
        val r2 = dx * dx + dy * dy
        if (r2 < 1f) {
            val z = sqrt(1f - r2)
            val f = 1f - k * 0.5f * z * (0.9f + 0.1f * sin(ph))
            o[0] = cx + dx * f * rad * sc
            o[1] = cy + dy * f * rad * sc
            o[2] = 1f
            o[3] = k * 0.2f * z * z
        } else {
            o[0] = x
            o[1] = y
            o[2] = 1f
            o[3] = 0f
        }
    }

    lensWarp(EffectType.LENS2_DOME_GLASS, "Dome Glass", "Thick curved glass dome") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = hypot(dx, dy)
        val f = 1f - k * 0.4f * exp(-r * r / max(sc, 0.1f)) * (0.9f + 0.1f * cos(ph))
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = k * 0.1f * exp(-r * r * 2f)
    }

    lensWarp(EffectType.LENS2_CONCAVE_MIRROR, "Concave Mirror", "Inward-curving mirror reflection") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = hypot(dx, dy)
        val f = 1f + k * 0.6f * sc * r * (0.9f + 0.1f * sin(ph))
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_CONVEX_MIRROR, "Convex Mirror", "Outward-curving mirror reflection") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = hypot(dx, dy)
        val f = 1f / (1f + k * 0.8f * sc * r * (0.9f + 0.1f * cos(ph)))
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_HYPERBOLIC, "Hyperbolic Lens", "Hyperbolic radial compression") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = hypot(dx, dy)
        val f = 1f / max(1f - k * 0.35f * sc * r * (0.9f + 0.1f * sin(ph)), 0.25f)
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_LOG_POLAR, "Log Polar", "Logarithmic polar coordinate lens") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = max(hypot(dx, dy), 1e-3f)
        val a = atan2(dy, dx) + ph * 0.25f * k
        val lr = ln(r + 1f) * sc
        val tx = cx + lr * cos(a) * rad
        val ty = cy + lr * sin(a) * rad
        o[0] = x + (tx - x) * k
        o[1] = y + (ty - y) * k
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_TINY_PLANET_LENS, "Tiny Planet Lens", "Stereographic tiny planet wrap") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r2 = dx * dx + dy * dy
        val a = atan2(dy, dx) + k * ph * 0.2f
        val r = sqrt(r2)
        val rp = (2f * r) / (1f + r2 + 0.1f * sc)
        val tx = cx + rp * cos(a) * rad
        val ty = cy + rp * sin(a) * rad
        o[0] = x + (tx - x) * k
        o[1] = y + (ty - y) * k
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_WORMHOLE_LENS, "Wormhole Lens", "Deep central tunnel pull") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = max(hypot(dx, dy), 1e-3f)
        val a = atan2(dy, dx) + k * 1.5f * exp(-r * 2f / sc) + ph * 0.2f
        val f = 1f + k * 0.4f * sin(r * 8f / sc - ph)
        val tx = cx + r * f * cos(a) * rad
        val ty = cy + r * f * sin(a) * rad
        o[0] = x + (tx - x) * k
        o[1] = y + (ty - y) * k
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_BLACK_HOLE_LENS, "Black Hole Lens", "Gravitational ring distortion") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = max(hypot(dx, dy), 1e-3f)
        val rs = 0.25f * sc
        val pull = if (r > rs) 1f - (rs * rs) / (r * r) else 0.05f
        val f = 1f + k * (pull - 1f) * (0.9f + 0.1f * sin(ph))
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = if (r < rs * k) 0.2f else 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_GRAVITY_LENS, "Gravity Lens", "Einstein ring light bending") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = max(hypot(dx, dy), 1e-3f)
        val bend = k * 0.35f * sc / (r + 0.2f) * (0.9f + 0.1f * cos(ph))
        o[0] = cx + dx * (1f - bend) * rad
        o[1] = cy + dy * (1f - bend) * rad
        o[2] = 1f
        o[3] = k * 0.15f * exp(-abs(r - 0.5f * sc) * 8f)
    }

    lensWarp(EffectType.LENS2_FRESNEL_RINGS, "Fresnel Rings", "Concentric stepped Fresnel lens") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = hypot(dx, dy)
        val step = 0.15f * sc
        val frac = ((r / step) % 1f) - 0.5f
        val f = 1f + k * 0.3f * frac * (0.9f + 0.1f * sin(ph))
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_FRESNEL_SQUARE, "Fresnel Square", "Square stepped Fresnel lens") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = max(abs(dx), abs(dy))
        val step = 0.16f * sc
        val frac = ((r / step) % 1f) - 0.5f
        val f = 1f + k * 0.25f * frac * (0.9f + 0.1f * cos(ph))
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_FRESNEL_HEX, "Fresnel Hex", "Hexagonal stepped Fresnel lens") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = max(abs(dx), abs(dx * 0.5f + dy * 0.866f))
        val step = 0.16f * sc
        val frac = ((r / step) % 1f) - 0.5f
        val f = 1f + k * 0.25f * frac * (0.9f + 0.1f * sin(ph))
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_BULLSEYE_GLASS, "Bullseye Glass", "Rippled bullseye glass pane") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = hypot(dx, dy)
        val wv = sin(r * 18f / sc - ph)
        val f = 1f + k * 0.12f * wv
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = k * 0.08f * max(wv, 0f)
    }

    lensWarp(EffectType.LENS2_RIPPLE_LENS, "Ripple Lens", "Expanding circular water ripple") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad, 1e-4f)
        val dy = (y - cy) / max(rad, 1e-4f)
        val r = max(hypot(dx, dy), 1e-4f)
        val wv = sin(r * 14f / sc - ph) * exp(-r * 1.5f)
        val f = 1f + k * 0.18f * wv
        o[0] = cx + dx * f * rad
        o[1] = cy + dy * f * rad
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_DROPLET_CENTER, "Droplet Center", "Single water droplet magnifier") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad * sc * 0.8f, 1e-4f)
        val dy = (y - cy) / max(rad * sc * 0.8f, 1e-4f)
        val r2 = dx * dx + dy * dy
        if (r2 < 1f) {
            val f = 1f - k * 0.55f * (1f - r2) * (0.9f + 0.1f * sin(ph))
            o[0] = cx + dx * f * rad * sc * 0.8f
            o[1] = cy + dy * f * rad * sc * 0.8f
            o[2] = 1f
            o[3] = k * 0.18f * (1f - r2)
        } else {
            o[0] = x
            o[1] = y
            o[2] = 1f
            o[3] = 0f
        }
    }

    lensWarp(EffectType.LENS2_DROPLET_GRID, "Droplet Grid", "Grid of tiny magnifying droplets") { x, y, o, k, sc, ph ->
        val cell = max(rad * 0.25f * sc, 6f)
        val gx = ((x - cx) / cell)
        val gy = ((y - cy) / cell)
        val fx = (gx - round(gx)) * 2f
        val fy = (gy - round(gy)) * 2f
        val r2 = fx * fx + fy * fy
        if (r2 < 1f) {
            val f = 1f - k * 0.5f * (1f - r2) * (0.9f + 0.1f * sin(ph))
            o[0] = x + (fx * (f - 1f)) * cell * 0.5f
            o[1] = y + (fy * (f - 1f)) * cell * 0.5f
            o[2] = 1f
            o[3] = k * 0.1f * (1f - r2)
        } else {
            o[0] = x
            o[1] = y
            o[2] = 1f
            o[3] = 0f
        }
    }

    lensWarp(EffectType.LENS2_RAIN_DROP_LENS, "Rain Drop Lens", "Streaming raindrop refraction") { x, y, o, k, sc, ph ->
        val cell = max(rad * 0.3f * sc, 8f)
        val sy = y - ph * cell * 0.5f
        val gx = (x - cx) / cell
        val gy = (sy - cy) / cell
        val fx = (gx - round(gx)) * 2f
        val fy = (gy - round(gy)) * 1.4f
        val r2 = fx * fx + fy * fy
        if (r2 < 1f) {
            val f = 1f - k * 0.45f * (1f - r2)
            o[0] = x + fx * (f - 1f) * cell * 0.4f
            o[1] = y + fy * (f - 1f) * cell * 0.4f
            o[2] = 1f
            o[3] = k * 0.12f * (1f - r2)
        } else {
            o[0] = x
            o[1] = y
            o[2] = 1f
            o[3] = 0f
        }
    }

    lensWarp(EffectType.LENS2_DEW_BEADS, "Dew Beads", "Staggered dewdrop beads") { x, y, o, k, sc, ph ->
        val cell = max(rad * 0.22f * sc, 6f)
        val row = round((y - cy) / cell)
        val shift = if ((row.toInt() and 1) == 1) 0.5f else 0f
        val gx = (x - cx) / cell + shift
        val gy = (y - cy) / cell
        val fx = (gx - round(gx)) * 2.2f
        val fy = (gy - round(gy)) * 2.2f
        val r2 = fx * fx + fy * fy
        if (r2 < 1f) {
            val f = 1f - k * 0.5f * (1f - r2) * (0.9f + 0.1f * cos(ph + row))
            o[0] = x + fx * (f - 1f) * cell * 0.45f
            o[1] = y + fy * (f - 1f) * cell * 0.45f
            o[2] = 1f
            o[3] = k * 0.15f * (1f - r2)
        } else {
            o[0] = x
            o[1] = y
            o[2] = 1f
            o[3] = 0f
        }
    }

    lensWarp(EffectType.LENS2_OIL_DROP_LENS, "Oil Drop Lens", "Wobbly organic oil droplet") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad * sc * 0.85f, 1e-4f)
        val dy = (y - cy) / max(rad * sc * 0.85f, 1e-4f)
        val a = atan2(dy, dx)
        val wobble = 1f + 0.12f * sin(a * 3f + ph) + 0.08f * cos(a * 5f - ph)
        val r2 = (dx * dx + dy * dy) / (wobble * wobble)
        if (r2 < 1f) {
            val f = 1f - k * 0.45f * (1f - r2)
            o[0] = cx + dx * f * rad * sc * 0.85f
            o[1] = cy + dy * f * rad * sc * 0.85f
            o[2] = 1f
            o[3] = k * 0.12f * (1f - r2)
        } else {
            o[0] = x
            o[1] = y
            o[2] = 1f
            o[3] = 0f
        }
    }

    lensWarp(EffectType.LENS2_CYLINDER_H, "Cylinder H", "Horizontal cylindrical glass rod") { x, y, o, k, sc, ph ->
        val dy = (y - cy) / max(rad * sc, 1e-4f)
        val f = 1f - k * 0.45f * max(0f, 1f - dy * dy) * (0.9f + 0.1f * sin(ph))
        o[0] = x
        o[1] = cy + dy * f * rad * sc
        o[2] = 1f
        o[3] = k * 0.12f * max(0f, 1f - dy * dy)
    }

    lensWarp(EffectType.LENS2_CYLINDER_V, "Cylinder V", "Vertical cylindrical glass rod") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad * sc, 1e-4f)
        val f = 1f - k * 0.45f * max(0f, 1f - dx * dx) * (0.9f + 0.1f * cos(ph))
        o[0] = cx + dx * f * rad * sc
        o[1] = y
        o[2] = 1f
        o[3] = k * 0.12f * max(0f, 1f - dx * dx)
    }

    lensWarp(EffectType.LENS2_CYLINDER_DIAG, "Cylinder Diag", "Diagonal cylindrical glass rod") { x, y, o, k, sc, ph ->
        val d = ((x - cx) + (y - cy)) * 0.7071f / max(rad * sc, 1e-4f)
        val c = max(0f, 1f - d * d)
        val shift = -k * 0.4f * d * c * rad * sc * (0.9f + 0.1f * sin(ph))
        o[0] = x + shift * 0.7071f
        o[1] = y + shift * 0.7071f
        o[2] = 1f
        o[3] = k * 0.1f * c
    }

    lensWarp(EffectType.LENS2_FLUTED_GLASS, "Fluted Glass", "Vertical fluted architectural glass") { x, y, o, k, sc, ph ->
        val w = max(rad * 0.16f * sc, 4f)
        val u = (x - cx) / w
        val frac = (u - floor(u)) * 2f - 1f
        o[0] = x - k * w * 0.45f * frac * (0.9f + 0.1f * sin(ph))
        o[1] = y
        o[2] = 1f
        o[3] = k * 0.08f * (1f - frac * frac)
    }

    lensWarp(EffectType.LENS2_REEDED_GLASS, "Reeded Glass", "Fine vertical reeded glass") { x, y, o, k, sc, ph ->
        val w = max(rad * 0.1f * sc, 3f)
        val u = (x - cx) / w
        val s = sin(u * TAU + ph * 0.25f)
        o[0] = x + k * w * 0.35f * s
        o[1] = y
        o[2] = 1f
        o[3] = k * 0.06f * max(s, 0f)
    }

    lensWarp(EffectType.LENS2_RIBBED_VERTICAL, "Ribbed Vertical", "Deep vertical glass ribs") { x, y, o, k, sc, ph ->
        val w = max(rad * 0.2f * sc, 5f)
        val u = (x - cx) / w
        val frac = (u - round(u)) * 2f
        o[0] = x - k * w * 0.5f * frac * abs(frac) * (0.9f + 0.1f * cos(ph))
        o[1] = y
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_RIBBED_HORIZ, "Ribbed Horizontal", "Deep horizontal glass ribs") { x, y, o, k, sc, ph ->
        val w = max(rad * 0.2f * sc, 5f)
        val u = (y - cy) / w
        val frac = (u - round(u)) * 2f
        o[0] = x
        o[1] = y - k * w * 0.5f * frac * abs(frac) * (0.9f + 0.1f * sin(ph))
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_CORRUGATED_LENS, "Corrugated Lens", "Wavy corrugated glass sheet") { x, y, o, k, sc, ph ->
        val w = max(rad * 0.18f * sc, 4f)
        val s = sin((x - cx) / w * TAU + ph)
        o[0] = x + k * w * 0.35f * s
        o[1] = y + k * w * 0.15f * cos((x - cx) / w * TAU + ph)
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_LOUVER_GLASS, "Louver Glass", "Angled glass louver slats") { x, y, o, k, sc, ph ->
        val h = max(rad * 0.22f * sc, 5f)
        val u = (y - cy) / h
        val frac = u - floor(u)
        o[0] = x + k * h * 0.4f * (frac - 0.5f) * (0.9f + 0.1f * sin(ph))
        o[1] = y - k * h * 0.25f * (frac - 0.5f)
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_VENETIAN_LENS, "Venetian Lens", "Horizontal Venetian blind refraction") { x, y, o, k, sc, ph ->
        val h = max(rad * 0.18f * sc, 4f)
        val u = (y - cy) / h
        val frac = u - round(u)
        o[0] = x
        o[1] = y - k * h * 0.55f * frac * (0.9f + 0.1f * cos(ph))
        o[2] = 1f
        o[3] = k * 0.08f * (1f - abs(frac) * 2f)
    }

    lensWarp(EffectType.LENS2_PRISM_TRI, "Prism Tri", "Three-way triangular prism split") { x, y, o, k, sc, ph ->
        val dx = x - cx
        val dy = y - cy
        val a = atan2(dy, dx) + ph * 0.15f
        val sector = floor((a + PI.toFloat()) / (TAU / 3f))
        val sa = sector * (TAU / 3f)
        val shift = k * rad * 0.22f * sc
        o[0] = x + cos(sa) * shift
        o[1] = y + sin(sa) * shift
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_PRISM_HEX, "Prism Hex", "Six-way hexagonal prism split") { x, y, o, k, sc, ph ->
        val dx = x - cx
        val dy = y - cy
        val a = atan2(dy, dx) + ph * 0.15f
        val sector = floor((a + PI.toFloat()) / (TAU / 6f))
        val sa = sector * (TAU / 6f)
        val shift = k * rad * 0.2f * sc
        o[0] = x + cos(sa) * shift
        o[1] = y + sin(sa) * shift
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_PRISM_SPLIT, "Prism Split", "Diagonal prism image split") { x, y, o, k, sc, ph ->
        val side = if ((x - cx) + (y - cy) >= 0f) 1f else -1f
        val shift = k * rad * 0.18f * sc * side * (0.9f + 0.1f * sin(ph))
        o[0] = x + shift
        o[1] = y - shift
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_PRISM_KALEIDO, "Prism Kaleido", "Kaleidoscopic prism mirror") { x, y, o, k, sc, ph ->
        val dx = x - cx
        val dy = y - cy
        val r = hypot(dx, dy)
        val seg = TAU / max(4f, round(6f * sc))
        var a = atan2(dy, dx) + ph * 0.2f
        a = abs((a % seg + seg) % seg - seg * 0.5f)
        val tx = cx + r * cos(a)
        val ty = cy + r * sin(a)
        o[0] = x + (tx - x) * k
        o[1] = y + (ty - y) * k
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_PRISM_MIRROR, "Prism Mirror", "Symmetric prism reflection") { x, y, o, k, sc, ph ->
        val tx = cx + abs(x - cx) * (0.9f + 0.1f * sin(ph))
        val ty = cy + (y - cy)
        o[0] = x + (tx - x) * k * sc.coerceAtMost(1f)
        o[1] = ty
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_BIFOCAL_TOP, "Bifocal Top", "Top half magnifying bifocal") { x, y, o, k, sc, ph ->
        if (y < cy) {
            val f = 1f - k * 0.4f * sc * (0.9f + 0.1f * sin(ph))
            o[0] = cx + (x - cx) * f
            o[1] = cy + (y - cy) * f
        } else {
            o[0] = x
            o[1] = y
        }
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_BIFOCAL_BOT, "Bifocal Bottom", "Bottom half magnifying bifocal") { x, y, o, k, sc, ph ->
        if (y > cy) {
            val f = 1f - k * 0.4f * sc * (0.9f + 0.1f * cos(ph))
            o[0] = cx + (x - cx) * f
            o[1] = cy + (y - cy) * f
        } else {
            o[0] = x
            o[1] = y
        }
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_BIFOCAL_SPLIT, "Bifocal Split", "Left/right dual-power lens") { x, y, o, k, sc, ph ->
        val f = if (x < cx) 1f - k * 0.35f * sc else 1f + k * 0.35f * sc * (0.9f + 0.1f * sin(ph))
        o[0] = cx + (x - cx) * f
        o[1] = cy + (y - cy) * f
        o[2] = 1f
        o[3] = 0f
    }

    lensWarp(EffectType.LENS2_MAGNIFIER_ROUND, "Magnifier Round", "Round hand-held magnifier") { x, y, o, k, sc, ph ->
        val dx = (x - cx) / max(rad * 0.7f * sc, 1e-4f)
        val dy = (y - cy) / max(rad * 0.7f * sc, 1e-4f)
        val r2 = dx * dx + dy * dy
        if (r2 < 1f) {
            val f = 1f - k * 0.5f * (0.9f + 0.1f * sin(ph))
            o[0] = cx + (x - cx) * f
            o[1] = cy + (y - cy) * f
            o[2] = 1f
            o[3] = k * 0.12f * (1f - r2)
        } else {
            o[0] = x
            o[1] = y
            o[2] = 1f
            o[3] = 0f
        }
    }

    lensWarp(EffectType.LENS2_MAGNIFIER_SQ, "Magnifier Square", "Square magnifying loupe") { x, y, o, k, sc, ph ->
        val dx = abs(x - cx) / max(rad * 0.65f * sc, 1e-4f)
        val dy = abs(y - cy) / max(rad * 0.65f * sc, 1e-4f)
        if (dx < 1f && dy < 1f) {
            val f = 1f - k * 0.45f * (0.9f + 0.1f * cos(ph))
            o[0] = cx + (x - cx) * f
            o[1] = cy + (y - cy) * f
            o[2] = 1f
            o[3] = k * 0.08f
        } else {
            o[0] = x
            o[1] = y
            o[2] = 1f
            o[3] = 0f
        }
    }
}
