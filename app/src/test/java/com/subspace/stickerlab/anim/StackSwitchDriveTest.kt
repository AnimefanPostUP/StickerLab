package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Switches and the time offset of an Effect stack's effects follow their inputs. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StackSwitchDriveTest {
    private val m = VisualMod.create(ModType.NODE_FX).copy(graph = NodeGraph(nodes = emptyList(), links = emptyList()))

    private fun drive(fx: VisualMod, key: String, t: Float) =
        EffectDrives.apply(m, "s", listOf(fx), listOf(EffectDrives.Override(fx.id, key, "to", 0)), floatArrayOf(t))

    @Test fun aSwitchIsOnWhileItsInputIsOverHalf() {
        val fx = VisualMod.create(ModType.GLOW)
        assertEquals(true, drive(fx, "@clip", 0.9f).single().clip)
        assertEquals(false, drive(fx, "@clip", 0.1f).single().clip)
        assertEquals(1f, drive(fx, "rainbow", 0.9f).single().p("rainbow"), 0f)
    }

    @Test fun effectOnDropsAndBringsBackTheEffect() {
        val fx = VisualMod.create(ModType.GLOW)
        assertEquals(0, drive(fx, "@on", 0f).size)
        assertEquals(1, drive(fx.copy(on = false), "@on", 1f).size)
    }

    @Test fun theTimeOffsetRunsToItsToValue() {
        val fx = VisualMod.create(ModType.GLOW)
        assertEquals(EffectDrives.startTo(EffectDrives.OFFSET, 0f), drive(fx, "@offset", 1f).single().offset, 1e-6f)
    }
}
