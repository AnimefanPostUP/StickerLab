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
 * Projects: one folder per animation with the image (sticker.png, never changed), the
 * animation (doc.json), meta.json and a thumbnail of the first frame (thumb.png).
 */
object LabStore {
    const val STICKER = "sticker.png"
    const val DOC = "doc.json"
    const val META = "meta.json"
    const val THUMB = "thumb.png"
    /** Earlier versions of the document ([versions]). */
    const val VERSIONS = "versions"
    const val DEFAULT_VERSIONS = 6
    const val MIN_VERSIONS = 3
    const val MAX_VERSIONS = 50
    /** How many versions a project keeps, and as many of the user's own ([keepNow]) (Settings). */
    @Volatile var keepVersions = DEFAULT_VERSIONS
    /** At the end of the name of a version the user kept. */
    private const val OWN = "k"
    /** Pictures taken out of the project: still there for undo and the versions that show them ([purgeRemoved]). */
    const val REMOVED = "removed"
    /** Deleted projects ([trashed]). */
    private const val TRASH = ".trash"
    const val TRASH_DAYS = 30
    private const val DAY_MS = 86_400_000L
    private const val VERSION_EVERY_MS = 3 * 60_000L
    /** There while the editor's camera view is on ([cameraView]). */
    const val CAMERA_VIEW = "camera.view"
    /** The whole loop, small and animated, for the home screen ([com.subspace.stickerlab.anim.PreviewGifs]). */
    const val PREVIEW_GIF = "thumb.gif"
    /** Imported images are scaled down to this edge (GIFs are rarely larger than 1024 px). */
    const val MAX_EDGE = 1280

