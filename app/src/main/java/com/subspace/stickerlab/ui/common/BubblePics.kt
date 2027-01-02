package com.subspace.stickerlab.ui.common

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/** What the picture in a [BubbleSlider]'s box shows: what the value does to a small element. */
enum class BubblePic { PLAIN, BLUR, OPACITY, SIZE, COPIES, SOFTER, SHRINKS, DISTANCE, ANGLE, TURNS, HUE, MOVE_X, MOVE_Y, SQUISH, GLOW, OUTLINE, POINTS, DEPTH, SHADOW, VIVID, WAVE, SHAKE, SPEED,
    HEIGHT, WIDTH, TILT, TWIST, CONTRAST, DENSITY, GRAIN, VIGNETTE, CORNERS, TRAIL, DASHES, TIME, BOUNCE, SPACING, FADE, COLORS, SPARKLE, LEVEL, FALL, SEED, CYCLES, STEPS, CELLS, LAYERS, SPREAD, SHADE, BEND, RUNOUT, HALO, LINE, LINE_LONG, SPAN, REST,
    // what an effect does to the picture
    CUT, GLITCH, CHROMA, TINT, GRAYOUT, WARM, DROPS, FLAME, FROST, NIGHT, LAMP, SHEEN, MIRROR, PERSPECTIVE, FOLD, BRANCH, FILL, GROW, BUMPS, MARGIN, OPEN, WORN, BARS, DAMP,
    // so many of them, as many as the number says
    BANDS, ARMS, RAYS, PETALS, RINGS, SIDES,
    // red, green and blue at different times
    RGB_TURNS,
    // larger at one side only
    FOOT, NARROWS, ONE_SIDE,
    // how far it reaches around, where it stands, where the ground ends
    REACH, AT_HEIGHT, HORIZON,
    // what changes from one copy (ghost, row) to the next: [series]
    PER_SIZE, PER_SMALLER, PER_BLUR, PER_FADE, PER_TURN, PER_STEP, PER_DEPTH,
    // falling water and bubbles: [drawFluid]
    TURBULENCE, EDDY, WATERFALL, FALL_WIDE, POOL, SPLASH, SPRAY, FOAM, HONEY, BUBBLES, BUBBLE_SIZE, BUBBLE_MIX, BUBBLE_WOBBLE,
    // a gradient with waves
    GRAD_REPEAT, GRAD_SHIFT, WAVE_HIGH, WAVE_MANY, WAVE_SECOND, WAVE_LIGHT }

private val TILTED = Regex("tilt|slant|^lean$|^rocking$|^fan$")

// (the first that fits is taken)
private val PIC_WORDS = listOf(
    BubblePic.REACH to Regex("^((lamp|pull|heat|highlight|droplet|frost|depth|second layer|glow) )?reach(es)?( out)?$"),
    BubblePic.HORIZON to Regex("horizon$|^floor line$|(street|road|roof) level|water ?line$|^ground$"),
    BubblePic.FOOT to Regex("(wider|thicker|larger|higher) at the bottom"), BubblePic.NARROWS to Regex("narrower at the bottom"), BubblePic.ONE_SIDE to Regex("stronger (on one side|to the left)"),
    BubblePic.CORNERS to Regex("round(ed)? corners|corner round|^rounding$"),
    BubblePic.RGB_TURNS to Regex("red, green, blue one after|(red|blue|colors|channels) lag"),
    BubblePic.SHRINKS to Regex("shrinks while"),
    BubblePic.PER_SMALLER to Regex("thinner|thick to thin|taper|^narrows$"),
    BubblePic.SOFTER to Regex("softer further"),
    BubblePic.TURNS to Regex("(turn|spin|rotat|orbit|circle).*/ loop|^spin$|^tumble$"),
    BubblePic.SPEED to Regex("^speed$|gradient flow|^wind$|^travel$|^drift$|stronger when faster|(speed|moves|scroll|flow|travel|drift).*/ loop"),
    BubblePic.SPREAD to Regex("^(?!hue|angle|time|direction).*spread|scatter|dispers|drifts? apart|^(smoke|clouds?|puffs?|wisps|fog|steam)$"),
    BubblePic.SEED to Regex("\\bseed\\b|random|shuffle|big and small|other pattern"),
    BubblePic.STEPS to Regex("\\bsteps\\b|posteri|stop-motion"),
    // (parts of the time)
    BubblePic.SPAN to Regex("(flash|blink|burst|sweep|pulse) length|^on for$|\\(of the loop\\)"),
    BubblePic.REST to Regex("^rests|^hold( |$)|^pause$|^stays (for|there|open|folded|down|finished)|^(still|static) time$"),
    BubblePic.TIME to Regex("^time |delay|starts at|ends at|one after another|^start frame$|time$|^duration$"),
    BubblePic.HALO to Regex("^(?!.*(loop|blink|flicker|pulse|glowing edge)).*(\\bhalo|glow|\\baura\\b|^bloom$|\\(bloom\\))"),
    BubblePic.VIGNETTE to Regex("dark (corners|edges|rims?)|vignette|darken the"),
    BubblePic.CORNERS to Regex("round(ed|ness)|^corners$|^bevel$"),
    BubblePic.GRAIN to Regex("grain|dust|noise|dither|flecks|fibers|scratches|speck"),
    BubblePic.DASHES to Regex("dash|stitch|scanlines|streaks$|^bands$|banding"),
    BubblePic.RUNOUT to Regex("(fade|shade|shadow|reflection|beam|ray|smear|streak|stream) length|shade reaches|shadow reach"),
    BubblePic.TRAIL to Regex("(trail|tail|drip|stroke|run) length|^trails?$|afterimage|^smear$"),
    BubblePic.SPARKLE to Regex("^stars$|sparkl|twinkl|glitter"),
    BubblePic.CONTRAST to Regex("contrast|lifted blacks|^relief$"),
    BubblePic.COLORS to Regex("hue (range|drift|spread)|color (variety|range|bands|noise|left)|first hue|cooler|rainbow|second color"),
    BubblePic.FADE to Regex("^fades?( |$)|fade out"),
    BubblePic.SPACING to Regex("spacing|\\bgaps?\\b|space between|distance apart"),
    BubblePic.DENSITY to Regex("density|coverage|^amount$|^detail$|variety"),
    BubblePic.BOUNCE to Regex("bounc|bob height|^hop"),
    BubblePic.FALL to Regex("gravity|^falls$|^sag$|^drips$|^rain$"),
    BubblePic.TWIST to Regex("twist|swirl|^curl$|^coils$|^winding$"),
    BubblePic.LEVEL to Regex("threshold|tolerance|^level$|horizon|cut at|street level|^balance$"),
    BubblePic.BLUR to Regex("blur|soft|feather|falloff|out of focus|^haze$|^mist$|^fuzz$"),
    BubblePic.VIVID to Regex("saturation|vivid|color (strength|boost)|picture colou?rs?|^tint$|^warmth$"),
    BubblePic.BEND to Regex("^bends?( |$)|^bulge|^barrel|^curved?$"),
    BubblePic.SHADE to Regex("light and shad|^shad(e|ing)$|(fold|facet|edge|side) shading"),
    BubblePic.SHADOW to Regex("^shadow$|shadow strength"),
    BubblePic.GLOW to Regex("^(shine|gloss|highlight|light|flash|brightness|exposure|shimmer|midtones|glowing edge)$"),
    BubblePic.OUTLINE to Regex("^outline$|(outline|border|edge|rim|brim|bezel) (width|thickness)"),
    // (how thick and how long something thin is: other pictures than for the size of a thing)
    BubblePic.LINE to Regex("line (width|thickness|weight)|(stroke|wire|band|beam|thread|crack|streak|drip|stripe|ray|vein|seam|crease|groove|rope|cord|string|hair|tube|pipe|pen|brush|ribbon|strip|arc|grout|grid|yarn|tendril|bolt|branch|scratch) (width|thickness)|^thickness$"),
    BubblePic.LINE_LONG to Regex("^length$|(line|cord|rope|string|hair|arm|arc|thread|yarn|spike|needle|tentacle|tongue|wire|tassel|ribbon|stripe|tube|wick|whisker|antenna|leg) length"),
    BubblePic.DEPTH to Regex("(point|ridge|spike|notch) depth"),
    BubblePic.POINTS to Regex("^(points|sides|petals|spikes|rays|star points|corners count)$"),
    BubblePic.WAVE to Regex("\\bwav|wobbl|^sway|^swing$|ripple|^bobbing$|^breathing$"),
    BubblePic.SHAKE to Regex("shake|jitter|jagged|rough|crooked|ragged|uneven|^messy$|^crunch$|^flicker$"),
    BubblePic.TILT to TILTED,
    BubblePic.SQUISH to Regex("squash|squish|^stretch$"),
    BubblePic.OPACITY to Regex("dark|strongly|^ink$|opacity|strength|see-through|transparen|intensity"),
    BubblePic.COPIES to Regex("^(shadows|copies|lines|layers|echoes|number|rings|ghosts)$|\\bcount\\b|how many|number of|copies"),
    BubblePic.HEIGHT to Regex("height"),
    BubblePic.WIDTH to Regex("width$|window length|^reach$|^how far$"),
    BubblePic.SIZE to Regex("size|scale|zoom|radius|width|thick"),
    BubblePic.MOVE_X to Regex("^x$|^across$|left / right|(position|offset|anchor|panning|shift|frame|center|scale) x$|sideways"),
    BubblePic.MOVE_Y to Regex("^y$|^lift$|up / down|(position|offset|anchor|panning|shift|frame|center|scale) y$"),
    BubblePic.DISTANCE to Regex("distance|how far|lag apart|aberration|offset|shift"),
    BubblePic.LAYERS to Regex("depth"),
    BubblePic.CELLS to Regex("\\bcells?\\b|\\bgrid\\b|mosaic"),
    // (what counts something in the loop, then what counts things)
    BubblePic.CYCLES to Regex("loop$|per loop|^times|^(pulses|breaths|breathes|beats|flickers|flashes|blinks|flips|sweeps|swings|rounds|laps|turns|spins|slides|jumps|shimmers|glints|wiggles|bobs|drifts|passes|rises|flutters|runs round|orbit)$"),
    BubblePic.COPIES to Regex("repeats|^(stripes|rows|beams|drops|dots|pieces|sparks|lights|arms|bubbles|flowers|hearts|puffs|edge lines|columns|flowers|balls|leaves)$"),
    // (the rest by what the word is about; a number of such things is shown as so many planes: [COUNTED])
    BubblePic.TRAIL to Regex("trail"),
    BubblePic.SHADOW to Regex("(inner|drop|lift|fold|floor|hatched) shadows?|shadow falls"),
    BubblePic.SPEED to Regex("(speed|rate)$|^rate$|how fast|^(flow|flows|scroll|march|marches|crawl|creeping|motion|movement|sweep|slides?|line (flow|moves|rolls|travel)|sun travel|beam travel|blob travel|own drift|gusts of wind|wind stretch)$|moves$|drifts$"),
    BubblePic.CYCLES to Regex("^(swaps|shines|pulls|pulses|loops|twitches|pops|zaps|pans|whips|nods|morphs|gusts|bursts|crossings|flights|glides|rattles|chatters|crackles|scans|washes|boils?|swells|throbs|quakes|hits|flops|wags|tugs|dips|peeks|bows|flings|scrubs|crawls|gulps|sniffs|honks|winks|gasps|pokes|swallows|redraws|jiggles|settles|climbs|pumps|reps|kneads|unrolls|opens|zips|vibrations?|pauses|rewinds|skims|shrugs|slumps|winces|dabs|pinches|crumples|cinches|spring-backs|focus pulls|looks( around)?|variation|cycles|heartbeat|pulsing|pulse|blinking|breathe|throb|rounds of the light|moves round|walk round|slider runs|picked point runs|sound changes|channel changes|color changes|slide changes|button presses|laps in race|flips .*|bobs .*|flaps.*|blinks .*)$|(cycles|passes|sweeps|breathes|swings|sways)$"),
    BubblePic.TURNS to Regex("\\(±\\)|^(turn|turning|rotate|rotation|rotor flicker|tumbling|goes round|unwinding|windings|arm winding|curls?|roll|rolls|orbits|spirals)$|turns$|turns (per|round|back|while|on)|spin on the way|roll on the way|ray turning|turns of the spiral"),
    BubblePic.CHROMA to Regex("colou?rs? (come apart|split|fringe|bleed|smear|run together|flow together)|colors run together|misregist|misprint|out of place|channel skew|convergence|pools apart|images apart|double vision|split$|second ink|moiré"),
    BubblePic.GLITCH to Regex("glitch|out of line|tracking|interlac|scramble|jumble|wrong-colored|faults|data|corrupt|picture jump|slip$|lines hit|blockiness|block (edges|borders)|dropouts|drop-outs|gate weave|dead (lines|columns|dots)|swapped|visible block|failing|swipe smears"),
    BubblePic.CUT to Regex("\\bcuts?\\b|slices?|shard|\\btear|torn|tatters|\\bsplits?\\b|\\bbreaks?\\b|peeled|bite|into pieces|strips|segments|crumbs|in bundles|dismantl|loose|blinds|slats|chips|dismant|shatter|openings|seams?\\b"),
    BubblePic.FOLD to Regex("\\bfold|crease|crumpl|crinkl|wrinkl|pleat|pucker|accordion|page bend|frills|puckers|zigzag"),
    BubblePic.BRANCH to Regex("branch|\\bvein|\\bcrack|\\bfork|tendril|roots|filament|ferns|vines|threads?\\b|strands?|hairs?$|\\blashes|crystal edges|fibers?|squiggles"),
    BubblePic.FROST to Regex("frost|\\bice|icicle|snow|frozen|\\bcold\\b|\\bflakes"),
    BubblePic.FLAME to Regex("flame|\\bfire|\\bheat|burn|scorch|\\bchar|ember|\\blava|\\bhot\\b|erupt|\\bash$|\\bfry\\b|blast|smok|rage|candle|sizzle"),
    BubblePic.DROPS to Regex("drop(let|s|$)|\\bdrip|\\bwet|splash|splat|melt|slime|\\bgoo|\\bdew|slosh|\\bink (amount|tint)|overspray|spray|\\bwater|bleed|blot|blob|liquid|pour|leak|\\bwax|honey|spill|trickle|stain|sweat|running"),
    BubblePic.NIGHT to Regex("\\bnight|\\bmoon(?!.*(across|position))|dusk|dimm|^dim\\b|\\bdim\\b|stars at|city lights|lit windows"),
    BubblePic.WARM to Regex("temperature|\\bwarm|\\bcool|orange cast|golden|\\bcast$|morning|\\bflag$|magenta or green|tint \\(|color balance|temp"),
    BubblePic.GRAYOUT to Regex("\\bgray|sepia|faded|washed|wash out|muted|dull|bleach|drain|yellowing|milk|black and white|whiten|whites|only one color|lift(s|ed)? black|\\bold\\b|pastel|murky|crush"),
    BubblePic.TINT to Regex("tint|colou?r|\\bhue|painted|\\bpaint|dye|\\bred$|\\bgreen$|\\bblue$|\\b(red|blue|cyan|pink|sky|skin)( |$)|vibrance|gamma|lightness|\\btone$|\\blush|\\brosy"),
    BubblePic.MIRROR to Regex("reflect|mirror|kaleid|symmetr"),
    BubblePic.LAMP to Regex("\\blamps?|\\blights?\\b|sunlight|\\bspot(s|light)?\\b|\\bbeams?\\b|bright|projector|flare|backlight|shafts?|torch|moonlight|\\blit\\b|\\bsun\\b|ambient"),
    BubblePic.SHEEN to Regex("glint|sheen|shin[ye]|glare|metal|polish|glass|pearl|holo|gloss|varnish|glaze|facet|reflex|lacquer"),
    BubblePic.PERSPECTIVE to Regex("perspective|vanish|keystone|seen from|field of view|projection|\\bpole|look down|in the air|closer|toward the back|far(ther|side)?\\b|center across|visor|lens|askew|near and|narrow|tapers?|floor|road|ground|wide lens|\\baim\\b|refraction|magnif"),
    BubblePic.MARGIN to Regex("margin|padding|inset|\\bborder|\\bframe|bezel|\\bbox\\b|crop|protect|free middle|clear (middle|center|up)|\\bbacking|\\bmargins|black bars?|space beside|gap|still middle|middle kept|hollow|stays free"),
    BubblePic.OUTLINE to Regex("\\bedges?\\b|\\brims?\\b|outlines?|outer line|inner (line|lip|edge)|contour|line(s|work)?\\b|\\blip\\b"),
    BubblePic.OPEN to Regex("\\bopen|shutter|aperture|curtain|\\blids|mouth|\\bjaw|covers?$|closes|\\bdoor|zip"),
    BubblePic.FILL to Regex("\\bfill|\\bfull|level|filled|countdown|share|how much|segment|\\bpart$|progress|\\bhp\\b|charge|rating|limit|as strong"),
    BubblePic.GROW to Regex("grow|swell|swoll|\\bpop|reach|bigger|biggest|shrink|smaller|smallest|flatten|puff|inflat|expand|stretch|bloom|outward|inward|swallow|erupt|spill|close-up|\\bhead|\\bgets"),
    BubblePic.BUMPS to Regex("bump|relief|ridge|groove|weave|texture|emboss|\\bdent|\\bpits?\\b|\\bpore|lump|cloth|knit|felt|bevel|raise|lift|brick|tile|pebble|smooth|coarse|rough|hatch|pencil|chalk|crust|detail|tooth|fluff|fur"),
    BubblePic.WORN to Regex("worn|\\bwear|\\bage\\b|\\bdirt|smudge|smear|grime|rust|patina|patch|lichen|mottl|scrape|spots?$|specks?|\\bpits|tatter|moss|mud|irregular|fingerprint|sloppi|lost|leave out|holes?|missing|share"),
    BubblePic.DAMP to Regex("overshoot|spring|stiff|flopp|calms|settle|decay|\\blag\\b|recoil|snap|jolt|elastic|bounce|dies down|recover|damp|shiver|trembl|rattle|flutter|rumble|jerk|nervous|vibrat|dizz|banking|swerve|flex|soft landing|kick|whip|stagger|buzz|wiggle|head sway"),
    BubblePic.BARS to Regex("power|pressure|boost|punch|force|strong|harder|sensitiv|compress|visib|damage|crit|combo|overdo|sharp|crisp|clip|energy|loud|fierce|wild|chance|cursed|\\bshare\\b|\\bfine|dense|amount|\\bthin|\\brange|turbul"),
    BubblePic.MOVE_X to Regex("\\bacross|position|\\bpan\\b|\\bslide\\b|\\bside$|to side|from the side|aside|left|wanders?|wandering|roaming|side(ways)?\\b|sways?|pulls?\\b|starts?\\b|hops|\\bat$|place|where"),
    BubblePic.MOVE_Y to Regex("\\brise|\\bbob\\b|float|\\bhigher|\\blower|lowest|highest|droop|hang|\\bsink|climb|\\babove|\\bbelow|up and down|hover|jump|falls?\\b|\\bup\\b|pile|snowfall"),
    BubblePic.BEND to Regex("\\bbent|bends?\\b|curv|\\bbow|\\barch|warp|distort|weav|skew|curl|oval|round|shape|morph|swim"),
    BubblePic.GRAIN to Regex("grit|sugar|powder|sand|crackle|film|print|wash|dots|beads|pellet|crystal|pixel"),
    BubblePic.TRAIL to Regex("tail|streak|trail|smear|drag|ghost|frames (behind|back)|frames"),
    BubblePic.WAVE to Regex("billow|undul|rock(ing|s)|current|edd(y|ies)|flow"),
    BubblePic.SHADOW to Regex("shadow"),
    BubblePic.SHADE to Regex("\\bshade|depth"),
    BubblePic.CONTRAST to Regex("dark|black|exposure"),
    BubblePic.BLUR to Regex("focus|haze|\\bmush"),
    BubblePic.TWIST to Regex("spiral|coil|wind"),
    BubblePic.LINE_LONG to Regex("length$"),
    BubblePic.CORNERS to Regex("corner"),
    BubblePic.LAYERS to Regex("picture behind|show picture|second layer|overlap|also in front|background"),
    BubblePic.CELLS to Regex("pattern|squares|checker|mesh|mortar|grout|\\bnet$|\\bblocks$|solder"),
    BubblePic.FADE to Regex("fad(es|ing)"),
    BubblePic.DASHES to Regex("\\bbands?\\b|\\bbar\\b"),
    BubblePic.CYCLES to Regex("in bursts|how often"),
    BubblePic.GRAYOUT to Regex("whiteout"),
)

