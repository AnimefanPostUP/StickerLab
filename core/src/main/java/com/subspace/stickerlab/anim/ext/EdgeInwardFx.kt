package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/*
 * Twenty inward-moving distance-field edge effects (all animate/creep inward from the outline, d = -sd >= 0).
 * Matching AGSL GPU ports live in GpuEdgeInwardPorts.kt.
 */

internal fun Gx.planInward(reachFrac: Float = 0.22f): Plan4 {
    val e = size4
    val wd = max(3f, (0.03f + p("size") * reachFrac) * e)
    val ph = fr(sp * t)
    return Plan4(
        4f, wd + 6f,
        v4(wd, ph, p("soft"), p("count")),
        // (the last but one: how far a single ring has traveled; standing, it is shown on its way; the last: how thick the lines are)
        v4(p("freq"), p("glow"), if (sp == 0) 0.4f else ph, if (m.spec.param("lineW") == null) 1f else p("lineW")),
        c1 = col("color"), c2 = col("color2"),
    )
}

private fun Gx.inwardBand(wd: Float, d: Float): Float = sm(wd + 2f, wd * 0.55f, d) * cl(d + 0.5f)

internal fun GenReg.edgeInwardFx() {
    val L = EffectGroup.LIGHT
    val on: Gx.() -> Boolean = { amt > 0f }

    fun inwardFx(
        type: EffectType, label: String, about: String,
        c1: Long = 0xFF3DE0FF, c2: Long = 0xFFFF4D9E,
        reach: Float = 0.22f, speedDef: Int = 2, /** Made of lines: they have a thickness. */ lines: Boolean = false, /** What it has besides strength, reach and speed. */ own: String = "", /** How many of its colors it uses. */ inks: Int = 2,
        fn: Gx.(Plan4) -> Look4,
    ) = fx(
        type, label, L, about,
        listOf(
            amount(def = 0.85f),
            size("Inward reach", 0.48f),
            speed("Waves / loop", 0, 8, speedDef),
        ) + listOf(
            f("soft", "Softness", 0f, 1f, 0.5f, TrackHint.SOFTNESS),
            f("count", "Bands", 1f, 8f, 3f, TrackHint.PLAIN),
            f("freq", "Detail", 0.2f, 2f, 1f, TrackHint.WIDTH),
            f("glow", "Darkness", 0f, 1f, 0.6f, TrackHint.OPACITY),
        ).filter { it.key == own } + if (lines) listOf(lineW()) else emptyList(),
        pass { if (!on()) null else planInward(reach).let { edgePass(it, fn(it)) } },
        colors = listOf(col("color", if (inks == 1) "Color" else "Color 1", c1), col("color2", "Color 2", c2)).take(inks),
        clip = true,
    )

    // 1. Concentric ripples traveling inward
    inwardFx(EffectType.INWARD_RIPPLE, "Inward ripples", "Concentric contour ripples travel inward from the edge and fade.", own = "count", inks = 1, lines = true) { pl ->
        Look4 { _, s, _, _, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]; val band = inwardBand(wd, d)
                val q0 = 0.5f + 0.5f * sin(TAU * (d / max(2f, wd / pl.a[3]) - pl.a[1]))
                val q = if (pl.b[3] == 1f) q0 else max(q0, 1e-4f).pow(1f / pl.b[3])
                mixRgb(s, pl.c1, q * band * amt)
            }
        }
    }

    // 2. Soft inner glow sweeping inward
    inwardFx(EffectType.INWARD_GLOW_SWEEP, "Inward glow sweep", "A soft inner aura pulses and sweeps inward from the outline.", 0xFFFFD859, 0xFFFF5E7E, own = "soft") { pl ->
        Look4 { _, s, _, _, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]; val gw = max(2f, wd * (0.18f + 0.25f * pl.a[2]))
                // (from outside the edge to past the reach: nothing to see where the loop closes)
                val dist = abs(d - (pl.b[2] * (wd + 4f * gw) - 2f * gw))
                val g = exp(-(dist / gw).let { it * it }) * inwardBand(wd, d)
                mixRgb(s, mix(pl.c1, pl.c2, cl(d / wd)), g * amt)
            }
        }
    }

    // 3. Crisp bright contour ring shrinking inward
    inwardFx(EffectType.INWARD_SCAN_RING, "Inward scan ring", "A crisp glowing contour line shrinks inward from the silhouette.", 0xFF2EFFA3, 0xFFFFFFFF, inks = 1, lines = true) { pl ->
        Look4 { _, s, _, _, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]; val hw = max(1f, wd * 0.08f) * pl.b[3]
                val ln = line4(d - (pl.b[2] * (wd + 2f * hw + 1f) - hw - 0.5f), hw) * sm(wd, wd * 0.7f, d)
                mixRgb(s, pl.c1, ln * amt)
            }
        }
    }

    // 4. Frost bite creeping inward
    inwardFx(EffectType.INWARD_FROST_BITE, "Inward frost bite", "Icy blue frost crystals creep inward from the edge.", 0xFFB8ECFF, 0xFF3E92CC, own = "freq") { pl ->
        Look4 { _, s, x, y, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0] * (0.55f + 0.45f * sin(TAU * pl.a[1]))
                val nz = noise(x / max(3f, 8f * pl.b[0]), y / max(3f, 8f * pl.b[0]), 4)
                val edge = wd * (0.4f + 0.8f * nz)
                val f = sm(edge + 2f, edge - 3f, d)
                mixRgb(s, mix(pl.c2, pl.c1, nz), f * amt)
            }
        }
    }

    // 5. Dark shadow creeping inward
    inwardFx(EffectType.INWARD_SHADOW_CREEP, "Inward shadow creep", "A deep vignette-like shadow creeps inward from the outline.", 0xFF0E0B16, 0xFF2B1C3D, own = "glow", inks = 1) { pl ->
        Look4 { _, s, _, _, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0] * (0.65f + 0.35f * sin(TAU * pl.a[1]))
                val sh = sm(wd, 0f, d) * (0.65f + 0.35f * pl.b[1])
                mixRgb(s, pl.c1, sh * amt)
            }
        }
    }

    // 6. Rainbow bands marching inward
    inwardFx(EffectType.INWARD_RAINBOW_BANDS, "Inward rainbow bands", "Vibrant rainbow contour bands march continuously inward.", 0xFFFF3D7F, 0xFF3DC2FF, own = "count", inks = 0) { pl ->
        Look4 { _, s, _, _, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]; val band = inwardBand(wd, d)
                val hue = fr(d / max(3f, wd / pl.a[3]) - pl.a[1])
                mixRgb(s, fromHsv(hue, 0.85f, 1f, 255), band * 0.85f * amt)
            }
        }
    }

    // 7. Electric plasma veins reaching inward
    inwardFx(EffectType.INWARD_PLASMA_VEINS, "Inward plasma veins", "Crackling electric plasma tendrils reach inward from the rim.", 0xFFB042FF, 0xFF42E8FF, own = "freq") { pl ->
        Look4 { _, s, x, y, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]; val band = sm(wd, 0f, d) * cl(d + 0.5f)
                val sc = max(3f, 10f * pl.b[0])
                // (the noise goes round on a circle, so that it loops)
                val ox = 1.5f * cos(TAU * pl.a[1]); val oy = 1.5f * sin(TAU * pl.a[1])
                val n1 = noise(x / sc + ox, y / sc + oy, 3)
                val n2 = noise(x / sc - oy, y / sc + ox, 7)
                val vein = exp(-(abs(n1 - n2) / 0.08f).let { it * it })
                mixRgb(s, mix(pl.c1, pl.c2, vein), vein * band * amt)
            }
        }
    }

    // 8. Glowing ember heat burning inward
    inwardFx(EffectType.INWARD_HEAT_BURN, "Inward heat burn", "A glowing ember front chars and burns inward from the edge.", 0xFFFF5514, 0xFFFFE66D, own = "freq") { pl ->
        Look4 { _, s, x, y, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]
                val nz = noise(x / max(3f, 9f * pl.b[0]), y / max(3f, 9f * pl.b[0]), 2)
                val front = wd * (0.4f + 0.6f * nz) * (0.7f + 0.3f * sin(TAU * pl.a[1]))
                val ember = exp(-((d - front) / max(1.5f, wd * 0.14f)).let { it * it })
                val char = sm(front + 2f, front - 2f, d) * 0.65f
                var o = mixRgb(s, 0xFF1A120E.toInt(), char * amt)
                o = mixRgb(o, mix(pl.c1, pl.c2, ember), ember * amt)
                o
            }
        }
    }

    // 9. Halftone dots fading inward
    inwardFx(EffectType.INWARD_HALFTONE_FADE, "Inward halftone", "Screentone dots fade smoothly inward from the outline.", 0xFF1C1C26, 0xFFFF4D8D, own = "freq", inks = 1) { pl ->
        Look4 { _, s, x, y, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]; val cell = max(3f, 7f * pl.b[0])
                val cx0 = (floorOf(x / cell) + 0.5f) * cell
                val cy0 = (floorOf(y / cell) + 0.5f) * cell
                val dist = hyp4(x + 0.5f - cx0, y + 0.5f - cy0)
                val dens = cl(1f - d / wd) * (0.75f + 0.25f * sin(TAU * pl.a[1]))
                val dot = cl(cell * 0.45f * dens - dist + 0.5f)
                mixRgb(s, pl.c1, dot * amt)
            }
        }
    }

    // 10. Gold leaf flaking inward
    inwardFx(EffectType.INWARD_GOLD_LEAF, "Inward gold leaf", "Gilded metallic gold leaf flakes inward along the silhouette.", 0xFFF2C14E, 0xFFFFF4B8, own = "freq") { pl ->
        Look4 { _, s, x, y, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]
                val nz = noise(x / max(3f, 7f * pl.b[0]), y / max(3f, 7f * pl.b[0]), 5)
                val cov = sm(wd * nz, wd * nz - 2f, d) * sm(0.35f, 0.55f, nz)
                val glint = 0.5f + 0.5f * sin(TAU * (turns4(x, y) * 2f - pl.a[1]))
                mixRgb(s, mix(pl.c1, pl.c2, glint), cov * amt)
            }
        }
    }

    // 11. Neon echoes collapsing inward
    inwardFx(EffectType.INWARD_NEON_ECHO, "Inward neon echoes", "Multiple glowing neon contour lines collapse inward.", 0xFF00F5D4, 0xFFFF2E93, own = "count", lines = true) { pl ->
        Look4 { _, s, _, _, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]; val band = inwardBand(wd, d)
                val q = fr(d / max(3f, wd / pl.a[3]) - pl.a[1])
                val ln = exp(-((q - 0.5f) / (0.16f * pl.b[3])).let { it * it })
                mixRgb(s, mix(pl.c1, pl.c2, cl(d / wd)), ln * band * amt)
            }
        }
    }

    // 12. Dark ink bleeding inward
    inwardFx(EffectType.INWARD_INK_BLEED, "Inward ink bleed", "Dark liquid ink bleeds inward from the outline with organic edges.", 0xFF14141E, 0xFF3A3A58, own = "freq", inks = 1) { pl ->
        Look4 { _, s, x, y, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0] * (0.6f + 0.4f * sin(TAU * pl.a[1]))
                val nz = noise(x / max(3f, 11f * pl.b[0]), y / max(3f, 11f * pl.b[0]), 9)
                val ink = sm(wd * (0.3f + 0.9f * nz), wd * (0.3f + 0.9f * nz) - 3f, d)
                mixRgb(s, pl.c1, ink * 0.85f * amt)
            }
        }
    }

    // 13. Pixelated blocks marching inward
    inwardFx(EffectType.INWARD_PIXEL_DISSOLVE, "Inward pixel rim", "Crisp pixel blocks march inward from the silhouette.", 0xFF4CC9F0, 0xFFF72585, own = "freq") { pl ->
        Look4 { _, s, x, y, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]; val cell = max(3f, 6f * pl.b[0])
                val ix = (x / cell).toInt(); val iy = (y / cell).toInt()
                val h = hash(ix, iy, 1)
                val reach = wd * (0.4f + 0.8f * h) * (0.7f + 0.3f * sin(TAU * (pl.a[1] + h)))
                val hit = if (d < reach) 1f else 0f
                mixRgb(s, mix(pl.c1, pl.c2, h), hit * 0.85f * amt)
            }
        }
    }

    // 14. Iridescent holographic band sweeping inward
    inwardFx(EffectType.INWARD_HOLO_FOIL, "Inward holo foil", "An iridescent holographic foil band sweeps inward from the rim.", 0xFFFFFFFF, 0xFF70E0FF, inks = 0) { pl ->
        Look4 { _, s, x, y, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]; val band = inwardBand(wd, d)
                val hue = fr(turns4(x, y) * 2f + d / max(4f, wd) - pl.a[1])
                mixRgb(s, fromHsv(hue, 0.7f, 1f, 255), band * 0.75f * amt)
            }
        }
    }

    // 15. High-contrast zebra stripes pulsing inward
    inwardFx(EffectType.INWARD_ZEBRA_PULSE, "Inward zebra bands", "High-contrast contour stripes pulse inward along the edge.", 0xFFFFFFFF, 0xFF14141C, own = "count", lines = true) { pl ->
        Look4 { _, s, _, _, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]; val band = inwardBand(wd, d)
                val q = fr(d / max(3f, wd / pl.a[3]) - pl.a[1])
                val st = if (q < min(0.95f, 0.5f * pl.b[3])) 1f else 0f
                mixRgb(s, if (st > 0.5f) pl.c1 else pl.c2, band * amt)
            }
        }
    }

    // 16. Toxic green acid-etched rim
    inwardFx(EffectType.INWARD_ACID_ETCH, "Inward acid etch", "A glowing toxic green acid rim eats inward from the outline.", 0xFF70FF1F, 0xFF1A3A10, own = "freq") { pl ->
        Look4 { _, s, x, y, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]
                val nz = noise(x / max(3f, 8f * pl.b[0]), y / max(3f, 8f * pl.b[0]), 6)
                val f = wd * (0.45f + 0.65f * nz) * (0.7f + 0.3f * sin(TAU * pl.a[1]))
                val rim = exp(-((d - f) / max(1.5f, wd * 0.15f)).let { it * it })
                val dark = sm(f + 2f, f - 2f, d) * 0.6f
                mixRgb(mixRgb(s, pl.c2, dark * amt), pl.c1, rim * amt)
            }
        }
    }

    // 17. Plush velvet shading deepening inward
    inwardFx(EffectType.INWARD_VELVET_SHADE, "Inward velvet shade", "Soft plush velvet shading deepens inward from the silhouette.", 0xFF8A1C4A, 0xFFFF9EC4) { pl ->
        Look4 { _, s, _, _, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]
                val u = cl(d / wd)
                val pulse = 0.75f + 0.25f * sin(TAU * pl.a[1])
                val v = sin(u * 3.14159f) * sm(wd, 0f, d) * pulse
                mixRgb(s, mix(pl.c1, pl.c2, 1f - u), v * 0.85f * amt)
            }
        }
    }

    // 18. Twinkling starlight dust drifting inward
    inwardFx(EffectType.INWARD_SPARKLE_DUST, "Inward sparkle dust", "Twinkling starlight specks drift inward from the outline.", 0xFFFFFFFF, 0xFFFFE066, own = "freq") { pl ->
        Look4 { _, s, x, y, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]; val band = sm(wd, 0f, d) * cl(d + 0.5f)
                val cell = max(3f, 6f * pl.b[0])
                val ix = (x / cell).toInt(); val iy = (y / cell).toInt()
                val h = hash(ix, iy, 4)
                val tw = if (h > 0.72f) (0.5f + 0.5f * sin(TAU * (pl.a[1] + h * 3f))) else 0f
                mixRgb(s, mix(pl.c2, pl.c1, tw), tw * band * amt)
            }
        }
    }

    // 19. Radar/sonar rings imploding toward center
    inwardFx(EffectType.INWARD_SONAR_IMPLODE, "Inward sonar", "Glowing sonar rings implode inward toward the center.", 0xFF2EFF8A, 0xFF0A3D22, own = "count", inks = 1, lines = true) { pl ->
        Look4 { _, s, _, _, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]; val band = inwardBand(wd, d)
                val q = fr(d / max(3f, wd / pl.a[3]) - pl.a[1])
                val ring = exp(-((q - 0.5f) / (0.12f * pl.b[3])).let { it * it })
                mixRgb(s, pl.c1, ring * band * amt)
            }
        }
    }

    // 20. Liquid chrome bevel sheen rolling inward
    inwardFx(EffectType.INWARD_CHROME_BEVEL, "Inward chrome bevel", "A liquid chrome sheen rolls inward along a raised inner bevel.", 0xFFE8F1FA, 0xFF2A3444) { pl ->
        Look4 { _, s, x, y, sd ->
            val d = -sd; if (A(s) == 0 || d < 0f) s else {
                val wd = pl.a[0]; val u = cl(d / wd)
                val band = sm(wd, 0f, d)
                val hz = 0.5f + 0.5f * sin(u * 3.14159f * 2f - pl.a[1] * TAU + turns4(x, y) * TAU)
                mixRgb(s, mix(pl.c2, pl.c1, hz), band * 0.85f * amt)
            }
        }
    }
}

private fun floorOf(v: Float) = kotlin.math.floor(v)
