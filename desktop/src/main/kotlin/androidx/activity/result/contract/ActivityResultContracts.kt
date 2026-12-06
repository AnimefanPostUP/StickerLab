package androidx.activity.result.contract

import android.net.Uri
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.DesktopDialogs

/**
 * androidx.activity's result contracts as desktop dialogs: what Android opens another app for
 * (photo picker, files, folder) is a file dialog here; permissions are always granted.
 */
abstract class ActivityResultContract<I, O> {
    /** Shows the dialog for [input] (on the UI thread) and returns its result. */
    abstract fun run(input: I): O
}

class ActivityResultContracts private constructor() {
    class PickVisualMedia : ActivityResultContract<PickVisualMediaRequest, Uri?>() {
        sealed interface VisualMediaType
        object ImageOnly : VisualMediaType
        object VideoOnly : VisualMediaType
        object ImageAndVideo : VisualMediaType
        class SingleMimeType(val mimeType: String) : VisualMediaType

        override fun run(input: PickVisualMediaRequest): Uri? {
            val ext = when (val t = input.mediaType) {
                ImageOnly -> DesktopDialogs.IMAGES
                VideoOnly -> listOf("mp4", "webm", "mov")
                is SingleMimeType -> DesktopDialogs.extensionsOf(arrayOf(t.mimeType))
                else -> DesktopDialogs.IMAGES + listOf("mp4", "webm", "mov")
            }
            return DesktopDialogs.open("Pick a picture", ext, multiple = false).firstOrNull()
        }

        companion object {
            @JvmStatic fun isPhotoPickerAvailable() = true
        }
    }

    class PickMultipleVisualMedia(private val maxItems: Int = 100) : ActivityResultContract<PickVisualMediaRequest, List<Uri>>() {
        override fun run(input: PickVisualMediaRequest): List<Uri> =
            DesktopDialogs.open("Pick pictures", DesktopDialogs.IMAGES, multiple = true).take(maxItems)
    }

    open class OpenDocument : ActivityResultContract<Array<String>, Uri?>() {
        override fun run(input: Array<String>): Uri? = DesktopDialogs.open("Open", DesktopDialogs.extensionsOf(input), multiple = false).firstOrNull()
    }

    open class OpenMultipleDocuments : ActivityResultContract<Array<String>, List<Uri>>() {
        override fun run(input: Array<String>): List<Uri> = DesktopDialogs.open("Open", DesktopDialogs.extensionsOf(input), multiple = true)
    }

    open class GetContent : ActivityResultContract<String, Uri?>() {
        override fun run(input: String): Uri? = DesktopDialogs.open("Open", DesktopDialogs.extensionsOf(arrayOf(input)), multiple = false).firstOrNull()
    }

    open class CreateDocument(private val mimeType: String) : ActivityResultContract<String, Uri?>() {
        override fun run(input: String): Uri? = DesktopDialogs.save("Save", input)
    }

    open class OpenDocumentTree : ActivityResultContract<Uri?, Uri?>() {
        override fun run(input: Uri?): Uri? = DesktopDialogs.folder("Choose a folder", input)
    }

    class RequestMultiplePermissions : ActivityResultContract<Array<String>, Map<String, Boolean>>() {
        override fun run(input: Array<String>): Map<String, Boolean> = input.associateWith { true }
    }

    class RequestPermission : ActivityResultContract<String, Boolean>() {
        override fun run(input: String): Boolean = true
    }
}
