# Effect ideas 04 — Light & shape and Distort (EffectGroup.LIGHT, EffectGroup.DISTORT)

128 light/shape effects (glows, shadows, rim, volumetrics, outlines) and 85 distortions (warps and pixel moves).
Format: **Title** · `ENUM_NAME` · kernel kind — what it does.

# Light & shape (128)

## Glows and halos
1. ✅ **Soft Aura Breath** · `AURA_BREATH` · pass — A wide faint glow that expands and contracts with a slow pulse.
2. ✅ **Double Halo** · `DOUBLE_HALO` · pass — Two rings of glow in different colors at different distances.
3. ✅ **Glow Echo** · `GLOW_ECHO` · pass — Glow rings spawn at the edge and drift outward, fading.
4. ✅ **Pulsar Rays** · `PULSAR_RAYS` · draw — Thin rays burst outward from the outline in short pulses.
5. ✅ **Candy Rim Glow** · `CANDY_RIM_GLOW` · pass — A bubblegum-pink inner rim with a soft outer fade.
6. ✅ **Hot Core** · `HOT_CORE` · pass — The brightest parts bloom toward white, the edges stay colored.
7. ✅ **Cold Fire Aura** · `COLD_FIRE_AURA` · pass — Blue flame-shaped glow rising off the outline.
8. ✅ **Golden Hour Rim** · `GOLDEN_RIM` · pass — Warm low-angle rim light on one side only.
9. ✅ **Moon Rim** · `MOON_RIM` · pass — Pale blue rim on the top edge with a dim fill.
10. ✅ **Neon Duo Rim** · `NEON_DUO_RIM` · pass — Pink on one edge and cyan on the opposite one.
11. ✅ **Soft Orb Backlight** · `ORB_BACKLIGHT` · field — A big blurred circle of light behind the element.
12. ✅ **Stained Window Glow** · `WINDOW_GLOW` · field — Colored panes of light cast behind the element.
13. ✅ **Breathing Bloom** · `BREATHING_BLOOM` · pass — Bloom strength swells and relaxes smoothly.
14. ✅ **Starlight Edge** · `STARLIGHT_EDGE` · draw — Tiny four-point stars appear along bright edges.
15. ✅ **Heat Shimmer Glow** · `HEAT_SHIMMER_GLOW` · pass — A glow that wavers as if above hot air.
16. ✅ **Radioactive Glow** · `RADIOACTIVE_GLOW` · pass — Lime glow with slow bubbling variation.
17. ✅ **Spectral Glow** · `SPECTRAL_GLOW` · pass — A pale ghostly outline glow that flickers unevenly.
18. ✅ **Energy Shield Glow** · `ENERGY_SHIELD_GLOW` · pass — A hexagon-patterned bubble glow ringing the element.

## Shadows and depth
19. ✅ **Drop Shadow Spin** · `SHADOW_SPIN` · pass — A hard shadow that orbits the element like a sundial.
20. ✅ **Stretched Dusk Shadow** · `DUSK_SHADOW` · pass — A very long soft shadow lengthening as light lowers.
21. ✅ **Stacked Shadows** · `STACKED_SHADOWS` · pass — Several offset flat shadows in fading colors.
22. ✅ **Cutout Shadow** · `CUTOUT_SHADOW` · pass — A paper card behind the element catches its shadow; whatever misses the card is cut away.
23. ✅ **Contact Shadow** · `CONTACT_SHADOW` · pass — A tight dark smudge right under the bottom edge.
24. ✅ **Floating Shadow** · `FLOATING_SHADOW` · pass — The element bobs up and down over a soft floor shadow that shrinks as it rises.
25. ✅ **Color Shadow** · `COLOR_SHADOW` · pass — A shadow colored by the image rather than black.
26. ✅ **Hard Pixel Shadow** · `PIXEL_SHADOW` · pass — A crisp stair-step shadow in a flat color.
27. ✅ **Dashed Shadow** · `DASHED_SHADOW` · pass — A shadow made of short strokes like a technical drawing.
28. ✅ **Hatched Shadow** · `HATCHED_SHADOW` · pass — Diagonal hatch lines fill the shadow area.
29. ✅ **Ambient Occlusion Fake** · `FAKE_AO` · pass — Darkening in creases and tight corners.
30. ✅ **Light Wrap** · `LIGHT_WRAP` · pass — Background light bleeds slightly around the element's edge.
31. ✅ **Soft Penumbra** · `SOFT_PENUMBRA` · pass — A shadow that blurs more with distance from the element.
32. ✅ **Cast Silhouette Wall** · `CAST_WALL` · pass — A large dark silhouette projected on a wall behind.
33. ✅ **Reflection Floor Blur** · `FLOOR_REFLECT_BLUR` · pass — A mirrored copy below that fades and blurs with distance.
34. ✅ **Water Reflection Ripple** · `WATER_REFLECT_RIPPLE` · warp — A reflection below with moving ripples.