/** Where the rules by what a word is about begin in [PIC_WORDS]; for whole numbers only these of them count. */
private val LOOSE = PIC_WORDS.indexOfLast { it.first == BubblePic.COPIES } + 1
/** Numbers of things that stand in one figure: shown as that figure with so many of them. */
private val SO_MANY = listOf(
    BubblePic.BANDS to Regex("\\bbands$|\\bstripes$|stripe count|^striped"), BubblePic.ARMS to Regex("\\barms$|\\bswirls$|^tentacles$"), BubblePic.RAYS to Regex("\\brays$|^spokes$|^spikes$"),
    BubblePic.PETALS to Regex("^petals$|\\bblades$|\\blobes$"), BubblePic.RINGS to Regex("\\brings$|rings at once|^rings per"), BubblePic.SIDES to Regex("^sides$|^star sides$|^flat sides|^corners$"), BubblePic.DASHES to Regex("^dashes( \\(|$)"),
)
private val MOVING = Regex("/ loop|/ flash|\\b(moves?|moved|turns?|turning|runs?|crawls?|marche?s?|swings?|falling)\\b")

private val COUNTED = setOf(BubblePic.SPEED, BubblePic.CYCLES, BubblePic.TURNS, BubblePic.CUT, BubblePic.FOLD, BubblePic.BRANCH)

private val PER = Regex("per (copy|ghost|step|row|layer)|each copy|smaller on the way|(depth|blur) of the copies")

/** The picture of a value that adds up from copy to copy. */
private fun perPic(l: String): BubblePic? = when {
    !PER.containsMatchIn(l) -> null
    l.startsWith("smaller") || l.startsWith("shrink") -> BubblePic.PER_SMALLER
    Regex("^(size|grow|scale)").containsMatchIn(l) -> BubblePic.PER_SIZE
    Regex("blur|soft").containsMatchIn(l) -> BubblePic.PER_BLUR
    Regex("fade|opacity|strength").containsMatchIn(l) -> BubblePic.PER_FADE
    Regex("turn|tilt|rotat|angle").containsMatchIn(l) -> BubblePic.PER_TURN
    Regex("^(offset|step|shift|distance|spacing)").containsMatchIn(l) -> BubblePic.PER_STEP
    l.startsWith("depth") -> BubblePic.PER_DEPTH
    else -> null
}

