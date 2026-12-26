package com.subspace.stickerlab.data

import com.subspace.stickerlab.anim.BgStyles

/**
 * The background styles that also make sense in front of the picture (rain, light beams, static...):
 * listed a second time on the Screen space tab ([FxPage.SC_OVER]). Added from there they lie over the
 * picture on the screen, see-through where their ground color would be. In the menu such an entry is
 * the style's index + [OVER].
 */
object ScreenStyles {
    const val OVER = 100_000

    /** The groups of the page: title and the styles by name. */
    private val NAMES: List<Pair<String, List<String>>> = listOf(
        "Rain, snow & ice" to listOf(
            "Rainfall", "Rain on glass", "Glass droplets", "Raindrops", "Drizzle ripples", "Hailstorm", "Snowfall", "Snowflakes", "Snow swirl", "Snow squall",
            "Blizzard", "Frost", "Ice cracks", "Wind gusts", "Fog", "Fog banks", "Smoke", "Incense curls", "Storm flashes", "Lightning bolts",
        ),
        "Light over the picture" to listOf(
            "Lens flare", "God rays", "Light beams", "Sunbeams", "Sun rays", "Prism light", "Spotlights", "Stage lights", "Dramatic spotlight", "Light pillars",
            "Glow orbs", "Bokeh", "Hex bokeh", "Fireflies", "Sparkle field", "Gem sparkles", "Shoujo sparkles", "Glitter dust", "Dust", "Sparklers", "Fireworks",
            "Shooting stars", "Comet shower", "Caustics",
        ),
        "Static, glitch & HUD" to listOf(
            "Scanlines", "Holo scanlines", "CRT roll", "TV static", "Static bands", "Static roll", "VHS tracking", "Scan tear", "Line noise", "Glitch blocks", "Glitch shift",
            "Broken screen", "Shattered glass", "Scan grid", "HUD brackets", "Targeting rings", "Code rain", "Pixel rain", "Tesla arcs", "Paper grain",
        ),
        "Comic lines & falling things" to listOf(
            "Focus lines", "Rush lines", "Action lines", "Speed streaks", "Warp speed", "Manga rain", "Gloom lines", "Halftone vignette", "Shoujo flowers",
            "Falling leaves", "Falling petals", "Cherry blossoms", "Confetti fall", "Streamers", "Rising bubbles", "Bubble float", "Frosting drips",
        ),
    )

    val GROUPS: List<Pair<String, List<Int>>> by lazy { NAMES.map { (t, l) -> t to l.map { BgStyles.indexOf(it) }.filter { it >= 0 } } }

    /** Every style named above (a test checks that they exist). */
    val names: List<String> get() = NAMES.flatMap { it.second }

    /** Added weaker, as they cover the whole frame. */
    private val FAINT = mapOf(
        "Rain on glass" to 0.45f, "Frost" to 0.65f, "Ice cracks" to 0.4f, "Fog" to 0.6f, "God rays" to 0.7f, "Sunbeams" to 0.6f, "Prism light" to 0.4f,
        "CRT roll" to 0.5f, "Holo scanlines" to 0.5f, "TV static" to 0.5f, "Static bands" to 0.6f, "Static roll" to 0.6f, "VHS tracking" to 0.45f, "Scan tear" to 0.5f,
        "Glitch shift" to 0.6f, "Paper grain" to 0.35f,
    )

    /** The style of menu entry [entry] (with or without [OVER]). */
    fun style(entry: Int) = if (entry >= OVER) entry - OVER else entry

    /** The Background effect of menu entry [entry]: its style's name and colors; from the Screen space tab over the picture. */
    fun mod(entry: Int): VisualMod {
        val i = style(entry); val st = BgStyles.get(i)
        val m = VisualMod.create(ModType.BACKGROUND).copy(
            label = st.name, params = mapOf("style" to i.toFloat()),
            colors = mapOf("c1" to st.colors[0], "c2" to st.colors[1], "c3" to st.colors[2]),
        )
        return if (entry < OVER) m else m.copy(params = m.params + ("clear" to 1f), blend = ModBlend.OVER, screen = true, opacity = FAINT[st.name] ?: 1f)
    }

    /** The menu entry [m] was added as. */
    fun entry(m: VisualMod): Int = m.i("style") + if (m.screen == true && m.p("clear") > 0.5f) OVER else 0
}
