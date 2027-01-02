package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectType

/**
 * The colors behind the ready-made palettes of the effects, to show them in the choice itself. They are read from what the effects
 * draw with, so a preview can't show other colors than the picture gets.
 */
object PalettePreviews {
    private fun hsv(h: Float, s: Float, v: Float) = android.graphics.Color.HSVToColor(floatArrayOf((h - Math.floor(h.toDouble()).toFloat()) * 360f, s, v))
    private fun ch(v: Float) = Math.round(v.coerceIn(0f, 1f) * 255f)
    private fun rgb(r: Float, g: Float, b: Float) = (255 shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    /** Colors stored as r, g, b (0..1) one after the other. */
    private fun rows(a: FloatArray) = IntArray(a.size / 3) { rgb(a[it * 3], a[it * 3 + 1], a[it * 3 + 2]) }
    private fun gray(n: Int, dark: Boolean) = IntArray(n) { i -> val v = (if (dark) n - 1 - i else i) / (n - 1f); rgb(v, v, v) }

    /** What option [i] of the choice [key] of [type] looks like, left to right; null = its own colors, or nothing to show. */
    fun of(type: EffectType, key: String, i: Int): IntArray? = when (type) {
        EffectType.RETRO_PALETTE -> if (key == "palette") RetroPalettes.colors.getOrNull(i) else null
        EffectType.RAINBOW -> if (key == "palette") CoreMore.rainbow(i) else null
        EffectType.VAPORWAVE -> if (key == "palette") CoreMore.vapor(i) else null
        EffectType.VISION -> if (key == "palette") HEAT_PALETTES.getOrNull(i) else null
        EffectType.HOLO_FOIL -> if (key == "tones" && i < 3) foilColors(i, 0, 0) else null
        EffectType.CHROME -> if (key == "finish") CHROME_FINISHES.getOrNull(i) else null
        EffectType.TEXT_RANSOM -> if (key == "palette") TextFxMore.PAPERS.getOrNull(i) else null
        EffectType.CANDY_COLORS -> if (key == "set") CANDY_SETS.getOrNull(i)?.let { s -> IntArray(s.size) { hsv(s[it], 0.6f, 1f) } } else null
        EffectType.HUE_QUANTIZE -> if (key == "set") MARKER_HUES.getOrNull(i)?.let { s -> IntArray(s.size) { hsv(s[it], 0.85f, 1f) } } else null
        EffectType.PALETTE_SHUFFLE -> if (key == "set") SHUFFLE_KINDS.getOrNull(i)?.let { s ->
            IntArray(6) { j -> val u = if (i == 4) 0.6f else s[0] + s[1] * j / 5f; hsv(u, s[2] + s[3] * 0.5f, s[4] + (1f - s[4]) * (0.35f + 0.65f * j / 5f)) }
        } else null
        EffectType.TWO_STRIP -> if (key == "pair") STRIP_PAIRS.getOrNull(i)?.let { m -> IntArray(2) { k -> // (what is left of red and of blue)
            val r = if (k == 0) 1f else 0.1f; val g = if (i == 2) (if (k == 0) 0.1f else 1f) else 0.45f; val b = if (i == 2) 0.5f else if (k == 0) 0.1f else 1f
            rgb(r * m[0] + g * m[1] + b * m[2], r * m[3] + g * m[4] + b * m[5], r * m[6] + g * m[7] + b * m[8])
        } } else null
        EffectType.NIGHT_CITY -> if (key == "city") CITY_LIGHTS.getOrNull(i)?.let { q -> IntArray(5) { k -> val l = k / 4f; rgb(q[0] + (q[3] - q[0]) * l * l, q[1] + (q[4] - q[1]) * l, q[2] + (q[5] - q[2]) * l) } } else null
        EffectType.GOLD -> if (key == "metal") METALS.getOrNull(i) else null
        EffectType.RAINBOW_ARC -> if (key == "palette" && i < 3) arcColors(i) else null
        EffectType.POCKET_LCD -> if (key == "screen") lcdPalette(i) else null
        EffectType.PYRO_FLAMES -> if (key == "flame") FLAMES15.getOrNull(i)?.let { f -> IntArray(f.size) { rgb(f[it][0], f[it][1], f[it][2]) } } else null
        EffectType.CGA_CYMA -> if (key == "pal") rows(cgaColors(i)) else null
        EffectType.EGA_SIXTEEN -> if (key == "pal") rows(egaColors(i)) else null
        EffectType.THERMAL_CAMERA_PAL -> if (key == "palette") thermalColors1(i) else null
        EffectType.DEPTH_THERMAL -> if (key == "palette") when (i) {
            0 -> rows(DEPTH_HEAT); 1 -> gray(6, false); 2 -> gray(6, true)
            else -> IntArray(5) { k -> val q = k / 4f; rgb(0.02f + q * 0.38f, 0.08f + q * 0.92f, 0.03f + q * 0.4f) }
        } else null
        else -> null
    }

    /** The choice [key] of [type] is one between palettes. */
    fun has(type: EffectType, key: String) = of(type, key, 0) != null
}
