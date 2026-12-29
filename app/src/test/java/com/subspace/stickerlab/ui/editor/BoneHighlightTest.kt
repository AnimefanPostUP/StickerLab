package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Joint
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs

/** Bones opacity: what marks a picked bone fades only half as much as the bones do. */
@RunWith(RobolectricTestRunner::class)
class BoneHighlightTest : RealEditor() {
    @Test fun itFadesHalfAsMuch() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val id = vm.ui.value.doc.elements.first { it.isImage }.id
        val sys = BoneSystem(listOf(Joint("a", -0.15f, 0.15f), Joint("b", -0.15f, -0.15f), Joint("c", 0.15f, 0.15f), Joint("d", 0.15f, -0.15f)), listOf(Bone("1", "a", "b"), Bone("2", "c", "d")))
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(boneSystem = sys, mods = listOf(Effect.create(EffectType.BEND))) } }
        vm.openBoneEditor(id); idle(20)
        fun shot(opacity: Float, picked: String?): IntArray {
            vm.appPrefs.update { it.copy(boneOpacity = opacity) }
            vm.setBoneTool { it.copy(mode = BoneMode.WIRE, selectedBone = picked) }; idle(20)
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b))
            System.getenv("SHEET_DIR")?.let { dir -> java.io.File(dir, "mark-$opacity-$picked.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
            // (the preview only, without the rail)
            val w = root.width * 3 / 4
            return IntArray(w * root.height).also { b.getPixels(it, 0, w, 0, 0, w, root.height) }
        }
        /** How much picking the bone shows. */
        fun mark(opacity: Float): Long { val p = shot(opacity, "1"); val q = shot(opacity, null); return p.indices.sumOf { i -> (0..2).sumOf { k -> abs((p[i] ushr 8 * k and 255) - (q[i] ushr 8 * k and 255)) }.toLong() } }
        val full = mark(1f); val low = mark(0.1f)
        println("mark $full at full opacity, $low at the least")
        assertTrue("$low of $full", low > full * 0.4)
    }
}
