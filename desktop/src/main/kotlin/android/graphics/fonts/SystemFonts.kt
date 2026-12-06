package android.graphics.fonts

import java.io.File

/** android.graphics.fonts.Font: a font file. */
class Font internal constructor(val file: File?)

/** android.graphics.fonts.SystemFonts: the font files of the system and those installed for the user. */
object SystemFonts {
    @JvmStatic fun getAvailableFonts(): Set<Font> {
        val dirs = listOfNotNull(
            System.getenv("WINDIR")?.let { File(it, "Fonts") },
            System.getenv("LOCALAPPDATA")?.let { File(it, "Microsoft/Windows/Fonts") },
            File("/usr/share/fonts"), File(System.getProperty("user.home"), ".fonts"),
            File("/System/Library/Fonts"), File("/Library/Fonts"),
        )
        return dirs.filter { it.isDirectory }
            .flatMap { d -> d.walkTopDown().maxDepth(3).filter { it.isFile && it.extension.lowercase() in setOf("ttf", "otf", "ttc") }.toList() }
            .map { Font(it) }.toSet()
    }
}
