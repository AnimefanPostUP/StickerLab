# Effect ideas 05 — Transitions and Overlay (EffectGroup.TRANSITION, EffectGroup.OVERLAY)

80 transitions (reveals and exits of the element) and 90 overlays (particles, weather, scene dressing).
Format: **Title** · `ENUM_NAME` · kernel kind — what it does.

# Transitions (80)

## Geometric wipes
1. ✅ **Triangle Wipe** · `TRIANGLE_WIPE` · mask — A field of triangles grows until the element is fully shown.
2. ✅ **Hexagon Bloom Wipe** · `HEX_BLOOM_WIPE` · mask — Hexagons open from the center outward.
3. ✅ **Plus Sign Wipe** · `PLUS_WIPE` · mask — Plus-shaped holes widen into the whole picture.
4. ✅ **Cross Fade Slats** · `SLAT_CROSSFADE` · mask — Thin vertical slats fade in at staggered times.
5. ✅ **Radial Fan Wipe** · `RADIAL_FAN_WIPE` · mask — Blades open like a paper fan from one point.
6. ✅ **Concentric Ring Wipe** · `RING_WIPE` · mask — Rings turn on one after another from the center.
7. ✅ **Spiral Arms Wipe** · `SPIRAL_ARMS_WIPE` · mask — Several spiral arms sweep out the picture.
8. ✅ **Diagonal Stripe Wipe** · `DIAG_STRIPE_WIPE` · mask — Slanted stripes slide in alternating directions.
9. ✅ **Bowtie Wipe** · `BOWTIE_WIPE` · mask — Two triangles meet in the middle and widen.
10. ✅ **Lens Iris Wipe** · `LENS_IRIS_WIPE` · mask — A polygon aperture opens from the center.
11. ✅ **Venetian Spin** · `VENETIAN_SPIN` · mask — Horizontal slats rotate to reveal.
12. ✅ **Staircase Wipe** · `STAIRCASE_WIPE` · mask — Blocks reveal in a diagonal staircase.
13. ✅ **Random Square Fill** · `SQUARE_FILL` · mask — Squares pop on at random until the picture is full.
14. ✅ **Dot Grid Wipe** · `DOT_GRID_WIPE` · mask — Dots in a grid grow until they merge.
15. ✅ **Brick Wall Wipe** · `BRICK_WIPE` · mask — Bricks fall into place row by row.
16. ✅ **Comic Panel Wipe** · `COMIC_PANEL_WIPE` · mask — Angled comic panels slam in one after another.
17. ✅ **Crescent Wipe** · `CRESCENT_WIPE` · mask — A growing moon-shape reveals the element.
18. ✅ **Sunrise Wipe** · `SUNRISE_WIPE` · mask — A semicircle rises from the bottom, revealing the element.
19. ✅ **Heartbeat Wipe** · `HEARTBEAT_WIPE` · mask — Pulsing expansions that each reveal a bit more.
20. ✅ **Wedge Fan Wipe** · `WEDGE_FAN_WIPE` · mask — Wedges open one by one around a point.

## Organic reveals
21. ✅ **Ink Drops Reveal** · `INK_DROPS_REVEAL` · mask — Ink blots spread and merge to show the element.
22. ✅ **Coffee Stain Reveal** · `COFFEE_STAIN_REVEAL` · mask — Stain rings creep outward and fill.
23. ✅ **Frost Growth Reveal** · `FROST_GROWTH_REVEAL` · mask — Ice-crystal branches spread over the glass to show the element.
24. ✅ **Vine Growth Reveal** · `VINE_GROWTH_REVEAL` · mask — Vines crawl outward, leaving the picture behind them.
25. ✅ **Crack Open Reveal** · `CRACK_OPEN_REVEAL` · mask — Cracks spread then the plates fall away.
26. ✅ **Burn Edge Reveal** · `BURN_EDGE_REVEAL` · mask — A glowing char line eats a blank paper layer away.
27. ✅ **Water Fill Reveal** · `WATER_FILL_REVEAL` · mask — Water rises with a wavy surface, showing the image under it.
28. ✅ **Sand Pour Reveal** · `SAND_POUR_REVEAL` · mask — Sand pours down and settles to form the picture.
29. ✅ **Mold Spread Reveal** · `MOLD_SPREAD_REVEAL` · mask — Fuzzy patches spread to reveal.
30. ✅ **Smoke Clear Reveal** · `SMOKE_CLEAR_REVEAL` · mask — A cloud of smoke drifts off to uncover the image.
31. ✅ **Cloud Part Reveal** · `CLOUD_PART_REVEAL` · mask — Two cloud banks open to show the element.
32. ✅ **Wet Paint Reveal** · `WET_PAINT_REVEAL` · mask — Paint drips down, uncovering the element.
33. ✅ **Leaf Fall Reveal** · `LEAF_FALL_REVEAL` · mask — A pile of leaves blows away.
34. ✅ **Snow Melt Reveal** · `SNOW_MELT_REVEAL` · mask — Snow cover melts in blotches.
35. ✅ **Bubble Burst Reveal** · `BUBBLE_BURST_REVEAL` · mask — A layer of bubbles pops, revealing the element.
36. ✅ **Oil Spill Reveal** · `OIL_SPILL_REVEAL` · mask — A black slick retreats in smooth lobes.
37. ✅ **Moss Creep Reveal** · `MOSS_CREEP_REVEAL` · mask — Green patches spread across, showing the picture in them.
38. ✅ **Lava Flow Reveal** · `LAVA_FLOW_REVEAL` · mask — A glowing flow advances and cools to the image.
39. ✅ **Ripple Dissolve** · `RIPPLE_DISSOLVE` · mask — Ripples across the surface fade the picture in.
40. ✅ **Grain Fade** · `GRAIN_FADE` · mask — Film grain thickens into the image.

