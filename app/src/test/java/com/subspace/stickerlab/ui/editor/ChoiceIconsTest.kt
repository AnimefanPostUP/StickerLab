package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Shapes, grids and lines are picked by icons; the pattern effects offer a few basic shapes. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-hdpi", application = android.app.Application::class)
class ChoiceIconsTest : RealEditor() {
    @Test fun everyShapeOfThePatternsHasAnIcon() {
        for ((t, keys) in listOf(EffectType.SHAPE_PATTERN to listOf("shape", "shape2", "grid"), EffectType.LINE_PATTERN to listOf("joint", "grid", "connect", "form", "lineStyle"))) for (k in keys) {
            val p = EffectSpecs.spec(t).param(k)!!; val icons = ChoiceIcons.of(p)!!
            assertEquals("$t $k", emptyList<String>(), p.options.filterIndexed { i, _ -> icons[i] == null })
        }
        assertEquals(6, EffectSpecs.spec(EffectType.SHAPE_PATTERN).param("shape")!!.offered)
        // words stay words
        assertNull(ChoiceIcons.of(EffectSpecs.spec(EffectType.SHAPE_PATTERN).param("move")!!))
        assertNull(ChoiceIcons.of(EffectSpecs.spec(EffectType.SHAPE_PATTERN).param("colors")!!))
    }

    @Test fun everyFormationHasAnIcon() {
        val all = EffectType.entries.flatMap { t -> EffectSpecs.spec(t).params.filter { it.label == "Formation" }.map { t to it } }
        assertEquals(3, all.size)
        for ((t, p) in all) assertEquals("$t", emptyList<String>(), ChoiceIcons.of(p)!!.let { icons -> p.options.filterIndexed { i, _ -> icons[i] == null } })
    }

    @Test fun aTapPicksIt() {
        val a = org.robolectric.Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup().get()
        val shape = EffectSpecs.spec(EffectType.SHAPE_PATTERN).param("shape")!!
        val at = androidx.compose.runtime.mutableFloatStateOf(1f)
        val others = listOf(EffectType.SHAPE_PATTERN to "shape2", EffectType.SHAPE_PATTERN to "grid", EffectType.LINE_PATTERN to "connect", EffectType.LINE_PATTERN to "form", EffectType.LINE_PATTERN to "lineStyle",
            EffectType.LINE_PATTERN to "joint", EffectType.COPY_FORMATION to "shape", EffectType.PLANE_SQUADRON to "form", EffectType.BACKGROUND to "dotShape", EffectType.CONFETTI to "shape", EffectType.SPARKLES to "shape", EffectType.BORDER_DOTS to "shape", EffectType.MEDAL to "emblem", EffectType.PINCH_PULSE to "shape")
            .map { (t, k) -> EffectSpecs.spec(t).param(k)!! }
        a.setContentView(androidx.compose.ui.platform.ComposeView(a).apply {
            setContent {
                androidx.compose.material3.MaterialTheme(androidx.compose.material3.darkColorScheme()) {
                    androidx.compose.material3.Surface { androidx.compose.foundation.layout.Column {
                        ParamControl(shape, at.floatValue, { at.floatValue = it }, {}, null)
                        for ((i, p) in others.withIndex()) ParamControl(p, if (i == 5) (ParamPick.BASE + 40).toFloat() else p.default, {}, {}, null)
                    } }
                }
            }
        })
        root = a.window.decorView; idle(10)
        click("Star"); assertEquals(2f, at.floatValue, 0f)
        // a paw is not offered, but there where it is set
        assertTrue(nodes().none { text(it) == "Paw" })
        at.floatValue = 17f; idle(10); find("Paw")
        click("Another element's shape"); assertEquals(ParamPick.ELEMENT_VALUE, at.floatValue, 0f)
        at.floatValue = 17f; idle(10)
        System.getenv("SHEET_DIR")?.let { dir -> val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(b)); java.io.File(dir, "choice-icons.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
    }
}
