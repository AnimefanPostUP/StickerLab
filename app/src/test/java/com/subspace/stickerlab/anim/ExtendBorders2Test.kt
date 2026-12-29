package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The added settings of the grunge, pattern, frame and playful borders: each changes the picture, loops stay whole. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExtendBorders2Test {
    private fun shot(type: EffectType, params: Map<String, Float>, frame: Int = 3): Bitmap {
        val m = Effect.create(type).let { it.copy(params = it.params + params, colors = it.colors + ("accent" to 0xFF20C060.toInt())) }
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.7f), mods = listOf(m)),
        ))
        return FrameRenderer(144, allowGpu = false).render(ImageSource { null }, d, frame, 8)
    }

    private fun same(a: Bitmap, b: Bitmap): Boolean {
        var off = 0
        for (y in 0 until a.height) for (x in 0 until a.width) if (a.getPixel(x, y) != b.getPixel(x, y)) off++
        return off <= 60 // (edges may round differently half a loop later)
    }

    private val mine = EffectType.entries.filter { t -> listOf("BORDER_TEX_", "BORDER_PAT_", "BORDER_FRM_", "BORDER_PLY_").any { t.name.startsWith(it) } }

    /** Keys some of these effects already had. */
    private val old = setOf(
        "amount", "width", "spacing", "angle", "thick", "wobble", "speed", "seed", "cross", "reach", "lines", "squeeze", "density", "dot",
        "falloff", "backing", "passes", "tight", "count", "size", "prints", "climb", "blobs", "rough", "fuzz", "length", "scatter", "branch",
        "rim", "fibers", "char", "glow", "spread", "lichen", "tend", "blots", "blooms", "grain", "dust", "scale", "var", "inset", "round",
        "motion", "cut", "inner", "gap", "edge", "shadow", "bevel", "bottom", "bead", "shine", "contrast", "sunk", "strength", "notch",
        "style", "dash", "pattern", "sway", "bob", "sag", "strings", "plate", "tooth", "scribble", "fill", "flow",
    )

    /** Those keys on the effects they are new on. */
    private val addedOn = mapOf(
        "style" to listOf("TEX_SCRIBBLE", "TEX_CHALK", "PAT_GREEK", "PAT_GINGHAM", "PAT_MEANDER", "FRM_THIN", "PLY_STICKER", "PLY_COMIC"),
        "edge" to listOf("PAT_LACE", "PLY_CLOUD", "PLY_PINKING"),
        "passes" to listOf("PLY_DOODLE"),
        "angle" to listOf("TEX_SCRATCHES"),
        "speed" to listOf("TEX_HALFTONE", "TEX_INK", "FRM_THIN", "FRM_GOLD", "FRM_INSET"),
        "wobble" to listOf("TEX_STAIN"),
    )

    /** What a setting needs beside it to show. */
    private fun needs(t: EffectType, key: String): Map<String, Float> = when {
        t == EffectType.BORDER_TEX_CRACKS && (key == "px" || key == "py") -> mapOf("origin" to 2f)
        t == EffectType.BORDER_FRM_THIN && key == "speed" -> mapOf("style" to 1f)
        key == "fillrep" -> mapOf("fill" to 1f)
        else -> emptyMap()
    }

    @Test fun everyNewSettingChangesThePicture() {
        val same = ArrayList<String>()
        var checked = 0
        for (t in mine) for (ps in EffectSpecs.spec(t).params) {
            val short = t.name.removePrefix("BORDER_")
            if (ps.key in old && addedOn[ps.key]?.contains(short) != true) continue
            val values = if (ps.options.isNotEmpty()) (1 until ps.options.size).map { it.toFloat() }
            else listOf(if (ps.key == "speed") 3f else if (ps.default < ps.max) ps.max else ps.min)
            val base = needs(t, ps.key)
            val plain = shot(t, base)
            for (v in values) {
                checked++
                if (shot(t, base + (ps.key to v)).sameAs(plain)) same += "$short ${ps.key}=$v"
            }
        }
        assertTrue("$checked values, no difference: $same", same.isEmpty())
    }

    /** With a speed, the new movements repeat after 1 / speed of the loop. */
    @Test fun movingSettingsLoop() {
        fun check(key: String, params: Map<String, Float>) {
            val t = EffectType.valueOf("BORDER_$key")
            val p = params + ("speed" to 2f)
            assertTrue("$key $params does not repeat", same(shot(t, p, 1), shot(t, p, 5)))
            // (these move by whole stripes or stitches per frame here)
            if (key != "PAT_STRIPES" && key != "PLY_PINKING") assertTrue("$key $params does not move", !shot(t, p, 1).sameAs(shot(t, p, 2)))
        }
        check("TEX_DUST", mapOf("move" to 1f))
        check("TEX_DUST", mapOf("move" to 2f, "speck" to 2f))
        check("TEX_BURNT", mapOf("rise" to 1f, "sparks" to 60f))
        check("TEX_HALFTONE", emptyMap())
        check("TEX_INK", emptyMap())
        check("PAT_GREEK", mapOf("motion" to 2f))
        check("PAT_ARGYLE", mapOf("motion" to 1f, "sides" to 1f))
        check("PAT_STRIPES", mapOf("motion" to 1f, "style" to 3f, "dashes" to 0.5f))
        check("FRM_THIN", mapOf("style" to 1f))
        check("FRM_GOLD", emptyMap())
        check("FRM_INSET", mapOf("shape" to 1f))
        check("PLY_STICKER", mapOf("lobes" to 9f, "style" to 1f))
        check("PLY_BLOB", mapOf("lobes" to 7f))
        check("PLY_MARQUEE", mapOf("chase" to 1f))
        check("PLY_MARQUEE", mapOf("chase" to 3f, "bulb" to 3f))
        check("PLY_PINKING", mapOf("stitch" to 1f))
    }
}
