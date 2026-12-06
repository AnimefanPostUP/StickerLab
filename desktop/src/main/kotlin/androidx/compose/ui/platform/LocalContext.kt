package androidx.compose.ui.platform

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf

/** The app's context (provided by the desktop app's window). */
val LocalContext = staticCompositionLocalOf<Context> { error("LocalContext not provided") }
