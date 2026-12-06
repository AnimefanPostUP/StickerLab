package android.widget

import android.content.Context
import android.content.DesktopHost

/** android.widget.Toast: a short message in the window (see [DesktopHost.toast]). */
class Toast private constructor(private val text: CharSequence, private val duration: Int) {
    fun show() = DesktopHost.toast(text.toString(), duration == LENGTH_LONG)
    fun cancel() {}

    companion object {
        const val LENGTH_SHORT = 0
        const val LENGTH_LONG = 1
        @JvmStatic fun makeText(context: Context?, text: CharSequence, duration: Int) = Toast(text, duration)
    }
}
