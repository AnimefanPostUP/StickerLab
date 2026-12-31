package com.subspace.stickerlab.gif

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Half transparency in GIFs as a pattern of solid and empty pixels. */
class AlphaDotsTest {
    private fun all(f: (IntArray, String) -> Unit) {
        for (p in DotPattern.entries) for (s in 1..AlphaDots.MAX_SIZE) f(AlphaDots.tile(p, s), "$p $s")
    }

    @Test fun keepsAsManyPixelsAsTheAlphaSays() = all { tile, name ->
        val n = AlphaDots.side(tile)
        assertEquals(name, n * n, tile.size)
        // (within a step of the smallest tile, 1/36, and the margin at both ends)
        for (a in listOf(26, 64, 128, 191, 230)) {
            val px = IntArray(n * n * 4) { (a shl 24) or 0x336699 }
            AlphaDots.apply(px, n * 2, tile)
            assertEquals("$name at $a", a / 255f, px.count { it != 0 } / px.size.toFloat(), 0.05f)
            assertTrue("own color, solid", px.all { it == 0 || it == 0xFF336699.toInt() })
        }
    }

    @Test fun solidStaysSolidAndEmptyEmpty() = all { tile, name ->
        val px = IntArray(64 * 64) { listOf(0, 4, 251, 255)[it % 64 / 16] shl 24 }
        AlphaDots.apply(px, 64, tile)
        assertTrue(name, px.withIndex().all { (i, c) -> (c != 0) == (i % 64 >= 32) })
    }

    @Test fun hardEdgesDontFray() = all { tile, name ->
        // solid left, empty right, one soft pixel between
        for (a in listOf(90, 170)) {
            val px = IntArray(32 * 32) { val x = it % 32; (if (x < 16) 255 else if (x == 16) a else 0) shl 24 }
            AlphaDots.apply(px, 32, tile)
            assertTrue("$name $a", (0 until 32).all { y -> (px[y * 32 + 16] != 0) == (a >= 128) })
        }
    }

    /** The same picture, tile and sum as the native core's test (gif.rs, alpha_dots_as_kotlin). */
    @Test fun nativeCoreMatches() {
        val w = 97
        val px = IntArray(w * 61) { i ->
            val x = i % w; val y = i / w
            val a = if (x < 20) 0 else if (x == 20) 140 else if (x < 40) 255 else (x * 3 + y * 2) % 256
            (a shl 24) or (i * 37 and 0xFFFFFF)
        }
        AlphaDots.apply(px, w, IntArray(49) { 8 + it * 29 % 49 * 5 })
        val sum: Int = px.fold(7) { s, c -> s * 31 + c }
        assertEquals(1468270265, sum)
    }
}
