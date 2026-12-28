package com.subspace.stickerlab.ui.common

import android.app.Activity
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import kotlin.math.roundToInt

/**
 * The app's own size of everything and of its texts (Settings › Layout), on top of the device's. Set on the window's resources
 * and not only for the composition: menus and dialogs are windows of their own and take theirs from there.
 * The settings themselves keep the device's ([DeviceSize]), so they can always be read to set it back.
 */
object UiScale {
    /** The device's own, as the window was given it. */
    private var device: Configuration? = null
    /** The device's own density while another is set. */
    internal var own by mutableStateOf<Density?>(null)
        private set

    /** The window got [now] from the system: that is the device's own again. */
    fun given(now: Configuration) { device = Configuration(now) }

    /** [ui]: how large everything is, [font]: how large the texts are besides (1 = as the device has it). */
    @Suppress("DEPRECATION")
    fun apply(a: Activity, ui: Float, font: Float) {
        val from = device ?: Configuration(a.resources.configuration).also { device = it }
        val dpi = (from.densityDpi * ui.coerceIn(MIN_UI, MAX_UI)).roundToInt()
        val scale = dpi / from.densityDpi.toFloat(); val text = from.fontScale * font.coerceIn(MIN_FONT, MAX_FONT)
        own = if (scale == 1f && text == from.fontScale) null else Density(from.densityDpi / 160f, from.fontScale)
        val now = a.resources.configuration
        if (now.densityDpi == dpi && now.fontScale == text) return
        val to = Configuration(from).apply {
            densityDpi = dpi; fontScale = text
            screenWidthDp = (from.screenWidthDp / scale).roundToInt(); screenHeightDp = (from.screenHeightDp / scale).roundToInt()
            smallestScreenWidthDp = (from.smallestScreenWidthDp / scale).roundToInt()
        }
        a.resources.updateConfiguration(to, null)
        a.window?.peekDecorView()?.dispatchConfigurationChanged(to)
    }

    const val MIN_UI = 0.7f
    const val MAX_UI = 1.4f
    const val MIN_FONT = 0.7f
    const val MAX_FONT = 1.5f
}

/** [content] at the device's own size, whatever [UiScale] is set to; it is given how many of its dp one dp around it is. */
@Composable
fun DeviceSize(content: @Composable (Float) -> Unit) {
    val now = LocalDensity.current
    val own = UiScale.own ?: now
    CompositionLocalProvider(LocalDensity provides own) { content(now.density / own.density) }
}