// names no word above fits: the picture nearest to what they do
private val BY_NAME: Map<String, BubblePic> = listOf(
    BubblePic.BEND to "cord sag|hooked", BubblePic.PETALS to "rosebuds", BubblePic.MOVE_Y to "key dip|bottom only", BubblePic.TILT to "swing angle|camera roll", BubblePic.ANGLE to "tip angle",
    BubblePic.SHADE to "3d shading", BubblePic.SHEEN to "foil shimmer", BubblePic.SPACING to "stride", BubblePic.FOAM to "foam crest", BubblePic.BUMPS to "fabric nap", BubblePic.RINGS to "mid ring",
    BubblePic.MOVE_X to "slides along the element|impact x|steering|divider|highlights from|zone|turning point",
    BubblePic.MOVE_Y to "impact y|dip|swoop|down to|upper end|crowd top|stays low|nodding|pumping|head down",
    BubblePic.SPAN to "from|to|area|search area|only while it moves fast|second one lasts|blades take|time dark",
    BubblePic.GLOW to "white core|unlit ones|more highlights|spark|second flash|polarized|translucency|flickering|pulse ring|dimness",
    BubblePic.SPREAD to "angle spread|direction spread|petal fan|air",
    BubblePic.SPACING to "step|layer step|in rows|in neat rows|even lengths|row by row",
    BubblePic.REST to "stops|rest|pause at the ends|total stops|waiting points|stop one by one",
    BubblePic.POINTS to "tongues|spikiness|tongue point|blunt tip|teeth|notches|peak marks|ribbon ends",
    BubblePic.SQUISH to "wider ↔ taller|flatness|pressed in|do not fit",
    BubblePic.TIME to "time inverted|time spread|time of day at the start|player 2 later|phase|second beat|numerals",
    BubblePic.SEED to "panes differ|length variation|dice re-rolled|mixed stalks|generations",
    BubblePic.ANGLE to "follows a direction|straight front",
    BubblePic.TURNS to "blade turn|blades turn|pieces turn over in 3d|tumble|turns away|handles move",
    BubblePic.TILT to "tip over|tips over|sloped|held in the hand|pen swing|fling",
    BubblePic.BANDS to "scan stripes|stripe mix",
    BubblePic.BUMPS to "comb|combed|ironed|dry brush|keep the shading|pavement|pyrite|board",
    BubblePic.SHAKE to "scribble|choppiness|sickness",
    BubblePic.BEND to "bones|sides turn in|arc",
    BubblePic.TINT to "pigment|body|cabinet|tones run together|dapples|back of the page",
    BubblePic.OUTLINE to "boldness|roll sticks out|more in than out",
    BubblePic.LAYERS to "on the element|runs over the front|some pass in front|picture on the paper|how close|first peek|carry something",
    BubblePic.COPIES to "trees|cacti|joints|postmarks|streamers|fewer notes",
    BubblePic.SPARKLE to "small stars",
    BubblePic.LEVEL to "mute flat areas",
    BubblePic.DAMP to "solid",
    BubblePic.TURBULENCE to "turbulence|scene turbulence",
    BubblePic.EDDY to "eddies|eddy size",
    BubblePic.WATERFALL to "water|falls side by side",
    BubblePic.FALL_WIDE to "how wide|source width",
    BubblePic.POOL to "pool at the bottom",
    BubblePic.SPLASH to "splashes|splash|splashes on the ground",
    BubblePic.SPRAY to "spray|fine spray",
    BubblePic.FOAM to "foam|foam / line width",
    BubblePic.HONEY to "thick like honey",
    BubblePic.BUBBLES to "bubbles",
    BubblePic.BUBBLE_SIZE to "bubble size",
    BubblePic.BUBBLE_MIX to "mixed sizes",
    BubblePic.BUBBLE_WOBBLE to "bubbles wobble",
    BubblePic.GRAD_REPEAT to "repeats side by side",
    BubblePic.GRAD_SHIFT to "gradient shift",
    BubblePic.STEPS to "gray tones (0 = all)",
    BubblePic.SPARKLE to "light passes over",
    BubblePic.TINT to "reds lighter|greens lighter|blues lighter",
    BubblePic.CONTRAST to "negative|solarize",
    BubblePic.COLORS to "hues around it|one color stays|color left",
    BubblePic.WAVE_HIGH to "height of the waves",
    BubblePic.WAVE_MANY to "waves side by side",
    BubblePic.WAVE_SECOND to "second wave|second wave on top",
    BubblePic.WAVE_LIGHT to "light on the waves",
).flatMap { (pic, names) -> names.split('|').map { it to pic } }.toMap()

/** The picture for a value, by its name and how its number is written; [whole] numbers without one of their own count something. */
fun bubblePicOf(label: String, format: String = "", whole: Boolean = false): BubblePic {
    val l = label.trim().lowercase()
    BY_NAME[l]?.takeIf { it >= BubblePic.TURBULENCE }?.let { return it }
    if (whole && !MOVING.containsMatchIn(l)) SO_MANY.firstOrNull { it.second.containsMatchIn(l) }?.let { return it.first }
    perPic(l)?.let { return it }
    if (format.contains("°")) return if (Regex("\\bhue\\b").containsMatchIn(l)) BubblePic.HUE else if (TILTED.containsMatchIn(l)) BubblePic.TILT else BubblePic.ANGLE
    BY_NAME[l.substringBefore(" (")]?.let { return it }
    if (l.startsWith("time ")) return BubblePic.PLAIN
    return PIC_WORDS.withIndex().firstOrNull { (i, w) -> (!whole || i < LOOSE || w.first in COUNTED) && w.second.containsMatchIn(l) }?.value?.first ?: if (whole) BubblePic.COPIES else BubblePic.PLAIN
}

private val SHORT = mapOf("Red, green, blue one after another" to "RGB in turn", "Red and blue lag apart" to "RGB lag apart", 
    "Stop-motion poses / loop (0 = smooth)" to "Stop-motion", "Fade in and out over the loop" to "Fade", "Fades in and out" to "Fade",
    "Shadow size" to "Size", "Softer further away" to "Softer", "Shrinks while the element is up" to "Shrinks", "Light turns / loop" to "Turns",
    "Bends up a wall" to "Up a wall", "Pattern size" to "Pattern", "Shadow color" to "Shadow", "Last shadow's color (see-through = same)" to "Last one",
    "Gradient from" to "From", "Gradient middle (see-through = none)" to "Middle", "Gradient to" to "To", "Gradient angle" to "Angle", "Gradient repeats" to "Repeats",
    "Gradient moves / loop" to "Moves", "Gradient strength" to "Strength",
    "Pool at the bottom" to "Pool", "Runs over the front" to "In front", "Some pass in front" to "In front", "Light on the waves" to "Light", "Repeats side by side" to "Repeats", "Light passes over" to "Sweep", "Hues around it" to "Around it", "One color stays" to "One stays", "Pattern strength" to "Strength", "Color comes back / loop" to "Color back", "Height of the waves" to "Wave height", "Waves side by side" to "Waves", "Bubbles wobble" to "Wobble", "Thick like honey" to "Honey", "Falls side by side" to "Falls", "Hide the mask source" to "Hide source", "Gradient shift" to "Shift",
)

/** A name short enough for under a bubble: without what stands in brackets behind it. */
internal fun bubbleName(label: String): String = SHORT[label] ?: label.substringBefore(" (").substringBefore(" / loop").removeSuffix(" color").ifBlank { label }

/** [t]: the value 0..1 of its range (it may swing over a little), [v] itself, [zero]: where 0 is, [angle] (degrees) of the same effect when it has one, [time] in seconds, [lift] 0..1, [sun]: an angle is where light comes from, else simply a direction. */
internal class BubbleLook(val t: Float, val v: Float, val zero: Float, val whole: Boolean, val angle: Float, val time: Float, val lift: Float, val sun: Boolean = false)

private const val RAD = (PI / 180).toFloat()
private val SUN = Color(0xFFFFD35C)
private val HALO_IN = Color(0xFFFFE066)
private val HALO_OUT = Color(0xFFA64DFF)

private fun up(k: BubbleLook) = if (k.t > 0f) k.lift else 0.5f
/** The number of [k] itself within [least]..[most]; one that is not whole: by where it is in its range. */
private fun many(k: BubbleLook, least: Int, most: Int): Int = (if (k.whole) abs(k.v.roundToInt()) else 1 + (k.t * 6).roundToInt()).coerceIn(least, most)

/** So many planes stand for a count: itself up to 8, beyond that slowly more. */
private fun copies(k: BubbleLook): Float = if (k.whole) abs(k.v).let { if (it <= 8f) it else 8f + 6f * k.t.coerceIn(0f, 1f) } else 1f + 7f * k.t.coerceIn(0f, 1f)

/** A disc whose edge is soft by [b] (0..1). */
private fun DrawScope.soft(x: Float, y: Float, r: Float, b: Float, a: Float, c: Color) {
    val big = r * (1f + 0.55f * b)
    if (big <= 0f || a <= 0f) return
    val core = ((1f - b).coerceAtLeast(0f) * r / big).coerceIn(0f, 0.99f)
    drawCircle(Brush.radialGradient(0f to c, core to c, 1f to c.copy(alpha = if (b < 0.02f) c.alpha else 0f), center = Offset(x, y), radius = big), big, Offset(x, y), alpha = a.coerceIn(0f, 1f))
}

private fun DrawScope.sun(x: Float, y: Float) {
    drawCircle(SUN, 7f, Offset(x, y))
    for (i in 0 until 8) { val a = i * 45 * RAD; drawLine(SUN, Offset(x + 10f * cos(a), y + 10f * sin(a)), Offset(x + 14f * cos(a), y + 14f * sin(a)), 3f, StrokeCap.Round) }
}

/** The small element itself: a square with round corners, [r] half its width. */
private fun DrawScope.piece(x: Float, y: Float, r: Float, c: Color, line: Color, a: Float = 1f) {
    val at = Offset(x - r, y - r); val size = Size(2 * r, 2 * r); val round = CornerRadius(r * 0.4f)
    drawRoundRect(c, at, size, round, alpha = a)
    drawRoundRect(line, at, size, round, style = Stroke(3f), alpha = a)
}

/** A closed shape of [n] points around the middle, each as far out as [r] says for its number. */
private fun round(n: Int, r: (Int) -> Float) = Path().apply {
    for (q in 0 until n) { val a = 2 * PI.toFloat() * q / n; val d = r(q); val x = 50f + d * sin(a); val y = 50f - d * cos(a); if (q == 0) moveTo(x, y) else lineTo(x, y) }
    close()
}

/** Where the clouds of [BubblePic.SPREAD] drift. */
private val SPREAD_WAYS = listOf(Offset(0f, 0f), Offset(-0.95f, -0.75f), Offset(0.95f, -0.6f), Offset(-0.85f, 0.85f), Offset(0.9f, 0.95f))

/** A flat cloud 50 wide around [x], [y]. */
private fun cloud(x: Float, y: Float) = Path().apply {
    fun puff(dx: Float, dy: Float, r: Float) = addOval(androidx.compose.ui.geometry.Rect(Offset(x + dx, y + dy), r))
    puff(-14f, 5f, 11f); puff(-3f, -5f, 14f); puff(13f, 3f, 12f)
    addRoundRect(androidx.compose.ui.geometry.RoundRect(x - 25f, y + 1f, x + 25f, y + 16f, CornerRadius(7.5f)))
}

/** Four copies behind each other, seen from the side with the first in front at the left: every step back gets more of what [pic] is about, [by] -1..1. */
private fun DrawScope.series(pic: BubblePic, by: Float, front: Color, ink: Color, line: Color) {
    val grow = when (pic) { BubblePic.PER_SIZE -> by; BubblePic.PER_SMALLER -> -by; else -> 0f }
    val gap = if (pic == BubblePic.PER_STEP) 3f + 17f * abs(by) else 16f
    val r0 = when { grow > 0f -> 20f - 9f * grow; pic == BubblePic.PER_TURN -> 16f; else -> 20f }
    val left = 50f - 1.5f * gap
    for (q in 3 downTo 0) {
        val x = left + q * gap; val c = androidx.compose.ui.graphics.lerp(front, ink, 0.2f * q)
        val r = (r0 * (1f + 0.25f * grow * q) * (if (grow > 0f) 1f + 0.12f * grow * q else 1f) * (if (pic == BubblePic.PER_DEPTH) 1f - 0.13f * by * q else 1f)).coerceAtLeast(2f)
        val y = if (pic == BubblePic.PER_DEPTH) 50f - (q - 1.5f) * 13f * by else 50f
        when (pic) {
            BubblePic.PER_BLUR -> soft(x, y, r, (q * 0.34f * abs(by)).coerceIn(0f, 1f), 0.95f, c)
            BubblePic.PER_TURN -> rotate(q * 28f * by, Offset(x, y)) { piece(x, y, r, c, line) }
            else -> {
                val a = if (pic == BubblePic.PER_FADE) 1f - 0.31f * q * abs(by) else 1f
                drawCircle(c, r, Offset(x, y), alpha = a); drawCircle(line, r, Offset(x, y), style = Stroke(3f), alpha = a)
            }
        }
    }
}

private val DASHES = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

