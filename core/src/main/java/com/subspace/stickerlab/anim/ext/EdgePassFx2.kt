package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Eight additional distance-field edge effects with matching AGSL GPU ports in GpuEdgePassPorts2.kt
 * (NOT YET WIRED into EffectSpecs / MenuCategories / ExtRegistry / GpuPasses):
 * - VELVET_RIM       (Velvet rim)
 * - DOUBLE_NEON_RIM  (Double neon rim)
 * - CRYSTAL_BEVEL_RIM (Crystal bevel rim)
 * - WOOD_FRAME_RIM   (Carved wood rim)
 * - FROST_CREEP_RIM  (Frost creep rim)
 * - CARBON_EDGE_RIM  (Carbon fiber rim)
 * - CONFETTI_RIM     (Confetti border)
 * - RADAR_RING_RIM   (Radar ping rim)
 *
 * To wire in:
 * 1. Append the 8 EffectType names to enum class EffectType in data/EffectSpecs.kt
 * 2. Add them to FxCat.OUTLINE in data/MenuCategories.kt
 * 3. Call edgePassFx2() in GenReg.extFx() in anim/ext/ExtRegistry.kt
 * 4. Append + GpuEdgePassPorts2.DIST to EXTRA_DIST in anim/GpuPasses.kt
 */

// ---- 1. Velvet rim ----------------------------------------------------------------------------------

internal fun Gx.planVelvetRim(): Plan4 {
    val e = size4
    val wd = max(3f, (0.04f + p("size") * 0.12f) * e)
    val a = rad4(p("angle"))
    return Plan4(
        wd + 4f, wd * 0.25f + 4f,
        v4(wd, cos(a), sin(a), fr(sp * t)),
        v4(p("sheen"), p("nap"), p("trim"), 0f),
        c1 = col("color"), c2 = col("sheen"),
    )
}

private fun Gx.velvetRim(pl: Plan4) = Look4 { e, s, x, y, sd ->
    val wd = pl.a[0]
    val cov = cl(wd - sd + 0.5f) * cl(sd + wd * 0.2f + 0.5f)
    if (cov <= 0f) s else {
        val u0 = cl((sd + wd * 0.15f) / (wd * 1.15f))
        val g = max(0.001f, hyp4(e.gx(x, y, 1.5f), e.gy(x, y, 1.5f)))
        val nx = e.gx(x, y, 1.5f) / g; val ny = e.gy(x, y, 1.5f) / g
        val f = nx * pl.a[1] + ny * pl.a[2]
        // Velvet Fresnel: dark straight-on, luminous at grazing angles
        val rimLit = (1f - abs(f)).let { it * it } * pl.b[0]
        val nap = (noise(x / 3.2f, y / 3.2f, 2) - 0.5f) * 0.18f * pl.b[1]
        val pulse = if (sp == 0) 1f else 0.85f + 0.15f * sin(TAU * pl.a[3])
        var v = mix(pl.c1, pl.c2, cl(rimLit * pulse + (1f - u0) * 0.15f))
        v = add4(v, nap * amt)
        v = mixRgb(v, 0xFF140C14.toInt(), line4(sd - wd + 0.8f, 0.7f) * 0.45f * pl.b[2])
        overPx(s, k4(v, cov * amt))
    }
}

// ---- 2. Double neon rim -----------------------------------------------------------------------------

internal fun Gx.planDoubleNeonRim(): Plan4 {
    val e = size4
    val gap = max(2f, (0.025f + p("gap") * 0.08f) * e)
    val lw = max(1.2f, (0.008f + p("size") * 0.03f) * e)
    val pulse = if (sp == 0) 1f else 0.72f + 0.28f * sin(TAU * fr(sp * t))
    return Plan4(
        gap + lw * 4.5f + 4f, lw * 2f + 4f,
        v4(gap, lw, p("glow") * pulse, fr(sp * t)),
        v4(p("chase"), 0f, 0f, 0f),
        c1 = col("inner"), c2 = col("outer"),
    )
}

