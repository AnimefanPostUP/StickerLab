package com.subspace.stickerlab.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Custom icons (tinted like Material icons; lower alpha parts render lighter). */
object AppIcons {
    private fun icon(name: String, block: ImageVector.Builder.() -> Unit) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()

    /** A small frame that becomes a large one, an arrow from one to the other: opens the large version of a small menu. */
    val EnlargePanel: ImageVector by lazy {
        icon("EnlargePanel") {
            fun line(alpha: Float = 1f, d: PathBuilder.() -> Unit) = path(
                stroke = SolidColor(Color.Black), strokeAlpha = alpha, strokeLineWidth = 2f,
                strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round, strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round, pathBuilder = d,
            )
            // the large one, open where the small one stands
            line(0.6f) { moveTo(3f, 9.5f); lineTo(3f, 3f); lineTo(21f, 3f); lineTo(21f, 21f); lineTo(14.5f, 21f) }
            line { moveTo(3f, 13.5f); lineTo(10.5f, 13.5f); lineTo(10.5f, 21f); lineTo(3f, 21f); close() }
            line { moveTo(11.5f, 12.5f); lineTo(17f, 7f); moveTo(12.6f, 7f); lineTo(17f, 7f); lineTo(17f, 11.4f) }
        }
    }

    /** 2 × 2 checkerboard: transparency / preview background. */
    val Checker: ImageVector by lazy {
        icon("Checker") {
            fun sq(x: Float, y: Float, alpha: Float) = path(fill = SolidColor(Color.Black), fillAlpha = alpha) {
                moveTo(x, y); lineTo(x + 9f, y); lineTo(x + 9f, y + 9f); lineTo(x, y + 9f); close()
            }
            sq(3f, 3f, 1f); sq(12f, 12f, 1f)
            sq(12f, 3f, 0.3f); sq(3f, 12f, 0.3f)
        }
    }

    /** The layer hierarchy: rows of a thumbnail and a name, two of them indented under the first (no boxes joined by wires: that is the node system's icon). */
    val Hierarchy: ImageVector by lazy {
        icon("Hierarchy") {
            fun box(x0: Float, y0: Float, x1: Float, y1: Float, alpha: Float = 1f) = path(fill = SolidColor(Color.Black), fillAlpha = alpha) {
                // rounded by 1
                moveTo(x0 + 1f, y0); lineTo(x1 - 1f, y0); quadTo(x1, y0, x1, y0 + 1f); lineTo(x1, y1 - 1f); quadTo(x1, y1, x1 - 1f, y1)
                lineTo(x0 + 1f, y1); quadTo(x0, y1, x0, y1 - 1f); lineTo(x0, y0 + 1f); quadTo(x0, y0, x0 + 1f, y0); close()
            }
            box(2f, 3f, 7f, 8f); box(9f, 4.25f, 22f, 6.75f)
            // the indent's guide
            path(fill = SolidColor(Color.Black), fillAlpha = 0.4f) { moveTo(3.75f, 9.5f); lineTo(5.25f, 9.5f); lineTo(5.25f, 21f); lineTo(3.75f, 21f); close() }
            box(8f, 10f, 12f, 14f); box(14f, 10.9f, 22f, 13.1f, 0.65f)
            box(8f, 17f, 12f, 21f); box(14f, 17.9f, 22f, 20.1f, 0.65f)
        }
    }

