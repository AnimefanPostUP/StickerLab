package com.subspace.stickerlab.ui.home

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A sticker StickerCreator saved to Pictures/StickerCreator. */
class CreatorSticker(val uri: Uri, val thumb: Bitmap?)

object CreatorStickers {
    /** Full access, or (Android 14+) access to the photos the user picked. */
    fun hasAccess(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED

    /** Newest first; [limit] entries with small thumbnails. */
    fun list(ctx: Context, limit: Int = 120): List<CreatorSticker> {
        val out = ArrayList<CreatorSticker>()
        val projection = arrayOf(MediaStore.Images.Media._ID)
        val sel = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
        val args = arrayOf("Pictures/StickerCreator%")
        runCatching {
            ctx.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, sel, args,
                "${MediaStore.Images.Media.DATE_ADDED} DESC",
            )?.use { c ->
                while (c.moveToNext() && out.size < limit) {
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
                    val thumb = runCatching { ctx.contentResolver.loadThumbnail(uri, Size(192, 192), null) }.getOrNull()
                    out += CreatorSticker(uri, thumb)
                }
            }
        }
        return out
    }
}

/**
 * The stickers StickerCreator saved, newest first, in rows over the whole width; tap one to animate it.
 * Asks for photo access first.
 */
@Composable
fun CreatorStickerGrid(onPick: (Uri) -> Unit) {
    val ctx = LocalContext.current
    var access by remember { mutableStateOf(CreatorStickers.hasAccess(ctx)) }
    var reload by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf<List<CreatorSticker>?>(null) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        access = CreatorStickers.hasAccess(ctx)
        reload++
    }
    // new stickers saved in StickerCreator meanwhile
    LifecycleResumeEffect(Unit) {
        access = CreatorStickers.hasAccess(ctx)
        reload++
        onPauseOrDispose { }
    }
    LaunchedEffect(access, reload) {
        if (access) items = withContext(Dispatchers.IO) { CreatorStickers.list(ctx) }
    }
    if (!access) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Lock, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
            Text(
                "Show the stickers from Pictures/StickerCreator here", fontSize = 12.sp, lineHeight = 14.sp,
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(onClick = {
                ask.launch(arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED))
            }) { Text("Allow", fontSize = 13.sp) }
        }
        return
    }
    val list = items
    when {
        list == null -> Box(Modifier.fillMaxWidth().height(84.dp))
        list.isEmpty() -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "No stickers in Pictures/StickerCreator yet. Save one in StickerCreator, or share it to Sticker Lab.",
                fontSize = 12.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { reload++ }) { Icon(Icons.Filled.Refresh, "Look again") }
        }
        else -> BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = (maxWidth / 92.dp).toInt().coerceAtLeast(3)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { list.chunked(columns).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { s ->
                Column(
                    Modifier.weight(1f).aspectRatio(1f).clip(TILE_SHAPE)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onPick(s.uri) }.padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    s.thumb?.let { Image(it.asImageBitmap(), "Sticker", Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                }
            }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            } } }
        }
    }
}
