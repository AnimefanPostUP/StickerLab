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
 * Five distance-field edge effects with matching AGSL GPU ports in GpuEdgePassPorts.kt:
 * - CHROME_RIM: raised polished liquid-chrome border with horizon reflection and sweeping glint.
 * - SCALLOP_OUTLINE: decorative scalloped cookie/badge border with optional inner stitch ring.
 * - BURN_RIM: charred toasted border with a glowing ember crack line.
 * - HOLO_RIM: prismatic iridescent holographic foil edge shifting around the shape.
 * - WAX_SEAL_RIM: thick organic uneven wax-seal lip with raised inner ring and bevel lighting.
 *
 * All sizes scale with [size4]. All animations repeat an integer number of times per loop.
 */

// ---- 1. Chrome rim ----------------------------------------------------------------------------------

internal fun Gx.planChromeRim(): Plan4 {
    val e = size4
    val wd = max(3f, (0.03f + p("size") * 0.1f) * e)
    val a = rad4(p("angle"))
    return Plan4(
        wd + 4f, wd * 0.35f + 4f,
        v4(wd, cos(a), sin(a), fr(sp * t)),
        v4(p("shine"), p("tint"), p("curve"), 0f),
        c1 = col("color"), c2 = col("sky"), c3 = col("ground"),
    )
}

private fun Gx.chromeRim(pl: Plan4) = Look4 { e, s, x, y, sd ->
    val wd = pl.a[0]
    val cov = cl(wd - sd + 0.5f) * cl(sd + wd * 0.25f + 0.5f)
    if (cov <= 0f) s else {
        val u0 = cl((sd + wd * 0.2f) / (wd * 1.2f))
        val arch = sin(u0 * 3.14159f)
        val g = max(0.001f, hyp4(e.gx(x, y, 1.5f), e.gy(x, y, 1.5f)))
        val nx = e.gx(x, y, 1.5f) / g
        val ny = e.gy(x, y, 1.5f) / g
        // Horizon reflection bends across the rounded bevel profile
        val ry = ny * (0.45f + 0.75f * pl.b[2]) + (u0 - 0.5f) * (1.6f * pl.b[2] + 0.4f)
        val hz = sm(-0.18f, 0.18f, ry)
        val env = mix(pl.c2, pl.c3, hz)
        var rim = mix(env, pl.c1, 0.55f + 0.45f * pl.b[1])
        // Crisp dark horizon band in the middle of the chrome tube
        val band = exp(-((ry) / 0.13f).let { it * it })
        rim = mixRgb(rim, 0xFF141824.toInt(), band * 0.65f * pl.b[0])
        // Directional specular crest + sweeping highlight around the perimeter
        val spec = max(0f, nx * pl.a[1] + ny * pl.a[2])
        val sweepD = fr(turns4(x, y) - pl.a[3])
        val wrap = min(sweepD, 1f - sweepD)
        val sweep = exp(-(wrap / 0.09f).let { it * it }) * pl.b[0]
        rim = add4(rim, (arch * 0.28f + spec * spec * 0.55f + sweep * 0.75f) * amt)
        // Thin dark edge line so chrome reads on bright backgrounds
        rim = mixRgb(rim, 0xFF181C26.toInt(), line4(sd - wd + 0.7f, 0.65f) * 0.55f)
        overPx(s, k4(rim, cov * amt))
    }
}

// ---- 2. Scallop outline -----------------------------------------------------------------------------

internal fun Gx.planScallop(): Plan4 {
    val e = size4
    val wd = max(3f, (0.03f + p("size") * 0.1f) * e)
    val count = i("count").coerceAtLeast(6)
    val amp = wd * (0.25f + 0.55f * p("depth"))
    return Plan4(
        wd + amp + 4f, 4f,
        v4(wd, amp, count.toFloat(), fr(sp * t)),
        v4(p("stitch"), p("shadow"), if (i("sharp") == 1) 1f else 0f, 0f),
        c1 = col("color"), c2 = col("accent"),
    )
}

