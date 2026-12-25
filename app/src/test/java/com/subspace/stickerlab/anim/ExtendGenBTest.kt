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
    private class Case(val type: ModType, val params: Map<String, Float>, val colors: List<String> = emptyList())

    private val cases = listOf(
        Case(ModType.SHADOW_PUPPET, mapOf("flip" to 1.0f, "x" to 0.3f, "y" to 0.4f, "shape" to 3.0f), listOf("light")),
        Case(ModType.COPIER_SCAN, mapOf("dir" to 1.0f), listOf("core")),
        Case(ModType.TRAFFIC_LIGHT, mapOf("height" to 0.4f), listOf("red", "amber", "green")),
        Case(ModType.TRAIN_SHADOWS, mapOf("angle" to 40.0f), listOf("color")),
        Case(ModType.CLOUD_SHADOWS, mapOf("stretch" to 2.0f, "soft" to 3.0f)),
        Case(ModType.RAINY_WINDOW, mapOf("slant" to 0.8f), listOf("color", "glint")),
        Case(ModType.LOW_HEALTH, mapOf("beat" to 2.0f, "reach" to 0.9f)),
        Case(ModType.LAVA_LAMP, mapOf("hue" to 0.4f, "range" to 0.8f)),
        Case(ModType.DANCE_FLOOR, mapOf("rows" to 4.0f, "pattern" to 1.0f)),
        Case(ModType.CROWD_LIGHTS, mapOf("reach" to 1.7f, "rainbow" to 1.0f)),
        Case(ModType.LIGHT_PAINTING, mapOf("shape" to 3.0f, "scale" to 0.6f)),
        Case(ModType.LASER_GRID, mapOf("angle" to 60.0f, "spread" to 5.0f, "drift" to 0.4f)),
        Case(ModType.ECLIPSE, mapOf("x" to 0.3f, "y" to 0.5f), listOf("color", "moon")),
        Case(ModType.MATCH_LIGHT, mapOf("y" to 0.3f)),
        Case(ModType.STREETLAMP, mapOf("x" to 0.2f)),
        Case(ModType.PROJECTOR_BEAM, mapOf("x" to 0.2f, "aim" to 0.8f)),
        Case(ModType.PASSING_SHADOW, mapOf("dir" to 1.0f, "count" to 3.0f)),
        Case(ModType.RGB_GLOW, mapOf("palette" to 1.0f, "waves" to 3.0f), listOf("a", "b")),
        Case(ModType.SONAR_PING, mapOf("x" to 0.2f, "y" to 0.3f, "rings" to 3.0f)),
        Case(ModType.WELDING, mapOf("height" to 0.3f, "gravity" to -0.5f)),
        Case(ModType.CHURCH_WINDOW, mapOf("shape" to 2.0f, "cols" to 6.0f, "rows" to 8.0f, "x" to 0.3f)),
        Case(ModType.WHITEOUT, mapOf("recover" to 1.5f), listOf("color")),
        Case(ModType.TUNNEL_LIGHTS, mapOf("x" to 0.2f, "y" to 0.7f, "rows" to 3.0f)),
        Case(ModType.AMBIENT_GLOW, mapOf("x" to 0.8f, "y" to -0.8f)),
        Case(ModType.DARKROOM, mapOf("corner" to 2.0f)),
        Case(ModType.STADIUM_LIGHTS, mapOf("height" to 0.4f, "rays" to 12.0f)),
        Case(ModType.STAR_TRAILS, mapOf("y" to 0.5f, "turn" to 1.0f)),
        Case(ModType.WATERLINE, mapOf("wave" to 4.0f)),
        Case(ModType.SNOW_ON_LENS, mapOf("arms" to 10.0f), listOf("drop")),
        Case(ModType.FILM_SPLICE, emptyMap(), listOf("color", "flash")),
        Case(ModType.THROUGH_GLASS, mapOf("angle" to 80.0f), listOf("color")),
        Case(ModType.ZEBRA_STRIPES, mapOf("angle" to -45.0f), listOf("color")),
        Case(ModType.SPLIT_PRISM, mapOf("x" to 0.2f, "y" to 0.3f)),
        Case(ModType.CRYSTAL_BALL, mapOf("x" to 0.3f, "y" to 0.3f)),
        Case(ModType.SPLIT_DIOPTER, mapOf("pos" to 0.3f)),
        Case(ModType.POLARIZER, mapOf("x" to 0.3f, "y" to 0.3f)),
        Case(ModType.MIGRAINE_AURA, mapOf("x" to -0.3f, "y" to 0.3f)),
        Case(ModType.SCREEN_GLARE, mapOf("height" to 0.6f)),
        Case(ModType.FILMED_SCREEN, mapOf("fine" to 3.0f)),
        Case(ModType.DIGITAL_ZOOM, mapOf("x" to 0.7f, "y" to 0.7f), listOf("color")),
        Case(ModType.NEARSIGHTED, mapOf("shape" to 2.0f), listOf("color")),
        Case(ModType.COLOR_BLIND, mapOf("split" to 1.0f, "layout" to 1.0f)),
        Case(ModType.EYE_FLOATERS, mapOf("strands" to 0.0f), listOf("color")),
        Case(ModType.SUN_SPOT, emptyMap(), listOf("a", "b", "c", "core")),
        Case(ModType.BURN_IN, mapOf("channel" to 88.0f)),
        Case(ModType.DASHCAM, mapOf("unit" to 1.0f), listOf("color", "rec")),
        Case(ModType.DRONE_HUD, mapOf("reticle" to 2.0f, "tilt" to 25.0f)),
        Case(ModType.HISTOGRAM, mapOf("style" to 1.0f, "back" to 1.0f)),
        Case(ModType.PEEK_FINGERS, mapOf("hands" to 1.0f, "nails" to 1.0f), listOf("nail")),
        Case(ModType.CHAIN_FENCE, mapOf("pattern" to 1.0f)),
        Case(ModType.SCORE_BUG, mapOf("corner" to 3.0f)),
        Case(ModType.NOW_PLAYING, mapOf("place" to 1.0f), listOf("card")),
        Case(ModType.LOCK_SCREEN, mapOf("hour" to 22.0f, "minute" to 5.0f), listOf("color")),
        Case(ModType.NOTIFICATION, mapOf("from" to 1.0f)),
        Case(ModType.PAUSE_MENU, mapOf("side" to 1.0f), listOf("title")),
        Case(ModType.VERSUS_HUD, mapOf("hits" to 1.8f), listOf("lost")),
        Case(ModType.RACING_HUD, mapOf("laps" to 7.0f, "unit" to 1.0f)),
        Case(ModType.BATTLE_MENU, mapOf("hit" to 999.0f), listOf("damageEdge")),
        Case(ModType.HANDHELD_CONSOLE, emptyMap(), listOf("button")),
        Case(ModType.LAPTOP, emptyMap(), listOf("keycap", "led")),
        Case(ModType.GROUND_GLASS, mapOf("div" to 6.0f, "square" to 0.6f)),
        Case(ModType.COCKPIT, mapOf("lights" to 6.0f, "strut" to 0.0f)),
        Case(ModType.CAR_DASHBOARD, mapOf("drive" to 1.0f, "steer" to 30.0f), listOf("needle")),
        Case(ModType.STORYBOARD, mapOf("scene" to 77.0f, "shot" to 9.0f, "arrow" to 0.0f), listOf("pencil")),
        Case(ModType.TRADING_CARD, mapOf("hp" to 300.0f, "holo" to 2.0f)),
        Case(ModType.MAGAZINE_COVER, mapOf("issue" to 999.0f, "badge" to 0.0f)),
        Case(ModType.MOVIE_POSTER, mapOf("fade" to 0.8f), listOf("shade")),
        Case(ModType.EDIT_TIMELINE, emptyMap(), listOf("video", "video2", "audio")),
        Case(ModType.SPLIT_SCREEN, mapOf("layout" to 2.0f, "width" to 3.0f)),
        Case(ModType.MULTICAM, mapOf("zoom" to 2.0f, "gap" to 4.0f)),
        Case(ModType.TEST_CARD, mapOf("y" to 0.55f)),
        Case(ModType.CHANNEL_SURF, mapOf("grain" to 3.0f, "jump" to 2.0f)),
        Case(ModType.STREAM_ALERT, mapOf("icon" to 1.0f, "y" to 0.7f)),
        Case(ModType.SELFIE_CAMERA, mapOf("mode" to 0.0f)),
        Case(ModType.CODE_SCANNER, mapOf("shape" to 1.0f)),
        Case(ModType.CROP_TOOL, mapOf("grid" to 6.0f, "dim" to 0.2f)),
        Case(ModType.SCREENSHOT, mapOf("thumb" to 0.55f)),
        Case(ModType.HEART_MONITOR, mapOf("bpm" to 180.0f, "place" to 1.0f)),
        Case(ModType.HELMET_HUD, mapOf("tint" to 0.6f)),
        Case(ModType.END_CREDITS, emptyMap(), listOf("title", "role", "name")),
        Case(ModType.SILENT_CARD, emptyMap(), listOf("back")),
        Case(ModType.INCOMING_CALL, emptyMap(), listOf("color")),
        Case(ModType.NAVIGATION, mapOf("turn" to 1.0f), listOf("color")),
        Case(ModType.RETRO_COMPUTER, emptyMap(), listOf("screen")),
        Case(ModType.TAPE_LOADING, emptyMap(), listOf("h1", "h2", "d1", "d2")),
        Case(ModType.PHOTO_CAROUSEL, mapOf("dir" to 2.0f)),
        Case(ModType.FEED_POST, mapOf("dark" to 1.0f)),
        Case(ModType.SHORT_VIDEO, emptyMap(), listOf("color")),
        Case(ModType.SWIPE_CARD, mapOf("choice" to 2.0f)),
        Case(ModType.KISS_CAM, mapOf("hearts" to 30.0f)),
        Case(ModType.TRAIL_CAMERA, mapOf("temp" to -20.0f, "grain" to 3.0f)),
        Case(ModType.DOORBELL_CAM, mapOf("zoom" to 1.6f, "vignette" to 0.3f)),
        Case(ModType.BABY_MONITOR, emptyMap(), listOf("color")),
        Case(ModType.MAGNET_FIELD, mapOf("dash" to 3.0f)),
        Case(ModType.PUDDLE_RIPPLES, mapOf("depth" to 0.5f), listOf("ring")),
        Case(ModType.CHARGE_UP, mapOf("length" to 3.0f), listOf("burst")),
        Case(ModType.SMOKE_RINGS, mapOf("wind" to 0.8f, "flat" to 0.9f)),
        Case(ModType.SPARKLER, mapOf("gravity" to -0.4f, "branch" to 1.0f)),
        Case(ModType.CARD_FAN, mapOf("pivot" to 1.0f, "shade" to 0.0f)),
        Case(ModType.SPIRAL_CLONES, mapOf("radius" to 2.5f, "shrink" to 0.2f)),
        Case(ModType.PARADE, mapOf("hop" to 3.0f)),
        Case(ModType.MIRROR_GRID, mapOf("mirror" to 0.0f)),
        Case(ModType.NESTED_COPIES, mapOf("detail" to 1.0f)),
        Case(ModType.MANDALA_COPIES, mapOf("facing" to 1.0f)),
        Case(ModType.STICKER_BOMB, mapOf("edge" to 0.25f, "tilt" to 300.0f), listOf("edge")),
        Case(ModType.ROSE_GLASSES, mapOf("shape" to 2.0f)),
        Case(ModType.SEEING_STARS, mapOf("points" to 8.0f, "layout" to 1.0f)),
        Case(ModType.TIPSY, mapOf("warm" to 3.0f, "double" to 1.0f)),
        Case(ModType.FAINTING, mapOf("wobble" to 3.0f), listOf("color")),
        Case(ModType.HYPNOTIZED, mapOf("glow" to 4.0f)),
        Case(ModType.ASTIGMATISM, mapOf("length" to 3.0f)),
        Case(ModType.TILE_MOSAIC, mapOf("vary" to 4.0f, "bevel" to 3.0f)),
        Case(ModType.QUILT, mapOf("stitch" to 0.0f), listOf("thread")),
        Case(ModType.STUCK_BLOCKS, mapOf("jolt" to 5.0f)),
        Case(ModType.DAMAGE_FLASH, mapOf("shake" to 4.0f)),
        Case(ModType.DIP_TO_BLACK, mapOf("mode" to 1.0f)),
        Case(ModType.PAPARAZZI, emptyMap(), listOf("color", "halo")),
        Case(ModType.MAGIC_BURST, mapOf("width" to 0.8f, "turn" to -200.0f, "sparks" to 48.0f)),
        Case(ModType.HAZARD_ALERT, mapOf("where" to 1.0f, "sign" to 0.0f), listOf("dark")),
        Case(ModType.SPOTTED, mapOf("symbol" to 1.0f)),
        Case(ModType.ASH_FALL, mapOf("wind" to 0.8f, "embers" to 0.8f), listOf("haze", "ember")),
        Case(ModType.METEOR_STRIKE, mapOf("debris" to 60.0f)),
        Case(ModType.WINDY_DAY, mapOf("dir" to 1.0f, "gusts" to 12.0f)),
        Case(ModType.TUMBLEWEED, emptyMap(), listOf("color", "dust")),
        Case(ModType.SUN_SHOWER, mapOf("slant" to -0.5f)),
        Case(ModType.DANDELION_SEEDS, mapOf("dir" to 1.0f), listOf("seed")),
        Case(ModType.PARTY_POPPERS, mapOf("source" to 1.0f, "spread" to 2.0f)),
        Case(ModType.CANDY_RAIN, mapOf("kind" to 2.0f)),
        Case(ModType.JELLYFISH, mapOf("arms" to 9.0f, "trail" to 2.5f)),
        Case(ModType.BIRDS_FLYING, mapOf("formation" to 2.0f)),
        Case(ModType.FISH_SCHOOL, mapOf("dir" to 1.0f)),
        Case(ModType.POPCORN, mapOf("height" to 0.4f)),
        Case(ModType.BLOB_BACKDROP, mapOf("dots" to 10.0f)),
        Case(ModType.STUDIO_BACKDROP, mapOf("shadow" to 1.0f)),
        Case(ModType.WORD_WALLPAPER, mapOf("style" to 2.0f)),
    )

    private fun shot(type: ModType, params: Map<String, Float>, colors: List<String>, frame: Int): Bitmap {
        val base = VisualMod.create(type)
        // a half-transparent green that no effect uses by default
        val m = base.copy(params = base.params + params, colors = base.colors + colors.associateWith { 0xC020E060.toInt() })
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.5f), mods = listOf(m)),
        ))
        return FrameRenderer(128, allowGpu = false).render(StickerSource { null }, d, frame, 8)
    }

    @Test fun newSettingsChangeThePicture() {
        val dull = cases.filter { c ->
            (0 until 8).all { shot(c.type, c.params, c.colors, it).sameAs(shot(c.type, emptyMap(), emptyList(), it)) }
        }.map { it.type }
        assertTrue("unchanged: $dull", dull.isEmpty())
    }

    @Test fun loopsStillClose() {
        val broken = cases.filter { c -> !shot(c.type, c.params, c.colors, 0).sameAs(shot(c.type, c.params, c.colors, 8)) && !LoopSeam.closes(VisualMod.create(c.type).let { it.copy(params = it.params + c.params) }) }.map { it.type }
        assertTrue("seam: $broken", broken.isEmpty())
    }
}