## Object and camera transitions
41. ✅ **Card Flip Grid** · `CARD_FLIP_GRID` · warp — Many small cards flip over to show the element.
42. ✅ **Page Turn Book** · `PAGE_TURN_BOOK` · warp — A page turns over, showing the element underneath.
43. ✅ **Window Blinds Pull** · `BLINDS_PULL` · warp — Roller blinds roll up with a slight swing.
44. ✅ **Garage Door** · `GARAGE_DOOR` · warp — Panels roll up in segments.
45. ✅ **Elevator Doors** · `ELEVATOR_DOORS` · warp — Metal doors slide apart.
46. ✅ **Theater Spin Door** · `SPIN_DOOR` · warp — A rotating door swings the element in.
47. ✅ **Zoom Through Hole** · `ZOOM_THROUGH_HOLE` · warp — The camera dives through a circle into the element.
48. ✅ **Whip Cut Left** · `WHIP_CUT_LEFT` · warp — Blurry rapid pan reveals the element at the end.
49. ✅ **Dolly Reveal** · `DOLLY_REVEAL` · warp — The element comes from far away with perspective growth.
50. ✅ **Pop-Up Book** · `POP_UP_BOOK` · warp — The element unfolds upright like a pop-up page.
51. ✅ **Slot Machine Spin** · `SLOT_SPIN` · warp — Vertical reels spin and stop on the image.
52. ✅ **Cube Turn** · `CUBE_TURN` · warp — The element appears on the next face of a rotating cube.
53. ✅ **Cylinder Unroll** · `CYL_UNROLL` · warp — The picture unrolls like a scroll.
54. ✅ **Rubber Band Snap In** · `RUBBER_SNAP_IN` · warp — Stretches in from the side and snaps into place.
55. ✅ **Trampoline Rise** · `TRAMPOLINE_RISE` · warp — Bounces up from below with decreasing hops.
56. ✅ **Parachute Drop** · `PARACHUTE_DROP` · warp — Floats down with a sway and settles.
57. ✅ **Magnet Snap** · `MAGNET_SNAP` · warp — Pieces fly together from all sides.
58. ✅ **Tetris Drop** · `TETRIS_DROP` · mask — Block-shaped pieces fall into place.
59. ✅ **Domino Cascade Reveal** · `DOMINO_CASCADE` · mask — Dominoes topple to uncover the picture.
60. ✅ **Zipper Open** · `ZIPPER_OPEN` · mask — A zipper pulls open across the element.