private fun Gx.doubleNeonRim(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val gap = pl.a[0]; val lw = pl.a[1]; val glow = pl.a[2]
    val d1 = abs(sd - lw * 0.7f)
    val d2 = abs(sd - (gap + lw * 1.4f))
    val core1 = exp(-(d1 / max(0.7f, lw * 0.48f)).let { it * it })
    val core2 = exp(-(d2 / max(0.7f, lw * 0.48f)).let { it * it })
    val halo1 = exp(-(d1 / max(1.4f, lw * 1.85f)).let { it * it }) * glow * win4(pl, sd)
    val halo2 = exp(-(d2 / max(1.4f, lw * 1.85f)).let { it * it }) * glow * win4(pl, sd)
    val ang = turns4(x, y)
    val ch1 = 1f - pl.b[0] * 0.55f * (0.5f + 0.5f * sin(TAU * (ang * 2f - pl.a[3])))
    val ch2 = 1f - pl.b[0] * 0.55f * (0.5f + 0.5f * sin(TAU * (ang * 2f + pl.a[3])))
    val a1 = cl((core1 + halo1 * 0.55f) * ch1) * amt
    val a2 = cl((core2 + halo2 * 0.55f) * ch2) * amt
    val t1 = add4(pl.c1, core1 * 0.65f)
    val t2 = add4(pl.c2, core2 * 0.65f)
    overPx(overPx(s, k4(t1, a1)), k4(t2, a2))
}

// ---- 3. Crystal bevel rim ---------------------------------------------------------------------------

internal fun Gx.planCrystalBevelRim(): Plan4 {
    val e = size4
    val wd = max(3f, (0.035f + p("size") * 0.11f) * e)
    val facets = i("facets").coerceAtLeast(6)
    return Plan4(
        wd + 4f, wd * 0.35f + 4f,
        v4(wd, facets.toFloat(), fr(sp * t), p("prism")),
        v4(p("shine"), 0f, 0f, 0f),
        c1 = col("color"),
    )
}

private fun Gx.crystalBevelRim(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val wd = pl.a[0]; val n = pl.a[1]
    val cov = cl(wd - sd + 0.5f) * cl(sd + wd * 0.2f + 0.5f)
    if (cov <= 0f) s else {
        val v = turns4(x, y) * n
        val f = fr(v) - 0.5f
        val idx = (v - fr(v)) / n
        val lit = cos(TAU * (idx - pl.a[2]))
        val hue = fr(idx * 2f + pl.a[2])
        val prismCol = fromHsv(hue, 0.55f * pl.a[3], 1f, 255)
        var crys = mix(pl.c1, prismCol, 0.55f * pl.a[3])
        crys = add4(crys, (lit * 0.3f + (0.5f - abs(f)) * 0.38f * pl.b[0]) * amt)
        crys = add4(crys, line4(sd - wd * 0.5f, 0.65f) * 0.38f * pl.b[0] * amt)
        crys = add4(crys, line4((0.5f - abs(f)) * 12f, 0.5f) * 0.25f * pl.b[0] * amt)
        overPx(s, k4(crys, cov * amt))
    }
}

// ---- 4. Carved wood rim -----------------------------------------------------------------------------

internal fun Gx.planWoodFrameRim(): Plan4 {
    val e = size4
    val wd = max(4f, (0.045f + p("size") * 0.12f) * e)
    val a = rad4(p("angle"))
    return Plan4(
        wd + 4f, wd * 0.3f + 4f,
        v4(wd, max(3f, e * 0.045f * p("grain")), cos(a), sin(a)),
        v4(p("bevel"), p("dark"), 0f, 0f),
        c1 = col("light"), c2 = col("dark"),
    )
}

private fun Gx.woodFrameRim(pl: Plan4) = Look4 { e, s, x, y, sd ->
    val wd = pl.a[0]; val sc = pl.a[1]
    val cov = cl(wd - sd + 0.5f) * cl(sd + wd * 0.15f + 0.5f)
    if (cov <= 0f) s else {
        val u0 = cl((sd + wd * 0.1f) / (wd * 1.1f))
        val ring = 0.5f + 0.5f * sin((sd / max(1f, wd * 0.22f) + noise(x / sc, y / sc, 3) * 3.5f) * TAU * 0.35f)
        var wdCol = mix(pl.c1, pl.c2, ring * (0.45f + 0.55f * pl.b[1]))
        val g = max(0.001f, hyp4(e.gx(x, y, 1.5f), e.gy(x, y, 1.5f)))
        val diff = (e.gx(x, y, 1.5f) * pl.a[2] + e.gy(x, y, 1.5f) * pl.a[3]) / g
        wdCol = add4(wdCol, (diff * 0.26f * pl.b[0] - (1f - sin(u0 * 3.14159f)) * 0.18f * pl.b[0]) * amt)
        wdCol = mixRgb(wdCol, pl.c2, line4(sd - wd + 0.8f, 0.7f) * 0.65f)
        overPx(s, k4(wdCol, cov * amt))
    }
}

// ---- 5. Frost creep rim -----------------------------------------------------------------------------

