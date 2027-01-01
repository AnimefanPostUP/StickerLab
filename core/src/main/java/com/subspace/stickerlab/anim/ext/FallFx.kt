package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/* Waterfalls that are worked out from one moment to the next ([FallRun]): falling over ledges, stones and the elements themselves. */

private const val WATER = 0; private const val CARTOON = 1; private const val GLOW = 2; private const val THICK = 3

private fun Gx.setup(by: Movers?) = FallSetup(
    i("from"), cl(p("width")), p("x") - 0.5f, i("streams").coerceIn(1, 12), cl(p("water")), i("speed"),
    i("ground"), i("stones").coerceIn(1, 12), cl(p("pool")), cl(p("splash")), cl(p("mist")), cl(p("wild")), cl(p("thick")), if (by == null) 0f else cl(p("front")), i("seed"), if (by == null) 0f else cl(p("push")),
)

private fun Gx.fall(c: Canvas): Boolean {
    if (p("water") <= 0f) return false
    // (what pours it out is needed even when it holds nothing back)
    val by = if (i("from") == FallSetup.ELEMENTS && simFramed && i(Movers.REACT) > 0) ctx.movers?.invoke(i(Movers.REACT) + Movers.STILL, m.cutElement) else movers(still = true)
    val walls = walls()
    val f = setup(by)
    val sim = LoopSim.of(listOf("fall", f, by?.key, walls?.key)) { FallRun(f, by, walls) }
    val planes = FallPicture.of(f, sim.at(t), sim.at(t - 0.034f / f.speed.coerceIn(1, 6)), t)
    val (mx, my, half) = place(FallRun.AREA)
    if (i("shown") == 1) for ((k, s) in f.ledges.withIndex()) stone(c, s, k, mx, my, 2 * half / FallRun.AREA)
    val look = i("look"); val shine = p("shine"); val foam = p("foam") * 1.6f
    val c1 = col("deep"); val c2 = col("light"); val c3 = col("foamC")
    return waterDrawn(SimPicture(FallPicture.N, planes[0], planes[1], planes[2], mx - half, my - half, FallPicture.N / (2 * half)), c, look, shine, foam, c1, c2, c3)
}

internal const val THICK_LOOK = THICK

/** Draws [pic] (how thick, how white, its light) in the way [look]. */
internal fun Gx.waterDrawn(pic: SimPicture, c: Canvas, look: Int, shine: Float, foam: Float, c1: Int, c2: Int, c3: Int): Boolean = pic.draw(this, c, FALL_WATER, null, {
    with(SimShaders) { color("c1", c1); color("c2", c2); color("c3", c3) }
    setFloatUniform("k", look.toFloat(), shine, foam, 0f)
}) { o -> color(o, look, shine, foam, c1, c2, c3) }

/** A ledge or stone: uneven, lit from above. */
private fun Gx.stone(c: Canvas, s: FallStone, k: Int, mx: Float, my: Float, size: Float) {
    val path = Path(); val ways = 48
    for (j in 0 until ways) {
        // to its edge, from its middle (it is round enough for that)
        val a = TAU * j / ways; val dx = cos(a); val dy = sin(a)
        val lx = dx * s.hx; val ly = dy * s.hy
        val x0 = s.x + lx * cos(s.turn) - ly * sin(s.turn); val y0 = s.y + lx * sin(s.turn) + ly * cos(s.turn)
        val wx = x0 - s.x; val wy = y0 - s.y
        var lo = 0.3f; var hi = 1.6f
        repeat(9) { val q = (lo + hi) / 2; if (s.far(s.x + wx * q, s.y + wy * q) < 0f) lo = q else hi = q }
        val r = lo * (1f - 0.09f * hash01(j / 2, k, 91))
        val x = mx + (s.x + wx * r) * size; val y = my + (s.y + wy * r) * size
        if (j == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    val rock = col("rock"); val high = max(s.hy, s.hx * 0.35f) * size
    c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, my + s.y * size - high, 0f, my + s.y * size + high, shade(rock, 1.35f), shade(rock, 0.5f), Shader.TileMode.CLAMP) })
}
private fun Gx.shade(c: Int, k: Float) = rgb(c ushr 24, rf(c) * k, gf(c) * k, bf(c) * k)

