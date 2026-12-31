package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/** Where a menu's header is (window pixels); null = not laid out yet. */
class MenuHeadPlace { var at: Rect? = null }

/** The header of the menu around: what [OverMenuHead] covers. */
val LocalMenuHead = staticCompositionLocalOf<MenuHeadPlace?> { null }

/** [content] is a menu's header: what opens from it with [OverMenuHead] lies over it. */
@Composable
fun MenuHead(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val place = remember { MenuHeadPlace() }
    Box(modifier.onGloballyPositioned { place.at = it.boundsInWindow() }) { CompositionLocalProvider(LocalMenuHead provides place, content = content) }
}

/** [content] in place of the header around ([MenuHead]) until a tap elsewhere; without one: as wide as the screen, over what opened it. */
@Composable
fun OverMenuHead(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val place = LocalMenuHead.current
    val at = remember { place?.at }
    val put = remember(at) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) = IntOffset(
                (at?.left?.toInt() ?: (anchorBounds.right - popupContentSize.width)).coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
                (at?.top?.toInt() ?: (anchorBounds.center.y - popupContentSize.height / 2)).coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)),
            )
        }
    }
    val density = LocalDensity.current
    val width = at?.let { with(density) { it.width.toDp() } } ?: (LocalConfiguration.current.screenWidthDp.dp - 12.dp).coerceAtMost(420.dp)
    Popup(put, onDismiss, PopupProperties(focusable = true)) {
        Surface(Modifier.width(width).heightIn(min = at?.let { with(density) { it.height.toDp() } } ?: 0.dp), RoundedCornerShape(8.dp), MaterialTheme.colorScheme.surfaceContainerHighest, shadowElevation = 6.dp) {
            Box(contentAlignment = Alignment.Center) { content() }
        }
    }
}