internal fun Gx.planFrostCreepRim(): Plan4 {
    val e = size4
    val wd = max(3f, (0.045f + p("size") * 0.15f) * e)
    val creep = if (sp == 0) 1f else 0.55f + 0.45f * sin(TAU * fr(sp * t))
    return Plan4(
        wd * 0.45f + 4f, wd * 1.15f + 4f,
        v4(wd * creep, max(3f, 0.04f * e * p("scale")), fr(sp * t), p("sparkle")),
        v4(p("rim"), 0f, 0f, 0f),
        c1 = col("ice"), c2 = col("deep"),
    )
}

private fun Gx.frostCreepRim(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val d = -sd
    val sc = pl.a[1]
    val n1 = noise(x / sc, y / sc, 4)
    val n2 = noise(x / (sc * 0.45f), y / (sc * 0.45f), 8)
    val edge = pl.a[0] * (0.45f + 0.85f * n1 + 0.3f * n2)
    val frost = sm(edge + 2.5f, edge - 3.5f, d) * cl(sd + edge + 0.5f)
    if (d < -pl.a[0] * 0.25f) s else {
        val outer = cl(pl.b[0] * 4f - sd + 0.5f) * cl(sd + 0.5f)
        val col = mix(pl.c2, pl.c1, cl(n1 * 0.7f + 0.3f))
        val spk = if (n2 > 0.79f) (n2 - 0.79f) / 0.21f * pl.a[3] * (0.5f + 0.5f * sin(TAU * (pl.a[2] * 2f + n1 * 5f))) else 0f
        val iceCol = add4(col, spk * 0.9f)
        val inside = mixRgb(s, iceCol, cl(frost * 0.85f) * amt)
        if (sd > 0f) overPx(s, k4(iceCol, outer * 0.7f * amt)) else inside
    }
}

// ---- 6. Carbon fiber rim ----------------------------------------------------------------------------

internal fun Gx.planCarbonEdgeRim(): Plan4 {
    val e = size4
    val wd = max(4f, (0.04f + p("size") * 0.12f) * e)
    val cell = max(3f, (0.012f + p("weave") * 0.03f) * e)
    return Plan4(
        wd + 4f, wd * 0.25f + 4f,
        v4(wd, cell, fr(sp * t), p("gloss")),
        v4(p("trim"), 0f, 0f, 0f),
        c1 = col("dark"), c2 = col("sheen"), c3 = col("trim"),
    )
}

private fun Gx.carbonEdgeRim(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val wd = pl.a[0]; val cell = pl.a[1]
    val cov = cl(wd - sd + 0.5f) * cl(sd + wd * 0.15f + 0.5f)
    if (cov <= 0f) s else {
        // 2x2 diagonal twill weave
        val gx = (x / cell).toInt()
        val gy = (y / cell).toInt()
        val tw = ((gx + gy) % 4 + 4) % 4
        val f = if (tw < 2) (x / cell - gx) else (y / cell - gy)
        val wv = sin(f * 3.14159f)
        var cb = mix(pl.c1, pl.c2, wv * (0.45f + 0.4f * (if (tw < 2) 1f else 0.5f)))
        val swD = fr(turns4(x, y) - pl.a[2])
        val wrap = min(swD, 1f - swD)
        val glint = exp(-(wrap / 0.1f).let { it * it }) * pl.a[3]
        cb = add4(cb, glint * 0.55f * amt)
        cb = mixRgb(cb, pl.c3, line4(sd - wd + 0.8f, 0.7f) * pl.b[0])
        overPx(s, k4(cb, cov * amt))
    }
}

// ---- 7. Confetti border -----------------------------------------------------------------------------

internal fun Gx.planConfettiRim(): Plan4 {
    val e = size4
    val wd = max(4f, (0.045f + p("size") * 0.12f) * e)
    val cell = max(3f, (0.018f + p("scale") * 0.045f) * e)
    return Plan4(
        wd + 4f, 4f,
        v4(wd, cell, fr(sp * t), p("dense")),
        v4(p("line"), 0f, 0f, 0f),
        c1 = col("base"),
    )
}

