package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
        for (k in listOf("move", "order", "grow", "spin", "style", "face", "colors", "back")) assertNotNull(k, ChoiceIcons.of(EffectSpecs.spec(EffectType.SHAPE_PATTERN).param(k)!!))
        // words stay words
        for ((t, k) in listOf(EffectType.CAPTION to "anim", EffectType.PHOTO_FILTER to "look", EffectType.SYMBOL_POP to "symbol")) assertNull("$t $k", ChoiceIcons.of(EffectSpecs.spec(t).param(k)!!))
    }

    /** How many choices of the effects have icons, and a sheet of all of them with their words. */
    @Test fun mostChoicesOfWordsHaveIcons() {
        val sets = LinkedHashMap<List<String>, MutableList<String>>(); var all = 0; var with = 0; val icons = HashMap<List<String>, List<ChoiceIcon?>>(); val left = ArrayList<String>()
        for (t in EffectType.entries) for (p in EffectSpecs.spec(t).params) if (p.kind == ParamKind.CHOICE && !p.menu && p.options.size > 1) {
            all++; val i = ChoiceIcons.of(p)
            if (i == null) { left += "$t ${p.key}: ${p.options}"; continue }
            with++; assertEquals("$t ${p.key}", p.options.size, i.size)
            if (ChoiceWords.of(p.key, p.options) != null && icons.put(p.options, i) == null) sets[p.options] = mutableListOf("$t ${p.key}")
        }
        println("$with of $all choices have icons")
        assertTrue("$with of $all", with > all * 0.6f)
        val dir = System.getenv("SHEET_DIR") ?: return
        java.io.File(dir, "choices-left.txt").writeText(left.joinToString("\n"))
        val a = org.robolectric.Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup().get()
        // (one of each word, with it underneath)
        val seen = LinkedHashMap<String, ChoiceIcon>(); for ((o, i) in icons) for (k in o.indices) i[k]?.let { seen.putIfAbsent(o[k].lowercase(), it) }
        val page = androidx.compose.runtime.mutableIntStateOf(0)
        a.setContentView(androidx.compose.ui.platform.ComposeView(a).apply { setContent {
            androidx.compose.material3.MaterialTheme(androidx.compose.material3.darkColorScheme()) { androidx.compose.material3.Surface { androidx.compose.foundation.layout.Column {
                for (row in seen.entries.drop(page.intValue * 112).take(112).chunked(8)) androidx.compose.foundation.layout.Row { for ((w, i) in row) androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.width(50.dp).padding(bottom = 6.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                    i.draw(androidx.compose.ui.graphics.Color.White); androidx.compose.material3.Text(w, fontSize = 7.sp, lineHeight = 8.sp, maxLines = 2, minLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                } }
            } } }
        } })
        root = a.window.decorView; idle(10)
        for (k in 0..(seen.size - 1) / 112) { page.intValue = k; idle(10); val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(b)); java.io.File(dir, "choice-words$k.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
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
