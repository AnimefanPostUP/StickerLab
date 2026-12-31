package com.subspace.stickerlab.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import kotlinx.serialization.Serializable
import java.io.File

/**
 * A folder of projects: its name, color ([color] ARGB, null = default) and picture: [icon] is the
 * finished icon, [iconSource] the picture it was cut from with [iconFrame] (to adjust it again).
 * [parent]: the folder it is in, by name; null = top level.
 */
@Serializable
data class FolderInfo(
    val name: String,
    val color: Int? = null,
    val icon: String? = null,
    val iconSource: String? = null,
    val iconFrame: IconFrame? = null,
    val parent: String? = null,
)

/**
 * How a picture sits in the icon box (aspect [FOLDER_ICON_ASPECT]): [zoom] 1 = it just covers
 * the box (below 1 it gets smaller than the box, the rest stays transparent); [x], [y] = its
 * center's offset from the box's center, in box widths.
 */
@Serializable
data class IconFrame(val zoom: Float = 1f, val x: Float = 0f, val y: Float = 0f)

/** Width / height of a folder icon: the folder symbol it fills (and is cut to the shape of). */
const val FOLDER_ICON_ASPECT = 20f / 16f

/**
 * Folders of the home screen (as in StickerCreator). Folders are only names: a project belongs
 * to the folder named in its [LabMeta.folder]; the list of folders (with their looks) is kept in
 * folders.json so empty folders exist too. A name is there once, wherever in the folders it is.
 */
object LabFolders {
    private const val FOLDERS = "folders.json"
    private val json get() = LabStore.json

    /** All folders with their look. */
    fun infos(ctx: Context): List<FolderInfo> {
        return SafeFile.read(File(LabStore.root(ctx), FOLDERS)) { json.decodeFromString<List<FolderInfo>>(it) } ?: emptyList()
    }

    fun names(ctx: Context): List<String> = infos(ctx).map { it.name }

    private fun save(ctx: Context, list: List<FolderInfo>) {
        val f = File(LabStore.root(ctx), FOLDERS)
        SafeFile.store(f, json.encodeToString(list.distinctBy { it.name }.sortedBy { it.name.lowercase() }))
    }

    /** Changes folder [name] (added first if it is only known from a project). */
    private fun update(ctx: Context, name: String, change: (FolderInfo) -> FolderInfo) {
        val list = infos(ctx)
        save(ctx, if (list.any { it.name == name }) list.map { if (it.name == name) change(it) else it } else list + change(FolderInfo(name)))
    }

    /** False if the name is blank or taken. */
    fun create(ctx: Context, name: String, parent: String? = null): Boolean {
        val n = name.trim()
        val list = infos(ctx)
        if (n.isEmpty() || list.any { it.name.equals(n, ignoreCase = true) }) return false
        save(ctx, list + FolderInfo(n, parent = parent))
        return true
    }

    fun rename(ctx: Context, old: String, new: String): Boolean {
        val n = new.trim()
        val list = infos(ctx)
        if (n.isEmpty() || (n != old && list.any { it.name.equals(n, ignoreCase = true) && it.name != old })) return false
        update(ctx, old) { it.copy(name = n) }
        save(ctx, infos(ctx).map { if (it.parent == old) it.copy(parent = n) else it })
        forEachProject(ctx) { d, m -> if (m.folder == old) LabStore.saveMeta(d, m.copy(folder = n)) }
        return true
    }

    /** Removes the folder; its projects and folders move to where it was (nothing is deleted). */
    fun delete(ctx: Context, name: String) {
        val list = infos(ctx)
        val gone = list.find { it.name == name }
        gone?.let { deleteIconFiles(ctx, it) }
        save(ctx, list.filter { it.name != name }.map { if (it.parent == name) it.copy(parent = gone?.parent) else it })
        forEachProject(ctx) { d, m -> if (m.folder == name) LabStore.saveMeta(d, m.copy(folder = gone?.parent)) }
    }

    /** Puts folder [name] with all in it into [to] (null = top level); false when that is itself or inside it. */
    fun moveFolder(ctx: Context, name: String, to: String?): Boolean {
        if (to != null && to in under(parents(infos(ctx)), name)) return false
        update(ctx, name) { it.copy(parent = to) }
        return true
    }

    /** The folder each folder is in; one that is not there any more, or a circle, counts as the top level. */
    fun parents(list: List<FolderInfo>): Map<String, String?> {
        val raw = list.associate { it.name to it.parent }
        return raw.mapValues { (n, p) ->
            var at = p; var steps = 0
            while (at != null && at != n && steps++ <= raw.size) at = raw[at]
            p.takeIf { it in raw && at == null }
        }
    }

    /** [name] and every folder inside it, however deep. */
    fun under(parents: Map<String, String?>, name: String): Set<String> {
        val out = linkedSetOf(name)
        while (out.addAll(parents.filter { it.value in out }.keys)) Unit
        return out
    }

    /** The folders from the top level down to [name]. */
    fun path(parents: Map<String, String?>, name: String): List<String> = generateSequence(name) { parents[it] }.take(parents.size + 1).toList().asReversed()

