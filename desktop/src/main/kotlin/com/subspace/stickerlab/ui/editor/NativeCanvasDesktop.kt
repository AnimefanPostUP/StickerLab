package com.subspace.stickerlab.ui.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint

/*
 * On Android, DrawScope's nativeCanvas is an android.graphics.Canvas; on the desktop it is Skia's.
 * These draw android.graphics content onto it (same package as the screens that do so).
 */

private fun org.jetbrains.skia.Canvas.android() = Canvas(this, 0, 0)

internal fun org.jetbrains.skia.Canvas.drawText(text: String, x: Float, y: Float, paint: Paint) = android().drawText(text, x, y, paint)
internal fun org.jetbrains.skia.Canvas.drawBitmap(bitmap: Bitmap, left: Float, top: Float, paint: Paint?) = android().drawBitmap(bitmap, left, top, paint)
internal fun org.jetbrains.skia.Canvas.clipOutRect(left: Float, top: Float, right: Float, bottom: Float) = android().clipOutRect(left, top, right, bottom)
internal fun org.jetbrains.skia.Canvas.concat(matrix: android.graphics.Matrix) = android().concat(matrix)
