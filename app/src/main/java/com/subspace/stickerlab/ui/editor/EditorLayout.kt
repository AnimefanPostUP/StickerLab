package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.data.AppPrefs
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.ScreenLayout
import com.subspace.stickerlab.ui.common.gripDrag
import kotlin.math.roundToInt

/** The editor is in its landscape layout: the tabs and panels are on the right, as tall as the screen. */
val LocalLandscape = staticCompositionLocalOf { false }

/** Whether the landscape layout shows: as chosen in the settings, else when the window is wider than it is tall. */
@Composable
fun isLandscape(layout: ScreenLayout): Boolean = when (layout) {
    ScreenLayout.PORTRAIT -> false
    ScreenLayout.LANDSCAPE -> true
    ScreenLayout.AUTO -> LocalWindowInfo.current.containerSize.let { it.width > it.height }
}

/** The window's width (dp). */
@Composable
fun windowWidthDp(): Int = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp().value.toInt() }

/** The width of the panels on the right in the landscape layout. */
@Composable
fun sidePanelWidth(prefs: AppSettings): Dp = AppSettings.sidePanelWidth(prefs.sidePanelWidthDp, windowWidthDp()).dp

/** The window's height (dp). */
@Composable
fun windowHeightDp(): Int = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp().value.toInt() }

/** The settings panel's height as dragged in this layout; null = not dragged yet. */
@Composable
fun settingsHeight(prefs: AppSettings, landscape: Boolean): Dp? =
    AppSettings.settingsHeight(if (landscape) prefs.settingsSideHeightDp else prefs.settingsHeightDp, windowHeightDp())?.dp

/** Keeps the settings panel's dragged height, each layout its own. */
fun keepSettingsHeight(appPrefs: AppPrefs, landscape: Boolean, height: Dp) {
    val h = height.value.roundToInt()
    appPrefs.update { if (landscape) it.copy(settingsSideHeightDp = h) else it.copy(settingsHeightDp = h) }
}

/** Dragging left / right sets the width of the panels on the right (landscape layout). */
@Composable
internal fun Modifier.sidePanelResize(appPrefs: AppPrefs): Modifier {
    val window = windowWidthDp()
    val density = LocalDensity.current.density
    // where the finger has it (as the bottom panel's height: slow moves add up, past an end it stays with the finger)
    val w = remember { floatArrayOf(0f) }
    return gripDrag(Orientation.Horizontal, onStart = { w[0] = AppSettings.sidePanelWidth(appPrefs.settings.value.sidePanelWidthDp, window).toFloat() }) { dx ->
        w[0] -= dx / density
        val to = AppSettings.sidePanelWidth(w[0].roundToInt(), window)
        if (to != appPrefs.settings.value.sidePanelWidthDp) appPrefs.update { it.copy(sidePanelWidthDp = to) }
    }
}

/** The width of the tabs in the landscape layout: a column at the right edge of the screen. */
internal val TAB_RAIL = 48.dp

/**
 * The editor's parts, [content] = exactly five: the top bar (empty upright, where it spans the
 * screen above all this), the preview, the timeline, the tabs and the panel. Upright they are
 * stacked, the panel [panelHeight] high. In [landscape] the top bar, the preview and the timeline
 * are on the left; on the right, [panelWidth] wide and as tall as the screen, the panel and, at the
 * screen's edge, the tabs in a column. (One layout for both: turning the device keeps the state of all parts.)
 */
@Composable
internal fun EditorPanes(landscape: Boolean, panelHeight: Dp, panelWidth: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { parts, c ->
        val (topBar, preview, timeline, tabs, panel) = parts
        val w = c.maxWidth
        val h = c.maxHeight
        val right = if (landscape) panelWidth.roundToPx().coerceIn(0, w) else w
        val left = if (landscape) w - right else w
        val head = topBar.measure(Constraints(minWidth = left, maxWidth = left, maxHeight = h))
        val time = timeline.measure(Constraints(minWidth = left, maxWidth = left, maxHeight = h))
        val bar = tabs.measure(
            if (landscape) Constraints.fixed(TAB_RAIL.roundToPx().coerceAtMost(right), h) else Constraints(minWidth = right, maxWidth = right, maxHeight = h),
        )
        val panelH = if (landscape) h else panelHeight.roundToPx().coerceIn(0, (h - bar.height - time.height - head.height).coerceAtLeast(0))
        val body = panel.measure(Constraints.fixed(if (landscape) right - bar.width else right, panelH))
        val previewH = (h - head.height - time.height - if (landscape) 0 else bar.height + panelH).coerceAtLeast(0)
        val top = preview.measure(Constraints.fixed(left, previewH))
        layout(w, h) {
            head.place(0, 0)
            top.place(0, head.height)
            val under = head.height + previewH
            time.place(0, under)
            if (landscape) {
                body.place(left, 0)
                bar.place(left + body.width, 0)
            } else {
                bar.place(0, under + time.height)
                body.place(0, under + time.height + bar.height)
            }
        }
    }
}
