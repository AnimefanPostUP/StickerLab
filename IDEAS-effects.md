# Sticker Lab: ideas for new motions, effects and filters

Checked against what already exists: 19 motions, 51 visual effects, 13 text effects,
7 patterns and 12 particle shapes. Nothing below is in the app yet.

## A. New motions (40)

1. **Waddle**: tilt left/right with a small hop on each side, like a penguin walking.
2. **Nod / head bob**: a short dip and a lean forward around a bottom pivot.
3. **Headbang**: a fast nod with a hard snap at the bottom.
4. **Breathe**: slow scale-Y plus a slight rise, for idle "alive" stickers.
5. **Shiver**: tiny high-frequency trembling with a gentle on/off envelope.
6. **Phone buzz**: short bursts of shaking with pauses between them.
7. **Peek**: slides in from a frame edge, holds, then slides back.
8. **Slide in / out**: enters from one side and leaves on another (direction, hold time).
9. **Drop in**: falls from above and lands with a squash and a bounce.
10. **Rocket launch**: shakes, shoots up out of the frame and comes back in from below.
11. **Settle (damped spring)**: one push that rings out with decaying overshoot.
12. **Boing**: vertical spring stretch, as if on a spring.
13. **Zigzag**: a sharp-cornered path back and forth.
14. **Path follow**: moves along a path made of anchors, optionally turning to face where it goes.
15. **Sway**: leans while it shifts sideways (a dance sway).
16. **Dance beat**: a bounce on beats 1 and 3, a lean on 2 and 4, with a BPM setting.
17. **Hop-turn**: each hop mirrors the sticker to face the other way.
18. **Tumble toss**: a thrown arc with spin that lands back in place.
19. **Throw (A → B arc)**: a parabolic arc between two anchors.
20. **Rubber band**: stretches toward a direction, then snaps back with overshoot.
21. **Wind sway**: a gusty noise lean (works well with Bend).
22. **Float on water**: bobs with a rotation that lags behind the bob.
23. **Melt & recover**: squashes into a puddle shape, then pops back up.
24. **Jump scare**: a sudden zoom toward the camera, then back.
25. **Slingshot**: pulls back slowly, launches forward and overshoots.
26. **Tail wag**: fast swings in bursts with rests between them.
27. **Wander**: a smooth noise path that still loops seamlessly.
28. **Spiral**: spirals in to the center, then out again.
29. **Lissajous**: an orbit with an X:Y frequency ratio (generalizes Figure 8).
30. **Screensaver bounce**: bounces off the frame edges and loops back to the start.
31. **Card tilt**: a fake 3D tilt (skew plus scale), like a trading card turning.
32. **Groove (shear)**: sideways skew back and forth.
33. **Stomp**: a heavy landing that also shakes the whole scene.
34. **Hiccup**: still, with an occasional sudden jump.
35. **Sneak**: tiptoe steps with pauses.
36. **Yawn / stretch**: a slow tall stretch, a hold, then relaxing.
37. **Loop-de-loop**: moves forward with a full loop in the middle.
38. **Bubble rise**: rises with a sideways wobble and wraps around to the bottom.
39. **Fall with floor**: drops under gravity and bounces on a floor anchor.
40. **Conveyor**: moves across, exits, re-enters from the other side (seamless wrap).

## B. Additions to existing motions (23)