## Volumetric light
35. ✅ **Window Beams Dust** · `BEAMS_DUST` · field — Slanted light shafts with floating bright specks.
36. ✅ **Underwater Shafts** · `WATER_SHAFTS` · field — Wavering light shafts coming from the top.
37. ✅ **Forest Canopy Light** · `CANOPY_LIGHT` · field — Dappled shafts through leaves with slow movement.
38. ✅ **Cathedral Shaft** · `CATHEDRAL_SHAFT` · field — One broad dusty beam from a high window.
39. ✅ **Searchlight Fog** · `SEARCH_FOG` · field — A cone of light cutting through a hazy layer.
40. ✅ **Lamp Cone** · `LAMP_CONE` · field — A downward cone of warm light that sways slightly.
41. ✅ **Sun Pillar** · `SUN_PILLAR` · field — A vertical column of light rising above a bright point.
42. ✅ **Light Curtain** · `LIGHT_CURTAIN` · field — Vertical translucent bands drifting sideways.
43. ✅ **Tyndall Beam** · `TYNDALL_BEAM` · field — A thin visible laser-like beam through haze.
44. ✅ **Back-lit Smoke** · `BACKLIT_SMOKE` · field — Dark puffs of smoke rise behind the element with glowing edges lit from behind.
45. ✅ **Crepuscular Burst** · `CREPUSCULAR_BURST` · field — Rays radiate out from behind the element's edge.
46. ✅ **Spot Cone Pair** · `SPOT_CONE_PAIR` · field — Two crossing beams from the corners.

