package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.sqrt

/**
 * A simple camera filter as phone camera and photo apps have them: one fixed grade. Every filter
 * runs the same steps ([CamLooks.grade] on the CPU, [GpuRecolorsCam] on the GPU) with its own values:
 * black & white, exposure, white balance, contrast and S-curve, channel gains, saturation, split
 * toning (shadow / highlight tint), faded blacks, then vignette and grain (both adjustable).
 */
class CamLook(
    val label: String,
    val desc: String,
    val bright: Float = 1f,
    val warm: Float = 0f,
    val tint: Float = 0f,
    val contrast: Float = 1f,
    val curve: Float = 0f,
    val sat: Float = 1f,
    val fade: Float = 0f,
    val mono: Boolean = false,
    val gain: FloatArray = floatArrayOf(1f, 1f, 1f),
    val shadow: Int = 0xFF808080.toInt(),
    val shadowK: Float = 0f,
    val high: Int = 0xFF808080.toInt(),
    val highK: Float = 0f,
    val vignette: Float = 0f,
    val grain: Float = 0f,
) {
    /**
     * This look with the user's own trim on top: [exposure], [warmth] and [color] (saturation), each
     * −1..1 and 0 as the look is.
     */
    fun tuned(exposure: Float, warmth: Float, color: Float): CamLook =
        if (exposure == 0f && warmth == 0f && color == 0f) this
        else CamLook(label, desc, bright * (1f + 0.5f * exposure), warm + warmth, tint, contrast, curve, sat * (1f + color), fade, mono, gain, shadow, shadowK, high, highK, vignette, grain)
}

