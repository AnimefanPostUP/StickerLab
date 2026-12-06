package android.content

import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Size
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * android.content.ContentResolver over the file system: file URIs are read and written directly;
 * the media store ("gallery") is the user's Pictures / Videos folder.
 */
class ContentResolver private constructor() {
    fun openInputStream(uri: Uri): InputStream? = uri.file?.let { FileInputStream(it) }

    fun openOutputStream(uri: Uri): OutputStream? = openOutputStream(uri, "w")

    fun openOutputStream(uri: Uri, mode: String): OutputStream? = uri.file?.let { f ->
        f.parentFile?.mkdirs()
        FileOutputStream(f, mode.contains('a'))
    }

    fun getType(uri: Uri): String? = uri.lastPathSegment?.let { mimeOf(it) }

    fun query(uri: Uri, projection: Array<String>?, selection: String?, selectionArgs: Array<String>?, sortOrder: String?): Cursor? {
        if (uri.toString().startsWith(MEDIA)) return queryMedia(uri, projection, selection, selectionArgs)
        val f = uri.file ?: return null
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return MatrixCursor(cols).apply { addRow(cols.map { column(f, it) }.toTypedArray()) }
    }

    private fun column(f: File, c: String): Any? = when (c) {
        OpenableColumns.DISPLAY_NAME, MediaStore.MediaColumns.DISPLAY_NAME -> f.name
        OpenableColumns.SIZE -> f.length()
        MediaStore.MediaColumns.DATA -> f.absolutePath
        MediaStore.MediaColumns.DATE_ADDED, MediaStore.MediaColumns.DATE_MODIFIED -> f.lastModified() / 1000
        MediaStore.MediaColumns.MIME_TYPE -> mimeOf(f.name)
        else -> null
    }

    /**
     * Media in a folder of Pictures: the selection "relative_path LIKE ?" with an argument like
     * "Pictures/StickerCreator%" names the folder; [MediaStore.MediaColumns._ID] is an index into
     * [mediaFiles].
     */
    private fun queryMedia(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?): Cursor {
        val cols = projection ?: arrayOf(MediaStore.MediaColumns._ID)
        val rel = if (selection?.contains(MediaStore.MediaColumns.RELATIVE_PATH) == true) args?.firstOrNull()?.trimEnd('%', '/') else null
        val dir = File(System.getProperty("user.home"), rel ?: "Pictures")
        val files = dir.walkTopDown().maxDepth(3).filter { it.isFile && mimeOf(it.name)?.startsWith("image/") == true }
            .sortedByDescending { it.lastModified() }.toList()
        val c = MatrixCursor(cols)
        for (f in files) {
            val id = synchronized(mediaFiles) { mediaFiles.indexOf(f).takeIf { it >= 0 } ?: mediaFiles.size.also { mediaFiles += f } }
            c.addRow(cols.map { if (it == MediaStore.MediaColumns._ID) id.toLong() else column(f, it) }.toTypedArray())
        }
        return c
    }

    /** A media URI ("content://media/…/<id>") as the file it stands for. */
    private fun resolveMedia(uri: Uri): Uri {
        if (!uri.toString().startsWith(MEDIA)) return uri
        val id = uri.lastPathSegment?.toIntOrNull() ?: return uri
        return synchronized(mediaFiles) { mediaFiles.getOrNull(id) }?.let(Uri::fromFile) ?: uri
    }

    /** Adds a file to the media store: Pictures (or Videos) / relative path / display name. */
    fun insert(url: Uri, values: ContentValues?): Uri? {
        val name = values?.getAsString(MediaStore.MediaColumns.DISPLAY_NAME) ?: return null
        val video = url.toString().contains("/video/")
        val rel = values.getAsString(MediaStore.MediaColumns.RELATIVE_PATH)
            ?: if (video) "Videos" else "Pictures"
        val dir = File(System.getProperty("user.home"), rel.replace('/', File.separatorChar)).apply { mkdirs() }
        val base = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
        var f = File(dir, name)
        var n = 1
        while (f.exists()) f = File(dir, "$base ($n)$ext").also { n++ }
        f.createNewFile()
        return Uri.fromFile(f)
    }

    fun update(uri: Uri, values: ContentValues?, where: String?, selectionArgs: Array<String>?): Int = if (uri.file?.exists() == true) 1 else 0

    fun delete(url: Uri, where: String?, selectionArgs: Array<String>?): Int = if (resolveMedia(url).file?.delete() == true) 1 else 0

    fun loadThumbnail(uri: Uri, size: Size, signal: android.os.CancellationSignal?): Bitmap {
        val f = resolveMedia(uri).file ?: throw java.io.FileNotFoundException(uri.toString())
        val bmp = android.graphics.BitmapFactory.decodeFile(f.path) ?: throw java.io.IOException("Cannot decode $f")
        val s = minOf(1f, size.width.toFloat() / bmp.width, size.height.toFloat() / bmp.height)
        if (s >= 1f) return bmp
        return Bitmap.createScaledBitmap(bmp, (bmp.width * s).toInt().coerceAtLeast(1), (bmp.height * s).toInt().coerceAtLeast(1), true)
    }

    // ---------------------------------------------------------------- persisted folder access

    class UriPermission(val uri: Uri, val isReadPermission: Boolean, val isWritePermission: Boolean, val persistedTime: Long)

    private val grants by lazy { Context().getSharedPreferences("uri_permissions", 0) }

    val persistedUriPermissions: List<UriPermission>
        get() = grants.all.keys.map { UriPermission(Uri.parse(it), true, true, 0L) }

    fun takePersistableUriPermission(uri: Uri, modeFlags: Int) { grants.edit().putBoolean(uri.toString(), true).apply() }
    fun releasePersistableUriPermission(uri: Uri, modeFlags: Int) { grants.edit().remove(uri.toString()).apply() }

    /** For decoders: media URIs as files. */
    fun fileOf(uri: Uri): File? = resolveMedia(uri).file

    companion object {
        const val SCHEME_FILE = "file"
        const val SCHEME_CONTENT = "content"
        private const val MEDIA = "content://media/"

        val instance = ContentResolver()
        private val mediaFiles = ArrayList<File>()

        fun mimeOf(name: String): String? = when (name.substringAfterLast('.', "").lowercase()) {
            "png" -> "image/png"; "jpg", "jpeg" -> "image/jpeg"; "webp" -> "image/webp"; "gif" -> "image/gif"
            "bmp" -> "image/bmp"; "heic", "heif" -> "image/heif"; "avif" -> "image/avif"
            "mp4" -> "video/mp4"; "webm" -> "video/webm"
            "ttf" -> "font/ttf"; "otf" -> "font/otf"
            "json" -> "application/json"; "zip" -> "application/zip"
            "stickerlab", "slab" -> "application/octet-stream"
            else -> null
        }
    }
}