private fun Gx.scallop(pl: Plan4) = Look4 { e, s, x, y, sd ->
    val wd = pl.a[0]; val amp = pl.a[1]; val count = pl.a[2]
    val q = abs(fr(turns4(x, y) * count - pl.a[3]) - 0.5f) * 2f
    val wave = if (pl.b[2] > 0.5f) 1f - q else cos(q * 1.5708f)
    val edgeD = wd + amp * wave
    val cov = cl(edgeD - sd + 0.5f)
    val sh = sm(edgeD + 3f, edgeD - 2.5f, e.sd(x - wd * 0.22f, y - wd * 0.35f)) * 0.4f * pl.b[1]
    val stRing = line4(sd - wd * 0.55f, max(0.6f, wd * 0.08f)) * sm(0.45f, 0.5f, abs(fr(turns4(x, y) * count * 2f - pl.a[3]) - 0.5f)) * pl.b[0]
    val body = mixRgb(pl.c1, pl.c2, stRing)
    val out = overPx(s, k4(body, cov * amt))
    overPx(out, k4(0xFF000000.toInt(), sh * cl(sd + 0.5f)))
}

// ---- 3. Burn rim ------------------------------------------------------------------------------------

internal fun Gx.planBurnRim(): Plan4 {
    val e = size4
    val wd = max(3f, (0.04f + p("size") * 0.12f) * e)
    val jag = max(2f, wd * 0.85f * p("rough"))
    val scale = max(4f, 0.055f * e)
    val flick = if (sp == 0) 0f else sin(TAU * sp * t) * 0.18f
    return Plan4(
        wd + jag + 4f, wd * 0.55f + 4f,
        v4(wd, jag, scale, fr(sp * t)),
        v4(p("ember") * (1f + flick), p("char"), p("cut"), 0f),
        c1 = col("char"), c2 = col("ember"), c3 = col("core"),
    )
}

private fun Gx.burnRim(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val wd = pl.a[0]; val jag = pl.a[1]; val sc = pl.a[2]
    val n1 = noise(x / sc, y / sc, 2)
    val n2 = noise(x / (sc * 0.42f), y / (sc * 0.42f), 5)
    val wob = ((n1 - 0.5f) * 1.4f + (n2 - 0.5f) * 0.6f) * jag
    val d = sd + wob
    val rimEdge = wd * 0.55f
    val charBand = sm(rimEdge + wd * 0.35f, rimEdge - wd * 0.65f, d) * cl(d + wd * 0.55f)
    val alphaOut = if (pl.b[2] > 0.5f) cl(0.5f - (d - rimEdge)) else 1f
    val charAmt = sm(rimEdge - wd * 0.5f, rimEdge, d) * pl.b[1] * amt
    val emberDist = abs(d - (rimEdge - wd * 0.18f))
    val pulseN = 0.65f + 0.35f * sin(TAU * (pl.a[3] + n1 * 2f))
    val ember = exp(-(emberDist / max(1.2f, wd * 0.18f)).let { it * it }) * pl.b[0] * pulseN * amt
    val core = exp(-(emberDist / max(0.8f, wd * 0.08f)).let { it * it }) * pl.b[0] * pulseN * amt
    var o = mixRgb(s, pl.c1, charAmt * cl(charBand * 1.4f))
    o = mixRgb(o, pl.c2, cl(ember))
    o = mixRgb(o, pl.c3, cl(core * 0.85f))
    val outsideChar = if (pl.b[2] > 0.5f) 0 else overPx(o, k4(mixRgb(pl.c1, pl.c2, ember), cl(rimEdge - d + 0.5f) * cl(sd + 0.5f) * pl.b[1] * amt))
    if (pl.b[2] > 0.5f) fade(o, alphaOut) else outsideChar
}

// ---- 4. Holographic rim -----------------------------------------------------------------------------

internal fun Gx.planHoloRim(): Plan4 {
    val e = size4
    val wd = max(3f, (0.03f + p("size") * 0.11f) * e)
    return Plan4(
        wd + 5f, wd * 0.3f + 4f,
        v4(wd, i("cycles").toFloat().coerceAtLeast(1f), fr(sp * t), p("glow")),
        v4(p("shimmer"), p("sat"), p("gap") * wd * 0.7f, 0f),
        c1 = col("tint"),
    )
}