object CamLooks {
    val LOOKS: Map<EffectType, CamLook> = linkedMapOf(
        EffectType.CAM_VIVID to CamLook("Vivid", "Punchy colors and a little more contrast.", contrast = 1.12f, curve = 0.15f, sat = 1.4f),
        EffectType.CAM_VIVID_WARM to CamLook("Vivid warm", "Punchy colors with a warm, sunny white balance.", contrast = 1.1f, curve = 0.15f, sat = 1.35f, warm = 0.6f),
        EffectType.CAM_VIVID_COOL to CamLook("Vivid cool", "Punchy colors with a cool, fresh white balance.", contrast = 1.1f, curve = 0.15f, sat = 1.35f, warm = -0.6f),
        EffectType.CAM_DRAMATIC to CamLook("Dramatic", "Hard contrast, toned-down colors and dark corners.", contrast = 1.35f, curve = 0.3f, sat = 0.75f, bright = 0.9f, vignette = 0.35f),
        EffectType.CAM_DRAMATIC_WARM to CamLook("Dramatic warm", "Hard contrast and dark corners with a warm brown cast.", contrast = 1.35f, curve = 0.3f, sat = 0.8f, warm = 0.7f, bright = 0.9f, vignette = 0.35f),
        EffectType.CAM_DRAMATIC_COOL to CamLook("Dramatic cool", "Hard contrast and dark corners with a cold steel-blue cast.", contrast = 1.35f, curve = 0.3f, sat = 0.75f, warm = -0.7f, bright = 0.9f, vignette = 0.35f),
        EffectType.CAM_MONO to CamLook("Mono", "Clean, neutral black & white.", mono = true, contrast = 1.05f),
        EffectType.CAM_SILVERTONE to CamLook("Silvertone", "Soft black & white with lifted, silvery blacks and a cool touch.", mono = true, contrast = 0.9f, fade = 0.1f, shadow = 0xFF6E7C96.toInt(), shadowK = 0.25f, grain = 0.15f),
        EffectType.CAM_CHARCOAL to CamLook("Charcoal", "Deep, hard black & white with dark corners.", mono = true, contrast = 1.3f, curve = 0.3f, bright = 0.86f, vignette = 0.45f, grain = 0.2f),
        EffectType.CAM_SUNNY to CamLook("Sunny", "Bright and warm, like a summer afternoon.", bright = 1.07f, warm = 0.7f, sat = 1.1f, high = 0xFFFFD27A.toInt(), highK = 0.2f),
        EffectType.CAM_CHILLY to CamLook("Chilly", "Cold and clear, like a winter morning.", bright = 1.04f, warm = -0.8f, sat = 0.85f, shadow = 0xFF5878A8.toInt(), shadowK = 0.25f),
        EffectType.CAM_PASTEL to CamLook("Pastel", "Soft, light and dreamy: faded blacks and gentle colors.", bright = 1.08f, contrast = 0.8f, sat = 0.7f, fade = 0.14f, high = 0xFFFFC6DA.toInt(), highK = 0.2f),
        EffectType.CAM_ROSY to CamLook("Rosy", "A soft pink glow in the highlights.", bright = 1.03f, tint = -0.4f, high = 0xFFFF9FC2.toInt(), highK = 0.35f, fade = 0.04f),
        EffectType.CAM_PEACHY to CamLook("Peachy", "Warm peach highlights and soft, lifted shadows.", warm = 0.4f, high = 0xFFFFB98A.toInt(), highK = 0.35f, fade = 0.07f, contrast = 0.92f),
        EffectType.CAM_MINT to CamLook("Mint", "Fresh green-teal shadows and clean highlights.", sat = 0.85f, shadow = 0xFF5AC8A8.toInt(), shadowK = 0.4f, fade = 0.05f, bright = 1.03f),
        EffectType.CAM_LAVENDER to CamLook("Lavender", "Purple shadows and pink highlights.", sat = 0.85f, shadow = 0xFF8A70C8.toInt(), shadowK = 0.4f, high = 0xFFFFC2E0.toInt(), highK = 0.2f, fade = 0.06f),
        EffectType.CAM_CRISP to CamLook("Crisp", "Clean pop: a strong S-curve, slightly richer colors.", contrast = 1.1f, curve = 0.45f, sat = 1.12f),
        EffectType.CAM_MOODY to CamLook("Moody", "Darker, desaturated, teal shadows and dark corners.", bright = 0.88f, sat = 0.6f, contrast = 1.1f, shadow = 0xFF3C7C84.toInt(), shadowK = 0.35f, fade = 0.05f, vignette = 0.4f),
        EffectType.CAM_PORTRAIT_FILM to CamLook("Portrait film", "Warm, soft portrait film: gentle contrast, warm skin, light grain.", warm = 0.35f, contrast = 0.92f, sat = 0.9f, fade = 0.05f, high = 0xFFFFC898.toInt(), highK = 0.2f, grain = 0.15f),
        EffectType.CAM_SLIDE_FILM to CamLook("Slide film", "Saturated slide film: deep colors, deep blacks, cool shadows.", contrast = 1.2f, curve = 0.25f, sat = 1.45f, shadow = 0xFF3050A0.toInt(), shadowK = 0.25f, vignette = 0.25f, grain = 0.1f),
        EffectType.CAM_INSTANT to CamLook("Instant print", "Instant camera print: faded, green shadows, creamy yellow highlights.", contrast = 0.85f, fade = 0.1f, sat = 0.85f, shadow = 0xFF4C8C70.toInt(), shadowK = 0.3f, high = 0xFFFFE6A0.toInt(), highK = 0.3f, vignette = 0.3f, grain = 0.15f),
        EffectType.CAM_SEVENTIES to CamLook("70s", "Old 70s print: orange-yellow cast, faded and soft.", warm = 0.6f, tint = 0.2f, sat = 0.75f, fade = 0.12f, contrast = 0.88f, high = 0xFFFFC060.toInt(), highK = 0.3f, grain = 0.2f),
        EffectType.CAM_DESERT to CamLook("Desert", "Dusty sand tones: warm and low in color.", warm = 0.55f, sat = 0.6f, gain = floatArrayOf(1.05f, 1f, 0.9f), fade = 0.06f, bright = 1.03f),
        EffectType.CAM_FOREST to CamLook("Forest", "Rich greens and cool, deep shadows.", gain = floatArrayOf(0.95f, 1.1f, 0.95f), sat = 1.15f, shadow = 0xFF305C48.toInt(), shadowK = 0.3f, contrast = 1.05f),
        EffectType.CAM_OCEAN to CamLook("Ocean", "Clear blues and cyans, fresh and bright.", gain = floatArrayOf(0.92f, 1.02f, 1.12f), sat = 1.15f, warm = -0.3f, bright = 1.03f),
        EffectType.CAM_TASTY to CamLook("Food", "Warm, rich and bright: makes food look tasty.", warm = 0.4f, sat = 1.3f, bright = 1.06f, contrast = 1.05f, curve = 0.15f),
        EffectType.CAM_SOFT_GLOW to CamLook("Soft glow", "Selfie look: bright, soft contrast, smooth warm skin.", bright = 1.1f, contrast = 0.85f, warm = 0.2f, tint = -0.15f, sat = 0.95f, fade = 0.05f),
        EffectType.CAM_NIGHT_OUT to CamLook("Night out", "Club lights: magenta highlights, blue shadows, punchy contrast.", contrast = 1.2f, sat = 1.2f, shadow = 0xFF3048B0.toInt(), shadowK = 0.35f, high = 0xFFFF70C8.toInt(), highK = 0.3f, vignette = 0.3f),
        EffectType.CAM_MUTED to CamLook("Muted", "Quiet, low-color look with a soft warm touch.", sat = 0.5f, warm = 0.15f, contrast = 0.95f, fade = 0.06f),
        EffectType.CAM_ESPRESSO to CamLook("Espresso", "Rich brown toned black & white, like an old coffee-stained print.", mono = true, contrast = 1.15f, shadow = 0xFF4A2C18.toInt(), shadowK = 0.5f, high = 0xFFE8C8A0.toInt(), highK = 0.2f, bright = 0.9f, vignette = 0.3f, grain = 0.1f),
    )

    val TYPES: Set<EffectType> get() = LOOKS.keys

