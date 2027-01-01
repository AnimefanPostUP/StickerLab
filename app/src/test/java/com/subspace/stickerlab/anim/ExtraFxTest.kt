package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.data.*
import com.subspace.stickerlab.data.EffectType.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLog
import java.io.File
import kotlin.math.abs

/** The later settings ([ExtraSpecs]) and those every effect has ([SharedFx]): off they change nothing, on each of them does something. */
abstract class ExtraFxChecks {
    private val n = 128
    private val frames = 240

    private fun doc(m: Effect?) = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = frames), elements = listOf(
        Element(
            id = "a", kind = ElementKind.TEXT, text = TextSettings(text = "Ag", colorArgb = Color.rgb(60, 130, 240), outlineArgb = Color.rgb(250, 200, 60)), transform = Transform(x = 0.5f, y = 0.55f, size = 0.55f),
            motion = MotionSettings(orbit = Fx(on = true, amount = 0.2f, speed = 1, extra = 1f)), mods = listOfNotNull(m),
        ),
    ))
    private fun shot(m: Effect?, i: Int): Bitmap = FrameRenderer(n, allowGpu = false).render(ImageSource { null }, doc(m), i, frames)
    private fun differing(a: Bitmap, b: Bitmap, tol: Int = 24): Int {
        val p = IntArray(n * n); val q = IntArray(n * n); a.getPixels(p, 0, n, 0, 0, n, n); b.getPixels(q, 0, n, 0, 0, n, n)
        return p.indices.count { k -> var d = 0; for (s in intArrayOf(0, 8, 16, 24)) d = maxOf(d, abs((p[k] ushr s and 255) - (q[k] ushr s and 255))); d > tol }
    }

    private val at = intArrayOf(12, 57, 100, 141, 186, 225)

    /** Every row of [rows] differs from [base], none fails, all close their loop; a sheet of them. */
    protected fun check(name: String, base: Effect, rows: List<Pair<String, Effect>>, wrong: MutableList<String>) {
        val sheet = Bitmap.createBitmap(n * at.size, n * (rows.size + 1), Bitmap.Config.ARGB_8888); val sc = Canvas(sheet); sc.drawColor(0xFF9090A0.toInt()); val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; setShadowLayer(2f, 0f, 0f, Color.WHITE) }
        val plain = at.map { shot(base, it) }
        for ((r, row) in (listOf("as it is" to base) + rows).withIndex()) {
            ShadowLog.clear()
            val shots = if (r == 0) plain else at.map { shot(row.second, it) }
            ShadowLog.getLogsForTag("StickerLab").firstOrNull { "failed" in it.msg }?.let { wrong += "$name/${row.first}: ${it.msg} ${it.throwable} ${it.throwable?.stackTrace?.firstOrNull { s -> "stickerlab" in s.className }}" }
            shots.forEachIndexed { c, b -> sc.drawBitmap(b, (c * n).toFloat(), (r * n).toFloat(), null) }
            sc.drawText(row.first, 3f, r * n + 11f, label)
            if (r == 0) continue
            if (shots.indices.all { differing(shots[it], plain[it]) < 6 }) wrong += "$name/${row.first}: changes nothing"
            // (these step on by design, also from the last frame to the first)
            if (base.type == GLITCH || base.type == LIGHTNING || base.type == SPEED_LINES || row.first.substringBefore(' ') in STEPS || row.first == "when 5") continue
            val seam = differing(shot(row.second, 0), shot(row.second, frames - 1), 60); val usual = at.maxOf { differing(shot(row.second, it), shot(row.second, it + 1), 60) }
            if (seam > maxOf(n * n / 30, usual * 2)) wrong += "$name/${row.first}: jumps at the loop's end ($seam, usually $usual)"
        }
        File("build/render-check").mkdirs(); File("build/render-check/extra-$name.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Hits, strokes drawn anew, words coming one by one. */
    private val STEPS = setOf("hits", "decay", "boil", "boils", "anim")

    /** [m] with [p] at [v], and what makes the setting show. */
    private fun setting(m: Effect, p: ParamSpec, v: Float): Effect {
        fun Effect.shows() = p.visible?.invoke { k -> p(k) } != false
        val made = m.copy(params = m.params + (p.key to v))
        if (made.shows()) return made
        for (q in m.spec.params) for (x in listOf(1f, 2f, 3f, 4f, 5f, 6f, 7f, q.max)) if (q.key != p.key && x <= q.max) made.copy(params = made.params + (q.key to x)).let { if (it.shows()) return it }
        error("${m.type}: ${p.key} never shows")
    }

    protected fun settings(vararg types: EffectType) {
        val wrong = ArrayList<String>()
        for (type in types) {
            var base = Effect.create(type)
            if (type == CAPTION) base = base.copy(text = "One two three four\nfive")
            if (type == WIPE || type == SHATTER || type == DISSOLVE) base = base.copy(params = base.params + ("hold" to 0.2f))
            assertTrue("$type is changed by its defaults", !ExtraSpecs.used(base) && !SharedFx.used(base))
            val rows = ArrayList<Pair<String, Effect>>()
            for (p in base.spec.params) {
                // (how a light burns: GroupFxTest)
                if (p.key == GroupFx.BURN) continue
                val probe = base.copy(params = mapOf(p.key to if (p.default == p.max) p.min else p.max))
                val news = if (ExtraSpecs.set(probe)) when (p.kind) {
                    ParamKind.CHOICE -> if (p.pick != null) listOf(ParamPick.BASE + 5f) else if (p.options.size > 12) listOf(5f) else (1..p.max.toInt()).map { it.toFloat() }
                    ParamKind.BOOL -> listOf(1f)
                    ParamKind.INT -> listOf(Math.round(p.default + (p.max - p.default) * 0.45f).toFloat().coerceAtLeast(p.default + 1f))
                    else -> listOf(p.default + (p.max - p.default) * 0.7f)
                } else if (p.kind == ParamKind.CHOICE) (0..p.max.toInt()).map { it.toFloat() }.filter { ExtraSpecs.used(base.copy(params = mapOf(p.key to it))) } else emptyList()
                for (v in news) rows += "${p.key} ${if (p.options.isNotEmpty()) p.options.getOrNull(v.toInt()) ?: v else v}" to setting(base, p, v)
            }
            // what a text of its own does
            if (type == SYMBOL_POP) rows += "own text" to base.copy(text = "WOW", params = base.params + mapOf("badge" to 4f, "count" to 2f))
            assertTrue("$type has no new settings", rows.isNotEmpty())
            // against the effect with the setting's surroundings, not against none
            check(type.name, base, rows, wrong)
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExtraFxTest : ExtraFxChecks() {
    @Test fun edgesAndLight() = settings(OUTLINE, GLOW, SHADOW, SHINE, LIGHTNING, FLAME_OUTLINE)
    @Test fun copies() = settings(TRAIL, TILE, FEEDBACK, MIRROR, SCREEN_SHAKE)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExtraFxMoreTest : ExtraFxChecks() {
    @Test fun distortion() = settings(DISPLACE, WAVE, GLITCH, PIXELATE, KALEIDOSCOPE)
    @Test fun inAndOut() = settings(WIPE, SHATTER, DISSOLVE)
    @Test fun looks() = settings(EXTRUDE, HALFTONE, TOON, HOLO_FOIL, CHROME)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExtraFxTopTest : ExtraFxChecks() {
    @Test fun onTop() = settings(SPARKLES, WEATHER, SPEED_LINES, SYMBOL_POP, CAPTION, PHOTO_FRAME)

    @Test fun whereWhenAndGradient() {
        val wrong = ArrayList<String>()
        fun rows(m: Effect, vararg r: Pair<String, Map<String, Float>>) = r.map { (l, p) -> l to m.copy(params = m.params + p) }
        val gray = Effect.create(POSTERIZE).let { it.copy(params = it.params + ("levels" to 2f)) }
        check("where", gray, rows(gray, *(1..7).map { "where $it" to mapOf("@where" to it.toFloat(), "@size" to if (it == 1) 0.15f else 0.5f) }.toTypedArray(), "around, flipped" to mapOf("@where" to 7f, "@flip" to 1f)), wrong)
        val halo = Effect.create(OUTLINE).let { it.copy(params = it.params + ("width" to 0.8f)) }
        check("when", halo, rows(halo, *(1..5).map { "when $it" to mapOf("@beat" to it.toFloat()) }.toTypedArray()), wrong)
        check("gradient", halo, rows(halo, *(1..5).map { "gradient $it" to mapOf("@grad" to it.toFloat(), "@grep" to 2f, "@gflow" to 1f) }.toTypedArray(), "still" to mapOf("@grad" to 1f)), wrong)
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    /** Another element as the target, the second tile and the flake; a picked one that is gone changes nothing. */
    @Test fun anotherElement() {
        val n = 128
        fun shot(m: Effect, i: Int): Bitmap {
            val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(
                Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.7f, y = 0.7f, size = 0.3f), mods = listOf(m)),
                Element(id = "b", kind = ElementKind.TEXT, text = TextSettings(text = "B", colorArgb = Color.RED), transform = Transform(x = 0.2f, y = 0.2f, size = 0.25f)),
            ))
            return FrameRenderer(n, allowGpu = false).render(ImageSource { null }, d, i, 8)
        }
        val sheet = Bitmap.createBitmap(n * 4, n * 3, Bitmap.Config.ARGB_8888); val sc = Canvas(sheet); sc.drawColor(Color.GRAY)
        for ((r, m) in listOf(
            Effect.create(LIGHTNING).copy(params = mapOf("path" to 5f)), Effect.create(TILE), Effect.create(WEATHER).copy(params = mapOf("size" to 1f)),
        ).withIndex()) {
            val none = shot(m, 3); val gone = shot(m.copy(cutElement = "x"), 3); val with = shot(m.copy(cutElement = "b"), 3)
            assertTrue("${m.type}: one that is gone changes it", r == 0 || none.sameAs(gone))
            assertTrue("${m.type}: the other element changes nothing", !none.sameAs(with))
            assertTrue("${m.type} offers no pick", ExtraSpecs.link(m) != null)
            for ((k, b) in listOf(none, with, shot(m.copy(cutElement = "b"), 0), shot(m.copy(cutElement = "b"), 6)).withIndex()) sc.drawBitmap(b, (k * n).toFloat(), (r * n).toFloat(), null)
        }
        File("build/render-check").mkdirs(); File("build/render-check/extra-other.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    // ---- the patterns on the GPU, run in software -----------------------------------------------------------

    private val s = 160
    private fun soft(b: Bitmap) = Canvas(b).also {
        Class.forName("android.graphics.BaseCanvas").getDeclaredMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(it, true)
    }

    @Test fun everyShaderCompiles() {
        val bad = GpuExtraKernels.sources().mapNotNull { (n, src) -> runCatching { RuntimeShader(src) }.exceptionOrNull()?.let { "$n: ${it.message}" } }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun theGpuDrawsTheSame() {
        val pic = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888).also { b -> Canvas(b).drawRoundRect(30f, 25f, 130f, 135f, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(30f, 20f, 130f, 140f, intArrayOf(Color.RED, Color.CYAN, Color.YELLOW, Color.BLACK), null, Shader.TileMode.CLAMP) }) }
        val src = IntArray(s * s); pic.getPixels(src, 0, s, 0, 0, s, s)
        fun gpu(sh: RuntimeShader): IntArray {
            sh.setInputShader("content", BitmapShader(pic, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
            val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); soft(b).drawPaint(Paint().apply { shader = sh }); return IntArray(s * s).also { b.getPixels(it, 0, s, 0, 0, s, s) }
        }
        val wrong = ArrayList<String>()
        fun off(name: String, a: IntArray, b: IntArray, ch: IntArray) {
            val k = a.indices.count { i -> ch.any { sft -> val pa = if (sft == 24) 255 else a[i] ushr 24; val pb = if (sft == 24) 255 else b[i] ushr 24; abs((a[i] ushr sft and 255) * pa / 255 - (b[i] ushr sft and 255) * pb / 255) > 14 } } * 100f / (s * s)
            println("$name: $k %"); if (k > 1.5f) wrong += "$name: $k %"
        }
        val F = ExtraKernels.Field.entries.associateWith { emptyList<FloatArray>() }.toMutableMap()
        F[ExtraKernels.Field.BRIGHT] = listOf(floatArrayOf(0.4f, 0.2f, 0f, 1f), floatArrayOf(0.4f, 0.2f, 1f, 1f))
        F[ExtraKernels.Field.ONECOLOR] = listOf(floatArrayOf(1f, 0f, 0f, 0.3f, 0.2f))
        F[ExtraKernels.Field.REVEAL] = (0..6).map { floatArrayOf(0.5f, 0.2f, it.toFloat(), 0.8f, 0.6f, 80f, 80f, 90f, 4f, 0.08f, (it % 6).toFloat(), 14f, 3f, 0f, 0.05f, 2f, 1f, 0f, 60f, 0f) } +
            (0..4).map { floatArrayOf(0.5f, 0.1f, 0f, 1f, 0f, 80f, 80f, 90f, 4f, 0f, 0f, 14f, 3f, (it % 2).toFloat(), 0.1f, 2f, 0.3f, 0f, 60f, it.toFloat()) }
        F[ExtraKernels.Field.FOIL] = (0..4).map { floatArrayOf(it.toFloat(), 60f, 0.2f, 0.8f, 0.6f, 80f, 80f) }
        F[ExtraKernels.Field.BRUSH] = listOf(floatArrayOf(0.8f, 0.6f, 30f, 3f, 4f, 2f))
        F[ExtraKernels.Field.HATCH] = (0..2).map { floatArrayOf(9f, 0.5f, 0.7071f, 0.7071f, it.toFloat(), 0f) } + floatArrayOf(9f, 0.7f, 0.7071f, 0.7071f, 1f, 1f, 0.6f)
        F[ExtraKernels.Field.BEVEL] = listOf(0f, 2f, 5f).map { floatArrayOf(18f, it, 1f, 0f, 1f, 0f, 0f, 1f, 1f) }
        F[ExtraKernels.Field.NOISELINES] = listOf(floatArrayOf(3f, 0.4f, 5f, 25f))
        F[ExtraKernels.Field.SHAPEWAVE] = listOf(floatArrayOf(50f, 0.2f, 80f, 80f, 1f, 0f, 0f, 1f), floatArrayOf(50f, 0.2f, 80f, 80f, 1f, 0f, 0f, 0f))
        for ((k, qs) in F) for ((j, q) in qs.withIndex()) {
            val cpu = IntArray(s * s); val kern = ExtraKernels(q.copyOf(ExtraKernels.ROOM), src, s, s)
            for (y in 0 until s) for (x in 0 until s) cpu[y * s + x] = ((kern.field(k, x + 0.5f, y + 0.5f, 0f).coerceIn(0f, 1f) * 255f + 0.5f).toInt() shl 24) or 0xFFFFFF
            off("$k $j", cpu, gpu(GpuExtraKernels.field(k, q, false, 0f, s, s)!!), intArrayOf(24))
        }
        val W = mapOf(
            ExtraKernels.Warp.SWELL to (0..5).map { floatArrayOf(8f, 60f, 0.2f, it.toFloat(), (it % 3).toFloat(), 0.4f, if (it > 3) 0.5f else 0f, 0f, 0.3f, 0f, 0f, 1f, 30f, 100f) },
            ExtraKernels.Warp.PUSH to (0..6).map { floatArrayOf(6f, 40f, 0.7f, it.toFloat(), 80f, 80f, 0f, 0f, 0.8f, 0.6f, 1f, 0f, 1f, 6f, (it % 3).toFloat(), 0.4f, 0.3f, if (it == 2) 0.5f else 0f, 0.5f, 160f) },
            ExtraKernels.Warp.RIPPLE to listOf(floatArrayOf(5f, 20f, 0.3f, 0f, 1f, 80f, 60f, 60f, 0.2f)), ExtraKernels.Warp.BOIL to listOf(floatArrayOf(4f, 12f, 3f)),
        )
        for ((k, qs) in W) for ((j, q) in qs.withIndex()) {
            val kern = ExtraKernels(q.copyOf(ExtraKernels.ROOM), src, s, s)
            val cpu = IntArray(s * s) { i -> val x = i % s + 0.5f; val y = i / s + 0.5f; kern.warp(k, x, y); val v = Px.sample(src, s, s, x + kern.ox, y + kern.oy); val l = kern.li
                if (l < 0f) { val f = maxOf(0f, 1f + l); Px.argb(Px.a(v), (Px.r(v) * f).toInt(), (Px.g(v) * f).toInt(), (Px.b(v) * f).toInt()) } else Px.withAlpha(Px.lerp(Px.withAlpha(v, 255), -1, l), Px.a(v)) }
            off("$k $j", cpu, gpu(GpuExtraKernels.warp(k, q, s, s)!!), intArrayOf(0, 8, 16, 24))
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }
}

/** The variants that use them, each next to its plain effect. */
abstract class ExtraVariantChecks : ExtraFxChecks() {
    protected fun variants(half: Int) {
        val wrong = ArrayList<String>()
        val all = FxVariants.families.flatMap { it.variants }.filter { v -> Effect.create(v.type).copy(params = v.params).let { ExtraSpecs.used(it) || SharedFx.used(it) } }.groupBy { it.type }
        for ((i, e) in all.entries.withIndex()) if (i % 2 == half) {
            // (an edge that moves is looked at while it does)
            fun moving(m: Effect) = if (e.key == WIPE || e.key == SHATTER || e.key == DISSOLVE) m.copy(params = m.params + ("hold" to 0.1f)) else m
            val base = Effect.create(e.key)
            check("variants-${e.key}", moving(base), e.value.map { it.name to moving(FxVariants.apply(base, it)) }, wrong)
        }
        // (hits and words that come one by one are meant to jump)
        val real = wrong.filterNot { "jumps" in it }
        println(wrong.filter { "jumps" in it }.joinToString("\n"))
        assertTrue(real.joinToString("\n"), real.isEmpty())
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExtraVariantsTest : ExtraVariantChecks() {
    @Test fun oneHalf() = variants(0)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExtraVariantsMoreTest : ExtraVariantChecks() {
    @Test fun otherHalf() = variants(1)
}
