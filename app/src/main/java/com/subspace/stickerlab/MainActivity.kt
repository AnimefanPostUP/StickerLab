package com.subspace.stickerlab

import android.content.Intent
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
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.ui.common.LocalDoubleTapReset
import com.subspace.stickerlab.ui.editor.EditorScreen
import com.subspace.stickerlab.ui.home.HomeScreen
import com.subspace.stickerlab.ui.theme.StickerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    /** A sticker shared into the app ("Share" in StickerCreator), waiting to be opened. */
    private val shared = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.subspace.stickerlab.anim.Fonts.init(this)
        if (savedInstanceState == null) takeShare(intent)
        setContent {
            StickerTheme {
                val prefs by AppPrefs.get(this).settings.collectAsState()
                CompositionLocalProvider(LocalDoubleTapReset provides prefs.doubleTapReset) {
                    AppNav(shared.value) { shared.value = null }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeShare(intent)
    }

    private fun takeShare(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND) {
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { shared.value = it }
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
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val out = AppPrefs.get(ctx).settings.value.defaultOutput
                    LabStore.create(ctx, uri, AnimDoc.NEW.copy(output = out), folder)
                }
            }
            importing = false
            r.onSuccess { id -> nav.navigate("editor/$id") { popUpTo("home") } }
                .onFailure { Toast.makeText(ctx, "Could not load the picture: ${it.message}", Toast.LENGTH_LONG).show() }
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
            EditorScreen(projectId = entry.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
        }
    }
}