private fun Gx.holoRim(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val wd = pl.a[0]; val cyc = pl.a[1]; val ph = pl.a[2]; val glow = pl.a[3]
    val d = sd - pl.b[2]
    val body = cl(wd - d + 0.5f) * cl(d + wd * 0.2f + 0.5f)
    val halo = if (d > wd) exp(-(d - wd) / max(1.5f, wd * 0.55f)) * glow * win4(pl, sd) else 0f
    val a = max(body, halo) * amt
    if (a <= 0f) s else {
        val hue = fr(turns4(x, y) * cyc - ph + d / max(1f, wd * 1.4f) * pl.b[0])
        val rainbow = fromHsv(hue, 0.35f + 0.65f * pl.b[1], 1f, 255)
        val foil = mixRgb(rainbow, pl.c1, 0.22f)
        val spark = exp(-((fr(turns4(x, y) * cyc * 2f + ph * 2f) - 0.5f) / 0.08f).let { it * it }) * pl.b[0] * 0.55f
        val lit = add4(foil, spark)
        overPx(s, k4(lit, a))
    }
}

// ---- 5. Wax seal rim --------------------------------------------------------------------------------

internal fun Gx.planWaxSealRim(): Plan4 {
    val e = size4
    val wd = max(4f, (0.045f + p("size") * 0.12f) * e)
    val a = rad4(p("angle"))
    return Plan4(
        wd * 1.65f + 5f, wd * 0.3f + 4f,
        v4(wd, cos(a), sin(a), fr(sp * t)),
        v4(p("wobble"), p("ring"), p("gloss"), 0f),
        c1 = col("wax"), c2 = col("shadow"),
    )
}

private fun Gx.waxSealRim(pl: Plan4) = Look4 { e, s, x, y, sd ->
    val wd = pl.a[0]; val lx = pl.a[1]; val ly = pl.a[2]
    val ang = turns4(x, y) * TAU
    val wob = (sin(ang * 5f + 0.4f) * 0.45f + sin(ang * 9f + 1.8f) * 0.25f + sin(ang * 3f + 2.6f) * 0.3f) * wd * 0.38f * pl.b[0]
    val edge = wd + wob
    val cov = cl(edge - sd + 0.5f)
    if (cov <= 0f) {
        val sh = sm(edge + 3.5f, edge - 2f, e.sd(x - wd * 0.18f, y - wd * 0.26f)) * 0.42f * amt
        overPx(s, k4(0xFF000000.toInt(), sh))
    } else {
        // Thick rolled lip at edge, sunken flat center inside
        val lipPos = (sd - (edge - wd * 0.36f)) / max(1f, wd * 0.36f)
        val lip = exp(-(lipPos * lipPos) * 1.4f)
        val g = max(0.001f, hyp4(e.gx(x, y, 2f), e.gy(x, y, 2f)))
        val nx = e.gx(x, y, 2f) / g
        val ny = e.gy(x, y, 2f) / g
        val diff = nx * lx + ny * ly
        val innerRing = line4(sd - wd * 0.24f, max(0.9f, wd * 0.08f)) * pl.b[1]
        var wax = mixRgb(pl.c1, pl.c2, cl(-diff * 0.45f + (1f - lip) * 0.12f))
        wax = add4(wax, (max(0f, diff) * 0.24f * (0.4f + 0.6f * lip) + innerRing * 0.25f) * amt)
        val gloss = max(0f, diff).let { it * it * it * it } * pl.b[2] * lip * 0.65f * amt
        wax = add4(wax, gloss)
        val base = overPx(s, k4(wax, cov * amt))
        base
    }
}

