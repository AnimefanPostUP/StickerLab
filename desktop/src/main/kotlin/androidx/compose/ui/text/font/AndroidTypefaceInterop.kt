package androidx.compose.ui.text.font

/** A Compose font family of an android.graphics typeface (as on Android). */
fun FontFamily(typeface: android.graphics.Typeface): FontFamily =
    FontFamily(androidx.compose.ui.text.platform.Typeface(typeface.sk))
