# Effect ideas 02 — Filters (EffectGroup.FILTER)

85 new look filters: whole-image treatments, camera-style grades, retro hardware and film looks.
Format: **Title** · `ENUM_NAME` · kernel kind — what it does.

## Film and photo processes
1. ✅ **Kodachrome Memory** · `KODA_MEMORY` · recolor — Rich reds and deep blues with warm shadows, like old slide film.
2. ✅ **Polaroid Fade** · `POLAROID_FADE` · recolor — Lifted blacks, creamy highlights and a green-yellow cast.
3. ✅ **Daguerreotype** · `DAGUERREOTYPE` · recolor — Silvery mirror-like monochrome with a bruised edge tone.
4. ✅ **Tintype** · `TINTYPE` · recolor — Dark metallic gray plate with harsh contrast and soft corners.
5. ✅ **Albumen Print** · `ALBUMEN_PRINT` · recolor — Warm brown-purple tones with gentle highlights.
6. ✅ **Autochrome** · `AUTOCHROME` · pass — Dyed-grain color, with a speckled pastel look.
7. ✅ **Technicolor Three-Strip** · `TECHNICOLOR_3` · recolor — Saturated red, green and cyan, like classic musical films.
8. ✅ **Super 8 Home Movie** · `SUPER8_HOME` · recolor — Faded warm cast, soft focus and a gate flicker.
9. ✅ **16mm Newsreel** · `NEWSREEL_16` · recolor — Contrasty gray with flicker and slight overexposure.
10. ✅ **Cinestill Halo** · `CINESTILL_HALO` · pass — Red halos around bright lights, tungsten color balance.
11. ✅ **Ektachrome Blue** · `EKTACHROME_BLUE` · recolor — Cool shadows and clean saturated blues.
12. ✅ **Lomo Burn** · `LOMO_BURN` · recolor — Heavy saturation, crushed shadows and dark corners.
13. ✅ **Holga Leak** · `HOLGA_LEAK` · recolor — Soft vignette and uneven color bleeding in from one side.
14. ✅ **Instax Snap** · `INSTAX_SNAP` · recolor — Bright, slightly magenta color and a soft white bloom.
15. ✅ **Sepia Burn** · `SEPIA_BURN` · recolor — Sepia with highlights that scorch toward orange.
16. ✅ **Platinum Print** · `PLATINUM_PRINT` · recolor — Smooth long-scale gray with warm shadows.
17. ✅ **Blueprint Print Fade** · `BLUEPRINT_FADE` · recolor — Cyanotype tones fading in from white.
18. ✅ **Redscale Film** · `REDSCALE_FILM` · recolor — Film loaded backward: reds and oranges everywhere.

## Digital camera and sensor looks
19. ✅ **CCD Compact 2004** · `CCD_COMPACT` · recolor — Slightly clipped highlights, cool whites, and harsh flash on subjects.
20. ✅ **Phone HDR Overcook** · `HDR_OVERCOOK` · pass — Crunchy local contrast with haloing around edges.
21. ✅ **Night Mode Mush** · `NIGHT_MODE_MUSH` · pass — Lifted shadows with smeared detail, like a phone's night mode.
22. ✅ **Portrait Mode Cutout** · `PORTRAIT_MODE_FAKE` · pass — Soft blur on the surroundings with a slightly wrong edge.
23. ✅ **Beauty Smoothing** · `BEAUTY_SMOOTH` · pass — Detail-preserving softening that goes a little too far.
24. ✅ **Auto Sharpen Crunch** · `AUTO_SHARPEN_CRUNCH` · pass — Over-sharpened edges with ringing halos.
25. ✅ **Digital Zoom Mush** · `DIGITAL_MUSH` · pass — Watercolor-like smearing, as if zoomed past the sensor's limit.
26. ✅ **Low Light Grain** · `LOW_LIGHT_GRAIN` · pass — Colored noise concentrated in the dark parts.
27. ✅ **Hot Pixel Field** · `HOT_PIXEL_FIELD` · draw — A few stuck bright pixels flicker on a dark image.
28. ✅ **Rolling Banding** · `ROLLING_BANDING` · recolor — Slow dark horizontal bands, like a screen filmed at the wrong shutter speed.
29. ✅ **Sensor Dust Spots** · `SENSOR_DUST` · draw — Soft dark blobs that hold their position, visible in bright areas.
30. ✅ **Lens Cap Peek** · `LENS_CAP_PEEK` · mask — A dark arc creeps in from a corner as the cap slips.
31. ✅ **Flash Falloff** · `FLASH_FALLOFF` · recolor — Bright center from a direct flash, dark and flat background.
32. ✅ **Red Eye Flash** · `RED_EYE_FLASH` · recolor — Small bright red reflections pop in the lightest round areas.
33. ✅ **Burst Mode Tint** · `BURST_TINT` · recolor — Exposure steps through under, normal and over, like bracketing.
34. ✅ **Panorama Seam** · `PANORAMA_SEAM` · warp — A vertical stitched seam with a slight exposure and offset mismatch.
35. ✅ **Time-Lapse Flicker** · `TIMELAPSE_FLICKER` · recolor — Rapid unevenness in exposure from frame to frame.

