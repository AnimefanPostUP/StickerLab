# Effect ideas 03 — Stylize and Material (ModGroup.STYLIZE, ModGroup.MATERIAL)

90 stylize effects (art media, graphic looks, generative patterns) and 80 material effects
(surfaces the sticker appears to be made of). Format: **Title** · `ENUM_NAME` · kernel kind — what it does.

# Stylize (90)

## Drawing and painting media
1. **Charcoal Smudge** · `CHARCOAL_SMUDGE` · pass — Soft black strokes with smudged edges and paper tooth.
2. **Pastel Chalk** · `PASTEL_CHALK` · pass — Dusty powder strokes with a grainy paper texture.
3. **Watercolor Bloom** · `WATERCOLOR_BLOOM` · pass — Pigment pools at the edges of color regions, with wet blooms.
4. **Gouache Flat** · `GOUACHE_FLAT` · pass — Opaque flat color fields with slight brush ridges.
5. **Acrylic Impasto** · `ACRYLIC_IMPASTO` · pass — Thick directional paint with visible ridge highlights.
6. **Palette Knife** · `PALETTE_KNIFE` · pass — Broad flat smears of color with sharp scraped edges.
7. **Pen and Ink Stipple** · `PEN_INK_STIPPLE` · pass — Dense black dots building up tone, with fine linework.
8. **Ballpoint Scribble** · `BALLPOINT_SCRIBBLE` · pass — Blue ballpoint hatching that follows the brightness.
9. **Marker Bleed** · `MARKER_BLEED` · pass — Fat marker fills with slight overlap streaks and soaked edges.
10. **Crayon Wax** · `CRAYON_WAX` · pass — Waxy rough color with paper showing through.
11. **Spray Paint Fade** · `SPRAY_PAINT_FADE` · pass — Soft-edged spray color with drip and overspray dots.
12. **Linocut Print** · `LINOCUT_PRINT` · pass — Two-tone carved relief shapes with rough edges.
13. **Etching Plate** · `ETCHING_PLATE` · pass — Fine cross-hatched lines in dark ink on cream.
14. **Ukiyo-e Print** · `UKIYOE_PRINT` · pass — Flat color areas, bold outlines and a muted woodblock palette.
15. **Fresco Plaster** · `FRESCO_PLASTER` · pass — Faded pigments on cracked plaster.
16. **Mosaic Tesserae** · `MOSAIC_TESSERAE` · pass — Irregular colored stone tiles with gaps and grout.
17. **Pixel Stain** · `PIXEL_STAIN` · pass — Color soaks into a coarse pixel grid like dye in cloth.
18. **Paint by Numbers** · `PAINT_BY_NUMBERS` · pass — Flat regions outlined with small numerals in them.
19. **Blueprint Sketch Layers** · `SKETCH_LAYERS` · pass — Rough construction lines first, then clean lines on top.
20. **Cel Shade Hard** · `CEL_SHADE_HARD` · pass — Exactly two tone steps with a thick ink outline.

