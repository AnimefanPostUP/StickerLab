# Effect ideas 09 — Effects worth extending

Effects that are used for many things but have few settings. Not new effects: more settings, kinds and variants for these.
"Has" was read from the specs in `data/*EffectSpecs.kt`. Every new setting starts at a value that looks as today, and new
choice options go at the end, so saved projects keep their look.

Size: **S** = settings on the drawing that is there, **M** = new drawing code and shader, **L** = a rebuild.

## What is built

All 30 effects have new settings (`data/ExtraSpecs.kt`, drawn in `anim/ExtraFx*.kt`) and variants
(`data/variants/ExtendedVariants.kt`). Blocks A, B and D are on every effect but the text effects, Mask, Grab write and
Color key (`data/SharedFx.kt`; A only where an effect adds something of its own). E is a setting of the single effects.
The "Has" lines below overlooked settings of `data/AddedSpecs.kt`; what was there already was not added twice.

Lightning (its target), Tile (every other tile) and Weather (the flake) can use another element.

Not built, or simpler than the idea:

- **C**: Wipe, Dissolve and Shatter each got their own orders; there is no shared picture, Disintegrate and Letter reveal are as they were.
- **Outline, Lightning**: no line look from the trail textures; the lines of an Outline share one width and gap.
- **Shine**: ring, arc, star and edge, not any shape. **Flame outline**: no heat shimmer behind it.
- **Tile**: not along a path. **Displace**: no image or element as the pattern.
- **Glitch**: no share of the picture hit. **Pixelate**: not any shape as the cell. **Shatter**: no letters as pieces.
- **Sparkles**: around the box, not exactly on the outline, on bright spots or along a path; three colors, not a list.
- **Weather**: piles up on the ground, not on the element. **Speed lines**: no color by length.
- **Frame**: only the bottom is wider, not each side. **3D extrude**: no light angle or tilt.
- **Halftone**: no own angle per ink, no third ink. **Holographic foil**: no stars or own shape as the pattern, not on the background only.
- **Chrome**: no scratches, no dark room. **Toon**: "Soft bands" is a blend with the picture.

## Building blocks shared by many effects

One piece of work each, then offered in every effect it fits.

- **A. Gradient in place of a color** (L) — Any effect color can be a gradient: along the shape, across it, from inside to outside, or over the loop. Today only the Gradient effect and particles have stops. For: Outline, Glow, Shadow, Trail, Lightning, Speed lines, Caption.
- **B. Where it applies** (M) — A strength map on every effect: all of it, edge only, middle only, top to bottom, by brightness, by one color, around the anchor. Today this takes a Mask or nodes.
- **C. Progress pattern** (L) — One shared "in which order" picture for everything that appears or disappears: line, clock, iris, spiral, noise, cells, or any particle shape. For: Wipe, Dissolve, Shatter, Disintegrate, Letter reveal.
- **D. Rhythm** (M) — When it is active within the loop: always, once, bursts, double beat, random moments, or 8 on/off steps to tap. For: Glitch, Screen shake, Lightning, Shine, Symbol pop.
- **E. Variation** (S) — One slider each for uneven size, speed, angle and color between the copies or pieces. For: Sparkles, Weather, Tile, Trail, Shatter, Speed lines.

## Edges and light

1. **Outline** (`OUTLINE`, M) — Has: width, color cycle, second line, 2 colors.
   - Add: position (outside, centered, inside), gap to the shape, corners (round, sharp, cut), up to 4 lines with their own width and gap, uneven width (thick to thin like a brush), wobble, dash length and gap, line look from the trail textures.
   - Variants: calligraphy, rope, cut-out with gap, inside line, neon tube, four-layer sticker.
   - Could take in: Double, Pixel, Dashed, Stitch, Pearl and Chalk outline.
2. **Glow** (`GLOW`, M) — Has: radius, strength, pulses, offset, 2 colors.
   - Add: inside / outside / both, falloff curve, noise in the glow, rays, uneven around the shape, glow only from bright parts, flicker, colors taken from the picture.
   - Variants: smoky aura, backlit, bloom, broken neon, own-color glow.
3. **Drop shadow** (`SHADOW`, M) — Has: distance, angle, blur, darkness, size, light turns.
   - Add: lean and flatten (on the ground), blur that grows with distance, several stacked shadows, pattern fill (dots, hatching), wall and floor bend, shadow gets smaller while the element jumps.
   - Variants: standing on the floor, comic dots, bent up a wall, layered pastel, jump shadow.
4. **Shine** (`SHINE`, S) — Has: sweeps, width, angle, brightness, pause, bands.
   - Add: shape of the band (line, arc, ring, star, any shape), curved path, follows the shape's edge, sparkle where it ends, rainbow split, only on bright parts.
   - Variants: ring sweep, edge runner, prism sweep, camera glint.
5. **Lightning arcs** (`LIGHTNING`, M) — Has: arcs, flickers, thickness, jaggedness, reach, 4 paths, glow.
   - Add: branches, from the anchor to another element, along the outline, sparks where it hits, afterglow, thinner toward the end, line look from the trail textures.
   - Variants: chain to an element, Tesla coil, single strike, crawling edge sparks, magic beam.
