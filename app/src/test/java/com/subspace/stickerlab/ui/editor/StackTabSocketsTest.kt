package com.subspace.stickerlab.ui.editor

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import com.subspace.stickerlab.anim.EffectDrives
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.data.*
import com.subspace.stickerlab.ui.common.Folds
import com.subspace.stickerlab.ui.common.LocalBundleTabs
import com.subspace.stickerlab.ui.common.LocalPackSliders
import com.subspace.stickerlab.ui.theme.StickerTheme
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A stacked effect's settings on another category tab are hidden: no sockets for them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w420dp-h900dp-night-xhdpi")
class StackTabSocketsTest {
    private fun idle() = repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(100)) }

    @Test fun anotherTabsSocketsAreGone() {
        val act = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val fx = VisualMod.create(ModType.GLOW)
        val node = GNode("tabs", NodeLib.EFFECTS, mods = listOf(fx))
        val m = VisualMod.create(ModType.NODE_FX).copy(graph = NodeGraph(nodes = listOf(node), links = emptyList()))
        val doc = AnimDoc(version = 2, elements = listOf(Element(id = "a", kind = ElementKind.SHAPE, mods = listOf(m))))
        val tab = "nodetab/${fx.type}"
        act.setContent {
            StickerTheme {
                Folds.Init()
                Folds.set(NodeStack.foldKey(fx), true)
                CompositionLocalProvider(LocalPackSliders provides true, LocalBundleTabs provides true) {
                    val ed = NodeEd({ m }, "a", doc, { _, _ -> }, {}, { _, _, _ -> })
                    Surface(Modifier.fillMaxSize()) { Box {
                        EffectStackCard(NodeLayout.of(node, { n, k -> ed.prop(n, k) }) { false }, ed, { Offset.Zero }, { 1f }, false, false, null, {}, {}, {}, { _, _ -> }, {}, {}, {}, { emptyList() })
                    } }
                }
            }
        }
        fun shown() = (fx.spec.params.map { it.key } + fx.spec.colors.map { it.key }).map { EffectDrives.Drive(fx.id, it).sock }.filter { NodeStack.sockY(node, it, false) != null }.toSet()
        // (positions are reported as a frame is drawn)
        fun frame() {
            idle()
            val v = act.window.decorView
            v.draw(android.graphics.Canvas(android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888)))
            idle()
        }
        frame()
        val first = shown()
        assertTrue("$first", first.isNotEmpty())
        for (i in listOf(1, 2, 0)) {
            Folds.setIndex(tab, i); frame()
            val now = shown()
            if (i != 0) assertTrue("tab $i kept $now of $first", now.none { it in first })
            else assertTrue("back: $now", now == first)
        }
    }
}
