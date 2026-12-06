package androidx.activity.result

import androidx.activity.result.contract.ActivityResultContracts

/** androidx.activity.result.PickVisualMediaRequest */
class PickVisualMediaRequest(
    val mediaType: ActivityResultContracts.PickVisualMedia.VisualMediaType = ActivityResultContracts.PickVisualMedia.ImageAndVideo,
)

/** androidx.activity.result.ActivityResultLauncher */
abstract class ActivityResultLauncher<I> {
    abstract fun launch(input: I)
    fun unregister() {}
}
