package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.RectF
import android.util.LruCache
import com.subspace.stickerlab.anim.SoftField.TAU2
import com.subspace.stickerlab.anim.SoftField.ang
import com.subspace.stickerlab.anim.SoftField.box
import com.subspace.stickerlab.anim.SoftField.cloud
import com.subspace.stickerlab.anim.SoftField.fr
import com.subspace.stickerlab.anim.SoftField.gl
import com.subspace.stickerlab.anim.SoftField.gon
import com.subspace.stickerlab.anim.SoftField.light
import com.subspace.stickerlab.anim.SoftField.noise
import com.subspace.stickerlab.anim.SoftField.sm
import com.subspace.stickerlab.anim.SoftField.star
import com.subspace.stickerlab.anim.SoftField.threads
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** The pictures of the smooth shapes, as they are used (each is worked out once while it is among the last ones). */
private val softPictures = LruCache<String, Bitmap>(40)

/** A shape whose strength is worked out for each pixel by [f] (x and y of -1.05..1.05). */
internal fun softShape(name: String, cat: String, f: (Float, Float) -> Float): ParticleShapes.Def {
    val e = 1.05f
    return ParticleShapes.Def(name, cat, e, e) { c, p, r ->
        val b = softPictures.get(name) ?: SoftField.picture(176, e, f).also { softPictures.put(name, it) }
        val was = p.isFilterBitmap; p.isFilterBitmap = true; c.drawBitmap(b, null, RectF(-r * e, -r * e, r * e, r * e), p); p.isFilterBitmap = was
    }
}