    /** (Not a number and infinite are written too: one such value anywhere made every save fail.) */
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; allowSpecialFloatingPointValues = true }

    fun root(ctx: Context) = File(ctx.filesDir, "projects").apply { mkdirs() }
    fun dir(ctx: Context, id: String) = File(root(ctx), id)

    /**
     * The project folders: those with a document (or, from before there was one, the image).
     * Not by the image alone: removing the first picture (Library › Media) deletes
     * sticker.png, and the project then went missing from the home screen.
     */
    fun list(ctx: Context): List<File> =
        root(ctx).listFiles { f -> f.isDirectory && !f.name.startsWith(".") && (File(f, DOC).exists() || File(f, STICKER).exists() || File(f, VERSIONS).exists()) }?.toList().orEmpty()

    /** New project from an image (PNG with transparency, typically from StickerCreator). */
    fun create(ctx: Context, uri: Uri, doc: AnimDoc, folder: String? = null): String {
        val title = displayName(ctx, uri)?.substringBeforeLast('.').orEmpty()
        // an animated GIF: the first image shows it as a spritesheet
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

    fun create(ctx: Context, image: Bitmap, doc: AnimDoc, title: String, folder: String? = null): String {
        val id = "lab_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().take(4)
        val d = dir(ctx, id).apply { mkdirs() }
        SafeFile.write(File(d, STICKER)) { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        saveDoc(d, doc)
        val now = System.currentTimeMillis()
        saveMeta(d, LabMeta(title, now, now, folder))
        return id
    }

    /** A copy of project [id] beside it, called [title] (null = "… (copy)"); returns its id. */
    fun duplicate(ctx: Context, id: String, title: String? = null): String {
        val src = dir(ctx, id)
        val nid = "lab_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().take(4)
        val d = dir(ctx, nid)
        src.copyRecursively(d)
        File(d, EditHistory.UNDO).delete()
        // (one being written just then)
        d.listFiles { f -> f.name.endsWith(".tmp") }?.forEach { it.delete() }
        com.subspace.stickerlab.anim.PreviewGifs.copied(src, d)
        val m = meta(d)
        val now = System.currentTimeMillis()
        saveMeta(d, m.copy(title = title ?: if (m.title.isEmpty()) "Copy" else m.title + " (copy)", createdAt = now, changedAt = now))
        return nid
    }

    /** The first number no variant of project [title] has yet ("[title] 2", "[title] 3"…). */
    fun freeSuffix(ctx: Context, title: String): String {
        val names = list(ctx).mapTo(HashSet()) { meta(it).title }
        return generateSequence(2) { it + 1 }.first { variantName(title, "$it") !in names }.toString()
    }

    fun variantName(title: String, suffix: String) = listOf(title.ifBlank { "Untitled" }, suffix.trim()).filter { it.isNotEmpty() }.joinToString(" ")

    /** Moves project [id] to the trash, where it stays for [TRASH_DAYS] days. */
    fun delete(ctx: Context, id: String) {
        val d = dir(ctx, id)
        if (!d.exists()) return
        val to = File(File(root(ctx), TRASH).apply { mkdirs() }, "${System.currentTimeMillis()}_$id")
        check(d.renameTo(to)) { "Could not move the project to the trash" }
    }

    /** A deleted project: its folder in the trash and when it was deleted. */
    class Trashed(val dir: File, val at: Long, val title: String)

    /** The deleted projects, the last one first. */
    fun trashed(ctx: Context): List<Trashed> = File(root(ctx), TRASH).listFiles { f -> f.isDirectory }.orEmpty()
        .mapNotNull { f -> f.name.substringBefore('_').toLongOrNull()?.let { Trashed(f, it, meta(f).title) } }.sortedByDescending { it.at }

    /** Puts [t] back among the projects; returns its id. */
    fun restore(ctx: Context, t: Trashed): String {
        var id = t.dir.name.substringAfter('_')
        if (dir(ctx, id).exists()) id = "lab_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().take(4)
        check(t.dir.renameTo(dir(ctx, id))) { "Could not put the project back" }
        listChanged.value++
        return id
    }

    /** Deletes for good what has been in the trash for longer than [TRASH_DAYS] days. */
    fun purgeTrash(ctx: Context, now: Long = System.currentTimeMillis()) =
        File(root(ctx), TRASH).listFiles().orEmpty().forEach { f -> f.name.substringBefore('_').toLongOrNull()?.let { if (now - it > TRASH_DAYS * DAY_MS) f.deleteRecursively() } }

    /** Goes up when projects came back from somewhere else than the home screen itself. */
    val listChanged = kotlinx.coroutines.flow.MutableStateFlow(0)

    /** Takes picture [name] out of project [d]; it stays in [REMOVED] for what still shows it. */
    fun removeImage(d: File, name: String) {
        val f = File(d, name)
        if (!f.exists()) return
        val to = File(File(d, REMOVED).apply { mkdirs() }, name)
        java.nio.file.Files.move(f.toPath(), to.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        to.setLastModified(System.currentTimeMillis())
    }

    /** Deletes for good the removed pictures that are older than [TRASH_DAYS] days and that no version shows. */
    fun purgeRemoved(d: File, now: Long = System.currentTimeMillis()) {
        val old = File(d, REMOVED).listFiles().orEmpty().filter { now - it.lastModified() > TRASH_DAYS * DAY_MS }
        if (old.isEmpty()) return
        val texts = (versions(d) + File(d, DOC) + File(d, EditHistory.DELETED)).filter { it.exists() }.map { it.readText() } + EditHistory.undoText(d)
        old.filter { f -> texts.none { "\"${f.name}\"" in it } }.forEach { it.delete() }
    }

    /** The project's document, upgraded to the scene format (version 1 projects: one image element). */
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
        // (a project from before there were documents: only an image)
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
        val doc = versions(dir(ctx, id)).firstOrNull { unreadable(it) == null }?.let(::read) ?: Migration.upgrade(AnimDoc.NEW)
        return copyWith(ctx, id, doc, "repaired")
    }

    /** A new project: [id] as in its version [v]. */
    fun versionCopy(ctx: Context, id: String, v: File): String = copyWith(ctx, id, read(v), "earlier")

    private fun copyWith(ctx: Context, id: String, doc: AnimDoc, what: String): String {
        val src = dir(ctx, id)
        val nid = "lab_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().take(4)
        // (made under a hidden name: it is in the list only once it is whole)
        val tmp = File(root(ctx), ".repair_$nid").apply { deleteRecursively() }
        try {
            src.copyRecursively(tmp)
            File(tmp, DOC).delete(); File(tmp, EditHistory.UNDO).delete()
            // (they show the project as it was last)
            File(tmp, PREVIEW_GIF).delete(); File(tmp, THUMB).delete()
            val m = meta(src); val now = System.currentTimeMillis()
            saveMeta(tmp, m.copy(title = (m.title.ifEmpty { "Project" }) + " ($what)", createdAt = now, changedAt = now))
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
    fun versionTime(f: File): Long = f.name.removeSuffix(".json").removeSuffix(OWN).toLongOrNull() ?: 0L

    /** The user kept this version ([keepNow]). */
    fun isOwn(f: File) = f.name.endsWith("$OWN.json")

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
        requireNotNull(BitmapFactory.decodeFile((File(d, name).takeIf { it.exists() } ?: File(File(d, REMOVED), name)).path, BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        })) { "Picture $name missing" }

    /** A picture added to a project: its file [name], a [title] from the file name, and when it was an animated GIF its [sheet] and length ([seconds]). */
    class Imported(val name: String, val title: String, val sheet: SpriteSheet? = null, val seconds: Float = 0f)

    /**
     * Adds another image to project [d] (decoded like an import); returns its file name. An
     * animated GIF becomes a spritesheet ([gifSheet]); [whole] = keep the picture as it is (no
     * margins trimmed: a spritesheet's grid must stay).
     */
    fun addImage(ctx: Context, d: File, uri: Uri, whole: Boolean = false): Imported {
        val gif = runCatching { gifSheet(ctx, uri) }.getOrNull()
        val bmp = gif?.bitmap ?: if (whole) decodeWhole(ctx, uri) else decode(ctx, uri)
        val title = displayName(ctx, uri)?.substringBeforeLast('.').orEmpty()
        var n = 2
        // (the name of a removed one still means that one: undo, versions)
        while (File(d, "sticker_$n.png").exists() || File(File(d, REMOVED), "sticker_$n.png").exists()) n++
        val name = "sticker_$n.png"
        SafeFile.write(File(d, name)) { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Imported(name, title, gif?.sheet, gif?.seconds ?: 0f)
    }

    /** Picture [name] of project [from] in project [to] too: its name there (a new one unless the same picture is there already); null when it is gone. */
    fun copyImage(from: File, name: String, to: File): String? {
        val f = File(from, name).takeIf { it.isFile } ?: File(File(from, REMOVED), name).takeIf { it.isFile } ?: return null
        val bytes = f.readBytes()
        to.listFiles { x -> x.name.startsWith("sticker") && x.name.endsWith(".png") && x.length() == f.length() }?.firstOrNull { it.readBytes().contentEquals(bytes) }?.let { return it.name }
        var n = 2
        while (File(to, "sticker_$n.png").exists() || File(File(to, REMOVED), "sticker_$n.png").exists()) n++
        SafeFile.write(File(to, "sticker_$n.png")) { it.write(bytes) }
        return "sticker_$n.png"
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
        val have = versions(d).filterNot(::isOwn)
        val at = f.lastModified()
        if (have.isNotEmpty() && at - versionTime(have[0]) in 0 until VERSION_EVERY_MS) return
        if (have.any { it.length() == f.length() && it.readText() == f.readText() }) return
        store(d, f, "$at.json")
    }

    private fun store(d: File, f: File, name: String) {
        SafeFile.write(File(File(d, VERSIONS).apply { mkdirs() }, name)) { out -> f.inputStream().use { it.copyTo(out) } }
        thin(d)
    }

    /** Lets go of the versions there are too many of. */
    private fun thin(d: File) {
        val (own, auto) = versions(d).partition(::isOwn)
        own.drop(keepVersions).forEach { it.delete() }
        spare(auto.map(::versionTime), keepVersions, System.currentTimeMillis()).forEach { auto[it].delete() }
    }

    /**
     * Which of the versions from [times] (the newest first) go so that [most] are left: the newest and
     * the oldest stay, and between them those that are far apart for their age. So a few versions reach
     * from minutes back to days back, instead of all being from the last minutes.
     */
    fun spare(times: List<Long>, most: Int, now: Long): List<Int> {
        val left = times.indices.toMutableList()
        while (left.size > most.coerceAtLeast(1)) {
            val old = left.size - 1
            val k = if (left.size <= 2 || now - times[left[old]] > TRASH_DAYS * DAY_MS) old else (1 until old).minBy { i ->
                (times[left[i - 1]] - times[left[i + 1]]).toDouble() / (now - times[left[i + 1]] + VERSION_EVERY_MS).coerceAtLeast(1L)
            }
            left.removeAt(k)
        }
        return times.indices - left.toSet()
    }

    /** Keeps project [d]'s document as it is now as a version of the user's own. */
    fun keepNow(d: File) = synchronized(writing) {
        val f = File(d, DOC)
        if (!isGood(f)) throw Broken(d, null, "not kept")
        store(d, f, "${System.currentTimeMillis()}$OWN.json")
    }

    /** The document of version [v]. */
    fun readVersion(v: File): AnimDoc = read(v)

    /** Project [d] is as in version [v] again; how it was until now is kept as a version. */
    fun goBack(d: File, v: File) = synchronized(writing) {
        val doc = read(v)
        keepCurrent(d)
        saveDoc(d, doc)
    }

    /** The document as it is now is kept as a version, however new the last one is. */
    fun keepCurrent(d: File) = synchronized(writing) {
        val f = File(d, DOC)
        if (!isGood(f)) throw Broken(d, null, "not written over")
        if (versions(d).none { it.readText() == f.readText() }) store(d, f, "${System.currentTimeMillis()}.json")
    }

    fun meta(d: File): LabMeta = SafeFile.read(File(d, META)) { json.decodeFromString<LabMeta>(it) } ?: LabMeta(createdAt = d.lastModified(), changedAt = d.lastModified())

    fun saveMeta(d: File, m: LabMeta) = SafeFile.store(File(d, META), json.encodeToString(m))

    fun rename(ctx: Context, id: String, title: String) {
        val d = dir(ctx, id)
        saveMeta(d, meta(d).copy(title = title.trim()))
    }

    fun loadFirstImage(d: File): Bitmap = loadImage(d, STICKER)

    fun saveThumb(d: File, bmp: Bitmap) {
        runCatching { SafeFile.write(File(d, THUMB)) { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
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