## Shape and outline treatments
47. ✅ **Inflate Bevel** · `INFLATE_BEVEL` · pass — Edges rounded and lit like a pillow.
48. ✅ **Chisel Bevel** · `CHISEL_BEVEL` · pass — Sharp angled edge facets with hard highlights.
49. ✅ **Sticker Peel Edge** · `STICKER_PEEL_EDGE` · pass — A white die-cut border with a lifted corner shading.
50. ✅ **Torn Edge** · `TORN_EDGE_SHAPE` · pass — The outline becomes ragged like torn paper.
51. ✅ **Stamp Perforation** · `STAMP_PERF` · pass — Postage-stamp scalloped holes along the edge.
52. ✅ **Rounded Square Crop** · `SQUIRCLE_CROP` · mask — A squircle mask that changes corner radius.
53. ✅ **Hex Crop** · `HEX_CROP` · mask — A hexagon-shaped frame that slowly rotates.
54. ✅ **Comic Burst Crop** · `BURST_CROP` · mask — A spiky speech-burst silhouette around the element.
55. ✅ **Ticket Crop** · `TICKET_CROP` · mask — Notches cut out at the sides like a ticket.
56. ✅ **Blob Morph Crop** · `BLOB_MORPH_CROP` · mask — A smooth blob outline that morphs through shapes.
57. ✅ **Inner Stroke Pulse** · `INNER_STROKE_PULSE` · pass — A stroke inside the edge that breathes in thickness.
58. ✅ **Sketchy Outline Wobble** · `SKETCHY_OUTLINE` · pass — A hand-drawn double outline that redraws each beat.
59. ✅ **Gradient Outline** · `GRADIENT_OUTLINE` · pass — Outline color blends around the shape through a gradient.
60. ✅ **Outline Gap Dashes** · `OUTLINE_DASH_SPIN` · pass — Dashes marching around the contour.
61. ✅ **Offset Duplicate Outline** · `DUP_OUTLINE` · pass — A second outline drawn off to the side in another color.
62. ✅ **Notched Outline** · `NOTCH_OUTLINE` · pass — Bites and gaps cut into the outline.
63. ✅ **Barbed Outline** · `BARBED_OUTLINE` · pass — Small spikes along the contour like barbed wire.
64. ✅ **Pillow Shading** · `PILLOW_SHADING` · pass — Brightness rising smoothly toward the shape's center.
65. ✅ **Cutout Emboss** · `CUTOUT_EMBOSS` · pass — The shape appears punched through a thick sheet.
66. ✅ **Layer Sandwich** · `LAYER_SANDWICH` · pass — Several grown outlines stacked as paper layers.
67. ✅ **Neon Tube Bend** · `NEON_TUBE_BEND` · pass — Outline drawn as bent glass tube with end caps.
68. ✅ **Chalk Outline Body** · `CHALK_OUTLINE` · pass — Dusty white outline as if drawn on the ground.
69. ✅ **Stitched Patch** · `STITCHED_PATCH` · pass — A felt-patch look with a stitched border.
70. ✅ **Bubble Wrap Edge** · `BUBBLE_WRAP_EDGE` · pass — Inflated blisters lined along the edge, popping in turn.
71. ✅ **Melted Edge** · `MELTED_EDGE` · pass — The lower edge sags in drips that retract.
72. ✅ **Sunken Print** · `SUNKEN_PRINT` · pass — The image looks pressed into the surface.
73. ✅ **Rimlit Cutout** · `RIMLIT_CUTOUT` · pass — A flat cutout lit only along its edge.
74. ✅ **Coin Rim** · `COIN_RIM` · pass — A raised ridged rim with tiny notches.
75. ✅ **Ink Blot Halo** · `INK_BLOT_HALO` · pass — Irregular ink spill around the shape.
76. ✅ **Lens Aperture Crop** · `APERTURE_CROP` · mask — A polygonal aperture opening and closing.
77. ✅ **Keyhole Shadow** · `KEYHOLE_SHADOW` · mask — A keyhole of light on a black frame.
78. ✅ **Doorway Glow** · `DOORWAY_GLOW` · field — A bright rectangular portal outline behind the element.
79. ✅ **Halo Ring Tilted** · `HALO_RING_TILTED` · draw — An elliptical ring that orbits at an angle.
80. ✅ **Polygon Frame Morph** · `POLY_FRAME_MORPH` · draw — A frame that morphs from triangle to hexagon to circle.

