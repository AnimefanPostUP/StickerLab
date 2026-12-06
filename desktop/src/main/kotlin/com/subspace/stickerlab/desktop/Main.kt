package com.subspace.stickerlab.desktop

import android.app.Application
import android.content.DesktopHost
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackDispatcher
import androidx.activity.compose.DesktopDialogs
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.subspace.stickerlab.R
import com.subspace.stickerlab.anim.Fonts
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AppPrefs
import com.subspace.stickerlab.data.LabArchive
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.ui.common.LocalDoubleTapReset
import com.subspace.stickerlab.ui.common.LocalHoldHint
import com.subspace.stickerlab.ui.editor.EditorScreen
import com.subspace.stickerlab.ui.editor.EditorViewModel
import com.subspace.stickerlab.ui.home.HomeScreen
import com.subspace.stickerlab.ui.theme.StickerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.AWTEvent
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDropEvent
import java.awt.event.MouseEvent
import java.io.File
import javax.swing.UIManager

/** The desktop app's one context (Android's Application). */
object DesktopApp : Application()

/** Sticker Lab for Windows: the same screens as on Android, in a window. */
fun main(args: Array<String>) {
    // native look for the few Swing dialogs (folder chooser)
    runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }
    Fonts.init(DesktopApp)
    // files to open: passed on the command line ("Open with", a project file double-clicked)
    val opened = args.map { File(it) }.filter { it.isFile }.map { Uri.fromFile(it) }

    application {
        val prefs = remember { java.util.prefs.Preferences.userRoot().node("com/subspace/stickerlab/window") }
        val state = rememberWindowState(
            placement = if (prefs.getBoolean("maximized", false)) WindowPlacement.Maximized else WindowPlacement.Floating,
            position = prefs.getInt("x", Int.MIN_VALUE).let { x ->
                if (x == Int.MIN_VALUE) WindowPosition.PlatformDefault else WindowPosition(x.dp, prefs.getInt("y", 0).dp)
            },
            size = DpSize(prefs.getInt("w", 560).dp, prefs.getInt("h", 960).dp),
        )
        val icon = remember { appIcon() }
        val shared = remember { mutableStateListOf<Uri>().apply { addAll(opened) } }
        Window(
            onCloseRequest = {
                prefs.putBoolean("maximized", state.placement == WindowPlacement.Maximized)
                if (state.placement == WindowPlacement.Floating) {
                    prefs.putInt("x", state.position.x.value.toInt()); prefs.putInt("y", state.position.y.value.toInt())
                    prefs.putInt("w", state.size.width.value.toInt()); prefs.putInt("h", state.size.height.value.toInt())
                }
                exitApplication()
            },
            state = state,
            title = "Sticker Lab",
            icon = icon,
            onPreviewKeyEvent = { e ->
                // Android's back gesture
                if (e.type == KeyEventType.KeyDown && e.key == Key.Escape) BackDispatcher.back() else false
            },
        ) {
            DisposableEffect(window) {
                DesktopDialogs.window = window
                window.minimumSize = java.awt.Dimension(380, 560)
                // dropping pictures / project files on the window imports them (as sharing into the app)
                window.dropTarget = DropTarget(window, DnDConstants.ACTION_COPY, object : DropTargetAdapter() {
                    override fun drop(e: DropTargetDropEvent) {
                        e.acceptDrop(DnDConstants.ACTION_COPY)
                        @Suppress("UNCHECKED_CAST")
                        val files = runCatching { e.transferable.getTransferData(DataFlavor.javaFileListFlavor) as List<File> }.getOrNull().orEmpty()
                        shared += files.filter { it.isFile }.map { Uri.fromFile(it) }
                        e.dropComplete(files.isNotEmpty())
                    }
                }, true)
                // the mouse's back button goes back, too
                val mouseBack = java.awt.event.AWTEventListener { ev ->
                    if (ev is MouseEvent && ev.id == MouseEvent.MOUSE_RELEASED && ev.button == 4) {
                        javax.swing.SwingUtilities.invokeLater { BackDispatcher.back() }
                    }
                }
                Toolkit.getDefaultToolkit().addAWTEventListener(mouseBack, AWTEvent.MOUSE_EVENT_MASK)
                // minimized: let go of cached layers (as Android does for a hidden app)
                val minimized = object : java.awt.event.WindowAdapter() {
                    override fun windowIconified(e: java.awt.event.WindowEvent?) =
                        DesktopApp.trimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
                }
                window.addWindowListener(minimized)
                onDispose {
                    Toolkit.getDefaultToolkit().removeAWTEventListener(mouseBack)
                    window.removeWindowListener(minimized)
                }
            }
            CompositionLocalProvider(LocalContext provides DesktopApp) {
                StickerTheme {
                    val settings by AppPrefs.get(DesktopApp).settings.collectAsState()
                    CompositionLocalProvider(LocalDoubleTapReset provides settings.doubleTapReset, LocalHoldHint provides settings.holdHint) {
                        Box(Modifier.fillMaxSize()) {
                            AppNav(shared.firstOrNull()) { shared.removeAt(0) }
                            Toasts(Modifier.align(Alignment.BottomCenter))
                        }
                    }
                }
            }
        }
    }
}

