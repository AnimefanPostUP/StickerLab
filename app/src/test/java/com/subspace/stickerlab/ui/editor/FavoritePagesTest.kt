package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.Favorites
import com.subspace.stickerlab.data.FxPage
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Add-effect menu, "Favorites first": a favorite is listed on its own page and under All, not on the other pages. */
@RunWith(RobolectricTestRunner::class)
class FavoritePagesTest : RealEditor() {
    @Test fun onlyOnTheirPage() {
        fun first(p: FxPage) = menuCats(null).first { it.first.page == p }.second.first { it.type !in com.subspace.stickerlab.data.FxVariants.merged }
        val glitch = first(FxPage.FX_GLITCH)
        val a = org.robolectric.Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup().get()
        val pg = androidx.compose.runtime.mutableStateOf<FxPage?>(FxPage.FX_GLITCH)
        val all = androidx.compose.runtime.mutableStateOf(false)
        val nav = PickerNav()
        a.setContentView(androidx.compose.ui.platform.ComposeView(a).apply {
            setContent {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalFavorites provides FavoriteMarks(setOf(Favorites.fx(glitch.type)), true),
                ) { androidx.compose.foundation.layout.Column { AddEffectGrid(nav = nav, page = pg.value, allPages = all.value) {} } }
            }
        })
        root = a.window.decorView
        fun lifted(): Boolean { idle(10); return nav.groups.first().first == "Favorites" }
        assertEquals(true, lifted())
        pg.value = FxPage.FX_COLOR; assertEquals(false, lifted())
        all.value = true; assertEquals(true, lifted())
    }
}
