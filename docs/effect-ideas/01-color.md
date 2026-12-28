# Effect ideas 01 — Color (EffectGroup.COLOR)

85 new effects that change color only, not shape. Format: **Title** · `ENUM_NAME` · kernel kind — what it does.
Kernel kinds follow `docs/adding-effects.md` (recolor, pass, field, mask, warp, draw).

## Hue and channel play
1. ✅ **Hue Ping-Pong** · `HUE_PINGPONG` · recolor — Hue swings back and forth over a limited arc instead of looping the whole wheel.
2. ✅ **Hue Freeze Band** · `HUE_FREEZE_BAND` · recolor — Only a chosen hue band keeps cycling; the rest of the image stays still.
3. ✅ **Hue Ripple** · `HUE_RIPPLE` · recolor — Rings of hue shift spread outward from the center like a pond.
4. ✅ **Hue Scan Bar** · `HUE_SCAN_BAR` · recolor — A moving bar re-hues whatever it passes over, then the colors snap back.
5. ✅ **Channel Roll** · `CHANNEL_ROLL` · recolor — R, G and B take turns rotating into each other's place, one step per beat.
6. ✅ **Red Only Pulse** · `RED_ONLY_PULSE` · recolor — The red channel breathes while green and blue stay put.
7. ✅ **Blue Drain** · `BLUE_DRAIN` · recolor — The blue channel slowly empties and refills, turning the image warm and back.
8. ✅ **Green Screen Wash** · `GREEN_SCREEN_WASH` · recolor — Green is pushed up in the shadows only, like a cheap chroma-key spill.
9. ✅ **Complement Flip** · `COMPLEMENT_FLIP` · recolor — Every color jumps to its complement, then eases back.
10. ✅ **Triad Rotate** · `TRIAD_ROTATE` · recolor — Colors snap between three hues 120° apart in turn.
11. ✅ **Tetrad Pop** · `TETRAD_POP` · recolor — Four evenly spaced hue sets flash through in sequence.
12. ✅ **Analogous Drift** · `ANALOGOUS_DRIFT` · recolor — Neighbor hues slide gently, for a calm shifting palette.
13. ✅ **Hue by Row** · `HUE_BY_ROW` · recolor — Each row of pixels has its own hue offset, scrolling upward.
14. ✅ **Hue by Distance** · `HUE_BY_DISTANCE` · recolor — Hue depends on distance from the center, giving a rainbow bullseye.
15. ✅ **Hue Quantize** · `HUE_QUANTIZE` · recolor — Hues are snapped to a handful of fixed values, like a limited marker set.
16. ✅ **Hue Mirror** · `HUE_MIRROR` · recolor — Hue reflects around a pivot hue, so reds become blues and blues become reds.
17. ✅ **Warm Cool Split** · `WARM_COOL_SPLIT` · recolor — Warm hues get cooler and cool hues get warmer.
18. ✅ **Hue Strobe Sync** · `HUE_STROBE_SYNC` · recolor — The whole hue jumps by a fixed step on every beat.

## Saturation and value
19. ✅ **Saturation Gate** · `SAT_GATE` · recolor — Only pixels above a saturation threshold keep color; the rest go gray.
20. ✅ **Muted Pop** · `MUTED_POP` · recolor — Most colors are dulled while the single most saturated one stays vivid.
21. ✅ **Vibrance Boost** · `VIBRANCE_BOOST` · recolor — Raises saturation more for dull colors than for already strong ones.
22. ✅ **Sat Wave Vertical** · `SAT_WAVE_V` · recolor — A band of full saturation travels down while the rest stays muted.
23. ✅ **Gray Breath** · `GRAY_BREATH` · recolor — Slowly drains all color to gray and refills it.
24. ✅ **Value Quantize** · `VALUE_QUANTIZE` · recolor — Brightness collapses to a few steps but hues stay.
25. ✅ **Shadow Lift Pulse** · `SHADOW_LIFT_PULSE` · recolor — Dark areas rise toward gray on a pulse, flattening contrast.
26. ✅ **Highlight Crush** · `HIGHLIGHT_CRUSH` · recolor — Bright areas flatten toward a ceiling value on a pulse.
27. ✅ **Midtone Squeeze** · `MIDTONE_SQUEEZE` · recolor — Midtones are compressed so only darks and lights remain.
28. ✅ **Contrast Breathing** · `CONTRAST_BREATH` · recolor — Contrast rises and falls smoothly around mid gray.
29. ✅ **Gamma Wobble** · `GAMMA_WOBBLE` · recolor — Gamma oscillates, making the image sway between murky and washed-out.
30. ✅ **Exposure Steps** · `EXPOSURE_STEPS` · recolor — Brightness climbs in discrete stops, then resets.
31. ✅ **Black Point Slide** · `BLACK_POINT_SLIDE` · recolor — The black level sweeps up and down, revealing or hiding shadow detail.
32. ✅ **White Point Slide** · `WHITE_POINT_SLIDE` · recolor — The white level sweeps down and up, burning highlights out.