private fun Gx.confettiRim(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val wd = pl.a[0]; val cell = pl.a[1]
    val cov = cl(wd - sd + 0.5f)
    if (cov <= 0f) s else {
        val ix = (x / cell).toInt().toFloat()
        val iy = (y / cell).toInt().toFloat()
        val h1 = hash(ix.toInt(), iy.toInt(), 1)
        val h2 = hash(ix.toInt(), iy.toInt(), 2)
        val cx0 = (ix + 0.5f) * cell
        val cy0 = (iy + 0.5f) * cell
        val d = hyp4(x + 0.5f - cx0, y + 0.5f - cy0)
        val hit = if (h1 < pl.a[3]) cl(cell * 0.36f - d + 0.5f) else 0f
        val confCol = fromHsv(fr(h2 + pl.a[2]), 0.85f, 1f, 255)
        var body = mixRgb(pl.c1, confCol, hit)
        body = mixRgb(body, 0xFF22222A.toInt(), line4(sd - wd + 0.7f, 0.65f) * pl.b[0])
        overPx(s, k4(body, cov * amt))
    }
}

// ---- 8. Radar ping rim ------------------------------------------------------------------------------

internal fun Gx.planRadarRingRim(): Plan4 {
    val e = size4
    val wd = max(4f, (0.04f + p("size") * 0.14f) * e)
    return Plan4(
        wd + 5f, 4f,
        v4(wd, fr(sp * t), p("tail").coerceAtLeast(0.1f), p("rings")),
        v4(0f, 0f, 0f, 0f),
        c1 = col("color"),
    )
}

private fun Gx.radarRingRim(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val wd = pl.a[0]; val ph = pl.a[1]; val tail = pl.a[2]; val rings = pl.a[3]
    val inBand = cl(wd - sd + 0.5f) * cl(sd + 0.5f)
    if (inBand <= 0f) s else {
        val back = fr(ph - turns4(x, y))
        val sweep = exp(-(back / tail) * 2.4f)
        val edge = line4(sd - wd + 0.8f, 0.8f)
        val inner = line4(sd - wd * 0.5f, 0.6f) * rings * 0.75f
        val alpha = cl(max(edge * 0.85f, max(inner, sweep * 0.78f)) * inBand) * amt
        val lit = add4(pl.c1, exp(-(back / 0.03f).let { it * it }) * 0.55f)
        overPx(s, k4(lit, alpha))
    }
}