## Digital and glitchy
61. ✅ **Data Stream In** · `DATA_STREAM_IN` · mask — Columns of characters resolve into the image.
62. ✅ **Scanline Fill** · `SCANLINE_FILL` · mask — Lines fill one after another, top to bottom.
63. ✅ **Pixel Rain Reveal** · `PIXEL_RAIN_REVEAL` · mask — Pixels fall into position column by column.
64. ✅ **Binary Resolve** · `BINARY_RESOLVE` · mask — Zeros and ones settle into the picture.
65. ✅ **Buffering Reveal** · `BUFFERING_REVEAL` · mask — A spinner stalls, then the picture jumps in.
66. ✅ **Progressive JPEG** · `PROGRESSIVE_JPEG` · pass — The image sharpens from huge blocks to full detail.
67. ✅ **Interlaced GIF Load** · `INTERLACED_LOAD` · mask — Every 8th row appears first and others fill in.
68. ✅ **Channel Stagger In** · `CHANNEL_STAGGER_IN` · recolor — Red, green and blue appear at different moments.
69. ✅ **Static Resolve** · `STATIC_RESOLVE` · mask — TV static clears into the element.
70. ✅ **Wireframe to Solid** · `WIRE_TO_SOLID` · pass — Outline lines appear first and then fill with color.
71. ✅ **Hologram Boot** · `HOLOGRAM_BOOT` · pass — Flickering cyan lines assemble into the picture.
72. ✅ **Teleport Beam** · `TELEPORT_BEAM` · mask — A bright beam sweeps down, materializing the element.
73. ✅ **Dematerialize** · `DEMATERIALIZE` · mask — The element dissolves into sparkling particles and fades.
74. ✅ **Pixel Sort Resolve** · `PIXEL_SORT_RESOLVE` · pass — Sorted streaks gradually return to the original.
75. ✅ **Vector Trace In** · `VECTOR_TRACE_IN` · pass — Lines draw the outline and color fills afterwards.
76. ✅ **Cut-Paper Assemble** · `CUT_PAPER_ASSEMBLE` · warp — Paper shapes slide in and join up.
77. ✅ **Typewriter Stamp In** · `TYPEWRITER_STAMP_IN` · mask — Stamps hit one by one, building the image.
78. ✅ **Zoom Blur Pop** · `ZOOM_BLUR_POP` · warp — Starts as a streaky zoom blur that snaps sharp.
79. ✅ **Flash Bang In** · `FLASHBANG_IN` · mask — A white flash covers the frame and the element is there after it.
80. ✅ **Lens Wipe Smear** · `LENS_WIPE_SMEAR` · mask — A hand wipes fog from a lens, revealing the element.

# Overlay (90)

## Weather and sky
1. ✅ **Sleet** · `SLEET` · draw — Slanted icy rain mixed with small white pellets.
2. ✅ **Hailstorm** · `HAILSTORM` · draw — White hail bouncing and shattering on impact.
3. ✅ **Blizzard Whiteout** · `BLIZZARD` · draw — Heavy fast snow with wind streaks and low contrast.
4. ✅ **Lightning Fork Sky** · `FORK_SKY` · draw — Branching bolts across the frame with sky flashes.
5. ✅ **Rainbow After Rain** · `RAINBOW_AFTER` · draw — A faint rainbow fading in through a clearing mist.
6. ✅ **Fog Rolling** · `FOG_ROLLING` · field — Low fog banks drifting slowly through the frame.
7. ✅ **Dust Devil** · `DUST_DEVIL` · draw — A small spinning column of dust crossing.
8. ✅ **Monsoon Streaks** · `MONSOON_STREAKS` · draw — Dense heavy rain with splashes at the bottom edge.
9. ✅ **Cherry Blossom Fall** · `BLOSSOM_FALL` · draw — Pink petals drifting down on wind.
10. ✅ **Autumn Leaves Drift** · `AUTUMN_DRIFT` · draw — Orange and red leaves tumbling across.
11. ✅ **Pollen Haze** · `POLLEN_HAZE` · draw — Yellow floating specks with soft glow.
12. ✅ **Frost Crystals Fall** · `FROST_CRYSTALS` · draw — Tiny hexagonal snow crystals twinkling as they drift.
13. ✅ **Aurora Curtains** · `AURORA_CURTAINS` · field — Green and violet ribbons waving at the top.
14. ✅ **Starry Night Swirl** · `STARRY_SWIRL` · field — Swirling blue sky with bright star halos.
15. ✅ **Eclipse Corona** · `ECLIPSE_CORONA` · draw — A dark disc with a flaring ring around it.
16. ✅ **Solar Flare Arc** · `SOLAR_FLARE_ARC` · draw — Looped plasma arcs rising from an edge.
17. ✅ **Twin Moons** · `TWIN_MOONS` · draw — Two moons crossing the sky at different speeds.
18. ✅ **Falling Stars Wish** · `WISH_STARS` · draw — Slow bright stars drifting down with sparkle tails.

