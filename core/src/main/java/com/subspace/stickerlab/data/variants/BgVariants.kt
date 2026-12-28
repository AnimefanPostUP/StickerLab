package com.subspace.stickerlab.data

import com.subspace.stickerlab.anim.BgStyles

/**
 * Variants of the Background effect, by the style they are of (by its name; styles are one effect
 * with a "style" setting, so these are no [FxFamily]). A style's variants are the ones listed here,
 * then the ones every style has ([common]).
 */
object BgVariants {
    private fun s(style: String, vararg all: FxVariant) = style to all.toList()

    /** Three colors (ground, middle, light) and settings. */
    private fun b(name: String, c1: Long, c2: Long, c3: Long, vararg params: Pair<String, Number>) =
        v(name, EffectType.BACKGROUND, *params, colors = mapOf("c1" to (0xFF000000 or c1), "c2" to (0xFF000000 or c2), "c3" to (0xFF000000 or c3)))

    val own: Map<String, List<FxVariant>> = mapOf(
        s("Layered hills",
            b("Rice terraces", 0xDDF3E4, 0x5FAE57, 0x1E4D2B, "detail" to 0.15f, "scale" to 0.6f), b("Canyon layers", 0xFFE1B0, 0xD9622B, 0x4A1710, "detail" to 0.75f), b("Glacier", 0xF4FCFF, 0x8CCBE8, 0x245A8A, "detail" to 1f),
            b("Paper cut", 0xFFF7EC, 0xF28482, 0x3D405B, "detail" to 0f), b("Torn paper", 0xFFFFFF, 0xE3B23C, 0x4E8098, "detail" to 0.5f, "scale" to 0.35f), b("Night mountains", 0x2B2D6E, 0x3B1E6E, 0x07060F, "detail" to 0.8f)),
        s("Waveform ridges", b("Neon ridges", 0x0A0618, 0xFF2FD0, 0xFF2FD0), b("Ink ridges", 0xF7F3E8, 0x20232B, 0x20232B), b("Wide session", 0x061A1F, 0x4DF0C0, 0x4DF0C0, "detail" to 0.95f)),
        s("Swaying reeds", b("Kelp forest", 0x03202B, 0x1D7F6A, 0xA8F0C8, "detail" to 0.1f, "scale" to 0.6f), b("Cattail pond", 0xBFD9C8, 0x6E8B3D, 0x5B3A1E, "detail" to 0.6f, "scale" to 0.35f), b("Swamp mist", 0x2A3A30, 0x4F6B4A, 0xC8D8B0, "soft" to 0.6f), b("Wheat", 0x8FC1E8, 0xD9A441, 0xFFE9A8, "scale" to 0.3f, "detail" to 0.4f)),
        s("Birch trunks", b("Autumn birches", 0x8A3B12, 0xE8963A, 0xFFF8EE), b("Night birches", 0x0B1026, 0x3A4A7A, 0xDCE6FF), b("Bare trunks", 0x3A2A1E, 0x7A5A3E, 0xC9A47A, "detail" to 0f)),
        s("Field rows", b("Tulip rows", 0x3A6B2B, 0xE8436E, 0xBFE3FF, "detail" to 0.2f), b("Green rows", 0x3B2A18, 0x5FAE3A, 0xD6F0FF), b("Desert furrows", 0x7A3B1A, 0xD98E4A, 0xFFE0B0, "detail" to 0.9f)),
        s("Flower meadow", b("Cornflowers", 0x2B5A2E, 0x86B84E, 0x3F63E0), b("Daisy meadow", 0x2E6B33, 0x7FC05A, 0xFFFFFF, "detail" to 0.8f), b("Night flowers", 0x0A1526, 0x1F4A4A, 0xC77DFF)),
        s("Tide pool", b("Lagoon", 0x5B4A3A, 0x2EC4B6, 0xFFFFFF, "detail" to 0.9f), b("Night pool", 0x080A14, 0x123A6B, 0x7DF9FF)),
        s("Beach foam", b("Black beach", 0x25262B, 0x3F7F93, 0xFFFFFF), b("Pink sand", 0xF7C9C0, 0x5FC7C0, 0xFFFFFF), b("Sunset shore", 0xC98A5B, 0xE8697A, 0xFFF0D0, "detail" to 0.9f)),
        s("Moonlit snow", b("Rosy snow", 0x5B2A5A, 0xE89AB8, 0xFFF6F0), b("Starry frost", 0x050A1E, 0x274C8F, 0xFFFFFF, "detail" to 1f)),
        s("Glowing jellies", b("Pink jellies", 0x12041F, 0xC02A8F, 0xFFD6F2), b("Long tentacles", 0x021414, 0x1FA38A, 0xD6FFF0, "detail" to 1f)),
        s("Storm billows", b("Ash and lava", 0x0E0A0C, 0x4A3A3E, 0xFF5A1E, "detail" to 0.8f), b("Sunset cloud tops", 0x4A3F7A, 0xF08FA8, 0xFFF3E0, "detail" to 0f), b("Violet storm", 0x0A0618, 0x4A3A8A, 0xE8D8FF, "speed" to 2)),
        s("Palm leaves", b("Autumn leaves", 0x3A1410, 0xC9502A, 0xFFD166), b("Blue jungle", 0x04142B, 0x1F5F8B, 0x7DE8E0), b("Pink leaves", 0x3A1430, 0xD9488F, 0xFFD6E0, "detail" to 0.1f)),
        s("Sushi conveyor", b("Salmon and slate", 0x1E2430, 0xFF8A5B, 0xFFFFFF, "speed" to 2), b("Matcha plates", 0x2B3A2A, 0x7FB04E, 0xFFFDF0)),
        s("Wrapped sweets", b("Mint sweets", 0xE6FFF6, 0x2BB59A, 0x0E4A5A), b("Midnight sweets", 0x14102B, 0xFFB02E, 0xFF4F8B)),
        s("Taco confetti", b("Spicy tacos", 0xC8102E, 0xF2B84B, 0x2E7D32, "detail" to 1f), b("Neon tacos", 0x140A2B, 0xFF9A3D, 0x3DFFB0)),
        s("Dumpling baskets", b("Extra steam", 0x5B2A14, 0xD9A45B, 0xFFFFFF, "detail" to 1f), b("Green dumplings", 0x3A2A1A, 0xC9A45B, 0xCDE8B0)),
        s("Popcorn", b("Caramel corn", 0x3A1E0E, 0xC9772B, 0xFFD98A), b("Blue box", 0x1F4FA8, 0xF2C84B, 0xFFFFF0)),
        s("Pancake flip", b("Blueberry pancakes", 0xE6DDF5, 0xA8622B, 0x4A4FA8, "detail" to 1f), b("Choc pancakes", 0xF7E3C8, 0x5B2E1A, 0xF7D9A0)),
        s("Latte art", b("Matcha latte", 0x1E3A1A, 0x7FA84E, 0xF7FFE8), b("Pink latte", 0x4A1430, 0xE87FA8, 0xFFF3F6), b("Many leaves", 0x3A1E0E, 0xA86A3A, 0xFFF1DC, "detail" to 1f)),
        s("Macaroni", b("Rainbow side", 0x2B1A4A, 0xFF7A3D, 0xFFE27A), b("Thin noodles", 0x8A1E1E, 0xF2C84B, 0xFFF3C8, "detail" to 0.1f)),
        s("Pretzels", b("Choc pretzels", 0xF7D9E0, 0x4A2416, 0xFFFFFF), b("Chunky pretzels", 0x2A4A6B, 0xC9803A, 0xFFFFFF, "detail" to 0.9f)),
        s("Jar shelf", b("Honey jars", 0x3B2416, 0xE89A1E, 0xFFF3C0), b("Lab flasks", 0x0E1A24, 0x2EE6A8, 0xE8FFF8, "detail" to 1f), b("Potion shelf", 0x140A24, 0x9A3DFF, 0xFFD6FF, "detail" to 0.9f)),
        s("Yarn tangle", b("Wool colors", 0x24303A, 0x3DA5C4, 0xF7E8C8), b("Red thread", 0x14060A, 0xC8102E, 0xFF8A8A, "detail" to 0.9f)),
        s("Sewing buttons", b("Candy buttons mix", 0x4A2A4A, 0xFF7AB6, 0xFFE27A), b("Coat buttons", 0x1E1A16, 0x6B4A2E, 0xD9B98A)),
        s("Stitched flowers", b("Blue stitches", 0xF3F6FA, 0x3F6FC0, 0x2F7D5B), b("On dark cloth", 0x24202B, 0xFF8FB0, 0x8FE0A8)),
        s("Quilled paper", b("Pastel coils", 0xFFFFFF, 0xF7B7C8, 0xA8C8F0), b("Tight coils", 0xFFF7EC, 0x2BA58A, 0xE8B23C, "detail" to 1f)),
        s("Server racks", b("Amber racks", 0x0E0A06, 0x7A3B0A, 0xFFB52E), b("Red alert", 0x0E0406, 0x7A0E1E, 0xFF5A5A, "detail" to 0.9f)),
        s("Satellite orbits", b("Mars orbits", 0x140604, 0xD9502A, 0xFFE0C0), b("Green radar globe", 0x02100A, 0x1FA85A, 0xD6FFE0, "detail" to 1f)),
        s("Neural net", b("Hot thoughts", 0x140608, 0xE8432A, 0xFFE27A, "speed" to 2), b("Calm net", 0xF3F6FA, 0x7F9FD0, 0x1F3A7A)),
        s("DNA ladders", b("Neon helix", 0x08040F, 0x3DFFB0, 0xFF3DD0), b("Lab white", 0xF7FAFC, 0x4C8DFF, 0xE8436E, "detail" to 0.9f)),
        s("Molecules", b("Bubble gum atoms", 0xFFE9F2, 0xFF6FA8, 0x6F7FFF), b("Big atoms", 0x0E1A14, 0x3DBE7A, 0xF0FFB0, "detail" to 1f)),
        s("Petri dish", b("Under the microscope", 0xE8F6FF, 0x5FA8D9, 0x2B4A8A, "detail" to 0f), b("Toxic culture", 0x14200E, 0x6FBF1E, 0xF0FF6F, "detail" to 1f)),
        s("Alien glyphs", b("Red glyphs", 0x100406, 0x8A1E1E, 0xFFB08A), b("Stone glyphs", 0x4A463E, 0x7A7466, 0xFFE9A8, "detail" to 0.9f)),
        s("Terrazzo", b("Dark terrazzo", 0x24262B, 0xE8A87C, 0xF7F3E8), b("Pastel terrazzo", 0xFFFDF8, 0xF7B7C8, 0x9AD0C2, "detail" to 0.2f), b("Broken tiles", 0xFFFFFF, 0x2F6FB5, 0x14304F, "detail" to 0f)),
        s("Brush strokes", b("Calligraphy", 0xF7F2E8, 0x14141A, 0x14141A, "detail" to 0.9f), b("Bright house paint", 0xFFFFFF, 0xFFD23F, 0x3BCEAC, "detail" to 0.2f)),
        s("Washi tapes", b("Night tapes", 0x1E1A2B, 0x7A6FF0, 0xFFB0D0), b("Fresh tapes", 0xFFFFFF, 0x7FD1AE, 0xFFB347)),
        s("Riso overprint", b("Riso green and pink", 0xFFFBF0, 0xFF5FA2, 0x0E7A5F), b("Coarse grain", 0xF7F3E8, 0xF2A900, 0x1F1A17, "detail" to 1f)),
        s("Pleats", b("Theatre curtain", 0x2B0508, 0xB0101E, 0xFF7A6A, "detail" to 0.2f), b("Blue satin", 0x0A1A3A, 0x3F6FD0, 0xDCE9FF), b("White linen", 0xB8B2A8, 0xE8E4DC, 0xFFFFFF, "detail" to 0.9f)),
        s("Rope weave", b("Red cord", 0x240608, 0xC8202E, 0xFFC0A8), b("Thick hemp", 0x2A1E14, 0xB0875A, 0xF0DDB8, "detail" to 1f)),
        s("Pointillist dawn", b("Pointillist sea", 0x0E2A4A, 0x3FA8C0, 0xFFF3C8), b("Pointillist field", 0x1E4A2A, 0xA8C04A, 0xFFE8A8, "detail" to 0.9f)),
        s("Zen garden", b("Moon garden", 0x1A1F2E, 0x6F7F9F, 0xE8F0FF), b("Fine rake", 0x5B4A3A, 0xE0CBA0, 0xFFF8E6, "detail" to 1f)),
        s("Julia spirals", b("Electric fractal", 0x020617, 0x2EC4FF, 0xFFFFFF, "detail" to 0.9f), b("Gold fractal", 0x140A02, 0xD98E1E, 0xFFF3C0, "scale" to 0.85f)),
        s("Layer cake", b("Choc cake", 0x24100A, 0x6B3A22, 0xF7E3C8), b("Rainbow frosting", 0xF7D98A, 0x7AD1F0, 0xFF9AC8, "detail" to 1f)),
        s("Salt flats", b("Blue hour flats", 0x14204A, 0x5F6FC0, 0xFFE0C8), b("Dry lake", 0x7A3B1A, 0xE8A860, 0xFFF3D6, "detail" to 1f)),
        s("Hazard floor", b("Red zone", 0x120A0C, 0x4A3A3E, 0xFF3B30), b("Blue hangar", 0x0A1220, 0x33506E, 0x5FD0FF, "detail" to 0.1f)),
        s("Cable bundles", b("Red and black", 0x0E0808, 0xC8202E, 0xFFD9A0), b("Thin cables", 0x14161A, 0x2BB59A, 0xFFE27A, "detail" to 1f)),
        // ---- ideas that are older styles in other colors ----
        s("Coral", b("Coral garden", 0x04263A, 0xFF6F61, 0xFFD9A0)),
        s("Bamboo", b("Bamboo wind", 0x1E3A1A, 0x7FB04E, 0xE8F7B0, "speed" to 2), b("Golden bamboo", 0x4A3010, 0xD9A441, 0xFFF0C0)),
        s("River stones", b("Wet mossy stones", 0x14201A, 0x4A5F4A, 0xA8D08A)),
        s("Noodles", b("Spaghetti", 0xB02A14, 0xF2C04B, 0xFFF0B8)),
        s("Syrup waffle", b("Waffle with syrup", 0x7A3B0E, 0xE0A04A, 0xFFE0A0)),
        s("Gummy rings", b("Cereal bowl", 0xFFF8EC, 0xF2923A, 0xE8436E)),
        s("Spheres", b("Gumballs", 0x2B1A4A, 0xFF4F6F, 0xFFFFFF, "scale" to 0.4f)),
        s("Quilt", b("Patchwork", 0xF7E8D0, 0xD9605A, 0x3F6F8A)),
        s("Circuit pulses", b("Circuit traffic", 0x08140E, 0x1F8A4A, 0xFFE27A, "speed" to 2)),
        s("Equalizer", b("Spectrum analyzer", 0x08040F, 0x2EE66F, 0xFF3B5A, "scale" to 0.35f)),
        s("Spinning moiré", b("Oscillation moiré", 0xF7F7F2, 0x1F1F24, 0x1F1F24, "scale" to 0.35f)),
        s("Fog banks", b("Cryo chamber", 0x0A2A4A, 0x6FC0E8, 0xF4FCFF, "speed" to 1)),
        s("Stargate ring", b("Reactor core", 0x02120A, 0x1FC05A, 0xE8FFD6)),
        s("Hyperspace", b("Cockpit streaks", 0x02040E, 0x6FA8FF, 0xFFFFFF, "speed" to 2)),
        s("Topography", b("Holo map", 0x031420, 0x1FC0D9, 0xD6FFFF)),
        s("Error windows", b("Terminal windows", 0x020A04, 0x0E3A1A, 0x3DFF7A)),
        s("Combed marbling", b("Suminagashi", 0xF7F3E8, 0x4A5A7A, 0x14182B)),
        s("Lava lamp", b("Merging blobs", 0xFFE3EE, 0xFF8FB0, 0xA88FFF), b("Metaball cells", 0x0A0A14, 0xFF6A2A, 0xFFE27A)),
        s("Halftone fade", b("Stippled gradient", 0xFFF7EC, 0x3D405B, 0xE07A5F, "scale" to 0.2f)),
        s("Quartz shards", b("Prism shards", 0x1A1040, 0x5FD0FF, 0xFFC0F0)),
        s("Zebra warp", b("Breathing op stripes", 0xFFFFFF, 0x0A0A0A, 0x0A0A0A, "scale" to 0.35f)),
        s("Wire terrain", b("Green wireframe", 0x020A06, 0x1FFF8A, 0xE8FFF0)),
        s("Wiggly worms", b("Rubber hose", 0xFFE27A, 0xE8432A, 0x14141A, "scale" to 0.65f)),
    )

    /** What every style can be turned into with its settings alone. */
    val common: List<FxVariant> = listOf(
        v("Small", EffectType.BACKGROUND, "scale" to 0.25f), v("Large", EffectType.BACKGROUND, "scale" to 0.75f),
        v("Slanted", EffectType.BACKGROUND, "angle" to 30f), v("Plain", EffectType.BACKGROUND, "detail" to 0.1f), v("Rich", EffectType.BACKGROUND, "detail" to 0.95f),
        v("Soft", EffectType.BACKGROUND, "soft" to 0.7f), v("Backwards", EffectType.BACKGROUND, "speed" to -1),
    )

    /** The variants of style [i], each with that style in it; also its colors the other way round. */
    fun of(i: Int): List<FxVariant> {
        val st = BgStyles.get(i)
        fun FxVariant.on() = FxVariant(name, type, params + ("style" to i.toFloat()), colors)
        val turned = FxVariant("Colors swapped", EffectType.BACKGROUND, emptyMap(), mapOf("c1" to st.colors[2], "c2" to st.colors[1], "c3" to st.colors[0]))
        return (own[st.name].orEmpty() + (if (st.flat) emptyList() else common) + turned).map { it.on() }
    }
}