## Gradient maps and ramps
33. ✅ **Heat Map** · `HEAT_MAP` · recolor — Luminance maps onto a thermal ramp from deep blue through red to white.
34. ✅ **Sunset Ramp** · `SUNSET_RAMP` · recolor — Dark to light maps onto purple, magenta, orange and pale yellow.
35. ✅ **Ocean Ramp** · `OCEAN_RAMP` · recolor — Dark to light maps onto navy, teal, aqua and foam white.
36. ✅ **Forest Ramp** · `FOREST_RAMP` · recolor — Dark to light maps onto deep green, moss, lime and cream.
37. ✅ **Candy Ramp** · `CANDY_RAMP` · recolor — A pink, cyan and yellow ramp with soft transitions.
38. ✅ **Ember Ramp** · `EMBER_RAMP` · recolor — Black, dull red, orange and yellow-white, as if the image were a coal.
39. ✅ **Ice Ramp** · `ICE_RAMP` · recolor — Navy, pale blue and white, with a slight sparkle in the highlights.
40. ✅ **Toxic Ramp** · `TOXIC_RAMP` · recolor — Black, acid green and fluorescent yellow.
41. ✅ **Vampire Ramp** · `VAMPIRE_RAMP` · recolor — Black, blood red and bone white.
42. ✅ **Gold Silver Ramp** · `GOLD_SILVER_RAMP` · recolor — Shadows are silver and highlights are gold; the split point moves with time.
43. ✅ **Rotating Ramp** · `ROTATING_RAMP` · recolor — A gradient map whose stops slide along the ramp in a loop.
44. ✅ **Ramp by Position** · `RAMP_BY_POSITION` · recolor — The ramp used depends on where the pixel is, e.g. warmer at the top.
45. ✅ **Three Tone Poster** · `THREE_TONE_POSTER` · recolor — Exactly three flat colors based on brightness, with user colors.
46. ✅ **Five Tone Poster** · `FIVE_TONE_POSTER` · recolor — Five flat brightness bands, in a user palette.
47. ✅ **Ramp Cycle Fast** · `RAMP_CYCLE_FAST` · recolor — The gradient map scrolls so colors flow through the shapes like liquid.
48. ✅ **Contour Rainbow** · `CONTOUR_RAINBOW` · recolor — Brightness bands are tinted in stacked rainbow stripes.

## Selective and keyed color
49. ✅ **Skin Tone Warmth** · `SKIN_WARMTH` · recolor — Only orange-pink skin-like hues get a warm boost.
50. ✅ **Sky Swap** · `SKY_SWAP` · recolor — Blue-ish regions shift to a chosen sunset or night hue.
51. ✅ **Foliage Swap** · `FOLIAGE_SWAP` · recolor — Green regions are re-tinted to autumn orange or winter blue.
52. ✅ **Isolate Red** · `ISOLATE_RED` · recolor — Everything goes gray except reds, like a classic spot-color photo.
53. ✅ **Isolate Blue** · `ISOLATE_BLUE` · recolor — Everything goes gray except blues.
54. ✅ **Isolate Yellow** · `ISOLATE_YELLOW` · recolor — Everything goes gray except yellows.
55. ✅ **Spot Color Cycle** · `SPOT_COLOR_CYCLE` · recolor — The one preserved hue moves around the wheel over time.
56. ✅ **Dark Only Tint** · `DARK_ONLY_TINT` · recolor — Only the shadows receive a tint color.
57. ✅ **Light Only Tint** · `LIGHT_ONLY_TINT` · recolor — Only the highlights receive a tint color.
58. ✅ **Edge Tint** · `EDGE_TINT` · pass — Detected edges are tinted while flat areas stay as they are.
59. ✅ **Flat Area Tint** · `FLAT_AREA_TINT` · pass — Smooth, low-detail areas are tinted; detailed areas stay natural.
60. ✅ **Detail Color Pop** · `DETAIL_COLOR_POP` · pass — Saturation is boosted only where fine texture exists.

