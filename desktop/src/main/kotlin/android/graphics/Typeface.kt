package android.graphics

import org.jetbrains.skia.Data
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontSlant
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.FontWidth
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import org.jetbrains.skia.Typeface as SkTypeface

/**
 * android.graphics.Typeface on Skia. Android's family names ("sans-serif-black", "serif",
 * "cursive", …) are mapped to fonts every Windows has; missing characters (emoji, symbols)
 * fall back per character, as on Android.
 */
class Typeface private constructor(internal val sk: SkTypeface, val style: Int, val weight: Int) {
    val isBold: Boolean get() = style and BOLD != 0
    val isItalic: Boolean get() = style and ITALIC != 0

    companion object {
        const val NORMAL = 0
        const val BOLD = 1
        const val ITALIC = 2
        const val BOLD_ITALIC = 3

        private val mgr: FontMgr get() = FontMgr.default

        /** Android family → (Windows families to try, weight, width). */
        private data class Family(val names: List<String>, val weight: Int, val width: Int = FontWidth.NORMAL)

        private val SANS = listOf("Roboto", "Segoe UI", "Arial")
        private val FAMILIES = mapOf(
            "sans-serif" to Family(SANS, 400),
            "sans-serif-thin" to Family(SANS, 100),
            "sans-serif-light" to Family(SANS, 300),
            "sans-serif-medium" to Family(SANS, 500),
            "sans-serif-black" to Family(listOf("Roboto Black", "Segoe UI Black", "Arial Black") + SANS, 900),
            "sans-serif-condensed" to Family(listOf("Roboto Condensed", "Bahnschrift Condensed", "Arial Narrow") + SANS, 400, FontWidth.CONDENSED),
            "sans-serif-condensed-light" to Family(listOf("Roboto Condensed", "Bahnschrift Light Condensed", "Arial Narrow") + SANS, 300, FontWidth.CONDENSED),
            "sans-serif-condensed-medium" to Family(listOf("Roboto Condensed", "Bahnschrift SemiBold Condensed", "Arial Narrow") + SANS, 500, FontWidth.CONDENSED),
            "sans-serif-smallcaps" to Family(SANS, 400),
            "serif" to Family(listOf("Noto Serif", "Georgia", "Times New Roman"), 400),
            "monospace" to Family(listOf("Roboto Mono", "Consolas", "Courier New"), 400),
            "serif-monospace" to Family(listOf("Courier New", "Consolas"), 400),
            "cursive" to Family(listOf("Dancing Script", "Segoe Script", "Ink Free"), 400),
            "casual" to Family(listOf("Coming Soon", "Comic Sans MS", "Segoe Print"), 400),
        )

        private val cache = ConcurrentHashMap<String, Typeface>()

        private fun resolve(family: String?, style: Int, forcedWeight: Int? = null): Typeface {
            val f = FAMILIES[family?.lowercase() ?: "sans-serif"] ?: Family(listOf(family!!) + SANS, 400)
            val baseWeight = forcedWeight ?: f.weight
            val weight = if (style and BOLD != 0 && forcedWeight == null) (baseWeight + 300).coerceAtMost(1000) else baseWeight
            val slant = if (style and ITALIC != 0) FontSlant.ITALIC else FontSlant.UPRIGHT
            val key = "${f.names}|$weight|${f.width}|$slant"
            return cache.getOrPut(key) {
                val fs = FontStyle(weight, f.width, slant)
                val tf = f.names.firstNotNullOfOrNull { n -> mgr.matchFamilyStyle(n, fs) }
                    ?: mgr.matchFamilyStyle(null, fs)
                    ?: mgr.legacyMakeTypeface("", fs)
                    ?: SkTypeface.makeEmpty()
                Typeface(tf, style, weight)
            }
        }

        @JvmField val DEFAULT: Typeface = resolve("sans-serif", NORMAL)
        @JvmField val DEFAULT_BOLD: Typeface = resolve("sans-serif", BOLD)
        @JvmField val SANS_SERIF: Typeface = DEFAULT
        @JvmField val SERIF: Typeface = resolve("serif", NORMAL)
        @JvmField val MONOSPACE: Typeface = resolve("monospace", NORMAL)

        @JvmStatic fun create(familyName: String?, style: Int): Typeface = resolve(familyName, style)

        @JvmStatic fun create(family: Typeface?, style: Int): Typeface {
            val base = family ?: DEFAULT
            if (base.style == style) return base
            val name = FAMILIES.entries.firstOrNull { (_, f) -> base.sk.familyName in f.names }?.key ?: base.sk.familyName
            return resolve(name, style)
        }

        @JvmStatic fun create(family: Typeface?, weight: Int, italic: Boolean): Typeface {
            val base = family ?: DEFAULT
            val name = FAMILIES.entries.firstOrNull { (_, f) -> base.sk.familyName in f.names }?.key ?: base.sk.familyName
            val style = (if (weight >= 600) BOLD else 0) or (if (italic) ITALIC else 0)
            return resolve(name, style, weight)
        }

        @JvmStatic fun createFromFile(file: File): Typeface = createFromFile(file.path)

        @JvmStatic fun createFromFile(path: String): Typeface {
            val tf = mgr.makeFromFile(path, 0) ?: throw RuntimeException("Font asset not found $path")
            val st = tf.fontStyle
            return Typeface(tf, (if (st.weight >= 600) BOLD else 0) or (if (st.slant != FontSlant.UPRIGHT) ITALIC else 0), st.weight)
        }

        @JvmStatic fun createFromBytes(bytes: ByteArray): Typeface? =
            mgr.makeFromData(Data.makeFromBytes(bytes), 0)?.let { Typeface(it, NORMAL, it.fontStyle.weight) }
    }
}

