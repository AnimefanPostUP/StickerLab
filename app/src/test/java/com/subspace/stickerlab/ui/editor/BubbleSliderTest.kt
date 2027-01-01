package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.ui.common.BubblePic
import com.subspace.stickerlab.ui.common.SliderLook
import com.subspace.stickerlab.ui.common.bubbleFine
import com.subspace.stickerlab.ui.common.bubblePicOf
import com.subspace.stickerlab.ui.common.drawBubble
import androidx.compose.ui.graphics.asImageBitmap
import com.subspace.stickerlab.ui.common.bubbleSplit
import com.subspace.stickerlab.ui.common.bubbleStep
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The settings of an effect as bubbles: how they are slid, tapped and grouped. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h2400dp-port-night-xhdpi")
class BubbleSliderTest : RealEditor() {
    @After fun back() { SliderLook.bubbles = false }

    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "$name.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun effect(type: EffectType) {
        SliderLook.bubbles = true
        open(Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = listOf(Effect.create(type))) } })
        prefs.update { it.copy(panelHeightDp = 1200) }; idle(20)
        settings()
        click("Look"); idle(10)
    }

    private fun strip(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(b))
        java.io.File(dir, "$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    /** Every picture at five values: draws without a hitch, and something else for a low and a high value. */
    private fun pictures() {
        val all = BubblePic.entries; val side = 100; val at = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        val out = android.graphics.Bitmap.createBitmap(side * all.size, side * at.size, android.graphics.Bitmap.Config.ARGB_8888); out.eraseColor(0xFF20222A.toInt())
        val canvas = androidx.compose.ui.graphics.Canvas(out.asImageBitmap())
        for ((x, pic) in all.withIndex()) for ((y, t) in at.withIndex()) {
            canvas.save(); canvas.translate(x * side.toFloat(), y * side.toFloat())
            androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(androidx.compose.ui.unit.Density(2f), androidx.compose.ui.unit.LayoutDirection.Ltr, canvas, androidx.compose.ui.geometry.Size(side.toFloat(), side.toFloat())) {
                with(com.subspace.stickerlab.ui.common.BubbleLook(t, if (pic == BubblePic.HUE || pic == BubblePic.ANGLE) t * 300f else t, 0f, false, if (pic == BubblePic.ANGLE) t * 300f else 40f, 0.3f, 0.8f)) { drawBubble(pic, this, androidx.compose.ui.graphics.Color.White, androidx.compose.ui.graphics.Color(0xFF7FA8FF), androidx.compose.ui.graphics.Color.Black) }
            }
            canvas.restore()
        }
        System.getenv("SHEET_DIR")?.let { dir -> java.io.File(dir, "pics.png").outputStream().use { out.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        for ((x, pic) in all.withIndex()) {
            fun part(y: Int) = IntArray(side * side).also { out.getPixels(it, 0, side, x * side, y * side, side, side) }
            assertTrue(pic.name, !part(0).contentEquals(part(4)))
        }
    }

    private fun state(t: String) = find(t).config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription]

    @Test fun aShadowInBubbles() {
        effect(EffectType.SHADOW)
        shot("look")
        val at = find("Darkness").boundsInRoot.center
        assertEquals("0.50", state("Darkness"))
        // the name: single steps
        click("Darkness", 1); idle(10)
        // (it is placed once what it stands over is drawn)
        root.draw(android.graphics.Canvas(sheet)); idle(10)
        inMenu { find("One step more"); strip("strip"); click("One step more") }
        assertEquals("0.51", state("Darkness"))
        inMenu { click("Reset Darkness") }; assertEquals("0.50", state("Darkness"))
        // copied there, pasted and linked on another one: by its name, or held
        inMenu { click("Copy this value"); idle(5); strip("clip") }
        // (its strip goes)
        inMenu { root.dispatchKeyEvent(android.view.KeyEvent(0, android.view.KeyEvent.KEYCODE_BACK)); root.dispatchKeyEvent(android.view.KeyEvent(1, android.view.KeyEvent.KEYCODE_BACK)) }; idle(10)
        click("Blur", 1); idle(10); root.draw(android.graphics.Canvas(sheet)); idle(10)
        inMenu { click("Paste 0.5"); idle(5) }; assertEquals("0.50", state("Blur"))
        inMenu { click("Link to the copied value"); idle(5); find("Unlink"); strip("clip2") }; assertEquals(1, links())
        inMenu { click("Unlink"); idle(5) }; assertEquals(0, links())
        // both its scales are slid: the rail over the whole range, the ruler finely
        inMenu { find("Blur, whole range").boundsInRoot.let { drag(it.center.x, it.center.y, it.width * 0.2f, 0f) } }; near(0.72f, state("Blur").toFloat(), 0.05f)
        val rough = state("Blur").toFloat()
        inMenu { find("Blur, fine").boundsInRoot.let { drag(it.center.x, it.center.y, -80f, 0f) } }; near(rough - 0.05f, state("Blur").toFloat(), 0.011f)
        inMenu { root.dispatchKeyEvent(android.view.KeyEvent(0, android.view.KeyEvent.KEYCODE_BACK)); root.dispatchKeyEvent(android.view.KeyEvent(1, android.view.KeyEvent.KEYCODE_BACK)) }; idle(10)
        // the box itself: held without sliding the large panel, one tap the small menu
        touch(0); idle(60); find("Link to the last copied"); touch(1); idle(5); closePanel(); assertEquals("0.50", state("Darkness"))
        touch(0); touch(1); idle(40); root.draw(android.graphics.Canvas(sheet)); idle(10); inMenu {
            // (in the top right corner, over the scales and right of its buttons)
            val b = find("Property panel").boundsInRoot; val scale = find("Darkness, fine").boundsInRoot
            assertTrue("$b $scale", b.bottom <= scale.top + 1f && b.right >= scale.right - 26f && b.left > find("Type a number").boundsInRoot.right)
            strip("corner"); click("Property panel")
        }; idle(20); find("Link to the last copied"); closePanel()
        // up: 200 dp are the whole range (here 2 px a dp)
        drag(at.x, at.y, 0f, -80f, 150)
        near(0.63f, state("Darkness").toFloat(), 0.04f)
        val was = state("Darkness")
        // the switch over the list leaves room for the list's ⋮
        find("Image: all effects").boundsInRoot.let { assertTrue("$it", it.width > 34f && it.right <= root.width) }
        // what stands over it meanwhile, higher where the finger goes up to it
        fun touch(a: Int, dx: Float, dy: Float, t: Long) { val e = android.view.MotionEvent.obtain(0L, t, a, at.x + dx, at.y + dy, 0); root.dispatchTouchEvent(e); e.recycle(); idle(6) }
        touch(0, 0f, 0f, 0); for (i in 1..8) touch(2, 0f, -i * 8f, 150 + i * 16L); inMenu { find("0.00"); find("1.00"); strip("fast") }; shot("held")
        assertTrue(state("Darkness").toFloat() > was.toFloat() + 0.05f)
        // on sideways, in the same touch: hundredths
        val up = state("Darkness").toFloat()
        for (i in 1..20) touch(2, i * 8f, -64f, 300L + i * 16L); inMenu { find("↔"); strip("fine") }
        touch(1, 160f, -64f, 700); near(up + 0.025f, state("Darkness").toFloat(), 0.016f)
        // down to the end: not past the limit
        drag(at.x, at.y, 0f, 500f, 150); assertEquals("0.00", state("Darkness"))
        // a quick swipe is not for the box, one that rested on it only shortly is undone
        fun swipe(rest: Long, dy: Float, steps: Int) { val t = android.os.SystemClock.uptimeMillis(); fun e(a: Int, k: Int) { val e = android.view.MotionEvent.obtain(t, t + if (k == 0) 0 else rest + k * 12L, a, at.x, at.y + dy * k / steps, 0); root.dispatchTouchEvent(e); e.recycle(); idle(1) }; e(0, 0); for (k in 1..steps) e(2, k); e(1, steps); idle() }
        val low = find("Darkness").boundsInRoot.top
        swipe(0, -60f, 5); assertEquals("0.00", state("Darkness")); swipe(150, -60f, 5); assertEquals("0.00", state("Darkness"))
        assertEquals(low, find("Darkness").boundsInRoot.top, 0.5f)
        // a double tap: as it was to start with
        repeat(2) { val t = android.os.SystemClock.uptimeMillis(); for (a in 0..1) { val e = android.view.MotionEvent.obtain(t, t + a * 20, a, at.x, at.y, 0); root.dispatchTouchEvent(e); e.recycle(); idle(1) } }
        idle(); assertEquals("0.50", state("Darkness"))
        // where the menu can scroll, a quick swipe over a box does that
        prefs.update { it.copy(panelHeightDp = 220) }; idle(20)
        val y = find("Darkness").boundsInRoot.center.y
        val t = android.os.SystemClock.uptimeMillis(); for (k in 0..6) { val e = android.view.MotionEvent.obtain(t, t + k * 12L, if (k == 0) 0 else if (k == 6) 1 else 2, at.x, y - 20f * k, 0); root.dispatchTouchEvent(e); e.recycle(); idle(1) }; idle(20)
        assertTrue("${find("Darkness").boundsInRoot.center.y} of $y", find("Darkness").boundsInRoot.center.y < y - 30f); assertEquals("0.50", state("Darkness"))
        prefs.update { it.copy(panelHeightDp = 1200) }; idle(20)
        tabs()
    }

    private fun links() = androidx.lifecycle.ViewModelProvider(activity())[EditorViewModel::class.java].ui.value.doc.links.size

    private fun touch(action: Int) = find("Darkness").boundsInRoot.center.let { at ->
        val t = android.os.SystemClock.uptimeMillis(); val e = android.view.MotionEvent.obtain(t, t, action, at.x, at.y, 0); root.dispatchTouchEvent(e); e.recycle(); idle(1)
    }

    private fun closePanel() { activity().onBackPressedDispatcher.onBackPressed(); idle(20) }

    private fun activity(): androidx.activity.ComponentActivity {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        return c
    }

    private fun tabs() {
        click("Shadow: drop"); find("Shadow: on the ground"); shot("ground"); click("Shadow: on the ground")
        click("Filled with: "); shot("fills"); click("Dots"); find("Filled with: Dots")
        click("Mix · Color"); shot("mix"); click("Gradient: "); shot("grads"); click("Gradient: Around"); find("Gradient: Around"); shot("mix2")
        click("Motion · Place"); shot("place")
        // Where and When: beside each other, a menu that stays open while trying
        assertEquals(find("Where: Everywhere").boundsInRoot.top, find("When: All the time").boundsInRoot.top, 1f)
        click("When: All the time"); idle(10); inMenu { click("Bursts"); idle(5); click("Bursts") }; idle(10)
        find("When: Bursts"); assertTrue(nodes().none { text(it) == "Next" })
        click("Where: Everywhere"); idle(10); root.draw(android.graphics.Canvas(sheet)); idle(10); inMenu { click("Edge"); strip("where"); click("Close") }; idle(10); find("Where: Near the edge"); shot("place2")
        assertTrue(AppSettings().bubbleSliders)
        click("Box sliders: on"); assertEquals(false, prefs.settings.value.bubbleSliders)
    }

    /** The clip that runs out at the end of the time offset's timeline stays large, the one that comes in grows slowly. */
    @Test fun aClipAtTheEndStaysLarge() {
        for (long in listOf(1f, 0.5f, 0.25f)) {
            fun shown(gone: Float) = (1f - long + long * gone).let { 1f - com.subspace.stickerlab.ui.common.clipLane(it, long)(it) } / long
            assertEquals(1f, shown(0f), 0.001f); assertEquals(0.8f, shown(0.45f), 0.001f); assertEquals(0.6f, shown(0.9f), 0.001f); assertTrue(shown(0.99f) < 0.1f)
            for (i in 1..19) assertTrue(shown(i / 20f) <= shown((i - 1) / 20f))
            for (i in 0..19) com.subspace.stickerlab.ui.common.clipLane(i / 20f, long).let { l ->
                assertEquals(0f, l(0f), 0.001f); assertEquals(1f, l(1f), 0.001f); for (q in 1..10) assertTrue(l(q / 10f) > l((q - 1) / 10f))
            }
        }
    }

    @Test fun rules() {
        assertEquals(BubblePic.OPACITY, bubblePicOf("Darkness")); assertEquals(BubblePic.ANGLE, bubblePicOf("Angle", "%.0f°"))
        assertEquals(BubblePic.TURNS, bubblePicOf("Light turns / loop")); assertEquals(BubblePic.PLAIN, bubblePicOf("Something else"))
        assertEquals("0.25", com.subspace.stickerlab.ui.common.inDisc("0.25 loop")); assertEquals("0.30\n(0.55)", com.subspace.stickerlab.ui.common.inDisc("0.30 (0.55)"))
        for ((name, pic) in listOf(
            "Round corners" to BubblePic.CORNERS, "Reach" to BubblePic.REACH, "Shadow reach" to BubblePic.RUNOUT, "Horizon" to BubblePic.HORIZON, "Wider at the bottom" to BubblePic.FOOT, "Stronger on one side" to BubblePic.ONE_SIDE, "Red, green, blue one after another" to BubblePic.RGB_TURNS, "Offset X" to BubblePic.MOVE_X, "Offset Y" to BubblePic.MOVE_Y, "Squash" to BubblePic.SQUISH, "Glow" to BubblePic.HALO, "Flash length" to BubblePic.SPAN, "Line width" to BubblePic.LINE, "Points" to BubblePic.POINTS,
            "Point depth" to BubblePic.DEPTH, "Shadow" to BubblePic.SHADOW, "Shadow size" to BubblePic.SIZE, "Saturation" to BubblePic.VIVID, "Wave height" to BubblePic.WAVE, "Jaggedness" to BubblePic.SHAKE, "Speed" to BubblePic.SPEED,
            "Height" to BubblePic.HEIGHT, "Width" to BubblePic.WIDTH, "Tilt" to BubblePic.TILT, "Twist" to BubblePic.TWIST, "Contrast" to BubblePic.CONTRAST, "Density" to BubblePic.DENSITY, "Grain size" to BubblePic.GRAIN,
            "Dark corners" to BubblePic.VIGNETTE, "Roundness" to BubblePic.CORNERS, "Trail length" to BubblePic.TRAIL, "Dash length" to BubblePic.DASHES, "Letter delay" to BubblePic.TIME, "Bounce" to BubblePic.BOUNCE,
            "Spacing" to BubblePic.SPACING, "Fade out" to BubblePic.FADE, "Hue range" to BubblePic.COLORS, "Stars" to BubblePic.SPARKLE, "Threshold" to BubblePic.LEVEL, "Gravity" to BubblePic.FALL,
            "Seed" to BubblePic.SEED, "Pulses / loop" to BubblePic.CYCLES, "Color steps" to BubblePic.STEPS, "In cells" to BubblePic.CELLS, "Depth per copy" to BubblePic.PER_DEPTH, "Size per copy" to BubblePic.PER_SIZE, "Blur per ghost" to BubblePic.PER_BLUR, "Fade per copy" to BubblePic.PER_FADE, "Offset per ghost" to BubblePic.PER_STEP, "Smaller on the way" to BubblePic.PER_SMALLER, "Rows" to BubblePic.COPIES, "Spreads out" to BubblePic.SPREAD, "Spread" to BubblePic.SPREAD, "Hue spread" to BubblePic.COLORS, "Scattered" to BubblePic.SPREAD, "Thinner toward the end" to BubblePic.PER_SMALLER, "Perspective" to BubblePic.PERSPECTIVE, "Frost" to BubblePic.FROST, "Overshoot" to BubblePic.DAMP, "Gray" to BubblePic.GRAYOUT, "Colors come apart" to BubblePic.CHROMA, "Water level" to BubblePic.DROPS, "Halo around the lights" to BubblePic.HALO, "Glow size" to BubblePic.HALO, "Brightness" to BubblePic.GLOW, "Line thickness" to BubblePic.LINE, "Cord length" to BubblePic.LINE_LONG, "Border width" to BubblePic.OUTLINE, "Shadow length" to BubblePic.RUNOUT, "Trail length" to BubblePic.TRAIL, "Light and shadow" to BubblePic.SHADE, "Shading" to BubblePic.SHADE, "Bend" to BubblePic.BEND, "Ghost count" to BubblePic.COPIES,
        )) assertEquals(name, pic, bubblePicOf(name))
        // most settings of the effects have a picture of their own
        val names = com.subspace.stickerlab.data.EffectType.entries.flatMap { com.subspace.stickerlab.data.Effect.create(it).spec.params }.filter { it.kind == com.subspace.stickerlab.data.ParamKind.FLOAT || it.kind == com.subspace.stickerlab.data.ParamKind.INT }
        val pics = names.groupBy { bubblePicOf(it.label, it.format ?: "", it.kind == com.subspace.stickerlab.data.ParamKind.INT) }
        System.getenv("SHEET_DIR")?.let { dir -> java.io.File(dir, "names.tsv").writeText(names.groupingBy { listOf(it.label, it.format ?: "", if (it.kind == com.subspace.stickerlab.data.ParamKind.INT) "n" else "").joinToString("\t") }.eachCount().entries.joinToString("\n") { "${it.value}\t${it.key}" }) }
        System.getenv("SHEET_DIR")?.let { dir -> java.io.File(dir, "pics.txt").writeText(pics.entries.sortedByDescending { it.value.size }.joinToString("\n") { (k, v) -> "$k ${v.size}: " + v.groupingBy { it.label }.eachCount().entries.sortedByDescending { it.value }.take(if (k == BubblePic.PLAIN) 200 else 45).joinToString("|") { "${it.key}*${it.value}" } }) }
        assertTrue("${pics[BubblePic.PLAIN]?.size} of ${names.size}", (pics[BubblePic.PLAIN]?.size ?: 0) < names.size / 40)
        // every one of them that a menu shows (the grid's own numbers, s0, mx1…, have none)
        assertEquals(emptyList<String>(), pics[BubblePic.PLAIN].orEmpty().map { it.label }.filter { !Regex("s\\d|[mrgb][xy]\\d").matches(it) }.distinct())
        for ((name, pic) in listOf("Birds" to BubblePic.COPIES, "Drops" to BubblePic.COPIES, "Cut into pieces" to BubblePic.CUT, "Branches" to BubblePic.BRANCH, "Twitches" to BubblePic.CYCLES, "Bands" to BubblePic.BANDS, "Spiral arms" to BubblePic.ARMS, "Rays" to BubblePic.RAYS, "Rings" to BubblePic.RINGS, "Band rolls / loop" to BubblePic.CYCLES, "Dashes (0 = solid)" to BubblePic.DASHES)) assertEquals(name, pic, bubblePicOf(name, "", true))
         pictures()
        assertEquals(BubblePic.PER_TURN, bubblePicOf("Turn per copy", "%.0f°"))
        // a window with two handles: they keep apart, together they keep their length; one may run on over the loop's end
        fun win(want: Pair<Float, Float>, got: Pair<Float, Float>) { assertEquals(want.first, got.first, 1e-4f); assertEquals(want.second, got.second, 1e-4f) }
        fun move(s: Float, e: Float, part: Int, by: Float, wraps: Boolean = false) = com.subspace.stickerlab.ui.common.moveWindow(s, e, part, by, 0.02f, wraps)
        win(0.48f to 0.5f, move(0.2f, 0.5f, 0, 0.9f)); win(0.2f to 1f, move(0.2f, 0.5f, 1, 0.9f)); win(0.7f to 1f, move(0.2f, 0.5f, 2, 0.9f)); win(0f to 0.3f, move(0.2f, 0.5f, 2, -0.9f))
        win(0.8f to 1.2f, move(0.8f, 1f, 1, 0.2f, true)); win(0.3f to 1.2f, move(0.8f, 1.2f, 0, -0.5f, true))
        fun part(at: Float, s: Float, e: Float) = com.subspace.stickerlab.ui.common.windowPart(at, s, e, 0.08f)
        assertEquals(listOf(0, 1, 2, 0, 1), listOf(part(0.22f, 0.2f, 0.7f), part(0.66f, 0.2f, 0.7f), part(0.45f, 0.2f, 0.7f), part(0.05f, 0.2f, 0.7f), part(0.95f, 0.2f, 0.7f)))
        assertEquals(listOf(0, 1), listOf(part(0.3f, 0f, 1f), part(0.7f, 0f, 1f)))
        // a clip on the timeline: over the end it comes in again at the start
        listOf(1.25f to 0.25f, -0.25f to 0.75f, 1f to 0f, 0.999f to 0f, 0.4f to 0.4f).forEach { (v, want) -> assertEquals(want, com.subspace.stickerlab.ui.common.wrapped(v), 1e-4f) }
        // groups: beside each other while they fit, one without a width takes a row
val all = com.subspace.stickerlab.ui.common.ALL
        // (each needs an area: the narrower the higher)
        fun rows(least: List<Int>, area: List<Int>) = com.subspace.stickerlab.ui.common.groupRows(least, least.map { 10 }, 330, 4, 8, { i, w -> maxOf(40, area[i] / w) }, { _, _ -> 0 }).map { r -> r.wide.indices.map { it + r.from } }
        assertEquals(listOf(listOf(0, 1), listOf(2), listOf(3)), rows(listOf(50, 150, all, 200), listOf(4000, 13000, 9000, 60000)))
        // boxes, tiles and low rows on the grid: nothing slid up and down where the tiles are, a timeline beside a single box
        fun grid(n: Int, sides: List<Int>, slim: Boolean, width: Float) = com.subspace.stickerlab.ui.common.gridPlan(List(n) { 1f }, sides, if (slim) listOf(com.subspace.stickerlab.ui.common.SlimData(130, 72)) else emptyList(), width)
        grid(1, emptyList(), true, 270f).let { assertTrue(it.beside >= 130f && it.boxes >= 42f) }; grid(8, emptyList(), true, 250f).let { assertEquals(0f, it.beside, 0f) }
        grid(5, listOf(54, 54), false, 250f).let { p -> assertEquals(2, p.rows.size); assertEquals(1, p.lanes.size); assertEquals(208f, p.boxes, 0.1f) }
        grid(2, List(4) { 54 }, false, 250f).let { p -> assertEquals(2, p.lanes.size); assertEquals((0..3).toList(), p.lanes.flatten().sorted()) }
        val kind = com.subspace.stickerlab.ui.common.BoxKind.Companion
        // waves that also run the other way are not how high they are
        assertEquals(listOf(BubblePic.CYCLES, BubblePic.WAVE), listOf(true, false).map { com.subspace.stickerlab.ui.common.boxPic("Waves", "", it, it) })
        assertEquals(listOf("TRANSFORM", "COLOR", "TIME", "AMOUNT"), listOf("Size", "Saturation", "Speed", "Copies").map { kind.of(bubblePicOf(it)).name })
        assertEquals(1f, bubbleStep("%.0f", 5f, true)); assertEquals(0.01f, bubbleStep("%.2f", 1f, false), 1e-6f); assertEquals(0.0005f, bubbleStep("%.2f", 0.1f, false), 1e-6f)
        assertEquals(false, bubbleFine(null, 9f, 3f)); assertEquals(false, bubbleFine(false, 9f, 12f)); assertEquals(true, bubbleFine(false, 5f, 20f)); assertEquals(false, bubbleFine(true, 20f, 5f))
        assertEquals(listOf(listOf(0, 1, 2), listOf(3, 4)), bubbleSplit(List(5) { 1f }, 4f)); assertEquals(1, bubbleSplit(List(4) { 1f }, 4f).size)
    }

    /** Directions stand where they point. */
    @Test fun directionRows() {
        fun rows(vararg o: String) = com.subspace.stickerlab.data.Directions.signs(com.subspace.stickerlab.data.ParamSpec("d", "Held at", 0f, 1f, 0f, com.subspace.stickerlab.data.ParamKind.CHOICE, o.toList())).let { s -> signRows(s).map { r -> r.map { o[it] } } }
        org.junit.Assert.assertEquals(listOf(listOf("Top"), listOf("Left", "Right"), listOf("Bottom"), listOf("Nowhere")), rows("Nowhere", "Left", "Right", "Top", "Bottom"))
        org.junit.Assert.assertEquals(listOf(listOf("Left", "Right"), listOf("Both")), rows("Both", "Right", "Left"))
    }
}