## Color moods and temporal
61. ✅ **Mood Swing** · `MOOD_SWING` · recolor — Slides between a cold blue mood and a warm amber mood.
62. ✅ **Fever Dream** · `FEVER_DREAM` · recolor — Slow magenta and orange shifts with uneven rhythm.
63. ✅ **Nausea Tint** · `NAUSEA_TINT` · recolor — A sickly green-yellow cast creeps in and recedes.
64. ✅ **Cold Open** · `COLD_OPEN` · recolor — Blue-teal shadows and a slight orange highlight, as in a film opening.
65. ✅ **Warm Memory** · `WARM_MEMORY` · recolor — Soft amber cast with lifted blacks, like a remembered scene.
66. ✅ **Neon Noir** · `NEON_NOIR` · recolor — Deep blacks with magenta and cyan only in the highlights.
67. ✅ **Dusk Dim** · `DUSK_DIM` · recolor — Slow dimming toward violet, as the day ends.
68. ✅ **Dawn Brighten** · `DAWN_BRIGHTEN` · recolor — Slow rise from dark blue to warm light.
69. ✅ **Eclipse Tint** · `ECLIPSE_TINT` · recolor — Brightness falls with a copper rim tone, then recovers.
70. ✅ **Flashbulb Fade** · `FLASHBULB_FADE` · recolor — A hard white flash that decays into a pale afterimage tint.
71. ✅ **Color Echo** · `COLOR_ECHO` · recolor — Each channel is delayed differently in time, leaving color trails on motion.
72. ✅ **Color Drip Down** · `COLOR_DRIP_DOWN` · pass — Color slowly runs down the image in vertical streaks.
73. ✅ **Bleed Right** · `BLEED_RIGHT` · pass — Chroma smears sideways while luma stays sharp.
74. ✅ **Bleed Up** · `BLEED_UP` · pass — Chroma smears upward, like wet ink wicking.
75. ✅ **Chroma Subsample** · `CHROMA_SUBSAMPLE` · pass — Color resolution drops to blocks while brightness stays sharp.
76. ✅ **Luma Only Pulse** · `LUMA_ONLY_PULSE` · recolor — Brightness pulses while color information stays untouched.
77. ✅ **Alternate Frame Invert** · `ALT_FRAME_INVERT` · recolor — Colors invert every other beat in a hard stutter.
78. ✅ **Palette Fade Lock** · `PALETTE_FADE_LOCK` · recolor — Colors lock onto a small palette progressively through the loop.
79. ✅ **Gel Filters** · `GEL_FILTERS` · recolor — Stage-style colored gels laid over the image in soft regions.
80. ✅ **Stained Tint** · `STAINED_TINT` · field — A translucent color wash with irregular blotchy edges.
81. ✅ **Color Quake** · `COLOR_QUAKE` · recolor — Colors shake by hue jitter in short bursts.
82. ✅ **Prism Rim Colors** · `PRISM_RIM_COLORS` · pass — Edges take on spectral colors depending on their angle.
83. ✅ **Color Temperature Dial** · `COLOR_TEMP_DIAL` · recolor — A visible dial-like sweep from 2000 K to 9000 K and back.
84. ✅ **Rainbow Posterize** · `RAINBOW_POSTERIZE` · recolor — Posterize steps each get their own spectral color.
85. ✅ **Film Stock Swap** · `FILM_STOCK_SWAP` · recolor — Cuts between the color biases of several imagined film stocks.
