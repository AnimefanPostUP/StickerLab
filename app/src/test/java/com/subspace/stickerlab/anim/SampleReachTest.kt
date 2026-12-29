package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Effects that read past the frame (lenses, zooms, shakes) get the picture below them drawn that far ([SampleReach]). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SampleReachTest {
    private val n = 160

    private fun holes(under: Effect, fx: Effect, onCamera: Boolean, t: Float = 0f, alpha: Int = 250): Float {
        val bg = Element(id = "p", kind = ElementKind.BACKGROUND, mods = listOf(under) + if (onCamera) emptyList() else listOf(fx))
        val cam = Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA, mods = if (onCamera) listOf(fx) else emptyList())
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        FrameRenderer(n, allowGpu = false).render({ null }, AnimDoc(version = Migration.VERSION, elements = listOf(bg), camera = cam), t, out, cameraView = true)
        val p = IntArray(n * n); out.getPixels(p, 0, n, 0, 0, n, n)
        return p.count { it ushr 24 < alpha }.toFloat() / p.size
    }

    private val OWN_GAPS = setOf(
        "POLAR", "PERSPECTIVE", "TILE", "SPHERE_SPIN", "PAPER_FOLD", "SAND_BLOW", "MORPH_SHAPE", "CROWD_SEA", "DOMINO_ROW",
        "WAVE_GRID", "STADIUM_WAVE", "SNAKE_CHAIN", "BOUNCE_HOUSE", "STEREO_PLANET", "KALEIDO_ZOOM", "WHIRLPOOL_DRAIN",
        "CYL_ROLL", "SPHERE_SLIDE", "VENETIAN_SLIDE", "TILE_ROTATE", "SPINNING_STRIPS", "INSIDE_OUT", "BULLET_TIME",
        "PEEKABOO_REACT", "CONFUSED_SPIN",
    )

    private val wall get() = Effect.create(EffectType.WORD_WALLPAPER)

    @Test fun peepholesSeeTheWallpaperToTheirRim() {
        for (type in listOf(EffectType.PEEPHOLE, EffectType.PEEPHOLE_FISH)) for (camera in listOf(false, true)) {
            val h = holes(wall, Effect.create(type), camera)
            assertTrue("$type camera=$camera: ${(h * 100).toInt()}% empty", h < 0.01f)
        }
    }

    @Test fun zoomsAndShakesToo() {
        for (type in listOf(EffectType.PULL_BACK_REVEAL, EffectType.ROLL_REVEAL, EffectType.DUTCH_HOLD, EffectType.HANDHELD_RUN, EffectType.WAVE))
            for (camera in listOf(false, true)) for (t in listOf(0f, 0.3f, 0.6f)) {
                val h = holes(wall, Effect.create(type), camera, t)
                assertTrue("$type camera=$camera at $t: ${(h * 100).toInt()}% empty", h < 0.02f)
            }
    }

    /** An image larger than the frame, pushed about: what is past the edge comes in, however weak the push, in the frame and by the camera. */
    private fun bigHoles(fx: Effect, t: Float): Int {
        val pic = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(-0x10000) }
        val el = Element(id = "i", kind = ElementKind.IMAGE, image = "x.png", transform = Transform(x = 0.5f, y = 0.5f, size = 1.6f), mods = listOf(fx))
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        FrameRenderer(n, allowGpu = false).render(ImageSource { PreparedImage(pic, null) }, AnimDoc(version = Migration.VERSION, elements = listOf(el)), t, out, cameraView = true)
        val p = IntArray(n * n); out.getPixels(p, 0, n, 0, 0, n, n)
        return p.count { it ushr 24 < 250 }
    }

    @Test fun wavesAndPatternsPushThePictureInFromPastTheFrame() {
        val sets = listOf(EffectType.WAVE to mapOf("amount" to 0.15f), EffectType.WAVE to mapOf("amount" to 1f), EffectType.WAVE to mapOf("amount" to 0.6f, "second" to 1f)) +
            (0..6).map { EffectType.DISPLACE to mapOf("pattern" to it.toFloat()) } +
            listOf(mapOf("amount" to 0.15f), mapOf("amount" to 1f, "detail" to 1f, "split" to 1f), mapOf("amount" to 1f, "push" to 2f)).map { EffectType.DISPLACE to it }
        val bad = ArrayList<String>()
        for ((type, params) in sets) for (t in listOf(0f, 0.3f)) {
            val fx = Effect.create(type).let { it.copy(params = it.params + params) }
            val image = bigHoles(fx, t); val wallpaper = holes(wall, fx, false, t); val camera = holes(wall, fx, true, t)
            if (image > 0 || wallpaper > 0.001f || camera > 0.001f) bad += "$type $params at $t: image $image px, wallpaper $wallpaper, camera $camera"
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun theOtherDistortionsToo() {
        val left = EffectType.entries.filter { EffectSpecs.spec(it).group == EffectGroup.DISTORT || GenFx.kernel(it) is GenK.Warp && EffectSpecs.spec(it).group != EffectGroup.TRANSITION }
            .mapNotNull { type -> listOf(0f, 0.27f, 0.6f).maxOf { bigHoles(Effect.create(type), it) }.takeIf { it > 0 }?.let { "$type ${it * 100f / (n * n)}" } }
        println("ZZ big image, empty: " + left.joinToString())
        // (others make their gaps themselves, or move the picture further than it sticks out)
        val whole = setOf("FISHEYE", "TWIRL", "RIPPLE", "WAVE", "DISPLACE", "HEAT_HAZE", "ROLLING_SHUTTER", "GLITCH", "PERSPECTIVE", "JELLO", "TAFFY", "FUNHOUSE", "SQUASH_WAVE", "WAVING_FLAG",
            "LIQUID_WOBBLE", "LINE_BOIL", "SPIRAL_WARP", "PINCH_PULSE", "RIBBON_TWIST", "SEASICK_SWAY", "STANDING_WAVE", "RUBBER_SHEET", "ANAMORPHIC_SQUEEZE")
        assertTrue(left.joinToString(), left.none { it.substringBefore(' ') in whole })
    }

    /** Every distorting effect over the wallpaper: what is left empty (transitions aside). */
    @Test fun allDistortions() {
        val bad = ArrayList<String>()
        for (type in EffectType.entries) {
            val spec = EffectSpecs.spec(type)
            val warp = GenFx.kernel(type) is GenK.Warp
            if (spec.group == EffectGroup.TRANSITION || !(warp || spec.group == EffectGroup.DISTORT)) continue
            fun worst() = listOf(0f, 0.27f, 0.6f).maxOf { holes(wall, Effect.create(type), false, it, 16) }
            SampleReach.enabled = false
            val before = try { worst() } finally { SampleReach.enabled = true }
            val after = worst()
            if (after > 0.005f || before > 0.005f) bad += "$type ${(before * 100).toInt()}>${(after * 100).toInt()}"
        }
        println("ZZ empty before>after: " + bad.joinToString())
        // the rest make their gaps themselves (slats, turned tiles, shapes, copies, hiding), or reach
        // further than the room given at most ([SampleReach.MOST]: Time slice bullet)
        val left = bad.filter { it.substringAfter('>').toInt() > 2 }.map { it.substringBefore(' ') }
        assertTrue("left empty: ${left - OWN_GAPS}", OWN_GAPS.containsAll(left))
    }
}