    /** [wanted], or with the first number that makes it one no folder has yet. */
    fun freeName(ctx: Context, wanted: String): String {
        val had = infos(ctx).mapTo(HashSet()) { it.name.lowercase() }.also { s -> forEachProject(ctx) { _, m -> m.folder?.let { s += it.lowercase() } } }
        val base = wanted.trim().ifEmpty { "New folder" }
        return generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base $it" }.first { it.lowercase() !in had }
    }

    /** A new folder where project [onto] is, with it and [ids] inside, called like [onto] and with its preview as the picture. Returns its name. */
    fun fromProjects(ctx: Context, ids: List<String>, onto: String, picture: (File) -> Bitmap? = { LabStore.loadThumb(it, 512) }): String {
        val d = LabStore.dir(ctx, onto); val m = LabStore.meta(d)
        val name = freeName(ctx, m.title)
        check(create(ctx, name, m.folder)) { "Could not make the folder" }
        (listOf(onto) + ids).distinct().forEach { move(ctx, it, name) }
        // (without a picture it is a folder all the same)
        runCatching { picture(d)?.let { b -> setIcon(ctx, name, b, IconFrame(zoom = if (filled(b)) 1f else whole(b)), newSource = true) } }
        return name
    }

    /** The zoom that shows all of [b] in the icon. */
    private fun whole(b: Bitmap): Float = (ICON_W.toFloat() / b.width to ICON_H.toFloat() / b.height).let { (x, y) -> minOf(x, y) / maxOf(x, y) }

    /** [b] reaches its corners (it may be cropped; anything else is shown whole). */
    private fun filled(b: Bitmap): Boolean = listOf(0 to 0, b.width - 1 to 0, 0 to b.height - 1, b.width - 1 to b.height - 1).all { (x, y) -> b.getPixel(x, y) ushr 24 > 200 }

    /** Puts project [id] into [folder] (null = top level). */
    fun move(ctx: Context, id: String, folder: String?) {
        val d = LabStore.dir(ctx, id)
        LabStore.saveMeta(d, LabStore.meta(d).copy(folder = folder))
    }

    /** [argb] null = the default color. */
    fun setColor(ctx: Context, name: String, argb: Int?) = update(ctx, name) { it.copy(color = argb) }

    private fun iconsDir(ctx: Context) = File(LabStore.root(ctx), ".folder_icons").apply { mkdirs() }

    fun iconFile(ctx: Context, info: FolderInfo): File? = info.icon?.let { File(iconsDir(ctx), it) }?.takeIf { it.exists() }

    /** The picture the folder's icon was cut from, or null. */
    fun iconSource(ctx: Context, info: FolderInfo): File? = info.iconSource?.let { File(iconsDir(ctx), it) }?.takeIf { it.exists() }

    /** Loads a picture (e.g. from the gallery) to cut an icon from. */
    fun loadIconSource(ctx: Context, uri: Uri): Bitmap = LabStore.decode(ctx, uri)

    /**
     * Cuts the folder's icon from [source] as placed by [frame] and stores it. [newSource]: the
     * picture is new and is stored too (otherwise the stored one is kept).
     */
    fun setIcon(ctx: Context, name: String, source: Bitmap, frame: IconFrame, newSource: Boolean) {
        val old = infos(ctx).find { it.name == name }
        old?.let { iconFile(ctx, it)?.delete() }
        val stamp = System.currentTimeMillis()
        val iconName = "icon_$stamp.png"
        savePng(renderIcon(source, frame, ICON_W, ICON_H), File(iconsDir(ctx), iconName))
        var srcName = old?.iconSource
        if (newSource || srcName == null) {
            old?.let { iconSource(ctx, it)?.delete() }
            srcName = "src_$stamp.png"
            savePng(source, File(iconsDir(ctx), srcName))
        }
        update(ctx, name) { it.copy(icon = iconName, iconSource = srcName, iconFrame = frame) }
    }

    fun removeIcon(ctx: Context, name: String) {
        infos(ctx).find { it.name == name }?.let { deleteIconFiles(ctx, it) }
        update(ctx, name) { it.copy(icon = null, iconSource = null, iconFrame = null) }
    }

    private fun deleteIconFiles(ctx: Context, info: FolderInfo) {
        iconFile(ctx, info)?.delete()
        iconSource(ctx, info)?.delete()
    }

    /** [tmp] becomes [f] (replacing it). */
    private fun replace(tmp: File, f: File) {
        java.nio.file.Files.move(tmp.toPath(), f.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
    }

    private fun savePng(b: Bitmap, f: File) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        replace(tmp, f)
    }

    /** [source] placed by [frame] into a transparent [w] x [h] image. */
    fun renderIcon(source: Bitmap, frame: IconFrame, w: Int, h: Int): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cover = maxOf(w.toFloat() / source.width, h.toFloat() / source.height)
        val d = cover * frame.zoom
        val m = Matrix().apply {
            postScale(d, d)
            postTranslate(w / 2f + frame.x * w - source.width * d / 2f, h / 2f + frame.y * w - source.height * d / 2f)
        }
        Canvas(out).drawBitmap(source, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    private const val ICON_W = 440
    private val ICON_H = (ICON_W / FOLDER_ICON_ASPECT).toInt()

    private fun forEachProject(ctx: Context, f: (File, LabMeta) -> Unit) {
        LabStore.list(ctx).forEach { f(it, LabStore.meta(it)) }
    }
}
