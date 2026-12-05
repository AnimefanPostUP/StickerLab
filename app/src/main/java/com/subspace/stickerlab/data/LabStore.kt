package com.subspace.stickerlab.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/** Title and dates of a project (meta.json). */
@Serializable
data class LabMeta(
    val title: String = "",
    val createdAt: Long = 0L,
    val changedAt: Long = 0L,
    /** Folder on the home screen ([LabFolders]); null = top level. */
    val folder: String? = null,
)

/**
 * Projects: one folder per animation with the sticker (sticker.png, never changed), the
 * animation (doc.json), meta.json and a thumbnail of the first frame (thumb.png).
 */
object LabStore {
    const val STICKER = "sticker.png"
    const val DOC = "doc.json"
    const val META = "meta.json"
    const val THUMB = "thumb.png"
    /** The whole loop, small and animated, for the home screen ([com.subspace.stickerlab.anim.PreviewGifs]). */
    const val PREVIEW_GIF = "thumb.gif"
    /** Imported stickers are scaled down to this edge (GIFs are rarely larger than 1024 px). */
    const val MAX_EDGE = 1280

    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun root(ctx: Context) = File(ctx.filesDir, "projects").apply { mkdirs() }
    fun dir(ctx: Context, id: String) = File(root(ctx), id)

    /**
     * The project folders: those with a document (or, from before there was one, the sticker).
     * Not by the sticker alone: removing the first picture (Resources › Media) deletes
     * sticker.png, and the project then went missing from the home screen.
     */
    fun list(ctx: Context): List<File> =
        root(ctx).listFiles { f -> f.isDirectory && (File(f, DOC).exists() || File(f, STICKER).exists()) }?.toList().orEmpty()

    /** New project from an image (PNG with transparency, typically from StickerCreator). */
    fun create(ctx: Context, uri: Uri, doc: AnimDoc, folder: String? = null): String {
        val bmp = decode(ctx, uri)
        val title = displayName(ctx, uri)?.substringBeforeLast('.').orEmpty()
        return create(ctx, bmp, doc, title, folder)
    }

    fun create(ctx: Context, sticker: Bitmap, doc: AnimDoc, title: String, folder: String? = null): String {
        val id = "lab_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().take(4)
        val d = dir(ctx, id).apply { mkdirs() }
        File(d, STICKER).outputStream().use { sticker.compress(Bitmap.CompressFormat.PNG, 100, it) }
        saveDoc(d, doc)
        val now = System.currentTimeMillis()
        saveMeta(d, LabMeta(title, now, now, folder))
        return id
    }

    fun duplicate(ctx: Context, id: String): String {
        val src = dir(ctx, id)
        val nid = "lab_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().take(4)
        val d = dir(ctx, nid)
        src.copyRecursively(d)
        val m = meta(d)
        val now = System.currentTimeMillis()
        saveMeta(d, m.copy(title = if (m.title.isEmpty()) "Copy" else m.title + " (copy)", createdAt = now, changedAt = now))
        return nid
    }

    fun delete(ctx: Context, id: String) { dir(ctx, id).deleteRecursively() }

    /** The project's document, upgraded to the scene format (version 1 projects: one sticker element). */
    fun loadDoc(d: File): AnimDoc = Migration.upgrade(
        runCatching { json.decodeFromString<AnimDoc>(File(d, DOC).readText()) }.getOrDefault(AnimDoc.NEW),
    )

    /** Every picture of the project (sticker.png and the ones added later), by file name. */
    fun images(d: File): List<String> =
        d.listFiles { f -> f.isFile && (f.name == STICKER || (f.name.startsWith("sticker_") && f.name.endsWith(".png"))) }
            ?.map { it.name }?.sorted().orEmpty()

