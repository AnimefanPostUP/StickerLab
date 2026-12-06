package android.graphics

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Desktop stand-in for android.graphics.Color: the static ARGB int helpers. The HSV conversions
 * are the ones Android uses (Skia's SkRGBToHSV / SkHSVToColor), so colors match exactly.
 */
class Color private constructor() {
    companion object {
        const val BLACK = 0xFF000000.toInt()
        const val DKGRAY = 0xFF444444.toInt()
        const val GRAY = 0xFF888888.toInt()
        const val LTGRAY = 0xFFCCCCCC.toInt()
        const val WHITE = 0xFFFFFFFF.toInt()
        const val RED = 0xFFFF0000.toInt()
        const val GREEN = 0xFF00FF00.toInt()
        const val BLUE = 0xFF0000FF.toInt()
        const val YELLOW = 0xFFFFFF00.toInt()
        const val CYAN = 0xFF00FFFF.toInt()
        const val MAGENTA = 0xFFFF00FF.toInt()
        const val TRANSPARENT = 0

        @JvmStatic fun alpha(color: Int) = color ushr 24
        @JvmStatic fun red(color: Int) = (color shr 16) and 0xFF
        @JvmStatic fun green(color: Int) = (color shr 8) and 0xFF
        @JvmStatic fun blue(color: Int) = color and 0xFF

        @JvmStatic fun rgb(red: Int, green: Int, blue: Int) = argb(255, red, green, blue)
        @JvmStatic fun argb(alpha: Int, red: Int, green: Int, blue: Int) =
            (alpha shl 24) or (red shl 16) or (green shl 8) or blue

        @JvmStatic fun rgb(red: Float, green: Float, blue: Float) = argb(1f, red, green, blue)
        @JvmStatic fun argb(alpha: Float, red: Float, green: Float, blue: Float) =
            argb((alpha * 255f + 0.5f).toInt(), (red * 255f + 0.5f).toInt(), (green * 255f + 0.5f).toInt(), (blue * 255f + 0.5f).toInt())

        @JvmStatic fun luminance(color: Int): Float {
            fun lin(c: Int): Double { val v = c / 255.0; return if (v <= 0.04045) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4) }
            return (0.2126 * lin(red(color)) + 0.7152 * lin(green(color)) + 0.0722 * lin(blue(color))).toFloat()
        }

        @JvmStatic fun parseColor(colorString: String): Int {
            if (colorString.startsWith("#")) {
                var c = colorString.substring(1).toLong(16)
                when (colorString.length) {
                    7 -> c = c or 0xFF000000L
                    9 -> {}
                    else -> throw IllegalArgumentException("Unknown color")
                }
                return c.toInt()
            }
            return NAMED[colorString.lowercase()] ?: throw IllegalArgumentException("Unknown color")
        }

        private val NAMED = mapOf(
            "black" to BLACK, "darkgray" to DKGRAY, "gray" to GRAY, "lightgray" to LTGRAY, "white" to WHITE,
            "red" to RED, "green" to GREEN, "blue" to BLUE, "yellow" to YELLOW, "cyan" to CYAN, "magenta" to MAGENTA,
            "aqua" to CYAN, "fuchsia" to MAGENTA, "darkgrey" to DKGRAY, "grey" to GRAY, "lightgrey" to LTGRAY,
            "lime" to GREEN, "maroon" to 0xFF800000.toInt(), "navy" to 0xFF000080.toInt(), "olive" to 0xFF808000.toInt(),
            "purple" to 0xFF800080.toInt(), "silver" to 0xFFC0C0C0.toInt(), "teal" to 0xFF008080.toInt(),
        )

        @JvmStatic fun RGBToHSV(red: Int, green: Int, blue: Int, hsv: FloatArray) {
            val mn = min(red, min(green, blue))
            val mx = max(red, max(green, blue))
            val delta = mx - mn
            val v = mx / 255f
            if (delta == 0) { hsv[0] = 0f; hsv[1] = 0f; hsv[2] = v; return }
            val s = delta.toFloat() / mx
            var h = when (mx) {
                red -> (green - blue).toFloat() / delta
                green -> 2f + (blue - red).toFloat() / delta
                else -> 4f + (red - green).toFloat() / delta
            }
            h *= 60f
            if (h < 0f) h += 360f
            hsv[0] = h; hsv[1] = s; hsv[2] = v
        }

        @JvmStatic fun colorToHSV(color: Int, hsv: FloatArray) = RGBToHSV(red(color), green(color), blue(color), hsv)

        @JvmStatic fun HSVToColor(hsv: FloatArray) = HSVToColor(0xFF, hsv)

        @JvmStatic fun HSVToColor(alpha: Int, hsv: FloatArray): Int {
            val s = hsv[1].coerceIn(0f, 1f)
            val v = hsv[2].coerceIn(0f, 1f)
            val vByte = (v * 255f).roundToInt()
            if (s <= 1f / 4096f) return argb(alpha, vByte, vByte, vByte)
            val hx = if (hsv[0] < 0f || hsv[0] >= 360f) 0f else hsv[0] / 60f
            val w = floor(hx)
            val f = hx - w
            val p = ((1f - s) * v * 255f).roundToInt()
            val q = ((1f - s * f) * v * 255f).roundToInt()
            val t = ((1f - s * (1f - f)) * v * 255f).roundToInt()
            val (r, g, b) = when (w.toInt()) {
                0 -> Triple(vByte, t, p)
                1 -> Triple(q, vByte, p)
                2 -> Triple(p, vByte, t)
                3 -> Triple(p, q, vByte)
                4 -> Triple(t, p, vByte)
                else -> Triple(vByte, p, q)
            }
            return argb(alpha, r, g, b)
        }
    }
}
