package androidx.compose.ui.graphics

/*
 * What androidx.compose.ui.graphics offers on Android to pass bitmaps between android.graphics and
 * Compose; here between the desktop android.graphics (Skia) and Compose for Desktop.
 */

/** The bitmap as a Compose image (sharing its pixels, as on Android). */
fun android.graphics.Bitmap.asImageBitmap(): ImageBitmap {
    shareWithCompose()
    return sk.asComposeImageBitmap()
}

/** A Compose image as a bitmap (a copy of its pixels). */
fun ImageBitmap.asAndroidBitmap(): android.graphics.Bitmap = android.graphics.Bitmap.fromSkia(asSkiaBitmap())

/** An android.graphics path as a Compose path. */
fun android.graphics.Path.asComposePath(): Path = sk.asComposePath()