/**
 * Text split into runs that one typeface can draw: the primary one where it has the glyphs, a
 * system fallback (emoji, symbols, other scripts) elsewhere.
 */
internal object TextRuns {
    class Run(val text: String, val typeface: SkTypeface)

    private val fallback = ConcurrentHashMap<Long, SkTypeface>()
    private val none = SkTypeface.makeEmpty()

    private fun fallbackFor(primary: SkTypeface, cp: Int): SkTypeface? {
        val key = (primary.uniqueId.toLong() shl 32) or cp.toLong()
        val f = fallback.getOrPut(key) {
            FontMgr.default.matchFamilyStyleCharacter(null, primary.fontStyle, null, cp) ?: none
        }
        return f.takeIf { it !== none }
    }

    private fun joiner(cp: Int) = cp == 0x200D || cp in 0xFE00..0xFE0F || cp in 0x1F3FB..0x1F3FF || cp in 0xE0020..0xE007F || cp == 0x20E3 ||
        Character.getType(cp) == Character.NON_SPACING_MARK.toInt() || Character.getType(cp) == Character.ENCLOSING_MARK.toInt()

    fun split(text: String, primary: SkTypeface): List<Run> {
        if (text.isEmpty()) return emptyList()
        val runs = ArrayList<Run>(2)
        val sb = StringBuilder()
        var cur: SkTypeface? = null
        var prevJoin = false
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val n = Character.charCount(cp)
            val tf = when {
                cur != null && (joiner(cp) || prevJoin) -> cur
                primary.getUTF32Glyph(cp).toInt() != 0 || cp < 0x20 -> primary
                else -> fallbackFor(primary, cp) ?: primary
            }
            if (cur != null && tf !== cur) { runs += Run(sb.toString(), cur); sb.setLength(0) }
            cur = tf
            sb.appendCodePoint(cp)
            prevJoin = cp == 0x200D
            i += n
        }
        if (cur != null && sb.isNotEmpty()) runs += Run(sb.toString(), cur)
        return runs
    }

    /** A font of [run]'s typeface with [base]'s size and settings. */
    fun font(base: Font, run: Run): Font =
        if (run.typeface === base.typeface) base
        else Font(run.typeface, base.size, base.scaleX, base.skewX).also {
            it.isEmboldened = base.isEmboldened; it.edging = base.edging; it.isSubpixel = base.isSubpixel
        }
}
