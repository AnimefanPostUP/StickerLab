package androidx.compose.material3

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/*
 * Material You on the desktop: the color scheme is built from the Windows accent color (as
 * Android builds it from the wallpaper), with Material's tonal steps.
 */

fun dynamicDarkColorScheme(context: Context): ColorScheme = DesktopAccent.scheme(dark = true)
fun dynamicLightColorScheme(context: Context): ColorScheme = DesktopAccent.scheme(dark = false)

object DesktopAccent {
    /** The Windows accent color (ARGB), or a violet like the app icon's. */
    val seed: Int by lazy {
        System.getProperty("stickerlab.accent")?.removePrefix("#")?.toLongOrNull(16)?.toInt()?.let { it or (0xFF shl 24) }
            ?: readWindowsAccent() ?: 0xFF7E57C2.toInt()
    }

    private fun readWindowsAccent(): Int? = runCatching {
        if (!System.getProperty("os.name").orEmpty().startsWith("Windows")) return null
        val p = ProcessBuilder("reg", "query", "HKCU\\Software\\Microsoft\\Windows\\DWM", "/v", "AccentColor").redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        p.waitFor()
        // REG_DWORD 0xAABBGGRR
        val v = Regex("0x([0-9a-fA-F]+)").find(out)?.groupValues?.get(1)?.toLong(16) ?: return null
        val r = (v and 0xFF).toInt(); val g = ((v shr 8) and 0xFF).toInt(); val b = ((v shr 16) and 0xFF).toInt()
        (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }.getOrNull()

    /** A tone (0 black … 100 white) of a hue at a chroma (HSL based approximation of HCT tones). */
    private fun tone(hue: Float, sat: Float, t: Int): Color {
        val hsv = FloatArray(3)
        val l = t / 100f
        // HSL → RGB
        val s = sat * (1f - kotlin.math.abs(2f * l - 1f)).coerceAtLeast(0f).let { if (it == 0f) 0f else 1f }
        val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
        val x = c * (1f - kotlin.math.abs((hue / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r, g, b) = when ((hue / 60f).toInt() % 6) {
            0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x)
        }
        hsv[0] = 0f
        return Color((r + m).coerceIn(0f, 1f), (g + m).coerceIn(0f, 1f), (b + m).coerceIn(0f, 1f))
    }

    fun scheme(dark: Boolean): ColorScheme {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(seed, hsv)
        val h = hsv[0]
        val p = { t: Int -> tone(h, 0.62f, t) }           // primary
        val s = { t: Int -> tone(h, 0.22f, t) }           // secondary
        val te = { t: Int -> tone((h + 60f) % 360f, 0.40f, t) } // tertiary
        val n = { t: Int -> tone(h, 0.06f, t) }           // neutral
        val nv = { t: Int -> tone(h, 0.12f, t) }          // neutral variant
        return if (dark) darkColorScheme(
            primary = p(80), onPrimary = p(20), primaryContainer = p(30), onPrimaryContainer = p(90),
            inversePrimary = p(40),
            secondary = s(80), onSecondary = s(20), secondaryContainer = s(30), onSecondaryContainer = s(90),
            tertiary = te(80), onTertiary = te(20), tertiaryContainer = te(30), onTertiaryContainer = te(90),
            background = n(6), onBackground = n(90), surface = n(6), onSurface = n(90),
            surfaceVariant = nv(30), onSurfaceVariant = nv(80), surfaceTint = p(80),
            inverseSurface = n(90), inverseOnSurface = n(20),
            outline = nv(60), outlineVariant = nv(30),
            surfaceBright = n(24), surfaceDim = n(6), surfaceContainerLowest = n(4), surfaceContainerLow = n(10),
            surfaceContainer = n(12), surfaceContainerHigh = n(17), surfaceContainerHighest = n(22),
        ) else lightColorScheme(
            primary = p(40), onPrimary = p(100), primaryContainer = p(90), onPrimaryContainer = p(10),
            inversePrimary = p(80),
            secondary = s(40), onSecondary = s(100), secondaryContainer = s(90), onSecondaryContainer = s(10),
            tertiary = te(40), onTertiary = te(100), tertiaryContainer = te(90), onTertiaryContainer = te(10),
            background = n(98), onBackground = n(10), surface = n(98), onSurface = n(10),
            surfaceVariant = nv(90), onSurfaceVariant = nv(30), surfaceTint = p(40),
            inverseSurface = n(20), inverseOnSurface = n(95),
            outline = nv(50), outlineVariant = nv(80),
            surfaceBright = n(98), surfaceDim = n(87), surfaceContainerLowest = n(100), surfaceContainerLow = n(96),
            surfaceContainer = n(94), surfaceContainerHigh = n(92), surfaceContainerHighest = n(90),
        )
    }

    fun seedColor(): Color = Color(seed)
    @Suppress("unused") private fun Color.argb() = toArgb()
}
