package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The settings of the first three decal files: each one changes the picture, and the loop repeats. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExtendDecals1Test {
    private val types = """
BLUSH SWEAT_DROP GOOGLY_EYES STAR_EYES DOLLAR_EYES X_EYES SINGLE_TEAR DROOL SNOT_BUBBLE GLOOM_LINES TONGUE_OUT VAMPIRE_FANGS 
FRECKLES TOP_HAT COWBOY_HAT WIZARD_HAT SANTA_HAT BASEBALL_CAP BEANIE CHEF_HAT PROPELLER_CAP BUNNY_EARS BEAR_EARS FLOWER_CROWN 
HEADPHONES UNICORN_HORN ANTENNAE GRAD_CAP MUSTACHE MONOCLE NERD_GLASSES HEART_GLASSES GLASSES_3D BOW_TIE CLOWN_NOSE BUBBLE_PIPE 
GOLD_CHAIN EYE_PATCH FACE_MASK PACIFIER ORBIT_PLANETS FAIRY_DUST FLOWER_POPS MOTION_LINES IMPACT_STARS SWEAT_SPLASH 
QUESTION_MARKS LOVE_LETTERS LEAF_SWIRL SNOWFLAKE_RING LIGHT_ORBS LUCKY_CLOVERS SPOOKY_BATS MINI_GHOSTS SHOUT_BUBBLE 
WHISPER_BUBBLE HEART_BUBBLE NAME_TAG PRICE_TAG WARNING_SIGN NEON_SIGN RIBBON_BANNER PLACARD CALLOUT_ARROW BOUNCING_ARROW 
STICKY_NOTE STAMP_SLAM VERIFIED_CHECK WAX_SEAL ROSETTE STAR_RATING TROPHY GOLD_STAR CORNER_RIBBON HEART_STICKER SMILEY_STICKER 
PIN_BUTTON HUNDRED_POINTS XP_POPUP LEVEL_UP COMBO_COUNTER MANA_BAR TARGET_LOCK COIN_POP MOUSE_CLICK NOTIF_BADGE LOW_BATTERY 
QUEST_MARKER DAMAGE_NUMBERS SCRIBBLE_CIRCLE DOODLE_ARROW UNDERLINE_SWOOSH CHALK_STARS DOODLE_CROWN EMPHASIS_LINES BANDAID 
WASHI_TAPE PAPER_CLIP PUSH_PIN KISS_MARK ANGRY_BROWS WORRIED_BROWS WHISKERS ANIMAL_NOSE SWIRL_CHEEKS ANIME_SHINE SHIFTY_EYES 
SLEEPY_LIDS EYELASHES FACE_GEMS NOSEBLEED BEARD BUCK_TEETH SHOCK_MOUTH CAT_MOUTH PIRATE_HAT VIKING_HELMET TIARA HAIR_BOW 
JESTER_HAT BERET FEZ STRAW_HAT HARD_HAT NINJA_HEADBAND SPACE_HELMET FOX_EARS DINO_SPIKES HEAD_SPROUT ELF_EARS ROUND_GLASSES 
STAR_GLASSES SKI_GOGGLES HERO_MASK VR_HEADSET PEARL_NECKLACE SCARF NECKTIE NECK_BANDANA HOOP_EARRINGS LOLLIPOP SNORKEL MEDAL 
CHOKER EAR_FLOWER
""".trim().split(Regex("\\s+")).map { EffectType.valueOf(it) }

    private val n = 24
    private val size = 128

    private fun shot(m: Effect, i: Int): IntArray {
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = n), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.4f), mods = listOf(m)),
        ))
        LayerCache.clear(); LayerHistory.clear()
        val out: Bitmap = FrameRenderer(size, allowGpu = false).render(ImageSource { null }, d, i, n)
        return IntArray(size * size).also { out.getPixels(it, 0, size, 0, 0, size, size) }
    }

    private fun added(t: EffectType) = Effect.create(t).copy(id = "m")
    private fun Effect.with(vararg kv: Pair<String, Float>) = copy(params = params + kv)

    private val frames = intArrayOf(1, 3, 7, 11, 17, 23)

    private fun differs(a: Effect, b: Effect) = frames.any { !shot(a, it).contentEquals(shot(b, it)) }

    /** Writes a hash of every effect as added, to compare two builds. */
    @Test fun plainHashes() {
        File("build").mkdirs()
        File("build/decals1-hash.txt").writeText(types.joinToString("\n") { t -> t.name + " " + frames.map { shot(added(t), it).contentHashCode() } } + "\n")
    }

    /** What a setting needs beside it to show. */
    private fun needs(t: EffectType, key: String): Array<Pair<String, Float>> = when {
        t in setOf(EffectType.XP_POPUP, EffectType.PAPER_CLIP) && key == "gap" || t == EffectType.KISS_MARK && key == "seed" -> arrayOf("count" to 4f)
        t == EffectType.LOW_BATTERY && key == "level" -> arrayOf("speed" to 0f)
        else -> emptyArray()
    }

    @Test fun everySettingChangesThePicture() {
        val dead = ArrayList<String>()
        for (t in types) {
            for (s in added(t).spec.params) {
                val base = added(t).with(*needs(t, s.key))
                val values = when (s.kind) {
                    ParamKind.BOOL -> listOf(1f - s.default)
                    ParamKind.CHOICE -> (0..s.max.toInt()).map { it.toFloat() }.filter { it != s.default }
                    else -> listOf(s.max, s.min, (s.min + s.max) / 2f).filter { it != s.default }
                }
                // a choice must do something with every option, a number at one of its ends at least
                val ok = if (s.kind == ParamKind.CHOICE) values.all { differs(base, base.with(s.key to it)) }
                else values.any { differs(base, base.with(s.key to it)) }
                if (!ok) dead += "${t.name}:${s.key}"
            }
        }
        assertTrue("change nothing: $dead", dead.isEmpty())
    }

    /** With every setting away from its default the loop still repeats after 1 / speed. */
    @Test fun loopsStayAsListed() {
        val bad = ArrayList<String>()
        for (t in types.filter { it in LoopPeriod.LOOPING }) {
            val base = added(t)
            val speed = base.spec.param("speed") ?: continue
            if (speed.max < 2f) continue
            var m = base.with("speed" to 2f)
            for (s in base.spec.params) if (s.key != "speed") m = m.with(s.key to when (s.kind) {
                ParamKind.BOOL -> 1f - s.default
                ParamKind.CHOICE -> if (s.default < s.max) s.default + 1f else 0f
                ParamKind.INT -> if (s.default < s.max) s.default + 1f else s.min
                else -> (s.default + s.max) / 2f
            })
            for (f in intArrayOf(1, 5, 9)) {
                val a = shot(m, f); val b = shot(m, f + n / 2)
                val off = a.indices.count { k -> (0..3).any { c -> kotlin.math.abs(((a[k] ushr c * 8) and 255) - ((b[k] ushr c * 8) and 255)) > 3 } }
                // (soft lines may land a pixel over)
                if (off > 200) { bad += "${t.name} frame $f: $off"; break }
            }
        }
        assertTrue("do not repeat: $bad", bad.isEmpty())
    }
}