/** Two hundred smooth ones for [ParticleShapes], with falloffs, shades and fine details: the same rules (never reorder or remove one). 1 = the radius. */
internal fun softParticleShapes(): List<ParticleShapes.Def> {
    val out = ArrayList<ParticleShapes.Def>()
    var cat = ""
    fun add(name: String, f: (Float, Float) -> Float) { out += softShape(name, cat, f) }

    val forms = listOf<Pair<String, (Float, Float) -> Float>>(
        "square" to { x, y -> box(x, y, 0.72f, 0.72f, 0.08f) }, "triangle" to { x, y -> gon(x, y - 0.14f, 3, 0.94f) }, "diamond" to { x, y -> gon(x, y, 4, 0.88f) }, "hexagon" to { x, y -> gon(x, y, 6, 0.82f) },
        "star" to { x, y -> star(x, y - 0.04f, 5, 0.94f, 0.44f) }, "four-point star" to { x, y -> star(x, y, 4, 0.96f, 0.3f) }, "plus" to { x, y -> min(box(x, y, 0.27f, 0.82f, 0.08f), box(x, y, 0.82f, 0.27f, 0.08f)) }, "crescent" to { x, y -> max(hypot(x, y) - 0.82f, 0.68f - hypot(x - 0.4f, y + 0.12f)) },
        "drop" to { x, y -> val t = ((y + 0.86f) / 1.2f).coerceIn(0f, 1f); hypot(x, y + 0.86f - 1.2f * t) - 0.5f * t }, "blossom" to { x, y -> (hypot(x, y) - 0.66f - 0.17f * cos(5f * (ang(x, y) + TAU2 / 4f))) * 0.8f }, "ring" to { x, y -> abs(hypot(x, y) - 0.63f) - 0.2f }, "capsule" to { x, y -> box(x, y, 0.88f, 0.36f, 0.36f) },
    )
    fun style(name: String, f: (d: (Float, Float) -> Float, x: Float, y: Float) -> Float) { for ((n, d) in forms) add("$name $n") { x, y -> f(d, x, y) } }
    fun inside(d: Float) = sm(0.012f, -0.012f, d)

    cat = "Misty shapes"; style("Misty") { d, x, y -> sm(0.12f, -0.3f, d(x, y)).pow(1.25f) }
    cat = "Bevelled shapes"; style("Bevelled") { d, x, y ->
        val q = d(x, y); val nx = (d(x + 0.02f, y) - q) / 0.02f; val ny = (d(x, y + 0.02f) - q) / 0.02f
        inside(q) * (0.5f + (-0.35f * nx - 0.42f * ny) * sm(-0.2f, -0.12f, q) + 0.1f * sm(0.5f, -0.6f, y))
    }
    cat = "Edge-lit shapes"; style("Edge-lit") { d, x, y -> val q = d(x, y); if (q > 0f) 0.8f * exp(-q / 0.045f) else 0.06f + 0.94f * exp(q / 0.1f) }
    cat = "Haloed shapes"; style("Haloed") { d, x, y -> val q = d(x * 1.45f, y * 1.45f) / 1.45f; max(inside(q), 0.55f * exp(-max(q, 0f) / 0.13f) * sm(1.03f, 0.6f, hypot(x, y))) }
    cat = "Contoured shapes"; style("Contoured") { d, x, y -> val q = d(x, y); val w = 0.5f + 0.5f * cos(q * 52f); inside(q) * w.pow(1.6f) * exp(q / 0.36f) }
    cat = "Gradient shapes"; style("Gradient") { d, x, y -> val q = d(x, y); val l = sm(0.95f, -0.85f, y); inside(q) * (l * (0.8f + 0.2f * cos(y * 62f)) + 0.35f * exp(q / 0.03f)) }
    cat = "Cushioned shapes"; style("Cushioned") { d, x, y -> val q = d(x, y); val h = sqrt((1f - (1f + (q / 0.34f).coerceIn(-1f, 0f)).pow(2)).coerceAtLeast(0f)); inside(q) * (0.22f + 0.5f * h + 0.55f * gl(hypot(x + 0.22f, y + 0.26f), 0.26f) * h) }
    cat = "Grainy shapes"; style("Grainy") { d, x, y -> val q = d(x, y); val g = noise(x * 34f + 90f, y * 34f + 40f); sm(0f, 0.22f, sm(0.04f, -0.42f, q) * 1.25f - g * 0.85f) }

    cat = "Light flares"
    /** A ray of light through the middle at [a] degrees. */
    fun ray(x: Float, y: Float, a: Float, long: Float, wide: Float): Float { val t = a / 360f * TAU2; val u = x * cos(t) + y * sin(t); val v = -x * sin(t) + y * cos(t); val f = (1f - abs(u) / long).coerceAtLeast(0f); return f * f * gl(v, wide * (0.25f + 0.75f * f)) }
    fun l(x: Float, y: Float) = hypot(x, y)
    /** One whose light is gone at the radius all around, not cut off at the edges of the picture. */
    fun lamp(name: String, f: (Float, Float) -> Float) = add(name) { x, y -> f(x, y) * sm(1.03f, 0.55f, l(x, y)) }
    lamp("Lens star of four") { x, y -> light(l(x, y), 0.13f) + ray(x, y, 0f, 1f, 0.035f) + ray(x, y, 90f, 1f, 0.035f) }
    lamp("Lens star of six") { x, y -> light(l(x, y), 0.12f) + ray(x, y, 90f, 1f, 0.03f) + ray(x, y, 30f, 1f, 0.03f) + ray(x, y, 150f, 1f, 0.03f) }
    lamp("Lens star of eight") { x, y -> light(l(x, y), 0.12f) + ray(x, y, 0f, 1f, 0.03f) + ray(x, y, 90f, 1f, 0.03f) + 0.8f * (ray(x, y, 45f, 0.65f, 0.025f) + ray(x, y, 135f, 0.65f, 0.025f)) }
    lamp("Wide lens streak") { x, y -> light(l(x, y), 0.12f) + ray(x, y, 0f, 1.04f, 0.05f) + 0.35f * ray(x, y, 0f, 1.04f, 0.16f) }
    lamp("Tall lens streak") { x, y -> light(l(x, y), 0.11f) + ray(x, y, 90f, 1.04f, 0.045f) + 0.4f * ray(x, y, 0f, 0.5f, 0.03f) }
    lamp("Three lens streaks") { x, y -> light(l(x, y), 0.08f) + ray(x, y, 0f, 1.04f, 0.03f) + 0.7f * ray(x, y - 0.28f, 0f, 0.75f, 0.025f) + 0.7f * ray(x, y + 0.28f, 0f, 0.75f, 0.025f) }
    lamp("Slanted lens star") { x, y -> light(l(x, y), 0.1f) + ray(x, y, 35f, 1.04f, 0.035f) + 0.8f * ray(x, y, 125f, 0.6f, 0.03f) }
    lamp("Many soft rays") { x, y -> val q = l(x, y); val a = ang(x, y) / TAU2; light(q, 0.14f) + sm(1f, 0.1f, q) * (noise(fr(a) * 36f, 3f, 36)).pow(3) * 1.1f }
    lamp("Broad soft rays") { x, y -> val q = l(x, y); val a = ang(x, y); light(q, 0.18f) + 0.7f * sm(1f, 0.1f, q) * (0.5f + 0.5f * cos(a * 7f)).pow(2) }
    lamp("Turning soft rays") { x, y -> val q = l(x, y); val a = ang(x, y) + q * 1.7f; light(q, 0.15f) + 0.85f * sm(1f, 0.05f, q) * (0.5f + 0.5f * cos(a * 9f)).pow(3) }
    lamp("Rays in two layers") { x, y -> val q = l(x, y); val a = ang(x, y); light(q, 0.1f) + 0.75f * sm(1f, 0f, q) * (0.5f + 0.5f * cos(a * 6f)).pow(8) + 0.6f * sm(0.62f, 0f, q) * (0.5f + 0.5f * cos(a * 18f + 1f)).pow(2) }
    lamp("Glow with a ghost ring") { x, y -> val q = l(x, y); light(q, 0.17f) + 0.45f * gl(q - 0.7f, 0.05f) + 0.12f * sm(0.8f, 0.7f, q) }
    lamp("Glow with two ghost rings") { x, y -> val q = l(x, y); light(q, 0.1f) + 0.4f * gl(q - 0.52f, 0.03f) + 0.28f * gl(q - 0.8f, 0.06f) }
    lamp("Broken ghost ring") { x, y -> val q = l(x, y); val a = ang(x, y); light(q, 0.12f) + 0.9f * gl(q - 0.74f, 0.045f) * (0.5f + 0.5f * cos(a * 3f + 0.6f)).pow(1.5f) }
    lamp("Row of lens ghosts") { x, y -> val u = (x + y) * 0.707f; val v = (y - x) * 0.707f; light(l(u + 0.66f, v), 0.1f) + 0.4f * sm(0.17f, 0.13f, l(u + 0.16f, v)) + 0.28f * sm(0.27f, 0.22f, l(u - 0.24f, v)) + 0.7f * gl(l(u - 0.68f, v) - 0.17f, 0.035f) }
    add("Six-sided light spot") { x, y -> val d = gon(x, y, 6, 0.9f); sm(0.03f, -0.03f, d) * (0.3f + 0.7f * exp(d / 0.09f)) }
    add("Five-sided light spot") { x, y -> val d = gon(x, y, 5, 0.94f); sm(0.04f, -0.05f, d) * (0.65f + 0.35f * sm(0.7f, -0.7f, x + y)) }
    add("Light spot with grain") { x, y -> val q = l(x, y); sm(0.94f, 0.88f, q) * (0.22f + 0.32f * cloud(x * 7f + 9f, y * 7f + 9f) + 0.55f * gl(q - 0.86f, 0.06f)) }
    add("Onion light spot") { x, y -> val q = l(x, y); sm(0.95f, 0.9f, q) * (0.36f + 0.22f * cos(q * 44f)) + 0.5f * gl(q - 0.88f, 0.03f) }
    lamp("Split light") { x, y -> light(l(x + 0.2f, y), 0.13f) + light(l(x - 0.2f, y), 0.13f) * 0.8f + 0.7f * ray(x, y, 0f, 1.04f, 0.03f) }
    lamp("Light behind an edge") { x, y -> val q = l(x, y); sm(0.02f, 0.1f, 0.25f - y + 0.18f * x * x) * (light(l(x, y - 0.2f), 0.24f) + 0.6f * sm(1f, 0.1f, q) * (0.5f + 0.5f * cos(ang(x, y - 0.2f) * 14f)).pow(3)) }
    add("Cone of light") { x, y -> val t = (y + 0.98f) / 1.95f; if (t <= 0f) 0f else gl(x, 0.06f + 0.5f * t) * (1f - t).pow(0.7f) * (0.8f + 0.2f * cos(x / (0.1f + 0.5f * t) * 11f)) }
    add("Two cones of light") { x, y -> val t = abs(y); gl(x, 0.05f + 0.42f * t) * sm(1f, 0f, t) }
    add("Curtain of light") { x, y -> val u = x * 5f + 0.6f * sin(y * 3f); sm(1f, 0.4f, abs(x)) * sm(-1f, -0.4f, y) * sm(1f, -0.6f, y) * (0.2f + 0.9f * noise(u * 1.6f + 20f, 2f).pow(1.7f)) }
    lamp("Dusty light") { x, y -> val q = l(x, y); light(q, 0.24f) * 0.8f + sm(1f, 0.2f, q) * sm(0.8f, 0.95f, noise(x * 17f + 50f, y * 17f + 50f)) }
    lamp("Spark with soft arcs") { x, y -> val q = l(x, y); val a = ang(x, y); light(q, 0.09f) + ray(x, y, 90f, 0.9f, 0.025f) + 0.7f * gl(q - 0.6f - 0.1f * cos(a * 2f), 0.035f) * abs(sin(a)).pow(0.7f) }

    cat = "Shaded balls"
    /** A ball of radius 0.94: [f] gets the direction its surface looks (z = to us). */
    fun ball(name: String, f: (Float, Float, Float) -> Float) = add(name) { x, y -> val q = l(x, y) / 0.94f; if (q >= 1f) 0f else sm(1f, 0.975f, q) * f(x / 0.94f, y / 0.94f, sqrt(1f - q * q)) }
    fun lit(x: Float, y: Float, z: Float) = (-0.5f * x - 0.58f * y + 0.64f * z).coerceAtLeast(0f)
    fun shine(x: Float, y: Float, z: Float, k: Float) = lit(x, y, z).coerceIn(0f, 1f).pow(k)
    ball("Matte ball") { x, y, z -> 0.12f + 0.88f * lit(x, y, z) }
    ball("Glossy ball") { x, y, z -> 0.16f + 0.5f * lit(x, y, z) + 0.9f * shine(x, y, z, 40f) }
    ball("Ball lit from below") { x, y, z -> 0.06f + 0.94f * (0.8f * y + 0.35f * z).coerceAtLeast(0f) }
    ball("Ball lit from behind") { x, y, z -> 0.05f + (1f - z).pow(2.2f) }
    ball("Clear ball") { x, y, z -> 0.08f + 0.6f * (1f - z).pow(3) + 0.9f * shine(x, y, z, 60f) + 0.35f * gl(l(x - 0.3f, y - 0.38f), 0.22f) }
    ball("Pearl ball") { x, y, z -> 0.42f + 0.3f * lit(x, y, z) + 0.12f * sin(z * 9f + x * 3f) + 0.7f * shine(x, y, z, 30f) }
    ball("Night-side ball") { x, y, z -> sm(-0.05f, 0.5f, -0.8f * x - 0.35f * y + 0.1f * z) + 0.05f }
    ball("Ball with soft bands") { x, y, z -> (0.25f + 0.75f * lit(x, y, z)) * (0.6f + 0.4f * sin((y + 0.15f * x) * 11f + 0.8f * noise(x * 3f + 9f, y * 6f))) }
    ball("Ball with lengthways lines") { x, y, z -> val a = kotlin.math.atan2(x, z); (0.2f + 0.8f * lit(x, y, z)) * (0.35f + 0.65f * sm(0.1f, 0.35f, abs(sin(a * 5f)))) }
    ball("Ball in a net") { x, y, z -> val a = kotlin.math.atan2(x, z); val b = kotlin.math.asin(y); 0.1f + (0.3f + 0.7f * z) * max(sm(0.3f, 0.05f, abs(sin(a * 4f)) * sqrt(1f - y * y)), sm(0.22f, 0.05f, abs(sin(b * 5f)))) }
    ball("Twisted ball") { x, y, z -> val a = kotlin.math.atan2(x, z) + y * 2.4f; (0.2f + 0.8f * lit(x, y, z)) * (0.4f + 0.6f * sm(-0.5f, 0.5f, sin(a * 5f))) }
    ball("Dotted ball") { x, y, z -> val a = kotlin.math.atan2(x, z); val b = kotlin.math.asin(y); val row = floor(b * 3.2f + 0.5f); val u = fr(a * 1.9f + row * 0.5f) - 0.5f; val v = fr(b * 3.2f + 0.5f) - 0.5f; (0.25f + 0.75f * lit(x, y, z)) * (0.35f + 0.65f * sm(0.36f, 0.26f, l(u * cos(b).coerceAtLeast(0.3f) * 1.4f, v))) }
    ball("Dimpled ball") { x, y, z -> val u = x / (0.35f + z) * 4f; val v = y / (0.35f + z) * 4f; val q = l(fr(u + 0.5f * floor(v)) - 0.5f, fr(v) - 0.5f); (0.18f + 0.82f * lit(x, y, z)) * (0.55f + 0.45f * sm(0.18f, 0.45f, q)) + 0.12f * gl(q - 0.4f, 0.08f) }
    ball("Marbled ball") { x, y, z -> (0.25f + 0.75f * lit(x, y, z)) * (0.35f + 0.65f * threads(x * 1.6f + 4f, y * 1.6f + 7f)) + 0.6f * shine(x, y, z, 40f) }
    ball("Stony ball") { x, y, z -> lit(x + 0.5f * (cloud(x * 5f + 5f, y * 5f) - 0.5f), y + 0.5f * (cloud(x * 5f, y * 5f + 30f) - 0.5f), z) * (0.55f + 0.6f * cloud(x * 7f + 9f, y * 7f + 3f)) + 0.05f }
    ball("Cloudy ball") { x, y, z -> (0.2f + 0.8f * lit(x, y, z)) * (0.3f + 0.7f * sm(0.42f, 0.62f, cloud(x * 2.2f + 1f, y * 4.4f + 8f))) }
    ball("Ball of threads") { x, y, z -> 0.06f + z.pow(0.4f) * threads(x * 2f / (0.4f + z) + 9f, y * 2f / (0.4f + z) + 2f).pow(1.8f) }
    ball("Hollow ball") { x, y, z -> 0.1f + 0.75f * (0.5f * x + 0.62f * y + 0.35f * (1f - z)).coerceAtLeast(0f) + 0.55f * (1f - z).pow(4) }
    ball("Ball with a glowing core") { x, y, z -> light(l(x, y), 0.2f) + 0.55f * (1f - z).pow(2.5f) }
    ball("Layered ball") { x, y, z -> val s = floor(z * 5f + 0.35f) / 5f; (0.12f + 0.8f * s) + 0.1f * lit(x, y, z) }
    ball("Ball with a cap of light") { x, y, z -> 0.2f + 0.25f * z + 0.65f * sm(0f, -0.95f, y) * sm(0.62f, 0.5f, l(x * 0.85f, y + 0.36f)) }
    ball("Ball in two tones") { x, y, z -> (0.3f + 0.7f * lit(x, y, z)) * (0.35f + 0.65f * sm(0.05f, -0.05f, y - 0.22f * x - 0.25f * sin(x * 3.4f))) }
    add("Ball with a shadow") { x, y -> val q = l(x, y + 0.14f) / 0.78f; val s = 0.42f * gl(l(x * 0.72f, (y - 0.82f) * 3.4f), 0.42f); if (q < 1f) { val z = sqrt(1f - q * q); max(s, sm(1f, 0.97f, q) * (0.15f + 0.85f * lit(x / 0.78f, (y + 0.14f) / 0.78f, z))) } else s }
    add("Tube ring") { x, y -> val q = l(x, y); val d = (q - 0.64f) / 0.29f; if (abs(d) >= 1f) 0f else { val z = sqrt(1f - d * d); sm(1f, 0.92f, abs(d)) * (0.12f + 0.88f * lit(x / q * d, y / q * d, z)) } }
    add("Glossy tube ring") { x, y -> val q = l(x, y); val d = (q - 0.7f) / 0.22f; if (abs(d) >= 1f) 0f else { val z = sqrt(1f - d * d); sm(1f, 0.9f, abs(d)) * (0.2f + 0.35f * z + 0.9f * lit(x / q * d, y / q * d, z).coerceAtMost(1f).pow(14)) } }
    add("Bowl") { x, y -> val q = l(x, y); val r = sm(0.95f, 0.92f, q); r * (0.16f + 0.7f * (0.45f * x + 0.55f * y + 0.25f).coerceIn(0f, 1f) * sm(0.86f, 0.8f, q) + 0.75f * gl(q - 0.89f, 0.045f) * (0.6f - 0.3f * x - 0.35f * y)) }

    cat = "Soft clouds"
    add("Round mist") { x, y -> sm(1f, 0.15f, l(x, y)) * sm(0.25f, 0.75f, cloud(x * 2.4f + 5f, y * 2.4f + 5f)) }
    add("Fine mist") { x, y -> sm(1f, 0.2f, l(x, y)) * cloud(x * 7f + 3f, y * 7f + 8f).pow(1.8f) * 1.4f }
    add("Billowing cloud") { x, y -> val n = cloud(x * 2.6f + 11f, y * 2.6f + 4f); sm(0.0f, 0.34f, 0.82f - l(x, y) + (n - 0.5f) * 0.9f) * (0.45f + 0.6f * sm(0.7f, -0.6f, y + (n - 0.5f) * 1.6f)) }
    add("Torn cloud") { x, y -> val n = cloud(x * 3.5f + 21f, y * 3.5f + 2f); sm(0.4f, 0.62f, n + 0.5f * sm(1f, 0f, l(x, y)) - 0.12f) * sm(1f, 0.6f, l(x, y)) * (0.35f + 0.9f * n) }
    add("Long cloud") { x, y -> sm(0f, 0.4f, 0.85f - l(x, y * 2.3f) + (cloud(x * 2.8f + 6f, y * 5f + 3f) - 0.5f) * 1f) * (0.6f + 0.5f * sm(0.35f, -0.3f, y)) * sm(1f, 0.8f, abs(x)) }
    add("Cloud ring") { x, y -> gl(l(x, y) - 0.62f + (cloud(x * 3f + 7f, y * 3f + 7f) - 0.5f) * 0.4f, 0.17f) * (0.5f + 0.7f * cloud(x * 6f, y * 6f + 40f)) * sm(1.02f, 0.85f, l(x, y)) }
    add("Turning cloud") { x, y -> val q = l(x, y); val a = q * 4.4f; val u = x * cos(a) - y * sin(a); val v = x * sin(a) + y * cos(a); sm(1f, 0.25f, q) * sm(0.3f, 0.72f, cloud(u * 2.6f + 8f, v * 2.6f + 8f)) }
    add("Threads in a cloud") { x, y -> sm(1f, 0.2f, l(x, y)) * (0.18f + threads(x * 1.7f + 3f, y * 1.7f + 12f).pow(2)) }
    add("Fine web of threads") { x, y -> sm(1f, 0.35f, l(x, y)) * threads(x * 3.4f + 14f, y * 3.4f + 6f).pow(1.5f) }
    add("Wisps going up") { x, y -> val u = x + 0.2f * sin(y * 4.2f); sm(0.55f - 0.3f * y, 0.05f, abs(u)) * sm(1f, 0.4f, abs(y)) * noise(u * 8f + 1.2f * noise(3f, y * 3f + 9f), y * 1.3f + 5f).pow(1.6f) * 1.5f }
    add("Wisps going round") { x, y -> val q = l(x, y); val a = ang(x, y) / TAU2; sm(1f, 0.7f, q) * sm(0.1f, 0.45f, q) * noise(fr(a + q * 0.3f) * 5f, q * 13f, 5).pow(2.2f) * 1.5f }
    add("Bright-hearted cloud") { x, y -> val q = l(x, y); 0.8f * gl(q, 0.26f) + sm(1f, 0.1f, q) * sm(0.35f, 0.8f, cloud(x * 3f + 31f, y * 3f + 9f)) }
    add("Cloud with a hole") { x, y -> val q = l(x, y); val n = cloud(x * 3f + 2f, y * 3f + 22f); sm(0.2f, 0.62f, q + (n - 0.5f) * 0.4f) * sm(1f, 0.7f, q + (n - 0.5f) * 0.35f) * (0.5f + 0.5f * n) }
    add("Marbled mist") { x, y -> val n = cloud(x * 1.8f + 4f, y * 1.8f + 15f); sm(1f, 0.6f, l(x, y)) * (0.5f + 0.5f * sin(n * 26f)).pow(1.4f) }
    add("Wood-grain mist") { x, y -> sm(0.96f, 0.75f, l(x, y)) * (0.5f + 0.5f * sin((l(x * 0.5f + 0.3f, y * 1.5f) + 0.4f * noise(x * 2f + 6f, y * 2f + 6f)) * 32f)).pow(1.3f) }
    add("Bubbling mist") { x, y ->
        var m = 0f; for (i in 0 until 14) { val a = i * 2.4f; val r = 0.72f * sqrt((i + 0.5f) / 14f); val w = 0.2f + 0.1f * fr(i * 0.618f); val d = l(x - cos(a) * r, y - sin(a) * r) / w; if (d < 1f) m = max(m, 0.25f + 0.75f * d.pow(3) * sm(1f, 0.9f, d)) * sm(1f, 0.9f, d).coerceAtLeast(m) }; m
    }
    add("Ink in water") { x, y -> val n = cloud(x * 2.2f + 40f, y * 2.2f + 3f); val m = cloud(x * 2.2f + n * 2.5f, y * 2.2f + n * 2.5f + 8f); sm(1f, 0.4f, l(x, y)) * sm(0.38f, 0.7f, m).pow(1.3f) }
    add("Frosted disc") { x, y -> val q = l(x, y); sm(0.95f, 0.9f, q) * (0.25f + 0.5f * noise(x * 26f + 40f, y * 26f + 40f) * sm(0f, 0.9f, q) + 0.4f * sm(0.7f, 0.95f, q)) }
    add("Cracked glow") { x, y -> val q = l(x, y); sm(1f, 0.3f, q) * (0.75f - 0.75f * threads(x * 1.9f + 17f, y * 1.9f + 33f).pow(3)) }
    add("Mottled glow") { x, y -> sm(1f, 0.25f, l(x, y)) * (0.35f + 0.65f * sm(0.4f, 0.55f, noise(x * 6f + 20f, y * 6f + 13f))) }
    add("Powder burst") { x, y -> val q = l(x, y); val a = fr(ang(x, y) / TAU2); sm(0.15f, 0.5f, sm(1f, 0f, q) * 0.9f + 0.55f * noise(a * 22f, 4f + q * 1.5f, 22) - 0.35f - 0.25f * noise(x * 30f + 50f, y * 30f + 50f)) }
    add("Powder drift") { x, y -> sm(0f, 0.25f, sm(1f, -0.6f, x + 0.3f * y) * sm(1f, 0.5f, l(x, y)) - 0.8f * noise(x * 32f + 60f, y * 32f + 60f)) }
    add("Soft fur ball") { x, y -> val q = l(x, y); val a = fr(ang(x, y) / TAU2 + 0.02f * sin(q * 9f)); sm(0f, 0.25f, 0.72f + 0.26f * noise(a * 70f, 1f, 70) - q) * (0.45f + 0.55f * noise(a * 70f, q * 3f + 5f, 70)) }
    add("Star dust disc") { x, y -> val q = l(x, y); 0.5f * gl(q, 0.42f) + sm(1f, 0.3f, q) * noise(x * 24f + 70f, y * 24f + 9f).pow(7) * 2.2f }
    add("Smoky ring of threads") { x, y -> val q = l(x, y); val a = fr(ang(x, y) / TAU2); gl(q - 0.66f, 0.2f) * threads(a * 6f, q * 3.2f + 2f, 6).pow(1.3f) * 1.2f }
    add("Cloud wall") { x, y -> val n = cloud(x * 3f + 12f, y * 3f + 50f); sm(-0.25f, 0.2f, y + (n - 0.5f) * 1.2f + 0.05f) * sm(1f, 0.6f, abs(x)) * sm(1f, 0.55f, y) * (0.4f + 0.8f * n) }

    cat = "Ripples & petals"
    add("Water ripples") { x, y -> val q = l(x, y); sm(1f, 0.1f, q) * (0.5f + 0.5f * cos(q * 34f)).pow(1.5f) }
    add("Ripples from two points") { x, y -> sm(1f, 0.4f, l(x, y)) * (0.5f + 0.25f * cos(l(x - 0.4f, y) * 30f) + 0.25f * cos(l(x + 0.4f, y) * 30f)).pow(2.2f) }
    add("Ripples from three points") { x, y -> var s = 0f; for (i in 0..2) s += cos(l(x - 0.45f * cos(i * 2.094f - 1.57f), y - 0.45f * sin(i * 2.094f - 1.57f)) * 27f); sm(1f, 0.4f, l(x, y)) * (0.5f + s / 6f).pow(2.4f) * 1.1f }
    add("Ripples to one side") { x, y -> val q = l(x, y); sm(1f, 0.6f, q) * (0.5f + 0.5f * cos(l(x + 0.7f, y) * 24f)).pow(1.6f) * sm(1f, -0.8f, x) }
    add("One soft shock wave") { x, y -> val q = l(x, y); sm(0.96f, 0.86f, q) * sm(0.2f, 0.88f, q).pow(2.2f) }
    add("Three soft shock waves") { x, y -> val q = l(x, y); if (q > 0.96f) 0f else fr(q / 0.32f).pow(2.6f) * sm(0.96f, 0.93f, q) * (0.35f + 0.65f * q) * sm(1f, 0.9f, fr(q / 0.32f)) }
    fun swirl(name: String, n: Int, turn: Float, k: Float) = add(name) { x, y -> val q = l(x, y); sm(1f, 0.3f, q) * (0.5f + 0.5f * cos(ang(x, y) * n + turn * q)).pow(k) * sm(0f, 0.12f, q) + gl(q, 0.13f) }
    swirl("Soft two-arm swirl", 2, 8f, 2f); swirl("Soft three-arm swirl", 3, 7f, 1.6f); swirl("Soft five-arm swirl", 5, 6f, 1.4f); swirl("Soft twelve-arm swirl", 12, 5f, 1.2f)
    add("Swirl of light threads") { x, y -> val q = l(x, y); val a = fr(ang(x, y) / TAU2 + q * 0.8f); sm(1f, 0.25f, q) * noise(a * 26f, q * 2f, 26).pow(2.2f) * 1.4f + gl(q, 0.12f) }
    /** Petals: [n] round ones, light from the middle out. */
    fun petals(name: String, n: Int, core: Float, k: Float, vein: Float = 0f) = add(name) { x, y -> val q = l(x, y); val a = ang(x, y) + TAU2 / 4f; val w = abs(cos(a * n / 2f)); val d = 0.96f * w.pow(k) - q; sm(0f, 0.05f, d) * (0.18f + 0.82f * sm(0f, 0.95f, q) * (1f - vein + vein * sm(0.02f, 0.12f, (1f - w)))) + core * gl(q, 0.12f) }
    petals("Shaded petals of four", 4, 0.8f, 0.7f); petals("Shaded petals of six", 6, 0.8f, 0.7f, 0.7f); petals("Shaded petals of nine", 9, 0.9f, 0.6f)
    add("Petals in two layers") { x, y -> val q = l(x, y); val a = ang(x, y); val o = 0.96f * abs(cos(a * 4f)).pow(0.6f) - q; val i = 0.58f * abs(sin(a * 4f)).pow(0.6f) - q; if (i > 0f) sm(0f, 0.04f, i) * (0.25f + 1.2f * q) else sm(0f, 0.04f, o) * (0.1f + 0.75f * q) }
    add("Petals of light") { x, y -> val q = l(x, y); val a = ang(x, y); sm(1f, 0.1f, q) * (0.5f + 0.5f * cos(a * 6f)).pow(1.5f + 4f * q) + gl(q, 0.12f) }
    add("Folded fan") { x, y -> val q = l(x, y); val a = fr(ang(x, y) / TAU2 * 14f); sm(0.95f, 0.92f, q) * (0.12f + 0.8f * a) * sm(0.05f, 0.4f, q) }
    add("Folded paper disc") { x, y -> val q = l(x, y); val a = abs(fr(ang(x, y) / TAU2 * 10f) - 0.5f) * 2f; sm(0.94f, 0.91f, q + 0.05f * a) * (0.2f + 0.7f * a) }
    add("Shell") { x, y -> val yy = y - 0.72f; val q = l(x, yy) / 1.62f; val a = kotlin.math.atan2(x, -yy); sm(0.82f, 0.72f, abs(a)) * sm(1f, 0.96f, q + 0.04f * abs(sin(a * 10f))) * (0.25f + 0.6f * abs(cos(a * 10f)) * sm(0f, 0.3f, q) + 0.15f * cos(q * 30f)) }
    add("Turned cone") { x, y -> val q = l(x, y); sm(0.95f, 0.92f, q) * fr(ang(x, y) / TAU2 + 0.25f).pow(1.2f) }
    add("Two-way cone") { x, y -> val q = l(x, y); sm(0.95f, 0.92f, q) * (0.5f + 0.5f * cos(ang(x, y) * 2f + 0.7f)).pow(1.3f) }
    add("Brushed metal disc") { x, y -> val q = l(x, y); sm(0.95f, 0.92f, q) * ((0.3f + 0.6f * (0.5f + 0.5f * cos(ang(x, y) * 2f - 0.8f)).pow(2)) * (0.7f + 0.3f * noise(q * 60f, 3f)) + 0.3f * gl(q - 0.91f, 0.03f)) }
    add("Soft moire") { x, y -> sm(1f, 0.5f, l(x, y)) * (0.5f + 0.5f * cos(l(x, y) * 40f) * cos(l(x - 0.12f, y) * 40f)) }
    add("Soft checks") { x, y -> sm(1f, 0.35f, l(x, y)) * (0.5f + 0.5f * sm(-0.3f, 0.3f, sin(x * 11f) * sin(y * 11f)) * 2f - 0.5f) }
    add("Soft dot field") { x, y -> sm(1f, 0.3f, l(x, y)) * gl(l(fr(x * 4.5f) - 0.5f, fr(y * 4.5f) - 0.5f), 0.26f) }
    add("Woven light") { x, y -> val u = (x + y) * 9f; val v = (x - y) * 9f; sm(1f, 0.45f, l(x, y)) * max(cos(u).coerceAtLeast(0f).pow(3) * (0.6f + 0.4f * sin(v)), cos(v).coerceAtLeast(0f).pow(3) * (0.6f - 0.4f * sin(u))) }

    check(out.size == 200) { "${out.size} soft shapes: " + out.groupBy { it.cat }.map { "${it.key} ${it.value.size}" } }
    return out
}
