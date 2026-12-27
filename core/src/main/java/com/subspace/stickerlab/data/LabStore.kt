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
    /** Earlier versions of the document ([versions]). */
    const val VERSIONS = "versions"
    private const val MAX_VERSIONS = 10
    private const val VERSION_EVERY_MS = 3 * 60_000L
    /** There while the editor's camera view is on ([cameraView]). */
    const val CAMERA_VIEW = "camera.view"
    /** The whole loop, small and animated, for the home screen ([com.subspace.stickerlab.anim.PreviewGifs]). */
    const val PREVIEW_GIF = "thumb.gif"
    /** Imported stickers are scaled down to this edge (GIFs are rarely larger than 1024 px). */
    const val MAX_EDGE = 1280

    /** (Not a number and infinite are written too: one such value anywhere made every save fail.) */
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; allowSpecialFloatingPointValues = true }

    fun root(ctx: Context) = File(ctx.filesDir, "projects").apply { mkdirs() }
    fun dir(ctx: Context, id: String) = File(root(ctx), id)

    /**
     * The project folders: those with a document (or, from before there was one, the sticker).
     * Not by the sticker alone: removing the first picture (Resources › Media) deletes
     * sticker.png, and the project then went missing from the home screen.
     */
    fun list(ctx: Context): List<File> =
        root(ctx).listFiles { f -> f.isDirectory && (File(f, DOC).exists() || File(f, STICKER).exists() || File(f, VERSIONS).exists()) }?.toList().orEmpty()

    /** New project from an image (PNG with transparency, typically from StickerCreator). */
    fun create(ctx: Context, uri: Uri, doc: AnimDoc, folder: String? = null): String {
        val title = displayName(ctx, uri)?.substringBeforeLast('.').orEmpty()
        // an animated GIF: the first sticker shows it as a spritesheet
        val gif = runCatching { gifSheet(ctx, uri) }.getOrNull()
        if (gif != null) {
            val up = Migration.upgrade(doc)
            val sheet = gif.sheet.copy(plays = sheetPlays(gif.seconds, up.output.seconds))
            return create(ctx, gif.bitmap, up.copy(elements = up.elements.map { if (it.image == STICKER) it.copy(sheet = sheet) else it }).let(FrameFit::apply), title, folder)
        }
        return create(ctx, decode(ctx, uri), doc, title, folder)
    }

    /** How many times a GIF [gifSeconds] long plays in a loop [loopSeconds] long: whole times, the nearest to its own speed. */
    fun sheetPlays(gifSeconds: Float, loopSeconds: Float): Int =
        if (gifSeconds <= 0f) 1 else (loopSeconds / gifSeconds).roundToInt().coerceIn(1, 20)

    fun create(ctx: Context, sticker: Bitmap, doc: AnimDoc, title: String, folder: String? = null): String {
        val id = "lab_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().take(4)
        val d = dir(ctx, id).apply { mkdirs() }
        SafeFile.write(File(d, STICKER)) { sticker.compress(Bitmap.CompressFormat.PNG, 100, it) }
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
    fun loadDoc(d: File): AnimDoc = open(d)

    /**
     * The document of project [dir] cannot be read ([why]: cut off by a crash, or from a newer app).
     * [version] = when its newest readable version is from (ms); null = there is none.
     */
    class Broken(val dir: File, val version: Long?, why: String?) : Exception("the project's file is broken (${why ?: "empty"})")

    /**
     * The project's document. One that cannot be read is never taken for an empty project: this throws
     * [Broken]. A broken project is never written to again either ([saveDoc]): [repairedCopy] makes a
     * new project of what is left, and the broken one stays as it is, to be looked at or fixed.
     */
    fun open(d: File): AnimDoc = synchronized(writing) {
        val f = File(d, DOC)
        val versions = versions(d)
        // (a project from before there were documents: only a sticker)
        if (!f.exists() && versions.isEmpty()) return Migration.upgrade(AnimDoc.NEW)
        val why = if (!f.exists()) "it is missing" else {
            val e = unreadable(f)
            if (e == null) return read(f).also { good[f.path] = f.length() to f.lastModified() }
            if (f.length() == 0L) null else e.message?.lineSequence()?.first()?.take(120) ?: e.javaClass.simpleName
        }
        throw Broken(d, versions.firstOrNull { unreadable(it) == null }?.let(::versionTime), why)
    }

    /** What keeps document [f] from being read; null = nothing. (Not to be reached or no memory left now: thrown, that says nothing about the file.) */
    private fun unreadable(f: File): Exception? = try { read(f); null } catch (e: java.io.IOException) { throw e } catch (e: Exception) { e }

    /** Documents seen to be readable: their size and date then. */
    private val good = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, Long>>()

    private fun isGood(f: File) = good[f.path] == f.length() to f.lastModified() || unreadable(f) == null

    /**
     * A new project from broken project [id]: everything in it, with the newest version of the document
     * that can be read, or without one a new scene with its pictures. [id] itself stays untouched.
     */
    fun repairedCopy(ctx: Context, id: String): String {
        val src = dir(ctx, id)
        val doc = versions(src).firstOrNull { unreadable(it) == null }?.let(::read) ?: Migration.upgrade(AnimDoc.NEW)
        val nid = "lab_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().take(4)
        // (made under a hidden name: it is in the list only once it is whole)
        val tmp = File(root(ctx), ".repair_$nid").apply { deleteRecursively() }
        try {
            src.copyRecursively(tmp)
            File(tmp, DOC).delete()
            // (they may show the broken state)
            File(tmp, PREVIEW_GIF).delete()
            val m = meta(src); val now = System.currentTimeMillis()
            saveMeta(tmp, m.copy(title = (m.title.ifEmpty { "Project" }) + " (repaired)", createdAt = now, changedAt = now))
            saveDoc(tmp, doc)
            check(tmp.renameTo(dir(ctx, nid))) { "Could not store the copy" }
        } finally { tmp.deleteRecursively() }
        return nid
    }

    private fun read(f: File): AnimDoc = Migration.upgrade(json.decodeFromString<AnimDoc>(f.readText()))

    /** The versions kept of project [d]'s document, the newest first ([saveDoc]). */
    fun versions(d: File): List<File> =
        File(d, VERSIONS).listFiles { f -> f.name.endsWith(".json") }?.sortedByDescending(::versionTime).orEmpty()

    /** When a version was the document (its name: copying a project gives its files new dates). */
    private fun versionTime(f: File): Long = f.name.removeSuffix(".json").toLongOrNull() ?: 0L

    /** One writes documents at a time (the editor closing while a save still runs). */
    private val writing = Any()

    /** Whether the editor previews project [d] through its camera: how it looks at it, not part of the document (no undo). */
    fun cameraView(d: File): Boolean = File(d, CAMERA_VIEW).exists()

    fun saveCameraView(d: File, on: Boolean) {
        val f = File(d, CAMERA_VIEW)
        if (on) f.createNewFile() else f.delete()
    }

    /** Every picture of the project (sticker.png and the ones added later), by file name. */
    fun images(d: File): List<String> =
        d.listFiles { f -> f.isFile && (f.name == STICKER || (f.name.startsWith("sticker_") && f.name.endsWith(".png"))) }
            ?.map { it.name }?.sorted().orEmpty()

    fun loadImage(d: File, name: String): Bitmap =
        requireNotNull(BitmapFactory.decodeFile(File(d, name).path, BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        })) { "Picture $name missing" }

    /** A picture added to a project: its file [name], a [title] from the file name, and when it was an animated GIF its [sheet] and length ([seconds]). */
    class Imported(val name: String, val title: String, val sheet: SpriteSheet? = null, val seconds: Float = 0f)

    /**
     * Adds another sticker to project [d] (decoded like an import); returns its file name. An
     * animated GIF becomes a spritesheet ([gifSheet]); [whole] = keep the picture as it is (no
     * margins trimmed: a spritesheet's grid must stay).
     */
    fun addImage(ctx: Context, d: File, uri: Uri, whole: Boolean = false): Imported {
        val gif = runCatching { gifSheet(ctx, uri) }.getOrNull()
        val bmp = gif?.bitmap ?: if (whole) decodeWhole(ctx, uri) else decode(ctx, uri)
        val title = displayName(ctx, uri)?.substringBeforeLast('.').orEmpty()
        var n = 2
        while (File(d, "sticker_$n.png").exists()) n++
        val name = "sticker_$n.png"
        SafeFile.write(File(d, name)) { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Imported(name, title, gif?.sheet, gif?.seconds ?: 0f)
    }

    /** An animated GIF packed into one picture: its frames in a grid ([sheet]), [seconds] long. */
    class GifSheet(val bitmap: Bitmap, val sheet: SpriteSheet, val seconds: Float)

    /** Most frames a GIF keeps (more are dropped evenly) and the largest sheet edge. */
    const val GIF_MAX_FRAMES = 64
    const val SHEET_MAX_EDGE = 2048

    /** The animated GIF at [uri] as a spritesheet; null when it is not a GIF or has one frame. */
    fun gifSheet(ctx: Context, uri: Uri): GifSheet? {
        val bytes = ctx.contentResolver.openInputStream(uri)?.use { inp ->
            val head = ByteArray(6)
            if (inp.read(head) < 6 || !com.subspace.stickerlab.gif.GifDecoder.isGif(head)) return null
            head + inp.readBytes()
        } ?: return null
        return gifSheet(bytes)
    }

    fun gifSheet(bytes: ByteArray): GifSheet? {
        val g = com.subspace.stickerlab.gif.GifDecoder.decode(bytes, GIF_MAX_FRAMES)
        if (g.frames.size < 2) return null
        val (cols, rows, fit) = com.subspace.stickerlab.anim.SpriteSheets.layout(g.frames.size, g.width, g.height, SHEET_MAX_EDGE)
        val k = minOf(fit, MAX_EDGE.toFloat() / max(g.width, g.height))
        val cw = (g.width * k).roundToInt().coerceAtLeast(1); val ch = (g.height * k).roundToInt().coerceAtLeast(1)
        val sheet = Bitmap.createBitmap(cols * cw, rows * ch, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(sheet)
        val p = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
        for ((i, px) in g.frames.withIndex()) {
            val f = Bitmap.createBitmap(px, g.width, g.height, Bitmap.Config.ARGB_8888)
            val x = (i % cols) * cw; val y = (i / cols) * ch
            c.drawBitmap(f, null, android.graphics.Rect(x, y, x + cw, y + ch), p)
            f.recycle()
        }
        return GifSheet(sheet, SpriteSheet(on = true, cols = cols, rows = rows, frames = g.frames.size), g.seconds)
    }

    /** Decodes [uri] as ARGB_8888 at most [SHEET_MAX_EDGE], nothing trimmed (spritesheets). */
    fun decodeWhole(ctx: Context, uri: Uri): Bitmap {
        val src = ImageDecoder.createSource(ctx.contentResolver, uri)
        val bmp = ImageDecoder.decodeBitmap(src) { dec, info, _ ->
            dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val m = max(info.size.width, info.size.height)
            if (m > SHEET_MAX_EDGE) {
                val s = SHEET_MAX_EDGE.toFloat() / m
                dec.setTargetSize((info.size.width * s).roundToInt().coerceAtLeast(1), (info.size.height * s).roundToInt().coerceAtLeast(1))
            }
        }
        return if (bmp.config == Bitmap.Config.ARGB_8888) bmp else bmp.copy(Bitmap.Config.ARGB_8888, false)
    }

    /**
     * Stores [doc] as project [d]'s document: whole or not at all ([SafeFile]), what was there before is
     * kept as a version now and then ([versions]). Throws, and leaves the file as it is, when [doc]
     * could not be read back, or when the document there is broken ([Broken]).
     */
    fun saveDoc(d: File, doc: AnimDoc) {
        val text = json.encodeToString(doc)
        json.decodeFromString<AnimDoc>(text)
        synchronized(writing) {
            val f = File(d, DOC)
            if (f.exists() && !isGood(f)) throw Broken(d, null, "not written over")
            runCatching { keepVersion(d, f) }
            SafeFile.write(f, text)
            good[f.path] = f.length() to f.lastModified()
            val m = meta(d)
            if (m.createdAt != 0L) saveMeta(d, m.copy(changedAt = System.currentTimeMillis()))
        }
    }

    /** The document about to be written over is kept as a version, one every [VERSION_EVERY_MS]. */
    private fun keepVersion(d: File, f: File) {
        if (!f.exists() || f.length() == 0L) return
        val have = versions(d)
        val at = f.lastModified()
        if (have.isNotEmpty() && at - versionTime(have[0]) in 0 until VERSION_EVERY_MS) return
        val v = File(File(d, VERSIONS).apply { mkdirs() }, "$at.json")
        SafeFile.write(v) { out -> f.inputStream().use { it.copyTo(out) } }
        versions(d).drop(MAX_VERSIONS).forEach { it.delete() }
    }

    fun meta(d: File): LabMeta = runCatching {
        json.decodeFromString<LabMeta>(File(d, META).readText())
    }.getOrDefault(LabMeta(createdAt = d.lastModified(), changedAt = d.lastModified()))

    fun saveMeta(d: File, m: LabMeta) = SafeFile.write(File(d, META), json.encodeToString(m))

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
