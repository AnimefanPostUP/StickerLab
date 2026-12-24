package com.subspace.stickerlab.art

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.util.Base64

/**
 * The pictures of pixel layers and masks as they are saved ([ArtPixels.png]), decoded once and kept
 * by [ArtPixels.rev] while there is room. What it hands out is shared: never draw into it.
 */
object ArtPixelStore : ArtPixelSource {
    private const val MAX_BYTES = 96L * 1024 * 1024

    private val kept = LinkedHashMap<String, Bitmap>(16, 0.75f, true)
    private var bytes = 0L

    override fun bitmap(p: ArtPixels): Bitmap? {
        if (p.png.isEmpty()) return null
        synchronized(this) { kept[p.rev]?.let { return it } }
        val b = decode(p.png) ?: return null
        put(p.rev, b)
        return b
    }

    private fun put(rev: String, b: Bitmap) = synchronized(this) {
        kept.put(rev, b)?.let { bytes -= size(it) }
        bytes += size(b)
        val it = kept.entries.iterator()
        // (the one just put is the last: it always stays)
        while (bytes > MAX_BYTES && kept.size > 1 && it.hasNext()) { bytes -= size(it.next().value); it.remove() }
    }

    private fun size(b: Bitmap) = b.width * 4L * b.height

    fun decode(png: String): Bitmap? = runCatching {
        val raw = Base64.getDecoder().decode(png)
        BitmapFactory.decodeByteArray(raw, 0, raw.size, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 })
    }.getOrNull()

    fun encode(b: Bitmap): String {
        val out = ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.PNG, 100, out)
        return Base64.getEncoder().encodeToString(out.toByteArray())
    }

    /** [p] with the content of [b] (a new [ArtPixels.rev]). */
    fun saved(p: ArtPixels, b: Bitmap): ArtPixels = p.copy(rev = ArtIds.new(), png = encode(b))
}