    /** A curve over time: one wave. */
    val Wave: ImageVector by lazy {
        icon("Wave") {
            path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round) {
                moveTo(3f, 18f); curveTo(8f, 18f, 8f, 5f, 12f, 5f); curveTo(16f, 5f, 16f, 18f, 21f, 18f)
            }
        }
    }

    /** Snapping: a horseshoe magnet, its two tips lighter and apart. */
    val Magnet: ImageVector by lazy {
        icon("Magnet") {
            val ink = SolidColor(Color.Black)
            path(fill = ink) {
                moveTo(3f, 9.5f); lineTo(8.5f, 9.5f); lineTo(8.5f, 13f); arcTo(3.5f, 3.5f, 0f, false, false, 15.5f, 13f); lineTo(15.5f, 9.5f)
                lineTo(21f, 9.5f); lineTo(21f, 13f); arcTo(9f, 9f, 0f, false, true, 3f, 13f); close()
            }
            for (x in floatArrayOf(3f, 15.5f)) path(fill = ink, fillAlpha = 0.6f) { moveTo(x, 3f); lineTo(x + 5.5f, 3f); lineTo(x + 5.5f, 8f); lineTo(x, 8f); close() }
        }
    }

    /** Cutting and joining bones: scissors over a wavy line with a dot at each end. */
    val CutJoin: ImageVector by lazy {
        icon("CutJoin") {
            val ink = SolidColor(Color.Black); val round = androidx.compose.ui.graphics.StrokeCap.Round
            fun PathBuilder.dot(x: Float, y: Float, r: Float) { moveTo(x - r, y); arcTo(r, r, 0f, true, true, x + r, y); arcTo(r, r, 0f, true, true, x - r, y); close() }
            path(stroke = ink, strokeLineWidth = 1.7f) { dot(7.5f, 10f, 2.3f); dot(16.5f, 10f, 2.3f) }
            path(stroke = ink, strokeLineWidth = 1.9f, strokeLineCap = round) { moveTo(8.8f, 8f); lineTo(14.5f, 1.3f); moveTo(15.2f, 8f); lineTo(9.5f, 1.3f) }
            path(stroke = ink, strokeLineWidth = 1.9f, strokeLineCap = round) { moveTo(3f, 19f); curveTo(6f, 13.5f, 9f, 15f, 12f, 19f); curveTo(15f, 23f, 18f, 24f, 21f, 18.5f) }
            path(fill = ink) { dot(3f, 19f, 2.3f); dot(21f, 18.5f, 2.3f) }
        }
    }

    /** The bones on toward the body: a line of joints with an arrow up into it. */
    val AlongToBody: ImageVector by lazy { along("AlongToBody", toBody = true) }

    /** The bones on toward the tip: a line of joints with an arrow down, away from the body. */
    val AlongToTip: ImageVector by lazy { along("AlongToTip", toBody = false) }

    private fun along(name: String, toBody: Boolean) = icon(name) {
        val ink = SolidColor(Color.Black)
        fun PathBuilder.dot(y: Float, r: Float) { moveTo(12f - r, y); arcTo(r, r, 0f, true, true, 12f + r, y); arcTo(r, r, 0f, true, true, 12f - r, y); close() }
        // the body
        path(fill = ink, fillAlpha = if (toBody) 1f else 0.45f) { moveTo(5f, 1.5f); lineTo(19f, 1.5f); quadTo(19f, 6f, 12f, 6f); quadTo(5f, 6f, 5f, 1.5f); close() }
        // the picked joint it starts from, the way, its arrow
        path(fill = ink) { dot(if (toBody) 20f else 9.5f, 2.5f) }
        path(stroke = ink, strokeLineWidth = 2f, strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round, strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round) {
            if (toBody) { moveTo(12f, 18f); lineTo(12f, 9f); moveTo(7.5f, 13f); lineTo(12f, 8.5f); lineTo(16.5f, 13f) }
            else { moveTo(12f, 11f); lineTo(12f, 22f); moveTo(7.5f, 18f); lineTo(12f, 22.5f); lineTo(16.5f, 18f) }
        }
    }

    /** Adding under a card: the card on top, the new one with a plus under it. */
    val AddUnder: ImageVector by lazy {
        icon("AddUnder") {
            val ink = SolidColor(Color.Black)
            fun PathBuilder.box(x0: Float, y0: Float, x1: Float, y1: Float) { moveTo(x0, y0); lineTo(x1, y0); lineTo(x1, y1); lineTo(x0, y1); close() }
            path(fill = ink, fillAlpha = 0.55f) { box(2f, 1.5f, 22f, 6.5f) }
            path(stroke = ink, strokeLineWidth = 1.5f, strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round) { box(2.75f, 9.75f, 21.25f, 21.75f) }
            path(fill = ink) { box(11f, 12f, 13f, 19.5f) }
            path(fill = ink) { box(8.25f, 14.75f, 15.75f, 16.75f) }
        }
    }

    /** A box of settings that also shows in the menus. */
    val MenuBox: ImageVector by lazy {
        icon("MenuBox") {
            val ink = SolidColor(Color.Black)
            path(stroke = ink, strokeLineWidth = 1.9f, strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round) {
                moveTo(4f, 4f); lineTo(20f, 4f); lineTo(20f, 20f); lineTo(4f, 20f); close(); moveTo(4f, 9.5f); lineTo(20f, 9.5f)
            }
        }
    }

    /** A slider: its line and its handle. */
    val SliderLine: ImageVector by lazy {
        icon("SliderLine") {
            val ink = SolidColor(Color.Black)
            path(stroke = ink, strokeLineWidth = 1.9f) { moveTo(3f, 12f); lineTo(21f, 12f) }
            path(stroke = ink, strokeLineWidth = 3.6f) { moveTo(14f, 6.5f); lineTo(14f, 17.5f) }
        }
    }

    /** The lowest and the highest value over the loop: two curves. */
    val TwoCurves: ImageVector by lazy {
        icon("TwoCurves") {
            for (y in floatArrayOf(4f, 14f)) path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.9f) { moveTo(3f, y + 5f); curveTo(8f, y + 5f, 8f, y, 12f, y); curveTo(16f, y, 16f, y + 5f, 21f, y + 5f) }
        }
    }

    /** How values spread over a range: a hill on its side. */
    val Spread: ImageVector by lazy {
        icon("Spread") {
            path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.9f) { moveTo(5f, 3f); lineTo(5f, 21f); moveTo(5f, 5f); curveTo(8f, 7.5f, 19f, 9f, 19f, 12f); curveTo(19f, 15f, 8f, 16.5f, 5f, 19f) }
        }
    }

    /** Settings beside a picture: a frame with sliders down its right side, the rest of it lighter. */
    val SideSettings: ImageVector by lazy {
        icon("SideSettings") {
            val ink = SolidColor(Color.Black)
            fun PathBuilder.box(x0: Float, y0: Float, x1: Float, y1: Float) { moveTo(x0, y0); lineTo(x1, y0); lineTo(x1, y1); lineTo(x0, y1); close() }
            // the frame, the picture on the left
            path(stroke = ink, strokeLineWidth = 1.7f, strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round) { box(2f, 4f, 22f, 20f) }
            path(fill = ink, fillAlpha = 0.35f) { box(2.8f, 4.8f, 10.5f, 19.2f) }
            // three sliders, each with its knob
            for ((y, k) in listOf(8f to 18f, 12f to 14.5f, 16f to 17f)) path(fill = ink) {
                box(12.5f, y - 0.6f, 20f, y + 0.6f)
                box(k - 1.1f, y - 1.6f, k + 1.1f, y + 1.6f)
            }
        }
    }

    /** A deformed circle (image shape) with a lighter outer border around it. */
    val BorderBlob: ImageVector by lazy {
        // closed cubic blob: start point, then (c1, c2, end) triples
        val start = 12f to 6.5f
        val curves = listOf(
            floatArrayOf(15.5f, 6f, 18f, 8f, 17.5f, 11.5f),
            floatArrayOf(17f, 14.5f, 18f, 17f, 14.5f, 17.8f),
            floatArrayOf(11.5f, 18.5f, 9.5f, 17f, 7.5f, 16f),
            floatArrayOf(5.5f, 14.5f, 6f, 11.5f, 7f, 9.5f),
            floatArrayOf(8f, 7.5f, 9.5f, 6.8f, 12f, 6.5f),
        )
        fun PathBuilder.blob(scale: Float) {
            fun x(v: Float) = 12f + (v - 12f) * scale
            fun y(v: Float) = 12.2f + (v - 12.2f) * scale
            moveTo(x(start.first), y(start.second))
            for (c in curves) curveTo(x(c[0]), y(c[1]), x(c[2]), y(c[3]), x(c[4]), y(c[5]))
            close()
        }
        icon("BorderBlob") {
            path(fill = SolidColor(Color.Black), fillAlpha = 0.38f) { blob(1.62f) }
            path(fill = SolidColor(Color.Black)) { blob(1f) }
        }
    }
}