    fun loadImage(d: File, name: String): Bitmap =
        requireNotNull(BitmapFactory.decodeFile(File(d, name).path, BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        })) { "Picture $name missing" }

    /** Adds another sticker to project [d] (decoded like an import); returns its file name. */
    fun addImage(ctx: Context, d: File, uri: Uri): Pair<String, String> {
        val bmp = decode(ctx, uri)
        val title = displayName(ctx, uri)?.substringBeforeLast('.').orEmpty()
        var n = 2
        while (File(d, "sticker_$n.png").exists()) n++
        val name = "sticker_$n.png"
        File(d, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return name to title
    }

    fun saveDoc(d: File, doc: AnimDoc) {
        val tmp = File(d, "$DOC.tmp")
        tmp.writeText(json.encodeToString(doc))
        tmp.renameTo(File(d, DOC))
        val m = meta(d)
        if (m.createdAt != 0L) saveMeta(d, m.copy(changedAt = System.currentTimeMillis()))
    }

    fun meta(d: File): LabMeta = runCatching {
        json.decodeFromString<LabMeta>(File(d, META).readText())
    }.getOrDefault(LabMeta(createdAt = d.lastModified(), changedAt = d.lastModified()))

    fun saveMeta(d: File, m: LabMeta) = File(d, META).writeText(json.encodeToString(m))

    fun rename(ctx: Context, id: String, title: String) {
        val d = dir(ctx, id)
        saveMeta(d, meta(d).copy(title = title.trim()))
    }

    fun loadSticker(d: File): Bitmap = loadImage(d, STICKER)

    fun saveThumb(d: File, bmp: Bitmap) {
        runCatching { File(d, THUMB).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }

    fun loadThumb(d: File, edge: Int): Bitmap? {
        val f = File(d, THUMB).takeIf { it.exists() } ?: File(d, STICKER)
        return runCatching { decodeFile(f, edge) }.getOrNull()
    }

    /** Decodes [f] at most [edge] px on the long side. */
    fun decodeFile(f: File, edge: Int): Bitmap? {
        val src = ImageDecoder.createSource(f)
        return ImageDecoder.decodeBitmap(src) { dec, info, _ ->
            dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val m = max(info.size.width, info.size.height)
            if (m > edge) {
                val s = edge.toFloat() / m
                dec.setTargetSize((info.size.width * s).roundToInt().coerceAtLeast(1), (info.size.height * s).roundToInt().coerceAtLeast(1))
            }
        }
    }

    /** Decodes [uri] as ARGB_8888, at most [MAX_EDGE], with transparent margins trimmed. */
    fun decode(ctx: Context, uri: Uri): Bitmap {
        val src = ImageDecoder.createSource(ctx.contentResolver, uri)
        val bmp = ImageDecoder.decodeBitmap(src) { dec, info, _ ->
            dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            dec.isMutableRequired = false
            val m = max(info.size.width, info.size.height)
            if (m > MAX_EDGE) {
                val s = MAX_EDGE.toFloat() / m
                dec.setTargetSize((info.size.width * s).roundToInt().coerceAtLeast(1), (info.size.height * s).roundToInt().coerceAtLeast(1))
            }
        }
        val argb = if (bmp.config == Bitmap.Config.ARGB_8888) bmp else bmp.copy(Bitmap.Config.ARGB_8888, false)
        return trimTransparent(argb, padding = 2)
    }

    /** Crops fully transparent margins (keeps [padding] px). */
    fun trimTransparent(b: Bitmap, padding: Int): Bitmap {
        val w = b.width; val h = b.height
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        var x0 = w; var y0 = h; var x1 = -1; var y1 = -1
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                if ((px[row + x] ushr 24) > 8) {
                    if (x < x0) x0 = x
                    if (x > x1) x1 = x
                    if (y < y0) y0 = y
                    y1 = y
                }
            }
        }
        if (x1 < 0) return b // fully transparent: leave it
        x0 = (x0 - padding).coerceAtLeast(0); y0 = (y0 - padding).coerceAtLeast(0)
        x1 = (x1 + padding).coerceAtMost(w - 1); y1 = (y1 + padding).coerceAtMost(h - 1)
        if (x0 == 0 && y0 == 0 && x1 == w - 1 && y1 == h - 1) return b
        return Bitmap.createBitmap(b, x0, y0, x1 - x0 + 1, y1 - y0 + 1)
    }

    private fun displayName(ctx: Context, uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
}