41. **All motions: easing picker**: linear, ease in/out, back, elastic, bounce, steps.
42. **All motions: phase offset**, plus a random phase per element for groups.
43. **All motions: time window**: start/end inside the loop, with hold before and after.
44. **All motions: stop-motion**: hold each pose for 2s/3s/4s.
45. **All motions: fade-in/out curve**: change a motion's weight over the loop.
46. **Bounce**: decaying bounces, a floor anchor, and an optional dust puff on landing.
47. **Squeeze / Pulse**: separate X and Y amounts, or a free axis angle.
48. **Wobble / Swing**: damping mode (strike, then settle).
49. **Spin**: Y-axis spin with fake perspective and a tinted back side.
50. **Flip**: back side shows another sticker or a darkened copy (coin flip).
51. **Shake**: noise type (random, smooth, perlin), axis lock, burst/decay mode.
52. **Hover**: linked ground shadow that shrinks as the sticker rises.
53. **Orbit**: ellipse ratio, tilt, and fake depth (scale, plus drawn behind the parent at the back).
54. **Dash**: free direction angle; leave through one edge and come in through the other.
55. **Teleport**: in/out transitions (blink, dissolve, squash to a line).
56. **Look at**: smoothing/lag, max angle, flip instead of rotate.
57. **Constrain**: min/max distance, spring follow with lag.
58. **Pop**: entry style (scale, drop, spin, unfold).
59. **Figure 8**: X:Y ratio and tilt.
60. **Roll**: rolling down a slope at a set angle.
61. **Punch**: zoom out instead of in, plus an option to also punch the scene.
62. **Jelly**: wobble direction angle (not only lean).
63. **Motion presets per motion**: Lazy, Snappy, Cartoony, Subtle.

## C. New visual effects and filters (58)

**Color and stylize**

64. **Halftone**: dots, lines or CMYK rosette, with an animated angle.
65. **Dither**: Bayer/ordered 1-bit or 2-bit, in a chosen color pair.
66. **Retro palette**: snap colors to a palette (4-shade green handheld, 8-bit console, 16-color PC, custom).
67. **Emboss / bevel**: a raised 3D relief with a light angle.
68. **Sharpen / unsharp mask.**
69. **Edge detect / pencil sketch.**
70. **Toon / cel shade**: flat color bands plus dark inner edge lines.
71. **Oil paint / watercolor** (Kuwahara-style smoothing).
72. **Crosshatch shading.**
73. **Stained glass / Voronoi mosaic.**
74. **ASCII art** (characters by brightness, can be animated).
75. **Emoji / sticker mosaic**: the sticker rebuilt from tiny copies of itself.
76. **Thermal camera.**
77. **Night vision** (green, noise, vignette).
78. **X-ray** (inverted, blue, glow).

**Material and surface**

79. **Holographic foil**: an angle-based iridescent sheen sweeping over the sticker.
80. **Glitter fill**: sparkly sequin texture with twinkle.
81. **Chrome / metallic.**
82. **Glass / frosted glass refraction.**
83. **Inner glow / inner shadow.**
84. **Rim light** (a lit edge from a light-source anchor).
85. **3D extrude / thickness**: stacked offset copies that make the sticker look thick.
86. **Long flat shadow** (flat-design 45° shadow).
87. **Paper sticker look**: white die-cut border, paper grain and a soft lift shadow.
88. **Peel corner**: an animated curled corner.

**Transitions and reveals**

89. **Dissolve**: noise-based appear/disappear.
90. **Burn away**: dissolve with a glowing ember edge.
91. **Wipe reveal**: linear, radial clock, iris, blinds.
92. **Shatter**: breaks into pieces that fall or fly outward.
93. **Disintegrate to dust**: pixels peel off as particles.
94. **Draw-on**: the outline draws itself, then the fill fades in.
95. **Scan reveal**: a hologram scan line builds the sticker.

**Distort**

96. **Liquify drip / melt** (pixels run downward).
97. **Heat haze shimmer.**
98. **Pixel sort.**
99. **Datamosh** (smearing between frames).
100. **Slit-scan / time displacement.**
101. **Feedback echo** (video feedback tunnel).
102. **Polar coordinates / tiny planet.**
103. **Perspective plane** (tilt the sticker back like a floor).
104. **Rolling shutter skew.**
105. **Tile / repeat**: a grid of copies that can scroll.
106. **Displacement by pattern** (any pattern drives a warp).

**Light, weather and environment**

107. **God rays / light shafts.**
108. **Lightning arcs** around the outline.
109. **Flame outline** (fire licking the edges).
110. **Frost / freeze** (ice crystals growing in from the edges, blue tint).
111. **Slime / wet drip** from the bottom edge.
112. **Snow, leaves, petals, bubbles** (Rain-style overlays).
113. **Water reflection** below the element, with ripples.
114. **Underwater caustics.**
115. **Starfield / twinkling night sky.**

**Camera / scene**