internal fun GenReg.edgePassFx() {
    val L = EffectGroup.LIGHT
    val on: Gx.() -> Boolean = { amt > 0f }
    fx(
        EffectType.CHROME_RIM, "Chrome rim", L,
        "A rounded liquid-chrome metallic border with horizon reflection and a sweeping highlight.",
        listOf(
            amount(def = 1f),
            size("Rim width", 0.45f),
            ang("angle", "Light angle", -125f),
            speed("Glint sweeps", -4, 4, 1),
            f("shine", "Glint strength", 0f, 1f, 0.85f, TrackHint.OPACITY),
            f("tint", "Chrome tint", 0f, 1f, 0.35f, TrackHint.SATURATION),
            f("curve", "Roundness", 0f, 1f, 0.65f, TrackHint.SOFTNESS),
        ),
        pass { if (!on()) null else planChromeRim().let { edgePass(it, chromeRim(it)) } },
        colors = listOf(col("color", "Metal", 0xFFDCE4EE), col("sky", "Top reflection", 0xFFF4FAFF), col("ground", "Bottom reflection", 0xFF3A4458)),
        clip = false,
    )
    fx(
        EffectType.SCALLOP_OUTLINE, "Scalloped badge edge", L,
        "A decorative scalloped cookie-cutter border with an optional dashed inner stitch ring.",
        listOf(
            amount(def = 1f),
            size("Border width", 0.45f),
            n("count", "Scallops", 6, 48, 18, TrackHint.PLAIN),
            f("depth", "Scallop depth", 0f, 1f, 0.6f, TrackHint.HEIGHT),
            speed("Rotates / loop", -4, 4, 1),
            f("stitch", "Inner stitch", 0f, 1f, 0.7f, TrackHint.OPACITY),
            f("shadow", "Drop shadow", 0f, 1f, 0.45f, TrackHint.OPACITY),
            b("sharp", "Pointed teeth", false),
        ),
        pass { if (!on()) null else planScallop().let { edgePass(it, scallop(it)) } },
        colors = listOf(col("color", "Border", 0xFFFFF7E6), col("accent", "Stitch", 0xFFD96459)),
        clip = false,
    )
    fx(
        EffectType.BURN_RIM, "Burned ember edge", L,
        "A charred scorched border with a glowing ember crack line that pulses around the outline.",
        listOf(
            amount(def = 1f),
            size("Burn width", 0.48f),
            f("rough", "Jaggedness", 0f, 1f, 0.65f, TrackHint.NOISE),
            f("ember", "Ember glow", 0f, 1f, 0.85f, TrackHint.OPACITY),
            f("char", "Char darkness", 0f, 1f, 0.85f, TrackHint.OPACITY),
            speed("Pulses / loop", 0, 8, 2),
            b("cut", "Burn away outside", false),
        ),
        pass { if (!on()) null else planBurnRim().let { edgePass(it, burnRim(it)) } },
        colors = listOf(col("char", "Char", 0xFF1F1612), col("ember", "Ember", 0xFFFF5514), col("core", "Hot core", 0xFFFFEA70)),
        clip = false,
    )
    fx(
        EffectType.HOLO_RIM, "Holographic rim", L,
        "A shimmering iridescent foil outline that shifts through prismatic rainbow hues.",
        listOf(
            amount(def = 1f),
            size("Rim width", 0.42f),
            n("cycles", "Rainbow cycles", 1, 6, 2, TrackHint.PLAIN),
            speed("Shifts / loop", -4, 4, 1),
            f("glow", "Outer glow", 0f, 1f, 0.5f, TrackHint.OPACITY),
            f("shimmer", "Foil shimmer", 0f, 1f, 0.7f, TrackHint.SATURATION),
            f("sat", "Saturation", 0f, 1f, 0.75f, TrackHint.SATURATION),
            f("gap", "Gap from edge", 0f, 1f, 0f, TrackHint.WIDTH),
        ),
        pass { if (!on()) null else planHoloRim().let { edgePass(it, holoRim(it)) } },
        colors = listOf(col("tint", "Foil tint", 0xFFE8F6FF)),
        clip = false,
    )
    fx(
        EffectType.WAX_SEAL_RIM, "Wax seal edge", L,
        "A thick, organic, uneven wax-seal lip with a raised inner ring and glossy bevel shading.",
        listOf(
            amount(def = 1f),
            size("Seal width", 0.5f),
            ang("angle", "Light angle", -130f),
            f("wobble", "Uneven melt", 0f, 1f, 0.65f, TrackHint.NOISE),
            f("ring", "Inner ridge", 0f, 1f, 0.75f, TrackHint.OPACITY),
            f("gloss", "Wax shine", 0f, 1f, 0.7f, TrackHint.OPACITY),
        ),
        pass { if (!on()) null else planWaxSealRim().let { edgePass(it, waxSealRim(it)) } },
        colors = listOf(col("wax", "Wax", 0xFFA61C2E), col("shadow", "Crease shade", 0xFF420812)),
        clip = false,
    )
}
