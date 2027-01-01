package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAU = (PI * 2.0).toFloat()

internal fun GenReg.shapeOverlayFx() {
    val O = EffectGroup.OVERLAY
    val on: Gx.() -> Boolean = { amt > 0f }

    fun shapeOv(
        type: EffectType,
        label: String,
        about: String,
        c1: Long = 0xFF3DE0FF,
        c2: Long = 0xFFFF4D9E,
        inks: Int = 2,
        fn: Gx.(Plan4) -> Look4,
    ) = fx(
        type, label, O, about,
        listOf(
            amount("Opacity", 0.85f),
            size("Scale", 0.45f),
            speed("Speed / loop", -4, 4, 1),
        ),
        pass {
            if (!on()) null else {
                val e = size4
                val wd = max(4f, (0.04f + p("size") * 0.25f) * e)
                val ph = fr(sp * t)
                val pl = Plan4(4f, wd + 8f, v4(wd, ph, p("size"), 0f), v4(0f, 0f, 0f, 0f), c1 = col("color"), c2 = col("color2"))
                edgePass(pl, fn(pl))
            }
        },
        colors = listOf(col("color", if (inks == 1) "Color" else "Color 1", c1), col("color2", "Color 2", c2)).take(inks),
        clip = true,
    )

    // 1. Contour Grid
    shapeOv(EffectType.SHAPE_OV_CONTOUR_GRID, "Contour Grid", "Grid lines that bend and follow the shape's distance field.") { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val step = max(6f, pl.a.x * 0.25f)
            val c1 = abs((d / step - pl.a.y) % 1f - 0.5f)
            val c2 = abs(((px + py) / step) % 1f - 0.5f)
            val m = max(sm(0.12f, 0.04f, c1), sm(0.12f, 0.04f, c2)) * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 2. Contour Stripes
    shapeOv(EffectType.SHAPE_OV_CONTOUR_STRIPES, "Contour Stripes", "Parallel stripes that wrap around the object's silhouette.") { pl ->
        Look4 { sd, _, _, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val step = max(6f, pl.a.x * 0.3f)
            val s = sin((d / step - pl.a.y) * TAU)
            val m = sm(-0.2f, 0.2f, s) * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 3. Contour Dots
    shapeOv(EffectType.SHAPE_OV_CONTOUR_DOTS, "Contour Dots", "Polka dots aligned to the object's outline.") { pl ->
        Look4 { sd, px, py, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val step = max(8f, pl.a.x * 0.35f)
            val u = (d / step - pl.a.y)
            val v = (atan2(ny, nx) * 4f + (px + py) * 0.02f)
            val fu = u - round(u)
            val fv = v - round(v)
            val r = sqrt(fu * fu + fv * fv)
            val m = sm(0.38f, 0.22f, r) * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 4. Contour Zebra
    shapeOv(EffectType.SHAPE_OV_CONTOUR_ZEBRA, "Contour Zebra", "Organic zebra bandswarped by the shape's normal.") { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val step = max(8f, pl.a.x * 0.3f)
            val wobble = sin(atan2(ny, nx) * 5f + pl.a.y * TAU) * 0.35f
            val s = sin((d / step + wobble) * TAU)
            val m = sm(-0.1f, 0.1f, s) * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 5. Contour Chevron
    shapeOv(EffectType.SHAPE_OV_CONTOUR_CHEVRON, "Contour Chevron", "Zigzag chevron bands hugging the silhouette.") { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val step = max(8f, pl.a.x * 0.32f)
            val a = abs(((atan2(ny, nx) / TAU) * 8f) % 1f - 0.5f) * 2f
            val s = sin((d / step + a * 0.5f - pl.a.y) * TAU)
            val m = sm(-0.15f, 0.15f, s) * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 6. Contour Waves
    shapeOv(EffectType.SHAPE_OV_CONTOUR_WAVES, "Contour Waves", "Flowing sine waves that ripple inward from the edge.") { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val step = max(7f, pl.a.x * 0.28f)
            val w = sin(d / step * TAU - pl.a.y * TAU + sin(px * 0.05f + py * 0.05f))
            val m = cl(w * 0.5f + 0.5f) * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m * 0.7f
        }
    }

    // 7. Contour Cells
    shapeOv(EffectType.SHAPE_OV_CONTOUR_CELLS, "Contour Cells", "Cellular honeycomb pattern scaled to the shape's depth.") { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val sc = max(8f, pl.a.x * 0.3f)
            val c = abs(sin(px / sc + pl.a.y * TAU) * cos(py / sc - pl.a.y * TAU))
            val fade = sm(0f, pl.a.x, d)
            val m = sm(0.25f, 0.08f, c) * fade * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 8. Contour Hex
    shapeOv(EffectType.SHAPE_OV_CONTOUR_HEX, "Contour Hex", "Hexagonal tech mesh that fades toward the center.") { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val sc = max(8f, pl.a.x * 0.25f)
            val u = px / sc
            val v = (px * 0.5f + py * 0.866f) / sc
            val g = min(abs(u - round(u)), abs(v - round(v)))
            val m = sm(0.15f, 0.04f, g) * sm(pl.a.x * 1.4f, 0f, d) * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 9. Contour Bricks
    shapeOv(EffectType.SHAPE_OV_CONTOUR_BRICKS, "Contour Bricks", "Staggered brick rings following the outline.") { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val h = max(7f, pl.a.x * 0.25f)
            val row = floor(d / h)
            val shift = if ((row.toInt() and 1) == 1) 0.5f else 0f
            val u = (d / h) - row
            val v = ((px + py) / (h * 2f) + shift)
            val fv = v - floor(v)
            val mortar = min(min(u, 1f - u), min(fv, 1f - fv))
            val m = sm(0.14f, 0.05f, mortar) * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m * 0.8f
        }
    }

    // 10. Contour Crosshatch
    shapeOv(EffectType.SHAPE_OV_CONTOUR_CROSSHATCH, "Contour Crosshatch", "Hand-drawn crosshatching denser near the edges.") { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val sc = max(5f, pl.a.x * 0.16f)
            val l1 = abs(((px + py) / sc) % 1f - 0.5f)
            val l2 = abs(((px - py) / sc) % 1f - 0.5f)
            val edge = sm(pl.a.x * 1.5f, 0f, d)
            val m = (sm(0.12f, 0.04f, l1) + sm(0.12f, 0.04f, l2) * edge) * 0.6f * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = cl(m)
        }
    }

    // 11. Bevel Gloss
    shapeOv(EffectType.SHAPE_OV_BEVEL_GLOSS, "Bevel Gloss", "3D glossy bevel highlight shaped to the element's rim.", 0xFFFFFFFF, 0xFF88CCFF, 1) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val rim = sm(pl.a.x, 0f, d)
            val light = cl((nx * -0.7f + ny * -0.7f) * 0.5f + 0.5f)
            val m = rim * light * light * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 12. Bevel Satin
    shapeOv(EffectType.SHAPE_OV_BEVEL_SATIN, "Bevel Satin", "Soft satin sheen that wraps around the shape's contours.", 0xFFFFFFFF, 0xFFFFD1E8, 2) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val band = sm(0f, pl.a.x * 0.5f, d) * sm(pl.a.x * 1.4f, pl.a.x * 0.5f, d)
            val a = atan2(ny, nx) + pl.a.y * TAU
            val s = 0.5f + 0.5f * sin(a * 2f)
            o[0] = pl.c1[0] + (pl.c2[0] - pl.c1[0]) * s
            o[1] = pl.c1[1] + (pl.c2[1] - pl.c1[1]) * s
            o[2] = pl.c1[2] + (pl.c2[2] - pl.c1[2]) * s
            o[3] = band * amt * 0.85f
        }
    }

    // 13. Bevel Candy
    shapeOv(EffectType.SHAPE_OV_BEVEL_CANDY, "Bevel Candy", "Hard-candy specular rim with dual-tone bounce.", 0xFFFFFFFF, 0xFFFF4D9E, 2) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val rim = sm(pl.a.x * 0.6f, 0f, d)
            val top = cl(-ny * 0.8f - nx * 0.4f)
            val bot = cl(ny * 0.8f + nx * 0.4f)
            val m = rim * max(top * top, bot * 0.6f) * amt
            val mix = bot / max(top + bot, 1e-4f)
            o[0] = pl.c1[0] + (pl.c2[0] - pl.c1[0]) * mix
            o[1] = pl.c1[1] + (pl.c2[1] - pl.c1[1]) * mix
            o[2] = pl.c1[2] + (pl.c2[2] - pl.c1[2]) * mix
            o[3] = m
        }
    }

    // 14. Bevel Chrome
    shapeOv(EffectType.SHAPE_OV_BEVEL_CHROME, "Bevel Chrome", "Metallic chrome reflection mapped to the edge normals.", 0xFFFFFFFF, 0xFF334466, 2) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val rim = sm(pl.a.x, 0f, d)
            val refl = sin(atan2(ny, nx) * 3f + pl.a.y * TAU) * 0.5f + 0.5f
            o[0] = pl.c2[0] + (pl.c1[0] - pl.c2[0]) * refl
            o[1] = pl.c2[1] + (pl.c1[1] - pl.c2[1]) * refl
            o[2] = pl.c2[2] + (pl.c1[2] - pl.c2[2]) * refl
            o[3] = rim * amt * 0.9f
        }
    }

    // 15. Bevel Neon
    shapeOv(EffectType.SHAPE_OV_BEVEL_NEON, "Bevel Neon", "Glowing neon tube tracing the inside of the shape.", 0xFF00FFFF, 0xFFFF00FF, 2) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val tube = exp(-abs(d - pl.a.x * 0.35f) / max(pl.a.x * 0.18f, 2f))
            val mix = 0.5f + 0.5f * sin(atan2(ny, nx) + pl.a.y * TAU)
            o[0] = pl.c1[0] + (pl.c2[0] - pl.c1[0]) * mix
            o[1] = pl.c1[1] + (pl.c2[1] - pl.c1[1]) * mix
            o[2] = pl.c1[2] + (pl.c2[2] - pl.c1[2]) * mix
            o[3] = cl(tube) * amt
        }
    }

    // 16. Core Glow
    shapeOv(EffectType.SHAPE_OV_CORE_GLOW, "Core Glow", "Warm inner glow radiating from the shape's deepest core.", 0xFFFFD84D, 0xFFFF4D9E, 1) { pl ->
        Look4 { sd, _, _, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val core = sm(0f, pl.a.x * 1.2f, d)
            val pulse = 0.85f + 0.15f * sin(pl.a.y * TAU)
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = core * pulse * amt * 0.85f
        }
    }

    // 17. Core Pulse
    shapeOv(EffectType.SHAPE_OV_CORE_PULSE, "Core Pulse", "Rhythmic energy pulse expanding from the shape's center.", 0xFF3DE0FF, 0xFFFF4D9E, 2) { pl ->
        Look4 { sd, _, _, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val w = 0.5f + 0.5f * sin(d / max(pl.a.x * 0.35f, 4f) + pl.a.y * TAU)
            o[0] = pl.c1[0] + (pl.c2[0] - pl.c1[0]) * w
            o[1] = pl.c1[1] + (pl.c2[1] - pl.c1[1]) * w
            o[2] = pl.c1[2] + (pl.c2[2] - pl.c1[2]) * w
            o[3] = w * amt * 0.75f
        }
    }

    // 18. Core Heartbeat
    shapeOv(EffectType.SHAPE_OV_CORE_HEARTBEAT, "Core Heartbeat", "Double-beat glow pulsing inside the silhouette.", 0xFFFF2A55, 0xFFFF99AA, 1) { pl ->
        Look4 { sd, _, _, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val t = pl.a.y
            val beat = exp(-((t - 0.2f) * 10f).let { it * it }) + 0.7f * exp(-((t - 0.42f) * 12f).let { it * it })
            val core = sm(0f, pl.a.x, d)
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = core * cl(beat) * amt
        }
    }

    // 19. Core Heatmap
    shapeOv(EffectType.SHAPE_OV_CORE_HEATMAP, "Core Heatmap", "Thermal distance heatmap: hot at core, cool at edges.", 0xFFFF3300, 0xFF0055FF, 2) { pl ->
        Look4 { sd, _, _, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val h = sm(0f, pl.a.x * 1.2f, d)
            o[0] = pl.c2[0] + (pl.c1[0] - pl.c2[0]) * h
            o[1] = pl.c2[1] + (pl.c1[1] - pl.c2[1]) * h
            o[2] = pl.c2[2] + (pl.c1[2] - pl.c2[2]) * h
            o[3] = amt * 0.8f
        }
    }

    // 20. Core X-Ray
    shapeOv(EffectType.SHAPE_OV_CORE_XRAY, "Core X-Ray", "X-ray skeleton glow highlighting the shape's edges and core.", 0xFF66F0FF, 0xFF002244, 1) { pl ->
        Look4 { sd, _, _, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val edge = sm(pl.a.x * 0.4f, 0f, d)
            val spine = exp(-abs(d - pl.a.x) / max(pl.a.x * 0.3f, 2f))
            val m = cl(edge + spine * 0.7f) * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 21. Rim Frost
    shapeOv(EffectType.SHAPE_OV_RIM_FROST, "Rim Frost", "Crystalline frost creeping inward from the outline.", 0xFFE6FAFF, 0xFF77CCFF, 1) { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val n = 0.5f + 0.5f * sin(px * 0.3f + sin(py * 0.25f))
            val m = sm(pl.a.x * (0.4f + 0.6f * n), 0f, d) * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 22. Rim Moss
    shapeOv(EffectType.SHAPE_OV_RIM_MOSS, "Rim Moss", "Organic moss growing along the shape's perimeter.", 0xFF44CC44, 0xFF116622, 2) { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val n = 0.5f + 0.5f * sin(px * 0.22f + cos(py * 0.27f) * 2f)
            val m = sm(pl.a.x * (0.3f + 0.7f * n), 0f, d) * amt
            o[0] = pl.c2[0] + (pl.c1[0] - pl.c2[0]) * n
            o[1] = pl.c2[1] + (pl.c1[1] - pl.c2[1]) * n
            o[2] = pl.c2[2] + (pl.c1[2] - pl.c2[2]) * n
            o[3] = m
        }
    }

    // 23. Rim Rust
    shapeOv(EffectType.SHAPE_OV_RIM_RUST, "Rim Rust", "Weathered rust patina eating inward from the edges.", 0xFFD95B16, 0xFF6E260E, 2) { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val n = 0.5f + 0.5f * cos(px * 0.18f - py * 0.21f)
            val m = sm(pl.a.x * (0.35f + 0.65f * n), 0f, d) * amt
            o[0] = pl.c2[0] + (pl.c1[0] - pl.c2[0]) * n
            o[1] = pl.c2[1] + (pl.c1[1] - pl.c2[1]) * n
            o[2] = pl.c2[2] + (pl.c1[2] - pl.c2[2]) * n
            o[3] = m
        }
    }

    // 24. Rim Gold Leaf
    shapeOv(EffectType.SHAPE_OV_RIM_GOLD_LEAF, "Rim Gold Leaf", "Gilded gold leaf flaking along the contour.", 0xFFFFD700, 0xFFB8860B, 2) { pl ->
        Look4 { sd, px, py, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val flake = 0.5f + 0.5f * sin(px * 0.35f + py * 0.25f)
            val shine = 0.5f + 0.5f * sin(atan2(ny, nx) * 2f + pl.a.y * TAU)
            val m = sm(pl.a.x * (0.4f + 0.5f * flake), 0f, d) * amt
            o[0] = pl.c2[0] + (pl.c1[0] - pl.c2[0]) * shine
            o[1] = pl.c2[1] + (pl.c1[1] - pl.c2[1]) * shine
            o[2] = pl.c2[2] + (pl.c1[2] - pl.c2[2]) * shine
            o[3] = m
        }
    }

    // 25. Rim Charred
    shapeOv(EffectType.SHAPE_OV_RIM_CHARRED, "Rim Charred", "Scorched dark edges with glowing embers.", 0xFF1A1412, 0xFFFF5500, 2) { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val ember = max(0f, sin(px * 0.4f + py * 0.3f + pl.a.y * TAU))
            val m = sm(pl.a.x, 0f, d) * amt
            val e = ember * sm(pl.a.x * 0.5f, 0f, d)
            o[0] = pl.c1[0] + (pl.c2[0] - pl.c1[0]) * e
            o[1] = pl.c1[1] + (pl.c2[1] - pl.c1[1]) * e
            o[2] = pl.c1[2] + (pl.c2[2] - pl.c1[2]) * e
            o[3] = m
        }
    }

    // 26. Rim Slime
    shapeOv(EffectType.SHAPE_OV_RIM_SLIME, "Rim Slime", "Gooey neon slime coating the shape's rim.", 0xFF55FF33, 0xFF118822, 2) { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val drip = 0.5f + 0.5f * sin(px * 0.15f + pl.a.y * TAU)
            val m = sm(pl.a.x * (0.4f + 0.6f * drip), pl.a.x * 0.2f, d) * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 27. Rim Lava
    shapeOv(EffectType.SHAPE_OV_RIM_LAVA, "Rim Lava", "Molten lava crust glowing along the outline.", 0xFFFF4400, 0xFFFFCC00, 2) { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val h = 0.5f + 0.5f * sin(px * 0.2f - py * 0.2f + pl.a.y * TAU)
            val m = sm(pl.a.x, 0f, d) * amt
            o[0] = pl.c1[0] + (pl.c2[0] - pl.c1[0]) * h
            o[1] = pl.c1[1] + (pl.c2[1] - pl.c1[1]) * h
            o[2] = pl.c1[2] + (pl.c2[2] - pl.c1[2]) * h
            o[3] = m
        }
    }

    // 28. Rim Electric
    shapeOv(EffectType.SHAPE_OV_RIM_ELECTRIC, "Rim Electric", "Crackling electric arc hugging the silhouette.", 0xFF66EEFF, 0xFFFFFFFF, 2) { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val arc = abs(sin(px * 0.35f + py * 0.45f + pl.a.y * TAU * 2f))
            val m = sm(pl.a.x * 0.4f, 0f, d) * sm(0.3f, 0.05f, arc) * amt
            o[0] = pl.c2[0]; o[1] = pl.c2[1]; o[2] = pl.c2[2]; o[3] = m
        }
    }

    // 29. Rim Glitter
    shapeOv(EffectType.SHAPE_OV_RIM_GLITTER, "Rim Glitter", "Sparkling glitter dust concentrated at the edges.", 0xFFFF88DD, 0xFFFFFFFF, 2) { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val spk = sin(px * 1.7f + py * 2.3f) * cos(px * 2.1f - py * 1.9f + pl.a.y * TAU)
            val m = sm(pl.a.x, 0f, d) * sm(0.45f, 0.85f, spk) * amt
            o[0] = pl.c2[0]; o[1] = pl.c2[1]; o[2] = pl.c2[2]; o[3] = m
        }
    }

    // 30. Rim Velvet
    shapeOv(EffectType.SHAPE_OV_RIM_VELVET, "Rim Velvet", "Soft velvet rim shading that follows edge curvature.", 0xFFCC3388, 0xFF440022, 2) { pl ->
        Look4 { sd, _, _, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val m = sm(pl.a.x * 1.1f, 0f, d) * amt * 0.85f
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 31. Normal Toon
    shapeOv(EffectType.SHAPE_OV_NORMAL_TOON, "Normal Toon", "Cel-shaded toon lighting based on the shape's normals.", 0xFFFFFFFF, 0xFF112244, 2) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val l = -nx * 0.7f - ny * 0.7f
            val isLit = l > 0.1f
            val rim = sm(pl.a.x, 0f, d)
            o[0] = if (isLit) pl.c1[0] else pl.c2[0]
            o[1] = if (isLit) pl.c1[1] else pl.c2[1]
            o[2] = if (isLit) pl.c1[2] else pl.c2[2]
            o[3] = rim * amt * 0.75f
        }
    }

    // 32. Normal Iridescent
    shapeOv(EffectType.SHAPE_OV_NORMAL_IRIDESCENT, "Normal Iridescent", "Angle-dependent iridescent sheen across the shape.", 0xFF3DE0FF, 0xFFFF4D9E, 2) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val a = 0.5f + 0.5f * sin(atan2(ny, nx) * 2f + pl.a.y * TAU)
            o[0] = pl.c1[0] + (pl.c2[0] - pl.c1[0]) * a
            o[1] = pl.c1[1] + (pl.c2[1] - pl.c1[1]) * a
            o[2] = pl.c1[2] + (pl.c2[2] - pl.c1[2]) * a
            o[3] = sm(pl.a.x * 1.4f, 0f, d) * amt * 0.75f
        }
    }

    // 33. Normal Pearl
    shapeOv(EffectType.SHAPE_OV_NORMAL_PEARL, "Normal Pearl", "Soft pearlescent luster following the contour.", 0xFFFFF5EE, 0xFFAADDEE, 2) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val l = 0.5f + 0.5f * (nx * -0.6f + ny * -0.8f)
            o[0] = pl.c2[0] + (pl.c1[0] - pl.c2[0]) * l
            o[1] = pl.c2[1] + (pl.c1[1] - pl.c2[1]) * l
            o[2] = pl.c2[2] + (pl.c1[2] - pl.c2[2]) * l
            o[3] = sm(pl.a.x * 1.5f, 0f, d) * amt * 0.7f
        }
    }

    // 34. Normal Holo
    shapeOv(EffectType.SHAPE_OV_NORMAL_HOLO, "Normal Holo", "Holographic foil shimmer driven by edge normals.", 0xFF00FFAA, 0xFFAA00FF, 2) { pl ->
        Look4 { sd, px, py, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val s = 0.5f + 0.5f * sin((nx + ny) * 4f + (px + py) * 0.03f + pl.a.y * TAU)
            o[0] = pl.c1[0] + (pl.c2[0] - pl.c1[0]) * s
            o[1] = pl.c1[1] + (pl.c2[1] - pl.c1[1]) * s
            o[2] = pl.c1[2] + (pl.c2[2] - pl.c1[2]) * s
            o[3] = amt * 0.65f
        }
    }

    // 35. Normal Oil
    shapeOv(EffectType.SHAPE_OV_NORMAL_OIL, "Normal Oil", "Oil-slick rainbow interference along the shape.", 0xFFFF33AA, 0xFF33FFCC, 2) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val s = 0.5f + 0.5f * sin(d * 0.12f + atan2(ny, nx) * 3f + pl.a.y * TAU)
            o[0] = pl.c1[0] + (pl.c2[0] - pl.c1[0]) * s
            o[1] = pl.c1[1] + (pl.c2[1] - pl.c1[1]) * s
            o[2] = pl.c1[2] + (pl.c2[2] - pl.c1[2]) * s
            o[3] = sm(pl.a.x * 1.5f, 0f, d) * amt * 0.75f
        }
    }

    // 36. Normal Velvet
    shapeOv(EffectType.SHAPE_OV_NORMAL_VELVET, "Normal Velvet", "Directional velvet sheen with rim fresnel.", 0xFFFF66AA, 0xFF330022, 2) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val rim = sm(pl.a.x, 0f, d)
            val l = 0.5f + 0.5f * (nx * 0.5f - ny * 0.86f)
            o[0] = pl.c2[0] + (pl.c1[0] - pl.c2[0]) * l
            o[1] = pl.c2[1] + (pl.c1[1] - pl.c2[1]) * l
            o[2] = pl.c2[2] + (pl.c1[2] - pl.c2[2]) * l
            o[3] = rim * amt * 0.8f
        }
    }

    // 37. Normal Metal
    shapeOv(EffectType.SHAPE_OV_NORMAL_METAL, "Normal Metal", "Brushed metal anisotropic highlight.", 0xFFEEEEEE, 0xFF445566, 2) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val s = abs(nx * cos(pl.a.y * TAU) + ny * sin(pl.a.y * TAU))
            o[0] = pl.c2[0] + (pl.c1[0] - pl.c2[0]) * s
            o[1] = pl.c2[1] + (pl.c1[1] - pl.c2[1]) * s
            o[2] = pl.c2[2] + (pl.c1[2] - pl.c2[2]) * s
            o[3] = sm(pl.a.x * 1.3f, 0f, d) * amt * 0.8f
        }
    }

    // 38. Normal Clay
    shapeOv(EffectType.SHAPE_OV_NORMAL_CLAY, "Normal Clay", "Matte clay ambient occlusion in crevices.", 0xFFFFFFFF, 0xFF221A18, 2) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val l = cl(-nx * 0.5f - ny * 0.8f)
            val rim = sm(pl.a.x, 0f, d)
            o[0] = pl.c2[0] + (pl.c1[0] - pl.c2[0]) * l
            o[1] = pl.c2[1] + (pl.c1[1] - pl.c2[1]) * l
            o[2] = pl.c2[2] + (pl.c1[2] - pl.c2[2]) * l
            o[3] = rim * amt * 0.65f
        }
    }

    // 39. Normal Wax
    shapeOv(EffectType.SHAPE_OV_NORMAL_WAX, "Normal Wax", "Subsurface wax glow near thin edges.", 0xFFFFAA55, 0xFFFF3311, 2) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val sss = sm(pl.a.x * 1.4f, 0f, d) * (0.5f + 0.5f * (-ny))
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = sss * amt * 0.8f
        }
    }

    // 40. Normal Glass
    shapeOv(EffectType.SHAPE_OV_NORMAL_GLASS, "Normal Glass", "Crisp glass specular rim and Fresnel edge.", 0xFFFFFFFF, 0xFF88EEFF, 2) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val fresnel = sm(pl.a.x * 0.7f, 0f, d)
            val spec = cl((-nx * 0.6f - ny * 0.8f)).let { it * it * it }
            o[0] = pl.c2[0] + (pl.c1[0] - pl.c2[0]) * spec
            o[1] = pl.c2[1] + (pl.c1[1] - pl.c2[1]) * spec
            o[2] = pl.c2[2] + (pl.c1[2] - pl.c2[2]) * spec
            o[3] = cl(fresnel * 0.5f + spec) * amt
        }
    }

    // 41. Scan Contour
    shapeOv(EffectType.SHAPE_OV_SCAN_CONTOUR, "Scan Contour", "Laser scanline sweeping inward along the shape.", 0xFF00FF88, 0xFF005522, 1) { pl ->
        Look4 { sd, _, _, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val target = pl.a.y * pl.a.x * 1.5f
            val beam = exp(-abs(d - target) / max(pl.a.x * 0.12f, 2f))
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = cl(beam) * amt
        }
    }

    // 42. Scan Radial
    shapeOv(EffectType.SHAPE_OV_SCAN_RADIAL, "Scan Radial", "Radar sweep rotating around the shape's normals.", 0xFF3DE0FF, 0xFF003344, 1) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val a = ((atan2(ny, nx) / TAU) - pl.a.y + 2f) % 1f
            val sweep = sm(0.35f, 0f, a) * sm(pl.a.x * 1.4f, 0f, d)
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = sweep * amt
        }
    }

    // 43. Flow Contour
    shapeOv(EffectType.SHAPE_OV_FLOW_CONTOUR, "Flow Contour", "Energy stream flowing around the object's perimeter.", 0xFF00DDFF, 0xFFFF4D9E, 2) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val a = atan2(ny, nx)
            val s = 0.5f + 0.5f * sin(a * 4f - pl.a.y * TAU)
            val rim = sm(pl.a.x, 0f, d)
            o[0] = pl.c1[0] + (pl.c2[0] - pl.c1[0]) * s
            o[1] = pl.c1[1] + (pl.c2[1] - pl.c1[1]) * s
            o[2] = pl.c1[2] + (pl.c2[2] - pl.c1[2]) * s
            o[3] = rim * s * amt
        }
    }

    // 44. Flow Spiral
    shapeOv(EffectType.SHAPE_OV_FLOW_SPIRAL, "Flow Spiral", "Spiral bands twisting inward from the silhouette.", 0xFFFFAA00, 0xFFFF2266, 2) { pl ->
        Look4 { sd, _, _, nx, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val s = 0.5f + 0.5f * sin(d * 0.1f + atan2(ny, nx) * 3f - pl.a.y * TAU)
            o[0] = pl.c1[0] + (pl.c2[0] - pl.c1[0]) * s
            o[1] = pl.c1[1] + (pl.c2[1] - pl.c1[1]) * s
            o[2] = pl.c1[2] + (pl.c2[2] - pl.c1[2]) * s
            o[3] = s * amt * 0.75f
        }
    }

    // 45. Flow Drip
    shapeOv(EffectType.SHAPE_OV_FLOW_DRIP, "Flow Drip", "Liquid drips pooling at the bottom edges of the shape.", 0xFF3DE0FF, 0xFF0055FF, 1) { pl ->
        Look4 { sd, px, _, _, ny, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val bot = cl(ny)
            val wave = 0.5f + 0.5f * sin(px * 0.2f + pl.a.y * TAU)
            val m = sm(pl.a.x * (0.3f + 0.7f * bot * wave), 0f, d) * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 46. Halftone Shape
    shapeOv(EffectType.SHAPE_OV_HALFTONE_SHAPE, "Halftone Shape", "Comic halftone dots that grow larger near the edge.", 0xFF111111, 0xFFFFFFFF, 1) { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val cell = max(6f, pl.a.x * 0.22f)
            val fx = (px / cell) - round(px / cell)
            val fy = (py / cell) - round(py / cell)
            val r = sqrt(fx * fx + fy * fy)
            val rad = sm(pl.a.x * 1.4f, 0f, d) * 0.48f
            val m = sm(rad + 0.05f, rad - 0.05f, r) * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 47. Stipple Shape
    shapeOv(EffectType.SHAPE_OV_STIPPLE_SHAPE, "Stipple Shape", "Ink stippling shading denser at the contour.", 0xFF1A1A1A, 0xFFFFFFFF, 1) { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val h = 0.5f + 0.5f * sin(px * 1.9f + py * 2.7f) * cos(px * 2.3f - py * 1.5f)
            val edge = sm(pl.a.x * 1.3f, 0f, d)
            val m = if (h < edge * 0.7f) amt else 0f
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 48. Topo Map
    shapeOv(EffectType.SHAPE_OV_TOPO_MAP, "Topo Map", "Topographic elevation lines mapped to shape depth.", 0xFF44FFAA, 0xFF004422, 1) { pl ->
        Look4 { sd, _, _, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val step = max(6f, pl.a.x * 0.25f)
            val frac = abs((d / step - pl.a.y) % 1f - 0.5f)
            val m = sm(0.1f, 0.03f, frac) * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 49. Sonar Shape
    shapeOv(EffectType.SHAPE_OV_SONAR_SHAPE, "Sonar Shape", "Echoing sonar rings bouncing inward from the outline.", 0xFF00FFCC, 0xFF003333, 1) { pl ->
        Look4 { sd, _, _, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val step = max(10f, pl.a.x * 0.45f)
            val frac = ((d / step - pl.a.y) % 1f + 1f) % 1f
            val m = sm(0.2f, 0f, frac) * sm(pl.a.x * 1.5f, 0f, d) * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }

    // 50. Circuit Shape
    shapeOv(EffectType.SHAPE_OV_CIRCUIT_SHAPE, "Circuit Shape", "Tech circuit traces following the object's boundary.", 0xFF00FF88, 0xFF00AAFF, 2) { pl ->
        Look4 { sd, px, py, _, _, o ->
            val d = -sd
            if (d < 0f) { o[0] = 0f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return@Look4 }
            val step = max(7f, pl.a.x * 0.25f)
            val ring = abs((d / step) % 1f - 0.5f)
            val trace = abs(((px - py) / (step * 1.5f) - pl.a.y) % 1f - 0.5f)
            val m = max(sm(0.08f, 0.02f, ring), sm(0.08f, 0.02f, trace)) * sm(pl.a.x * 1.4f, 0f, d) * amt
            o[0] = pl.c1[0]; o[1] = pl.c1[1]; o[2] = pl.c1[2]; o[3] = m
        }
    }
}
