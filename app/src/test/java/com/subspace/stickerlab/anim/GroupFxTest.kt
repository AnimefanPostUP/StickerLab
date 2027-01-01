package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.*
import com.subspace.stickerlab.data.EffectType.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The settings all warps, camera moves and lights share ([GroupFx]), and those of their own the thin ones among them got. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class GroupFxTest : ExtraFxChecks() {
    private fun Effect.with(vararg p: Pair<String, Any>) = copy(params = params + p.associate { it.first to (it.second as Number).toFloat() })
    private fun rows(name: String, base: Effect, vararg r: Pair<String, Map<String, Any>>) {
        val wrong = ArrayList<String>()
        check("group-$name", base, r.map { (l, p) -> l to base.with(*p.toList().toTypedArray()) }, wrong)
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    /** Steps, jumps, blinks: from one frame to the next by design, so not at the seam alone. */
    private val time = arrayOf(
        "backward" to mapOf("grpPlay" to 1), "back and forth" to mapOf("grpPlay" to 2), "anim steps" to mapOf("grpPlay" to 3, "grpSteps" to 5), "rests" to mapOf("grpPlay" to 4), "surges" to mapOf("grpPlay" to 5),
    )

    @Test fun warps() = rows(
        "warp", Effect.create(FISHEYE).with("speed" to 1, "amount" to 0.9f, "radius" to 1f), *time.drop(1).toTypedArray(),
        *(1..5).map { "wander $it" to mapOf("grpWander" to it, "grpFar" to 0.7f) }.toTypedArray(), "cells" to mapOf("grpCells" to 3), "blur" to mapOf("grpBlur" to 1f), "apart" to mapOf("grpApart" to 1f),
    )
    @Test fun warpsTurned() = rows("turned", Effect.create(WAVE), "turned" to mapOf("grpTurn" to 40), "mirrored" to mapOf("grpFlip" to 1), "both" to mapOf("grpFlip" to 1, "grpTurn" to 40), "cells" to mapOf("grpCells" to 2))
    @Test fun cameras() = rows(
        "camera", Effect.create(ORBIT_SHOT).with("amount" to 0.8f), *time, "turned" to mapOf("grpTurn" to 50), "mirrored" to mapOf("grpFlip" to 1), "blur" to mapOf("grpBlur" to 1f), "apart" to mapOf("grpApart" to 1f),
        *(1..3).map { "behind $it" to mapOf("grpBehind" to it) }.toTypedArray(),
    )
    @Test fun spotlights() = rows(
        "spot", Effect.create(SPOT_CROSS), *(1..5).map { "anim burn $it" to mapOf("grpBurn" to it) }.toTypedArray(), *(1..3).map { "anim hue $it" to mapOf("grpHue" to it) }.toTypedArray(),
        *(1..4).map { "beam $it" to mapOf("grpBeam" to it) }.toTypedArray(), *(1..4).map { "pool $it" to mapOf("grpPool" to it) }.toTypedArray(), "pool star" to mapOf("grpPool" to ParamPick.BASE + 2), "wander" to mapOf("grpWander" to 1), "mirrored" to mapOf("grpFlip" to 1, "sweep" to 0.2f),
    )
    @Test fun stageLight() = rows("stage", Effect.create(SPOT_STAGE), "anim blinks" to mapOf("grpBurn" to 3), "lamps" to mapOf("lamps" to 3), "striped" to mapOf("grpBeam" to 3), "window" to mapOf("grpPool" to 2))

    /** A light that stays on the element does so with them too. */
    @Test fun cutToTheShapeStaysCut() {
        fun out(m: Effect): Boolean {
            val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.5f), mods = listOf(m))))
            val n = 96; fun px(e: AnimDoc, i: Int) = IntArray(n * n).also { FrameRenderer(n, allowGpu = false).render(ImageSource { null }, e, i, 8).getPixels(it, 0, n, 0, 0, n, n) }
            return (0 until 8).any { i -> val a = px(d, i); val b = px(d.copy(elements = d.elements.map { it.copy(mods = emptyList()) }), i); a.indices.any { (b[it] ushr 24) < 8 && (a[it] ushr 24) > 40 } }
        }
        val shine = Effect.create(SHINE)
        for (p in listOf("grpBurn" to 2, "grpFlip" to 1)) org.junit.Assert.assertFalse("$p", out(shine.with(p)))
    }

    private val own = listOf(
        FISHEYE to "form", TWIRL to "form", RIPPLE to "form", RIPPLE to "even", CRACKED_GLASS to "pattern", JELLYFISH_PULSE to "lift", JELLYFISH_PULSE to "tail", PINCH_PULSE to "swirl", PEBBLED_GLASS to "order", SQUARE_CIRCLE_WARP to "to",
        MARIONETTE_WARP to "reach", MARIONETTE_WARP to "aside", TAFFY to "wave", FUNHOUSE to "bumps", SPHERE_SPIN to "wraps", SPHERE_SPIN to "wobble", CYLINDER_SPIN to "wraps", CYLINDER_SPIN to "bow", TWIST_3D to "way", TWIST_3D to "turns",
        PAPER_FOLD to "least", PAPER_FOLD to "shade", LINE_BOIL to "rough", BLACK_HOLE to "open", BLACK_HOLE to "core", BLACK_HOLE to "rim", V_ROLL to "copies",
        HANDHELD to "nerves", HANDHELD to "breath", BARREL_ROLL to "way", SURVEILLANCE_PAN to "near", SURVEILLANCE_PAN to "steps", DUTCH_SWING to "aside", DUTCH_SWING to "near", DOLLY_ZOOM to "way", DOLLY_ZOOM to "shape",
        BEAT_ZOOM to "beat", BEAT_ZOOM to "way", BEAT_ZOOM to "turns", SPEED_RAMP to "mode", SPEED_RAMP to "ghosts", SLINGSHOT_CAM to "aim", SLINGSHOT_CAM to "rings", COASTER_DIP to "climb", COASTER_DIP to "tip",
        ORBIT_SHOT to "sides", ORBIT_SHOT to "near", ORBIT_SHOT to "bank", SWING_CAM to "roll", SWING_CAM to "near", SWING_CAM to "round", UNDERWATER_DRIFT to "drift", UNDERWATER_DRIFT to "roll", FALLING_CAM to "shrink", FALLING_CAM to "sway",
        LENS_BREATHING to "time", LENS_BREATHING to "light", JUMP_CUT_PAIR to "close", JUMP_CUT_PAIR to "off", JUMP_CUT_PAIR to "share", PHOTO_BURST_FLASH to "take", PHOTO_BURST_FLASH to "fade", PHOTO_BURST_FLASH to "uneven",
        SOFTFOCUS_PULL to "sharp", SOFTFOCUS_PULL to "least", WHIP_PAN to "back", WHIP_PAN to "spin", WHIP_PAN to "zoom", STUTTER to "order",
        GOBO_LIGHT to "gap", GOBO_LIGHT to "soft", SUNRISE to "size", SUNRISE to "night", TRAIN_SHADOWS to "soft", TRAIN_SHADOWS to "uneven", TRAFFIC_LIGHT to "order", TRAFFIC_LIGHT to "dark",
        SPOT_CROSS to "from", SPOT_BACK to "round", SPOT_BACK to "spin", SPOT_BALLROOM to "tones", SPOT_BEAM_FAN to "from",
    )
    /** What makes one show. */
    private val with = mapOf(TWIST_3D to mapOf("amount" to 0.4f), CRACKED_GLASS to mapOf("amount" to 1f), LINE_BOIL to mapOf("amount" to 1f), RIPPLE to mapOf("amount" to 1f), TWIRL to mapOf("angle" to 200f), BEAT_ZOOM to mapOf("twist" to 20f, "speed" to 4f), JUMP_CUT_PAIR to mapOf("amount" to 1f), LENS_BREATHING to mapOf("amount" to 1f))

    private fun ownOnes(part: Int) {
        val wrong = ArrayList<String>()
        for ((type, list) in own.groupBy({ it.first }, { it.second }).entries.filterIndexed { i, _ -> i % 3 == part }) {
            val base = Effect.create(type).let { it.copy(params = it.params + with[type].orEmpty()) }
            val rows = list.flatMap { key ->
                val p = base.spec.params.first { it.key == key }
                val vs = when (p.kind) {
                    ParamKind.CHOICE -> p.options.indices.map { it.toFloat() }.filter { it != p.default }
                    ParamKind.BOOL -> listOf(1f)
                    else -> listOf(if (p.max > p.default) p.default + (p.max - p.default) * 0.8f else p.min).map { if (p.kind == ParamKind.INT) Math.round(it).toFloat() else it }
                }
                vs.map { v -> "anim $key ${p.options.getOrNull(v.toInt()) ?: v}" to base.copy(params = base.params + (key to v)) }
            }
            check("own-$type", base, rows, wrong)
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }
    @Test fun ownSettings1() = ownOnes(0)
    @Test fun ownSettings2() = ownOnes(1)
    @Test fun ownSettings3() = ownOnes(2)

    @Test fun wholeLoopsStay() {
        for (how in 0..5) for (k in 0..1) assertEquals("$how", 0f, GroupFx.time(Effect.create(ORBIT_SHOT).with("grpPlay" to how), k.toFloat()) % 1f, 1e-5f)
        assertTrue(EffectType.entries.count { GroupFx.offered(it) } > 150)
        // no effect's own setting looks like one of these, and by default none is on
        for (t in EffectType.entries) { assertTrue("$t", !GroupFx.used(Effect.create(t))); if (!GroupFx.offered(t)) assertTrue("$t", EffectSpecs.spec(t).params.none { it.key.startsWith(GroupFx.MARK) }) }
        for (t in EffectType.entries) EffectSpecs.spec(t).params.groupBy { it.key }.forEach { (k, v) -> assertEquals("$t has $k twice", 1, v.size) }
    }
}