## Graphic design looks
21. **Duotone Print Offset** · `DUOTONE_OFFSET` · pass — Two ink layers slightly offset from each other.
22. **Gradient Mesh Poster** · `MESH_POSTER` · pass — Smooth blended color blobs inside flat shapes.
23. **Swiss Grid Poster** · `SWISS_GRID` · pass — A strict grid of blocks of flat color, with large margins.
24. **Bauhaus Shapes** · `BAUHAUS_SHAPES` · draw — Circles, triangles and squares arranged over the image in primary colors.
25. **Memphis Confetti** · `MEMPHIS_CONFETTI` · draw — Squiggles, dots and triangles floating over the picture.
26. **Vaporwave Grid Skin** · `VAPOR_GRID_SKIN` · pass — A pink and cyan perspective grid blended into dark areas.
27. **Brutalist Block** · `BRUTALIST_BLOCK` · pass — Heavy gray concrete-colored blocks with stark shadows.
28. **Risograph Misprint** · `RISO_MISPRINT` · pass — Layers of ink drifting out of register.
29. **Letterbox Poster Border** · `POSTER_BLEED` · pass — Cut-off crop marks and registration targets at the corners.
30. **Isometric Cubes** · `ISO_CUBES` · pass — The image rebuilt from small isometric cubes of different heights.
31. **Pixel Isometric** · `PIXEL_ISO` · pass — Isometric tile blocks colored by the image.
32. **Voxel Towers** · `VOXEL_TOWERS` · pass — Columns of height proportional to brightness.
33. **Bar Code Art** · `BARCODE_ART` · pass — The image as vertical bars whose width follows brightness.
34. **QR Mosaic** · `QR_MOSAIC` · pass — Black and white squares in a QR-code-like pattern.
35. **Circuit Board Skin** · `CIRCUIT_SKIN` · pass — Traces and solder pads drawn from the image's edges.
36. **Blueprint Annotated** · `BLUEPRINT_NOTES` · draw — Dimension lines and callouts over a blue technical drawing.
37. **Topographic Map** · `TOPO_MAP` · pass — Brightness as elevation, drawn with labeled contour lines.
38. **Sheet Music Lines** · `SHEET_MUSIC` · pass — Five-line staves with note heads placed on bright spots.
39. **Seismograph Trace** · `SEISMOGRAPH` · pass — Scrolling jagged lines with amplitude from brightness.
40. **Thermal Camera Palette** · `THERMAL_CAMERA_PAL` · recolor — Rainbow thermal-imaging palette with crosshair readout.

## Generative and abstract
41. **Voronoi Stained** · `VORONOI_STAINED` · pass — Irregular cells filled with the average color, black borders.
42. **Delaunay Shards** · `DELAUNAY_SHARDS` · pass — Triangulated facets shaded by color, slightly shifting.
43. **Hex Tile Shift** · `HEX_TILE_SHIFT` · pass — Hex cells each take the average color and breathe in size.
44. **Spirograph Lines** · `SPIROGRAPH_LINES` · draw — Overlapping looping curves colored by the image.
45. **Wire Sphere** · `WIRE_SPHERE` · draw — A rotating wireframe globe sampling the image's colors.
46. **Lissajous Scribble** · `LISSAJOUS_SCRIBBLE` · draw — A tangle of curves drawn in the image's colors.
47. **Perlin Contours** · `PERLIN_CONTOURS` · pass — Wobbling topographic lines over smooth noise.
48. **Reaction Diffusion Skin** · `REACTION_DIFFUSION_SKIN` · pass — Coral-like patterns grown from the image's edges.
49. **Cellular Automata** · `CELLULAR_AUTOMATA` · pass — A rule-based evolving grid seeded by the image.
50. **L-System Branches** · `LSYSTEM_BRANCHES` · draw — Fractal branches growing from bright points.
51. **Truchet Tiles** · `TRUCHET_TILES` · pass — Quarter-circle tiles flipped by brightness, forming flowing curves.
52. **Maze Render** · `MAZE_RENDER` · pass — The image as the walls of a generated maze.
53. **Dot Grid Waves** · `DOT_GRID_WAVES` · pass — Dots of varying size laid on a wave-distorted grid.
54. **Line Scan Portrait** · `LINE_SCAN_PORTRAIT` · pass — Wavering horizontal lines whose amplitude follows brightness.
55. **Concentric Circles Portrait** · `CONCENTRIC_PORTRAIT` · pass — Rings with thickness from brightness, centered on the image.
56. **Spiral Portrait** · `SPIRAL_PORTRAIT` · pass — One continuous spiral line modulated by brightness.
57. **Halftone Triangles** · `HALFTONE_TRIANGLES` · pass — Triangles that scale with brightness on a regular grid.
58. **Typographic Portrait** · `TYPO_PORTRAIT` · pass — Letters of varying weight forming the image.
59. **Emoji Mosaic** · `EMOJI_MOSAIC` · pass — Small emoji picked by average color.
60. **Color Chip Swatches** · `COLOR_CHIPS` · pass — A grid of paint-sample cards, each in the local average color.