116. **Camera bone system**: pan, zoom, rotate and Dutch angle on the whole scene.
117. **Depth of field**: blur by layer depth, with an animated focus pull.
118. **Scene screen-shake** (separate from element shake).
119. **Film damage**: scratches, dust, gate weave, flicker.
120. **VHS**: tracking bar, chroma bleed, tape noise, timestamp.
121. **Light leaks / film burn.**

## D. New meme and reaction overlays (16)

122. **Anime emotion marks**: anger vein, sweat drop, blush, sparkle eyes.
123. **Symbols popping above the head**: "!", "?", "...", "Zzz", music notes.
124. **Dizzy stars / birds** circling an anchor.
125. **Steam puffs** (angry) from an anchor.
126. **Impact frame**: inverted black/white flash with radiating lines.
127. **Comic action burst**: "POW!", "BOOM!" or custom text on a jagged bubble.
128. **Sunglasses drop**: pixel sunglasses slide down onto an anchor.
129. **Laser eyes** from two anchors.
130. **Bass boosted**: extreme saturation and a pulsing zoom-distort.
131. **Thumbnail shock**: red circle, arrow and a zoom on an anchor.
132. **Cursed blur**: smeared, bulged and low-res.
133. **144p**: tiny resolution with compression blocks.
134. **Big eyes**: fisheye bulges placed on two anchors.
135. **REC viewfinder**: corner brackets, blinking REC dot, timer.
136. **Frames**: polaroid, TV set, phone screen, postage stamp.
137. **Ken Burns**: slow zoom and pan with a vignette.

## E. New text effects (22)

138. **Scramble / decode**: random characters settle into the text.
139. **Glitch letters**: per-letter slice and RGB split.
140. **Neon tube text**: a glowing stroke that flickers on letter by letter.
141. **3D extruded text.**
142. **Text on a path / circle arc.**
143. **Marquee / ticker**: the text scrolls through and loops.
144. **Counter**: numbers count up or down to a value.
145. **Karaoke fill**: a color fill sweeps through the words.
146. **Word-by-word reveal.**
147. **Fly-in**: letters zoom in from the camera.
148. **Slide-in**: letters slide in from a side and stagger.
149. **Blur-in**: letters come into focus.
150. **Melting letters** that drip.
151. **Jelly letters** (squash and wobble).
152. **Handwriting write-on**: the stroke draws itself.
153. **Chase lights**: a color flash runs along the letters.
154. **Dock magnify**: a scale wave passes along the letters.
155. **Split-flap board**: letters flip through characters.
156. **Letter rain**: letters fall and pile up, then reset.
157. **Tracking breathe**: letter spacing animates.
158. **Ransom note**: each letter has a random font, color and backing.
159. **Sparkling letters**: glints on random letters.

## F. Additions to existing effects (41)

