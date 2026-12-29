package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The settings added to the 13th and 14th effect sets change the picture and the loop still closes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExtendGenBTest {
    private class Case(val type: EffectType, val params: Map<String, Float>, val colors: List<String> = emptyList())

    private val cases = listOf(
        Case(EffectType.SHADOW_PUPPET, mapOf("flip" to 1.0f, "x" to 0.3f, "y" to 0.4f, "shape" to 3.0f), listOf("light")),
        Case(EffectType.COPIER_SCAN, mapOf("dir" to 1.0f), listOf("core")),
        Case(EffectType.TRAFFIC_LIGHT, mapOf("height" to 0.4f), listOf("red", "amber", "green")),
        Case(EffectType.TRAIN_SHADOWS, mapOf("angle" to 40.0f), listOf("color")),
        Case(EffectType.CLOUD_SHADOWS, mapOf("stretch" to 2.0f, "soft" to 3.0f)),
        Case(EffectType.RAINY_WINDOW, mapOf("slant" to 0.8f), listOf("color", "glint")),
        Case(EffectType.LOW_HEALTH, mapOf("beat" to 2.0f, "reach" to 0.9f)),
        Case(EffectType.LAVA_LAMP, mapOf("hue" to 0.4f, "range" to 0.8f)),
        Case(EffectType.DANCE_FLOOR, mapOf("rows" to 4.0f, "pattern" to 1.0f)),
        Case(EffectType.CROWD_LIGHTS, mapOf("reach" to 1.7f, "rainbow" to 1.0f)),
        Case(EffectType.LIGHT_PAINTING, mapOf("shape" to 3.0f, "scale" to 0.6f)),
        Case(EffectType.LASER_GRID, mapOf("angle" to 60.0f, "spread" to 5.0f, "drift" to 0.4f)),
        Case(EffectType.ECLIPSE, mapOf("x" to 0.3f, "y" to 0.5f), listOf("color", "moon")),
        Case(EffectType.MATCH_LIGHT, mapOf("y" to 0.3f)),
        Case(EffectType.STREETLAMP, mapOf("x" to 0.2f)),
        Case(EffectType.PROJECTOR_BEAM, mapOf("x" to 0.2f, "aim" to 0.8f)),
        Case(EffectType.PASSING_SHADOW, mapOf("dir" to 1.0f, "count" to 3.0f)),
        Case(EffectType.RGB_GLOW, mapOf("palette" to 1.0f, "waves" to 3.0f), listOf("a", "b")),
        Case(EffectType.SONAR_PING, mapOf("x" to 0.2f, "y" to 0.3f, "rings" to 3.0f)),
        Case(EffectType.WELDING, mapOf("height" to 0.3f, "gravity" to -0.5f)),
        Case(EffectType.CHURCH_WINDOW, mapOf("shape" to 2.0f, "cols" to 6.0f, "rows" to 8.0f, "x" to 0.3f)),
        Case(EffectType.WHITEOUT, mapOf("recover" to 1.5f), listOf("color")),
        Case(EffectType.TUNNEL_LIGHTS, mapOf("x" to 0.2f, "y" to 0.7f, "rows" to 3.0f)),
        Case(EffectType.AMBIENT_GLOW, mapOf("x" to 0.8f, "y" to -0.8f)),
        Case(EffectType.DARKROOM, mapOf("corner" to 2.0f)),
        Case(EffectType.STADIUM_LIGHTS, mapOf("height" to 0.4f, "rays" to 12.0f)),
        Case(EffectType.STAR_TRAILS, mapOf("y" to 0.5f, "turn" to 1.0f)),
        Case(EffectType.WATERLINE, mapOf("wave" to 4.0f)),
        Case(EffectType.SNOW_ON_LENS, mapOf("arms" to 10.0f), listOf("drop")),
        Case(EffectType.FILM_SPLICE, emptyMap(), listOf("color", "flash")),
        Case(EffectType.THROUGH_GLASS, mapOf("angle" to 80.0f), listOf("color")),
        Case(EffectType.ZEBRA_STRIPES, mapOf("angle" to -45.0f), listOf("color")),
        Case(EffectType.SPLIT_PRISM, mapOf("x" to 0.2f, "y" to 0.3f)),
        Case(EffectType.CRYSTAL_BALL, mapOf("x" to 0.3f, "y" to 0.3f)),
        Case(EffectType.SPLIT_DIOPTER, mapOf("pos" to 0.3f)),
        Case(EffectType.POLARIZER, mapOf("x" to 0.3f, "y" to 0.3f)),
        Case(EffectType.MIGRAINE_AURA, mapOf("x" to -0.3f, "y" to 0.3f)),
        Case(EffectType.SCREEN_GLARE, mapOf("height" to 0.6f)),
        Case(EffectType.FILMED_SCREEN, mapOf("fine" to 3.0f)),
        Case(EffectType.DIGITAL_ZOOM, mapOf("x" to 0.7f, "y" to 0.7f), listOf("color")),
        Case(EffectType.NEARSIGHTED, mapOf("shape" to 2.0f), listOf("color")),
        Case(EffectType.COLOR_BLIND, mapOf("split" to 1.0f, "layout" to 1.0f)),
        Case(EffectType.EYE_FLOATERS, mapOf("strands" to 0.0f), listOf("color")),
        Case(EffectType.SUN_SPOT, emptyMap(), listOf("a", "b", "c", "core")),
        Case(EffectType.BURN_IN, mapOf("channel" to 88.0f)),
        Case(EffectType.DASHCAM, mapOf("unit" to 1.0f), listOf("color", "rec")),
        Case(EffectType.DRONE_HUD, mapOf("reticle" to 2.0f, "tilt" to 25.0f)),
        Case(EffectType.HISTOGRAM, mapOf("style" to 1.0f, "back" to 1.0f)),
        Case(EffectType.PEEK_FINGERS, mapOf("hands" to 1.0f, "nails" to 1.0f), listOf("nail")),
        Case(EffectType.CHAIN_FENCE, mapOf("pattern" to 1.0f)),
        Case(EffectType.SCORE_BUG, mapOf("corner" to 3.0f)),
        Case(EffectType.NOW_PLAYING, mapOf("place" to 1.0f), listOf("card")),
        Case(EffectType.LOCK_SCREEN, mapOf("hour" to 22.0f, "minute" to 5.0f), listOf("color")),
        Case(EffectType.NOTIFICATION, mapOf("from" to 1.0f)),
        Case(EffectType.PAUSE_MENU, mapOf("side" to 1.0f), listOf("title")),
        Case(EffectType.VERSUS_HUD, mapOf("hits" to 1.8f), listOf("lost")),
        Case(EffectType.RACING_HUD, mapOf("laps" to 7.0f, "unit" to 1.0f)),
        Case(EffectType.BATTLE_MENU, mapOf("hit" to 999.0f), listOf("damageEdge")),
        Case(EffectType.HANDHELD_CONSOLE, emptyMap(), listOf("button")),
        Case(EffectType.LAPTOP, emptyMap(), listOf("keycap", "led")),
        Case(EffectType.GROUND_GLASS, mapOf("div" to 6.0f, "square" to 0.6f)),
        Case(EffectType.COCKPIT, mapOf("lights" to 6.0f, "strut" to 0.0f)),
        Case(EffectType.CAR_DASHBOARD, mapOf("drive" to 1.0f, "steer" to 30.0f), listOf("needle")),
        Case(EffectType.STORYBOARD, mapOf("scene" to 77.0f, "shot" to 9.0f, "arrow" to 0.0f), listOf("pencil")),
        Case(EffectType.TRADING_CARD, mapOf("hp" to 300.0f, "holo" to 2.0f)),
        Case(EffectType.MAGAZINE_COVER, mapOf("issue" to 999.0f, "badge" to 0.0f)),
        Case(EffectType.MOVIE_POSTER, mapOf("fade" to 0.8f), listOf("shade")),
        Case(EffectType.EDIT_TIMELINE, emptyMap(), listOf("video", "video2", "audio")),
        Case(EffectType.SPLIT_SCREEN, mapOf("layout" to 2.0f, "width" to 3.0f)),
        Case(EffectType.MULTICAM, mapOf("zoom" to 2.0f, "gap" to 4.0f)),
        Case(EffectType.TEST_CARD, mapOf("y" to 0.55f)),
        Case(EffectType.CHANNEL_SURF, mapOf("grain" to 3.0f, "jump" to 2.0f)),
        Case(EffectType.STREAM_ALERT, mapOf("icon" to 1.0f, "y" to 0.7f)),
        Case(EffectType.SELFIE_CAMERA, mapOf("mode" to 0.0f)),
        Case(EffectType.CODE_SCANNER, mapOf("shape" to 1.0f)),
        Case(EffectType.CROP_TOOL, mapOf("grid" to 6.0f, "dim" to 0.2f)),
        Case(EffectType.SCREENSHOT, mapOf("thumb" to 0.55f)),
        Case(EffectType.HEART_MONITOR, mapOf("bpm" to 180.0f, "place" to 1.0f)),
        Case(EffectType.HELMET_HUD, mapOf("tint" to 0.6f)),
        Case(EffectType.END_CREDITS, emptyMap(), listOf("title", "role", "name")),
        Case(EffectType.SILENT_CARD, emptyMap(), listOf("back")),
        Case(EffectType.INCOMING_CALL, emptyMap(), listOf("color")),
        Case(EffectType.NAVIGATION, mapOf("turn" to 1.0f), listOf("color")),
        Case(EffectType.RETRO_COMPUTER, emptyMap(), listOf("screen")),
        Case(EffectType.TAPE_LOADING, emptyMap(), listOf("h1", "h2", "d1", "d2")),
        Case(EffectType.PHOTO_CAROUSEL, mapOf("dir" to 2.0f)),
        Case(EffectType.FEED_POST, mapOf("dark" to 1.0f)),
        Case(EffectType.SHORT_VIDEO, emptyMap(), listOf("color")),
        Case(EffectType.SWIPE_CARD, mapOf("choice" to 2.0f)),
        Case(EffectType.KISS_CAM, mapOf("hearts" to 30.0f)),
        Case(EffectType.TRAIL_CAMERA, mapOf("temp" to -20.0f, "grain" to 3.0f)),
        Case(EffectType.DOORBELL_CAM, mapOf("zoom" to 1.6f, "vignette" to 0.3f)),
        Case(EffectType.BABY_MONITOR, emptyMap(), listOf("color")),
        Case(EffectType.MAGNET_FIELD, mapOf("dash" to 3.0f)),
        Case(EffectType.PUDDLE_RIPPLES, mapOf("depth" to 0.5f), listOf("ring")),
        Case(EffectType.CHARGE_UP, mapOf("length" to 3.0f), listOf("burst")),
        Case(EffectType.SMOKE_RINGS, mapOf("wind" to 0.8f, "flat" to 0.9f)),
        Case(EffectType.SPARKLER, mapOf("gravity" to -0.4f, "branch" to 1.0f)),
        Case(EffectType.CARD_FAN, mapOf("pivot" to 1.0f, "shade" to 0.0f)),
        Case(EffectType.SPIRAL_CLONES, mapOf("radius" to 2.5f, "shrink" to 0.2f)),
        Case(EffectType.PARADE, mapOf("hop" to 3.0f)),
        Case(EffectType.MIRROR_GRID, mapOf("mirror" to 0.0f)),
        Case(EffectType.NESTED_COPIES, mapOf("detail" to 1.0f)),
        Case(EffectType.MANDALA_COPIES, mapOf("facing" to 1.0f)),
        Case(EffectType.STICKER_BOMB, mapOf("edge" to 0.25f, "tilt" to 300.0f), listOf("edge")),
        Case(EffectType.ROSE_GLASSES, mapOf("shape" to 2.0f)),
        Case(EffectType.SEEING_STARS, mapOf("points" to 8.0f, "layout" to 1.0f)),
        Case(EffectType.TIPSY, mapOf("warm" to 3.0f, "double" to 1.0f)),
        Case(EffectType.FAINTING, mapOf("wobble" to 3.0f), listOf("color")),
        Case(EffectType.HYPNOTIZED, mapOf("glow" to 4.0f)),
        Case(EffectType.ASTIGMATISM, mapOf("length" to 3.0f)),
        Case(EffectType.TILE_MOSAIC, mapOf("vary" to 4.0f, "bevel" to 3.0f)),
        Case(EffectType.QUILT, mapOf("stitch" to 0.0f), listOf("thread")),
        Case(EffectType.STUCK_BLOCKS, mapOf("jolt" to 5.0f)),
        Case(EffectType.DAMAGE_FLASH, mapOf("shake" to 4.0f)),
        Case(EffectType.DIP_TO_BLACK, mapOf("mode" to 1.0f)),
        Case(EffectType.PAPARAZZI, emptyMap(), listOf("color", "halo")),
        Case(EffectType.MAGIC_BURST, mapOf("width" to 0.8f, "turn" to -200.0f, "sparks" to 48.0f)),
        Case(EffectType.HAZARD_ALERT, mapOf("where" to 1.0f, "sign" to 0.0f), listOf("dark")),
        Case(EffectType.SPOTTED, mapOf("symbol" to 1.0f)),
        Case(EffectType.ASH_FALL, mapOf("wind" to 0.8f, "embers" to 0.8f), listOf("haze", "ember")),
        Case(EffectType.METEOR_STRIKE, mapOf("debris" to 60.0f)),
        Case(EffectType.WINDY_DAY, mapOf("dir" to 1.0f, "gusts" to 12.0f)),
        Case(EffectType.TUMBLEWEED, emptyMap(), listOf("color", "dust")),
        Case(EffectType.SUN_SHOWER, mapOf("slant" to -0.5f)),
        Case(EffectType.DANDELION_SEEDS, mapOf("dir" to 1.0f), listOf("seed")),
        Case(EffectType.PARTY_POPPERS, mapOf("source" to 1.0f, "spread" to 2.0f)),
        Case(EffectType.CANDY_RAIN, mapOf("kind" to 2.0f)),
        Case(EffectType.JELLYFISH, mapOf("arms" to 9.0f, "trail" to 2.5f)),
        Case(EffectType.BIRDS_FLYING, mapOf("formation" to 2.0f)),
        Case(EffectType.FISH_SCHOOL, mapOf("dir" to 1.0f)),
        Case(EffectType.POPCORN, mapOf("height" to 0.4f)),
        Case(EffectType.BLOB_BACKDROP, mapOf("dots" to 10.0f)),
        Case(EffectType.STUDIO_BACKDROP, mapOf("shadow" to 1.0f)),
        Case(EffectType.WORD_WALLPAPER, mapOf("style" to 2.0f)),
    )

    private fun shot(type: EffectType, params: Map<String, Float>, colors: List<String>, frame: Int): Bitmap {
        val base = Effect.create(type)
        // a half-transparent green that no effect uses by default
        val m = base.copy(params = base.params + params, colors = base.colors + colors.associateWith { 0xC020E060.toInt() })
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.5f), mods = listOf(m)),
        ))
        return FrameRenderer(128, allowGpu = false).render(ImageSource { null }, d, frame, 8)
    }

    @Test fun newSettingsChangeThePicture() {
        val dull = cases.filter { c ->
            (0 until 8).all { shot(c.type, c.params, c.colors, it).sameAs(shot(c.type, emptyMap(), emptyList(), it)) }
        }.map { it.type }
        assertTrue("unchanged: $dull", dull.isEmpty())
    }

    @Test fun loopsStillClose() {
        val broken = cases.filter { c -> !shot(c.type, c.params, c.colors, 0).sameAs(shot(c.type, c.params, c.colors, 8)) && !LoopSeam.closes(Effect.create(c.type).let { it.copy(params = it.params + c.params) }) }.map { it.type }
        assertTrue("seam: $broken", broken.isEmpty())
    }
}
