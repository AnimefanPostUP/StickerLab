package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.AreaCurve
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AreaLine
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.batchNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Bone Editor: the areas' curves, what is spread to connected bones, a chain picked by holding and dragging, the buttons at the sliders. */
@RunWith(RobolectricTestRunner::class)
class BoneToolsTest : RealEditor() {
    // a chain of four bones, and one on its own
    private val sys = BoneSystem(
        listOf(Joint("a", 0f, 0.3f), Joint("b", 0f, 0.15f), Joint("c", 0f, 0f), Joint("d", 0f, -0.15f), Joint("e", 0f, -0.3f), Joint("x", 0.3f, 0.2f), Joint("y", 0.3f, 0f)),
        listOf(Bone("1", "a", "b"), Bone("2", "b", "c"), Bone("3", "c", "d"), Bone("4", "d", "e"), Bone("9", "x", "y")),
    )

    @Test fun aCurveFitsWhatIsDrawn() {
        fun off(line: List<Pair<Float, Float>>, to: List<Pair<Float, Float>>) = line.maxOf { p -> (to + to.first()).zipWithNext().minOf { (a, b) ->
            (0..10).minOf { k -> hypot(a.first + (b.first - a.first) * k / 10f - p.first, a.second + (b.second - a.second) * k / 10f - p.second) }
        } }
        val round = (0 until 60).map { val a = it / 60f * 6.2832f; 0.2f * cos(a) + 0.002f * sin(a * 31) to 0.15f * sin(a) }
        val c = AreaCurve.fit(round)
        assertTrue("${c.size} points", c.size in 2..8); assertTrue(c.all { it.smooth })
        assertTrue("off by ${off(round, AreaCurve.line(c))}", off(round, AreaCurve.line(c)) < 0.01f)
        // corners stay corners, straight sides straight
        val box = AreaCurve.fit(listOf(0f to 0f, 0.3f to 0f, 0.3f to 0.2f, 0f to 0.2f))
        assertEquals(4, box.size); assertTrue(box.none { it.smooth })
        assertTrue(AreaCurve.line(box).all { (x, y) -> minOf(x, 0.3f - x, y, 0.2f - y) in -1e-4f..1e-4f })
        assertEquals(c, AreaCurve.unpack(AreaCurve.pack(c)))
        // the handles of a smooth point turn together, each as long as it was
        val p = c[0]; val q = p.withHandle(true, p.x + 0.1f, p.y + 0.1f)
        assertTrue(q.smooth); assertEquals(hypot(p.inX - p.x, p.inY - p.y), hypot(q.inX - q.x, q.inY - q.y), 1e-5f)
        // no line at all, and one that is only a spot
        assertTrue(AreaCurve.fit(emptyList()).isEmpty()); assertTrue(AreaCurve.fit(List(9) { 0.1f to 0.1f }).isEmpty())
        val old = AreaLine(listOf(0f, 0f, 1f, 1f)); assertEquals(old, old.along(old.curvePoints()))
    }

    @Test fun aChangeSpreadsInPart() {
        fun stiff(b: BoneSystem) = b.bones.map { it.stiffness }
        assertEquals(listOf(0.9f, 0.5f, 0.5f, 0.5f, 0.5f), stiff(tuned(sys, setOf("1"), "1", BrushChannel.STIFFNESS, 0.9f, false)))
        val got = stiff(tuned(sys, setOf("1"), "1", BrushChannel.STIFFNESS, 0.9f, true))
        listOf(0.9f, 0.7f, 0.6f, 0.5f, 0.5f).forEachIndexed { i, v -> assertEquals(v, got[i], 1e-5f) }
        // further: the last one reached still gets a quarter, the one after nothing
        val far = stiff(tuned(sys, setOf("1"), "1", BrushChannel.STIFFNESS, 0.9f, true, 3))
        listOf(0.9f, 0.5f + 0.4f * 0.63f, 0.5f + 0.4f * 0.397f, 0.6f, 0.5f).forEachIndexed { i, v -> assertEquals(v, far[i], 1e-3f) }
        assertEquals(listOf(0.7f, 0.5f), stiff(tuned(sys, setOf("1"), "1", BrushChannel.STIFFNESS, 0.9f, true, 1)).subList(1, 3))
        assertEquals("new bones have angle limits, those of old projects stay without", listOf(1f, 0f), listOf(newBones(), Effect.create(EffectType.BEND)).map { it.p("limits") })
        // bones without a limit of their own keep the effect's
        assertEquals(listOf(0.4f, null, null, null, null), tuned(sys.copy(bones = sys.bones.map { if (it.id == "1") it.copy(limit = 0.8f) else it }), setOf("1"), "1", BrushChannel.LIMIT, 0.4f, true).bones.map { it.limit })
        assertEquals(setOf("2", "3", "4"), sys.chainTo(setOf("1"), "4")); assertTrue(sys.chainTo(setOf("1"), "9").isEmpty())
    }

