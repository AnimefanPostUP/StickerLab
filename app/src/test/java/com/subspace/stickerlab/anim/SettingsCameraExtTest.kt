package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The added settings of the camera moves, reactions, weather overlays and art media looks ([SettingsCheck]). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SettingsCameraExtTest {
    @Test fun cameraMoves() = SettingsCheck.run("""
        CRANE_UP zoom=-0.6 roll=25
        CRANE_DOWN side=0.6 roll=25
        ORBIT_SHOT axis=1 height=0.8
        PUSH_IN_SLOW sway=6 roll=25
        PULL_BACK_REVEAL roll=60 aside=0.8
        PULL_BACK_REVEAL aside=0.6 | angle=90
        TRUCK_SHOT bank=5 push=0.8
        PEDESTAL_RISE slant=90 zoom=0.7
        TILT_UP_REVEAL angle=90 persp=0
        PAN_AND_SCAN cross=4 roll=20
        RACK_ZOOM way=1 roll=45
        HITCHCOCK_ZOOM reach=3 zoom=0.6
        SNAP_ZOOM_PUNCH way=1 twist=10
        ROLL_REVEAL turns=2 way=1
        DUTCH_HOLD rock=20 zoom=0.7
        HANDHELD_RUN bounce=3 roll=5
        STEADICAM_FLOAT angle=90 roll=8
        DRONE_RISE_SPIN persp=0.8 wind=8
        DOLLY_PARALLAX angle=90 bank=20
        SHOULDER_CAM bob=5 roll=5
        CAR_RUMBLE jolt=3 sway=0.8
        GIMBAL_WHIP roll=6 zoom=0.8
        SLINGSHOT_CAM pull=2 twist=120
        COASTER_DIP bank=40
        SWING_CAM length=0.3 hang=1
        UNDERWATER_DRIFT wave=5 glint=5
    """)

    @Test fun plainMoves() = SettingsCheck.run("""
        HANDHELD roll=8 zoom=1
        CRASH_ZOOM speed=2 | way=1 turn=20 jolt=5
        BARREL_ROLL turns=2 swerve=0.8
        SURVEILLANCE_PAN angle=90 lean=20
        DUTCH_SWING lean=20 hold=0.7 zoom=0.6
        SPIN_ZOOM way=1 ease=1
        WALKING_CAM sway=8 bob=5
    """)

    @Test fun reactions() = SettingsCheck.run("""
        FALLING_CAM angle=90 smear=4
        PINHOLE_WIGGLE size=0.4 zoom=0.8
        STOPMOTION_JITTER turn=8 flicker=8
        BULLET_TIME axis=1 shade=3
        VERTIGO_SPIRAL way=1 reach=0.4
        LENS_BREATHING way=1 bend=6
        PAUSE_FREEZE edge=1 band=0.6
        REWIND_SCRUB band=5
        REWIND_SCRUB way=1
        FASTFORWARD_SKIM place=4 size=3
        FASTFORWARD_SKIM size=3 | place=1 place=2 place=3 place=4
        JUMP_CUT_PAIR way=1 tilt=30
        MATCH_CUT_SPIN turns=2 way=1
        SELFIE_STICK_SWAY roll=6 bob=8
        BODYCAM_PULSE kick=5 sway=0.8
        CRINGE_WINCE shake=5 shiver=5
        SHRUG_BOUNCE amount=1 | side=1 side=2 head=5
        NOD_YES_BEAT tilt=25 shade=4
        SHAKE_NO turn=8 tilt=6
        BOW_DOWN persp=5 shade=4
        DAB_SNAP slide=6 tremble=1
        JUMP_JOY size=0.5 flips=1 flips=-2
        COLLAPSE_SLUMP dir=1 bulge=5
        PEEKABOO_REACT side=3 tease=1
        CONFUSED_SPIN tilt=4 swim=6
        CHILL_SWAY lean=3 bob=10
        GULP_BEAT way=1 shine=5
    """)

    @Test fun overlays() = SettingsCheck.run("""
        SLEET pellets=3 lineW=3 @rain @ice
        HAILSTORM size=1 | angle=40 shards=10 @ice @shard
        BLIZZARD flake=4 @snow @veil
        FORK_SKY bolts=3 fork=0.6
        RAINBOW_AFTER amount=1 | speed=2 arc=0.7 order=1 double=1
        FOG_ROLLING way=1 level=0.3 flat=0.8
        DUST_DEVIL way=1 shape=1 wide=3 lean=0.8
        MONSOON_STREAKS splash=4 lineW=3 @rain @splash
        BLOSSOM_FALL size=1 | shape=1 shape=2 spin=3
        AUTUMN_DRIFT size=1 | shape=1 shape=2 way=1 fall=0.9
        POLLEN_HAZE way=1 sway=5
        FROST_CRYSTALS size=1 | arms=4 style=1 style=2 wind=0.8
        AURORA_CURTAINS edge=1 waves=3
        STARRY_SWIRL arcs=6 star=3
        ECLIPSE_CORONA rays=60 bead=0 @disc
        SOLAR_FLARE_ARC edge=2 edge=3 wide=3
        TWIN_MOONS size=1 | phase=0.4 level=-0.2 halo=2.5
        WISH_STARS size=1 | slant=0.5 points=7 tail=3
        RUNES_FLOAT size=1 | way=1 strokes=6 ring=1 ring=2
        SOUL_WISPS size=1 | wander=3 tail=3 @core
    """)

    @Test fun artMedia() = SettingsCheck.run("""
        CHARCOAL_SMUDGE edges=4 grain=6
        PASTEL_CHALK length=4 dust=0.8
        WATERCOLOR_BLOOM size=3 @paper
        GOUACHE_FLAT brush=6 satur=0
        ACRYLIC_IMPASTO length=0.3 gloss=5
        PALETTE_KNIFE vary=6 bare=0.5
        PEN_INK_STIPPLE dot=1 | shape=1 shape=2 own=1
        BALLPOINT_SCRIBBLE amount=1 | thick=3 own=1
        MARKER_BLEED streak=1 | wide=5 edge=4
        CRAYON_WAX size=6 length=0.2
        SPRAY_PAINT_FADE drip=1 dots=1 | angle=90 wide=5 size=8
        LINOCUT_PRINT level=0.9 | carve=0 spacing=4 invert=1
        ETCHING_PLATE amount=1 | thick=3
        UKIYOE_PRINT grain=6 bokashi=1
        UKIYOE_PRINT bokashi=1 | @deep
        FRESCO_PLASTER cracks=1 | crackW=10 mottle=5
        MOSAIC_TESSERAE regular=1 bulge=5
        PIXEL_STAIN thread=4 wash=0.7
        PIXEL_STAIN wash=0.7 | @cloth
        PAINT_BY_NUMBERS numSize=2 thick=8
        SKETCH_LAYERS rough=1 | wave=4 grid=1
        CEL_SHADE_HARD thresh=0.8 | soft=1
        CEL_SHADE_HARD thresh=0.1 | shine=1
    """)

    private val size = 112
    private fun Bitmap.px() = IntArray(size * size).also { getPixels(it, 0, size, 0, 0, size, size) }
    private fun star(m: Effect?, fill: Int = 0xFFFFD43B.toInt(), motion: MotionSettings = MotionSettings()) = Element(
        id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), shapeColors = mapOf("fill" to fill),
        transform = Transform(x = 0.5f, y = 0.5f, size = 0.55f), motion = motion, mods = listOfNotNull(m),
    )
    private fun with(type: EffectType, vararg p: Pair<String, Float>) = Effect.create(type).let { it.copy(params = it.params + p) }
    private fun frames(e: Element) = (0 until 12).map {
        FrameRenderer(size, allowGpu = false).render(ImageSource { null }, AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 12), elements = listOf(e)), it, 12).px()
    }
    private fun differ(a: List<IntArray>, b: List<IntArray>) = a.indices.any { !a[it].contentEquals(b[it]) }

    /** Only the dark parts have more than one layer of lines. */
    @Test fun crossingLayers() {
        val dark = 0xFF303048.toInt()
        for (type in listOf(EffectType.BALLPOINT_SCRIBBLE, EffectType.ETCHING_PLATE)) {
            val shots = listOf(1f, 2f, 3f).map { frames(star(with(type, "layers" to it), dark)) }
            assertTrue("$type: 1 and 2 layers", differ(shots[0], shots[1]))
            assertTrue("$type: 2 and 3 layers", differ(shots[1], shots[2]))
        }
    }

    /** Stutter plays the element's motion: it needs one. */
    @Test fun stutter() {
        val motion = MotionSettings(wobble = Fx(true, 0.8f, 2))
        val plain = frames(star(with(EffectType.STUTTER), motion = motion))
        for (p in listOf("order" to 1f, "ghosts" to 3f)) assertTrue("STUTTER $p", differ(plain, frames(star(with(EffectType.STUTTER, p), motion = motion))))
    }

    /** The rattle is a whole number of times faster than the test table's frames: seen between them. */
    @Test fun rattle() {
        fun at(m: Effect): IntArray {
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            FrameRenderer(size, allowGpu = false).render(ImageSource { null }, AnimDoc(version = Migration.VERSION, elements = listOf(star(m))), 0.76f, out)
            return out.px()
        }
        assertTrue(!at(with(EffectType.COASTER_DIP)).contentEquals(at(with(EffectType.COASTER_DIP, "rattle" to 5f))))
    }

    /** On the camera these are part of its view, by the same settings. */
    @Test fun movesOfTheView() {
        fun view(m: Effect) = listOf(0.09f, 0.3f, 0.36f, 0.58f, 0.8f).map { t ->
            val cam = Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA, mods = listOf(m))
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            FrameRenderer(size, allowGpu = false).render({ null }, AnimDoc(version = Migration.VERSION, elements = listOf(star(null)), camera = cam), t, out, cameraView = true)
            out.px()
        }
        val tried = mapOf(
            EffectType.HANDHELD to listOf("roll" to 8f, "zoom" to 1f),
            EffectType.CRASH_ZOOM to listOf("way" to 1f, "turn" to 20f, "jolt" to 5f),
            EffectType.BARREL_ROLL to listOf("turns" to 2f, "swerve" to 0.8f),
            EffectType.SURVEILLANCE_PAN to listOf("angle" to 90f, "lean" to 20f),
            EffectType.DUTCH_SWING to listOf("lean" to 20f, "hold" to 0.7f, "zoom" to 0.6f),
            EffectType.SPIN_ZOOM to listOf("way" to 1f, "ease" to 1f),
            EffectType.WALKING_CAM to listOf("sway" to 8f, "bob" to 5f),
        )
        for ((type, ps) in tried) {
            assertTrue("$type folds", CameraMoves.folds(with(type)))
            val plain = view(with(type))
            for (p in ps) assertTrue("$type $p on the camera", differ(plain, view(with(type, p))))
        }
    }
}