/** Home ↔ editor (Android: the navigation graph in MainActivity). */
@Composable
private fun AppNav(shared: Uri?, onSharedTaken: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    val import: (Uri, String?) -> Unit = { uri, folder ->
        if (!importing) scope.launch {
            importing = true
            // pictures become new animations; anything else is taken for a project file
            val type = ctx.contentResolver.getType(uri).orEmpty()
            val archive = !type.startsWith("image/")
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    if (archive) LabArchive.import(ctx, uri, folder)
                    else LabStore.create(ctx, uri, AnimDoc.NEW.copy(output = AppPrefs.get(ctx).settings.value.defaultOutput), folder)
                }
            }
            importing = false
            r.onSuccess { id ->
                if (archive) Toast.makeText(ctx, "Project imported", Toast.LENGTH_SHORT).show()
                editing = id
            }.onFailure {
                val what = if (archive) "the project file" else "the picture"
                Toast.makeText(ctx, "Could not load $what: ${it.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
    LaunchedEffect(shared) {
        if (shared != null) { onSharedTaken(); import(shared, null) }
    }
    val id = editing
    if (id == null) {
        HomeScreen(onOpen = { editing = it }, onImport = import, importing = importing)
    } else key(id) {
        // one view model per opened project, cleared when it is closed (as a navigation entry)
        val store = remember { ViewModelStore() }
        DisposableEffect(Unit) { onDispose { store.clear() } }
        val vm = remember {
            ViewModelProvider.create(store, viewModelFactory { initializer { EditorViewModel(DesktopApp) } })[EditorViewModel::class]
        }
        // the lowest back handler: back to the projects
        androidx.activity.compose.BackHandler { editing = null }
        EditorScreen(projectId = id, onBack = { editing = null }, vm = vm)
    }
}

/** Android's toasts: short messages at the bottom of the window. */
@Composable
private fun Toasts(modifier: Modifier) {
    class Msg(val text: String, val long: Boolean, val id: Long = System.nanoTime())
    val shown = remember { mutableStateListOf<Msg>() }
    DisposableEffect(Unit) {
        DesktopHost.toast = { text, long -> javax.swing.SwingUtilities.invokeLater { shown += Msg(text, long) } }
        onDispose { DesktopHost.toast = { t, _ -> println(t) } }
    }
    val current = shown.firstOrNull()
    LaunchedEffect(current) {
        if (current != null) {
            delay(if (current.long) 3500 else 2000)
            shown.remove(current)
        }
    }
    AnimatedVisibility(current != null, modifier.padding(bottom = 72.dp), enter = fadeIn(), exit = fadeOut()) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 6.dp,
            modifier = Modifier.widthIn(max = 420.dp),
        ) {
            Text(current?.text.orEmpty(), fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        }
    }
}

/** The launcher icon (the Android vector drawable) on the theme's dark background. */
private fun appIcon(): BitmapPainter {
    val n = 256
    val b = android.graphics.Bitmap.createBitmap(n, n, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(b)
    val bg = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E1B2E.toInt() }
    c.drawRoundRect(0f, 0f, n.toFloat(), n.toFloat(), n * 0.22f, n * 0.22f, bg)
    DesktopApp.getDrawable(R.drawable.ic_launcher_foreground)?.apply {
        // the drawing sits in 20..92 × 19.5..91.5 of the 108 viewport
        val s = n / 72f
        setBounds((-20 * s).toInt(), (-19.5f * s).toInt(), ((108 - 20) * s).toInt(), ((108 - 19.5f) * s).toInt())
        draw(c)
    }
    return BitmapPainter(b.asImageBitmap())
}