    @Test fun onTheScreen() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val id = vm.ui.value.doc.elements.first { it.isImage }.id
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(boneSystem = sys, mods = listOf(Effect.create(EffectType.BEND))) } }
        vm.openBoneEditor(id); idle(20)
        fun tool() = vm.ui.value.boneTool!!
        fun now() = vm.ui.value.doc.element(id)!!.boneSystem
        fun marks() = vm.overlay.value.boneSystem!!
        fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
            idle(20)
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "bt-$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        fun mid(bone: String) = marks().bones.first { it.id == bone }.let { (it.x1 + it.x2) / 2 to (it.y1 + it.y2) / 2 }
        shot("bones")
        // a new joint 0.04 beside another one; on it, it is only picked; dragged from beside it, it moves
        val j = marks().joints.first { it.id == "x" }
        fun tap(x: Float, y: Float) { vm.boneGesture(BoneEvent.DOWN, x, y); vm.boneGesture(BoneEvent.UP, x, y); idle(5) }
        tap(j.x + 0.02f, j.y); assertEquals(7, now().joints.size); assertEquals("x", tool().selectedJoint)
        tap(j.x + 0.04f, j.y); assertEquals(8, now().joints.size); assertEquals("x", now().bones.last().a); vm.undo(); idle(5)
        vm.setBoneTool { it.copy(selectedJoint = "a") }; vm.boneGesture(BoneEvent.DOWN, j.x + 0.04f, j.y); assertEquals("a", tool().selectedJoint)
        vm.boneGesture(BoneEvent.MOVE, j.x + 0.14f, j.y); vm.boneGesture(BoneEvent.UP, j.x + 0.14f, j.y); idle(5)
        assertEquals("x", tool().selectedJoint); assertEquals(7, now().joints.size); assertTrue(now().joint("x")!!.x > 0.31f); vm.undo(); idle(5)
        // Tune: held, then dragged along: the whole chain, not the bone beside it
        click("Wires"); idle(20); shot("tune-none")
        val a = mid("1"); val z = mid("4"); val lone = mid("9")
        vm.boneGesture(BoneEvent.DOWN, a.first, a.second); idle(20); assertEquals(setOf("1"), tool().bones)
        vm.boneGesture(BoneEvent.MOVE, z.first, z.second); assertEquals(setOf("1", "2", "3", "4"), tool().bones); assertEquals("4", tool().bone)
        vm.boneGesture(BoneEvent.MOVE, lone.first, lone.second); vm.boneGesture(BoneEvent.UP, lone.first, lone.second); idle(5)
        assertEquals(setOf("1", "2", "3", "4"), tool().bones)
        // dragged without holding: nothing is picked
        vm.setBoneTool { it.discardPicks() }
        vm.boneGesture(BoneEvent.DOWN, a.first, a.second); vm.boneGesture(BoneEvent.MOVE, z.first, z.second); assertFalse(tool().multi)
        vm.boneGesture(BoneEvent.CANCEL, z.first, z.second)
        // spread, there and back in one drag: worked out from where it started
        vm.setBoneTool { it.copy(selectedBone = "1") }; click("Spread"); assertTrue(tool().spread)
        val line = find("Distance 2").boundsInRoot; drag(line.center.x, line.center.y, 90f, 0f); assertEquals(10, tool().spreadReach); vm.setBoneTool { it.copy(spreadReach = 2) }; idle(5)
        vm.tuneBones(BrushChannel.SPRING, 1f); vm.tuneBones(BrushChannel.SPRING, 0f); vm.tuneBones(BrushChannel.SPRING, 0.9f); vm.tuneDone(); idle(5)
        listOf(0.9f, 0.7f, 0.6f, 0.5f, 0.5f).forEachIndexed { i, v -> assertEquals(v, now().bones[i].spring, 1e-5f) }
        shot("tune"); vm.undo(); idle(5); assertEquals(sys.bones, now().bones)
        // a slider's button: off, and on again as it was
        click("Spread"); vm.tuneBones(BrushChannel.SPRING, 0.8f); vm.tuneDone(); idle(5)
        click("Spring is on"); idle(5); assertEquals("off is what a new bone has", 0.5f, now().bones[0].spring, 0f)
        click("Spring is off"); idle(5); assertEquals(0.8f, now().bones[0].spring, 0f)
        // the brush: every value has its slider, painted or not by the button
        click("Brush"); idle(5); click("Stretch is off"); idle(5)
        assertEquals(listOf(BrushChannel.STIFFNESS, BrushChannel.STRETCH), tool().brushChannels(false)); shot("brush")
        click("Set"); idle(5); shot("brush-set")
        // an area: a curve at once; its point and a handle are dragged, one undo step each
        click("Area"); idle(5)
        val loop = (0..40).map { val t = it / 40f * 6.28f; 0.5f + 0.15f * cos(t) to 0.4f + 0.12f * sin(t) }
        vm.boneGesture(BoneEvent.DOWN, loop[0].first, loop[0].second); loop.drop(1).forEach { vm.boneGesture(BoneEvent.MOVE, it.first, it.second) }
        vm.boneGesture(BoneEvent.UP, loop[0].first, loop[0].second); idle(30)
        assertTrue(now().parts[0].lines[0].curve.isNotEmpty()); assertTrue(marks().curve.size >= 2); shot("area")
        val before = now()
        fun drag(from: Pair<Float, Float>, dx: Float, dy: Float) {
            vm.boneGesture(BoneEvent.DOWN, from.first, from.second); idle(3)
            vm.boneGesture(BoneEvent.MOVE, from.first + dx / 2, from.second + dy / 2); vm.boneGesture(BoneEvent.MOVE, from.first + dx, from.second + dy); vm.boneGesture(BoneEvent.UP, from.first + dx, from.second + dy); idle(20)
        }
        val m = marks().curve.last(); drag(m.at.x to m.at.y, 0.1f, -0.05f)
        assertEquals("no new area", 1, now().parts.size); assertEquals(m.index, tool().curvePoint.second)
        val m2 = marks().curve.first { it.selected }; assertEquals(m.at.x + 0.1f, m2.at.x, 0.01f); assertEquals(m.at.y - 0.05f, m2.at.y, 0.01f); shot("area-moved")
        drag(m2.at.outX to m2.at.outY, 0.06f, 0.08f)
        assertEquals(m2.at.outX + 0.06f, marks().curve.first { it.selected }.at.outX, 0.01f); shot("area-handle")
        vm.undo(); vm.undo(); idle(20); assertEquals(before, now())
        // more is added to it: its points are out of the way
        click("Add"); idle(20); assertTrue(marks().curve.isEmpty())
        repeat(6) { i -> vm.setBoneTool { it.copy(areaDraw = AreaDraw.NEW, selectedPart = null) }; val o = 0.09f * i; val l = loop.map { (x, y) -> 0.2f + (x - 0.5f) * 0.3f + o to 0.8f + (y - 0.4f) * 0.3f }
            vm.boneGesture(BoneEvent.DOWN, l[0].first, l[0].second); l.drop(1).forEach { vm.boneGesture(BoneEvent.MOVE, it.first, it.second) }; vm.boneGesture(BoneEvent.UP, l[0].first, l[0].second); idle(5) }
        assertEquals(7, now().parts.size); shot("areas")
        vm.setBoneTool { it.copy(mode = BoneMode.GRID) }; shot("grid")
        click("Animate"); idle(5); assertEquals(BoneMode.ANIMATE, tool().mode); assertNull(tool().selectedKey); shot("animate")
        vm.appPrefs.update { it.copy(boneEditorOpacity = 0.3f, boneOpacity = 1f) }; vm.setBoneTool { it.copy(mode = BoneMode.BONES) }; shot("faint")
        vm.appPrefs.update { it.copy(boneEditorOpacity = 1f) }
        // every connected group of bones has its own main joint
        for ((joint, label) in listOf("a" to "Main", "x" to "Main", "b" to "Set main")) {
            vm.setBoneTool { it.copy(selectedJoint = joint) }; idle(5); assertEquals(joint, label == "Main", nodes().any { text(it) == "Main" && !it.boundsInRoot.isEmpty }); find(label)
        }
        click("Set main"); idle(5); assertEquals("b", now().rootOf("a")); find("Main"); vm.undo(); idle(5)
        // a box of the rail: touched nothing changes, slid it goes on from where it was
        vm.setBoneTool { it.discardPicks().copy(mode = BoneMode.WIRE, selectedBone = "1") }; vm.tuneBones(BrushChannel.SPRING, 0.5f); vm.tuneDone(); idle(10)
        val box = find("Spring, slider").boundsInRoot; val was = now()
        drag(box.center.x, box.bottom - 4f, 0f, 0f); assertEquals(was, now())
        drag(box.center.x, box.bottom - 4f, 0f, -50f * root.resources.displayMetrics.density); idle(5); assertEquals(0.75f, now().bones[0].spring, 0.02f)
        // the split view: switched at the view, its line dragged
        click("Split view"); idle(10); assertTrue(prefs.settings.value.boneSplit); val line2 = find("Size of the split view").boundsInRoot; shot("split")
        drag(line2.center.x, line2.center.y, 0f, -0.15f * root.height); idle(10)
        assertTrue("${prefs.settings.value.boneSplitAt}", prefs.settings.value.boneSplitAt in 0.25f..0.4f); shot("split-moved")
        click("Hide the test animation"); idle(5); assertFalse(prefs.settings.value.boneSplit)
    }
}

