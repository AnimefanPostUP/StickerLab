package com.subspace.stickerlab.ui.editor

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A direction in one row of arrows; where and when picked from pictures. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h900dp-port-xhdpi", application = android.app.Application::class)
class DirectionRowTest {
    private var m by mutableStateOf(Effect.create(EffectType.DRIP))
    private lateinit var root: View

    private fun idle() = repeat(6) { shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(32)) }
    private fun show(rows: @androidx.compose.runtime.Composable () -> Unit) {
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent { MaterialTheme(darkColorScheme()) { Column(Modifier.width(340.dp).background(MaterialTheme.colorScheme.surface).padding(8.dp)) { rows() } } }
        root = a.window.decorView; idle()
    }
    private fun nodes(): List<SemanticsNode> {
        val out = ArrayList<SemanticsNode>()
        fun go(v: View) { if (v is RootForTest) out += v.semanticsOwner.getAllSemanticsNodes(mergingEnabled = false); if (v is ViewGroup) for (i in 0 until v.childCount) go(v.getChildAt(i)) }
        go(root); return out
    }
    private fun names(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
    private fun click(name: String) {
        var n: SemanticsNode? = nodes().filter { name in names(it) }.also { assertTrue("no $name in ${nodes().flatMap(::names)}", it.isNotEmpty()) }.let { l -> l.firstOrNull { SemanticsProperties.Selected in it.config } ?: l.first() }
        while (n != null && SemanticsActions.OnClick !in n.config) n = n.parent
        n!!.config[SemanticsActions.OnClick].action!!(); idle()
    }
    private fun keep(name: String) {
        val d = System.getenv("SHEET_DIR") ?: return
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(b))
        java.io.File(d, name).outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun arrowsInOneRow() {
        fun spec(t: EffectType, k: String) = EffectSpecs.spec(t).param(k)!!
        show {
            for (k in listOf("dir", FreeDirection.ANGLE)) { val p = m.spec.param(k)!!; if (p.visible?.invoke { q -> m.p(q) } != false) ParamControl(p, m.p(k), { v -> m = m.copy(params = m.params + (k to v)) }, {}, null) }
            for ((t, k) in listOf(EffectType.HEAT_HAZE to "axis", EffectType.TEXT_JUMP to "order", EffectType.PEEL_CORNER to "corner", EffectType.BORDER_LINE to "where", EffectType.FINGER_ON_LENS to "corner", EffectType.PASSPORT_PHOTO to "place"))
                ParamControl(spec(t, k), if (k == "axis") 1f else 0f, {}, {}, null)
        }
        val all = listOf("Down", "Up", "Left", "Right", "Free").map { t -> nodes().first { names(it) == listOf(t) && SemanticsProperties.Selected in it.config }.boundsInRoot }
        assertTrue(all.all { kotlin.math.abs(it.center.y - all[0].center.y) < 1f }); assertTrue(all.zipWithNext().all { (a, b) -> a.right <= b.left })
        assertTrue(nodes().none { "Angle" in names(it) })
        click("Free"); keep("direction-row.png")
        assertEquals(4f, m.p("dir")); assertTrue(nodes().any { "Angle" in names(it) })
    }

    @Test fun whereAndWhen() {
        m = Effect.create(EffectType.OUTLINE)
        show { sharedRows(m, false, { m = it }, {}, { null }, {}).forEach { it.body() } }
        keep("where-when-0.png")
        click("From one side"); click("Bottom right"); click("Everywhere else"); click("Bursts"); keep("where-when.png")
        assertEquals(SharedFx.SIDE, m.i(SharedFx.WHERE)); assertEquals(135f, m.p("@turn")); assertEquals(1f, m.p("@flip")); assertEquals(2, m.i(SharedFx.BEAT))
        // another random is a button beside the name
        click("Random moments"); val was = m.p("@pick"); click("Other moments"); assertEquals(was + 1f, m.p("@pick")); keep("where-when-2.png")
    }
}