private fun st(a: Float, b: Float, v: Float): Float { val k = ((v - a) / (b - a)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

/** As [FALL_WATER]. */
private fun Gx.color(o: FloatArray, look: Int, shine: Float, foam: Float, c1: Int, c2: Int, c3: Int): Int {
    val r = o[0].coerceIn(0f, 1f); val l = o[2] * 2 - 1; val w = cl(o[1] * foam)
    // straight colors and cover
    var a = 0f; var k = 0f; var light = 0f; var white = 0f
    when (look) {
        CARTOON -> { a = st(0.16f, 0.24f, r); k = 1f - st(0.52f, 0.58f, r + l * 0.25f * shine); light = 0f; white = st(0.42f, 0.5f, w) }
        GLOW -> { a = r.pow(0.75f); k = 1f - r; light = 0.2f * shine; white = cl(w * 0.7f + r.pow(3) * shine * 0.6f) }
        THICK -> { a = st(0.14f, 0.3f, r); k = cl(0.4f + 0.5f * l); light = l * 0.55f * shine; white = cl(cl(l * 1.4f).pow(3) * shine + w * 0.5f) }
        else -> { a = st(0.02f, 0.5f, r); k = cl(1f - r + 0.25f * l); light = l * 0.4f * shine; white = cl(w * (0.75f + 0.5f * l) + cl(l * 1.3f).pow(3) * shine * 0.4f) }
    }
    fun ch(s: Int) = (((c1 shr s) and 255) + (((c2 shr s) and 255) - ((c1 shr s) and 255)) * k) / 255f * (1f + light)
    val body = a * ((c1 ushr 24) + ((c2 ushr 24) - (c1 ushr 24)) * k) / 255f
    val over = white * (c3 ushr 24) / 255f
    val all = over + body * (1 - over)
    if (all <= 0.002f) return 0
    fun mixed(s: Int) = (((c3 shr s) and 255) / 255f * over + cl(ch(s)) * body * (1 - over)) / all
    return rgb((all * 255f + 0.5f).toInt(), mixed(16), mixed(8), mixed(0))
}

/** Falling water: how thick, how white (foam and mist), its light. k = look, light, foam. */
internal val FALL_WATER = SimShaders.LIB + SimShaders.COLORS + """
half4 main(float2 p) {
    if (!inside(p)) return half4(0);
    float3 v = fld(p);
    float r = clamp(v.x, 0.0, 1.0); float l = v.z * 2.0 - 1.0; float w = clamp(v.y * k.z, 0.0, 1.0);
    float a; float m; float light = 0.0; float white;
    if (k.x < 0.5) {
        a = sm(0.02, 0.5, r); m = clamp(1.0 - r + 0.25 * l, 0.0, 1.0); light = l * 0.4 * k.y;
        white = clamp(w * (0.75 + 0.5 * l) + pow(clamp(l * 1.3, 0.0, 1.0), 3.0) * k.y * 0.4, 0.0, 1.0);
    } else if (k.x < 1.5) {
        a = sm(0.16, 0.24, r); m = 1.0 - sm(0.52, 0.58, r + l * 0.25 * k.y); white = sm(0.42, 0.5, w);
    } else if (k.x < 2.5) {
        a = pow(r, 0.75); m = 1.0 - r; light = 0.2 * k.y; white = clamp(w * 0.7 + r * r * r * k.y * 0.6, 0.0, 1.0);
    } else {
        a = sm(0.14, 0.3, r); m = clamp(0.4 + 0.5 * l, 0.0, 1.0); light = l * 0.55 * k.y;
        white = clamp(pow(clamp(l * 1.4, 0.0, 1.0), 3.0) * k.y + w * 0.5, 0.0, 1.0);
    }
    float4 c = mix(c1, c2, m); c.rgb = clamp(c.rgb * (1.0 + light), 0.0, 1.0);
    float b = a * c.a; float o = white * c3.a; float all = o + b * (1.0 - o);
    if (all <= 0.002) return half4(0);
    return half4(c3.rgb * o + c.rgb * b * (1.0 - o), all);
}"""

internal fun GenReg.fallFx() {
    fun only(spec: ParamSpec, on: ((String) -> Float) -> Boolean) = spec.copy(visible = on)
    /** The settings of all of them; what is named differs from the usual. */
    fun falls(background: Boolean, from: Int, ground: Int, width: Float = 0.35f, stones: Int = 3, pool: Float = 0f, react: Int = 1, front: Float = 0f, water: Float = 0.5f, mist: Float = 0.4f, splash: Float = 0.5f, fill: Int = 1, streams: Int = 3) = listOf(
        ch("from", "Falls from", from, "The whole width", "One place", "Several places", "The side", "The elements"),
        only(f("width", "How wide", 0f, 1f, width, TrackHint.WIDTH)) { k -> Math.round(k("from")) != 0 || Math.round(k("ground")) == 1 },
        only(f("x", "Across", 0f, 1f, 0.5f, TrackHint.WIDTH)) { k -> Math.round(k("from")).let { it == 1 || it == 3 } || Math.round(k("ground")).let { it == 1 || it == 3 } },
        only(n("streams", "Falls side by side", 1, 12, streams)) { k -> Math.round(k("from")) == 2 },
        f("water", "Water", 0f, 1f, water), n("speed", "Falls / loop", 1, 6, 2),
        ch("ground", "Falls over", ground, "Nothing", "Steps", "Stones", "Ledges"),
        only(n("stones", "Steps / stones", 1, 12, stones, TrackHint.PLAIN)) { k -> k("ground") > 0.5f },
        only(b("shown", "Show the stones", true)) { k -> k("ground") > 0.5f },
        f("pool", "Pool at the bottom", 0f, 1f, pool),
        f("splash", "Splashes", 0f, 1f, splash), f("mist", "Spray", 0f, 1f, mist), f("wild", "Turbulence", 0f, 1f, 0.25f), f("thick", "Thick like honey", 0f, 1f, 0f),
        ch("look", "Drawn as", WATER, "Water", "Cartoon", "Glowing", "Thick and shiny"),
        f("shine", "Light", 0f, 1f, 0.6f), f("foam", "Foam", 0f, 1f, 0.6f),
        seed(),
    ) + moved(background, fill = fill, react = react) + colliders(background) + only(f("front", "Runs over the front", 0f, 1f, front)) { k -> (background || Math.round(k(Movers.FILL)) == 1) && k(Movers.REACT) > 0.5f }
    fun colors(deep: Long = 0xFF1B78B8, light: Long = 0xFF8FD8F5) = listOf(col("deep", "Deep water", deep), col("light", "Thin water", light), col("foamC", "Foam & spray", 0xFFF7FDFF), col("rock", "Stones", 0xFF56606B))
    val draws = draw { c, _ -> fall(c) }

    fx(
        EffectType.SIM_FALL_ON, "Waterfall onto it", EffectGroup.LIGHT,
        "Water falls onto the element, splashes, runs down around it and drips off.",
        falls(false, FallSetup.STREAM, FallSetup.NOTHING, width = 0.3f, react = Movers.OWN, front = 0.06f), draws, colors = colors(), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.SIM_FALL_POUR, "Water pours out", EffectGroup.LIGHT,
        "Water runs out of the lower edge of the element and falls down, wherever it moves.",
        falls(false, FallSetup.ELEMENTS, FallSetup.NOTHING, width = 0.55f, react = Movers.OWN, splash = 0.4f), draws, colors = colors(), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.SIM_FALL_CURTAIN, "Made of falling water", EffectGroup.STYLIZE,
        "A sheet of falling water in the shape of the element.",
        falls(false, FallSetup.WHOLE, FallSetup.NOTHING, water = 0.8f, mist = 0.1f, fill = 0), draws, colors = colors(), blend = ModBlend.OVER,
    )
    fun behind(type: EffectType, label: String, says: String, params: List<ParamSpec>) = fx(type, label, EffectGroup.BACKGROUND, says, params, draws, colors = colors(), blend = ModBlend.BEHIND, clip = false)
    behind(
        EffectType.SIM_FALL_BG, "Living waterfall", "A wide waterfall behind the scene, into a pool: the elements part the water and it splashes off them.",
        falls(true, FallSetup.WHOLE, FallSetup.NOTHING, pool = 0.35f, water = 0.65f, mist = 0.6f),
    )
    behind(
        EffectType.SIM_FALL_STEPS_BG, "Cascades", "Water runs down from step to step into a pool; elements in its way turn it aside.",
        falls(true, FallSetup.STREAM, FallSetup.STEPS, width = 0.4f, stones = 3, pool = 0.25f, water = 0.6f),
    )
    behind(
        EffectType.SIM_FALL_ROCKS_BG, "Falls between stones", "Water splits at stones, foams and joins again below them.",
        falls(true, FallSetup.WHOLE, FallSetup.ROCKS, stones = 6, water = 0.6f, splash = 0.7f),
    )
    behind(
        EffectType.SIM_FALL_THIN_BG, "Thin falls", "Several thin falls side by side that turn to spray on their way down.",
        falls(true, FallSetup.STREAMS, FallSetup.NOTHING, width = 0.3f, streams = 4, pool = 0.2f, mist = 0.9f),
    )
    behind(
        EffectType.SIM_FALL_SPOUT_BG, "Water spout", "A strong jet from the side that bends down in an arc and splashes into a pool.",
        falls(true, FallSetup.SIDE, FallSetup.NOTHING, width = 0.35f, pool = 0.3f, water = 0.6f, splash = 0.7f),
    )
}
