package com.subspace.stickerlab.anim

/** Which Background styles ([BgStyles]) are made of dots or lines that a particle shape or a trail texture can take the place of. */
object BgPicks {
    private val DOTS = setOf(
        "Dots", "Polka dots", "Offset dots", "Halftone fade", "Ring dots", "Pulse dots", "Confetti dots", "Glow grid dots", "Spheres", "Dust", "Rings", "Comic burst",
        "Pop art dots", "Disco", "Kaleido dots", "Gummy rings", "Candy buttons", "Ben-Day dots", "Halftone ripple", "Two-size dots", "Halftone vignette",
        "Pop art split", "Phased array", "Soft polka", "Moiré dots", "Pop targets", "Dots & stripes", "Pulsing rings", "Ripple dots", "Wave halftone", 
        "LED matrix", "Wave dots", "Circuit board", "Mandala dot rings", "Soda fizz", "Bubble tea", "Strawberry seeds", "Snow swirl", "Hailstorm", "Crystal lattice",
        "Circuit pulses", "Hermann grid", "Wrapping paper", "Sequins", "String lights", "Pepperoni", "Dotted circles", "Bokeh", "Bubbles", "Snowfall", "Fireflies",
        "Constellations", "Drizzle ripples", "Blizzard", "Glow orbs", "Snow squall", "Rising bubbles", "Bubble pop", "Bubble float", "Flower meadow", "Gem sparkles",
    )
    private val LINES = setOf(
        "Pinstripes", "Cross hatch", "Speed streaks", "Grid lines", "Blueprint", "Harlequin", "Radar", "Clock face", "Sine lines", "Crossing waves", "Retro grid",
        "Vaporwave", "Warp speed", "Hyperspace", "Comet shower", "Flower of life", "Dharma wheel", "Ornament rings", "Spirograph", "Incense curls", "Noodles",
        "Wind gusts", "Focus lines", "Screentone lines", "Crosshatch shade", "Shock zigzags", "Gloom lines", "Manga rain", "Inked waves", "Dots & stripes",
        "Pop art split", "Circuit pulses", "Holo globe", "Targeting rings", "Laser floor", "Wire terrain", "Signal waves", "Pastel plaid", "Pastel argyle",
        "Zigzag lines", "Stitches", "Overlapping circles", "Fish scales", "Breathing grid", "Argyle", "Graph paper", "Notebook", "Scan grid", "Data stream",
        "Oscilloscope", "Sonar", "Mandala", "Wavy grid", "String lights", "Neon lines", "Stripes", "Candy stripes", "Wavy stripes", "Zigzag", "Concentric rings",
        "Truchet arcs", "Truchet maze", "Circuit board",
    )
    private val dots by lazy { BgStyles.styles.indices.filter { BgStyles.styles[it].name in DOTS }.toSet() }
    private val lines by lazy { BgStyles.styles.indices.filter { BgStyles.styles[it].name in LINES }.toSet() }

    /** The shapes of the styles whose sparkles can be chosen ([hasSparkles]): the first is as they always were. */
    val SPARKLES = arrayOf("Glint", "Star", "Eight rays", "Diamond", "Cut gem", "Round")
    private val sparkle by lazy { BgStyles.indexOf("Gem sparkles") }

    /** Its sparkles have an amount and a shape of their own ("sparkAmount", "sparkShape"). */
    fun hasSparkles(style: Int) = style == sparkle

    fun hasDots(style: Int) = style in dots
    fun hasLines(style: Int) = style in lines
}