## Photographic and comic styles
61. **Comic Panel Split** · `COMIC_PANEL_SPLIT` · pass — The image divided into angled comic panels with gutters.
62. **Manga Screentone** · `MANGA_TONE` · pass — Black and white with patterned tone dots and speed hatching.
63. **Pulp Cover** · `PULP_COVER` · pass — Aged yellow paper, strong inks and offset halftones.
64. **Newspaper Dots** · `NEWSPAPER_DOTS` · pass — Coarse black halftone on gray newsprint with ink spread.
65. **Retro Ad** · `RETRO_AD` · pass — Fifties flat color with crisp outlines and a slight misprint.
66. **Wanted Poster Print** · `WANTED_PRINT` · pass — Sepia print on rough paper with torn edges.
67. **Passport Photo** · `PASSPORT_PHOTO` · pass — Flat flash look with a blue backdrop and stamp overlay.
68. **Mugshot Lines** · `MUGSHOT_LINES` · draw — Height marks behind the subject with a number board.
69. **Cyanotype Sun Print** · `SUN_PRINT` · pass — White silhouettes against deep blue, with crisp leaf-like edges.
70. **X-Ray Film** · `XRAY_FILM` · recolor — Inverted blue-gray translucency with bone-bright edges.

## Pixel and low-bit styles
71. **Bayer Dither Wave** · `BAYER_DITHER_WAVE` · pass — Ordered dither threshold that shifts over time.
72. **Blue Noise Stipple** · `BLUE_NOISE_STIPPLE` · pass — Evenly spread dots for a cleaner stipple look.
73. **One-Bit Shaded** · `ONE_BIT_SHADED` · pass — Pure black and white with patterned shading.
74. **Two-Bit Gray** · `TWO_BIT_GRAY` · recolor — Only four gray levels with chunky banding.
75. **Atari Raster Bars** · `ATARI_RASTER_BARS` · field — Horizontal color bars behind low-res shapes.
76. **Sprite Sheet Flicker** · `SPRITE_FLICKER` · pass — Pixel-art sprite with alternate lines vanishing, like old hardware limits.
77. **Tile Map Style** · `TILE_MAP_STYLE` · pass — Image rebuilt from repeating 8×8 tiles from a small set.
78. **Mode 7 Floor** · `MODE7_FLOOR` · warp — The picture laid flat and scrolled in a SNES-style perspective.
79. **ASCII Color Matrix** · `ASCII_COLOR_MATRIX` · pass — Colored characters chosen by brightness.
80. **Braille Dots** · `BRAILLE_DOTS` · pass — Image rendered in Braille-style 2×4 dot cells.
81. **Hex Dump** · `HEX_DUMP` · pass — Rows of hex digits colored by the image.
82. **Binary Rain Skin** · `BINARY_SKIN` · pass — 0s and 1s sized by brightness.
83. **Punch Card** · `PUNCH_CARD` · pass — Holes punched in a tan card in the image's pattern.
84. **Cross Stitch Chart** · `STITCH_CHART` · pass — Colored grid with symbol markers like a pattern chart.
85. **Lego Plate** · `LEGO_PLATE` · pass — Round-studded bricks with a limited color palette.
86. **Perler Melt** · `PERLER_MELT` · pass — Fused beads that sag slightly into each other.
87. **Pegboard** · `PEGBOARD` · pass — Colored pegs in holes at different heights.
88. **LED Cube** · `LED_CUBE` · pass — Dim 3D glowing dots layered with depth.
89. **Flip Disc Board** · `FLIP_DISC_BOARD` · pass — Black and yellow flipping discs forming the image.
90. **Split-Flap Image** · `SPLIT_FLAP_IMAGE` · pass — Flaps flipping to new tones row by row.

# Material (80)