## Sky light, edges and stage light
81. ✅ **Sundog Pair** · `SUNDOG_PAIR` · field — Two bright rainbow-tinged spots flank the element on a faint ring.
82. ✅ **Light Pillars Night** · `ICE_PILLARS` · field — Thin colored columns stand in cold air around the element and waver.
83. ✅ **Aurora Backlight** · `AURORA_BACKLIGHT` · field — Slow curtains of green and violet light hang behind the element.
84. ✅ **Fireflies Halo** · `FIREFLY_HALO` · draw — Small warm lights wander around the outline and blink.
85. ✅ **Moonbow Arc** · `MOONBOW_ARC` · field — A pale soft rainbow arc stands over the element.
86. ✅ **Glory Rings** · `GLORY_RINGS` · field — Faint colored rings centered behind the element, breathing outward.
87. ✅ **Green Flash Horizon** · `HORIZON_FLASH` · field — A low glow sweeps along a horizon under the element and flashes green.
88. ✅ **Zodiacal Cone** · `ZODIACAL_LIGHT` · field — A tall slanted cone of faint dawn light with dust in it.
89. ✅ **Lantern Swarm Glow** · `LANTERN_GLOW` · draw — Soft paper-lantern orbs rise behind the element and light its rim.
90. ✅ **Bioluminescent Wake** · `BIOLUME_WAKE` · pass — Blue-green sparks trail around the outline like disturbed plankton.
91. ✅ **Iridescent Cloud** · `IRIDESCENT_CLOUD` · field — Mother-of-pearl colored wisps drift behind the element.
92. ✅ **Sun Glade Path** · `SUN_GLADE` · field — A shimmering path of glitter runs down from the element like sun on water.
93. ✅ **Ember Updraft Light** · `EMBER_UPLIGHT` · draw — Glowing motes rise from below and warm the lower edge.
94. ✅ **Twilight Wedge** · `TWILIGHT_WEDGE` · field — Layered dusk bands of color fan out from below the element.
95. ✅ **Laser Trace Edge** · `LASER_TRACE_EDGE` · pass — A bright point races around the outline leaving a cooling trail.
96. ✅ **Plasma Corona** · `PLASMA_CORONA` · pass — Restless tongues of plasma lick out from the whole outline.
97. ✅ **Frosted Rim** · `FROSTED_RIM` · pass — A band of sparkling ice crystals grows and melts along the edge.
98. ✅ **Interference Edge** · `INTERFERENCE_EDGE` · pass — Thin-film color fringes ripple along concentric bands outside the shape.
99. ✅ **Ribbon Halo** · `RIBBON_HALO` · pass — Two twisting light ribbons weave around the contour.
100. ✅ **Ghost Contours** · `GHOST_CONTOURS` · pass — Thin copies of the outline expand in steps and fade like sonar.
101. ✅ **Bulb Studs** · `BULB_STUDS` · pass — Round lamps set into the inner edge that chase each other.
102. ✅ **Gilded Edge Sweep** · `GILDED_SWEEP` · pass — A gold leaf border with a highlight that travels round it.
103. ✅ **Pinstripe Aura** · `PINSTRIPE_AURA` · pass — Fine concentric lines in two colors surround the shape.
104. ✅ **Shard Halo** · `SHARD_HALO` · pass — Angular crystal spikes of light radiate from the contour.
105. ✅ **Drip Light** · `DRIP_LIGHT` · pass — Glowing liquid beads run down from the lower edge and fade.
106. ✅ **Edge Spectrograph** · `EDGE_EQUALIZER` · pass — Light bars stand out from the outline and bounce like an equalizer.
107. ✅ **Depth Fade Rim** · `ATMOS_RIM` · pass — Edges fade into a tinted haze so the middle stands forward.
108. ✅ **Venetian Light** · `VENETIAN_LIGHT` · recolor — Bands of light and shade from window blinds slide across the element.
109. ✅ **Candle Trio Glow** · `CANDLE_TRIO` · field — Three flickering warm light pools sit low behind the element.
110. ✅ **Disco Floor Uplight** · `FLOOR_TILES_GLOW` · field — Colored floor tiles below light up in turns and tint the air above.
111. ✅ **Projector Test Beam** · `FILM_PROJECTOR_CONE` · field — A flickering cone of projector light with dust crosses behind.
112. ✅ **Neon Sign Backboard** · `NEON_BACKBOARD` · draw — Glowing tube arcs and dashes blink on the wall behind.
113. ✅ **Sparkler Writing** · `SPARKLER_LOOPS` · draw — A sparkler draws loops of fading sparks around the element.
114. ✅ **Kaleido Light** · `KALEIDO_LIGHT` · field — Mirrored colored light patches turn behind the element.
115. ✅ **Caustic Ring Floor** · `CAUSTIC_FLOOR` · field — A wavering net of pool light lies on the floor under the element.
116. ✅ **Laser Fan** · `LASER_FAN_BACK` · draw — Thin beams fan out from behind and sweep like a concert rig.
117. ✅ **Scanner Bar Light** · `SCANNER_BAR` · recolor — A bright bar passes over the element, lighting what it crosses.
118. ✅ **Holo Pedestal** · `HOLO_PEDESTAL` · draw — Rings of light stacked under the element like a projector base.
119. ✅ **Studio Three Point** · `THREE_POINT_LIGHT` · pass — Key, fill and rim light that circle the element together.
120. ✅ **Chromatic Spotlight** · `RGB_SPOTS` · recolor — Red, green and blue spots cross on the element and mix to white.
121. ✅ **Matrix Glyph Halo** · `GLYPH_HALO` · draw — Small glowing symbols stream upward behind the element.
122. ✅ **Portal Swirl Light** · `PORTAL_SWIRL_LIGHT` · field — A spiral of light turns behind the element like an opening gate.
123. ✅ **Paparazzi Flashes** · `FLASH_BURSTS` · draw — Camera flashes pop at random spots around the element.
124. ✅ **Stained Floor Spill** · `GLASS_SPILL` · field — Colored glass light spills in slanted patches across and behind.
125. ✅ **Tesla Glow Arcs** · `TESLA_ARCS` · draw — Branching violet arcs jump from the outline and vanish.
126. ✅ **Lighthouse Sweep Back** · `LIGHTHOUSE_BACK` · field — A turning beam swings behind the element once or twice a loop.
127. ✅ **Black Sun Corona** · `BLACK_SUN_CORONA` · field — A black disc with a ragged white corona behind the element.
128. ✅ **Prism Caustic Streaks** · `PRISM_STREAKS` · field — Short rainbow streaks slide across behind the element.