/** The slider itself: a light in [accent], strong in the middle and gone at both sides, from its bottom (from 0 where the range has one in it) up to [t]. Nothing around it. */
internal fun DrawScope.drawFill(t: Float, zero: Float, accent: Color, hue: Boolean) {
    val h = size.height
    fun sides(c: Color, a: Float) = Brush.horizontalGradient(0f to c.copy(alpha = 0f), 0.22f to c.copy(alpha = a * 0.55f), 0.5f to c.copy(alpha = a), 0.78f to c.copy(alpha = a * 0.55f), 1f to c.copy(alpha = 0f))
    if (hue) {
        val y = h * (1f - t); val edge = 2.dp.toPx(); val all = androidx.compose.ui.geometry.Rect(Offset.Zero, size)
        drawContext.canvas.saveLayer(all, androidx.compose.ui.graphics.Paint())
        drawRect(Brush.verticalGradient((0..6).map { Color.hsv((360f - it * 60f) % 360f, 0.7f, 0.85f) }))
        drawRect(Color.White, Offset(0f, (y - edge / 2).coerceIn(0f, h - edge)), Size(size.width, edge))
        drawRect(sides(Color.Black, 1f), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
        drawContext.canvas.restore()
        return
    }
    // (never nothing: a slider at its start still shows where it is)
    val least = 3.dp.toPx(); val y = h * (1f - t); val z = h * (1f - zero); val high = maxOf(abs(y - z), least)
    drawRect(sides(accent, 0.85f), Offset(0f, (if (abs(y - z) < least) z - least / 2 else min(y, z)).coerceIn(0f, h - high)), Size(size.width, high))
    if (zero > 0f) drawRect(sides(Color.White, 0.6f), Offset(0f, z - 0.5.dp.toPx()), Size(size.width, 1.dp.toPx()))
}

/** The things themselves in the pictures. */
private val WHITE = Color(0xFFF3F5FA)

/** The two colors of a picture: white, and the light tone of what the setting changes. Null: gray (a thing with its shadow, clouds, brightness itself) or colors of its own. */
private fun tonesOf(pic: BubblePic): Pair<Color, Color>? = when (pic) {
    // (colors of their own)
    BubblePic.RGB_TURNS, BubblePic.CHROMA, BubblePic.GLITCH, BubblePic.TINT, BubblePic.GRAYOUT, BubblePic.WARM, BubblePic.NIGHT, BubblePic.FLAME, BubblePic.HUE, BubblePic.VIVID, BubblePic.COLORS, BubblePic.HALO, BubblePic.SHADE,
    BubblePic.CONTRAST, BubblePic.SHADOW, BubblePic.VIGNETTE -> null
    // (water and ice)
    BubblePic.FROST, BubblePic.DROPS, BubblePic.FILL -> WHITE to BoxKind.TRANSFORM.mark
    else -> WHITE to BoxKind.of(pic).mark
}

/** The picture of [pic] in the middle of the canvas: the element with a line in [line] around it, its shadow in [ink]; [plain]: what has no color of its own ([tonesOf]). */
internal fun DrawScope.drawBubble(pic: BubblePic, k: BubbleLook, plain: Color, ink: Color, line: Color) {
    // its colors: [front] for the thing itself, [mark] for what stands beside it (darker on a light ground)
    val tones = tonesOf(pic); val day = plain.luminance() < 0.5f
    fun tone(c: Color) = if (day) androidx.compose.ui.graphics.lerp(c, Color.Black, 0.38f) else c
    val front = tones?.let { tone(it.first) } ?: plain; val mark = tones?.let { tone(it.second) } ?: ink
    val s = min(size.width, size.height) / 100f
    translate((size.width - 100f * s) / 2, (size.height - 100f * s) / 2) { scale(s, s, Offset.Zero) {
        val a = k.angle * RAD; val t = k.t.coerceIn(0f, 1f)
        when (pic) {
            // cut from top to bottom, the pieces apart: as many as the number says, or further apart
            BubblePic.CUT -> {
                val n = if (k.whole) abs(k.v.roundToInt()).coerceIn(1, 9) else 4; val far = if (k.whole) min(8f, 26f / n) else 9f * t
                val w = 58f / n; val left = 50f - (58f + far * (n - 1)) / 2
                for (q in 0 until n) {
                    val x = left + q * (w + far); val y = 20f + (if (n == 1) 0f else (if (q % 2 == 0) -1f else 1f) * 0.8f * far)
                    // (slanted cuts)
                    val a0 = if (q == 0) 0f else 3f; val a1 = if (q == n - 1) 0f else 3f
                    val body = Path().apply { moveTo(x + a0, y); lineTo(x + w + a1, y); lineTo(x + w - a1, y + 60f); lineTo(x - a0, y + 60f); close() }
                    drawPath(body, if (q % 2 == 0) front else mark); if (far > 0.5f) drawPath(body, line, style = Stroke(2f, join = StrokeJoin.Round))
                }
            }
            // rows of it pushed out of place, with colors at their ends
            BubblePic.GLITCH -> for ((q, by) in listOf(-0.3f, 0.9f, -1f, 0.5f, -0.6f).withIndex()) {
                val y = 16f + q * 14f; val x = 24f + by * 20f * t
                if (t > 0.01f) { drawRect(Color(0xFFFF3D6E), Offset(x - 7f * t, y), Size(52f, 12.5f)); drawRect(Color(0xFF2FE6FF), Offset(x + 7f * t, y), Size(52f, 12.5f)) }
                drawRect(plain, Offset(x, y), Size(52f, if (t > 0.01f) 12.5f else 14.2f))
            }
            // red, green and blue come apart
            BubblePic.CHROMA -> for ((q, c) in listOf(Color(0xFFFF2020), Color(0xFF20FF20), Color(0xFF3040FF)).withIndex()) {
                val b = (q * 120f - 90f) * RAD; drawCircle(c, 26f, Offset(50f + 17f * t * cos(b), 50f + 17f * t * sin(b)), alpha = if (day) 0.6f else 1f, blendMode = if (day) BlendMode.SrcOver else BlendMode.Plus)
            }
            // a gray thing painted over from the left
            BubblePic.TINT -> {
                drawRoundRect(Color(0xFFA9ABB4), Offset(16f, 18f), Size(68f, 64f), CornerRadius(12f))
                drawRoundRect(Brush.linearGradient(listOf(Color(0xFFFF5FA2), Color(0xFFFFA23D), Color(0xFF7C6BFF)), Offset(16f, 18f), Offset(84f, 82f)), Offset(16f, 18f), Size(68f, 64f), CornerRadius(12f), alpha = t)
                drawRoundRect(plain, Offset(16f, 18f), Size(68f, 64f), CornerRadius(12f), style = Stroke(3.5f))
            }
            // stripes that lose their color
            BubblePic.GRAYOUT -> for ((q, c) in listOf(Color(0xFFFF5F6E), Color(0xFFFFC83D), Color(0xFF46D17F), Color(0xFF4C9BFF)).withIndex()) {
                val gray = Color(0xFFB4B6BE); drawRoundRect(androidx.compose.ui.graphics.lerp(c, gray, t), Offset(14f + 18.5f * q, 16f), Size(16.5f, 68f), CornerRadius(4f))
            }
            // a thermometer: blue, then red
            BubblePic.WARM -> {
                val c = androidx.compose.ui.graphics.lerp(Color(0xFF3D9BFF), Color(0xFFFF5A36), t)
                drawLine(plain, Offset(50f, 14f), Offset(50f, 70f), 22f, StrokeCap.Round); drawCircle(plain, 20f, Offset(50f, 76f))
                drawLine(line, Offset(50f, 14f), Offset(50f, 70f), 15f, StrokeCap.Round); drawCircle(c, 15f, Offset(50f, 76f)); drawLine(c, Offset(50f, 70f), Offset(50f, 62f - 46f * t), 11f, StrokeCap.Round)
                for (q in 0..3) drawLine(plain, Offset(68f, 18f + 14f * q), Offset(76f, 18f + 14f * q), 4f, StrokeCap.Round)
            }
            BubblePic.DROPS -> {
                fun drop(x: Float, y: Float, r: Float, c: Color) { if (r > 1f) { drawPath(Path().apply { moveTo(x, y - 1.9f * r); cubicTo(x + 0.35f * r, y - r, x + r, y - 0.55f * r, x + r, y + 0.1f * r); arcTo(androidx.compose.ui.geometry.Rect(x - r, y - 0.9f * r, x + r, y + 1.1f * r), 0f, 180f, false); cubicTo(x - r, y - 0.55f * r, x - 0.35f * r, y - r, x, y - 1.9f * r); close() }, c); drawCircle(Color.White, r * 0.2f, Offset(x - 0.42f * r, y + 0.2f * r), alpha = 0.8f) } }
                drop(24f, 40f, 15f * ((t - 0.25f) / 0.6f).coerceIn(0f, 1f), mark); drop(80f, 34f, 13f * ((t - 0.5f) / 0.5f).coerceIn(0f, 1f), mark); drop(52f, 60f, 10f + 22f * t, front)
            }
            BubblePic.FLAME -> {
                fun flame(q: Float, c: Color) = drawPath(Path().apply { moveTo(50f, 92f - 86f * q); cubicTo(56f, 92f - 60f * q, 50f + 34f * q, 92f - 48f * q, 50f + 31f * q, 92f - 24f * q); cubicTo(50f + 28f * q, 92f - 6f * q, 50f + 14f * q, 92f, 50f, 92f); cubicTo(50f - 16f * q, 92f, 50f - 30f * q, 92f - 8f * q, 50f - 31f * q, 92f - 28f * q); cubicTo(50f - 31f * q, 92f - 42f * q, 50f - 20f * q, 92f - 48f * q, 50f - 16f * q, 92f - 58f * q); cubicTo(50f - 8f * q, 92f - 52f * q, 47f, 92f - 66f * q, 50f, 92f - 86f * q); close() }, c)
                val q = 0.3f + 0.7f * t; flame(q, Color(0xFFFF6A2B)); flame(q * 0.66f, Color(0xFFFFB42E)); flame(q * 0.36f, Color(0xFFFFF0A0))
            }
            BubblePic.FROST -> for (q in 0 until 6) rotate(q * 60f, Offset(50f, 50f)) {
                val r = 14f + 30f * t; drawLine(front, Offset(50f, 50f), Offset(50f, 50f - r), 5f, StrokeCap.Round)
                for ((far, w) in listOf(0.45f to 11f, 0.75f to 9f)) { val y = 50f - r * far; for (x in listOf(-1f, 1f)) drawLine(mark, Offset(50f, y), Offset(50f + x * w * t, y - w * 0.8f * t), 4f, StrokeCap.Round) }
            }
            // the sky gets dark, the moon and the stars come out
            BubblePic.NIGHT -> {
                drawRoundRect(androidx.compose.ui.graphics.lerp(Color(0xFF7CC8FF), Color(0xFF141C48), t), Offset(8f, 12f), Size(84f, 76f), CornerRadius(12f))
                val moon = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(46f, 50f), 24f)) }; val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(46f + 6f + 14f * t, 50f - 8f * t - 2f), 21f)) }
                if (t < 0.05f) drawPath(moon, SUN) else drawPath(Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, moon, bite), androidx.compose.ui.graphics.lerp(SUN, Color(0xFFFFF6CF), t))
                for ((q, at) in listOf(Offset(78f, 26f), Offset(20f, 24f), Offset(80f, 72f), Offset(66f, 40f)).withIndex()) drawCircle(Color.White, 3.2f, at, alpha = (t * 4f - q).coerceIn(0f, 1f))
            }
            // a lamp and what it lights
            BubblePic.LAMP -> {
                val w = 12f + 30f * t
                drawPath(Path().apply { moveTo(43f, 30f); lineTo(57f, 30f); lineTo(50f + w, 86f); lineTo(50f - w, 86f); close() }, Brush.verticalGradient(listOf(front, front.copy(alpha = 0.15f)), startY = 28f, endY = 88f), alpha = 0.15f + 0.8f * t)
                drawOval(front, Offset(50f - w, 80f), Size(2 * w, 12f), alpha = 0.15f + 0.75f * t)
                drawPath(Path().apply { moveTo(42f, 10f); lineTo(58f, 10f); lineTo(66f, 30f); lineTo(34f, 30f); close() }, mark); drawLine(mark, Offset(50f, 2f), Offset(50f, 10f), 5f)
            }
            // a band of light over it
            BubblePic.SHEEN -> {
                val body = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(16f, 16f, 84f, 84f, CornerRadius(14f))) }
                drawPath(body, androidx.compose.ui.graphics.lerp(front, Color.Black, 0.25f))
                val w = 8f + 20f * t
                clipPath(body) { for ((x, q) in listOf(50f to w, 50f + w * 0.9f + 6f to w * 0.3f)) drawPath(Path().apply { moveTo(x + 22f - q / 2, 12f); lineTo(x + 22f + q / 2, 12f); lineTo(x - 22f + q / 2, 88f); lineTo(x - 22f - q / 2, 88f); close() }, Color.White, alpha = min(1f, 0.1f + 1.1f * t)) }
            }
            BubblePic.MIRROR -> {
                fun top(up: Boolean) = Path().apply { val d = if (up) -1f else 1f; moveTo(28f, 50f + 5f * d); lineTo(72f, 50f + 5f * d); lineTo(38f, 50f + 42f * d); close() }
                drawPath(top(true), front); drawPath(top(false), Brush.verticalGradient(listOf(front, front.copy(alpha = 0.25f)), startY = 55f, endY = 92f), alpha = t)
                drawLine(mark, Offset(8f, 50f), Offset(92f, 50f), 4f, StrokeCap.Round)
            }
            // a plane that tips away: its far side gets narrow (below 0: its near side)
            BubblePic.PERSPECTIVE -> {
                val by = (k.t - k.zero) / maxOf(k.zero, 1f - k.zero); val w0 = 40f - 28f * by.coerceIn(0f, 1f); val w1 = 40f - 28f * (-by).coerceIn(0f, 1f); val y0 = 14f + 14f * abs(by).coerceAtMost(1f); val y1 = 100f - y0
                fun x(u: Float, v: Float) = 50f + (u - 0.5f) * 2f * (w0 + (w1 - w0) * v)
                drawPath(Path().apply { moveTo(x(0f, 0f), y0); lineTo(x(1f, 0f), y0); lineTo(x(1f, 1f), y1); lineTo(x(0f, 1f), y1); close() }, front)
                for (q in 1..3) {
                    drawLine(line, Offset(x(q / 4f, 0f), y0), Offset(x(q / 4f, 1f), y1), 3f)
                    // (rows get closer toward the narrow side)
                    val v = (q / 4f).let { i -> (i / w1) / (i / w1 + (1f - i) / w0) }.let { 1f - it }; drawLine(line, Offset(x(0f, v), y0 + (y1 - y0) * v), Offset(x(1f, v), y0 + (y1 - y0) * v), 3f)
                }
            }
            // a sheet folded like a fan: as often as the number says, or deeper
            BubblePic.FOLD -> {
                val n = if (k.whole) abs(k.v.roundToInt()).coerceIn(1, 10) else 6; val deep = if (k.whole) (if (n > 1) 9f else 0f) else 15f * t; val w = 84f / n
                for (q in 0 until n) {
                    val a0 = if (q % 2 == 0) deep / 2 else -deep / 2; val x = 8f + q * w
                    drawPath(Path().apply { moveTo(x, 26f + a0); lineTo(x + w + 0.4f, 26f - a0); lineTo(x + w + 0.4f, 74f - a0); lineTo(x, 74f + a0); close() }, if (q % 2 == 0) front else androidx.compose.ui.graphics.lerp(front, mark, if (deep > 0f) 0.35f + 0.65f * min(1f, deep / 9f) else 0f))
                }
            }
            // a stem with its branches: as many as the number says
            BubblePic.BRANCH -> {
                val many = if (k.whole) abs(k.v).coerceAtMost(9f) else 8f * t; val n = kotlin.math.ceil(many - 0.02f).toInt()
                drawLine(front, Offset(50f, 94f), Offset(50f, 10f), 6f, StrokeCap.Round)
                for (q in 0 until n) {
                    val part = (many - q).coerceIn(0f, 1f); val y = 82f - q * (if (n > 1) 60f / maxOf(4, n - 1) else 0f); val d = if (q % 2 == 0) 1f else -1f; val r = (34f - 2.2f * q) * part
                    val tip = Offset(50f + d * r * 0.85f, y - r * 0.6f)
                    drawLine(mark, Offset(50f, y), tip, 5f, StrokeCap.Round); if (r > 14f) drawLine(mark, Offset(50f + d * r * 0.42f, y - r * 0.3f), Offset(50f + d * r * 0.5f, y - r * 0.85f), 3.5f, StrokeCap.Round)
                }
            }
            // a glass that fills up
            BubblePic.FILL -> {
                val y = 88f - 70f * t; val glass = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(24f, 12f, 76f, 90f, CornerRadius(10f))) }
                drawPath(glass, front.copy(alpha = 0.18f))
                if (t > 0.005f) clipPath(glass) { drawPath(Path().apply { moveTo(20f, y); quadraticTo(35f, y - 6f, 50f, y); quadraticTo(65f, y + 6f, 80f, y); lineTo(80f, 94f); lineTo(20f, 94f); close() }, mark) }
                drawPath(glass, front, style = Stroke(5f))
            }
            // from the small dashed one outward
            BubblePic.GROW -> {
                val r = 9f + 27f * t
                for (q in 0 until 4) rotate(45f + q * 90f, Offset(50f, 50f)) { val y = 50f - r - 3f; drawLine(mark, Offset(50f, y), Offset(50f, y - 11f), 4f, StrokeCap.Round); for (x in listOf(-1f, 1f)) drawLine(mark, Offset(50f, y - 11f), Offset(50f + 5f * x, y - 6f), 4f, StrokeCap.Round) }
                drawCircle(front, r, Offset(50f, 50f)); drawCircle(line, 9f, Offset(50f, 50f), style = Stroke(2.5f, pathEffect = DASHES))
            }
            // a flat ground that gets bumps
            BubblePic.BUMPS -> {
                fun y(x: Float) = 56f - 26f * t * abs(sin(x / 84f * 4f * PI.toFloat())) * (0.75f + 0.25f * sin(x * 0.9f))
                val top = (0..84).map { Offset(8f + it, y(it.toFloat())) }
                drawPath(Path().apply { moveTo(8f, 88f); top.forEach { lineTo(it.x, it.y) }; lineTo(92f, 88f); close() }, front)
                drawPath(Path().apply { top.forEachIndexed { q, o -> if (q == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }, mark, style = Stroke(6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            // the room left free around the content
            BubblePic.MARGIN -> {
                val q = 4f + 25f * t
                drawRoundRect(mark.copy(alpha = 0.35f), Offset(8f, 8f), Size(84f, 84f), CornerRadius(10f)); drawRoundRect(mark, Offset(8f, 8f), Size(84f, 84f), CornerRadius(10f), style = Stroke(4f))
                drawRoundRect(front, Offset(8f + q, 8f + q), Size(84f - 2 * q, 84f - 2 * q), CornerRadius(5f))
            }
            // two halves that open
            BubblePic.OPEN -> {
                val w = 41f * (1f - 0.86f * t)
                drawRoundRect(mark, Offset(9f, 14f), Size(82f, 72f), CornerRadius(8f))
                drawRoundRect(front, Offset(9f, 14f), Size(w, 72f), CornerRadius(5f)); drawRoundRect(front, Offset(91f - w, 14f), Size(w, 72f), CornerRadius(5f))
                for (q in 1..3) { drawLine(mark, Offset(9f + w * q / 4, 18f), Offset(9f + w * q / 4, 82f), 2.5f); drawLine(mark, Offset(91f - w * q / 4, 18f), Offset(91f - w * q / 4, 82f), 2.5f) }
            }
            // stains and missing bits
            BubblePic.WORN -> {
                drawRoundRect(front, Offset(14f, 14f), Size(72f, 72f), CornerRadius(12f))
                for ((q, b) in listOf(Triple(30f, 32f, 9f), Triple(68f, 62f, 12f), Triple(62f, 26f, 6f), Triple(34f, 70f, 8f), Triple(48f, 48f, 7f), Triple(80f, 40f, 7f), Triple(20f, 52f, 6f), Triple(52f, 82f, 7f)).withIndex()) {
                    val r = b.third * (t * 8f - q).coerceIn(0f, 1f); if (r > 0f) { drawOval(if (q % 3 == 1) line else mark, Offset(b.first - r, b.second - r * 0.8f), Size(2 * r, 1.6f * r)); drawCircle(if (q % 3 == 1) line else mark, r * 0.45f, Offset(b.first + r, b.second - r * 0.5f)) }
                }
            }
            // like the bars of a signal
            BubblePic.BARS -> for (q in 0 until 5) {
                val h = 18f + 15f * q; val x = 9f + 17f * q; val on = (t * 5f - q).coerceIn(0f, 1f)
                drawRoundRect(front.copy(alpha = 0.22f), Offset(x, 90f - h), Size(13f, h), CornerRadius(4f)); if (on > 0f) drawRoundRect(androidx.compose.ui.graphics.lerp(front, mark, q / 4f), Offset(x, 90f - h * on), Size(13f, h * on), CornerRadius(4f))
            }
            // it swings out and comes to rest: wider and longer the more there is
            BubblePic.DAMP -> {
                drawLine(mark.copy(alpha = 0.7f), Offset(6f, 50f), Offset(94f, 50f), 3f, pathEffect = DASHES)
                fun y(q: Float) = 50f - 38f * t * kotlin.math.exp(-2.6f * q) * sin(q * 6f * PI.toFloat())
                drawPath(Path().apply { for (q in 0..88) { val v = y(q / 88f); if (q == 0) moveTo(6f, v) else lineTo(6f + q, v) } }, front, style = Stroke(6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            // a dial
            BubblePic.PLAIN -> {
                val box = Offset(14f, 18f); val wide = Size(72f, 72f); val turn = 270f
                drawArc(front.copy(alpha = 0.3f), 135f, turn, false, box, wide, style = Stroke(8f, cap = StrokeCap.Round))
                if (abs(t - k.zero) > 0.005f) drawArc(mark, 135f + turn * k.zero, turn * (t - k.zero), false, box, wide, style = Stroke(8f, cap = StrokeCap.Round))
                val at = (135f + turn * k.t) * RAD
                drawLine(front, Offset(50f, 54f), Offset(50f + 24f * cos(at), 54f + 24f * sin(at)), 7f, StrokeCap.Round); drawCircle(front, 7f, Offset(50f, 54f))
            }
            BubblePic.BLUR -> soft(50f, 50f, 34f, t, 1f, front)
            BubblePic.OPACITY -> {
                drawRoundRect(mark, Offset(16f, 16f), Size(68f, 68f), CornerRadius(14f), style = Stroke(3f, pathEffect = DASHES))
                drawRoundRect(front, Offset(16f, 16f), Size(68f, 68f), CornerRadius(14f), alpha = t)
            }
            BubblePic.SIZE -> {
                for (q in 0 until 4) rotate(q * 90f, Offset(50f, 50f)) { drawLine(mark, Offset(6f, 6f), Offset(24f, 6f), 5f, StrokeCap.Round); drawLine(mark, Offset(6f, 6f), Offset(6f, 24f), 5f, StrokeCap.Round) }
                piece(50f, 50f, (9f + 28f * k.t).coerceAtLeast(4f), front, line)
            }
            // upright planes in a row from left to right, one for each; the last one slides in
            BubblePic.COPIES -> {
                val many = copies(k); val n = kotlin.math.ceil(many - 0.02f).toInt()
                val gap = if (n > 1) min(16f, 60f / (n - 1)) else 0f; val left = 50f - ((many - 1f).coerceAtLeast(0f) * gap + 28f) / 2
                fun plane(x: Float) = Path().apply { moveTo(x, 34f); lineTo(x + 28f, 12f); lineTo(x + 28f, 68f); lineTo(x, 90f); close() }
                if (n < 1) drawPath(plane(36f), front.copy(alpha = 0.5f), style = Stroke(3f, pathEffect = DASHES))
                for (q in n - 1 downTo 0) {
                    val part = (many - q).coerceIn(0f, 1f); val body = plane(left + q * gap + (1f - part) * 14f)
                    drawPath(body, androidx.compose.ui.graphics.lerp(front, mark, if (n > 1) 0.75f * q / (n - 1) else 0f), alpha = part); drawPath(body, line, style = Stroke(3f, join = StrokeJoin.Round), alpha = part)
                }
            }
            BubblePic.SOFTER -> { for (q in 3 downTo 1) soft(26f + q * 17f, 50f, 24f, min(1f, 0.04f + t * q * 0.33f), 0.95f - 0.18f * q, ink); piece(26f, 50f, 20f, front, line) }
            BubblePic.SHRINKS -> { val u = up(k); val q = 1f - 0.8f * u * t; drawOval(ink, Offset(50f - 40f * q, 88f - 8f * q), Size(80f * q, 16f * q), alpha = 0.55f + 0.4f * (1f - u)); piece(50f, 54f - 24f * u, 24f, front, line) }
            BubblePic.DISTANCE -> { val q = 24f * k.t; soft(50f + q * cos(a), 50f + q * sin(a), 27f, 0.12f, 0.9f, ink); piece(50f - q * cos(a), 50f - q * sin(a), 24f, front, line) }
            BubblePic.ANGLE -> if (k.sun) {
                soft(50f + 17f * cos(a), 50f + 17f * sin(a), 24f, 0.2f, 0.9f, ink); piece(50f, 50f, 20f, front, line); sun(50f - 38f * cos(a), 50f - 38f * sin(a))
            } else {
                drawCircle(mark.copy(alpha = 0.4f), 42f, Offset(50f, 50f), style = Stroke(4f))
                val tip = Offset(50f + 36f * cos(a), 50f + 36f * sin(a))
                drawLine(front, Offset(50f - 26f * cos(a), 50f - 26f * sin(a)), tip, 8f, StrokeCap.Round)
                for (q in listOf(145f, -145f)) drawLine(front, tip, tip + Offset(cos(a + q * RAD), sin(a + q * RAD)) * 20f, 8f, StrokeCap.Round)
            }
            BubblePic.TURNS -> {
                val turn = k.t - k.zero
                val at = k.angle + 180f + k.time * 240f * turn
                val len = min(300f, abs(turn) / maxOf(k.zero, 1f - k.zero) * 280f)
                drawCircle(mark.copy(alpha = 0.4f), 40f, Offset(50f, 50f), style = Stroke(3f))
                if (len >= 1f) drawArc(mark, at - sign(turn) * 16f, -sign(turn) * len, false, Offset(10f, 10f), Size(80f, 80f), style = Stroke(6f, cap = StrokeCap.Round))
                if (k.sun) soft(50f - 14f * cos(at * RAD), 50f - 14f * sin(at * RAD), 23f, 0.2f, 0.85f, ink)
                rotate(if (k.sun) 0f else at, Offset(50f, 50f)) { piece(50f, 50f, 18f, front, line) }
                val x = 50f + 40f * cos(at * RAD); val y = 50f + 40f * sin(at * RAD)
                if (k.sun) sun(x, y) else drawCircle(mark, 9f, Offset(x, y))
            }
            BubblePic.MOVE_X, BubblePic.MOVE_Y -> rotate(if (pic == BubblePic.MOVE_X) 0f else -90f, Offset(50f, 50f)) {
                drawLine(mark.copy(alpha = 0.8f), Offset(8f, 50f), Offset(92f, 50f), 5f, StrokeCap.Round)
                for (q in listOf(-1f, 1f)) for (r in listOf(-1f, 1f)) drawLine(mark.copy(alpha = 0.8f), Offset(50f + q * 44f, 50f), Offset(50f + q * 32f, 50f + r * 13f), 5f, StrokeCap.Round)
                // a hexagon that points both ways
                val x = 30f + 40f * k.t
                val body = Path().apply { moveTo(x - 24f, 50f); lineTo(x - 12f, 32f); lineTo(x + 12f, 32f); lineTo(x + 24f, 50f); lineTo(x + 12f, 68f); lineTo(x - 12f, 68f); close() }
                drawPath(body, front); drawPath(body, line, style = Stroke(3f))
            }
            BubblePic.SQUISH -> { val q = (k.t - k.zero) * 16f; val w = 27f + q; val h = 27f - q; drawRoundRect(front, Offset(50f - w, 50f - h), Size(2 * w, 2 * h), CornerRadius(10f)) }
            BubblePic.GLOW -> {
                soft(50f, 50f, 26f + 14f * t, 1f, 0.7f * t, mark)
                for (q in 0 until 12) rotate(q * 30f, Offset(50f, 50f)) { drawLine(mark, Offset(50f, 21f), Offset(50f, 20f - 16f * t), 5f, StrokeCap.Round) }
                drawCircle(front, 22f, Offset(50f, 50f))
            }
            BubblePic.OUTLINE -> { val w = 3f + 17f * t; drawRoundRect(front, Offset(12f + w / 2, 12f + w / 2), Size(76f - w, 76f - w), CornerRadius(16f), style = Stroke(w)) }
            // the whole time as a bar from left to right: how much of it is lit; the time runs through it
            BubblePic.SPAN -> {
                val part = abs(k.v).coerceIn(0f, 1f); val x = 8f + 84f * part; val now = (k.time * 0.5f).let { it - kotlin.math.floor(it) }; val on = now < part
                drawRoundRect(front.copy(alpha = 0.22f), Offset(8f, 44f), Size(84f, 30f), CornerRadius(5f))
                if (part > 0.005f) {
                    drawRoundRect(front, Offset(8f, 44f), Size(x - 8f, 30f), CornerRadius(minOf(5f, (x - 8f) / 2)), alpha = if (on) 1f else 0.75f)
                    // its length, measured above it
                    for (e in listOf(8f, x)) drawLine(front, Offset(e, 22f), Offset(e, 36f), 4f, StrokeCap.Round)
                    drawLine(front, Offset(8f, 29f), Offset(x, 29f), 4f, StrokeCap.Round)
                }
                for (q in 0..4) drawLine(front.copy(alpha = 0.7f), Offset(8f + 21f * q, 80f), Offset(8f + 21f * q, if (q % 4 == 0) 92f else 87f), 3f, StrokeCap.Round)
                drawLine(line, Offset(8f + 84f * now, 40f), Offset(8f + 84f * now, 78f), 7f, StrokeCap.Round); drawLine(front, Offset(8f + 84f * now, 40f), Offset(8f + 84f * now, 78f), 3f, StrokeCap.Round)
            }
            // the same bar: it moves, then rests for its part of the time
            BubblePic.REST -> {
                val rest = abs(k.v).coerceIn(0f, 1f); val x = 92f - 84f * rest; val now = (k.time * 0.5f).let { it - kotlin.math.floor(it) }
                drawRoundRect(front.copy(alpha = 0.14f), Offset(8f, 24f), Size(84f, 50f), CornerRadius(5f))
                if (rest > 0.005f) drawRoundRect(mark.copy(alpha = 0.55f), Offset(x, 24f), Size(92f - x, 50f), CornerRadius(minOf(5f, (92f - x) / 2)))
                fun y(q: Float) = if (q < 1f - rest) 66f - 34f * sin(PI.toFloat() * q / (1f - rest)) else 66f
                drawPath(Path().apply { for (i in 0..60) { val q = i / 60f; if (i == 0) moveTo(8f, y(q)) else lineTo(8f + 84f * q, y(q)) } }, front.copy(alpha = 0.8f), style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(line, 9f, Offset(8f + 84f * now, y(now))); drawCircle(front, 7f, Offset(8f + 84f * now, y(now)))
                for (q in 0..4) drawLine(front.copy(alpha = 0.7f), Offset(8f + 21f * q, 80f), Offset(8f + 21f * q, if (q % 4 == 0) 92f else 87f), 3f, StrokeCap.Round)
            }
            // a line between two arrows that measure how thick it is
            BubblePic.LINE -> {
                val w = 3f + 33f * t; val y0 = 50f - w / 2; val y1 = 50f + w / 2
                drawLine(front, Offset(8f + w / 2, 50f), Offset(92f - w / 2, 50f), w, StrokeCap.Round)
                fun arrow(y: Float, s: Float) {
                    drawLine(mark, Offset(50f, y - 5f * s), Offset(50f, y - 22f * s), 4f, StrokeCap.Round)
                    drawLine(mark, Offset(50f, y - 5f * s), Offset(42f, y - 13f * s), 4f, StrokeCap.Round); drawLine(mark, Offset(50f, y - 5f * s), Offset(58f, y - 13f * s), 4f, StrokeCap.Round)
                }
                arrow(y0, 1f); arrow(y1, -1f)
            }
            // a line that gets longer, on a ruler
            BubblePic.LINE_LONG -> {
                val x = 14f + 76f * t.coerceIn(0f, 1.08f)
                drawLine(front, Offset(10f, 44f), Offset(x, 44f), 9f, StrokeCap.Round)
                for (q in 0..8) drawLine(mark, Offset(10f + 10f * q, if (q % 4 == 0) 64f else 70f), Offset(10f + 10f * q, 78f), 3f, StrokeCap.Round, alpha = if (10f + 10f * q <= x + 1f) 1f else 0.35f)
                for (e in listOf(10f, x)) drawLine(mark, Offset(e, 26f), Offset(e, 60f), 5f, StrokeCap.Round)
            }
            // light around a shape: yellow close to it, purple further out
            BubblePic.HALO -> {
                val v = t.coerceIn(0f, 1.1f); val r = 22f + 28f * v
                if (v > 0.01f) drawCircle(Brush.radialGradient(0f to HALO_IN, 0.42f to HALO_IN, 0.68f to HALO_OUT.copy(alpha = 0.75f), 1f to HALO_OUT.copy(alpha = 0f), center = Offset(50f, 50f), radius = r), r, Offset(50f, 50f), alpha = min(1f, 0.35f + 0.65f * v))
                piece(50f, 50f, 15f, front, line)
            }
            BubblePic.POINTS -> { val n = (if (k.whole) k.v.roundToInt() else 3 + (t * 9).roundToInt()).coerceIn(3, 16); drawPath(round(2 * n) { q -> if (q % 2 == 0) 46f else if (n < 5) 22f else 30f }, front) }
            BubblePic.DEPTH -> drawPath(round(16) { q -> if (q % 2 == 0) 46f else 44f - 28f * t }, front)
            BubblePic.SHADOW -> { soft(50f + 14f * t, 50f + 14f * t, 30f, 0.3f, 0.95f, ink); piece(50f - 9f * t, 50f - 9f * t, 25f, front, line) }
            BubblePic.VIVID -> {
                // a drop that takes on color
                val drop = Path().apply { moveTo(50f, 4f); cubicTo(58f, 22f, 86f, 40f, 86f, 62f); arcTo(androidx.compose.ui.geometry.Rect(14f, 26f, 86f, 98f), 0f, 180f, false); cubicTo(14f, 40f, 42f, 22f, 50f, 4f); close() }
                drawPath(drop, Color.hsv(330f, 0.85f * t, 0.65f + 0.3f * t)); drawPath(drop, plain, style = Stroke(4f))
            }
            // a disc with a wavy, a jagged rim
            BubblePic.WAVE -> drawPath(round(96) { q -> 35f + 11f * t * sin(q / 96f * 16 * PI.toFloat()) }, front, style = Stroke(7f, join = StrokeJoin.Round))
            BubblePic.SHAKE -> drawPath(round(28) { q -> 35f + (if (q % 2 == 0) 1f else -1f) * 12f * t * (0.4f + (q * 7 % 5) * 0.15f) }, front, style = Stroke(7f, join = StrokeJoin.Miter))
            BubblePic.SPEED -> {
                val fast = abs(k.t - k.zero) / maxOf(k.zero, 1f - k.zero)
                rotate(if (k.t < k.zero) 180f else 0f, Offset(50f, 50f)) {
                    for ((n, y) in listOf(32f, 50f, 68f).withIndex()) drawLine(mark, Offset(40f, y), Offset(39f - (if (n == 1) 36f else 24f) * fast, y), 6f, StrokeCap.Round, alpha = 0.35f + 0.6f * fast.coerceAtMost(1f))
                    drawPath(Path().apply { moveTo(46f, 22f); lineTo(92f, 50f); lineTo(46f, 78f); close() }, front)
                }
            }
            BubblePic.HEIGHT, BubblePic.WIDTH -> rotate(if (pic == BubblePic.HEIGHT) 0f else 90f, Offset(50f, 50f)) {
                val h = 20f + 62f * t
                if (pic == BubblePic.HEIGHT) { drawLine(mark.copy(alpha = 0.6f), Offset(14f, 94f), Offset(86f, 94f), 5f, StrokeCap.Round); drawRoundRect(front, Offset(26f, 88f - h), Size(30f, h), CornerRadius(6f)) }
                else drawRoundRect(front, Offset(26f, 50f - h / 2), Size(30f, h), CornerRadius(6f))
                val top = if (pic == BubblePic.HEIGHT) 88f - h else 50f - h / 2; val low = top + h
                drawLine(mark, Offset(74f, top + 3f), Offset(74f, low - 3f), 4f)
                for (y in listOf(top + 2f, low - 2f)) drawLine(mark, Offset(65f, y), Offset(83f, y), 5f, StrokeCap.Round)
            }
            BubblePic.TILT -> { drawLine(mark.copy(alpha = 0.7f), Offset(10f, 90f), Offset(90f, 90f), 5f, StrokeCap.Round); rotate((k.t - k.zero) * 50f, Offset(50f, 86f)) { drawRoundRect(front, Offset(33f, 14f), Size(34f, 72f), CornerRadius(8f)) } }
            BubblePic.TWIST -> for (arm in 0 until 3) drawPath(Path().apply {
                for (q in 0..24) { val b = arm * 120f * RAD + (k.t - k.zero) * 5f * q / 24f; val d = 6f + 36f * q / 24f; val x = 50f + d * cos(b); val y = 50f + d * sin(b); if (q == 0) moveTo(x, y) else lineTo(x, y) }
            }, androidx.compose.ui.graphics.lerp(front, mark, arm / 2f), style = Stroke(9f, cap = StrokeCap.Round))
            BubblePic.CONTRAST -> {
                val gray = Color(0xFF808080)
                drawCircle(androidx.compose.ui.graphics.lerp(gray, Color.Black, t), 38f, Offset(50f, 50f)); drawArc(androidx.compose.ui.graphics.lerp(gray, Color.White, t), -90f, 180f, true, Offset(12f, 12f), Size(76f, 76f)); drawCircle(front, 38f, Offset(50f, 50f), style = Stroke(5f))
            }
            BubblePic.DENSITY -> for (q in 0 until (2 + 23 * t).roundToInt()) { val n = q * 7 % 25; drawCircle(if (n % 2 == 0) front else mark, 7f, Offset(14f + 18f * (n % 5), 14f + 18f * (n / 5))) }
            BubblePic.GRAIN -> { drawRoundRect(front.copy(alpha = 0.25f), Offset(10f, 10f), Size(80f, 80f), CornerRadius(14f)); for (q in 0 until (4 + 86 * t).roundToInt()) { val x = q * 0.754878f % 1f * 72f; val y = q * 0.569840f % 1f * 71f; drawRect(if (q % 3 == 0) mark else front, Offset(13f + x, 14f + y), Size(5f, 5f)) } }
            BubblePic.VIGNETTE -> drawRoundRect(Brush.radialGradient(0f to front, (0.95f - 0.75f * t) to front, 1f to androidx.compose.ui.graphics.lerp(front, Color.Black, 0.9f * t), center = Offset(50f, 50f), radius = 54f), Offset(10f, 10f), Size(80f, 80f), CornerRadius(12f))
            // one corner close by: the sharp one dashed, the round one with its radius
            BubblePic.CORNERS -> {
                val r = 4f + 66f * t; val x = 86f; val y = 14f
                drawPath(Path().apply { moveTo(6f, y); lineTo(x - r, y); quadraticTo(x, y, x, y + r); lineTo(x, 94f); lineTo(6f, 94f); close() }, front.copy(alpha = 0.3f))
                drawPath(Path().apply { moveTo(x - r, y); lineTo(x, y); lineTo(x, y + r) }, mark, style = Stroke(3f, pathEffect = DASHES))
                drawPath(Path().apply { moveTo(6f, y); lineTo(x - r, y); quadraticTo(x, y, x, y + r); lineTo(x, 94f) }, front, style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                val at = Offset(x - r, y + r); drawLine(mark, at, Offset(x - 0.29f * r, y + 0.29f * r), 4f, StrokeCap.Round); drawCircle(mark, 6f, at)
            }
            // solid at its start, then a gradient that runs out further the longer it is
            BubblePic.RUNOUT -> {
                val far = 26f + 66f * k.t.coerceIn(0f, 1f)
                drawRoundRect(front.copy(alpha = 0.35f), Offset(10f, 30f), Size(82f, 40f), CornerRadius(5f), style = Stroke(2f, pathEffect = DASHES))
                drawRoundRect(Brush.horizontalGradient(0f to front, 0.12f to front, 1f to mark.copy(alpha = 0f), startX = 10f, endX = far), Offset(10f, 30f), Size(far - 10f, 40f), CornerRadius(5f))
                drawLine(mark, Offset(10f, 24f), Offset(10f, 76f), 5f, StrokeCap.Round)
            }
            BubblePic.TRAIL -> {
                val far = 64f * t
                drawPath(Path().apply { moveTo(74f - far, 50f); lineTo(74f, 32f); lineTo(74f, 68f); close() }, Brush.horizontalGradient(listOf(mark.copy(alpha = 0f), mark.copy(alpha = 0.9f)), startX = 73f - far, endX = 74f)); drawCircle(front, 18f, Offset(74f, 50f))
            }
            // as many as the number says; not a number: as long as it says
            BubblePic.DASHES -> {
                val n = if (k.whole) abs(k.v.roundToInt()).coerceIn(0, 14) else 0
                val gap = if (n > 0) min(9f, 30f / n) else 9f; val on = if (n > 0) (84f - gap * (n - 1)) / n else 5f + 17f * t
                for (y in listOf(26f, 50f, 74f)) {
                    if (k.whole && n == 0) { drawLine(if (y == 50f) mark else front, Offset(8f, y), Offset(92f, y), 10f); continue }
                    var x = 8f; while (x < 91.5f) { drawLine(if (y == 50f) mark else front, Offset(x, y), Offset(min(92f, x + on), y), 10f); x += on + gap }
                }
            }
            // the middle, and how far it gets around it
            BubblePic.REACH -> {
                val o = Offset(50f, 50f); val r = 13f + 32f * t
                drawCircle(mark.copy(alpha = 0.6f), 45f, o, style = Stroke(2.5f, pathEffect = DASHES))
                drawCircle(front.copy(alpha = 0.25f), r, o); drawCircle(front, r, o, style = Stroke(5f)); drawCircle(mark, 11f, o)
            }
            // a dot as high as it stands in the picture
            BubblePic.AT_HEIGHT -> {
                val y = 82f - 64f * t
                drawRoundRect(front.copy(alpha = 0.22f), Offset(16f, 8f), Size(68f, 84f), CornerRadius(8f)); drawRoundRect(front, Offset(16f, 8f), Size(68f, 84f), CornerRadius(8f), style = Stroke(3f))
                drawLine(mark, Offset(50f, 88f), Offset(50f, y), 3f, pathEffect = DASHES); drawLine(mark, Offset(20f, y), Offset(80f, y), 4f, StrokeCap.Round); drawCircle(front, 10f, Offset(50f, y)); drawCircle(line, 10f, Offset(50f, y), style = Stroke(2.5f))
            }
            // the ground, and the sun behind it
            BubblePic.HORIZON -> {
                val y = 88f - 70f * t; val all = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(8f, 8f, 92f, 92f, CornerRadius(8f))) }
                clipPath(all) {
                    drawRect(mark.copy(alpha = 0.25f), Offset(8f, 8f), Size(84f, 84f)); drawCircle(mark, 15f, Offset(50f, y))
                    drawRect(front, Offset(8f, y), Size(84f, 92f - y))
                    for (q in -2..2) drawLine(line.copy(alpha = 0.5f), Offset(50f + 9f * q, y), Offset(50f + 34f * q, 92f), 2f)
                }
                drawPath(all, front, style = Stroke(3f))
            }
            // a frame whose lower part grows
            BubblePic.FOOT -> {
                val low = 9f + 32f * t; val top = 10f; val end = 58f + low
                drawPath(Path().apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd; addRect(androidx.compose.ui.geometry.Rect(16f, top, 84f, end)); addRect(androidx.compose.ui.geometry.Rect(25f, top + 9f, 75f, 58f)) }, front)
                if (t > 0.03f) { drawRect(mark, Offset(16f, 67f), Size(68f, end - 67f)); if (low > 20f) { drawLine(line, Offset(50f, 65f), Offset(50f, end - 6f), 4f, StrokeCap.Round); for (q in listOf(-1f, 1f)) drawLine(line, Offset(50f, end - 5f), Offset(50f + 8f * q, end - 13f), 4f, StrokeCap.Round) } }
            }
            // drawn in at the bottom
            BubblePic.NARROWS -> {
                val by = 28f * t
                drawRect(mark.copy(alpha = 0.7f), Offset(16f, 14f), Size(68f, 72f), style = Stroke(3f, pathEffect = DASHES))
                drawPath(Path().apply { moveTo(16f, 14f); lineTo(84f, 14f); lineTo(84f - by, 86f); lineTo(16f + by, 86f); close() }, front)
                if (t > 0.15f) for (q in listOf(-1f, 1f)) { val x = 50f + q * (32f - by); drawLine(mark, Offset(50f + q * 38f, 78f), Offset(x + q * 5f, 78f), 4f, StrokeCap.Round) }
            }
            // bars that get higher toward one side, the other one below 0
            BubblePic.ONE_SIDE -> {
                val by = ((k.t - k.zero) / maxOf(k.zero, 1f - k.zero)).coerceIn(-1f, 1f)
                for (q in 0..4) { val lean = (q - 2) / 2f * by; val h = 40f * (1f + 0.85f * lean); drawRoundRect(androidx.compose.ui.graphics.lerp(mark, front, (0.5f + 0.5f * lean).coerceIn(0f, 1f)), Offset(10f + 17f * q, 88f - h), Size(12f, h), CornerRadius(4f)) }
                if (abs(by) > 0.03f) { val d = sign(by); drawLine(mark, Offset(50f - 22f * d, 7f), Offset(50f + 22f * d, 7f), 5f, StrokeCap.Round); for (w in listOf(-1f, 1f)) drawLine(mark, Offset(50f + 24f * d, 8f), Offset(50f + 14f * d, 8f + 7f * w), 5f, StrokeCap.Round) }
            }
            // three waves on top of each other (white together) that come apart: green after red, blue after green
            BubblePic.RGB_TURNS -> for ((q, c) in listOf(Color(0xFFFF3030), Color(0xFF20E040), Color(0xFF3C60FF)).withIndex()) {
                val p = Path(); for (i in 0..40) { val x = 6f + 88f * i / 40; val y = 50f - 30f * sin((i / 40f * 1.5f - q * t / 3f) * 2 * PI.toFloat()); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }
                drawPath(p, c, style = Stroke(8f, cap = StrokeCap.Round, join = StrokeJoin.Round), alpha = if (day) 0.75f else 1f, blendMode = if (day) BlendMode.SrcOver else BlendMode.Plus)
            }
            BubblePic.BANDS -> {
                val n = many(k, 1, 14); val h = 80f / n
                for (q in 0 until n) drawRect(androidx.compose.ui.graphics.lerp(if (q % 2 == 0) front else mark, line, if (n > 1) 0.45f * q / (n - 1) else 0f), Offset(14f, 10f + q * h), Size(72f, h - (if (n > 9) 1.5f else 2.5f)))
            }
            // a circle that gets one more curved arm (ray, petal) each time
            BubblePic.ARMS -> {
                val n = many(k, 1, 12); drawCircle(mark.copy(alpha = 0.35f), 41f, Offset(50f, 50f), style = Stroke(3f))
                for (q in 0 until n) {
                    val p = Path(); for (i in 0..14) { val r = 7f + 31f * i / 14; val b = (q * 360f / n - 90f + 105f * i / 14) * RAD; val x = 50f + r * cos(b); val y = 50f + r * sin(b); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }
                    drawPath(p, if (q % 2 == 0) front else mark, style = Stroke(if (n > 7) 4.5f else 6.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                drawCircle(front, 9f, Offset(50f, 50f))
            }
            BubblePic.RAYS -> {
                val n = many(k, 0, 24); drawCircle(front, 14f, Offset(50f, 50f))
                for (q in 0 until n) { val b = (q * 360f / n - 90f) * RAD; drawLine(if (q % 2 == 0) front else mark, Offset(50f + 21f * cos(b), 50f + 21f * sin(b)), Offset(50f + 41f * cos(b), 50f + 41f * sin(b)), if (n > 12) 3.5f else 6f, StrokeCap.Round) }
            }
            BubblePic.PETALS -> {
                val n = many(k, 1, 16); val w = min(15f, 90f / n)
                for (q in 0 until n) rotate(q * 360f / n, Offset(50f, 50f)) { drawOval(if (q % 2 == 0) front else mark, Offset(50f - w, 9f), Size(2 * w, 34f)); drawOval(line, Offset(50f - w, 9f), Size(2 * w, 34f), style = Stroke(1.5f)) }
                drawCircle(plain, 9f, Offset(50f, 50f))
            }
            BubblePic.RINGS -> { val n = many(k, 1, 10); for (q in 0 until n) drawCircle(if (q % 2 == 0) front else mark, 41f * (q + 1) / n, Offset(50f, 50f), style = Stroke(min(7f, 24f / n))) }
            // a figure with so many corners
            BubblePic.SIDES -> {
                val n = many(k, 2, 16); val r = if (n == 2) 40f else 38f
                fun at(q: Int): Offset { val b = (q * 360f / n - 90f) * RAD; return Offset(50f + r * cos(b), 52f + r * sin(b)) }
                if (n == 2) drawCircle(front, r, Offset(50f, 52f), style = Stroke(7f))
                else { drawPath(Path().apply { for (q in 0 until n) at(q).let { if (q == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) }; close() }, front, style = Stroke(7f, join = StrokeJoin.Round)); for (q in 0 until n) drawCircle(mark, if (n > 9) 4f else 6.5f, at(q)) }
            }
            BubblePic.TIME -> { drawCircle(front, 38f, Offset(50f, 50f), style = Stroke(6f)); val b = (k.t * 360f - 90f) * RAD; if (t > 0.005f) drawArc(mark, -90f, 360f * t, true, Offset(21f, 21f), Size(58f, 58f), alpha = 0.8f); drawLine(front, Offset(50f, 50f), Offset(50f + 27f * cos(b), 50f + 27f * sin(b)), 7f, StrokeCap.Round) }
            BubblePic.BOUNCE -> {
                val h = 62f * t
                drawLine(mark.copy(alpha = 0.6f), Offset(10f, 92f), Offset(90f, 92f), 5f, StrokeCap.Round)
                drawPath(Path().apply { moveTo(14f, 86f); quadraticTo(32f, 86f - 2f * h * 0.85f, 50f, 86f); quadraticTo(66f, 86f - 1.1f * h, 82f, 86f) }, mark, style = Stroke(4f, pathEffect = DASHES)); drawCircle(front, 13f, Offset(32f, 74f - 0.8f * h))
            }
            BubblePic.SPACING -> { val g = 10f + 22f * t; for (q in -1..1) drawRoundRect(if (q == 0) mark else front, Offset(50f + q * g * 1.05f - 5f, 18f), Size(10f, 64f), CornerRadius(4f)) }
            BubblePic.FADE -> drawRoundRect(Brush.horizontalGradient(0f to front, (1f - t).coerceIn(0f, 0.98f) to front, 1f to mark.copy(alpha = 1f - t), startX = 10f, endX = 90f), Offset(10f, 22f), Size(80f, 56f), CornerRadius(12f))
            BubblePic.COLORS -> for (q in 0 until 5) drawRoundRect(Color.hsv((210f + (q - 2) * 72f * t + 360f) % 360f, 0.75f, 0.95f), Offset(9f + 17f * q, 16f), Size(14f, 68f), CornerRadius(5f))
            BubblePic.SPARKLE -> for ((q, at) in listOf(Offset(40f, 44f), Offset(78f, 24f), Offset(76f, 76f), Offset(18f, 80f), Offset(14f, 14f)).withIndex()) {
                val w = (if (q == 0) 34f else 19f) * (t * 5f - q + (if (q == 0) 0.4f else 0f)).coerceIn(0f, 1f)
                if (w > 0f) drawPath(Path().apply { moveTo(at.x, at.y - w); quadraticTo(at.x, at.y, at.x + w, at.y); quadraticTo(at.x, at.y, at.x, at.y + w); quadraticTo(at.x, at.y, at.x - w, at.y); quadraticTo(at.x, at.y, at.x, at.y - w) }, if (q % 2 == 0) front else mark)
            }
            BubblePic.LEVEL -> {
                val y = 88f - 76f * t
                for ((q, h) in listOf(34f, 62f, 46f, 74f).withIndex()) { drawRect(front.copy(alpha = 0.35f), Offset(12f + 20f * q, 90f - h), Size(15f, h)); if (90f - h < y) drawRect(front, Offset(12f + 20f * q, 90f - h), Size(15f, min(h, y - 90f + h))) }
                drawLine(mark, Offset(4f, y), Offset(96f, y), 5f, StrokeCap.Round)
            }
            BubblePic.FALL -> {
                val y = 18f + 50f * t
                for (x in listOf(36f, 50f, 64f)) drawLine(mark, Offset(x, 6f), Offset(x, maxOf(6f, y - 22f)), 5f, StrokeCap.Round, alpha = 0.6f)
                drawCircle(front, 16f, Offset(50f, y)); drawLine(mark.copy(alpha = 0.5f), Offset(10f, 92f), Offset(90f, 92f), 5f, StrokeCap.Round)
            }
            // a die: other pips for every number
            BubblePic.SEED -> {
                val n = if (k.whole || k.v > 1f) abs(k.v.roundToInt()) else (t * 60).roundToInt()
                rotate(n * 37f % 40f - 20f, Offset(50f, 50f)) {
                    drawRoundRect(front, Offset(18f, 18f), Size(64f, 64f), CornerRadius(14f))
                    val pips = n % 6 + 1; val far = 17f
                    fun pip(x: Int, y: Int) = drawCircle(line, 6.5f, Offset(50f + x * far, 50f + y * far))
                    if (pips % 2 == 1) pip(0, 0)
                    if (pips >= 2) { pip(-1, -1); pip(1, 1) }
                    if (pips >= 4) { pip(1, -1); pip(-1, 1) }
                    if (pips == 6) { pip(-1, 0); pip(1, 0) }
                }
            }
            // once around, with a beat for each time
            // (below 0: the other way round)
            BubblePic.CYCLES -> scale(if (k.zero > 0f && k.v < 0f) -1f else 1f, 1f, Offset(50f, 50f)) {
                val n = (if (k.whole) abs(k.v.roundToInt()) else (abs(t - k.zero) / maxOf(k.zero, 1f - k.zero) * 8).roundToInt()).coerceIn(0, 12)
                drawArc(front, -60f, 300f, false, Offset(10f, 10f), Size(80f, 80f), style = Stroke(6f, cap = StrokeCap.Round))
                val tip = Offset(50f + 40f * cos(240f * RAD), 50f + 40f * sin(240f * RAD))
                drawPath(Path().apply { moveTo(tip.x + 17f, tip.y - 3f); lineTo(tip.x - 6f, tip.y - 11f); lineTo(tip.x + 3f, tip.y + 13f); close() }, front)
                for (q in 0 until n) { val b = (q * 360f / n - 90f) * RAD; drawCircle(mark, if (n > 8) 4.5f else 6f, Offset(50f + 22f * cos(b), 50f + 22f * sin(b))) }
            }
            BubblePic.STEPS -> { val n = (if (k.whole) k.v.roundToInt() else 1 + (t * 7).roundToInt()).coerceIn(1, 10); for (q in 0 until n) { val h = 76f * (q + 1) / n; drawRect(androidx.compose.ui.graphics.lerp(mark, front, if (n > 1) q / (n - 1f) else 1f), Offset(12f + 76f * q / n, 88f - h), Size(76f / n + 0.5f, h)) } }
            BubblePic.CELLS -> { val n = 2 + (t * 5).roundToInt(); val w = 80f / n; for (x in 0 until n) for (y in 0 until n) if ((x + y) % 2 == 0) drawRoundRect(front, Offset(10f + x * w, 10f + y * w), Size(w, w), CornerRadius(w * 0.15f)) else drawRoundRect(mark.copy(alpha = 0.6f), Offset(10f + x * w, 10f + y * w), Size(w, w), CornerRadius(w * 0.15f)) }
            // five flat clouds on top of each other, each adding a fifth of the brightness: white together, dim where they drifted apart
            BubblePic.SPREAD -> {
                val light = front.luminance() > 0.5f
                for ((q, way) in SPREAD_WAYS.withIndex()) {
                    val x = 50f + (way.x * 24f + 1.5f * sin(k.time * 2f + q)) * k.t; val y = 52f + way.y * 24f * k.t
                    // (dark on a light ground: adding would not show)
                    drawPath(cloud(x, y), front, alpha = if (light) 0.2f else 0.35f, blendMode = if (light) BlendMode.Plus else BlendMode.SrcOver)
                }
            }
            // a cube with the light from the top left: evenly gray first, then its top and left get lit and its right falls into the dark
            BubblePic.SHADE -> {
                val gray = Color(0xFF8C8C92)
                fun face(c: Color, at: List<Offset>) = Path().apply { at.forEachIndexed { q, o -> if (q == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }; close() }.let { drawPath(it, c); drawPath(it, line, style = Stroke(2.5f, join = StrokeJoin.Round)) }
                val mid = Offset(50f, 50f); val top = Offset(50f, 6f); val low = Offset(50f, 94f)
                val l1 = Offset(11f, 28f); val l2 = Offset(11f, 72f); val r1 = Offset(89f, 28f); val r2 = Offset(89f, 72f)
                fun mix(to: Color, q: Float) = androidx.compose.ui.graphics.lerp(gray, to, q * t)
                face(mix(Color.White, 1f), listOf(top, r1, mid, l1)); face(mix(Color.White, 0.6f), listOf(l1, mid, low, l2)); face(mix(Color(0xFF101014), 1f), listOf(mid, r1, r2, low))
            }
            // two upright lines that bend outward to the left and right (below 0: inward)
            BubblePic.BEND -> {
                val out = 46f * (k.t - k.zero) / maxOf(k.zero, 1f - k.zero)
                for (q in listOf(-1f, 1f)) {
                    val x = 50f + q * (if (k.zero > 0f) 26f else 18f)
                    drawLine(mark.copy(alpha = 0.7f), Offset(x, 8f), Offset(x, 92f), 3f, pathEffect = DASHES)
                    drawPath(Path().apply { moveTo(x, 8f); quadraticTo(x + q * out, 50f, x, 92f) }, front, style = Stroke(9f, cap = StrokeCap.Round))
                }
            }
            BubblePic.PER_SIZE, BubblePic.PER_SMALLER, BubblePic.PER_BLUR, BubblePic.PER_FADE, BubblePic.PER_TURN, BubblePic.PER_STEP, BubblePic.PER_DEPTH ->
                series(pic, (k.t - k.zero) / maxOf(k.zero, 1f - k.zero), front, mark, line)
            // sheets above each other
            BubblePic.LAYERS -> for (q in 2 downTo 0) {
                val y = 50f + (q - 1) * (5f + 21f * abs(k.t))
                val sheet = Path().apply { moveTo(50f, y - 19f); lineTo(92f, y); lineTo(50f, y + 19f); lineTo(8f, y); close() }
                drawPath(sheet, if (q == 0) front else mark, alpha = 1f - 0.18f * q); drawPath(sheet, line, style = Stroke(3f))
            }
            BubblePic.HUE -> { drawCircle(Color.hsv(((k.v % 360f) + 360f) % 360f, 0.85f, 0.95f), 32f, Offset(50f, 50f)); drawCircle(Color.White, 32f, Offset(50f, 50f), style = Stroke(6f)) }
            else -> drawFluid(pic, k, front, mark, line)
        }
    } }
}