## Metals and minerals
1. **Copper Patina** · `COPPER_PATINA` · pass — Orange copper with turquoise oxidation in the crevices.
2. **Brass Polish** · `BRASS_POLISH` · pass — Warm yellow metal with sharp streak reflections.
3. **Chrome Liquid** · `CHROME_LIQUID` · pass — Mirror metal that ripples as if molten.
4. **Gunmetal** · `GUNMETAL` · pass — Dark bluish steel with subtle sheen.
5. **Titanium Anodized** · `TITANIUM_ANODIZED` · pass — Rainbow-tinted metal from thin-film color.
6. **Rose Gold** · `ROSE_GOLD` · pass — Soft pink metallic with bright specular edges.
7. **Hammered Metal** · `HAMMERED_METAL` · pass — Dimpled metal surface with small bright dents.
8. **Wrought Iron** · `WROUGHT_IRON` · pass — Black scrolled iron with a rough surface.
9. **Rusted Steel Sheet** · `RUSTED_SHEET` · pass — Rust patches growing across a steel sheet over the loop.
10. **Molten Metal** · `MOLTEN_METAL` · pass — Bright orange liquid with cooling black crust.
11. **Mercury Pool** · `MERCURY_POOL` · pass — Quick-moving silver drops that merge and split.
12. **Opal** · `OPAL` · pass — Milky stone with shifting rainbow flecks inside.
13. **Obsidian** · `OBSIDIAN` · pass — Black volcanic glass with curved sharp reflections.
14. **Amethyst Cluster** · `AMETHYST_CLUSTER` · pass — Purple crystal facets with bright points.
15. **Emerald Cut** · `EMERALD_CUT` · pass — Deep green gem faces with step-cut reflections.
16. **Lapis Lazuli** · `LAPIS_LAZULI` · pass — Deep blue stone with gold pyrite flecks.
17. **Jade Carved** · `JADE_CARVED` · pass — Translucent green stone with soft inner glow.
18. **Pearl Nacre** · `PEARL_NACRE` · pass — Soft iridescent shell sheen with pink and green shifts.
19. **Amber Fossil** · `AMBER_FOSSIL` · pass — Honey translucent resin with tiny trapped specks.
20. **Meteorite** · `METEORITE` · pass — Dark metal with a crystal Widmanstätten pattern.

## Soft and organic
21. **Velvet** · `VELVET` · pass — Deep soft cloth with edge-bright rim light.
22. **Satin** · `SATIN` · pass — Smooth fabric with long flowing sheen.
23. **Corduroy** · `CORDUROY` · pass — Vertical ridged fabric with soft shading.
24. **Burlap** · `BURLAP` · pass — Coarse woven sack texture with loose threads.
25. **Wool Yarn** · `WOOL_YARN` · pass — Fuzzy twisted threads following the shape.
26. **Crochet** · `CROCHET` · pass — Looped yarn stitches in rows with little gaps.
27. **Terry Towel** · `TERRY_TOWEL` · pass — Loops of cotton with soft shadow between them.
28. **Suede** · `SUEDE` · pass — Matte napped leather that changes shade when brushed.
29. **Snakeskin** · `SNAKESKIN` · pass — Overlapping diamond scales with sheen.
30. **Crocodile Leather** · `CROC_LEATHER` · pass — Embossed square plates with dark seams.
31. **Cork Board** · `CORK_BOARD` · pass — Speckled tan cork with small holes.
32. **Bamboo** · `BAMBOO` · pass — Pale green stalks with ring nodes and vertical grain.
33. **Straw Weave** · `STRAW_WEAVE` · pass — Woven pale yellow strands with gaps.
34. **Moss Fur** · `MOSS_FUR` · pass — Soft green tufts with a velvety top light.
35. **Coral Reef** · `CORAL_REEF` · pass — Branching porous pink and orange surface.
36. **Seashell Ridge** · `SEASHELL_RIDGE` · pass — Radial ridges with pearly shading.
37. **Bone** · `BONE_MATERIAL` · pass — Pale porous surface with yellowed shadow areas.
38. **Eggshell** · `EGGSHELL` · pass — Smooth speckled shell with hairline cracks.
39. **Honeycomb** · `HONEYCOMB_MAT` · pass — Hex wax cells, partly filled with glowing honey.
40. **Spider Silk** · `SPIDER_SILK` · pass — Fine glistening threads with tiny dew drops.