internal fun GenReg.edgePassFx2() {
    val L = EffectGroup.LIGHT
    fx(
        EffectType.VELVET_RIM, "Velvet rim", L,
        "A plush matte velvet border with grazing directional sheen and subtle fabric nap.",
        listOf(
            amount(def = 1f),
            size("Rim width", 0.45f),
            ang("Light angle", -125f),
            speed("Sheen breathes", 0, 4, 1),
            f("sheen", "Velvet sheen", 0f, 1f, 0.85f, TrackHint.OPACITY),
            f("nap", "Fabric nap", 0f, 1f, 0.55f, TrackHint.NOISE),
            f("trim", "Dark edge", 0f, 1f, 0.6f, TrackHint.WIDTH),
        ),
        pass { if (!on()) null else planVelvetRim().let { edgePass(it, velvetRim(it)) } },
        colors = listOf(col("color", "Velvet", 0xFF7A1C46), col("sheen", "Sheen", 0xFFFF88B8)),
        clip = false,
    )
    fx(
        EffectType.DOUBLE_NEON_RIM, "Double neon rim", L,
        "Concentric inner and outer glowing neon tubes surround the shape with an optional chase wave.",
        listOf(
            amount(def = 1f),
            size("Tube width", 0.42f),
            f("gap", "Gap between", 0f, 1f, 0.48f, TrackHint.WIDTH),
            f("glow", "Glow", 0f, 1f, 0.85f, TrackHint.OPACITY),
            f("chase", "Chase wave", 0f, 1f, 0.6f, TrackHint.OPACITY),
            speed("Pulses / loop", -4, 4, 2),
        ),
        pass { if (!on()) null else planDoubleNeonRim().let { edgePass(it, doubleNeonRim(it)) } },
        colors = listOf(col("inner", "Inner tube", 0xFF2CE6FF), col("outer", "Outer tube", 0xFFFF3DB8)),
        clip = false,
    )
    fx(
        EffectType.CRYSTAL_BEVEL_RIM, "Crystal bevel rim", L,
        "A faceted prism-tinted crystal border with bright specular creases rotating around the shape.",
        listOf(
            amount(def = 1f),
            size("Rim width", 0.45f),
            n("facets", "Facets", 6, 36, 16, TrackHint.PLAIN),
            speed("Rotates / loop", -4, 4, 1),
            f("prism", "Prism tint", 0f, 1f, 0.65f, TrackHint.SATURATION),
            f("shine", "Crease shine", 0f, 1f, 0.8f, TrackHint.OPACITY),
        ),
        pass { if (!on()) null else planCrystalBevelRim().let { edgePass(it, crystalBevelRim(it)) } },
        colors = listOf(col("color", "Crystal", 0xFFE3F5FF)),
        clip = false,
    )
    fx(
        EffectType.WOOD_FRAME_RIM, "Carved wood rim", L,
        "A warm carved wood-grain border with rounded bevel lighting and an outer crease.",
        listOf(
            amount(def = 1f),
            size("Frame width", 0.48f),
            f("grain", "Grain scale", 0.3f, 2f, 1f, TrackHint.WIDTH),
            f("dark", "Ring contrast", 0f, 1f, 0.7f, TrackHint.CONTRAST),
            f("bevel", "Bevel light", 0f, 1f, 0.75f, TrackHint.OPACITY),
            ang("Light angle", -130f),
        ),
        pass { if (!on()) null else planWoodFrameRim().let { edgePass(it, woodFrameRim(it)) } },
        colors = listOf(col("light", "Light wood", 0xFFD99E66), col("dark", "Dark grain", 0xFF6B3F1E)),
        clip = false,
    )
    fx(
        EffectType.FROST_CREEP_RIM, "Frost creep rim", L,
        "Sparkling crystalline frost creeps inward from the outline and breathes over the loop.",
        listOf(
            amount(def = 1f),
            size("Frost reach", 0.48f),
            f("scale", "Crystal size", 0.3f, 2f, 1f, TrackHint.WIDTH),
            f("sparkle", "Sparkle", 0f, 1f, 0.8f, TrackHint.OPACITY),
            f("rim", "Outer ice lip", 0f, 1f, 0.65f, TrackHint.WIDTH),
            speed("Creeps / loop", 0, 4, 1),
        ),
        pass { if (!on()) null else planFrostCreepRim().let { edgePass(it, frostCreepRim(it)) } },
        colors = listOf(col("ice", "Frost", 0xFFEAF8FF), col("deep", "Ice blue", 0xFF63B8E8)),
        clip = false,
    )
    fx(
        EffectType.CARBON_EDGE_RIM, "Carbon fiber rim", L,
        "A woven twill carbon-fiber border with an angled metallic gloss sweeping around it.",
        listOf(
            amount(def = 1f),
            size("Rim width", 0.45f),
            f("weave", "Weave size", 0.1f, 1f, 0.4f, TrackHint.WIDTH),
            f("gloss", "Gloss sweep", 0f, 1f, 0.75f, TrackHint.OPACITY),
            f("trim", "Accent line", 0f, 1f, 0.8f, TrackHint.WIDTH),
            speed("Sweeps / loop", -4, 4, 1),
        ),
        pass { if (!on()) null else planCarbonEdgeRim().let { edgePass(it, carbonEdgeRim(it)) } },
        colors = listOf(col("dark", "Fiber", 0xFF1A1D24), col("sheen", "Sheen", 0xFF565E70), col("trim", "Accent", 0xFFFF4D4D)),
        clip = false,
    )
    fx(
        EffectType.CONFETTI_RIM, "Confetti border", L,
        "A solid die-cut sticker border packed with colorful shifting confetti dots.",
        listOf(
            amount(def = 1f),
            size("Border width", 0.48f),
            f("scale", "Dot size", 0.2f, 1f, 0.45f, TrackHint.WIDTH),
            f("dense", "Density", 0.1f, 1f, 0.65f, TrackHint.NOISE),
            f("line", "Outer line", 0f, 1f, 0.5f, TrackHint.WIDTH),
            speed("Color cycle", -4, 4, 1),
        ),
        pass { if (!on()) null else planConfettiRim().let { edgePass(it, confettiRim(it)) } },
        colors = listOf(col("base", "Border", 0xFFFFFAF2)),
        clip = false,
    )
    fx(
        EffectType.RADAR_RING_RIM, "Radar ping rim", L,
        "A glowing radar sweep rotates inside a crisp concentric ring around the element.",
        listOf(
            amount(def = 1f),
            size("Ring width", 0.46f),
            f("tail", "Sweep tail", 0.1f, 0.8f, 0.35f, TrackHint.WIDTH),
            f("rings", "Mid ring", 0f, 1f, 0.7f, TrackHint.OPACITY),
            speed("Sweeps / loop", -4, 4, 1),
        ),
        pass { if (!on()) null else planRadarRingRim().let { edgePass(it, radarRingRim(it)) } },
        colors = listOf(col("color", "Radar", 0xFF2EFF8A)),
        clip = false,
    )
}