# Distort (85)

## Waves and ripples
1. ✅ **Standing Wave** · `STANDING_WAVE` · warp — Fixed nodes with regions vibrating up and down.
2. ✅ **Crosshatch Ripple** · `CROSS_RIPPLE` · warp — Two perpendicular wave sets interfering.
3. ✅ **Diagonal Swell** · `DIAGONAL_SWELL` · warp — Large slow waves moving corner to corner.
4. ✅ **Concentric Pulse** · `CONCENTRIC_PULSE` · warp — Radial rings that push pixels in and out.
5. ✅ **Droplet Impact** · `DROPLET_IMPACT` · warp — A single splash ring from a hit point that fades.
6. ✅ **Rain Dimples** · `RAIN_DIMPLES` · warp — Many small ripples blossoming and fading.
7. ✅ **Heatwave Vertical** · `HEATWAVE_V` · warp — Fine vertical shimmer rising upward.
8. ✅ **Seasick Sway** · `SEASICK_SWAY` · warp — The image slowly rolls and stretches like a rocking ship.
9. ✅ **Jellyfish Pulse** · `JELLYFISH_PULSE` · warp — A bell-like squeeze that propagates downward.
10. ✅ **Tidal Pull** · `TIDAL_PULL` · warp — A slow one-directional drag that snaps back.
11. ✅ **Flag Corner Flutter** · `CORNER_FLUTTER` · warp — The far corners flutter more than the pinned side.
12. ✅ **Ribbon Twist** · `RIBBON_TWIST` · warp — The image twists along its width like a flat ribbon.
13. ✅ **Sine Shear Stack** · `SINE_SHEAR_STACK` · warp — Horizontal bands slide with different sine phases.
14. ✅ **Zipper Wave** · `ZIPPER_WAVE` · warp — Alternate rows move in opposite directions.
15. ✅ **Accordion Fold** · `ACCORDION_FOLD` · warp — Vertical creases squeeze and spread the image.
16. ✅ **Heartbeat Throb** · `HEARTBEAT_THROB` · warp — A double-beat expansion from the center.