6. **Flame outline** (`FLAME_OUTLINE`, M) — Has: height, flicker, detail, direction, sway, 3 colors.
   - Add: flame look (soft, cartoon, pixel, blue gas), sparks, smoke above, heat shimmer behind, burns only from the bottom / top / a side, wind that turns over the loop.
   - Variants: cartoon fire, gas flame, ghost fire, torch in the wind, smoldering edge.

## Copies and movement

7. **Motion trail** (`TRAIL`, M) — Has: ghosts, spacing, fade, size, hue drift, offset, 2 tints.
   - Add: turn per ghost, blur per ghost, a look per ghost (outline only, flat color, pixelated), jitter, smooth ribbon instead of copies, fades by speed (only while it moves fast), ghosts wave behind it.
   - Variants: outline ghosts, comet ribbon, pixel echo, speed-only trail, wavy tail.
8. **Tile / repeat** (`TILE`, M) — Has: count, gap, scroll, mirror, 3 layouts, tilt.
   - Add: layouts (ring, spiral, hexagon, brick, along a path), uneven size and turn, color shift per copy, each copy later in the loop, copies grow from the middle, leave out every n-th, second element as every other tile.
   - Variants: dance wave, ring of copies, sunflower, rainbow wall, two-sticker checker.
   - Could take in: Clone ring, Spiral clones, Honeycomb and Checker copies.
9. **Feedback echo** (`FEEDBACK`, S) — Has: copies, zoom, turn, fade, hue, flow, step.
   - Add: blur per copy, mirror every other, path of the copies (straight, arc, wave), outline-only copies, in front instead of behind, color to a target color.
   - Variants: wavy tunnel, outline tunnel, mirror tunnel, staircase, sunset echo. (It has no variants yet.)
10. **Mirror** (`MIRROR`, S) — Has: 5 parts to keep, line angle, turns.
    - Add: gap or overlap at the line, soft seam, moving line, number of mirror lines (2, 3, 4, 6), fading and rippling reflection, tint of the mirrored part.
    - Variants: water mirror, sliding mirror, four-way, card-deck half turn. (No variants yet.)
11. **Screen shake** (`SCREEN_SHAKE`, S) — Has: strength, rate, twist, bursts, border, 3 directions.
    - Add: rhythm (block D), fades out after each hit, zoom punch, own direction angle, color split and motion blur with the shake, smooth hand-held sway.
    - Variants: bass drop, punch, hand-held, landing thud, alarm rattle.

## Distortion

12. **Displace by pattern** (`DISPLACE`, M) — Has: 7 patterns, strength, size, moves, angle.
    - Add: another element or image as the pattern, push along / around / outward, noise detail, light on the bumps, color split with the push, limited to a band.
    - Variants: ribbed glass, bathroom window, flag cloth, bubbles, relief.
13. **Wave** (`WAVE`, S) — Has: strength, length, waves, direction.
    - Add: wave form (sine, triangle, square, saw, heartbeat), second wave on top, held fast at one side (a flag on its pole), strength from one end to the other, light and shadow on the folds.
    - Variants: flag on a pole, heartbeat line, digital steps, cloth with folds, double swell.
14. **Glitch** (`GLITCH`, M) — Has: strength, slices, rate, seed, rows / columns.
    - Add: rhythm (block D), slice height mix, color split, blocks that change color or freeze, pixelated slices, noise lines, only in a band that moves, share of the picture hit.
    - Variants: calm with bursts, color-split only, frozen blocks, corrupted file, one tearing line.
15. **Pixelate** (`PIXELATE`, S) — Has: block size, pulses. The shortest list of a widely used effect.
    - Add: cell shape (square, hexagon, triangle, diamond, circle, any shape), gap between cells, bevel, fewer colors, wide or tall blocks, mixes in from one side, stepped size change.
    - Variants: hex cells, bead art, brick toy, censored bar, resolve in, 8-bit colors.
16. **Kaleidoscope** (`KALEIDOSCOPE`, S) — Has: segments, angle, spin, zoom, mirror.
    - Add: moving source point, twist toward the middle, rings that turn against each other, hue shift per segment, square or triangle tiling, breathing zoom.
    - Variants: counter-turning rings, triangle tiles, rainbow segments, flower twist.

## In and out

17. **Wipe reveal** (`WIPE`, M) — Has: 5 shapes, soft edge, times, blinds, leaves by.
    - Add: any particle shape as the opening, edge look (wave, zigzag, torn, paint, pixels), colored edge line, several openings at once, center on the anchor.
    - Variants: torn paper, paint stroke, any-shape iris, glowing line, many small circles.
    - Could take in: Heart, Star, Diamond, Triangle, Hexagon, Plus, Zigzag and Wave wipe, and about 15 more.
18. **Shatter** (`SHATTER`, M) — Has: pieces, distance, gravity, times, spin, 4 piece shapes.
    - Add: piece shapes (glass cracks, puzzle, hexagon, letters of a word), breaks from the anchor outward, pieces turn in 3D, thickness, cracks first, hangs in the air, pieces leave trails.
    - Variants: window hit, puzzle, slow motion, 3D blocks, cracks only.