## Plastics, glass and liquids
41. **Matte Rubber** · `MATTE_RUBBER` · pass — Soft dark rubber with no gloss and slight squishy edges.
42. **Silicone Soft** · `SILICONE_SOFT` · pass — Smooth translucent flexible surface.
43. **Vinyl Record** · `VINYL_RECORD` · pass — Black grooved disc with rotating reflections.
44. **Lego Plastic** · `LEGO_PLASTIC` · pass — Shiny hard ABS with crisp small highlights.
45. **Frosted Acrylic** · `FROSTED_ACRYLIC` · pass — Translucent colored plastic with a blur inside.
46. **Stained Glass Lead** · `STAINED_LEAD` · pass — Colored glass panes separated by dark lead lines.
47. **Lava Glass** · `LAVA_GLASS` · pass — Glass with slow glowing swirls inside.
48. **Blown Glass** · `BLOWN_GLASS` · pass — Thin curved glass with swirled color and bright rim.
49. **Sea Glass** · `SEA_GLASS` · pass — Frosted, softly colored tumbled glass.
50. **Jelly Cube** · `JELLY_CUBE` · pass — Wobbling translucent gel with inner glow.
51. **Gelatin Wobble** · `GELATIN_WOBBLE` · warp — Gel surface that jiggles with a bright top.
52. **Water Droplet Skin** · `WATER_DROPLET_SKIN` · pass — Beads of water refracting the image beneath.
53. **Oil Slick** · `OIL_SLICK` · pass — Rainbow swirls on dark water.
54. **Milk Pour** · `MILK_POUR` · pass — Creamy flow with soft lighting and folds.
55. **Chocolate Melt** · `CHOCOLATE_MELT` · pass — Dark glossy chocolate with slowly sliding highlights.
56. **Caramel Drip** · `CARAMEL_DRIP` · pass — Amber sauce running over the shape.
57. **Wax Candle** · `WAX_CANDLE` · pass — Soft translucent wax with a warm inner glow.
58. **Ice Cracked** · `ICE_CRACKED` · pass — Clear ice with white fracture lines and trapped bubbles.
59. **Snow Powder** · `SNOW_POWDER` · pass — Soft white dusting in the upward-facing parts.
60. **Cotton Candy** · `COTTON_CANDY` · pass — Fluffy pastel fibers with a feathery edge.

## Man-made surfaces
61. **Cardboard Corrugated** · `CARDBOARD_CORRUGATED` · pass — Ridged brown board with torn layers showing.
62. **Brick Wall** · `BRICK_WALL` · pass — Rows of brick and mortar tinted by the image.
63. **Tile Floor** · `TILE_FLOOR` · pass — Ceramic square tiles with grout lines.
64. **Asphalt Road** · `ASPHALT_ROAD` · pass — Dark gravelly surface with faded lane paint.
65. **Chain Link Weave** · `CHAIN_LINK_WEAVE` · pass — Diamond wire mesh with highlights on each link.
66. **Chainmail** · `CHAINMAIL` · pass — Small interlocked metal rings.
67. **Carbon Fiber** · `CARBON_FIBER` · pass — Black woven twill with a shifting glossy sheen.
68. **Circuit Silicon** · `SILICON_WAFER` · pass — Rainbow-reflective chip surface with tiny geometry.
69. **Neon Acrylic Sign** · `NEON_ACRYLIC` · pass — Edge-lit transparent plastic with a glowing outline.
70. **LED Strip Wrap** · `LED_STRIP_WRAP` · pass — Rows of tiny lit LEDs on a dark base.
71. **Paper Bag** · `PAPER_BAG` · pass — Crinkled kraft paper with soft folds.
72. **Tissue Paper** · `TISSUE_PAPER` · pass — Thin translucent layers with crumpled lines.
73. **Origami Foil** · `ORIGAMI_FOIL` · pass — Folded shiny paper with sharp creases.
74. **Wallpaper Peeling** · `WALLPAPER_PEEL` · pass — Faded printed paper curling from the walls.
75. **Graffiti Wall** · `GRAFFITI_WALL` · pass — Rough concrete with layered spray tags.
76. **Chalk Pavement** · `CHALK_PAVEMENT` · pass — Bright chalk lines on gray concrete.
77. **Embossed Seal** · `EMBOSSED_SEAL` · pass — Paper stamped with raised shapes and no ink.
78. **Debossed Leather** · `DEBOSSED_LEATHER` · pass — Pressed-in image on brown leather with dark edges.
79. **Gold Leaf** · `GOLD_LEAF` · pass — Thin cracked gold flakes with uneven coverage.
80. **Porcelain** · `PORCELAIN` · pass — Smooth white glaze with fine crackle and blue painted accents.