## Particles and magic
19. ✅ **Magic Runes Float** · `RUNES_FLOAT` · draw — Glowing symbols drifting up and fading.
20. ✅ **Soul Wisps** · `SOUL_WISPS` · draw — Pale blue flames wandering with tails.
21. ✅ **Spore Cloud** · `SPORE_CLOUD` · draw — Glowing spores puffing out and drifting.
22. ✅ **Pixie Trails** · `PIXIE_TRAILS` · draw — Tiny lights looping with glittery tails.
23. ✅ **Lightning Bugs Swarm** · `LIGHTNING_BUGS` · draw — Many slow blinking insects at dusk.
24. ✅ **Neon Dust** · `NEON_DUST` · draw — Colored specks glowing and shimmering.
25. ✅ **Coin Shower** · `COIN_SHOWER` · draw — Gold coins spinning and bouncing down.
26. ✅ **Gem Rain** · `GEM_RAIN` · draw — Colorful gems falling with glints.
27. ✅ **Petal Burst** · `PETAL_BURST` · draw — Petals explode outward from a point.
28. ✅ **Star Dust Spiral** · `STARDUST_SPIRAL` · draw — Particles spiral inward then outward.
29. ✅ **Smoke Rings Rise** · `SMOKE_RINGS_RISE` · draw — Rings of smoke expanding as they float up.
30. ✅ **Sparks Cascade** · `SPARKS_CASCADE` · draw — Bright sparks falling like a waterfall.
31. ✅ **Glitter Bomb** · `GLITTER_BOMB` · draw — A burst of glitter pieces catching the light.
32. ✅ **Ink Splash Burst** · `INK_SPLASH_BURST` · draw — Black ink drops spraying out.
33. ✅ **Confetti Cannon Pair** · `CONFETTI_CANNONS` · draw — Two cannons fire from the bottom corners.
34. ✅ **Water Balloon Burst** · `WATER_BALLOON_BURST` · draw — A water balloon swells, then bursts into spraying droplets.
35. ✅ **Feather Pillow Fight** · `FEATHER_FIGHT` · draw — Feathers puffing and floating in the air.
36. ✅ **Soap Foam Float** · `SOAP_FOAM` · draw — White foam clumps rising and popping.
37. ✅ **Dragonfly Flight** · `DRAGONFLIES` · draw — Iridescent insects darting in loops.
38. ✅ **Moth Swarm Light** · `MOTH_SWARM` · draw — Moths circling a bright point.
39. ✅ **Bat Colony Exit** · `BAT_COLONY` · draw — Dark bats streaming across the sky.
40. ✅ **Starling Murmuration** · `MURMURATION` · draw — A flock shaping flowing waves.