/** Bones picked with a line around them, on along the connected ones, all but them; named at once; the wired list in the Bones tab. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-hdpi", application = android.app.Application::class)
class BonePickTest : RealEditor() {
    private val sys = BoneSystem(
        listOf(Joint("a", 0f, 0.4f), Joint("b", 0f, 0.2f), Joint("c", 0f, 0f), Joint("d", 0f, -0.2f), Joint("e", 0f, -0.4f), Joint("f", 0.2f, -0.05f), Joint("g", 0.4f, -0.1f), Joint("x", -0.3f, 0.2f), Joint("y", -0.3f, 0f)),
        listOf(Bone("1", "a", "b"), Bone("2", "b", "c"), Bone("3", "c", "d"), Bone("4", "d", "e"), Bone("5", "c", "f"), Bone("6", "f", "g"), Bone("9", "x", "y")),
        parts = List(5) { i -> com.subspace.stickerlab.data.StiffPart("p$i", listOf(AreaLine(listOf(-0.05f, 0.3f - 0.15f * i, 0.05f, 0.3f - 0.15f * i, 0.05f, 0.35f - 0.15f * i, -0.05f, 0.35f - 0.15f * i))), slot = i) },
    )

    @Test fun pickedAndNamed() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val id = vm.ui.value.doc.elements.first { it.isImage }.id
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(boneSystem = sys, mods = listOf(Effect.create(EffectType.BEND))) } }
        fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
            idle(20)
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "pick-$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        vm.openBoneEditor(id); idle(20); click("Wires"); idle(10)
        fun tool() = vm.ui.value.boneTool!!
        fun joint(j: String) = vm.overlay.value.boneSystem!!.joints.first { it.id == j }.let { it.x to it.y }
        fun around(vararg js: String) {
            val p = js.map(::joint); val x0 = p.minOf { it.first } - 0.03f; val x1 = p.maxOf { it.first } + 0.03f; val y0 = p.minOf { it.second } - 0.03f; val y1 = p.maxOf { it.second } + 0.03f
            vm.boneGesture(BoneEvent.DOWN, x0, y0); for ((x, y) in listOf(x1 to y0, x1 to y1, x0 to y1)) vm.boneGesture(BoneEvent.MOVE, x, y); vm.boneGesture(BoneEvent.UP, x0, y1); idle(5)
        }
        click("Pick with a lasso"); idle(5)
        around("b"); assertEquals(setOf("1", "2"), tool().bones)
        find("Joint"); vm.setBoneTool { it.copy(pickWhole = true) }; around("a", "b"); assertEquals(setOf("1"), tool().bones)
        click("Lasso: Add"); around("x", "y"); assertEquals(setOf("1", "9"), tool().bones); shot("lasso")
        click("Lasso: Remove"); around("x", "y"); assertEquals(setOf("1"), tool().bones)
        click("Pick with a lasso")
        click("Goes to the end"); click("Pick on toward the tip"); assertEquals(setOf("1", "2"), tool().bones)
        click("Stops where bones branch off"); click("Pick on toward the tip"); assertEquals(setOf("1", "2", "3", "4"), tool().bones)
        click("Invert"); assertEquals(setOf("5", "6", "9"), tool().bones)
        vm.setBoneTool { it.copy(multi = true, pickedBones = setOf("6")) }; idle(5); click("Pick on toward the body"); assertEquals(setOf("6", "5", "2", "1"), tool().bones)
        vm.setBoneNames(id, vm.ui.value.doc.element(id)!!.boneSystem.batchNames(setOf("5", "6"), "Arm", true)); idle(5)
        assertEquals(listOf("Bone A1", "Bone A2", "Bone A3", "Bone A4", "Arm 1", "Arm 2", "Bone C1"), vm.ui.value.doc.element(id)!!.boneSystem.let { b -> b.bones.map(b::nameOf) })
        vm.setBoneTool { it.discardPicks().copy(mode = BoneMode.PARTS) }; idle(10); find("Area 1"); shot("areas")
        vm.closeBoneEditor(); prefs.update { it.copy(panelHeightDp = 520) }; vm.select(id); idle(20); click("Bones"); idle(20)
        // (the list is the last part of the tab)
        listOf("bones/global", "bones/grid", "bones/fields").forEach { com.subspace.stickerlab.ui.common.Folds.set(it, false) }; com.subspace.stickerlab.ui.common.Folds.set("bones/list", true); idle(20)
        shot("list")
        click("Arm 2"); idle(10); assertEquals("6", vm.ui.value.selectedBone); shot("list-one")
    }
}

/** The Bone Editor on a phone, upright and lying: every slider's button is there. */
@RunWith(RobolectricTestRunner::class)
abstract class BoneEditorOnPhone(private val name: String) : RealEditor() {
    @Test fun allOfItFits() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val id = vm.ui.value.doc.elements.first { it.isImage }.id
        val sys = BoneSystem(listOf(Joint("a", 0f, 0.2f), Joint("b", 0f, 0f), Joint("c", 0f, -0.2f)), listOf(Bone("1", "a", "b"), Bone("2", "b", "c")),
            parts = List(12) { i -> com.subspace.stickerlab.data.StiffPart("p$i", listOf(AreaLine(listOf(-0.2f + 0.03f * i, -0.2f, -0.18f + 0.03f * i, -0.2f, -0.18f + 0.03f * i, 0f))), slot = i) })
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(boneSystem = sys, mods = listOf(Effect.create(EffectType.BEND))) } }
        vm.openBoneEditor(id); idle(20)
        for ((mode, slider) in listOf(BoneMode.WIRE to "Squish is off", BoneMode.BRUSH to "Squish is off", BoneMode.PARTS to "Limit is off", BoneMode.WEIGHT to "Alpha is on", BoneMode.GRID to "Bounce is on")) {
            // (lying, the last tools are further down the bar)
            if (nodes().any { text(it) == mode.label && !it.boundsInRoot.isEmpty }) click(mode.label) else vm.setBoneTool { it.copy(mode = mode) }
            idle(10); assertEquals(mode, vm.ui.value.boneTool!!.mode)
            if (mode == BoneMode.WIRE) { vm.setBoneTool { it.copy(selectedBone = "1") }; idle(10) }
            if (mode == BoneMode.PARTS) { vm.setBoneTool { it.copy(areaTab = 1) }; idle(10) }
            // (lying there is less height than boxes: a quick finger on them scrolls, and changes nothing)
            if (name == "lying") { val was = vm.ui.value.doc; drag(root.width - 50f, root.height - 120f, 0f, -380f); idle(10); assertEquals(was, vm.ui.value.doc) }
            find(slider).boundsInRoot.let { assertTrue("$slider $it", it.bottom <= root.height && it.right <= root.width) }
            System.getenv("SHEET_DIR")?.let { dir ->
                val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
                root.draw(android.graphics.Canvas(b)); java.io.File(dir, "bp-$name-${mode.name}.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}

@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-hdpi", application = android.app.Application::class)
class BoneEditorUprightTest : BoneEditorOnPhone("up")

@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w892dp-h411dp-land-night-hdpi", application = android.app.Application::class)
class BoneEditorLyingTest : BoneEditorOnPhone("lying")