160. **Adjust**: exposure, temperature, tint, vibrance, gamma, shadows/highlights.
161. **Curves**: separate R/G/B curves.
162. **Hue cycle**: limit it to a hue range (selective hue).
163. **Strobe**: color strobe, random rhythm.
164. **Pattern, new patterns**: hearts, stars, zigzag, waves, plaid, gingham, hexagons, spiral, leopard, zebra, camo, halftone, noise.
165. **Gradient map / Gradient**: more stops, presets, an animated gradient angle.
166. **Photo filter, new looks**: cross-process, bleach bypass, teal & orange, lomo, infrared, day-for-night, faded film.
167. **Noise**: blend mode, color-only vs luminance-only grain.
168. **Threshold**: dither option.
169. **LED panel**: color palette mode, scrolling content.
170. **Screen**: handheld-LCD tint mode, curved CRT bulge.
171. **Fog**: color gradient, light shafts through the fog.
172. **Lens flare**: animate the light source along a path.
173. **Glare**: rotating star, anamorphic blue streak.
174. **Glow**: inner glow mode, rainbow color cycle, noise flicker.
175. **Outline**: several strokes, dashed "marching ants", a rainbow/gradient along the outline, sketchy/rough stroke, drawing on.
176. **Drop shadow**: long-shadow mode, perspective ground shadow, hard offset (no blur).
177. **Shine**: several bands, holographic rainbow band.
178. **Scanlines**: CRT phosphor mask, rolling bright band.
179. **Spotlight**: oval/rectangle shape, follow a moving anchor.
180. **Fisheye**: several centers at once.
181. **Twirl / Ripple**: decay toward the edge, pulse a set number of times per loop.
182. **Pixelate**: hex/circle/diamond cells, gaps between pixels, separate X/Y size.
183. **Wave**: sawtooth/square waveform, decay along the axis.
184. **RGB split**: radial mode, per-channel offsets, CMY variant.
185. **Glitch**: block glitch, vertical slices, channel swap, freeze frames.
186. **Blur**: radial/spin blur, tilt-shift band, bokeh shapes.
187. **Speed lines**: manga hatching, colored lines, tapered ends.
188. **Rain**: puddle ripples on the ground, snow/leaves variants, lightning option.
189. **Sparkles**: more shapes, rotation, rainbow/glitter color mode.
190. **Floating hearts**: other symbols (stars, notes, bubbles, a chosen sticker), pop at the top.
191. **Motion trail / Afterimage**: a color gradient across the ghosts, blend mode per copy.
192. **Bend / Jiggle**: wind force, gravity direction.
193. **Mirror**: 4-way mirror.
194. **Kaleidoscope**: triangle and square tiling modes.
195. **Infinite zoom**: Droste spiral mode.
196. **Caption**: more fonts, gradient fill, pill/burst background, the new text effects as animations.
197. **Triggered**: custom label text and color.
198. **Needs more JPEG**: chroma bleed, loss that gets worse over the loop.
199. **Letter effects (all)**: letter order (left→right, right→left, center-out, random), easing.
200. **Typewriter**: word mode, random typing speed, a choice of cursor styles.

---

## Implementation status (branch ccr-213bd703-2a9lwy)

- **A. Motions:** all implemented (`data/MoreMotionSpecs.kt`, `anim/MoreMotions.kt`), plus the time window, stop-motion and fade options for every motion and the new options on existing motions. Path follow was skipped because Linear Path already covers it.
- **B–E. Visual effects:** 90 new effect types in new groups (`data/MoreEffectSpecs.kt`, `anim/*Fx.kt`). Some ideas were merged into one effect:
  - Thermal, night vision and X-ray are the "Vision" effect.
  - Dissolve and burn are the "Dissolve" effect.
  - Snow, leaves, petals, bubbles and confetti are the "Weather" effect.
  - Depth of field is approximated by "Focus pull".
- **Text effects:** 22 new ones (`anim/TextFxMore.kt`).
- **F. Additions** (`data/AddedSpecs.kt`, `anim/AddedFx.kt`). Defaults keep old projects unchanged.
  - Done:
    - Adjust: exposure, temperature, tint, vibrance, gamma.
    - Strobe: color, random rhythm.
    - Photo filter: four new looks.
    - Threshold: dither.
    - Glow: rainbow, flicker.
    - Outline: marching ants, rainbow, sketchy.
    - Drop shadow: ground shadow.
    - Scanlines: rolling band.
    - Pixelate: hexagons, circles, diamonds, gaps.
    - RGB split: radial.
    - Blur: spin, tilt-shift.
    - Sparkles: shapes, rainbow, turn.
    - Hearts: symbols, pop.
    - JPEG: gets worse over the loop.
    - Letter order on Jump, Pop, Fade, Spin and Drop.
    - Typewriter: cursor styles, word mode.
  - Already existed: Mirror 4-way, Triggered label text, the cross-process, faded and infrared looks.
  - Covered by a new effect instead: inner glow, long shadow, draw-on outline.
  - Not done: 161, 162, 164, 165, 167, 169–173, 177, 179–181, 183, 185, 187, 188, 191, 192, 194–196, and some sub-points (shadows/highlights, phosphor mask, per-channel/CMY split, bokeh, separate X/Y pixel size, a chosen sticker as a symbol, random typing speed).
- Tests:
  - `MoreMotionsTest` checks seamless loops.
  - `MoreEffectsTest` and `MoreTextFxTest` render every new effect and write contact sheets to `app/build/render-check/`.
  - The tests run only the CPU renderer. The GPU path (`GpuEffects`) shares the drawing code but is untested on a device.