    /** The vignette and grain of [g]'s filter: its own sliders. */
    fun vignette(g: Gx) = g.p("vignette")
    fun grain(g: Gx) = g.p("grain")
    /** The size of a grain in pixels (1 = every pixel its own). */
    fun grainSize(g: Gx) = g.i("grainSize").coerceAtLeast(1)
    /** [L] as trimmed by [g]'s sliders. */
    fun tuned(L: CamLook, g: Gx) = L.tuned(g.p("exposure"), g.p("warmth"), g.p("color"))

    private fun ch(c: Int, s: Int) = ((c shr s) and 0xFF) / 255f
    private fun clamp01(v: Float) = if (v < 0f) 0f else if (v > 1f) 1f else v
    private fun smooth(v: Float) = v * v * (3f - 2f * v)

    /**
     * [L]'s grade of the straight 0..1 color [rgb] (changed in place) at pixel ([x], [y]).
     * [fl] … [fh]: the frame (for the vignette); [vig], [grn]: vignette and grain; [hash]: 0..1 per pixel.
     */
    fun grade(L: CamLook, rgb: FloatArray, x: Float, y: Float, fl: Float, ft: Float, fw: Float, fh: Float, vig: Float, grn: Float, hash: Float) {
        var r = rgb[0]; var g = rgb[1]; var b = rgb[2]
        if (L.mono) { val l = 0.299f * r + 0.587f * g + 0.114f * b; r = l; g = l; b = l }
        r *= L.bright; g *= L.bright; b *= L.bright
        r += L.warm * 0.08f; b -= L.warm * 0.08f; g += L.tint * 0.05f
        r *= L.gain[0]; g *= L.gain[1]; b *= L.gain[2]
        r = clamp01((r - 0.5f) * L.contrast + 0.5f); g = clamp01((g - 0.5f) * L.contrast + 0.5f); b = clamp01((b - 0.5f) * L.contrast + 0.5f)
        r += (smooth(r) - r) * L.curve; g += (smooth(g) - g) * L.curve; b += (smooth(b) - b) * L.curve
        var l = 0.299f * r + 0.587f * g + 0.114f * b
        r = l + (r - l) * L.sat; g = l + (g - l) * L.sat; b = l + (b - l) * L.sat
        l = clamp01(l)
        val ks = L.shadowK * (1f - l); val kh = L.highK * l
        r += (ch(L.shadow, 16) - 0.5f) * ks + (ch(L.high, 16) - 0.5f) * kh
        g += (ch(L.shadow, 8) - 0.5f) * ks + (ch(L.high, 8) - 0.5f) * kh
        b += (ch(L.shadow, 0) - 0.5f) * ks + (ch(L.high, 0) - 0.5f) * kh
        r = clamp01(r); g = clamp01(g); b = clamp01(b)
        r = L.fade + r * (1f - L.fade); g = L.fade + g * (1f - L.fade); b = L.fade + b * (1f - L.fade)
        if (vig > 0f) {
            val dx = (x - fl - fw / 2f) / (fw / 2f); val dy = (y - ft - fh / 2f) / (fh / 2f)
            val d = sqrt(dx * dx + dy * dy) / 1.4142135f
            val k = 1f - vig * smooth(clamp01((d - 0.35f) / 0.65f))
            r *= k; g *= k; b *= k
        }
        if (grn > 0f) { val nz = (hash - 0.5f) * grn * 0.18f; r += nz; g += nz; b += nz }
        rgb[0] = clamp01(r); rgb[1] = clamp01(g); rgb[2] = clamp01(b)
    }
}

/** The camera filters ([CamLooks]): 30 simple one-tap grades. */
fun GenReg.eighteenthFx() {
    for ((type, L) in CamLooks.LOOKS) fx(
        type, L.label, EffectGroup.FILTER, L.desc,
        listOf(
            amount(def = 1f, track = TrackHint.OPACITY),
            f("vignette", "Vignette", 0f, 1f, L.vignette, TrackHint.OPACITY),
            f("grain", "Grain", 0f, 1f, L.grain, TrackHint.NOISE),
            n("grainSize", "Grain size", 1, 6, 1, TrackHint.WIDTH),
            f("exposure", "Exposure", -1f, 1f, 0f),
            f("warmth", "Warmth", -1f, 1f, 0f),
            f("color", "Color boost", -1f, 1f, 0f),
        ),
        recolor {
            val vig = p("vignette"); val grn = p("grain"); val k = amt
            val look = CamLooks.tuned(L, this); val gs = CamLooks.grainSize(this)
            val fl = frame.left; val ft = frame.top; val fw = frame.width().coerceAtLeast(1f); val fh = frame.height().coerceAtLeast(1f)
            val v = FloatArray(3)
            PixFn { c, x, y ->
                v[0] = rf(c); v[1] = gf(c); v[2] = bf(c)
                val h = if (grn > 0f) hash(Math.floorDiv(x, gs), Math.floorDiv(y, gs)) else 0f
                CamLooks.grade(look, v, x + 0.5f, y + 0.5f, fl, ft, fw, fh, vig, grn, h)
                rgb(A(c), lerp(rf(c), v[0], k), lerp(gf(c), v[1], k), lerp(bf(c), v[2], k))
            }
        },
    )
}
