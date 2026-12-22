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

    /** Adding between two bars of a list: an arrow into the gap under the upper one (the lower one lighter). */
    val IntoGap: ImageVector by lazy {
        icon("IntoGap") {
            fun bar(y: Float, alpha: Float) = path(fill = SolidColor(Color.Black), fillAlpha = alpha) {
                moveTo(3f, y); lineTo(16f, y); quadTo(17f, y, 17f, y + 1f); lineTo(17f, y + 4f); quadTo(17f, y + 5f, 16f, y + 5f)
                lineTo(3f, y + 5f); quadTo(2f, y + 5f, 2f, y + 4f); lineTo(2f, y + 1f); quadTo(2f, y, 3f, y); close()
            }
            bar(2f, 1f); bar(17f, 0.45f)
            // the arrow, from the right
            path(fill = SolidColor(Color.Black)) {
                moveTo(7f, 12f); lineTo(12f, 8.2f); lineTo(12f, 11f); lineTo(22f, 11f); lineTo(22f, 13f); lineTo(12f, 13f); lineTo(12f, 15.8f); close()
            }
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

    /** A deformed circle (sticker shape) with a lighter outer border around it. */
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
