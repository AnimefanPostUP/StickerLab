package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.data.EffectSpecs
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws every effect, with each of its settings changed: which look at how the element moves, and which at what the camera sees ([EffectNeeds]). */
abstract class EffectNeedsProbe(private val part: Int) {
    private val s = 80
    private val room = 40
    private val e = s + 2 * room
    private val shape = Bitmap.createBitmap(e, e, Bitmap.Config.ARGB_8888).also { b ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(50f, 50f, 110f, 110f, intArrayOf(Color.RED, Color.CYAN, Color.YELLOW), null, Shader.TileMode.CLAMP)
        Canvas(b).drawOval(room + 12f, room + 16f, room + 66f, room + 62f, p)
    }
    private val fx = EffectRenderer(e, e)

    private fun draw(m: Effect, seen: RectF, moved: () -> Unit): IntArray {
        val o = room.toFloat()
        val ctx = EffectContext(
            e, e, 0.3f, s.toFloat(), BitmapLayer(shape.copy(Bitmap.Config.ARGB_8888, true)), PointF(o + 39f, o + 39f), 27f, RectF(o + 12f, o + 16f, o + 66f, o + 62f),
            drawBase = { _, c, p -> moved(); c.drawBitmap(shape, 0f, 0f, p) }, seed = 5,
            boneSystem = { _, _, _, _ -> moved(); null }, moveTo = { moved(); Matrix().apply { setTranslate(2f, 1f) } },
            frame = RectF(o, o, o + s, o + s), view = seen,
            boneSystemAt = { _, _, _, _, _ -> moved(); null },
        )
        val out = (fx.apply(listOf(m), ctx) as BitmapLayer).bitmap
        return IntArray(e * e).also { out.getPixels(it, 0, e, 0, 0, e, e) }
    }

    private fun tries(type: EffectType): List<Effect> {
        val m = Effect.create(type).copy(id = "m")
        return listOf(m) + m.spec.params.flatMap { p ->
            when (p.kind) {
                ParamKind.BOOL -> listOf(1f - p.default)
                ParamKind.CHOICE -> (p.min.toInt()..p.max.toInt()).map { it.toFloat() }.filter { it != p.default }
                ParamKind.FLOAT, ParamKind.INT -> listOf(p.min, p.max).filter { it != p.default }
                else -> emptyList()
            }.map { v -> m.copy(params = m.params + (p.key to v)) }
        }.filterNot { com.subspace.stickerlab.data.ExtraSpecs.used(it) }
    }

    @Test fun theListsAreWhole() {
        val o = room.toFloat()
        val frame = RectF(o, o, o + s, o + s); val all = RectF(o - 30f, o - 24f, o + s + 34f, o + s + 38f)
        val motion = ArrayList<String>(); val view = ArrayList<String>()
        val types = EffectType.entries.filter { it.name.hashCode().mod(3) == part && !it.isText && it !in setOf(EffectType.NODE_FX, EffectType.SHADER_FX, EffectType.GRAB_PASS, EffectType.MASK, EffectType.BEND) }
        for (t in types) {
            var moves = false; var sees = false
            for (m in tries(t)) {
                val a = draw(m, frame) { moves = true }
                if (!sees) sees = !a.contentEquals(draw(m, all) { })
            }
            if (moves) motion += t.name
            if (sees) view += t.name
        }
        File("build").mkdirs()
        File("build/effect-needs-$part.txt").writeText(motion.joinToString(" ") + "\n" + view.joinToString(" ") + "\n")
        println("${types.size} effects: ${motion.size} look at the motion, ${view.size} at the view")
        fun missing(found: List<String>, listed: Set<EffectType>) = found - listed.map { it.name }.toSet()
        assertEquals("look at the motion", emptyList<String>(), missing(motion, EffectNeeds.MOTION))
        assertEquals("look at the view", emptyList<String>(), missing(view, EffectNeeds.VIEW))
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class EffectNeedsTest : EffectNeedsProbe(0)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class EffectNeeds2Test : EffectNeedsProbe(1)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class EffectNeeds3Test : EffectNeedsProbe(2)