## Scene dressing
41. ✅ **Film Dust Pass** · `FILM_DUST_PASS` · draw — Little white hairs and specks flick across.
42. ✅ **Dirty Windshield** · `DIRTY_WINDSHIELD` · field — Grime streaks that a wiper clears and refills.
43. ✅ **Steamed Bathroom Mirror** · `STEAM_MIRROR` · field — A fogged surface with a finger-wiped streak.
44. ✅ **Rain on Camera** · `RAIN_ON_CAMERA` · draw — Running droplets distorting the view.
45. ✅ **Cracked Screen Overlay** · `CRACKED_SCREEN` · draw — Spider cracks spreading from an impact.
46. ✅ **Torn Corner Overlay** · `TORN_CORNER_OVERLAY` · draw — A paper corner curling off, with a shadow.
47. ✅ **Tape Strips Crosses** · `TAPE_CROSSES` · draw — Pieces of tape crossing the corners.
48. ✅ **Polaroid Stack Edge** · `POLAROID_STACK_EDGE` · draw — Little instant photos peeking out from behind the element (at the screen's edges on a background), swaying.
49. ✅ **Sticker Sheet Border** · `STICKER_SHEET_BORDER` · draw — The element as a die-cut sticker on its glossy backing sheet, with a dashed cut line and empty peeled slots.
50. ✅ **Film Border Sprockets Roll** · `SPROCKET_ROLL` · draw — Perforated edges scrolling vertically.
51. ✅ **Sticky Notes Cloud** · `STICKY_CLOUD` · draw — Many tiny notes flutter around.
52. ✅ **Paper Airplanes Squadron** · `PLANE_SQUADRON` · draw — A V-formation of paper planes crossing.
53. ✅ **Bubble Tea Pearls** · `PEARL_POUR` · draw — Dark pearls bouncing across the bottom.
54. ✅ **Lantern Festival Sky** · `LANTERN_SKY` · draw — Many glowing lanterns rising slowly.
55. ✅ **Fairy Lights String** · `FAIRY_STRING` · draw — A swagged string of tiny twinkling bulbs.
56. ✅ **Disco Dots Wall** · `DISCO_DOTS` · field — Rows of colored club light spots sliding across the wall behind the element (over it on a background).
57. ✅ **Beam Grid Floor** · `BEAM_GRID_FLOOR` · field — A glowing wireframe floor in perspective rushing toward the viewer, under the element.
58. ✅ **Neon Signs Stack** · `NEON_SIGNS_STACK` · draw — Arrow, star and bolt signs flickering at the sides.
59. ✅ **Streetlight Moths** · `STREETLIGHT_MOTHS` · draw — Cone of lamp light with bugs flying in it.
60. ✅ **Cobweb Corners** · `COBWEB_CORNERS` · draw — Webs hanging with a tiny spider swaying.
61. ✅ **Ivy Frame Growth** · `IVY_FRAME` · draw — Ivy slowly grows around the frame edge.
62. ✅ **Rope Swing Tassels** · `ROPE_TASSELS` · draw — Hanging tassels swinging along the top.
63. ✅ **Curtain Sway Sides** · `CURTAIN_SIDES` · draw — Velvet drapes at the sides gently moving.
64. ✅ **Stage Smoke Floor** · `STAGE_SMOKE_FLOOR` · field — Low smoke crawling along the bottom.
65. ✅ **Rolling Credits Bar** · `CREDITS_BAR` · draw — Tiny scrolling credits lines along the side.
66. ✅ **Barcode Scan Pass** · `BARCODE_SCAN` · draw — A red line scans across a barcode label.
67. ✅ **Price Gun Labels** · `PRICE_LABELS` · draw — Price-gun stickers slapped onto the element one after another, then peeling away to start over.
68. ✅ **Checkout Beep** · `CHECKOUT_BEEP` · draw — A scanner beam runs down the element, then it flashes with a ring and a "BEEP!".
69. ✅ **Pixel Invaders Row** · `INVADERS_ROW` · draw — A row of pixel aliens stepping across the top.
70. ✅ **Pac Chase Dots** · `PAC_CHASE` · draw — A chomping character eats dots across the bottom.
71. ✅ **Falling Blocks Stack** · `BLOCK_STACK_FALL` · draw — Colored tetromino shapes falling into rows.
72. ✅ **Pong Ball Rally** · `PONG_RALLY` · draw — Two paddles and a bouncing square ball.
73. ✅ **Snake Trail Grid** · `SNAKE_GRID` · draw — A growing snake of squares crawling around the edge.
74. ✅ **Platformer Coins Row** · `PLATFORM_COINS` · draw — Spinning coins hovering in a row.
75. ✅ **Health Hearts Row** · `HEARTS_ROW` · draw — Row of hearts that empty and refill.
76. ✅ **Xp Orbs** · `XP_ORBS` · draw — Green orbs flying into the element.
77. ✅ **Loot Beam** · `LOOT_BEAM` · draw — A colored light pillar over the element with sparkles.
78. ✅ **Minimap Corner** · `MINIMAP_CORNER` · draw — A small radar map with blips in a corner.
79. ✅ **Radar Sweep Screen** · `RADAR_SWEEP_SCREEN` · field — A rotating green sweep with fading echoes.
80. ✅ **Quest Complete Banner** · `QUEST_BANNER` · draw — A banner swooping in with sparkles.
81. ✅ **Capture Frame Corners** · `CAPTURE_CORNERS` · draw — Corner brackets snapping around the element.
82. ✅ **Face Scan Mesh** · `FACE_SCAN_MESH` · draw — A triangle mesh with dots that traces the element.
83. ✅ **Data Tags Float** · `DATA_TAGS` · draw — Small labels with lines pointing at spots.
84. ✅ **Digital Rain Heavy** · `DIGITAL_RAIN_HEAVY` · draw — Dense falling glyph streams with bright heads.
85. ✅ **Hex Shield Bubble** · `HEX_SHIELD_BUBBLE` · draw — A hex-cell dome that flashes where hit.
86. ✅ **Orbiting Satellites Ring** · `SAT_RING` · draw — Small satellites passing in rings.
87. ✅ **Gravity Rings** · `GRAVITY_RINGS` · draw — Warped grid rings around a mass.
88. ✅ **Wormhole Tunnel Edge** · `WORMHOLE_EDGE` · field — Swirling tunnel bands around the element.
89. ✅ **Cosmic Dust Lane** · `COSMIC_LANE` · field — A diagonal band of glittering dust.
90. ✅ **Comet Pair Crossing** · `COMET_PAIR` · draw — Two bright comets passing in opposite directions.