## Lens-like warps
17. ✅ **Pincushion Pulse** · `PINCUSHION_PULSE` · warp — Edges stretch inward then outward.
18. ✅ **Moustache Distortion** · `MOUSTACHE_DISTORT` · warp — Mixed barrel and pincushion warp that wavers.
19. ✅ **Tilt-Shift Squash** · `TILTSHIFT_SQUASH` · warp — Vertical squeeze in a band, with the rest steady.
20. ✅ **Fisheye Roam** · `FISHEYE_ROAM` · warp — A fisheye bulge that drifts across the image.
21. ✅ **Pinch Roam** · `PINCH_ROAM` · warp — A pinch that wanders along a loop path.
22. ✅ **Lens Swap** · `LENS_SWAP` · warp — Cycles between wide, normal and telephoto geometry.
23. ✅ **Anamorphic Squeeze** · `ANAMORPHIC_SQUEEZE` · warp — Horizontal squeeze that breathes.
24. ✅ **Panini Projection** · `PANINI_PROJECT` · warp — Wide-angle cylinder-like straightening and bending.
25. ✅ **Stereographic Planet** · `STEREO_PLANET` · warp — The image wrapped into a tiny planet.
26. ✅ **Mirror Ball Warp** · `MIRRORBALL_WARP` · warp — The scene reflected on a sphere.
27. ✅ **Droplet Lens Grid** · `DROPLET_LENS_GRID` · warp — A grid of tiny lenses each flipping the scene.
28. ✅ **Peephole Fish** · `PEEPHOLE_FISH` · warp — Extreme door-viewer distortion with dark rim.
29. ✅ **Water Glass Bend** · `WATER_GLASS_BEND` · warp — Looking through a thick glass of water with refraction.
30. ✅ **Prism Split Shift** · `PRISM_SPLIT_SHIFT` · warp — The image duplicated through a prism, shifting together.
31. ✅ **Cylinder Lens Slide** · `CYL_LENS_SLIDE` · warp — A vertical lens bar sliding across and magnifying.
32. ✅ **Kaleido Zoom** · `KALEIDO_ZOOM` · warp — A kaleidoscope zooming in a loop.

## Swirls, twists and folds
33. ✅ **Double Twirl** · `DOUBLE_TWIRL` · warp — Two vortices spinning in opposite directions.
34. ✅ **Spiral Zoom Out** · `SPIRAL_ZOOM_OUT` · warp — Spiral rotation with zoom that expands outward.
35. ✅ **Whirlpool Drain** · `WHIRLPOOL_DRAIN` · warp — The image funnels toward the center and disappears.
36. ✅ **Tornado Column** · `TORNADO_COLUMN` · warp — A tall narrow twist that rises from the bottom.
37. ✅ **Twist Bands** · `TWIST_BANDS` · warp — Rows twist by different amounts.
38. ✅ **Page Curl Loop** · `PAGE_CURL_LOOP` · warp — A page curl that continuously rolls across.
39. ✅ **Cylinder Roll** · `CYL_ROLL` · warp — The image rolls around a cylinder, repeating.
40. ✅ **Origami Crease** · `ORIGAMI_CREASE` · warp — Sharp folds divide the image into shifted triangles.
41. ✅ **Cube Corner Fold** · `CUBE_CORNER` · warp — The image bent as if wrapped around a cube corner.
42. ✅ **Fan Fold** · `FAN_FOLD` · warp — Radial pleats like a paper fan.
43. ✅ **Curtain Pleats** · `CURTAIN_PLEATS` · warp — Vertical drapes with soft shading.
44. ✅ **Wrap Around Sphere Slide** · `SPHERE_SLIDE` · warp — Image slides across a spherical surface.
45. ✅ **Rubber Sheet Pull** · `RUBBER_SHEET` · warp — A point pulls away as if on stretchy fabric.
46. ✅ **Pull Pin Pucker** · `PIN_PUCKER` · warp — The image gathers into creases toward a point.
47. ✅ **Bowtie Pinch** · `BOWTIE_PINCH` · warp — Squeezes at the middle into an hourglass shape.
48. ✅ **Egg Shape Bulge** · `EGG_BULGE` · warp — One end swells like an egg that rotates.

