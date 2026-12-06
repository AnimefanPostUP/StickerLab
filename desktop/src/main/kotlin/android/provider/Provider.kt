package android.provider

import android.content.ContentResolver
import android.net.Uri
import java.io.File

/** android.provider.OpenableColumns */
object OpenableColumns {
    const val DISPLAY_NAME = "_display_name"
    const val SIZE = "_size"
}

/** android.provider.MediaStore: the "gallery" is the user's Pictures (and Videos) folder. */
object MediaStore {
    const val AUTHORITY = "media"

    object MediaColumns {
        const val _ID = "_id"
        const val DISPLAY_NAME = "_display_name"
        const val MIME_TYPE = "mime_type"
        const val RELATIVE_PATH = "relative_path"
        const val IS_PENDING = "is_pending"
        const val DATE_ADDED = "date_added"
        const val DATE_MODIFIED = "date_modified"
        const val SIZE = "_size"
        const val DATA = "_data"
        const val WIDTH = "width"
        const val HEIGHT = "height"
    }

    object Images {
        object Media {
            const val _ID = MediaColumns._ID
            const val DISPLAY_NAME = MediaColumns.DISPLAY_NAME
            const val MIME_TYPE = MediaColumns.MIME_TYPE
            const val RELATIVE_PATH = MediaColumns.RELATIVE_PATH
            const val IS_PENDING = MediaColumns.IS_PENDING
            const val DATE_ADDED = MediaColumns.DATE_ADDED
            const val DATE_MODIFIED = MediaColumns.DATE_MODIFIED
            const val SIZE = MediaColumns.SIZE
            const val DATA = MediaColumns.DATA
            @JvmField val EXTERNAL_CONTENT_URI: Uri = Uri.parse("content://media/external/images/media")
            @JvmStatic fun getContentUri(volumeName: String): Uri = EXTERNAL_CONTENT_URI
        }
    }

    object Video {
        object Media {
            const val _ID = MediaColumns._ID
            const val DISPLAY_NAME = MediaColumns.DISPLAY_NAME
            const val MIME_TYPE = MediaColumns.MIME_TYPE
            const val RELATIVE_PATH = MediaColumns.RELATIVE_PATH
            const val IS_PENDING = MediaColumns.IS_PENDING
            const val DATE_ADDED = MediaColumns.DATE_ADDED
            @JvmField val EXTERNAL_CONTENT_URI: Uri = Uri.parse("content://media/external/video/media")
            @JvmStatic fun getContentUri(volumeName: String): Uri = EXTERNAL_CONTENT_URI
        }
    }

    object Downloads {
        @JvmField val EXTERNAL_CONTENT_URI: Uri = Uri.parse("content://media/external/downloads")
    }

    const val VOLUME_EXTERNAL_PRIMARY = "external_primary"
}

/** android.provider.DocumentsContract: a "tree" is a folder, a document a file in it. */
object DocumentsContract {
    object Document {
        const val COLUMN_DOCUMENT_ID = "document_id"
        const val COLUMN_DISPLAY_NAME = "_display_name"
        const val COLUMN_MIME_TYPE = "mime_type"
        const val COLUMN_SIZE = "_size"
        const val COLUMN_LAST_MODIFIED = "last_modified"
        const val MIME_TYPE_DIR = "vnd.android.document/directory"
    }

    @JvmStatic fun getTreeDocumentId(documentUri: Uri): String = documentUri.file?.path ?: documentUri.toString()
    @JvmStatic fun getDocumentId(documentUri: Uri): String = getTreeDocumentId(documentUri)
    @JvmStatic fun buildDocumentUriUsingTree(treeUri: Uri, documentId: String): Uri = Uri.fromFile(File(documentId))
    @JvmStatic fun buildChildDocumentsUriUsingTree(treeUri: Uri, parentDocumentId: String): Uri = Uri.fromFile(File(parentDocumentId))

    @JvmStatic fun createDocument(content: ContentResolver, parentDocumentUri: Uri, mimeType: String, displayName: String): Uri? {
        val dir = parentDocumentUri.file ?: return null
        if (mimeType == Document.MIME_TYPE_DIR) return File(dir, displayName).takeIf { it.mkdirs() || it.isDirectory }?.let(Uri::fromFile)
        val base = displayName.substringBeforeLast('.')
        val ext = displayName.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
        var f = File(dir, displayName)
        var n = 1
        while (f.exists()) f = File(dir, "$base ($n)$ext").also { n++ }
        f.parentFile?.mkdirs()
        return if (f.createNewFile()) Uri.fromFile(f) else null
    }

    @JvmStatic fun deleteDocument(content: ContentResolver, documentUri: Uri): Boolean = documentUri.file?.delete() ?: false
    @JvmStatic fun renameDocument(content: ContentResolver, documentUri: Uri, displayName: String): Uri? {
        val f = documentUri.file ?: return null
        val to = File(f.parentFile, displayName)
        return if (f.renameTo(to)) Uri.fromFile(to) else null
    }
}

/** android.provider.Settings (placeholder). */
object Settings {
    const val ACTION_APPLICATION_DETAILS_SETTINGS = "android.settings.APPLICATION_DETAILS_SETTINGS"
}
