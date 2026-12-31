package com.subspace.stickerlab

import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.IntentCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AppPrefs
import com.subspace.stickerlab.data.LabArchive
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.data.ScreenLayout
import com.subspace.stickerlab.ui.common.LocalDoubleTapReset
import com.subspace.stickerlab.ui.common.LocalHoldHint
import com.subspace.stickerlab.ui.common.UiScale
import com.subspace.stickerlab.ui.editor.EditorScreen
import com.subspace.stickerlab.ui.home.HomeScreen
import com.subspace.stickerlab.ui.theme.StickerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    /** An image or project file shared into / opened with the app, waiting to be opened. */
    private val shared = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        UiScale.given(resources.configuration)
        scaleUi()
        com.subspace.stickerlab.anim.Fonts.init(this)
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0 && savedInstanceState == null)
            Thread({ com.subspace.stickerlab.anim.GpuGen.selfCheck() }, "gpu self check").start()
        if (savedInstanceState == null) takeShare(intent)
        setContent {
            StickerTheme {
                val prefs by AppPrefs.get(this).settings.collectAsState()
                // portrait / landscape as set; Auto: with the device, unless its rotation is locked
                LaunchedEffect(prefs.screenLayout) {
                    requestedOrientation = when (prefs.screenLayout) {
                        ScreenLayout.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                        ScreenLayout.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        ScreenLayout.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                }
                LaunchedEffect(prefs.uiScale, prefs.fontScale) { scaleUi() }
                androidx.compose.runtime.SideEffect { com.subspace.stickerlab.ui.common.SliderLook.compact = prefs.compactSliders; com.subspace.stickerlab.ui.common.SliderLook.bubbles = prefs.bubbleSliders }
                // here and not in the editor alone: exports from the home screen draw the same way
                androidx.compose.runtime.LaunchedEffect(prefs.fastGpu, prefs.fastApproximate) {
                    com.subspace.stickerlab.anim.GpuFast.set(prefs.fastGpu, prefs.fastApproximate)
                    com.subspace.stickerlab.anim.LayerCache.clear()
                }
                CompositionLocalProvider(LocalDoubleTapReset provides prefs.doubleTapReset, com.subspace.stickerlab.ui.common.LocalPackSliders provides prefs.packSliders, com.subspace.stickerlab.ui.editor.LocalCompactTiles provides prefs.compactTiles, com.subspace.stickerlab.ui.editor.LocalFavorites provides com.subspace.stickerlab.ui.editor.FavoriteMarks(prefs.favorites, prefs.favoritesFirst), com.subspace.stickerlab.ui.common.LocalBundleTabs provides prefs.bundleTabs, LocalHoldHint provides prefs.holdHint) {
                    AppNav(shared.value) { shared.value = null }
                }
            }
        }
    }

    private fun scaleUi() = AppPrefs.get(this).settings.value.let { UiScale.apply(this, it.uiScale, it.fontScale) }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // (turned or resized: the system set its own sizes again)
        UiScale.given(newConfig)
        scaleUi()
    }

    override fun onResume() {
        super.onResume()
        scaleUi()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeShare(intent)
    }

    private fun takeShare(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { shared.value = it }
            // a project file opened from a file manager / messenger
            Intent.ACTION_VIEW -> intent.data?.let { shared.value = it }
        }
    }
}

@Composable
private fun AppNav(shared: Uri?, onSharedTaken: () -> Unit) {
    val nav = rememberNavController()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    val import: (Uri, String?) -> Unit = { uri, folder ->
        if (!importing) scope.launch {
            importing = true
            // pictures become new animations; anything else is taken for a project file
            val type = ctx.contentResolver.getType(uri).orEmpty()
            val archive = !type.startsWith("image/") && (type.isNotEmpty() || uri.path.orEmpty().endsWith(".zip", ignoreCase = true))
            if (archive && withContext(Dispatchers.IO) { LabArchive.isBundle(ctx, uri) }) {
                // several projects in one file: all imported, the home screen shows them
                val b = withContext(Dispatchers.IO) { runCatching { LabArchive.importBundle(ctx, uri, folder) } }
                importing = false
                b.onSuccess { r ->
                    val msg = "${r.ids.size} projects imported" + if (r.failures.isNotEmpty()) ", ${r.failures.size} failed: ${r.failures.first()}" else ""
                    Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                    nav.navigate("home") { popUpTo("home") { inclusive = true } }
                }.onFailure { Toast.makeText(ctx, "Could not load the file: ${it.message}", Toast.LENGTH_LONG).show() }
                return@launch
            }
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    if (archive) LabArchive.import(ctx, uri, folder)
                    else LabStore.create(ctx, uri, AnimDoc.NEW.copy(output = AppPrefs.get(ctx).settings.value.defaultOutput), folder)
                }
            }
            importing = false
            r.onSuccess { id ->
                if (archive) Toast.makeText(ctx, "Project imported", Toast.LENGTH_SHORT).show()
                nav.navigate("editor/$id") { popUpTo("home") }
            }.onFailure {
                val what = if (archive) "the project file" else "the picture"
                Toast.makeText(ctx, "Could not load $what: ${it.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
    LaunchedEffect(shared) {
        if (shared != null) { onSharedTaken(); import(shared, null) }
    }
    NavHost(nav, startDestination = "home") {
        composable("home") {
            HomeScreen(onOpen = { id -> nav.navigate("editor/$id") }, onImport = import, importing = importing)
        }
        composable("editor/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
            EditorScreen(projectId = entry.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() }, onOpenOther = { id -> nav.navigate("editor/$id") { popUpTo("home") } })
        }
    }
}