## Retro screens and hardware
36. ✅ **Game Boy Green** · `GB_GREEN` · recolor — Four greens, a coarse grid and a faint ghosting.
37. ✅ **Game Boy Pocket Gray** · `GB_POCKET` · recolor — Four neutral grays with a cleaner LCD feel.
38. ✅ **NES Palette** · `NES_PALETTE` · recolor — Snaps colors to an NES-like palette.
39. ✅ **C64 Palette** · `C64_PALETTE` · recolor — The distinctive muddy 16 colors of the early home computer.
40. ✅ **ZX Spectrum Attribute Clash** · `ZX_CLASH` · pass — Only two colors per 8×8 block, with bright flag bleed.
41. ✅ **CGA Cyan Magenta** · `CGA_CYMA` · recolor — Black, cyan, magenta and white only.
42. ✅ **EGA Sixteen** · `EGA_SIXTEEN` · recolor — A 16-color palette with ordered dither.
43. ✅ **Amber Monitor** · `AMBER_MONITOR` · recolor — Orange phosphor monochrome with slight glow.
44. ✅ **Green Phosphor** · `GREEN_PHOSPHOR` · recolor — Single-color green screen with a faint persistence trail.
45. ✅ **Vector Display** · `VECTOR_DISPLAY` · pass — Only bright thin outlines on black, with beam glow.
46. ✅ **Plasma Panel** · `PLASMA_PANEL` · pass — Orange dots on dark, as on an old gas-plasma display.
47. ✅ **VFD Display** · `VFD_DISPLAY` · pass — Cyan-green glowing segments on a dark glass.
48. ✅ **Nixie Glow** · `NIXIE_GLOW` · pass — Warm orange wire-glow look with soft halos.
49. ✅ **Dot Matrix Printout** · `DOT_MATRIX_PRINT` · pass — Printed in rows of visible needle-dots on tractor paper.
50. ✅ **Thermal Printer** · `THERMAL_PRINTER` · pass — Brown-gray dithered print on fading paper, with horizontal banding.
51. ✅ **Fax Machine** · `FAX_MACHINE` · pass — Hard black and white with horizontal line dropouts.
52. ✅ **Teletext Blocks** · `TELETEXT_BLOCKS` · pass — Chunky 2×3 block graphics in eight bright colors.
53. ✅ **Tube TV Bloom** · `TUBE_BLOOM` · pass — Soft bleed around bright shapes and a slightly curved edge.
54. ✅ **Projector Hotspot** · `PROJECTOR_HOTSPOT` · recolor — Bright center that falls off, like an old classroom projector.
55. ✅ **Overhead Transparency** · `OVERHEAD_SHEET` · recolor — Translucent colors with a bright background and slight blur.