19. **Dissolve / burn** (`DISSOLVE`, S) — Has: 2 kinds, grain, glowing edge, 4 orders.
    - Add: grain look (noise, dots, squares, cells, streaks), direction angle and anchor, edge with 2 colors and sparks, charred rim, smoke.
    - Variants: burning paper, acid, frost creeping, bubble dissolve, square data loss.

## Things drawn on top

20. **Sparkles** (`SPARKLES`, S) — Has: count, size, spread, twinkles, 4 layouts, orbits, own shape, 2 colors.
    - Add: layouts (on the outline, on bright spots, along a path, falling), uneven size, color list, turning, soft glow, short trail, all at once or one after another.
    - Variants: outline twinkle, jewel highlights, rainbow list, wave of twinkles, magic path.
21. **Weather** (`WEATHER`, M) — Has: 10 kinds, amount, falls, wind, size, sway, spin, own shape.
    - Add: gusts, near and far layers (size, speed, blur), lands on the element or the ground and stays, splashes, mix of two kinds, several colors, another element as the flake.
    - Variants: snow piling up, gusty leaves, deep blurred snow, sticker rain, party mix.
22. **Speed lines** (`SPEED_LINES`, S) — Has: 4 kinds, lines, length, thickness, free middle, flicker, 2 colors.
    - Add: bent and wavy lines, tapered at one or both ends, uneven spacing, follows the movement direction, grouped bundles, line look from the trail textures, color by length.
    - Variants: manga brush, wind swirls, tunnel, follows the motion, laser bundle.
23. **Symbol pop** (`SYMBOL_POP`, S) — Has: 14 symbols, size, pops, float, rocking, count.
    - Add: own text or emoji, any particle shape, bubble or badge behind it, path (up, arc, burst, circling), way in (pop, drop, spin, slam), font, second symbol alternating.
    - Variants: own word, emoji burst, thought cloud, alternating ?!, slam with lines.
24. **Caption** (`CAPTION`, M) — Has: 3 places, size, outline, 8 animations, bar, tilt. One fixed font, no variants.
    - Add: the app's fonts, line width and alignment, letter and line spacing, box styles (rounded, bubble, tape, highlighter per line), shadow and glow, second text that takes turns, words one by one.
    - Variants: top and bottom meme, subtitle, highlighter, breaking news, karaoke words, sticky label.
25. **Frame** (`PHOTO_FRAME`, M) — Has: 4 frames, border, tilt, color.
    - Add: own width per side, corner radius, inner line, paper / wood / metal look, caption line, tape or pins, picture larger or moved inside the frame, element sticks out of the frame, stack of frames behind.
    - Variants: pop-out photo, wooden frame, film strip, taped print, stacked photos, game card.

## Looks

26. **3D extrude** (`EXTRUDE`, M) — Has: depth, darker back, turns, twist, shrink, 2 colors.
    - Add: direction and tilt, bevel, light angle, sides from the picture's own colors, striped or layered sides, bends in an arc, bounces in depth.
    - Variants: comic block, stacked layers, wooden toy, own-color sides, zoom burst. (No variants yet.)
27. **Halftone** (`HALFTONE`, S) — Has: 13 kinds, any shape, cell size, turns, keep colors, 2 layouts, 2 colors.
    - Add: contrast and dot size range, own angle per ink, ink misprint, dots sized by brightness or by a gradient, dots pulse in a wave, third ink, paper grain.
    - Variants: misprint, wave of dots, gradient fade, three-ink poster.
28. **Toon / cel shade** (`TOON`, S) — Has: bands, inner lines, line width, line color.
    - Add: soft or hard bands, shadow tint, light from an angle, highlight blob, outer line, hatching in the shadows, stronger colors, boiling lines.
    - Variants: anime, comic with hatching, soft pastel, flat poster, hand-drawn boil.
29. **Holographic foil** (`HOLO_FOIL`, M) — Has: strength, sweeps, band width, angle, sparkle, sparkle shape.
    - Add: foil pattern (stripes, rings, scales, cracked ice, stars, any shape), color set (rainbow, pastel, gold, two own colors), follows the element's tilt, only on bright / dark parts or the background.
    - Variants: cracked ice, trading card, pastel foil, ring foil, gold foil.
30. **Chrome** (`CHROME`, S) — Has: strength, bands, shines, 4 finishes, tint.
    - Add: finishes (copper, rose gold, sunset, dark room), bent by the shape's edge, brushed, scratches, blur of the reflection, 2 own colors, glint that travels.
    - Variants: rose gold, brushed steel, liquid metal, Y2K sunset, blue steel.

## Where to start

Most gain for the work:

1. **Pixelate, Mirror, Feedback echo, Screen shake, Symbol pop** — small jobs on short or variant-less effects.
2. **Outline, Glow, Shadow** — on almost every sticker; together with block A, as they share it.
3. **Wipe + block C** — one custom-shape wipe covers over 20 separate wipes.
4. **Caption** — fonts and box styles are what is missed most on a text effect.
5. **Block D (rhythm)** — makes Glitch, Lightning and Shake feel timed instead of constant.
