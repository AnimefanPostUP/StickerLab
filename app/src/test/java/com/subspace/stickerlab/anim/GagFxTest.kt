package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** Effects made of many kinds (gags, memes, the fourth text set): every kind draws, moves and closes its loop. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class GagFxTest {
    private val n = 150
    /** These change in steps, like the pages of a flip chart: their last step to the first is one of them. */
    private val STEPPED = setOf("Mocking wobble", "Two states", "Plan boards")

    private fun doc(m: Effect?): AnimDoc {
        val text = m != null && EffectSpecs.spec(m.type).group == EffectGroup.TEXT
        return AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 1000), elements = listOf(
            if (text) Element(id = "a", kind = ElementKind.TEXT, text = TextSettings(text = "Hey you 42", colorArgb = Color.rgb(60, 130, 240)), transform = Transform(x = 0.5f, y = 0.5f, size = 0.8f), mods = listOf(m!!))
            else Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.55f, size = 0.5f), mods = listOfNotNull(m)),
        ))
    }
    private fun shot(m: Effect?, i: Int): Bitmap = FrameRenderer(n, allowGpu = false).render(ImageSource { null }, doc(m), i, 1000)
    private fun differing(a: Bitmap, b: Bitmap): Int {
        val p = IntArray(n * n); val q = IntArray(n * n); a.getPixels(p, 0, n, 0, 0, n, n); b.getPixels(q, 0, n, 0, 0, n, n)
        return p.indices.count { k -> var d = 0; for (s in intArrayOf(0, 8, 16, 24)) d = maxOf(d, abs((p[k] ushr s and 255) - (q[k] ushr s and 255))); d > 60 }
    }

    private fun check(vararg types: EffectType) {
        val at = intArrayOf(60, 200, 340, 480, 600, 720, 850, 950); val wrong = ArrayList<String>()
        for (type in types) {
            val all = listOf(FxVariant("Default", type)) + FxVariants.familyOf(type)!!.variants.filter { it.type == type }
            val kinds = EffectSpecs.spec(type).param("kind")!!.options.size
            if ((0 until kinds).any { k -> all.none { (it.params["kind"] ?: 0f).toInt() == k } }) wrong += "$type: a kind without a variant"
            val sheet = Bitmap.createBitmap(n * at.size, n * all.size, Bitmap.Config.ARGB_8888); val sc = Canvas(sheet); sc.drawColor(0xFFC8C8D2.toInt()); val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f }
            for ((row, v) in all.withIndex()) {
                val m = FxVariants.apply(Effect.create(type), v); val name = "$type/${v.name}"
                val plain = shot(if (EffectSpecs.spec(type).group == EffectGroup.TEXT) m.copy(on = false) else null, 0)
                val shots = at.map { shot(m, it) }
                for ((c, b) in shots.withIndex()) sc.drawBitmap(b, (c * n).toFloat(), (row * n).toFloat(), null)
                sc.drawText(v.name, 3f, row * n + 13f, label)
                if (shots.none { differing(it, plain) > 25 }) wrong += "$name: shows nothing"
                if (shots.all { differing(it, shots[0]) < 8 }) wrong += "$name: does not move"
                val seam = if (v.name in STEPPED) 0 else differing(shot(m, 0), shot(m, 999)); if (seam > n * n / 40) wrong += "$name: jumps at the loop's end ($seam)"
            }
            File("build/render-check").mkdirs(); File("build/render-check/kinds-$type.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun moves() = check(EffectType.BODY_GAG, EffectType.SPLIT_GAG)
    @Test fun drawn() = check(EffectType.HAND_GAG, EffectType.BREATH_STREAM, EffectType.STATUS_AURA, EffectType.FLYING_PROP, EffectType.GAG_RAIN)
    @Test fun screens() = check(EffectType.UI_POPUP, EffectType.CRASH_SCREEN, EffectType.STONKS)
    @Test fun formats() = check(EffectType.MEME_FORMAT)
    @Test fun textMoves() = check(EffectType.TEXT_MOVES, EffectType.TEXT_ENTER)
    @Test fun textLooks() = check(EffectType.TEXT_REVEAL, EffectType.TEXT_FILL, EffectType.TEXT_EXTRAS)
}