## Artistic grades and moods
56. ✅ **Wes Pastel Symmetry** · `PASTEL_STORYBOOK` · recolor — Soft salmon, mint and mustard palette with flat even light.
57. ✅ **Teal Orange Blockbuster** · `TEAL_ORANGE_BLOCK` · recolor — Teal shadows against orange skin tones, the classic action grade.
58. ✅ **Bleach Noir** · `BLEACH_NOIR` · recolor — Almost monochrome, with hard shadows and a hint of color.
59. ✅ **Faded Postcard** · `FADED_POSTCARD` · recolor — Sun-faded cyan shift and warm paper highlights.
60. ✅ **Vintage Magazine** · `VINTAGE_MAGAZINE` · recolor — Slightly yellowed whites and subtle color misregistration.
61. ✅ **Dreamy Haze** · `DREAMY_HAZE` · pass — Soft glow, lifted blacks and a pink-blue cast.
62. ✅ **Gritty Street** · `GRITTY_STREET` · recolor — Desaturated and contrasty with a green shadow tint.
63. ✅ **Dreamscape Pastel** · `DREAMSCAPE_PASTEL` · recolor — Milky colors with lilac shadows and peach highlights.
64. ✅ **Anime Sky Grade** · `ANIME_SKY_GRADE` · recolor — Crisp saturated blues and bright clean whites.
65. ✅ **Cozy Lamp Grade** · `COZY_LAMP` · recolor — Warm yellow with soft shadow orange, as in a lamp-lit room.
66. ✅ **Overcast Mood** · `OVERCAST_MOOD` · recolor — Flat gray-blue light with muted color.
67. ✅ **Studio Ghibli Summer** · `SUMMER_MEADOW_GRADE` · recolor — Lush greens, creamy clouds and warm sunlit yellows.
68. ✅ **Desert Mirage** · `DESERT_MIRAGE` · recolor — Sandy tones and heat shimmer color shift in the highlights.
69. ✅ **Arctic Clean** · `ARCTIC_CLEAN` · recolor — Bright, clean blues and whites with crisp shadows.
70. ✅ **Midnight Blue Wash** · `MIDNIGHT_WASH` · recolor — Everything pulled into deep blue, like moonlit film.
71. ✅ **Candy Shop Grade** · `CANDY_SHOP_GRADE` · recolor — Sugary highlights and lifted pink shadows.
72. ✅ **Apocalypse Orange** · `APOCALYPSE_ORANGE` · recolor — A smoky orange sky color cast with gray shadows.
73. ✅ **Nuclear Winter** · `NUCLEAR_WINTER` · recolor — Cold gray-green with an ashen tone.
74. ✅ **Horror Green** · `HORROR_GREEN` · recolor — Sickly green shadows with cold, drained skin.
75. ✅ **Giallo Red** · `GIALLO_RED` · recolor — Deep saturated reds with theatrical blue fill.

## Display and capture artifacts
76. ✅ **Screen Door Effect** · `SCREEN_DOOR` · pass — A fine visible grid between pixels, like a low-res VR headset (Head moves: the picture slides under the fixed grid).
77. ✅ **Subpixel Stripes** · `SUBPIXEL_STRIPES` · pass — Each pixel shown as red, green and blue vertical stripes.
78. ✅ **OLED Burn Ghost** · `OLED_GHOST` · pass — A faint stuck copy of the picture, shifted and discolored, remains over it (Refreshes: a panel refresh line tries to clear it).
79. ✅ **Dead Backlight** · `DEAD_BACKLIGHT` · recolor — Very dim image with only faint visible detail.
80. ✅ **Color Banding** · `COLOR_BANDING` · recolor — Smooth gradients break into visible steps.
81. ✅ **Over-Compressed Stream** · `OVERCOMPRESSED` · pass — Blocky smoothing and color smear, like a low-bitrate stream.
82. ✅ **Interlace Combing** · `INTERLACE_COMB` · warp — Alternate lines shift horizontally on motion.
83. ✅ **Pull-Down Judder** · `PULLDOWN_JUDDER` · warp — An uneven frame rhythm like 24 fps film on a 60 Hz screen.
84. ✅ **Cathode Ray Warm-Up** · `CRT_WARMUP` · mask — Starts as a bright horizontal line and opens to the full picture.
85. ✅ **Gamma Mismatch** · `GAMMA_MISMATCH` · recolor — The image looks too dark or too light, as on the wrong display profile.