## Slicing, shifting and noise
49. ✅ **Venetian Slide** · `VENETIAN_SLIDE` · warp — Horizontal slats slide alternately.
50. ✅ **Column Drop** · `COLUMN_DROP` · warp — Vertical strips fall by different amounts and rise again.
51. ✅ **Staircase Shift** · `STAIRCASE_SHIFT` · warp — Rows offset in a stepped diagonal.
52. ✅ **Shatter Drift** · `SHATTER_DRIFT` · warp — Irregular pieces drift slightly out of alignment.
53. ✅ **Voronoi Slide** · `VORONOI_SLIDE` · warp — Irregular cells each shift in their own direction.
54. ✅ **Tile Rotation** · `TILE_ROTATE` · warp — Grid squares each rotate in a wave.
55. ✅ **Brick Offset** · `BRICK_OFFSET` · warp — Rows shift like bricks in a wall.
56. ✅ **Pixel Drift Up** · `PIXEL_DRIFT_UP` · warp — Pixels slowly rise like they were evaporating.
57. ✅ **Edge Crawl** · `EDGE_CRAWL` · warp — Warp strength follows edges, making outlines wiggle alone.
58. ✅ **Noise Scrub** · `NOISE_SCRUB` · warp — Fine noise warp as if scrubbed with a rough cloth.
59. ✅ **Hand Tremor** · `HAND_TREMOR` · warp — A fine high-frequency twitch with irregular timing.
60. ✅ **Boil Wobble Radial** · `BOIL_RADIAL` · warp — Outward and inward wobble that changes every few frames.
61. ✅ **Paper Crinkle Warp** · `CRINKLE_WARP` · warp — Sharp small folds as if from a crumpled sheet.
62. ✅ **Smoke Warp** · `SMOKE_WARP` · warp — Slow curling displacement from flowing noise.
63. ✅ **Oil Swirl Warp** · `OIL_SWIRL_WARP` · warp — Marbled swirling flows that keep folding.
64. ✅ **Underwater Wobble** · `UNDERWATER_WOBBLE` · warp — Slow low-frequency lens shimmer with caustic-like scale.
65. ✅ **Foggy Glass Warp** · `FOGGY_GLASS_WARP` · warp — Soft frosted refraction with small wavy offsets.
66. ✅ **Reeded Glass Slide** · `REEDED_SLIDE` · warp — Vertical flutes that slide across, bending the view.
67. ✅ **Pebbled Glass** · `PEBBLED_GLASS` · warp — Irregular round bumps refracting the scene.
68. ✅ **Frosted Cathedral Warp** · `CATHEDRAL_WARP` · warp — Textured glass with large rounded distortions.
69. ✅ **Spinning Strips** · `SPINNING_STRIPS` · warp — Each vertical strip rotates like a turning sign.
70. ✅ **Barber Pole Twist** · `BARBER_TWIST` · warp — Diagonal stripes slide while the image stays curved.
71. ✅ **Gravity Well** · `GRAVITY_WELL` · warp — Pixels sink toward a moving mass.
72. ✅ **Repel Field** · `REPEL_FIELD` · warp — A moving point pushes pixels away.
73. ✅ **Tug of War** · `TUG_OF_WAR` · warp — Opposite sides pull in opposite directions.
74. ✅ **Cinch Waist** · `CINCH_WAIST` · warp — A band pinches in the middle, bulging above and below.
75. ✅ **Vertigo Zoom Warp** · `VERTIGO_WARP` · warp — Center stretches while edges compress, dolly-zoom style.
76. ✅ **Breathing Grid Warp** · `BREATHING_GRID` · warp — A warped grid that inflates and deflates smoothly.
77. ✅ **Inside Out** · `INSIDE_OUT` · warp — The image inverts through its center point.
78. ✅ **Polar Slide** · `POLAR_SLIDE` · warp — Polar coordinates scroll, giving a spiral-like shift.
79. ✅ **Tiny Planet Spin** · `TINY_PLANET_SPIN` · warp — A tiny-planet projection that rotates.
80. ✅ **Square to Circle Warp** · `SQUARE_CIRCLE_WARP` · warp — Morphs the frame from square to disc and back.
81. ✅ **Pixel Liquify Brush** · `LIQUIFY_BRUSH` · warp — An invisible brush drags regions along a looping path.
82. ✅ **Marionette Strings** · `MARIONETTE_WARP` · warp — Several anchor points pulled up and down independently.
83. ✅ **Soft Body Wobble** · `SOFT_BODY_WOBBLE` · warp — A wobble that lags behind a bouncing center.
84. ✅ **Gummy Stretch Corners** · `GUMMY_CORNERS` · warp — Corners stretch out like pulled gum, then snap back.
85. ✅ **Scanline Shear Burst** · `SCANLINE_SHEAR_BURST` · warp — Brief bursts of horizontal shear on random line groups.
