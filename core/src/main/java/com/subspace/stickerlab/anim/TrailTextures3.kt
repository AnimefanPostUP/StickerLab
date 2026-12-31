package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.LinearGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/**
 * Three hundred plain lines for [TrailTextures]: the same rules (never reorder or remove one). Drawn with a [ShapePen] in pixels of
 * the picture. All but the [TrailTextures.WHOLE] categories repeat without a seam.
 */
internal fun geometricTrailTextures(): List<TrailTextures.Def> {
    val out = ArrayList<TrailTextures.Def>()
    var cat = ""
    val w = TrailTextures.W.toFloat(); val h = TrailTextures.H.toFloat(); val mid = h / 2f
    val tau = 2f * PI.toFloat()
    fun add(name: String, draw: ShapePen.() -> Unit) { out += TrailTextures.Def(name, cat) { c, p -> ShapePen(c, p, 100f).draw() } }
    /** Lines along the whole picture: from, to, strength. */
    fun bars(name: String, vararg b: Float) = add(name) { for (i in b.indices step 3) fill("R 0 ${b[i]} $w ${b[i + 1]}", a = b[i + 2]) }
    /** Strength across the picture, 0..1 from the upper to the lower edge. */
    fun across(name: String, f: (Float) -> Float) = add(name) { for (i in 0 until 64) f((i + 0.5f) / 64f).let { if (it > 0f) fill("R 0 ${i / 2f} $w ${(i + 1) / 2f}", a = it.coerceAtMost(1f)) } }
    fun ShapePen.alongFade(f: (Float) -> Float) {
        val n = 32; p.shader = LinearGradient(0f, 0f, w, 0f, IntArray(n + 1) { (f(it / n.toFloat()).coerceIn(0f, 1f) * 255f).toInt() shl 24 }, null, Shader.TileMode.CLAMP); p.blendMode = BlendMode.DST_IN
        c.drawRect(0f, 0f, w, h, p); p.shader = null; p.blendMode = null; p.color = -1
    }
    fun ShapePen.tail() = alongFade { 1f - it }
    fun ribbon(y: (Float) -> Float = { mid }, half: (Float) -> Float): String = StringBuilder("M").apply {
        for (i in 0..96) { val f = i / 96f; append(" ${f * w} ${y(f) - half(f)}") }
        for (i in 96 downTo 0) { val f = i / 96f; append(" ${f * w} ${y(f) + half(f)}") }
        append(" Z")
    }.toString()
    /** A line through [y] of 0..1 along the picture, over both ends (what goes in at one end comes out at the other). */
    fun ShapePen.run(wide: Float, a: Float = 1f, y: (Float) -> Float) = line(curve(272) { f -> val u = -0.0625f + 1.125f * f; u * w to y(u) }, wide, a)
    fun ShapePen.wave(n: Int, amp: Float, wide: Float, ph: Float = 0f, a: Float = 1f, y: Float = mid) = run(wide, a) { y + amp * sin(tau * (n * it + ph)) }
    /** [f] at the middles of [n] equal pieces, and once more past each end. */
    fun ShapePen.each(n: Int, f: ShapePen.(Int) -> Unit) { for (i in -1..n) { c.save(); c.translate((i + 0.5f) * w / n, mid); f(Math.floorMod(i, n)); c.restore() } }
    /** The same piece [n] times: filled, or as a line [wide]. */
    fun row(name: String, n: Int, d: String) = add(name) { each(n) { fill(d) } }
    fun rowTurn(name: String, n: Int, d: String, e: String) = add(name) { each(n) { fill(if (it % 2 == 0) d else e) } }
    fun lineRow(name: String, n: Int, wide: Float, d: String, round: Boolean = true) = add(name) { each(n) { line(d, wide, round = round) } }
    /** Corners at the given places of one piece ([n] pieces), joined: x is 0..1 of the piece, y in pixels from the middle. */
    fun ShapePen.steps(n: Int, wide: Float, vararg xy: Float, dy: Float = 0f, a: Float = 1f) {
        val l = w / n
        line("M" + (-1..n).joinToString("") { i -> xy.indices.step(2).joinToString("") { k -> " ${(i + xy[k]) * l} ${mid + dy + xy[k + 1]}" } }, wide, a)
    }
    fun arc(r: Float, from: Float, sweep: Float, x: Float = 0f, y: Float = 0f) = StringBuilder("M").apply { for (i in 0..24) { val a = (from + sweep * i / 24f) / 360f * tau; append(" ${x + cos(a) * r} ${y + sin(a) * r}") } }.toString()

    cat = "Plain lines"
    bars("Thin line", 13.5f, 18.5f, 1f); bars("Medium line", 11f, 21f, 1f); bars("Broad line", 7f, 25f, 1f); bars("Six lines", *FloatArray(18) { k -> val y = 1f + k / 3 * 5.4f; when (k % 3) { 0 -> y; 1 -> y + 3f; else -> 1f } })
    bars("Two thin lines", 9f, 12f, 1f, 20f, 23f, 1f); bars("Two far lines", 1f, 5f, 1f, 27f, 31f, 1f); bars("Two broad lines", 2f, 13f, 1f, 19f, 30f, 1f); bars("Two close lines", 9f, 15f, 1f, 17f, 23f, 1f)
    bars("Three thin lines", 4f, 6.5f, 1f, 14.8f, 17.2f, 1f, 25.5f, 28f, 1f); bars("Four lines", 2f, 6f, 1f, 10f, 14f, 1f, 18f, 22f, 1f, 26f, 30f, 1f); bars("Five lines", 2f, 4.5f, 1f, 8.3f, 10.8f, 1f, 14.8f, 17.2f, 1f, 21.2f, 23.7f, 1f, 27.5f, 30f, 1f)
    bars("Eight fine lines", *FloatArray(24) { k -> val y = 1f + k / 3 * 4f; when (k % 3) { 0 -> y; 1 -> y + 1.8f; else -> 1f } })
    bars("Thin thick thin", 3f, 5.5f, 1f, 11f, 21f, 1f, 26.5f, 29f, 1f); bars("Thick thin thick", 2f, 9f, 1f, 14.8f, 17.2f, 1f, 23f, 30f, 1f); bars("Growing lines", 2f, 3.5f, 1f, 6.5f, 9.5f, 1f, 13f, 18f, 1f, 22f, 30f, 1f)
    bars("See-through line", 6f, 26f, 0.4f); bars("Line in a band", 4f, 28f, 0.35f, 13f, 19f, 1f); bars("Band with rails", 9f, 23f, 0.35f, 2f, 5f, 1f, 27f, 30f, 1f); bars("Line on one side", 3f, 9f, 1f); bars("Band and line", 2f, 18f, 1f, 24f, 27f, 1f)
    bars("Band in steps", 0f, 32f, 0.22f, 5f, 27f, 0.35f, 10f, 22f, 1f); bars("Side steps", 1f, 8f, 1f, 8f, 15f, 0.72f, 15f, 22f, 0.45f, 22f, 29f, 0.22f)
    across("Fading to one side") { 1f - it }; across("Round tube") { val q = (it * 2f - 1f); (1f - q * q).pow(0.5f) * (0.45f + 0.55f * (1f - it)) }; across("Dark middle") { val q = abs(it * 2f - 1f); if (q > 0.94f) 0f else q * q }

    cat = "Tapered lines"
    add("Full taper") { fill(ribbon { 15f * (1f - it).pow(0.45f) }) }; add("Taper to a thread") { fill(ribbon { 1.3f + 13f * (1f - it).pow(5) }) }; add("Late taper") { fill(ribbon { 11f * (1f - it.pow(6)) + 0.2f }) }; add("Hollow-sided taper") { fill(ribbon { 15f * (1f - it).pow(2.4f) + 0.2f }) }
    add("Thin in the middle") { fill(ribbon { 1.5f + 12.5f * abs(2f * it - 1f).pow(1.6f) }) }; add("Two bulges") { fill(ribbon { 0.6f + 13f * abs(sin(2f * PI.toFloat() * it)) }) }; add("Shrinking bulges") { fill(ribbon { 0.6f + 14f * (1f - it) * abs(sin(5f * PI.toFloat() * it + 0.9f)) }) }
    add("Taper along the top") { fill("M 0 2 L $w 2 $w 3 0 30 Z") }; add("Sharp at both ends") { fill("M 0 16 L 24 4 104 4 $w 16 104 28 24 28 Z") }; add("Round-ended line") { fill("B 1 6 127 26 10") }; add("Slant-ended line") { fill("M 14 6 L $w 6 114 26 0 26 Z") }
    add("Hollow taper") { fill("M 0 1 L $w 16 0 31 Z M 6 7 L 88 16 6 25 Z") }; add("Split taper") { fill("M 0 1 L $w 14 0 14 Z M 0 18 L $w 18 0 31 Z") }; add("Taper with a core") { fill("M 0 1 L $w 16 0 31 Z", a = 0.35f); fill("M 0 11 L $w 16 0 21 Z") }
    add("Two tapers") { fill("M 0 1 L $w 8 0 14 Z M 0 18 L $w 24 0 31 Z") }; add("Three tapers") { fill("M 0 1 L 92 5.5 0 9.5 Z M 0 11.5 L $w 16 0 20.5 Z M 0 22.5 L 92 26.5 0 31 Z") }; add("Opposite tapers") { fill("M 0 2 L $w 9 0 15 Z M $w 17 L 0 23 $w 30 Z") }
    add("Curved taper") { fill(ribbon({ 6f + 20f * it * it }) { 6f * (1f - it) + 0.3f }) }; add("S taper") { fill(ribbon({ mid + 9f * sin(tau * it) }) { 6.5f * (1f - it) + 0.3f }) }; add("Wavy taper") { fill(ribbon({ mid + 7f * (0.35f + it) * sin(tau * 3f * it) }) { 5.5f * (1f - it) + 0.4f }) }
    add("Arrow line") { fill("M 0 16 L 24 2 24 11 $w 11 $w 21 24 21 24 30 Z") }; add("Disc at the head") { fill("O 15 16 14"); fill("R 27 13 $w 19") }; add("Diamond at the head") { fill("M 0 16 L 16 2 32 16 16 30 Z"); fill("R 28 13.5 $w 18.5") }; add("Ring at the head") { line("O 16 16 11.5", 5f); fill("R 29 13.5 $w 18.5") }; add("Bar at both ends") { fill("R 0 2 6 30 R 122 2 $w 30 R 6 13 122 19") }

    cat = "Fading lines"
    fun fades(name: String, fade: (Float) -> Float = { 1f - it }, draw: ShapePen.() -> Unit) = add(name) { draw(); alongFade(fade) }
    fades("Thin fading line") { fill("R 0 13 $w 19") }; fades("Broad fading line", { (1f - it).pow(2.2f) }) { fill("R 0 1 $w 31") }; fades("Fading in", { it }) { fill("R 0 8 $w 24") }; fades("Fading both ways", { sin(PI.toFloat() * it) }) { fill("R 0 8 $w 24") }; fades("Bright at both ends", { abs(2f * it - 1f) }) { fill("R 0 8 $w 24") }
    fades("Two fading lines") { fill("R 0 5 $w 11 R 0 21 $w 27") }; fades("Three fading lines") { fill("R 0 3 $w 7 R 0 14 $w 18 R 0 25 $w 29") }; add("Lines fading in turn") { fade("R 0 4 $w 13", 0f, 0f, w, 0f); fade("R 0 19 $w 28", w, 0f, 0f, 0f) }
    fades("Late fade", { if (it < 0.7f) 1f else (1f - it) / 0.3f }) { fill("R 0 8 $w 24") }; fades("Breathing line", { 0.55f + 0.45f * cos(tau * 3f * it) }) { fill("R 0 9 $w 23") }; fades("Fading in steps", { 1f - floor(it * 5.99f) / 6f }) { fill("R 0 6 $w 26") }
    fades("Fading dashes") { each(6) { fill("R -7 -5 7 5") } }; fades("Fading uprights") { each(12) { fill("R -2 -14 2 14") } }; fades("Fading squares") { each(6) { fill("R -8 -8 8 8") } }; fades("Fading rings") { each(5) { line("O 0 0 9.5", 3.5f) } }; fades("Fading diamonds") { each(5) { fill("M -12 0 L 0 -13 12 0 0 13 Z") } }; fades("Fading triangles") { each(6) { fill("M -10 0 L 9 -13 9 13 Z") } }
    fades("Fading wave") { wave(3, 9f, 5f) }; fades("Fading zigzag") { steps(5, 4.5f, 0f, -10f, 0.5f, 10f) }; fades("Fading angles") { each(6) { line("M 5 -11 L -6 0 5 11", 4.5f) } }; fades("Fading slants") { each(9) { line("M -6 13 L 6 -13", 4f) } }; fades("Fading ladder") { fill("R 0 3 $w 6 R 0 26 $w 29"); each(8) { fill("R -1.5 -10 1.5 10") } }
    add("Fading halftone") { for (i in 0 until 16) for (j in 0 until 4) { val r = 4.2f * (1f - i / 16f); fill("O ${4 + i * 8 } ${4 + j * 8} $r") } }; add("Bars that shrink") { for (i in 0 until 13) { val q = 15f * (1f - i / 13f); fill("R ${i * 10} ${mid - q} ${i * 10 + 5.5f} ${mid + q}") } }; add("Gaps that grow") { var x = 0f; for (i in 0 until 8) { val b = 20f - i * 2.4f; fill("R $x 8 ${x + b} 24"); x += b + 1.5f + i * 0.9f } }

    cat = "Dash patterns"
    row("Short dashes", 8, "R -4.5 -3 4.5 3"); row("Heavy dashes", 4, "R -12 -9 12 9"); row("Round dashes", 5, "B -10 -5 10 5 5"); row("Tight dashes", 8, "R -7 -6 7 6"); row("Hair dashes", 6, "R -7 -1.2 7 1.2")
    row("Long and short dashes", 3, "R -20 -4 4 4 R 10 -4 16 4"); row("Long and two short", 2, "R -30 -4 0 4 R 7 -4 13 4 R 20 -4 26 4"); row("Dashes in pairs", 4, "R -11 -5 -2 5 R 2 -5 11 5"); row("Dashes in threes", 2, "R -26 -5 -14 5 R -10 -5 2 5 R 6 -5 18 5")
    add("Dashes growing") { var x = 2f; for (i in 0 until 6) { val b = 6f + i * 4.4f; fill("R $x 11 ${x + b} 21"); x += b + 4f } }; row("Two rows of dashes", 6, "R -7 -11 7 -4 R -7 4 7 11"); row("Staggered dashes", 4, "R -15 -11 -1 -3 R 1 3 15 11"); row("Three staggered rows", 4, "R -15 -14 1 -7 R -7 -3.5 9 3.5 R 0 7 16 14")
    add("Dashes between lines") { fill("R 0 2 $w 5 R 0 27 $w 30"); each(6) { fill("R -7 -4 7 4") } }; add("Dashes beside a line") { fill("R 0 5 $w 12"); each(6) { fill("R -7 3 7 9") } }; row("Slim slants", 10, "M -6 9 L 2 -9 6 -9 -2 9 Z"); row("Broad slants", 4, "M -18 13 L 0 -13 18 -13 0 13 Z"); row("Pointed dashes", 5, "M -12 0 L -6 -6 6 -6 12 0 6 6 -6 6 Z"); row("Lens dashes", 5, "M -12 0 Q 0 -13 12 0 Q 0 13 -12 0 Z")
    add("Bright and dim dashes") { each(8) { fill("R -8.1 -6 8.1 6", a = if (it % 2 == 0) 1f else 0.35f) } }; add("Line with nicks") { each(4) { fill("R -14.7 -10 14.7 10") } }; add("Slant-cut line") { each(4) { fill("M -18 9 L -9 -9 18 -9 9 9 Z") } }; row("Hollow dashes", 4, "R -13 -8 13 8 R -9 -4 9 4"); row("Notched dashes", 5, "M -12 -9 L 5 -9 12 0 5 9 -12 9 -5 0 Z"); add("Line through dashes") { fill("R 0 14.5 $w 17.5"); each(5) { fill("R -8 -7 8 7") } }

    cat = "Dot patterns"
    row("Tiny dots", 16, "O 0 0 1.5"); row("Bold dots", 4, "O 0 0 13"); row("Touching dots", 8, "O 0 0 8.8"); add("Overlapping dots") { each(8) { fill("O 0 0 13", a = 0.4f) } }; row("Dots in pairs", 4, "O -6 0 5 O 6 0 5"); row("Dots in threes", 3, "O -11 0 4.5 O 0 0 4.5 O 11 0 4.5"); row("One big two small", 3, "O -10 0 9 O 5 0 3 O 14 0 3")
    add("Dots on a line") { fill("R 0 14.5 $w 17.5"); each(5) { fill("O 0 0 7") } }; add("Dots over a line") { fill("R 0 23 $w 28"); each(8) { fill("O 0 -5 4.5") } }; add("Dots between lines") { fill("R 0 1 $w 4 R 0 28 $w 31"); each(8) { fill("O 0 0 5") } }; row("Three rows of dots", 12, "O 0 -10 3.4 O 0 0 3.4 O 0 10 3.4"); add("Dots in brick rows") { each(8) { fill("O -4 -11 3 O 4 -3.7 3 O -4 3.7 3 O 4 11 3") } }
    add("Dots along a wave") { for (i in 0 until 24) fill("O ${(i + 0.5f) * w / 24} ${mid + 10f * sin(tau * 2f * (i + 0.5f) / 24)} 2.8") }; add("Dots in zigzag") { for (i in 0 until 16) { val q = i % 8; fill("O ${(i + 0.5f) * 8} ${mid - 11f + 5.5f * (if (q <= 4) q else 8 - q)} 3.2") } }; add("Dots swelling") { each(16) { fill("O 0 0 ${1.4f + 5.6f * abs(sin(PI.toFloat() * (it + 0.5f) / 8f))}") } }
    row("Half dots up", 6, arc(9.5f, 180f, 180f, 0f, 5f) + " Z"); row("Half dots facing", 6, arc(9f, 180f, 180f, 0f, -2.5f) + " Z " + arc(9f, 0f, 180f, 0f, 2.5f) + " Z"); lineRow("Small rings", 9, 2.4f, "O 0 0 4.8"); lineRow("Touching rings", 5, 3f, "O 0 0 11.3"); add("Rings and dots") { each(4) { line("O -7 0 8", 3f); fill("O 9 0 4") } }; add("Rings with a dot") { each(5) { line("O 0 0 10", 2.6f); fill("O 0 0 4") } }
    row("Dots cut from a band", 8, "R -8.8 -11 8.8 11 O 0 0 5"); add("Bright and dim dots") { each(8) { fill("O 0 0 6.5", a = if (it % 2 == 0) 1f else 0.35f) } }; row("Dot crosses", 5, "O 0 -8 3.6 O 0 8 3.6 O -8 0 3.6 O 8 0 3.6 O 0 0 3.6"); add("Halftone band") { for (j in 0 until 6) { val q = 4f - 0.62f * j; for (i in -1..16) fill("O ${i * 8 + if (j % 2 == 0) 2f else 6f} ${3 + j * 5.2f} ${q * 0.72f}") } }

    cat = "Wave patterns"
    add("Low wave") { wave(3, 4f, 5f) }; add("Tight wave") { wave(10, 8f, 2.8f) }; add("Broad wave") { wave(2, 6f, 14f) }; add("Thin tall wave") { wave(3, 14f, 2.2f) }; add("Long wave") { wave(1, 11f, 5f) }
    add("Wave pair") { wave(3, 5f, 3.5f, y = 10f); wave(3, 5f, 3.5f, y = 22f) }; add("Mirrored waves") { wave(3, 5f, 3.5f, y = 9f); wave(3, 5f, 3.5f, 0.5f, y = 23f) }; add("Crossing waves") { wave(4, 10f, 2.6f); wave(4, 10f, 2.6f, 0.5f) }; add("Four fine waves") { for (k in 0..3) wave(4, 3f, 1.9f, y = 5f + 7.3f * k) }; add("Wave on a line") { fill("R 0 14.7 $w 17.3"); wave(4, 11f, 2.8f) }; add("Wave between lines") { fill("R 0 1 $w 4 R 0 28 $w 31"); wave(4, 7f, 3f) }
    fun hill(n: Int, amp: Float, base: Float, y: Float) = StringBuilder("M 0 $base").apply { for (i in 0..128) append(" $i ${y - amp * sin(tau * n * i / 128f)}") }.append(" $w $base Z").toString()
    add("Filled wave") { fill(hill(3, 8f, 30f, 15f)) }; add("Filled wave both sides") { fill(ribbon { 8f + 5f * sin(tau * 4f * it) }) }; add("Bulging band") { fill(ribbon { 1.5f + 12f * abs(sin(tau * 2f * it)) }) }; add("Beating wave") { run(2.6f) { mid + 13f * sin(tau * it).pow(2) * sin(tau * 10f * it) } }
    add("Wave of dashes") { for (i in 0 until 16) line("M" + (0..4).joinToString("") { k -> val u = (i + 0.15f + 0.55f * k / 4f) / 16f; " ${u * w} ${mid + 9f * sin(tau * 2f * u)}" }, 4f) }; add("Wave of uprights") { for (i in 0 until 32) { val y = mid + 7f * sin(tau * 2f * (i + 0.5f) / 32f); fill("R ${i * 4 + 0.9f} ${y - 7f} ${i * 4 + 3.1f} ${y + 7f}") } }; add("Sound bars") { for (i in 0 until 16) { val q = 2f + 12f * abs(sin(tau * (i + 0.5f) / 16f) * cos(tau * 3f * (i + 0.5f) / 16f + 0.4f)); fill("B ${i * 8 + 1.8f} ${mid - q} ${i * 8 + 6.2f} ${mid + q} 2.2") } }
    lineRow("Scallops up", 6, 3f, arc(10.6f, 180f, 180f, 0f, 5f)); add("Scallops both ways") { each(6) { line(arc(10.6f, 180f, 180f, 0f, -2.5f), 3f); line(arc(10.6f, 0f, 180f, 0f, 2.5f), 3f) } }; row("Filled scallops", 6, "R -11.6 5 11.6 12 " + arc(10.6f, 180f, 180f, 0f, 5f) + " Z"); lineRow("Nested arches", 4, 2.6f, arc(14.5f, 180f, 180f, 0f, 9f) + " " + arc(9.5f, 180f, 180f, 0f, 9f) + " " + arc(4.5f, 180f, 180f, 0f, 9f))
    add("Rounded steps") { run(4f) { u -> mid + 9f * (sin(tau * 3f * u) * 4f).coerceIn(-1f, 1f) } }; add("Leaning wave") { line(curve(300) { f -> val t = f * 5f * tau - tau; (t / tau * w / 3f + 10f * sin(t)) to mid + 9f * cos(t) }, 3.4f) }; add("Wave with an echo") { for (k in 0..3) wave(2, 9f, 3.6f, -0.07f * k, 1f - 0.25f * k) }

    cat = "Zigzags & steps"
    add("Fine zigzag") { steps(12, 2.4f, 0f, -6f, 0.5f, 6f) }; add("Bold zigzag") { steps(4, 9f, 0f, -8f, 0.5f, 8f) }; add("Two zigzags") { steps(6, 3f, 0f, -4f, 0.5f, 4f, dy = -8f); steps(6, 3f, 0f, -4f, 0.5f, 4f, dy = 8f) }; add("Crossing zigzags") { steps(5, 2.8f, 0f, -11f, 0.5f, 11f); steps(5, 2.8f, 0f, 11f, 0.5f, -11f) }; add("Three zigzags") { for (k in -1..1) steps(8, 2.2f, 0f, -3.5f, 0.5f, 3.5f, dy = k * 10f) }
    add("Zigzag on a line") { fill("R 0 14.7 $w 17.3"); steps(6, 2.8f, 0f, -12f, 0.5f, 12f) }; add("Zigzag between lines") { fill("R 0 1 $w 4 R 0 28 $w 31"); steps(6, 2.8f, 0f, -9f, 0.5f, 9f) }; add("Zigzag with dots") { steps(4, 3f, 0f, -10f, 0.5f, 10f); each(4) { fill("O 0 -9 3.6 O 16 9 3.6") } }; add("Zigzag with an echo") { for (k in 0..2) steps(4, 3.4f, 0.08f * k, -10f, 0.5f + 0.08f * k, 10f, a = 1f - 0.33f * k) }
    row("Filled zigzag", 6, "M -11.6 13 L -11.6 8 0 -12 11.6 8 11.6 13 Z"); row("Pinched band", 6, "M -11.6 -13 L 0 -4 11.6 -13 11.6 13 0 4 -11.6 13 Z"); add("Saw line") { steps(6, 3.2f, 0f, 10f, 0.96f, -10f, 0.97f, 10f) }; row("Leaning teeth", 8, "M -8 12 L 8 12 8 -12 Q 4 4 -8 8 Z"); row("Teeth on both sides", 8, "M -8.8 -4 L 0 -14 8.8 -4 8.8 4 0 14 -8.8 4 Z")
    add("Big and small zigzag") { steps(3, 3.4f, 0f, 9f, 0.3f, -13f, 0.6f, 9f, 0.8f, -2f) }; add("Zigzag with flats") { steps(4, 3.6f, 0f, 9f, 0.2f, 9f, 0.5f, -9f, 0.7f, -9f) }; add("Trapezoid line") { steps(4, 4f, 0.05f, 9f, 0.25f, -9f, 0.55f, -9f, 0.75f, 9f) }; add("Peaks on a line") { steps(4, 3.2f, 0f, 8f, 0.35f, 8f, 0.5f, -12f, 0.65f, 8f) }
    add("Fine steps") { steps(8, 2.8f, 0f, 6f, 0.5f, 6f, 0.5f, -6f, 1f, -6f) }; row("Battlements", 5, "R -13.6 2 13.6 12 R -7 -12 7 2"); row("Battlements both sides", 5, "R -13.6 -5 13.6 5 R -7 -14 7 -5 R -7 5 7 14"); add("Stairs up and down") { steps(2, 3.4f, 0f, 12f, 0.125f, 12f, 0.125f, 4f, 0.25f, 4f, 0.25f, -4f, 0.375f, -4f, 0.375f, -12f, 0.625f, -12f, 0.625f, -4f, 0.75f, -4f, 0.75f, 4f, 0.875f, 4f, 0.875f, 12f) }
    add("Meander") { steps(4, 2.8f, 0f, 12f, 0f, -12f, 0.8f, -12f, 0.8f, 5f, 0.35f, 5f, 0.35f, -3f, 0.55f, -3f, 0.55f, -3f, 0.35f, -3f, 0.35f, 5f, 0.8f, 5f, 0.8f, 12f, 1f, 12f) }; add("Two step lines") { steps(5, 2.8f, 0f, 3f, 0.5f, 3f, 0.5f, -3f, 1f, -3f, dy = -8f); steps(5, 2.8f, 0f, 3f, 0.5f, 3f, 0.5f, -3f, 1f, -3f, dy = 8f) }; add("Lightning steps") { steps(3, 3.4f, 0f, 2f, 0.4f, -12f, 0.32f, 3f, 0.72f, -4f, 0.62f, 12f) }

    cat = "Rows of shapes"
    row("Big squares", 5, "R -10 -10 10 10"); row("Slim diamonds", 10, "M 0 -14 L 5 0 0 14 -5 0 Z"); row("Long diamonds", 4, "M -16 0 L 0 -8 16 0 0 8 Z"); rowTurn("Triangles up and down", 6, "M -9 10 L 0 -10 9 10 Z", "M -9 -10 L 0 10 9 -10 Z"); row("Triangles lying", 6, "M -9 -11 L 9 0 -9 11 Z"); row("Triangles facing", 5, "M -9 -14 L 9 -14 0 -2 Z M -9 14 L 9 14 0 2 Z")
    row("Pentagon row", 5, ngon(5, 12.5f)); row("Hexagon row", 5, ngon(6, 12.5f, 0f)); row("Octagon row", 5, ngon(8, 12f, 22.5f)); row("Half discs lying", 6, arc(11f, -90f, 180f, -5f) + " Z"); rowTurn("Half discs in turn", 6, arc(10f, 180f, 180f, 0f, 1f) + " Z", arc(10f, 0f, 180f, 0f, -1f) + " Z"); row("Quarter discs", 5, "M -10 10 L" + arc(20f, -90f, 90f, -10f, 10f).drop(1) + " Z"); row("Upright lenses", 8, "M 0 -14 Q 11 0 0 14 Q -11 0 0 -14 Z")
    row("Plus signs", 5, "M -4 -12 L 4 -12 4 -4 12 -4 12 4 4 4 4 12 -4 12 -4 4 -12 4 -12 -4 -4 -4 Z"); lineRow("X signs", 5, 5.5f, "M -8 -8 L 8 8 M 8 -8 L -8 8", false); row("Four-point stars row", 5, nstar(4, 14f, 4.5f)); row("Six-point stars row", 5, nstar(6, 13f, 6.5f)); row("Squares and dots", 4, "R -14 -8 2 8 O 9.5 0 4"); row("Diamonds and dots", 4, "M -15 0 L -5 -12 5 0 -5 12 Z O 11 0 3.6"); row("Big and small squares", 4, "R -15 -10 5 10 R 8 -3.5 15 3.5"); row("Big and small diamonds", 4, "M -16 0 L -5 -13 6 0 -5 13 Z M 6 0 L 11 -6 16 0 11 6 Z")
    row("Bow ties row", 4, "M -14 -11 L 14 11 14 -11 -14 11 Z"); row("Hourglass row", 6, "M -8 -12 L 8 -12 -8 12 8 12 Z"); row("Slanted capsules", 6, "M -8.5 8 L 3.5 -10 Q 8 -13 9 -8 L -3.5 10 Q -8 13 -9 8 Z"); row("Corner pieces", 5, "M -9 -11 L -2 -11 -2 4 10 4 10 11 -9 11 Z")

    cat = "Rows of outlines"
    lineRow("Square outlines", 5, 3f, "R -9 -9 9 9", false); lineRow("Diamond outlines", 5, 2.8f, "M -11 0 L 0 -12 11 0 0 12 Z"); lineRow("Triangle outlines", 5, 2.8f, "M -10 10 L 0 -11 10 10 Z"); lineRow("Hexagon outlines", 5, 2.8f, ngon(6, 11.5f, 0f)); lineRow("Nested squares", 4, 2.4f, "R -13 -13 13 13 R -8 -8 8 8 R -3 -3 3 3", false); lineRow("Nested diamonds", 4, 2.2f, "M -14 0 L 0 -14 14 0 0 14 Z M -8 0 L 0 -8 8 0 0 8 Z"); lineRow("Nested rings", 4, 2.2f, "O 0 0 13.5 O 0 0 8.5 O 0 0 3.5")
    lineRow("Linked squares", 5, 2.6f, "R -16 -9 16 9", false); lineRow("Linked diamonds", 5, 2.6f, "M -17 0 L 0 -13 17 0 0 13 Z"); lineRow("Linked rings", 6, 2.6f, "O 0 0 13"); add("Squares with dots") { each(5) { line("R -10 -10 10 10", 2.6f, round = false); fill("O 0 0 4") } }; add("Diamonds with dots") { each(5) { line("M -12 0 L 0 -13 12 0 0 13 Z", 2.4f); fill("O 0 0 3.6") } }; lineRow("Rings with a cross", 5, 2.4f, "O 0 0 11 M -11 0 L 11 0 M 0 -11 L 0 11")
    fun strung(name: String, n: Int, d: String, x: Float) = lineRow(name, n, 2.8f, "$d M ${-w / n / 2f - 0.2f} 0 L ${-x} 0 M $x 0 L ${w / n / 2f + 0.2f} 0")
    strung("Squares on a line", 4, "R -9 -9 9 9", 9f); strung("Rings on a line", 4, "O 0 0 10", 10f); strung("Diamonds on a line", 4, "M -11 0 L 0 -11 11 0 0 11 Z", 11f)
    lineRow("Triangle strip", 5, 2.6f, "M -12.8 12 L 0 -12 12.8 12 -12.8 12 M 0 -12 L 25.6 -12"); lineRow("Crossed girder", 5, 2.4f, "M -12.8 -13 L 12.8 13 M 12.8 -13 L -12.8 13 M -12.8 -13 L -12.8 13 M -13 -13 L 13 -13 M -13 13 L 13 13"); lineRow("Ovals", 4, 3f, "E 0 0 13.5 8"); lineRow("Overlapping ovals", 8, 2.2f, "E 0 0 12 13"); lineRow("Capsule outlines", 3, 3f, "B -18 -8 18 8 8"); lineRow("Angle brackets", 4, 3.2f, "M -3 -12 L -12 0 -3 12 M 3 -12 L 12 0 3 12"); lineRow("Square brackets", 4, 3.2f, "M -5 -11 L -11 -11 -11 11 -5 11 M 5 -11 L 11 -11 11 11 5 11", false); lineRow("Round brackets", 5, 3.2f, "M -4 -12 Q -13 0 -4 12 M 4 -12 Q 13 0 4 12"); lineRow("Star outlines", 4, 2.4f, nstar(5, 13.5f, 6f))

    cat = "Hatches & nets"
    row("Fine uprights", 32, "R -0.9 -14 0.9 14"); row("Bold uprights", 8, "R -4 -14 4 14"); row("Thick and thin uprights", 6, "R -8 -14 -1 14 R 4 -14 6 14"); row("Uprights in pairs", 6, "R -6 -14 -2.5 14 R 2.5 -14 6 14"); rowTurn("Long and short uprights", 16, "R -1.5 -14 1.5 14", "R -1.5 -6 1.5 6")
    lineRow("Fine slants", 20, 1.7f, "M -7 14 L 7 -14", false); lineRow("Bold slants", 6, 6.5f, "M -9 13 L 9 -13", false); lineRow("Crossed slants", 10, 1.9f, "M -7 14 L 7 -14 M -7 -14 L 7 14", false); lineRow("Leaning back", 8, 4f, "M 8 13 L -8 -13", false)
    lineRow("Square net", 8, 2f, "M 0 -16 L 0 16 M -8.2 -12 L 8.2 -12 M -8.2 0 L 8.2 0 M -8.2 12 L 8.2 12", false); lineRow("Diamond net", 8, 1.9f, "M -8 -16 L 8 0 -8 16 M 8 -16 L -8 0 8 16", false); lineRow("Triangle net", 8, 1.8f, "M -8.2 -14 L 8.2 -14 M -8.2 0 L 8.2 0 M -8.2 14 L 8.2 14 M -8 -14 L 0 0 -8 14 M 8 -14 L 0 0 8 14", false); lineRow("Honeycomb net", 5, 2.2f, "M -12.8 -7.4 L 0 -14.8 12.8 -7.4 12.8 7.4 0 14.8 -12.8 7.4 -12.8 -7.4", true)
    lineRow("Brick lines", 4, 2.2f, "M -16.2 -14 L 16.2 -14 M -16.2 -4.7 L 16.2 -4.7 M -16.2 4.7 L 16.2 4.7 M -16.2 14 L 16.2 14 M -8 -14 L -8 -4.7 M 8 -4.7 L 8 4.7 M -8 4.7 L -8 14", false); row("Solid bricks", 4, "R -15 -14 15 -6 R -16.2 -4 -1 4 R 1 -4 16.2 4 R -15 6 15 14"); lineRow("Herringbone", 8, 3.6f, "M -8 -2 L 0 -13 M 0 -2 L 8 -13 M -8 2 L 0 13 M 0 2 L 8 13", false); lineRow("Fine herringbone", 12, 2.2f, "M -5 -14 L 5 -5 -5 4 5 13", false)
    add("Basket weave") { each(8) { if (it % 2 == 0) fill("R -7 -13.5 7 -9.5 R -7 -7.5 7 -3.5 R -6.5 1.5 -2.5 14 R 2.5 1.5 6.5 14") else fill("R -6.5 -14 -2.5 -1.5 R 2.5 -14 6.5 -1.5 R -7 3.5 7 7.5 R -7 9.5 7 13.5") } }; lineRow("Angle hatch", 10, 3f, "M -5 -14 L 5 0 -5 14"); add("Tall checkers") { for (i in 0 until 16) fill("R ${i * 8} ${if (i % 2 == 0) 2 else 16} ${i * 8 + 8} ${if (i % 2 == 0) 16 else 30}") }; row("Slanted checkers", 8, "M -8 -15 L 0 -7.5 8 -15 Z M -8 0 L 0 -7.5 8 0 0 7.5 Z M -8 15 L 0 7.5 8 15 Z")
    row("Rows of plus signs", 8, "R -4.5 -9 4.5 -7 R -1 -12.5 1 -3.5 R -4.5 7 4.5 9 R -1 3.5 1 12.5"); add("Slants between lines") { fill("R 0 1 $w 4 R 0 28 $w 31"); each(10) { line("M -5 9.5 L 5 -9.5", 2.4f) } }; add("Uprights in waves") { each(32) { val q = 5f + 9f * abs(sin(tau * (it + 0.5f) / 32f)); fill("R -1 ${-q} 1 $q") } }; add("Uprights fading outward") { each(12) { fade("R -2.4 -16 2.4 0", 0f, -16f, 0f, 0f, 0f, 1f); fade("R -2.4 0 2.4 16", 0f, 0f, 0f, 16f, 1f, 0f) } }

    cat = "Edged lines"
    row("Toothed on one side", 8, "R -8.8 -2 8.8 12 R -4 -11 4 -2"); row("Bumps on one side", 6, "R -11.6 2 11.6 13 " + arc(10f, 180f, 180f, 0f, 2f) + " Z"); row("Bumps on both sides", 6, "R -11.6 -4 11.6 4 " + arc(9.5f, 180f, 180f, 0f, -4f) + " Z " + arc(9.5f, 0f, 180f, 0f, 4f) + " Z"); row("Comb", 12, "R -6.2 8 6.2 14 R -1.7 -14 1.7 8"); row("Two-sided comb", 12, "R -6.2 -3 6.2 3 R -1.5 -14 1.5 -3 R -1.5 3 1.5 14"); rowTurn("Comb in turn", 12, "R -6.2 -2 6.2 2 R -1.6 -14 1.6 -2", "R -6.2 -2 6.2 2 R -1.6 2 1.6 14"); row("Fringe", 16, "R -4.8 -12 4.8 -5 R -2 -5 1.6 13")
    add("Line with dots along it") { fill("R 0 12 $w 28"); each(8) { fill("O 0 -10 3.4") } }; add("Dots on both sides") { fill("R 0 10 $w 22"); each(10) { fill("O 0 -11.5 2.8 O 0 11.5 2.8") } }; add("Wavy on one side") { fill(hill(6, 4f, 29f, 9f)) }; add("Wavy on both sides") { fill(ribbon { 10.5f + 3.5f * sin(tau * 8f * it) }) }; row("Spikes on one side", 8, "R -8.8 6 8.8 13 M -7 6 L 0 -14 7 6 Z"); row("Spikes on both sides", 8, "R -8.8 -2.5 8.8 2.5 M -6 -2.5 L 0 -15 6 -2.5 Z M -6 2.5 L 0 15 6 2.5 Z")
    row("Band with round holes", 6, "R -11.6 -13 11.6 13 O 0 0 7"); row("Band with square holes", 6, "R -11.6 -11 11.6 11 R -5 -5 5 5"); row("Band with diamond holes", 6, "R -11.6 -13 11.6 13 M -8 0 L 0 -9 8 0 0 9 Z"); row("Band with slots", 4, "R -16.8 -9 16.8 9 B -10 -3 10 3 3"); row("Band with slanted slots", 8, "R -8.8 -12 8.8 12 M -6 7 L 1 -7 6 -7 -1 7 Z"); row("Band with triangle holes", 6, "R -11.6 -13 11.6 13 M -8 8 L 0 -8 8 8 Z"); row("Band with a dashed middle", 6, "R -11.6 -12 11.6 12 R -6 -2 6 2")
    add("Stamp edge") { each(8) { fill(path("R -8.8 -13 8.8 13"), path("O 0 -13 4.6 O 0 13 4.6")) } }; add("Bites on one side") { each(6) { fill(path("R -11.6 -11 11.6 11"), path("O 0 -11 8")) } }; row("Notches cut in", 6, "M -11.6 -13 L -6 -13 0 -4 6 -13 11.6 -13 11.6 13 6 13 0 4 -6 13 -11.6 13 Z"); add("Band with cross cuts") { each(6) { fill(path("R -11.6 -12 11.6 12"), lines("M -5 -5 L 5 5 M 5 -5 L -5 5", 3f)) } }; row("Shingled band", 6, "M -11.6 -12 L 6 -12 11.6 0 6 12 -11.6 12 -6 0 Z")

    cat = "Loops & coils"
    /** Loops along the line: how wide they swing back ([back]) and how high ([up]). */
    fun ShapePen.loops(n: Int, back: Float, up: Float, wide: Float, y: Float = mid, a: Float = 1f, ph: Float = 0f) = line(curve((n + 2) * 40) { f -> val t = (f * (n + 2) - 1f); (t * w / n - back * sin(tau * (t + ph))) to y - up * cos(tau * (t + ph)) }, wide, a)
    add("Tall loops") { loops(5, 11f, 13f, 2.6f) }; add("Tight loops") { loops(10, 6.5f, 9f, 2.2f) }; add("Wide loops") { loops(3, 17f, 9f, 3.2f) }; add("Coil") { loops(14, 8f, 13f, 1.8f) }; add("Loops and line") { fill("R 0 26.5 $w 29.5"); loops(6, 8.5f, 9.5f, 2.4f, 14f) }; add("Two rows of loops") { loops(8, 6f, 5.5f, 2f, 8f); loops(8, 6f, 5.5f, 2f, 24f) }
    add("Loops above and below") { line(curve(420) { f -> val t = f * 6f - 1f; val a = tau * t; (t * w / 4f - 9f * sin(2f * a)) to mid - 13f * sin(a) }, 2.4f) }; add("Big and small loops") { line(curve(420) { f -> val t = f * 6f - 1f; val r = if (Math.floorMod(floor(t).toInt(), 2) == 0) 12f else 6.5f; val a = tau * t; (t * w / 4f - r * sin(a)) to 28f - r * (1f - cos(a)) }, 2.6f) }
    lineRow("Overlapping circles", 8, 2f, "O 0 0 14"); lineRow("Three-deep circles", 12, 1.6f, "O 0 0 14.5"); lineRow("Overlapping arches", 8, 2.2f, arc(15f, 180f, 180f, 0f, 9f)); lineRow("Eights", 3, 3f, "M 0 0 C 8 -18 20 -14 20 0 C 20 14 8 18 0 0 C -8 -18 -20 -14 -20 0 C -20 14 -8 18 0 0")
    add("Fine double helix") { wave(3, 12f, 2f); wave(3, 12f, 2f, 0.5f) ; each(24) { val q = 12f * sin(tau * 3f * (it + 0.5f) / 24f); line("M 0 ${-q} L 0 $q", 1.2f, 0.55f) } }; add("Three strands") { for (k in 0..2) wave(2, 11f, 3f, k / 3f) }; add("Turning ribbon") { for (i in 0 until 128) { val q = tau * 2f * i / 128f; val y0 = 12f * sin(q); val y1 = 12f * sin(q + 1.9f); fill("R $i ${mid + minOf(y0, y1)} ${i + 1.1f} ${mid + maxOf(y0, y1)}", a = if (y0 < y1) 1f else 0.45f) } }
    add("Spirals in a row") { each(4) { line(spiral(1f, 13f, 2.2f), 2.6f) } }; add("Spirals in turn") { each(4) { line(spiral(1f, 12f, if (it % 2 == 0) 1.7f else -1.7f), 3f) } }; lineRow("S curves", 5, 3.4f, "M 8 -11 C -14 -14 -10 0 0 0 C 10 0 14 14 -8 11"); lineRow("C curves", 6, 3.4f, arc(9.5f, 50f, 260f)); add("C curves in turn") { each(6) { line(arc(9.5f, if (it % 2 == 0) 40f else 220f, 280f), 3f) } }
    add("Half circles joined") { each(6) { if (it % 2 == 0) line(arc(10.7f, 180f, 180f), 3.6f) else line(arc(10.7f, 0f, 180f), 3.6f) } }; add("Curls") { each(4) { line("M -18 11 Q 2 12 6 -1 C 8 -13 -8 -14 -8 -4 C -8 3 1 3 1 -3", 2.8f); line("M -18 11 L 18 11", 2.8f) } }; add("Circles growing") { for (i in 0 until 6) line("O ${10 + i * 20.5f} 16 ${2.6f + i * 2.1f}", 2.6f) }; add("Round meander") { line(curve(420) { f -> val t = f * 6f * tau - tau; (t / tau * w / 4f - 13f * sin(2f * t) * 0.62f) to mid + 12f * cos(t) }, 3f) }; add("Circles cut in half") { each(5) { fill(arc(12f, 180f, 180f, 0f, 0f) + " Z", a = 1f); line(arc(11f, 0f, 180f), 2f) } }

    check(out.size == 300) { "${out.size} lines: " + out.groupBy { it.cat }.map { "${it.key} ${it.value.size}" } }
    return out
}
