package com.subspace.stickerlab.data

import com.subspace.stickerlab.anim.TrailTextures

/**
 * More ready-made particle systems (the first ones: [ParticleSpecs.PRESETS]), by the names of the
 * shapes and trails they use; each with the section of the add menu it is in ([ParticlePresets.pages]). Some bring a force
 * field of their own ([fields]).
 */
object MorePresets {
    private class Preset(val category: String, val name: String, val values: Map<String, Float>, val colors: Pair<Int, Int>, val field: ForceField?)

    private val list = ArrayList<Preset>()

    private fun add(category: String, name: String, a: Long, b: Long, shape: String, trail: String?, vararg values: Pair<String, Float>, field: ForceField? = null) {
        val s = ParticleSpecs.SHAPES.indexOf(shape); check(s >= 0) { "no shape $shape" }
        val t = trail?.let { n -> TrailTextures.names.indexOf(n).also { check(it >= 0) { "no trail $n" } } }
        val all = LinkedHashMap<String, Float>()
        all["shape"] = s.toFloat()
        t?.let { all["trailTex"] = it.toFloat() }
        list += Preset(category, name, all + values, a.toInt() to b.toInt(), field)
    }

    init {
        add(
            "Rings & swirls", "Dot ring wave", 0xFF7FE3FF, 0xFFFF7FD0, "Circle", null,
            "count" to 36f, "cycles" to 2f, "emitter" to 4f, "emitW" to 0.3f, "emitH" to 0.3f, "dirSpace" to 2f, "direction" to -90f,
            "spread" to 0f, "speed" to 0.35f, "speedVar" to 0f, "size" to 0.03f, "sizeVar" to 0f, "sizeStart" to 1f,
            "sizeEnd" to 0.3f, "noise" to 0f, "colorMode" to 1f, "fadeIn" to 0.1f, "fadeOut" to 0.4f, "angleRLo" to 0f,
            "angleRHi" to 0f,
        )
        add(
            "Rings & swirls", "Ring burst", 0xFFFFFFFF, 0xFFFFD43B, "Bold ring", null,
            "count" to 26f, "emitter" to 0f, "spread" to 360f, "speed" to 0.6f, "speedVar" to 0.4f, "drag" to 0.6f, "size" to 0.06f,
            "sizeVar" to 0.6f, "sizeStart" to 0.3f, "sizeEnd" to 1f, "noise" to 0f, "colorMode" to 2f, "fadeIn" to 0f,
            "fadeOut" to 0.4f,
        )
        add(
            "Rings & swirls", "Spirals", 0xFFFFB03A, 0xFFE040FB, "Double spiral", null,
            "count" to 14f, "emitter" to 5f, "speed" to 0.1f, "spread" to 360f, "size" to 0.13f, "sizeVar" to 0.5f,
            "sizeStart" to 0.4f, "sizeEnd" to 1f, "noise" to 0f, "spin" to 1f, "spinVar" to 0.3f, "colorMode" to 2f,
            "fadeIn" to 0.2f, "fadeOut" to 0.35f,
        )
        add(
            "Rings & swirls", "Ribbon snakes", 0xFFFF7F50, 0xFF7F6BFF, "Soft-edged disc", "Ribbon twist",
            "count" to 8f, "emitter" to 5f, "spread" to 360f, "speed" to 0.6f, "size" to 0.04f, "sizeVar" to 0.3f, "sizeStart" to 1f,
            "sizeEnd" to 1f, "noise" to 1f, "noiseFreq" to 0.5f, "colorMode" to 3f, "fadeIn" to 0.1f, "fadeOut" to 0.1f,
            "trail" to 1f, "trailLen" to 0.3f, "trailWidth" to 0.9f,
        )
        add(
            "Rain & snow", "Heavy rain", 0xFFBFE0FF, 0xFF7FB0E8, "Rain streak", null,
            "count" to 200f, "cycles" to 4f, "direction" to 105f, "spread" to 2f, "speed" to 1.3f, "speedVar" to 0.1f,
            "size" to 0.1f, "sizeVar" to 0.5f, "alignToMotion" to 0f, "noise" to 0f, "colorMode" to 2f, "opacity" to 0.8f,
            "fadeOut" to 0.03f, "emitter" to 1f, "emitW" to 1.4f, "fadeIn" to 0f, "sizeStart" to 1f, "sizeEnd" to 1f,
            "angleRLo" to 12f, "angleRHi" to 16f,
        )
        add(
            "Rain & snow", "Blizzard", 0xFFFFFFFF, 0xFFCFE4FF, "Snow soft", null,
            "count" to 180f, "cycles" to 3f, "direction" to 135f, "spread" to 14f, "speed" to 1.45f, "speedVar" to 0.3f,
            "size" to 0.036f, "sizeVar" to 0.9f, "noise" to 0.5f, "noiseFreq" to 0.4f, "colorMode" to 2f, "fadeOut" to 0.05f,
            "emitter" to 1f, "emitW" to 2f, "fadeIn" to 0f, "sizeStart" to 1f, "sizeEnd" to 1f,
        )
        add(
            "Rain & snow", "Big snowflakes", 0xFFFFFFFF, 0xFFBFE3FF, "Snowflake", null,
            "count" to 26f, "direction" to 90f, "spread" to 16f, "speed" to 1.15f, "size" to 0.085f, "sizeVar" to 0.6f,
            "noise" to 0.45f, "noiseFreq" to 0.2f, "spin" to 0.6f, "spinVar" to 1f, "colorMode" to 2f, "fadeOut" to 0.08f,
            "emitter" to 1f, "emitW" to 1.4f, "fadeIn" to 0f, "sizeStart" to 1f, "sizeEnd" to 1f,
        )
        add(
            "Rain & snow", "Hail", 0xFFFFFFFF, 0xFFBBD3E6, "Shiny ball", null,
            "count" to 60f, "cycles" to 3f, "direction" to 95f, "spread" to 3f, "speed" to 1.25f, "speedVar" to 0.15f,
            "size" to 0.02f, "sizeVar" to 0.7f, "noise" to 0f, "colorMode" to 2f, "fadeOut" to 0.03f, "trail" to 1f,
            "trailLen" to 0.02f, "trailWidth" to 0.5f, "trailFade" to 1f, "emitter" to 1f, "emitW" to 1.4f, "fadeIn" to 0f,
            "sizeStart" to 1f, "sizeEnd" to 1f, "angleRLo" to 0f, "angleRHi" to 0f,
        )
        add(
            "Sky & wind", "Drifting clouds", 0xFFFFFFFF, 0xFFD5E2F0, "Cloud", null,
            "count" to 9f, "emitter" to 5f, "direction" to 0f, "spread" to 6f, "speed" to 0.6f, "speedVar" to 0.3f, "size" to 0.2f,
            "sizeVar" to 0.6f, "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 0.05f, "colorMode" to 2f, "opacity" to 0.85f,
            "fadeIn" to 0.2f, "fadeOut" to 0.2f, "clipToFrame" to 1f, "angleRLo" to 0f, "angleRHi" to 0f,
        )
        add(
            "Sky & wind", "Wind gusts", 0xFFFFFFFF, 0xFFCFEFFF, "Pinpoint glow", "Swoosh",
            "count" to 16f, "emitter" to 5f, "direction" to 0f, "spread" to 8f, "speed" to 0.8f, "speedVar" to 0.5f, "size" to 0.05f,
            "noise" to 0.6f, "noiseFreq" to 0.3f, "colorMode" to 0f, "opacity" to 0.7f, "fadeIn" to 0.3f, "fadeOut" to 0.4f,
            "trail" to 1f, "trailLen" to 0.25f, "trailWidth" to 0.9f,
        )
        add(
            "Sky & wind", "Lightning strikes", 0xFFFFFFFF, 0xFFB9A6FF, "Lightning bolt", null,
            "count" to 7f, "cycles" to 2f, "life" to 0.22f, "emitter" to 5f, "emitW" to 1.1f, "direction" to 90f, "spread" to 0f,
            "speed" to 0.05f, "size" to 0.35f, "sizeVar" to 0.5f, "sizeStart" to 1f, "sizeEnd" to 1.05f, "noise" to 0f,
            "colorMode" to 2f, "blend" to 1f, "softness" to 0.3f, "fadeIn" to 0f, "fadeOut" to 0.7f, "angleRLo" to 0f,
            "angleRHi" to 0f,
        )
        add(
            "Leaves & flowers", "Autumn leaves", 0xFFF2A33A, 0xFFB5361E, "Maple leaf", null,
            "count" to 30f, "speed" to 1.15f, "size" to 0.07f, "sizeVar" to 0.5f, "noise" to 0.75f, "noiseFreq" to 0.25f,
            "spin" to 0.8f, "spinVar" to 1f, "emitter" to 1f, "emitW" to 1.3f, "direction" to 90f, "spread" to 30f, "fadeIn" to 0f,
            "sizeStart" to 1f, "sizeEnd" to 1f, "fadeOut" to 0.08f, "colorMode" to 2f,
        )
        add(
            "Leaves & flowers", "Green leaves", 0xFF8CCB4A, 0xFF2F7D32, "Leaf", null,
            "count" to 34f, "speed" to 1.15f, "size" to 0.055f, "sizeVar" to 0.5f, "noise" to 0.7f, "noiseFreq" to 0.25f,
            "spin" to 1f, "spinVar" to 1f, "emitter" to 1f, "emitW" to 1.3f, "direction" to 90f, "spread" to 30f, "fadeIn" to 0f,
            "sizeStart" to 1f, "sizeEnd" to 1f, "fadeOut" to 0.08f, "colorMode" to 2f,
        )
        add(
            "Leaves & flowers", "Cherry blossoms", 0xFFFFD9E8, 0xFFFF8FB8, "Cherry blossom", null,
            "count" to 30f, "speed" to 1.1f, "size" to 0.05f, "sizeVar" to 0.6f, "noise" to 0.7f, "noiseFreq" to 0.25f,
            "spin" to 0.6f, "spinVar" to 1f, "emitter" to 1f, "emitW" to 1.3f, "direction" to 90f, "spread" to 30f, "fadeIn" to 0f,
            "sizeStart" to 1f, "sizeEnd" to 1f, "fadeOut" to 0.08f, "colorMode" to 2f,
        )
        add(
            "Leaves & flowers", "Falling petals", 0xFFFFC4D8, 0xFFF06292, "Petal", null,
            "count" to 45f, "speed" to 1.1f, "size" to 0.065f, "sizeVar" to 0.6f, "noise" to 0.8f, "noiseFreq" to 0.3f,
            "spin" to 1.2f, "spinVar" to 1f, "emitter" to 1f, "emitW" to 1.3f, "direction" to 110f, "spread" to 30f, "fadeIn" to 0f,
            "sizeStart" to 1f, "sizeEnd" to 1f, "fadeOut" to 0.08f, "colorMode" to 2f,
        )
        add(
            "Leaves & flowers", "Flower burst", 0xFFFFE36E, 0xFFFF6FA5, "Daisy", null,
            "count" to 26f, "emitter" to 0f, "spread" to 360f, "speed" to 0.5f, "speedVar" to 0.5f, "drag" to 0.6f, "size" to 0.075f,
            "sizeVar" to 0.5f, "sizeStart" to 0.2f, "sizeEnd" to 1f, "spin" to 0.6f, "spinVar" to 1f, "noise" to 0f,
            "colorMode" to 2f, "fadeIn" to 0.05f, "fadeOut" to 0.3f,
        )
        add(
            "Animals & water", "Feathers", 0xFFFFFFFF, 0xFFD9DEE8, "Feather", null,
            "count" to 16f, "speed" to 1f, "size" to 0.1f, "sizeVar" to 0.4f, "noise" to 0.9f, "noiseFreq" to 0.2f, "spin" to 0.5f,
            "spinVar" to 1f, "emitter" to 1f, "emitW" to 1.3f, "direction" to 90f, "spread" to 30f, "fadeIn" to 0f,
            "sizeStart" to 1f, "sizeEnd" to 1f, "fadeOut" to 0.08f, "colorMode" to 2f,
        )
        add(
            "Leaves & flowers", "Dandelion seeds", 0xFFFFFFFF, 0xFFE8F0E0, "Dandelion", null,
            "count" to 22f, "emitter" to 5f, "direction" to -30f, "spread" to 40f, "speed" to 0.5f, "speedVar" to 0.5f,
            "size" to 0.09f, "sizeVar" to 0.6f, "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 0.5f, "noiseFreq" to 0.2f,
            "colorMode" to 0f, "opacity" to 0.9f, "fadeIn" to 0.25f, "fadeOut" to 0.3f,
        )
        add(
            "Animals & water", "Fireflies", 0xFFE9FF7A, 0xFF9BE24A, "Firefly", null,
            "count" to 28f, "emitter" to 5f, "direction" to -90f, "spread" to 360f, "speed" to 0.18f, "speedVar" to 0.8f,
            "size" to 0.1f, "sizeVar" to 0.6f, "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 1f, "noiseFreq" to 0.3f,
            "colorMode" to 2f, "blend" to 1f, "fadeIn" to 0.4f, "fadeOut" to 0.5f, "cycles" to 1f,
        )
        add(
            "Animals & water", "Butterflies", 0xFFFFB03A, 0xFF7A5CFF, "Butterfly", null,
            "count" to 12f, "emitter" to 5f, "direction" to -60f, "spread" to 120f, "speed" to 0.45f, "speedVar" to 0.5f,
            "size" to 0.075f, "sizeVar" to 0.4f, "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 1f, "noiseFreq" to 0.6f,
            "colorMode" to 2f, "fadeIn" to 0.2f, "fadeOut" to 0.2f, "angleRLo" to -14f, "angleRHi" to 14f,
        )
        add(
            "Animals & water", "Bees", 0xFFFFD54A, 0xFFF2A31B, "Bee", "Fine dashes",
            "count" to 10f, "emitter" to 5f, "direction" to 0f, "spread" to 360f, "speed" to 0.4f, "speedVar" to 0.5f,
            "size" to 0.06f, "sizeVar" to 0.3f, "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 1f, "noiseFreq" to 0.7f,
            "colorMode" to 2f, "fadeIn" to 0.15f, "fadeOut" to 0.15f, "trail" to 1f, "trailLen" to 0.12f, "trailWidth" to 0.35f,
            "trailFade" to 0.8f,
        )
        add(
            "Animals & water", "Fish school", 0xFFFFB35C, 0xFF4FC3F7, "Fish", null,
            "count" to 22f, "emitter" to 5f, "direction" to 0f, "spread" to 14f, "speed" to 0.7f, "speedVar" to 0.3f,
            "size" to 0.06f, "sizeVar" to 0.5f, "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 0.35f, "noiseFreq" to 0.3f,
            "alignToMotion" to 1f, "colorMode" to 2f, "fadeIn" to 0.12f, "fadeOut" to 0.12f, "angleRLo" to 0f, "angleRHi" to 0f,
        )
        add(
            "Animals & water", "Water splash", 0xFFD6F2FF, 0xFF4FB3F0, "Drop", null,
            "count" to 60f, "emitter" to 0f, "direction" to -90f, "spread" to 95f, "speed" to 1.1f, "speedVar" to 0.6f,
            "gravity" to 0.9f, "size" to 0.045f, "sizeVar" to 0.7f, "sizeStart" to 1f, "sizeEnd" to 0.6f, "noise" to 0f,
            "alignToMotion" to 0f, "colorMode" to 2f, "fadeIn" to 0f, "fadeOut" to 0.25f, "angleRLo" to 0f, "angleRHi" to 0f,
        )
        add(
            "Fire", "Blue flame", 0xFFB8F1FF, 0xFF2B5BFF, "Candle flame", null,
            "count" to 70f, "cycles" to 3f, "life" to 0.8f, "emitter" to 1f, "emitW" to 0.18f, "direction" to -90f, "spread" to 14f,
            "speed" to 0.38f, "speedVar" to 0.5f, "size" to 0.08f, "sizeStart" to 1.1f, "sizeEnd" to 0.15f, "noise" to 0.3f,
            "noiseFreq" to 0.5f, "colorMode" to 1f, "blend" to 1f, "fadeIn" to 0.05f, "fadeOut" to 0.55f, "angleRLo" to 0f,
            "angleRHi" to 0f,
        )
        add(
            "Fire", "Ghost fire", 0xFFD8FFD0, 0xFF26D07C, "Flame", null,
            "count" to 40f, "cycles" to 2f, "emitter" to 1f, "emitW" to 0.25f, "direction" to -90f, "spread" to 18f,
            "speed" to 0.45f, "speedVar" to 0.5f, "size" to 0.11f, "sizeStart" to 1f, "sizeEnd" to 0.2f, "noise" to 0.5f,
            "noiseFreq" to 0.5f, "colorMode" to 1f, "blend" to 1f, "opacity" to 0.8f, "fadeIn" to 0.1f, "fadeOut" to 0.6f,
            "angleRLo" to 0f, "angleRHi" to 0f,
        )
        add(
            "Fire", "Fireball trail", 0xFFFFF3A0, 0xFFFF4A12, "Fire puff", null,
            "count" to 90f, "cycles" to 3f, "emitter" to 2f, "emitW" to 0.12f, "emitH" to 0.12f, "direction" to 180f,
            "spread" to 14f, "speed" to 0.75f, "speedVar" to 0.4f, "size" to 0.12f, "sizeStart" to 1.2f, "sizeEnd" to 0.1f,
            "noise" to 0.25f, "colorMode" to 1f, "blend" to 1f, "fadeIn" to 0.02f, "fadeOut" to 0.6f, "spin" to 0.5f,
        )
        add(
            "Bursts & debris", "Explosion", 0xFFFFF0A8, 0xFFFF5A1F, "Fire puff", null,
            "count" to 60f, "emitter" to 0f, "spread" to 360f, "speed" to 0.5f, "speedVar" to 0.6f, "drag" to 0.8f, "life" to 0.7f,
            "size" to 0.17f, "sizeVar" to 0.5f, "sizeStart" to 0.3f, "sizeEnd" to 1.4f, "noise" to 0.1f, "colorMode" to 1f,
            "blend" to 1f, "fadeIn" to 0.02f, "fadeOut" to 0.7f, "spin" to 0.4f, "spinVar" to 1f, "cycles" to 2f,
        )
        add(
            "Smoke & steam", "Steam", 0xFFFFFFFF, 0xFFDDE8F0, "Steam", null,
            "count" to 26f, "emitter" to 1f, "emitW" to 0.2f, "direction" to -90f, "spread" to 16f, "speed" to 0.55f,
            "speedVar" to 0.3f, "size" to 0.13f, "sizeStart" to 0.5f, "sizeEnd" to 1.8f, "noise" to 0.4f, "noiseFreq" to 0.2f,
            "colorMode" to 1f, "opacity" to 0.5f, "fadeIn" to 0.25f, "fadeOut" to 0.6f,
        )
        add(
            "Smoke & steam", "Colored smoke", 0xFFFF5FA2, 0xFF5B7BFF, "Smoke cloud", null,
            "count" to 36f, "emitter" to 0f, "direction" to -90f, "spread" to 40f, "speed" to 0.6f, "speedVar" to 0.4f,
            "drag" to 0.4f, "size" to 0.14f, "sizeStart" to 0.4f, "sizeEnd" to 2f, "noise" to 0.4f, "noiseFreq" to 0.2f,
            "colorMode" to 1f, "opacity" to 0.6f, "fadeIn" to 0.12f, "fadeOut" to 0.6f, "spin" to 0.3f, "spinVar" to 1f,
        )
        add(
            "Smoke & steam", "Ash fall", 0xFF9A9A9A, 0xFF4A4A4A, "Dust specks", null,
            "count" to 60f, "direction" to 100f, "spread" to 30f, "speed" to 1.1f, "size" to 0.07f, "sizeVar" to 0.8f,
            "noise" to 0.6f, "noiseFreq" to 0.3f, "spin" to 0.4f, "spinVar" to 1f, "emitter" to 1f, "emitW" to 1.4f,
            "sizeStart" to 1f, "sizeEnd" to 1f, "fadeIn" to 0f, "fadeOut" to 0.15f, "colorMode" to 2f,
        )
        add(
            "Magic", "Magic dust", 0xFFFFF2B0, 0xFFC58BFF, "Twinkle", null,
            "count" to 80f, "emitter" to 5f, "direction" to -90f, "spread" to 60f, "speed" to 0.2f, "speedVar" to 0.7f,
            "size" to 0.075f, "sizeVar" to 0.8f, "sizeStart" to 0.3f, "sizeEnd" to 1f, "noise" to 0.4f, "colorMode" to 2f,
            "blend" to 1f, "fadeIn" to 0.4f, "fadeOut" to 0.5f, "spin" to 0.3f, "spinVar" to 1f,
        )
        add(
            "Magic", "Fairy trail", 0xFFFFE9A8, 0xFFFF9AE0, "Starlight", "Glitter stream",
            "count" to 22f, "emitter" to 0f, "direction" to -90f, "spread" to 360f, "speed" to 0.5f, "speedVar" to 0.5f,
            "size" to 0.05f, "sizeVar" to 0.5f, "sizeStart" to 1f, "sizeEnd" to 0.3f, "noise" to 0.7f, "noiseFreq" to 0.4f,
            "colorMode" to 2f, "blend" to 1f, "fadeOut" to 0.5f, "trail" to 1f, "trailLen" to 0.2f, "trailWidth" to 1f,
        )
        add(
            "Magic", "Magic swirl", 0xFF9BF6FF, 0xFFB26BFF, "Energy orb", "Aurora",
            "count" to 26f, "emitter" to 4f, "emitW" to 0.55f, "emitH" to 0.55f, "dirSpace" to 2f, "direction" to 90f,
            "spread" to 0f, "speed" to 0.3f, "speedVar" to 0.2f, "size" to 0.045f, "sizeVar" to 0.4f, "sizeStart" to 1f,
            "sizeEnd" to 0.3f, "noise" to 0f, "colorMode" to 2f, "blend" to 1f, "fadeIn" to 0.2f, "fadeOut" to 0.4f, "trail" to 1f,
            "trailLen" to 0.16f, "trailWidth" to 0.9f,
            field = ForceField(id = "ffp", kind = ForceFields.SWIRL, strength = 0.45f, radius = 1.2f, falloff = 3),
        )
        add(
            "Magic", "Energy gather", 0xFFA8F0FF, 0xFF3E7BFF, "Hot core", "Bright edges",
            "count" to 46f, "cycles" to 2f, "emitter" to 4f, "emitW" to 1f, "emitH" to 1f, "dirSpace" to 2f, "direction" to 90f,
            "spread" to 8f, "speed" to 0.48f, "speedVar" to 0.1f, "size" to 0.035f, "sizeVar" to 0.5f, "sizeStart" to 1f,
            "sizeEnd" to 0.4f, "noise" to 0f, "colorMode" to 1f, "blend" to 1f, "fadeIn" to 0.25f, "fadeOut" to 0.15f, "trail" to 1f,
            "trailLen" to 0.08f, "trailWidth" to 0.7f,
        )
        add(
            "Light & sparks", "Light beams", 0xFFFFF6CC, 0xFFFFD36B, "Light beam", null,
            "count" to 12f, "emitter" to 1f, "emitW" to 1.1f, "direction" to -90f, "spread" to 0f, "speed" to 0.12f, "size" to 0.3f,
            "sizeVar" to 0.5f, "sizeStart" to 1f, "sizeEnd" to 1.1f, "noise" to 0f, "colorMode" to 2f, "blend" to 1f,
            "opacity" to 0.5f, "fadeIn" to 0.4f, "fadeOut" to 0.5f, "angleRLo" to 0f, "angleRHi" to 0f,
        )
        add(
            "Light & sparks", "Bokeh lights", 0xFFFFD28A, 0xFFFF7AB8, "Bokeh rim", null,
            "count" to 22f, "emitter" to 5f, "direction" to -90f, "spread" to 360f, "speed" to 0.12f, "speedVar" to 0.6f,
            "size" to 0.13f, "sizeVar" to 0.8f, "sizeStart" to 0.8f, "sizeEnd" to 1.1f, "noise" to 0.1f, "colorMode" to 2f,
            "blend" to 1f, "opacity" to 0.45f, "fadeIn" to 0.4f, "fadeOut" to 0.45f,
        )
        add(
            "Light & sparks", "Lens lights", 0xFFBFE8FF, 0xFFFFB8F0, "Lens flare", null,
            "count" to 9f, "emitter" to 5f, "direction" to 0f, "spread" to 360f, "speed" to 0.08f, "size" to 0.16f,
            "sizeVar" to 0.7f, "sizeStart" to 0.5f, "sizeEnd" to 1f, "noise" to 0f, "colorMode" to 2f, "blend" to 1f,
            "fadeIn" to 0.4f, "fadeOut" to 0.5f, "cycles" to 2f, "angleRLo" to 0f, "angleRHi" to 0f,
        )
        add(
            "Light & sparks", "Neon rings", 0xFF00F0FF, 0xFFFF3DCB, "Neon ring", null,
            "count" to 5f, "emitter" to 0f, "spread" to 0f, "speed" to 0f, "size" to 0.35f, "sizeVar" to 0f, "sizeStart" to 0.1f,
            "sizeEnd" to 2f, "noise" to 0f, "colorMode" to 1f, "blend" to 1f, "fadeIn" to 0.05f, "fadeOut" to 0.6f, "angleRLo" to 0f,
            "angleRHi" to 0f,
        )
        add(
            "Bursts & debris", "Shockwaves", 0xFFFFFFFF, 0xFF8FD3FF, "Shockwave", null,
            "count" to 3f, "emitter" to 0f, "spread" to 0f, "speed" to 0f, "size" to 0.4f, "sizeVar" to 0f, "sizeStart" to 0.05f,
            "sizeEnd" to 2f, "noise" to 0f, "colorMode" to 1f, "blend" to 1f, "fadeIn" to 0f, "fadeOut" to 0.7f, "angleRLo" to 0f,
            "angleRHi" to 0f,
        )
        add(
            "Magic", "Magic circles", 0xFFFFE28A, 0xFFA97BFF, "Magic circle", null,
            "count" to 3f, "emitter" to 0f, "spread" to 0f, "speed" to 0f, "size" to 0.38f, "sizeVar" to 0.5f, "sizeStart" to 0.6f,
            "sizeEnd" to 1.3f, "noise" to 0f, "colorMode" to 2f, "blend" to 1f, "fadeIn" to 0.3f, "fadeOut" to 0.4f, "spin" to 0.5f,
            "angleRLo" to 0f, "angleRHi" to 0f,
        )
        add(
            "Light & sparks", "Electric sparks", 0xFFFFFFFF, 0xFF6FB8FF, "Spark", "Electric",
            "count" to 34f, "cycles" to 4f, "life" to 0.6f, "emitter" to 0f, "spread" to 360f, "speed" to 0.4f, "speedVar" to 0.7f,
            "drag" to 0.5f, "size" to 0.045f, "sizeVar" to 0.6f, "sizeStart" to 1f, "sizeEnd" to 0.3f, "noise" to 0.8f,
            "noiseFreq" to 1f, "colorMode" to 2f, "blend" to 1f, "fadeIn" to 0f, "fadeOut" to 0.4f, "trail" to 1f,
            "trailLen" to 0.05f, "trailWidth" to 1.2f,
        )
        add(
            "Light & sparks", "Welding sparks", 0xFFFFF7C8, 0xFFFF9A2E, "Pinpoint glow", "Comet",
            "count" to 90f, "cycles" to 4f, "life" to 0.8f, "emitter" to 0f, "direction" to -60f, "spread" to 80f, "speed" to 0.8f,
            "speedVar" to 0.8f, "gravity" to 0.9f, "size" to 0.016f, "sizeVar" to 0.6f, "sizeStart" to 1f, "sizeEnd" to 0.5f,
            "noise" to 0f, "colorMode" to 1f, "blend" to 1f, "fadeIn" to 0f, "fadeOut" to 0.3f, "trail" to 1f, "trailLen" to 0.03f,
            "trailWidth" to 1.3f,
        )
        add(
            "Party", "Fireworks", 0xFFFFE66E, 0xFFFF4FA0, "Spark", "Fire comet",
            "count" to 54f, "emitter" to 0f, "spread" to 360f, "speed" to 0.55f, "speedVar" to 0.12f, "drag" to 0.75f,
            "gravity" to 0.22f, "size" to 0.024f, "sizeVar" to 0.3f, "sizeStart" to 1f, "sizeEnd" to 0.3f, "noise" to 0f,
            "colorMode" to 1f, "blend" to 1f, "fadeIn" to 0f, "fadeOut" to 0.45f, "trail" to 1f, "trailLen" to 0.12f,
            "trailWidth" to 1f, "cycles" to 2f,
        )
        add(
            "Party", "Rainbow fireworks", 0xFFFFFFFF, 0xFFFFFFFF, "Starlight", "Glitter stream",
            "count" to 70f, "emitter" to 0f, "spread" to 360f, "speed" to 0.6f, "speedVar" to 0.5f, "drag" to 0.75f,
            "gravity" to 0.25f, "size" to 0.055f, "sizeVar" to 0.5f, "sizeStart" to 1f, "sizeEnd" to 0.2f, "noise" to 0f,
            "colorMode" to 3f, "blend" to 1f, "fadeIn" to 0f, "fadeOut" to 0.45f, "trail" to 1f, "trailLen" to 0.1f,
            "trailWidth" to 0.9f, "cycles" to 2f,
        )
        add(
            "Party", "Streamers", 0xFFFFFFFF, 0xFFFFFFFF, "Streamer", null,
            "count" to 30f, "emitter" to 1f, "emitW" to 1.3f, "direction" to 90f, "spread" to 25f, "speed" to 1.15f, "size" to 0.08f,
            "sizeVar" to 0.4f, "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 0.6f, "spin" to 1f, "spinVar" to 1f, "colorMode" to 3f,
            "fadeIn" to 0f, "fadeOut" to 0.06f,
        )
        add(
            "Party", "Balloons", 0xFFFF5A6E, 0xFF4FA8FF, "Balloon", null,
            "count" to 14f, "emitter" to 1f, "emitW" to 1.1f, "direction" to -90f, "spread" to 10f, "speed" to 1.25f,
            "speedVar" to 0.3f, "size" to 0.12f, "sizeVar" to 0.35f, "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 0.3f,
            "noiseFreq" to 0.2f, "colorMode" to 3f, "fadeIn" to 0f, "fadeOut" to 0.03f, "angleRLo" to -14f, "angleRHi" to 14f,
        )
        add(
            "Party", "Gifts", 0xFFFF5A6E, 0xFFFFC93C, "Gift box", null,
            "count" to 16f, "emitter" to 1f, "emitW" to 1.3f, "direction" to 90f, "spread" to 15f, "speed" to 1.15f, "size" to 0.09f,
            "sizeVar" to 0.3f, "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 0.2f, "spin" to 0.5f, "spinVar" to 1f,
            "colorMode" to 2f, "fadeIn" to 0f, "fadeOut" to 0.05f, "angleRLo" to -14f, "angleRHi" to 14f,
        )
        add(
            "Party", "Music notes", 0xFFFF6FB5, 0xFF5FD0FF, "Music note", null,
            "count" to 16f, "emitter" to 0f, "direction" to -80f, "spread" to 70f, "speed" to 0.6f, "speedVar" to 0.3f,
            "size" to 0.12f, "sizeVar" to 0.4f, "sizeStart" to 0.3f, "sizeEnd" to 1f, "noise" to 0.6f, "noiseFreq" to 0.3f,
            "colorMode" to 2f, "fadeIn" to 0.05f, "fadeOut" to 0.35f, "angleRLo" to -14f, "angleRHi" to 14f,
        )
        add(
            "Love", "Heart burst", 0xFFFF3B6B, 0xFFFFA6C9, "Heart", null,
            "count" to 34f, "emitter" to 0f, "spread" to 360f, "speed" to 0.55f, "speedVar" to 0.5f, "drag" to 0.7f, "size" to 0.06f,
            "sizeVar" to 0.6f, "sizeStart" to 0.3f, "sizeEnd" to 1f, "noise" to 0f, "colorMode" to 2f, "fadeIn" to 0f,
            "fadeOut" to 0.35f, "angleRLo" to -14f, "angleRHi" to 14f,
        )
        add(
            "Love", "Heart ring", 0xFFFF4D7E, 0xFFFF9EC4, "Heart", null,
            "count" to 18f, "emitter" to 4f, "emitW" to 0.75f, "emitH" to 0.75f, "speed" to 0f, "noise" to 0f, "size" to 0.075f,
            "sizeVar" to 0f, "sizeStart" to 0.4f, "sizeEnd" to 1.1f, "colorMode" to 2f, "fadeIn" to 0.2f, "fadeOut" to 0.3f,
            "angleRLo" to -14f, "angleRHi" to 14f,
        )
        add(
            "Love", "Kisses", 0xFFFF2F5E, 0xFFFF8FA8, "Lips", null,
            "count" to 12f, "emitter" to 5f, "direction" to -90f, "spread" to 40f, "speed" to 0.12f, "size" to 0.12f,
            "sizeVar" to 0.4f, "sizeStart" to 0.4f, "sizeEnd" to 1.1f, "noise" to 0.1f, "colorMode" to 2f, "fadeIn" to 0.15f,
            "fadeOut" to 0.35f, "angleRLo" to -14f, "angleRHi" to 14f,
        )
        add(
            "Money & sweets", "Coin fountain", 0xFFFFE06B, 0xFFD9971E, "Coin", null,
            "count" to 40f, "emitter" to 0f, "direction" to -90f, "spread" to 45f, "speed" to 1.3f, "speedVar" to 0.3f,
            "gravity" to 1f, "size" to 0.055f, "sizeVar" to 0.3f, "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 0f, "spin" to 1f,
            "spinVar" to 1f, "colorMode" to 2f, "fadeIn" to 0f, "fadeOut" to 0.1f,
        )
        add(
            "Money & sweets", "Gem rain", 0xFF6FF0E0, 0xFFB57BFF, "Gem", null,
            "count" to 30f, "emitter" to 1f, "emitW" to 1.3f, "direction" to 90f, "spread" to 8f, "speed" to 1.2f, "size" to 0.06f,
            "sizeVar" to 0.5f, "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 0f, "spin" to 0.5f, "spinVar" to 1f, "colorMode" to 2f,
            "fadeIn" to 0f, "fadeOut" to 0.05f,
        )
        add(
            "Money & sweets", "Candy rain", 0xFFFFFFFF, 0xFFFFFFFF, "Candy", null,
            "count" to 32f, "emitter" to 1f, "emitW" to 1.3f, "direction" to 90f, "spread" to 14f, "speed" to 1.15f, "size" to 0.07f,
            "sizeVar" to 0.4f, "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 0.1f, "spin" to 1f, "spinVar" to 1f, "colorMode" to 3f,
            "fadeIn" to 0f, "fadeOut" to 0.05f,
        )
        add(
            "Comic & memes", "Smileys", 0xFFFFE14D, 0xFFFFC21F, "Smiley", null,
            "count" to 18f, "emitter" to 1f, "emitW" to 1.1f, "direction" to -90f, "spread" to 15f, "speed" to 1.15f,
            "size" to 0.09f, "sizeVar" to 0.4f, "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 0.4f, "noiseFreq" to 0.2f,
            "colorMode" to 2f, "fadeIn" to 0f, "fadeOut" to 0.06f, "angleRLo" to -14f, "angleRHi" to 14f,
        )
        add(
            "Comic & memes", "Question marks", 0xFFFFFFFF, 0xFFFFD54A, "Question mark", null,
            "count" to 9f, "emitter" to 2f, "emitW" to 0.6f, "emitH" to 0.3f, "direction" to -90f, "spread" to 50f, "speed" to 0.35f,
            "size" to 0.12f, "sizeVar" to 0.4f, "sizeStart" to 0.3f, "sizeEnd" to 1.1f, "noise" to 0.2f, "colorMode" to 2f,
            "fadeIn" to 0.1f, "fadeOut" to 0.3f, "angleRLo" to -14f, "angleRHi" to 14f,
        )
        add(
            "Comic & memes", "Alarm marks", 0xFFFF3B3B, 0xFFFFB02E, "Exclamation mark", null,
            "count" to 14f, "cycles" to 2f, "emitter" to 4f, "emitW" to 0.5f, "emitH" to 0.5f, "dirSpace" to 2f, "direction" to -90f,
            "spread" to 10f, "speed" to 0.25f, "drag" to 0.6f, "size" to 0.1f, "sizeVar" to 0.3f, "sizeStart" to 0.3f,
            "sizeEnd" to 1.1f, "noise" to 0f, "colorMode" to 2f, "fadeIn" to 0f, "fadeOut" to 0.4f, "angleRLo" to 0f,
            "angleRHi" to 0f,
        )
        add(
            "Spooky", "Skulls", 0xFFFFFFFF, 0xFFB9C2CC, "Skull", null,
            "count" to 14f, "emitter" to 1f, "emitW" to 0.7f, "direction" to -90f, "spread" to 20f, "speed" to 0.75f,
            "size" to 0.085f, "sizeVar" to 0.5f, "sizeStart" to 0.5f, "sizeEnd" to 1.1f, "noise" to 0.5f, "noiseFreq" to 0.2f,
            "colorMode" to 2f, "fadeIn" to 0.15f, "fadeOut" to 0.4f, "angleRLo" to -14f, "angleRHi" to 14f,
        )
        add(
            "Spooky", "Ghosts", 0xFFFFFFFF, 0xFFC9D6FF, "Ghost", null,
            "count" to 10f, "emitter" to 5f, "direction" to -90f, "spread" to 40f, "speed" to 0.35f, "size" to 0.12f,
            "sizeVar" to 0.5f, "sizeStart" to 0.8f, "sizeEnd" to 1.1f, "noise" to 0.7f, "noiseFreq" to 0.2f, "colorMode" to 2f,
            "opacity" to 0.75f, "fadeIn" to 0.3f, "fadeOut" to 0.35f, "angleRLo" to -14f, "angleRHi" to 14f,
        )
        add(
            "Spooky", "Bats", 0xFF8E7BB5, 0xFF54437A, "Bat", null,
            "count" to 16f, "emitter" to 0f, "spread" to 360f, "speed" to 0.75f, "speedVar" to 0.5f, "size" to 0.15f,
            "sizeVar" to 0.5f, "sizeStart" to 0.2f, "sizeEnd" to 1.1f, "noise" to 0.7f, "noiseFreq" to 0.6f, "colorMode" to 2f,
            "fadeIn" to 0.05f, "fadeOut" to 0.15f, "angleRLo" to -14f, "angleRHi" to 14f,
        )
        add(
            "Comic & memes", "Paw steps", 0xFF6B4A33, 0xFF9A6E4C, "Paw", null,
            "count" to 12f, "emitter" to 5f, "direction" to -90f, "spread" to 0f, "speed" to 0f, "size" to 0.08f, "sizeVar" to 0.2f,
            "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 0f, "colorMode" to 2f, "fadeIn" to 0.05f, "fadeOut" to 0.5f,
            "angleRLo" to -40f, "angleRHi" to 40f,
        )
        add(
            "Comic & memes", "Impact burst", 0xFFFFF3A0, 0xFFFF7A1F, "Impact", null,
            "count" to 8f, "cycles" to 2f, "life" to 0.5f, "emitter" to 2f, "emitW" to 0.6f, "emitH" to 0.6f, "speed" to 0.05f,
            "size" to 0.2f, "sizeVar" to 0.5f, "sizeStart" to 0.4f, "sizeEnd" to 1.1f, "noise" to 0f, "colorMode" to 2f,
            "fadeIn" to 0f, "fadeOut" to 0.35f,
        )
        add(
            "Comic & memes", "Ink splats", 0xFF1A1A22, 0xFF3A2C66, "Ink splat", null,
            "count" to 16f, "cycles" to 2f, "emitter" to 5f, "speed" to 0f, "size" to 0.13f, "sizeVar" to 0.7f, "sizeStart" to 0.7f,
            "sizeEnd" to 1f, "noise" to 0f, "colorMode" to 2f, "fadeIn" to 0.02f, "fadeOut" to 0.3f,
        )
        add(
            "Love", "Pixel hearts", 0xFFFF3355, 0xFFFF90A8, "Pixel heart", null,
            "count" to 20f, "emitter" to 1f, "emitW" to 0.6f, "direction" to -90f, "spread" to 10f, "speed" to 0.7f,
            "size" to 0.055f, "sizeVar" to 0.4f, "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 0f, "colorMode" to 2f,
            "fadeIn" to 0f, "fadeOut" to 0.3f, "angleRLo" to 0f, "angleRHi" to 0f,
        )
        add(
            "Stars & space", "Warp stars", 0xFFFFFFFF, 0xFF8FC6FF, "Pinpoint glow", "Warp",
            "count" to 110f, "cycles" to 2f, "emitter" to 2f, "emitW" to 0.12f, "emitH" to 0.12f, "dirSpace" to 2f,
            "direction" to -90f, "spread" to 0f, "speed" to 0.85f, "speedVar" to 0.3f, "size" to 0.036f, "sizeVar" to 0.7f,
            "sizeStart" to 0.2f, "sizeEnd" to 1.6f, "noise" to 0f, "colorMode" to 2f, "blend" to 1f, "fadeIn" to 0.2f,
            "fadeOut" to 0.1f, "trail" to 1f, "trailLen" to 0.05f, "trailWidth" to 0.8f,
        )
        add(
            "Stars & space", "Twinkling stars", 0xFFFFFFFF, 0xFFBFD4FF, "Twinkle", null,
            "count" to 70f, "emitter" to 5f, "speed" to 0f, "size" to 0.085f, "sizeVar" to 0.9f, "sizeStart" to 0.5f,
            "sizeEnd" to 0.8f, "noise" to 0f, "colorMode" to 2f, "blend" to 1f, "fadeIn" to 0.4f, "fadeOut" to 0.5f,
        )
        add(
            "Stars & space", "Shooting stars", 0xFFFFFFFF, 0xFF8FB8FF, "Starlight", "Comet",
            "count" to 7f, "cycles" to 2f, "life" to 0.5f, "emitter" to 5f, "direction" to 145f, "spread" to 6f, "speed" to 0.9f,
            "speedVar" to 0.3f, "size" to 0.035f, "sizeVar" to 0.5f, "sizeStart" to 1f, "sizeEnd" to 0.6f, "noise" to 0f,
            "colorMode" to 1f, "blend" to 1f, "fadeIn" to 0.1f, "fadeOut" to 0.4f, "trail" to 1f, "trailLen" to 0.12f,
            "trailWidth" to 0.9f,
        )
        add(
            "Stars & space", "Galaxy", 0xFFFFE7B8, 0xFF8C6BFF, "Pinpoint glow", "Soft fade",
            "count" to 200f, "emitter" to 2f, "emitW" to 0.9f, "emitH" to 0.9f, "dirSpace" to 2f, "direction" to 0f, "spread" to 0f,
            "speed" to 0.35f, "speedVar" to 0.2f, "size" to 0.036f, "sizeVar" to 0.8f, "sizeStart" to 1f, "sizeEnd" to 0.8f,
            "noise" to 0f, "colorMode" to 2f, "blend" to 1f, "fadeIn" to 0.3f, "fadeOut" to 0.35f, "trail" to 1f,
            "trailLen" to 0.06f, "trailWidth" to 0.8f,
            field = ForceField(id = "ffp", kind = ForceFields.SWIRL, strength = 0.5f, radius = 1.4f, falloff = 3),
        )
        add(
            "Stars & space", "Black hole", 0xFFFFD08A, 0xFFFF5A2E, "Hot core", "Fire comet",
            "count" to 90f, "emitter" to 4f, "emitW" to 0.9f, "emitH" to 0.9f, "dirSpace" to 2f, "direction" to 30f, "spread" to 6f,
            "speed" to 0.3f, "speedVar" to 0.1f, "size" to 0.035f, "sizeVar" to 0.6f, "sizeStart" to 1f, "sizeEnd" to 0.2f,
            "noise" to 0f, "colorMode" to 1f, "blend" to 1f, "fadeIn" to 0.25f, "fadeOut" to 0.15f, "trail" to 1f,
            "trailLen" to 0.12f, "trailWidth" to 0.8f,
            field = ForceField(id = "ffp", kind = ForceFields.ATTRACT, strength = 1f, radius = 1.3f, falloff = 3),
        )
        add(
            "Stars & space", "Saucers", 0xFF9AF5C8, 0xFFB8C4D6, "Flying saucer", null,
            "count" to 6f, "emitter" to 5f, "direction" to 0f, "spread" to 360f, "speed" to 0.4f, "size" to 0.13f, "sizeVar" to 0.4f,
            "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 0.6f, "noiseFreq" to 0.4f, "colorMode" to 2f, "fadeIn" to 0.15f,
            "fadeOut" to 0.15f, "angleRLo" to -14f, "angleRHi" to 14f,
        )
        add(
            "Bursts & debris", "Dust cloud", 0xFFB79B7A, 0xFF6E5B48, "Dust cloud", null,
            "count" to 34f, "emitter" to 1f, "emitW" to 0.5f, "direction" to -90f, "spread" to 150f, "speed" to 0.45f,
            "speedVar" to 0.5f, "drag" to 0.7f, "size" to 0.16f, "sizeVar" to 0.5f, "sizeStart" to 0.4f, "sizeEnd" to 1.6f,
            "noise" to 0.2f, "colorMode" to 2f, "opacity" to 0.55f, "fadeIn" to 0.05f, "fadeOut" to 0.65f, "spin" to 0.2f,
            "spinVar" to 1f,
        )
        add(
            "Bursts & debris", "Ice shards", 0xFFE6FBFF, 0xFF7FD3F5, "Ice crystal", null,
            "count" to 36f, "emitter" to 0f, "spread" to 360f, "speed" to 0.65f, "speedVar" to 0.5f, "drag" to 0.4f,
            "gravity" to 0.35f, "size" to 0.06f, "sizeVar" to 0.6f, "sizeStart" to 1f, "sizeEnd" to 0.8f, "noise" to 0f,
            "spin" to 1.5f, "spinVar" to 1f, "colorMode" to 2f, "fadeIn" to 0f, "fadeOut" to 0.25f,
        )
    }

    val values: List<Pair<String, Map<String, Float>>> = list.map { it.name to it.values }
    val colors: Map<String, Pair<Int, Int>> = list.associate { it.name to it.colors }
    val fields: Map<String, ForceField> = list.mapNotNull { p -> p.field?.let { p.name to it } }.toMap()
    /** The names in section [category]. */
    fun of(category: String): List<String> = list.filter { it.category == category }.map { it.name }
}
