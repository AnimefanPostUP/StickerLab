@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectSpecs
import com.subspace.stickerlab.data.EffectType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.sqrt

/** A thousand bubbles at the same time: all there, with room for each other, and soon worked out. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], application = android.app.Application::class)
class ManyBubblesTest {
    private fun setup(n: Int, flow: Int) = BubbleSetup(flow, n, 0.01f, 0.5f, 1, 0.3f, 0.03f, -1.57f, 0f, 1, 0.6f)

    @Test fun aThousandOfThem() {
        for (t in listOf(EffectType.SIM_BUBBLES, EffectType.SIM_BUBBLES_BG, EffectType.SC_UNDERWATER_BUBBLES)) assertEquals("$t", 1024f, EffectSpecs.spec(t).param("count")!!.max, 0f)
        val n = 1024
        for (flow in listOf(BubbleSetup.PAST, BubbleSetup.AROUND)) {
            val run = BubbleRun(setup(n, flow), null)
            val began = System.nanoTime(); for (k in 0 until run.steps * 2) run.step(k)
            val s = run.state; val ms = (System.nanoTime() - began) / 1_000_000
            val there = (0 until n).filter { s[3 * n + it] > 0f }
            var deep = 0
            for (i in there) for (j in there) if (j < i) {
                val dx = s[i] - s[j]; val dy = s[n + i] - s[n + j]
                if (sqrt(dx * dx + dy * dy) < (s[2 * n + i] + s[2 * n + j]) * 0.5f) deep++
            }
            println("$flow: $ms ms, ${there.size} there, $deep deep in each other")
            assertTrue("${there.size}", there.size > n * 0.8f); assertTrue("$deep", deep < n / 2); assertTrue("$ms ms", ms < 8000)
        }
    }

    /** How many there can be goes by the grid they are sorted into: the larger the bubbles, the coarser it is. */
    @Test fun asManyAsTheGridHolds() {
        val most = listOf(0.008f, 0.02f, 0.043f, 0.06f, 0.078f).map { BubbleSetup.most(it) }
        println("most $most"); assertEquals(1024, most[0]); assertEquals(1024, most[1]); assertEquals(most.sortedDescending(), most); assertTrue(most.last() in 160..500)
    }

    /** The cells find the same neighbors as looking at every other one does: around [BubbleRun]'s limit it looks the same. */
    @Test fun nobodyIsMissed() {
        fun far(n: Int): Double {
            val run = BubbleRun(setup(n, BubbleSetup.PAST).copy(size = 0.05f), null); for (k in 0 until run.steps) run.step(k)
            val s = run.state; var sum = 0.0; var c = 0
            for (i in 0 until n) for (j in 0 until i) if (s[3 * n + i] > 0f && s[3 * n + j] > 0f) {
                val dx = s[i] - s[j]; val dy = s[n + i] - s[n + j]; val room = s[2 * n + i] + s[2 * n + j]; val d = sqrt(dx * dx + dy * dy)
                if (d < room) sum += (room - d) / room; c++
            }
            return sum / c
        }
        val all = far(160); val near = far(161); println("overlap $all $near"); assertTrue("$all $near", near < all * 1.25)
    }
}
