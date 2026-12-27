package com.subspace.stickerlab.data

/**
 * What is typed into a menu's search: every word has to be found, in any order, by itself or as a word that means much the
 * same ([ALIKE]). A hit by name ranks above one by description only.
 */
class SearchWords(text: String) {
    internal val words = split(text)
    /** Per word: what means the same. */
    private val alike: List<Set<String>> = words.map { w -> ALIKE_OF[w] ?: ALIKE_OF[single(w)] ?: emptySet() }

    /** How well something called [names] (its own name first, then its category…) and described as [about] fits. */
    fun rank(names: List<String>, about: String = ""): Int {
        if (words.isEmpty()) return NONE
        var worst = BY_OWN
        var own: List<String>? = null
        var name: List<String>? = null
        var told: List<String>? = null
        for (i in words.indices) {
            val r = when {
                names.first().contains(words[i], ignoreCase = true) -> BY_OWN
                names.any { it.contains(words[i], ignoreCase = true) } -> BY_NAME
                (own ?: split(names.first()).also { own = it }).any { means(it, i) } -> OWN_MEANING
                (name ?: names.flatMap(::split).also { name = it }).any { means(it, i) } -> BY_MEANING
                about.isNotEmpty() && (told ?: split(about).also { told = it }).any { it.startsWith(words[i]) || means(it, i) } -> BY_TEXT
                else -> return NONE
            }
            if (r < worst) worst = r
        }
        return worst
    }

    internal fun means(word: String, i: Int, one: String = single(word)) = alike[i].let { a -> a.isNotEmpty() && (word in a || one in a) }

    companion object {
        const val NONE = 0
        /** Only the description says it. */
        const val BY_TEXT = 1
        const val BY_MEANING = 2
        /** Its own name says what means the same. */
        const val OWN_MEANING = 3
        /** By its category or a variant's name. */
        const val BY_NAME = 4
        const val BY_OWN = 5

        internal fun split(s: String): List<String> {
            val low = s.lowercase(); val out = ArrayList<String>()
            var from = -1
            for (i in 0..low.length) {
                if (i < low.length && low[i].isLetterOrDigit()) { if (from < 0) from = i } else if (from >= 0) { out += low.substring(from, i); from = -1 }
            }
            return out
        }

        /** Without the endings of plurals and verbs, roughly: "flames" as "flame", "shaking" as "shak(e)". */
        internal fun single(w: String): String = when {
            w.length > 4 && w.endsWith("ies") -> w.dropLast(3) + "y"
            w.length > 5 && w.endsWith("ing") -> w.dropLast(3).let { s -> if (s in ALIKE_OF) s else if (s + "e" in ALIKE_OF) s + "e" else if (s.length > 2 && s[s.length - 1] == s[s.length - 2]) s.dropLast(1) else s }
            w.length > 4 && w.endsWith("es") && w.dropLast(2) in ALIKE_OF -> w.dropLast(2)
            w.length > 3 && w.endsWith("s") && !w.endsWith("ss") -> w.dropLast(1)
            w.length > 4 && w.endsWith("ed") -> w.dropLast(2).let { s -> if (s + "e" in ALIKE_OF) s + "e" else s }
            else -> w
        }

        /** Words that mean much the same in these menus, a line per meaning; a word may be in several. */
        private val ALIKE = """
            shake jitter wobble tremble vibrate vibration quake rattle shiver earthquake judder
            fire flame burn ember blaze inferno torch bonfire campfire
            smoke fog mist haze steam vapor cloud
            water ocean sea wave liquid ripple underwater aqua splash pool
            rain drizzle storm shower raindrop downpour
            snow snowfall blizzard snowflake flurry
            ice frost frozen freeze icy
            lightning electric electricity thunder bolt spark voltage zap
            light glow shine flare beam ray luminous bloom lamp
            glow neon bloom aura halo luminous radiant
            sparkle glitter twinkle shimmer glint star spark
            star galaxy space cosmos cosmic nebula universe starfield constellation
            space planet orbit astronaut rocket
            blur soft defocus bokeh smooth unfocused
            sharp sharpen crisp clarity
            glitch corrupt datamosh broken error distort
            distort warp bend twist deform displace
            swirl twirl spiral vortex whirl whirlpool tornado
            spin rotate turn roll twirl rotation
            bounce jump hop spring boing
            swing sway pendulum rock dangle
            pulse beat throb heartbeat breathe
            zoom scale grow magnify enlarge
            shrink small tiny mini
            move slide drift travel float
            float hover levitate drift
            fall drop rain tumble
            fly flight soar wing bird
            explode explosion burst blast boom bang shatter
            shatter crack break broken fracture smash
            flash strobe blink flicker
            blink flicker twinkle
            fade dissolve vanish disappear appear transparent opacity
            reveal wipe appear transition
            border frame edge outline
            outline stroke contour border edge
            shadow shade dark drop
            dark black night shadow gloomy
            bright white light brightness exposure
            color colour hue tint recolor
            rainbow spectrum prism colorful multicolor
            gray grey monochrome desaturate bw
            invert negative inverse opposite
            old vintage retro antique aged sepia
            retro vintage vhs crt arcade 8bit 80s vaporwave synthwave
            vhs tape crt scanline tv television analog
            pixel pixelate 8bit mosaic blocky
            mosaic tile tiles pixel
            film movie cinema cinematic
            photo picture camera polaroid snapshot
            comic cartoon manga anime toon
            draw sketch pencil drawing doodle handdrawn scribble
            paint painting brush watercolor oil ink
            paper card cardboard origami
            text word letter type title caption
            write typewriter typing type
            love heart valentine kiss romance
            party confetti celebrate celebration birthday
            christmas xmas santa winter
            halloween spooky ghost scary horror creepy
            horror creepy scary blood
            magic spell wizard fairy enchanted mystic
            money cash coin dollar rich gold
            gold golden metal metallic
            metal metallic chrome steel iron silver
            glass crystal transparent window ice
            gem jewel diamond crystal
            hologram holographic iridescent foil
            slime goo ooze drip sticky
            drip melt ooze leak drop
            melt liquid drip
            flower blossom petal floral rose
            leaf leaves foliage autumn fall
            grass meadow lawn field
            tree forest wood jungle
            wind breeze gust air blow
            dust sand dirt particle
            bubble soap foam
            eye look stare gaze
            mirror reflect reflection symmetry symmetric
            kaleidoscope mandala symmetry
            repeat clone copy duplicate multiply
            trail echo afterimage ghost streak
            speed fast quick rush
            slow slowmo
            grid net mesh lattice
            dot dots halftone polka
            line stripe streak
            noise grain static
            scan radar hud interface
            hud interface ui overlay
            tech cyber digital futuristic scifi
            cyber cyberpunk neon hacker
            matrix hacker code digital
            game gaming arcade pixel
            meme funny lol
            anger angry mad rage
            sad cry tear
            sun sunlight sunny sunset
            sunset dusk dawn sunrise
            moon night lunar
            fisheye bulge lens sphere
            lens magnifier optic
            3d depth perspective parallax
            tilt lean skew slant
            squash squeeze stretch squish jelly
            jelly wobbly gummy elastic rubber
            random chaos scatter
            circle round ring
            square box rectangle block
            music audio sound equalizer
            cut slice split
            mask cutout stencil
        """.trimIndent().lines().map { it.trim().split(' ').toSet() }

        private val ALIKE_OF: Map<String, Set<String>> = HashMap<String, Set<String>>().apply {
            for (line in ALIKE) for (w in line) this[w] = this[w].orEmpty() + (line - w)
        }

        /**
         * [groups] (title → things) as the search shows them: what [rank] finds by name or meaning in its group, the closest
         * first (groups too); and what only its description fits, in one list.
         */
        fun <G, T> sort(groups: List<Pair<G, List<T>>>, rank: (G, T) -> Int): Pair<List<Pair<G, List<T>>>, List<T>> {
            val told = LinkedHashSet<T>()
            val named = groups.map { (g, l) ->
                val r = l.map { it to rank(g, it) }
                r.forEach { (t, n) -> if (n == BY_TEXT) told += t }
                g to r.filter { it.second > BY_TEXT }.sortedByDescending { it.second }
            }.filter { it.second.isNotEmpty() }.sortedByDescending { it.second.first().second }.map { (g, l) -> g to l.map { it.first } }
            told -= named.flatMap { it.second }.toSet()
            return named to told.toList()
        }
    }
}
